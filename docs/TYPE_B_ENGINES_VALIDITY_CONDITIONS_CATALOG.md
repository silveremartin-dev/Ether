# Canonical Domain Validity Conditions Catalog for Tier 2 Type B Engines

**Author**: Silvere Martin-Michiellot  
**Status**: Canonical Architectural Specification (`AGENTS.md §2, §7`)  
**Implementation**: `SimulationPipeline` (6 Universal Core Laws + `CollectiveEcologyAndSanitationOperator`), `AutoEpochScenarioHelper.calibrateTypeBEngines(String planetKey, long year, String taxonId)` & `ScenarioOptionalEnginesRegistry.getOptionalEngines()`

> [!IMPORTANT]
> **Core Architectural Boundary**: Universal subsistence allocation, pure-flux bi-class capital ($K_{\text{struct}}, K_{\text{conv}}, \psi_{\text{conv}}$), Allen relative prices, Chaisson $\Phi_m$ entropy, Hamilton-Milanovic inequality (`giniIndex`), anisotropic $G_{ij}$ trade/migration/knowledge, Galor-Weil human capital, endogenous polity evolution, and collective ecology/sanitation are owned directly by the **6 Universal Core Laws** (`EnvironmentalKernel`, `ActivityAllocationKernel`, `ThermodynamicCapitalKernel`, `DemographicKernel`, `NetworkFlowKernel`, `PolityEvolutionEngine`) and `CollectiveEcologyAndSanitationOperator`. The Type B catalog below governs strictly orthogonal cultural, historical-regime, off-Earth ISRU, and opt-in $H_0/H_1$ falsification debate modules.

---

## 1. Epistemic Foundation & Strict 1-to-1 Code Bijection Invariant

Unlike **Level 0** planetary physics and **Level 1** cross-taxa biophysical laws—which apply unconditionally across all planets, epochs, and species—**Level 2 (Tier 2 Type B)** engines formalize **context-dependent sociological, institutional, historical-regime, off-Earth ISRU, or competing $H_0/H_1$ theoretical hypotheses**.

Per **`AGENTS.md §2, §7`**:
1. **Strict 1-to-1 Bijection Between Catalog, UI Checkboxes, and Java Classes**:
   Every single optional engine exposed in `ScenarioOptionalEnginesRegistry.getOptionalEngines()` and calibrated in `AutoEpochScenarioHelper.calibrateTypeBEngines(planetKey, year, taxonId)` corresponds **strictly 1-to-1** to an executable Java class in `src/main/java/org/ether/society/engines/`: **45 optional Type B engines** (**38 orthogonal cultural/institutional/regime/off-Earth/sandbox engines** + **7 opt-in $H_0/H_1$ falsification debate engines**, each declaring `getSupportedTaxa() = HOMO_SAPIENS_ONLY`).
   - Legacy utility/helper classes still invoked by calibration or event subsystems are explicitly guarded against double-counting by `TypeBEnginePassRunner.CONSOLIDATED_BY_STRATUM_2` (16 internal helpers) and excluded from the UI optional catalog.
   - All **7 $H_0/H_1$ debate engines** (`BoserupAgriculturalIntensificationEngine`, `CliodynamicsEngine`, `GranovetterThresholdCascadeEngine`, `KummelAyresExergyEngine`, `SmilMaterialTransitionsPureEngine`, `StructuralDemographicBifurcationEngine`, `TasmanianCulturalRegressionEngine`) plus `PomeranzGreatDivergenceEngine` are **exposed in the UI catalog**, **NOT masked** by `CONSOLIDATED_BY_STRATUM_2`, and **default to `false`** in `AutoEpochScenarioHelper` so users and `ScientificModelFalsificationAndValidationSuite` can toggle them directly without polluting baseline runs.
2. **Full Deep-Time to Multi-Century Prospective Horizon Coverage ($-3\,000\,000\text{ BP}$ to $2200\text{ CE}$)**:
   Ether spans the complete chronological continuum from **$-3\,000\,000\text{ BP}$** through the empirical historical baseline ($2025\text{ CE}$) and into the **multi-century prospective horizon up to $2200\text{ CE}$** (`SSP1`–`SSP5`, `ETHER_CALIBRATED`, and off-Earth ISRU/terraforming trajectories).
3. **Prohibition of Artificial Cross-Epoch Overfitting**:
   A Type B engine must **never** be forced to operate outside its historical or structural domain via hidden internal sigmoid gates (`if (kpc < 500) return;`), calendar hacks (`if (year < 1800)`), or artificial parameter distortions.
