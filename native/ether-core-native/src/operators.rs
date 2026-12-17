use crate::buffers::WorldBufferRaw;
use rayon::prelude::*;
use std::cell::RefCell;
use std::ffi::c_float;

/// C-ABI extension struct supplying Stratum 2 Collective Law tensors & cross-taxa organism parameters
/// without altering the existing 328-byte `WorldBufferRaw` FFI layout.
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
    /// bit 0 = NonRivalInformation, bit 1 = CollectiveExergyCapital,
    /// bit 2 = CollectiveCooperationHierarchy, bit 3 = SpatialConstructalNetwork,
    /// bit 4 = CollectiveEcologyAndSanitation.
    pub enable_mask: u32,
}

unsafe impl Send for Stratum2BuffersRaw {}
unsafe impl Sync for Stratum2BuffersRaw {}

#[inline(always)]
fn sigmoid(x: f64, center: f64, scale: f64) -> f64 {
    let z = ((x - center) / scale.max(1.0e-12)).clamp(-60.0, 60.0);
    1.0 / (1.0 + (-z).exp())
}

#[inline(always)]
fn softplus(x: f64, sharpness: f64) -> f64 {
    let k = sharpness.max(1.0e-6);
    let kx = k * x;
    if kx > 40.0 {
        x
    } else if kx < -40.0 {
        0.0
    } else {
        (1.0 + kx.exp()).ln() / k
    }
}

#[derive(Default)]
struct Stratum2Scratch {
    pop_snap: Vec<f32>,
    info_snap: Vec<f32>,
    pol_snap: Vec<f32>,
}

thread_local! {
    static STRATUM2_SCRATCH: RefCell<Stratum2Scratch> = RefCell::new(Stratum2Scratch::default());
}

#[inline(always)]
fn watts_to_gj_per_year(watts: f64) -> f64 {
    watts * 31_557_600.0 * 1.0e-9
}

#[inline(always)]
fn gj_per_year_to_watts(gj_per_yr: f64) -> f64 {
    gj_per_yr * 1.0e9 / 31_557_600.0
}

