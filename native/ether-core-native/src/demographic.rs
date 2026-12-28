use crate::buffers::{AgentBufferRaw, WorldBufferRaw};
use crate::constants::*;
use crate::smooth_math::sigmoid;
use rayon::prelude::*;
use std::cell::RefCell;

struct DemoScratch {
    cell_pop: Vec<f32>,
    cell_satisfaction: Vec<f32>,
    cell_renewable_flow: Vec<f32>,
    cell_edible_agri: Vec<f32>,
    cell_counts: Vec<u32>,
    cell_offsets: Vec<u32>,
    csr_cohorts: Vec<u32>,
}

thread_local! {
    static DEMO_SCRATCH: RefCell<DemoScratch> = const {
        RefCell::new(DemoScratch {
            cell_pop: Vec::new(),
            cell_satisfaction: Vec::new(),
            cell_renewable_flow: Vec::new(),
            cell_edible_agri: Vec::new(),
            cell_counts: Vec::new(),
            cell_offsets: Vec::new(),
            csr_cohorts: Vec::new(),
        })
    };
}

// Compile-time Gompertz-Siler exponential constants: exp(0.08 * {29.5, 54.5, 78.0})
const EXP_008_295: f64 = 10.590950050126402;
const EXP_008_545: f64 = 78.25713339150248;
const EXP_008_780: f64 = 512.8585094670319;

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
    let edible_game_gj = herbivore_tons * 0.015 * (BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG as f64);
    let pathogen_canopy = 1.0 - 0.45 * sigmoid(temp_c, 24.0, 3.0) * sigmoid(rain_mm, 1800.0, 350.0);
    let max_edible_wild_gj = (edible_plant_gj + edible_game_gj) * pathogen_canopy;
    let edible_density = max_edible_wild_gj / safe_area;
    let per_cap_wild = (1.8 * edible_density) / (1.0 + 1.8 * 0.20 * edible_density);
    max_edible_wild_gj.min(cell_pop * per_cap_wild)
}

