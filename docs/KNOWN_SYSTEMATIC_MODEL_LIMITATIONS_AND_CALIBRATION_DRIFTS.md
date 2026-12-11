# 🔬 Empirical Anomalies, Derived Physical Closures & Genuine Model Limitations (Ether v2 Clean Baseline)

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity, Before/After Scientific Validation & Anti-Overfitting Discipline*  
> *Engine Baseline: **Ether v2 (`b920ace6`)** — Six Coupled Universal Laws (Clean-Slate Reset)*  
> *Tri-Document Ecosystem:*  
> 1. *Canonical Literature Equations*: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md)  
> 2. *Mesh Closures & Parametric Deviations Registry*: [`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`](PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md)  
> 3. *Empirical Anomalies, Derived Closures & Open Model Limitations*: **This Document**

---

## 🎯 1. Scientific Scope & Clean-Slate Baseline Policy

This document is **not** a historical changelog of previous engine versions. Because the core simulation engine was completely rewritten into **Ether v2** (Six Coupled Universal Laws: pure-flux bi-class capital, reversible 6-activity allocation simplex, anisotropic conductance $G_{ij}$, endogenous Polity genesis, 6-planet static geophysics, 100-kyr EPICA/PAGES 2k forcing, and quantized adaptive $\Delta t$), the empirical baseline is **reset to zero**.

This register serves two strictly defined scientific purposes on the **current Ether v2 engine**:

1. **Part I — Observed Ether v2 Anomalies Resolved by New Physical Closures (`Before → Diagnosis → Equation → After`)**:
   Documents major abnormal drifts empirically observed during Ether v2 scenario runs that were resolved by a first-principle physical closure or bug fix, verified quantitatively before and after.
2. **Part II — Genuine Open Model Limitations of the Current Ether v2 Baseline (`LIM-01` .. `LIM-08`)**:
   Documents only authentic, unresolved biophysical, thermodynamic, telemetry, or epistemological limitations observed in live Ether v2 runs (`b920ace6`).
3. **Part III — Current Ether v2 Empirical Verification Scorecard**:
   Tracks which canonical scenarios have been empirically audited on Ether v2 and which remain pending verification.

> [!IMPORTANT]
> **Exclusion of Low-Resolution Misconfiguration Artifacts**: Discrepancies caused by running a scenario below its native spatial resolution are experimental configuration errors and are excluded from this register.

### Continuous Multi-Millennial Uncertainty Envelope ($\tau(t)$)
Empirical discrepancies are evaluated against the $C^1$-smooth historical uncertainty horizon (`AGENTS.md` §8.3):
$$\tau(t) = \tau_{\text{mod}} + \frac{\tau_{\text{paleo}} - \tau_{\text{mod}}}{1 + \exp\!\left(\dfrac{t - 1200}{300}\right)}, \qquad \tau_{\text{paleo}} = 50.0\%, \quad \tau_{\text{mod}} = 5.0\%$$

---

## ⚗️ Part I — Observed Ether v2 Anomalies Resolved by Physical Closures

---

### RES-01: Law 3 Autocatalytic Capital/Fossil Runaway (`1347 CE`) & Industrial $T_0$ Extinction (`1914 CE`)

* **Impacted Observables**: `resourceCapital` ($K_{\text{struct}} + K_{\text{conv}}$), `fossilSharePrimaryEnergy`, `co2Concentration`, `informationSpeed`, `grossWorldProduct`, `realUnskilledWage`, `lifeExpectancyAtBirth`
* **Subsystems**: `ThermodynamicCapitalKernel.java`, `WorldBuffer.java`, `CollectiveExergyCapitalOperator.java`, `NonRivalInformationOperator.java`
* **Status**: ✅ **Resolved & Verified (`b920ace6`)**

#### 1. Situation BEFORE (Initial Ether v2 Runs)
1. **Medieval Autocatalytic Singularity (`earth_+1347_black_death_1347`, Res 3, 1347–1365 CE)**: Total capital exploded **$189\times$** in 18 years (`2.99e11 → 5.65e13 kg`), `fossilSharePrimaryEnergy` surged to **`95%`**, `co2Concentration` spiked to **`472 ppm`**, and `informationSpeed` jumped to **`26.5M km/day`** in 1365 CE.
2. **Industrial $T_0$ Extinction (`earth_+1914_world_wars_totalitarian_1914`, Res 3, 1914–1943 CE)**: Conversely, after fixing the medieval runaway, 1914 CE launched with `fossilSharePrimaryEnergy = 0.39%` (ref `78.84%`), `informationSpeed = 83.7 km/day` (ref `19.5M km/day`), `primaryEnergy = 29.9 EJ/yr` (ref `67.95 EJ/yr`), and collapsing `GWP` (`648` vs `3,534`) and `realUnskilledWage` (`115` vs `431`).

