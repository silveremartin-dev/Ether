use std::ffi::c_float;

/// C-ABI Multi-Taxon Allometric Biophysical Profile synchronized with Java `OrganismBiophysicalProfile`.
#[repr(C)]
#[derive(Clone, Copy, Debug)]
pub struct OrganismProfileRaw {
    pub basal_power_watts: f64,
    pub annual_metabolic_gj: f64,
    pub min_primiparity_years: f64,
    pub gestation_energy_gj: f64,
    pub lifespan_scale: f64,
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

    // Socio-Economic Observables (offset 200 reserved for C-ABI layout stability)
    pub lifespan: *mut c_float,
    pub fertility: *mut c_float,
    pub gini_index: *mut c_float,
    pub reserved_world_slot: *mut c_float,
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

    // Per-cell exact geodesic spherical area in km^2 (offset 320, total 328 bytes; Contract 3 LIM-04 closure)
    pub cell_area_km2: *mut c_float,
}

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
}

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

unsafe impl Send for WorldBufferRaw {}
unsafe impl Sync for WorldBufferRaw {}

/// High-Performance Demographic Agent Buffer (Cohorts SoA layout, 144 bytes C-ABI).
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
}

unsafe impl Send for AgentBufferRaw {}
unsafe impl Sync for AgentBufferRaw {}

/// 64-byte Cache-Line Aligned Bit-Packed Demographic Cohort Arena Unit.
#[repr(C, align(64))]
#[derive(Clone, Copy, Debug)]
pub struct AgentCohortPacked {
    pub hex_id: i32,
    pub generation: i16,
    pub flags_and_status: u16,
    pub mass: f32,
    pub energy: f32,
    pub sigma_cost: f32,
    pub reserved_slot: f32,
    pub age_years: f32,
    pub births: f32,
    pub deaths: f32,
    pub genetics_quantized: [u8; 4],
    pub culture_quantized: [u8; 4],
    pub padding: [u8; 20],
}

/// Pre-computed CSR Sparse Topology & Spherical Distance Look-Up Table (LUT).
#[repr(C)]
pub struct SparseTopologyLUT {
    pub num_cells: usize,
    pub neighbor_indices: *const i32,
    pub geodesic_distances: *const f32,
    pub coriolis_factors: *const f32,
    pub area_weights: *const f32,
}

/// 64-bit Bitset Ring-Buffer for 6-Directional Hexagonal Logistics & Flux Routing.
#[repr(C)]
#[derive(Clone, Copy, Debug, Default)]
pub struct TransportFluxBitset(pub u64);

impl TransportFluxBitset {
    #[inline(always)]
    pub fn is_active_direction(&self, dir: usize) -> bool {
        (self.0 & (1 << (dir & 0x7))) != 0
    }

    #[inline(always)]
    pub fn set_direction_active(&mut self, dir: usize, active: bool) {
        if active {
            self.0 |= 1 << (dir & 0x7);
        } else {
            self.0 &= !(1 << (dir & 0x7));
        }
    }

    #[inline(always)]
    pub fn get_flux_magnitude(&self, dir: usize) -> u8 {
        ((self.0 >> (6 + (dir * 8))) & 0xFF) as u8
    }

    #[inline(always)]
    pub fn set_flux_magnitude(&mut self, dir: usize, val: u8) {
        let shift = 6 + (dir * 8);
        self.0 = (self.0 & !(0xFF_u64 << shift)) | ((val as u64) << shift);
    }
}
