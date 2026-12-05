use crate::buffers::WorldBufferRaw;
use crate::environmental::{sigmoid, softmax, softplus};
use rayon::prelude::*;

#[inline(always)]
fn softmin_f64(a: f64, b: f64, k: f64) -> f64 {
    let m = a.min(b);
    let diff = (a - b).abs();
    m - ((-k * diff).exp().ln_1p()) / k
}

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
    let (profile_basal_w, profile_body_mass_kg) = if !world.organism_profile.is_null() {
        let prof = &*world.organism_profile;
        let ls = prof.lifespan_scale.max(1.0e-4);
        (prof.basal_power_watts.max(1.0e-9), (65.0 * ls.powi(4)).max(1.0e-9))
    } else {
        (4.24 * 65.0_f64.powf(0.75), 65.0)
    };

    let cap_ptr = world.resource_capital as usize;
    let comp_ptr = world.institutional_complexity as usize;
    let wood_ptr = world.wood_resource as usize;
    let metal_ptr = world.metal_resource as usize;
    let clay_ptr = world.clay_resource as usize;

    const WATTS_PER_GJ_PER_YEAR: f64 = 1.0e9 / (365.25 * 86_400.0);
    const H3_AVG_AREA_KM2: [f64; 16] = [
        4_357_449.416078381, 609_788.441794133, 86_801.780398997, 12_393.434655088,
        1_770.347654491, 252.903858182, 36.129062164, 5.161293360,
        0.737327598, 0.105332513, 0.015047502, 0.002149643,
        0.000307092, 0.000043870, 0.000006267, 0.000000895,
    ];
    let mut fallback_area_scale = 1.0_f64;
    if !world.h3_indexes.is_null() {
        let first_h3 = *world.h3_indexes as u64;
        if first_h3 != 0 {
            let res = ((first_h3 >> 52) & 0xF) as usize;
            if res <= 15 {
                fallback_area_scale = (H3_AVG_AREA_KM2[res] / 1770.49).clamp(1.0e-5, 20.0);
            }
        }
    }
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, n)
    } else {
        &[]
    };

    (0..n).into_par_iter().for_each(|i| {
        if !biomes.is_empty() && biomes[i] <= 1 {
            return;
        }
        let area_scale = if i < cell_areas.len() && cell_areas[i].is_finite() && cell_areas[i] > 0.0 {
            (cell_areas[i] as f64 / 1770.49).clamp(1.0e-5, 20.0)
        } else {
            fallback_area_scale
        };
        let p = pop[i];
        let cap_val = *((cap_ptr as *mut f32).add(i));
        let comp_val = *((comp_ptr as *mut f32).add(i));
        let p_density_eq = (p as f64) / area_scale;

        let active_settlement = sigmoid(p_density_eq, 12.0, 0.5) * sigmoid(p as f64, 10.0, 0.35);
        if p <= 0.001 || active_settlement < 1e-6 {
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
        let complexity_overhead = 0.0008 * capped_comp.max(0.0).powf(1.5);
        let effective_depreciation_rate = softmin_f64(0.075, baseline_turnover + complexity_overhead, 40.0);

        // 3. Dimensionless Extended-Phenotype & Exosomatic Power Convergence (Solow 1956; Garrett 2011; Krausmann 2017)
        let nat_val = if !nat.is_empty() { nat[i] as f64 } else { 0.0 };
        let wood_val = if wood_ptr != 0 { (*((wood_ptr as *const f32).add(i))) as f64 } else { 0.0 };
        let agri_val = if !agri.is_empty() { agri[i] as f64 } else { 0.0 };
        let live_per_cap_t = if !livestock.is_empty() { (livestock[i] as f64 / p_f64).max(0.0) } else { 0.0 };

        let wood_biomass_kg = (nat_val.max(0.0) + wood_val.max(0.0)) * 1000.0;
        let wood_thermal_w = (profile_basal_w * 2.185567) * ((wood_biomass_kg + 50.0) / 50.0).tanh();
        let draft_animal_w = (profile_basal_w * 0.670103) * (live_per_cap_t / 0.25).tanh() * sigmoid(pi_k, 0.384615, 0.184615);
        let draft_tool_w = (profile_basal_w * 0.257732) * (softplus(pi_k - 1.230769, 3.25) / 2.769231).tanh();
        let explicit_wind_solar_w = if !e_wind.is_empty() && !e_solar.is_empty() {
            ((e_wind[i].max(0.0) as f64 + e_solar[i].max(0.0) as f64) * WATTS_PER_GJ_PER_YEAR) / p_f64
        } else {
            0.0
        };
        let organic_exosomatic_w = wood_thermal_w + draft_animal_w + draft_tool_w
            + (profile_basal_w * 0.257732) * (softplus(pi_k - 4.923077, 3.25) / 6.461538).tanh();
        let active_fire_w = if !e_fire.is_empty() {
            ((e_fire[i].max(0.0) as f64) * WATTS_PER_GJ_PER_YEAR) / p_f64
        } else {
            0.0
        };
        let total_exosomatic_thermal_mech_w = softmax(active_fire_w, organic_exosomatic_w, 0.05);
        let power_per_capita_w = (profile_basal_w * 1.402062 + total_exosomatic_thermal_mech_w + explicit_wind_solar_w) as f32 as f64;
        let pi_p = power_per_capita_w / profile_basal_w;

        let pi_k0 = 0.0769230769_f64;
        let pi_k_power = pi_k0
            + 8.9230769 * (softplus(pi_p - 3.5876289, 19.4) / 0.3917526).tanh()
            + 0.9538462 * (softplus(pi_p - 4.1237113, 9.7) / 1.0309278).powf(1.95);
        let autocatalytic_deepening = 45.0 * (softplus(pi_p - 6.0, 5.0) / 14.0).tanh();
        let mut pi_k_star = pi_k_power + autocatalytic_deepening;

        let band_constraint = sigmoid(p_density_eq, 50.0, 15.0);
        pi_k_star = pi_k0 * (1.0 - band_constraint) + pi_k_star * band_constraint;

        let agri_density_eq = agri_val / area_scale;
        let agri_activation = sigmoid(agri_density_eq, 150.0, 25.0);
        let industrial_activation = sigmoid(pi_p, 5.3608247, 0.257732);
        let sedentary_capability = agri_activation.max(industrial_activation);
        let agrarian_masonry_pi_k = 2.2307692 * (agri_val.max(0.0) / (p_f64 * (2.7692308 * profile_body_mass_kg) + 1.0)).tanh() * band_constraint;
        pi_k_star = pi_k0 + (pi_k_star - pi_k0 + agrarian_masonry_pi_k) * sedentary_capability;

        let k_star = pi_k_star * profile_body_mass_kg;

        let d_capital_per_capita = (baseline_turnover * k_star - effective_depreciation_rate * capital_per_capita) * dt_in_years;
        let target_capital = (capital_per_capita + d_capital_per_capita).max(0.0) * p_f64;
        let decayed_cap = (cap_val as f64) * decay_capital;
        let next_cap = (active_settlement * target_capital + (1.0 - active_settlement) * decayed_cap) as f32;

        // Lavoisier mass conservation on net positive capital formation
        let net_added_kg = (next_cap - cap_val) as f64;
        if net_added_kg > 0.0 {
            let consumed_tonnes = net_added_kg * 1.0e-3;
            let dt_clamped = dt_in_years.clamp(0.0001, 1.0);
            if metal_ptr != 0 {
                let m_val = *((metal_ptr as *mut f32).add(i)) as f64;
                if m_val > 0.0 {
                    *((metal_ptr as *mut f32).add(i)) = (m_val - (m_val * 0.05 * dt_clamped).min(consumed_tonnes * 0.05)).max(0.0) as f32;
                }
            }
            if wood_ptr != 0 {
                let w_val = *((wood_ptr as *mut f32).add(i)) as f64;
                if w_val > 0.0 {
                    *((wood_ptr as *mut f32).add(i)) = (w_val - (w_val * 0.05 * dt_clamped).min(consumed_tonnes * 0.07)).max(0.0) as f32;
                }
            }
            if clay_ptr != 0 {
                let c_val = *((clay_ptr as *mut f32).add(i)) as f64;
                if c_val > 0.0 {
                    *((clay_ptr as *mut f32).add(i)) = (c_val - (c_val * 0.05 * dt_clamped).min(consumed_tonnes * 0.10)).max(0.0) as f32;
                }
            }
        }
        *((cap_ptr as *mut f32).add(i)) = next_cap;

        // 4. Smooth Tainter Simplification (L-stable exponential contraction when complexity overextends)
        let maintenance_drag = sigmoid(new_comp as f64, 4.0, 0.8);
        *((comp_ptr as *mut f32).add(i)) =
            (new_comp as f64 * (-0.05 * maintenance_drag * dt_in_years).exp()) as f32;
    });
}
