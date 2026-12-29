# 🧭 Scientific & Mechanistic Improvement Roadmap

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Companion to the Tri-Document Scientific Architecture (`AGENTS.md §8`):*  
> - **Doc 1** ([`SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md)): Canonical executed equations.  
> - **Doc 2** ([`PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)): Active universal closures & calibrations.  
> - **Doc 3** ([`KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`](KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md)): Empirical scenario scorecard & accepted residual model limitations.  
> - **This Roadmap**: Forward-looking **post-v1.0 (`v1.1+`) mechanistic wiring queue** and **multi-horizon research matrix** (zero ad-hoc curve fitting; every track relies on peer-reviewed laws or already-implemented subsystems).

---

## 🎯 1. Post-v1.0 (`v1.1`) High-ROI Mechanistic Wiring Tracks

The v1.0 baseline has completed and promoted into Doc 1 & Doc 2 the core physical closures from Lot 1 & Lot 2: industrial/modern capital deepening (`H-14`), inter-cell mineral & fossil fuel trade with Hubbert workforce coupling (`H-12`), climatic PNV deforestation (`H-04`), sanitation-coupled life expectancy (`H-01`), commercial coinage `mintingGate` (`H-08`), harmonic `informationSpeed` & freight curves (`H-06`), and Younger Dryas multi-decade step stability.

The next engineering cycle (`v1.1`) focuses on **wiring existing biophysical and geopolitical subsystems** that are already present in the codebase but currently clamped or decoupled from their downstream kernels:

