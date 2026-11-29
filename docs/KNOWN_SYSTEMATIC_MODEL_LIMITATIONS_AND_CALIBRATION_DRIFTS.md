# 🏛️ Catalog of Known Systematic Model Limitations & Structural Calibration Drifts

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8.3 — Tri-Pronged Calibration & Bug-Fixing Protocol (Zero Overfitting)*  
> *Companion Documents: `docs/SIMULATION_EQUATIONS_AND_VARIABLES.md` (Canonical Literature Baseline) & `docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md` (Mesh Closures & Structural Exceptions)*  
> *Scope: Authoritative repository of documented, genuine, systematic calibration limits and macro-discrepancies that are NOT code bugs and that MUST NOT be patched with ad-hoc curve fitting, polynomial shims, or epoch-gated conditional branching.*

---

## 🎯 1. Epistemic Constitution & The Anti-Overfitting Imperative

In computational cliodynamics and planetary Earth-system simulation, a fundamental tension exists between **structural scientific validity** and **superficial empirical goodness-of-fit**:

$$\text{Goodness-of-Fit} \ne \text{Explanatory Truth}$$

As mandated by **`AGENTS.md` §8.3**, Ether strictly enforces a **Tri-Pronged Calibration & Bug-Fixing Protocol**:

1. **Category A (Algorithmic & Dimensional Bugs — Mandatory Code Fix)**:
   * Unit mismatches (e.g., mixing $\text{kg}$ and $\text{t}$, $\text{MJ}$ and $\text{GJ}$, $\text{MW}$ and $\text{GJ/yr}$).
   * Transcription errors from published literature formulas.
   * Numerical integration $\Delta t$ scaling errors ($d x / dt \ne \Delta x$).
   * Non-conservation of mass or energy ($E \ne \text{const}$, mass created *ex nihilo*).
   * Java-Rust numerical divergence across SIMD/scalar kernels.
   * *Resolution*: Immediate, direct bug fix in the offending engine or kernel, backed by unit tests.

2. **Category B (Universally Invariant Physical Calibrations — Registered in Registry)**:
   * Hard natural-science constants (Planck $h$, Boltzmann $k_B$, Stefan-Boltzmann $\sigma$, ideal gas $R$) are **strictly non-tunable**.
   * Macroscopic closure constants or under-specified sociological parameters may be calibrated **only if** they hold invariant across **all epochs, scenarios, and continents** (e.g., validated out-of-sample on Pre-Columbian Americas, Sub-Saharan Africa, and multi-century free runs).
   * *Resolution*: Documented in `docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md` with explicit physical justification, published literature baseline, and empirical grounding.

3. **Category C (Structural Epistemic Limitations & Discrepancies — Strictly Forbidden from Curve-Fitting)**:
   * Real, persistent deviations between model trajectories and historical retrospective datasets (HYDE 3.4, Maddison Project, Seshat, EPICA, FAO) arising from:
     * Spatial discretization on macroscopic Uber H3 hexagonal cells ($\text{Res } 4 \approx 1\,770\,\text{km}^2$, $\text{Res } 6 \approx 36\,\text{km}^2$).
     * Temporal integration intervals ($\Delta t \approx 30.44\,\text{days}$ or weekly) filtering sub-step micro-transients.
     * Inherent retrospective reconstruction uncertainties in historical datasets ($\pm 25\%$ to $\pm 50\%$ in antiquity and medieval periods).
     * Ontological divergence between continuous biophysical thermodynamic state variables ($p$, $k_{\text{pc}}$, $E$, $V$) and retrospective monetary/proxy indices (Geary-Khamis dollars, composite survey baskets).
   * **The Anti-Overfitting Invariant**: It is **strictly forbidden** to introduce polynomial patches, multi-stage sigmoids, or epoch-gated tweaks (`if (year > 1850)`, `if (tech < 1.25)`) to artificially force simulated trajectories through noisy historical data.

