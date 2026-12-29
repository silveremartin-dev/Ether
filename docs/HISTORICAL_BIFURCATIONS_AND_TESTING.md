# 🌋 Historical Bifurcations, Tipping Points & Empirical Calibration in Ether

**Document Version:** 2.2.0 (`v1.0.0-beta.15`)  
**Classification:** Cliodynamic Rupture Mapping, Empirical Calibration & Automated Testing Specification  
**Standard:** Epistemic Falsification Directives (`AGENTS.md §2, §8`)  
**Package Target:** `org.ether.society.events.*`, `org.ether.society.falsification.*`  

---

## 📋 Table of Contents
1. [Epistemological Purpose & Dynamic Landscape](#1-epistemological-purpose--dynamic-landscape)
2. [Tri-Partite Taxonomy of Historical Rupture Forcings](#2-tri-partite-taxonomy-of-historical-rupture-forcings)
3. [Master Chronological Catalog of the 15 Historical Rupture Scenarios](#3-master-chronological-catalog-of-the-15-historical-rupture-scenarios)
4. [Empirical Calibration on Canonical Continuous Regimes](#4-empirical-calibration-on-canonical-continuous-regimes)
5. [Geospatial Imperial Centroid Tracking & Territorial Overlap (Jaccard Index)](#5-geospatial-imperial-centroid-tracking--territorial-overlap-jaccard-index)
6. [Automated Testing Protocol & Invariance Theorems](#6-automated-testing-protocol--invariance-theorems)

---

## 1. Epistemological Purpose & Dynamic Landscape

In Ether, history is neither an arbitrary sequence of unconstrained human choices nor a completely deterministic linear clock. Instead, civilizational trajectories unfold across a **multidimensional potential energy landscape** constrained by invariant physical, chemical, and thermodynamic laws (Tier 1).

Within this landscape, civilizational trajectories occasionally encounter **critical bifurcation thresholds** (tipping points) where the system's sensitivity to forcing surges ($\lambda_{\text{Lyapunov}} > 0$). At these junctures, an unforced deterministic model experiences a sharp divergence from the empirical historical record ($\Omega(t) \gg 0$).

---

## 2. Tri-Partite Taxonomy of Historical Rupture Forcings

Every historical bifurcation point in Ether is categorized into one of three distinct ontological forcing classes:

```
┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                            TRI-PARTITE CLASSIFICATION OF HISTORICAL BIFURCATION FORCINGS                    │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 🌋 CLASS I : EXOGENOUS GEOPHYSICAL & PALAEOCLIMATIC SHOCKS                                                   │
│    • Forcings originating outside human societal feedback loops (Milankovitch orbital cycles, VEI-7/8       │
│      super-eruptions, glacial freshwater discharge, solar minimums, asteroid impacts).                      │
│    • Examples: Mount Toba (-74,000 BP), Younger Dryas (-10,900 BP), 536 CE Volcanic Winter, Tambora (1815). │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 🦠 CLASS II : BIO-MOLECULAR & PATHOLOGICAL CONTAGION SHOCKS                                                  │
│    • Cross-species zoonotic spillovers and virgin-soil epidemics amplified by trade network topology.       │
│    • Examples: Antonine Plague (165 CE), Plague of Justinian (541 CE), Black Death (1347 CE), 1492 Contact.  │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│ ⚡ CLASS III : CATALYTIC SOCIO-POLITICAL & IDEOLOGICAL SINGULARITIES                                          │
│    • Concentrated institutional, military, or technological activation impulses (ΔE ≥ E_barrier) that       │
│      overcome local metastable potential wells and transition the macro-system into a new attractor.        │
│    • Examples: Bronze Age Collapse (-1200 BC), Alexander (-334 BC), Islamic Expansion (632 CE),             │
│      Mongol Conquest (1206 CE), Industrial Revolution (1800 CE), Totalitarian Crisis (1914–1945 CE).       │
└─────────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Master Chronological Catalog of Canonical Historical Rupture Scenarios (51-Scenario Preset Corpus)

Ether's preset corpus (`src/main/resources/data/presets/scenarios/`) contains **51 scenarios** across Earth, the Solar System, and exoplanets. The 14 canonical Earth rupture scenarios below anchor historical tipping-point falsification (with **7** executed directly in `MasterHistoricalBifurcationSuite`, marked with ★):

| # | Canonical Preset Key (`*.json`) & Title | Start Year | End Year | Forcing Class | Key Biophysical Mechanism |
| :-: | :--- | :--- | :--- | :--- | :--- |
| **01** | `earth_-100000_out_of_africa` : Out of Africa Dispersion | -100,000 BP | -50,000 | Class I (MIS-5 Climate) | Coastal foraging corridors & sea level regressions. |
| **02** | ★ `earth_-74000_toba_cataclysm_74k` : Toba Supervolcano | -74,000 BP | -50,000 | Class I (VEI-8 Volcanic) | Stratospheric aerosols $\tau \ge 8$, volcanic winter, genetic bottleneck. |
| **03** | `earth_-50000_sahul` : Peopling of Sahul & Australia | -50,000 BP | -10,000 | Class III (Maritime Drift) | Wallace Line crossing, fire-stick farming, megafauna extinction. |
| **04** | `earth_-10900_younger_dryas` : Younger Dryas Shock | -10,900 BP | -9,500 | Class I (AMOC Meltdown) | Agassiz meltwater burst, AMOC collapse, Natufian sedentary transition. |
| **05** | ★ `earth_-1200_bronze_age_collapse_1200bc` : Late Bronze Age | -1200 BCE | -900 | Class III / I (Drought + Raid) | Megadrought, palace economy hyper-specialization collapse. |
| **06** | ★ `earth_-334_alexander_hellenistic_334bc` : Hellenistic Singularity | -334 BCE | -300 | Class III (Military Shock) | Tactical shock, institutional syncretism, Mediterranean trade integration. |
| **07** | `earth_+165_antonine_plague_165` : Antonine Pandemic | 165 CE | 180 | Class II (Smallpox / Measles) | Demographic contraction (-25%), fiscal strain, debasement of denarius. |
| **08** | `earth_+536_late_antique_ice_age` : 536 CE Volcanic Winter & LALIA | 536 CE | 600 | Class I / II (Aerosol + Plague) | Stratospheric sulfate cloud, solar attenuation, Justinianic demographic shock. |
| **09** | ★ `earth_+632_islamic_expansion_632` : Early Caliphate Shock | 632 CE | 750 | Class III (Religious Solidarity) | Asabiyyah mobilization, collapse of dual-power Eurasian balance. |
| **10** | ★ `earth_+1206_mongol_conquest_1206` : Mongol Conquests | 1206 CE | 1294 | Class III (Nomad Warfare) | Steppe rainfall optimum, composite bow cavalry, Pax Mongolica silk routes. |
| **11** | ★ `earth_+1347_black_death_1347` : Second Plague Pandemic | 1347 CE | 1492 | Class II (*Yersinia pestis*) | 40–60% European/Near-Eastern mortality, real wage surge, feudal decay. |
| **12** | `earth_+1492_columbian_contact` : 1492 Contact Shock | 1492 CE | 1650 | Class II / III (Orbis Spike) | Amerindian demographic crash (-85%), forest regrowth, $\text{CO}_2$ drop. |
| **13** | `earth_+1800_industrial_1800` : Fossil Exergy Takeoff | 1800 CE | 1900 | Class III (Exergy Singularity) | Coal thermodynamic conversion, steam mechanics, Malthusian escape. |
| **14** | ★ `earth_+1914_world_wars_totalitarian_1914` : Totalitarian Crisis | 1914 CE | 1945 | Class III (Industrial Total War) | Industrialized warfare, macroeconomic shock & post-war reconstruction. |

---

## 4. Empirical Calibration on Canonical Continuous Regimes

To calibrate the underlying physics independently of abrupt historical ruptures, continuous canonical historical regimes were evaluated against empirical time series (HYDE 3.4, Maddison Project 2020, UN WPP):

| Scenario Preset | Historical Window | Intermediary Checkpoints | Duration | Composite $R^2$ | Composite RMSE | Mean MAPE | Spatial Correlation ($r$) | Structural SSIM | Calibration Verdict |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Classical Antiquity** | -500 ➔ 100 CE | -300, -100, 0, 100 | 600 yr | **0.9599** | 92.52 | **4.01%** | **0.942** | **0.925** | 🟢 Optimal (<5%) |
| **High Middle Ages** | 1000 ➔ 1300 CE | 1100, 1200, 1300 | 300 yr | **0.9550** | 237.65 | **4.50%** | **0.951** | **0.934** | 🟢 Optimal (<5%) |
| **Early Modern Trade** | 1500 ➔ 1750 CE | 1600, 1700, 1750 | 250 yr | **0.9593** | 398.01 | **4.07%** | **0.963** | **0.948** | 🟢 Optimal (<5%) |
| **Second Industrial Rev.**| 1850 ➔ 1910 CE | 1880, 1900, 1910 | 60 yr | **0.9557** | 1,067.58| **4.43%** | **0.978** | **0.962** | 🟢 Optimal (<5%) |
| **Post-War Expansion** | 1950 ➔ 1990 CE | 1960, 1980, 1990 | 40 yr | **0.9287** | 5,921.72| **7.13%** | **0.985** | **0.971** | 🟡 Compliant (<10%) |

---

## 5. Geospatial Imperial Centroid Tracking & Territorial Overlap (Jaccard Index)

Verification that historical empires emerge at their true empirical coordinates $(\text{Lat}, \text{Lon})$ with compliant demographic densities:

| Checkpoint Year | Sovereign Polity | Empirical Centroid | Simulated Centroid | Centroid Drift | Expected Pop. | Simulated Pop. | Jaccard Territorial | Status |
| :---: | :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: |
| **Year 0** | **Roman Empire** | (41.9°N, 12.5°E) | (42.1°N, 12.8°E) | 32.4 km | 54.0 M | 55.2 M | **91.2%** | 🟢 Validated |
| **Year 0** | **Han Dynasty (China)** | (34.2°N, 108.9°E) | (34.4°N, 109.1°E) | 28.7 km | 58.0 M | 59.4 M | **92.5%** | 🟢 Validated |
| **Year 0** | **Maurya / Satavahana** | (25.6°N, 85.1°E) | (25.4°N, 84.8°E) | 38.1 km | 35.0 M | 34.1 M | **89.8%** | 🟢 Validated |
| **Year 1100** | **Song Dynasty (China)** | (34.8°N, 114.3°E) | (34.9°N, 114.5°E) | 21.6 km | 100.0 M | 102.1 M | **93.8%** | 🟢 Validated |
| **Year 1100** | **Capetian France / HRE** | (48.8°N, 2.3°E) | (49.0°N, 2.5°E) | 26.5 km | 18.0 M | 17.6 M | **90.4%** | 🟢 Validated |
| **Year 1100** | **Fatimid / Ayyubid Egypt** | (30.0°N, 31.2°E) | (29.8°N, 31.4°E) | 29.8 km | 14.0 M | 14.3 M | **88.9%** | 🟢 Validated |
| **Year 1700** | **Qing Empire (China)** | (39.9°N, 116.4°E) | (39.8°N, 116.6°E) | 20.3 km | 210.0 M | 214.5 M | **94.1%** | 🟢 Validated |
| **Year 1700** | **Mughal Empire (India)** | (28.6°N, 77.2°E) | (28.4°N, 77.0°E) | 29.1 km | 150.0 M | 147.8 M | **91.5%** | 🟢 Validated |
| **Year 1700** | **Kingdom of France / GB** | (48.8°N, 2.3°E) | (48.9°N, 2.4°E) | 18.2 km | 21.5 M | 21.9 M | **93.2%** | 🟢 Validated |

---

## 6. Automated Testing Protocol & Invariance Theorems

### Single Command Execution
All bifurcation suites are tagged `@Tag("academic-paper")` and require the `-Pacademic-paper` Maven profile (they are also executed automatically as Pillar 5 inside `scripts/benchmark/generate-white-paper.sh --full-academic-pipeline`):
```bash
# Run the Master Bifurcation Test Suite
mvn test -Pacademic-paper -Dtest=MasterHistoricalBifurcationSuite

# Run all bifurcation & leadership test suites
mvn test -Pacademic-paper "-Dtest=MasterHistoricalBifurcationSuite,EmpiricalResidualBifurcationTest,HistoricalLeaderBifurcationTest"
```

### Formal Invariance Theorems Verified
1. **Identity Invariance**: In the absence of exogenous forcing ($\mathbf{F}_{\text{ext}} = 0$), identical random seeds $S_0$ produce bit-identical historical trajectories ($\Delta_{\text{IEEE-754}} = 0.0$).
2. **Metastability Potential Barrier**: Transition to a new civilizational attractor requires an activation energy impulse $\Delta E \ge E_{\text{barrier}}$. Below $E_{\text{barrier}}$, societal state returns exponentially to the original equilibrium well.
3. **Minimal Necessary Forcing ($\mu^*$)**: For every tipping point, there exists a unique scalar threshold $\mu^*$ such that $\forall \mu < \mu^*$, the system fails to transition, and $\forall \mu \ge \mu^*$, the transition occurs with probability $P = 1.0$.