4. **Default Unchecking Outside Validity Domain (`false` by Default)**:
   When a scenario is initialized for a planet $P$ and start year $t_0$ via `AutoEpochScenarioGenerator`, any Type B engine whose spatiotemporal, technological, capital, or geopolitical prerequisites are not met at $(P, t_0)$ is **explicitly unchecked (`false`) by default**.

---

## 2. Category I: Deep-Time Biocultural & Linguistic Engines ($-3\,000\,000\text{ BP}$ to $2200\text{ CE}$ — 1 Active Engine)

| # | Engine Key (`Class`) | Package | Literature Provenance | Temporal Window ($[t_{\min}, t_{\max}]$) | Spatial / Planetary Scope | Prerequisites | Default State in `AutoEpochScenarioHelper` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | `LanguageLinguisticEngine` | `tier2.theories` | Swadesh (1952); Cavalli-Sforza (1994) | $[-300\,000\text{ BP}, 2200\text{ CE}]$ | Universal (Earth & Off-Earth colonies) | Anatomically modern vocal tract & symbolic speech | `true` if `(!isEarth \|\| year >= -300000) && year <= 2200` |

---

## 3. Category II: Neolithic, Bronze Age & Classical Agrarian-State Engines ($-4\,000\text{ BCE}$ to $2200\text{ CE}$ — 4 Active Engines)

| # | Engine Key (`Class`) | Package | Literature Provenance | Temporal Window ($[t_{\min}, t_{\max}]$) | Spatial / Planetary Scope | Prerequisites | Default State in `AutoEpochScenarioHelper` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 2 | `ScottAgainstTheGrainPureEngine` | `tier2.historical` | Scott (2017) *Against the Grain* | $[-4\,000\text{ BCE}, 1500\text{ CE}]$ | Alluvial cereal plains | Storable, taxable cereal grains | `true` if `isEarth && year >= -4000 && year <= 1500` |
| 3 | `DraftAnimalFodderAllocationEngine` | `tier2.theories` | Sherratt (1981); Smil (2008) | $[-3\,000\text{ BCE}, 1950\text{ CE}]$ | Earth | Domesticated draft megafauna ($B_{\text{livestock}} > 0$) | `true` if `isEarth && year >= -3000 && year <= 1950` |
| 4 | `WarDiplomacyEngine` | `tier2.theories` | Clausewitz (1832); Lanchester (1916) | $[-3\,000\text{ BCE}, 2200\text{ CE}]$ | Earth | Territorial states (`Nation` polities) | `true` if `isEarth && year >= -3000 && year <= 2200` |
| 5 | `TurchinGoldstoneSDTEngine` | `tier2.theories` | Goldstone (1991); Turchin (2003, 2016) | $[-3\,000\text{ BCE}, 2200\text{ CE}]$ | Stratified state societies | Agrarian or industrial surplus supporting administrative elites | `true` if `isEarth && year >= -3000 && year <= 2200` |

---

## 4. Category III: Iron Age, Axial Age, Medieval & Early Modern Mercantile Engines ($-1\,000\text{ BCE}$ to $2200\text{ CE}$ — 10 Active Engines)

