use crate::buffers::WorldBufferRaw;
use crate::constants::WATTS_PER_GJ_PER_YEAR;
use crate::environmental::{sigmoid, softmin as softmin_f64, softplus};
use rayon::prelude::*;

/// Updates Physical Capital Accumulation, Agglomeration, and Tainter Institutional Entropy.
/// Mathematically identical to `UrbanKernel.java` (Single-Responsibility Solow-Swan + Lavoisier).
pub unsafe fn process_urban(world: &mut WorldBufferRaw, dt_years: f32) {
    let n = world.capacity;
    if n == 0 {
        return;
    }

    let dt_in_years = dt_years.max(0.0001) as f64;
    let decay_capital = 0.95_f64.powf(dt_in_years);
    let decay_complexity = 0.90_f64.powf(dt_in_years);

    let pop = std::slice::from_raw_parts(world.human_population, n);
    let biomes = if !world.biomes.is_null() { std::slice::from_raw_parts(world.biomes, n) } else { &[] };
    let nat = if !world.biomass_natural.is_null() { std::slice::from_raw_parts(world.biomass_natural, n) } else { &[] };
    let livestock = if !world.biomass_livestock.is_null() { std::slice::from_raw_parts(world.biomass_livestock, n) } else { &[] };
    let agri = if !world.biomass_agriculture.is_null() { std::slice::from_raw_parts(world.biomass_agriculture, n) } else { &[] };
    let e_wind = if !world.energy_wind.is_null() { std::slice::from_raw_parts(world.energy_wind, n) } else { &[] };
    let e_solar = if !world.energy_solar.is_null() { std::slice::from_raw_parts(world.energy_solar, n) } else { &[] };
    let e_fire = if !world.energy_fire.is_null() { std::slice::from_raw_parts(world.energy_fire, n) } else { &[] };
    let (profile_basal_w, profile_body_mass_kg, profile_kin_r) = if !world.organism_profile.is_null() {
        let prof = &*world.organism_profile;
        let mass = if prof.adult_body_mass_kg > 0.0 {
            prof.adult_body_mass_kg
        } else {
            let ls = prof.lifespan_scale.max(1.0e-4);
            (65.0 * ls.powi(4)).max(1.0e-9)
        };
        (prof.basal_power_watts.max(1.0e-9), mass.max(1.0e-9), prof.mean_kin_relatedness.clamp(0.0, 1.0))
    } else {
        (4.24 * 65.0_f64.powf(0.75), 65.0, 0.05)
    };

    let cap_ptr = world.resource_capital as usize;
    let comp_ptr = world.institutional_complexity as usize;
    let wood_ptr = world.wood_resource as usize;
    let metal_ptr = world.metal_resource as usize;
    let clay_ptr = world.clay_resource as usize;

    let fallback_area_scale = world.resolve_fallback_area_scale(1.0e-5);
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, n)
    } else {
        &[]
    };

    let dt_clamped = dt_in_years.clamp(0.0001, 1.0);
    (0..n).into_par_iter().with_min_len(256).for_each(|i| {
        if !biomes.is_empty() && biomes[i] <= 1 {
            return;
        }
        let p = pop[i];
        let cap_val = *((cap_ptr as *mut f32).add(i));
        let comp_val = *((comp_ptr as *mut f32).add(i));
        if p <= 0.001 {
            if cap_val > 0.0 {
                *((cap_ptr as *mut f32).add(i)) = ((cap_val as f64) * decay_capital).max(0.0) as f32;
            }
            if comp_val > 0.0 {
                *((comp_ptr as *mut f32).add(i)) = ((comp_val as f64) * decay_complexity).max(0.0) as f32;
            }
            return;
        }
        let area_scale = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
            (cell_areas[i] as f64 / 1770.49).clamp(1.0e-5, 20.0)
        } else {
            fallback_area_scale
        };
        let p_density_eq = (p as f64) / area_scale;

        let active_settlement = sigmoid(p_density_eq, 12.0, 0.5) * sigmoid(p as f64, 10.0, 0.35);
        if active_settlement < 1e-6 {
            if cap_val > 0.0 {
                *((cap_ptr as *mut f32).add(i)) = ((cap_val as f64) * decay_capital).max(0.0) as f32;
            }
            if comp_val > 0.0 {
                *((comp_ptr as *mut f32).add(i)) = ((comp_val as f64) * decay_complexity).max(0.0) as f32;
            }
            return;
        }

        let capital_per_capita = (cap_val / p) as f64;
        let p_f64 = p as f64;
        let pi_k = capital_per_capita.max(0.0) / profile_body_mass_kg;

        // 1. Institutional Complexity C (Tainter 1988, West-Bettencourt urban scaling)
        let target_complexity = (1.0 + pi_k * 16.25 + (1.0 + p_density_eq * 0.005).ln()).ln();
        let new_comp = (active_settlement * target_complexity
            + (1.0 - active_settlement) * (comp_val as f64) * decay_complexity) as f32;

        // 2. Institutional Maintenance Overhead (Tainter Law of Diminishing Marginal Returns)
        let capped_comp = softmin_f64(5.0, new_comp as f64, 4.0);
        let baseline_turnover = 0.04_f64;
        let capped_comp_pos = capped_comp.max(0.0);
        let complexity_overhead = 0.0008 * capped_comp_pos * capped_comp_pos.sqrt();
        let effective_depreciation_rate = softmin_f64(0.075, baseline_turnover + complexity_overhead, 40.0);

        // 3. Dimensionless Extended-Phenotype & Exosomatic Power Convergence (Solow 1956; Garrett 2011; Krausmann 2017)
        let nat_val = if !nat.is_empty() { nat[i] as f64 } else { 0.0 };
        let wood_val = if wood_ptr != 0 { (*((wood_ptr as *const f32).add(i))) as f64 } else { 0.0 };
        let agri_val = if !agri.is_empty() { agri[i] as f64 } else { 0.0 };
        let live_per_cap_t = if !livestock.is_empty() { (livestock[i] as f64 / p_f64).max(0.0) } else { 0.0 };

        let explicit_wind_solar_w = if !e_wind.is_empty() && !e_solar.is_empty() {
            ((e_wind[i].max(0.0) as f64 + e_solar[i].max(0.0) as f64) * WATTS_PER_GJ_PER_YEAR) / p_f64
        } else {
            0.0
        };
        let active_fire_w = if !e_fire.is_empty() {
            ((e_fire[i].max(0.0) as f64) * WATTS_PER_GJ_PER_YEAR) / p_f64
        } else {
            0.0
        };
        let power_per_capita_w = crate::buffers::compute_cell_power_watts_per_capita(
            profile_basal_w,
            pi_k,
            nat_val,
            wood_val,
            live_per_cap_t,
            active_fire_w,
            explicit_wind_solar_w,
        ) as f32 as f64;
        let pi_p = power_per_capita_w / profile_basal_w;

        let pi_k0 = 0.0769230769_f64;
        let pi_k_power = pi_k0
            + 8.9230769 * (softplus(pi_p - 4.30, 19.4) / 1.20).tanh()
            + 0.9538462 * (softplus(pi_p - 4.80, 9.7) / 1.40).powf(1.95);
        let autocatalytic_deepening = 45.0 * (softplus(pi_p - 7.5, 5.0) / 18.0).tanh();
        let mut pi_k_star = pi_k_power + autocatalytic_deepening;

        let band_constraint = sigmoid(p_density_eq, 50.0, 15.0);
        pi_k_star = pi_k0 * (1.0 - band_constraint) + pi_k_star * band_constraint;

        let agri_density_eq = agri_val / area_scale;
        let agri_activation = sigmoid(agri_density_eq, 150.0, 25.0);
        let industrial_activation = sigmoid(pi_p, 5.3608247, 0.257732);
        let ecosystem_engineer_boost = if profile_kin_r >= 0.30 { 0.65 * band_constraint } else { 0.0 };
        let sedentary_capability = agri_activation.max(industrial_activation).max(ecosystem_engineer_boost);
        let agrarian_masonry_pi_k = 2.2307692 * (agri_val.max(0.0) / (p_f64 * (2.7692308 * profile_body_mass_kg) + 1.0)).tanh() * band_constraint;
        pi_k_star = pi_k0 + (pi_k_star - pi_k0 + agrarian_masonry_pi_k) * sedentary_capability;

        let k_star = pi_k_star * profile_body_mass_kg;

        let d_capital_per_capita = (baseline_turnover * k_star - effective_depreciation_rate * capital_per_capita) * dt_in_years;
        let target_capital = (capital_per_capita + d_capital_per_capita).max(0.0) * p_f64;
        let decayed_cap = (cap_val as f64) * decay_capital;
        let next_cap = (active_settlement * target_capital + (1.0 - active_settlement) * decayed_cap) as f32;

        // Strict Lavoisier mass conservation on net positive capital formation (synchronized with UrbanKernel.java)
        let net_added_kg = (next_cap - cap_val) as f64;
        let mut final_cap = next_cap;
        if net_added_kg > 0.0 {
            let req_tonnes = net_added_kg * 1.0e-3;
            let wood_avail = if wood_ptr != 0 { (*((wood_ptr as *const f32).add(i)) as f64).max(0.0) } else { 0.0 };
            let clay_avail = if clay_ptr != 0 { (*((clay_ptr as *const f32).add(i)) as f64).max(0.0) } else { 0.0 };
            let metal_avail = if metal_ptr != 0 { (*((metal_ptr as *const f32).add(i)) as f64).max(0.0) } else { 0.0 };
            let wood_sat = if req_tonnes * 0.07 > 1e-9 { ((wood_avail * 0.05 * dt_clamped) / (req_tonnes * 0.07)).min(1.0) } else { 1.0 };
            let clay_sat = if req_tonnes * 0.10 > 1e-9 { ((clay_avail * 0.05 * dt_clamped) / (req_tonnes * 0.10)).min(1.0) } else { 1.0 };
            let metal_sat = if req_tonnes * 0.05 > 1e-9 { ((metal_avail * 0.05 * dt_clamped) / (req_tonnes * 0.05)).min(1.0) } else { 1.0 };
            let metal_weight = sigmoid(pi_k_star, 2.5, 0.8);
            let material_scale = (wood_sat.min(clay_sat) * (1.0 - metal_weight + metal_weight * metal_sat)).clamp(0.0, 1.0);
            let realized_added_kg = net_added_kg * material_scale;
            let consumed_tonnes = realized_added_kg * 1.0e-3;
            if metal_ptr != 0 {
                let m_val = *((metal_ptr as *mut f32).add(i)) as f64;
                if m_val > 0.0 {
                    *((metal_ptr as *mut f32).add(i)) = (m_val - (m_val * 0.05 * dt_clamped).min(consumed_tonnes * 0.05)).max(0.0) as f32;
                }
            }
            if wood_ptr != 0 && wood_avail > 0.0 {
                *((wood_ptr as *mut f32).add(i)) = (wood_avail - (wood_avail * 0.05 * dt_clamped).min(consumed_tonnes * 0.07)).max(0.0) as f32;
            }
            if clay_ptr != 0 && clay_avail > 0.0 {
                *((clay_ptr as *mut f32).add(i)) = (clay_avail - (clay_avail * 0.05 * dt_clamped).min(consumed_tonnes * 0.10)).max(0.0) as f32;
            }
            final_cap = ((cap_val as f64) + realized_added_kg) as f32;
        }
        *((cap_ptr as *mut f32).add(i)) = final_cap;

        // 4. Smooth Tainter Simplification (L-stable exponential contraction when complexity overextends)
        let maintenance_drag = sigmoid(new_comp as f64, 4.0, 0.8);
        *((comp_ptr as *mut f32).add(i)) =
            (new_comp as f64 * (-0.05 * maintenance_drag * dt_in_years).exp()) as f32;
    });
}