#[inline(always)]
fn compute_smooth_trophic_ratio(pi_k: f64, fish_biomass: f64, area_scale: f64) -> f64 {
    let fish_half_sat = (250.0 * area_scale).max(1.0e-3);
    let coastal_share = (fish_biomass.max(0.0) / fish_half_sat).tanh();
    let forager_ratio = 1.0 + 0.22222222 * coastal_share;
    let pi_k_pos = pi_k.max(0.0);
    let exosomatic_expansion = 6.82 * (pi_k_pos / (pi_k_pos + 14.0));
    forager_ratio + exosomatic_expansion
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
    let active_limit = if agents.active_slot_limit <= a_cap {
        agents.active_slot_limit
    } else {
        a_cap
    };
    if active_limit == 0 {
        if !world.human_population.is_null() {
            std::slice::from_raw_parts_mut(world.human_population, w_cap).fill(0.0);
        }
        if !world.energy_food_consumed.is_null() {
            std::slice::from_raw_parts_mut(world.energy_food_consumed, w_cap).fill(0.0);
        }
        return;
    }

    let dt_in_years = dt_years.max(0.0001);
    let min_mass_threshold = (target_cohort_size * 0.001).clamp(0.0001, 0.05);

    let area_scale = world.resolve_fallback_area_scale(1.0e-5);

    let c_dims = if agents.culture_dims >= 1 && agents.culture_dims <= 32 {
        agents.culture_dims
    } else {
        4
    };
    let (annual_metabolic_gj, _min_primiparity_years, gestation_energy_gj, lifespan_scale, body_mass_kg, basal_info_bits) =
        if !world.organism_profile.is_null() {
            let p = &*world.organism_profile;
            let ls = p.lifespan_scale.max(1e-6);
            let bm = if p.adult_body_mass_kg > 0.0 { p.adult_body_mass_kg } else { 65.0 * ls.powi(4) };
            let bib = if p.basal_info_bits > 0.0 { p.basal_info_bits } else { 1000.0 };
            (
                p.annual_metabolic_gj.max(1e-12),
                p.min_primiparity_years.max(1e-6),
                p.gestation_energy_gj.max(1e-12),
                ls,
                bm.max(1e-9),
                bib.max(1.0),
            )
        } else {
            (
                HUMAN_ANNUAL_METABOLIC_ENERGY_GJ as f64,
                HUMAN_MIN_PRIMIPARITY_AGE_YEARS as f64,
                HUMAN_GESTATION_LACTATION_ENERGY_GJ as f64,
                1.0_f64,
                65.0_f64,
                1000.0_f64,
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
    let fert_ptr = world.fertility as usize;
    let human_cap_ptr = world.human_capital as usize;
    let info_bits_arr = if !world.information_bits.is_null() {
        std::slice::from_raw_parts(world.information_bits, w_cap)
    } else {
        &[]
    };
    let info_log_arr = if !world.information_bits_log.is_null() {
        std::slice::from_raw_parts(world.information_bits_log, w_cap)
    } else {
        &[]
    };

    human_pop.fill(0.0);
    food_consumed.fill(0.0);

    DEMO_SCRATCH.with(|cell| {
        let mut scratch = cell.borrow_mut();
        if scratch.cell_pop.len() < w_cap {
            scratch.cell_pop.resize(w_cap, 0.0);
            scratch.cell_satisfaction.resize(w_cap, 1.0);
            scratch.cell_renewable_flow.resize(w_cap, 0.0);
            scratch.cell_edible_agri.resize(w_cap, 0.0);
            scratch.cell_counts.resize(w_cap, 0);
            scratch.cell_offsets.resize(w_cap + 1, 0);
        }
        let DemoScratch {
            ref mut cell_pop,
            ref mut cell_satisfaction,
            ref mut cell_renewable_flow,
            ref mut cell_edible_agri,
            ref mut cell_counts,
            ref mut cell_offsets,
            ref mut csr_cohorts,
        } = *scratch;
        let cell_pop = &mut cell_pop[..w_cap];
        let cell_satisfaction = &mut cell_satisfaction[..w_cap];
        let cell_renewable_flow = &mut cell_renewable_flow[..w_cap];
        let cell_edible_agri = &mut cell_edible_agri[..w_cap];
        let cell_counts = &mut cell_counts[..w_cap];
        let cell_offsets = &mut cell_offsets[..=w_cap];
        cell_pop.fill(0.0);
        cell_satisfaction.fill(1.0);
        cell_renewable_flow.fill(0.0);
        cell_edible_agri.fill(0.0);
        cell_counts.fill(0);

        // Step 1: Accumulate active cohort population and CSR bucket counts per cell
        let mut total_active_cohorts: usize = 0;
        for i in 0..active_limit {
            let h_idx = hex_ids[i];
            if h_idx < 0 || (h_idx as usize) >= w_cap {
                continue;
            }
            let m = mass[i];
            if m < min_mass_threshold {
                hex_ids[i] = -1;
                continue;
            }
            let h = h_idx as usize;
            cell_pop[h] += m;
            cell_counts[h] += 1;
            total_active_cohorts += 1;
        }
        if total_active_cohorts == 0 {
            agents.active_slot_limit = 0;
            return;
        }
        cell_offsets[0] = 0;
        for h in 0..w_cap {
            cell_offsets[h + 1] = cell_offsets[h] + cell_counts[h];
        }
        if csr_cohorts.len() < total_active_cohorts {
            csr_cohorts.resize(total_active_cohorts, 0);
        }
        cell_counts.copy_from_slice(&cell_offsets[..w_cap]);
        for i in 0..active_limit {
            let h_idx = hex_ids[i];
            if h_idx >= 0 && (h_idx as usize) < w_cap {
                let h = h_idx as usize;
                let dst = cell_counts[h] as usize;
                csr_cohorts[dst] = i as u32;
                cell_counts[h] = (dst + 1) as u32;
            }
        }
        let csr_ro: &[u32] = &csr_cohorts[..total_active_cohorts];
        let offsets_ro: &[u32] = &cell_offsets[..=w_cap];

        // Step 2: Parallel cell-level metabolic demand and food satisfaction from physical observables
        let world_ref: &WorldBufferRaw = &*world;
        let cap_ro: &[f32] = &*capital;
        let fallback_area_km2 = (H3_RES4_REF_AREA_KM2 * area_scale).max(1e-3);
        let food_ptr = food.as_mut_ptr() as usize;
        let food_cons_ptr = food_consumed.as_mut_ptr() as usize;
        let sat_ptr = cell_satisfaction.as_mut_ptr() as usize;
        let ren_ptr = cell_renewable_flow.as_mut_ptr() as usize;
        let agr_ptr = cell_edible_agri.as_mut_ptr() as usize;

        (0..w_cap).into_par_iter().with_min_len(256).for_each(|h| {
            let pop_h = cell_pop[h];
            if pop_h > 0.0001 {
                let cap_per_cap = (cap_ro[h] / pop_h) as f64;
                let livestock_bio = if !bio_livestock.is_empty() { bio_livestock[h] } else { 0.0 };
                let fish_bio = if !bio_fish.is_empty() { bio_fish[h] } else { 0.0 };
                let demand_trophic_factor = 1.0 + 0.15 * (cap_per_cap / 120.0).tanh();
                let demand = ((pop_h as f64)
                    * annual_metabolic_gj
                    * demand_trophic_factor
                    * (dt_in_years as f64)) as f32;

                let cell_area_km2 = world_ref.resolve_cell_area_km2(h, fallback_area_km2);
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

                *(ren_ptr as *mut f32).add(h) = total_annual_food_flux_gj;
                *(agr_ptr as *mut f32).add(h) = edible_agri;

                let food_harvest_tick_gj = total_annual_food_flux_gj * dt_in_years;
                let food_h_ptr = (food_ptr as *mut f32).add(h);
                let total_avail = *food_h_ptr + food_harvest_tick_gj;

                *(sat_ptr as *mut f32).add(h) = (total_avail / demand.max(1e-6)).clamp(0.0, 1.0);
                let consumed = total_avail.min(demand);
                let surplus = (total_avail - consumed).max(0.0);

                let storage_logistic = (cap_per_cap / 35.0).tanh() as f32;
                let storage_years = 0.083 + 1.417 * storage_logistic;
                let max_granary_cap = demand * (storage_years / dt_in_years);
                *food_h_ptr = surplus.min(max_granary_cap);
                *(food_cons_ptr as *mut f32).add(h) = consumed / dt_in_years;
            }
        });

        // Tick-invariant constants hoisted outside Step 3 cohort loop
        let dt_f64 = dt_in_years as f64;
        let gen_tau_years = 25.0 * lifespan_scale;
        let gen_decay = (-dt_f64 / gen_tau_years).exp();
        let w0 = 14.0 * lifespan_scale;
        let w1 = 30.0 * lifespan_scale;
        let w2 = 20.0 * lifespan_scale;
        let alpha0 = 1.0 / (15.0 * lifespan_scale);
        let alpha1 = 1.0 / (30.0 * lifespan_scale);
        let alpha2 = 1.0 / (20.0 * lifespan_scale);
        let stay0 = (-alpha0 * dt_f64).exp();
        let stay1 = (-alpha1 * dt_f64).exp();
        let stay2 = (-alpha2 * dt_f64).exp();
        let gompertz_1 = (0.0001_f64 / lifespan_scale) * EXP_008_295;
        let gompertz_2 = (0.0001_f64 / lifespan_scale) * EXP_008_545;
        let gompertz_3 = (0.0001_f64 / lifespan_scale) * EXP_008_780;
        let inv_food_horizon = 1.0 / dt_f64.max(0.25);

        // Step 3: Cell-Bucketed CSR Parallel Cohort Evolution Pass (100% bitwise parity with DemographicKernel.java)
        let cap_ptr = capital.as_mut_ptr() as usize;
        let life_ptr = if !lifespan.is_empty() { lifespan.as_mut_ptr() as usize } else { 0 };
        let hp_ptr = human_pop.as_mut_ptr() as usize;
        let hex_ptr = hex_ids.as_mut_ptr() as usize;
        let mass_ptr = mass.as_mut_ptr() as usize;
        let sigma_ptr = sigma.as_mut_ptr() as usize;
        let energy_ptr = energy.as_mut_ptr() as usize;
        let births_ptr = births.as_mut_ptr() as usize;
        let deaths_ptr = deaths.as_mut_ptr() as usize;
        let age_ptr = age.as_mut_ptr() as usize;
        let imr_ptr = if !perceived_imr_arr.is_empty() { perceived_imr_arr.as_mut_ptr() as usize } else { 0 };
        let s0_ptr = if !stage0_arr.is_empty() { stage0_arr.as_mut_ptr() as usize } else { 0 };
        let s1_ptr = if !stage1_arr.is_empty() { stage1_arr.as_mut_ptr() as usize } else { 0 };
        let s2_ptr = if !stage2_arr.is_empty() { stage2_arr.as_mut_ptr() as usize } else { 0 };
        let s3_ptr = if !stage3_arr.is_empty() { stage3_arr.as_mut_ptr() as usize } else { 0 };
        let cell_pop_ro: &[f32] = &*cell_pop;
        let cell_sat_ro: &[f32] = &*cell_satisfaction;
        let cell_ren_ro: &[f32] = &*cell_renewable_flow;
        let cell_agr_ro: &[f32] = &*cell_edible_agri;
        let world_addr = world_ref as *const WorldBufferRaw as usize;

        (0..w_cap).into_par_iter().with_min_len(64).for_each(|h| {
            let start = offsets_ro[h] as usize;
            let end = offsets_ro[h + 1] as usize;
            if start == end {
                return;
            }
            let w_ro = unsafe { &*(world_addr as *const WorldBufferRaw) };
            let cap_h = unsafe { &mut *(cap_ptr as *mut f32).add(h) };
            let food_h = unsafe { &mut *(food_ptr as *mut f32).add(h) };
            let food_cons_h = unsafe { &mut *(food_cons_ptr as *mut f32).add(h) };
            let hp_h = unsafe { &mut *(hp_ptr as *mut f32).add(h) };
            let fish_bio = if !bio_fish.is_empty() { bio_fish[h] as f64 } else { 0.0 };
            let cell_area_scale = unsafe { w_ro.resolve_area_scale(h, area_scale) };
            let food_satisfaction = cell_sat_ro[h];
            // Hoist cell-invariant somatic energy, water security, medical knowledge & deficit mortality out of cohort loop
            let sat_gate = sigmoid(food_satisfaction as f64, 0.80, 0.05);
            let target_energy = 100.0 * sat_gate * (food_satisfaction as f64);
            let energy_relax_rate_yr = 1.8 * sat_gate + 3.6 * (1.0 - sat_gate);
            let relax_alpha = 1.0 - (-energy_relax_rate_yr * dt_f64).exp();
            let cell_water = water[h] as f64;
            let water_half_sat = (10.0 * cell_area_scale).max(1.0e-4);
            let water_security = 0.30 + 0.70 * (cell_water / (water_half_sat + cell_water.max(0.0)));
            let log10_pi_info = if h < info_log_arr.len() && info_log_arr[h] > 0.0 {
                (info_log_arr[h] as f64) * std::f64::consts::LOG10_E
            } else {
                let info_bits = if h < info_bits_arr.len() { (info_bits_arr[h] as f64).max(0.0) } else { 0.0 };
                let pi_info = info_bits / basal_info_bits;
                (1.0 + pi_info).log10()
            };
            let nutritional_stress = 1.5 - 0.5 * (food_satisfaction as f64);
            let acute_deficit = (1.0 - food_satisfaction as f64).max(0.0);
            let deficit_mortality = if acute_deficit > 1e-4 { 0.35 * sigmoid(acute_deficit, 0.40, 0.06) } else { 0.0 };

            for &ci in &csr_ro[start..end] {
                let i = ci as usize;
                let hex_i = unsafe { &mut *(hex_ptr as *mut i32).add(i) };
                let mass_i = unsafe { &mut *(mass_ptr as *mut f32).add(i) };
                let sigma_i = unsafe { &mut *(sigma_ptr as *mut f32).add(i) };
                let energy_i = unsafe { &mut *(energy_ptr as *mut f32).add(i) };
                let births_i = unsafe { &mut *(births_ptr as *mut f32).add(i) };
                let deaths_i = unsafe { &mut *(deaths_ptr as *mut f32).add(i) };
                let age_i = unsafe { &mut *(age_ptr as *mut f32).add(i) };

                let m = *mass_i;
                *sigma_i = ((m as f64).powf(1.05) as f32) * 0.01;

                let total_cell_pop = m.max(cell_pop_ro[h]);
                let cap_per_cap = (*cap_h / total_cell_pop) as f64;
                let pi_k = cap_per_cap.max(0.0) / body_mass_kg;
                let trophic_ratio = compute_smooth_trophic_ratio(pi_k, fish_bio, cell_area_scale);

                let base_metabolic_need = (m as f64) * annual_metabolic_gj * dt_f64;
                let food_taken = (base_metabolic_need * trophic_ratio * (food_satisfaction as f64)) as f32;

                // Smooth Total Anatomical Exploitation (Binford 1978, Speth 1983): portable tools/nests bounded by Pi_K <= 0.076923
                if food_taken > 0.0 && pi_k < 0.076923 {
                    let forager_weight = 1.0 - (pi_k / 0.307692).tanh();
                    let portable_cap_ceiling = (total_cell_pop as f64) * (0.076923 * body_mass_kg);
                    let delta_tool_kg = (food_taken as f64) * (CARCASS_MATERIAL_BYPRODUCT_FRACTION as f64) * 0.05 * forager_weight;
                    *cap_h = ((*cap_h as f64) + delta_tool_kg).min(portable_cap_ceiling) as f32;
                }

                // Smooth C^infty L-stable exponential somatic energy relaxation in [0, 100] (Contract 1 dt-invariant)
                *energy_i = (((*energy_i as f64) + (target_energy - *energy_i as f64) * relax_alpha) as f32).clamp(0.0, 100.0);

                // 1. 4-Stage Leslie Age Structure & Siler (1979) Competing-Risks Mortality + Exact Life Table e_0
                let mut f0 = if s0_ptr != 0 { unsafe { *(s0_ptr as *const f32).add(i) } } else { 0.0 };
                let mut f1 = if s1_ptr != 0 { unsafe { *(s1_ptr as *const f32).add(i) } } else { 0.0 };
                let mut f2 = if s2_ptr != 0 { unsafe { *(s2_ptr as *const f32).add(i) } } else { 0.0 };
                let mut f3 = if s3_ptr != 0 { unsafe { *(s3_ptr as *const f32).add(i) } } else { 0.0 };
            let f_sum = f0 + f1 + f2 + f3;
            if f_sum <= 0.01 {
                let init_mod = sigmoid(pi_k, 18.461538, 4.615385);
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

            // Omran (1971) / Cutler & Miller (2005) / Deaton (2013): sanitary water filtration & municipal sewerage
            // require BOTH physical capital (pi_k) and public-health engineering know-how (log10_pi_info ~ 2.35).
            let modern_medicine = sigmoid(log10_pi_info, 3.35, 0.30) * sigmoid(pi_k, 20.0, 6.0);
            let sanitation_know_how = sigmoid(log10_pi_info, 2.35, 0.25);
            let f_clean = (sanitation_know_how * (pi_k / (pi_k + 35.0)) * water_security.min(1.0) + 0.55 * modern_medicine).min(1.0);
            let pi_k_sq = pi_k * pi_k;
            let f_sewer = sanitation_know_how * (pi_k_sq / (pi_k_sq + (45.0 * 45.0)));
            let one_minus_clean = (1.0 - f_clean).max(0.0);
            let unsanitary_exposure = one_minus_clean * one_minus_clean.sqrt()
                * (1.0 - 0.5 * f_sewer);
            let water_stress = 1.0 + 0.5 * (1.0 - water_security) * (1.0 - 0.70 * f_clean);
            let q0 = ((0.005 + 0.295 * unsanitary_exposure) * nutritional_stress * water_stress).clamp(0.005, 0.55);

            // Unsanitized urban crowding endemic disease hazard (McNeill 1976; Woods 2003; Contract 3 intensive density)
            let pop_density_km2 = (total_cell_pop as f64) / w_ro.resolve_cell_area_km2(h, fallback_area_km2).max(1e-3);
            let crowding_disease_hazard = (0.016 * (pop_density_km2 / 250.0).tanh() * (1.0 - f_sewer) * (1.0 - 0.85 * modern_medicine)) / lifespan_scale;

            let energy_mortality = if *energy_i < 40.0 { 0.45 * (1.0 - sigmoid(*energy_i as f64, 15.0, 4.0)) } else { 0.0 };
            let starvation_mortality = (deficit_mortality + energy_mortality) / lifespan_scale;
            let med_adult_factor = 1.0 - 0.55 * modern_medicine;
            let med_senescence_factor = 1.0 - 0.32 * modern_medicine;
            let mu_child = ((0.0012 + 0.0185 * unsanitary_exposure) * med_adult_factor) / lifespan_scale + crowding_disease_hazard;
            let mu_bg = ((0.0010 + 0.0138 * unsanitary_exposure) * med_adult_factor) / lifespan_scale + crowding_disease_hazard * 0.75;
            let mu0 = mu_child + starvation_mortality;
            let mu1 = mu_bg + gompertz_1 * med_adult_factor + starvation_mortality;
            let mu2 = mu_bg + gompertz_2 * med_senescence_factor + starvation_mortality;
            let mu3 = mu_bg + gompertz_3 * med_senescence_factor + starvation_mortality;

            let l1 = 1.0 - q0;
            let s0_life = (-w0 * mu0).exp();
            let l15 = l1 * s0_life;
            let s1_life = (-w1 * mu1).exp();
            let l45 = l15 * s1_life;
            let s2_life = (-w2 * mu2).exp();
            let l65 = l45 * s2_life;
            let e0 = (0.5 * q0 + l1) * lifespan_scale
                + l1 * (1.0 - s0_life) / mu0.max(1e-6)
                + l15 * (1.0 - s1_life) / mu1.max(1e-6)
                + l45 * (1.0 - s2_life) / mu2.max(1e-6)
                + l65 / mu3.max(1e-6);
            if life_ptr != 0 {
                unsafe { *(life_ptr as *mut f32).add(h) = e0.clamp(12.0 * lifespan_scale, 110.0 * lifespan_scale) as f32; }
            }

            // 2. Generational-Lag Perceived Infant & Child Mortality (Becker 1960; Caldwell 1976; Chesnais 1992; Lee 2003)
            let init_perceived_imr = (q0 + 0.24 * modern_medicine).min(0.32);
            let prev_perceived_imr = if imr_ptr != 0 {
                let cur_imr = unsafe { *(imr_ptr as *const f32).add(i) };
                if cur_imr > 0.001 { cur_imr as f64 } else { init_perceived_imr }
            } else {
                init_perceived_imr
            };
            let perceived_imr = q0 + (prev_perceived_imr - q0) * gen_decay;
            if imr_ptr != 0 {
                unsafe { *(imr_ptr as *mut f32).add(i) = perceived_imr.clamp(0.01, 0.55) as f32; }
            }

            // 3. Malthusian density feedback under Holling Type II foraging + cultivated biomass (reusing Step 2 cache)
            let kinship_natalism = if c_dims > 1 { culture_slice[a_cap + i].clamp(0.0, 1.0) } else { 0.5_f32 };
            let nutritional_factor = (0.15 + 0.85 * (*energy_i / 75.0) * food_satisfaction).clamp(0.05, 1.25);
            let cultural_fertility_mult = 0.85 + 0.30 * kinship_natalism;

            let renewable_flow = cell_ren_ro[h] as f64;
            let edible_agri = cell_agr_ro[h] as f64;
            let imported_food_flow_gj = (*food_h as f64) * inv_food_horizon;
            let annual_cell_prod = renewable_flow + imported_food_flow_gj;

            // Contract 4 Single-Responsibility: EnvironmentalKernel + SoilNutrientNPKEngine own agricultural intensification
            let carrying_capacity = (annual_cell_prod / annual_metabolic_gj).max(1.0);
            let malthusian_pressure = (total_cell_pop as f64) / carrying_capacity;
            let p_norm = malthusian_pressure / 0.94;
            let p_norm2 = p_norm * p_norm;
            let density_feedback = 1.0 / (1.0 + p_norm2 * p_norm2);

            // 4. Stage-1 (15-44) Replacement-Insurance Fertility, Chesnais-Lee Generational Lag & Bocquet-Appel Transition
            let agri_caloric_share = edible_agri / (renewable_flow + 1e-4);
            let neolithic_weight = sigmoid(agri_caloric_share + 0.35 * (pi_k / 0.461538).tanh(), 0.25, 0.10);
            let perceived_mu_child = mu_child.max((0.065 * perceived_imr) / lifespan_scale);
            let perceived_mu_adult = mu1.max((0.045 * perceived_imr) / lifespan_scale + gompertz_1 * med_adult_factor);
            let perceived_adult_surv = ((1.0 - perceived_imr) * (alpha0 / (alpha0 + perceived_mu_child)) * (alpha1 / (alpha1 + perceived_mu_adult))).max(0.20);
            // Becker (1960) / Caldwell (1976) / Galor & Weil (2000) Quantity-Quality Trade-off (100% exact Java-Rust parity, zero sigmoids)
            let human_cap_yr = if human_cap_ptr != 0 {
                (unsafe { *(human_cap_ptr as *const f32).add(h) } as f64).max(0.0)
            } else {
                (log10_pi_info - 1.5).max(0.0) * 3.8
            };
            let h_norm = human_cap_yr / 9.5;
            let quantity_quality_atten = 1.0 - 0.30 * ((h_norm * h_norm) / (1.0 + h_norm * h_norm));
            let desired_surv_children = (2.02 + 0.10 * (perceived_imr / 0.25).min(1.0)) * quantity_quality_atten;
            let agrarian_tfr = (desired_surv_children / perceived_adult_surv).clamp(1.15, 8.0);
            let forager_tfr = (2.35 / perceived_adult_surv).clamp(3.8, 6.2);
            let effective_tfr = ((1.0 - neolithic_weight) * forager_tfr + neolithic_weight * agrarian_tfr)
                * (nutritional_factor.min(1.0) as f64)
                * (cultural_fertility_mult as f64)
                * density_feedback;
            if fert_ptr != 0 {
                unsafe { *(fert_ptr as *mut f32).add(h) = effective_tfr.clamp(0.5, 9.0) as f32; }
            }
            let stage1_birth_rate = (effective_tfr.max(0.0) / (60.0 * lifespan_scale)).min(8.0 / (60.0 * lifespan_scale));
            let new_births = (m1 * stage1_birth_rate * dt_f64) as f32;
            *births_i = (m1 * stage1_birth_rate) as f32;

            // 5. Maternal reproductive load (acute starvation bounds viable live births)
            let repro_load = new_births * (gestation_energy_gj as f32);
            let repro_food_taken = (*food_h).min(repro_load);
            *food_h -= repro_food_taken;
            *food_cons_h += repro_food_taken / dt_in_years;
            let maternal_viability = if repro_load > 1.0e-6 && food_satisfaction < 0.5 {
                (0.35 + 0.65 * ((repro_food_taken / repro_load) as f64)).clamp(0.35, 1.0)
            } else {
                1.0
            };

            let surviving_newborns = (new_births as f64) * maternal_viability * (1.0 - q0);
            let non_surviving_infants = (new_births as f64) - surviving_newborns;

            // 6. L-Stable 4-Stage Leslie Aging & Survival Integration
            let surv0 = (-mu0 * dt_f64).exp();
            let surv1 = (-mu1 * dt_f64).exp();
            let surv2 = (-mu2 * dt_f64).exp();
            let surv3 = (-mu3 * dt_f64).exp();

            let m0_next = m0 * surv0 * stay0 + surviving_newborns;
            let m1_next = m1 * surv1 * stay1 + m0 * surv0 * (1.0 - stay0);
            let m2_next = m2 * surv2 * stay2 + m1 * surv1 * (1.0 - stay1);
            let m3_next = m3 * surv3 + m2 * surv2 * (1.0 - stay2);

            let stage_deaths = m0 * (1.0 - surv0) + m1 * (1.0 - surv1) + m2 * (1.0 - surv2) + m3 * (1.0 - surv3);
            *deaths_i = ((stage_deaths + non_surviving_infants) / dt_f64) as f32;

            let new_mass = (m0_next + m1_next + m2_next + m3_next).max(0.0) as f32;
            *mass_i = new_mass;

            if new_mass > min_mass_threshold {
                let nf0 = (m0_next as f32) / new_mass;
                let nf1 = (m1_next as f32) / new_mass;
                let nf2 = (m2_next as f32) / new_mass;
                let nf3 = (1.0 - nf0 - nf1 - nf2).max(0.0);
                if s0_ptr != 0 { unsafe { *(s0_ptr as *mut f32).add(i) = nf0; } }
                if s1_ptr != 0 { unsafe { *(s1_ptr as *mut f32).add(i) = nf1; } }
                if s2_ptr != 0 { unsafe { *(s2_ptr as *mut f32).add(i) = nf2; } }
                if s3_ptr != 0 { unsafe { *(s3_ptr as *mut f32).add(i) = nf3; } }
                *age_i = ((7.5 * (nf0 as f64) + 29.5 * (nf1 as f64) + 54.5 * (nf2 as f64) + 74.0 * (nf3 as f64)) * lifespan_scale) as f32;
            }

            if *mass_i < min_mass_threshold {
                *hex_i = -1;
                *mass_i = 0.0;
                *births_i = 0.0;
                *deaths_i = 0.0;
            } else {
                *hp_h += *mass_i;
            }
            }
        });
    });

    // Step 4: Dunbar Mitosis
    process_mitosis(agents, a_cap, active_limit, c_dims, target_cohort_size, lifespan_scale, seed);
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

unsafe fn process_mitosis(agents: &mut AgentBufferRaw, capacity: usize, active_limit: usize, culture_dims: usize, target_cohort_size: f32, _lifespan_scale: f64, seed: i64) {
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

    let mut pre_limit = active_limit.min(capacity);
    while pre_limit > 0 && hex_ids[pre_limit - 1] == -1 {
        pre_limit -= 1;
    }
    let mut post_limit = pre_limit;
    let mut hint = 0usize;
    for i in 0..pre_limit {
        if hex_ids[i] == -1 {
            continue;
        }

        if mass[i] >= target_cohort_size * 1.25 && energy[i] >= 25.0 {
            if let Some(new_slot) = find_free_slot(hex_ids, capacity, &mut hint) {
                if new_slot + 1 > post_limit {
                    post_limit = new_slot + 1;
                }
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
    agents.active_slot_limit = post_limit;
}