This catalog constitutes the **authoritative register of Category C structural limitations**. Each entry documents the empirical phenomenon, its physical and computational root cause, why it is not a bug, and why patching it artificially would violate scientific integrity.

---

## 🔬 2. Continuous Multi-Millennial Uncertainty Envelope ($\tau(t)$)

Simulation discrepancies documented in this catalog are formally evaluated against the continuous $C^1$-differentiable temporal uncertainty envelope defined in `AGENTS.md` §8.3:

$$\tau(t) = \tau_{\text{mod}} + \frac{\tau_{\text{paleo}} - \tau_{\text{mod}}}{1 + \exp\!\left(\dfrac{t - 1200}{300}\right)}$$

$$\tau_{\text{paleo}} = 50.0\%, \qquad \tau_{\text{mod}} = 5.0\%$$

* **For $t \ll 1200\,\text{CE}$ (Pleistocene, Antiquity, Early Medieval)**: $\tau(t) \to 50.0\%$. Discrepancies up to $\pm 50\%$ relative to HYDE 3.4 or Maddison estimates are epistemically valid given the deep uncertainty of retrospective historical demographics (e.g., Roman Empire population estimates range in literature from 45 million to 120 million).
* **For $t \gg 1500\,\text{CE}$ (Early Modern, Industrial, Contemporary)**: $\tau(t) \to 5.0\%$. Systematic drifts must remain tightly bounded by instrumental and census observations.
* **Transition Horizon ($1200 - 1500\,\text{CE}$)**: Smooth $C^1$ logistic transition representing the emergence of state fiscal registers, parish records, and global navigation logs.

---

## 📑 3. Exhaustive Registry of Known Systematic Model Limitations

---

### LIM-01: Polity Sociopolitical Instability Ratchet (War Stress vs. Peaceful Relaxation Asymmetry)

* **Impacted Observables**: `sociopoliticalInstability`, `stateCapacity`, `asabiyyah`, `currencyDebasement`, `sovereignDebtBurden`
* **Governing Engines**: `StructuralDemographicTurchinEngine.java`, `StateCapacityFiscalExtractionEngine.java`, `IbnKhaldunAsabiyyahEngine.java`, `SovereignDebtDefaultEngine.java`
* **Empirical Datasets**: Seshat Databank (Turchin et al. 2018); Maddison Project 2020 fiscal series; Tilly (1990) *Coercion, Capital, and European States*.

#### 1. Empirical Constat
During multi-decadal simulation runs involving sustained geopolitical conflict or severe ecological/epidemic shocks (e.g., Antonine Plague 165–185 CE, Black Death 1347–1367 CE, Song Dynasty border wars 1000–1020 CE), `sociopoliticalInstability` increases rapidly during crisis phases ($\Delta I > +0.35$). However, when military active hostiles cease, instability relaxes at a much slower exponential rate ($\tau_{\text{relax}} \sim 40\text{--}60\,\text{years}$). In scenarios of 20 to 50 years, this produces a net upward "ratchet" in sociopolitical instability and persistent sovereign debt burden, leading to an apparent systematic over-estimation of fiscal distress relative to stylized historical textbook narratives of prompt postwar recovery.

#### 2. Physical & Cliodynamic Root Cause
In Turchin's Structural Demographic Theory (SDT) and Domar-Bohn sovereign debt dynamics:
$$\frac{dI}{dt} = a \cdot W_{\text{stress}} + b \cdot \frac{E_{\text{comp}}}{E_0} - \frac{I - I_{\text{base}}}{\tau_{\text{relax}}}$$
$$\frac{dD}{dt} = (r - g) D + G_{\text{war}} - T_{\text{fiscal}}$$

