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

#### Active Category A Defects & Confirmed Structural Hypotheses (Category B)
1. **DEF-A5 (Category A — Active) — Pre-Industrial Fertility Overshoot in `DemographicKernel` (`DemographicKernel.java:430`, `demographic.rs:578`)**: Setting `desiredSurvivingChildren = 2.75 + 0.25 * min(1, imr/0.25)` yields $R_0 = 1.485$ ($r \approx +1.46\%/\text{yr}$) in unsaturated agrarian cells ($P/K < 0.4$, where `densityFeedback ≈ 0.99`), roughly $10\times$ historical pre-industrial growth (`+0.10–0.20%/yr`). Consequently, `black_death_1347` rebounds from `359M` (1351) to `1.775B` (1491, `+324%`), `columbian_contact_1492` surges to `2.156B` (1649, `+296%`), and `ancient_egypt` spikes to `18.45M` (`-2691 BCE`) before a Malthusian overshoot-and-collapse to `237k` (`-1000 BCE`, destroying 2D spatial fidelity from $r=+1.000$ to $r=+0.152$).
2. **H-14 (Category B — Active) — Post-1950 Capital Deflation Loop in `ThermodynamicCapitalKernel` (`ThermodynamicCapitalKernel.java:411-480`)**: In `great_acceleration_1950`, initial capital per capita (`5,200 kg/cap`, total `~1.31e13 kg`) depreciates at `~114+ kg/cap/yr` (`deltaStruct = 1.5%/yr`, `deltaConv = 4.5%/yr`) while harmonic `grossInvestKg` (bounded by `exergyBuildKg = workSurplusGJ / 0.015`, `activeConvCapacityW = kConv * psiConv * 0.008`, and local wood/clay `structuralCap`) yields only `~71 kg/cap/yr`. Total capital therefore contracts to `1.01e13 kg` (`2,624 kg/cap` in 2023), driving a self-reinforcing decline across `grossWorldProduct` ($r=-0.878$), `urbanizationRate` ($r=-0.990$), `realUnskilledWage` ($r=-0.985$), `lifeExpectancyAtBirth` ($r=-0.964$, `49.96` vs `61.74 yr`), and `primaryEnergy` ($r=-0.531$), while keeping 2023 population at `3.855B` (`naturalBaselineDeaths = 6.34B`, `famineCaloricDeaths = 283M`).
3. **H-11 (Category B) — 1855 Third Plague Pandemic Epidemiological Vector Parameterization (`historical_events_catalog.json` / `SpatialMetapopulationSEIREngine`)**: In `industrial_1800`, the 1855 Yunnan Third Plague Pandemic (`mag = 8.8`, `pathogenProfile = PLAGUE`) uses medieval Black Death SEIR parameters over a high-conductance 1855 steamship/rail network, contributing the bulk of `epidemicSeirDeaths = 346.9M` (1800–1899). Requires vector-vs-sanitation epidemiological refinement rather than an ad-hoc clamp.
4. **H-12 (Category B) — Industrial/Modern Steel & Smelting Throughput Scaling (`MetallurgyEnthalpyEngine`)**: `annualThroughputKgPerWorker = 100 * (0.4 + 1.8 * log1p(powerW / 100))` scales logarithmically with power density, capping modern metallurgical output (`metalSmeltingPerCapita`: `1.67` vs `3.62` in `1347`; `3.00` vs `20.48` in `1800`; `6.26` vs `157.31` in `1950`). Requires a literature-grounded blast-furnace / electric-arc scaling law.
5. **H-01 (Category B) — Asabiyyah Urbanization & Elite-Overproduction Coupling (`PolityEvolutionEngine`)**: Confirmed across all 5 runs (`-3000`: `0.75` vs `0.37`; `1347`: $r=-0.31$; `1492`: $r=-0.64$; `1800`: $r=-0.75$; `1950`: $r=-0.81$, `0.78` vs `0.51`). `asabiyyahSocialCohesion` remains pinned high (`0.69–0.80`) because `lProj` grows faster than polity radius during industrialization, driving `overextension -> 0` and pulling `targetAsab` upward instead of capturing urban atomization and elite overproduction (Ibn Khaldun / Turchin 2003).
6. **H-02 (Category B) — Pre-Industrial Domestic Coal Heating Under Timber Scarcity (`ThermodynamicCapitalKernel`)**: Confirmed on `1347` ($r = -0.85$, `0.60%` vs `2.02%`) and `1492` ($r = -0.53$, `0.37%` vs `3.12%`) because coal access is gated by `steamEngineAccess`, omitting pre-steam domestic/artisanal coal heating under wood scarcity (Wrigley 2010). Industrial/modern fossil shares align strongly (`1800`: $r = +0.932$; `1950`: `86.75%` vs `84.51%`, `2.7%` MAPE, $r = +0.959$).
7. **H-03 (Category B) — Sub-Grid Urbanization Dilution (`DemographicMetricsHelper`)**: Confirmed in `1950` (`18.72%` vs `42.36%` ref, compounded by `H-14`), whereas `1347` (`5.57%` vs `6.00%`, `6.8%` MAPE, $r=+0.883$), `1492` ($r=+0.948$), and `1800` ($r=+0.915$) align strongly in trend. Averaging urban density over `~1 770 km²` Res-4 cells depresses modern urbanization relative to non-agricultural activity share $\theta_{\text{craft}} + \theta_{\text{coord}}$.
8. **H-04 (Category B) — Residual PNV vs. $t_0$ Forest Baseline (`deforestationRate`)**: Moderate on pre-industrial runs (`1347`: `9.0%` MAPE; `1492`: `13.8%`, $r=+0.549$), widening in `1800` (`27.5%`, $r=+0.897$) and inverted in `1950` (`28.4%`, $r=-0.999$ due to `H-14` capital contraction), reflecting $t_0$ biomass snapshotting rather than pre-anthropogenic climatic PNV (Williams 2003).
9. **H-06 (Category B) — Homogeneous $t_0$ Capital Initialization in `1950` (`PreComputePhase` / `DemographicKernel`)**: Homogeneous `k_pc = 5 200 kg/cap` grants immediate `modernMedicine = 1.0` and uniform schooling compression to developing basins, suppressing the 1950–1980 developing-world demographic boom. Spatially heterogeneous 1950 capital/schooling raster initialization remains the clean physical fix.
10. **H-07 (Category B) — Maritime Freight Cost Index Slope (`TelemetryDagNodeHelper.shippingFreightCostIndex`)**: Confirmed across all 4 global runs (`1347`: `431` vs `847`, $r=-0.97$; `1492`: `444` vs `645`, $r=-0.94$; `1800`: `274` vs `155`, `101.3%`; `1950`: `120.9` vs `27.0`, `359.5%`). The formula compresses a 30× historical drop (`847 -> 27`) into a 3.7× band (`444 -> 121`).
11. **H-08 (Category B) — 19th/20th-Century Electromagnetic `informationSpeed` Lag (`TelemetryDagNodeHelper`)**: Confirmed across `1800` (`259` vs `5,103 km/day`, `81.4%` MAPE) and `1950` (`16.2M` vs `187.3M km/day`, `87.9%` MAPE); pre-industrial courier speeds also overshoot slightly (`134` vs `91` in `1347`; `128` vs `98` in `1492`).
12. **H-10 (Category B) — Institutional Tail Compression (`eliteWealthMultiple`, `sociopoliticalInstability`, `sovereignDebtBurden`)**: Confirmed across all 5 runs: finite-cell spatial aggregation systematically compresses `sociopoliticalInstability` (`~9–19` vs `42–48` across `1347–1950`, ~4–5× low) and industrial `sovereignDebtBurden` (`31.8%` vs `74.7%` in `1800`; `21.3%` vs `79.4%` in `1950`).
13. **Architectural Guardrails**: All legacy v1 kernels, unregistered SPI engines, climate/rainfall/migration dual-writers, Lavoisier leaks, and Type B `k_pc` masking sigmoids remain locked out by `.githooks/pre-push` (`mvn test -Pguardrails` + Rust `#![deny(dead_code, unused_imports, unused_variables)]`).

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
| `earth_+1347_black_death_1347` | Res 3 | 1347–1491 CE | **39.04%** | **-0.048** | Pop `450M→359M→1.775B` (`118.5%`), CO₂ `1.05%`, urb `6.8%` ($r=+0.88$), forest `9.0%`, 2D Start `+1.000` / Mid `+0.854` / End `+0.811` | `DEF-A5`, `LIM-01`, `H-01`, `H-07` |
| `earth_+1492_columbian_contact` | Res 3 | 1492–1649 CE | **37.77%** | **+0.228** | Pop `504M→2.156B` (`102.4%`), CO₂ `0.80%` ($r=+0.96$), Gini `4.2%` ($r=+0.81$), IER `1.4%`, 2D Start `+1.000` / Mid `+0.805` / End `+0.776` | `DEF-A5`, `H-01`, `H-02`, `H-07` |
| `earth_+1492_whatif_americas_no_contact` | Res 5 | 1492–1849 CE | *Counterfactual* | *What-If* | Americas Pop `54.21M vs 20.32M` post-collapse, $e_0$ `39.97 yr`, Asabiyyah `0.83`, CO₂ `281.09 ppm`, 2D $r=+0.786$, SSIM `0.785` | `LIM-04`, `LIM-05` |
| `earth_+1800_industrial_1800` | Res 3 | 1800–1899 CE | **33.67%** | **+0.525** | Pop `977M→1.754B` (`14.4%`, $r=+0.913$), CO₂ `1.35%` ($r=+0.998$), Temp `5.9%`, Energy `17.8%` ($r=+0.99$), Lit `12.6%` ($r=+0.98$), 2D Start `+1.000` / Mid `+0.869` / End `+0.790` | `H-11`, `H-12`, `H-07`, `H-08` |
| `earth_+1914_world_wars_totalitarian_1914` | Res 4 | 1914–1959 CE | **24.19%** | **+0.492** | Pop `10.9%` ($r=+0.88$), CO₂ `2.2%` ($r=+1.00$), forest `1.0%` (`ns`), ship `ns`, mega `r=+0.96`, speed `21.4M`, 2D $r=+0.964$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+1950_great_acceleration` | Res 4 | 1950–2023 CE | **54.34%** | **-0.043** | Pop `2.59B→3.855B` (`26.7%`, $r=+0.920$), CO₂ `10.4%` ($r=+0.979$), Temp `7.2%`, fossil `2.7%` ($r=+0.959$), 2D Start `+1.000` / Mid `+0.930` / End `+0.894` | `H-14`, `H-03`, `H-06`, `H-07`, `H-12` |
| `earth_-3000_ancient_egypt` | Res 7 | -3000–-1000 BCE | **83.37%** *(global ref)* | **-0.166** | Pop `1.09M→18.45M→237k` (`798%`), CO₂ `3.85%`, Milankovitch `2.66%` ($r=+0.999$), 2D `ancient_egypt 840×780` Start `+1.000` / Mid `+0.177` / End `+0.152` | `DEF-A5`, `LIM-05`, `H-01`, `H-10` |
