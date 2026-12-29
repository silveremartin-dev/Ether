# Ether - Human Society & Cliodynamic Thermodynamic Simulation

![Java](https://img.shields.io/badge/Java-25-orange.svg)
![Rust](https://img.shields.io/badge/Rust-1.80+-red.svg)
![Build](https://img.shields.io/badge/Build-Maven%20%7C%20Cargo-blue.svg)
![License](https://img.shields.io/badge/License-MIT-green.svg)
![Status](https://img.shields.io/badge/Status-Active-brightgreen.svg)
![Localization](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20DE%20%7C%20ES%20%7C%20ZH-blueviolet.svg)
![Tests](https://img.shields.io/badge/Tests-162%2F162%20Passed-brightgreen.svg)

**Ether** is an exploratory, physicalist, pure-flux computational laboratory for studying how **human civilizational history emerges from — and remains bounded by — universal physical and biophysical laws**, from $-3\,000\,000\text{ BP}$ (including continuous $-100\,000\text{ BP} \to \text{Modernity}$ Grand Runs) to prospective future and off-Earth planetary horizons on a global hexagonal grid (Uber H3).

### 🧭 Scientific Philosophy: From the Most General Laws to the Most Particular

Ether is built on an explicit **three-level reductionist hierarchy** ordered from universal natural laws down to context-specific human institutions:

1. **Level 0 — Fundamental Physical & Planetary Laws *(Universal: apply to any planet, with or without life)***
   * **Conservation & Thermodynamics**: Lavoisier mass conservation (zero creation *ex nihilo*), First and Second Laws of Thermodynamics, Carnot heat-engine efficiency limits, Chaisson (2001) free-energy rate density $\Phi_m$, and Kleidon (2010) non-equilibrium entropy production $\dot{S}_{\text{irr}}$.
   * **Astrophysics, Radiation & Climate**: Milankovitch orbital insolation (Berger/Laskar), Stefan-Boltzmann radiative balance, Myhre greenhouse forcing, Beer-Lambert volcanic aerosol attenuation, Clausius-Clapeyron moisture, and Charney vegetation-albedo feedback.
   * **Geophysical Fluid & Solid Earth Dynamics**: Coriolis 3-cell Hadley/Ferrel/Polar circulation, Stommel 2-box thermohaline AMOC, Darcy-Boussinesq 2D lateral aquifer diffusion, Manning-Strickler hydraulics, Airy crustal isostasy, glacial isostatic adjustment (GIA), Whipple-Tucker stream-power incision, and Bejan Constructal transport networks.
2. **Level 1 — Universal Biophysical Laws *(Cross-Taxa: apply to all living organisms and animal societies)***
   * Laws empirically validated across non-human taxa — nearly as hard as physics, acting as macroscopic laws over underlying physical/biochemical processes that cannot yet be simulated molecule by molecule:
   * **Metabolism & Energetics**: Kleiber/Brown Metabolic Theory of Ecology ($B \propto M^{3/4} e^{-E_a/k_B T}$), Kooijman Standard Dynamic Energy Budget (DEB), Farquhar FvCB C3/C4 photosynthesis, and Sterner-Elser C:N:P ecological stoichiometry.
   * **Populations, Ecology & Collective Behavior**: 4-stage $L$-stable Leslie demography, Holling Type II trophic foraging, Hubbell neutral biodiversity, Hamilton kin selection & Price multilevel covariance, reversible time-energy activity allocation ($\boldsymbol{\theta}_i \in \Delta^5$), and anisotropic conductance networks ($G_{ij}$).
3. **Level 2 — Cultural, Institutional & Cliodynamic Laws *(Human-Specific / Type B & $H_0$ vs. $H_1$ Debates)***
   * Context-dependent institutional and socio-technical mechanisms: state formation and war-fiscal co-evolution (Tilly; Besley-Persson), structural-demographic secular cycles (Turchin SDT), open- vs. limited-access orders (North-Wallis-Weingast; Acemoglu-Robinson), relative factor-price innovation (Allen), printing, coinage, and sovereign debt.

> **The Reductionist Direction of Ether**: Every cultural or institutional engine (Level 2 / Type B) is treated as a provisional macroscopic hypothesis. The continuous scientific objective of Ether is to **reduce Level 2 cultural laws into their underlying Level 1 biophysical laws, and Level 1 biophysical laws into their underlying Level 0 physical laws**.

### ⚙️ Six Coupled Pure-Flux Core Laws (Zero Prescribed Targets, Full Reversibility)
Within this hierarchy, the core simulation loop couples six conservative, bidirectional flux laws supported by severity-aware quantized adaptive time stepping (`AdaptiveTimeStepController`: `1 day`, `1 week`, `1 month`, `1 quarter`, `1 year`, `5 years`, `10 years`, `25 years`, with immediate 1-day zoom-in for epidemics & extreme cataclysms, 1-week zoom-in for major crises, hysteresis hold, and scheduled-event pre-braking), always-on lossless tick-by-tick scalar telemetry (`FullTelemetryStreamWriter` $\to$ `telemetry_full.csv.gz`), and automatic multi-panel SVG/PNG report evolution curves (`TelemetryEvolutionChartGenerator`):
* **Law 1 — 100-kyr Planetary Climate & RUSLE Ecology** (`EnvironmentalKernel`, `DeforestationErosionEngine`): dynamic orbital + anthropogenic $\text{CO}_2$, eustatic sea level exposing/flooding glacial land bridges, empirical EPICA Dome C climatic volatility $\sigma_{\text{clim}}(t)$, continuous tillage RUSLE C-factor, and alluvial silt replenishment across 6 planets (`earth`, `mars`, `moon`, `mercury`, `venus`, `titan`) plus procedural synthesis for custom planets.
* **Law 2 — Reversible Activity Allocation Simplex** (`ActivityAllocationKernel`): every cell autonomously partitions finite active time across foraging, pastoralism, cultivation, extraction, craft/urbanism, and coordination ($\boldsymbol{\theta}_i \in \Delta^5$) via $L$-stable risk-adjusted replicator dynamics — zero hardcoded societal stages, full bidirectional emergence & abandonment.
* **Law 3 — Pure-Flux Bi-Class Capital, Allen Relative Prices & Entropy** (`ThermodynamicCapitalKernel`): zero prescribed targets (`kStar`); splits capital into passive structural $K_{\text{struct}}$ and active exergy converters $K_{\text{conv}}$ with Smil power-to-mass density $\psi_{\text{conv}}$ [$\text{W/kg}$], Allen (2009) factor-price adoption, Chaisson $\Phi_m$, and Kleidon $\dot{S}_{\text{irr}}$.
* **Law 4 — Metabolic Demography, Epidemiological Transition & Unified Growth** (`DemographicKernel`): DEB + 4-stage Leslie + Kleiber/Brown MTE + Galor & Weil (2000) quantity-quality human capital transition + scale-invariant crowding disease and biomedical mortality transition.
* **Law 5 — Anisotropic Conductance Network $G_{ij}$** (`NetworkFlowKernel`, `CultureKernel`): slope, sub-grid TRI, rivers, coastal shelter, directional ERA5 winds, roads, rail, and aviation driving strictly conservative finite-volume trade (zero global teleportation), gradient human migration, canonical $O(1)$ log-space non-rival knowledge diffusion (`informationBitsLog` in nats, Java + Rust FFI parity, Landauer-Tainter-bounded without float32 saturation), and free cultural segmentation.
* **Law 6 — Endogenous Polity Genesis & Competition** (`PolityEvolutionEngine`, `Polity`): autonomous nucleation from zero initial polities, conductance-bounded borders, Tilly/Besley-Persson war-fiscal capacity & real sovereign debt, North-Wallis-Weingast institutional inclusiveness, and Turchin SDT fragmentation.

> ### 🔬 Scientific Scope, Epistemic Humility & Tri-Document Architecture
> * **What Ether IS**: An open, deterministic computational laboratory for testing and falsifying competing causal hypotheses ($H_0$ vs. $H_1$) under strict physical and biophysical conservation laws.
> * **What Ether IS NOT**: Neither an oracle of historical inevitability nor a predictive forecast of human history. **A model remains a model**: discretizations, cohort sizes, time steps, and institutional equations are explicit, falsifiable hypotheses — never ground truth.
> * **Strict Tri-Document Transparency**:
>   1. **Exhaustive Equations Encyclopedia** ([`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](docs/SIMULATION_EQUATIONS_AND_VARIABLES.md)): contains **every single equation** executed by the engine without exception, from fundamental physical laws down to auxiliary telemetry formulas.
>   2. **Exceptions & Runtime Calibrations Registry** ([`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)): contains **only** the departures, adjustments, and mesh closures outside the original published papers that empirical runs proved necessary for a real discretized simulation to operate faithfully.
>   3. **Residual Margins & Unmodeled Limits ($\delta / \varepsilon$)** ([`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`](docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md)): contains **only** the accepted residual error margins — phenomena outside model resolution (requiring microscopic cohorts, tiny $\Delta t$, or extreme spatial grids), historical contingencies, and epistemological boundaries.
> * **Two Delineated Domains**: (1) *Core Historical Baseline* ($-100\,000\text{ BP}$ to $2025\text{ CE}$, anchored to NOAA ETOPO, WorldClim, HYDE 3.4, Maddison 2020, ERA5, EPICA Dome C, and Seshat), strictly separated from (2) *Exploratory Counterfactual Sandbox* (post-2025 SSP projections, non-*Homo sapiens* taxa, and off-Earth ISRU scenarios).

---

## ⚡ Instant Standalone Deployment (1-Click) & 100% Offline Capability

Ether runs out of the box **without requiring any external database configuration or internet connection**:
* **100% Offline Operational**: All core baseline historical scenarios, planet archetypes, ecology models, and cliodynamic equations are embedded directly inside the JAR. You can run, experiment, modify parameters, and save completely offline.
* **Ultra-Lightweight Distribution (~44 MB)**: Portable standalone distribution package (`dist/Ether-v1.0.0-beta.15-standalone.zip`).
* **Non-Blocking Background Sync (Optional)**: When connected to the internet, official extra scenarios, maps (`data/ether/**`), chronicles (`data/ether/earth/events/`), and snapshots (`saves/**`) sync automatically in the background without stalling the interface.
* **Branch & Customization Protection**: Local user edits (changed H3 resolution, cohort size, time steps, custom scenarios, user saves) are protected via SHA-256 and are **never overwritten**. Reference scenarios always remain accessible alongside user custom presets.

```bash
# Windows
run.bat

# Linux
chmod +x run.sh
./run.sh

# macOS (double-click run.command in Finder, or run via terminal)
chmod +x run.sh run.command
./run.command
```

To build a standalone portable release distribution:
* **Standalone Release (.zip + .tar.gz + SHA256)**: `powershell -ExecutionPolicy Bypass -File scripts\build\package-release.ps1 -Platform standalone`

For complete deployment options (standalone, Docker PostGIS, distributed cluster, and headless batch CLI), see [docs/DEPLOYMENT_AND_INFRASTRUCTURE.md](docs/DEPLOYMENT_AND_INFRASTRUCTURE.md).

---

## 🎨 Application Architecture & 7 Core Interface Panels

![Ether Application Showcase](docs/ether_demo.gif)

Ether features an integrated 7-panel JavaFX studio providing end-to-end control over planetary genesis, resource distribution, scenario parameters, cliodynamic engines, real-time 3D simulation, telemetry, and system options:

| Application Panel | Detailed Functionality & Visual Preview |
| :--- | :--- |
| **1. 🪐 Biophysical Planet Generator (`PlanetGeneratorPanel`)** | **Procedural World Genesis & Tectonic Modeling**<br>Interactive planet sculptor allowing custom generation of planetary topographies, ocean-to-land ratios, atmospheric pressure, temperature gradients, insolation forcing, mantle heat flux, and soil N-P-K strata.<br><br>![1. Planet Generator Panel](docs/images/screenshots/planet_generator_editor.png) |
| **2. ⛏️ Geological Tensors & Resource Distribution (`ResourceDistributionPanel`)** | **8-Layer Geological Tensor Ingestion & Distribution**<br>Ingests empirical spatial datasets (ESRI ASCII Grid `.asc`, GeoJSON, GeoTIFF, WMS) for 8 energy and mineral resource tensors (Coal, Crude Oil, Natural Gas, Uranium, Helium-3, Iron & Copper, REE/Precious Metals, Aquifers) with procedural fallback toggles.<br><br>![2. Resource Distribution Panel](docs/images/screenshots/resources_editor.png) |
| **3. 🎛️ Scenario Setup Navigation (`ScenarioSetupPanel`)** | **12-Section Historical & Paleoclimate Setup Navigation**<br>Standardized setup hierarchy to configure temporal horizons (from -300,000 BP to future epochs), paleoclimate radiative forcing, cohort demographic matrices, initial technological diffusion, Asabiyyah social cohesion, and pre-flight JIT thermodynamic viability checks.<br><br>![3. Scenario Setup Panel](docs/images/screenshots/scenario_setup_editor.png) |
| **4. ⚙️ Execution Context & Engine Dispatcher (`ExecutionContextPanel`)** | **Simulation Engine Dispatcher & Multi-Core Hardware Calibration**<br>Manages simulation loop execution parameters, core physical forcing laws, active Type B cliodynamic plugins, thread pool allocation, and micro/macro tick frequencies. Features direct toggling between the **Native Multi-Core Rust Engine**, **Java 25 Incubator Vector SIMD**, **OpenCL GPU Compute Shaders**, and **Deterministic CPU Safe Mode**.<br><br>![4. Execution Context Panel](docs/images/screenshots/execution_context_panel.png) |
| **5. 🌐 Real-Time H3 Simulation Canvas (`H3MapCanvas`)** | **Real-Time 3D/2D H3 Hexagonal Globe & Exogenous Perturbation Console**<br>Renders multi-resolution hexagonal meshes on Uber H3 grid (standard planetary runs at Resolution 3 [41,162 cells] to Resolution 4 [288,122 cells], and fine-grained regional/cradle windows at Resolution 5–6 [~3k to ~28k cells]) with live multi-layer heatmaps (Population Density, Biomes, Surface Temperature, Malthusian Pressure, Radiance, Demographics, Asabiyyah), coordinate tracking, and the **Exogenous Perturbation Console** for calibrated systemic shocks, volcanic forcing, and parameter perturbations.<br><br>*3D Spherical Globe — Active Population Density & Demographic Settlements:*<br>![5a. 3D Globe Population Density](docs/images/screenshots/h3_map_simulation_3d_density.png)<br><br>*3D Spherical Globe — Topographic Relief, Biomes & Elevation Contours:*<br>![5b. 3D Globe Biomes & Relief](docs/images/screenshots/h3_map_simulation_3d_biomes.png)<br><br>*3D Spherical Globe — Surface Temperature Gradient & Insolation Dynamics:*<br>![5c. 3D Globe Surface Temperature](docs/images/screenshots/h3_map_simulation_3d_climate.png)<br><br>*2D Cylindrical Planar Projection — Multi-Layer Population & Elevation Contours:*<br>![5d. 2D Map Canvas Projection](docs/images/screenshots/h3_map_simulation_2d.png)<br><br>*Exogenous Perturbation & Intervention Console:*<br>![5e. Perturbation Console Panel](docs/images/screenshots/god_mode_panel.png) |
| **6. 📊 Cliodynamics Telemetry & Comparative Analytics (`ComparativeAnalyticsPanel`)** | **Planetary Cliodynamics Telemetry & Empirical Fitting**<br>Calculates real-time Root Mean Square Error (RMSE) and $R^2$ historical goodness-of-fit against empirical datasets (Seshat, Maddison, HYDE 3.4), age pyramids, Gini inequality indices, and EROEI net surplus curves.<br><br>![6. Comparative Analytics Panel](docs/images/screenshots/analytics_dashboard.png) |
| **7. 🔧 Preferences & System Configuration (`PreferencesPanel`)** | **Theme Management, Full i18n & Data Provenance**<br>Controls UI themes (Dark/Light mode), 5-language localization (`EN`, `FR`, `DE`, `ES`, `ZH`), auto-save intervals, external spatial data paths, and SHA-256 cryptographic manifest exports (`provenance.json`).<br><br>![7. Preferences Panel](docs/images/screenshots/preferences_panel.png) |

---

## 🎛️ Standardized Scenario Setup Navigation (Sections 1 to 12)

The `ScenarioSetupPanel` uses a standardized 1–12 numerical navigation hierarchy ensuring a seamless configuration workflow across planetary parameters, cliodynamics, and performance toggles:

1. **1. Scenario Presets & Historical Archetypes** (Historical eras & benchmark scenario profiles)
2. **2. Temporal Horizon & Chronology** (Start year, end year, tick rate & calendar sub-steps)
3. **3. Biophysical Planet Geography & H3 Grid** (Planet radius, atmospheric pressure, sea level offset, axial tilt)
4. **4. Astro-Climate Forcing & Paleoclimate Events** (Insolation, radiative greenhouse forcing, volcanic aerosol shocks)
5. **5. Demographic Cohorts & Population Matrix** (Initial population, age pyramids, carrying capacity sensitivity)
6. **6. Spatial Density & Initial Settlement Distribution** (Settlement archetypes: One Continent, Nile Valley, Fertile Crescent, Beringia, Urban Clusters)
7. **7. Biophysical Resources & Stockpiles** (Initial food reserve months, capital $K_0$, metal/wood/water reserves)
8. **8. Initial Technology & Knowledge Diffusion** (Initial tech level, innovation rate, Shannon transmission bandwidth)
9. **9. Sociology, Institutions & Social Cohesion** (Asabiyyah solidarity, elite formation ratio, fiscal stress threshold)
10. **10. Simulation Engine & Plugin Selection** (Core physical laws, 50+ Type B cliodynamic engines, terraforming modules)
11. **11. Calibration, JIT Compilation & Engine Performance** (Parallel worker threads, multi-frequency climate ticks, JIT warm-up)
12. **12. World Cartographic Preview & Scene Initialization** (Interactive preview canvas, layer toggles, pre-flight diagnostic summary)

---

## 🦀 High-Throughput Native Rust Engine Architecture (`ether-core-native`)

To enable seamless multi-millennial planetary integrations across fine-grained H3 hexagonal grids (Resolution 3 [41,162 cells] to Resolution 4 [288,122 cells] globally, and up to Resolution 5–6 on regional cradle windows), Ether features a dedicated **Native Parallel Rust Compute Core** (`native/ether-core-native/` compiling to `ether_core_native.dll` / `libether_core_native.so` / `libether_core_native.dylib`):

### 🏗️ Data-Oriented Design (DOD) & Parallel Kernel Pipeline
* **Flat Memory Contiguity**: Eliminates JVM object-pointer indirection via flat, cache-aligned Structure-of-Arrays (SoA) buffers (`WorldBuffer` and `AgentBuffer`) shared directly across zero-copy FFI boundaries.
* **Rayon Multi-Threaded Work-Stealing**: Dispatches cell chunks across all CPU cores with lock-free parallel iterators.
* **Auto-Vectorized SIMD**: Explicit target CPU feature compilation (`target-cpu=native`, AVX2 / AVX-512) providing vectorized evaluation of thermodynamic state transitions.
* **Bit-Exact IEEE-754 Determinism**: Matches the Java reference implementation with bit-identical fidelity ($\Delta_{\text{IEEE-754}} = 0.0$), guaranteeing scientific reproducibility across local and distributed cluster execution modes.

### ⚡ Empirical Engine Benchmark: Full Simulation Tick Execution vs. Micro-Kernels

Measured on **complete planetary engine steps** (`H3SimulationEngine.stepForward`) executing all 90 biophysical PDEs, demographic agents, and rolling snapshot persistence:

| Grid Resolution & Scale | Total Cells | Architectural Status | 💻 Local Workstation (4 vCPUs) | ☁️ Google Cloud VM (`c2d-standard-8`) | 100-Year Scenario (Monthly, 1,200 ticks) | 1,000-Year Scenario (Monthly, 12k ticks) | 10,000-Year Deep-Time (Annual, 10k ticks) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Res 4 Canonical Planetary** | 288,122 cells | ⭐ **CANONICAL PLANETARY** | **2,173.7 ms** (0.46 TPS) | **640.1 ms** (1.56 TPS) | **43.5 min** (Local) / **12.8 min** (GCP) | **7.2 hours** (Local) / **2.1 hours** (GCP) | **6.0 hours** (Local) / **1.8 hours** (GCP) |
| **Res 6 Regional Window** | ~30,060 cells | 🎯 **REGIONAL WINDOWED** | **418.6 ms** (2.39 TPS) | **70.0 ms** (14.28 TPS) | **8.4 min** (Local) / **1.4 min** (GCP) | **1.4 hours** (Local) / **14.0 min** (GCP) | **69.8 min** (Local) / **11.7 min** (GCP) |
| **Res 3 Minimum Viable** | 41,162 cells | ⚠️ **Minimum Viable (CI/Smoke)** | **562.8 ms** (1.78 TPS) | **103.2 ms** (9.69 TPS) | **11.3 min** (Local) / **2.1 min** (GCP) | **1.9 hours** (Local) / **20.6 min** (GCP) | **1.6 hours** (Local) / **17.2 min** (GCP) |
| **Res 2 Coarse Macro** | 5,882 cells | 🚫 **PROHIBITED (Spatial Aliasing)** | **304.4 ms** (3.29 TPS) | **46.5 ms** (21.49 TPS) | **6.1 min** (Local) / **55 s** (GCP) | **60.9 min** (Local) / **9.3 min** (GCP) | **50.7 min** (Local) / **7.8 min** (GCP) |

> ⚠️ **Micro-Benchmark vs. Real Engine Disparity**:
> Pure in-memory micro-benchmarks (`--benchmark-dod` / `RustVsJavaPerformanceBenchmarkTest`) measure *only the isolated Phase 1 DoD kernels* (`37.88 TPS` @ 10k [2.50× vs Java], `16.59 TPS` @ 41k [1.22×], `2.45 TPS` @ 288k [1.22×] on local 4-vCPU hardware). Real full-engine simulation ticks execute **Tier 1 conservation PDEs + 5 universal Stratum 2 operators + 39 orthogonal Stratum 3 engines** (2D Darcy diffusion, SEIR epidemics, Turchin SDT, cartographic SSIM/IoU evaluations, asynchronous GZIP snapshots), resulting in **640 ms/tick on GCP (1.56 TPS)** and **2,173.7 ms/tick on local 4-core hardware (0.46 TPS)**.

### 🏛️ The 9-Dimensional Geocultural Tensor Architecture

Ether spatializes civilizational and cultural structures across **9 orthogonal tensor dimensions**, systematically evaluated against historical ground-truth rasters (`data/maps/ether/earth/<epoch>/`). Across the 25 geoscientific rasters of each epoch ($2048 \times 1024$ Equirectangular Plate Carrée), Ether enforces a strict **Dual Cartographic Encoding Standard**:
* **19 Continuous Scalar Rasters — 16-bit Grayscale PNG (`TYPE_USHORT_GRAY`, 65,536 levels `[0..65535]`)**: `elevation` ($\approx 0.26\text{–}0.35\text{ m}$ vertical resolution, sea-level $0\text{ m}$ datum at `0.478` / `31326`), `temperature` ($\approx 0.0015\,^\circ\text{C}$ resolution), `precipitation` ($\approx 0.05\text{ mm/yr}$ resolution), `seasonality`, `density` (HYDE 3.4 logarithmic density), `technology`, `institutional`, `ecological`, `pathogen`, and all 10 geological/hydrological resource layers (`coal`, `oil`, `gas`, `uranium`, `helium3`, `iron_copper`, `precious_metals`, `rare_earths`, `geothermal`, `aquifers`).
* **6 Categorical & Polychrome Rasters — 24-bit RGB PNG (`TYPE_INT_RGB`)**: `biomes` (14 Holdridge-Whittaker classes), `isogloss`, `kinship`, `rituals`, `sovereignty`, and `tradenetwork`.

1. 🗣️ **Linguistic Isoglosses (Dim 0)** (earth_<year>_isogloss.png, 24-bit RGB) — Glottolog 4.8 / Nichols (1992)
2. 🧬 **Kinship & Clan Structure (Dim 1)** (earth_<year>_kinship.png, 24-bit RGB) — D-PLACE / Goody (1983)
3. 🔮 **Sacred Rituals & Solidarity (Dim 2)** (earth_<year>_rituals.png, 24-bit RGB) — Seshat / Turchin (2003)
4. 👑 **Sovereignty & Borders (Dim 3)** (earth_<year>_sovereignty.png, 24-bit RGB) — Grataloup / Tilly (1990)
5. ⚙️ **Materiality & Tooling (Dim 4)** (earth_<year>_technology.png, 16-bit Grayscale) — Maddison / Ashby (2011)
6. 🛣️ **Trade & Market Access (Dim 5)** (earth_<year>_tradenetwork.png, 24-bit RGB) — Scheidel ORBIS / Krugman (1991)
7. ⚖️ **Administrative Hierarchy (Dim 6)** (earth_<year>_institutional.png, 16-bit Grayscale) — Seshat Databank (Turchin 2018)
8. ⚠️ **Carrying Capacity & Ecology (Dim 7)** (earth_<year>_ecological.png, 16-bit Grayscale) — HYDE 3.4 / Boserup (1965)
9. 🧪 **Sanitary & Pathogen Memory (Dim 8)** (earth_<year>_pathogen.png, 16-bit Grayscale) — Omran (1971) / Preston (1975)

---

## ⚡ Empirical Planetary Simulation Engine Benchmarks (Ground Truth)

Ether evaluates the **complete planetary simulation pipeline** (`H3SimulationEngine.java` + `SimulationPipeline.java`) executing all 25 geoscientific cartographic raster layers, Tier 1 biophysical conservation PDEs (Liebig N-P-K stoichiometry, 2D Darcy lateral aquifer diffusion, Budyko-Sellers albedo energy balance, megafauna trophic cascades, deforestation root erosion), Data-Oriented Design (DOD) vectorized kernels, exact analytical Gini metrics, and non-blocking asynchronous rolling memory snapshots.

* **Automated JUnit Benchmark Suite**: `mvn test -Dtest=ComprehensiveRealEngineBenchmarkTest`
* **Official Benchmark Suite Runner**: `RealPlanetaryEngineBenchmarkRunner.java`
* **Exhaustive Report, Audit & Profiling**: [`docs/BENCHMARKS.md`](docs/BENCHMARKS.md)

---

### 📍 Axis 1: Spatial Grid Scaling Matrix (Full Simulation Engine Tick)

Empirically evaluated on full planetary Earth grids (`strictDeterminism = true`):

| Scenario & Grid Level | H3 Resolution | Total Hexagons | Cell Spacing | Architectural Status | 💻 Workstation (4 Cores, 8 GB Heap) | ☁️ GCP VM (`c2d-standard-8`, 24 GB Heap) | Single-Cell Latency (GCP) | 10,000 Ticks Wall-Clock Duration | Snapshot Footprint (24x Cadence) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Canonical Planetary Standard** | **Res 4** | **288,122** | ~16 km | ⭐ **CANONICAL PLANETARY** *(Official Planetary Benchmarks)* | **0.46 TPS** (2,173.7 ms) | **1.56 TPS** (640.1 ms) | 2.22 μs / cell | **1.8h (106 min)** | **580.3 MB** (24.2 MB / snap) |
| **Regional Windowed Cradle** | **Res 6** | **~30,060** | ~2.3 km | 🎯 **REGIONAL WINDOWED** *(High-Resolution Regional Cradle)* | **2.39 TPS** (418.6 ms) | **14.28 TPS** (70.0 ms) | 2.50 μs / cell | **11.6 minutes** | **60.5 MB** (2.5 MB / snap) |
| **Minimum Viable Baseline** | **Res 3** | **41,162** | ~42 km | ⚠️ **Minimum Viable** *(CI & Rapid Smoke Tests)* | **1.78 TPS** (562.8 ms) | **9.69 TPS** (103.2 ms) | 2.51 μs / cell | **17.2 minutes** | **82.9 MB** (3.5 MB / snap) |
| **Coarse Global Macro** | **Res 2** | **5,882** | ~110 km | 🚫 **PROHIBITED** *(Unacceptable Spatial Aliasing)* | **3.29 TPS** (304.4 ms) | **21.49 TPS** (46.5 ms) | 7.91 μs / cell | **7.8 minutes** | **11.8 MB** (0.5 MB / snap) |

---

### ⏱️ Axis 2: Temporal Integration Step Resolution Sweep (Δt)

Evaluated on the standard reference grid (**Earth Global Res 3, 41,162 Hexagons**, Multi-Core):

| Temporal Integration Step (Δt) | Step Days | Simulated Horizon (10k ticks) | 💻 Workstation 4C (10k ticks) | ☁️ GCP 8 vCPUs (10k ticks) | Measured TPS (GCP) | Latency ms/tick (GCP) | Single-Cell Latency |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Daily** (Δt = 1d) | 1.0 day | **27.4 years** (0.3 centuries) | **37.6 minutes** | **10.4 minutes** | **15.97 TPS** | 62.6 ms | 1.52 μs |
| **Weekly** (Δt = 7d) | 7.0 days | **191.6 years** (1.9 centuries) | **36.2 minutes** | **8.3 minutes** | **20.07 TPS** | 49.8 ms | 1.21 μs |
| **Monthly** (Δt = 30d) | 30.0 days | **821.4 years** (8.2 centuries) | **39.0 minutes** | **11.6 minutes** | **14.35 TPS** | 69.7 ms | 1.69 μs |
| **Annual** (Δt = 365d) | 365.3 days | **10,000.0 years** (10 millennia) | **41.3 minutes** | **16.6 minutes** | **10.05 TPS** | 99.5 ms | 2.42 μs |

---

### ⚙️ Axis 3: Compute Backend Engine Architecture

Measured on **Earth Global Res 3 (41,162 Hexagons)** under full simulation tick execution:

| Backend Architecture Mode | Hardware Threads | 💻 Workstation TPS | 💻 Workstation Latency | ☁️ GCP VM TPS | ☁️ GCP VM Latency | Single-Cell Latency (GCP) | Measured Speedup vs 1C (GCP) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Java JIT (Single-Core, 1 Thread)** | 1 Thread | **1.18 TPS** | 844.7 ms | **15.60 TPS** | 64.1 ms | 1,557.5 ns | **1.00x (Baseline)** |
| **Java 25 SIMD Vector (Multi-Core)** | 4C (Local) / 8C (GCP) | **1.65 TPS** | 606.6 ms | **20.39 TPS** | 49.0 ms | 1,191.2 ns | **1.39x (Local) / 1.31x (GCP)** |
| **Native Rust Core (AVX-512 + Rayon)** | 4C (Local) / 8C (GCP) | **1.89 TPS** | 528.5 ms | **16.07 TPS** | 62.2 ms | 1,511.8 ns | **1.60x (Local, +14.5% vs SIMD)** |

---

### 🔬 Axis 4: Physics Coupling Tiers (Tier 1 vs Tier 1 + Tier 2 Cliodynamics)

Evaluated on **Earth Global Res 3 (41,162 Hexagons)**:

| Coupling Tier Configuration | Tier 2 State | Included Physical & Cliodynamic Sub-Systems | Measured TPS (Local) | Latency ms/tick (Local) | Overhead vs Tier 1 |
| :--- | :---: | :--- | :---: | :---: | :---: |
| **Tier 1 Invariant Conservation PDEs Only** | **DISABLED** | Atmospheric radiation, Farquhar photosynthesis, Liebig N-P-K soil dynamics, 2D Darcy aquifer diffusion, megafauna trophic cascades, deforestation root cohesion, DOD demographics/culture. | **2.45 TPS** | 408.5 ms | **0.0% (Baseline)** |
| **Tier 1 + Tier 2 Coupled Cliodynamics** | **ENABLED** | Stratum 1 physics + 5 Stratum 2 collective operators + 39 orthogonal Stratum 3 cultural/institutional engines (Turchin SDT, Acemoglu, War & Diplomacy, Printing, Bonds). | **2.47 TPS** | 404.0 ms | **~0.0% (Consolidation win)** |

---

### ⏳ Axis 5: Historical Epochs & Demographic Scale

Measured on **Earth Global Res 3 (41,162 Hexagons)** across 5 landmark historical epochs:

| Historical Epoch Preset | Associated Year | Initial Population ($T_0$) | Initial Tech Level | 💻 Workstation TPS | ☁️ GCP VM TPS | ☁️ GCP VM ms/tick | Final Population ($T_{final}$) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Out of Africa** | **100,000 BCE** | **100,000** | 1.0 (Paleolithic) | **3.64 TPS** | **9.43 TPS** | 106.0 ms | 96,041 |
| **Neolithic Revolution** | **10,000 BCE** | **5,000,000** | 2.0 (Early Agrarian) | **2.38 TPS** | **5.92 TPS** | 168.8 ms | 4,763,058 |
| **Classical Antiquity** | **500 BCE** | **150,000,000** | 3.5 (Agrarian Empires) | **0.45 TPS** | **0.59 TPS** | 1,697.0 ms | 140,771,780 |
| **Industrial Revolution** | **1800 CE** | **1,000,000,000** | 6.0 (Steam & Coal) | **0.08 TPS** | **0.09 TPS** | 11,223.9 ms | 922,081,272 |
| **Modern Anthropocene** | **2026 CE** | **8,000,000,000** | 9.5 (Globalized) | **0.05 TPS** | **0.06 TPS** | 17,639.9 ms | 1,276,229,172 |

---

### 👥 Axis 6: Demographic Cohort Size Granularity Sweep (`targetCohortSize`)

Evaluated on the standard reference grid (**Earth Global Res 3, 41,162 Hexagons**, Multi-Core, identical constant population $N = 100\,000\,000$, Monthly $\Delta t = 30$ days, Tier 1 + Tier 2 coupled cliodynamics):

| Cohort Granularity Regime | Target Cohort Size ($N_{\text{cohort}}$) | Active Agent Nodes | 💻 Workstation TPS | 💻 Workstation Latency | ☁️ GCP VM TPS | Speedup vs Dunbar | Final Population ($T_{\text{final}}$) | Demographic Invariance ($\Delta N / N$) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Micro-Bands & Foragers** | **25 hab/cohort** | 10,000,000 nodes | **0.13 TPS** | 7,870.3 ms | **0.16 TPS** | **0.21x (Local)** / 0.19x | 95,072,562 | $\pm 0.0003\%$ |
| **Dunbar Baseline Standard** | **150 hab/cohort** | 5,333,328 nodes | **0.60 TPS** | 1,664.5 ms | **0.85 TPS** | **1.00x (Baseline)** | 95,072,818 | **0.0000% (Ref)** |
| **Agrarian Agglomeration** | **1,000 hab/cohort** | 987,888 nodes | **2.52 TPS** | 397.6 ms | **3.67 TPS** | **4.19x (Local)** / 4.32x | 95,073,349 | $+0.0006\%$ |
| **Urban Macro-Cohort** | **10,000 hab/cohort** | 987,888 nodes | **4.37 TPS** | 228.8 ms | **6.40 TPS** | **7.28x (Local)** / 7.54x | 95,070,119 | $-0.0028\%$ |
| **Continental Macro-Cohort** | **50,000 hab/cohort** | 987,888 nodes | **3.26 TPS** | 306.9 ms | **6.74 TPS** | **5.42x (Local)** / 7.93x | 95,063,600 | $-0.0097\%$ |

> 🔬 **Epistemic Invariance & Scaling Principle**:
> While throughput accelerates by **$7.93\times$** (from 0.85 TPS to 6.74 TPS) as cohort granularity moves from the anthropological Dunbar number (150 hab/cohort) to continental macro-cohorts (50,000 hab/cohort), **the emergent demographic trajectory remains invariant to within $< 0.01\%$**. This demonstrates that cohort aggregation is a mathematically sound, non-distortive performance scaling dimension for modern and prospective planetary simulations with multi-billion populations.

> 💡 **Pure In-Memory DOD Micro-Kernels vs. Full Simulation Engine**:  
> 📖 See [docs/BENCHMARKS.md](docs/BENCHMARKS.md) for the detailed micro-benchmark vs macro-engine distinction and the full code audit.

---


## 🖥️ Command-Line Interface (CLI) & Tab 4 Parity

All execution options configured in **Tab 4 (Execution Context Panel)** are 100% controllable via standard command-line flags:

```bash
# 1. Native Rust Multi-Core execution on H3 Resolution 4 with 8 threads
java -jar society-simulation.jar --engine=rust --threads=8 --res=4 --scenario=INDUSTRIAL --ticks=500

# 2. GPU OpenCL Compute Shaders execution in headless batch mode
java -jar society-simulation.jar --gpu --headless --res=3 --scenario=NEOLITHIC --ticks=1000

# 3. Distributed Cluster execution (Master Orchestrator)
java -jar society-simulation.jar --mode=cluster --role=master --port=9090 --engine=rust --res=4

# 4. Distributed Cluster execution (Worker Agent Node)
java -jar society-simulation.jar --mode=cluster --role=worker --master-host=10.0.0.1 --port=9090

# 5. Single-Core Deterministic Safe Mode
java -jar society-simulation.jar --single-core --safe --res=2 --scenario=OUT_OF_AFRICA
```

| CLI Parameter | Alternative Flag | Description & Tab 4 Equivalent |
| :--- | :--- | :--- |
| `--engine=<rust\|gpu\|simd\|cpu\|safe>` | `-e <type>` | Select compute backend (Native Rust, OpenCL GPU, Java SIMD, CPU JIT, SW Safe) |
| `--rust` / `--native` | `-` | Force Native Rust Core (`ether_core_native.dll`/`.so`/`.dylib` with Rayon + AVX-512) |
| `--gpu` / `--opencl` | `-` | Force OpenCL GPU Compute Shader Pipeline |
| `--simd` / `--vector` | `-` | Force Java 25 Incubator Vector SIMD Engine |
| `--single-core` | `--singlecore` | Run in single-threaded / single-core mode |
| `--multi-core` | `--multicore` | Run in parallel multi-core mode (all available CPUs) |
| `--threads=<N>` / `--cores=<N>` | `-` | Explicitly allocate N CPU worker threads |
| `--mode=<local\|cluster>` | `--cluster` | Select local workstation or distributed network cluster |
| `--role=<master\|worker>` | `-` | Set node role in cluster mode (Default: `master`) |
| `--master-host=<IP>` | `-` | Master IP address or DNS hostname (for worker nodes) |
| `--port=<PORT>` | `-` | Cluster communication port (Default: `9090`) |
| `--res=<2\|3\|4\|5>` | `-r <N>` | Set H3 planetary grid resolution level (Res 2: 5.8k, Res 3: 41k, Res 4: 288k, Res 5: 2.01M cells) |
| `--scenario=<NAME>` | `-s <NAME>` | Historical epoch preset (`OUT_OF_AFRICA`, `NEOLITHIC`, `CLASSICAL`, `INDUSTRIAL`, `MODERN`) |
| `--ticks=<N>` | `-t <N>` | Target simulation tick count |
| `--headless` | `-h` | Run in headless CLI batch mode without JavaFX display overhead |


---

## ☁️ Google Cloud Platform Distributed Multi-Node Benchmarks

Ether includes high-performance cloud orchestration scripts (`scripts/gcp/`) supporting multi-node distributed simulations on Google Cloud Compute Engine (`c2-standard-16` / `c2-standard-4` Spot cluster: `ether-master` + `ether-worker`) with a live asynchronous **PostgreSQL 15 + PostGIS 3.3** geospatial persistence layer.

> 📖 See [docs/BENCHMARKS.md](docs/BENCHMARKS.md) and [docs/DEPLOYMENT_AND_INFRASTRUCTURE.md](docs/DEPLOYMENT_AND_INFRASTRUCTURE.md) for the exhaustive cost-per-tick matrices, sizing formulas, and multi-node cluster scaling curves.

All snapshots, world state matrices (`topology.bin.gz`, `state.bin.gz`, `metadata.json`, `scenario.json`, `history.json`), and PostGIS spatial tables can be synchronized to the local machine in 1-click via `./scripts/gcp/fetch-results.sh` for seamless interactive replay in the Ether GUI.

### 🚀 Planetary Engine Compute Performance: Native Rust Core vs. Java 25 SIMD
Following the architectural rewrite to Data-Oriented Design (DOD) with contiguous memory buffers (`WorldBuffer`, `AgentBuffer`), lock-free Rayon parallelism, and Panama Foreign Function & Memory (FFM) native downcalls:
* **Planetary Mesh (Resolution 4: 288,122 active cells)**:
  - **Native Rust Core (AVX-512 + Rayon)**: **10.62 TPS** (94.13 ms/tick, **326.7 ns / cell**) — **3.58x speedup** on Google Cloud (`ether-master`, `c2-standard-8`, 8 vCPUs, 32 GB RAM).
  - **Java 25 SIMD Vector DoD**: **2.97 TPS** (336.97 ms/tick, 1,169.5 ns / cell).
* **Regional Window (Resolution 3: 41,162 active cells)**:
  - **Native Rust Core (AVX-512 + Rayon)**: **71.48 TPS** (13.99 ms/tick, **339.9 ns / cell**) — **3.41x speedup**.
  - **Java 25 SIMD Vector DoD**: **20.96 TPS** (47.72 ms/tick, 1,159.3 ns / cell).
* **Sub-Scale Benchmark (10,000 active cells)**:
  - **Native Rust Core**: **246.70 TPS** (4.05 ms/tick, **405.3 ns / cell**) — **4.57x speedup**.
  - **Java 25 SIMD Vector DoD**: **53.99 TPS** (18.52 ms/tick, 1,852.0 ns / cell).

---

## 🔬 Three-Stratum Cross-Taxa Architecture & Ontological Separation

Ether partitions its mathematical models into **three strictly separated strata** (`EngineTier`), migrating universal physical, thermodynamic, biological, and collective-system laws into Strata 1 & 2 while retaining only culturally and institutionally specific mechanisms in Stratum 3:

1. **Stratum 1 — Biophysical & Geophysical Kernels (`TIER_1_BIOPHYSICAL`)**:
   - Universal conservation laws across all epochs and taxa, expressed in dimensionless Buckingham-$\Pi$ ratios ($\Pi_P, \Pi_K, \Pi_I$) via `OrganismBiophysicalProfile` with Java–Rust bit-exact parity (`EnvironmentalKernel`, `ActivityAllocationKernel`, `ThermodynamicCapitalKernel`, `DemographicKernel`, `NetworkFlowKernel`, `CultureKernel`, `ThermodynamicPrimeMoversEngine`).
   - Milankovitch orbital forcing, Stefan-Boltzmann radiative balance, Hadley/Ferrel/Polar circulation, Stommel AMOC, 2D Darcy aquifer diffusion, Farquhar FvCB photosynthesis, Liebig N-P-K stoichiometry, DEB/MTE allometry, and Gompertz-Makeham demography.
2. **Stratum 2 — Universal Collective Law Operators (`TIER_2_COLLECTIVE_LAWS`, 5 Operators)**:
   - Enabled by default across all species (toggleable for ablation studies), consolidating 47 overlapping universal & duplicate mechanisms without double-counting (with full Java–Rust parallel parity in `native/ether-core-native/src/operators.rs`):
     - `NonRivalInformationOperator` (Henrich $N_{\text{eff}}$ retention, Arthur recombination, spatial diffusion, Shannon ceilings)
     - `CollectiveExergyCapitalOperator` (Ayres-Warr useful exergy, Hotelling scarcity, Leontief physical input-output bottlenecks, Carnot-Krausmann closure)
     - `CollectiveCooperationHierarchyOperator` (Hamilton $rB > C$, Price multilevel selection, Hare self-domestication, Milanovic/Lenski extraction frontier, Granovetter cascades, Tainter overhead)
     - `SpatialConstructalNetworkOperator` (Bejan constructal conductance, Froude/Archimedes waterway hydrodynamics, West-Bettencourt $N^{1.15}$ scaling, Tinbergen gravity exchange)
     - `CollectiveEcologyAndSanitationOperator` (Barnosky land-use fragmentation, Boserup niche construction, Snow sanitation vs. crowding, Balcan corridor SEIR, Jacobsen salinization, Oke heat island, Colborn ecotoxicology, Wiener homeostasis)
3. **Stratum 3 — Cultural & Institutional Modulators (`TIER_2_CLIODYNAMIC`, 39 Orthogonal Type B Engines)**:
   - Context-specific cultural, political, economic, and falsification-benchmark modules (Turchin-Goldstone SDT, Acemoglu-Robinson institutions, Physical Media Printing, Sovereign Treasury Bonds, Pomeranz Great Divergence, War & Diplomacy, Ostrom Commons, World3/HANDY/DICE pure sandboxes).
   - **Declarative Taxon Compatibility (`SimulationEngineModule.getSupportedTaxa()`)**: Every engine explicitly declares its valid taxa (`Set.of("*")` for Strata 1–2; `Set.of("HOMO_SAPIENS")` for built-in human Stratum 3 engines; or any custom taxon ID for user-authored plugin engines). Non-*Homo sapiens* species (*Homo neanderthalensis*, *Homo erectus*, *Castor*, *Macrotermes*, etc.) run **100% autonomously on Strata 1 + 2** with all *Homo sapiens* Type B engines automatically unchecked.

See [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](docs/SIMULATION_EQUATIONS_AND_VARIABLES.md) and [`docs/TYPE_B_ENGINES_VALIDITY_CONDITIONS_CATALOG.md`](docs/TYPE_B_ENGINES_VALIDITY_CONDITIONS_CATALOG.md) for complete mathematical specifications.

---

## 📂 Unified Drop-In Extensibility & File Locations

Ether uses a consistent **drop-in directory convention** (configured via `EtherPaths` and optional `ETHER_DATA_DIR`, `ETHER_USER_PRESETS_DIR`, `ETHER_SAVES_DIR`, `ETHER_LOGS_DIR`, `ETHER_CACHE_DIR` environment variables) so custom presets and Java engines can be added without modifying core sources:

| Asset Type | Factory Directory (Bundled) | User Drop-In Directory (Auto-Scanned) | Format & Loader |
| :--- | :--- | :--- | :--- |
| **Biophysical Taxa** | `data/presets/taxa/*.json` (1 file per taxon) | `~/.ether_society/user_presets/taxa/*.json` | 1 `OrganismBiophysicalProfile` JSON per file (`OrganismProfilePresetRepository`) + ad-hoc `"OTHER"` picker in UI |
| **Custom Java Engines** | `META-INF/services/...SimulationEngineModule` | `./plugins/*.jar` & `~/.ether_society/plugins/*.jar` | Standard Java `ServiceLoader` JAR implementing `SimulationEngineModule` + `getSupportedTaxa()` (`SimulationEngineRegistry`), or single `.java` source via UI (`ScenarioCustomEngineHandler`) |
| **Planetary Presets** | `data/presets/planets/*.json` | `~/.ether_society/user_presets/planet_presets.json` | JSON (`PresetStorageService`) + UI Import/Export |
| **Ecology Presets** | `data/presets/ecology/*.json` | `~/.ether_society/user_presets/` | JSON (`PresetStorageService`) |
| **Scenarios** | `data/presets/scenarios/*.json` | `~/.ether_society/user_presets/` | JSON / `.ether` bundle (`ScenarioBundleService`) |
| **Cartographic Tensors** | `data/maps/ether/<planet>/<year>/` | Custom raster import via UI `FileChooser` | 19× 16-bit Grayscale PNG + 6× 24-bit RGB PNG + `provenance_and_sources.json` |
| **Saves & Exports** | `./saves/` | Configurable via `ETHER_SAVES_DIR` | GZIP state snapshots, CSV/JSON telemetry, GeoJSON/GeoTIFF/NetCDF/GIF exports |

---

## 📈 Master Visual Synthesis: 45-Scenario Fidelity Curves, 27 State Variables, 2D Cartographic Quality & 8 Epistemological Pillars

Ether systematically generates and updates publication-grade visual synthesis charts across all **45 planetary scenarios** ($-100\,000\text{ BP}$ to $+2320\text{ CE}$), all **27 canonical telemetry state variables**, **2D cartographic density & 9D geocultural tensor rasters**, and the **8 bottom-up epistemological validation pillars**:

### 1. Chronological Fidelity Curve Across All 45 Scenarios & Continuous Tolerance Floor $100\% - \tau(t)$
![1. Master 45-Scenario Fidelity Curve & Continuous Epistemic Tolerance Envelope](docs/images/charts/chart1_45_scenarios_fidelity_curve.png)

### 2. Quality Profile of All 27 Canonical Telemetry State Variables (Mean Fidelity, $[Q_1, Q_3]$ Spread & Tier Classification)
![2. Quality Profile of All 27 Canonical State Variables](docs/images/charts/chart2_27_variables_quality_profile.png)

### 3. 2D Cartographic Raster Fidelity (Pearson $r$, SSIM, Jaccard IoU) & 9-Dimensional Geocultural Tensor Quality Curves
![3. 2D Cartographic Raster Fidelity & 9D Geocultural Tensor Quality Curves](docs/images/charts/chart3_cartographic_2d_quality_curves.png)

### 4. Multi-Scenario $\times$ 27-Variable Empirical MAPE Discrepancy Heatmap Matrix
![4. Multi-Scenario x 27-Variable Empirical MAPE Discrepancy Heatmap Matrix](docs/images/charts/chart4_multi_scenario_heatmap_matrix.png)

### 5. Pillars 6, 7 & 8 Executive Validation Summary: 500-Year & 250-Year Free-Runs, 7 Non-Eurasian Spatial Hold-Outs & Canonical Debates
![5. Pillars 6, 7 & 8 Synthesis: Multi-Century Free-Runs, 7 Spatial Hold-Outs & Canonical Debates](docs/images/charts/chart5_pillars_6_and_7_validation_summary.png)

### 6. Multi-Resolution H3 Throughput Scaling (`Res 2` to `Res 7`) & Computational ROI Pareto Frontier
![6. Multi-Resolution H3 Throughput Scaling & Computational ROI Pareto Frontier](docs/images/charts/chart6_engine_scaling_and_roi_pareto.png)

**Full Academic Paper & Epistemological Falsification Reference**:
* **[`docs/paper/ACADEMIC_PAPER_PLANETARY_CLIODYNAMICS_FALSIFICATION.md`](docs/paper/ACADEMIC_PAPER_PLANETARY_CLIODYNAMICS_FALSIFICATION.md)** (10-Chapter Classical Scientific Structure & 8 Bottom-Up Epistemological Pillars)
* **[`docs/SCIENTIFIC_MODEL_EVALUATION_AND_FALSIFICATION.md`](docs/SCIENTIFIC_MODEL_EVALUATION_AND_FALSIFICATION.md)** (Automated Sensitivity, Hypothesis Evaluation & Historical Falsification Specification)
* **[`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)** (Auditable Parametric Deviation & Calibration Registry)

---

## 🔬 4-Axis Scientific Epistemic Falsification & 27 Bifurcation Suite

Ether acts as an **epistemic falsification laboratory** benchmarking competing macroeconomic hypotheses against empirical historical datasets (HYDE 3.4, Maddison 2020, Seshat Databank):

```
┌────────────────────────────────────────┬───────────────────────────────────────────────────────────────────────────────────────────────────┐
│ ETHER 4-AXIS EMPIRICAL FALSIFICATION & BENCHMARK SUITE                                                                                     │
├────────────────────────────────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 1. Great Men vs. Physical Attractor    │ Falsifies Carlyle's hypothesis: leader shocks relax to baseline (τ_1/2 ≈ 17-25 yr, |ΔK| < 1%)    │
│                                        │ τ_relax ≤ 120 years; all leader shocks level out under entropic depreciation (δ = 4%/yr).        │
├────────────────────────────────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 2. Archaeological Detective Anomaly    │ Monitors spectral discrepancy derivative dΩ/dt ≥ 0.015 yr⁻¹ to detect missing historical events │
│                                        │ (Harappa -1900 drought, Roman 3rd c. crisis, Maya 800 CE karst collapse).                        │
├────────────────────────────────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 3. Master 9-Epoch Continuous Mirror    │ Pure unforced integration across 9 canonical epochs from -100,000 BP to 2025 CE (Option B).      │
├────────────────────────────────────────┼───────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 4. Pluggable Engine Ablation Audit     │ Benchmarks marginal ΔRMSE sensitivity and ΔTPS compute savings of 25+ Tier-2 engines (proving    │
│                                        │ World3 is vital post-1900 but disabling it pre-1900 saves +18.4% CPU without fidelity loss).      │
└────────────────────────────────────────┴───────────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 🗺️ 27 Canonical Historical Bifurcation & Rupture Scenarios

Ether formalizes and evaluates 27 canonical historical bifurcation tipping points across three ontological forcing classes (Geophysical, Epidemiological, Socio-Political):

| # | Preset Key & Title | Epoch Window | Forcing Class | Key Biophysical & Cliodynamic Mechanism |
| :-: | :--- | :---: | :---: | :--- |
| **01** | `out_of_africa_100k` : Out-of-Africa Dispersal | -100k ➔ -50k | Class I (MIS-5) | Coastal foraging corridors & genetic drift |
| **02** | `toba_cataclysm_74k` : Toba VEI-8 Volcanic Winter | -74k ➔ -50k | Class I (Aerosols) | Optical depth $\tau \ge 8$, human bottleneck ($N_e \approx 10\text{k}$) |
| **03** | `sahul` : Maritime Settlement of Australia | -50k ➔ -10k | Class III (Maritime) | Wallace line crossing & fire-stick farming |
| **04** | `beringia` : Kelp Highway American Colonization | -25k ➔ -10k | Class I (LGM Sea) | Beringian standstill & Pacific coast migration |
| **05** | `lgm_solutrean` : Last Glacial Maximum Refugia | -20k ➔ -12k | Class I (Ice Sheet) | Thermal refugia & tailored clothing insulation |
| **06** | `younger_dryas` : Natufian Agrarian Sedentism | -10.9k ➔ -9.5k | Class I (AMOC) | Abrupt cooling & wild cereal storage silos |
| **07** | `fertile_crescent` : Neolithic Revolution | -8000 ➔ -5000 | Class III (Agrarian) | Grain surplus, taxation cages & zoonotic disease |
| **08** | `green_sahara` : African Humid Period | -6000 ➔ -3500 | Class I (Orbital) | Mega-Lake Chad & trans-Saharan pastoral migration |
| **09** | `ancient_egypt` : Hydraulic Basin Unification | -3000 ➔ -1000 | Class III (Hydraulic) | Centralized Nile flood basin coordination |
| **10** | `assyrian_empire` : Mesopotamian Soil Salinization | -1900 ➔ -600 | Class I/III (Salts) | Soil salinization & imperial military expansion |
| **11** | `bronze_age_collapse_1200bc` : Sea Peoples Rupture | -1200 ➔ -900 | Class I/III (Drought) | Cascading Eastern Mediterranean palatial collapse |
| **12** | `early_iron_age` : Iron Metallurgy Diffusion | -1000 ➔ -300 | Class III (Metal) | Democratization of cheap iron tools & weapons |
| **13** | `alexander_hellenistic_334bc` : Macedonian Conquest | -334 ➔ -150 | Class III (Conquest) | Achaemenid bullion monetization & Greek koinè |
| **14** | `maurya_empire` : Ashoka Moral State & Rice | -300 ➔ +100 | Class III (Ethics) | Wet-rice surplus & non-violent coordination |
| **15** | `roman_empire` : Pax Romana & Turchin SDT | 0 ➔ +476 | Class III (Institutions)| Maritime trade highways & elite overproduction |
| **16** | `late_antique_ice_age` : 536 CE Volcanic Anomaly | 536 ➔ +650 | Class I/II (Volc+Plague)| Double stratospheric veil & Justinian plague |
| **17** | `islamic_expansion_632` : Arab Agrarian Revolution | 632 ➔ +900 | Class III (Asabiyyah) | Qanat aquifer irrigation & trade unification |
| **18** | `song_dynasty` : Hydraulic Coal Smelting | 1000 ➔ +1279 | Class III (Exergy) | Hydraulic machinery, paper money & coke smelting |
| **19** | `mongol_conquest_1206` : Steppe Nomad Shock | 1206 ➔ +1368 | Class III (Nomad) | Composite bow cavalry & Qanat destructuring |
| **20** | `mali_empire` : Trans-Saharan Gold/Salt Surge | 1324 ➔ +1591 | Class III (Trade) | Trans-Saharan gold monetization & Mansa Musa |
| **21** | `black_death_1347` : Yersinia Pestis Rupture | 1347 ➔ +1450 | Class II (Pathogen) | -50% labor supply shock & feudal wage inversion |
| **22** | `americas_1491` : Pre-Columbian Intensive Agro | 1491 ➔ +1650 | Class III (Ecosystem) | Chinampas, terra preta & high Andean density |
| **23** | `columbian_contact` : Virgin Soil Epidemics | 1492 ➔ +1650 | Class II (Smallpox) | -90% indigenous mortality & Orbis CO2 dip |
| **24** | `tokugawa_japan` : Sakoku Autarkic Equilibrium | 1639 ➔ +1853 | Class III (Autarky) | Zero-growth circular agro-forestry equilibrium |
| **25** | `industrial_1800` : Coal & Steam Thermodynamic Leap | 1800 ➔ +1900 | Class III (Fossil E) | Escape from organic economy & Jevons paradox |
| **26** | `world_wars_totalitarian_1914` : Total Industrial War | 1914 ➔ +1960 | Class III (Total War) | Haber-Bosch nitrogen, nuclear weapons & state |
| **27** | `anthropocene_2000` : The Great Acceleration | 2000 ➔ +2100 | Class III (Global Net) | Planetary boundary overshoot & EROEI net energy |

See [docs/HISTORICAL_BIFURCATIONS_AND_TESTING.md](docs/HISTORICAL_BIFURCATIONS_AND_TESTING.md) for full historical mechanisms and references.

---

## 📈 Historical Validation Kernel (`HistoricalValidationKernel`)

Ether includes an empirical validation engine computing **Root Mean Square Error (RMSE)** and **Coefficient of Determination ($R^2$)** against empirical historical series from -10,000 BCE to 2025 CE calibrated against **Seshat: Global History Databank**, **Maddison Project Database**, **Correlates of War (COW)**, **HYDE 3.4**, and **PMIP4/CMIP6**.

---

## 📄 Master Technical Documentation & Communications

- 🚀 [Deployment & Infrastructure Guide (Local, Docker & GCP Cloud)](docs/DEPLOYMENT_AND_INFRASTRUCTURE.md)
- ⚡ [Unified Planetary Benchmark Suite (Single-Node & Cluster Scaling)](docs/BENCHMARKS.md)
- 📐 [Differential Equations & State Variables Specification](docs/SIMULATION_EQUATIONS_AND_VARIABLES.md)
- 📋 [Parametric Deviations & Model Calibration Registry](docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)
- ⚠️ [Known Systematic Model Limitations & Calibration Drifts](docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md)
- 🧭 [Scientific & Mechanistic Improvement Roadmap (`v1.0` QA & `v1.1+`)](docs/SCIENTIFIC_ROADMAP.md)
- 📡 [Telemetry Architecture & Canonical Observables](docs/TELEMETRY_ARCHITECTURE_AND_OBSERVABLES.md)
- 🧩 [Type B Engines Validity Conditions Catalog](docs/TYPE_B_ENGINES_VALIDITY_CONDITIONS_CATALOG.md)
- 🏗️ [Core System Architecture & Data-Oriented Design](docs/ARCHITECTURE.md)
- 🔬 [Scientific Model Evaluation & Falsification Suite](docs/SCIENTIFIC_MODEL_EVALUATION_AND_FALSIFICATION.md)
- 🌋 [Historical Bifurcations, Tipping Points & Empirical Calibration](docs/HISTORICAL_BIFURCATIONS_AND_TESTING.md)
- 🗺️ [Planetary Cartography, Paleoclimate & GIS Data Pipeline](docs/CARTOGRAPHY_AND_PALEO_DATA.md)
- 🔮 [Predictive Benchmark Datasets & Future Projections (2025-2100+)](docs/PREDICTIVE_DATASETS_AND_FUTURE_PROJECTIONS.md)
- 📊 [Comparative Analysis vs. Global Systemic Models](docs/COMPARISON_WITH_MODELS_FROM_LITERATURE.md)
- 🔒 [Security & System Integrity Audit](docs/SECURITY.md)
- 📢 [Reddit Launch Post](docs/posts/REDDIT_POST.md)
- 💼 [LinkedIn Announcement Post](docs/posts/LINKEDIN_POST.md)

---

## 📄 License & Authors

Distributed under the **MIT License**.

**Authors**:
- **Silvere Martin-Michiellot** (Lead Author & Creator)
- **Antigravity / Gemini AI (Google DeepMind)**

