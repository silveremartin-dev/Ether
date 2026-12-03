use crate::buffers::{TransportFluxBitset, WorldBufferRaw};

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

    const H3_AVG_AREA_KM2: [f64; 16] = [
        4_357_449.416078381, 609_788.441794133, 86_801.780398997, 12_393.434655088,
        1_770.347654491, 252.903858182, 36.129062164, 5.161293360,
        0.737327598, 0.105332513, 0.015047502, 0.002149643,
        0.000307092, 0.000043870, 0.000006267, 0.000000895,
    ];
    let mut fallback_area_scale = 1.0_f32;
    if !world.h3_indexes.is_null() {
        let first_h3 = *world.h3_indexes as u64;
        if first_h3 != 0 {
            let res = ((first_h3 >> 52) & 0xF) as usize;
            if res <= 15 {
                fallback_area_scale = ((H3_AVG_AREA_KM2[res] / 1770.49).clamp(1.0e-4, 20.0)) as f32;
            }
        }
    }
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, capacity)
    } else {
        &[]
    };
    let area_scale_at = |idx: usize| -> f32 {
        if idx < cell_areas.len() && cell_areas[idx].is_finite() && cell_areas[idx] > 0.0 {
            ((cell_areas[idx] as f64 / 1770.49).clamp(1.0e-4, 20.0)) as f32
        } else {
            fallback_area_scale
        }
    };

    // 1. Vectorized Price calculation (per-cell area-scaled regularization for Contract 3 invariance)
    for i in 0..capacity {
        let a_i = area_scale_at(i);
        prices[i] = (pop[i] + a_i) / (food[i] + a_i);
    }

    let mut delta_food = vec![0.0_f32; capacity];
    let base_conductivity: f32 = 0.05;
    let dt_days = (if dt_seconds > 1000.0 { dt_seconds / crate::constants::SECONDS_PER_DAY } else { dt_seconds }).max(0.0001);
    if let Some(ref mut cf) = comm_flux {
        for v in cf.iter_mut() {
            *v = 0.0;
        }
    }

    // 2. Symmetric edge flux with direction bitset caching (6 * 0.15 = 0.90 <= 1.0 guarantees exact mass conservation)
    for i in 0..capacity {
        let p_a = prices[i];
        let h_a = elev[i];
        let food_a = food[i];
        let mut flux_bitset = TransportFluxBitset::default();

        for j in 0..6 {
            let n_idx = neighbors[i * 6 + j];
            if n_idx == -1 || i >= (n_idx as usize) { continue; }
            let n = n_idx as usize;

            let p_b = prices[n];
            let h_b = elev[n];
            let food_b = food[n];

            let gradient = p_b - p_a;
            let friction = 1.0 + (h_b - h_a).abs() * 0.1;
            let inv_sqrt_area = 1.0_f32 / area_scale_at(i).max(1.0e-4).sqrt();
            let conductivity = (base_conductivity * inv_sqrt_area) / friction;

            let raw_flux = gradient * conductivity * dt_days;

            let max_transfer_a = if food_a > 0.0 { food_a * 0.15 } else { 0.0 };
            let max_transfer_b = if food_b > 0.0 { food_b * 0.15 } else { 0.0 };

            let flux = raw_flux.clamp(-max_transfer_b, max_transfer_a);

            if flux.abs() > 1e-6 {
                flux_bitset.set_direction_active(j, true);
                let quantized_mag = (flux.abs().min(255.0)) as u8;
                flux_bitset.set_flux_magnitude(j, quantized_mag);
            }

            delta_food[i] -= flux;
            delta_food[n] += flux;

            if let Some(ref mut cf) = comm_flux {
                let daily_flux_rate = flux.abs() / dt_days;
                cf[i] += daily_flux_rate;
                cf[n] += daily_flux_rate;
            }
        }
    }

    for i in 0..capacity {
        food[i] = (food[i] + delta_food[i]).max(0.0);
    }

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
        let mut export_cap = vec![0.0_f32; capacity];
        let mut import_dem = vec![0.0_f32; capacity];

        let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
            capacity, food, pop, capital, water, &mut comm_flux,
            dt_days, area_scale as f64, annual_metabolic_gj * target_horizon_yr, 1.5, transfer_rate, 120.0, 1.0,
            &mut export_cap, &mut import_dem,
        );
        if !world.wood_resource.is_null() {
            let wood = std::slice::from_raw_parts_mut(world.wood_resource, capacity);
            let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
                capacity, wood, pop, capital, water, &mut comm_flux,
                dt_days, area_scale as f64, 0.25 * target_horizon_yr, 1.8, transfer_rate * 0.6, 150.0, 15.0,
                &mut export_cap, &mut import_dem,
            );
        }
        if !world.metal_resource.is_null() {
            let metal = std::slice::from_raw_parts_mut(world.metal_resource, capacity);
            let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
                capacity, metal, pop, capital, water, &mut comm_flux,
                dt_days, area_scale as f64, 0.05 * target_horizon_yr, 1.8, transfer_rate * 0.6, 180.0, 20.0,
                &mut export_cap, &mut import_dem,
            );
        }
        if !world.resource_coal.is_null() {
            let coal = std::slice::from_raw_parts_mut(world.resource_coal, capacity);
            let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
                capacity, coal, pop, capital, water, &mut comm_flux,
                dt_days, area_scale as f64, 0.40 * target_horizon_yr, 1.8, transfer_rate * 0.7, 400.0, 24.0,
                &mut export_cap, &mut import_dem,
            );
        }
        if !world.resource_oil.is_null() {
            let oil = std::slice::from_raw_parts_mut(world.resource_oil, capacity);
            let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
                capacity, oil, pop, capital, water, &mut comm_flux,
                dt_days, area_scale as f64, 0.25 * target_horizon_yr, 1.8, transfer_rate * 0.7, 600.0, 42.0,
                &mut export_cap, &mut import_dem,
            );
        }
        if !world.resource_gas.is_null() {
            let gas = std::slice::from_raw_parts_mut(world.resource_gas, capacity);
            let area_scale = fallback_area_scale;
        advect_commodity_zero_sum(
                capacity, gas, pop, capital, water, &mut comm_flux,
                dt_days, area_scale as f64, 0.20 * target_horizon_yr, 1.8, transfer_rate * 0.7, 600.0, 50.0,
                &mut export_cap, &mut import_dem,
            );
        }
    }
}