1. **Elite Overproduction & Fiscal Drag Inelasticity**: Elite cohorts generated during military expansion or bureaucratic mobilization do not dissolve when peace arrives; their competition for state offices ($E_{\text{comp}}$) persists for at least one demographic generation ($\sim 25\text{--}30\,\text{years}$).
2. **Asymmetry of Trust Dissolution vs. Reconstruction**: Sociopolitical trust, elite consensus, and Ibn Khaldunian *asabiyyah* are destroyed orders of magnitude faster by civil strife and debasement than they can be reconstituted through peaceful institution-building.
3. **Bohn Fiscal Feedback**: Debt servicing costs $(r - g) D$ outpace primary tax collection in post-crisis contractions, preventing instantaneous return to pre-war equilibrium.

#### 3. Why It Is NOT an Algorithmic Bug
The mathematical implementation is completely faithful to published SDT differential equations (Turchin 2003, 2013; Bohn 1998). The debt-to-GDP and instability equations conserve capital and currency stocks without leaking values. The observed persistent elevation is an emergent structural property of coupled institutional-demographic dynamics.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Artificially forcing instability to zero upon peace treaties (`if (!atWar) instability *= 0.5`) would violate the foundational cliodynamic tenet that institutional breakdown is hysteretic and path-dependent. Real historical polities (e.g., Third-Century Roman Empire, late Ming Dynasty, post-WWI Europe) frequently failed to recover fiscal and social stability after prolonged mobilization.

---

### LIM-02: Endogenous Exergy-Capital Thermodynamic Acceleration Threshold ($\Phi_{\text{exergy}} \ge 1.45$)

* **Impacted Observables**: `fossilSharePrimaryEnergy`, `informationSpeed`, `builtCapitalPerCapita`, `activePowerPerCapita`
* **Governing Engines**: `UrbanKernel.java`, `ThermodynamicPrimeMoversEngine.java`, `JevonsParadoxEngine.java`, `PhysicalEnergyGridEngine.java`
* **Empirical Datasets**: Smil, V. (2017) *Energy and Civilization: A History*; Garrett, T. J. (2011) *Climatic Change*; Wrigley, E. A. (2010) *Energy and the English Industrial Revolution*.

#### 1. Empirical Constat
In long multi-decadal runs initialized in dense, fertile sedentary regions (e.g., Song Dynasty China 1000 CE, late medieval Flanders/Northern Italy), when agrarian energy surpluses ($E_{\text{surplus}} = E_{\text{cell}} - E_{\text{basal}} - E_{\text{maint}}$) are sustained without catastrophic external shocks, active per-capita power dissipation $p = P_{\text{watts}}/N$ and physical capital $k_{\text{pc}} = K/N$ grow continuously. Once the Garrett-Lotka technological index $\Phi_{\text{exergy}}(p, k_{\text{active}})$ crosses $\sim 1.45$, the endogenous activation of coal metallurgy and mechanized motive power can initiate earlier than in historical contingencies (where the British Industrial Revolution was delayed until $\sim 1750\text{--}1800\,\text{CE}$).

#### 2. Physical & Cliodynamic Root Cause
In the Garrett-Lotka-Smil thermodynamic framework:
$$\dot{k}_{\text{pc}} = \delta_0 k^*(p, B_{\text{agr}}, N) + \Delta K_{\text{Carnot}}^+ - \delta_{\text{eff}}(C) k_{\text{pc}}$$
$$\Phi_{\text{exergy}} = \frac{1}{1 + \exp\!\left(-\dfrac{p - p_0}{s_p}\right)} \cdot \left(1 + \ln\!\left(1 + \frac{k_{\text{pc}}}{k_0}\right)\right)$$

1. **Non-Teleological Physics**: The thermodynamic equations do not "know" that Great Britain industrialized in 1760 while Song China did not. In the model, thermodynamic takeoff is governed strictly by conserved physical observables: high population density $N/A$, abundant surface coal deposits (`resourceCoal`), skilled metallurgical capital, and transport connectivity.
2. **Historical Contingency vs. Deterministic Necessity**: Pomeranz (2000) (*The Great Divergence*) demonstrated that Song China had comparable or superior caloric yields, textile productivity, and coal reserves to Western Europe. The historical divergence hinged on contingent institutions, imperial centralization, New World silver flows, and transport geography—factors that can vary across stochastic seeds and regional boundaries.

