# ⚖️ Central Registry of Universal Calibrations & Mesh Closures

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity, Observable State Invariants & Parsimonious Calibration Discipline*  
> *Tri-Document Ecosystem (Zero Version History — Git Holds History):*  
> 1. **Exhaustive Equations Encyclopedia (Zero Exceptions)**: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md) — **every single equation** executed by the engine (Level 0 physics $\to$ Level 1 biophysics $\to$ Level 2 cliodynamics & telemetry).  
> 2. **Exceptions & Runtime Calibrations Only (This Document)**: **strictly** the departures, adjustments, and mesh closures added outside the original published papers so that a discretized H3 simulation operates faithfully across all epochs.  
> 3. **Accepted Residual Margins & Open Drifts ($\delta / \varepsilon$)**: [`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`](KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md) — **only** unmodeled epistemological limits and currently open unresolved hypotheses.

---

## 🎯 1. Scope & Inclusion Discipline

Whenever an equation matches academic literature verbatim (e.g., Stefan-Boltzmann radiation, Clausius-Clapeyron moisture, Brown-Gillooly MTE, Myhre $\text{CO}_2$ forcing, Farquhar FvCB, Nordhaus DICE $\psi_2\Delta T^2$), it lives **only** in [`SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md).

This registry isolates **strictly the exceptions to the original published papers**:
1. **Macroscopic Mesh Closures**: Bridging individual-level, continuous-PDE, or monetary formulations onto conserved H3 hexagonal `WorldBuffer` SI fields (`kg`, `t`, `GJ`, `persons`) at $O(1)$ per cell.
2. **$C^\infty$ / $L$-Stable Numerical Regularizations**: Replacing $C^0$ kinks, discrete biome switches, or unstable Euler steps with smooth sigmoids/softplus and exact exponential integrators.
3. **Universal Cross-Scenario Calibrations**: Physically grounded closure constants validated across independent historical epochs.

---

## 🔬 2. Core Biophysical & Six Universal Laws Closures (Entries 1–12)

### Entry 1: Standard DEB Cohort Aggregation & Starvation Hazard (`DynamicEnergyBudgetEngine`)
* **Literature**: Kooijman (2010, DOI `10.1017/CBO9780511805400`); Hatton et al. (2015); Cahill (1970).
* **Runtime Closure**: Aggregates individual-level $(V, E)$ ODEs onto cellular cohorts at $O(1)$ without Verhulst $K$ caps:
  $$\frac{dV}{dt} = \frac{\kappa \dot{p}_C - [\dot{p}_M] V}{[E_G]}, \qquad \frac{dE}{dt} = \dot{p}_A - \dot{p}_C, \qquad \mu_{\text{starv}} = \mu_{\max}\!\left(\frac{\max(0, \Delta V / V_{\text{healthy}})}{w_{\text{crit}}}\right)^2$$
  with $[\dot{p}_M] = 2.25\,\text{GJ/(pers}\cdot\text{yr)}$, $[E_G] = 28.0\,\text{GJ/t}$, $\kappa = 0.80$, $w_{\text{crit}} = 0.40$, $T_A = 8\,000\,\text{K}$.

### Entry 2: Ecological Stoichiometry Liebig Softmin & Lavoisier Harvest (`EcologicalStoichiometryEngine`)
* **Literature**: Sterner & Elser (2002); Loladze (2014, DOI `10.7554/eLife.02245`).
* **Runtime Closure**: Replaces the $C^0$ Liebig minimum with $C^\infty$ `softmin_8` and debits standing crop mass:
  $$L(\text{N},\text{P},\text{K}) = \operatorname{softmin}_8\!\left(\frac{\text{N}}{\text{N}_0},\, \operatorname{softmin}_8\!\left(\frac{\text{P}}{\text{P}_0}, \frac{\text{K}}{\text{K}_0}\right)\right), \qquad D_{\text{prot}}(\text{CO}_2) = 1 - 0.12\tanh\!\left(\frac{\max(0, \text{CO}_2 - 280)}{350}\right)$$
  $$\Delta M_{\text{harv}} = \min(0.50\,B_{\text{agr}},\; 0.12\,B_{\text{agr}}\,L\,D_{\text{prot}}\,\Delta t), \qquad \Delta F = 0.015\,\Delta M_{\text{harv}}$$

### Entry 3: Dimensional Stommel AMOC 2-Box Dynamics & Bipolar Seesaw (`ThermohalineStommelAMOCEngine`)
* **Literature**: Stommel (1961, DOI `10.3402/tellusa.v13i2.9491`); Broecker (1998); EPICA (2006).
* **Runtime Closure**: Dimensionalizes Stommel's 2-box ODE to orbital meltwater ($q_0 = 18.2\,\text{Sv}$, $\tau_T = 20\,\text{yr}$) without a 3D OGCM:
  $$q = C[\alpha_T(T_{\text{eq}} - T_{\text{sub}}) - \beta_S(S_{\text{eq}} - S_{\text{sub}})], \qquad \Delta T_{\text{North}} = \frac{-8.0}{1 + \exp((q - 8.0)/1.5)}, \qquad \Delta T_{\text{South}} = -0.22\,\Delta T_{\text{North}}$$

### Entry 4: Analytical Charney Vegetation-Albedo Fold Bifurcation (`CharneyVegetationAlbedoEngine`)
* **Literature**: Charney (1975, DOI `10.1002/qj.49710142802`); Claussen et al. (1999).
* **Runtime Closure**: $O(1)$ cusp-catastrophe closure ($\tau_V = 10\,\text{yr}$) reproducing mid-Holocene Green Sahara termination:
  $$\alpha(V) = 0.38 - 0.21 V, \qquad P_{\text{conv}}(V) = 1.65\,(0.38 - \alpha(V))\,P_{\text{base}}, \qquad \frac{dV}{dt} = \frac{\sigma(P; 200, 50) - V}{\tau_V}$$

### Entry 5: Hack Drainage-Area & Pedogenic Balance Closure (`StreamPowerErosionEngine` / `tier1_batch.rs`)
* **Literature**: Whipple & Tucker (1999, DOI `10.1029/1999JB900120`); Hack (1957); Heimsath et al. (1997); Montgomery (2007).
* **Runtime Closure**: Inverts Hack's law locally to avoid $O(N\log N)$ DEM routing and nets bedrock pedogenesis ($P_{\text{soil}} = 10^{-4}\,\text{m/yr}$):
  $$A_{\text{drainage}} = \left(\frac{L_{\text{stream}}}{1.40}\right)^{1/0.57}, \qquad \dot{E} = K_{\text{erod}} A_{\text{drainage}}^{0.5} S(z)\exp\!\left(-\frac{B_{\text{tot}}}{B_{\text{root}}}\right), \qquad \Delta z_{\text{net}} = \max(0, \dot{E}\Delta t - P_{\text{soil}}\Delta t)$$

### Entry 6: Continuous Tillage RUSLE $C$-Factor & Alluvial Replenishment (`DeforestationErosionEngine`)
* **Literature**: Wischmeier & Smith (1978); Renard et al. (1997); Montgomery (2007).
* **Runtime Closure**: Continuous $C_{\text{crop}}(k_{\text{pc}}) = 0.08 + 0.16\,\sigma(k_{\text{pc}}; 1200, 400)$ with humus/alluvial replenishment and wild-vs-cropland area conservation ($K_{\text{forest}} \propto 1 - 0.85\,f_{\text{work}}$ in `EnvironmentalKernel`):
  $$\text{SOC}_{k+1} = 2 + (\text{SOC}_k - 2)e^{-\lambda_{\text{erode}}\Delta t} + (0.012\,f_{\text{veg}} + 0.045\,f_{\text{alluvial}})(\text{SOC}_{\text{nat}} - \text{SOC}_k)\Delta t$$

### Entry 7: Discrete H3 Darcy-Boussinesq Groundwater Stencil (`AquiferDepletionEngine`)
* **Literature**: Darcy (1856); Wada et al. (2010, DOI `10.1029/2010GL044571`).
* **Runtime Closure**: $O(6)$ unstructured Ring-1 geodesic stencil $\sum_{j\in\text{Ring}_1(i)} T_{ij}(h_j - h_i)/d_{ij}$ with resolution-invariant areal pumping $W_i / A_{\text{cell},i}$ ($S_s = 0.01$).

### Entry 8: Continuous Pollution Assimilation, UV-B Response & Agronomic Ceilings (`EcologicalDegradationEngine`, `OzoneLayerDepletionEngine`, `EnvironmentalKernel`)
* **Literature**: Meadows et al. (1972); Steinhauser et al. (2014); Molina & Rowland (1974); Lieth (1975); Smil (2017).
* **Runtime Closure**:
  1. Continuous Michaelis-Menten pollution assimilation $\lambda(P) = 0.023105 + (0.80 - 0.023105)\frac{600}{600+P}$ merging fast chemical decay with $30\,\text{yr}$ $^{137}\text{Cs}$ radiotoxicity, driven solely by active `energyFire / cellAreaKm2`.
  2. Smooth Hill-2 UV-B crop attenuation $\lambda_{\text{UV-B}}(P) = 0.12\frac{(P/4000)^2}{1 + (P/4000)^2}$.
  3. Net edible dry-grain conversion $e_{\text{edible}} = 0.0105\,\text{GJ/kg}$ ($30\%$ hull/milling loss), riparian river-discharge moisture $P_{\text{river}} = 850\tanh(Q_{\text{river}}/450)\,\text{mm/yr}$ entering `effectiveMoisture`, area-scaled arable ceiling $Y_{\max} = 3.6\times 10^6 s_{\text{area}}\,\text{GJ/yr}$, granary spoilage $\lambda_{\text{spoil}} = 0.03\,\text{yr}^{-1}$, and vegetation C residence time $\tau_{\text{veg}} = 25 w_{\text{forest}} + 4(1 - w_{\text{forest}})\,\text{yr}$.

### Entry 9: Law 2 & Law 3 Bi-Class Embodied Exergy, Leontief Investment, Duty Cycle & Hubbert Extraction (`ActivityAllocationKernel`, `ThermodynamicCapitalKernel`, `WorldBuffer`)
* **Literature**: Smil (2017); Hammond & Jones (*ICE v2.0*); Krausmann et al. (2017); Ayres & Warr (2009); Allen (2009); Wrigley (2010); Hubbert (1956); Kelly (2013).
* **Runtime Closure**:
  1. **Pure First-Law Solow–Ayres–Krausmann Capital Formation & Bi-Class Embodied Exergy**: Because `usefulWorkFlux` $U_i$ is already labor-bounded via `operatorCapW`, gross physical investment is directly $I_{\text{gross}} = \min(0.45, \theta_{\text{craft}})\,U_{\text{net}}\,\Delta t / e_{\text{eff}}(\phi_{\text{conv}})$ with $U_{\text{net}} = \max(0, U_i - 0.85\,U_{\text{somatic}})$ and composite embodied exergy $e_{\text{eff}}(\phi_{\text{conv}}) = (1 - \phi_{\text{conv}})\cdot 6.0 + \phi_{\text{conv}}\cdot 25.0\,\text{MJ/kg}$ (zero duplicate labor ceiling or harmonic penalty), paired with Kelly (2013) mobility shelter turnover ($\delta_{\text{struct}} = 0.015 + 0.035\,d_{\text{maint}} + 0.45\,f_{\text{mob}}^3$, $\delta_{\text{conv}} = 0.045 + 0.055\,d_{\text{maint}} + 0.25\,f_{\text{mob}}^3$).
  2. **Fleet Duty Factor, Cooperative Hill Ignition & Hubbert Caps**: Continuous shaft power is bounded by the Smil fleet duty factor $0.008\,K_{\text{conv}}\psi_{\text{conv}}$ and operator workforce; annual extraction is bounded by $1.2\%/\text{yr}$ of local reserve stock and $\theta_{\text{extract}} N$. Fossil/nuclear ignition uses shared cooperative Hill functions ($H_6(\psi_{\text{conv}})\,H_{10}(L_I)$, see §6) gated symmetrically on `localFuelAccess` and `highDensityFuelAccess`.
  3. **Direct Hearth vs. Carnot Separation**: Surface-outcrop forge coal ($5\,\text{W/cap}\cdot f_{\text{outcrop}}$) and industrial hearth fuel substitution ($f_{\text{sub}} = 0.82\,g_{\text{steam}}\tanh((M_{\text{coal}} + M_{\text{gas}})/(8 N + 20))$) debit fossil fuels at direct thermal enthalpy ($1:1$).
  4. **Calendar-Free $T_0$ Seeding, Engel Priority & Allen-Wrigley Split**: `WorldBuffer.ensureBiClassCapitalInitialized()` initializes $\psi_{\text{conv},0}(\Pi_K)$, $I_0(\Pi_K)$, and the $\Delta^5$ activity simplex from standing crops and $\Pi_K$; `ThermodynamicCapitalKernel.initializeEquilibriumFluxes()` seeds $t_0$ combustion/work fluxes with zero stock debit; `ActivityAllocationKernel` applies the Stone-Geary/Engel food-scarcity shadow price $p_{\text{food}}(s_{\text{cal}})$ to food sectors; `allenRatio` incorporates the Wrigley wood-scarcity premium $1 + 0.90(1 - \tanh(W_{\text{wood}}/(8 N)))$; formal schooling $h^*$ separates pre-industrial scribal elites from mass industrial education.

### Entry 10: Law 4 4-Stage Leslie Demography, Wild Foraging, Crowding & Metapopulation SEIR (`DemographicKernel` / `demographic.rs`, `SpatialMetapopulationSEIREngine`)
* **Literature**: Leslie (1945); Coale & Demeny (1983); Galor & Weil (2000); Omran (1971); Cutler, Deaton & Lleras-Muney (2006); Holling (1959); Hatton et al. (2015); Anderson & May (1991); Diamond (1997); Codeço (2001).
* **Runtime Closure**:
  1. **4-Stage $L$-Stable Leslie Aggregation & Sanitation Know-How Coupling**: Stages `0–14`, `15–44`, `45–64`, `65+` with closed-form abridged life-table $e_0$ (including exact `l1 * 1.0 * lifespanScale` infant-survivor year), Cutler & Miller (2005) / Deaton (2013) sanitation know-how gating on `fClean` and `fSewer` ($g_{\text{san}} = \sigma(\log_{10}\Pi_I; 2.35, 0.25)$ + urban-density crowding scale $250\,\text{hab/km}^2$, synchronized 1-to-1 in Java and Rust so pre-industrial masonry does not inflate $e_0$ to $40+\,\text{yr}$ while preserving dense alluvial floodplains and 20th-century Global South gains), generational-lag perceived IMR ($\tau_{\text{gen}} = 25\,s_{\text{life}}\,\text{yr}$, initialized with pre-antibiotic memory offset $\min(0.32, q_0 + 0.24 f_{\text{med}})$ on mid-transition starts), and Galor-Weil human-capital fertility transition $1 - 0.30\,\frac{(h/9.5)^2}{1 + (h/9.5)^2}$.
  2. **Biophysical Wild Foraging**: Non-lignocellulosic edible fraction $\eta_{\text{edible}} = 5\times 10^{-4}$ on `biomassNatural`, Hatton $3/4$ game off-take $f_{\text{apex}} = 0.015\,\text{yr}^{-1}$, equatorial canopy/pathogen attenuation ($\le 0.45$), and imported granary stock included in carrying capacity $Q_{\text{avail}}$.
  3. **Scale-Invariant Crowding & Non-Rival Modern Medicine**:
     $$f_{\text{med,info}} = 0.78\,\sigma(\log_{10}(1+\Pi_I); 1.8, 0.35), \qquad f_{\text{med}} = \sigma(\log_{10}(1+\Pi_I); 2.25, 0.35)\,\sigma(\Pi_K; 6.0, 3.0)$$
     $$\mu_{\text{crowd}} = 0.016\,\tanh\!\left(\frac{\rho_{\text{pop}}}{250.0}\right)(1 - f_{\text{sewer}})\bigl(1 - 0.85\,f_{\text{med}}\bigr)$$
  4. **Metapopulation SEIR Sub-Stepping & Magnitude Scaling**: `SpatialMetapopulationSEIREngine` sub-steps $(S, E, I, R)$ at $\Delta t \le 2.0\,\text{d}$ with `edgeConductance`-weighted neighbor coupling, population-wide IFR ($\text{IFR} = \mu_v / (\gamma + \mu_v)$), Diamond agro-pastoral livestock pre-immunity ($R_{0,i} = 0.72\,\frac{\text{livestock}_i/N_i}{\text{livestock}_i/N_i + 0.18}\,N_i$) for `SMALLPOX`/`MEASLES`, Codeço sanitation attenuation, continuous post-wave immunity waning, and smooth historical event-magnitude scaling on $R_0$ and $\mu_v$ (`seedInfection`).

### Entry 11: Law 5 Anisotropic Conductance, Fossil Transport & Landauer-Tainter Knowledge Channel Ceiling (`NetworkFlowKernel`, `CultureKernel`)
* **Literature**: Bejan (1996, 2016); Kremer (1993); Henrich (2004); Spolaore & Wacziarg (2009); Landauer (1961); Tainter (1988).
* **Runtime Closure**: Area-normalized continuous Shannon-Landauer thermodynamic capacity ceiling (strictly decoupled from circular $\psi_{\text{conv}}$) paired with strictly conservative finite-volume overland and transoceanic advection ($\Phi_{ij} = -\Phi_{ji}$, including Hubbert-bounded coal/oil/gas pipelines and maritime tankers gated by edge fuel access):
  $$L_{I,\max} = 1.0 + 0.20\ln\!\left(1 + (N_{\text{local}} + N_{\text{nb}})\,r_{\text{res}}(s_{\text{area}})\,b_{\text{trade}}\right) + 4.50\,\frac{h_i^2}{h_i^2 + 49} + 1.85\ln\!\left(1 + \frac{\min(20\,000, P_{\text{useful,cap}})}{80}\right) \quad [\text{nats}]$$

### Entry 12: Law 6 Endogenous Polity Genesis & Khaldun–Turchin SDT (`PolityEvolutionEngine`)
* **Literature**: Ibn Khaldun (1377); Taagepera (1978); Tilly (1990); Turchin (2003, 2016); Turchin & Nefedov (2009); North, Wallis & Weingast (2009).
* **Runtime Closure**: Single-owner macro-polity updater (`Contract 4`) using resolution-invariant geodesic polity area $A_{\text{polity}} = \sum A_{\text{cell},i}$ and Khaldun–Turchin urban commercialization + elite-overproduction cohesion erosion:
  $$A^* = \operatorname{clamp}\!\left(0.78 - 0.28\,\text{overextension} - 0.25\max(0, G - 0.35) - 0.22\tanh(3.5\,\bar{\theta}_{\text{craft}}) - 0.14\tanh(\max(0, E - 1.0)) + 0.10\,\text{borderThreat},\; 0.20,\; 0.92\right)$$
  $$E^* = \operatorname{clamp}\!\left(0.75 + 1.8\max(0, G - 0.30)(1 - 0.45\,I_{\text{incl}}) + 0.45\,\text{overextension},\; 0.4,\; 3.5\right)$$
  $$\Psi = \operatorname{clamp}\!\left((1 - A)\max(0.25, E - 0.5)(0.35 + 0.45\,d_{\text{debt}} + 0.35\,\text{overextension} + 0.35\,\text{borderThreat}),\; 0,\; 1\right)$$

---

## 🏛️ 3. Tier 1 Auxiliary & Tier 2 Cliodynamic Engine Closures (Entries 13–19)

### Entry 13: Multi-Theory Capital & Forestry Non-Diluting Envelope (`TypeBEnginePassRunner`, `CollectiveEcologyAndSanitationOperator`)
* **Literature**: Krausmann et al. (2017); Smil (2017); Wiener (1948); Jacobsen & Adams (1958); Colborn (1996); Balcan et al. (2009).
* **Runtime Closure**: Overlapping positive Tier 2 capital derivatives combine via upper envelope $\Delta K^+_{\text{env}} = \max_e \Delta K^+_e$ and negative drags via lower envelope $\Delta K^-_{\text{env}} = \min_e \Delta K^-_e$ (similarly `minNegNatBio` for forestry), bounded by marginal net exergy surplus ($s_{\text{marg}} = 0.12$) with Krausmann material debits ($5\%$ metal, $7\%$ wood, $10\%$ clay). `CollectiveEcologyAndSanitationOperator` (Java + Rust `operators.rs`) owns strictly orthogonal processes (pollution abatement, salinization, ecotoxicology, corridor contagion, UHI, coastal inundation).

### Entry 14: Spatial Economic Closures (`KrugmanCorePeripheryEngine`, `VonThunenAgriculturalRingsEngine`, `PomeranzGreatDivergenceEngine`)
* **Literature**: Krugman (1991); von Thünen (1826); Pomeranz (2000); Wrigley (2010).
* **Runtime Closure**: $O(6)$ Ring-1 + Rest-of-World mean-field Dixit-Stiglitz decomposition; analytical circular Von Thünen disk integral; ghost-acreage wood savings $A_{\text{coal}} = M_{\text{coal}}\text{LHV}/y_{\text{wood}}$.

### Entry 15: Smooth Factor-Transition & Resource-Drag Closures (`LewisDualSectorTurningPointEngine`, `RicardoDifferentialLandRentEngine`, `DraftAnimalFodderAllocationEngine`, `World3HybridEngine`)
* **Literature**: Lewis (1954); Ricardo (1817); Wrigley (1988); Meadows et al. (1972).
* **Runtime Closure**: Direct Michaelis-Menten / physical-ratio transitions with area-scaled floors (`20.0 * areaScale`), zero internal `k_pc`/`piK` masking sigmoids (`AGENTS.md §7.2`), continuous mechanical power share $P/(P + 1400)$ for draft livestock retirement, and $L$-stable FCAOR decay.

### Entry 16: Thermodynamic Metallurgy & Entropic Dissipation Closures (`MetallurgyEnthalpyEngine`, `HotellingResourceDepletionEngine`, `KondratievSchumpeterLongWaveEngine`, `EntropicMetalDissipationEngine`)
* **Literature**: Kubaschewski et al. (1993); Smil (2016); Radivojević et al. (2010); Hotelling (1931); Kondratiev (1925); Bihouix (2014).
* **Runtime Closure**:
  * `MetallurgyEnthalpyEngine`: Intensive pyrotechnological furnace gate $\sigma(k_{\text{pc}}; 65, 12)$, $\Delta t$-invariant annual drawdown ceilings (`0.10 * dtYears` timber, `0.05 * dtYears` ore/coal), and direct enthalpy-divided furnace throughput $\dot{m}_{\text{worker}} = 120 + P_{\text{furnace,worker}}/\Delta H_{\text{smelt}}$ ($P_{\text{furnace,worker}} = \max(0, P_{\text{pc}} - 100)(0.40 + 0.035\,\psi_{\text{conv}})$), scaling continuously from bloomery to coke blast furnace to modern BOF/EAF and coupled into `metalExtractionFlux` via $(1 - e^{-2\Delta t_{\text{yr}}})$.
  * `KondratievSchumpeterLongWaveEngine`: Endogenous innovation-vs-capital gap $\ln(1+\Pi_I) - 0.85\ln(1+\Pi_K)$ with Lavoisier-bounded $4\%$ scrap recovery gated strictly on $\Delta K < 0$.
  * `EntropicMetalDissipationEngine`: Applies Bihouix dissipation strictly to in-use anthropogenic metal ($0.05\,K_i / 1000\,\text{t}$) with areal pollution $\Delta P_i = 0.10\,\Delta M_i / A_{\text{cell},i}$.

### Entry 17: Information & Combinatorial Growth Closures (`InformationEntropyEngine`, `ArthurCombinatorialTechnologyEngine`)
* **Literature**: Shannon (1948); Brillouin (1956); Arthur & Polak (2006).
* **Runtime Closure**: Grounds Shannon bandwidth $B_{\text{carrier}}(k_{\text{pc}}, p)$ in physical infrastructure/power and embodies Arthur combinatorial modules into conserved capital mass subject to the Entry 13 envelope.

### Entry 18: Asymmetric Cultural Affinity & Defensive Grievance (`CulturalEntity`, `WarDiplomacyEngine`)
* **Literature**: Shepard (1987); Axelrod (1997); Allport (1954).
* **Runtime Closure**: Extends symmetric homophily $s_{ij} = \exp(-d_{ij})$ with directed prestige/dogma affinity $A(i \to j)$ and $1.6\times$ $\Delta t_{\text{yr}}$-scaled war grievance asymmetry.

### Entry 19: Epoch-Raster Initialization & Duration-Distributed Historical Events (`PreComputeBiophysicalInitHelper`, `PreComputePhase`, `EventPhysicalImpactExecutor`)
* **Literature**: Jenny (1941); Post et al. (1982); Jobbágy & Jackson (2000); Krausmann et al. (2017); Sachs & Malaney (2002).
* **Runtime Closure**:
  * Initializes spatially heterogeneous natural SOC, soil depth, salinity, coastal upwelling fisheries, pathogen burden, finite surficial clay/limestone/silicate reserve ($5\,000\,\text{t/km}^2 \approx 8.85\,\text{Mt}$ per Res-4 cell, $\sim 0.3\%$ of a $1\,\text{m}$ sedimentary stratum), and uncompressed raster-weighted capital ($0.04 + 0.96\,r_{\text{tech}}^2$, mean-preserving across populated cells, identically $1.0$ on uniform rasters).
  * `PreComputePhase.applyEmpiricalDensityRaster` omits synthetic `p = 1` noise floors on sub-0.5-person raster pixels; `RegionalRasterBenchmarkExtractor` integrates regional high-res density rasters with exact spherical pixel areas.
  * `EventPhysicalImpactExecutor` distributes historical event impulses smoothly over their duration with Lavoisier-bounded SOC/capital accounting.

---

## 📊 4. Macro-Telemetry & Diagnostic Closures (Entries 20–23)

All macro-telemetry functions are strictly **read-only diagnostics** over conserved `WorldBuffer` SI fields and never feed back into simulation physics (`AGENTS.md` §5.1).

### Entry 20: Garrett-Lotka Exergy-Capital Index ($\Phi_{\text{exergy}}$) & Glacial ESS Albedo (`H3CellPhysicsAndStateHelper`, `TelemetryDagNodeHelper`)
* **Literature**: Garrett (2011); PALAEOSENS (2012).
* **Runtime Closure**: Diagnostic $\Phi_{\text{exergy}}(p, k_{\text{active}})$ and glacial ice-sheet albedo ESS factor $1 + 0.85\,\sigma(245 - C_{\text{CO}_2}; 0, 10)$ applied to Myhre $\text{CO}_2$ anomaly below $250\,\text{ppm}$.

### Entry 21: Three-Regime Information Speed, Uncapped Harley Freight, Climatic PNV Forest Cover & Trade Normalization (`TelemetryDagNodeHelper`, `CompiledTelemetryPlan`)
* **Literature**: Scheidel (2014); Standage (1998); Harley (1988); North (1958); Galor & Weil (2000); Smil (2017).
* **Runtime Closure**:
  * **Three-Regime Physical Information Speed & Standardized Coinage Gate**: Geometric transition from material couriers ($4\,\text{km/d}$ pedestrian $\to$ $+120\,\sigma(\bar{\psi}_{\text{conv}}; 14, 3)$ equestrian/maritime $\to$ $+650\,\sigma(\bar{\psi}_{\text{conv}}; 65, 10)$ steam/rail) to electromagnetic/digital networks ($2.5\times 10^8\,\text{km/d}$) governed by the $C^\infty$ Boltzmann population-weighted frontier hub estimator $L_{I,\text{frontier}} = \sum N_i e^{\min(20, 1.5 L_i)} L_i / \sum N_i e^{\min(20, 1.5 L_i)}$ ($f_{\text{em}} = \sigma(\bar{\psi}_{\text{conv}}; 80, 20)\,\sigma(L_{I,\text{frontier}}; 8.6, 0.45)$); standardized state coinage (`currencyDebasement`) jointly gated by smelting supply, frontier assaying/accounting know-how, and per-capita commercial flux density ($\sigma(M_{\text{cap}}; 0.85, 0.18)\,\sigma(L_{I,\text{frontier}}; 4.35, 0.22)\,\sigma(C_{\text{cap}}; 0.003, 0.0012)$).
  * **Uncapped Maritime Freight**: $C_{\text{freight}} = \max(10,\; 1418 / [(1 + 0.25\,\bar{G}_{\text{mar}})(1 + \bar{\psi}_{\text{conv}}/14)])$.
  * **Climatic PNV Forest Cover & Trade**: `deforestationRate` normalized against undisturbed climatic PNV (`EnvironmentalKernel.computePotentialNaturalBiomassTonnes`, alongside absolute `forestBiomassGt`); `globalTradeVolume` normalized against $9.0\times 10^8\,\text{GJ/yr}$ ($\approx 2\%$ of 1913 CE global primary energy crossing inter-hexagonal borders under the $\Delta t$-invariant EMA); `literacyRate` coupled to population-weighted `humanCapital` ($100\tanh(h/9.5)$); polity SDT metrics aggregated by polity population.

### Entry 22: Forager-Regime Milanovic IER Filter & Open-Access Dampened Apex Wealth Multiple (`CliodynamicFormulasRegistry`)
* **Literature**: Borgerhoff Mulder et al. (2009); Milanovic et al. (2011); Scheidel (2017); North, Wallis & Weingast (2009).
* **Runtime Closure**: Forager IER filter $\sigma(G; 0.24, 0.015)\,\sigma(\alpha; 1.15, 0.03)$, industrial open-access Gini compression, and sublinear $N_{\text{largest}}^{0.80}$ Pareto apex ratio $M_{\text{apex}}$.

### Entry 23: Fallback Macroeconomic Baselines (`CliodynamicFormulasRegistry`)
* **Literature**: Reinhart & Rogoff (2009); Stasavage (2011); Wrigley (2010); Sargent & Velde (2002).
* **Runtime Closure**: Used solely on unpopulated/static diagnostic snapshots when live `WorldBuffer` fluxes are absent: patrimonial sovereign debt baseline ($1.5\%$ GDP), pre-steam outcrop coal ceiling ($\le 1.5\%$), and imperial monetary purity bifurcation.

---

## ⚙️ 5. Numerical & Architectural Invariants

1. **Adaptive Time-Stepping (`AdaptiveTimeStepController`)**: Quantizes $\Delta t \in \{\text{1d}, \text{1wk}, \text{1mo}, \text{1qtr}, \text{1yr}, \text{5yr}, \text{10yr}, \text{25yr}\}$ with immediate 1-day zoom-in on acute cataclysms ($\ge 8.0$), 1-week zoom-in on major crises ($\ge 7.0$), scheduled-event pre-braking, and rate refinement on $|\dot{N}/N|$, $|\dot{K}/K|$, $|\dot{L}_I|$, preserving $\Delta t$-invariance via $L$-stable exponential integrators (`Contract 1`).
2. **Canonical Log-Space Knowledge (`informationBitsLog`, Java + Rust FFI)**: Stores $L_i = \ln(1 + I_i / I_0) \in [\ln 2, 690]\,\text{nats}$ directly in `WorldBuffer` and `WorldBufferRaw`, eliminating `float32` saturation across $10^3 \to 10^{300}\,\text{bits}$.
3. **Geodesic Scale Invariance (`SpatialSurfaceHelper`)**: All areal densities, storage caps, water half-saturations, crowding rates, and geological stocks scale strictly with exact spherical `WorldBuffer.cellAreaKm2[i]` (`Contract 3`, $<0.2\%$ divergence across Res 3 $\leftrightarrow$ Res 4).
4. **Single-Writer Ownership & Pre-Push Guardrails (`.githooks/pre-push`)**: `AlbedoClimateEngine` (Java) is the sole surface-temperature integrator with order-invariant publication flags (`isGreenhouseDeltaTPublished`, `isOrbitalDeltaTPublished`); `AtmosphericCirculationHadleyEngine` owns `energyWind`; `RenewableEnergyPhysicsEngine` owns `energySolar`; `EnvironmentalKernel` owns `biomassNatural`. Every push is gated by Rust release tests (`#![deny(dead_code, unused_imports, unused_variables)]`) + `mvn test -Pguardrails` (53 tests enforcing SPI registration, zero Type B `k_pc` masking sigmoids, sigmoid/Hill ratchets, Lavoisier conservation, and Madagascar R5 parity/determinism).

---

## 🔬 6. Exhaustive Audit Registry of Hill-$n$ Threshold Closures (Candidates for Future Law $G$ Reduction)

Because a steep Hill function $H_n(x; K) = \frac{x^n}{K^n + x^n} = \sigma(\ln x;\, \ln K,\, 1/n)$ is mathematically equivalent to a sigmoid in log-space, **every** Hill-$n$ ($n \ge 2$) call in the codebase is locked by `ArchitectureIntegrityAuditTest` and tracked here for future mechanistic reduction:

| File & Method | Observable $x$ | Half-Sat $K$ | Order $n$ | Role | Candidate Deeper Law $G$ to Replace It |
|---|---|---:|:---:|---|---|
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}$ [W/kg] | `34.0` | `6` | Steam engine ignition | Explicit boiler pressure & metallurgy tensile yield model |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $L_I$ [nats] | `5.85` | `10` | Steam/deep-mine know-how | Cumulative engineering repertoire percolation threshold |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}$ [W/kg] | `43.0` | `6` | Deep-shaft coal dewatering | Explicit Darcy groundwater inflow vs. shaft pump power balance |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}, L_I$ | `160.0`, `7.6` | `6`, `10` | Internal combustion / refinery | Distillation energy return & alloy thermal stress limit |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}, L_I$ | `1800.0`, `9.0` | `6`, `10` | Nuclear fission reactor | Isotope enrichment exergy barrier & neutron-physics repertoire |
| `ThermodynamicPrimeMoversEngine` ($t_0$ init only) | $\Pi_K$ | `0.385`–`120.0` | `2`, `4` | Initial $t_0$ power seeding | Direct $t_0$ inversion of Law 3 equilibrium |
| `OzoneLayerDepletionEngine` | Pollution $P$ | `4000.0` | `2` | UV-B DNA attenuation | Explicit stratospheric $\text{O}_3$ column photochemical ODE |
