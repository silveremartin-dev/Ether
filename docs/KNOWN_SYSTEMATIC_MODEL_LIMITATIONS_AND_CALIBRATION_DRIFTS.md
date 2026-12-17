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

## 🌐 2. Accepted Residual Limitations & Open Structural Gaps (`LIM-01` .. `LIM-04`)

### LIM-01: Exogenous Historical Contingencies Outside Universal Laws (`black_death_1347`, `late_antique_536`, `world_wars_1914`)
* **Observed Across**:
  * `black_death_1347` (1347–1365 CE, Res 3 & Res 4): `EventCellularShockHelper` injects the primary 1347 *Yersinia pestis* mortality wave, keeping the 18-year global mean within `6.1%` MAPE (`439.9M` vs `433.8M`), but without scripting every subsequent regional echo wave (1361, 1369) global population rebounds sooner than in the historical record.
  * `late_antique_536` (536–564 CE, Res 3): `worldPopulation` aligns within `8.45%` MAPE ($r = +0.858$, `209.1M` vs `193.5M`) with a muted Justinian Plague trough.
  * `world_wars_totalitarian_1914` (1914–1923 CE, Res 3): universal physical/institutional dynamics track `sociopoliticalInstability` (`58.6` vs `46.3` ref) and `politicalStressIndex` (`51.6` vs `48.3` ref) without scripted state-level WWI/WWII war-bond budgets, leaving a residual `sovereignDebtBurden` offset (`58.3%` vs `83.7%` ref, $r = +0.997$).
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

### LIM-04: Missing Engel's Law / Stone-Geary Subsistence Food-Price Feedback in Law 2 (`ActivityAllocationKernel`)
* **Observed Across**:
  * `earth_+1950_great_acceleration` (1950–2024 CE, Res 3 & Res 4): `thetaAgri` collapses from `0.43` (1950) $\to$ `0.16` (1954) $\to$ `0.00` (1999–2019), collapsing standing crop biomass `biomassAgriculture` by `-99%` (`369,458 Mt` $\to$ `4,038 Mt`) and `SOC` by `-74%` (`52.9` $\to$ `13.9`), capping `worldPopulation` at `3.09B` despite `e0 = 82.4 yr` and `TFR = 3.67`.
  * `earth_-3000_ancient_egypt` (Res 7): `thetaAgri` drops prematurely from `0.79` $\to$ `0.34` within 25 years.
* **Root Cause**: In `ActivityAllocationKernel`, `rCraft` scales linearly with `0.55 * usefulWorkPerWorker`, whereas `rAgri` lacks an inelastic scarcity-price multiplier (Engel 1857; Stone 1954; Matsuyama 1992; Gollin, Parente & Rogerson 2002) and `bairochSurplusGate` remains near `1.0` via `tradeSupport` even when caloric reserves fall toward basal subsistence.
* **Status**: 🔴 **Open missing canonical law** (candidate Level 1 basal-metabolism priority / Level 2 Stone-Geary equation; pending user approval before modifying Law 2).

---

## 📈 3. Empirical Scenario Verification Scorecard

| Scenario Preset | Resolution | Audited Window | Global MAPE | Mean Pearson $r$ | Tier 1 Key Checks (Pop / CO₂ / $e_0$ / 2D $r$) | Primary Residual Limit(s) |
|---|:---:|:---:|:---:|:---:|---|---|
| `earth_-20000_lgm_solutrean` | Res 3 | -20000–-18000 BP | *LGM verified* | *Zero runaway* | Pop `5.75M` (no singularity), CO₂ `190 ppm` med, fossil `0.00%` med, speed `8.4 km/d`, $e_0$ `25.7 yr` | `LIM-02`, `LIM-03` |
| `earth_-334_alexander_hellenistic_334bc` | Res 3 | -334–-150 BCE | **34.53%** | **+0.556** | Pop `140.5M vs 143.1M`, fossil `0.00%`, 2D $r=+0.921$ | `LIM-02`, `LIM-03` |
| `earth_+0_pax_romana_augustus_0` | Res 3 | 0–28 CE | **30.35%** | **+0.293** | Pop `18.1%` ($r=+0.99$), CO₂ `1.1%` ($r=+1.00$), $e_0$ `1.5%`, lit `3.2%`, 2D $r=+0.993$ | `LIM-02`, `LIM-03` |
| `earth_+536_late_antique_ice_age` | Res 3 | 536–564 CE | **26.28%** | **+0.423** | Pop `8.45%` ($r=+0.86$), CO₂ `0.27%` ($r=+1.00$), $e_0$ `2.7%`, 2D $r=+0.994$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+800_carolingian_800` | Res 3 | 800–886 CE | **25.73%** | **+0.687** | CO₂ `0.02%`, Temp `0.02%`, lit `4.5% vs 3.8%`, forest `3.6%`, fossil `0.04%`, speed `9.3%`, 2D $r=+0.969$ | `LIM-02`, `LIM-03` |
| `earth_+1000_song_dynasty` | Res 3 | 1000–1279 CE | **31.67%** | **+0.502** | Pop `301M vs 328M`, urb `ns`, forest `ns`, fossil `0.14%`, 2D $r=+0.858$ | `LIM-02`, `LIM-03` |
| `earth_+1324_mali_empire` | Res 6 | 1324–1590 CE | **49.39%** | **+0.356** | Wage `ns` (`115 vs 112`), $e_0$ `5.4%`, erosion `14.9%`, speed `16.2%`, 2D $r=+0.997$ | `LIM-03` |
| `earth_+1347_black_death_1347` | Res 3 | 1347–1491 CE | **26.68%** | **+0.322** | Energy `6.5 vs 6.3 EJ`, CO₂ `0.53%`, $e_0$ `2.6%`, fossil `0.06%`, speed `7.7%`, 2D $r=+0.951$ | `LIM-01`, `LIM-03` |
| `earth_+1800_industrial_1800` | Res 3 | 1800–1900 CE | *Wrigley-Allen verified* | **+0.707** | Pop `964M vs 955M`, fossil `12.0% vs 13.9%`, ship `258 vs 231`, wage `120.5 vs 119.7`, lit `13.3% vs 15.6%`, 2D $r=+0.925$ | `LIM-03` |
| `earth_+1914_world_wars_totalitarian_1914` | Res 3 | 1914–1923 CE | **33.77%** | **+0.304** | Pop `3.0%` ($r=+0.99$), CO₂ `1.0%`, $e_0$ `1.7%`, urb `1.3%` (`ns`), fossil T0 `8.8%`, 2D $r=+0.983$ | `LIM-01`, `LIM-02`, `LIM-03` |
| `earth_+1950_great_acceleration` | Res 3 | 1950–1972 CE | **31.54%** | **+0.354** | Pop `8.5%` ($r=+0.98$), CO₂ `1.06%`, energy `168 vs 163 EJ` (`ns`, T0 `11.4%`), forest `8.8%`, 2D $r=+0.924$ | `LIM-03` |
| `earth_-3000_ancient_egypt` | Res 7 | -3000–-1019 BCE | *Re-audit on latest* | **+0.421** | Pop `0.53M vs 0.59M` (`21.2%`, $r=+0.76$), Gini `13.6%`, IER `14.7%`, $e_0$ `14.4%` | `LIM-02`, `LIM-03` |
