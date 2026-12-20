# Ether v2 — Direct Physical Telemetry & Observables Specification

> **Zero Proxy Telemetry Standard (`AGENTS.md` §5 & §8)**  
> Every one of the 29 canonical historical observables and 7 Grand Run diagnostics is measured directly from conserved physical stocks, fluxes, and endogenous `Polity` state in `WorldBuffer` v2 — eliminating 1D $\Phi_{\text{exergy}}$ proxy drift.

---

## 1. Canonical 29 Historical Benchmark Observables

| # | Canonical Key | SI / Benchmark Unit | Direct Physical Source in Ether v2 |
|---|---|---|---|
| 1 | `worldPopulation` | individuals | $\sum_i N_i$ (`WorldBuffer.humanPopulation`) |
| 2 | `grossWorldProduct` | GJ useful work / G$ eq. | $\sum_i U_i$ (`usefulWorkFlux`, Ayres-Warr theorem) + $\theta_{\text{craft}}$ output |
| 3 | `primaryEnergy` | $\text{EJ/yr}$ | $\sum_i (E_{\text{food}} + E_{\text{fire}} + E_{\text{wind}} + E_{\text{solar}}) / 10^9$ |
| 4 | `urbanizationRate` | $\%$ | Population share in cells with $\theta_{\text{craft}} + \theta_{\text{coord}} > 0.50$ and urban density |
| 5 | `co2Concentration` | $\text{ppm}$ | Dynamic `WorldBuffer.globalCo2Ppm` (orbital EPICA + anthropogenic fossil balance) |
| 6 | `literacyRate` | $\%$ | Direct population-weighted function of `humanCapital` $h_i$ & `informationBitsLog` |
| 7 | `currencyDebasement` | $\%$ purity | Direct bullion fineness from active `Polity` fiscal stress & `metalExtractionFlux` (`0%` pre-state) |
| 8 | `eliteOverproductionIndex` | dimensionless | Population-weighted `Polity.eliteOverproduction` (`0.0` when stateless) |
| 9 | `realUnskilledWage` | index ($100 = 1$ basket) | Population-weighted `WorldBuffer.realWageBasket * 100` (Allen welfare ratio) |
| 10 | `politicalStressIndex` | $[0, 100]$ | Direct aggregation of `Polity.politicalInstability * 100` |
| 11 | `asabiyyahSocialCohesion` | $[0, 1]$ | Population-weighted `Polity.asabiyyah` |
| 12 | `sociopoliticalInstability` | $[0, 100]$ | Direct SDT stress from active `Polity` fiscal/elite/cohesion state |
| 13 | `giniInequality` | $[0, 1]$ | Spatial & social Gini across `WorldBuffer.giniIndex` |
| 14 | `inequalityExtractionRatio` | $\%$ | Milanovic IER directly from Gini, mean real wage, and subsistence floor |
| 15 | `eliteWealthMultiple` | multiple | Apex wealth ratio modulated by `Polity.institutionalInclusiveness` (NWW/Acemoglu) |
| 16 | `sovereignDebtBurden` | $\%$ GWP | $\sum_p \text{Polity.sovereignDebtGJ} / \sum_i U_i$ (`0%` when stateless) |
| 17 | `globalTradeVolume` | index | $\sum_i \text{commercialFluxVolume}_i$ along anisotropic $G_{ij}$ |
| 18 | `temperatureAnomaly` | $^\circ\text{C}$ | Area-weighted mean `temperature[i] - baselineTemperature[i]` |
| 19 | `soilErosionRate` | $\%$ loss | Direct `soilOrganicCarbon` / `soilDepth` deficit vs. pedogenic baseline |
| 20 | `agriculturalEroei` | ratio | Population-weighted `WorldBuffer.netEroi` (Hall 2014) |
| 21 | `deforestationRate` | $\%$ remaining | $\sum_i \text{biomassNatural}_i / \sum_i \text{baselineBiomassNatural}_i$ |
| 22 | `informationSpeed` | $\text{km/day}$ | Physical speed of dominant transport/communication medium from $\psi_{\text{conv}}$ & $K_{\text{conv}}$ |
| 23 | `megafaunaIndex` | index | Wild terrestrial herbivore biomass proxy from `biomassNatural` |
| 24 | `milankovitchInsolation` | $\text{W/m}^2$ | `PaleoForcing100KyrService.sample(year).insolation65NWm2()` |
| 25 | `zeroContainmentScore` | $[0.04, 1.0]$ | Intercontinental biogeographical isolation from anisotropic ocean conductance $G_{ij}$ |
| 26 | `lifeExpectancyAtBirth` | $\text{yr}$ | Population-weighted abridged life-table $e_0$ (`WorldBuffer.lifespan`) |
| 27 | `metalSmeltingPerCapita` | $\text{kg/cap/yr}$ | $\sum_i \text{metalExtractionFlux}_i \cdot 1000 / N_{\text{tot}}$ |
| 28 | `fossilSharePrimaryEnergy` | $\%$ | $\sum_i \text{fossilEnergyFlux}_i / \text{primaryEnergy}$ |
| 29 | `shippingFreightCostIndex` | index | Inverse of mean maritime/rail conductance $G_{ij}$ and $\psi_{\text{conv}}$ efficiency |