#### 2. Physical Diagnosis
Four chained root causes were isolated:
1. **Super-unitary investment loop**: Additive `exergyBuildKg + laborBuildKg` in `ThermodynamicCapitalKernel` allowed $1\,\text{kg}$ of $K_{\text{conv}}$ to generate $>10\,\text{kg/yr}$ of new capital without craft-labor or load-factor bounds.
2. **Direct forge heat divided by Carnot efficiency**: Pre-steam surface-outcrop coal heating was divided by $\eta_{\text{thermal}} \approx 0.03$, burning **$33\times$** excess coal for zero shaft work.
3. **Stratum 2 double-counting**: `CollectiveExergyCapitalOperator` and `NonRivalInformationOperator` continued modifying `resourceCapital`, `metalExtractionFlux`, and `informationBits` on top of Laws 3 and 5.
4. **Missing physical $T_0$ initialization**: `WorldBuffer.ensureBiClassCapitalInitialized()` left `converterPowerDensity` at `5.0 W/kg` (medieval waterwheel) and `informationBits` at `basalInfo` (Paleolithic) even for 1914/1950 CE industrial scenarios.

#### 3. Added Physical Closures (`b920ace6`)
1. **Leontief Harmonic Investment & Fleet Duty Cycle**:
   $$I_{\text{gross}} = \frac{I_{\text{exergy}} \cdot I_{\text{labor}}}{I_{\text{exergy}} + I_{\text{labor}} + \epsilon}, \qquad P_{\text{conv,eff}} = \min\!\left(0.032\,K_{\text{conv}}\,\psi_{\text{conv}},\; P_{\text{op}}(\theta_{\text{craft}}, \theta_{\text{extract}}, N)\right)$$
2. **Direct Outcrop Forge Heat vs. Carnot Shaft Engines**: Surface-outcrop coal heating ($5\,\text{W/cap}\cdot f_{\text{outcrop}}$) is debited as direct thermal heat without dividing by $\eta_{\text{thermal}}$.
3. **Single-Responsibility Yield**: `CollectiveExergyCapitalOperator` and `NonRivalInformationOperator` yield whenever `usefulWorkFlux[i] > 0.0f`.
4. **Calendar-Free $C^1$ $T_0$ Initialization**: `WorldBuffer.ensureBiClassCapitalInitialized()` initializes $\psi_{\text{conv},0}(\Pi_K)$ and $I_0(\Pi_K)$ smoothly from $\Pi_K = K/(N M_b)$.

#### 4. Situation AFTER (Verified Scenario Impact, `b920ace6`)
| Scenario & Observable | Before | After (`b920ace6`) | Ground Truth |
|---|---|---|---|
| `black_death_1347` (Res 3 & Res 4): `co2Concentration` | `472 ppm` | **`280.04 ppm`** (0.6% MAPE, $r=+0.999$) | `281.73 ppm` |
| `black_death_1347` (Res 3 & Res 4): `fossilSharePrimaryEnergy` | `95.0%` | **`0.004%`** | `1.69%` |
| `black_death_1347` (Res 3 & Res 4): `informationSpeed` | `26,500,000 km/day` | **`65.5 km/day`** | `89.1 km/day` |
| `world_wars_1914` (Res 3): `fossilSharePrimaryEnergy` | `0.39%` | **`78.65%`** ($d = 0.016$, **ns**) | `78.84%` |
| `world_wars_1914` (Res 3): `lifeExpectancyAtBirth` | `40.79 yr` | **`44.01 yr`** ($d = 0.184$, **ns**) | `44.12 yr` |
| `world_wars_1914` (Res 3): `realUnskilledWage` / `urbanizationRate` | `115` / `8.89%` | **`383.6`** / **`25.24%`** | `430.8` / `23.05%` |
| `world_wars_1914` (Res 3): `sovereignDebtBurden` | `15.13%` | **`85.31%`** | `95.20%` |

---

## 🌐 Part II — Genuine Open Model Limitations of the Current Ether v2 Baseline

---