| # | Engine Key (`Class`) | Package | Literature Provenance | Temporal Window ($[t_{\min}, t_{\max}]$) | Spatial / Planetary Scope | Prerequisites | Default State in `AutoEpochScenarioHelper` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 6 | `AxialAgeMoralizingGodsEngine` | `tier2.theories` | Jaspers (1949); Whitehouse et al. (2019) *Nature* | $[-1\,000\text{ BCE}, 2200\text{ CE}]$ | Mega-empires & large polities | Written scriptures, monumental architecture | `true` if `isEarth && year >= -1000 && year <= 2200` |
| 7 | `BarfieldNomadicSteppeEmpireEngine` | `tier2.theories` | Barfield (1989) *The Perilous Frontier* | $[-1\,000\text{ BCE}, 1750\text{ CE}]$ | Eurasian steppe & sedentary borders | Horse archery, high livestock-to-human ratio | `true` if `isEarth && year >= -1000 && year <= 1750` |
| 8 | `AcemogluRobinsonInstitutionsEngine` | `tier2.theories` | Acemoglu, Johnson & Robinson (2001, 2012) | $[-500\text{ BCE}, 2200\text{ CE}]$ | Territorial states with formal law | Codified legal systems & property registries | `true` if `isEarth && year >= -500 && year <= 2200` |
| 9 | `CoGovernanceTradeEngine` | `tier2.theories` | Greif (2006) | $[1000\text{ CE}, 2200\text{ CE}]$ | Mercantile leagues & treaty networks | Commercial contract enforcement & multilateral governance | `true` if `isEarth && year >= 1000 && year <= 2200` |
| 10 | `MilitaryTechShockEngine` | `tier2.historical` | Parker (1988); McNeill (1982) | $[1200\text{ CE}, 2200\text{ CE}]$ | Earth | Saltpeter chemistry, artillery metallurgy, mechanized defense | `true` if `isEarth && year >= 1200 && year <= 2200` |
| 11 | `PhysicalMediaPrintingEngine` | `tier2.theories` | Eisenstein (1979); Buringh & van Zanden (2009) | $[1450\text{ CE}, 2010\text{ CE}]$ | Earth | Movable metal type, paper mills, printing presses | `true` if `isEarth && year >= 1450 && year <= 2010` |
| 12 | `AsymmetricColonialTradeEngine` | `tier2.historical` | Wallerstein (1974); Frank (1967) | $[1492\text{ CE}, 1960\text{ CE}]$ | Trans-oceanic colonial empires | Ocean-going navigation & core-periphery unequal exchange | `true` if `isEarth && year >= 1492 && year <= 1960` |
| 13 | `CrosbyColumbianExchangeEngine` | `tier2.historical` | Crosby (1972); Dobyns (1983) | $[1492\text{ CE}, 1750\text{ CE}]$ | Inter-hemispheric Old/New World contact | Trans-Atlantic navigation connecting isolated disease pools | `true` if `isEarth && year >= 1492 && year <= 1750` |
| 14 | `ProtestantWorkEthicEngine` | `tier2.historical` | Weber (1905); Becker & Woessmann (2009) | $[1550\text{ CE}, 1950\text{ CE}]$ | Early Modern & industrializing economies | Print literacy & commercial capital reinvestment norms | `true` if `isEarth && year >= 1550 && year <= 1950` |
| 15 | `InnisStaplesThesisEngine` | `tier2.theories` | Innis (1930, 1940); Watkins (1963) | $[1700\text{ CE}, 1960\text{ CE}]$ | Resource-rich continental frontiers | High raw staple-to-population export ratio | `true` if `isEarth && year >= 1700 && year <= 1960` |

---

## 5. Category IV: Industrial, Modern & Off-Earth Engines ($1750\text{ CE}$ to $2200\text{ CE}$ — 10 Active Engines)

| # | Engine Key (`Class`) | Package | Literature Provenance | Temporal Window ($[t_{\min}, t_{\max}]$) | Spatial / Planetary Scope | Prerequisites | Default State in `AutoEpochScenarioHelper` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 16 | `RicardoDifferentialLandRentEngine` | `tier2.theories` | Ricardo (1817) | $[1750\text{ CE}, 1950\text{ CE}]$ | Capitalist agrarian-industrial economies | Scarcity of prime arable land forcing extensive margin squeeze | `true` if `isEarth && year >= 1750 && year <= 1950` |
| 17 | `KondratievSchumpeterLongWaveEngine` | `tier2.theories` | Kondratiev (1925); Schumpeter (1939) | $[1780\text{ CE}, 2200\text{ CE}]$ | Industrial economies | Fixed industrial capital ($k_{\text{pc}} \ge 120\text{ kg/cap}$) | `true` if `isEarth && year >= 1780 && year <= 2200` |
| 18 | `PolanyiFictitiousCommoditiesEngine` | `tier2.theories` | Polanyi (1944) | $[1800\text{ CE}, 2200\text{ CE}]$ | Market-industrial societies | Commodification of land, labor, and money | `true` if `isEarth && year >= 1800 && year <= 2200` |
| 19 | `CordenNearyDutchDiseaseEngine` | `tier2.theories` | Corden & Neary (1982); Auty (1993) | $[1850\text{ CE}, 2060\text{ CE}]$ | Resource-exporting nations | Hydrocarbon/mineral export windfalls vs manufacturing | `true` if `isEarth && year >= 1850 && year <= 2060` |
| 20 | `LewisDualSectorTurningPointEngine` | `tier2.theories` | Lewis (1954) | $[1850\text{ CE}, 2050\text{ CE}]$ | Industrializing economies | Rural subsistence labor surplus migrating to urban factories | `true` if `isEarth && year >= 1850 && year <= 2050` |
| 21 | `BagehotFractionalReserveEngine` | `tier2.theories` | Bagehot (1873); Bernanke (1983) | $[1873\text{ CE}, 2200\text{ CE}]$ | Modern banking systems | Fractional-reserve banks & Central Bank Lender of Last Resort | `true` if `isEarth && year >= 1873 && year <= 2200` |
| 22 | `NuclearSafetyRadiotoxicityEngine` | `tier1` | Perrow (1984); IAEA | $[1950\text{ CE}, 2200\text{ CE}]$ (or off-Earth) | Nuclear-powered grids | Enriched fissile actinides & fission/fusion reactors | `true` if `(!isEarth \|\| year >= 1950) && year <= 2200` |
| 23 | `KurzweilAcceleratingReturnsEngine` | `tier2.theories` | Moore (1965); Kurzweil (2005) | $[1990\text{ CE}, 2060\text{ CE}]$ | High-tech semiconductor economies | Silicon photolithography & cellular `WorldBuffer.informationBits` | `true` if `isEarth && year >= 1990 && year <= 2060` |
| 24 | `CliodynamicAdvisor` | `tier2.theories` | Turchin (2008); Early-warning telemetry | $[2020\text{ CE}, 2200\text{ CE}]$ | Contemporary & prospective Earth | Global statistical monitoring | `true` if `isEarth && year >= 2020 && year <= 2200` |
| 25 | `IsruAutarkyAndSpaceColonizationEngine` | `tier2.theories` | Zubrin (1996); NASA ISRU | Off-Earth ($[1969\text{ CE}, 2200\text{ CE}]$) | Off-Earth outposts (`moon`, `mars`, exoplanets) | Sealed pressurized domes (`HabitatType != NONE`) | `true` if `!isEarth && year <= 2200` |