#### 3. Why It Is NOT an Algorithmic Bug
The energy debit is strictly conserved: every Gigajoule of thermal power debits `resourceCoal` at $24\,\text{GJ/t}$ (or `resourceOil` at $42\,\text{GJ/t}$) via `PhysicalUnitsHelper`. When fossil deposits are absent, the prime mover engine produces exactly zero thermal work. Zero energy or capital is created *ex nihilo*.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Inserting calendar cliffs (`if (year < 1750) allowCoalTakeoff = false;`) is explicitly banned by **`AGENTS.md` §5.1 & §5.2**. Ether is a computational sandbox designed to explore whether pre-industrial civilizations could cross thermodynamic inflection points given alternative spatial conditions.

---

### LIM-03: Macroscopic Hexagonal Metapopulation Epidemic Attenuation (SEIR Galley/Legion Vector Smoothing)

* **Impacted Observables**: `epidemicMortalityShock`, `worldPopulation`, `lifeExpectancyAtBirth`
* **Governing Engines**: `EpidemicDiseaseSpreadEngine.java`, `FluxKernel.java`
* **Empirical Datasets**: Benedictow, O. J. (2004) *The Black Death 1346–1353: The Complete History*; Harper, K. (2017) *The Fate of Rome: Climate, Disease, and the End of an Empire*.

#### 1. Empirical Constat
In acute epidemic scenarios (Antonine Plague 165 CE, Black Death 1347 CE), simulated population mortality exhibits a smoother spatial wave propagation and a slightly attenuated initial focal drop compared to narrative historical accounts. For example, in the 1347 scenario, historical mortality collapsed by $50\text{--}70\%$ in Messina, Genoa, and Venice within 6 months, while continental interiors remained untouched until 1348–1349. In the simulation at H3 Resolution 4, the initial mortality wave is more broadly distributed across coastal and hinterland hexagons, yielding an initial peak mortality discrepancy ($U^C$ spatial residual $\sim 15\text{--}20\%$).

#### 2. Physical & Computational Root Cause
In the finite-volume hexagonal SEIR metapopulation formulation:
$$\frac{dS_i}{dt} = -\beta S_i \frac{I_i}{N_i} - \sum_{j \in \mathcal{N}(i)} \Phi_{ij}^{\text{flux}}(S)$$
$$\frac{dI_i}{dt} = \beta S_i \frac{I_i}{N_i} - \gamma I_i - \mu_{\text{epidemic}} I_i + \sum_{j \in \mathcal{N}(i)} \Phi_{ij}^{\text{flux}}(I)$$

1. **Spatial Aggregation Scale**: An H3 Resolution 4 hexagon encompasses $\sim 1\,770\,\text{km}^2$ ($\sim 45\,\text{km}$ across). In reality, the Black Death arrived aboard discrete merchant galleys docking at specific quays, where *Xenopsylla cheopis* fleas jumped to urban black rats (*Rattus rattus*). On a $1\,770\,\text{km}^2$ mesh, the city port and its surrounding rural agrarian hinterland are represented within a single or adjacent cell, averaging local hyper-mortality across the entire hexagonal ecumene.
2. **Diffusion Courant Condition**: To maintain $O(1)$ stability without implicit solvers, flux diffusion across hexagonal edges is bounded by the CFL condition ($\Phi_{ij} \le \frac{1}{6} N_i$). High-velocity discrete point jumps (e.g., an infected ship sailing non-stop from Kaffa to Genoa without infecting intermediate ports) are approximated via the trade network adjacency tensor, which diffuses fractionally across all connected trading hubs.

