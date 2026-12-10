# Ether Simulation — Core Technical & System Architecture

> **Master System Architecture Specification (`v1.0.0-beta.8`)**: System Component Overview, Data-Oriented Design (`WorldBuffer` / `AgentBuffer` SoA), Native Rust Core via Java 25 Panama FFM (`NativeWorldArena`), Three-Stratum Physics Architecture (61 Tier 1 + 5 Universal Stratum 2 Operators + 79 Tier 2 Engines), Astronomical Clock (`SimulationTimeCoordinator`), Ocean Optimizations & Determinism, Sovereign AI Governance ("Archon Engine"), and Distributed Cluster Scaling.

---

## 1. System Architecture Overview & Component Topology

Ether is engineered as a physicalist, data-oriented planetary simulation engine. The architecture decouples state presentation, central orchestration, multi-scale numerical integration, and distributed vector physics:

```
┌─────────────────────────────────────────────────────────────────────────────────────────────┐
│                                     UI Layer (JavaFX)                                       │
│  ┌──────────────────┐  ┌──────────────────┐  ┌─────────────────────────┐  ┌──────────────┐  │
│  │   ControlPanel   │  │   H3MapCanvas    │  │ ComparativeAnalyticsHUD │  │ ClusterPanel │  │
│  │ - Scenario Setup │  │  - 2D/3D Globe   │  │ - Telemetry & Empirical │  │ - Multi-Node │  │
│  │ - Diagnostic Tree│  │  - Multi-Layer   │  │ - RMSE / R2 Goodness    │  │ - Worker HUD │  │
│  └──────────────────┘  └──────────────────┘  └─────────────────────────┘  └──────────────┘  │
└──────────────────────────────────────────────┬──────────────────────────────────────────────┘
                                               │
┌──────────────────────────────────────────────▼──────────────────────────────────────────────┐
│                            Simulation Layer (H3SimulationEngine)                            │
│  ┌───────────────────────────────────────────────────────────────────────────────────────┐  │
│  │ H3SimulationEngine (Central Orchestrator)                                             │  │
│  │  ├─ SimulationTimeCoordinator (Astronomical Julian Clock: 365.25 d/yr, 30.4375 d/mo) │  │
│  │  │   ├─ Explicit Euler (smooth transport/growth) + Exact L-Stable Exponential Decay  │  │
│  │  ├─ Stratum 1 Core DOD Kernels (Java 25 SIMD & Native Rust Panama FFM libether_core) │  │
│  │  │   └─ EnvironmentalKernel, DemographicKernel, UrbanKernel, FluxKernel, CultureKern │  │
│  │  ├─ Stratum 2 Universal Cross-Taxa Collective Law Operators (5 operators, Rust/Java) │  │
│  │  ├─ Stratum 3 Orthogonal Tier 2 Engines (ScenarioEngineRegistry, TypeBEnginePassRun) │  │
│  │  └─ SovereignAIGovernanceEngine (Closed-Loop MPC Regulation / Archon Engine)          │  │
│  └───────────────────────────────────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────┬──────────────────────────────────────────────┘
                                               │
┌──────────────────────────────────────────────▼──────────────────────────────────────────────┐
│                         Distributed Network & Cluster Layer                                 │
│  ┌────────────────────────┐ ┌───────────────────────────┐ ┌──────────────────────────────┐ │
│  │ H3SpatialPartitioner   │ │ WorldBufferWireCodec      │ │ H3HaloBoundaryExchanger      │ │
│  │ Hilbert Curve + Weight │ │ SoA Binary (117 B/cell)   │ │ 1-Ring & 2-Ring Ghost Sync   │ │
│  │ α·Pop + β·Flux + γ·Cpx │ │ AES-256 GCM Encryption    │ │ Zero-Copy Direct Transfers   │ │
│  └────────────────────────┘ └───────────────────────────┘ └──────────────────────────────┘ │
│  ┌────────────────────────┐ ┌───────────────────────────┐ ┌──────────────────────────────┐ │
│  │ ClusterClockBarrier    │ │ WorkerGPUOffloader        │ │ ClusterSnapshotManager       │ │
│  │ Lock-Step Synchronization│ GPU / SIMD Detection Fallback│ GZIP Compressed Checkpoints │ │
│  └────────────────────────┘ └───────────────────────────┘ └──────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Core Data Model & Data-Oriented Design (DOD)

### A. Geographic & Demographic `H3Cell` Read-Only Projection
Each spatial unit on the Uber H3 geodesic hexagonal grid (Resolutions 3–7; Res 4 = 288,122 global cells) is indexed by a 64-bit `h3Index` with exact spherical surface area `cellAreaKm2` (`AGENTS.md §3 Contract 3`). Per `Contract 4`, `WorldBuffer` and `AgentBuffer` are the **sole canonical simulation state stores**; `H3Cell` is strictly a downstream read-only UI/analytics projection synchronized via `H3BufferSyncHelper.syncBufferToCells()`.

### B. `WorldBuffer` Structure-of-Arrays (SoA) & Native Rust Panama FFM (`NativeWorldArena`)
To eliminate object dereferencing overhead and enable zero-copy downcalls to the Native Rust SIMD/Rayon core (`native/ether-core-native`, `WorldBufferRaw` with per-cell `cell_area_km2` FFI pointer) and Java 25 Vector API (`jdk.incubator.vector`), cell properties are packed into contiguous flat primitive arrays in `WorldBuffer` with flat `int[capacity * 6]` neighbor indices and cached `latitudes`/`longitudes`. Per **`AGENTS.md §5.1`**, `WorldBuffer` stores **only conserved physical, chemical, thermodynamic, and biological observables** (no synthetic `technologyLevel` state array exists):

```java
public class WorldBuffer {
    private final int capacity;

