# 🔬 Accepted Residual Model Limitations & Empirical Scenario Scorecard

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity & Anti-Overfitting Discipline*  
> *Tri-Document Ecosystem:*  
> 1. **Theoretical Optimal Norm**: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md) — published physical, biological, and cliodynamic laws.  
> 2. **Runtime Reality & Universal Closures**: [`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md) — all active universal calibrations, mesh closures, and resolved cross-scenario fixes.  
> 3. **Accepted Residual Limitations (This Document)**: strictly the remaining unfixed margins of error, epistemological boundaries, and isolated scenario-specific limits observed in live verification runs.

---

## 🎯 1. Scope & Inclusion Discipline (The Residual $\delta / \varepsilon$ of a Model)

A model remains a model. Whenever a systemic cross-scenario drift is resolved in code via a universal physical closure or calibration, it is **removed from this document** and documented in [`PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md) (while the complete equation always lives in [`SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md)).

This register therefore retains **only the residual $\delta / \varepsilon$ margin of error** that we consciously accept without ad-hoc curve fitting (`AGENTS.md` §8.3):
1. **Discretization & Scale Frontiers**: phenomena that could only be resolved by microscopic cohorts, ultra-short $\Delta t$, or extreme spatial grid resolution.
2. **Historical Contingencies & Imponderables**: localized mini-catastrophes, idiosyncratic leadership shocks, or scenario-specific event amplitudes outside universal physical/biophysical laws.
3. **Intrinsic Epistemological Boundaries**: unit incommensurability (physical SI vs. retrospective Maddison USD), administrative MAUP, and historical dataset uncertainty.

> [!IMPORTANT]
> **Exclusion of Low-Resolution Misconfiguration Artifacts**: Discrepancies caused by running a regional scenario below its native spatial resolution (e.g., Nile Valley or Mesoamerica at Res 3 instead of Res 7) are configuration errors and are excluded from this register.

### Continuous Multi-Millennial Uncertainty Envelope ($\tau(t)$)
Empirical discrepancies are evaluated against the $C^1$-smooth historical uncertainty horizon (`AGENTS.md` §8.3):
$$\tau(t) = \tau_{\text{mod}} + \frac{\tau_{\text{paleo}} - \tau_{\text{mod}}}{1 + \exp\!\left(\dfrac{t - 1200}{300}\right)}, \qquad \tau_{\text{paleo}} = 50.0\%, \quad \tau_{\text{mod}} = 5.0\%$$

---

## 🌐 2. Accepted Residual Limitations (`LIM-01` .. `LIM-03`)

### LIM-01: Exogenous Historical Contingencies Outside Universal Laws (`black_death_1347`, `late_antique_536`, `world_wars_1914`)
* **Observed Across**:
  * `black_death_1347` (1347–1365 CE, Res 3 & Res 4): `EventCellularShockHelper` injects the primary 1347 *Yersinia pestis* mortality wave, keeping the 18-year global mean within `6.1%` MAPE (`439.9M` vs `433.8M`), but without scripting every subsequent regional echo wave (1361, 1369) global population rebounds sooner than in the historical record.
  * `late_antique_536` (536–564 CE, Res 3): `worldPopulation` aligns within `8.45%` MAPE ($r = +0.858$, `209.1M` vs `193.5M`) with a muted Justinian Plague trough.
  * `world_wars_totalitarian_1914` (1914–1959 CE, Res 3): universal physical/institutional dynamics track `worldPopulation` (`10.2%`, $r=+0.93$), `urbanizationRate` (`9.9%`, $r=+0.96$), `inequalityExtractionRatio` (`8.9%`, $r=+0.85$), and `deforestationRate` (`2.9%`, $r=+0.96$), but without scripting contingent WWI/WWII total-war ideological ruptures and war-bond mobilization, endogenous `sociopoliticalInstability` declines as per-capita energy rises (`13.4` vs `56.9` ref) and `sovereignDebtBurden` shows a residual offset (`69.1%` vs `97.7%` ref, $r = +0.84$).
* **Root Cause**: Universal physical and biophysical laws cannot predict the exact date, epicenter, or fiscal bookkeeping of contingent historical shocks (epidemic echo waves, assassinations, war-bond mobilization). The optional historical event catalog (`historical_events_catalog.json` / `PreComputeClimateAndResourceHelper`) injects only primary natural catastrophe impulses.
* **Status**: 🟡 **Accepted event-catalog boundary** (may be refined in `historical_events_catalog.json` without altering universal kernels).

---

### LIM-02: Sub-Grid Topographic Slope Sensitivity in Topsoil Erosion (`soilErosionRate`)
* **Observed Across**: `late_antique_536` (`29.8%` vs `16.4%` ref, $r = +0.925$); `world_wars_totalitarian_1914` (`23.2%` vs `44.5%` ref, $r = +1.000$).
* **Root Cause**: Even with continuous tillage $C_{\text{crop}}(k_{\text{pc}})$ and alluvial replenishment (`DeforestationErosionEngine`), averaging sub-grid Terrain Ruggedness Index (TRI) over coarse H3 Res 3 hexagons (~12,393 km²/cell) introduces a residual level offset between upland-tilled ancient basins and mechanized lowland plains while preserving trajectory correlation ($r > +0.92$).
* **Status**: ⚪ **Accepted coarse-mesh spatial aggregation residual**.

---

### LIM-03: Structural Epistemological Boundaries (Maddison USD $U^M$, Urban MAUP & SDT Hysteresis)
* **Observed Across**: All global epochs (`grossWorldProduct` $U^M = 99.8\%$ in `1914 CE` despite $r = +0.967$, and $U^M = 98.4\%$ in `536 CE` despite $r = +0.935$; municipal urban borders vs. continuous H3 population density; 40–60 yr secular-cycle SDT relaxation lag).
* **Root Cause**:
  1. Conserved SI physical units (`kg`, `GJ`, `persons`) are epistemologically incommensurable with retrospective 1990 Geary-Khamis international dollars (Maddison Project).
  2. Discrete administrative city boundaries exhibit the Modifiable Areal Unit Problem (MAUP) when compared against hexagonal geodesic grids.
  3. Secular-cycle elite overproduction and cohesion exhibit intrinsic generational hysteresis ($\tau \sim 40\text{--}60\,\text{yr}$).
* **Status**: ⚪ **Intrinsic epistemological boundary** (ad-hoc scalar multipliers to force-fit USD are strictly prohibited per `AGENTS.md` §5.1 & §8.3).

---

### LIM-04: Spatial Resolution Effects & Sub-Grid Corridor Heterogeneity (Equations vs. Discretized Geography)
* **Physical Distinction**: Although all Ether core equations are mathematically scale-invariant (`Contract 3`, `WorldBuffer.cellAreaKm2`, verified to $<0.2\%$ divergence across H3 Res 3 $\leftrightarrow$ Res 5 on homogeneous terrain), the **discretized input geography is not scale-invariant** whenever a critical ecological or hydrological corridor is narrower than the H3 hexagon diameter or the input raster pixel. All canonical global rasters (`data/maps/ether/earth/`) are currently encoded at `2048 × 1024 px` ($\sim 19.5\,\text{km/px}$ at the equator), which is $\sim 7\times$ coarser linearly ($\sim 55\times$ coarser in area) than H3 Res 7 ($\sim 2.4\,\text{km}$ width, $5.16\,\text{km}^2$/cell). Consequently, a $10\text{--}20\,\text{km}$ alluvial ribbon such as the Nile Valley spans less than one global raster pixel and suffers sub-pixel desert mixing at Res 7 unless augmented with high-resolution regional raster tiles (ETOPO 2022 15″, WorldClim/CHELSA 30″, HydroSHEDS/HydroRIVERS 15″). Similarly, at H3 Res 3 ($\sim 120\,\text{km}$ diameter), narrow valleys and straits are diluted inside surrounding desert/mountain cells.
* **Cross-Resolution Comparison Protocol**: When comparing two scenarios executed at different H3 resolutions (e.g. Res 3 global vs. Res 5 regional), 1D scalar aggregates remain directly comparable over their date intersection, and 2D cellular comparisons (`CellularMapComparisonMetrics.compareCellsToCells`) transparently aggregate the finer mesh onto the common parent resolution $\min(\text{res}_A, \text{res}_B)$ via `H3.cellToParent`. Nevertheless, rigorous $H_0$/$H_1$ falsification twins must ideally be executed at **identical H3 resolution** to eliminate sub-grid topographic/alluvial dilution bias.

---

### LIM-05: Windowed (Regional) vs. Global Domain Comparison & Boundary Coupling
* **Ocean-Isolated vs. Open Continental Windows**: Executing the same scenario inside a regional bounding box (`clippingEnabled = true`) versus on the full planetary sphere at identical H3 resolution behaves very differently depending on boundary topology (validated by `WindowedVsGlobalSpatialFalsificationHarness`):
  1. **Ocean-Isolated Domains** (*Pre-Columbian Americas, Madagascar, Tasmania, Sakoku Japan, Iceland*): The bounding box perimeter falls entirely in open ocean, producing **zero terrestrial cross-boundary flux** (no migration, trade, or knowledge leakage). Interior trajectories match the global sphere to within `coreMAPE ~ 1–2%` ($r > 0.99$), with the sole residual physical difference arising from **globally well-mixed atmospheric reservoirs** (`globalCo2Ppm`), where a regional window only integrates local carbon fluxes rather than global Eurasian emissions.
  2. **Open Continental Domains** (*Nile Valley, Mediterranean, Europe, China*): Real terrestrial flows (migration, trade, warfare, upstream river discharge, epidemic waves) cross the perimeter. Closed borders introduce boundary reflection artifacts; comparisons must therefore exclude the 8% tagged rim (`isBoundaryCell = true`) and evaluate interior `coreMAPE` and `boundaryReflectionIndex`.
* **Rigorous $H_0$/$H_1$ Protocol**: Comparing a global scenario ($H_0$, e.g. `earth_+1492_columbian_contact`) against a regional counterfactual ($H_1$, e.g. `earth_+1492_whatif_americas_no_contact`) requires **zonal extraction** of $H_0$ over the exact same geographic bounding box (`[-45°, +30°] × [-110°, -35°]`), identical H3 resolution, and identical time window (`[1492 .. 1650]`).

---

### LIM-06: Open Structural Hypotheses & Audit Backlog Pending Post-Fix Colab Confirmation
Following the Level 0/1 physical unification (unified climate integrator, Tier 1 metapopulation SEIR, 2D Darcy + conservative downhill watershed, Lavoisier closures, and 352-byte Rust FFI parity), four structural hypotheses observed in pre-fix Colab runs and one remaining equation-simplification audit item are formally tracked here for confirmation on the next post-fix Colab batch (zero ad-hoc parameter tuning prior to empirical verification):

1. **H-01 — Asabiyyah Urbanization & Elite-Overproduction Coupling (`PolityEvolutionEngine`)**: Pre-fix runs (`1347`, `1492`, `1800`, `1950`) exhibited negative correlation ($r = -0.66\text{ to }-0.97$) on `asabiyyahSocialCohesion` because `lProj` grows faster than polity radius during industrialization, driving `overextension -> 0` and pulling `targetAsab` upward rather than reflecting urban atomization and elite overproduction (Ibn Khaldun / Turchin 2003). To be re-evaluated post-fix.
2. **H-02 — Pre-Industrial Domestic Coal Heating Under Timber Scarcity (`ThermodynamicCapitalKernel`)**: Pre-fix `1347` and `1492` runs showed negative correlation on `fossilSharePrimaryEnergy` ($r \approx -0.94$) because coal access is currently gated by `steamEngineAccess`, omitting pre-steam domestic/artisanal coal heating triggered by local wood scarcity (Wrigley 2010). To be confirmed post-fix.
3. **H-03 — Sub-Grid Urbanization Dilution (`DemographicMetricsHelper`)**: In Res-3/Res-4 global runs (`1800`, `1950`), averaging urban density over a full `~1 770 km²` cell may depress `urbanizationRate` (`~20%` vs `42%` ref) relative to the non-agricultural activity share $\theta_{\text{craft}} + \theta_{\text{coord}}$ from `ActivityAllocationKernel`. To be re-measured once `1950` demographic growth is restored.
4. **H-04 — Potential Natural Vegetation (PNV) vs. $t_0$ Forest Baseline (`deforestationRate`)**: `WorldBuffer.baselineBiomassNatural` currently snapshots `biomassNatural` at $t_0$ rather than pre-anthropogenic climatic PNV (Williams 2003 / HYDE 3.4), creating a `+20–30%` positive level offset on modern (`1800`, `1950`) starts and a `100.00%` ceiling on isolated `1492 What-If`.
5. **H-05 (RESOLVED — Option A Implemented; Option B $K_{\text{info}}$ Archived as Future Track)**: The multi-millennial circular $L \leftrightarrow \psi_{\text{conv}}$ feedback loop in `NetworkFlowKernel.evolveNonRivalKnowledge` has been eliminated by removing the circular $\psi_{\text{conv}}$ term from `logChannelCeiling` so the Shannon-Landauer ceiling depends strictly on real per-capita useful work flux $U/N$, connected network size $N_{\text{net}}$, and human capital $h_i$ (100% energy-carrier agnostic). Verified across 4 regimes: Ancient Egypt `-3000` (500 yr: `maxInfoLog = 4.08`, `fossil = 0.0%`), `1347` (50 yr: `maxInfoLog = 4.85`, `fossil = 15.9%`), `1800` (50 yr: `maxInfoLog = 6.03`, clean industrial takeoff), and `1950` (50 yr: `maxInfoLog = 8.99`). *Future optional research track (Option B — Tri-Class Physical Capital $K_{\text{info}}$)*: if later multi-millennial runs require explicit physical archive/media destruction (Library of Alexandria, Bronze Age Collapse), `capitalInformation` [kg] remains a clean optional extension.
6. **H-06 — Homogeneous $t_0$ Capital Initialization in `1950` & Phase-2 Demographic Boom Ceiling (`PreComputePhase` / `DemographicKernel`)**: Deep diagnosis of `earth_+1950_great_acceleration` (`2.53B -> 2.95B` by 1999 vs `6.0B` historical) proved that food/Malthusian capacity is NOT limiting (`densityFeedback = 1.00`, 0% caloric stress). Instead, `1950` initializes `k_pc = 5 200 kg/cap` nearly homogeneously across the globe (giving 1950 rural India, China, and Sub-Saharan Africa immediate `modernMedicine = 1.0`, `e0 = 66 yr`, and rapid `humanCapital` schooling compression to `7-10 yr` by 1970, whereas historical 1950 global `e0` was `46.5 yr` with stark regional capital heterogeneity). Because universal replacement-anchored fertility (`2.02`) is validated across `-3000`, `1347`, `1492`, and `1800`, we explicitly reject distorting the universal fertility law (Cat. C overfitting) and instead track spatially heterogeneous 1950 capital/schooling raster initialization as the clean physical fix.
7. **H-07 — Maritime Freight Cost Index Slope (`TelemetryDagNodeHelper.shippingFreightCostIndex`)**: Across the `2026-12-20` Colab batch (`v1.0.0-beta.11`), `shippingFreightCostIndex` underestimated pre-industrial freight costs (`404` vs `847` in `1347`; `422` vs `645` in `1492`) while overestimating `1800 CE` (`236` vs `155`, $r = +0.857$), indicating that `1250 / (1 + 0.85 tanh(G/1.5) + 8.5 tanh(psi/120))` over-credits medieval coastal sail conductance relative to 19th-century steamship freight compression (Harley 1988; North 1958).
8. **H-08 — 19th-Century Telegraph Onset Lag (`TelemetryDagNodeHelper.informationSpeed`)**: `1800 CE` achieved $r = +0.994$ trajectory alignment on `informationSpeed`, but mean velocity remained `365 km/day` vs `5,103 km/day` reference because the electronic carrier transition (`psiConv = 240 W/kg`, `fosPct = 45%`) activates later than historical telegraphy (1844 CE, when global `fosPct ~ 20–25%`).
9. **H-09 — Post-1950 Soil Fertility Ceiling (`SoilNutrientNPKEngine`, `debug_1950.json`)**: In `earth_+1950_great_acceleration` (Res 4, 288,122 cells, 2023 end-state), `meanSoilFertility` settled at `0.1604` despite industrial Haber-Bosch nitrogen availability (with zero NaNs/negatives/dead alerts). To be re-audited post-SEIR IFR fix alongside `H-06` to verify whether soil fertility limits the `2.5B -> 8.0B` Green Revolution expansion.
10. **H-10 — Pre-Industrial Apex Elite Wealth Multiple Compression (`eliteWealthMultiple`)**: Consistently compressed below historical dynastic/monarch apex wealth multiples across `1347` (`100k` vs `288k`), `1492` (`61k` vs `394k`), and `1800` (`230k` vs `1.15M`), reflecting finite-cell spatial aggregation smoothing extreme single-ruler Pareto tail concentration (Scheidel 2017).
11. **Audit Backlog — Native Rust v2 Scope & Architectural Guardrails**: All legacy v1 kernels (`UrbanKernel`/`urban.rs`, `FluxKernel`/`flux.rs`, diverged `environmental.rs`, `PhysicalPlanetaryAtmosphereSolver`), 13 unregistered SPI engines, the Rust `tier1_batch.rs` climate/MEP clobbers, capital split-brain, Saharan `rainfall` dual-writer (`Charney` publishes `charneyRainAnomalyMmYr` to single-writer `MaximumEntropyProductionEngine`), duplicate migration (`ThermodynamicMigrationEngine` removed from live SPI; Law 5 `NetworkFlowKernel` is unconditionally the sole migration owner), `ThermodynamicPrimeMoversEngine` `piK` sigmoids, `PhysicalLawEngine` static god-mode switches, dead `operators.rs` bits 0–3 FFI marshaling, Lavoisier leaks (`IsruAutarky`, `KondratievSchumpeter`, `RicardoDifferentialLandRent`), and all 21 Type B `k_pc` masking sigmoids (with zero Earth-calendar `appliesAtYear` cliffs so every engine remains exoplanet-agnostic and relies on physical observables + `AutoEpochScenarioHelper` defaults) have been resolved and locked by the synchronous local `.githooks/pre-push` gate (`mvn test -Pguardrails` + Rust `#![deny(dead_code, unused_imports, unused_variables)]`, including single-writer ownership on `temperature`, `rainfall`, `energyWind`, `biomassNatural`, strict anti-sigmoid/anti-calendar-gate ratchets, and a 10-year Madagascar H3 Res-5 suite with live Polities, Lavoisier conservation, and Java/Rust parity). Note on Hill functions: $n=1$ (Michaelis-Menten) and $n=2$ represent standard biophysical saturation/cooperative kinetics, whereas the steep $n=6, 10$ Hill exponents in `ThermodynamicCapitalKernel.computeFuelAccessProfile` act as a smooth log-scale thermodynamic ignition threshold (tracked in Doc 2 as a runtime calibration closure rather than a fundamental law). Laws 4 & 5-Culture + Tier 1 Manning/StreamPower + Stratum 2 Ecology run in Rust FFI (`352B` ABI); $O(N)$ Laws 1, 2, 3, 5-transport, 6, `MaximumEntropyProductionEngine`, and `AlbedoClimateEngine` stay in Java to guarantee 100% single-writer climate/hydrology parity.

---

## 📈 3. Empirical Scenario Verification Scorecard

| Scenario Preset | Resolution | Audited Window | Global MAPE | Mean Pearson $r$ | Tier 1 Key Checks (Pop / CO₂ / $e_0$ / 2D $r$) | Primary Residual Limit(s) |
|---|:---:|:---:|:---:|:---:|---|---|
| `earth_-20000_lgm_solutrean` | Res 3 | -20000–-18000 BP | *LGM verified* | *Zero runaway* | Pop `5.75M` (no singularity), CO₂ `190 ppm` med, fossil `0.00%` med, speed `8.4 km/d`, $e_0$ `25.7 yr` | `LIM-02`, `LIM-03` |
| `earth_-334_alexander_hellenistic_334bc` | Res 3 | -334–-150 BCE | **34.53%** | **+0.556** | Pop `140.5M vs 143.1M`, fossil `0.00%`, 2D $r=+0.921$ | `LIM-02`, `LIM-03` |
| `earth_+0_pax_romana_augustus_0` | Res 3 | 0–28 CE | **30.35%** | **+0.293** | Pop `18.1%` ($r=+0.99$), CO₂ `1.1%` ($r=+1.00$), $e_0$ `1.5%`, lit `3.2%`, 2D $r=+0.993$ | `LIM-02`, `LIM-03` |
| `earth_+536_late_antique_ice_age` | Res 3 | 536–564 CE | **26.28%** | **+0.423** | Pop `8.45%` ($r=+0.86$), CO₂ `0.27%` ($r=+1.00$), $e_0$ `2.7%`, 2D $r=+0.994$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+800_carolingian_800` | Res 3 | 800–886 CE | **20.98%** | **+0.719** | Pop `13.0%` ($r=+0.83$), CO₂ `0.02%`, $e_0$ `35.3 vs 34.6 yr` (`2.9%`), asab `ns`, IER `9.2%`, mega `r=+0.93`, 2D $r=+0.969$ | `LIM-02`, `LIM-03` |
| `earth_+1000_song_dynasty` | Res 3 | 1000–1279 CE | **31.67%** | **+0.502** | Pop `301M vs 328M`, urb `ns`, forest `ns`, fossil `0.14%`, 2D $r=+0.858$ | `LIM-02`, `LIM-03` |
| `earth_+1324_mali_empire` | Res 6 | 1324–1590 CE | **49.39%** | **+0.356** | Wage `ns` (`115 vs 112`), $e_0$ `5.4%`, erosion `14.9%`, speed `16.2%`, 2D $r=+0.997$ | `LIM-03` |
| `earth_+1347_black_death_1347` | Res 3 | 1347–1491 CE | **19.67%** | **+0.282** | $e_0$ `35.93 vs 36.22 yr` (`1.9%`), lit `7.03 vs 7.13%` (`ns`), CO₂ `0.52%`, fossil `0.52%`, 2D $r=+0.956$, SSIM `0.957` | `LIM-01`, `LIM-03` |
| `earth_+1492_columbian_contact` | Res 3 | 1492–1649 CE | **25.88%** | **+0.428** | Pop `515.3M vs 508.5M` (`6.2%`, `ns`, $r=+0.742$), GWP $r=+0.855$, Gini `3.7%`, IER `3.5%`, $e_0$ `3.6%`, zero-cont `r=+0.990`, 2D $r=+0.920$ | `LIM-03` |
| `earth_+1492_whatif_americas_no_contact` | Res 5 | 1492–1849 CE | *Counterfactual* | *What-If* | Americas Pop `54.21M vs 20.32M` post-collapse, $e_0$ `39.97 yr`, Asabiyyah `0.83`, CO₂ `281.09 ppm`, 2D $r=+0.786$, SSIM `0.785` | `LIM-04`, `LIM-05` |
| `earth_+1800_industrial_1800` | Res 3 | 1800–1899 CE | **47.42%** | **+0.642** | CO₂ `0.77%` ($r=+0.983$), Temp `0.69%` (`ns`), fossil `27.2% vs 32.6%` ($r=+0.942$), Gini `3.3%`, lit `19.2% vs 17.9%`, 2D $r=+0.934$ | `LIM-03` |
| `earth_+1914_world_wars_totalitarian_1914` | Res 4 | 1914–1959 CE | **24.19%** | **+0.492** | Pop `10.9%` ($r=+0.88$), CO₂ `2.2%` ($r=+1.00$), forest `1.0%` (`ns`), ship `ns`, mega `r=+0.96`, speed `21.4M`, 2D $r=+0.964$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+1950_great_acceleration` | Res 4 | 1950–2023 CE | **44.15%** | **+0.400** | Temp `0.74 vs 0.70 C` (`1.8%`, `ns`, $r=+0.989$), CO₂ `5.3%` ($r=+0.997$), fossil `85.8% vs 84.5%` (`2.4%`), $e_0$ `63.0 vs 61.7 yr`, 2D $r=+0.930$ | `LIM-03` (+ Pop cap under fix) |
| `earth_-3000_ancient_egypt` | Res 7 | -3000–-1019 BCE | *Re-audit on latest* | **+0.421** | Pop `0.53M vs 0.59M` (`21.2%`, $r=+0.76$), Gini `13.6%`, IER `14.7%`, $e_0$ `14.4%` | `LIM-02`, `LIM-03` |