#### 3. Why It Is NOT an Algorithmic Bug
Total human individuals are conserved to exact floating-point precision. The Kermack-McKendrick compartment equations conserve $S + E + I + R + D = N_{\text{initial}}$ at every tick. Running at finer resolutions (e.g., Res 6, $\sim 36\,\text{km}^2$) significantly reduces spatial smoothing, confirming that the discrepancy is a pure spatial discretization scale effect.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Hardcoding deterministic galley trajectories (`if (year == 1347 && month == 10) infectCell("Genoa", 0.70);`) would destroy the algorithmic generality of the engine for non-historical seeds and exploratory counterfactuals.

---

### LIM-04: Retrospective Macroeconomic Currency Basket Translation Pedestal ($U^M$ Offset vs. Dynamic Covariance $U^C$)

* **Impacted Observables**: `grossWorldProductPerCapita`, `realWageIndex`, `builtCapitalPerCapita`
* **Governing Engines**: `UrbanKernel.java`, `HistoricalValidationKernel.java`, `GroundTruthAuditGenerator.java`
* **Empirical Datasets**: Maddison Project Database 2020 (Bolt & van Zanden 2020); Allen, R. C. (2001) *The Great Divergence in European Wages and Prices*.

#### 1. Empirical Constat
When evaluating simulated economic output against the Maddison Project 2020 dataset (denominated in constant 1990 Geary-Khamis international dollars), Theil's inequality decomposition reveals that the Mean Discrepancy (the baseline pedestal offset $U^M$) accounts for $55\text{--}70\%$ of the total Mean Absolute Percentage Error (MAPE), whereas Covariance Discrepancy ($U^C$) remains small ($15\text{--}25\%$) and Pearson correlation remains high ($r \ge 0.85$). The model accurately captures the *slope*, *inflections*, and *crises* of economic trajectories, but displays a persistent vertical level difference.

```
       Theil Inequality Decomposition:
       ┌──────────────────────────────────────────────────────────┐
       │ U^M (Mean Pedestal Offset):          55% - 70%          │
       │ U^S (Variance Scaling Difference):   10% - 15%          │
       │ U^C (Dynamic Covariance Residual):   15% - 25%          │
       └──────────────────────────────────────────────────────────┘
```

#### 2. Physical & Econometric Root Cause
1. **Ontological Unit Incommensurability**: Ether models physical reality: metric tonnes of harvested grain, kilograms of extracted copper and iron, Gigajoules of food energy, and structural somatic biomass. Retrospective econometric databases (Maddison, Allen) estimate 1990 Geary-Khamis dollars by chaining fragmented local price series, silver-content debasements, day-laborer nominal wages, and speculative subsistence consumption baskets.
2. **Geary-Khamis Index Number Problem**: The purchasing power parity (PPP) conversion of ancient economies (e.g., Augustan Rome, Song Kaifeng) into 1990 USD relies on modern international expenditure weights. Depending on whether a basket assumes wheat, barley, rye, or rice, estimates of Roman per-capita GDP vary from $\$570$ (Goldsmith 1984) to $\$1\,200$ (Temin 2006) to $\$1\,650$ (Maddison 2007)—a $300\%$ baseline spread in the historical ground truth itself.
3. **PCHIP Interpolation Sparsity**: Between benchmark years (e.g., year 1, year 1000, year 1500), historical benchmarks use monotonic piecewise cubic Hermite interpolation (PCHIP) across multi-century gaps where no empirical data exists.

#### 3. Why It Is NOT an Algorithmic Bug
Dimensional consistency is strictly enforced: `WorldBuffer` stores physical SI units exclusively (`PhysicalUnitsHelper`). Capital accumulation follows Solow-Swan thermodynamics ($\dot{k} = s Y - \delta k$). Applying an arbitrary scalar multiplier to force simulated physical capital onto Maddison's $\$1\,000$ baseline would corrupt the conservation laws connecting physical mass, caloric intake, and labor productivity.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Introducing an artificial ad-hoc scalar or polynomial calibration function to bend the simulation curve onto Maddison's specific 1990 dollar estimate would violate **`AGENTS.md` §3.2 (Single SI System) & §8.3 (Zero Overfitting)**.

