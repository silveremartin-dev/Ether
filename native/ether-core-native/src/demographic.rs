use crate::buffers::{AgentBufferRaw, WorldBufferRaw};
use crate::constants::*;
use crate::environmental::sigmoid;

#[inline(always)]
fn compute_climate_edible_wild_fraction_per_year(temp_c: f64, rain_mm: f64) -> f64 {
    let safe_rain = rain_mm.max(0.0);
    let forest_affinity = sigmoid(safe_rain, 450.0, 166.67) * sigmoid(temp_c, 2.0, 4.0);
    let residence_years = 4.0 + 21.0 * forest_affinity;
    let thermal_season = 0.05 + 0.95 * sigmoid(temp_c, 2.0, 5.0);
    let moisture_season = safe_rain / (safe_rain + 300.0);
    (0.0005 / residence_years) * thermal_season * moisture_season
}

#[inline(always)]
fn compute_holling_wild_harvest_gj(
    bio_natural_tons: f64,
    cell_pop: f64,
    cell_area_km2: f64,
    temp_c: f64,
    rain_mm: f64,
) -> f64 {
    if bio_natural_tons <= 0.0 || cell_pop <= 0.0 {
        return 0.0;
    }
    let safe_area = cell_area_km2.max(1e-3);
    let edible_plant_frac = compute_climate_edible_wild_fraction_per_year(temp_c, rain_mm);
    let edible_plant_gj = bio_natural_tons * edible_plant_frac * (BIOMASS_ENERGY_DENSITY_FLORA_WILD_MJ_PER_KG as f64);
    let prod_density = bio_natural_tons / safe_area;
    let herbivore_tons = 0.01 * prod_density.powf(0.75) * safe_area;
    let edible_game_gj = herbivore_tons * 0.015 * 7.0;
    let pathogen_canopy = 1.0 - 0.45 * sigmoid(temp_c, 24.0, 3.0) * sigmoid(rain_mm, 1800.0, 350.0);
    let max_edible_wild_gj = (edible_plant_gj + edible_game_gj) * pathogen_canopy;
    let edible_density = max_edible_wild_gj / safe_area;
    let per_cap_wild = (1.8 * edible_density) / (1.0 + 1.8 * 0.20 * edible_density);
    max_edible_wild_gj.min(cell_pop * per_cap_wild)
}

#[inline(always)]
fn compute_smooth_trophic_ratio(cap_per_cap: f64, fish_biomass: f64, area_scale: f64) -> f64 {
    let fish_half_sat = (250.0 * area_scale).max(1.0e-3);
    let coastal_share = (fish_biomass.max(0.0) / fish_half_sat).tanh();
    let forager_ratio = 1.0 + 0.22222222 * coastal_share;
    let agrarian_draft_expansion = 1.22 * sigmoid(cap_per_cap, 45.0, 18.0);
    let industrial_cold_chain_expansion = 5.60 * sigmoid(cap_per_cap, 1200.0, 450.0);
    forager_ratio + agrarian_draft_expansion + industrial_cold_chain_expansion
}

/// Executes one complete demographic simulation cycle across all active cohorts with default seed 42.
pub unsafe fn process_demographics(
    world: &mut WorldBufferRaw,
    agents: &mut AgentBufferRaw,
    target_cohort_size: f32,
    dt_years: f32,
) {
    process_demographics_full(world, agents, target_cohort_size, dt_years, 42);
}