---

## 6. Category V: Opt-In $H_0/H_1$ Falsification Debate Engines (Always `false` by Default — 8 Engines)

These 8 engines are explicitly exposed in the UI catalog and **not masked** by `CONSOLIDATED_BY_STRATUM_2`, so users and `ScientificModelFalsificationAndValidationSuite` can toggle them directly for paired $H_0$ vs. $H_1$ paradigm testing. They default to **`false`** in `AutoEpochScenarioHelper` because their baseline universal dynamics are already governed by the 6 Core Laws (`ThermodynamicCapitalKernel`, `NetworkFlowKernel`, `PolityEvolutionEngine`) or `TurchinGoldstoneSDTEngine`.

| # | Engine Key (`Class`) | Package | Literature Provenance | Debate Axis ($H_0$ vs. $H_1$) |
| :--- | :--- | :--- | :--- | :--- |
| 26 | `TasmanianCulturalRegressionEngine` | `tier2.historical` | Henrich (2004) *American Antiquity* | Demographic bottleneck skill loss vs. static cultural retention |
| 27 | `BoserupAgriculturalIntensificationEngine` | `tier2.theories` | Boserup (1965) | Endogenous demographic intensification ($H_1$) vs. Malthusian ceiling ($H_0$) |
| 28 | `StructuralDemographicBifurcationEngine` | `tier2.theories` | Goldstone (1991); Turchin (2016) | Sharp PSI state-collapse bifurcation vs. continuous SDT stress |
| 29 | `CliodynamicsEngine` | `tier2.theories` | Turchin (2003) *Historical Dynamics* | Standalone macro-Asabiyyah secular cycle variant |
| 30 | `GranovetterThresholdCascadeEngine` | `tier2.theories` | Granovetter (1978) *Am. J. Sociol.* | Heterogeneous threshold rebellion cascades vs. continuous instability |
| 31 | `PomeranzGreatDivergenceEngine` | `tier2.theories` | Pomeranz (2000); Allen (2009) | Coal + transoceanic ghost acreage ($H_1$) vs. institutions-only ($H_0$); Law 3 owns baseline coal/wood relative prices |
| 32 | `KummelAyresExergyEngine` | `tier2.theories` | Kümmel (1982); Ayres & Warr (2005) | LINEX useful-work production ($H_1$) vs. neoclassical Solow/DICE ($H_0$) |
| 33 | `SmilMaterialTransitionsPureEngine` | `tier2.historical` | Smil (2014, 2019) | Heavy material-pillar inertia (cement, steel, ammonia, plastics) vs. rapid substitution |

---

## 7. Category VI: Specialized Regional, Counterfactual, Speculative & Pure-Theory Sandbox Engines (Always `false` by Default — 12 Engines)