---

### LIM-05: Non-Eurasian Agrarian Stoichiometric Asymmetry (Milpa & Andean Polyculture vs. Cereal Monoculture)

* **Impacted Observables**: `biomassAgriculture`, `foodResource`, `laborProductivity`
* **Governing Engines**: `EcologicalStoichiometryEngine.java`, `DraftAnimalFodderAllocationEngine.java`
* **Empirical Datasets**: HYDE 3.4 land-use rasters; FAO agricultural production statistics; Denevan, W. M. (2001) *Cultivated Landscapes of Native Amazonia and the Andes*.

#### 1. Empirical Constat
In Pre-Columbian Western Hemisphere scenarios (e.g., Tawantinsuyu/Inca Empire 1491 CE, Olmec/Maya Mesoamerica -1500 BCE), simulated caloric yields per unit area initially track slightly below Eurasian cereal benchmarks unless balanced by high labor inputs. Conversely, soil nutrient depletion (nitrogen and phosphorus drawdown) is modeled at rates calibrated from Eurasian wheat/barley continuous cultivation.

#### 2. Physical & Ecological Root Cause
1. **Polyculture Nitrogen Fixation**: Traditional Mesoamerican agriculture centered on the *milpa* polyculture (maize, climbing beans, squash). The symbiotic nitrogen fixation of beans (*Phaseolus vulgaris*) directly replenishes soil nitrogen drawn by maize (*Zea mays*), while broad squash leaves suppress weed evapotranspiration. Standard macroscopic Liebig stoichiometry models bulk N:P:K depletion per hectare based on dominant C4/C3 cereal kinetics.
2. **Absence of Large Draft Animals**: Pre-Columbian societies lacked horses, oxen, and cattle. In Eurasian scenarios, `DraftAnimalFodderAllocationEngine` allocates a fraction of agricultural biomass to draft animal maintenance, which in turn amplifies tractive power and plowing depth. In the Americas, tractive amplification is zero, meaning all cultivation relies on human somatic labor ($P_{\text{labor}} \approx 75\text{--}100\,\text{W/person}$) and micro-topographic terracing (Andean *andenes*, chinampas).

#### 3. Why It Is NOT an Algorithmic Bug
The biophysical equations correctly enforce the physical laws: zero draft animals = zero animal tractive work. Ecological stoichiometry strictly conserves nitrogen, phosphorus, and potassium mass. The lower unassisted yield reflects the physical reality of human-powered hand-hoe cultivation without large domestic beasts.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Hardcoding a hidden "American bonus" to soil regeneration (`if (isAmericas) soilRecovery *= 2.0;`) would violate **`AGENTS.md` §2.1 (Universal Cross-Taxa Invariants)**, which strictly forbids formulating Tier 1 biophysics as ad-hoc geographic lookup tables.

---

### LIM-06: Urbanization Settlement-Size Micro-Thresholding vs Continuous H3 Macro-Hex Density Fields

* **Impacted Observables**: `urbanPopulationShare`, `urbanSettlementCount`
* **Governing Engines**: `UrbanKernel.java`, `CentralPlaceNetworkEngine.java`, `ZipfCityRankSizeEngine.java`
* **Empirical Datasets**: Bairoch, P. (1988) *Cities and Economic Development*; Chandler, T. (1987) *Four Thousand Years of Urban Growth*; de Vries, J. (1984) *European Urbanization 1500–1800*.