#[allow(clippy::too_many_arguments)]
fn advect_commodity_zero_sum(
    capacity: usize,
    stock: &mut [f32],
    pop: &[f32],
    capital: &[f32],
    water: &[f32],
    comm_flux: &mut Option<&mut [f32]>,
    dt_days: f32,
    area_scale: f64,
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
    let mut total_export_pool = 0.0_f64;
    let mut total_import_pool = 0.0_f64;

    for i in 0..capacity {
        let p = pop[i];
        if p <= 0.001 {
            export_cap[i] = 0.0;
            import_dem[i] = 0.0;
            continue;
        }
        let kpc = ((capital[i] / p) as f64).max(0.0);
        let water_val = if !water.is_empty() { (water[i] as f64).max(0.0) } else { 0.0 };
        let waterway_bonus = 0.35 + 0.65 * (water_val / (5.0 * area_scale)).tanh();
        let connectivity = (kpc / kpc_half_sat).tanh() * waterway_bonus;
        if connectivity < 0.01 {
            export_cap[i] = 0.0;
            import_dem[i] = 0.0;
            continue;
        }
        let target_buffer = (p as f64) * target_per_capita;
        let s = (stock[i] as f64).max(0.0);
        let exp_c = (s - surplus_threshold_mult * target_buffer).max(0.0) * transfer_rate * connectivity;
        let imp_d = (target_buffer - s).max(0.0) * connectivity;
        export_cap[i] = exp_c as f32;
        import_dem[i] = imp_d as f32;
        total_export_pool += exp_c;
        total_import_pool += imp_d;
    }

    let matched_volume = total_export_pool.min(total_import_pool);
    if matched_volume > 1e-4 && total_export_pool > 1e-6 && total_import_pool > 1e-6 {
        let export_ratio = matched_volume / total_export_pool;
        let import_ratio = matched_volume / total_import_pool;
        for i in 0..capacity {
            let exp_c = export_cap[i];
            if exp_c > 0.0 {
                let shipped = (exp_c as f64 * export_ratio) as f32;
                stock[i] = (stock[i] - shipped).max(0.0);
                if let Some(ref mut cf) = comm_flux {
                    cf[i] += ((shipped as f64 * flux_weight) / (dt_days as f64)) as f32;
                }
            }
            let imp_d = import_dem[i];
            if imp_d > 0.0 {
                let received = (imp_d as f64 * import_ratio) as f32;
                stock[i] += received;
                if let Some(ref mut cf) = comm_flux {
                    cf[i] += ((received as f64 * flux_weight) / (dt_days as f64)) as f32;
                }
            }
        }
    }
}

