use std::ffi::c_float;

/// C-ABI Multi-Taxon Allometric Biophysical Profile synchronized with Java `OrganismBiophysicalProfile` (64 bytes).
#[repr(C)]
#[derive(Clone, Copy, Debug)]
pub struct OrganismProfileRaw {
    pub basal_power_watts: f64,
    pub annual_metabolic_gj: f64,
    pub min_primiparity_years: f64,
    pub gestation_energy_gj: f64,
    pub lifespan_scale: f64,
    pub adult_body_mass_kg: f64,
    pub basal_info_bits: f64,
    pub mean_kin_relatedness: f64,
}

/// Zero-Copy Data-Oriented World Grid Buffer (AOSOA/SoA layout).
/// Strictly aligned to `NativeWorldArena` (320 bytes, AGENTS.md §10.1: zero technology state).
#[repr(C)]
pub struct WorldBufferRaw {
    pub capacity: usize,

    // Mapping & Topology (6 neighbor indexes per hexagon)
    pub h3_indexes: *mut i64,
    pub neighbor_indexes: *mut i32, // Flattened [capacity * 6]

    // Terrain & Climate
    pub elevation: *mut c_float,
    pub temperature: *mut c_float,
    pub rainfall: *mut c_float,
    pub biomes: *mut u8,

    // Resources
    pub food_resource: *mut c_float,
    pub water_resource: *mut c_float,
    pub wood_resource: *mut c_float,
    pub metal_resource: *mut c_float,
    pub clay_resource: *mut c_float,

    // Biomass
    pub human_population: *mut c_float,
    pub biomass_livestock: *mut c_float,
    pub biomass_fish: *mut c_float,
    pub biomass_agriculture: *mut c_float,
    pub biomass_natural: *mut c_float,

    // Energy
    pub energy_wind: *mut c_float,
    pub energy_solar: *mut c_float,
    pub energy_fire: *mut c_float,
    pub energy_slaves: *mut c_float,
    pub energy_food_consumed: *mut c_float,

    // Socio-Economic Observables (offset 200: non-rival information_bits for Omran/Boserup parity)
    pub lifespan: *mut c_float,
    pub fertility: *mut c_float,
    pub gini_index: *mut c_float,
    pub information_bits: *mut c_float,
    pub resource_capital: *mut c_float,

    // Logistics & Institutions
    pub flux_pressure: *mut c_float,
    pub local_price: *mut c_float,
    pub storage: *mut c_float,
    pub institutional_complexity: *mut c_float,

    // Extended Geological, Pedological & Logistics Rasters (Point 8)
    pub resource_coal: *mut c_float,
    pub resource_oil: *mut c_float,
    pub resource_gas: *mut c_float,
    pub resource_uranium: *mut c_float,
    pub freshwater_aquifer: *mut c_float,
    pub soil_depth: *mut c_float,
    pub soil_organic_carbon: *mut c_float,
    pub commercial_flux_volume: *mut c_float,

    // Multi-taxon organism profile (offset 312)
    pub organism_profile: *const OrganismProfileRaw,

    // Per-cell exact geodesic spherical area in km^2 (offset 320; Contract 3 LIM-04 closure)
    pub cell_area_km2: *mut c_float,

    // Canonical O(1) log-space non-rival information L_i = ln(1 + I_i / I_0) [nats] (offset 328)
    pub information_bits_log: *mut c_float,

    // Anisotropic transport conductance G_ij (6 * capacity floats, offset 336) & adult human capital h_i [yr] (offset 344, total 352 bytes)
    pub edge_conductance: *mut c_float,
    pub human_capital: *mut c_float,
}