#### 1. Empirical Constat
Historical demographic datasets define "urban population" using an arbitrary administrative threshold: living in a settlement with $> 5\,000$ or $> 10\,000$ contiguous inhabitants. In the simulation, urbanization rate is evaluated from continuous H3 hexagonal cell population densities ($\rho > 150\text{ persons/km}^2$) combined with non-agrarian labor specialization shares ($s_{\text{urban}} = 1 - s_{\text{agr}}$). In low-density agrarian regions with dense village networks (e.g., Ganges plain, Nile Delta, Edo rural plains), this produces a minor divergence ($\pm 3\text{--}6\%$) from Bairoch's discrete threshold statistics.

#### 2. Physical & Spatial Root Cause
1. **Modifiable Areal Unit Problem (MAUP)**: On an H3 Resolution 4 hexagon ($\sim 1\,770\,\text{km}^2$), a population of $30\,000$ individuals can represent either:
   * A single fortified city of $30\,000$ surrounded by empty forests (100% urban by Bairoch's definition).
   * Sixty agrarian hamlets of $500$ people evenly dispersed across the hexagon (0% urban by Bairoch's definition).
   On a continuous hexagonal grid, the spatial density $\rho = 30\,000 / 1\,770 \approx 17\,\text{persons/km}^2$ is identical in both cases.
2. **Zipf Rank-Size Sub-Mesh Agglomeration**: `ZipfCityRankSizeEngine` models the intra-cellular settlement hierarchy using an analytical Pareto distribution ($S_k = S_1 \cdot k^{-z}$), but discrete city boundaries cannot be resolved below the hexagonal mesh resolution without fine-mesh sub-cell agent tracking.

#### 3. Why It Is NOT an Algorithmic Bug
Total population in the cell is conserved to exact numbers. The continuous density formulation avoids the non-differentiable $C^0$ step-cliff inherent in arbitrary $5\,000$-inhabitant administrative thresholds, satisfying the $C^1$ smoothness requirement of **`AGENTS.md` §5.2**.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Artificially clustering population into synthetic binary "cities" to match Bairoch's tabular counts would introduce unphysical discontinuities and destroy deterministic spatial transport invariants.

---

### LIM-07: Bounded Dynamic Ocean Wind-Wave & Maritime Bottleneck Advection Discretization

* **Impacted Observables**: `interregionalTradeVolume`, `informationSpeed`, `maritimeFluxCost`
* **Governing Engines**: `TradeAndTransportMatrixEngine.java`, `ConstructalTransportFlowEngine.java`
* **Empirical Datasets**: Braudel, F. (1972) *The Mediterranean and the Mediterranean World in the Age of Philip II*; Lewis, A. R. (1978) *The Sea and Medieval Civilizations*.

#### 1. Empirical Constat
Simulated maritime trade volume and naval transit velocities along narrow straits and chokepoints (e.g., Strait of Malacca, Bosphorus, Bab-el-Mandeb, Gibraltar) exhibit slight impedance buffering when evaluated at macroscopic resolutions (Res 3 or Res 4) where coastal hexagons intersect land and sea boundaries.

#### 2. Physical & Computational Root Cause
1. **Coastal Hexagon Mixed Boundary**: At H3 Resolution 4, a hexagon bordering a coastline has a hybrid fractional ecumene. Maritime edge conductance is scaled by the marine surface fraction $f_{\text{sea}}$. For narrow straits whose width is smaller than the hexagonal diameter ($< 45\,\text{km}$), the discrete mesh represents the channel as adjacent partially-occluded cells, slightly elevating frictional drag relative to deep-water navigation.
2. **Monsoon Seasonal Wind Reversal**: Seasonal monsoon wind shifts (e.g., Indian Ocean winter northeast vs. summer southwest winds) are integrated at monthly or seasonal cadence, smoothing day-to-day naval tacking advantages.

#### 3. Why It Is NOT an Algorithmic Bug
Transport conductance follows Bejan's Constructal Law ($T_{\text{flow}} \propto L / v_{\text{opt}}$). At H3 Resolution 6 ($\sim 36\,\text{km}^2$), strait geometries are cleanly resolved and maritime conductance matches empirical transit logs.

#### 4. Scientific Prohibition of Ad-Hoc Patching
Artificially boosting ship speed through specific named straits (`if (isMalaccaStrait) speed *= 3.0;`) would violate the invariant that spatial transport conductance must be derived purely from the planetary elevation and water-mask tensor rasters.

---

## 🛡️ 4. Summary Matrix of Model Limitations

| Limitation ID | Phenomenon & Mechanism | Impacted Observables | Primary Root Cause | Scientific Reason for Non-Patching |
| :--- | :--- | :--- | :--- | :--- |
| **`LIM-01`** | **Polity War-Instability Ratchet** | Instability, debt, capacity, *asabiyyah* | Asymmetry in trust dissolution vs. reconstruction ($\tau_{\text{relax}} \sim 50\,\text{yr}$) | Preserves path-dependent institutional hysteresis in SDT |
| **`LIM-02`** | **Endogenous Exergy Takeoff ($\Phi \ge 1.45$)** | Fossil share, capital per cap, power per cap | Conserved thermodynamic feedback on high-density coal basins | Strict ban on teleological calendar cliffs (`if year < 1750`) |
| **`LIM-03`** | **Epidemic Spatial Attenuation** | Mortality peak, wave speed | Macroscopic H3 cell area ($\sim 1\,770\,\text{km}^2$) smoothing point galley vectors | Finite-volume CFL stability; resolved at higher spatial resolution |
| **`LIM-04`** | **Currency Basket Pedestal ($U^M \gg U^C$)** | Real wages, GWP per cap, capital | Incommensurability between physical SI units and 1990 Geary-Khamis USD | Strict SI unit contracts (`WorldBuffer`); preserves dynamic covariance |
| **`LIM-05`** | **Amerindian Agrarian Stoichiometry** | Agricultural biomass, food, labor | Polyculture nitrogen fixation & lack of large draft animals | Strict Tier 1 cross-taxa biophysical invariance across all biomes |
| **`LIM-06`** | **Urbanization Settlement Micro-Threshold** | Urban rate, city counts | Modifiable Areal Unit Problem (MAUP) vs. $5\,000$-hab administrative limits | Enforces continuous $C^1$ spatial density fields without step cliffs |
| **`LIM-07`** | **Maritime Strait Bottleneck Impedance** | Trade volume, nautical speed | Fractional coastal ocean cell mixing at coarse H3 resolutions | Preserves pure tensor-driven transport without hardcoded strait shortcuts |

---

## 📜 5. Operational Governance & Future Research Guidelines

Whenever a new simulation discrepancy is observed during automated falsification suites:

1. **Evaluate against Bug Criteria (Category A)**:
   * Does it violate mass conservation ($\sum \Delta M \ne 0$)?
   * Does it violate energy conservation ($\sum \Delta E \ne 0$)?
   * Does it produce `NaN`, `Infinite`, or negative stocks in non-negative physical variables?
   * *If YES*: Fix immediately in code.

2. **Evaluate against Registry Criteria (Category B)**:
   * Is it an under-specified mesh closure or continuous $C^1$ relaxation of a published law?
   * Does it apply universally across all planets, epochs, and cultures without geographic conditionals?
   * *If YES*: Formulate, validate across out-of-sample hold-outs, and register in `docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`.

3. **Evaluate against Limitation Criteria (Category C)**:
   * Is it a structural resolution limitation (spatial MAUP or temporal smoothing)?
   * Is it an inherent uncertainty in retrospective historical reconstructions ($\tau(t) \le 50\%$ in antiquity)?
   * Is it an ontological translation difference between physical SI observables and retrospective currency baskets?
   * *If YES*: **Document in this catalog. Do NOT curve-fit. Do NOT patch with ad-hoc conditionals.**