/// Executes one complete demographic simulation cycle across all active cohorts.
/// Mathematically identical to `DemographicKernel.java` (Zero state-level technology reads or writes).
pub unsafe fn process_demographics_full(
    world: &mut WorldBufferRaw,
    agents: &mut AgentBufferRaw,
    target_cohort_size: f32,
    dt_years: f32,
    seed: i64,
) {
    let a_cap = agents.capacity;
    let w_cap = world.capacity;
    if a_cap == 0 || w_cap == 0 {
        return;
    }

    let dt_in_years = dt_years.max(0.0001);
    let min_mass_threshold = (target_cohort_size * 0.001).clamp(0.0001, 0.05);

    const H3_AVG_AREA_KM2: [f64; 16] = [
        4_357_449.416078381, 609_788.441794133, 86_801.780398997, 12_393.434655088,
        1_770.347654491, 252.903858182, 36.129062164, 5.161293360,
        0.737327598, 0.105332513, 0.015047502, 0.002149643,
        0.000307092, 0.000043870, 0.000006267, 0.000000895,
    ];
    let mut area_scale = 1.0_f64;
    if !world.h3_indexes.is_null() {
        let first_h3 = *world.h3_indexes as u64;
        if first_h3 != 0 {
            let res = ((first_h3 >> 52) & 0xF) as usize;
            if res <= 15 {
                area_scale = (H3_AVG_AREA_KM2[res] / 1770.49).clamp(1.0e-5, 20.0);
            }
        }
    }
    let water_half_sat = (10.0 * area_scale).max(1.0e-4);

    let c_dims = if agents.culture_dims >= 1 && agents.culture_dims <= 32 {
        agents.culture_dims
    } else {
        4
    };
    let (annual_metabolic_gj, _min_primiparity_years, gestation_energy_gj, lifespan_scale) =
        if !world.organism_profile.is_null() {
            let p = &*world.organism_profile;
            (
                p.annual_metabolic_gj.max(1e-12),
                p.min_primiparity_years.max(1e-6),
                p.gestation_energy_gj.max(1e-12),
                p.lifespan_scale.max(1e-6),
            )
        } else {
            (
                HUMAN_ANNUAL_METABOLIC_ENERGY_GJ as f64,
                HUMAN_MIN_PRIMIPARITY_AGE_YEARS as f64,
                HUMAN_GESTATION_LACTATION_ENERGY_GJ as f64,
                1.0_f64,
            )
        };

    let hex_ids = std::slice::from_raw_parts_mut(agents.hex_ids, a_cap);
    let mass = std::slice::from_raw_parts_mut(agents.mass, a_cap);
    let energy = std::slice::from_raw_parts_mut(agents.energy, a_cap);
    let sigma = std::slice::from_raw_parts_mut(agents.sigma_cost, a_cap);
    let perceived_imr_arr = if !agents.perceived_imr.is_null() {
        std::slice::from_raw_parts_mut(agents.perceived_imr, a_cap)
    } else {
        &mut []
    };
    let stage0_arr = if !agents.age_stage_0_14.is_null() {
        std::slice::from_raw_parts_mut(agents.age_stage_0_14, a_cap)
    } else {
        &mut []
    };
    let stage1_arr = if !agents.age_stage_15_44.is_null() {
        std::slice::from_raw_parts_mut(agents.age_stage_15_44, a_cap)
    } else {
        &mut []
    };
    let stage2_arr = if !agents.age_stage_45_64.is_null() {
        std::slice::from_raw_parts_mut(agents.age_stage_45_64, a_cap)
    } else {
        &mut []
    };
    let stage3_arr = if !agents.age_stage_65_plus.is_null() {
        std::slice::from_raw_parts_mut(agents.age_stage_65_plus, a_cap)
    } else {
        &mut []
    };
    let age = std::slice::from_raw_parts_mut(agents.age, a_cap);
    let births = std::slice::from_raw_parts_mut(agents.births, a_cap);
    let deaths = std::slice::from_raw_parts_mut(agents.deaths, a_cap);
    let culture_slice = std::slice::from_raw_parts(agents.culture, c_dims * a_cap);

    let food = std::slice::from_raw_parts_mut(world.food_resource, w_cap);
    let human_pop = std::slice::from_raw_parts_mut(world.human_population, w_cap);
    let bio_natural = std::slice::from_raw_parts(world.biomass_natural, w_cap);
    let bio_agri = std::slice::from_raw_parts(world.biomass_agriculture, w_cap);
    let bio_livestock = if !world.biomass_livestock.is_null() {
        std::slice::from_raw_parts(world.biomass_livestock, w_cap)
    } else {
        &[]
    };
    let bio_fish = if !world.biomass_fish.is_null() {
        std::slice::from_raw_parts(world.biomass_fish, w_cap)
    } else {
        &[]
    };
    let capital = std::slice::from_raw_parts_mut(world.resource_capital, w_cap);
    let water = std::slice::from_raw_parts(world.water_resource, w_cap);
    let temp = if !world.temperature.is_null() {
        std::slice::from_raw_parts(world.temperature, w_cap)
    } else {
        &[]
    };
    let rain = if !world.rainfall.is_null() {
        std::slice::from_raw_parts(world.rainfall, w_cap)
    } else {
        &[]
    };
    let food_consumed = std::slice::from_raw_parts_mut(world.energy_food_consumed, w_cap);
    let lifespan = if !world.lifespan.is_null() {
        std::slice::from_raw_parts_mut(world.lifespan, w_cap)
    } else {
        &mut []
    };

    for b in human_pop.iter_mut() {
        *b = 0.0;
    }

    let mut cell_demand = vec![0.0_f32; w_cap];
    let mut cell_pop = vec![0.0_f32; w_cap];
    let mut cell_satisfaction = vec![1.0_f32; w_cap];

    // Step 1: Accumulate active cohort population per cell
    for i in 0..a_cap {
        let h_idx = hex_ids[i];
        if h_idx < 0 || (h_idx as usize) >= w_cap {
            continue;
        }
        let m = mass[i];
        if m < min_mass_threshold {
            continue;
        }
        cell_pop[h_idx as usize] += m;
    }

    // Step 2: Cell-level metabolic demand and food satisfaction from physical observables
    for h in 0..w_cap {
        let pop_h = cell_pop[h];
        if pop_h > 0.0001 {
            let cap_per_cap = (capital[h] / pop_h) as f64;
            let livestock_bio = if !bio_livestock.is_empty() { bio_livestock[h] } else { 0.0 };
            let fish_bio = if !bio_fish.is_empty() { bio_fish[h] } else { 0.0 };
            let demand_trophic_factor = 1.0 + 0.15 * (cap_per_cap / 120.0).tanh();
            let demand = ((pop_h as f64)
                * annual_metabolic_gj
                * demand_trophic_factor
                * (dt_in_years as f64)) as f32;
            cell_demand[h] = demand;

            let cell_area_km2 = world.resolve_cell_area_km2(h, (1770.49 * area_scale).max(1e-3));
            let cell_temp = if !temp.is_empty() { temp[h] as f64 } else { 15.0 };
            let cell_rain = if !rain.is_empty() { rain[h] as f64 } else { 800.0 };
            let edible_nat = compute_holling_wild_harvest_gj(
                bio_natural[h] as f64,
                pop_h as f64,
                cell_area_km2,
                cell_temp,
                cell_rain,
            ) as f32;
            let edible_agri = bio_agri[h] * 0.70 * (BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG * 1e-3);
            let edible_livestock = livestock_bio * 0.15 * BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG;
            let edible_fish = fish_bio * 0.25 * BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG;
            let total_annual_food_flux_gj = edible_agri + edible_nat + edible_livestock + edible_fish;

            let food_harvest_tick_gj = total_annual_food_flux_gj * dt_in_years;
            let total_avail = food[h] + food_harvest_tick_gj;

            cell_satisfaction[h] = (total_avail / demand.max(1e-6)).clamp(0.0, 1.0);
            let consumed = total_avail.min(demand);
            let surplus = (total_avail - consumed).max(0.0);

            let storage_logistic = (cap_per_cap / 35.0).tanh() as f32;
            let storage_years = 0.083 + 1.417 * storage_logistic;
            let max_granary_cap = demand * (storage_years / dt_in_years);
            food[h] = surplus.min(max_granary_cap);
            food_consumed[h] += consumed;
        }
    }

    // Step 3: Cohort Evolution Pass
    for i in 0..a_cap {
        let h_idx = hex_ids[i];
        if h_idx < 0 || (h_idx as usize) >= w_cap {
            continue;
        }
        let h = h_idx as usize;

        let m = mass[i];
        if m < min_mass_threshold {
            hex_ids[i] = -1;
            continue;
        }

        sigma[i] = ((m as f64).powf(1.05) as f32) * 0.01;

        let total_cell_pop = m.max(cell_pop[h]);
        let cap_per_cap = (capital[h] / total_cell_pop) as f64;
        let fish_bio = if !bio_fish.is_empty() { bio_fish[h] as f64 } else { 0.0 };
        let cell_area_scale = world.resolve_area_scale(h, area_scale);
        let trophic_ratio = compute_smooth_trophic_ratio(cap_per_cap, fish_bio, cell_area_scale);

        let food_satisfaction = cell_satisfaction[h];
        let base_metabolic_need = (m as f64) * annual_metabolic_gj * (dt_in_years as f64);
        let food_taken = (base_metabolic_need * trophic_ratio * (food_satisfaction as f64)) as f32;

        let forager_weight = 1.0 - (cap_per_cap / 20.0).tanh();
        if food_taken > 0.0 && cap_per_cap < 5.0 {
            let portable_cap_ceiling = (total_cell_pop as f64) * 5.0;
            let delta_tool_kg = (food_taken as f64) * (CARCASS_MATERIAL_BYPRODUCT_FRACTION as f64) * 0.05 * forager_weight;
            capital[h] = ((capital[h] as f64) + delta_tool_kg).min(portable_cap_ceiling) as f32;
        }

        // Smooth C^infty L-stable exponential somatic energy relaxation in [0, 100] (Contract 1 dt-invariant)
        let sat_gate = sigmoid(food_satisfaction as f64, 0.80, 0.05);
        let target_energy = 100.0 * sat_gate * (food_satisfaction as f64);
        let energy_relax_rate_yr = 1.8 * sat_gate + 3.6 * (1.0 - sat_gate);
        let relax_alpha = 1.0 - (-energy_relax_rate_yr * (dt_in_years as f64)).exp();
        energy[i] = (((energy[i] as f64) + (target_energy - energy[i] as f64) * relax_alpha) as f32).clamp(0.0, 100.0);

        // 1. 4-Stage Leslie Age Structure & Siler (1979) Competing-Risks Mortality + Exact Life Table e_0
        let mut f0 = if !stage0_arr.is_empty() { stage0_arr[i] } else { 0.0 };
        let mut f1 = if !stage1_arr.is_empty() { stage1_arr[i] } else { 0.0 };
        let mut f2 = if !stage2_arr.is_empty() { stage2_arr[i] } else { 0.0 };
        let mut f3 = if !stage3_arr.is_empty() { stage3_arr[i] } else { 0.0 };
        let f_sum = f0 + f1 + f2 + f3;
        if f_sum <= 0.01 {
            let init_mod = sigmoid(cap_per_cap, 1200.0, 300.0);
            f0 = (0.38 - 0.10 * init_mod) as f32;
            f1 = (0.43 + 0.02 * init_mod) as f32;
            f2 = (0.14 + 0.05 * init_mod) as f32;
            f3 = (1.0 - f0 - f1 - f2).max(0.01);
        } else {
            f0 /= f_sum;
            f1 /= f_sum;
            f2 /= f_sum;
            f3 /= f_sum;
        }
        let m0 = (m as f64) * (f0 as f64);
        let m1 = (m as f64) * (f1 as f64);
        let m2 = (m as f64) * (f2 as f64);
        let m3 = (m as f64) * (f3 as f64);

        let cell_water = water[h] as f64;
        let water_security = 0.30 + 0.70 * (cell_water / (water_half_sat + cell_water.max(0.0)));
        let f_clean = (cap_per_cap / (cap_per_cap + 1200.0)) * water_security.min(1.0);
        let k_cap_sq = cap_per_cap * cap_per_cap;
        let f_sewer = k_cap_sq / (k_cap_sq + (2500.0 * 2500.0));
        let unsanitary_exposure = (1.0 - f_clean).max(0.0).powf(1.5) * (1.0 - 0.5 * f_sewer);
        let nutritional_stress = 1.5 - 0.5 * (food_satisfaction as f64);
        let water_stress = 1.5 - 0.5 * water_security;
        let q0 = ((0.008 + 0.295 * unsanitary_exposure) * nutritional_stress * water_stress).clamp(0.008, 0.55);

        let acute_deficit = (1.0 - food_satisfaction as f64).max(0.0);
        let deficit_mortality = if acute_deficit > 1e-4 { 0.35 * sigmoid(acute_deficit, 0.40, 0.06) } else { 0.0 };
        let energy_mortality = if energy[i] < 40.0 { 0.45 * (1.0 - sigmoid(energy[i] as f64, 15.0, 4.0)) } else { 0.0 };
        let starvation_mortality = (deficit_mortality + energy_mortality) / lifespan_scale;
        let mu_child = (0.0015 + 0.0185 * unsanitary_exposure) / lifespan_scale;
        let mu_bg = (0.0012 + 0.0138 * unsanitary_exposure) / lifespan_scale;
        let mu0 = mu_child + starvation_mortality;
        let mu1 = mu_bg + (0.0001_f64 / lifespan_scale) * (0.08_f64 * 29.5).exp() + starvation_mortality;
        let mu2 = mu_bg + (0.0001_f64 / lifespan_scale) * (0.08_f64 * 54.5).exp() + starvation_mortality;
        let mu3 = mu_bg + (0.0001_f64 / lifespan_scale) * (0.08_f64 * 78.0).exp() + starvation_mortality;

        let w0 = 14.0 * lifespan_scale;
        let w1 = 30.0 * lifespan_scale;
        let w2 = 20.0 * lifespan_scale;
        let l1 = 1.0 - q0;
        let s0_life = (-w0 * mu0).exp();
        let l15 = l1 * s0_life;
        let s1_life = (-w1 * mu1).exp();
        let l45 = l15 * s1_life;
        let s2_life = (-w2 * mu2).exp();
        let l65 = l45 * s2_life;
        let e0 = 0.5 * q0 * lifespan_scale
            + l1 * (1.0 - s0_life) / mu0.max(1e-6)
            + l15 * (1.0 - s1_life) / mu1.max(1e-6)
            + l45 * (1.0 - s2_life) / mu2.max(1e-6)
            + l65 / mu3.max(1e-6);
        if !lifespan.is_empty() {
            lifespan[h] = e0.clamp(12.0 * lifespan_scale, 110.0 * lifespan_scale) as f32;
        }

        // 2. Generational-Lag Perceived Infant Mortality (Becker 1960; Caldwell 1976; Galor & Weil 2000)
        let prev_perceived_imr = if !perceived_imr_arr.is_empty() && perceived_imr_arr[i] > 0.001 {
            perceived_imr_arr[i] as f64
        } else {
            q0
        };
        let gen_tau_years = 25.0 * lifespan_scale;
        let perceived_imr = q0 + (prev_perceived_imr - q0) * (-(dt_in_years as f64) / gen_tau_years).exp();
        if !perceived_imr_arr.is_empty() {
            perceived_imr_arr[i] = perceived_imr.clamp(0.01, 0.55) as f32;
        }

        // 3. Malthusian density feedback under Holling Type II foraging + cultivated biomass
        let kinship_natalism = if c_dims > 1 { culture_slice[a_cap + i].clamp(0.0, 1.0) } else { 0.5_f32 };
        let nutritional_factor = (0.15 + 0.85 * (energy[i] / 75.0) * food_satisfaction).clamp(0.05, 1.25);
        let cultural_fertility_mult = 0.85 + 0.30 * kinship_natalism;

        let cell_area_km2 = world.resolve_cell_area_km2(h, (1770.49 * area_scale).max(1e-3));
        let cell_temp = if !temp.is_empty() { temp[h] as f64 } else { 15.0 };
        let cell_rain = if !rain.is_empty() { rain[h] as f64 } else { 800.0 };
        let edible_nat = compute_holling_wild_harvest_gj(
            bio_natural[h] as f64,
            total_cell_pop as f64,
            cell_area_km2,
            cell_temp,
            cell_rain,
        );
        let edible_agri = (bio_agri[h] as f64) * 0.70 * ((BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG as f64) * 1e-3);
        let livestock_cell = if !bio_livestock.is_empty() { bio_livestock[h] as f64 } else { 0.0 };
        let edible_livestock = livestock_cell * 0.15 * (BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG as f64);
        let edible_fish = fish_bio * 0.25 * (BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG as f64);
        let renewable_flow = edible_nat + edible_agri + edible_livestock + edible_fish;
        let imported_food_flow_gj = (food[h] as f64) / (dt_in_years as f64).max(0.25);
        let annual_cell_prod = renewable_flow + imported_food_flow_gj;

        let body_mass_kg = (65.0 * lifespan_scale.powi(4)).max(1.0e-9);
        let pi_k = cap_per_cap.max(0.0) / body_mass_kg;
        let boserup_intensification = 1.0 + 0.36 * (pi_k / 1.230769).tanh()
            + 0.64 * sigmoid(pi_k, 25.0, 8.0);
        let carrying_capacity = ((annual_cell_prod * boserup_intensification) / annual_metabolic_gj).max(1.0);
        let malthusian_pressure = (total_cell_pop as f64) / carrying_capacity;
        let p_norm = malthusian_pressure / 0.94;
        let p_norm2 = p_norm * p_norm;
        let density_feedback = 1.0 / (1.0 + p_norm2 * p_norm2);

        // 4. Stage-1 (15-44) Replacement-Insurance Fertility & Bocquet-Appel Neolithic Transition
        let alpha0 = 1.0 / (15.0 * lifespan_scale);
        let alpha1 = 1.0 / (30.0 * lifespan_scale);
        let alpha2 = 1.0 / (20.0 * lifespan_scale);
        let agri_caloric_share = edible_agri / (renewable_flow + 1e-4);
        let neolithic_weight = sigmoid(agri_caloric_share + 0.35 * (pi_k / 0.461538).tanh(), 0.25, 0.10);
        // Exact Lotka-Leslie reproductive survival identity (Preston et al. 2001)
        let perceived_adult_surv = ((1.0 - perceived_imr) * (alpha0 / (alpha0 + mu_child)) * (alpha1 / (alpha1 + mu1))).max(0.20);
        // Becker (1960) / Caldwell (1976) stationary replacement target (~2.08-2.32):
        // Boom emerges purely from the 25-year generational lag (perceived_imr > q0) during sanitary transitions
        let desired_surv_children = 2.08 + 0.24 * (perceived_imr / 0.25).min(1.0);
        let agrarian_tfr = (desired_surv_children / perceived_adult_surv).clamp(1.5, 8.0);
        let forager_tfr = (2.35 / perceived_adult_surv).clamp(3.8, 6.2);
        let effective_tfr = ((1.0 - neolithic_weight) * forager_tfr + neolithic_weight * agrarian_tfr)
            * (nutritional_factor.min(1.0) as f64)
            * (cultural_fertility_mult as f64)
            * density_feedback;
        let stage1_birth_rate = (effective_tfr.max(0.0) / (60.0 * lifespan_scale)).min(8.0 / (60.0 * lifespan_scale));
        let new_births = (m1 * stage1_birth_rate * (dt_in_years as f64)) as f32;
        births[i] = (m1 * stage1_birth_rate) as f32;

        // 5. Maternal reproductive load
        let repro_load = new_births * (gestation_energy_gj as f32);
        let repro_food_taken = food[h].min(repro_load);
        food[h] -= repro_food_taken;
        food_consumed[h] += repro_food_taken;

        let surviving_newborns = (new_births as f64) * (1.0 - q0);
        let non_surviving_infants = (new_births as f64) - surviving_newborns;

        // 6. L-Stable 4-Stage Leslie Aging & Survival Integration
        let dt_f64 = dt_in_years as f64;

        let surv0 = (-mu0 * dt_f64).exp();
        let surv1 = (-mu1 * dt_f64).exp();
        let surv2 = (-mu2 * dt_f64).exp();
        let surv3 = (-mu3 * dt_f64).exp();

        let stay0 = (-alpha0 * dt_f64).exp();
        let stay1 = (-alpha1 * dt_f64).exp();
        let stay2 = (-alpha2 * dt_f64).exp();

        let m0_next = m0 * surv0 * stay0 + surviving_newborns;
        let m1_next = m1 * surv1 * stay1 + m0 * surv0 * (1.0 - stay0);
        let m2_next = m2 * surv2 * stay2 + m1 * surv1 * (1.0 - stay1);
        let m3_next = m3 * surv3 + m2 * surv2 * (1.0 - stay2);

        let stage_deaths = m0 * (1.0 - surv0) + m1 * (1.0 - surv1) + m2 * (1.0 - surv2) + m3 * (1.0 - surv3);
        deaths[i] = (stage_deaths + non_surviving_infants) as f32;

        let new_mass = (m0_next + m1_next + m2_next + m3_next).max(0.0) as f32;
        mass[i] = new_mass;

        if new_mass > min_mass_threshold {
            let nf0 = (m0_next as f32) / new_mass;
            let nf1 = (m1_next as f32) / new_mass;
            let nf2 = (m2_next as f32) / new_mass;
            let nf3 = (1.0 - nf0 - nf1 - nf2).max(0.0);
            if !stage0_arr.is_empty() { stage0_arr[i] = nf0; }
            if !stage1_arr.is_empty() { stage1_arr[i] = nf1; }
            if !stage2_arr.is_empty() { stage2_arr[i] = nf2; }
            if !stage3_arr.is_empty() { stage3_arr[i] = nf3; }
            age[i] = ((7.5 * (nf0 as f64) + 29.5 * (nf1 as f64) + 54.5 * (nf2 as f64) + 74.0 * (nf3 as f64)) * lifespan_scale) as f32;
        }

        human_pop[h] += mass[i];
        if mass[i] < min_mass_threshold {
            hex_ids[i] = -1;
        }
    }

    // Step 4: Dunbar Mitosis
    process_mitosis(agents, a_cap, c_dims, target_cohort_size, lifespan_scale, seed);
}

