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
* **Observed Across**: `late_antique_536` (`29.8%` vs `16.4%` ref, $r = +0.925$); `world_wars_totalitarian_1914` (`23.2%` vs `44.5%` ref, $r = +1.000$); `great_acceleration_1950` (`31.9%` vs `58.6%` ref, $r = +0.726$). Meanwhile, medieval and early-industrial global runs (`black_death_1347`: `11.3%` MAPE; `columbian_contact_1492`: `10.6%`; `industrial_1800`: `11.7%`) are within moderate tolerance.
* **Root Cause**: Even with continuous tillage $C_{\text{crop}}(k_{\text{pc}})$ and alluvial replenishment (`DeforestationErosionEngine`), averaging sub-grid Terrain Ruggedness Index (TRI) over coarse H3 Res 3/Res 4 hexagons introduces a residual level offset between upland-tilled ancient basins and mechanized lowland plains while preserving trajectory correlation.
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
* **Physical Distinction**: Although all Ether core equations are mathematically scale-invariant (`Contract 3`, `WorldBuffer.cellAreaKm2`, verified to $<0.2\%$ divergence across H3 Res 3 $\leftrightarrow$ Res 5 on homogeneous terrain), the **discretized input geography is not scale-invariant** whenever a critical ecological or hydrological corridor is narrower than the H3 hexagon diameter or the input raster pixel. Canonical global rasters (`data/maps/ether/earth/`) are encoded at `2048 × 1024 px` ($\sim 19.5\,\text{km/px}$ at the equator). For all 17 Res 5/6/7 regional scenarios, this limitation is now mitigated by dedicated high-resolution windowed regional raster suites (`data/maps/ether/earth/regions/`, ETOPO 2022 60″, WorldClim, multi-epoch HYDE 3.4 density — e.g., `ancient_egypt` `840 × 780 px` at Res 7 achieving 2D $r = +0.684$ after 2,000 simulated years across 18,599 Nile/Delta cells). Residual sub-grid dilution remains only on coarse global H3 Res 3/Res 4 runs ($\sim 60\text{--}120\,\text{km}$ diameter), where narrow valleys, straits, and urban cores are averaged with surrounding hinterland cells.
* **Cross-Resolution Comparison Protocol**: When comparing two scenarios executed at different H3 resolutions (e.g. Res 3 global vs. Res 5 regional), 1D scalar aggregates remain directly comparable over their date intersection, and 2D cellular comparisons (`CellularMapComparisonMetrics.compareCellsToCells`) transparently aggregate the finer mesh onto the common parent resolution $\min(\text{res}_A, \text{res}_B)$ via `H3.cellToParent`. Nevertheless, rigorous $H_0$/$H_1$ falsification twins must ideally be executed at **identical H3 resolution** to eliminate sub-grid topographic/alluvial dilution bias.

---

### LIM-05: Windowed (Regional) vs. Global Domain Comparison & 1D Benchmark Mismatch
* **Ocean-Isolated vs. Open Continental Windows**: Executing the same scenario inside a regional bounding box (`clippingEnabled = true`) versus on the full planetary sphere at identical H3 resolution behaves very differently depending on boundary topology (validated by `WindowedVsGlobalSpatialFalsificationHarness`):
  1. **Ocean-Isolated Domains** (*Pre-Columbian Americas, Madagascar, Tasmania, Sakoku Japan, Iceland*): The bounding box perimeter falls entirely in open ocean, producing **zero terrestrial cross-boundary flux** (no migration, trade, or knowledge leakage). Interior trajectories match the global sphere to within `coreMAPE ~ 1–2%` ($r > 0.99$), with the sole residual physical difference arising from **globally well-mixed atmospheric reservoirs** (`globalCo2Ppm`), where a regional window only integrates local carbon fluxes rather than global Eurasian emissions.
  2. **Open Continental Domains** (*Nile Valley, Mediterranean, Europe, China*): Real terrestrial flows (migration, trade, warfare, upstream river discharge, epidemic waves) cross the perimeter. Closed borders introduce boundary reflection artifacts; comparisons must therefore exclude the 8% tagged rim (`isBoundaryCell = true`) and evaluate interior `coreMAPE` and `boundaryReflectionIndex`.