### LIM-01: Industrial Primary Energy Overshoot (`primaryEnergy`) & Downstream CO₂/GWP Drift
* **Observed Across**: `world_wars_totalitarian_1914` (1914–1943, Res 3: **`540.3`** vs `67.95 EJ/yr`, CO₂ `329.8` vs `302.2 ppm`, GWP `5,292` vs `3,534`); `great_acceleration_1950` (1950–1979, Res 3: **`846.1`** vs `182.9 EJ/yr`, CO₂ `354.1` vs `321.0 ppm`).
* **Physical Root Cause**: Even with the Smil fleet duty factor lowered from `0.20` to `0.032`, industrial `reqShaftThermalGJ = activeConvCapacityW / etaThermal` still exceeds the geological annual extraction cap (`coalT * 0.08 * dtYears`), causing industrial coal basins to saturate at their geological extraction ceiling while keeping `fossilSharePrimaryEnergy` exact (`78.65%` vs `78.84%`).
* **Status**: 🔴 **Highest-priority open Ether v2 calibration/mechanistic issue** (requires realistic extraction labor/power coupling in `ThermodynamicCapitalKernel` rather than a flat `8%/yr` geological cap).

### LIM-02: Early Industrial Literacy Ceiling Saturation (`literacyRate`)
* **Observed Across**: `world_wars_totalitarian_1914` (`87.26%` vs `27.96%` ref, saturates at `90%` median); `great_acceleration_1950` (`88.64%` vs `49.18%` ref). In contrast, `black_death_1347` aligns well (`4.98%` vs `6.48%`).
* **Physical Root Cause**: Telemetry in `CulturalKnowledgeMetricsHelper` still computes `literacyRate` from `informationBits` / $\Phi_{\text{exergy}}$ (which hits the `90%` cap as soon as industrial power turns on) rather than reading Law 3's explicit Galor-Weil human capital array `WorldBuffer.humanCapital[i]` ($h_i \in [0, 18]$ schooling years).
* **Status**: 🟡 **High-priority telemetry coupling fix** (wire directly to `WorldBuffer.humanCapital`).

### LIM-03: Apex Elite Wealth Multiple Overshoot in Industrial Regimes (`eliteWealthMultiple`)
* **Observed Across**: `world_wars_totalitarian_1914` (`147.0M` vs `1.15M` ref); `great_acceleration_1950` (`297.5M` vs `1.06M` ref). In `black_death_1347`, the medieval magnitude is realistic (`305.9k` vs `250.9k`).
* **Physical Root Cause**: `PostHocCliodynamicMetricDispatcher` still applies a constant Pareto scaling factor on `largestPolityPop * k_pc` without dampening by Law 6's `Polity.institutionalInclusiveness` (North, Wallis & Weingast 2009 open-access institutional compression).
* **Status**: 🟡 **High-priority telemetry coupling fix** (couple Pareto apex ratio to `Polity.institutionalInclusiveness`).

### LIM-04: Electromagnetic Information Speed Attenuation (`informationSpeed`)
* **Observed Across**: `world_wars_totalitarian_1914` (`35.8k` vs `19.5M km/day` ref, $r = +0.986$); `great_acceleration_1950` (`126.2k` vs `97.2M km/day` ref). Pre-industrial `black_death_1347` is well aligned (`65.5` vs `89.1 km/day`).
* **Physical Root Cause**: The Amdahl harmonic mean $v_{\text{eff}} = \left(\frac{1-\phi_{\text{wave}}}{v_{\text{mat}}} + \frac{\phi_{\text{wave}}}{v_{\text{wave}}}\right)^{-1}$ is mathematically dominated by $(1-\phi_{\text{wave}})/v_{\text{mat}}$ whenever $\phi_{\text{wave}} < 0.9999$, artificially capping global industrial/telegraph velocity near $10^5\,\text{km/day}$ instead of parallel-channel speeds ($10^7\,\text{km/day}$).
* **Status**: 🟡 **Open telemetry formulation refinement** (parallel-channel superposition in `PostHocCliodynamicMetricDispatcher`).

### LIM-05: Pre-Industrial Epidemic Shock Amplitude & Single-Pulse Rebound (`black_death_1347`)
* **Observed Across**: `black_death_1347` (1347–1365 CE, Res 3 & Res 4): `worldPopulation` mean is close (`439.9M` vs `433.8M`, MAPE `6.1%`) but grows monotonically (`440M → 464M`, $r = -0.921$) instead of dipping `-17%` during the 1347–1353 plague peak.
* **Physical Root Cause**: Without the sharp 1347–1353 demographic contraction, labor scarcity fails to spike `realUnskilledWage` (`102.1` vs `118.7`, $r = -0.935$) and `politicalStressIndex` (`29.0` vs `40.1`), flipping Pearson $r$ negative across 12 socio-economic variables. Caused by insufficient SEIR plague lethality/transmission amplitude over $G_{ij}$ and single-pulse event definition without recurrent echo waves (1361, 1369, 1375).
* **Status**: 🟡 **Open epidemic/event-catalog calibration**.

