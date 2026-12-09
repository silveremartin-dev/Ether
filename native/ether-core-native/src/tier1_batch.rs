use crate::buffers::WorldBufferRaw;
use crate::environmental::{sigmoid, softmax, softmin};
use rayon::prelude::*;
use std::ffi::c_float;

/// C-ABI auxiliary descriptor for parallel Rust Tier 1 whole-buffer biophysical engines (64 bytes).
/// Bitmask (`enable_mask`):
/// - Bit 0 (1):  MaximumEntropyProductionEngine (Kleidon 2010, 2016)
/// - Bit 1 (2):  ManningStricklerHydrodynamicsEngine (Manning-Strickler open-channel flow)
/// - Bit 2 (4):  StreamPowerErosionEngine (Whipple & Tucker 1999)
/// - Bit 3 (8):  ThermohalineStommelAMOCEngine (Stommel 1961 spatial bipolar seesaw)
/// - Bit 4 (16): AlbedoClimateEngine (surface vegetation-albedo + stratospheric aerosol cooling)
#[repr(C)]
pub struct Tier1BatchBuffersRaw {
    pub latitudes: *const c_float,
    pub longitudes: *const c_float,
    pub baseline_temperature: *mut c_float,
    pub soil_organic_carbon: *mut c_float,
    pub amoc_north_shift_c: f64,
    pub amoc_south_shift_c: f64,
    pub aerosol_cooling_c: f64,
    pub enable_mask: i32,
    pub _pad: i32,
}

const SOLAR_CONSTANT_W_PER_M2: f64 = 1361.0;
const MEAN_NET_SOLAR_FLUX_W_M2: f64 = 240.0;
const LATENT_HEAT_VAPORIZATION_J_KG: f64 = 2.45e6;
const PSYCHROMETRIC_CONSTANT_HPA_K: f64 = 0.66;
const SECONDS_PER_JULIAN_YEAR: f64 = 31_557_600.0;

const MANNING_ROUGHNESS_N: f64 = 0.035;
const BASE_ERODIBILITY_K0: f64 = 0.0015;
const BIOMASS_ROOT_COHESION_REF: f64 = 250.0;
const LOWLAND_FLOODPLAIN_ELEV_MAX_M: f64 = 80.0;
const INV_HACK_EXP: f64 = 1.0 / 0.57;

#[inline(always)]
fn surface_solar_irradiance_w_m2(lat_deg: f64) -> f64 {
    let lat_rad = lat_deg.to_radians();
    SOLAR_CONSTANT_W_PER_M2 * 0.25 * 1.27 * lat_rad.cos().max(0.15) * 0.70
}

#[inline(always)]
fn equilibrium_precipitation_mm_yr(surface_temp_c: f64, net_rad_w_m2: f64) -> f64 {
    if net_rad_w_m2 <= 0.0 {
        return 0.0;
    }
    let t = surface_temp_c.clamp(-40.0, 50.0);
    let denom = t + 237.3;
    let delta = (4098.0 * 6.1078 * ((17.27 * t) / denom).exp()) / (denom * denom);
    let pt_fraction = delta / (delta + PSYCHROMETRIC_CONSTANT_HPA_K);
    let latent_heat_w_m2 = pt_fraction * net_rad_w_m2;
    (latent_heat_w_m2 / LATENT_HEAT_VAPORIZATION_J_KG) * SECONDS_PER_JULIAN_YEAR
}

#[inline(always)]
fn manning_discharge(width_m: f64, depth_m: f64, bed_slope: f64) -> f64 {
    if width_m <= 0.0 || depth_m <= 0.0 || bed_slope <= 0.0 {
        return 0.0;
    }
    let area = width_m * depth_m;
    let wetted_perimeter = width_m + 2.0 * depth_m;
    let rh = area / wetted_perimeter;
    let s = softmax(1.0e-5, bed_slope, 1.0e4);
    let rh_smooth = softmax(0.1, rh, 20.0);
    let v = (1.0 / MANNING_ROUGHNESS_N) * rh_smooth.powf(2.0 / 3.0) * s.sqrt();
    v * area
}