* **Regional-vs-Global 1D Benchmark Mismatch**: Intensive 1D diagnostics on localized ecological/civilizational windows (e.g. `ancient_egypt` `-3000..-1000 BCE`) are currently audited against **global planetary** historical averages (`HISTORICAL_GROUND_TRUTH`), creating large apparent MAPEs that reflect true geographic specialization rather than simulation error: e.g., Nile desert forest cover (`6.6%` vs `92.7%` global), Nile alluvial silt replenishment (`soilErosionRate = 0.35` vs `8.24` global), high early Nile urbanization (`5.89%` vs `0.92%` global), and scribal literacy (`10.65%` vs `0.61%` global).
* **Rigorous $H_0$/$H_1$ Protocol**: Comparing a global scenario ($H_0$, e.g. `earth_+1492_columbian_contact`) against a regional counterfactual ($H_1$, e.g. `earth_+1492_whatif_americas_no_contact`) requires **zonal extraction** of $H_0$ over the exact same geographic bounding box (`[-45°, +30°] × [-110°, -35°]`), identical H3 resolution, and identical time window (`[1492 .. 1650]`).

---

### LIM-06: Open Structural Hypotheses & Active Category A Defects
Following full cross-variable and `debug.json` verification across all five scenarios (`-3000` Res 7, `1347`, `1492`, `1800`, `1950`), previously open hypotheses `H-05` (circular knowledge runaway — confirmed resolved: `maxInformationBitsLog` = `4.05` in `-3000`, `4.51` in `1347`, `4.44` in `1492`, `7.42` in `1800`, `9.67` in `1950`) and `H-09` (`meanSoilFertility ~ 0.14–0.16` — debunked as an ocean-cell average in `DebugDiagnosticsWriter`, not a soil collapse) have been retired. The remaining confirmed structural hypotheses and newly isolated Category A defects are tracked below:

