# ⚖️ Central Registry of Universal Calibrations & Mesh Closures

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity, Observable State Invariants & Parsimonious Calibration Discipline*  
> *Tri-Document Ecosystem:*  
> 1. **Exhaustive Equations Encyclopedia (Zero Exceptions)**: [`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md) — **every single equation** executed by the engine without exception (Level 0 physics $\to$ Level 1 biophysics $\to$ Level 2 cliodynamics & telemetry).  
> 2. **Exceptions & Runtime Calibrations Only (This Document)**: **strictly** the departures, adjustments, and mesh closures added outside the original published papers that empirical runs proved necessary for a real discretized model to operate faithfully.  
> 3. **Accepted Residual Margins ($\delta / \varepsilon$)**: [`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`](KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md) — **only** the unmodeled residual margins of error, discretization/scale limits, historical contingencies, and epistemological boundaries (*a model remains a model*).

---

## 🎯 1. Purpose & Strict Inclusion Discipline

**Every equation** implemented in Ether lives in [`SIMULATION_EQUATIONS_AND_VARIABLES.md`](SIMULATION_EQUATIONS_AND_VARIABLES.md) without exception. Whenever an equation matches academic literature verbatim (e.g., Stefan-Boltzmann radiation, Clausius-Clapeyron moisture, Brown-Gillooly MTE, Myhre $\text{CO}_2$ forcing, Farquhar FvCB, Nordhaus DICE $\psi_2\Delta T^2$), it appears **only** there and is never listed here.

This registry isolates **strictly the exceptions to the original published equations** — what we had to add, adjust, or calibrate outside the original papers so that a real discretized H3 simulation runs stably and faithfully across all epochs:
1. **Macroscopic Mesh Closures**: Bridging individual-level, continuous-PDE, or monetary literature formulations onto conserved H3 hexagonal `WorldBuffer` SI fields (`kg`, `t`, `GJ`, `persons`) at $O(1)$ per cell.
2. **$C^\infty$ / $L$-Stable Numerical Regularizations**: Replacing $C^0$ kinks, discrete biome switches, or unstable Euler steps with smooth sigmoids/softplus and exact exponential integrators.
3. **Universal Cross-Scenario Calibrations**: Physically grounded closure constants (such as fleet duty factors, crowding disease rates, or Landauer-Tainter channel ceilings) validated across multiple independent historical epochs and moved out of the open limitations register once resolved.

---

## 🔬 2. Core Biophysical & Six Universal Laws Closures (Entries 1–12)

### Entry 1: Standard DEB Cohort Aggregation & Starvation Hazard (`DynamicEnergyBudgetEngine`)
* **Canonical Literature**: Kooijman (2010, *Dynamic Energy Budget theory*, DOI `10.1017/CBO9780511805400`); Hatton et al. (2015, *Science* 349); Cahill (1970, *NEJM* 282).
* **Canonical Published Formulation**: Individual-level ODEs tracking structural volume $V$, reserve density $e$, and maturity thresholds $E_H$ per organism.
* **Runtime Formulation**:
  $$\frac{dV}{dt} = \frac{\kappa \dot{p}_C - [\dot{p}_M] V}{[E_G]}, \qquad \frac{dE}{dt} = \dot{p}_A - \dot{p}_C, \qquad \mu_{\text{starv}} = \mu_{\max}\!\left(\frac{\max(0, \Delta V / V_{\text{healthy}})}{w_{\text{crit}}}\right)^2$$
* **Units & Closure**: $V$ [$\text{kg/cap}$], $E$ [$\text{GJ}$], $[\dot{p}_M] = 2.25\,\text{GJ/(pers}\cdot\text{yr)}$, $[E_G] = 28.0\,\text{GJ/t}$, $\kappa = 0.80$, $w_{\text{crit}} = 0.40$, $T_A = 8\,000\,\text{K}$. Aggregates individual DEB onto cellular cohorts at $O(1)$ without Verhulst $K$ caps.

### Entry 2: Ecological Stoichiometry Liebig Softmin & Lavoisier Harvest (`EcologicalStoichiometryEngine`)
* **Canonical Literature**: Sterner & Elser (2002, *Ecological Stoichiometry*); Loladze (2014, *eLife* 3:e02245, DOI `10.7554/eLife.02245`).
* **Canonical Published Formulation**: Non-differentiable Liebig minimum $Y = \min_k(R_k / R_{k,0})$ without explicit cellular standing-crop mass debit.
* **Runtime Formulation**:
  $$L(\text{N},\text{P},\text{K}) = \operatorname{softmin}_8\!\left(\frac{\text{N}}{\text{N}_0},\, \operatorname{softmin}_8\!\left(\frac{\text{P}}{\text{P}_0}, \frac{\text{K}}{\text{K}_0}\right)\right), \qquad D_{\text{prot}}(\text{CO}_2) = 1 - 0.12\tanh\!\left(\frac{\max(0, \text{CO}_2 - 280)}{350}\right)$$
  $$\Delta M_{\text{harv}} = \min(0.50\,B_{\text{agr}},\; 0.12\,B_{\text{agr}}\,L\,D_{\text{prot}}\,\Delta t), \qquad \Delta F = 0.015\,\Delta M_{\text{harv}}$$
* **Units & Closure**: $B_{\text{agr}}$ [$\text{kg}$], $\Delta F$ [$\text{GJ}$], $e_{\text{grain}} = 0.015\,\text{GJ/kg}$. Replaces $C^0$ Liebig kink with $C^\infty$ `softmin` and enforces Lavoisier standing-crop debit.

### Entry 3: Dimensional Stommel AMOC 2-Box Dynamics & Bipolar Seesaw (`ThermohalineStommelAMOCEngine`)
* **Canonical Literature**: Stommel (1961, *Tellus* 13:224, DOI `10.3402/tellusa.v13i2.9491`); Broecker (1998); EPICA (2006, *Nature* 444).
* **Canonical Published Formulation**: Dimensionless 2-box ODE with prescribed freshwater forcing $F$.
* **Runtime Formulation**:
  $$q = C[\alpha_T(T_{\text{eq}} - T_{\text{sub}}) - \beta_S(S_{\text{eq}} - S_{\text{sub}})], \qquad \Delta T_{\text{North}} = \frac{-8.0}{1 + \exp((q - 8.0)/1.5)}, \qquad \Delta T_{\text{South}} = -0.22\,\Delta T_{\text{North}}$$
  with baseline-anchored $L$-stable thermal relaxation toward $T_{\text{base}} + \Delta T_{\text{eq}}$ ($q_0 = 18.2\,\text{Sv}$, $\tau_T = 20\,\text{yr}$).
* **Units & Closure**: $q$ [$\text{Sv}$], $S$ [$\text{PSU}$], $\Delta T$ [$\text{K}$]. Dimensionalizes Stommel's box model to orbital meltwater without a 3D OGCM.

### Entry 4: Analytical Charney Vegetation-Albedo Fold Bifurcation (`CharneyVegetationAlbedoEngine`)
* **Canonical Literature**: Charney (1975, *QJRMS* 101:193, DOI `10.1002/qj.49710142802`); Claussen et al. (1999, *GRL* 26:2037).
* **Canonical Published Formulation**: Radiative-convective subsidence $\Delta w = -S_0\Delta\alpha / (c_p \Gamma)$ coupled to 3D atmospheric circulation.
* **Runtime Formulation**:
  $$\alpha(V) = 0.38 - 0.21 V, \qquad P_{\text{conv}}(V) = 1.65\,(0.38 - \alpha(V))\,P_{\text{base}}, \qquad \frac{dV}{dt} = \frac{\sigma(P; 200, 50) - V}{\tau_V}$$
* **Units & Closure**: $V \in [0, 1]$, $\alpha \in [0.17, 0.38]$, $P$ [$\text{mm/yr}$], $\tau_V = 10\,\text{yr}$. $O(1)$ cusp-catastrophe closure reproducing the mid-Holocene Green Sahara termination.

### Entry 5: Hack Drainage-Area & Pedogenic Balance Closure (`StreamPowerErosionEngine` / `tier1_batch.rs`)
* **Canonical Literature**: Whipple & Tucker (1999, *JGR* 104:17661, DOI `10.1029/1999JB900120`); Hack (1957); Heimsath et al. (1997, *Nature* 388:358); Montgomery (2007, *PNAS* 104:13268).
* **Canonical Published Formulation**: $\dot{E} = K A_{\text{DEM}}^m S^n$ evaluated over global recursive DEM flow-routing trees.
* **Runtime Formulation**:
  $$A_{\text{drainage}} = \left(\frac{L_{\text{stream}}}{1.40}\right)^{1/0.57}, \qquad \dot{E} = K_{\text{erod}} A_{\text{drainage}}^{0.5} S(z)\exp\!\left(-\frac{B_{\text{tot}}}{B_{\text{root}}}\right), \qquad \Delta z_{\text{net}} = \max(0, \dot{E}\Delta t - P_{\text{soil}}\Delta t)$$
  with $P_{\text{soil}} = 10^{-4}\,\text{m/yr}$ ($0.1\,\text{mm/yr}$ bedrock-to-soil pedogenic production) and $\text{SOC} \leftarrow \text{SOC}\cdot e^{-50\,\Delta z_{\text{net}}}$.
* **Units & Closure**: $A_{\text{drainage}}$ [$\text{km}^2$], $\dot{E}, P_{\text{soil}}$ [$\text{m/yr}$], $B_{\text{tot}}$ [$\text{t/km}^2$]. Avoids $O(N\log N)$ DEM routing and prevents undisturbed natural soil wipeout.

### Entry 6: Continuous Tillage RUSLE $C$-Factor & Alluvial Replenishment (`DeforestationErosionEngine`)
* **Canonical Literature**: Wischmeier & Smith (1978, RUSLE); Renard et al. (1997); Montgomery (2007, *PNAS* 104:13268).
* **Canonical Published Formulation**: Empirical crop-cover factor $C \in [0.05, 0.35]$ tabulated by discrete tillage technology (manual/ard vs. deep moldboard/mechanized plow).
* **Runtime Formulation**:
  $$C_{\text{crop}}(k_{\text{pc}}) = 0.08 + 0.16\,\sigma(k_{\text{pc}}; 1200, 400), \qquad \lambda_{\text{erode}} = \frac{P}{1000}\,0.075\,g_{\text{canopy/TRI}}(C_{\text{crop}})$$
  $$\text{SOC}_{k+1} = 2 + (\text{SOC}_k - 2)e^{-\lambda_{\text{erode}}\Delta t} + (0.012\,f_{\text{veg}} + 0.045\,f_{\text{alluvial}})(\text{SOC}_{\text{nat}} - \text{SOC}_k)\Delta t$$
* **Units & Closure**: $k_{\text{pc}}$ [$\text{kg/cap}$], $P$ [$\text{mm/yr}$], $\text{SOC}$ [$\text{tC/ha}$]. Smoothly distinguishes shallow pre-industrial tillage ($C \approx 0.08$) from deep mechanized plowing ($C \approx 0.24$) while accounting for pedogenic humus formation, river-valley silt replenishment, and physical land-area conservation between wild canopy and cultivated fields ($K_{\text{forest}} \propto 1 - 0.85\,f_{\text{work}}$ in `EnvironmentalKernel`).

### Entry 7: Discrete H3 Darcy-Boussinesq Groundwater Stencil (`AquiferDepletionEngine`)
* **Canonical Literature**: Darcy (1856); Wada et al. (2010, *GRL* 37:L20402, DOI `10.1029/2010GL044571`).
* **Canonical Published Formulation**: 2D Cartesian Boussinesq PDE $S_s \partial_t h = \nabla\cdot(T\nabla h) + R - W$.
* **Runtime Formulation**: Unstructured Ring-1 geodesic stencil $\sum_{j\in\text{Ring}_1(i)} T_{ij}(h_j - h_i)/d_{ij}$ with resolution-invariant areal pumping $W_i / A_{\text{cell},i}$ ($S_s = 0.01$).
* **Units & Closure**: $h_i, d_{ij}$ [$\text{m}$], $A_{\text{cell},i}$ [$\text{m}^2$], $W_i$ [$\text{mm/yr}$]. Exact $O(6)$ geodesic discretization (`Contract 3`).

### Entry 8: Continuous Pollution Assimilation, UV-B Response & Agronomic Ceilings (`EcologicalDegradationEngine`, `World3CouplingEngine`, `OzoneLayerDepletionEngine`, `EnvironmentalKernel`)
* **Canonical Literature**: Meadows et al. (1972); Steinhauser et al. (2014, *Sci. Total Environ.* 470:800); Molina & Rowland (1974); Teramura & Sullivan (1994); Lieth (1975); Carvalhais et al. (2014); Smil (2017).
* **Canonical Published Formulation**: Multi-compartment radionuclide decay series, multi-species stratospheric chemistry, and gross grain caloric content ($15\,\text{MJ/kg}$ with $\sim 30\%$ post-harvest/milling loss).
* **Runtime Formulation**:
  1. Continuous Michaelis-Menten pollution assimilation $\lambda(P) = 0.023105 + (0.80 - 0.023105)\frac{600}{600+P}$ merging fast chemical decay with $30\,\text{yr}$ $^{137}\text{Cs}$ radiotoxicity in one array, driven solely by active combustion `energyFire / cellAreaKm2`.
  2. Smooth Hill-2 UV-B crop attenuation $\lambda_{\text{UV-B}}(P) = 0.12\frac{(P/4000)^2}{1 + (P/4000)^2}$.
  3. Dry-grain net edible conversion $e_{\text{edible}} = 0.0105\,\text{GJ/kg}$ (accounting for $30\%$ hull/processing loss), alluvial riparian river-discharge moisture $P_{\text{river}} = 850\tanh(Q_{\text{river}}/450)\,\text{mm/yr}$ entering `effectiveMoisture` prior to Miami NPP (sustaining hyper-arid riverine floodplains such as the Nile and Tigris-Euphrates), area-scaled arable ceiling $Y_{\max} = 3.6\times 10^6 s_{\text{area}}\,\text{GJ/yr}$, granary spoilage $\lambda_{\text{spoil}} = 0.03\,\text{yr}^{-1}$, and vegetation C residence time $\tau_{\text{veg}} = 25 w_{\text{forest}} + 4(1 - w_{\text{forest}})\,\text{yr}$.
* **Units & Closure**: $A_{\text{cell}}$ [$\text{km}^2$], `energyFire` [$\text{GJ/yr}$], $e_{\text{edible}}$ [$\text{GJ/kg}$], $\lambda$ [$\text{yr}^{-1}$].

### Entry 9: Law 2 & Law 3 Pure-Flux Capital, Leontief Investment, Duty Cycle, Hubbert Extraction & Hearth Substitution (`ActivityAllocationKernel`, `ThermodynamicCapitalKernel`, `WorldBuffer`)
* **Canonical Literature**: Smil (2017, *Energy and Civilization*); Allen (2009, *The British Industrial Revolution*); Hubbert (1956); Chaisson (2001); Kleidon (2010); Krausmann et al. (2017).
* **Canonical Published Formulation**: Macroeconomic capital accumulation $I = sY - \delta K$ in monetary units, asset-level prime-mover utilization factors, and regional reserve depletion curves.
* **Runtime Formulation**:
  1. **Leontief Harmonic Investment & Mobility Shelter Depreciation**: $I_{\text{gross}} = \frac{I_{\text{exergy}} \cdot I_{\text{labor}}}{I_{\text{exergy}} + I_{\text{labor}} + \epsilon}$, with zero artificial craft floor (`craftWorkers = 0.55 * tCraft * N`), `workSurplusGJ` $= \min(0.45, 1.35\,\theta_{\text{craft}}) U_i \Delta t$, `laborBuildKg` $= (340 + 180\tanh(h_i / 6))\theta_{\text{craft}} N \Delta t$, structural depreciation $\delta_{\text{struct}} = 0.015 + 0.035\,d_{\text{maint}} + 0.45\,f_{\text{mob}}^3$ ($\sim 65\,\text{yr}$ sedentary masonry vs. $\sim 2\text{--}3\,\text{yr}$ nomadic camp per Kelly 2013), converter depreciation $\delta_{\text{conv}} = 0.045 + 0.055\,d_{\text{maint}} + 0.25\,f_{\text{mob}}^3$, and Richerson-Boyd-Bettinger Pleistocene cultivation stability $\exp(-6.0\,\sigma_{\text{clim}}^2)$ applied symmetrically in Laws 1 and 2 (plus perishable wild camp food storage capped at $0.6\,\text{GJ/cap}$).
  2. **Fleet Duty Factor, Cooperative Hill Ignition Thresholds & Hubbert/Labor Extraction Caps**: Continuous mechanical shaft power is bounded by the Smil fleet duty factor $0.008\,K_{\text{conv}}\psi_{\text{conv}}$ and operator workforce; annual geological extraction is bounded by $1.2\%/\text{yr}$ of local reserve stock and extraction-labor capacity (`thetaExtract * pop`). Primary fossil/nuclear accessibility uses steep cooperative Hill functions ($H_6(\psi_{\text{conv}})\,H_{10}(L_I)$ in `ThermodynamicCapitalKernel.computeFuelAccessProfile`), which are explicitly registered here as a macroscopic log-scale ignition closure (equivalent to a log-domain sigmoid preventing medieval steam leakage while remaining planet-agnostic and $C^\infty$).
  3. **Direct Hearth vs. Carnot Separation & Industrial Hearth Substitution**: Surface-outcrop forge coal ($5\,\text{W/cap}\cdot f_{\text{outcrop}}$) and industrial domestic hearth fuel substitution ($f_{\text{sub}} = 0.82\,g_{\text{steam}}\tanh((M_{\text{coal}} + M_{\text{gas}})/(8 N + 20))$) debit fossil fuels at direct thermal enthalpy ($1:1$) while shifting urban domestic heating from firewood to coal/gas, without dividing by Carnot $\eta_{\text{thermal}}$.
  4. **Calendar-Free $T_0$ Equilibrium Fluxes, Activity Simplex, Engel/Stone-Geary Priority & Wrigley-Allen Wood-Scarcity Wedge**: `WorldBuffer.ensureBiClassCapitalInitialized()` initializes $\psi_{\text{conv},0}(\Pi_K)$, $I_0(\Pi_K)$, and the reversible $\Delta^5$ activity simplex $(\theta_{\text{forage}}, \theta_{\text{past}}, \theta_{\text{agri}}, \theta_{\text{extract}}, \theta_{\text{craft}})$ smoothly from empirical standing crops (`biomassAgriculture`, `biomassLivestock`) and physical capital depth $\Pi_K$ (preventing annual-step Res 7 agrarian scenarios from wiping out standing crops on Tick 1 under a Paleolithic `88%` foraging default). `ActivityAllocationKernel` applies the Level 1 Stone-Geary / Engel food-scarcity shadow price $p_{\text{food}}(s_{\text{cal}}) = 1 + (0.25 + \operatorname{softplus}(s_{\text{cal}} - 1.15, 3.0))^{-1}(0.8 + R_{\text{craft}}/(R_{\text{food,max}} + e_{\text{basal}}))$ to food-producing sectors (with unweighted physical outputs for `realWageBasket`), preventing industrial labor from abandoning agriculture to starvation while releasing surplus labor smoothly as mechanization raises $s_{\text{cal}}$. `ThermodynamicCapitalKernel.initializeEquilibriumFluxes()` seeds instantaneous steady-state combustion and work fluxes at $t_0$ with zero stock debit. The Allen-Wrigley relative factor-price ratio incorporates the organic timber-scarcity premium $1 + 0.90(1 - \tanh(W_{\text{wood}}/(8 N)))$ (Wrigley 2010; Allen 2009), triggering 19th-century coal/steam takeoff in deforested coal basins (`allenRatio` midpoint $1.62$) while keeping forested antiquity/medieval empires coal-free. Formal schooling $h^*$ separates pre-industrial scribal elites ($0.45\,\theta_{\text{coord}}\,\sigma(\ln\Pi_I; 3.2, 0.65)$) from mass industrial schooling ($2.1(\theta_{\text{craft}} + 1.5\theta_{\text{coord}})\,\sigma(\psi_{\text{conv}}; 35, 12)\,\sigma(\ln\Pi_I; 5.4, 0.55)$).
* **Units & Closure**: $K_{\text{struct}}, K_{\text{conv}}$ [$\text{kg}$], $\psi_{\text{conv}}$ [$\text{W/kg}$], $U_i$ [$\text{GJ/yr}$], $h_i$ [$\text{yr}$]. Guarantees sub-unitary feedback gain, prevents spontaneous pre-industrial fossil runaway and industrial fuel exhaustion, and eliminates slow pre-industrial $k_{\text{pc}}$ erosion.

### Entry 10: Law 4 4-Stage Leslie Demography, Wild Foraging, Crowding Disease & Modern Medicine (`DemographicKernel` / `demographic.rs`)
* **Canonical Literature**: Leslie (1945); Siler (1979); Coale & Demeny (1983, Model West); Preston et al. (2001); Caldwell (1976); Galor & Weil (2000); Omran (1971); Cutler & Miller (2005); Holling (1959); Hatton et al. (2015); Tallavaara et al. (2018).
* **Canonical Published Formulation**: 100-year single-year age matrices, multispecies prey webs, and discrete historical epidemiological transition stages.
* **Runtime Formulation**:
  1. **4-Stage $L$-Stable Leslie Aggregation**: Stages `0–14`, `15–44`, `45–64`, `65+` with closed-form abridged life-table $e_0$, exact Lotka-Leslie reproductive survival $S_{\text{repro}} = (1 - \tilde{q}_0)\frac{\alpha_0}{\alpha_0+\mu_0}\frac{\alpha_1}{\alpha_1+\mu_1}$, generational-lag perceived IMR ($\tau_{\text{gen}} = 25\,s_{\text{life}}\,\text{yr}$), and Galor-Weil human-capital fertility transition $1 - 0.30\,\frac{(h/9.5)^2}{1 + (h/9.5)^2}$.
  2. **Biophysical Wild Foraging**: Non-lignocellulosic edible fraction $\eta_{\text{edible}} = 5\times 10^{-4}$ on `biomassNatural`, Hatton $3/4$ terrestrial game off-take $f_{\text{apex}} = 0.015\,\text{yr}^{-1}$, equatorial canopy/pathogen attenuation ($\le 0.45$), and imported granary stock included in carrying capacity $Q_{\text{avail}}$ (`Contract 3`).
  3. **Scale-Invariant Crowding Disease & Non-Rival Modern Medicine Diffusion**:
     $$f_{\text{med,info}} = 0.78\,\sigma(\log_{10}(1+\Pi_I); 1.8, 0.35), \qquad f_{\text{med}} = \sigma(\log_{10}(1+\Pi_I); 2.25, 0.35)\,\sigma(\Pi_K; 6.0, 3.0)$$
     $$\mu_{\text{crowd}} = 0.016\,\tanh\!\left(\frac{\rho_{\text{pop}}}{65.0}\right)(1 - f_{\text{sewer}})\bigl(1 - 0.88\max(f_{\text{med}}, f_{\text{med,info}})\bigr)$$
     reflecting Cutler, Deaton & Lleras-Muney (2006) that low-cost non-rival medical interventions (vaccines, antibiotics, ORT, chlorination) and Green Revolution fertilization ($\sigma(\Pi_K; 10.0, 4.0)$) diffuse across densely populated developing basins ($\Pi_K \ge 6$) before heavy Western underground sewage ($f_{\text{sewer}}$), curbing pre-industrial urban crowding overpopulation while reproducing the 1950–2025 global demographic boom.
* **Units & Closure**: $\rho_{\text{pop}}$ [$\text{pers/km}^2$], $\mu$ [$\text{yr}^{-1}$], $e_0, h_i$ [$\text{yr}$]. Synchronized 1-to-1 between Java and native Rust.

### Entry 11: Law 5 Anisotropic Conductance & Landauer-Tainter Knowledge Channel Ceiling (`NetworkFlowKernel`, `CultureKernel`)
* **Canonical Literature**: Bejan (1996, 2016); Kremer (1993); Henrich (2004); Spolaore & Wacziarg (2009); Landauer (1961); Tainter (1988).
* **Canonical Published Formulation**: Unbounded cumulative cultural recombination $\dot{I} \propto N_{\text{eff}} I^\beta$ without an energetic/institutional preservation ceiling.
* **Runtime Formulation**:
  $$L_{I,\max} = 1.0 + 0.20\ln\!\left(1 + \frac{N_{\text{local}} + N_{\text{nb}}}{s_{\text{area}}}\,b_{\text{trade}}\right) + 0.85\tanh\!\left(\frac{h_i}{8}\right) + 0.90\ln\!\left(1 + \frac{P_{\text{useful,cap}}}{100}\right) + 1.25\ln\!\left(1 + \frac{\psi_{\text{conv}}}{2}\right) \quad [\text{nats}]$$
  normalizing effective network size to canonical Res-4 cell area $s_{\text{area}}$ (`Contract 3`) via continuous Shannon-Landauer thermodynamic capacity (zero multi-tier era sigmoids), alongside strictly conservative finite-volume edge advection ($\Phi_{ij} = -\Phi_{ji}$, per-edge outflow $\le \frac{1}{6}$).
* **Units & Closure**: $I$ [$\text{bits/cap}$], $P_{\text{pc}}$ [$\text{W/cap}$]. Eliminates spontaneous pre-industrial knowledge runaway into steam engines during long agrarian simulations while preserving endogenous industrial takeoff once energy and craft specialization expand.

### Entry 12: Law 6 Endogenous Polity Genesis & Resolution-Invariant SDT (`PolityEvolutionEngine`)
* **Canonical Literature**: Ibn Khaldun (1377); Taagepera (1978); Tilly (1990); Turchin (2003, 2016); Turchin & Nefedov (2009); North, Wallis & Weingast (2009).
* **Canonical Published Formulation**: Secular-cycle asabiyyah, elite overproduction, and political stress index ($\Psi$) defined over discrete national accounts and dynastic histories.
* **Runtime Formulation**:
  * Resolution-invariant geodesic polity area $A_{\text{polity}} = \sum_{i\in\text{polity}} A_{\text{cell},i}$ (`Contract 3`) for logistical overextension $\text{overextension} = \max(0, \sqrt{A_{\text{polity}}}/L_{\text{proj}}(\psi_{\text{conv}}) - 0.85)$ and density-based polity nucleation ($\rho_{\text{pop}} \ge 1.5\,\text{pers/km}^2$).
  * Target cohesion $A^* = \operatorname{clamp}(0.82 - 0.25\,\text{overextension} - 0.30\max(0, G - 0.35) + 0.15\,\text{borderThreat}, 0.15, 0.95)$ with $L$-stable generational relaxation ($\tau = 20\,\text{yr}$).
  * Target elite overproduction $E^* = \operatorname{clamp}(0.60 + 2.2\max(0, G - 0.28)(1 - 0.55\,I_{\text{incl}}) + 0.40\,\text{overextension}, 0.30, 4.0)$, sociopolitical instability $\Psi = \operatorname{clamp}((1 - A)\max(0, E - 0.80)(0.35 + 0.45\,d_{\text{debt}} + 0.35\,\text{overextension}), 0, 1)$, and state capacity $C_{\text{state}} = \operatorname{clamp}(0.50\,F_{\text{fiscal}} + 0.30\,A + 0.20\,I_{\text{incl}}, 0.05, 1.0)$.
  * Single-owner invariant (`Contract 4`): `PolityEvolutionEngine` is the sole runtime updater of macro-polity $A, E, \Psi, C_{\text{state}}$ in `SimulationPipeline` (no overwrite by legacy `Polity.applyCliodynamicsEquations`).
* **Units & Closure**: $A_{\text{polity}}$ [$\text{km}^2$], $L_{\text{proj}}$ [$\text{km}$], $A, G, I_{\text{incl}}, F_{\text{fiscal}}, \Psi, C_{\text{state}} \in [0, 1]$.

---

## 🏛️ 3. Tier 2 Optional Cliodynamic Engine Closures (Entries 13–19)

### Entry 13: Multi-Theory Capital & Forestry Non-Diluting Envelope & Single-Owner Operator Unification (`TypeBEnginePassRunner`, `operators.rs`)
* **Canonical Literature**: Krausmann et al. (2017, *PNAS* 114:1880); Smil (2017); Ramankutty & Foley (1999); Wiener (1948); Jacobsen & Adams (1958); Colborn (1996); Balcan et al. (2009).
* **Runtime Formulation**:
  * Overlapping positive Tier 2 capital derivatives combine via upper envelope $\Delta K^+_{\text{env}} = \max_e \Delta K^+_e$ and negative drags via lower envelope $\Delta K^-_{\text{env}} = \min_e \Delta K^-_e$ (similarly `minNegNatBio` for Tier 2 forestry). Net positive deepening above Phase 1 replacement is bounded by remaining net exergy surplus above the $348\,\text{W/cap}$ somatic+hearth floor ($s_{\text{marg}} = 0.12$, $e_{\text{emb}} = 15\,\text{MJ/kg}$) and debits $5\%$ metal, $7\%$ wood, and $10\%$ clay in metric tonnes.
  * **Single-Layer Architecture (`Contract 4`)**: The Six Coupled Laws (`EnvironmentalKernel`, `ActivityAllocationKernel`, `ThermodynamicCapitalKernel`, `DemographicKernel`, `NetworkFlowKernel`, `PolityEvolutionEngine`) are the sole owners of primary NPP, labor allocation, capital/Gini/entropy, demography/crowding, trade/knowledge, and polity dynamics. The single remaining Stratum 2 operator (`CollectiveEcologyAndSanitationOperator`, Rust `operators.rs` bit 4) models strictly orthogonal processes: Wiener pollution abatement, Jacobsen-Adams arid salinization, Colborn ecotoxicology, Balcan corridor contagion, Oke urban heat island, Boserup hydrological retention, and IPCC coastal inundation.

### Entry 14: Spatial Economic Closures — Ring-1 Krugman, Von Thünen Disk & Pomeranz Subterranean Forest (`KrugmanCorePeripheryEngine`, `VonThunenAgriculturalRingsEngine`, `PomeranzGreatDivergenceEngine`)
* **Canonical Literature**: Krugman (1991); von Thünen (1826); Pomeranz (2000); Wrigley (2010).
* **Runtime Formulation**:
  * `KrugmanCorePeripheryEngine`: Replaces $O(N^2)$ all-pairs Dixit-Stiglitz price/wage matrix with an $O(6)$ Ring-1 + Rest-of-World mean-field decomposition.
  * `VonThunenAgriculturalRingsEngine`: Analytical circular hinterland disk integral $L_{\text{disk}}(c_{\text{eff}} R_{\text{ring}})$ on H3 cell area $A_{\text{cell}}$.
  * `PomeranzGreatDivergenceEngine`: Converts cellular coal stock via LHV into equivalent ghost-acreage wood savings $A_{\text{coal}} = M_{\text{coal}}\text{LHV}/y_{\text{wood}}$.

### Entry 15: Smooth Factor-Transition & Resource-Drag Closures (`LewisDualSectorTurningPointEngine`, `RicardoDifferentialLandRentEngine`, `DraftAnimalFodderAllocationEngine`, `World3HybridEngine`)
* **Canonical Literature**: Lewis (1954); Ricardo (1817); Wrigley (1988); Meadows et al. (1972).
* **Runtime Formulation**:
  * `LewisDualSectorTurningPointEngine` & `RicardoDifferentialLandRentEngine`: Continuous Michaelis-Menten / physical-ratio transitions over grain-per-capita marginal product $MP_{L,A}$ with area-scaled floors (`20.0 * areaScale`), zero internal `k_pc`/`piK` masking sigmoids (`AGENTS.md §7.2`).
  * `DraftAnimalFodderAllocationEngine`: Continuous mechanical power share $P/(P + 1400)$ partitioning draft traction vs. mechanization, retiring displaced livestock into `biomassNatural` pasture relief (zero meat-to-grain transmutation, zero `k_pc` masking sigmoids).
  * `World3HybridEngine`: Discretizes 0D tabular FCAOR onto areal metal density $M_{\text{metal}} / (50\,s_{\text{area}})$ with $L$-stable exponential decay.

### Entry 16: Pyrometallurgical & Entropic Dissipation Closures (`MetallurgyEnthalpyEngine`, `HotellingResourceDepletionEngine`, `KondratievSchumpeterLongWaveEngine`, `EntropicMetalDissipationEngine`)
* **Canonical Literature**: Radivojević et al. (2010); Hotelling (1931); Kondratiev (1925); Bihouix (2014).
* **Runtime Formulation**:
  * Intensive per-capita smelting gate $\sigma(k_{\text{pc}}; 65, 12)$ (`MetallurgyEnthalpyEngine`) and Hill furnace gate $k_{\text{pc}}^3/(k_{\text{pc}}^3 + 65^3)$ (`HotellingResourceDepletionEngine`) prevent Pleistocene smelting without calendar checks. `MetallurgyEnthalpyEngine` enforces $\Delta t$-invariant annual drawdown ceilings (`0.10 * dtYears` timber, `0.05 * dtYears` ore/coal, Contract 1) and couples smelted ore throughput into `WorldBuffer.metalExtractionFlux` ($\text{t/yr}$) via the identical $L$-stable relaxation $(1 - e^{-2\Delta t_{\text{yr}}})$ used by `ThermodynamicCapitalKernel`.
  * `KondratievSchumpeterLongWaveEngine`: Endogenous Schumpeter-Perez innovation-vs-capital gap $\ln(1+\Pi_I) - 0.85\ln(1+\Pi_K)$ with Lavoisier-bounded `4%` metal scrap recovery (< `5%` Krausmann construction share, strictly gated on $\Delta K < 0$).
  * `EntropicMetalDissipationEngine`: Applies Bihouix (2014) entropic dissipation strictly to the in-use anthropogenic metal stock ($M_{\text{in-use}} = 0.05\,K_i / 1000\,\text{t}$, Krausmann et al. 2017) rather than unmined geological ore reserves, with resolution-invariant areal pollution $\Delta P_i = 0.10\,\Delta M_i / A_{\text{cell},i}$ (`Contract 3`).
  * `RegionalRasterBenchmarkExtractor`: Integrates bounded high-resolution regional `density` rasters (`data/maps/ether/earth/regions/`) directly with exact spherical pixel areas for windowed 1D population ground-truth benchmarks before falling back to the global `2048×1024` raster.

### Entry 17: Information & Combinatorial Growth Closures (`InformationEntropyEngine`, `ArthurCombinatorialTechnologyEngine`)
* **Canonical Literature**: Shannon (1948); Brillouin (1956); Arthur & Polak (2006).
* **Runtime Formulation**: Grounds Shannon bandwidth $B_{\text{carrier}}(k_{\text{pc}}, p)$ in physical infrastructure/power and embodies Arthur combinatorial modules into conserved capital mass $dK/dt \propto N(1 + k_{\text{pc}}/120)^{1.35}$ (subject to Entry 13 envelope).

### Entry 18: Asymmetric Cultural Affinity & Defensive Grievance (`CulturalEntity`, `WarDiplomacyEngine`)
* **Canonical Literature**: Shepard (1987); Axelrod (1997); Allport (1954).
* **Runtime Formulation**: Extends symmetric homophily $s_{ij} = \exp(-d_{ij})$ with directed prestige/dogma affinity $A(i \to j)$ and $1.6\times$ $\Delta t_{\text{yr}}$-scaled war grievance asymmetry.

### Entry 19: Epoch-Raster Initialization & Duration-Distributed Historical Events (`PreComputeBiophysicalInitHelper`, `PreComputeClimateAndResourceHelper`, `EventPhysicalImpactExecutor`)
* **Canonical Literature**: Jenny (1941); Post et al. (1982); Jobbágy & Jackson (2000); Sachs & Malaney (2002).
* **Runtime Formulation**:
  * Initializes spatially heterogeneous natural SOC, soil depth, clay, salinity, coastal upwelling fisheries, pathogen mortality, and raster-weighted capital ($0.20 + 1.60 r_{\text{tech}}^{1.5}$, mean-preserving) from the 19-layer planetary rasters instead of uniform global constants.
  * Distributes historical event impulses smoothly over their duration with Lavoisier-bounded SOC/capital accounting (converting `capitalBonusGJ / 0.015` to kg with Krausmann raw-material debits).

---

## 📊 4. Macro-Telemetry & Diagnostic Closures (Entries 20–23)

All macro-telemetry functions are strictly **read-only diagnostics** over conserved `WorldBuffer` SI fields and never feed back into simulation physics (`AGENTS.md` §5.1).

### Entry 20: Garrett-Lotka Exergy-Capital Index ($\Phi_{\text{exergy}}$) & Glacial ESS Albedo (`H3CellPhysicsAndStateHelper`, `TelemetryDagNodeHelper`)
* **Canonical Literature**: Garrett (2011, *Climatic Change* 104:437); PALAEOSENS (2012, *Nature* 491:683).
* **Runtime Formulation**:
  $$\Phi_{\text{exergy}}(p, k_{\text{active}}) = 0.85 + 0.50\log_{10}\!\left(1 + \frac{k_{\text{active}}}{120}\right) + 0.70\log_{10}\!\left(1 + \frac{\operatorname{softplus}(p - 348, 5)}{250}\right)$$
  and glacial ice-sheet albedo ESS factor $1 + 0.85\,\sigma(245 - C_{\text{CO}_2}; 0, 10)$ applied to Myhre $\text{CO}_2$ anomaly below $250\,\text{ppm}$.

### Entry 21: Parallel Electromagnetic Information Velocity & Human-Capital Literacy (`CliodynamicFormulasRegistry`, `PostHocCliodynamicMetricDispatcher`)
* **Canonical Literature**: Scheidel (2014); Standage (1998); Galor & Weil (2000); van Zanden et al. (2014).
* **Runtime Formulation**:
  * **Parallel-Channel Information Speed**: Evaluates live fossil share directly from `WorldBuffer` fluxes (zero DAG ordering dependency) and replaces step thresholds with a single $C^\infty$ parallel superposition $(1 - \phi_{\text{wave}})v_{\text{mat}} + \phi_{\text{wave}} v_{\text{wave}}$ ($\phi_{\text{wave}} = \sigma(\text{fosPct}; 38, 6)$, courier floor $4\,\text{km/day}$ $\to$ equine relay $\le 114\,\text{km/day}$ $\to$ electromagnetic $10^7\text{--}10^8\,\text{km/day}$).
  * **Literacy Rate & Population-Weighted Polity SDT**: Couples `literacyRate` directly to population-weighted `WorldBuffer.humanCapital` $h_i$ [yr] (`100 * tanh(h / 9.5)`) and aggregates polity `asabiyyah`, `eliteOverproduction`, and `politicalInstability` weighted by polity population (`CompiledTelemetryPlan`) so micro-polities never dilute major empires.

### Entry 22: Forager-Regime Milanovic IER Filter & Open-Access Dampened Apex Wealth Multiple (`CliodynamicFormulasRegistry`, `PostHocCliodynamicMetricDispatcher`)
* **Canonical Literature**: Borgerhoff Mulder et al. (2009, *Science* 326:682); Milanovic et al. (2011, *Econ. J.* 121:255); Scheidel (2017); North, Wallis & Weingast (2009).
* **Runtime Formulation**:
  * **Forager IER Filter & Open-Access Compression**: $\sigma(G; 0.24, 0.015)\,\sigma(\alpha; 1.15, 0.03)$ ensures egalitarian foraging bands ($\alpha \approx 1$) report $\text{IER} \approx 0\%$, while $1 - 0.35\,\sigma(P; 1400, 450)\,\sigma(G; 0.52, 0.04)$ applies North-Wallis-Weingast open-access redistributive compression to industrial excess Gini.
  * **Open-Access Dampened Pareto Apex Ratio**:
    $$M_{\text{apex}} = 1 + 0.68\,G^2\,N_{\text{largest}}^{0.80}\,(\alpha - 1)^{0.65}\,\frac{\text{IER}}{100}\,D_{\text{open}}(P)$$
    where sublinear $N_{\text{largest}}^{0.80}$ and North-Wallis-Weingast open-access dampening $D_{\text{open}}(P)$ preserve Roman/medieval multiples ($\sim 10^5\times$) while preventing 19th/20th-century industrial empires from overshooting by $100\times$.

### Entry 23: Sovereign Debt Regime Baseline, Deep-Mine Fossil Lock & Bullion Purity (`CliodynamicFormulasRegistry`)
* **Canonical Literature**: Reinhart & Rogoff (2009); Stasavage (2011); Wrigley (2010); Bolt & van Zanden (2020); Sargent & Velde (2002).
* **Runtime Formulation**:
  * Patrimonial sovereign debt baseline anchored at $1.5\%$ GDP with smooth funded-debt transition above $\Phi \ge 1.12$.
  * Pre-steam outcrop coal ceiling ($\le 1.5\%$) and deep-mine dewatering lock $\sigma(\Phi; 2.05)$ preventing ancient coal takeoff without steam pumping.
  * Imperial monetary purity bifurcation $\sigma(S_{\text{capacity}} - S^*)$ separating strong fiscal-capacity bullion reforms from Gresham distress debasement.

---

## 📋 5. Compact Summary Matrix (Entries 1–23)

| # | Domain | Subsystem(s) | Core Literature | Runtime Closure / Universal Calibration |
|---:|---|---|---|---|
| **1** | Law 4 / Bio | `DynamicEnergyBudgetEngine` | Kooijman (2010) | $O(1)$ cohort $(V,E)$ ODE & quadratic starvation hazard |
| **2** | Law 1 / Eco | `EcologicalStoichiometryEngine` | Sterner & Elser (2002) | $C^\infty$ `softmin` Liebig & Lavoisier crop debit |
| **3** | Law 1 / Clim | `ThermohalineStommelAMOCEngine` | Stommel (1961) | Dimensional Sv 2-box AMOC & $-0.22$ Antarctic seesaw |
| **4** | Law 1 / Clim | `CharneyVegetationAlbedoEngine` | Charney (1975) | $O(1)$ Sahara vegetation-albedo cusp bifurcation |
| **5** | Law 1 / Geo | `StreamPowerErosionEngine` | Whipple & Tucker (1999) | Inverted Hack catchment area & $0.1\,\text{mm/yr}$ pedogenesis |
| **6** | Law 1 / Soil | `DeforestationErosionEngine` | Wischmeier & Smith (1978) | Continuous $C_{\text{crop}}(k_{\text{pc}})$ tillage & alluvial silt balance |
| **7** | Law 1 / Hydro | `AquiferDepletionEngine` | Darcy (1856), Wada (2010) | $O(6)$ Ring-1 geodesic Boussinesq stencil & areal pumping |
| **8** | Law 1 / Eco | `EcologicalDegradation`, `Ozone`, `EnvKernel` | Steinhauser (2014), Smil (2017) | Continuous Michaelis-Menten pollution, Hill-2 UV-B, $0.0105\,\text{GJ/kg}$ grain |
| **9** | Law 2 & 3 | `ActivityAllocation`, `ThermodynamicCapital` | Smil (2017), Allen (2009), Hubbert | Leontief investment, `0.008` duty factor, `1.2%/yr` Hubbert cap, hearth fuel sub |
| **10** | Law 4 | `DemographicKernel` / `demographic.rs` | Leslie (1945), Galor & Weil, Omran | 4-stage $L$-stable Leslie, wild foraging, crowding disease & modern medicine |
| **11** | Law 5 | `NetworkFlowKernel`, `CultureKernel` | Bejan, Henrich, Landauer, Tainter | Anisotropic $G_{ij}$, conservative edge flux & energetic knowledge ceiling |
| **12** | Law 6 | `PolityEvolutionEngine`, `Polity`, `Cliodynamics` | Turchin (2016), Taagepera (1978) | Area-invariant SDT asabiyyah, elite overproduction & strife threshold |
| **13** | Tier 2 Env | `TypeBEnginePassRunner` | Krausmann (2017), Smil (2017) | Upper/lower non-diluting envelopes & Carnot-Krausmann debits |
| **14** | Tier 2 Space | `Krugman`, `VonThunen`, `Pomeranz` | Krugman (1991), Pomeranz (2000) | Ring-1 + RoW Dixit-Stiglitz, analytical disk integral, ghost acreage |
| **15** | Tier 2 Econ | `Lewis`, `Ricardo`, `DraftAnimal`, `World3` | Lewis (1954), Meadows (1972) | $C^\infty$ physical-observable transitions & $L$-stable FCAOR decay |
| **16** | Tier 2 Mat | `Metallurgy`, `Hotelling`, `Kondratiev`, `MetalDiss` | Radivojević (2010), Bihouix (2014) | Intensive $k_{\text{pc}}$ smelting gate, $4\%$ scrap & areal dissipation |
| **17** | Tier 2 Info | `InformationEntropy`, `ArthurCombinatorial` | Shannon (1948), Arthur (2009) | Physical carrier bandwidth & embodied mass accumulation |
| **18** | Tier 2 Cult | `CulturalEntity`, `WarDiplomacyEngine` | Axelrod (1997), Allport (1954) | Directed prestige affinity & $1.6\times$ $\Delta t$-scaled war grievance |
| **19** | Init / Events | `PreCompute*Helper`, `EventPhysicalImpact` | Jenny (1941), Post (1982) | 19-layer raster spatialization & Lavoisier duration-distributed shocks |
| **20** | Telemetry | `H3CellPhysicsAndState`, `TelemetryDagNode` | Garrett (2011), PALAEOSENS (2012) | Read-only $\Phi_{\text{exergy}}$ diagnostic & glacial ESS albedo factor |
| **21** | Telemetry | `CliodynamicFormulasRegistry`, `Dispatcher` | Scheidel (2014), Galor & Weil | Parallel EM channel speed & `humanCapital`-coupled literacy |
| **22** | Telemetry | `CliodynamicFormulasRegistry`, `Dispatcher` | Milanovic (2011), North et al. (2009) | Forager IER filter & open-access dampened $N^{0.80}$ Pareto apex ratio |
| **23** | Telemetry | `CliodynamicFormulasRegistry` | Stasavage (2011), Wrigley (2010) | Patrimonial debt baseline, deep-mine lock & bullion purity bifurcation |

### Adaptive Time-Step, Log-Space Knowledge & Contract 3 Scale-Invariance Guarantee
* **Severity-Aware Quantized Adaptive Time-Stepping (`AdaptiveTimeStepController`)**: Smoothly quantizes $\Delta t \in \{\text{1d}, \text{1wk}, \text{1mo}, \text{1qtr}, \text{1yr}, \text{5yr}, \text{10yr}, \text{25yr}\}$ with immediate 1-day zoom-in on acute epidemics & extreme cataclysms ($\ge 8.0$), 1-week zoom-in on major crises ($\ge 7.0$), zero forced zoom-in on frequent local/chronicle events, hysteresis hold, scheduled-event pre-braking, and rate refinement on $|\dot{N}/N|$, $|\dot{K}/K|$, and $|\dot{L}_I|$, preserving exact $\Delta t$-invariance via $L$-stable exponential integrators (`Contract 1`).
* **Canonical $O(1)$ Log-Space Non-Rival Knowledge (`informationBitsLog`, Java + Rust FFI)**: Stores $L_i = \ln(1 + I_i / I_0) \in [\ln 2, 690]\,\text{nats}$ directly in `WorldBuffer` and `WorldBufferRaw` (eliminating `float32` saturation across $10^3 \to 10^{300}\,\text{bits}$ and eliminating per-cell `log1p`/`log10` calls across `DemographicKernel`, `ActivityAllocationKernel`, `NetworkFlowKernel`, `demographic.rs`, and `operators.rs`, with SI conversions centralized in `PhysicalUnitsHelper`).
* **Always-On Lossless Telemetry & SVG Report Curves (`FullTelemetryStreamWriter`, `TelemetryEvolutionChartGenerator`)**: Streams timestamped `(tick, year, month, day, dtDays)` scalar telemetry and dynamic custom equations to `telemetry_full.csv.gz` decoupled from spatial `SnapshotPolicy`, and renders companion multi-panel vector SVG evolution curves alongside Markdown reports.
* **Geodesic Area Invariance (`SpatialSurfaceHelper`)**: Every areal density, granary cap, water half-saturation, crowding disease rate, and resource deposit scales strictly with exact spherical `WorldBuffer.cellAreaKm2[i]` (`Contract 3`), verified to $<0.2\%$ divergence across H3 Res 3 $\leftrightarrow$ Res 4.
* **Unified Single Surface Temperature Integrator, Single-Writer Contracts & Anti-Sigmoid Ratchet (`AlbedoClimateEngine`, `ArchitectureIntegrityAuditTest`, `.githooks/pre-push`)**: All Tier 1 radiative forcings publish scalar anomalies to `WorldBuffer` (`globalGreenhouseDeltaTC`, `globalOrbitalDeltaTC`, `globalAmocNorthShiftC`, `globalAmocSouthShiftC`) and are summed once inside `AlbedoClimateEngine` (Java — never overwritten by Rust `tier1_batch.rs`) relative to $t_0$ reference offsets (`t0GhgShiftC`, `t0OrbitalShiftC`, `baselineAlbedoCache`). `AtmosphericCirculationHadleyEngine` owns `energyWind`, `RenewableEnergyPhysicsEngine` owns `energySolar`, `EnvironmentalKernel` owns `biomassNatural`, and `WorldBuffer.adjustCapitalMass` preserves bi-class `capitalStructural + capitalConverter == resourceCapital` closure. Every push is locally gated by `.githooks/pre-push` (`cargo build/test --release` with `#![deny(dead_code, unused_imports, unused_variables)]` + `mvn test -Pguardrails`, enforcing zero Type B `k_pc` masking sigmoids, strict non-increasing sigmoid/softmax ratchets, 100% Tier 1 & Tier 2 SPI registration, and a 10-year Madagascar H3 Res-5 full-stack parity/determinism/Polity/Lavoisier suite).
* **SEIR Metapopulation Sub-Stepping, Population-Wide IFR & Endemic/Sanitation Modulators (`SpatialMetapopulationSEIREngine`, `DemographicKernel` / `demographic.rs`)**: `SpatialMetapopulationSEIREngine` (Tier 1 SPI) sub-steps explicit $(S, E, I, R)$ compartments at $\Delta t \le 2.0\text{ d}$ with `edgeConductance`-weighted neighbor coupling, population-wide IFR calibration ($\text{IFR} = \mu_v / (\gamma + \mu_v)$ for `CHOLERA` ~1.4%, `INFLUENZA` ~0.25%, `COVID` ~0.41%, avoiding untreated hospital-CFR over-mortality), Diamond (1997) Michaelis-Menten agro-pastoral livestock-based endemic pre-immunity ($R_{0,i} = 0.72\,\frac{\text{livestock}_i/N_i}{\text{livestock}_i/N_i + 0.18}\,N_i$) for `SMALLPOX`/`MEASLES`, Codeço (2001) water/sanitation attenuation, and continuous post-wave immunity waning (`hasAnyRecovered`). `PreComputePhase.applyEmpiricalDensityRaster` omits the `p = 1L` noise floor on sub-0.5-person raster weights so high-resolution regional meshes (e.g. H3 Res 7) do not dump synthetic single-person settlements across arid desert cells. `TelemetryDagNodeHelper` and `MacroeconomicMetricsHelper` normalize `globalTradeVolume` against `4.5e9 GJ/yr` (~10% of 1913 CE global primary energy, Smil 2017). `DemographicKernel` initializes `perceivedImr` with a 25-year pre-antibiotic memory offset (`min(0.32, q0 + 0.14 * modernMedicine)`) on mid-transition starts (e.g. 1950 CE), centers the Becker/Galor-Weil quantity-quality sigmoid at mass secondary attainment ($h_0 = 9.5\text{ yr}$), and includes the exact `l1 * 1.0 * lifespanScale` infant-survivor year in abridged life-table $e_0$, synchronized with the 352-byte Rust FFI (`WorldBufferRaw`).

---

## 🔬 6. Exhaustive Audit Registry of Hill-$n$ Threshold Closures (Candidates for Future General Law $G$ Reduction)

Because a steep Hill function $H_n(x; K) = \frac{x^n}{K^n + x^n} = \sigma(\ln x;\, \ln K,\, 1/n)$ is mathematically equivalent to a sigmoid in log-space, **every** Hill-$n$ ($n \ge 2$) call in the codebase is explicitly tracked here and locked by `ArchitectureIntegrityAuditTest` so none can be added silently. Future reduction cycles aim to replace these macroscopic ignition thresholds with explicit mechanistic laws ($G$):

| File & Method | Observable $x$ | Half-Sat $K$ | Order $n$ | Role | Candidate Deeper Law $G$ to Replace It |
|---|---|---:|:---:|---|---|
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}$ [W/kg] | `34.0` | `6` | Steam engine ignition | Explicit thermodynamic boiler pressure & metallurgy tensile yield model |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $L_I$ [nats] | `5.85` | `10` | Steam/deep-mine know-how | Cumulative patent/engineering repertoire percolation threshold |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}$ [W/kg] | `43.0` | `6` | Deep-shaft coal dewatering | Explicit Darcy groundwater inflow vs. shaft pump power balance |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}, L_I$ | `160.0`, `7.6` | `6`, `10` | Internal combustion / refinery | Distillation energy return & alloy thermal stress limit |
| `ThermodynamicCapitalKernel.computeFuelAccessProfile` | $\psi_{\text{conv}}, L_I$ | `1800.0`, `9.0` | `6`, `10` | Nuclear fission reactor | Isotope enrichment exergy barrier & neutron-physics repertoire |
| `ThermodynamicPrimeMoversEngine` ($t_0$ init only) | $\Pi_K$ | `0.385`, `4.0`, `6.15`, `120.0`, fuel $K$ | `2`, `4` | Initial $t_0$ power seeding | Direct $t_0$ inversion of Law 3 equilibrium without $\Pi_K$ Hill curves |
| `OzoneLayerDepletionEngine` | Pollution $P$ | `4000.0` | `2` | UV-B DNA attenuation | Explicit stratospheric $\text{O}_3$ column photochemical ODE |