/// Executes all enabled Stratum 2 Universal Collective Law Operators in parallel across all H3 cells
/// with mathematical parity to the Java reference operators in `org.ether.society.engines.operators`.
pub fn process_stratum2_operators(
    world: &mut WorldBufferRaw,
    s2: &mut Stratum2BuffersRaw,
    dt_years: f32,
) {
    let n = world.capacity;
    let dt = dt_years as f64;
    if n == 0 || dt <= 0.0 || s2.enable_mask == 0 {
        return;
    }

    let body_mass_kg = s2.adult_body_mass_kg.max(1.0e-9);
    let basal_bits = s2.basal_info_bits.max(1.0);
    let fidelity = s2.cultural_copy_fidelity.clamp(0.0, 1.0);
    let r_kin = s2.mean_kin_relatedness.clamp(0.0, 1.0);
    let base_speed_ratio = (s2.basal_locomotion_km_per_day / 28.0).max(1.0e-4);

    let basal_power_w = unsafe {
        if !world.organism_profile.is_null() {
            (*world.organism_profile).basal_power_watts.max(1.0e-9)
        } else {
            97.0
        }
    };

    if world.human_population.is_null() {
        return;
    }

    STRATUM2_SCRATCH.with(|cell| {
        let mut sc = cell.borrow_mut();
        sc.pop_snap.clear();
        unsafe { sc.pop_snap.extend_from_slice(std::slice::from_raw_parts(world.human_population, n)); }
        sc.info_snap.clear();
        if !s2.information_bits.is_null() {
            unsafe { sc.info_snap.extend_from_slice(std::slice::from_raw_parts(s2.information_bits, n)); }
        } else {
            sc.info_snap.resize(n, 0.0);
        }
        sc.pol_snap.clear();
        if !s2.pollution_level.is_null() {
            unsafe { sc.pol_snap.extend_from_slice(std::slice::from_raw_parts(s2.pollution_level, n)); }
        } else {
            sc.pol_snap.resize(n, 0.0);
        }
        let Stratum2Scratch { pop_snap, info_snap, pol_snap } = &mut *sc;
        let pop_snap: &[f32] = pop_snap;
        let info_snap: &[f32] = info_snap;
        let pol_snap: &[f32] = pol_snap;

        let mask = s2.enable_mask;
        let world_addr = world as *const WorldBufferRaw as usize;
        let s2_addr = s2 as *const Stratum2BuffersRaw as usize;
        let metal_flux_decay = (-2.0 * dt).exp() as f32;
        let info_empty_decay = 1.0 - (-0.20 * dt).exp();
        let comm_empty_decay = 1.0 - (-0.5 * dt).exp();
        let metal_relax = 1.0 - (-2.0 * dt).exp();
        let gini_relax = 1.0 - (-0.08 * dt).exp();
        let comm_relax = 1.0 - (-1.2 * dt).exp();
        const EMBODIED_ENERGY_GJ_PER_KG: f64 = 0.015;
        const MAX_MARGINAL_EXERGY_SHARE: f64 = 0.12;
        const GARRETT_CAPITAL_MAINTENANCE_W_PER_UNIT: f64 = 0.005;
        let somatic_and_hearth_w_per_ind = basal_power_w * 3.5876288659793816;
        let dt_clamped = dt.clamp(0.0001, 1.0);

        (0..n)
            .into_par_iter()
            .with_min_len(256)
            .for_each(|i| {
                let w = unsafe { &*(world_addr as *const WorldBufferRaw) };
                let s2_ref = unsafe { &*(s2_addr as *const Stratum2BuffersRaw) };
                let mut d_info = 0.0_f32;
                let mut d_cap = 0.0_f32;
                let mut d_metal_res = 0.0_f32;
                let mut d_wood_res = 0.0_f32;
                let mut d_clay_res = 0.0_f32;
                let mut d_metal_flux = 0.0_f32;
                let mut d_gini = 0.0_f32;
                let mut d_comm_flux = 0.0_f32;
                let mut d_bio_nat = 0.0_f32;
                let mut d_bio_agr = 0.0_f32;
                let mut d_pol = 0.0_f32;
                let mut d_water = 0.0_f32;
                let mut d_pop = 0.0_f32;

                let pop = pop_snap[i].max(0.0) as f64;
                let info_cur = info_snap[i].max(0.0) as f64;
                let pol_cur = pol_snap[i].max(0.0) as f64;

                if pop <= 0.001 {
                    if (mask & 1) != 0 && info_cur > 0.0 && !s2_ref.information_bits.is_null() {
                        let d_inf = -(info_cur * info_empty_decay) as f32;
                        unsafe {
                            let p = s2_ref.information_bits.add(i);
                            *p = (*p + d_inf).max(0.0);
                        }
                    }
                    if (mask & 8) != 0 && !w.commercial_flux_volume.is_null() {
                        unsafe {
                            let p = w.commercial_flux_volume.add(i);
                            let cf = (*p).max(0.0) as f64;
                            if cf > 0.0 {
                                *p = (*p - (cf * comm_empty_decay) as f32).max(0.0);
                            }
                        }
                    }
                    if (mask & 2) != 0 && !s2_ref.metal_extraction_flux.is_null() {
                        unsafe {
                            let p = s2_ref.metal_extraction_flux.add(i);
                            *p = (*p * metal_flux_decay).max(0.0);
                        }
                    }
                    return;
                }

                let cap = unsafe { if !w.resource_capital.is_null() { (*w.resource_capital.add(i)).max(0.0) as f64 } else { 0.0 } };
                let pi_k = cap / (pop * body_mass_kg);

                let energy_fire = unsafe { if !w.energy_fire.is_null() { (*w.energy_fire.add(i)).max(0.0) as f64 } else { 0.0 } };
                let energy_solar = unsafe { if !w.energy_solar.is_null() { (*w.energy_solar.add(i)).max(0.0) as f64 } else { 0.0 } };
                let energy_wind = unsafe { if !w.energy_wind.is_null() { (*w.energy_wind.add(i)).max(0.0) as f64 } else { 0.0 } };
                let bio_nat_raw = unsafe { if !w.biomass_natural.is_null() { (*w.biomass_natural.add(i)).max(0.0) as f64 } else { 0.0 } };
                let wood_raw = unsafe { if !w.wood_resource.is_null() { (*w.wood_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                let live_per_cap_t = unsafe { if !w.biomass_livestock.is_null() { ((*w.biomass_livestock.add(i)).max(0.0) as f64) / pop } else { 0.0 } };
                let active_fire_w = gj_per_year_to_watts(energy_fire) / pop;
                let explicit_wind_solar_w = gj_per_year_to_watts(energy_wind + energy_solar) / pop;
                let power_w = crate::buffers::compute_cell_power_watts_per_capita(
                    basal_power_w,
                    pi_k,
                    bio_nat_raw,
                    wood_raw,
                    live_per_cap_t,
                    active_fire_w,
                    explicit_wind_solar_w,
                );
                let pi_p = (power_w / basal_power_w).max(1.0);

            let cell_area_km2 = unsafe { w.resolve_cell_area_km2(i, 1770.49).max(1.0e-3) };
            let area_scale = unsafe { w.resolve_area_scale(i, 1.0).max(1.0e-5) };
            let pop_density_km2 = pop / cell_area_km2;
            let pop_density_eq = pop / area_scale;

            // Gather Ring-1 neighbor aggregates
            let mut nb_pop_sum = 0.0;
            let mut nb_info_weighted = 0.0;
            let mut nb_pol_stress = 0.0;
            let mut nb_valid = 0usize;
            if !w.neighbor_indexes.is_null() {
                for k in 0..6 {
                    let nb = unsafe { *w.neighbor_indexes.add(i * 6 + k) };
                    if nb >= 0 && (nb as usize) < n {
                        let nb_u = nb as usize;
                        let np = pop_snap[nb_u].max(0.0) as f64;
                        if np > 0.001 {
                            nb_pop_sum += np;
                            nb_info_weighted += np * (info_snap[nb_u].max(0.0) as f64);
                            nb_pol_stress += (pol_snap[nb_u].max(0.0) as f64 / 100.0).min(1.0);
                            nb_valid += 1;
                        }
                    }
                }
            }

            let comm_flux = unsafe { if !w.commercial_flux_volume.is_null() { (*w.commercial_flux_volume.add(i)).max(0.0) as f64 } else { 0.0 } };

            // --- Operator 1 (bit 0): NonRivalInformationOperator ---
            if (mask & 1) != 0 {
                if info_cur < basal_bits {
                    let eq_init = basal_bits * (1.0 + 4.5 * pi_k.max(0.0).powf(1.15) * pi_p.sqrt());
                    d_info += (basal_bits - info_cur).max(eq_init - info_cur) as f32;
                } else {
                    let n_eff = pop + 0.25 * nb_pop_sum;
                    let log_net = (1.0 + n_eff).ln();
                    let ceiling = basal_bits * (1.0 + 25.0 * pi_p.powf(2.2) * (1.0 + 0.8 * pi_k) * log_net);
                    let headroom = (1.0 - info_cur / ceiling.max(basal_bits)).max(0.0);
                    let d_innov = basal_bits * (0.045 * fidelity * log_net * pi_p.sqrt() * (1.0 + pi_k).sqrt() * headroom) * dt;
                    let ret_gate = sigmoid(log_net, 4.5, 1.1);
                    let forget_rate = (0.004 + 0.045 * (1.0 - ret_gate)) * (1.0 - 0.7 * fidelity);
                    let d_decay = (info_cur - basal_bits).max(0.0) * (1.0 - (-forget_rate * dt).exp());
                    let mut d_diff = 0.0;
                    if nb_pop_sum > 0.001 {
                        let mean_nb = nb_info_weighted / nb_pop_sum;
                        if mean_nb > info_cur {
                            let tb = 1.0 + (comm_flux / 500.0).tanh();
                            d_diff = (mean_nb - info_cur) * (1.0 - (-0.08 * fidelity * tb * dt).exp());
                        }
                    }
                    d_info += (d_innov + d_diff - d_decay) as f32;
                }
            }

            let pi_i = info_cur / basal_bits;
            let log_pi_i = (1.0 + pi_i).ln();

            let mut max_pos_cap = 0.0_f64;
            let mut min_neg_cap = 0.0_f64;

            // --- Operator 2 (bit 1): CollectiveExergyCapitalOperator ---
            if (mask & 2) != 0 {
                let useful_eff = 0.08 + 0.34 * (pi_k / 35.0 + 0.08 * log_pi_i).tanh();
                let sedentary_gate = sigmoid(pi_k, 0.45, 0.12);
                let exergy_surplus = 25.0 * (softplus(pi_p - 4.30, 12.0) / 25.0).tanh() * sedentary_gate;
                let mut cap_deep_kg = 0.0;
                if exergy_surplus > 1.0e-4 {
                    let coal = unsafe { if !w.resource_coal.is_null() { (*w.resource_coal.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let oil = unsafe { if !w.resource_oil.is_null() { (*w.resource_oil.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let gas = unsafe { if !w.resource_gas.is_null() { (*w.resource_gas.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let metal = unsafe { if !w.metal_resource.is_null() { (*w.metal_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let wood = unsafe { if !w.wood_resource.is_null() { (*w.wood_resource.add(i)).max(0.0) as f64 } else { 0.0 } }
                        + unsafe { if !w.biomass_natural.is_null() { (*w.biomass_natural.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let fossil = coal + oil + gas;
                    let energy_avail = 0.35 + 0.65 * (fossil / (fossil + 50.0));
                    let mat_avail = 0.40 + 0.60 * (metal / (metal + 5.0)).min(wood / (wood + 20.0));
                    let res_avail = energy_avail.min(mat_avail);
                    let surplus_gj = watts_to_gj_per_year(pop * basal_power_w * exergy_surplus) * dt;
                    cap_deep_kg = (0.08 * useful_eff * (1.0 + 0.18 * log_pi_i) * res_avail * surplus_gj) / 0.015;
                    if cap_deep_kg > max_pos_cap {
                        max_pos_cap = cap_deep_kg;
                    }
                }
                let metal_stock = unsafe { if !w.metal_resource.is_null() { (*w.metal_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                let smelt_gate = sigmoid(pi_k, 0.46, 0.15) * (metal_stock / (metal_stock + 1.0));
                let target_smelt = smelt_gate * ((cap_deep_kg.max(0.0) * 1.0e-3 / dt.max(1.0e-4)) * 0.05 + (cap * 1.0e-3) * 0.002);
                d_metal_flux += (target_smelt * metal_relax) as f32;
            }

            // --- Operator 3 (bit 2): CollectiveCooperationHierarchyOperator ---
            if (mask & 4) != 0 && !w.gini_index.is_null() {
                let cur_gini = unsafe { (*w.gini_index.add(i)) as f64 };
                let surplus_pot = sigmoid(pi_k, 0.75, 0.35) * sigmoid(pop_density_eq, 80.0, 30.0);
                let mass_ed = 0.22 * sigmoid(log_pi_i, 5.5, 1.2);
                let target_gini = (0.14 * (1.0 - 0.6 * r_kin)
                    + (1.0 - r_kin) * surplus_pot * (0.44 * (pi_k / 6.0).tanh() - mass_ed).max(0.15))
                    .clamp(0.05, 0.82);
                d_gini += ((target_gini - cur_gini) * gini_relax) as f32;

                let self_dom = 0.12 * sigmoid(pop_density_eq, 60.0, 25.0) * (0.5 + 0.5 * r_kin);
                let mating_skew = softplus(cur_gini - 0.58, 25.0) * (1.0 - r_kin);
                let complexity = unsafe { if !w.institutional_complexity.is_null() { (*w.institutional_complexity.add(i)) as f64 } else { 0.0 } };
                let elite_fric = (softplus(cur_gini - 0.52, 30.0) + 0.35 * mating_skew)
                    * sigmoid(complexity, 0.55, 0.15)
                    * (1.0 - self_dom).max(0.5);
                if elite_fric > 1.0e-4 && pi_p > 1.2 {
                    let drag_neg = -(cap * 0.012 * elite_fric * (1.0 - r_kin) * dt);
                    if drag_neg < min_neg_cap {
                        min_neg_cap = drag_neg;
                    }
                }
            }

            let elev_m = unsafe { if !w.elevation.is_null() { (*w.elevation.add(i)) as f64 } else { 0.0 } };
            let temp_c = unsafe { if !w.temperature.is_null() { (*w.temperature.add(i)) as f64 } else { 15.0 } };
            let precip_mm = unsafe { if !w.rainfall.is_null() { (*w.rainfall.add(i)) as f64 } else { 800.0 } };

            // --- Operator 4 (bit 3): SpatialConstructalNetworkOperator ---
            if (mask & 8) != 0 && !w.commercial_flux_volume.is_null() {
                let transport_boost = 1.0 + 3.5 * (pi_k / 4.0).tanh() + 12.0 * sigmoid(pi_p, 5.5, 1.5);
                let ice_free = elev_m <= 25.0 && temp_c > 0.0;
                let froude = if ice_free { 1.0 + 0.65 * sigmoid(pi_k, 6.0, 2.5) } else { 1.0 };
                let terrain_fric = if ice_free {
                    (0.35 + 0.65 * (1.0 - sigmoid(pi_k, 0.50, 0.20))) / froude
                } else {
                    1.0 + 0.45 * (elev_m.max(0.0) / 1500.0)
                };
                let superlinear = pop_density_eq.max(1.0).powf(0.15);
                let act = sigmoid(pi_k, 0.30, 0.12) * sigmoid(pop_density_eq, 30.0, 12.0);
                let target_flux = act * (base_speed_ratio * transport_boost * superlinear / terrain_fric)
                    * (pop * nb_pop_sum.max(1.0)).sqrt() * 0.0025;
                d_comm_flux += ((target_flux - comm_flux) * comm_relax) as f32;
            }

            // --- Operator 5 (bit 4): CollectiveEcologyAndSanitationOperator ---
            // bit 5 (32) indicates Six Coupled Laws are active: yield Law 1 forest fragmentation
            // and Law 4 baseline crowding mortality to eliminate Contract 4 double-counting.
            if (mask & 16) != 0 {
                let six_laws_active = (mask & 32) != 0;
                let bio_nat_t = bio_nat_raw;
                let bio_agr_kg = unsafe { if !w.biomass_agriculture.is_null() { (*w.biomass_agriculture.add(i)).max(0.0) as f64 } else { 0.0 } };
                let bio_agr_t = bio_agr_kg * 1.0e-3;
                if !six_laws_active {
                    let crop_share = bio_agr_t / (bio_agr_t + bio_nat_t + 1.0);
                    let settle_fp = 0.35 * (pop_density_km2 / 50.0).tanh() * sigmoid(pi_k, 0.35, 0.15);
                    let anthro = (crop_share + settle_fp).clamp(0.0, 1.0);
                    if bio_nat_t > 0.0 && anthro > 0.05 {
                        let frag_rate = 0.015 * anthro.powf(1.4);
                        d_bio_nat -= (bio_nat_t * (1.0 - (-frag_rate * dt).exp())) as f32;
                    }
                }
                if pol_cur > 1.0 {
                    let reg_cap = sigmoid(log_pi_i, 5.0, 1.0) * sigmoid(pi_k, 15.0, 5.0);
                    if reg_cap > 0.01 {
                        d_pol -= (pol_cur * (1.0 - (-0.08 * reg_cap * dt).exp())) as f32;
                    }
                }
                if bio_agr_t > 1.0 && temp_c > 18.0 && precip_mm < 400.0 {
                    let aridity = sigmoid(temp_c, 20.0, 3.0) * sigmoid(350.0 - precip_mm, 50.0, 40.0);
                    let drain_mit = 1.0 - 0.65 * sigmoid(pi_k, 25.0, 8.0);
                    d_bio_agr -= (bio_agr_kg * (1.0 - (-0.008 * aridity * drain_mit * dt).exp())) as f32;
                }
                let crowding = sigmoid(pop_density_km2, 250.0, 80.0);
                let sanit = sigmoid(pi_k, 18.0, 6.0);
                let water_mort = if six_laws_active { 0.0 } else { 0.004 * crowding * (1.0 - 0.88 * sanit) };
                let ecotox = 0.003 * sigmoid(pol_cur, 60.0, 20.0);
                let corridor = if comm_flux > 1.0 && crowding > 0.05 && nb_valid > 0 {
                    0.0015 * crowding * (1.0 - 0.80 * sanit) * (comm_flux / 500.0).tanh() * (nb_pol_stress / nb_valid as f64)
                } else {
                    0.0
                };
                if pop_density_km2 > 500.0 && pi_k > 5.0 {
                    d_pol += (0.002 * (1.0 + pop_density_km2 * 0.01).log10() * sigmoid(pi_k, 10.0, 4.0) * dt) as f32;
                }
                let niche = sigmoid(pop_density_km2, 25.0, 12.0) * sigmoid(pi_k, 0.35, 0.15);
                let water = unsafe { if !w.water_resource.is_null() { (*w.water_resource.add(i)).max(0.0) as f64 } else { 100.0 } };
                if niche > 0.02 && water > 5.0 {
                    let ret = 0.015 * niche * sigmoid(precip_mm, 300.0, 100.0);
                    d_water += (water * 0.01 * ret * dt) as f32;
                }
                if elev_m > 0.0 && elev_m < 5.0 && temp_c > 16.0 {
                    let flood = (1.0 - elev_m / 5.0) * sigmoid(temp_c, 17.0, 2.5);
                    let dike = sigmoid(pi_k, 20.0, 6.0);
                    let drag = 0.004 * flood * (1.0 - 0.85 * dike);
                    let flood_neg = -(cap * (1.0 - (-drag * dt).exp()));
                    if flood_neg < min_neg_cap {
                        min_neg_cap = flood_neg;
                    }
                }
                let tot_mort = water_mort + ecotox + corridor;
                if tot_mort > 1.0e-6 {
                    d_pop -= (pop * (1.0 - (-tot_mort * dt).exp())) as f32;
                }
            }

            // Lavoisier mass & Carnot exergy conservation closure (AGENTS.md §4; non-diluting upper/lower envelope)
            if max_pos_cap > 0.0 || min_neg_cap < 0.0 {
                let mut actual_pos_k = 0.0_f64;
                if max_pos_cap > 0.0 {
                    let energy_food = unsafe { if !w.energy_food_consumed.is_null() { (*w.energy_food_consumed.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let cell_energy_gj_yr = (energy_fire + energy_wind + energy_solar + energy_food)
                        .max(watts_to_gj_per_year(power_w * pop));
                    let domestic_and_somatic_gj_yr = watts_to_gj_per_year(pop * somatic_and_hearth_w_per_ind);
                    let maint_gj_yr = watts_to_gj_per_year(cap * GARRETT_CAPITAL_MAINTENANCE_W_PER_UNIT);
                    let phase1_replacement_gj_yr = (cap * 0.04) * EMBODIED_ENERGY_GJ_PER_KG;
                    let net_exergy_surplus_gj = (cell_energy_gj_yr - domestic_and_somatic_gj_yr - maint_gj_yr - phase1_replacement_gj_yr).max(0.0)
                        * dt.max(0.0001);
                    let carnot_max_delta_kg = (MAX_MARGINAL_EXERGY_SHARE * net_exergy_surplus_gj) / EMBODIED_ENERGY_GJ_PER_KG;

                    let wood_t = unsafe { if !w.wood_resource.is_null() { (*w.wood_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let bio_nat_t = unsafe { if !w.biomass_natural.is_null() { (*w.biomass_natural.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let metal_t = unsafe { if !w.metal_resource.is_null() { (*w.metal_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let clay_t = unsafe { if !w.clay_resource.is_null() { (*w.clay_resource.add(i)).max(0.0) as f64 } else { 0.0 } };
                    let is_land = !w.elevation.is_null() && elev_m >= 0.0;

                    actual_pos_k = max_pos_cap.min(carnot_max_delta_kg);
                    if !is_land {
                        let lavoisier_ocean_max_kg = (wood_t + metal_t + clay_t) * 0.05 * dt.max(0.0001) * 1000.0;
                        actual_pos_k = actual_pos_k.min(lavoisier_ocean_max_kg);
                    }
                    let consumed_tonnes = actual_pos_k * 1.0e-3;
                    if consumed_tonnes > 0.0 {
                        let metal_debit = (metal_t * 0.05 * dt_clamped).min(consumed_tonnes * 0.05);
                        if metal_debit > 0.0 {
                            d_metal_res -= metal_debit as f32;
                        }
                        let timber_need = consumed_tonnes * 0.07;
                        let wood_debit = (wood_t * 0.05 * dt_clamped).min(timber_need);
                        if wood_debit > 0.0 {
                            d_wood_res -= wood_debit as f32;
                        }
                        let forest_debit = (bio_nat_t * 0.02 * dt_clamped).min((timber_need - wood_debit).max(0.0));
                        if forest_debit > 0.0 {
                            d_bio_nat -= forest_debit as f32;
                        }
                        let clay_debit = (clay_t * 0.05 * dt_clamped).min(consumed_tonnes * 0.10);
                        if clay_debit > 0.0 {
                            d_clay_res -= clay_debit as f32;
                        }
                    }
                }
                d_cap = (actual_pos_k + min_neg_cap) as f32;
            }

                // Apply deltas in-place to disjoint cell slot i (all neighbor reads use immutable Jacobi snapshots)
                unsafe {
                    if !s2_ref.information_bits.is_null() && d_info != 0.0 {
                        let p = s2_ref.information_bits.add(i);
                        *p = (*p + d_info).max(0.0);
                    }
                    if !w.resource_capital.is_null() && d_cap != 0.0 {
                        let p = w.resource_capital.add(i);
                        *p = (*p + d_cap).max(0.0);
                    }
                    if !w.metal_resource.is_null() && d_metal_res != 0.0 {
                        let p = w.metal_resource.add(i);
                        *p = (*p + d_metal_res).max(0.0);
                    }
                    if !w.wood_resource.is_null() && d_wood_res != 0.0 {
                        let p = w.wood_resource.add(i);
                        *p = (*p + d_wood_res).max(0.0);
                    }
                    if !w.clay_resource.is_null() && d_clay_res != 0.0 {
                        let p = w.clay_resource.add(i);
                        *p = (*p + d_clay_res).max(0.0);
                    }
                    if !s2_ref.metal_extraction_flux.is_null() && (mask & 2) != 0 {
                        let p = s2_ref.metal_extraction_flux.add(i);
                        *p = (*p * metal_flux_decay + d_metal_flux).max(0.0);
                    }
                    if !w.gini_index.is_null() && d_gini != 0.0 {
                        let p = w.gini_index.add(i);
                        *p = (*p + d_gini).clamp(0.0, 1.0);
                    }
                    if !w.commercial_flux_volume.is_null() && d_comm_flux != 0.0 {
                        let p = w.commercial_flux_volume.add(i);
                        *p = (*p + d_comm_flux).max(0.0);
                    }
                    if !w.biomass_natural.is_null() && d_bio_nat != 0.0 {
                        let p = w.biomass_natural.add(i);
                        *p = (*p + d_bio_nat).max(0.0);
                    }
                    if !w.biomass_agriculture.is_null() && d_bio_agr != 0.0 {
                        let p = w.biomass_agriculture.add(i);
                        *p = (*p + d_bio_agr).max(0.0);
                    }
                    if !s2_ref.pollution_level.is_null() && d_pol != 0.0 {
                        let p = s2_ref.pollution_level.add(i);
                        *p = (*p + d_pol).max(0.0);
                    }
                    if !w.water_resource.is_null() && d_water != 0.0 {
                        let p = w.water_resource.add(i);
                        *p = (*p + d_water).max(0.0);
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
        let mut cap = [150_000.0f32, 50_000.0f32];
        let mut info = [0.0f32, 0.0f32];
        let mut metal_flux = [0.0f32, 0.0f32];
        let mut pol = [20.0f32, 5.0f32];
        let mut gini = [0.25f32, 0.25f32];
        let mut comm = [10.0f32, 10.0f32];
        let mut bio_nat = [5000.0f32, 5000.0f32];
        let mut bio_agr = [1_000_000.0f32, 100_000.0f32];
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
        world.gini_index = gini.as_mut_ptr();
        world.commercial_flux_volume = comm.as_mut_ptr();
        world.biomass_natural = bio_nat.as_mut_ptr();
        world.biomass_agriculture = bio_agr.as_mut_ptr();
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
            enable_mask: 0b1_1111,
        };

        for _ in 0..5 {
            process_stratum2_operators(&mut world, &mut s2, 0.5);
        }
        assert!(info[0].is_finite() && info[0] > 1000.0);
        assert!(cap[0].is_finite() && cap[0] > 0.0);
        assert!(gini[0].is_finite() && gini[0] > 0.05 && gini[0] < 0.85);
        assert!(bio_nat[0] < 5000.0);
    }
}