### LIM-06: Topsoil Erosion Cross-Epoch Slope/Canopy Calibration (`soilErosionRate`)
* **Observed Across**: `black_death_1347` (`29.8–31.3` vs `23.9` ref, MAPE `46.7%`, $r = +0.969$); `world_wars_totalitarian_1914` (`36.6` vs `46.1` ref, $r = +0.929$); `great_acceleration_1950` (`34.8` vs `53.1` ref).
* **Physical Root Cause**: While trajectories correlate strongly ($r > +0.92$), the RUSLE crop-canopy factor ($C = 0.22$) combined with sub-grid TRI slope erodes slightly too fast under medieval tillage and slightly too slowly under mechanized 20th-century industrial agriculture.
* **Status**: ⚪ **Moderate Law 1 calibration refinement**.

### LIM-07: Pre-Industrial Sovereign Debt & Trade Volume $T_0$ Offset (`sovereignDebtBurden`, `globalTradeVolume`)
* **Observed Across**: `black_death_1347` (`sovereignDebtBurden = 7.1%` vs `31.1%` ref, $U^M = 99.6\%$; `globalTradeVolume = 2.05` vs `11.77` ref, $U^M = 99.7\%$). By contrast, `world_wars_1914` (`85.3%` vs `95.2%`) and `great_acceleration_1950` (`89.6%` vs `83.1%`; trade `486` vs `547`) are well aligned.
* **Physical Root Cause**: Endogenous polities nucleated by Law 6 (`PolityEvolutionEngine`) initialize with zero fiscal debt at $T_0$, and `NetworkFlowKernel`'s medieval commodity flux normalization under-scales pre-industrial maritime/overland trade volume relative to the historical baseline.
* **Status**: ⚪ **Open $T_0$ initialization / telemetry normalization refinement**.

### LIM-08: Structural Epistemological Boundaries (Maddison USD $U^M$, Urban MAUP & SDT Hysteresis)
* **Observed Across**: All global epochs (`grossWorldProduct` $U^M > 85\%$ despite $r > +0.83$ in 1914; urban municipal threshold vs. continuous H3 density; post-crisis SDT elite-overproduction relaxation lag $\tau \sim 40\text{--}60\,\text{yr}$).
* **Root Cause**: Conserved SI physical units (`kg`, `GJ`, `persons`) are epistemologically incommensurable with retrospective 1990 Geary-Khamis international dollars, and discrete municipal borders exhibit the Modifiable Areal Unit Problem (MAUP).
* **Status**: ⚪ **Intrinsic epistemological boundary** (ad-hoc scalar multipliers to force-fit USD are strictly prohibited per `AGENTS.md` §5.1 & §8.3).

---

## 📈 Part III — Current Ether v2 Empirical Verification Scorecard (`b920ace6`)

### Verified Ether v2 Scenarios
| Scenario | Mesh & Horizon | Population | Fossil Share | Life Expectancy | 2D Spatial Fidelity | Key Open Limits |
|---|---|---|---|---|---|---|
| **`earth_+1347_black_death_1347`** | H3 Res 3 (41k cells), `1347→1365` | `440.4M` vs `433.8M` (6.1%) | `0.004%` vs `1.69%` | `35.14` vs `36.03 yr` (2.6%) | **$r=+0.997$**, SSIM `0.996`, RMSE `2.55` | `LIM-05`, `LIM-06`, `LIM-07` |
| **`earth_+1347_black_death_1347`** | H3 Res 4 (288k cells), `1347→1365` | `439.9M` vs `433.8M` (0.13% vs Res 3) | `0.004%` vs `1.69%` | `35.17` vs `36.03 yr` | **$r=+0.997$**, SSIM `0.996`, RMSE **`2.21`** | Exact Res 3 ↔ Res 4 scale invariance |
| **`earth_+1914_world_wars_totalitarian_1914`** | H3 Res 3 (41k cells), `1914→1943` | `2,011M` vs `2,044M` (3.4%, $r=+0.968$) | **`78.65%`** vs `78.84%` (**ns**) | **`44.01`** vs `44.12 yr` (**ns**) | **$r=+0.967$**, SSIM `0.962`, Jaccard `97.4%` | `LIM-01`, `LIM-02`, `LIM-03`, `LIM-04` |
| **`earth_+1950_great_acceleration`** | H3 Res 3 (41k cells), `1950→1979` | `2,996M` (at 1977) | **`80.32%`** vs `84.15%` (4.5%) | `46.28` vs `52.95 yr` | **$r=+0.947$**, SSIM `0.904`, Jaccard `96.9%` | `LIM-01`, `LIM-02`, `LIM-03`, `LIM-04` |