---

## 2. Native Ether v2 Grand-Run Diagnostics

1. **Global Activity Allocation Simplex**: population-weighted $(\bar{\theta}_{\text{forage}}, \bar{\theta}_{\text{pastoral}}, \bar{\theta}_{\text{agri}}, \bar{\theta}_{\text{extract}}, \bar{\theta}_{\text{craft}}, \bar{\theta}_{\text{coord}})$.
2. **Chaisson Free Energy Rate Density** $\Phi_m = P_{\text{tot}} / (N M_b + K_{\text{struct}} + K_{\text{conv}})$ [$\text{W/kg}$].
3. **Irreversible Entropy Production** $\dot{S}_{\text{irr}} = \sum_i \dot{S}_{\text{irr},i}$ [$\text{W/K}$].
4. **Converter Fleet Power-to-Mass Density** $\bar{\psi}_{\text{conv}}$ [$\text{W/kg}$] (tracks somatic $\to$ sail/mill $\to$ steam $\to$ aviation $>200\,\text{W/kg}$ $\to$ orbital $>5\,000\,\text{W/kg}$).
5. **Active Sovereign Polity Count & Mean Institutional Inclusiveness** (tracks endogenous genesis from `0` at $-100\,000\,\text{BP}$).
6. **Global Eustatic Sea Level** `dynamicSeaLevelM` [$\text{m}$] & **Background Climatic Volatility** $\sigma_{\text{clim}}(t)$.
7. **Mean Adult Human Capital** $\bar{h}$ [$\text{yr}$] (Galor & Weil 2000) & **Mean Log-Information Stock** $\bar{L}_I = \overline{\ln(1 + I_i / I_0)}$ [$\text{nats}$] (`WorldBuffer.informationBitsLog`).

---

## 3. Continuous Tick-by-Tick Telemetry, Custom Equations & Automated Reporting Pipeline

### 3.1 Always-On Lossless Tick-by-Tick Stream (`FullTelemetryStreamWriter`)
Spatial world snapshots (`snapshot_tick_*.bin.gz`) are governed by `SnapshotPolicy` (e.g., adaptive stride or 100-snapshot cap) to keep disk footprints bounded on multi-millennial or high-resolution runs. **Scalar telemetry is strictly decoupled from spatial snapshot cadence**:
- `FullTelemetryStreamWriter` writes an always-on gzip-compressed stream (`telemetry_full.csv.gz`) on **every single simulation tick**, regardless of whether the time step is fixed or dynamically quantized by `AdaptiveTimeStepController`.
- Each row is timestamped with exact calendar coordinates `(tick, year, month, day, dtDays)` followed by all canonical observables, native diagnostics, and any user-defined custom equations registered through the GUI Equation Editor (`CustomEquationRegistry`).
- Because gzipped scalar rows occupy only $\sim 150\text{–}300\text{ bytes/tick}$, even a $10\,000$-tick run requires $< 3\text{ MB}$ while preserving full temporal resolution across acute epidemic or cataclysmic zoom-in phases ($\Delta t = 1\text{ day}$).
- On simulation save (`SimulationPersistenceService`), `telemetry_full.csv.gz` is copied directly into `saves/<saveId>/` alongside pre-encoded binary snapshots (`WorldBufferWireCodec`) without re-inflating historical snapshots.

### 3.2 Automated Report & Evolution Chart Generation (`TelemetryEvolutionChartGenerator`)
- **Default Headless Report Generation**: `HeadlessRunner` generates `report.md` and multi-panel vector/raster evolution charts (`report_evolution.svg` / `.png`) by default at the end of every run (`--no-report` to opt out), saving them directly inside `saves/<saveId>/`.
- **Single-Scenario & Multi-Scenario Analytics in GUI**: `ComparativeAnalyticsPanel` renders a standalone single-scenario summary report (`GroundTruthAuditGenerator.generateSingleScenarioReport`) when one run is selected, and a multi-scenario comparative report with `H3 Res` and spatial-scope metadata when two or more runs are selected.
- **Physical Flux Aggregation (Zero 0D Proxy Fallback)**: `globalTradeVolume`, `metalSmeltingPerCapita`, and `sovereignDebtBurden` are aggregated directly from `WorldBuffer.commercialFluxVolume`, `WorldBuffer.metalExtractionFlux`, and `Polity.sovereignDebtGJ` in `TelemetryEvaluationContext` / `TelemetryDagNodeHelper`, eliminating 0D $\Phi_{\text{exergy}}$ level-bias artifacts ($U^M > 95\%$).