/// Ether v2 Extended Physical State Buffer (C-ABI aligned, passed alongside `WorldBufferRaw`).
/// Holds static geophysics, reversible allocation simplex, bi-class capital, and direct flux observables.
#[repr(C)]
pub struct WorldBufferV2ExtRaw {
    pub capacity: usize,
    pub river_discharge: *mut c_float,
    pub terrain_ruggedness: *mut c_float,
    pub coastal_shelter: *mut c_float,
    pub soil_fertility: *mut c_float,
    pub wild_flora_potential: *mut c_float,
    pub wild_fauna_potential: *mut c_float,
    pub prevailing_wind_u: *mut c_float,
    pub prevailing_wind_v: *mut c_float,
    pub coal_outcrop_fraction: *mut c_float,
    pub seasonal_appropriability: *mut c_float,
    pub climatic_volatility: *mut c_float,
    pub theta_forage: *mut c_float,
    pub theta_pastoral: *mut c_float,
    pub theta_agri: *mut c_float,
    pub theta_extract: *mut c_float,
    pub theta_craft: *mut c_float,
    pub capital_structural: *mut c_float,
    pub capital_converter: *mut c_float,
    pub converter_power_density: *mut c_float,
    pub human_capital: *mut c_float,
    pub useful_work_flux: *mut c_float,
    pub entropy_production_rate: *mut c_float,
    pub net_eroi: *mut c_float,
    pub real_wage_basket: *mut c_float,
    pub polity_id: *mut i32,
    pub edge_conductance: *mut c_float,
    pub global_co2_ppm: f64,
    pub dynamic_sea_level_m: f64,
    pub global_climatic_volatility: f64,
    pub african_monsoon_index: f64,
}

unsafe impl Send for WorldBufferV2ExtRaw {}
unsafe impl Sync for WorldBufferV2ExtRaw {}

impl WorldBufferRaw {
    /// Resolves exact per-cell geodesic surface area in km^2 from `cell_area_km2[i]`,
    /// falling back to `fallback_area_km2` if the FFI pointer is null or uninitialized (<= 0).
    #[inline(always)]
    pub unsafe fn resolve_cell_area_km2(&self, i: usize, fallback_area_km2: f64) -> f64 {
        if !self.cell_area_km2.is_null() && i < self.capacity {
            let a = (*self.cell_area_km2.add(i)) as f64;
            if a.is_finite() && a > 0.0 {
                return a;
            }
        }
        fallback_area_km2
    }

    /// Resolves per-cell area scale relative to H3 Res 4 reference area (1770.49 km^2).
    #[inline(always)]
    pub unsafe fn resolve_area_scale(&self, i: usize, fallback_scale: f64) -> f64 {
        if !self.cell_area_km2.is_null() && i < self.capacity {
            let a = (*self.cell_area_km2.add(i)) as f64;
            if a.is_finite() && a > 0.0 {
                return (a / 1770.49).clamp(1.0e-5, 20.0);
            }
        }
        fallback_scale
    }

    /// Resolves fallback H3 resolution-based area scale relative to Res 4 (1770.49 km^2).
    #[inline(always)]
    pub unsafe fn resolve_fallback_area_scale(&self, min_scale: f64) -> f64 {
        if !self.h3_indexes.is_null() && self.capacity > 0 {
            let first_h3 = *self.h3_indexes as u64;
            if first_h3 != 0 {
                let res = ((first_h3 >> 52) & 0xF) as usize;
                if res <= 15 {
                    return (crate::constants::H3_AVG_AREA_KM2[res] / crate::constants::H3_RES4_REF_AREA_KM2)
                        .clamp(min_scale, 20.0);
                }
            }
        }
        1.0
    }
}

unsafe impl Send for WorldBufferRaw {}
unsafe impl Sync for WorldBufferRaw {}

/// Canonical Homo sapiens basal metabolic power (4.24 * 65^0.75 W, Kleiber-Brown MTE).
pub const HOMO_SAPIENS_BASAL_W: f64 = 97.0623661272884;