| Priority | Track | Linked Doc 3 / Empirical Signal | Root Cause in Current Codebase | Target Mechanistic Wiring & Literature | Primary Code Targets |
|:---:|---|---|---|---|---|
| **v1.1-T1** | **Agronomic Carrying Capacity, Haber-Bosch Unclamping, Fertility Lag & Endemic Parasitic Mortality** | `H-13` (`1950..2023` pop plateaus at `~2.7B` vs. `8.0B`; `ancient_egypt_-3000` overshoots to `14M` vs. `3–4M`) | 1. `EnvironmentalKernel.java:274` clamps `soilFert` at `1.2f`, clipping `SoilNutrientNPKEngine`'s Haber-Bosch synthetic nitrogen synthesis (`liebigFactor` up to `1.85`) and `SelectiveBreedingEngine`'s Green Revolution gains (`1.5×`).<br>2. `DemographicKernel.java:409-428` equilibrates fertility instantaneously to local `k_pc`/`h`, omitting the 1–2 generation demographic-transition lag in the post-1950 Global South.<br>3. `pathogenLoad` (tropical & alluvial vector burden computed in `PreComputeBiophysicalInitHelper.java:247-249` and `AnalyticalEpidemiologyModel.java:79`) is evaluated at `t0` but never wired into `DemographicKernel` tick mortality. | 1. Lift the `1.2f` `soilFert` clamp so Haber-Bosch nitrogen (`Smil 2001`) and varietal selection (`Evenson & Gollin 2003`) propagate into `biomassAgriculture` NPP.<br>2. Add a $C^1$ generational fertility inertia state (15–25 yr relaxation, `Lee 2003`; `Galor & Weil 2000`) to capture the post-1950 Global South demographic boom.<br>3. Wire `pathogenLoad` directly into `DemographicKernel.java` + `demographic.rs` baseline mortality (`Anderson & May 1991`; `Codeço 2001`) to cap dense irrigated ancient deltas (`Nile`, `Mesopotamia`, `Indus`) endogenously. | `EnvironmentalKernel.java`, `SoilNutrientNPKEngine.java`, `SelectiveBreedingEngine.java`, `DemographicKernel.java`, `native/ether-core-native/src/demographic.rs`, `AnalyticalEpidemiologyModel.java` |
| **v1.1-T2** | **Cultural & Geopolitical Barrier Friction on Knowledge Diffusion** | `industrial_1800` premature global industrialization outside Western Europe (`2D r = +0.852`, industrial spillover into Eurasia/Africa) | `NetworkFlowKernel.evolveNonRivalKnowledge` (`NetworkFlowKernel.java:957-964`) cites *Spolaore & Wacziarg (2009)*, but `diffAlpha` currently diffuses `nonRivalKnowledge` purely along physical `edgeConductance` without attenuating across polity borders, extractive institutions, or cultural tensor distance (`Polity`, `CultureKernel`). | Multiply `diffAlpha` by a $C^1$ barrier factor $\phi_{\text{SW}}(d_{\text{cult}}, \tau_{\text{border}}, I_{\text{inst}}) \in (0, 1]$ driven by existing `CultureKernel` cultural tensor distance and `Polity` border / institutional openness (`Spolaore & Wacziarg 2009`; `Acemoglu & Robinson 2012`), producing endogenous 19th-century regional divergence with zero calendar gating. | `NetworkFlowKernel.java`, `CultureKernel.java`, `Polity.java` |
| **v1.1-T3** | **Secondary Fine-Grained Refinements (Lot 3 Backlog)** | `H-15` (ancient scribal literacy & arid highland drift), `H-02` (pre-steam coal), `H-03` (coarse-mesh urbanization) | Minor residual scale offsets across specific regimes: (a) scribal elite literacy ceiling vs. mass schooling; (b) arid-zone hydraulic engineering (`chinampa`/`qanat`/terrace irrigation) in Mesoamerica/Andes; (c) pre-steam domestic coal heating under timber scarcity (`Wrigley 2010`); (d) sub-grid city density scaling on Res-3/4 meshes. | Literature-backed optional refinements only where justified by multi-epoch cross-validation without adding Category B tunables. | `TelemetryDagNodeHelper.java`, `SoilWaterRetentionEngine.java`, `ThermodynamicCapitalKernel.java` |
| **v1.1-T4** | **Industrial Secondary-Metal Recycling, Modern Energy Substitution & Post-Shock Archival Knowledge Retention** | `H-16` (`1950`: `metalSmelting` `110 → 23`, `primaryEnergy` `151 → 137`, $e_0$ `63 → 57 yr` after 1970); `H-17` (`1347`: `informationSpeed` `121 → 44 km/d`, `currencyDebasement` `72 → 11` post-Plague) | 1. In `great_acceleration_1950`, high-intensity industrial steel/ore demand exhausts local `metalResource` faster than inter-cell diffusion and `ResourceRecyclingEngine` scrap recovery replenish it, while oil/gas/nuclear/renewable electrification scales too slowly after 1970.<br>2. In `black_death_1347`, temporary post-plague capital/population contraction decays `nonRivalKnowledge` and frontier $\log_{10}\Pi_{\text{info}}$ symmetrically, ignoring the high retention of codified/written archives. | 1. Wire closed-loop secondary metal recycling throughput (`Graedel et al. 2011`) and long-range maritime bulk ore conductance + modern oil/gas/nuclear power substitution (`Smil 2017`).<br>2. Introduce asymmetric codified-knowledge decay in `NetworkFlowKernel.evolveNonRivalKnowledge` (`Henrich 2004`: literate/archived know-how decays orders of magnitude slower than physical capital during demographic shocks). | `ResourceRecyclingEngine.java`, `ThermodynamicCapitalKernel.java`, `RenewableEnergyPhysicsEngine.java`, `NetworkFlowKernel.java` |
| **v1.1-T5** | **"Maxwellization" Audit & Endogenous Cultural/Religious Phase Transitions** | Reductionist mandate (`AGENTS.md §2.4`); historical ideological regime shifts (e.g., Roman Empire Christianization) | 1. Audit all Level 1 & Stratum 2 laws to confirm universal cross-taxa biophysical formulation (zero hidden human-only assumptions) and investigate unifying coupled transport/conservation fluxes into compact Maxwell-like field equations.<br>2. Cultural tensor evolution (`CultureKernel`) diffuses traits smoothly but lacks endogenous state-backed ideological phase transitions (e.g., minority universalist creed capturing an imperial network). | 1. Systematic Stratum 1/2 symmetry & conservation audit (`AGENTS.md §2`).<br>2. Nonlinear prestige/network-adoption threshold dynamics on `CultureKernel` + `Polity` (Granovetter threshold / Centola complex contagion / Whitehouse Big Gods) tested on `earth_+0_pax_romana_augustus_0`. | `CultureKernel.java`, `PolityEvolutionEngine.java`, `CollectiveCooperationHierarchyOperator.java` |

---

## 🔭 2. Multi-Horizon Risk Matrix (Equation-Discovery & Historical-Research Tool)

This matrix catalogs the remaining **emergent physical, ecological, and historical risks** observed across time horizons. Each row acts as a prompt to verify whether an observed drift reflects a missing mechanistic law (`v1.1+`) or an accepted coarse-grained limitation (`Doc 3`).