    // Spatial Mapping & Geodesic Area (Contract 3)
    private final long[] h3Indexes;
    private final int[] neighborIndexes;   // Flattened [capacity * 6]
    private final float[] cellAreaKm2;     // Exact spherical H3 area per cell
    private final float[] latitudes, longitudes;

    // Terrain, Climate & Soils (SI units — Contract 2)
    private final float[] elevation, temperature, rainfall;
    private final float[] soilOrganicCarbon, soilDepth, soilSalinity;
    private final byte[] biomes;

    // Conserved Resource Stocks (tonnes [t], except resourceCapital & biomassAgriculture in [kg])
    private final float[] foodResource;       // [GJ]
    private final float[] waterResource;      // [m^3]
    private final float[] woodResource, metalResource, clayResource;
    private final float[] resourceCoal, resourceOil, resourceGas, resourceUranium;
    private final float[] resourceCapital;    // [kg] conserved physical built capital

    // Demographic Headcount & Biomasses
    private final float[] humanPopulation;    // [persons]
    private final float[] biomassLivestock, biomassFish, biomassNatural; // [t]
    private final float[] biomassAgriculture; // [kg]

    // Energy Fluxes ([GJ/yr]) & Derived Structural States
    private final float[] energyWind, energySolar, energyFire, energyFoodConsumed;
    private final float[] lifespan, fertility, giniIndex, institutionalComplexity;
}
```

### C. Compute Backends (`HeadlessCliOptions` / `NativeRustBridge`)
* **`--engine rust`** *(Default when `libether_core_native` is available)*: Project Panama FFM downcalls into compiled Rust (`environmental.rs`, `demographic.rs`, `urban.rs`, `flux.rs`, `culture.rs`, `operators.rs`, `tier1_batch.rs`) using Rayon CSR-bucketed parallelism and per-cell `cell_area_km2`.
* **`--engine cpu` / `--engine simd`**: Java 25 Vector Incubator (`jdk.incubator.vector`) multi-core SIMD execution on `WorldBuffer`.
* **`--engine safe`**: Single-threaded deterministic Java fallback.

---

## 3. Three-Stratum Physics Architecture: Tier 1 (61 Engines), Stratum 2 (5 Universal Operators) & Tier 2 (79 Engines)

Ether enforces a strict ontological division (`AGENTS.md §2`) across **140 modular engines (61 Tier 1 + 79 Tier 2)** organized in three execution strata:

* **Stratum 1 — Core DOD Kernels (`core/dod/*` & `native/ether-core-native/src/*`)**: `EnvironmentalKernel`, `DemographicKernel` (4-stage $L$-stable Leslie + exact Lotka-Leslie $R_0$), `UrbanKernel` (sole Solow-Swan capital owner), `FluxKernel` (zero-sum finite-volume advection), and `CultureKernel`.
* **Stratum 2 — 5 Universal Cross-Taxa Collective Law Operators** (`NonRivalInformationOperator`, `CollectiveExergyCapitalOperator`, `CollectiveCooperationHierarchyOperator`, `SpatialConstructalNetworkOperator`, `CollectiveEcologyAndSanitationOperator`, mirrored in `operators.rs`): registered as Type A Core across all taxa and epochs.
* **Tier 1 Core Biophysical & Thermodynamic Invariants (`org.ether.society.engines.tier1.*` — 61 engines)**: Universal physical, geochemical, climatic, and cross-taxa bioenergetic laws (DEB, MTE, Ecological Stoichiometry, Milankovitch orbital insolation, Stommel 2-box AMOC, Charney albedo bifurcation, Whipple-Tucker stream power with Heimsath/Montgomery $0.1\,\text{mm/yr}$ pedogenic balance, 2D Darcy aquifer diffusion, Farquhar photosynthesis, wet-bulb hyperthermia, Carnot prime movers, metallurgy enthalpy).
* **Stratum 3 — Optional Tier 2 Cliodynamic & Institutional Engines (`org.ether.society.engines.tier2.*` — 79 classes, 39 strictly orthogonal active Type B engines in `ScenarioEngineRegistry`)**: Context-dependent sociological, macroeconomic, and geopolitical engines (Turchin-Goldstone SDT, Tainter complexity collapse, Boserup intensification, Arthur combinatorial tech, Krugman core-periphery, Acemoglu-Robinson institutions, Pomeranz divergence, World3, HANDY, DICE, etc.) governed by `TypeBEnginePassRunner`'s non-diluting Carnot/Krausmann envelope and `AutoEpochScenarioHelper`'s domain validity rules (see [TYPE_B_ENGINES_VALIDITY_CONDITIONS_CATALOG.md](TYPE_B_ENGINES_VALIDITY_CONDITIONS_CATALOG.md)). Obsolete speculative/non-physical engines (`KardashevPureEngine`, `PsychohistoryPureEngine`, `PublicSanitationWaterGridEngine`, `AiAutonomousRegulationPureEngine`) have been permanently removed.

---

## 4. Astronomical Clock & Multi-Scale Numerical Integration Architecture

Per **`AGENTS.md §3 Contract 1`**, calendar progression is governed exclusively by `SimulationTimeCoordinator.advanceTick(SimulationTimeStep)` accumulating exact Julian days against `PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR` ($365.25\,\text{d/yr}$) and `DAYS_PER_SYNODIC_MONTH` ($30.4375\,\text{d/mo}$). Production ticks use $O(1)$ explicit Euler for smooth transport/growth stabilized by exact analytical $L$-stable exponential integrators ($y_{k+1} = y^* + (y_k - y^*) e^{-\lambda\Delta t}$) for stiff decay/relaxation:

```
                                  Simulation Clock Tick (t -> t + dt)
                                                   │
                                                   ▼
┌───────────────────────────────────────────────────────────────────────────────────────────────────────┐
│ FAST DAILY DYNAMICS (Δt = 1.0 d = 86,400 s)                                                           │
│  • Zero-Sum Finite-Volume Mass & Transport Fluxes (FluxKernel / flux.rs)                              │
│  • Atmospheric Circulation, Wet-Bulb Hyperthermia & Active SEIR Contagion                             │
└──────────────────────────────────────────────────┬────────────────────────────────────────────────────┘
                                                   │ Synodic Month (30.4375 days)
                                                   ▼
┌───────────────────────────────────────────────────────────────────────────────────────────────────────┐
│ MONTHLY BIOPHYSICAL & CLIODYNAMIC SUB-STEPS (Δt = 30.4375 d)                                          │
│  • Milankovitch Orbital Forcing, 2D Darcy Aquifer Diffusion, Cryospheric Melt, Soil NPK/SOC           │
│  • Stratum 1 DOD Kernels (Environmental, Demographic 4-Stage Leslie, Urban, Culture)                  │
│  • Stratum 2 Universal Operators (5) & Stratum 3 Active Tier 2 Engines (TypeBEnginePassRunner)        │
└──────────────────────────────────────────────────┬────────────────────────────────────────────────────┘
                                                   │ Julian Year (365.25 days)
                                                   ▼
┌───────────────────────────────────────────────────────────────────────────────────────────────────────┐
│ ANNUAL MACRO PHYSICS (Δt = 365.25 d)                                                                  │
│  • Ore Grade Degradation, Smil Infrastructure Inertia, GIA Post-Glacial Rebound (τ ≈ 4000 yr)         │
│  • Tainter Complexity Maintenance Drag & 29-Observable Empirical Telemetry Validation                 │
└───────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

### Clarification of `strictDeterminism` vs Timescale Decoupling
> [!IMPORTANT]
> **Strict Determinism Mode (`strictDeterminism = true`)**:
> - Enforces **bit-identical IEEE 754 floating-point reproducibility** across repeated runs (identical parallel reduction trees, zero sparse cell skipping, SplitMix64 `DeterministicPRNG` keyed to `(seed, tick, cellIndex, streamId)`).
> - **Never alters or collapses physical timescales**: Monthly ($30.4375\,\text{d}$) and Annual ($365.25\,\text{d}$) physics strictly respect their natural characteristic relaxation times.

---

## 5. Ocean Optimizations, Physical Distortion & Determinism Architecture

To maintain high throughput on planetary Earth grids (where oceans cover **70.8% of all cells**), Ether integrates three architectural optimizations controlled via `Scenario` and `SimulationPerformanceConfig`:

```
                                  Global Earth Grid
                                         │
        ┌────────────────────────────────┼────────────────────────────────┐
        ▼                                ▼                                ▼
1. Abyssal Macro-Aggregation    2. Coastal Transport Filtering   3. Multi-Rate Frequency Ticking
   (z < -200m aggregated)          (A* restricted to coast)         (Slow fluid engines sub-sampled)
   [+300% to +600% Speedup]        [+200% to +400% Speedup]        [+150% to +300% Speedup]
```

### 1️⃣ Abyssal Ocean Cell Macro-Aggregation (`oceanMacroAggregationEnabled`)
- **Mechanism**: Cells with elevation $z < -200\text{ m}$ lacking maritime infrastructure are virtually grouped into macro-blocks. Fluid equations resolve at the macro-block scale.
- **Speedup**: **+300% to +600%** (4x–7x reduction in cell updates).
- **Physical Distortion**: Spatial smoothing of micro-local temperature/salinity gradients in deep trenches.
- **Determinism**: Disabled when `strictDeterminism = true`. When enabled, self-deterministic per seed.

### 2️⃣ Coastal Navigation Filtering (`coastalNavigationOnlyEnabled`)
- **Mechanism**: Restricts $A^*$ pathfinding to continental shelf nodes until transoceanic navigation technologies are unlocked in `TechnologyTree`.
- **Speedup**: **+200% to +400%** on transport evaluation.
- **Physical Distortion**: Eliminates pre-industrial accidental ocean drift.
- **Determinism**: 100% bit-deterministic under modified graph rules.

### 3️⃣ Ocean Multi-Rate Frequency Ticking (`oceanMultiRateTickingEnabled`)
- **Mechanism**: Executes slow ocean engines (`ThermohalineOceanEngine`) at sub-sampled frequencies ($\Delta t_{\text{ocean}} = N \cdot \Delta t_{\text{atmosphere}}$).
- **Speedup**: **+150% to +300%** on climate loop.
- **Physical Distortion**: Step-wise temporal lag during volcanic aerosol shocks.
- **Determinism**: Sensitive to sub-sampling rate $N$.

### Performance vs Determinism Matrix

| Optimization Flag | Speedup (TPS) | Physical Distortion | Determinism Level |
| :--- | :--- | :--- | :--- |
| **Strict Determinism Mode** | Baseline (1.0x) | **0% (Absolute Precision)** | **Bit-Identical (100%)** |
| **Abyssal Macro-Aggregation** | **+300% to +600%** | Abyssal spatial smoothing | Reproducible Heuristic |
| **Coastal Transport Filter** | **+200% to +400%** | Coastal confinement pre-tech | 100% Deterministic |
| **Ocean Multi-Rate Ticking** | **+150% to +300%** | Temporal step lag on shocks | Sensitive to Sub-Sampling Rate $N$ |

---

## 6. Sovereign AI Governance Architecture ("Archon Engine")

The **Sovereign AI Governor (`SovereignAIGovernanceEngine`)** models future planetary regulation (2040+ horizon) via a closed-loop **Model Predictive Control (MPC)** framework:

```
                      ┌───────────────────────────────────────┐
                      │       Earth System (H3 Grid)          │
                      │ 175,000 Hexagons - Phys/Bio/Socio     │
                      └───────────────────┬───────────────────┘
                                          │
                               Observability S(t)
                                          ▼
                      ┌───────────────────────────────────────┐
                      │     SovereignAIGovernanceEngine       │
                      │  - Computes Entropy & Net EROEI       │
                      │  - Evaluates Objective Function J(S)  │
                      └───────────────────┬───────────────────┘
                                          │
                                Control Actions A(t)
                                          ▼
                      ┌───────────────────────────────────────┐
                      │      Dynamic Allocation Injector      │
                      │  - Capital Re-allocation              │
                      │  - Sequestration & Depollution        │
                      │  - Clean Energy Injection (Fusion/Sol)│
                      └───────────────────────────────────────┘
```

### State Observability Vector $S(t)$ & Objective Function $J(S)$
$$S(t) = \Big( \text{Pop}_{\text{total}}, \overline{T}, \overline{\text{Pollution}}, \overline{\text{Gini}}, \text{Capital}_{\text{total}}, \text{EROEI}_{\text{net}} \Big)$$
$$J(S) = w_1 \cdot \text{Welfare} + w_2 \cdot \text{EROEI}_{\text{net}} - w_3 \cdot \text{Pollution} - w_4 \cdot \text{Conflict}$$

---

## 7. Distributed Architecture & Cluster Scaling Extension

To scale Ether to multi-node distributed compute clusters (supporting **10,000,000+ H3 cells** at Resolution 8–10), the engine supports master-worker spatial domain decomposition with the following dedicated subsystems:

```
                    Global Earth Grid (Uber H3 Res 8-10)
                                      │
         ┌────────────────────────────┼────────────────────────────┐
         ▼                            ▼                            ▼
┌─────────────────┐          ┌─────────────────┐          ┌─────────────────┐
│ Node 0 (Worker) │          │ Node 1 (Worker) │          │ Node 2 (Worker) │
│ Domain: Europe  │◄────────►│ Domain: Asia    │◄────────►│ Domain: Africa  │
│ [Halo Ring 1&2] │  Direct  │ [Halo Ring 1&2] │  Direct  │ [Halo Ring 1&2] │
│ WorldBufferWire │  SoA     │ WorldBufferWire │  SoA     │ WorldBufferWire │
└─────────────────┘          └─────────────────┘          └─────────────────┘
         ▲                            ▲                            ▲
         └────────────────────────────┼────────────────────────────┘
                                      │
                            ┌───────────────────┐
                            │ Node Master       │
                            │ ClusterClockSync  │
                            │ SnapshotManager   │
                            └───────────────────┘
```

### 1. `H3SpatialPartitioner` (Hilbert Space-Filling Curve & Computational Load Balancing)
Partitions the global H3 grid across $N$ worker nodes using a 2D $\to$ 1D Hilbert space-filling curve projection on H3 parent indices, weighted by dynamic computational load:
$$W_i = 1.0 + \alpha \cdot \text{Pop}_i + \beta \cdot \text{FluxPressure}_i + \gamma \cdot \text{InstitutionalComplexity}_i$$
This prevents load-imbalance bottlenecks when dense urban metropolitan clusters coexist with empty abyssal oceans.

### 2. `WorldBufferWireCodec` (Zero-Copy SoA Binary Serialization & Encryption)
Serializes and deserializes partitioned `WorldBuffer` sub-domains directly into contiguous binary buffers:
- **Footprint**: Exactly **117 bytes per cell** ($27 \times 4\text{ B floats} + 1\text{ B byte} + 1 \times 8\text{ B long}$).
- **Throughput**: Zero object allocation during network transit.
- **Security**: Hardware-accelerated **AES-256 GCM** encryption with 12-byte initialization vectors (IV) and authentication tags for secure multi-cluster communication.

### 3. `H3HaloBoundaryExchanger` (1-Ring & 2-Ring Ghost Cell Exchange)
Manages spatial boundary synchronization between neighboring worker nodes:
- Identifies internal border cells whose neighbors reside on foreign worker partitions.
- Extracts and packs 1-Ring (mass diffusion) and 2-Ring (extended flux gradients) boundary buffers.
- Transmits and unpacks ghost cells prior to each tick sub-step to preserve exact numerical conservation across partition borders.

### 4. `ClusterClockBarrier` (Deterministic Lock-Step Synchronization)
Coordinates tick synchronization ($t \to t+\Delta t$) across distributed nodes:
- Enforces barrier synchronization at every tick boundary with microsecond-level precision.
- Implements configurable timeouts and straggler node detection to maintain steady cluster throughput.

### 5. `ClusterSnapshotManager` (Compressed GZIP Distributed Checkpointing)
Provides parallel state persistence and fault tolerance:
- Asynchronously serializes cluster state into compressed GZIP binary snapshot archives.
- Supports instant rollback, hot-standby recovery, and multi-universe branch spawning across the cluster.

### 6. `WorkerGPUOffloader` (Local GPU Acceleration with SIMD Fallback)
Detects local compute capabilities on each worker node:
- Automatically binds to OpenCL / CUDA / TornadoVM hardware if a compatible GPU is present.
- Seamlessly falls back to `jdk.incubator.vector` (AVX-512 / AVX2) vector execution when operating on CPU-only cluster nodes.

---

## 8. Historical Validation Kernel (`HistoricalValidationKernel`)

Ether includes an empirical validation engine computing **MAPE, Pearson $r$, Cohen's $d$, RMSE, and 2D spatial SSIM/Pearson $r$** against a **29-observable empirical dataset** spanning **$-100\,000\,\text{BP}$ to $2025\,\text{CE}$** (sourced from **Seshat Databank**, **Maddison Project 2020**, **HYDE 3.4**, **ECMWF ERA5**, **EPICA Dome C**, **PAGES 2k**, and **Milanovic/Scheidel** inequality series) across **51 scenario presets**. See [docs/SIMULATION_EQUATIONS_AND_VARIABLES.md](SIMULATION_EQUATIONS_AND_VARIABLES.md) and [docs/TELEMETRY_ARCHITECTURE_AND_OBSERVABLES.md](TELEMETRY_ARCHITECTURE_AND_OBSERVABLES.md) for full citations and metrics.

