use crate::buffers::{AgentBufferRaw, WorldBufferRaw};
use crate::environmental::sigmoid;
use rayon::prelude::*;
use std::cell::RefCell;

struct CultureScratch {
    hex_agent_count: Vec<i32>,
    hex_culture_mean: Vec<f32>,
    spatial_anchors: Vec<f32>,
    anchor_populated: Vec<u8>,
    active_hexes: Vec<usize>,
}

thread_local! {
    static CULTURE_SCRATCH: RefCell<CultureScratch> = const {
        RefCell::new(CultureScratch {
            hex_agent_count: Vec::new(),
            hex_culture_mean: Vec::new(),
            spatial_anchors: Vec::new(),
            anchor_populated: Vec::new(),
            active_hexes: Vec::new(),
        })
    };
}

#[inline(always)]
fn get_spatial_tensor_anchor(
    elevation: &[f32],
    inst_comp: &[f32],
    human_pop: &[f32],
    capital: &[f32],
    lifespan: &[f32],
    nat_bio: &[f32],
    agri_bio: &[f32],
    hex_idx: usize,
    dimension: usize,
    area_scale: f32,
) -> f32 {
    let e_val = if hex_idx < elevation.len() { elevation[hex_idx] } else { 0.0 };
    let inst = if hex_idx < inst_comp.len() { inst_comp[hex_idx] } else { 0.0 };
    let pop = if hex_idx < human_pop.len() { human_pop[hex_idx] } else { 0.0 };
    let cap = if hex_idx < capital.len() { capital[hex_idx] } else { 0.0 };
    let cap_per_cap = if pop > 0.001 { cap / pop } else { 0.0 };
    let life_val = if hex_idx < lifespan.len() { lifespan[hex_idx] } else { 35.0 };
    let total_bio = (if hex_idx < nat_bio.len() { nat_bio[hex_idx] } else { 0.0 })
        + (if hex_idx < agri_bio.len() { agri_bio[hex_idx] * 1.0e-3 } else { 0.0 });

    match dimension {
        0 => (0.5 + (((e_val as f64) / 3500.0).tanh() as f32) * 0.35).clamp(0.0, 1.0),
        1 => {
            let clan_persistence = 1.0 - (sigmoid(cap_per_cap as f64, 120.0, 45.0) as f32);
            (0.20 + 0.60 * clan_persistence).clamp(0.0, 1.0)
        }
        2 => {
            let rugged = sigmoid(e_val as f64, 1000.0, 333.333) as f32;
            (0.50 + 0.30 * rugged).clamp(0.0, 1.0)
        }
        3 => {
            let state_cent = inst / (15.0 + inst.max(0.0));
            (0.15 + 0.70 * state_cent).clamp(0.0, 1.0)
        }
        4 => (0.10 + 0.80 * (((cap_per_cap as f64) / 250.0).tanh() as f32)).clamp(0.0, 1.0),
        5 => {
            let lowland_access = 1.0 - (sigmoid(e_val as f64, 600.0, 250.0) as f32);
            let pop_density_scale = ((pop as f64) / (5000.0 * area_scale as f64).max(1.0e-3)).tanh() as f32;
            (0.25 + 0.40 * lowland_access + 0.25 * pop_density_scale).clamp(0.0, 1.0)
        }
        6 => {
            let seshat_hierarchy = inst / (25.0 + inst.max(0.0));
            (0.10 + 0.80 * seshat_hierarchy).clamp(0.0, 1.0)
        }
        7 => {
            let malthusian_load = pop / ((100.0 * area_scale).max(1.0e-3) + total_bio.max(0.0));
            let footprint_scale = malthusian_load / (0.6 + malthusian_load);
            (0.15 + 0.75 * footprint_scale).clamp(0.0, 1.0)
        }
        8 => {
            let sanitary_transition = sigmoid(life_val as f64, 45.0, 8.333) as f32;
            (0.20 + 0.65 * sanitary_transition).clamp(0.0, 1.0)
        }
        _ => 0.5,
    }
}

/// Langevin Cultural SDE Drift and Memetic Spatial Diffusion across 6 H3 neighbors.
/// Mathematically identical to `CultureKernel.java` (Zero state-level technology reads or writes).
pub unsafe fn process_culture(
    world: &mut WorldBufferRaw,
    agents: &mut AgentBufferRaw,
    dt_years: f32,
    diffusion_rate: f32,
    forcing_rate: f32,
) {
    process_culture_full(world, agents, dt_years, diffusion_rate, forcing_rate, 0.0, 42, 1);
}