/// Executes enabled Tier 1 whole-buffer biophysical engines in parallel Rayon passes.
/// Mathematically identical to the corresponding Java Tier 1 engines.
pub unsafe fn process_tier1_batch(
    world: &mut WorldBufferRaw,
    t1: &mut Tier1BatchBuffersRaw,
    dt_years: f32,
) {
    let n = world.capacity;
    let mask = t1.enable_mask;
    if n == 0 || mask == 0 || dt_years <= 0.0 {
        return;
    }

    let dt_f64 = dt_years as f64;
    let fallback_area_scale = world.resolve_fallback_area_scale(1.0e-5);
    let fallback_area_km2 = fallback_area_scale * crate::constants::H3_RES4_REF_AREA_KM2;
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, n)
    } else {
        &[]
    };
    let h3_arr = if !world.h3_indexes.is_null() {
        std::slice::from_raw_parts(world.h3_indexes, n)
    } else {
        &[]
    };
    let biomes = if !world.biomes.is_null() {
        std::slice::from_raw_parts(world.biomes, n)
    } else {
        &[]
    };
    let lats = if !t1.latitudes.is_null() {
        std::slice::from_raw_parts(t1.latitudes, n)
    } else {
        &[]
    };
    let lngs = if !t1.longitudes.is_null() {
        std::slice::from_raw_parts(t1.longitudes, n)
    } else {
        &[]
    };

    // Bit 0: MaximumEntropyProductionEngine
    if (mask & 1) != 0 && !world.temperature.is_null() && !world.rainfall.is_null() {
        let temp_ro = std::slice::from_raw_parts(world.temperature, n);
        let rain_ptr = world.rainfall as usize;
        let relax_alpha = (0.05 * dt_f64).min(1.0);
        let one_minus_alpha = 1.0 - relax_alpha;

        (0..n).into_par_iter().with_min_len(512).for_each(|i| {
            let cur_rain = (*(rain_ptr as *const f32).add(i)) as f64;
            if cur_rain <= 0.0 {
                return;
            }
            let temp_c = temp_ro[i] as f64;
            let incident_solar = if !h3_arr.is_empty() && h3_arr[i] != 0 && !lats.is_empty() && !lats[i].is_nan() {
                surface_solar_irradiance_w_m2(lats[i] as f64)
            } else {
                MEAN_NET_SOLAR_FLUX_W_M2
            };
            let mep_rain = equilibrium_precipitation_mm_yr(temp_c, incident_solar * 0.55);
            let relaxed = cur_rain * one_minus_alpha + mep_rain * relax_alpha;
            *(rain_ptr as *mut f32).add(i) = relaxed.max(10.0) as f32;
        });
    }

    // Bit 1: ManningStricklerHydrodynamicsEngine
    if (mask & 2) != 0
        && !world.elevation.is_null()
        && !world.rainfall.is_null()
        && !world.water_resource.is_null()
    {
        let elev_ro = std::slice::from_raw_parts(world.elevation, n);
        let rain_ro = std::slice::from_raw_parts(world.rainfall, n);
        let water_ptr = world.water_resource as usize;
        let soc_ptr = t1.soil_organic_carbon as usize;

        // Pass 1: exact deterministic catchment runoff aggregation
        let mut total_catchment_runoff = 0.0_f64;
        let mut upstream_weight_sum = 0.0_f64;
        let mut lowland_weight_sum = 0.0_f64;
        for i in 0..n {
            if !biomes.is_empty() && biomes[i] <= 1 {
                continue;
            }
            let elev = elev_ro[i] as f64;
            if elev <= 0.0 {
                continue;
            }
            let hw = sigmoid(elev, 150.0, 50.0);
            total_catchment_runoff += (rain_ro[i] as f64) * 0.40 * hw;
            upstream_weight_sum += hw;
            lowland_weight_sum += 1.0 - hw;
        }
        let catchment_runoff_per_lowland = if upstream_weight_sum > 0.0 {
            total_catchment_runoff / lowland_weight_sum.max(1.0)
        } else {
            0.0
        };

        // Pass 2: parallel per-cell Manning-Strickler discharge & alluvial flooding
        (0..n).into_par_iter().with_min_len(512).for_each(|i| {
            if !biomes.is_empty() && biomes[i] <= 1 {
                return;
            }
            let elev = elev_ro[i] as f64;
            if elev < 0.0 {
                return;
            }
            let rainfall = rain_ro[i] as f64;
            let lowland_factor = 1.0 - sigmoid(elev, 120.0, 40.0);
            let effective_rain = rainfall + catchment_runoff_per_lowland * lowland_factor;
            let slope = 0.0004 + 0.025 * (elev.max(0.0) / 1800.0).tanh();
            let est_depth = softmax(0.5, (effective_rain / 1000.0) * 3.0, 4.0);
            let est_width = softmax(10.0, effective_rain.max(0.0).sqrt() * 2.5, 0.5);
            let discharge_q = manning_discharge(est_width, est_depth, slope);
            let overbank_gate = sigmoid(discharge_q, 50.0, 15.0) * lowland_factor;
            if overbank_gate > 0.01 {
                let area_scale = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
                    (cell_areas[i] as f64 / crate::constants::H3_RES4_REF_AREA_KM2).max(1.0e-5)
                } else {
                    fallback_area_scale.max(1.0e-5)
                };
                if soc_ptr != 0 {
                    let soc_deposit = 2.0 * (discharge_q * 0.002 * dt_f64).tanh() * overbank_gate;
                    let cur_soc = (*(soc_ptr as *const f32).add(i)) as f64;
                    *(soc_ptr as *mut f32).add(i) = (cur_soc + soc_deposit).min(120.0) as f32;
                }
                let alluvial_water = softmin(1000.0 * area_scale, discharge_q * 2.5 * area_scale * overbank_gate, 0.02);
                let cur_water = (*(water_ptr as *const f32).add(i)) as f64;
                if alluvial_water > cur_water {
                    *(water_ptr as *mut f32).add(i) = alluvial_water as f32;
                }
            }
        });
    }

    // Bit 2: StreamPowerErosionEngine
    if (mask & 4) != 0
        && !world.elevation.is_null()
        && !world.biomass_natural.is_null()
        && !world.biomass_agriculture.is_null()
        && !t1.soil_organic_carbon.is_null()
    {
        let dt_safe = dt_f64.clamp(0.0001, 10.0);
        let elev_ptr = world.elevation as usize;
        let soc_ptr = t1.soil_organic_carbon as usize;
        let bio_nat = std::slice::from_raw_parts(world.biomass_natural, n);
        let bio_agri = std::slice::from_raw_parts(world.biomass_agriculture, n);

        // Pass A: parallel stream power incision with deterministic chunk-free sum
        let (total_eroded, eroding_count) = (0..n)
            .into_par_iter()
            .with_min_len(512)
            .fold(
                || (0.0_f64, 0_usize),
                |(mut eroded_acc, mut cnt_acc), i| {
                    let elev = (*(elev_ptr as *const f32).add(i)) as f64;
                    if elev <= 0.0 || (!biomes.is_empty() && biomes[i] <= 1) {
                        return (eroded_acc, cnt_acc);
                    }
                    let nat_t = (bio_nat[i] as f64).max(0.0);
                    let agri_t = (bio_agri[i] as f64).max(0.0) * 1.0e-3;
                    let cell_area_km2 = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
                        (cell_areas[i] as f64).max(0.01)
                    } else {
                        fallback_area_km2.max(0.01)
                    };
                    let total_bio_density = (nat_t + agri_t) / cell_area_km2;
                    let slope = 0.005 + 0.145 * (elev.max(0.0) / 1800.0).tanh();
                    let river_len = (elev.sqrt() * 2.5).max(5.0);
                    let catchment_area = (river_len / 1.4).max(1.0).powf(INV_HACK_EXP);
                    let veg_factor = if total_bio_density <= 0.0 {
                        1.0
                    } else {
                        (-total_bio_density / BIOMASS_ROOT_COHESION_REF).exp().max(0.05)
                    };
                    let erosion_rate = BASE_ERODIBILITY_K0 * veg_factor * (catchment_area.max(1.0) * 0.001).sqrt() * slope.clamp(0.0005, 1.0);
                    let delta_elev = erosion_rate * dt_safe;
                    if delta_elev > 1.0e-6 {
                        *(elev_ptr as *mut f32).add(i) = (elev - delta_elev).max(0.0) as f32;
                        eroded_acc += delta_elev;
                        cnt_acc += 1;
                        // Heimsath et al. (1997) & Montgomery (2007): net topsoil SOC loss occurs only above ~0.1 mm/yr soil formation
                        let net_topsoil_loss_m = (delta_elev - 0.0001 * dt_safe).max(0.0);
                        if net_topsoil_loss_m > 0.0 {
                            let cur_soc = (*(soc_ptr as *const f32).add(i)) as f64;
                            let soc_loss = cur_soc * (1.0 - (-50.0 * net_topsoil_loss_m).exp());
                            *(soc_ptr as *mut f32).add(i) = (cur_soc - soc_loss).max(2.0) as f32;
                        }
                    }
                    (eroded_acc, cnt_acc)
                },
            )
            .reduce(|| (0.0_f64, 0_usize), |a, b| (a.0 + b.0, a.1 + b.1));

        // Pass B: conserved lowland alluvial silt deposition
        if total_eroded > 0.0 && eroding_count > 0 {
            let elev_ro = std::slice::from_raw_parts(world.elevation, n);
            let lowland_count: usize = (0..n)
                .into_par_iter()
                .with_min_len(512)
                .filter(|&i| {
                    let elev = elev_ro[i] as f64;
                    elev >= 0.0 && elev <= LOWLAND_FLOODPLAIN_ELEV_MAX_M && (biomes.is_empty() || biomes[i] > 1)
                })
                .count();
            if lowland_count > 0 {
                let deposit_budget = total_eroded / (lowland_count as f64);
                let silt_deposit_m = (0.003 * dt_safe).min(deposit_budget);
                let soc_replenishment = silt_deposit_m * 120.0;
                (0..n).into_par_iter().with_min_len(512).for_each(|i| {
                    let elev = (*(elev_ptr as *const f32).add(i)) as f64;
                    if elev < 0.0 || elev > LOWLAND_FLOODPLAIN_ELEV_MAX_M || (!biomes.is_empty() && biomes[i] <= 1) {
                        return;
                    }
                    *(elev_ptr as *mut f32).add(i) = (elev + silt_deposit_m) as f32;
                    let cur_soc = (*(soc_ptr as *const f32).add(i)) as f64;
                    *(soc_ptr as *mut f32).add(i) = (cur_soc + soc_replenishment).min(120.0) as f32;
                });
            }
        }
    }

    // Bit 3: ThermohalineStommelAMOCEngine (spatial bipolar seesaw)
    if (mask & 8) != 0 && !world.temperature.is_null() {
        let dt_safe = dt_f64.max(0.0001);
        let relax = 1.0 - (-dt_safe / 2.0).exp();
        let temp_ptr = world.temperature as usize;
        let base_ptr = t1.baseline_temperature as usize;
        let north_shift = t1.amoc_north_shift_c;
        let south_shift = t1.amoc_south_shift_c;

        (0..n).into_par_iter().with_min_len(512).for_each(|i| {
            let (lat, lng) = if !h3_arr.is_empty() && h3_arr[i] != 0 && !lats.is_empty() && !lats[i].is_nan() {
                (lats[i] as f64, if !lngs.is_empty() && !lngs[i].is_nan() { lngs[i] as f64 } else { 0.0 })
            } else {
                (0.0, 0.0)
            };

            let mut north_env = 0.0_f64;
            if lat >= 10.0 && lng >= -125.0 && lng <= 95.0 {
                let n_lat = sigmoid(lat, 40.0, 4.0) * (1.0 - sigmoid(lat, 75.0, 4.0));
                if n_lat > 1.0e-3 {
                    let n_lon = sigmoid(lng, -65.0, 8.0) * (1.0 - sigmoid(lng, 35.0, 8.0));
                    north_env = n_lat * n_lon;
                }
            }
            if north_env > 1.0e-3 {
                let cur_t = (*(temp_ptr as *const f32).add(i)) as f64;
                let base_t = if base_ptr != 0 {
                    let bt = *(base_ptr as *const f32).add(i);
                    if !bt.is_nan() { bt as f64 } else { cur_t }
                } else {
                    cur_t
                };
                let target_t = base_t + north_shift * north_env;
                *(temp_ptr as *mut f32).add(i) = (cur_t + (target_t - cur_t) * relax) as f32;
            } else if lat <= 10.0 && lng >= -140.0 && lng <= 110.0 {
                let s_lat = sigmoid(lat, -70.0, 5.0) * (1.0 - sigmoid(lat, -30.0, 5.0));
                if s_lat > 1.0e-3 {
                    let s_lon = sigmoid(lng, -60.0, 10.0) * (1.0 - sigmoid(lng, 30.0, 10.0));
                    let south_env = s_lat * s_lon;
                    if south_env > 1.0e-3 {
                        let cur_t = (*(temp_ptr as *const f32).add(i)) as f64;
                        let base_t = if base_ptr != 0 {
                            let bt = *(base_ptr as *const f32).add(i);
                            if !bt.is_nan() { bt as f64 } else { cur_t }
                        } else {
                            cur_t
                        };
                        let target_t = base_t + south_shift * south_env;
                        *(temp_ptr as *mut f32).add(i) = (cur_t + (target_t - cur_t) * relax) as f32;
                    }
                }
            }
        });
    }

    // Bit 4: AlbedoClimateEngine
    if (mask & 16) != 0
        && !world.elevation.is_null()
        && !world.rainfall.is_null()
        && !world.temperature.is_null()
        && !world.biomass_natural.is_null()
    {
        let dt_safe = dt_f64.max(0.0001);
        let relax = 1.0 - (-dt_safe / 2.0).exp();
        let elev_ro = std::slice::from_raw_parts(world.elevation, n);
        let rain_ro = std::slice::from_raw_parts(world.rainfall, n);
        let bio_nat_ro = std::slice::from_raw_parts(world.biomass_natural, n);
        let temp_ptr = world.temperature as usize;
        let base_ptr = t1.baseline_temperature as usize;
        let aerosol_cooling = t1.aerosol_cooling_c;

        (0..n).into_par_iter().with_min_len(512).for_each(|i| {
            if elev_ro[i] <= 0.0 || (!biomes.is_empty() && biomes[i] <= 1) {
                return;
            }
            let bio_nat = bio_nat_ro[i] as f64;
            let area_scale = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
                (cell_areas[i] as f64 / crate::constants::H3_RES4_REF_AREA_KM2).max(1.0e-5)
            } else {
                fallback_area_scale.max(1.0e-5)
            };
            let rain = rain_ro[i] as f64;
            let arid_w = 1.0 - sigmoid(rain, 250.0, 80.0);
            let veg_albedo = (0.25 - 0.10 * (bio_nat / (500.0 * area_scale)).tanh()).max(0.12);
            let albedo = arid_w * 0.35 + (1.0 - arid_w) * veg_albedo;
            let cur_t = (*(temp_ptr as *const f32).add(i)) as f64;
            let base_t = if base_ptr != 0 {
                let bt_slot = (base_ptr as *mut f32).add(i);
                if (*bt_slot).is_nan() {
                    *bt_slot = cur_t as f32;
                    cur_t
                } else {
                    *bt_slot as f64
                }
            } else {
                cur_t
            };
            let target_t = base_t + (0.30 - albedo) * 6.0 + aerosol_cooling;
            let updated_t = cur_t + (target_t - cur_t) * relax;
            *(temp_ptr as *mut f32).add(i) = updated_t.clamp(-250.0, 600.0) as f32;
        });
    }
}
