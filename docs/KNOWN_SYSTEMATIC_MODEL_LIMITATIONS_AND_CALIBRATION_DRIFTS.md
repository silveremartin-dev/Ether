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

## 🌐 2. Accepted Residual Limitations (`LIM-01` .. `LIM-04`)

### LIM-01: Historical Epidemic & Total-War Event Shock Amplitude (`black_death_1347`, `late_antique_536`, `world_wars_1914`)
* **Observed Across**:
  * `black_death_1347` (1347–1365 CE, Res 3 & Res 4): `worldPopulation` mean is accurate (`439.9M` vs `433.8M`, `6.1%` MAPE) but rises mildly instead of contracting `-17%` during the 1347–1353 plague peak and echo waves (1361, 1369).
  * `late_antique_536` (536–564 CE, Res 3): `worldPopulation` aligns within `8.45%` MAPE ($r = +0.858$, `209.1M` vs `193.5M`) with a muted Justinian Plague trough.
  * `world_wars_totalitarian_1914` (1914–1943 CE, Res 3): exogenous total-war mobilization does not directly inject WWI/WWII political crisis spikes into `Polity.sociopoliticalInstability` (`14.7` vs `55.7` ref) or `sovereignDebtBurden` (`50.6%` vs `95.2%` ref).
* **Root Cause**: Scenario-specific historical shock amplitudes (epidemic lethality/echo waves and total-war fiscal mobilization) live in the historical event catalog rather than universal Tier 1 physical laws.
* **Status**: 🟡 **Accepted event-catalog boundary** (may be refined in `historical_events_catalog.json` without altering universal kernels).

---

### LIM-02: Industrial $T_0$ Primary Energy & Fossil-Share Cold-Start Offset (`world_wars_1914`, `great_acceleration_1950`)
* **Observed Across**: `world_wars_totalitarian_1914` (1914–1943 CE, Res 3): `primaryEnergy` correlates strongly ($r = +0.969$) with a residual $2\times$ level offset (`134.7` vs `68.0 EJ/yr`, $U^M = 95.3\%$), while `fossilSharePrimaryEnergy` exhibits a cold-start `T0` offset (`49.6%` mean, rising to `60.8%` upper IQR vs `78.8%` ref, `T0 Offset = 93.4%`).
* **Root Cause**: At tick 0, active combustion flux `energyFire` starts from zero before the first thermodynamic step executes, and rural non-industrial domestic firewood hearths across low-capital regions remain counted in total primary energy alongside coal/oil/gas.
* **Status**: ⚪ **Accepted residual industrial warm-up offset** (CO₂ `1.02%` MAPE / $r = +0.996$, Temperature `1.66%` / $r = +1.000$, and Population `2.97%` / $r = +0.971$ remain tightly calibrated).

---

### LIM-03: Sub-Grid Topographic Slope Sensitivity in Topsoil Erosion (`soilErosionRate`)
* **Observed Across**: `late_antique_536` (`29.8%` vs `16.4%` ref, $r = +0.925$); `world_wars_totalitarian_1914` (`33.9%` vs `46.1%` ref, $r = +0.954$).
* **Root Cause**: Even with continuous tillage $C_{\text{crop}}(k_{\text{pc}})$ and alluvial replenishment (`DeforestationErosionEngine`), averaging sub-grid Terrain Ruggedness Index (TRI) over coarse H3 Res 3 hexagons (~12,393 km²/cell) introduces a residual level offset between upland-tilled ancient basins and mechanized lowland plains while preserving trajectory correlation ($r > +0.92$).
* **Status**: ⚪ **Accepted coarse-mesh spatial aggregation residual**.

---

### LIM-04: Structural Epistemological Boundaries (Maddison USD $U^M$, Urban MAUP & SDT Hysteresis)
* **Observed Across**: All global epochs (`grossWorldProduct` $U^M = 98.1\%$ in `1914 CE` despite $r = +0.987$, and $U^M = 98.4\%$ in `536 CE` despite $r = +0.935$; municipal urban borders vs. continuous H3 population density; 40–60 yr secular-cycle SDT relaxation lag).
* **Root Cause**:
  1. Conserved SI physical units (`kg`, `GJ`, `persons`) are epistemologically incommensurable with retrospective 1990 Geary-Khamis international dollars (Maddison Project).
  2. Discrete administrative city boundaries exhibit the Modifiable Areal Unit Problem (MAUP) when compared against hexagonal geodesic grids.
  3. Secular-cycle elite overproduction and cohesion exhibit intrinsic generational hysteresis ($\tau \sim 40\text{--}60\,\text{yr}$).
