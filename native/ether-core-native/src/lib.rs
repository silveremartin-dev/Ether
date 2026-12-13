#![allow(clippy::missing_safety_doc, clippy::too_many_arguments, clippy::needless_range_loop)]

pub mod buffers;
pub mod constants;
pub mod culture;
pub mod demographic;
pub mod environmental;
pub mod flux;
pub mod operators;
pub mod prng;
pub mod tier1_batch;
pub mod urban;

use buffers::{AgentBufferRaw, WorldBufferRaw};
use operators::Stratum2BuffersRaw;
use tier1_batch::Tier1BatchBuffersRaw;
use std::ffi::c_float;

/// Complete FFI Export: Advances the full demographic & metabolic cycle in Rust.
#[no_mangle]
pub unsafe extern "C" fn ether_demographic_tick(
    world_ptr: *mut WorldBufferRaw,
    agents_ptr: *mut AgentBufferRaw,
    target_cohort_size: c_float,
    dt_years: c_float,
) {
    if world_ptr.is_null() || agents_ptr.is_null() { return; }
    demographic::process_demographics(&mut *world_ptr, &mut *agents_ptr, target_cohort_size, dt_years);
}

/// Complete FFI Export: Advances the full demographic & metabolic cycle in Rust with explicit scenario seed.
#[no_mangle]
pub unsafe extern "C" fn ether_demographic_tick_full(
    world_ptr: *mut WorldBufferRaw,
    agents_ptr: *mut AgentBufferRaw,
    target_cohort_size: c_float,
    dt_years: c_float,
    seed: i64,
) {
    if world_ptr.is_null() || agents_ptr.is_null() { return; }
    demographic::process_demographics_full(&mut *world_ptr, &mut *agents_ptr, target_cohort_size, dt_years, seed);
}

/// Complete FFI Export: Advances the Photosynthetic Farquhar FvCB & Biomass simulation.
#[no_mangle]
pub unsafe extern "C" fn ether_environmental_tick(world_ptr: *mut WorldBufferRaw, dt_years: c_float) {
    if world_ptr.is_null() { return; }
    environmental::process_environmental(&mut *world_ptr, dt_years);
}

/// Complete FFI Export: Advances Urban Agglomeration & Tainter Institutional Entropy.
#[no_mangle]
pub unsafe extern "C" fn ether_urban_tick(world_ptr: *mut WorldBufferRaw, dt_years: c_float) {
    if world_ptr.is_null() { return; }
    urban::process_urban(&mut *world_ptr, dt_years);
}

/// Complete FFI Export: Advances Finite-Volume Hexagonal Trade & Resource Diffusion.
#[no_mangle]
pub unsafe extern "C" fn ether_flux_tick(world_ptr: *mut WorldBufferRaw, dt_seconds: c_float) {
    if world_ptr.is_null() { return; }
    flux::process_flux(&mut *world_ptr, dt_seconds);
}

/// Complete FFI Export: Advances Cultural Langevin SDE Drift and Tensor Anchoring.
#[no_mangle]
pub unsafe extern "C" fn ether_culture_tick(
    world_ptr: *mut WorldBufferRaw,
    agents_ptr: *mut AgentBufferRaw,
    dt_years: c_float,
    diffusion_rate: c_float,
    forcing_rate: c_float,
) {
    if world_ptr.is_null() || agents_ptr.is_null() { return; }
    culture::process_culture(&mut *world_ptr, &mut *agents_ptr, dt_years, diffusion_rate, forcing_rate);
}

/// Complete FFI Export: Advances Cultural Langevin SDE Drift and Tensor Anchoring with explicit stochastic parameters.
#[no_mangle]
pub unsafe extern "C" fn ether_culture_tick_full(
    world_ptr: *mut WorldBufferRaw,
    agents_ptr: *mut AgentBufferRaw,
    dt_years: c_float,
    diffusion_rate: c_float,
    forcing_rate: c_float,
    mutation_rate: c_float,
    seed: i64,
    tick_counter: i64,
) {
    if world_ptr.is_null() || agents_ptr.is_null() { return; }
    culture::process_culture_full(&mut *world_ptr, &mut *agents_ptr, dt_years, diffusion_rate, forcing_rate, mutation_rate, seed, tick_counter);
}

/// Complete FFI Export: Advances all enabled Stratum 2 Universal Collective Law Operators in parallel Rust.
#[no_mangle]
pub unsafe extern "C" fn ether_stratum2_operators_tick(
    world_ptr: *mut WorldBufferRaw,
    s2_ptr: *mut Stratum2BuffersRaw,
    dt_years: c_float,
) {
    if world_ptr.is_null() || s2_ptr.is_null() { return; }
    operators::process_stratum2_operators(&mut *world_ptr, &mut *s2_ptr, dt_years);
}

/// Complete FFI Export: Executes the native cohort-accelerated Phase 1 kernels
/// (Demographic Law 4 and Culture Law 5) in a single Panama FFM downcall.
/// Laws 1 (EnvironmentalKernel), 2 (ActivityAllocationKernel), 3 (ThermodynamicCapitalKernel),
/// and 5 transport (NetworkFlowKernel) are executed once in Java to preserve exact
/// Java-Rust parity with zero double-counting or legacy kStar/packGate overwrites.
#[no_mangle]
pub unsafe extern "C" fn ether_phase1_tick(
    world_ptr: *mut WorldBufferRaw,
    agents_ptr: *mut AgentBufferRaw,
    dt_years: c_float,
    _dt_seconds: c_float,
    target_cohort_size: c_float,
    demog_seed: i64,
    diffusion_rate: c_float,
    forcing_rate: c_float,
    mutation_rate: c_float,
    culture_seed: i64,
    tick_counter: i64,
) {
    if world_ptr.is_null() || agents_ptr.is_null() { return; }
    let w = &mut *world_ptr;
    let a = &mut *agents_ptr;
    demographic::process_demographics_full(w, a, target_cohort_size, dt_years, demog_seed);
    culture::process_culture_full(w, a, dt_years, diffusion_rate, forcing_rate, mutation_rate, culture_seed, tick_counter);
}

/// Complete FFI Export: Executes enabled Tier 1 whole-buffer biophysical engines in parallel Rayon passes.
#[no_mangle]
pub unsafe extern "C" fn ether_tier1_batch_tick(
    world_ptr: *mut WorldBufferRaw,
    t1_ptr: *mut Tier1BatchBuffersRaw,
    dt_years: c_float,
) {
    if world_ptr.is_null() || t1_ptr.is_null() { return; }
    tier1_batch::process_tier1_batch(&mut *world_ptr, &mut *t1_ptr, dt_years);
}