#### Confirmed Structural Hypotheses (Category B — Modeling & Parameterization, Retired: `H-05`, `H-09`)
1. **H-11 — 1855 Third Plague Pandemic Epidemiological Vector Parameterization (`historical_events_catalog.json` / `SpatialMetapopulationSEIREngine`)**: In `industrial_1800`, the 1855 Yunnan Third Plague Pandemic (`mag = 8.8`, `pathogenProfile = PLAGUE`) uses medieval Black Death SEIR parameters over a high-conductance 1855 steamship/rail network, killing ~250M people (1855–1859) vs ~12M historically. Requires vector-vs-sanitation epidemiological refinement rather than an ad-hoc clamp.
2. **H-12 — Industrial/Modern Steel & Smelting Throughput Scaling (`MetallurgyEnthalpyEngine`)**: `annualThroughputKgPerWorker = 100 * (0.4 + 1.8 * log1p(powerW / 100))` scales logarithmically with power density, capping modern metallurgical output at `~588 kg/worker/yr` (`~14.5 kg/cap/yr` max). Consequently, `metalSmeltingPerCapita` tracks pre-industrial `1347` (`2.14` vs `3.62`) but underproduces in `1800` (`4.00` vs `20.48`) and `1950` (`7.10` vs `157.31`). Requires a literature-grounded blast-furnace / electric-arc scaling law.
3. **H-13 — Sub-Replacement Lotka-Leslie Fertility Feedback Across Epochs (`DemographicKernel`)**: `MortalityCauseLedger` telemetry in `debug.json` disproved the prior political-mortality hypothesis (`civilStrifeStateCoercionDeaths` < 100k across all 5 runs). Instead, `desiredSurvivingChildren = (2.02 + 0.10 * min(1, imr/0.25)) * quantityQualityAtten` multiplied by `densityFeedback = 1 / (1 + (P/0.94)^4)` drops net reproduction $R_0 < 1.0$ whenever a cell reaches ~40–50% of carrying capacity or `humanCapital >= 2 yr`, driving slow chronic demographic contraction across `-3000` (`2.56M -> 0.64M`), `1347` (`375M -> 316M`), `1492`, `1800`, and `1950` (`2.83B -> 2.20B`).
4. **H-01 — Asabiyyah Urbanization & Elite-Overproduction Coupling (`PolityEvolutionEngine`)**: Confirmed across all 5 runs (`-3000`: `0.74` vs `0.37`; `1347`: $r=-0.21$; `1492`: $r=-0.63$; `1800`: $r=-0.74$; `1950`: $r=-0.80$, `0.78` vs `0.51`). `asabiyyahSocialCohesion` remains pinned high (`0.69–0.79`) because `lProj` grows faster than polity radius during industrialization, driving `overextension -> 0` and pulling `targetAsab` upward instead of capturing urban atomization and elite overproduction (Ibn Khaldun / Turchin 2003).
2. **H-02 — Pre-Industrial Domestic Coal Heating Under Timber Scarcity (`ThermodynamicCapitalKernel`)**: Confirmed on `1347` ($r = -0.89$, `0.52%` vs `2.02%`) and `1492` ($r = -0.84$, `0.25%` vs `3.12%`) because coal access is gated by `steamEngineAccess`, omitting pre-steam domestic/artisanal coal heating under wood scarcity (Wrigley 2010). Industrial/modern fossil shares align strongly (`1800`: $r = +0.934$; `1950`: `88.6%` vs `84.5%`, `4.9%` MAPE).
3. **H-03 — Sub-Grid Urbanization Dilution (`DemographicMetricsHelper`)**: Confirmed in `1950` (`21.03%` vs `42.36%` ref), whereas `1347` (`5.98%` vs `6.00%`, `ns`), `1492` ($r=+0.927$), and `1800` ($r=+0.955$, `9.47%` vs `12.55%`) align well. Averaging urban density over `~1 770 km²` Res-4 cells depresses modern urbanization relative to non-agricultural activity share $\theta_{\text{craft}} + \theta_{\text{coord}}$.
4. **H-04 — Residual PNV vs. $t_0$ Forest Baseline (`deforestationRate`)**: Mitigated to moderate/calibrated levels (`1347`: `6.6%` MAPE; `1492`: `11.5%`, $r=+0.69$; `1800`: `14.1%`, $r=+0.96$; `1950`: `18.2%`, `47.2%` vs `40.2%`), leaving only a `+5–9%` residual offset from snapshotting $t_0$ biomass rather than pre-anthropogenic climatic PNV (Williams 2003).
5. **H-06 — Homogeneous $t_0$ Capital Initialization in `1950` (`PreComputePhase` / `DemographicKernel`)**: Confirmed — even prior to `DEF-A1` and `DEF-A2`, `1950` grows only `2.525B -> 2.827B` between 1950 and 1968 (vs `3.55B` historical) because homogeneous `k_pc = 5 200 kg/cap` grants immediate `modernMedicine = 1.0` and rapid schooling compression to developing basins. Spatially heterogeneous 1950 capital/schooling raster initialization remains the clean physical fix.
6. **H-07 — Maritime Freight Cost Index Slope (`TelemetryDagNodeHelper.shippingFreightCostIndex`)**: Confirmed across all 4 global runs (`1347`: `432` vs `847`, $r=-0.99$; `1492`: `452` vs `645`, $r=-0.99$; `1800`: `259` vs `155`, `86.5%`; `1950`: `120.8` vs `27.0`, `359.1%`). The formula compresses a 30× historical drop (`847 -> 27`) into a 3.7× band (`452 -> 121`).
7. **H-08 — 19th/20th-Century Electromagnetic `informationSpeed` Lag (`TelemetryDagNodeHelper`)**: Confirmed across `1800` (`293` vs `5,103 km/day`, $r = +0.975$) and `1950` (`18.3M` vs `187.3M km/day`); pre-industrial courier speeds also overshoot slightly (`133` vs `91` in `1347`; `125` vs `98` in `1492`, $r = -0.97$).
8. **H-10 — Institutional Tail Compression (`eliteWealthMultiple`, `sociopoliticalInstability`, `sovereignDebtBurden`)**: Confirmed across all 5 runs: finite-cell spatial aggregation systematically compresses `eliteWealthMultiple` (`116k` vs `288k` in `1347`; `89k` vs `394k` in `1492`; `343k` vs `1.15M` in `1800`; `1.10M` vs `1.67M` in `1950`), `sociopoliticalInstability` (`~9–20` vs `42–48` across `1347–1950`, ~4–5× low), and industrial `sovereignDebtBurden` (`30.7%` vs `74.7%` in `1800`; `21.4%` vs `79.4%` in `1950`).
9. **Architectural Guardrails**: All legacy v1 kernels, unregistered SPI engines, climate/rainfall/migration dual-writers, Lavoisier leaks, and Type B `k_pc` masking sigmoids remain locked out by `.githooks/pre-push` (`mvn test -Pguardrails` + Rust `#![deny(dead_code, unused_imports, unused_variables)]`).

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
| `earth_+1347_black_death_1347` | Res 3 | 1347–1491 CE | **24.61%** | **-0.205** | Pop `334.0M vs 397.5M` (`15.9%`), GWP `84.0 vs 81.4` (`ns`), urb `5.98 vs 6.00%` (`ns`), CO₂ `1.05%`, forest `6.6%`, 2D $r=+0.805$, Dice `74.6%` | `DEF-A1`, `LIM-01`, `H-01`, `H-07` |
| `earth_+1492_columbian_contact` | Res 3 | 1492–1649 CE | **28.32%** | **-0.064** | Pop `339.7M vs 508.5M` (`32.1%`, pre-`15bcea6e` $t_0$), CO₂ `0.80%` ($r=+0.96$), Gini `5.9%` ($r=+0.86$), IER `1.2%` (`ns`), 2D $r=+0.747$, Dice `72.3%` | `DEF-A1`, `H-01`, `H-02`, `H-07` |
| `earth_+1492_whatif_americas_no_contact` | Res 5 | 1492–1849 CE | *Counterfactual* | *What-If* | Americas Pop `54.21M vs 20.32M` post-collapse, $e_0$ `39.97 yr`, Asabiyyah `0.83`, CO₂ `281.09 ppm`, 2D $r=+0.786$, SSIM `0.785` | `LIM-04`, `LIM-05` |
| `earth_+1800_industrial_1800` | Res 3 | 1800–1899 CE | **33.61%** | **+0.529** | CO₂ `1.32%` ($r=+0.999$), Temp `6.1%`, GWP $r=+0.979$, Energy $r=+0.979$, urb $r=+0.955$, Gini `2.7%` ($r=+0.99$), 2D $r=+0.771$, Dice `83.7%` | `DEF-A1`, `DEF-A3`, `DEF-A4`, `H-07`, `H-08` |
| `earth_+1914_world_wars_totalitarian_1914` | Res 4 | 1914–1959 CE | **24.19%** | **+0.492** | Pop `10.9%` ($r=+0.88$), CO₂ `2.2%` ($r=+1.00$), forest `1.0%` (`ns`), ship `ns`, mega `r=+0.96`, speed `21.4M`, 2D $r=+0.964$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+1950_great_acceleration` | Res 4 | 1950–2023 CE | **55.60%** | **-0.211** | CO₂ `10.5%` ($r=+0.977$), fossil `4.9%`, Gini `7.7%` (`ns`), Pop `2.50B vs 5.08B`, 2D $r=+0.868$, Dice `88.2%` | `DEF-A1`, `DEF-A2`, `DEF-A4`, `H-03`, `H-06`, `H-07` |
| `earth_-3000_ancient_egypt` | Res 7 | -3000–-1000 BCE | **56.95%** *(global ref)* | **-0.041** | Pop `1.00M vs 0.60M` ($r=+0.941$, pre-`15bcea6e` $t_0$), CO₂ `3.85%`, Milankovitch `2.66%` ($r=+0.999$), 2D `ancient_egypt 840×780` $r=+0.684$ after 2,000 yr | `LIM-05` (regional vs global ref), `H-01`, `H-10` |
