use crate::buffers::WorldBufferRaw;
use rayon::prelude::*;
use std::cell::RefCell;

struct FluxScratch {
    delta_food: Vec<f32>,
    export_cap: Vec<f32>,
    import_dem: Vec<f32>,
    kpc_cache: Vec<f64>,
    waterway_bonus: Vec<f64>,
}

thread_local! {
    static FLUX_SCRATCH: RefCell<FluxScratch> = const {
        RefCell::new(FluxScratch {
            delta_food: Vec::new(),
            export_cap: Vec::new(),
            import_dem: Vec::new(),
            kpc_cache: Vec::new(),
            waterway_bonus: Vec::new(),
        })
    };
}

/// Symmetric Finite-Volume Resource Flux across Hexagonal Neighborhoods (100% Mass Conserving).
pub unsafe fn process_flux(world: &mut WorldBufferRaw, dt_seconds: f32) {
    let capacity = world.capacity;
    if capacity == 0 { return; }

    let food = std::slice::from_raw_parts_mut(world.food_resource, capacity);
    let pop = std::slice::from_raw_parts(world.human_population, capacity);
    let prices = std::slice::from_raw_parts_mut(world.local_price, capacity);
    let elev = std::slice::from_raw_parts(world.elevation, capacity);
    let neighbors = std::slice::from_raw_parts(world.neighbor_indexes, capacity * 6);
    let mut comm_flux = if !world.commercial_flux_volume.is_null() {
        Some(std::slice::from_raw_parts_mut(world.commercial_flux_volume, capacity))
    } else {
        None
    };

    let fallback_area_scale = world.resolve_fallback_area_scale(1.0e-4) as f32;
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, capacity)
    } else {
        &[]
    };
    let area_scale_at = |idx: usize| -> f32 {
        if idx < cell_areas.len() && cell_areas[idx].is_finite() && cell_areas[idx] > 0.0 {
            ((cell_areas[idx] as f64 / crate::constants::H3_RES4_REF_AREA_KM2).clamp(1.0e-4, 20.0)) as f32
        } else {
            fallback_area_scale
        }
    };

    // 1. Parallelized Price calculation (per-cell area-scaled regularization for Contract 3 invariance)
    prices.par_iter_mut().enumerate().with_min_len(256).for_each(|(i, pr)| {
        let a_i = area_scale_at(i);
        *pr = (pop[i] + a_i) / (food[i] + a_i);
    });

    FLUX_SCRATCH.with(|cell| {
        let mut scratch = cell.borrow_mut();
        if scratch.delta_food.len() < capacity {
            scratch.delta_food.resize(capacity, 0.0);
        }
        let delta_food = &mut scratch.delta_food[..capacity];
        delta_food.fill(0.0);

        let base_conductivity: f32 = 0.05;
        let dt_days = (if dt_seconds > 1000.0 { dt_seconds / crate::constants::SECONDS_PER_DAY } else { dt_seconds }).max(0.0001);
        let inv_dt_days = 1.0_f32 / dt_days;
        if let Some(ref mut cf) = comm_flux {
            let days_per_year = (crate::constants::SECONDS_PER_JULIAN_YEAR / crate::constants::SECONDS_PER_DAY) as f64;
            let retain = (-0.5_f64 * (dt_days as f64 / days_per_year)).exp() as f32;
            cf.par_iter_mut().with_min_len(512).for_each(|v| *v *= retain);
        }

        // 2. Symmetric edge flux (6 * 0.15 = 0.90 <= 1.0 guarantees exact mass conservation)
        for i in 0..capacity {
            let p_a = prices[i];
            let h_a = elev[i];
            let food_a = food[i];
            let inv_sqrt_area = 1.0_f32 / area_scale_at(i).max(1.0e-4).sqrt();
            let base_cond_scaled = base_conductivity * inv_sqrt_area;

            for j in 0..6 {
                let n_idx = neighbors[i * 6 + j];
                if n_idx < 0 || (n_idx as usize) >= capacity || i >= (n_idx as usize) { continue; }
                let n = n_idx as usize;

                let p_b = prices[n];
                let h_b = elev[n];
                let food_b = food[n];

                let gradient = p_b - p_a;
                let friction = 1.0 + (h_b - h_a).abs() * 0.1;
                let conductivity = base_cond_scaled / friction;

                let raw_flux = gradient * conductivity * dt_days;

                let max_transfer_a = if food_a > 0.0 { food_a * 0.15 } else { 0.0 };
                let max_transfer_b = if food_b > 0.0 { food_b * 0.15 } else { 0.0 };

                let flux = raw_flux.clamp(-max_transfer_b, max_transfer_a);

                delta_food[i] -= flux;
                delta_food[n] += flux;

                if let Some(ref mut cf) = comm_flux {
                    let daily_flux_rate = flux.abs() * inv_dt_days;
                    cf[i] += daily_flux_rate;
                    cf[n] += daily_flux_rate;
                }
            }
        }

        food.par_iter_mut().zip(delta_food.par_iter()).with_min_len(256).for_each(|(f, df)| {
            *f = (*f + *df).max(0.0);
        });

        // 4. Non-local Constructal / Gravity Multi-Commodity Trade Redistribution (Bejan 1996, 2016; Tinbergen 1962; Scheidel 2014)
        // Strictly O(N) zero-sum mass-conserving advection (\sum \Delta M = 0) across food, wood, metals, and fossil fuels
        if !world.resource_capital.is_null() {
            let capital = std::slice::from_raw_parts(world.resource_capital, capacity);
            let water = if !world.water_resource.is_null() {
                std::slice::from_raw_parts(world.water_resource, capacity)
            } else {
                &[]
            };
            let annual_metabolic_gj = if !world.organism_profile.is_null() {
                (*world.organism_profile).annual_metabolic_gj
            } else {
                3.6525
            };
            let dt_years = (dt_days as f64) / 365.25;
            let target_horizon_yr = dt_years.max(0.25);
            let transfer_rate = 1.0 - (-1.4 * dt_years).exp();

            if scratch.export_cap.len() < capacity {
                scratch.export_cap.resize(capacity, 0.0);
                scratch.import_dem.resize(capacity, 0.0);
            }
            if scratch.kpc_cache.len() < capacity {
                scratch.kpc_cache.resize(capacity, 0.0);
                scratch.waterway_bonus.resize(capacity, 0.0);
            }
            let FluxScratch { ref mut export_cap, ref mut import_dem, ref mut kpc_cache, ref mut waterway_bonus, .. } = *scratch;
            let exp_buf = &mut export_cap[..capacity];
            let imp_buf = &mut import_dem[..capacity];
            let kpc_buf = &mut kpc_cache[..capacity];
            let ww_buf = &mut waterway_bonus[..capacity];

            kpc_buf.par_iter_mut().zip(ww_buf.par_iter_mut()).enumerate().with_min_len(256).for_each(|(i, (kpc_o, ww_o))| {
                let p = pop[i];
                if p <= 0.001 {
                    *kpc_o = 0.0;
                    *ww_o = 0.0;
                    return;
                }
                *kpc_o = ((capital[i] / p) as f64).max(0.0);
                let water_val = if !water.is_empty() { (water[i] as f64).max(0.0) } else { 0.0 };
                let area_scale = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
                    (cell_areas[i] as f64 / crate::constants::H3_RES4_REF_AREA_KM2).clamp(1.0e-4, 20.0)
                } else {
                    fallback_area_scale as f64
                };
                *ww_o = 0.35 + 0.65 * (water_val / (5.0 * area_scale)).tanh();
            });

            advect_commodity_zero_sum(
                capacity, food, pop, kpc_buf, ww_buf, &mut comm_flux,
                dt_days, annual_metabolic_gj * target_horizon_yr, 1.5, transfer_rate, 120.0, 1.0,
                exp_buf, imp_buf,
            );
            if !world.wood_resource.is_null() {
                let wood = std::slice::from_raw_parts_mut(world.wood_resource, capacity);
                advect_commodity_zero_sum(
                    capacity, wood, pop, kpc_buf, ww_buf, &mut comm_flux,
                    dt_days, 0.25 * target_horizon_yr, 1.8, transfer_rate * 0.6, 150.0, 15.0,
                    exp_buf, imp_buf,
                );
            }
            if !world.metal_resource.is_null() {
                let metal = std::slice::from_raw_parts_mut(world.metal_resource, capacity);
                advect_commodity_zero_sum(
                    capacity, metal, pop, kpc_buf, ww_buf, &mut comm_flux,
                    dt_days, 0.05 * target_horizon_yr, 1.8, transfer_rate * 0.6, 180.0, 20.0,
                    exp_buf, imp_buf,
                );
            }
            if !world.resource_coal.is_null() {
                let coal = std::slice::from_raw_parts_mut(world.resource_coal, capacity);
                advect_commodity_zero_sum(
                    capacity, coal, pop, kpc_buf, ww_buf, &mut comm_flux,
                    dt_days, 0.40 * target_horizon_yr, 1.8, transfer_rate * 0.7, 400.0, 24.0,
                    exp_buf, imp_buf,
                );
            }
            if !world.resource_oil.is_null() {
                let oil = std::slice::from_raw_parts_mut(world.resource_oil, capacity);
                advect_commodity_zero_sum(
                    capacity, oil, pop, kpc_buf, ww_buf, &mut comm_flux,
                    dt_days, 0.25 * target_horizon_yr, 1.8, transfer_rate * 0.7, 600.0, 42.0,
                    exp_buf, imp_buf,
                );
            }
            if !world.resource_gas.is_null() {
                let gas = std::slice::from_raw_parts_mut(world.resource_gas, capacity);
                advect_commodity_zero_sum(
                    capacity, gas, pop, kpc_buf, ww_buf, &mut comm_flux,
                    dt_days, 0.20 * target_horizon_yr, 1.8, transfer_rate * 0.7, 600.0, 50.0,
                    exp_buf, imp_buf,
                );
            }
        }
    });
}