| Horizon | Observed / Projected Risk | Empirical Signal | Missing / Unwired Mechanism | Candidate Literature / Track |
|---|---|---|---|---|
| **50 – 250 yr** *(Modern / Industrial)* | **Post-1950 Demographic Ceiling (`H-13`)** | `great_acceleration_1950`: world population stalls near `2.7B` instead of `8.0B`. | `soilFert <= 1.2f` clips Haber-Bosch (`1.85×`) + instantaneous fertility response lacks generational lag. | **v1.1-T1** (`Smil 2001`; `Lee 2003`; `Evenson & Gollin 2003`). |
| **50 – 250 yr** *(Modern / Industrial)* | **Post-1970 Per-Capita Metal & Energy Depletion (`H-16`)** | `great_acceleration_1950`: `metalSmelting` falls `110 → 23`, `primaryEnergy` `151 → 137`, $e_0$ `63 → 57 yr` even at flat population. | Local ore exhaustion outpaces scrap recycling (`ResourceRecyclingEngine`) and maritime ore trade; slow oil/gas/nuclear substitution. | **v1.1-T4** (`Graedel et al. 2011`; `Smil 2017`). |
| **100 – 200 yr** *(Medieval / Post-Shock)* | **Post-Shock Knowledge & Network Erosion (`H-17`)** | `black_death_1347`: `informationSpeed` drops `121 → 44 km/d` ($r = -0.99$) after 1347 mortality shock. | Symmetric `nonRivalKnowledge` decay ignores asymmetric archival/written knowledge retention during demographic contractions. | **v1.1-T4** (`Henrich 2004`). |
| **100 – 200 yr** *(Industrial)* | **Premature Global Industrial Spillover** | `industrial_1800`: rapid non-rival knowledge diffusion narrows the 19th-century Great Divergence too quickly. | `NetworkFlowKernel` knowledge diffusion ignores existing polity borders, institutional openness, and cultural tensors. | **v1.1-T2** (`Spolaore & Wacziarg 2009`; `Acemoglu & Robinson 2012`). |
| **1,000 – 3,000 yr** *(Antiquity / Alluvial Deltas)* | **Dense Irrigated Delta Overshoot (`H-13`)** | `ancient_egypt_-3000`: Nile Valley overshoots to `~14M` (vs. `3–4M` empirical). | `pathogenLoad` (schistosomiasis / malaria / waterborne endemic burden) is initialized at `t0` but not read in `DemographicKernel` mortality. | **v1.1-T1** (`Anderson & May 1991`; `Codeço 2001`). |
| **1,000 – 2,500 yr** *(Bronze Age / Classical)* | **Arid Highland vs. Humid Lowland Spatial Drift (`H-15`)** | `mesoamerica` (`-1500..900`): 2D $r$ decays (`+1.000 → +0.287`) as humid lowlands outgrow Valley of Mexico. | Explicit hydraulic engineering (terrace / chinampa / qanat irrigation) boosting arid-zone soil moisture retention. | **v1.1-T3** (`Scarborough 2003`; `Bruins et al.`; `SoilWaterRetentionEngine`). |
| **5,000 – 50,000 yr** *(Paleolithic → Holocene)* | **Spontaneous Neolithic & Industrial Take-Off** | `sahul_-50000` (`26.50%` MAPE, `0.00%` deep-time baselines) and `fertile_crescent_-8000` (`r = +0.963`) pass cleanly; multi-millennial unguided domestication spread remains exploratory. | Fisher-KPP domestication wave-of-advance (`Pinhasi et al. 2005`) and endogenous factor-price industrial ignition (`Allen 2009`). | Exploratory long-horizon research (`v1.2+`). |

---

## 🧪 3. Active Verification Queue

### 3.1 Pre-v1.0 Release Validation Batch (`HEAD = 54beffe9`)
Validates `t0` CO₂ baseline seeding, inter-hexagonal `globalTradeVolume` normalization (`9.0e8 GJ/yr`), `currencyDebasement` `commercialPerCapGJ` threshold + `t0` guard, and zero regressions before cutting the v1.0 release:
1. **`earth_+1950_great_acceleration`** *(Res 4 global, 1950–2023)* — Verifies zero `t0` CO₂ cold-start drop (`311 ppm`) and calibrated `globalTradeVolume` trajectory.
2. **`earth_+1347_black_death_1347`** *(Res 4 global, 1347–1447)* — Verifies `currencyDebasement` onset (`>= 0.05 yr`) and medieval `globalTradeVolume` + `e0` stability.
3. **`earth_+1800_industrial_1800`** *(Res 4 global, 1800–1913)* — Verifies industrial `globalTradeVolume`, `informationSpeed`, `CO2`, and `urbanizationRate`.
4. **`earth_-50000_sahul`** *(Res 4 windowed, -50000–1788)* — Verifies zero tick-1 CO₂ jump (`215 ppm`), Younger Dryas smooth stepping, and exact `0.00%` deep-time baselines.