fn find_free_slot(hex_ids: &[i32], capacity: usize, hint: &mut usize) -> Option<usize> {
    for idx in *hint..capacity {
        if hex_ids[idx] == -1 {
            *hint = if idx + 1 < capacity { idx + 1 } else { 0 };
            return Some(idx);
        }
    }
    for idx in 0..*hint {
        if hex_ids[idx] == -1 {
            *hint = if idx + 1 < capacity { idx + 1 } else { 0 };
            return Some(idx);
        }
    }
    None
}

unsafe fn process_mitosis(agents: &mut AgentBufferRaw, capacity: usize, culture_dims: usize, target_cohort_size: f32, _lifespan_scale: f64, seed: i64) {
    let mass = std::slice::from_raw_parts_mut(agents.mass, capacity);
    let energy = std::slice::from_raw_parts_mut(agents.energy, capacity);
    let hex_ids = std::slice::from_raw_parts_mut(agents.hex_ids, capacity);
    let h3_indexes = std::slice::from_raw_parts_mut(agents.h3_indexes, capacity);
    let age = std::slice::from_raw_parts_mut(agents.age, capacity);
    let gen = std::slice::from_raw_parts_mut(agents.generation_count, capacity);
    let culture = std::slice::from_raw_parts_mut(agents.culture, culture_dims * capacity);
    let genetics = std::slice::from_raw_parts_mut(agents.genetics, 4 * capacity);
    let perceived_imr = if !agents.perceived_imr.is_null() { std::slice::from_raw_parts_mut(agents.perceived_imr, capacity) } else { &mut [] };
    let s0 = if !agents.age_stage_0_14.is_null() { std::slice::from_raw_parts_mut(agents.age_stage_0_14, capacity) } else { &mut [] };
    let s1 = if !agents.age_stage_15_44.is_null() { std::slice::from_raw_parts_mut(agents.age_stage_15_44, capacity) } else { &mut [] };
    let s2 = if !agents.age_stage_45_64.is_null() { std::slice::from_raw_parts_mut(agents.age_stage_45_64, capacity) } else { &mut [] };
    let s3 = if !agents.age_stage_65_plus.is_null() { std::slice::from_raw_parts_mut(agents.age_stage_65_plus, capacity) } else { &mut [] };

    let mut hint = 0;
    for i in 0..capacity {
        if hex_ids[i] == -1 {
            continue;
        }

        if mass[i] >= target_cohort_size * 1.25 && energy[i] >= 25.0 {
            if let Some(new_slot) = find_free_slot(hex_ids, capacity, &mut hint) {
                mass[new_slot] = mass[i] / 2.0;
                energy[new_slot] = energy[i];
                mass[i] /= 2.0;

                hex_ids[new_slot] = hex_ids[i];
                h3_indexes[new_slot] = h3_indexes[i];
                gen[new_slot] = gen[i] + 1;
                age[new_slot] = age[i];
                if !perceived_imr.is_empty() { perceived_imr[new_slot] = perceived_imr[i]; }
                if !s0.is_empty() { s0[new_slot] = s0[i]; }
                if !s1.is_empty() { s1[new_slot] = s1[i]; }
                if !s2.is_empty() { s2[new_slot] = s2[i]; }
                if !s3.is_empty() { s3[new_slot] = s3[i]; }

                for d in 0..4 {
                    let mut_g = ((crate::prng::next_double(seed, 0, new_slot as i64, 405 + d as i64) - 0.5) as f32) * 0.05_f32;
                    genetics[d * capacity + new_slot] = (genetics[d * capacity + i] + mut_g).clamp(0.0, 1.0);
                }
                for d in 0..culture_dims {
                    let mut_c = ((crate::prng::next_double(seed, 0, new_slot as i64, 415 + d as i64) - 0.5) as f32) * 0.05_f32;
                    culture[d * capacity + new_slot] = (culture[d * capacity + i] + mut_c).clamp(0.0, 1.0);
                }
            } else {
                break;
            }
        }
    }
}