#[allow(clippy::too_many_arguments)]
fn advect_commodity_zero_sum(
    capacity: usize,
    stock: &mut [f32],
    pop: &[f32],
    kpc_cache: &[f64],
    waterway_bonus: &[f64],
    comm_flux: &mut Option<&mut [f32]>,
    dt_days: f32,
    target_per_capita: f64,
    surplus_threshold_mult: f64,
    transfer_rate: f64,
    kpc_half_sat: f64,
    flux_weight: f64,
    export_cap: &mut [f32],
    import_dem: &mut [f32],
) {
    if transfer_rate <= 0.0 {
        return;
    }
    let inv_kpc_half_sat = 1.0 / kpc_half_sat;

    export_cap.par_iter_mut().zip(import_dem.par_iter_mut()).enumerate().with_min_len(256).for_each(|(i, (ec, id))| {
        let p = pop[i];
        if p <= 0.001 {
            *ec = 0.0;
            *id = 0.0;
            return;
        }
        let kpc = kpc_cache[i];
        let x = kpc * inv_kpc_half_sat;
        let ww = waterway_bonus[i];
        if kpc <= 0.0 || x * ww < 0.01 {
            *ec = 0.0;
            *id = 0.0;
            return;
        }
        let connectivity = x.tanh() * ww;
        if connectivity < 0.01 {
            *ec = 0.0;
            *id = 0.0;
            return;
        }
        let target_buffer = (p as f64) * target_per_capita;
        let s = (stock[i] as f64).max(0.0);
        *ec = ((s - surplus_threshold_mult * target_buffer).max(0.0) * transfer_rate * connectivity) as f32;
        *id = ((target_buffer - s).max(0.0) * connectivity) as f32;
    });

    // Deterministic left-to-right reduction for strict bitwise reproducibility
    let mut total_export_pool = 0.0_f64;
    let mut total_import_pool = 0.0_f64;
    for i in 0..capacity {
        total_export_pool += export_cap[i] as f64;
        total_import_pool += import_dem[i] as f64;
    }

    let matched_volume = total_export_pool.min(total_import_pool);
    if matched_volume > 1e-4 && total_export_pool > 1e-6 && total_import_pool > 1e-6 {
        let export_ratio = matched_volume / total_export_pool;
        let import_ratio = matched_volume / total_import_pool;
        let inv_dt_days = flux_weight / (dt_days as f64);
        match comm_flux {
            Some(ref mut cf) => {
                stock.par_iter_mut().zip(cf.par_iter_mut()).enumerate().with_min_len(256).for_each(|(i, (s, c))| {
                    let exp_c = export_cap[i];
                    if exp_c > 0.0 {
                        let shipped = (exp_c as f64 * export_ratio) as f32;
                        *s = (*s - shipped).max(0.0);
                        *c += (shipped as f64 * inv_dt_days) as f32;
                    }
                    let imp_d = import_dem[i];
                    if imp_d > 0.0 {
                        let received = (imp_d as f64 * import_ratio) as f32;
                        *s += received;
                        *c += (received as f64 * inv_dt_days) as f32;
                    }
                });
            }
            None => {
                stock.par_iter_mut().enumerate().with_min_len(256).for_each(|(i, s)| {
                    let exp_c = export_cap[i];
                    if exp_c > 0.0 {
                        let shipped = (exp_c as f64 * export_ratio) as f32;
                        *s = (*s - shipped).max(0.0);
                    }
                    let imp_d = import_dem[i];
                    if imp_d > 0.0 {
                        let received = (imp_d as f64 * import_ratio) as f32;
                        *s += received;
                    }
                });
            }
        }
    }
}