### 3.2 Post-v1.0 (`v1.1`) Validation Benchmarks (After Wiring T1 & T2)
1. **`earth_+1950_great_acceleration`** & **`earth_-3000_ancient_egypt`** — Primary validation pair for **v1.1-T1** (post-1950 `2.5B → 8B` ascent + Nile delta endemic mortality cap).
2. **`earth_+1800_industrial_1800`** — Primary validation benchmark for **v1.1-T2** (19th-century Great Divergence under Spolaore–Wacziarg cultural/institutional friction).
3. **`earth_+1639_tokugawa_japan`** *(Res 7 windowed, 1639–1868)* — Ocean-isolated high-resolution demographic & forest fidelity benchmark.
4. **`earth_+0_pax_romana_augustus_0`** *(Res 3 global, 0–500 CE)* & **`earth_+1492_whatif_americas_no_contact`** *(Res 5 windowed, 1492–1849)* — Out-of-sample imperial secular cycles and continental counterfactuals.

---

## 🛠️ 4. Pre-v1.0 Operational QA, UI, Full-Scenario & Publication Checklist

Tracked end-to-end before finalizing `v1.0.0` (prior to opening `v1.1` mechanistic tracks):

### 4.1 Desktop GUI, Localization & Runtime QA
- [ ] **Full Ether Studio UI Review**: end-to-end walkthrough of all 7 tabs, telemetry displays, and post-2025 prospective scenario setup in Tab 3 (`ScenarioSetupPanel`).
- [ ] **Localization & Encoding Audit (`I18n`)**: diagnose slow UI language switching, verify all strings & UTF-8 encoding in Tabs 2 & 3 across `EN`, `FR`, `DE`, `ES`, `ZH`.
- [ ] **GUI Snapshot Settings**: verify snapshot cadence, storage paths, and checkpoint resume controls in the GUI.
- [ ] **Cultural Matrix Window**: validate layout, readability, and live updates of the 9D geocultural matrix panel.
- [ ] **Video Recording**: test end-to-end GIF/video capture from `H3MapCanvas`.
- [ ] **Headless-in-GUI Mode**: test pausing/stopping simulation cleanly while verifying live variable inspection and Exogenous Perturbation Console ("God Mode") remain responsive.
- [ ] **GCP Cluster & Replay Workflow**: verify local cluster launch and local GUI replay of remote GCP cluster outputs (`fetch-results.sh`).

### 4.2 Complete Scenario Suite, Prospective Runs & Reporting
- [ ] **Full Local & Prospective Scenario Campaign**: execute the complete catalog of standard scenarios — including **1945 post-WWII**, **Earth 2026–2050** / standard post-2025 prospective trajectories (`SSP1`–`SSP5`, `ETHER_CALIBRATED`), and **off-Earth planets** (`mars`, `moon`, `titan`, `venus`, `mercury`).
- [ ] **Comparative Analytics & Report Generation Tabs**: test multi-run comparison and automated report generation across all future/prospective scenarios (including standard post-2025).
- [ ] **Cartographic Map Fidelity in Reports**: verify 2D map projections, legends, and spatial fidelity overlays in generated reports.

### 4.3 Publication, Visual Assets & Academic Paper
- [ ] **Refresh Visual Assets & README Charts**: regenerate all 6 synthesis charts (`docs/images/charts/chart1`..`chart6`) and update globe/report screenshots (`docs/images/screenshots/`) in `README.md`.
- [ ] **Scientific Falsification Suite & Paper Refresh**: run the full `-Pacademic-paper` falsification & ablation suite and update [`docs/paper/ACADEMIC_PAPER_PLANETARY_CLIODYNAMICS_FALSIFICATION.md`](paper/ACADEMIC_PAPER_PLANETARY_CLIODYNAMICS_FALSIFICATION.md) to `v1.0.0`.