/// Shared C^infty Smil exosomatic per-capita power law [W/person], single source of truth
/// across `urban.rs` and `operators.rs` (matches `WorldBufferComponentAdapter.computeCellPowerWattsPerCapita`).
#[inline(always)]
#[allow(clippy::too_many_arguments)]
pub(crate) fn compute_cell_power_watts_per_capita(
    profile_basal_w: f64,
    pi_k: f64,
    nat_t: f64,
    wood_t: f64,
    live_per_cap_t: f64,
    active_fire_w: f64,
    explicit_wind_solar_w: f64,
) -> f64 {
    let power_scale = profile_basal_w / HOMO_SAPIENS_BASAL_W;
    let wood_biomass_kg = (nat_t.max(0.0) + wood_t.max(0.0)) * 1000.0;
    let wood_thermal_w = (212.0 * power_scale) * ((wood_biomass_kg + 50.0) / 50.0).tanh();
    let draft_animal_w = (65.0 * power_scale)
        * (live_per_cap_t / 0.25).tanh()
        * crate::environmental::sigmoid(pi_k, 0.384615, 0.184615);
    let draft_tool_w = (25.0 * power_scale)
        * (crate::environmental::softplus(pi_k - 1.230769, 3.25) / 2.769231).tanh();
    let organic_exosomatic_w = wood_thermal_w
        + draft_animal_w
        + draft_tool_w
        + (25.0 * power_scale)
            * (crate::environmental::softplus(pi_k - 4.923077, 3.25) / 6.461538).tanh();
    let total_exosomatic_thermal_mech_w =
        crate::environmental::softmax(active_fire_w, organic_exosomatic_w, 0.05);
    profile_basal_w + 39.0 * power_scale + total_exosomatic_thermal_mech_w + explicit_wind_solar_w
}

/// High-Performance Demographic Agent Buffer (Cohorts SoA layout, 152 bytes C-ABI).
#[repr(C)]
pub struct AgentBufferRaw {
    pub capacity: usize,

    pub hex_ids: *mut i32,
    pub h3_indexes: *mut i64,

    pub mass: *mut c_float,
    pub energy: *mut c_float,
    pub sigma_cost: *mut c_float,
    pub perceived_imr: *mut c_float,
    pub age: *mut c_float,
    pub births: *mut c_float,
    pub deaths: *mut c_float,
    pub generation_count: *mut i32,

    // Multi-dimensional Genetic (4) & Cultural (9..32) Tensors
    pub genetics: *mut c_float,
    pub culture: *mut c_float,
    pub culture_dims: usize,

    // 4-Stage Leslie Age-Class Fractions [0-14, 15-44, 45-64, 65+] (offsets 112..136)
    pub age_stage_0_14: *mut c_float,
    pub age_stage_15_44: *mut c_float,
    pub age_stage_45_64: *mut c_float,
    pub age_stage_65_plus: *mut c_float,

    // Active cohort high-water mark <= capacity (offset 144); 0 falls back to full capacity
    pub active_slot_limit: usize,
}

unsafe impl Send for AgentBufferRaw {}
unsafe impl Sync for AgentBufferRaw {}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_per_cell_spherical_area_resolution_and_fallback() {
        let mut areas: [f32; 3] = [1770.49, 495.0, 0.0]; // Earth Res 4, Mars-scaled Res 4 (~0.28x), uninitialized (0 -> fallback)
        let mut buf: WorldBufferRaw = unsafe { std::mem::zeroed() };
        buf.capacity = 3;
        buf.cell_area_km2 = areas.as_mut_ptr();

        unsafe {
            assert!((buf.resolve_cell_area_km2(0, 100.0) - 1770.49).abs() < 1e-3);
            assert!((buf.resolve_area_scale(0, 0.5) - 1.0).abs() < 1e-5);

            // Off-Earth / polar distorted cell uses exact per-cell area rather than global Earth table
            assert!((buf.resolve_cell_area_km2(1, 1770.49) - 495.0).abs() < 1e-3);
            assert!((buf.resolve_area_scale(1, 1.0) - (495.0 / 1770.49)).abs() < 1e-5);

            // Uninitialized cell (0.0) falls back cleanly to fallback_area_km2 / fallback_scale
            assert!((buf.resolve_cell_area_km2(2, 252.9) - 252.9).abs() < 1e-5);
            assert!((buf.resolve_area_scale(2, 0.1428) - 0.1428).abs() < 1e-5);

            // Null pointer falls back cleanly
            buf.cell_area_km2 = std::ptr::null_mut();
            assert!((buf.resolve_cell_area_km2(0, 36.13) - 36.13).abs() < 1e-5);
            assert!((buf.resolve_area_scale(0, 0.0204) - 0.0204).abs() < 1e-5);
        }
    }
}
