use crate::buffers::WorldBufferRaw;
use rayon::prelude::*;
use std::cell::RefCell;
use std::ffi::c_float;

/// C-ABI extension struct supplying Stratum 2 orthogonal ecological/sanitation tensors & organism parameters
/// without altering the 328-byte `WorldBufferRaw` FFI layout.
#[repr(C)]
pub struct Stratum2BuffersRaw {
    pub information_bits: *mut c_float,
    pub metal_extraction_flux: *mut c_float,
    pub pollution_level: *mut c_float,
    pub adult_body_mass_kg: f64,
    pub basal_info_bits: f64,
    pub cultural_copy_fidelity: f64,
    pub mean_kin_relatedness: f64,
    pub basal_locomotion_km_per_day: f64,
    /// Bitmask of enabled Stratum 2 operators:
    /// bit 4 (16) = CollectiveEcologyAndSanitationOperator.
    pub enable_mask: u32,
}

unsafe impl Send for Stratum2BuffersRaw {}
unsafe impl Sync for Stratum2BuffersRaw {}

#[inline(always)]
fn sigmoid(x: f64, center: f64, scale: f64) -> f64 {
    let z = ((x - center) / scale.max(1.0e-12)).clamp(-60.0, 60.0);
    1.0 / (1.0 + (-z).exp())
}

#[derive(Default)]
struct Stratum2Scratch {
    pop_snap: Vec<f32>,
    pol_snap: Vec<f32>,
}

thread_local! {
    static STRATUM2_SCRATCH: RefCell<Stratum2Scratch> = RefCell::new(Stratum2Scratch::default());
}

