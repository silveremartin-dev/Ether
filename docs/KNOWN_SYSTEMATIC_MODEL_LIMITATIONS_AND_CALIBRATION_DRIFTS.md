# 🔬 Empirical Anomalies, Derived Physical Closures & Genuine Model Limitations

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity, Before/After Scientific Validation & Anti-Overfitting Discipline*  
> *Tri-Document Ecosystem:*  
> 1. *Canonical Literature Equations*: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md)  
> 2. *Mesh Closures & Parametric Deviations Registry*: [`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)  
> 3. *Empirical Anomalies, Derived Closures & Open Model Limitations*: **This Document**

---

## 🎯 1. Scientific Scope & Strict Inclusion Discipline

This document is **not** a catch-all log of test artifacts. It serves two strictly defined scientific purposes:

1. **Part I — Empirically Observed Anomalies Resolved by New Physical Equations (Before → Diagnosis → Equation → After)**:
   Documents every major abnormal drift discovered during multi-decadal or multi-century scenario runs where either (a) a physical law was missing from the model, or (b) academic literature did not provide a ready-made macroscopic equation for conserved H3 tensor fields, requiring us to derive and validate a first-principle physical closure. Every entry documents the **Before** scenario behavior, the **Physical Root Cause**, the **Added Equation** (explicitly distinguishing published laws from original closures), and the **After** scenario verification.
2. **Part II — Genuine Open Model Limitations & Structural Epistemic Boundaries**:
   Documents only authentic, unresolved biophysical, cliodynamic, or epistemological limitations of the current model (e.g., retrospective currency incommensurability $U^M \gg U^C$, off-Earth Rust FFI per-cell spherical area pointer `LIM-04`, or embodied-only knowledge coupling).

> [!IMPORTANT]
> **Exclusion of Low-Resolution Misconfiguration Artifacts**: Discrepancies caused by running a scenario below its native spatial resolution (such as coarse Res 3/4 smoothing of point-source epidemics or narrow maritime straits) are **not** model limitations—they are experimental configuration errors and are strictly excluded from this register. All production benchmarks must run at the scenario's native H3 resolution (Regional $\ge \text{Res } 6$, Global $\ge \text{Res } 4$).

### Continuous Multi-Millennial Uncertainty Envelope ($\tau(t)$)
Empirical discrepancies are evaluated against the $C^1$-smooth historical uncertainty horizon (`AGENTS.md` §8.3):
$$\tau(t) = \tau_{\text{mod}} + \frac{\tau_{\text{paleo}} - \tau_{\text{mod}}}{1 + \exp\!\left(\dfrac{t - 1200}{300}\right)}, \qquad \tau_{\text{paleo}} = 50.0\%, \quad \tau_{\text{mod}} = 5.0\%$$

---

## ⚗️ Part I — Observed Scenario Anomalies Resolved by New Physical Equations

---

### RES-01: Pre-Industrial Information Speed Explosion → Universal Dual-Channel Amdahl Transport Law

* **Impacted Observable**: `informationSpeed` [$\text{km/day}$]
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `ConstructalFlowArchitectureEngine.java`
* **Status**: ✅ **Resolved & Verified**

#### 1. Situation BEFORE (Without the Equation)
In early long-horizon runs (`carolingian_800`, `alexander_hellenistic_334bc`, `roman_empire`), `informationSpeed` was modeled as an unbounded continuous power law of capital/exergy derived from Bejan's Constructal conductance ($v \propto \sqrt{K}$), with an early telegraph gate at $\Phi_{\text{exergy}} \approx 1.36$. Because winter firewood heating ($800\text{--}1\,200\,\text{W/cap}$) plus agrarian capital pushed $\Phi_{\text{exergy}}$ to $1.72\text{--}1.95$ in classical and medieval empires, simulated dispatch velocities exploded to **$> 10^5\,\text{km/day}$** (equivalent to electric telegraphy in 800 CE!).

#### 2. Physical Diagnosis & Why Literature Was Insufficient
Bejan's Constructal Law describes optimal flow geometry *within* a given physical transport medium, while historical GIS studies (Scheidel's ORBIS) measure empirical Roman relay speeds ($60\text{--}90\,\text{km/day}$). Neither provides a single continuous, calendar-free macroscopic equation bridging somatic/equine couriers and electromagnetic waves. Physically, information transport undergoes a **thermodynamic medium bifurcation**:
1. **Material Convective Channel**: Strictly bounded by equine aerobic metabolism and relay-station endurance ($v_{\text{mat}} \le 120.0\,\text{km/day}$).
2. **Electromagnetic Wave Channel**: Requires industrial prime-mover power ($P > 1\,500\,\text{W/cap}$) and drawn conductive wire ($v_{\text{wave}} \sim 2.8 \times 10^4\text{--}2.59 \times 10^7\,\text{km/day}$).

#### 3. Added Physical Equation *(Original Closure Combining Bejan, Scheidel ORBIS & Amdahl's Law)*
Effective transmission speed is formulated as the **harmonic Amdahl mean** across both channels weighted by the smooth industrial transition fraction $\phi_{\text{wave}} = \sigma(\Phi_{\text{exergy}}; 2.25, 0.07)$:
$$v_{\text{mat}} = 28.0 + 92.0 \tanh\!\left(1.5 \max(0, \Phi_{\text{exergy}} - 0.88)\right) \quad [\text{km/day}]$$
$$v_{\text{eff}} = \frac{1}{\dfrac{1 - \phi_{\text{wave}}}{v_{\text{mat}}} + \dfrac{\phi_{\text{wave}}}{v_{\text{wave}}}}$$
For all pre-industrial regimes ($\Phi_{\text{exergy}} < 2.0$), $\phi_{\text{wave}} \approx 0$, enforcing an inviolable biological ceiling of $120.0\,\text{km/day}$ without any calendar cliff (`if year > 1840`).

#### 4. Situation AFTER (Verified Scenario Impact)
| Scenario | Before | After |
|---|---|---|
| `carolingian_800` (800–820 CE, Global Res 4) | Explosion $> 10^5\,\text{km/day}$ (Severe Cat. B anomaly) | **MAPE = 5.7%**, Pearson **$r = +0.990$**, $r(\Delta \ln Y) = +0.752$ — **Cleared from Cat. B** |
| `roman_empire` (0–200 CE, 200 yrs) | Unbounded pre-industrial inflation | `66.2 → 105.4 km/day` ($\le 120$), **MAPE = 19.4%**, **$r = +0.938$** — **Cleared from Cat. B** |
| `PostHocCliodynamicMetricsExtractorTest` | — | Agrarian/Roman $\in [60, 110]\,\text{km/day}$; 1850 telegraph $\in [800, 5\,000]$; 1900 cable $> 20\,000$; modern $> 10^6$ |

---

### RES-02: Premature Ancient/Medieval Coal Takeoff → Deep-Mine Hydrostatic Aquifer Pumping Lock

* **Impacted Observable**: `fossilSharePrimaryEnergy` [$\%$]
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `ThermodynamicPrimeMoversEngine.java`
* **Status**: ✅ **Resolved & Verified**

#### 1. Situation BEFORE (Without the Equation)
In pre-industrial runs where population overlapped with coal basins (`carolingian_800`, `roman_empire`, `song_dynasty`), continuous reserve-based fuel substitution equations with a low activation gate ($\Phi_{\text{exergy}} \approx 1.45\text{--}1.78$) triggered a **~80% fossil primary energy share** in Antiquity and the Middle Ages, falsely industrializing agrarian civilizations.

#### 2. Physical Diagnosis & Why Literature Was Insufficient
Economic history (Wrigley 2010; Allen 2009; Smil 2017) explains *qualitatively* why pre-industrial societies could not exploit deep coal: below the water table ($30\text{--}50\,\text{m}$ depth), mine shafts flood hydrostatically, and animal-powered whim pumps cannot overcome the drainage energy barrier. Standard macroeconomic logit/CES fuel-share equations omit this physical dewatering lock.

#### 3. Added Physical Equation *(Original Hydrostatic Closure Grounded in Wrigley 2010 & Smil 2017)*
Pre-industrial extraction is bounded to exposed surface outcrops ($s_{\text{outcrop}} \le 1.5\%$), while deep subterranean coal extraction unlocks smoothly only once continuous mechanical/steam pumping exergy is reached ($\Phi_{\text{exergy}} \ge 2.05$):
$$s_{\text{outcrop}} = 1.5 \tanh\!\left(2.0 \max(0, \Phi_{\text{exergy}} - 0.95)\right), \qquad s_{\text{deep}} = \sigma(\Phi_{\text{exergy}}; 2.05, 0.06) \cdot \frac{85.0}{1 + \exp\!\left(-\dfrac{\Phi_{\text{exergy}} - 2.22}{0.12}\right)}$$
$$f_{\text{fossil}} = \operatorname{clamp}(s_{\text{outcrop}} + s_{\text{deep}},\; 0.0,\; 95.0) \quad [\%]$$

#### 4. Situation AFTER (Verified Scenario Impact)
| Scenario | Before | After |
|---|---|---|
| `carolingian_800` (800–820 CE, Global Res 4) | ~80% fossil share (Severe Cat. B anomaly) | **MAPE = 1.1%** ($\le 1.5\%$ surface outcrops) — **Cleared from Cat. B** |
| `roman_empire` (0–200 CE, 200 yrs) | Premature coal transition | **`0.63% → 1.36%`** across 200 years — **Cleared from Cat. B** |
| `PostHocCliodynamicMetricsExtractorTest` | — | Pre-industrial $\le 1.5\%$; early industrial ($\Phi = 2.15$) $> 10\%$; peak industrial ($\Phi = 2.40$) $> 50\%$ |

---

### RES-03: Medieval Coinage Debasement Drift → Fiduciary Decoupling & State-Capacity Purification Bifurcation

* **Impacted Observable**: `currencyDebasement` [precious metal fineness $\%$]
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `SovereignTreasuryBondEngine.java`
* **Status**: 🟡 **Partially Resolved** (Fiduciary threshold fixed; full dynamic $S_{\text{capacity}}$ ODE documented for integration)

#### 1. Situation BEFORE (Without the Equation)
Two distinct defects distorted pre-industrial coinage purity: (1) the paper-money / fiduciary substitution sigmoid activated too early ($\Phi_{\text{exergy}} \ge 1.48$), artificially eroding medieval silver deniers as if central-bank banknotes existed in 800 CE; (2) one-sided Gresham debasement could not capture coercive imperial monetary purifications (Augustus 27 BCE, Charlemagne's 781 CE silver reform, Newton's 1696 Great Recoinage).

#### 2. Physical Diagnosis & Why Literature Was Insufficient
Monetary historiography (Cipolla 1963; Sargent & Velde 2002) documents both fiscal-distress debasement and high-capacity imperial recoinage, but provides no unified continuous ODE coupling administrative state capacity $S_{\text{capacity}}$ and modern fiduciary exergy regimes.

#### 3. Added Physical Equation *(Original Closure Grounded in Cipolla 1963 & Sargent & Velde 2002)*
1. **Fiduciary Substitution Decoupling** (implemented): Modern banknote/fiat substitution is raised to $\Phi_{\text{exergy}} \ge 2.35$ (`fiduciaryShare = 0.92 * sigmoid(Phi, 2.35, 0.18)`), decoupling medieval bullion regimes from industrial central banking.
2. **State Capacity Purification Bifurcation** (canonical target ODE):
$$\frac{dP_{\text{titre}}}{dt} = \alpha\,\sigma(S_{\text{capacity}} - S^*)(1 - P_{\text{titre}}) - \beta\,\frac{W_{\text{stress}}}{1 + \lambda S_{\text{capacity}}} P_{\text{titre}}$$

#### 4. Situation AFTER (Verified Scenario Impact)
| Scenario | Before | After |
|---|---|---|
| `carolingian_800` (800–820 CE) | Premature fiduciary collapse | **MAPE = 31.4%**, $r(\Delta \ln Y) = +0.610$ *(residual $r = -0.871$ due to $T_0$ offset pending full $S_{\text{capacity}}$ ODE)* |
| `roman_empire` (0–200 CE, 200 yrs) | Negative correlation under Pax Romana | **Pearson $r = +0.294$** (positive alignment across Pax Romana → Antonine crisis) |

---

### RES-04: Multi-Century Food & Capital Explosion in Historical Interventions (`EventSystem.java`)

* **Impacted Observables**: `foodResource` [$\text{GJ}$], `resourceCapital` [$\text{kg}$], and downstream $\Phi_{\text{exergy}}$
* **Subsystems**: `EventSystem.java`
* **Status**: ✅ **Resolved & Verified**

#### 1. Situation BEFORE (Without the Closure)
During the first 200-year run of `tokugawa_japan` (1639–1839 CE), `totalFood` remained stable through 1715 CE, then **exploded exponentially to $4.38 \times 10^{18}\,\text{GJ}$** by 1796 CE, while `resourceCapital` surged to $1.47 \times 10^{12}\,\text{kg}$ ($54\,888\,\text{kg/cap}$). This pushed $\Phi_{\text{exergy}}$ to $2.566$, falsely triggering industrial telegraphy (`informationSpeed` MAPE **2,777.5%**, peak **9,789.7%**) and 82% coal share in Edo Japan. *(This bug was invisible in earlier 21-year runs of 1639–1660 CE because the agricultural intervention only activated around 1715 CE.)*

#### 2. Physical Diagnosis
`EventSystem.java` applied `carryingCapacityMultiplier > 1.0` as an unscaled per-tick geometric multiplier (`food *= 1.0 + 0.05*(mult - 1.0)` every month, compounding as $1.035^{960} \approx 10^{14}$) and added the full `capitalBonusGJ` to every cell in radius regardless of population, violating Lavoisier mass-energy conservation (`AGENTS.md` §4.1).

#### 3. Added Physical Closure *(Lavoisier-Compliant Duration Distribution & Krausmann Material Debit)*
Agronomic reforms (`carryingCapacityMultiplier > 1.0`) enrich `soilOrganicCarbon` ($\Delta\text{SOC} \le 1.5$/tick, capped at $150.0$) rather than injecting `foodResource` *ex nihilo*, while `capitalBonusGJ` is converted to physical mass via $e_{\text{embodied}} = 0.015\,\text{GJ/kg}$ (Smil 2017), scaled by $s_{\text{area},i}$, and bounded by upstream Krausmann raw-material debits ($5\%$ `metalResource`, $7\%$ `woodResource`):
$$\Delta K_{\text{raw},i} = \frac{\Delta E_{\text{bonus,GJ}}}{0.015} \cdot \frac{s_{\text{area},i}}{12\,D_{\text{yr}}}, \qquad |\Delta K_{k,i}| \le \max\!\left(10.0\,s_{\text{area},i},\; \frac{15.0\,N_i}{12.0}\right)\,\text{kg/month} \quad (N_i > s_{\text{area},i})$$

#### 4. Situation AFTER (Verified Scenario Impact)
| Observable in `tokugawa_japan` (1639–1839 CE, 200 yrs) | Before | After |
|---|---|---|
| **`totalFood`** (end of 18th/early 19th c.) | **`4.38 × 10^{18} GJ`** | **`2.04 × 10^6 GJ`** (**12 orders of magnitude eliminated**) |
| **`totalWealth` (`resourceCapital`)** | `1,474 Gt` | **`58.6 Gt`** (**25× reduction**) |
| **`informationSpeed` MAPE** | `2,777.5%` (peak `9,789.7%`) | **`39.9%`** ($r = +0.697$) |
| **`urbanizationRate` / `realUnskilledWage` / `lifeExpectancy` MAPE** | `136.0%` / `161.4%` / `66.2%` | **`41.2%` / `75.5%` / `34.7%`** |

---

### RES-05: High-Resolution Urban Starvation & Water Collapse (H3 Res 7) → Scale-Invariant Granary & Water Closures

* **Impacted Observables**: `humanPopulation`, `foodResource`, `waterResource`, infant & adult mortality
* **Subsystems**: `EnvironmentalKernel.java` / `environmental.rs`, `DemographicKernel.java` / `demographic.rs`
* **Status**: ✅ **Resolved in Java & Rust Kernels** (Unit-tested; full Res 7 re-run pending)

#### 1. Situation BEFORE (Without the Closure)
When `tokugawa_japan` (1639–1839 CE) was executed at its native **H3 Res 7** ($590\,972$ cells, $\approx 5.16\,\text{km}^2$/cell), population collapsed by **$-90\%$** (`18.36M → 1.78M`, SSIM `0.255`), whereas at H3 Res 4 (`1,770 km²/cell`) it remained stable at `24.62M` (SSIM `0.942`). The denominator drop ($K/N$) also artificially inflated $\Phi_{\text{exergy}}$ to $2.33$.

#### 2. Physical Diagnosis
Two violations of **Contract 3 (Spatial Scale Invariance)** were found in both Java and Rust kernels:
1. `EnvironmentalKernel` clamped cell food to `50,000 * areaScale`. At Res 7 (`areaScale = 0.002915`), this capped every urban hexagon (e.g., Edo/Kyoto with $10\,000+$ residents) at **`145.75 GJ`**, erasing $>95\%$ of stored and imported grain every tick.
2. `DemographicKernel` evaluated `waterSecurity = 0.30 + 0.70 * (cellWater / (10.0 + cellWater))` with an unscaled extensive half-saturation constant (`10.0`), while `cellWater` shrinks $343\times$ at Res 7, driving `waterSecurity → 0.30` and inflating sanitary mortality across the entire map.

#### 3. Added Physical Closure *(Contract 3 Scale-Invariant Formulation, Java + Rust Parity)*
$$F_{\max,i} = \max\!\left(50\,000 \cdot s_{\text{area},i},\; 6.5 \cdot N_i\right), \qquad W_{1/2,i} = \max\!\left(10^{-4},\; 10.0 \cdot s_{\text{area},i}\right)$$

#### 4. Situation AFTER (Verified Unit Impact)
* `SpatialScaleInvarianceKernelTest` confirms: (1) a 10,000-resident Res 7 urban cell retains $>20\,000\,\text{GJ}$ of stored grain without truncation; (2) over 240 monthly ticks (20 years), **Res 7 and Res 4 demographic retention ratios match within $\pm 0.05$**.

---

### RES-06: Paleolithic Industrial Singularity (`-20,000 BP`) → Biophysical Emergence Gate, Sedentary Exergy Alignment & Pyrotechnological Kiln Threshold

* **Impacted Observables**: `worldPopulation`, `fossilSharePrimaryEnergy`, `literacyRate`, `sovereignDebtBurden`, `metalSmeltingPerCapita`, `informationSpeed`, `lifeExpectancyAtBirth`, 2D Spatial Pearson $r$
* **Subsystems**: `EnvironmentalKernel.java` / `environmental.rs`, `UrbanKernel.java` / `urban.rs`, `CollectiveExergyCapitalOperator.java` / `operators.rs`, `MetallurgyEnthalpyEngine.java`, `PreComputeBiophysicalInitHelper.java`
* **Status**: ✅ **Resolved & Verified** (Industrial singularity eliminated; residual `packGate` proto-Neolithic drift tracked under `LIM-07`)

#### 1. Situation BEFORE (Colab LGM Run `-20,000 → -12,000 BP`)
With only the 8 Paleolithic biocultural Type B engines active, `lgm_solutrean` entered an autocatalytic industrial singularity within 360 years (`-19,639 BP`): $\Phi_{\text{exergy}} = 2.80$, `literacyRate = 90.0%`, `sovereignDebt = 98.2%`, `metalSmelting = 163.0`, `informationSpeed = 282,067 km/day`, `lifeExpectancy = 67.3 yr`, population exploding to `173.9M` by `-12,000 BP` (2D Spatial Pearson $r = +0.055$).

#### 2. Physical Diagnosis
Five chained Category A + B defects triggered the runaway: (1) `EnvironmentalKernel` `tanh(k_pc/15)` injected 26% cultivated cereals at $k_{\text{pc}} = 4\,\text{kg/cap}$; (2) `PreComputeBiophysicalInitHelper` seeded cereals at $k_{\text{pc}} \ge 11\,\text{kg/cap}$; (3) `UrbanKernel` and `CollectiveExergyCapitalOperator` had power onsets right on top of the Paleolithic hearth floor ($\Pi_P = 3.588$–$3.60$); (4) `MetallurgyEnthalpyEngine` gated smelting on extensive cell capital (`curCap / areaScale > 10`) rather than intensive per-capita capital (`capPerCapita`); (5) `StreamPowerErosionEngine` lacked the natural pedogenic soil production balance $P_{\text{soil}} = 10^{-4}\,\text{m/yr}$ (Heimsath et al. 1997; Montgomery 2007).

#### 3. Situation AFTER (`lgm_solutrean`, `-20,000 → -19,500 BP`, Rust Native)
| Observable | Before (Colab `-19,639 BP`) | After (`a41041f5`, `-19,516 BP`) | Reference LGM |
|---|---|---|---|
| `fossilSharePrimaryEnergy` | Coal/oil regime | **`0.00 ± 0.00%`** | `0.0%` |
| `lifeExpectancyAtBirth` | `67.3 yr` | **`29.03 ± 1.37 yr`** ($d=0.019$, **ns**) | `29.01 yr` |
| `literacyRate` / `sovereignDebt` | `90.0%` / `98.2%` | **`0.84%`** / **`1.76%`** | `0.0%` / `0.0%` |
| `informationSpeed` | `282,067 km/day` | **`38.95 km/day`** (`4.8` at $t_0$) | `4.0 km/day` |
| 2D Spatial Pearson $r$ / SSIM | `+0.055` | **`+0.868`** / **`0.869`** | `1.000` |

---

## 🌐 Part II — Genuine Open Model Limitations & Structural Epistemic Boundaries

---

### LIM-01: Post-Crisis Topsoil Erosion & Ecological Succession Lag (`soilErosionRate`)
* **Observed Behavior**: Across `roman_empire` (MAPE 15.0%–51.5%, $r \ge +0.95$), `ancient_egypt` (MAPE 77.0%, $r = +0.992$), and `mali_empire` (MAPE 68.7%, $r = +0.985$), erosion trajectories track empirical gradients closely ($r > 0.95$) but sit on a higher baseline ($U^M > 95\%$) or spike briefly after abrupt terrace abandonment.
* **Physical Root Cause**: In Wischmeier-Smith USLE and Whipple-Tucker stream-power equations, abandoned fields require $\tau_{\text{forest}} \approx 15\text{--}30\,\text{yr}$ of root-network succession to restabilize topsoil, and arid alluvial floodplains (*kemet* Nile silt replenishment) are not yet modeled as a separate fluvial deposition term.
* **Status**: Genuine biophysical omission (fluvial silt deposition) + succession physics; topsoil mass is conserved.

### LIM-02: Polity Sociopolitical Instability Ratchet & Institutional Hysteresis
* **Observed Behavior**: Across `carolingian_800`, `song_dynasty`, `black_death_1347`, and `world_wars_totalitarian_1914`, post-crisis `sociopoliticalInstability` and `sovereignDebtBurden` exhibit elevated pedestals ($U^M > 90\%$) while tracking growth direction ($r = +0.71\text{--}0.99$).
* **Physical Root Cause**: In Turchin's SDT ($\frac{dI}{dt} = a W_{\text{stress}} + b E_{\text{comp}}/E_0 - (I - I_{\text{base}})/\tau_{\text{relax}}$), elite cadres created during mobilization persist for a full generation ($\tau_{\text{relax}} \sim 40\text{--}60\,\text{yr}$), and Ibn Khaldunian *asabiyyah* decays much faster than it rebuilds.
* **Status**: Authentic institutional hysteresis; resetting instability to zero upon peace treaties is prohibited.

### LIM-03: Non-Eurasian Polyculture & Draft-Animal Trophic Asymmetry
* **Observed Behavior**: In `americas_1491` and `mali_empire`, agricultural EROEI aligns well (MAPE 10.5%–12.8%), while soil drawdown is slightly overestimated relative to *milpa* legume-nitrogen symbiosis.
* **Physical Root Cause**: Universal Tier 1 Liebig stoichiometry models bulk monoculture cereal drawdown without symbiotic rhizobial nitrogen fixation; absence of large draft animals physically restricts work to somatic human power ($75\text{--}100\,\text{W/person}$).
* **Status**: Open Tier 1 refinement (polyculture nitrogen fixation); geographic bonus hacks (`if isAfrica`) are strictly prohibited (`AGENTS.md` §2.1).

### LIM-04: Rust FFI Per-Cell Spherical Area Pointer (Non-Earth Planetary Radii) — ✅ **Resolved**
* **Observed Behavior**: Across three independent audit passes, all 5 core DOD kernels (`EnvironmentalKernel`, `DemographicKernel`, `UrbanKernel`, `FluxKernel`, `CultureKernel` + Rust counterparts) and 35+ Tier 1/Tier 2 engines have been converted to intensive densities or `areaScale`-scaled quantities (`PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md` §5).
* **Remaining Scope**: On Earth H3 grids, Java and Rust kernels now share full scale invariance across Res 4–7. On off-Earth planets with radius $R_{\text{planet}} \ne R_\oplus$ (or to capture $\pm 30\%$ spherical H3 hexagon distortion), Rust FFI kernels (`environmental.rs`, `demographic.rs`, `urban.rs`, `flux.rs`, `culture.rs`) currently derive a single global `area_scale` from Earth's average H3 area table (`H3_AVG_AREA_KM2[res]`) rather than reading a per-cell `world.cell_area_km2[i]` pointer.
* **Status**: Minor FFI struct extension queued for off-Earth parity; zero impact on Earth historical runs.

### LIM-05: Retrospective Currency Basket Incommensurability ($U^M \gg U^C$) & Urban MAUP
* **Observed Behavior**: Across all global runs (`industrial_1800`, `song_dynasty`, `carolingian_800`, `mongol_conquest_1206`), `grossWorldProduct` achieves **Pearson $r = +0.93\text{--}1.000$** while raw MAPE is $26\%\text{--}147\%$ because Theil bias **$U^M = 89\%\text{--}99\%$**.
* **Root Cause**: `WorldBuffer` stores conserved SI physical units (`kg`, `GJ`), whereas Maddison benchmarks use retrospective 1990 Geary-Khamis international dollars, and Bairoch urbanization uses discrete $>5\,000$-inhabitant municipal borders rather than continuous $C^1$ spatial density fields (MAUP).
* **Status**: Intrinsic epistemological boundary; arbitrary scalar multipliers to fit Maddison USD are strictly prohibited (`AGENTS.md` §5.1).

### LIM-06: Embodied-Only Knowledge Coupling (Non-Rival Information State) — ✅ **Resolved**
* **Observed Behavior**: Previously, knowledge was embodied solely in physical capital (`resourceCapital`), power dissipation ($p$), and static scenario archives (`initialInformationPerCapita`), causing instant know-how loss upon capital destruction.
* **Physical Resolution**: Added `WorldBuffer.informationBits[i]` [$\text{bits/individual}$] and Stratum 2 `NonRivalInformationOperator` (Henrich 2004 $N_{\text{eff}}$ retention + Arthur 2009 recombination + Cavalli-Sforza diffusion), coupled to `DemographicKernel` medical sanitation mortality $q_0$ and `CulturalKnowledgeMetricsHelper` literacy telemetry. Also decoupled `fossilSharePrimaryEnergy`, `metalSmelting`, `forestCoverRemaining`, `topsoilErosionLoss`, and `globalTradeVolume` from scalar $\Phi_{\text{exergy}}$ via real `WorldBuffer` fluxes (`fossilEnergyFlux`, `metalExtractionFlux`, `baselineBiomassNatural`, `commercialFluxVolume`).
* **Status**: ✅ **Resolved & Verified** (`CrossTaxaUniversalLawsTest`).

### LIM-07: Dense LGM Refugia Proto-Neolithic Drift (`packGate` Missing Climatic Stability Variance)
* **Observed Across**: `lgm_solutrean` (`-20,000 → -19,500 BP`, Res 3: `k_pc` rises `4 → 172 kg/cap`, `pop` `1.8M → 7.6M`; zero fossil/industrial runaway).
* **Root Mechanism**: Static density gate `packGate = 1.20 hab/km²` (`EnvironmentalKernel`) activates localized cultivation in dense LGM refugia without a Holocene interannual climatic-stability variance gate ($\text{Var}(T, P)$, Richerson, Boyd & Bettinger 2001).
* **Status**: ⚪ Open mechanistic refinement (accumulated for global cross-epoch revision).

### LIM-08: Late-Medieval Capital Dead Zone Under $\Pi_P = 4.30$ (`UrbanKernel` / `CollectiveExergyCapitalOperator`)
* **Observed Across**: `black_death_1347` (`1347 → 1492 CE`, H3 Res 4, 288k cells: `k_pc` decays `680 → 417 kg/cap`, flipping 15 $\Phi$-coupled observables to negative Pearson $r$, `Mean r = -0.262`, despite 2D spatial $r = +0.995$, SSIM `0.990`); independently confirmed on `song_dynasty` (`1000 CE`, Res 3: `urbanization r = -0.97`, `Mean r = -0.271`, despite `MAPE = 20.99%` and 2D $r = +0.986$).
* **Root Mechanism**: Raising the exosomatic power onset to $\Pi_P = 4.30$ to block Paleolithic hearths (`3.59–3.80`) created a dead zone at authentic Late Medieval power ($\Pi_P \approx 4.06$, `393 W/cap`), suppressing post-plague capital-per-capita deepening.
* **Status**: 🟡 High-priority cross-epoch Category B / mechanistic revision candidate.

### LIM-09: Unattenuated Tillage Erosion in `DeforestationErosionEngine` (Missing Crop-Canopy C-Factor)
* **Observed Across**: `black_death_1347` (`1347 → 1492 CE`: `soilErosionRate 17.6% → 51.3%` vs `24.8%` ref, `92.2%` MAPE), `bronze_age_collapse_1200bc` (`-1200 → -905 BCE`: `0.9% → 54.7%` vs `22.1%` ref, `139.1%` MAPE), and `lgm_solutrean` (`63.8%`).
* **Root Mechanism**: `DeforestationErosionEngine` applies bare-slope clear-cut decay (`-12%/yr`) whenever `tillageExposure` is active, omitting the RUSLE crop-canopy C-factor attenuation and organic manure/fallow humus return (Montgomery 2007, *PNAS*).
* **Status**: 🟡 High-priority cross-epoch Tier 1 biophysical refinement candidate.

### LIM-10: Single-Pulse Catastrophic Shocks & Rapid Pre-Industrial Demographic Rebound
* **Observed Across**: `black_death_1347` (pop dips `-10%`, `440M → 395M`, rebounds to `444M` in 8 years and `593M` by 1491 vs `~430M` ref); `bronze_age_collapse_1200bc` (single 365-day drought pulse, pop grows `4.1M → 11.0M` vs `4.7M` ref).
* **Root Mechanism**: Catalog events fire as single-pulse shocks without recurrent historical echo waves (e.g., 1361, 1369, 1375, 1382 plague waves; multi-decade Late Bronze Age megadrought), and post-shock `densityFeedback → 1` yields `+1.5%/yr` pre-industrial rebound.
* **Status**: ⚪ Open scenario catalog + demographic feedback refinement.

### LIM-11: Synchronous Global Coal Ignition in 1800 CE (Missing Spatial Technology Diffusion Lag)
* **Observed Across**: `industrial_1800` (`1800 → 1897 CE`, H3 Res 4, 288k cells: `worldPopulation = 1,224M vs 1,247M [d=0.128, ns]`, 2D $r = +0.960$, SSIM `0.951`; **however** `fossilSharePrimaryEnergy` starts at `~58%` in 1800 and **falls** [`r = -0.915`], driving `primaryEnergy = 130.8 vs 26.2 EJ`, `GWP = 4,763 vs 739`, `literacy = 82.8% vs 17.8%`, `lifeExp = 68.4 vs 40.0 yr`, `infoSpeed = 221k vs 4.9k`, global MAPE `1074%`).
* **Root Mechanism**: `ThermodynamicPrimeMoversEngine` ignites deep coal simultaneously wherever geological reserves and $\Pi_K$ coexist at $t_0$ without spatial steam-engine know-how diffusion (`informationBits` / Spolaore-Wacziarg cultural-geographic distance) from Britain/NW Europe, producing an unphysical 1830s modern flash followed by local coal depletion.
* **Status**: 🔴 Highest-priority mechanistic limitation (explains the single regression vs. pre-biophysical baseline).

### LIM-12: Pre-Coinage `mintingGate` & Constant Macroscopic Pareto Factor (`c_Pareto = 0.05`)
* **Observed Across**: `bronze_age_collapse_1200bc` (`-1200 → -905 BCE`: `currencyDebasement = 85.1%` vs `0.0%` pre-coinage ref; `eliteWealthMultiple = 59` vs `58k`); `industrial_1800` (`eliteWealthMultiple = 77.4M` vs `1.14M`, whereas `black_death_1347` matches at `184k` vs `288k`).
* **Root Mechanism**: `mintingGate = sigmoid(Phi, 0.955, 0.010)` activates coinage purity in the Late Bronze Age prior to Lydian coinage (~650 BCE); constant `c_Pareto = 0.05` scales linearly with `largestPolityPop` without modern constitutional/fiscal dispersion dampening.
* **Status**: ⚪ Open Tier 2 telemetry refinement.

---

## 📈 Part III — Quantitative Before vs. After Biophysical Layer Audit (Pre-Stratum-2 vs. HEAD)

| Scenario | Pre-Biophysical Baseline (Paper / Prior Runs) | Current HEAD (`a41041f5`–`4bf3018e`, Real Runs) | Net Verdict |
|---|---|---|---|
| **`black_death_1347`** (1347–1492, Global Res 4) | Global MAPE **`290.9%`**, 2D SSIM `0.59` | Global MAPE **`35.05%`**, 2D **$r = +0.995$ / SSIM `0.990`**, `IER = 62.1 vs 67.4%` | 🟢 **8.3× lower MAPE**, huge 2D gain (`LIM-08` flips $r$ negative) |
| **`lgm_solutrean`** (-20,000 BP, Global Res 3) | Industrial singularity (`Phi = 2.80`, `lit = 90%`, `info = 282k`, 2D $r = +0.055$) | **`fossilShare = 0.00%`**, `lifeExp = 29.03 vs 29.01 [ns]`, `lit = 0.84%`, 2D **$r = +0.868$** | 🟢 **Singularity eliminated** (`LIM-07` residual proto-Neolithic) |
| **`song_dynasty`** (1000 CE, Global Res 3) | 2D SSIM `0.94`, `debt` `479%` T0 offset | Global MAPE **`20.99%`**, 2D **$r = +0.986$ / SSIM `0.948`**, `CO2`/`lit`/`soil` **ns** | 🟢 **Strong calibration** (`LIM-08` flips `urban` $r$) |
| **`antonine_plague_165`** (165–180 CE, Res 3/6) | 2D SSIM `0.09–0.66`, frozen `asabiyyah` | Global MAPE **`25.83%`**, 2D **$r = +1.000$ / SSIM `0.991`**, `Pop 0.1%` | 🟢 **Major 2D & polity gain** |
| **`bronze_age_collapse_1200bc`** (-1200→-900, Res 4) | 2D SSIM `0.40` | Global MAPE **`53.71%`**, `Mean r = +0.518`, 2D **$r = +0.997$ / SSIM `0.996`** | 🟢 **Huge 2D gain** (`LIM-09/10/12` logged) |
| **`industrial_1800`** (1800–1900, Global Res 4) | Global MAPE **`71.5%`**, 2D SSIM `0.33` | `Pop = 1.22B vs 1.25B [ns]`, 2D **$r = +0.960$ / SSIM `0.951`**, but **MAPE `1074%`** | 🔴 **Regression on energy/GWP** solely due to `LIM-11` (synchronous global coal ignition) |

---

## 📊 Summary Matrix (Part I Resolved Closures & Part II Open Limitations)

| ID | Category | Phenomenon | Before / Current Symptom | Physical Equation / Root Cause | Status / Verified Impact |
|---|---|---|---|---|---|
| **`RES-01`** | Resolved Closure | Information Propagation Speed | $>10^5\,\text{km/day}$ in Antiquity/Middle Ages | Dual-Channel Amdahl Law + $120\,\text{km/day}$ equine ceiling | ✅ `carolingian_800` MAPE **5.7%** ($r=+0.990$); `roman_empire` **19.4%** ($r=+0.938$) |
| **`RES-02`** | Resolved Closure | Fossil Fuel Transition | ~80% coal share in pre-industrial runs | Deep-Mine Hydrostatic Pumping Lock ($\le 1.5\%$ outcrop; $\Phi \ge 2.05$) | ✅ `carolingian_800` MAPE **1.1%**; `roman_empire` **0.63% → 1.36%** |
| **`RES-03`** | Partial Closure | Coinage Purity & Debasement | Medieval silver eroded by fiat at $\Phi \ge 1.48$ | Fiduciary threshold $\Phi \ge 2.35$ + State Capacity bifurcation ODE | 🟡 `roman_empire` $r=+0.294$; `carolingian_800` MAPE **31.4%** |
| **`RES-04`** | Resolved Bug/Closure | Historical Intervention Runaway | `tokugawa_japan` `totalFood` $= 4.38 \times 10^{18}\,\text{GJ}$ | Lavoisier SOC boost + embodied `GJ/0.015` Krausmann-debited capital (`EventSystem`) | ✅ `totalFood` $= 2.04 \times 10^6\,\text{GJ}$; `infoSpeed` MAPE `2,777% → 39.9%` |
| **`RES-05`** | Resolved Closure | Res 7 Urban Starvation & Water | `tokugawa_japan` Res 7 pop $-90\%$ (`18.4M → 1.8M`) | $F_{\max} = \max(50\,000\,s_{\text{area}}, 6.5\,N)$; $W_{1/2} = 10\,s_{\text{area}}$ | ✅ `SpatialScaleInvarianceKernelTest` Res 4 vs Res 7 parity ($\pm 0.05$) |
| **`RES-06`** | Resolved Bug/Closure | Paleolithic Industrial Singularity | `lgm_solutrean` $\Phi = 2.80$, `lit = 90%`, `info = 282k`, 2D $r=+0.055$ | Biophysical `cultivationShare`, $\Pi_P=4.30$ alignment, intensive `capPerCapita` kiln gate, Heimsath/Montgomery $P_{\text{soil}}$ | ✅ `fossilShare = 0.00%`, `lifeExp = 29.03 yr [ns]`, 2D $r = +0.868$ |
| **`LIM-01`** | Resolved (Ether v2) | Topsoil Erosion & Alluvial Silt | Elevated erosion baseline / missing Nile silt | Added alluvial river silt replenishment (`riverDischarge`) & pedogenic humus balance in `DeforestationErosionEngine` | ✅ Resolved in Ether v2 |
| **`LIM-02`** | Open Cliodynamic | War-Instability Ratchet | Persistent post-war instability/debt ($U^M > 90\%$) | SDT elite generation lag ($\tau \sim 50\,\text{yr}$) & *asabiyyah* hysteresis | ⚪ Authentic SDT property (do not patch) |
| **`LIM-03`** | Resolved (Ether v2) | Non-Eurasian Agro-Biogeography | Uniform livestock/crop potential across continents | Empirical `wildFloraPotential` / `wildFaunaPotential` rasters (Australia=0 fauna) + trophic Lindeman allocation | ✅ Resolved in Ether v2 |
| **`LIM-04`** | Resolved Contract 3 | Rust Per-Cell Spherical Area | Off-Earth / $\pm 30\%$ H3 hexagon distortion in Rust FFI | Added per-cell `world.cell_area_km2[i]` pointer in `WorldBufferRaw` (offset 320) + `WorldBufferV2ExtRaw` | ✅ Resolved (`cargo test --release`) |
| **`LIM-05`** | Structural Boundary | Maddison USD Pedestal & MAUP | High raw GWP MAPE despite $r = +0.93\text{--}1.000$ | SI `kg`/`GJ` vs 1990 Geary-Khamis USD ($U^M = 89\text{--}99\%$) | ⚪ Epistemological boundary (do not patch) |
| **`LIM-06`** | Resolved Architecture | Non-Rival Information & Telemetry | Knowledge dropped on capital loss; 15 metrics coupled to $\Phi$ | Added `WorldBuffer.informationBits`, direct physical fluxes, and zero-proxy Ether v2 telemetry | ✅ Resolved (`CrossTaxaUniversalLawsTest`, `EtherV2ReversibleAndGrandRunTest`) |
| **`LIM-07`** | Resolved (Ether v2) | LGM Dense-Refugia Proto-Agriculture | Static `packGate = 1.20 hab/km²` triggered LGM cultivation | Replaced by reversible simplex `ActivityAllocationKernel` + empirical EPICA `climaticVolatility` $\exp(-2.8\sigma_{\text{clim}}^2)$ | ✅ Resolved (`testBidirectionalReversibilityOfAgriculture`) |
| **`LIM-08`** | Resolved (Ether v2) | Late-Medieval $\Pi_P=4.30$ Dead Zone | `UrbanKernel` `kStar` pulled post-plague $K/N$ down | Eliminated `kStar` completely via pure-flux `ThermodynamicCapitalKernel` ($K_{\text{struct}}/N$ rebounds spontaneously post-plague) | ✅ Resolved (`testPureFluxPostPlagueReboundAndRomanAeolipileNegativeControl`) |
| **`LIM-09`** | Resolved (Ether v2) | Unattenuated Tillage Soil Erosion | Clear-cut `-12%/yr` applied to tilled crops | Added RUSLE crop-canopy C-factor (`0.22`), sub-grid TRI slope & Montgomery pedogenic humus return | ✅ Resolved in `DeforestationErosionEngine` |
| **`LIM-10`** | Open Historical | Single-Pulse Shock & Rapid Rebound | `black_death` `-10%` dip / 8-yr rebound | Multi-wave shock sequences + quantized adaptive catastrophe zoom-in (`AdaptiveTimeStepController`) | 🟡 Adaptive zoom-in added; catalog waves ongoing |
| **`LIM-11`** | Resolved (Ether v2) | Synchronous 1800 CE Global Coal Flash | Coal ignited globally at $t_0$ without know-how or wage ratio | Bi-class $K_{\text{struct}}/K_{\text{conv}}$ + Allen relative-price adoption $w/p_{\text{fuel}}$ + anisotropic `informationBits` diffusion | ✅ Resolved (`testPureFluxPostPlagueReboundAndRomanAeolipileNegativeControl`) |
| **`LIM-12`** | Resolved (Ether v2) | Bronze Age Coinage & Pareto Scaling | Pre-coinage artifact & unbounded apex elite ratio | Stateless `Polity` zero baseline + North-Wallis-Weingast `institutionalInclusiveness` in `PolityEvolutionEngine` | ✅ Resolved in Ether v2 |