pub unsafe fn process_culture_full(
    world: &mut WorldBufferRaw,
    agents: &mut AgentBufferRaw,
    dt_years: f32,
    diffusion_rate: f32,
    forcing_rate: f32,
    mutation_rate: f32,
    seed: i64,
    tick_counter: i64,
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
        return;
    }

    let area_scale = world.resolve_fallback_area_scale(1.0e-5) as f32;
    let cell_areas = if !world.cell_area_km2.is_null() {
        std::slice::from_raw_parts(world.cell_area_km2, w_cap)
    } else {
        &[]
    };
    let area_scale_at = |idx: usize| -> f32 {
        if idx < cell_areas.len() && cell_areas[idx].is_finite() && cell_areas[idx] > 0.0 {
            ((cell_areas[idx] as f64 / crate::constants::H3_RES4_REF_AREA_KM2).clamp(1.0e-5, 20.0)) as f32
        } else {
            area_scale
        }
    };

    let dims = if agents.culture_dims >= 1 && agents.culture_dims <= 32 {
        agents.culture_dims
    } else {
        4
    };

    let hex_ids = std::slice::from_raw_parts(agents.hex_ids, a_cap);
    let culture = std::slice::from_raw_parts_mut(agents.culture, dims * a_cap);
    let elev = if !world.elevation.is_null() {
        std::slice::from_raw_parts(world.elevation, w_cap)
    } else {
        &[]
    };
    let inst_comp = if !world.institutional_complexity.is_null() {
        std::slice::from_raw_parts(world.institutional_complexity, w_cap)
    } else {
        &[]
    };
    let human_pop = if !world.human_population.is_null() {
        std::slice::from_raw_parts(world.human_population, w_cap)
    } else {
        &[]
    };
    let capital = if !world.resource_capital.is_null() {
        std::slice::from_raw_parts(world.resource_capital, w_cap)
    } else {
        &[]
    };
    let lifespan = if !world.lifespan.is_null() {
        std::slice::from_raw_parts(world.lifespan, w_cap)
    } else {
        &[]
    };
    let nat_bio = if !world.biomass_natural.is_null() {
        std::slice::from_raw_parts(world.biomass_natural, w_cap)
    } else {
        &[]
    };
    let agri_bio = if !world.biomass_agriculture.is_null() {
        std::slice::from_raw_parts(world.biomass_agriculture, w_cap)
    } else {
        &[]
    };
    let neighbors = if !world.neighbor_indexes.is_null() {
        std::slice::from_raw_parts(world.neighbor_indexes, w_cap * 6)
    } else {
        &[]
    };

    let dt = dt_years.max(0.0001);

    // Step 0: Parallel Langevin stochastic Wiener drift (contiguous per-dimension chunks, bounded to active_limit)
    if mutation_rate > 0.0 {
        let noise_coeff = ((mutation_rate as f64) * (dt as f64).sqrt()) as f32;
        culture.par_chunks_mut(a_cap).enumerate().for_each(|(d, dim_slice)| {
            for i in 0..active_limit {
                if hex_ids[i] == -1 {
                    continue;
                }
                let gaussian_noise = crate::prng::next_gaussian(seed, tick_counter, ((i as i64) << 5) | (d as i64))
                    .clamp(-3.0, 3.0) as f32;
                dim_slice[i] = (dim_slice[i] + gaussian_noise * noise_coeff).clamp(0.0, 1.0);
            }
        });
    }

    CULTURE_SCRATCH.with(|cell| {
        let mut scratch = cell.borrow_mut();
        if scratch.hex_agent_count.len() < w_cap {
            scratch.hex_agent_count.resize(w_cap, 0);
            scratch.anchor_populated.resize(w_cap, 0);
        }
        let needed_dim_cells = dims * w_cap;
        if scratch.hex_culture_mean.len() < needed_dim_cells {
            scratch.hex_culture_mean.resize(needed_dim_cells, 0.0);
            scratch.spatial_anchors.resize(needed_dim_cells, 0.0);
        }
        let CultureScratch {
            ref mut hex_agent_count,
            ref mut hex_culture_mean,
            ref mut spatial_anchors,
            ref mut anchor_populated,
            ref mut active_hexes,
        } = *scratch;
        let hex_agent_count = &mut hex_agent_count[..w_cap];
        let hex_culture_mean = &mut hex_culture_mean[..needed_dim_cells];
        let spatial_anchors = &mut spatial_anchors[..needed_dim_cells];
        let anchor_populated = &mut anchor_populated[..w_cap];
        hex_agent_count.fill(0);
        anchor_populated.fill(0);
        active_hexes.clear();

        // Step 1: Spatial aggregation into active cells (bounded to active_limit)
        for i in 0..active_limit {
            let h = hex_ids[i];
            if h >= 0 && (h as usize) < w_cap {
                let u = h as usize;
                if hex_agent_count[u] == 0 {
                    active_hexes.push(u);
                    for d in 0..dims {
                        hex_culture_mean[d * w_cap + u] = 0.0;
                    }
                }
                hex_agent_count[u] += 1;
                for d in 0..dims {
                    hex_culture_mean[d * w_cap + u] += culture[d * a_cap + i];
                }
            }
        }

        // Precompute cell means and spatial tensor anchors ONLY for active cells and their empty Ring-1 neighbors (skips ~70% ocean cells)
        for &u in active_hexes.iter() {
            let inv_count = 1.0 / (hex_agent_count[u] as f32);
            for d in 0..dims {
                hex_culture_mean[d * w_cap + u] *= inv_count;
            }
            if anchor_populated[u] == 0 {
                let a_scale = area_scale_at(u);
                for d in 0..dims {
                    spatial_anchors[d * w_cap + u] = get_spatial_tensor_anchor(
                        elev, inst_comp, human_pop, capital, lifespan, nat_bio, agri_bio, u, d, a_scale,
                    );
                }
                anchor_populated[u] = 1;
            }
            if !neighbors.is_empty() {
                let base_idx = u * 6;
                for j in 0..6 {
                    let n_idx = neighbors[base_idx + j];
                    if n_idx >= 0 && (n_idx as usize) < w_cap {
                        let nu = n_idx as usize;
                        if hex_agent_count[nu] == 0 && anchor_populated[nu] == 0 {
                            let a_scale = area_scale_at(nu);
                            for d in 0..dims {
                                let anchor = get_spatial_tensor_anchor(
                                    elev, inst_comp, human_pop, capital, lifespan, nat_bio, agri_bio, nu, d, a_scale,
                                );
                                spatial_anchors[d * w_cap + nu] = anchor;
                                hex_culture_mean[d * w_cap + nu] = anchor;
                            }
                            anchor_populated[nu] = 1;
                        }
                    }
                }
            }
        }

        // Step 2: Precompute neighbor mean sum & valid neighbor count once per active cell, then parallel diffuse
        let diff_coeff = ((diffusion_rate / 6.0) * dt).min(0.14);
        let force_coeff = (forcing_rate * dt).min(0.80);
        let mut valid_nb_count = vec![0.0_f32; w_cap];
        let mut nb_mean_sum = vec![0.0_f32; dims * w_cap];
        if !neighbors.is_empty() {
            for &u in active_hexes.iter() {
                let base_idx = u * 6;
                let mut v_cnt = 0.0_f32;
                for j in 0..6 {
                    let n_idx = neighbors[base_idx + j];
                    if n_idx >= 0 && (n_idx as usize) < w_cap {
                        let nu = n_idx as usize;
                        v_cnt += 1.0;
                        for d in 0..dims {
                            nb_mean_sum[d * w_cap + u] += hex_culture_mean[d * w_cap + nu];
                        }
                    }
                }
                valid_nb_count[u] = v_cnt;
            }
        }

        culture.par_chunks_mut(a_cap).enumerate().for_each(|(d, dim_slice)| {
            let nb_sum_row = &nb_mean_sum[d * w_cap..(d + 1) * w_cap];
            let anchor_row = &spatial_anchors[d * w_cap..(d + 1) * w_cap];
            for i in 0..active_limit {
                let h_idx = hex_ids[i];
                if h_idx < 0 || (h_idx as usize) >= w_cap {
                    continue;
                }
                let my_hex = h_idx as usize;
                let my_val = dim_slice[i];
                let delta = (nb_sum_row[my_hex] - valid_nb_count[my_hex] * my_val) * diff_coeff
                    + (anchor_row[my_hex] - my_val) * force_coeff;
                dim_slice[i] = (my_val + delta).clamp(0.0, 1.0);
            }
        });
    });
}