/// Executes the orthogonal Stratum 2 Collective Ecology & Sanitation operator in parallel across all H3 cells
/// with exact mathematical parity to `CollectiveEcologyAndSanitationOperator.java`.
///
/// Models strictly processes orthogonal to the Six Coupled Laws (zero forest or baseline crowding duplication):
/// Wiener cybernetic pollution abatement, Jacobsen-Adams arid evaporative salinization, Colborn ecotoxicology,
/// Balcan corridor contagion, Oke urban heat island, Boserup hydrological retention, and IPCC coastal inundation.
pub fn process_stratum2_operators(
    world: &mut WorldBufferRaw,
    s2: &mut Stratum2BuffersRaw,
    dt_years: f32,
) {
    let n = world.capacity;
    let dt = dt_years as f64;
    if n == 0 || dt <= 0.0 || (s2.enable_mask & 16) == 0 || world.human_population.is_null() {
        return;
    }

    let body_mass_kg = s2.adult_body_mass_kg.max(1.0e-9);
    let basal_bits = s2.basal_info_bits.max(1.0);

    STRATUM2_SCRATCH.with(|cell| {
        let mut sc = cell.borrow_mut();
        sc.pop_snap.clear();
        unsafe {
            sc.pop_snap.extend_from_slice(std::slice::from_raw_parts(world.human_population, n));
        }
        sc.pol_snap.clear();
        if !s2.pollution_level.is_null() {
            unsafe {
                sc.pol_snap.extend_from_slice(std::slice::from_raw_parts(s2.pollution_level, n));
            }
        } else {
            sc.pol_snap.resize(n, 0.0);
        }
        let Stratum2Scratch { pop_snap, pol_snap } = &mut *sc;
        let pop_snap: &[f32] = pop_snap;
        let pol_snap: &[f32] = pol_snap;

        let world_addr = world as *const WorldBufferRaw as usize;
        let s2_addr = s2 as *const Stratum2BuffersRaw as usize;

        (0..n).into_par_iter().for_each(|i| {
            let w = unsafe { &*(world_addr as *const WorldBufferRaw) };
            let s2_ref = unsafe { &*(s2_addr as *const Stratum2BuffersRaw) };
            let pop = pop_snap[i].max(0.0) as f64;
            if pop <= 0.001 {
                return;
            }

            let cap = unsafe {
                if !w.resource_capital.is_null() {
                    (*w.resource_capital.add(i)).max(0.0) as f64
                } else {
                    0.0
                }
            };
            let cell_area_km2 = unsafe { w.resolve_cell_area_km2(i, crate::constants::H3_RES4_REF_AREA_KM2) };
            let pop_density_km2 = pop / cell_area_km2;
            let pi_k = cap / (pop * body_mass_kg);
            let log_pi_i = unsafe {
                if !w.information_bits_log.is_null() && (*w.information_bits_log.add(i)) > 0.0 {
                    (*w.information_bits_log.add(i)) as f64
                } else if !s2_ref.information_bits.is_null() {
                    let info_cur = (*s2_ref.information_bits.add(i)).max(0.0) as f64;
                    (1.0 + info_cur / basal_bits).ln()
                } else {
                    0.0
                }
            };
            let pol_cur = pol_snap[i].max(0.0) as f64;
            let elev_m = unsafe { if !w.elevation.is_null() { (*w.elevation.add(i)) as f64 } else { 50.0 } };
            let temp_c = unsafe { if !w.temperature.is_null() { (*w.temperature.add(i)) as f64 } else { 15.0 } };
            let precip_mm = unsafe { if !w.rainfall.is_null() { (*w.rainfall.add(i)) as f64 } else { 800.0 } };
            let comm_flux = unsafe {
                if !w.commercial_flux_volume.is_null() {
                    (*w.commercial_flux_volume.add(i)).max(0.0) as f64
                } else {
                    0.0
                }
            };
            let bio_agr_kg = unsafe {
                if !w.biomass_agriculture.is_null() {
                    (*w.biomass_agriculture.add(i)).max(0.0) as f64
                } else {
                    0.0
                }
            };
            let bio_agr_t = bio_agr_kg * 1.0e-3;

            let mut d_pol: f32 = 0.0;
            let mut d_bio_agr: f32 = 0.0;
            let mut d_water: f32 = 0.0;
            let mut d_cap: f32 = 0.0;
            let mut d_pop: f32 = 0.0;

            // 1. Wiener (1948) cybernetic negative-feedback pollution abatement in high-information societies
            if pol_cur > 1.0 && !s2_ref.information_bits.is_null() {
                let reg_cap = sigmoid(log_pi_i, 5.0, 1.0) * sigmoid(pi_k, 15.0, 5.0);
                if reg_cap > 0.01 {
                    d_pol -= (pol_cur * (1.0 - (-0.08 * reg_cap * dt).exp())) as f32;
                }
            }

            // 2. Jacobsen & Adams (1958) arid evaporative soil salinization under intensive cultivation
            if bio_agr_t > 1.0 && temp_c > 18.0 && precip_mm < 400.0 {
                let aridity = sigmoid(temp_c, 20.0, 3.0) * sigmoid(350.0 - precip_mm, 50.0, 40.0);
                let drain_mit = 1.0 - 0.65 * sigmoid(pi_k, 25.0, 8.0);
                d_bio_agr -= (bio_agr_kg * (1.0 - (-0.008 * aridity * drain_mit * dt).exp())) as f32;
            }

            // 3. Colborn (1996) ecotoxicology + Balcan (2009) corridor contagion
            let crowding = sigmoid(pop_density_km2, 250.0, 80.0);
            let sanit = sigmoid(pi_k, 18.0, 6.0);
            let ecotox = 0.003 * sigmoid(pol_cur, 60.0, 20.0);
            let mut corridor = 0.0;
            if comm_flux > 1.0 && crowding > 0.05 && !w.neighbor_indexes.is_null() {
                let mut nb_pol_stress = 0.0;
                let mut nb_valid = 0usize;
                let nb_base = i * 6;
                for k in 0..6 {
                    let nb = unsafe { *w.neighbor_indexes.add(nb_base + k) };
                    if nb >= 0 && (nb as usize) < n {
                        let nb_u = nb as usize;
                        if pop_snap[nb_u] > 1.0 {
                            nb_pol_stress += (pol_snap[nb_u].max(0.0) as f64 / 100.0).min(1.0);
                            nb_valid += 1;
                        }
                    }
                }
                if nb_valid > 0 {
                    corridor = 0.0015
                        * crowding
                        * (1.0 - 0.80 * sanit)
                        * (comm_flux / 500.0).tanh()
                        * (nb_pol_stress / nb_valid as f64);
                }
            }

            // 4. Oke (1982) urban heat island load at extreme built density
            if pop_density_km2 > 500.0 && pi_k > 5.0 {
                d_pol += (0.002 * (1.0 + pop_density_km2 * 0.01).log10() * sigmoid(pi_k, 10.0, 4.0) * dt) as f32;
            }

            // 5. Boserup (1965) density-driven hydrological retention (Lavoisier-conserving aquifer-to-surface diversion)
            let niche = sigmoid(pop_density_km2, 25.0, 12.0) * sigmoid(pi_k, 0.35, 0.15);
            let aq = unsafe {
                if !w.freshwater_aquifer.is_null() {
                    (*w.freshwater_aquifer.add(i)).max(0.0) as f64
                } else {
                    0.0
                }
            };
            if niche > 0.02 && aq > 10.0 && precip_mm > 300.0 {
                let transfer = (aq * 0.005 * dt).min(aq * 0.002 * niche * dt);
                unsafe {
                    if !w.freshwater_aquifer.is_null() {
                        let p = w.freshwater_aquifer.add(i);
                        *p = (*p - transfer as f32).max(0.0);
                    }
                }
                d_water += transfer as f32;
            }

            // 6. IPCC coastal inundation / marine submersion physical exposure
            if elev_m > 0.0 && elev_m < 5.0 && temp_c > 16.0 {
                let flood = (1.0 - elev_m / 5.0) * sigmoid(temp_c, 17.0, 2.5);
                let dike = sigmoid(pi_k, 20.0, 6.0);
                let drag = 0.004 * flood * (1.0 - 0.85 * dike);
                d_cap -= (cap * (1.0 - (-drag * dt).exp())) as f32;
            }

            let tot_mort = ecotox + corridor;
            if tot_mort > 1.0e-6 {
                d_pop -= (pop * (1.0 - (-tot_mort * dt).exp())) as f32;
            }

            unsafe {
                if !s2_ref.pollution_level.is_null() && d_pol != 0.0 {
                    let p = s2_ref.pollution_level.add(i);
                    *p = (*p + d_pol).max(0.0);
                }
                if !w.biomass_agriculture.is_null() && d_bio_agr != 0.0 {
                    let p = w.biomass_agriculture.add(i);
                    *p = (*p + d_bio_agr).max(0.0);
                }
                if !w.water_resource.is_null() && d_water != 0.0 {
                    let p = w.water_resource.add(i);
                    *p = (*p + d_water).max(0.0);
                }
                if !w.resource_capital.is_null() && d_cap != 0.0 {
                    let p = w.resource_capital.add(i);
                    *p = (*p + d_cap).max(0.0);
                }
                if !w.human_population.is_null() && d_pop != 0.0 {
                    let p = w.human_population.add(i);
                    *p = (*p + d_pop).max(0.0);
                }
            }
        });
    });
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::buffers::OrganismProfileRaw;

    #[test]
    fn test_stratum2_operators_cross_taxa_parity() {
        let mut pop = [1000.0f32, 500.0f32];
        let mut cap = [2_000_000.0f32, 50_000.0f32];
        let mut info = [500_000.0f32, 1000.0f32];
        let mut metal_flux = [0.0f32, 0.0f32];
        let mut pol = [40.0f32, 5.0f32];
        let mut bio_agr = [1_000_000.0f32, 100_000.0f32];
        let mut temp = [28.0f32, 15.0f32];
        let mut rain = [150.0f32, 900.0f32];
        let mut areas = [1770.49f32, 1770.49f32];
        let mut neighbors = [1i32, -1, -1, -1, -1, -1, 0, -1, -1, -1, -1, -1];
        let profile = OrganismProfileRaw {
            basal_power_watts: 97.0,
            annual_metabolic_gj: 3.06,
            min_primiparity_years: 18.0,
            gestation_energy_gj: 0.35,
            lifespan_scale: 1.0,
            adult_body_mass_kg: 65.0,
            basal_info_bits: 1000.0,
            mean_kin_relatedness: 0.08,
        };
        let mut world: WorldBufferRaw = unsafe { std::mem::zeroed() };
        world.capacity = 2;
        world.human_population = pop.as_mut_ptr();
        world.resource_capital = cap.as_mut_ptr();
        world.biomass_agriculture = bio_agr.as_mut_ptr();
        world.temperature = temp.as_mut_ptr();
        world.rainfall = rain.as_mut_ptr();
        world.cell_area_km2 = areas.as_mut_ptr();
        world.neighbor_indexes = neighbors.as_mut_ptr();
        world.organism_profile = &profile;

        let mut s2 = Stratum2BuffersRaw {
            information_bits: info.as_mut_ptr(),
            metal_extraction_flux: metal_flux.as_mut_ptr(),
            pollution_level: pol.as_mut_ptr(),
            adult_body_mass_kg: 65.0,
            basal_info_bits: 1000.0,
            cultural_copy_fidelity: 0.90,
            mean_kin_relatedness: 0.08,
            basal_locomotion_km_per_day: 28.0,
            enable_mask: 16,
        };

        for _ in 0..5 {
            process_stratum2_operators(&mut world, &mut s2, 0.5);
        }
        assert!(pol[0] < 40.0, "Wiener cybernetic abatement must reduce pollution in high-info industrial cells");
        assert!(bio_agr[0] < 1_000_000.0, "Jacobsen-Adams arid evaporative salinization must act on hot arid farmland");
    }
}