| # | Engine Key (`Class`) | Package | Literature Provenance | Valid Domain / Purpose | Why Unchecked (`false`) by Default |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 34 | `AmerindianEcosystemEngine` | `tier2.historical` | Denevan (1992); Glaser et al. (2002) | Pre-Columbian Americas ($-4\,000\text{ BCE}$ to $1500\text{ CE}$) | Regional pre-Columbian biochar & virgin-soil contact scenario switch |
| 35 | `RomanImperialCliodynamicEngine` | `tier2.historical` | Turchin & Scheidel (2009) | Roman Empire ($-27\text{ BCE}$ to $476\text{ CE}$) | Specific to Roman denarius silver debasement & legionary fiscality |
| 36 | `MonasticDemographicBufferEngine` | `tier2.historical` | Weber (1905); Collins (1998) | Post-Classical Christendom & Buddhist monasticism ($500\text{--}1500\text{ CE}$) | Regional celibate monastic literacy preservation buffer |
| 37 | `EdoJapanIsolationEngine` | `tier2.historical` | Totman (1993); Diamond (2005) | Tokugawa Japan (*Sakoku*, $1635\text{--}1853\text{ CE}$) | Enforces zero external trade and Tokugawa stationary-state forestry |
| 38 | `OstromCommonsPureEngine` | `tier2.historical` | Ostrom (1990) | Polycentric commons governance ($[-3\,000\text{ BCE}, 2200\text{ CE}]$) | Pure-theory benchmark contrasting Ostrom vs. Hardin tragedy of the commons |
| 39 | `PinkerViolenceDeclinePureEngine` | `tier2.historical` | Pinker (2011) | Leviathan pacification hypothesis ($[-3\,000\text{ BCE}, 2200\text{ CE}]$) | Pure-theory benchmark contrasting secular violence decline vs. Turchin SDT |
| 40 | `World3PureEngine` | `tier2.historical` | Meadows et al. (1972) | Uncoupled homogeneous World3 ODEs ($[1950\text{ CE}, 2100\text{ CE}]$) | Pure-theory benchmark disabling spatial H3 heterogeneity |
| 41 | `HandyNasaPureEngine` | `tier2.historical` | Motesharrei et al. (2014) | Uncoupled 4-ODE HANDY system ($[-3\,000\text{ BCE}, 2200\text{ CE}]$) | Pure-theory benchmark for isolated mathematical falsification |
| 42 | `NordhausDicePureEngine` | `tier2.historical` | Nordhaus (1992) *Science* | Uncoupled homogeneous DICE quadratic damages ($[1950\text{ CE}, 2200\text{ CE}]$) | Pure-theory benchmark contrasting DICE vs. biophysical wet-bulb & exergy limits |
| 43 | `NuclearWarfareClimateEngine` | `tier1` | Turco, Toon, Ackerman, Pollack & Sagan (1983) | Counterfactual thermonuclear exchange ($[1945\text{ CE}, 2200\text{ CE}]$) | Counterfactual shock ($150\text{ Tg}$ stratospheric soot, nuclear winter) |
| 44 | `GeoengineeringAlbedoFeedbackEngine` | `tier1` | Crutzen (2006) | Speculative stratospheric $\text{SO}_2$ aerosol injection ($[2030\text{ CE}, 2200\text{ CE}]$) | Speculative future solar radiation management intervention |
| 45 | `TerraformingEngine` | `tier2.theories` | Sagan (1973); McKay et al. (1991) | Speculative planetary atmospheric engineering ($[2100\text{ CE}, 2200\text{ CE}]$) | Speculative planetary-scale terraforming intervention |

---

## 8. Extraterrestrial & Exoplanetary Modeling Directives (`!isEarth`)

In accordance with `AGENTS.md §1`:
1. **Sealed Artificial Habitats**: Extraterrestrial settlements (`moon`, `mars`, exoplanets) operate inside sealed environments (`HabitatType != NONE`). Terrestrial open-air agrarian, maritime, and historical institutional engines remain explicitly `false`.
2. **Active Off-Earth Optional Type B Engines (3)**:
   - `LanguageLinguisticEngine` (symbolic lexical evolution among colonists),
   - `NuclearSafetyRadiotoxicityEngine` (fission/fusion reactor safety),
   - `IsruAutarkyAndSpaceColonizationEngine` (closed-loop regolith & volatile ISRU extraction).
   Universal thermodynamics, capital turnover, trade/knowledge networks, and sanitation/ecology run automatically via the 6 Core Laws and `CollectiveEcologyAndSanitationOperator`.