* **Status**: ⚪ **Intrinsic epistemological boundary** (ad-hoc scalar multipliers to force-fit USD are strictly prohibited per `AGENTS.md` §5.1 & §8.3).

---

## 📈 3. Empirical Scenario Verification Scorecard

| Scenario Preset | Resolution | Audited Window | Global MAPE | Mean Pearson $r$ | Tier 1 Key Checks (Pop / CO₂ / $e_0$ / 2D $r$) | Primary Residual Limit(s) |
|---|:---:|:---:|:---:|:---:|---|---|
| `earth_-20000_lgm_solutrean` | Res 3 | -20000–-18000 BP | *LGM verified* | *Zero runaway* | Pop `5.75M` (no singularity), CO₂ `190 ppm` med, fossil `0.00%` med, speed `8.4 km/d`, $e_0$ `25.7 yr` | `LIM-03`, `LIM-04` |
| `earth_+0_pax_romana_augustus_0` | Res 3 | 0–28 CE | **30.35%** | **+0.293** | Pop `18.1%` ($r=+0.99$), CO₂ `1.1%` ($r=+1.00$), $e_0$ `1.5%`, lit `3.2%`, 2D $r=+0.993$ | `LIM-03`, `LIM-04` |
| `earth_+536_late_antique_ice_age` | Res 3 | 536–564 CE | **26.28%** | **+0.423** | Pop `8.45%` ($r=+0.86$), CO₂ `0.27%` ($r=+1.00$), $e_0$ `2.7%`, 2D $r=+0.994$ | `LIM-01`, `LIM-03`, `LIM-04` |
| `earth_+800_carolingian_800` | Res 3 | 800–818 CE | **38.22%** | **+0.242** | Energy `2.94 vs 2.80 EJ`, CO₂ `279.0 vs 279.1 ppm`, fossil `0.08%`, speed `68.5 km/d`, 2D $r=+0.998$ | `LIM-03`, `LIM-04` |
| `earth_+1324_mali_empire` | Res 7 | 1324–1590 CE | **49.39%** | **+0.356** | Wage `ns` (`115 vs 112`), $e_0$ `5.4%`, erosion `14.9%`, speed `16.2%`, 2D $r=+0.997$ | `LIM-04` |
| `earth_+1347_black_death_1347` | Res 3 & 4 | 1347–1364 CE | **25.25%** | **-0.259** | Pop `5.77%`, CO₂ `0.60%` ($r=+1.00$), $e_0$ `0.5%`, energy `5.1%`, 2D $r=+0.997$ | `LIM-01`, `LIM-04` |
| `earth_+1800_industrial_1800` | Res 3 | 1800–1897 CE | *Re-audit pending* | **+0.700** | 4 vars `ns` (urb, lit, $e_0$, forest), Pop `7.4%`, CO₂ `2.16%`, Gini `8.4%`, 2D $r=+0.889$ | `LIM-02`, `LIM-04` |
| `earth_+1914_world_wars_totalitarian_1914` | Res 3 | 1914–1932 CE | **26.34%** | **+0.309** | Pop `2.3%` ($r=+0.98$), CO₂ `1.0%`, $e_0$ `2.3%`, instab `44.7 vs 50.9`, IER `13.4%`, 2D $r=+0.978$ | `LIM-01`, `LIM-02`, `LIM-04` |
| `earth_+1950_great_acceleration` | Res 3 | 1950–1978 CE | **36.10%** | **+0.458** | Pop `12.1%` ($r=+0.97$), CO₂ `1.35%` ($r=+1.00$), energy `194 vs 183 EJ` ($d=0.22$), 2D $r=+0.953$ | `LIM-02`, `LIM-04` |
| `earth_-3000_ancient_egypt` | Res 7 | -3000–-1019 BCE | *Re-audit on latest* | **+0.421** | Pop `0.53M vs 0.59M` (`21.2%`, $r=+0.76$), Gini `13.6%`, IER `14.7%`, $e_0$ `14.4%` | `LIM-03`, `LIM-04` |