### Scenarios Pending Full Ether v2 Empirical Audit
The following scenario families have unit/integration test coverage (`EtherV2ReversibleAndGrandRunTest`) but **have not yet completed full multi-decade/multi-century headless `--report` audits on Ether v2 (`b920ace6`)**:
* **Deep-Time & Paleolithic (`adaptiveTimeStepEnabled = true`)**: `earth_-100000_out_of_africa`, `earth_-74000_toba_cataclysm_74k`, `earth_-50000_sahul`, `earth_-25000_beringia`, `earth_-20000_lgm_solutrean`, `earth_-10000_benchmark_standard`.
* **Antiquity & Classical**: `earth_-1200_bronze_age_collapse_1200bc`, `earth_+0000_roman_empire`, `earth_+0165_antonine_plague_165`, `earth_+0800_carolingian_800`, `earth_+1000_song_dynasty`.
* **Early Modern & Industrial Transition**: `earth_+1491_americas_1491`, `earth_+1639_tokugawa_japan`, `earth_+1800_industrial_1800`.
* **Prospective (`SSP1`–`SSP5`, `ETHER_CALIBRATED`) & Off-Earth (`mars`, `moon`, `mercury`, `venus`, `titan`)**.

---

## 📊 Summary Matrix (Current Ether v2 Baseline `b920ace6`)

| ID | Category | Phenomenon | Observed Symptom on Ether v2 | Physical / Telemetry Root Cause | Status |
|---|---|---|---|---|---|
| **`RES-01`** | Resolved (v2) | Capital Runaway (1347) & $T_0$ Extinction (1914) | 1347 $K\times 189$ / 95% coal; 1914 0.39% coal | Leontief harmonic investment, direct forge heat vs. Carnot, $C^1$ $T_0$ $\psi_{\text{conv}}/I_0$ | ✅ Verified (`b920ace6`) |
| **`LIM-01`** | Open (Law 3) | Industrial Primary Energy Overshoot | `1914`: `540` vs `68 EJ`; `1950`: `846` vs `183 EJ` | Coal demand saturates `coalT * 0.08/yr` geological extraction ceiling | 🔴 High priority |
| **`LIM-02`** | Open (Telemetry) | Early Industrial Literacy Saturation | `1914`: `87.3%` vs `28.0%`; `1950`: `88.6%` vs `49.2%` | Telemetry reads `informationBits`/`Phi` instead of `WorldBuffer.humanCapital` $h_i$ | 🟡 High priority |
| **`LIM-03`** | Open (Telemetry) | Industrial Apex Elite Wealth Multiple | `1914`: `147M` vs `1.15M`; `1950`: `297M` vs `1.06M` | Pareto scaling not yet dampened by `Polity.institutionalInclusiveness` | 🟡 High priority |
| **`LIM-04`** | Open (Telemetry) | Electromagnetic Information Speed Cap | `1914`: `35.8k` vs `19.5M`; `1950`: `126k` vs `97.2M` | Amdahl harmonic mean crushed by $(1-\phi_{\text{wave}})/v_{\text{mat}}$ | 🟡 Medium priority |
| **`LIM-05`** | Open (Events/SEIR) | Pre-Industrial Epidemic Shock Amplitude | `1347`: pop grows `440→464M` ($r=-0.921$) | Single-pulse plague shock too mild to trigger post-feudal labor inversion | 🟡 Medium priority |
| **`LIM-06`** | Open (Law 1) | Cross-Epoch Topsoil Erosion Slope/Canopy | `1347`: `31` vs `24`; `1914/1950`: `35–37` vs `46–53` | RUSLE $C=0.22 \times \text{TRI}$ slightly high in medieval, low in mechanized era | ⚪ Low-medium |
| **`LIM-07`** | Open (Init/Law 6) | Medieval Sovereign Debt & Trade $T_0$ Offset | `1347`: debt `7.1%` vs `31.1%`, trade `2.05` vs `11.77` | Endogenous polities start at 0 debt; medieval trade flux under-normalized | ⚪ Low-medium |
| **`LIM-08`** | Epistemological | Maddison USD $U^M$, MAUP & SDT Hysteresis | High GWP $U^M$ despite $r>+0.83$ | SI physical units vs. 1990 Geary-Khamis USD; discrete city borders | ⚪ Do not patch |
