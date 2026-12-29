# 🔬 Accepted Residual Model Limitations & Empirical Scenario Scorecard

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity & Anti-Overfitting Discipline*  
> *Tri-Document Ecosystem (Zero Version History — Git Holds History):*  
> 1. **Exhaustive Equations Encyclopedia**: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md) — every equation executed by the engine.  
> 2. **Exceptions & Runtime Calibrations**: [`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md) — all active universal calibrations, mesh closures, and regularizations outside the original papers.  
> 3. **Accepted Residual Margins & Open Drifts (This Document)**: strictly the remaining unfixed margins of error ($\delta / \varepsilon$), epistemological boundaries, and open structural hypotheses awaiting future work.

---

## 🎯 1. Scope & Continuous Uncertainty Envelope ($\tau(t)$)

A model remains a model. Whenever a systemic drift is resolved via a universal physical law or calibration, it is **removed from this document** and documented in Doc 1 and Doc 2. This register retains **only**:
1. **Accepted Epistemological & Scale Frontiers (`LIM-01` .. `LIM-05`)**: phenomena outside grid/cohort resolution, contingent historical shocks, and unit incommensurability.
2. **Open Structural Hypotheses (`H-02`, `H-03`, `H-10`, `H-13`, `H-15`, `H-16`, `H-17`)**: confirmed Category B modeling or mechanistic wiring gaps kept under active review (`v1.1` roadmap).

Empirical discrepancies are evaluated against the $C^1$-smooth historical uncertainty horizon (`AGENTS.md` §8.3):
$$\tau(t) = \tau_{\text{mod}} + \frac{\tau_{\text{paleo}} - \tau_{\text{mod}}}{1 + \exp\!\left(\dfrac{t - 1200}{300}\right)}, \qquad \tau_{\text{paleo}} = 50.0\%, \quad \tau_{\text{mod}} = 5.0\%$$

> [!IMPORTANT]
> **Exclusion of Low-Resolution Misconfiguration Artifacts**: Discrepancies caused by running a regional scenario below its native spatial resolution (e.g., Nile Valley or Mesoamerica at Res 3 instead of Res 7) are configuration errors and are excluded from this register.

---

## 🌐 2. Accepted Epistemological & Scale Limitations (`LIM-01` .. `LIM-05`)

### LIM-01: Exogenous Historical Contingencies Outside Universal Laws
* **Scope**: `black_death_1347` (unscripted 1361/1369 plague echo waves), `late_antique_536` (muted Justinian Plague trough), `world_wars_totalitarian_1914` (unscripted WWI/WWII total-war ideological ruptures and war-bond mobilization).
* **Root Cause**: Universal physical and biophysical laws cannot predict the exact date, epicenter, or fiscal bookkeeping of contingent historical shocks. `historical_events_catalog.json` injects primary natural catastrophe impulses only.
* **Status**: 🟡 **Accepted event-catalog boundary**.

### LIM-02: Sub-Grid Topographic Slope Sensitivity in Topsoil Erosion (`soilErosionRate`)
* **Scope**: Residual level offset between upland-tilled ancient basins and mechanized lowland plains on coarse H3 Res 3/Res 4 grids while trajectory correlation remains high ($r = +0.73\text{--}+1.00$).
* **Root Cause**: Averaging sub-grid Terrain Ruggedness Index (TRI) over $\sim 1\,770\text{--}12\,400\,\text{km}^2$ hexagons.
* **Status**: ⚪ **Accepted coarse-mesh spatial aggregation residual**.

### LIM-03: Structural Epistemological Boundaries (Maddison USD $U^M$, Urban MAUP & SDT Hysteresis)
* **Root Cause**:
  1. Conserved SI physical units (`kg`, `GJ`, `persons`) are epistemologically incommensurable with retrospective 1990 Geary-Khamis international dollars (ad-hoc scalar USD multipliers are strictly prohibited per `AGENTS.md` §5.1 & §8.3).
  2. Discrete administrative city borders exhibit the Modifiable Areal Unit Problem (MAUP) on geodesic hexagons.
  3. Secular-cycle elite overproduction and cohesion exhibit intrinsic generational hysteresis ($\tau \sim 40\text{--}60\,\text{yr}$).
* **Status**: ⚪ **Intrinsic epistemological boundary**.

### LIM-04: Discretized Geography vs. Sub-Grid Corridors
* **Physical Distinction**: Core equations are mathematically scale-invariant (`Contract 3`, $<0.2\%$ divergence Res 3 $\leftrightarrow$ Res 5 on homogeneous terrain), whereas input geography is not when a valley, strait, or desert oasis (Damascus/Ghouta, Valley of Mexico) is narrower than a Res 3/Res 4 cell. Mitigated across all 17 regional scenarios via high-resolution windowed rasters (`data/maps/ether/earth/regions/`).
* **Cross-Resolution Protocol**: 2D comparisons (`CellularMapComparisonMetrics`) aggregate finer meshes onto $\min(\text{res}_A, \text{res}_B)$; rigorous $H_0$/$H_1$ twins must be executed at identical H3 resolution.

### LIM-05: Windowed (Regional) vs. Global Domain Comparison & 1D Benchmark Protocol
* **Boundary Topology**: Ocean-isolated windows (*Americas, Madagascar, Tasmania, Sakoku Japan, Iceland*) match global spheres to `coreMAPE ~ 1–2%` ($r > 0.99$, except globally mixed `globalCo2Ppm`). Open continental windows (*Nile, Mediterranean, Europe, China*) require excluding the 8% tagged rim (`isBoundaryCell = true`).
* **1D Audit Protocol**: On windowed regional runs, `GroundTruthAuditReportBuilder` computes headline MAPE strictly over directly comparable regional/planetary observables (`worldPopulation` from 2D HYDE rasters, `co2Concentration`, `temperatureAnomaly`, `milankovitchInsolation`), while retaining all global-average intensive proxy variables in Section 3 for full diagnostic transparency. Multi-order-of-magnitude observables (`informationSpeed`, `eliteWealthMultiple`) are evaluated in symmetric $\log_{10}$ space (`GroundTruthAuditGenerator.isLogScaleMultiOrderMetric`).

---

## 🧭 3. Open Structural Hypotheses (Lot 3 Backlog — Category B / Audit Methodology)

All Lot 1 (`H-14`, `H-06`) and Lot 2 (`H-08`, `H-12`, `H-01`) physical laws are implemented and tracked in Doc 1 & Doc 2. The five remaining open hypotheses are retained here until post-`e531072c` validation runs quantify their residual impact:

1. **`H-13` — Lotka-Leslie Fertility ($R_0$) vs. Carrying Capacity ($K$) Coupling (`DemographicKernel`, `DemographicForagingHelper`)**: `desiredSurvivingChildren` multiplied by `densityFeedback = 1 / (1 + (P/0.94)^4)` equilibrates $R_0 < 1.0$ near 40–50% of $K$, whereas raising `desiredSurvivingChildren` unilaterally causes pre-industrial over-growth. *Action*: re-evaluate after post-`e531072c` runs (`H-14` + `H-06` remove the main 1950 demographic drag) before any joint $K$/$R_0$ study.
2. **`H-15` — Pre-Modern Scribal Literacy Thresholds (`ThermodynamicCapitalKernel`)**: *(Pre-coinage `mintingGate` resolved via joint `(metalSmelt, frontierInformationBitsLog, commercialPerCapGJ)` physical gate in `TelemetryDagNodeHelper`, and pre-industrial `fClean`/`fSewer` coupled to sanitation know-how `log10PiInfo` in `DemographicKernel` + `demographic.rs`.)* Pre-modern `literacyRate` still runs above historical baselines (`6–12%` vs `1–5%`). *Action*: refine scribal schooling scaling if confirmed in post-fix runs.
3. **`H-02` — Pre-Steam Domestic Coal Heating Under Timber Scarcity (`ThermodynamicCapitalKernel`)**: On `1347` and `1492`, fossil share is slightly low (`0.4–0.6%` vs `2–3%`) because coal access is gated on `steamEngineAccess`, omitting artisanal/domestic coal heating in deforested medieval basins (Wrigley 2010).
4. **`H-03` — Sub-Grid Urbanization Dilution (`DemographicMetricsHelper`)**: Averaging urban density over `~1 770 km²` Res-4 cells depresses modern urbanization relative to non-agricultural activity share $\theta_{\text{craft}} + \theta_{\text{coord}}$. *Action*: re-evaluate post-`H-14`.
5. **`H-10` — Institutional Tail Compression (`eliteWealthMultiple`, `sociopoliticalInstability`, `sovereignDebtBurden`)**: Finite-cell spatial aggregation systematically compresses extreme institutional tail indices (`sociopoliticalInstability` ~4–5× low on global runs). Largely an accepted spatial-aggregation boundary (Doc 3) rather than a physics defect.
6. **`H-16` — Late-20th-Century Per-Capita Metal & Energy Depletion (`ThermodynamicCapitalKernel`, `ResourceRecyclingEngine`, `NetworkFlowKernel`)**: On `great_acceleration_1950` (`v1.0.0-beta.15`), even at near-constant population (`2.90B → 2.69B`), `metalSmeltingPerCapita` falls 5× (`109.8 → 22.8` from 1968 to 2023), `primaryEnergy` declines (`150.6 → 137.4`), `shippingFreightCostIndex` rebounds (`10.0 → 20.5`), and $e_0$ softens (`63.3 → 57.5 yr`). Local ore exhaustion in industrial cores outpaces inter-hexagonal diffusion and scrap recycling, while post-1970 oil/gas/nuclear/electrification substitution does not expand fast enough. *Action*: tracked as **`v1.1-T4`** in [`SCIENTIFIC_ROADMAP.md`](SCIENTIFIC_ROADMAP.md).
7. **`H-17` — Post-Shock Codified Knowledge Erosion (`NetworkFlowKernel`, `CultureKernel`)**: On `black_death_1347` (`v1.0.0-beta.15`), following the `-26%` plague mortality shock, lower cell capital density erodes `nonRivalKnowledge` / frontier $\log_{10}\Pi_{\text{info}}$ too fast, pulling `informationSpeed` down from `121.2 → 44.4 km/d` ($r = -0.99$), `currencyDebasement` down (`72.4 → 11.1`), and `shippingFreightCostIndex` up (`348 → 583`). Historical written/guild archival memory exhibits strong asymmetric retention across temporary demographic shocks (Henrich 2004). *Action*: tracked as **`v1.1-T4`** in [`SCIENTIFIC_ROADMAP.md`](SCIENTIFIC_ROADMAP.md).

---

## 📈 4. Empirical Scenario Verification Scorecard

> [!NOTE]
> Anchor runs (`earth_-50000_sahul`, `earth_+1347_black_death_1347`, `earth_+1800_industrial_1800`, `earth_+1950_great_acceleration`) were refreshed on `54beffe9` (`v1.0.0-beta.15`) and `earth_-3000_ancient_egypt` on `79bc5db9` with the `LIM-05` regional headline MAPE filter and symmetric $\log_{10}$ scoring; remaining historical baselines come from the `60c05ab8` / `4d729c7a` campaign.

| Scenario Preset | Res. | Audited Window | Global MAPE | Mean $r$ | Key Tier 1 & 2D Checks (Pop / CO₂ / Forest / 2D End $r$) | Open Residual Tag(s) |
|---|:---:|:---:|:---:|:---:|---|---|
| `earth_-50000_sahul` | R5 | -50000–-9999 BP | **26.30%** *(reg. `LIM-05`)* | **+0.383** | Zero baselines `0.00%` 🟢, CO₂ `215→198→252 ppm` (`6.65%`, $r=+0.83$), Speed `7.2 km/d`, $e_0$ `30.5 yr`, 2D `+0.134` (Dice `80.8%`) | `LIM-05`, `H-13` |
| `earth_-20000_lgm_solutrean` | R3 | -20000–-18000 BP | *LGM verified* | *Zero runaway* | Pop `5.75M`, CO₂ `190 ppm`, fossil `0.00%`, $e_0$ `25.7 yr` | `LIM-02`, `LIM-03` |
| `earth_-8000_fertile_crescent` | R7 | -8000–-5000 BCE | **77.90%** | **+0.246** | `soilErosion` `15.9%`, `megafauna` `11.1%`, forest `24.1%`, Pop `34.8%` ($r=+0.98$), 2D `+0.217` (Dice `67.5%`) | `H-15`, `LIM-05` |
| `earth_-3000_ancient_egypt` | R7 | -3000–-1000 BCE | **82.01%** *(reg. `LIM-05`)* | **+0.247** | Fossil `0.00%`, Speed `9.5→58.6 km/d`, Coinage `0→5.1%`, $e_0$ `24–28 yr`, CO₂ `3.85%`, 2D **`+0.766`** | `LIM-05`, `H-13`, `H-15` |
| `earth_-1500_mesoamerica` | R7 | -1500–+900 CE | **49.90%** *(global ref)* | **+0.168** | Pop `5.19M vs 6.74M` ($r=+0.90$), CO₂ `1.85%`, Temp `6.34%`, 2D `+0.287` | `H-15`, `LIM-04`, `LIM-05` |
| `earth_-1279_ramesses_ii` | R7 | -1279–-1201 BCE | **49.57%** *(global ref)* | **+0.154** | Pop `10.49%`, CO₂ `3.64%`, $e_0$ `ns` (`31.7 yr`), 2D **`+0.792`** (SSIM `0.630`) | `H-15`, `LIM-05` |
| `earth_-1200_bronze_age_collapse` | R6 | -1200–-901 BCE | **46.62%** *(global ref)* | **+0.166** | Pop `42.7%`, CO₂ `3.50%`, Wage `4.7%`, 2D `+0.481` | `H-15`, `LIM-01`, `LIM-05` |
| `earth_-334_alexander_hellenistic_334bc` | R3 | -334–-150 BCE | **34.53%** | **+0.556** | Pop `140.5M vs 143.1M`, fossil `0.00%`, 2D **`+0.921`** | `LIM-02`, `LIM-03` |
| `earth_-300_maurya_empire` | R6 | -300–+99 CE | **62.72%** *(global ref)* | **+0.292** | Speed `12.7%`, CO₂ `1.57%`, Wage `2.5%`, 2D **`+0.962`** (SSIM `0.925`) | `H-13`, `H-15`, `LIM-05` |
| `earth_+0_pax_romana_augustus_0` | R5 | -50–150 CE | **43.66%** *(global ref)* | **+0.226** | Forest `12.2%`, CO₂ `1.41%`, Gini `3.3%`, Pop `28.5%`, 2D **`+0.867`** (Dice `91.0%`) | `H-13`, `H-15`, `LIM-05` |
| `earth_+536_late_antique_ice_age` | R3 | 536–564 CE | **26.28%** | **+0.423** | Pop `8.45%` ($r=+0.86$), CO₂ `0.27%`, $e_0$ `2.7%`, 2D **`+0.994`** | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+632_islamic_expansion_632` | R3 | 632–899 CE | **44.25%** | **+0.102** | **GWP `12.9%`** ($r=+0.93$), forest `15.6%`, CO₂ `0.35%`, IER/PSI `2.0%`, 2D **`+0.905`** | `H-13`, `H-10`, `H-15` |
| `earth_+800_carolingian_800` | R3 | 800–886 CE | **20.98%** | **+0.719** | Pop `13.0%`, CO₂ `0.02%`, $e_0$ `2.9%`, IER `9.2%`, 2D **`+0.969`** | `LIM-02`, `LIM-03` |
| `earth_+1000_song_dynasty` | R3 | 1000–1278 CE | **34.43%** | **-0.023** | Pop `20.2%` ($r=+0.86$), CO₂ `0.83%`, forest `1.31%`, Energy `14.4%`, 2D `+0.747` | `H-10`, `H-15` |
| `earth_+1324_mali_empire` | R6 | 1324–1590 CE | **42.02%** *(global ref)* | **+0.254** | Pop `27.3%` ($r=+0.94$), Urb `11.0%`, CO₂ `1.24%`, 2D **`+0.926`** (SSIM `0.914`) | `H-15`, `LIM-05` |
| `earth_+1347_black_death_1347` | R3 | 1347–1491 CE | **31.34%** | **+0.091** | CO₂ `1.05%` 🟢, Fossil `9.4%` 🟢, **Urb `4.6%`** 🟢, $e_0$ `30.4–31.8 yr`, Trade `0.01→6.47→0.88`, 2D **`+0.919`** | `LIM-01`, `H-10`, `H-17` |
| `earth_+1492_columbian_contact` | R3 | 1492–1649 CE | **32.74%** | **+0.145** | **Pop `9.99%`** 🟢, forest **`6.47%`** 🟢, Gini `9.1%`, IER `1.1%` (`ns`), 2D **`+0.898`** | `H-02`, `H-10` |
| `earth_+1492_whatif_americas_no_contact` | R5 | 1492–1849 CE | *Counterfactual* | *What-If* | Americas Pop `54.21M vs 20.32M`, $e_0$ `39.97 yr`, 2D `+0.786` | `LIM-04`, `LIM-05` |
| `earth_+1639_tokugawa_japan` | R6 | 1639–1852 CE | **37.06%** *(global ref)* | **+0.291** | **Pop `6.22%`** 🟢 ($r=+0.99$), forest `19.4%` ($r=+0.99$), CO₂ `0.66%`, 2D **`+0.899`** | `H-10`, `LIM-05` |
| `earth_+1800_industrial_1800` | R3 | 1800–1899 CE | **39.18%** | **+0.470** | **Trade `8.1%`** ($r=+0.95$, `ns`) 🟢, **CO₂ `0.24%`** ($r=+0.99$) 🟢, Energy `14.5%` ($r=+0.91$), Urb `10.9%` ($r=+0.92$), Speed `194→24.0k km/d`, 2D **`+0.853`** | `H-13` |
| `earth_+1914_world_wars_totalitarian_1914` | R4 | 1914–1959 CE | **24.19%** | **+0.492** | Pop `10.9%` ($r=+0.88$), CO₂ `2.2%`, forest `1.0%` (`ns`), 2D **`+0.964`** | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+1950_great_acceleration` | R4 | 1950–2023 CE | **42.00%** | **-0.013** | **CO₂ `3.90%`** ($r=+0.98$, `311→366 ppm`) 🟢, **Fossil `4.6%`** (`82.1%`), Lit `19.8%` ($r=+0.94$), Speed `2.9k→28.3M km/d`, 2D **`+0.927`** (Dice `92.5%`) | `H-13`, `H-03`, `H-16` |
