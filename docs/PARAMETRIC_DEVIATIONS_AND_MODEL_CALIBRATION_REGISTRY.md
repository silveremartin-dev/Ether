# ⚖️ Central Registry of Model Calibrations & Literature Parametric Deviations (Type A' Closures)

> **Ether Cliodynamic & Planetary Simulation Laboratory**  
> *Standard: AGENTS.md §8 — Epistemic Integrity, Observable State Invariants & Parsimonious Deviation Discipline*  
> *Epistemic Status: Type A' Computational Closures & Algorithmic Mesh Adaptations (Between Category A Pure Bug Fixes and Category B Empirical Calibrations)*  
> *Scope: Strict and transparent documentation of only those mathematical adaptations, discrete-to-mesh closures, continuous $C^1$ relaxations, and physical state parameterizations where a published formulation was under-specified for macroscopic H3 execution or required an unavoidable $O(1)$ / conserved-stock reformulation.*

---

## 🎯 1. Purpose & Strict Registry Inclusion Criteria (Exceptions are NOT the Rule)

The foundational purpose of this registry is **epistemic transparency, parsimony, and algorithmic reproducibility**:
* **The Norm (`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`)**: Whenever an equation is well-specified in academic literature and implemented directly from published laws (e.g., Stefan-Boltzmann radiation, Clausius-Clapeyron moisture, Brown-Gillooly MTE $B_0 M^{3/4} e^{-E_a / k_B T}$, Bejan-Marden Constructal $M^{1/6}$ locomotion, Preston-Hubbell neutral biodiversity $S \propto A^{0.25}$, Kleidon Carnot atmospheric work, USLE soil loss, Domar-Bohn debt dynamics), it belongs **exclusively in the Canonical Equations Encyclopedia**. Direct scientific laws MUST NOT be logged as deviations.
* **The Exception Log (This Registry — Type A' Algorithmic & Mesh Closures)**: Sitting between Category A (pure code bugs) and Category B (systemic empirical calibrations), this document is strictly reserved for formulations where Ether **had to complete or adapt** the published expression to run deterministically on a conserved H3 hexagonal tensor mesh:
  1. **Under-Specified Macroscopic Closures**: The published paper operated over microscopic individuals, monetary prices, or asset-level machine geometries not stored in conserved `WorldBuffer` SI fields (`kg`, `t`, `GJ`, `persons`).
  2. **Unavoidable $O(1)$ / $C^1$ Numerical Reformulations**: Replacing computationally intractable $O(N^2)$ global matrices, recursive DEM trees, or 3D AGCMs with $O(1)$ analytical closures, or regularizing $C^0$ kinks ($\min$, piecewise switches) into $C^1$ smooth operators.
* **The Companion Limitations Register (`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md` — Categories B & C)**: Systematic macro-dynamical feedback drifts (Category B) and structural discretization limits or retrospective dataset incommensurabilities ($U^M \gg U^C$ in Maddison Geary-Khamis USD, Category C) are cataloged separately. Ad-hoc curve fitting or arbitrary calendar gating to force fit these limits is **strictly forbidden**.
* **Parsimony of Exceptions**: Entries in this registry are kept to the **strict minimum necessary** for physical closure and real-time mesh execution.

---

## 🔬 2. Category A: Tier 1 Biophysical, Thermodynamic & Geophysical Mesh Closures

### Entry 1: Standard Dynamic Energy Budget (DEB) Cohort Aggregation & Starvation Hazard
* **Subsystem**: `DynamicEnergyBudgetEngine.java`
* **Canonical Literature**: Kooijman, S. A. L. M. (2010). *Dynamic Energy Budget theory for metabolic organisation*. Cambridge University Press (DOI: `10.1017/CBO9780511805400`); Hatton, I. A., et al. (2015). *Science*, 349(6252), aac6284; Cahill, G. F. (1970). *NEJM*, 282(12), 668–675.
* **Canonical Published Formulation**: Microscopic individual ODE system tracking individual structural volume $V$, reserve density $e$, and maturity thresholds $E_H$ per organism.
* **Calibrated Simulation Formulation**:
  $$\frac{dV}{dt} = \frac{\kappa \dot{p}_C - [\dot{p}_M] V}{[E_G]}, \qquad \frac{dE}{dt} = \dot{p}_A - \dot{p}_C, \qquad \mu_{\text{starv}} = \mu_{\max} \left(\frac{\max(0, \Delta V / V_{\text{healthy}})}{w_{\text{crit}}}\right)^2$$
* **Physical Units**: $V$ [$\text{t/cell}$ or $\text{kg/cap}$], $E$ [$\text{GJ}$], $[\dot{p}_M] = 2.25\,\text{GJ/(person}\cdot\text{yr)}$, $[E_G] = 28.0\,\text{GJ/t}$, $\kappa = 0.80$, $w_{\text{crit}} = 0.40$, $T_A = 8\,000\,\text{K}$.
* **Root Cause of Divergence**: Aggregating Kooijman's individual-level state onto cellular demographic cohorts preserves mass-energy conservation at $O(1)$ per cell while replacing arbitrary Verhulst $K$ caps with $C^1$ structural catabolism.
* **Empirical Validation Grounding**: `Add-my-Pet` cross-taxa database ($>1\,000$ species); Keys et al. (1950) Minnesota Starvation Experiment; Cahill (1970).

---

### Entry 2: Ecological Stoichiometry Liebig Softmin & Lavoisier Caloric Harvest Closure
* **Subsystem**: `EcologicalStoichiometryEngine.java`
* **Canonical Literature**: Sterner, R. W., & Elser, J. J. (2002). *Ecological Stoichiometry*. Princeton University Press; Loladze, I. (2014). *eLife*, 3, e02245 (DOI: `10.7554/eLife.02245`).
* **Canonical Published Formulation**: Non-differentiable Liebig minimum $Y = \min_k(R_k / R_{k,0})$ without an explicit cellular standing-crop mass debit.
* **Calibrated Simulation Formulation**:
  $$L(\text{N}, \text{P}, \text{K}) = \operatorname{softmin}\!\left(\frac{\text{N}}{\text{N}_0}, \; \operatorname{softmin}\!\left(\frac{\text{P}}{\text{P}_0}, \frac{\text{K}}{\text{K}_0}, 8.0\right), \; 8.0\right), \qquad D_{\text{prot}}(\text{CO}_2) = 1 - 0.12 \tanh\!\left(\frac{\max(0, \text{CO}_2 - 280)}{350}\right)$$
  $$\Delta M_{\text{harv}} = \min(0.50\,B_{\text{agr}},\; 0.12\,B_{\text{agr}}\,L\,D_{\text{prot}}\,\Delta t), \qquad \Delta F = 0.015\,\Delta M_{\text{harv}}, \qquad \Delta B_{\text{agr}} = 0.20\,B_{\text{agr}}(L D_{\text{prot}} - 1)\Delta t - \Delta M_{\text{harv}}$$
* **Physical Units**: $B_{\text{agr}}, \Delta M_{\text{harv}}$ [$\text{kg}$], $\Delta F$ [$\text{GJ}$], $e_{\text{grain}} = 15.0\,\text{MJ/kg} = 0.015\,\text{GJ/kg}$, $\text{CO}_2$ [$\text{ppm}$].
* **Root Cause of Divergence**: Replaces the $C^0$ Liebig kink with a $C^\infty$ `softmin` and enforces Lavoisier mass conservation by debiting harvested calories directly from `biomassAgriculture`.
* **Empirical Validation Grounding**: FACE $\text{CO}_2$ enrichment trials; Loladze (2014); Myers et al. (2014).

---

### Entry 3: Dimensional Stommel AMOC 2-Box Dynamics & Bipolar Seesaw Closure
* **Subsystem**: `ThermohalineStommelAMOCEngine.java`
* **Canonical Literature**: Stommel, H. (1961). *Tellus*, 13(2), 224–230 (DOI: `10.3402/tellusa.v13i2.9491`); Broecker, W. S. (1998). *Paleoceanography*, 13(2), 119–121; EPICA Community Members (2006). *Nature*, 444, 195–198.
* **Canonical Published Formulation**: Dimensionless 2-box ODE $\dot{T} = -\tau_T^{-1}(T - T_e) - |q|T$, $\dot{S} = F - \tau_S^{-1}(S - S_e) - |q|S$ with prescribed constant freshwater forcing $F$.
* **Calibrated Simulation Formulation**:
  $$q = C \left[ \alpha_T (T_{\text{eq}} - T_{\text{sub}}) - \beta_S (S_{\text{eq}} - S_{\text{sub}}) \right], \qquad \Delta T_{\text{North}} = \frac{-8.0}{1 + \exp\!\left(\frac{q - 8.0}{1.5}\right)}, \qquad \Delta T_{\text{South}} = -0.22 \, \Delta T_{\text{North}}$$
* **Physical Units**: $q$ [$\text{Sv} = 10^6\,\text{m}^3/\text{s}$] ($q_0 = 18.2\,\text{Sv}$), $V_p = 250\,\text{Sv}\cdot\text{yr}$, $\tau_T = 20\,\text{yr}$, $\tau_{\text{diff}} = 500\,\text{yr}$, $S$ [$\text{PSU}$], $\Delta T$ [$\text{K}$].
* **Root Cause of Divergence**: Converts Stommel's dimensionless box system to physical Sverdrups coupled to orbital meltwater discharge and the EPICA $-0.22$ Antarctic seesaw without a 3D OGCM.
* **Empirical Validation Grounding**: NGRIP/GISP2 Greenland & EPICA Dome C ice-core records; Rahmstorf (1995).

---

### Entry 4: Analytical Charney Vegetation-Albedo Fold Bifurcation
* **Subsystem**: `CharneyVegetationAlbedoEngine.java`
* **Canonical Literature**: Charney, J. G. (1975). *Q. J. R. Meteorol. Soc.*, 101, 193–202 (DOI: `10.1002/qj.49710142802`); Claussen, M., et al. (1999). *Geophys. Res. Lett.*, 26(14), 2037–2040.
* **Canonical Published Formulation**: Coupled 3D atmospheric general circulation and dynamic vegetation models solving Navier-Stokes moisture convergence.
* **Calibrated Simulation Formulation**:
  $$\alpha(V) = 0.38 - 0.21 V, \qquad P_{\text{conv}}(V) = 1.65 \, (0.38 - \alpha(V)) \, P_{\text{base}}, \qquad \frac{dV}{dt} = \frac{\sigma(P; 200, 50) - V}{\tau_V}$$
* **Physical Units**: $V \in [0, 1]$, $\alpha \in [0.17, 0.38]$, $P$ [$\text{mm/yr}$], $\tau_V = 10.0\,\text{yr}$.
* **Root Cause of Divergence**: Compresses 3D monsoon-albedo coupling into an $O(1)$ cusp-catastrophe ODE per cell that reproduces the mid-Holocene African Humid Period termination from Milankovitch precession alone.
* **Empirical Validation Grounding**: ODP Site 658C marine dust cores (deMenocal et al. 2000); Lake Mega-Chad paleo-shorelines.

---

### Entry 5: Hack Drainage-Area Closure for Whipple-Tucker Stream Power Incision
* **Subsystem**: `StreamPowerErosionEngine.java`
* **Canonical Literature**: Whipple, K. X., & Tucker, G. E. (1999). *J. Geophys. Res.*, 104(B8), 17661–17674 (DOI: `10.1029/1999JB900120`); Hack, J. T. (1957). *USGS Prof. Paper 294-B*.
* **Canonical Published Formulation**: $\dot{E} = K A^m S^n$ evaluated over recursive global DEM flow-routing trees ($O(N \log N)$ per tick).
* **Calibrated Simulation Formulation**:
  $$\dot{E} = K_{\text{erod}} A_{\text{drainage}}^m S^n \exp\!\left(-\frac{B_{\text{nat}}}{B_{\text{root}}}\right), \qquad A_{\text{drainage}} = \left(\frac{L_{\text{stream}}}{1.40}\right)^{1/0.57}$$
* **Physical Units**: $\dot{E}$ [$\text{m/yr}$], $A_{\text{drainage}}$ [$\text{km}^2$], $m = 0.50, n = 1.00$, $K_{\text{erod}} = 1.2 \times 10^{-4}\,\text{yr}^{-1}$, $B_{\text{root}} = 3\,000\,\text{kg/ha}$.
* **Root Cause of Divergence**: Inverting Hack's scaling law yields local upstream catchment area in $O(1)$ without global topographic tree traversal.
* **Empirical Validation Grounding**: Whipple & Tucker (1999); Montgomery (2007) global erosion synthesis.

---

### Entry 6: Exergy-Coupled Solow-Swan Physical Capital Equilibrium & Lavoisier Stoichiometry
* **Subsystem**: `UrbanKernel.java` & `native/ether-core-native/src/urban.rs`
* **Canonical Literature**: Solow, R. M. (1956). *QJE*, 70(1), 65–94 (DOI: `10.2307/1884513`); Garrett, T. J. (2011). *Climatic Change*, 104(3), 437–455; Krausmann, F., et al. (2017). *PNAS*, 114(8), 1880–1885.
* **Canonical Published Formulation**: Monetary capital accumulation $\dot{K} = s A(t) K^\alpha L^{1-\alpha} - \delta K$ with an exogenous Solow residual $A(t)$ and no material mass balance.
* **Calibrated Simulation Formulation**:
  $$\dot{k}_{\text{pc}} = \delta_0 \, k^*(P_{\text{watts}}, B_{\text{agr}}, N) - \delta_{\text{eff}}(C) \, k_{\text{pc}}$$
  $$k^*_{\text{pow}} = 5 + 580 \tanh\!\left(\frac{\operatorname{softplus}(P_{\text{watts}} - 348, 0.2)}{38}\right) + 62 \left(\frac{\operatorname{softplus}(P_{\text{watts}} - 400, 0.1)}{100}\right)^{1.95}$$
  $$k^* = 5 + \left[(k^*_{\text{pow}} - 5)\,\sigma(N; 50, 15) + 145 \tanh\!\left(\frac{\max(0, B_{\text{agr}})}{180 N + 1}\right)\sigma(N; 50, 15)\right] \cdot \max(\sigma(B_{\text{agr}}; 150, 25), \sigma(P_{\text{watts}}; 520, 25))$$
  with Krausmann raw-material debits ($5\%$ `metalResource`, $7\%$ `woodResource`, $10\%$ `clayResource`) on positive net additions $\Delta K^+ > 0$.
* **Physical Units**: $k_{\text{pc}}, k^*$ [$\text{kg/person}$], $P_{\text{watts}}$ [$\text{W/person}$], $B_{\text{agr}}$ [$\text{kg}$], $\delta_0 = 0.04\,\text{yr}^{-1}$, $\delta_{\text{eff}}(C) \in [0.04, 0.075]\,\text{yr}^{-1}$.
* **Root Cause of Divergence**: Eliminates exogenous `technologyLevel` / $A(t)$ (`AGENTS.md` §5.1), prevents $K/N \to \infty$ divergence during demographic collapse, and enforces Lavoisier mass conservation across Java and Rust.
* **Empirical Validation Grounding**: Krausmann et al. (2017) global material stocks ($1900\text{–}2010$); Smil (2017); Maddison (2020).

---

### Entry 7: Single-Variable Two-Phase Chemical & Radioecological Decay Closure
* **Subsystems**: `EcologicalDegradationEngine.java`, `ThermodynamicMigrationEngine.java`
* **Canonical Literature**: UNSCEAR (2000); Steinhauser, G., Brandl, A., & Johnson, T. E. (2014). *Sci. Total Environ.*, 470, 800–817 (DOI: `10.1016/j.scitotenv.2013.10.029`).
* **Canonical Published Formulation**: Multi-nuclide Bateman decay series $A(t) = \sum_k A_{k,0} e^{-\lambda_k t}$ requiring $K$ separate spatial isotope arrays.
* **Calibrated Simulation Formulation**:
  $$P(t + \Delta t) = \max\!\left(0, \; \min(P(t), 1000)\cdot 0.92^{\Delta t_{\text{mo}}} - 1.2\,\Delta t_{\text{mo}}\right) + \max(0, P(t) - 1000)\exp\!\left(-\frac{\ln 2}{30.0}\,\Delta t_{\text{yr}}\right)$$
* **Physical Units**: $P$ [intensive ecotoxicity/radiotoxicity index], $T_{1/2} = 30.0\,\text{yr}$ ($^{137}\text{Cs}/^{90}\text{Sr}$), exclusion threshold $P_{\text{excl}} = 1\,500$.
* **Root Cause of Divergence**: Compresses fast chemical effluent attenuation and multi-decadal $^{137}\text{Cs}/^{90}\text{Sr}$ exclusion persistence into a single `float[] pollutionLevel` array in `WorldBuffer`.
* **Empirical Validation Grounding**: Chernobyl 30-km Exclusion Zone ($1986\text{–present}$) and Fukushima evacuation persistence (Steinhauser et al. 2014).

---

### Entry 8: Macroscopic Converter Capacity Parameterization ($k_{\text{pc}} \mapsto A_{\text{conv}}, T_H$)
* **Subsystems**: `ThermodynamicPrimeMoversEngine.java`, `RenewableEnergyPhysicsEngine.java`, `KummelAyresExergyEngine.java`
* **Canonical Literature**: Carnot, S. (1824); Betz, A. (1926); Shockley, W., & Queisser, H. J. (1961) (DOI: `10.1063/1.1736034`); Ayres, R. U., & Warr, B. (2009).
* **Canonical Published Formulation**: Carnot, Weisbach, Betz, and Shockley-Queisser laws express power and efficiency in terms of explicit machine swept areas $(A_{\text{rotor}}, A_{\text{PV}})$ and boiler temperatures $T_H$, which are unobservables at macroscopic H3 resolution without factory-level asset registries.
* **Calibrated Simulation Formulation**:
  Maps conserved physical capital per capita $k_{\text{pc}} = K_i / N_i$ smoothly via $C^1$ sigmoids onto installed hydraulic wheel efficiency ($k_{\text{pc}} \gtrsim 120\,\text{kg/cap}$), wind/boiler working temperatures $T_H \in [390, 1\,840]\,\text{K}$ ($k_{\text{pc}} \gtrsim 950\text{–}2\,800\,\text{kg/cap}$), and turbine/PV capture area ($k_{\text{pc}} \gtrsim 4\,500\text{–}5\,000\,\text{kg/cap}$), enforcing $E_{\text{wind}} = E_{\text{solar}} = 0.0\,\text{GJ/yr}$ when $N_i \le 0$ or $k_{\text{pc}} \le 0$ and debiting fuel stocks via $\text{LHV}_{\text{fuel}}$.
* **Physical Units**: $k_{\text{pc}}$ [$\text{kg/cap}$], $T_C, T_H$ [$\text{K}$], $\text{LHV}_{\text{wood}} = 15\,\text{GJ/t}$, $\text{LHV}_{\text{coal}} = 24\,\text{GJ/t}$, $\text{LHV}_{\text{oil}} = 42\,\text{GJ/t}$, $\text{LHV}_{\text{gas}} = 50\,\text{GJ/t}$.
* **Root Cause of Divergence**: Closes machine geometry from conserved `resourceCapital` without introducing a forbidden `technologyLevel` state variable (`AGENTS.md` §5.1).
* **Empirical Validation Grounding**: Smil (2017) prime-mover historical chronology; Ayres & Warr (2009) useful exergy series.

---

## 🏛️ 3. Category B: Tier 2 Cliodynamic, Macroeconomic & Diagnostic Closures

### Entry 9: Garrett-Lotka Emergent Exergy-Capital Index ($\Phi_{\text{exergy}}$)
* **Subsystems**: `H3CellPhysicsAndStateHelper.java`, `WorldBuffer.java`
* **Canonical Literature**: Garrett, T. J. (2011). *Climatic Change*, 104(3), 437–455 (DOI: `10.1007/s10584-010-9943-4`); Lotka, A. J. (1922). *PNAS*, 8(6), 147–151.
* **Canonical Published Formulation**: Linear global wealth-power proportionality $P(t) = \lambda_G W(t)$ expressed in 1990 market US dollars.
* **Calibrated Simulation Formulation**:
  $$\Phi_{\text{exergy}}(p, k_{\text{pc}}) = 0.85 + 0.50 \log_{10}\!\left(1 + \frac{k_{\text{active}}}{120.0}\right) + 0.70 \log_{10}\!\left(1 + \frac{\operatorname{softplus}(p - 348.0, 5.0)}{250.0}\right)$$
* **Physical Units**: $p$ [$\text{W/cap}$] ($p_{\text{somatic}} = 348\,\text{W/cap}$, Kleiber adult basal $97\,\text{W}$), $k_{\text{active}} \le k_{\max}(p)$ [$\text{kg/cap}$], $\Phi_{\text{exergy}}$ [dimensionless diagnostic].
* **Root Cause of Divergence**: Provides a read-only dimensionless thermodynamic index over SI observables without currency units or post-collapse $K/N$ blow-up.
* **Empirical Validation Grounding**: Garrett (2011); Krausmann et al. (2017); Maddison Project Database (2020).

---

### Entry 10: Discrete H3 Darcy-Boussinesq Groundwater Stencil Closure
* **Subsystem**: `AquiferDepletionEngine.java`
* **Canonical Literature**: Darcy, H. (1856); Wada, Y., et al. (2010). *Geophys. Res. Lett.*, 37(20), L20402 (DOI: `10.1029/2010GL044571`).
* **Canonical Published Formulation**: Continuous 2D PDE $S_s \frac{\partial h}{\partial t} = \nabla \cdot (T \nabla h) + R - W$ on structured Cartesian grids.
* **Calibrated Simulation Formulation**:
  $$\frac{\partial h_i}{\partial t} = \frac{1}{S_s} \left[ \sum_{j \in \text{Ring}_1(i)} T_{ij} \frac{h_j - h_i}{d_{ij}} + R_{\text{rech},i} - \frac{N_i w_{\text{crop}}(k_{\text{pc},i}) \eta_{\text{pump}}(p_i, k_{\text{pc},i})}{A_{\text{cell},i}} \right]$$
* **Physical Units**: $h_i$ [$\text{m}$], $A_{\text{cell},i}$ [$\text{m}^2$], $d_{ij}$ [$\text{m}$], $W_i$ [$\text{mm/yr}$], $S_s = 0.01$.
* **Root Cause of Divergence**: Discretizes lateral Boussinesq diffusion across unstructured geodesic H3 Ring-1 neighbors at $O(6)$ per cell with resolution-invariant areal pumping.
* **Empirical Validation Grounding**: UNESCO WHYMAP; FAO AQUASTAT; Wada et al. (2010).

---

### Entry 11: Physical Mass Embodiment of Arthur Combinatorial Evolution
* **Subsystem**: `ArthurCombinatorialTechnologyEngine.java`
* **Canonical Literature**: Arthur, W. B., & Polak, W. (2006). *Complexity*, 11(5), 23–31 (DOI: `10.1002/cplx.20130`); Arthur, W. B. (2009); Kremer, M. (1993). *QJE*, 108(3), 681–716.
* **Canonical Published Formulation**: Combinatorial growth over discrete abstract idea modules $dM_t / dt \propto N M_t^\alpha$ ($\alpha > 1$).
* **Calibrated Simulation Formulation**:
  $$\frac{dK}{dt} = \mu_{\text{comb}} N \left(1 + \frac{k_{\text{pc}}}{120.0}\right)^{1.35} \ln\!\left(1 + \frac{N}{100.0}\right) \frac{1}{1 + k_{\text{pc}} / 50\,000.0} - \delta_{\text{wear}} K$$
* **Physical Units**: $K$ [$\text{kg}$], $k_{\text{pc}}$ [$\text{kg/cap}$], $\mu_{\text{comb}} = 0.045\,\text{kg/(person}\cdot\text{yr)}$, $\delta_{\text{wear}} = 0.008\,\text{yr}^{-1}$.
* **Root Cause of Divergence**: Maps combinatorial variety onto conserved physical tool mass $K$ bounded by `TypeBEnginePassRunner`'s Carnot/Krausmann budget (`AGENTS.md` §4.2).
* **Empirical Validation Grounding**: Kremer (1993); Krausmann et al. (2017).

---

### Entry 12: Chalcolithic Pyrometallurgical Hill Gate for Hotelling Extraction
* **Subsystem**: `HotellingResourceDepletionEngine.java`
* **Canonical Literature**: Hotelling, H. (1931). *JPE*, 39(2), 137–175 (DOI: `10.1086/254195`); Radivojević, M., et al. (2010). *J. Archaeol. Sci.*, 37(11), 2775–2787.
* **Canonical Published Formulation**: Intertemporal exhaustible-resource extraction active for all $t \ge 0$.
* **Calibrated Simulation Formulation**:
  $$E_{\text{kiln}}(k_{\text{pc}}) = \frac{k_{\text{pc}}^3}{k_{\text{pc}}^3 + 65.0^3}, \qquad R_{\text{extract}} = 0.02 N \, E_{\text{kiln}}(k_{\text{pc}}) \cdot 2.5 \tanh\!\left(\frac{\ln(1 + k_{\text{pc}}/50)}{3.5}\right) \frac{M_{\text{ore}}}{M_{\text{ore}} + 100}$$
* **Physical Units**: $k_{\text{chalco}} = 65.0\,\text{kg/cap}$, $R_{\text{extract}}$ [$\text{t/yr}$], $M_{\text{ore}}$ [$\text{t}$].
* **Root Cause of Divergence**: Prevents unphysical Pleistocene ore depletion ($k_{\text{pc}} \approx 5\,\text{kg/cap} \implies E_{\text{kiln}} < 5 \times 10^{-4}$) without calendar date checks (`AGENTS.md` §5.2–5.3).
* **Empirical Validation Grounding**: Radivojević et al. (2010) Balkan Chalcolithic smelting onset ($\sim -5000\,\text{BCE}$).

---

### Entry 13: Physical Carrier Bandwidth Closure for Shannon Channel Capacity
* **Subsystem**: `InformationEntropyEngine.java`
* **Canonical Literature**: Shannon, C. E. (1948). *Bell Syst. Tech. J.*, 27(3), 379–423 (DOI: `10.1002/j.1538-7305.1948.tb01338.x`); Brillouin, L. (1956).
* **Canonical Published Formulation**: $C = B \log_2(1 + S/N)$ for a prescribed electrical bandwidth $B$ [$\text{Hz}$].
* **Calibrated Simulation Formulation**:
  $$B_{\text{carrier}}(k_{\text{pc}}, p) = 1.0 + 0.05\,k_{\text{pc}} + 0.002\,\left(\operatorname{softplus}(p - 348.0, 5.0)\right)^2, \qquad C = B_{\text{carrier}} \log_2\!\left(1 + \frac{10.0}{\mu_{\text{spatial}}}\right)$$
* **Physical Units**: $B_{\text{carrier}}$ [$\text{Hz}$], $C$ [$\text{bits/s}$], $k_{\text{pc}}$ [$\text{kg/cap}$], $p$ [$\text{W/cap}$].
* **Root Cause of Divergence**: Expresses carrier bandwidth continuously from road/print capital and exosomatic electric power without discrete media eras.
* **Empirical Validation Grounding**: Buringh & van Zanden (2009); ITU historical telegraph/telecom series.

---

### Entry 14: Cellular Caloric & Density Normalization of Turchin-Goldstone SDT ($\Psi_i$)
* **Subsystems**: `TurchinGoldstoneSDTEngine.java`, `SimulationMetricsAggregator.java`
* **Canonical Literature**: Goldstone, J. A. (1991); Turchin, P. (2016). *Ages of Discord*. Beresta Books.
* **Canonical Published Formulation**: National-level dimensionless product $\Psi = (w_0/w)(N_{\text{urb}}/N) \cdot (e/e_0)(y_e/y_0) \cdot (D/R)$ over monetary wages and tax ledgers.
* **Calibrated Simulation Formulation**:
  $$\text{MMP}_i = \max\!\left(0.2,\; \frac{1.9}{\max(0.2, E_{\text{cal},i}/N_i)} \tanh\!\left(\frac{\rho_i}{150}\right)\right), \qquad \text{EMP}_i = \max\!\left(0.2,\; \left(\frac{\max(0, G_i - 0.25)}{0.20}\right)^2\right)$$
  $$\text{SFD}_i = \max\!\left(0.2,\; \frac{0.76}{\max(0.2, E_{\text{cal},i}/N_i)} \tanh\!\left(\frac{k_{\text{pc},i}}{800}\right)\right), \qquad \Psi_i = \text{MMP}_i \cdot \text{EMP}_i \cdot \text{SFD}_i$$
* **Physical Units**: $E_{\text{cal},i}/N_i$ [$\text{GJ/(person}\cdot\text{yr)}$], $\rho_i = N_i / A_{\text{cell},i}$ [$\text{hab/km}^2$], $G_i \in [0, 1]$.
* **Root Cause of Divergence**: Evaluates SDT locally on conserved cellular calories and geodesic density without unbounded division-by-zero singularities.
* **Empirical Validation Grounding**: Seshat Global History Databank; Turchin & Nefedov (2009) *Secular Cycles*.

---

### Entry 15: Krugman Core-Periphery Ring-1 + Rest-of-World Mean-Field Decomposition
* **Subsystem**: `KrugmanCorePeripheryEngine.java`
* **Canonical Literature**: Krugman, P. (1991). *JPE*, 99(3), 483–499 (DOI: `10.1086/261763`); Fujita, M., Krugman, P., & Venables, A. J. (1999).
* **Canonical Published Formulation**: All-pairs $R \times R$ Dixit-Stiglitz price index $G_i = [\sum_{j=1}^R \lambda_j T_{ji}^{1-\sigma}]^{\frac{1}{1-\sigma}}$ and wage equation ($O(N^2)$ per tick).
* **Calibrated Simulation Formulation**:
  Evaluates Krugman's exact $(G_i, w_i, \omega_i = w_i G_i^{-\mu_M})$ ($\sigma = 4.0$, $\mu_M = 0.40$) over $\mathcal{N}_i = \{i\} \cup \text{Ring}_1(i) \cup \{0_{\text{RoW}}\}$ using geodesic centroid spacing $d_{ij} = \sqrt{\frac{2}{\sqrt{3}} A_{\text{cell},i}}$, areal shares $\lambda_j \propto K_j / A_j$, and symmetric reference normalization $(G_{\text{sym},i}, w_{\text{sym},i})$.
* **Physical Units**: $A_{\text{cell},i}$ [$\text{km}^2$], $d_{ij}$ [$\text{km}$], $\tau_0 = 0.004\,\text{km}^{-1}$, $\gamma_K = 0.12\,\text{yr}^{-1}$.
* **Root Cause of Divergence**: Reduces $O(N^2)$ global pairwise summation across $2.88 \times 10^5$ H3 cells to $O(6) = O(1)$ per cell while preserving Krugman's exact functional equations and `Contract 3` area invariance.
* **Empirical Validation Grounding**: Krugman (1991); Scheidel ORBIS (2014); Maddison (2020).

---

### Entry 16: Resolution-Invariant Areal Metal Dissipation Concentration
* **Subsystems**: `EntropicMetalDissipationEngine.java`, `InfrastructureEnergyEngine.java`
* **Canonical Literature**: Bihouix, P. (2014); Baccini, P., & Brunner, P. H. (2012). *Metabolism of the Anthroposphere*. MIT Press.
* **Canonical Published Formulation**: Global 0D dissipated metal inventory $\Delta M = M_0(1 - e^{-\lambda t})$ without spatial areal normalization.
* **Calibrated Simulation Formulation**:
  $$\Delta P_i = 0.10 \cdot \frac{\Delta M_i}{A_{\text{cell},i}}, \qquad \lambda_{\text{diss}} = 0.015\,\text{yr}^{-1}$$
* **Physical Units**: $\Delta M_i$ [$\text{t}$], $A_{\text{cell},i}$ [$\text{km}^2$], $\Delta P_i$ [$\text{pollution units/km}^2$].
* **Root Cause of Divergence**: Dividing extensive dissipated metal mass by `cellAreaKm2[i]` guarantees identical intensive ecotoxicity across H3 Resolutions 4–7 (`Contract 3`).
* **Empirical Validation Grounding**: Baccini & Brunner (2012); USGS mineral dissipation balances.

---

### Entry 17: Physical Corn-Wage Ricardian Profit-Squeeze Closure
* **Subsystem**: `RicardoDifferentialLandRentEngine.java`
* **Canonical Literature**: Ricardo, D. (1817); Samuelson, P. A. (1959). *QJE*, 73(1), 1–35 (DOI: `10.2307/1883825`).
* **Canonical Published Formulation**: Monetary corn-price rent and profit squeeze $r = r_0(1 - w_{\text{sub}}/MP_L)$ with hard cutoff at $MP_L = w_{\text{sub}}$.
* **Calibrated Simulation Formulation**:
  $$MP_{L,i} = \beta_A \frac{B_{\text{agr},i}}{N_i}, \qquad \theta_w = \frac{w_{\text{sub}}}{MP_{L,i}}, \qquad s_R = \frac{\operatorname{softplus}(\theta_w - 1, 0, 8.0)}{1 + \operatorname{softplus}(\theta_w - 1, 0, 8.0)}$$
  driving $\Delta K_i = -0.035\,s_R\,K_i\,\Delta t$ and $\Delta G_i = +0.02\,s_R\,\Delta t$ above landed estate threshold $k_{\text{pc},i} \ge 40\,\text{kg/cap}$.
* **Physical Units**: $\beta_A = 0.65$, $w_{\text{sub}} = 0.78\,\text{kg/cap}$ standing crop norm, $k_{\text{floor}} = 40\,\text{kg/cap}$.
* **Root Cause of Divergence**: Formulates Samuelson's Ricardian stationary squeeze directly over physical standing grain and population stocks with $C^\infty$ `softplus` sharpness $8.0$.
* **Empirical Validation Grounding**: Clark (2007) English agricultural land rents ($1200\text{–}1850$).

---

### Entry 18: Smooth $C^\infty$ Lewis & Ranis-Fei Dual-Sector Commercialization Closure
* **Subsystem**: `LewisDualSectorTurningPointEngine.java`
* **Canonical Literature**: Lewis, W. A. (1954). *Manchester School*, 22(2), 139–191 (DOI: `10.1111/j.1467-9957.1954.tb00021.x`); Ranis, G., & Fei, J. C. H. (1961). *AER*, 51(4), 533–565.
* **Canonical Published Formulation**: Piecewise two-sector wage switch $w = \max(\bar{w}_S, MP_{L,A})$ creating a $C^0$ derivative kink at $MP_{L,A} = \bar{w}_S$.
* **Calibrated Simulation Formulation**:
  Evaluates $MP_{L,A} = 0.65\,(B_{\text{agr},i} + 1)/N_i$ against $\bar{w}_S = 0.65$ via smooth logistic transitions across early industrial widening ($k_{\text{pc}} \ge 80\,\text{kg/cap}$) and post-turning-point labor-scarce mechanization ($k_{\text{pc}} \ge 250\,\text{kg/cap}$, $\text{Trade} \ge 20$).
* **Physical Units**: $B_{\text{agr},i}$ [$\text{kg}$], $k_{\text{pc},i}$ [$\text{kg/cap}$].
* **Root Cause of Divergence**: Regularizes the Ranis-Fei commercialization kink onto single-cell `WorldBuffer` state arrays (`AGENTS.md` §5.2).
* **Empirical Validation Grounding**: Ranis & Fei (1961); Minami (1973) Japanese Lewis turning point.

---

### Entry 19: Elapsed-Phase Kondratiev-Schumpeter Long Wave & Scrap Metal Recovery
* **Subsystem**: `KondratievSchumpeterLongWaveEngine.java`
* **Canonical Literature**: Kondratiev, N. D. (1925); Schumpeter, J. A. (1939). *Business Cycles*. McGraw-Hill.
* **Canonical Published Formulation**: Qualitative/statistical $48\text{–}60\,\text{yr}$ price and fixed-asset investment waves without explicit physical scrap mass accounting.
* **Calibrated Simulation Formulation**:
  $$W_k(\tau, k_{\text{pc}}) = \sin\!\left(\frac{2\pi (\tau \bmod 52.0)}{52.0}\right) \cdot \sigma(k_{\text{pc}}; 120.0, 30.0), \qquad \Delta K = (0.015 + 0.025 W_k) K \Delta t$$
  When $W_k < -0.50$, creative-destruction scrapping deducts $\delta_s = 0.015 |W_k| \Delta t$ from $K$ and returns $15\%$ of scrapped mass to `metalResource` via `PhysicalUnitsHelper.kgToMetricTonnes`.
* **Physical Units**: $T_K = 52.0\,\text{yr}$ elapsed integration time $\tau$ (zero calendar-year reference), $k_{\text{floor}} = 120.0\,\text{kg/cap}$, $f_{\text{scrap}} = 0.15$.
* **Root Cause of Divergence**: Anchors Schumpeterian creative destruction in calendar-free elapsed infrastructure age and Lavoisier scrap recovery (`Contract 1 & 2`).
* **Empirical Validation Grounding**: Kondratiev (1925); Freeman & Louçã (2001).

---

### Entry 20: Cellular Pomeranz-Wrigley Subterranean Forest & Organic Involution Closure
* **Subsystem**: `PomeranzGreatDivergenceEngine.java`
* **Canonical Literature**: Pomeranz, K. (2000). *The Great Divergence*. Princeton University Press; Wrigley, E. A. (2010). *Energy and the English Industrial Revolution*. Cambridge University Press.
* **Canonical Published Formulation**: Comparative regional land-equivalence balances ($A_{\text{ghost,coal}} = E_{\text{coal}} / y_{\text{wood}}$) contrasting Britain and the Yangtze Delta.
* **Calibrated Simulation Formulation**:
  $$A_{\text{coal},i} = \frac{M_{\text{coal},i} \cdot \text{LHV}_{\text{coal}}}{y_{\text{wood}}}, \qquad \Phi_{\text{coal},i} = \sigma(A_{\text{coal},i}; A_0, s_A)\,(1 - \sigma(\mu_i; 0.70, 0.15))$$
  $$\Omega_{\text{div},i} = \Phi_{\text{coal},i}\left(1 + 0.80\,\sigma(\text{Trade}_i; 25, 5)\,\sigma(k_{\text{pc},i}; 100, 30)\right)$$
  driving industrial capital breakout when $\Omega_{\text{div},i} > 0.15$, versus organic-economy involution drag and domestic woodland firewood drawdown ($\Delta B_{\text{nat},i} = -0.012(1 - \Phi_{\text{coal},i}) B_{\text{nat},i}\Delta t$) when mineral coal is inaccessible.
* **Physical Units**: $\text{LHV}_{\text{coal}} = 24\,\text{GJ/t}$, $y_{\text{wood}} = 7\,500\,\text{GJ/(km}^2\cdot\text{yr)}$, $A_0 = 1.60\,\text{km}^2$ ($M_{\text{coal}} = 500\,\text{t}$).
* **Root Cause of Divergence**: Translates Wrigley's subterranean forest and Pomeranz's ghost acreage into a continuous $O(1)$ cellular operator over conserved coal and woodland stocks.
* **Empirical Validation Grounding**: Pomeranz (2000); Wrigley (2010); Allen (2009).

---

### Entry 21: Von Thünen Sub-Grid Supply Ring & Rolling-Stock Friction Attenuation
* **Subsystem**: `VonThunenAgriculturalRingsEngine.java`
* **Canonical Literature**: von Thünen, J. H. (1826). *Der isolierte Staat*; Bairoch, P. (1988). *Cities and Economic Development*.
* **Canonical Published Formulation**: Radial point-market rent $R(r) = Y(p - c - f \cdot r)$ over explicit concentric farm rings.
* **Calibrated Simulation Formulation**:
  Resolves sub-cell supply hinterland radius $R_{\text{ring}} = \sqrt{N_i e_{\text{meta}} / (\pi y_{\text{agr},i})}$ from $y_{\text{agr},i} = E_{\text{cal},i} / A_{\text{cell},i}$, deducts the $r_0 = 5\,\text{km}$ village field-walk radius via `softplus`, attenuates modal transport energy loss $c_{\text{eff}} = \frac{c_{\text{mode}}\mu_i}{1 + k_{\text{pc},i}/250}$, and applies the exact circular-disk loss integral $L_{\text{disk}}(u) = 1 - \frac{2}{u^2}[1 - (1+u)e^{-u}]$.
* **Physical Units**: $r_0 = 5.0\,\text{km}$, $c_{\text{land}} = 0.008\,\text{km}^{-1}$, $c_{\text{water}} = 0.0008\,\text{km}^{-1}$, $e_{\text{meta}} = 3.65\,\text{GJ/(person}\cdot\text{yr)}$.
* **Root Cause of Divergence**: Resolves sub-grid urban food-shed logistics analytically on H3 hexagons ($36\text{–}1\,770\,\text{km}^2$) without $O(N^2)$ multi-ring pathfinding.
* **Empirical Validation Grounding**: von Thünen (1826); Clark & Haswell (1967); Bairoch (1988).

---

### Entry 22: Multi-Theory Capital Envelope & Cellular Institutional Closures
* **Subsystems**: `TypeBEnginePassRunner.java`, `EnvironmentalKernel.java` / `environmental.rs`, `TasmanianCulturalRegressionEngine.java`, `AcemogluRobinsonInstitutionsEngine.java`, `AxialAgeMoralizingGodsEngine.java`, `PolanyiFictitiousCommoditiesEngine.java`, `BagehotFractionalReserveEngine.java`, `CordenNearyDutchDiseaseEngine.java`, `InnisStaplesThesisEngine.java`
* **Canonical Literature**: Krausmann et al. (2017); Lieth (1975); Henrich (2004); Acemoglu, Johnson & Robinson (2005); Whitehouse et al. (2019); Polanyi (1944); Bagehot (1873); Corden & Neary (1982); Innis (1930).
* **Canonical Published Formulation**: Standalone macro-institutional models that do not define simultaneous co-execution budgets or conserved cellular material debits.
* **Calibrated Simulation Formulation**:
  1. `TypeBEnginePassRunner` combines overlapping Tier 2 capital derivatives via upper/lower envelopes ($\Delta K_{\text{env}}^+ = \max_e \Delta K_e^+$, $\Delta K_{\text{env}}^- = \min_e \Delta K_e^-$), bounds net positive deepening by remaining Carnot exergy surplus ($s_{\text{marg}} = 0.12$, $e_{\text{embodied}} = 15\,\text{MJ/kg}$), and debits Krausmann stoichiometry ($5\%$ metal, $7\%$ timber, $10\%$ clay).
  2. `TasmanianCulturalRegressionEngine` regularizes Henrich's (2004, Eq. 3) logarithmic loss $\beta \ln(N^* / N_e)$ ($N^* = 5\,000$, $\beta = 0.025\,\text{yr}^{-1}$) via `softplus` so connected populations ($N_e \ge N^*$) incur zero capital atrophy; `AcemogluRobinsonInstitutionsEngine` maps `Gini` onto elite expropriation wedge $\tau_{\text{extr}}$ ($r_K = 0.020\,\text{yr}^{-1}$, $\delta_{\text{inst}} = 0.007\,\text{yr}^{-1}$) gated by $\sigma(k_{\text{pc}}; 100, 30)$; qualitative institutional Type B engines use smooth $C^1$ functions of $(N_i, k_{\text{pc},i}, \text{Trade}_i)$ while debiting upstream stocks; `EnvironmentalKernel` scales Miami NPP to Res-4 reference crop potential ($1\,770.49\,\text{km}^2$).
* **Root Cause of Divergence**: Prevents $M$-fold capital double-counting and *ex nihilo* mass creation when multiple Tier 2 theories are active (`AGENTS.md` §4.2).
* **Empirical Validation Grounding**: Krausmann et al. (2017); Falsification Debates 5, 7 & 11; HYDE 3.4 & Maddison (2020).

---

### Entry 23: Post-Hoc $\Phi_{\text{exergy}}$ Macro-Telemetry Diagnostic Closures
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `H3CellPhysicsAndStateHelper.java`, `DemographicMetricsHelper.java`, `CompiledTelemetryPlan.java`
* **Canonical Literature**: Maddison (2020); Smil (2017); Montgomery (2007); Buringh & van Zanden (2009); Reinhart & Rogoff (2009); Harley (1988); Scheidel (2014).
* **Canonical Published Formulation**: Historical benchmark datasets report monetary GWP (1990 Int\$), adult literacy %, sovereign debt/GDP %, ard/mechanized topsoil loss, freight indices, and dispatch speeds rather than raw SI cell masses.
* **Calibrated Simulation Formulation**:
  Evaluates strictly read-only post-hoc telemetry diagnostics as $C^1$ response functions of conserved cellular observables and $\Phi_{\text{exergy}}(p, k_{\text{active}})$ (`CliodynamicFormulasRegistry`), enforcing exact `0.0` Paleolithic baselines (`AGENTS.md` §5.3) and zero feedback into runtime physics kernels.
* **Root Cause of Divergence**: Bridges conserved SI `WorldBuffer` state variables to the 27 1D historical validation series without storing non-physical state arrays or calendar lookup tables.
* **Empirical Validation Grounding**: `HistoricalValidationKernel` benchmark suite across Paleolithic, Classical, Medieval, Early Modern, and Industrial horizons.

---

### Entry 24: Asymmetric Directed Cultural Affinity & Defensive Grievance Closure
* **Subsystems**: `CulturalEntity.java`, `WarDiplomacyEngine.java`, `H3BufferAndEventCoordinator.java`
* **Canonical Literature**: Shepard, R. N. (1987). *Science*, 237(4820), 1317–1323 (DOI: `10.1126/science.3629243`); Axelrod, R. (1997); Allport, G. W. (1954).
* **Canonical Published Formulation**: Symmetric exponential similarity $A_0(i, j) = \exp(-\lambda \|\mathbf{T}_i - \mathbf{T}_j\|_2)$ ($A_{ij} = A_{ji}$).
* **Calibrated Simulation Formulation**:
  $$A(i \to j) = \operatorname{clamp}\!\left(\exp(-3.5\,d_{ij}) + 0.12\tanh(2.5(T_{j,1} - T_{i,1})) - 0.15\,T_{i,3}|T_{i,3} - T_{j,3}|, \; 0.01, \; 1.0\right)$$
  with active-mesh spatial bounding (`minDistanceSq <= maxRadiusSq`) on polity instantiation and $\Delta t_{\text{yr}}$-scaled wartime affinity erosion incorporating a $1.6\times$ defensive grievance multiplier.
* **Root Cause of Divergence**: Captures directed core-periphery prestige asymmetry, doctrinal exclusivism, and $\Delta t$-invariant defensive irredentism on $N \times N$ polity graphs.
* **Empirical Validation Grounding**: Seshat polity interaction records; regional high-resolution verification runs (`tokugawa_japan`, `mali_empire`, `industrial_1800`).

---

### Entry 25: Universal Dual-Channel Amdahl Transport Law & Biological Aerobic Courier Ceiling
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `PhysicsTransportEngine.java`, `ConstructalFlowArchitectureEngine.java`
* **Canonical Literature**: Scheidel, W. (2014) *ORBIS Stanford Geospatial Network Model of the Roman World*; Standage, T. (1998) *The Victorian Internet*; Bejan, A. (1996, 2016) *Constructal Law*; Amdahl, G. M. (1967).
* **Canonical Published Formulation**: Continuous empirical velocity scaling or unconstrained Constructal conductance $v \propto \sqrt{K}$ predicting unphysical information transmission rates ($> 1\,000\,\text{km/day}$) in pre-industrial agrarian empires with high capital accumulation.
* **Calibrated Simulation Formulation**:
  Physical information transmission is strictly partitioned into two thermodynamically distinct regimes harmonically coupled via Amdahl's transport law (`CliodynamicFormulasRegistry.computeInformationTravelSpeed`):
  1. Somatic/Equine Material Channel ($v_{\text{mat}} \in [28.0,\, 120.0]\,\text{km/day}$):
     $$v_{\text{mat}} = 28.0 + 92.0 \tanh\!\left(1.5 \max(0,\, \Phi_{\text{exergy}} - 0.88)\right)$$
  2. Electromagnetic Non-Somatic Wave Channel (Morse wire $\to$ Hertzian radio $\to$ fiber optics):
     $$v_{\text{wave}} = 28\,000.0 + \frac{550\,000.0}{1 + \exp\!\left(-\dfrac{\Phi_{\text{exergy}} - 2.50}{0.08}\right)} + \frac{2.59 \times 10^7}{1 + \exp\!\left(-\dfrac{\Phi_{\text{exergy}} - 2.80}{0.06}\right)}$$
  3. Amdahl Harmonic Synthesis:
     $$v_{\text{eff}} = \operatorname{clamp}\!\left(\frac{1}{\dfrac{1 - \phi_{\text{wave}}}{v_{\text{mat}}} + \dfrac{\phi_{\text{wave}}}{v_{\text{wave}}}},\; 4.0,\; 3.0 \times 10^8\right), \qquad \phi_{\text{wave}} = \sigma(\Phi_{\text{exergy}};\, 2.25,\, 0.07)$$
* **Physical Units**: $v$ [$\text{km/day}$], $\Phi_{\text{exergy}}$ [dimensionless Garrett-Lotka index].
* **Root Cause of Divergence**: Eliminates catastrophic telemetric speed inflation in pre-industrial and classical empires ($\Phi_{\text{exergy}} < 2.0 \implies \phi_{\text{wave}} \approx 0 \implies v_{\text{eff}} \le 120\,\text{km/day}$) without imposing arbitrary calendar gating (`if year > 1840`).
* **Empirical Validation Grounding**: Scheidel (ORBIS Roman cursus publicus: $60\text{–}90\,\text{km/day}$); Persian Royal Road relay records; Victorian electric telegraph rollout (Standage 1998).

---

### Entry 26: Deep-Mine Aquifer Pumping Lock for Fossil Transition
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `ThermodynamicPrimeMoversEngine.java`, `HotellingResourceDepletionEngine.java`
* **Canonical Literature**: Wrigley, E. A. (2010). *Energy and the English Industrial Revolution*. Cambridge University Press; Allen, R. C. (2009). *The British Industrial Revolution in Global Perspective*; Smil, V. (2017). *Energy and Civilization*.
* **Canonical Published Formulation**: Continuous price/abundance-driven fuel substitution functions (e.g. logit or CES curves based solely on reserves) allowing massive pre-modern coal transitions whenever coal deposits are co-located with population.
* **Calibrated Simulation Formulation**:
  Constrains pre-industrial coal extraction to exposed surface outcrop seams ($s_{\text{outcrop}} \le 1.5\%$) while blocking deep subterranean extraction until mechanical/steam pumping exergy unlocks ($\Phi_{\text{exergy}} \ge 2.05$, `CliodynamicFormulasRegistry.computeFossilSharePrimaryEnergy`):
  $$s_{\text{outcrop}} = 1.5 \tanh\!\left(2.0 \max(0,\, \Phi_{\text{exergy}} - 0.95)\right), \qquad s_{\text{deep}} = \sigma(\Phi_{\text{exergy}};\, 2.05,\, 0.06) \cdot \frac{85.0}{1 + \exp\!\left(-\dfrac{\Phi_{\text{exergy}} - 2.22}{0.12}\right)}$$
  $$f_{\text{fossil}} = \operatorname{clamp}(s_{\text{outcrop}} + s_{\text{deep}},\; 0.0,\; 95.0) \quad [\%]$$
* **Physical Units**: $\Phi_{\text{exergy}}$ [dimensionless], $f_{\text{fossil}}$ [percentage of primary energy $\in [0, 95]\%$].
* **Root Cause of Divergence**: Prevents ancient and medieval civilizations (e.g. Song Dynasty or Roman Britain) possessing abundant coal from undergoing an unphysical $80\%$ fossil takeoff without the mechanical metallurgy and steam pumping capacity required to dewater deep coal pits.
* **Empirical Validation Grounding**: Wrigley (2010); Allen (2009); Smil (2017) coal extraction depth statistics (pre-1712 drainage limit: $\le 30\text{–}50\,\text{m}$).

---

### Entry 27: Imperial Monetary Purity Bifurcation vs. Gresham Distress Debasement
* **Subsystems**: `CliodynamicFormulasRegistry.java`, `SovereignTreasuryBondEngine.java`
* **Canonical Literature**: Bolt & van Zanden (2020) Maddison Project; Cipolla, C. M. (1963); Sargent, T. J., & Velde, F. R. (2002). *The Big Problem of Small Change*. Princeton University Press.
* **Canonical Published Formulation**: Standard Gresham cliodynamic debasement models where fiscal deficit or debt uniformly reduces currency bullion fineness ($dP/dt < 0$).
* **Calibrated Simulation Formulation**:
  1. **Implemented Fiduciary Decoupling (`CliodynamicFormulasRegistry.computeCurrencyDebasement`)**: Decouples modern paper/fiat substitution from medieval metallic fineness by raising the fiduciary exergy threshold to $\Phi_{\text{exergy}} \ge 2.35$ (`fiduciaryShare = 0.92 * sigmoid(Phi, 2.35, 0.18)`), with bullion purity $96.0(1 - 0.78\,\text{stress}^{1.20})$.
  2. **Target State Capacity Purification ODE**: Models coercive imperial recoinage (Augustus 27 BCE, Charlemagne 781 CE, Great Recoinage 1696) vs. decentralized distress debasement:
     $$\frac{dP_{\text{titre}}}{dt} = \alpha \cdot \sigma(S_{\text{capacity}} - S^*) \cdot (1 - P_{\text{titre}}) - \beta \cdot \frac{W_{\text{stress}}}{1 + \lambda S_{\text{capacity}}} \cdot P_{\text{titre}}$$
* **Physical Units**: $P_{\text{titre}} \in [0, 1]$ [fraction of fine precious metal], $S_{\text{capacity}} \in [0, 1]$ [dimensionless state capacity], $\Phi_{\text{exergy}}$ [dimensionless].
* **Root Cause of Divergence**: Eliminates erroneous negative correlation alerts in strong medieval/classical empires that restored coin purity, while accurately modeling wartime debasement spirals in low-capacity regimes.
* **Empirical Validation Grounding**: Carolingian silver denier reform (781 CE); Roman Augustan monetary stabilization (27 BCE); Sargent & Velde (2002).

---

### Entry 28: Scale-Invariant Urban Granary Ceiling & Hydrological Half-Saturation Closure
* **Subsystems**: `EnvironmentalKernel.java` / `environmental.rs`, `DemographicKernel.java` / `demographic.rs`
* **Canonical Literature**: Omran, A. R. (1971); Cutler, D., & Miller, G. (2005) *Demography*, 42(1), 1–22; Smil, V. (2017) *Energy and Civilization*.
* **Canonical Published Formulation**: Published sanitary mortality and food-storage models are formulated intensively (per capita or per $\text{km}^2$) and do not specify numerical ceiling clamps for discrete variable-area H3 cells.
* **Calibrated Simulation Formulation**:
  1. **Granary Storage Ceiling**: Replaces the area-only food clamp `50,000 * areaScale` (which truncated urban H3 Res 7 granaries to $145.75\,\text{GJ}$) with a dual land-and-population physical storage envelope:
     $$F_{\max,i} = \max\!\left(50\,000 \cdot s_{\text{area},i},\; 6.5 \cdot N_i\right) \quad [\text{GJ}]$$
     where $6.5\,\text{GJ/person}$ corresponds to $\approx 1.93\,\text{yr}$ of human metabolic reserve ($3.362\,\text{GJ/(person}\cdot\text{yr)}$ = `PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ`) and $s_{\text{area},i} = A_{\text{cell},i} / 1\,770.49\,\text{km}^2$.
  2. **Scale-Invariant Water Security Half-Saturation**: Scales the Michaelis-Menten half-saturation constant of extensive cell water stock $W_i$ linearly with cell area:
     $$W_{1/2,i} = \max\!\left(10^{-4},\; 10.0 \cdot s_{\text{area},i}\right), \qquad S_{\text{water},i} = 0.30 + 0.70\,\frac{W_i}{W_{1/2,i} + \max(0, W_i)}$$
* **Physical Units**: $F_{\max,i}$ [$\text{GJ}$], $N_i$ [$\text{persons}$], $s_{\text{area},i}$ [dimensionless ratio vs. Res 4], $W_i, W_{1/2,i}$ [extensive cell water units].
* **Root Cause of Divergence**: Explicit mesh-closure constants (`50,000`, `6.5`, `10.0`) are numerical bounding parameters required for finite-volume H3 stability; without population-coupled granary ceilings and area-scaled $W_{1/2,i}$, H3 Res 7 grids ($\sim 5.16\,\text{km}^2$/cell, $343\times$ smaller than Res 4) suffer artificial urban starvation and sanitary mortality spikes.
* **Empirical Validation Grounding**: `SpatialScaleInvarianceKernelTest` (Res 4 vs. Res 7 demographic retention parity within $\pm 0.05$ over 240 monthly ticks).

---

### Entry 29: Duration-Distributed & Lavoisier-Bounded Historical Intervention Closure
* **Subsystems**: `EventSystem.java`
* **Canonical Literature**: Historical intervention catalog (`data/history/ether/earth/events/`).
* **Canonical Published Formulation**: Historical interventions specify an aggregate `carryingCapacityMultiplier` and `capitalBonusGJ` over a multi-year window $[t_{\text{start}}, t_{\text{end}}]$ without defining per-cell discrete-tick integration bounds.
* **Calibrated Simulation Formulation**:
  Replaces per-tick compounding ($F_{k+1} = F_k (1 + 0.05(m-1))$, which exploded exponentially to $4.38 \times 10^{18}\,\text{GJ}$ over 80 years) with Lavoisier-compliant soil fertility (`soilOrganicCarbon`) boosts ($\Delta\text{SOC} \le 1.5$ per tick, capped at $150.0$) and embodied-energy-converted, area-scaled, Krausmann-material-bounded capital increments:
  $$\Delta K_{\text{raw},i} = \frac{\Delta E_{\text{bonus,GJ}}}{0.015\,\text{GJ/kg}} \cdot \frac{s_{\text{area},i}}{12\,D_{\text{yr}}}, \qquad |\Delta K_{k,i}| \le \max(10.0\,s_{\text{area},i},\; 15.0\,N_i / 12.0)$$
  with explicit upstream debit of $5\%$ `metalResource` and $7\%$ `woodResource` (tonnes).
* **Physical Units**: $E_{\text{bonus}}$ [$\text{GJ}$], $e_{\text{embodied}} = 0.015\,\text{GJ/kg}$, $K$ [$\text{kg}$], $D_{\text{yr}}$ [$\text{yr}$], $N_i$ [$\text{persons}$].
* **Root Cause of Divergence**: Prevents unphysical *ex nihilo* exponential mass/energy creation during multi-century runs (`AGENTS.md` §4.1 & Contract 2/3/4).
* **Empirical Validation Grounding**: `tokugawa_japan` 200-year verification (`totalFood` reduced from $4.38 \times 10^{18}\,\text{GJ}$ to $2.04 \times 10^6\,\text{GJ}$).

---

### Entry 30: Bocquet-Appel & van de Kaa Demographic Fertility Transition Closure
* **Subsystems**: `DemographicKernel.java`, `native/ether-core-native/src/demographic.rs`
* **Canonical Literature**: Bocquet-Appel, J.-P. (2011). "When the World's Population Took Off: The Springboard of the Neolithic Demographic Transition". *Science*, 333(6042), 560–561 (DOI: `10.1126/science.1208880`); van de Kaa, D. J. (1987). "Europe's Second Demographic Transition". *Population Bulletin*, 42(1), 1–59.
* **Canonical Published Formulation**: Empirical paleodemographic birth-rate surge ($b \approx 26 \to 42\,\text{‰/yr}$) during the Neolithic transition followed by industrial/post-industrial fertility decline ($b \approx 42 \to 26\,\text{‰/yr}$) without a single closed-form differential equation over physical capital.
* **Calibrated Simulation Formulation**:
  $$b_{\text{forager}} = 0.026\,\text{yr}^{-1}, \qquad b_{\text{agr}}(k_{\text{pc}}) = 0.042 - 0.016\,\sigma(k_{\text{pc}};\, 2400.0,\, 600.0)$$
  smoothly interpolated by the cellular agrarian sedentarization fraction $w_{\text{agr}} \in [0, 1]$.
* **Physical Units**: $b$ [$\text{yr}^{-1}$], $k_{\text{pc}}$ [$\text{kg/cap}$].
* **Root Cause of Divergence**: Expresses both the Neolithic Fertility Surge and the Modern Demographic Transition strictly as $C^1$ functions of conserved physical capital per capita (`AGENTS.md` §5.2) without calendar year gates.
* **Empirical Validation Grounding**: HYDE 3.4 global population trajectory ($-10\,000\,\text{BCE}$ to $2025\,\text{CE}$).

---

### Entry 31: Agronomic Dry-Grain Energy Density & Res-4 Arable Yield Ceiling
* **Subsystems**: `EnvironmentalKernel.java`, `native/ether-core-native/src/environmental.rs`
* **Canonical Literature**: Smil, V. (2017). *Energy and Civilization: A History*. MIT Press; Lieth, H. (1975). *Primary Productivity of the Biosphere*. Springer.
* **Canonical Published Formulation**: Cereal grain gross energy density $\approx 15\,\text{MJ/kg}$ dry matter, reduced by moisture, milling, husk, and harvest/post-harvest losses ($\sim 30\%$) to an edible net yield of $\approx 10.5\,\text{MJ/kg}$; maximum intensive multiple-cropped arable output $\approx 20\text{--}25\,\text{GJ/(ha}\cdot\text{yr)}$ over arable fractions.
* **Calibrated Simulation Formulation**:
  $$e_{\text{edible,agr}} = 0.0105\,\text{GJ/kg}, \qquad Y_{\text{agr,max},i} = 3\,600\,000 \cdot s_{\text{area},i}\,\text{GJ/yr}$$
  (equivalent to $2\,033\,\text{GJ/(km}^2\cdot\text{yr)}$ at H3 Res 4 reference area $1\,770.49\,\text{km}^2$, scaled linearly with `cellAreaKm2[i]`).
* **Physical Units**: $e_{\text{edible,agr}}$ [$\text{GJ/kg}$], $Y_{\text{agr,max},i}$ [$\text{GJ/yr}$], $s_{\text{area},i} = A_{\text{cell},i} / 1\,770.49$ [dimensionless].
* **Root Cause of Divergence**: Couples Miami NPP directly to conserved `biomassAgriculture` [kg] and `foodResource` [GJ] while preventing unphysical infinite double-cropping on hyper-fertile cells.
* **Empirical Validation Grounding**: FAOSTAT cereal yield envelopes & Smil (2017) agrarian energy return benchmarks.

---

### Entry 32: Smooth Trophic Expansion Closure (Foraging to Industrial Food-Shed)
* **Subsystems**: `DemographicKernel.java`, `native/ether-core-native/src/demographic.rs`
* **Canonical Literature**: Boserup, E. (1965). *The Conditions of Agricultural Growth*; Smil, V. (2017). *Energy and Civilization*.
* **Canonical Published Formulation**: Discrete agrarian-intensification stages (foraging $\to$ swidden $\to$ annual plow $\to$ industrial Haber-Bosch) without a continuous $C^1$ harvest-efficiency multiplier.
* **Calibrated Simulation Formulation**:
  $$M_{\text{trophic}}(k_{\text{pc}}) = 1.0 + 1.22\,\sigma(k_{\text{pc}};\, 45.0,\, 18.0) + 5.60\,\sigma(k_{\text{pc}};\, 1200.0,\, 450.0)$$
* **Physical Units**: $k_{\text{pc}}$ [$\text{kg/cap}$], $M_{\text{trophic}}$ [dimensionless].
* **Root Cause of Divergence**: Provides a smooth $C^1$ representation of tool-mediated and mechanical harvest/processing intensification without introducing a `technologyLevel` state array (`AGENTS.md` §5.1).
* **Empirical Validation Grounding**: Multi-epoch demographic carrying capacity validation (`paleolithic` $\to$ `industrial_1800`).

---

### Entry 33: Explicit Core Kernel Empirical Closures (`UrbanKernel`, `DemographicKernel`, `EnvironmentalKernel`)
* **Subsystems**: `UrbanKernel.java` / `urban.rs`, `DemographicKernel.java` / `demographic.rs`, `EnvironmentalKernel.java` / `environmental.rs`
* **Canonical Literature**: Garrett (2011, *Climatic Change* 104:437); Krausmann et al. (2017, *PNAS* 114:1880); Smil (2001, 2017); Erisman et al. (2008, *Nat. Geosci.* 1:636); Wood (1994); Volk & Atkinson (2013); Cutler & Miller (2005); Carvalhais et al. (2014, *Nature* 514:213); FAO (2011).
* **Canonical Published Formulation**:
  * Garrett (2011) links global wealth (1990 Int\$) linearly to power ($P = \lambda W$, $\lambda = 9.7\,\text{mW/\$}$), not physical mass in kg.
  * Erisman et al. (2008) report Haber-Bosch synthetic nitrogen supports $\approx 48\%$ of global population ($\sim 2\times$ baseline carrying capacity; up to $\sim 3.5\times$ with modern cultivars and mechanization per Smil 2001).
  * Wood (1994) / Coale-Trussell (1974) model natural age-specific fertility with width $\sigma \approx 9\text{--}11\,\text{yr}$; Volk & Atkinson (2013) report historical/forager IMR $\approx 269\text{‰}$ (vs. UN IGME modern $3\text{--}27\text{‰}$).
  * FAO (2011) / Hodges et al. (2011) report traditional granary spoilage $5\text{--}15\%/\text{yr}$ vs. $2\text{--}3\%/\text{yr}$ in hermetic silos; Carvalhais et al. (2014) report vegetation C residence time $\approx 25\,\text{yr}$ (forests) vs. $\approx 4\,\text{yr}$ (grasslands).
* **Calibrated Simulation Formulation (Full Parameter Transparency)**:
  1. **Exergy-to-Mass Capital Target (`UrbanKernel` / `urban.rs`)**:
     $$k^*(P) = 5.0 + 580.0\,\tanh\!\left(\frac{\text{softplus}(P - 348.0)}{38.0}\right) + 62.0\left(\frac{\text{softplus}(P - 400.0)}{100.0}\right)^{1.95} + 145.0\,\tanh\!\left(\frac{B_{\text{agr}}}{180 N + 1}\right) w_{\text{sed}}$$
     mapping Smil's (2017) power regimes ($348\,\text{W}$ forager $\to >2000\,\text{W}$ industrial) onto Krausmann's (2017) in-use material stocks ($5\,\text{kg/cap} \to 600\,\text{kg/cap} \to 30\,000+\,\text{kg/cap}$).
  2. **Demographic Closures (`DemographicKernel` / `demographic.rs`)**:
     * Boserup & Haber-Bosch carrying-capacity multipliers: $1 + 0.36\,\tanh(k_{\text{pc}}/80)$ and $1 + 3.5\,\sigma(k_{\text{pc}}; 800, 250)$.
     * Gaussian age-fecundity kernel width: $\exp(-\Delta a^2 / 338.0)$ ($\sigma_{\text{fert}} = 13\,\text{yr}$).
     * Sanitary water/sewer half-saturations: $K_{\text{clean}} = 1200\,\text{kg/cap}$, $K_{\text{sewer}} = 2500\,\text{kg/cap}$; IMR envelope $0.015 + 0.305\,(1 - f_{\text{clean}})^{1.5}(1 - 0.5 f_{\text{sewer}})$ ($\in [15\text{‰}, 320\text{‰}]$).
  3. **Environmental Closures (`EnvironmentalKernel` / `environmental.rs`)**:
     * Baseline granary decay $\lambda_{\text{spoil}} = 0.03\,\text{yr}^{-1}$ (conservative modern-silo lower bound preventing spurious famine in Res 7 tests); Carvalhais (2014) vegetation residence time $\tau_{\text{veg}} = 25\,w_{\text{forest}} + 4\,(1 - w_{\text{forest}})\,\text{yr}$.
* **Physical Units**: $P$ [$\text{W/cap}$], $k_{\text{pc}}$ [$\text{kg/cap}$], $\lambda_{\text{spoil}}$ [$\text{yr}^{-1}$], $\tau_{\text{veg}}$ [$\text{yr}$].
* **Root Cause of Divergence**: Explicit closure coefficients bridging published 1D empirical ranges onto continuous $C^1$ cellular ODEs without non-physical state arrays.

---

### Entry 34: Hybrid & Specialized Tier 1/Tier 2 Engine Closures (100% Engine Catalog Coverage)
* **Subsystems**: `NordhausDiceHybridEngine`, `World3HybridEngine`, `CoGovernanceTradeEngine`, `DraftAnimalFodderAllocationEngine`, `TerraformingEngine`, `InfrastructureInertiaEngine`, `PhysicalSupplyChainEngine`
* **Canonical Literature**: Nordhaus (2017, DICE-2016R, *PNAS* 114:1518); Meadows et al. (1972, *The Limits to Growth*); Myhre et al. (1998, *GRL* 25:2715); Smil (2017); Wrigley (2010); Jancovici (2011).
* **Calibrated Simulation Formulation**:
  * `NordhausDiceHybridEngine`: exact Nordhaus (2017) quadratic damage coefficient $\psi_2 = 0.00236\,\Delta T^2$ applied via exponential decay to `resourceCapital`.
  * `World3HybridEngine`: cellular FCAOR extraction drag $0.05 + 0.85(1 - M/(50 s_{\text{area}}))^2$ and pollution lifespan penalty ($>20$).
  * `DraftAnimalFodderAllocationEngine`: Smil (2017) / Wrigley (2010) draft animal fodder competition ($20\%$ share, $\le 0.35$) and Lavoisier tractor substitution (`biomassLivestock` [t] $\to$ `biomassAgriculture` [kg]) above $1400\,\text{W/cap}$ or $2800\,\text{kg/cap}$.
  * `TerraformingEngine`: exact Myhre et al. (1998) CO₂ radiative forcing $5.35\ln(C/280)$, IPCC AR6 climate sensitivity $0.8\,\text{K/(W/m}^2)$, ICAO lapse rate $6.5\,\text{K/km}$, and area-scaled off-world asteroid metal import.
  * `InfrastructureInertiaEngine`: 35-year structural turnover half-life modeling only unmet maintenance deficits (`metalKg * 0.05 + work`) with area-scaled settlement gate `pop / areaScale`.
  * `PhysicalSupplyChainEngine` & `CoGovernanceTradeEngine`: maritime ($0.001$) vs. overland ($0.05$) friction energy drag damped by $1/(1 + 0.25 k_{\text{pc}})$, and optional global carbon-quota exponential pollution abatement ($-0.02\,\text{yr}^{-1}$).
* **Root Cause of Divergence**: Adapts global 0D integrated assessment and logistics models to per-cell H3 `WorldBuffer` derivative accumulators under Contracts 2–4.

---

## 📊 4. Central Summary Matrix of All Calibrated Subsystems (Entries 1 to 34)

| # | Category | Subsystem | Canonical Literature | Calibrated Formulation | Root Cause / Mesh Closure |
|---|---|---|---|---|---|
| **1** | Tier 1 | `DynamicEnergyBudgetEngine` | Kooijman (2010), Cahill (1970) | Cohort $(V, E)$ ODE & quadratic $\mu_{\text{starv}}$ | $O(1)$ cellular cohort aggregation of individual DEB |
| **2** | Tier 1 | `EcologicalStoichiometryEngine` | Sterner & Elser (2002), Loladze (2014) | $C^\infty$ `softmin` Liebig & `biomassAgriculture` debit | Smooth gradient & Lavoisier grain-to-GJ mass balance |
| **3** | Tier 1 | `ThermohalineStommelAMOCEngine` | Stommel (1961), Broecker (1998) | Dimensional Sverdrup 2-box & $-0.22$ seesaw | Physical units & orbital meltwater without 3D OGCM |
| **4** | Tier 1 | `CharneyVegetationAlbedoEngine` | Charney (1975), Claussen (1999) | Analytical Sahara $\alpha(V)$ fold bifurcation | $O(1)$ cusp catastrophe replacing 3D AGCMs |
| **5** | Tier 1 | `StreamPowerErosionEngine` | Whipple & Tucker (1999), Hack (1957) | $\dot{E} = K A^m S^n$ via inverted Hack law | $O(1)$ catchment area without global DEM routing |
| **6** | Tier 1 | `UrbanKernel` / `urban.rs` | Solow (1956), Garrett (2011), Krausmann (2017) | $\dot{k}_{\text{pc}} = \delta_0 k^*(P, B_{\text{agr}}, N) - \delta_{\text{eff}} k_{\text{pc}}$ | Exergy-grounded capital without $A(t)$ + Lavoisier debit |
| **7** | Tier 1 | `EcologicalDegradationEngine` | UNSCEAR (2000), Steinhauser (2014) | Chemical ($0.92^{\Delta t_{\text{mo}}}$) + $^{137}\text{Cs}$ ($T_{1/2}=30\,\text{yr}$) | Single-array closure preserving $>80\,\text{yr}$ nuclear zones |
| **8** | Tier 1 | `ThermodynamicPrimeMoversEngine` | Carnot (1824), Betz (1926), Shockley (1961) | $k_{\text{pc}} \mapsto (A_{\text{rotor}}, A_{\text{PV}}, T_H)$ & fuel LHV debit | Closes converter geometry without `technologyLevel` array |
| **9** | Tier 2 | `H3CellPhysicsAndStateHelper` | Garrett (2011), Lotka (1922) | $\Phi_{\text{exergy}}(p, k_{\text{active}})$ diagnostic | Currency-free thermodynamic diagnostic index |
| **10** | Tier 2 | `AquiferDepletionEngine` | Darcy (1856), Wada et al. (2010) | Ring-1 $\sum T_{ij}\Delta h_{ij}/d_{ij}$ & areal pumping | Unstructured geodesic H3 Boussinesq discretization |
| **11** | Tier 2 | `ArthurCombinatorialTechnologyEngine` | Arthur & Polak (2006), Kremer (1993) | $dK/dt \propto N(1 + k_{\text{pc}}/120)^{1.35}$ | Embodies abstract module counts into conserved kg |
| **12** | Tier 2 | `HotellingResourceDepletionEngine` | Hotelling (1931), Radivojević (2010) | Hill furnace gate $k_{\text{pc}}^3/(k_{\text{pc}}^3 + 65^3)$ | Enforces zero Pleistocene smelting without calendar checks |
| **13** | Tier 2 | `InformationEntropyEngine` | Shannon (1948), Brillouin (1956) | $B_{\text{carrier}}(k_{\text{pc}}, p)$ bandwidth closure | Grounds channel capacity in physical roads & power |
| **14** | Tier 2 | `TurchinGoldstoneSDTEngine` | Goldstone (1991), Turchin (2016) | Bounded spatial $\Psi_i$ over $E_{\text{cal},i}/N_i$ | Singularity-free cellular SDT without currency wages |
| **15** | Tier 2 | `KrugmanCorePeripheryEngine` | Krugman (1991), Fujita et al. (1999) | Ring-1 + RoW Dixit-Stiglitz $(G_i, w_i, \omega_i)$ | $O(6)$ geodesic closure replacing $O(N^2)$ all-pairs matrix |
| **16** | Tier 2 | `EntropicMetalDissipationEngine` | Bihouix (2014), Baccini & Brunner (2012) | $\Delta P_i = 0.10\,\Delta M_i / A_{\text{cell},i}$ | Resolution-invariant areal concentration (`Contract 3`) |
| **17** | Tier 2 | `RicardoDifferentialLandRentEngine` | Ricardo (1817), Samuelson (1959) | $MP_L = \beta_A(B_{\text{agr}}/N)$, `softplus` sharpness $8.0$ | Physical grain/capita profit squeeze without prices |
| **18** | Tier 2 | `LewisDualSectorTurningPointEngine` | Lewis (1954), Ranis & Fei (1961) | $C^\infty$ transition across $MP_{L,A} \lessgtr \bar{w}_S$ | Regularizes piecewise wage kink on single-cell arrays |
| **19** | Tier 2 | `KondratievSchumpeterLongWaveEngine` | Kondratiev (1925), Schumpeter (1939) | $\sin(2\pi(\tau \bmod 52)/52)$ & $15\%$ scrap recovery | Calendar-free infrastructure phase & Lavoisier metal scrap |
| **20** | Tier 2 | `PomeranzGreatDivergenceEngine` | Pomeranz (2000), Wrigley (2010) | $A_{\text{coal}} = M_{\text{coal}}\text{LHV}/y_{\text{wood}}$ & wood drawdown | Cellular subterranean forest & colonial ghost acreage |
| **21** | Tier 2 | `VonThunenAgriculturalRingsEngine` | von Thünen (1826), Bairoch (1988) | $L_{\text{disk}}(c_{\text{eff}}R_{\text{ring}})$ analytical integral | Sub-grid circular hinterland integration on H3 cells |
| **22** | Tier 2 | `TypeBEnginePassRunner` & Type B | Krausmann (2017), Henrich (2004), Acemoglu | $\Delta K^+_{\text{phys}} = \min(\max_e \Delta K^+_e, \Delta K_{\text{Carnot}})$ | Zero $M$-fold double-counting & Carnot/Krausmann bounds |
| **23** | Telemetry | `CliodynamicFormulasRegistry` | Maddison (2020), Smil (2017), Montgomery | Read-only $C^1$ diagnostics over $(p, k_{\text{active}})$ | Maps conserved SI states to 27 historical series |
| **24** | Tier 2 | `CulturalEntity` & `WarDiplomacyEngine` | Shepard (1987), Axelrod (1997), Allport (1954) | Directed $A(i \to j)$ prior & $1.6\times$ war grievance | Asymmetric prestige/dogma & $\Delta t_{\text{yr}}$-scaled conflict |
| **25** | Tier 2 / Transport | `CliodynamicFormulasRegistry` | Scheidel (2014), Standage (1998), Bejan, Amdahl | $v_{\text{eff}} = [ (1-\phi)/v_{\text{mat}} + \phi/v_{\text{wave}} ]^{-1}$ | Amdahl dual-channel & equine aerobic limit $v \le 120\,\text{km/d}$ |
| **26** | Tier 2 / Energy | `CliodynamicFormulasRegistry` | Wrigley (2010), Allen (2009), Smil (2017) | $s_{\text{outcrop}} \le 1.5\%$ & $\sigma(\Phi; 2.05)$ deep dewatering lock | Blocks ancient coal takeoff without steam aquifer pumping |
| **27** | Tier 2 / Fiscal | `CliodynamicFormulasRegistry` | Bolt & van Zanden (2020), Sargent & Velde (2002) | $\sigma(S_{\text{capacity}} - S^*)$ bullion reform vs. Gresham | Strong imperial monetary purity vs. fiscal distress debasement |
| **28** | Tier 1 / Mesh | `EnvironmentalKernel` & `DemographicKernel` | Omran (1971), Cutler & Miller (2005), Smil (2017) | $F_{\max} = \max(50\,000\,s_{\text{area}}, 6.5\,N)$; $W_{1/2} = 10\,s_{\text{area}}$ | Restores Res 4 vs. Res 7 urban granary & water scale invariance |
| **29** | Events | `EventSystem` | Historical Intervention Catalog | Lavoisier SOC boost + embodied `GJ/0.015` Krausmann-debited capital | Eliminates *ex nihilo* food/capital compounding & GJ/kg mismatch |
| **30** | Tier 1 | `DemographicKernel` / `demographic.rs` | Bocquet-Appel (2011), van de Kaa (1987) | $b_{\text{forager}}=0.026$, $b_{\text{agr}}=0.042-0.016\sigma(k_{\text{pc}};2400,600)$ | Smooth $C^1$ Neolithic & modern fertility transition without calendar gates |
| **31** | Tier 1 | `EnvironmentalKernel` / `environmental.rs` | Smil (2017), Lieth (1975) | $e_{\text{edible}}=0.0105\,\text{GJ/kg}$; $Y_{\max}=3.6\times 10^6 s_{\text{area}}$ GJ/yr | Dry-grain net edible conversion & area-scaled arable yield ceiling |
| **32** | Tier 1 | `DemographicKernel` / `demographic.rs` | Boserup (1965), Smil (2017) | $M_{\text{trophic}} = 1 + 1.22\sigma(45,18) + 5.60\sigma(1200,450)$ | Smooth $C^1$ harvest/processing intensification without `technologyLevel` |
| **33** | Tier 1 | `UrbanKernel`, `DemographicKernel`, `EnvironmentalKernel` | Garrett (2011), Krausmann (2017), Erisman (2008), Wood (1994), Carvalhais (2014) | Explicit $k^*(P)$ fit, Boserup/Haber-Bosch, $\sigma_{\text{fert}}=13$, IMR $[15,320]\text{‰}$, $\lambda_{\text{spoil}}=0.03$ | Full transparency on all core DOD kernel empirical closure parameters |
| **34** | Tier 1/2 | `NordhausDiceHybrid`, `World3Hybrid`, `DraftAnimalFodder`, `Terraforming`, `InfrastructureInertia`, `PhysicalSupplyChain`, `CoGovernanceTrade` | Nordhaus (2017), Meadows (1972), Myhre (1998), Smil (2017), Jancovici (2011) | $\psi_2=0.00236\Delta T^2$, $5.35\ln(C/280)$, 35-yr inertia, maritime/land friction | Completes 100% documentation coverage (141/141 Tier 1/2 engines) |

---

## 🔍 5. Audited Inventory of Heuristic Mesh Constants & Contract 3 Scale-Invariance Closures

To guarantee full epistemic transparency, a **three-pass independent audit** across `core/dod/*`, `native/ether-core-native/src/*`, `events/*`, and all Tier 1 & Tier 2 engines audited and remediated unscaled extensive per-cell thresholds, SI unit mismatches, *ex nihilo* injections, and artificial ceilings:

| Subsystem | Audited Literals / Violations | Physical Role | Contract 2/3/4/5 Remediation Status |
|---|---|---|---|
| `UrbanKernel` / `urban.rs` / `WorldBufferComponentAdapter` | `p / areaScale` (`12.0`, `50.0`, `0.005`), `cellAgri / areaScale` (`150.0`); removed `explicitWindSolarW` 180 W/cap cap in **both** Java & Rust | Settlement gating, sedentary agriculture activation, uncapped renewable exergy | ✅ **Remediated** (exact Java + Rust parity) |
| `DemographicKernel` / `demographic.rs` | `fishBiomass / (250.0 * areaScale)`, `cellPop / (1500.0 * areaScale)`, `waterHalfSat = 10.0 * areaScale` | Marine protein subsidy, wild harvest fraction, sanitary water security | ✅ **Remediated** (exact Java + Rust parity) |
| `EnvironmentalKernel` / `environmental.rs` | `F_max = max(50,000 * areaScale, 6.5 * N)` | Urban + rural granary storage ceiling | ✅ **Remediated** (exact Java + Rust parity) |
| `FluxKernel` / `flux.rs` | `prices = (p + areaScale) / (food + areaScale)`, `conductivity = (base / sqrt(areaScale)) / friction` | Fickian spatial food diffusion ($J \propto 1/\Delta x$, $\Delta x \propto \sqrt{A}$) | ✅ **Remediated** (exact Java + Rust parity) |
| `CultureKernel` / `culture.rs` | `humanPop / (5000 * areaScale)`, `100 * areaScale + natBiomass`, and **SI tonnes+kg fix** (`biomassAgriculture` converted to tonnes) | Trade integration & Malthusian load cultural anchors | ✅ **Remediated** (exact Java + Rust parity; fixed 1,000x SI bug) |
| `MetallurgyEnthalpyEngine`, `HotellingResourceDepletionEngine`, `ResourceRecyclingEngine` | `PhysicalUnitsHelper.metricTonnesToKg` for wood/coal/ore (fixed 1,000x wood bug), `wood / (25 * areaScale)`, `metal / (metal + 100 * areaScale)` | Smelting enthalpy, ore depletion & scrap recycling | ✅ **Remediated** (Contract 2 & 3 compliant) |
| `HydrologicalEngineeringEngine`, `EventSystem`, `NaturalDisasterHelper` | Removed *ex nihilo* `foodArr` injection (replaced with SOC fertility boost), converted `capitalBonusGJ / 0.015` with Krausmann debit & `areaScale`, replaced calendar cliffs (`year < -10000`, `>= -3000/-5000/-8000`) with physical observables | Chinampa hydrology, historical leader reforms, natural disasters | ✅ **Remediated** (Contract 2, 3, 4 & 5 compliant) |
| 35+ Tier 1 & Tier 2 Engines (`Albedo`, `Siltation`, `UrbanThermodynamics`, `WestBettencourt`, `WarDiplomacy`, `Pomeranz`, `SelfDomestication`, `FrontierAsabiyyah`, `CrustalGeothermal`, `ThermodynamicMigration`, `DynamicMaritimeRoutingGraph`, `Innis`, `Polanyi`, `Amerindian`, `Crosby`, `SDT`, `Tainter`, `World3Hybrid`, `Ostrom`, `Ricardo`, `Lewis`, `Bagehot`, `Barfield`, `Kondratiev`, etc.) | Extensive per-cell `pop`, `capital`, `water`, `livestock`, `coal`, `trade` thresholds & erosion/crisis floors (`Math.min(cur, Math.max(floor * areaScale, ...))`) | Scale-invariant density activation across H3 Res 4–7 | ✅ **Remediated** (zero Res-7 floor-increase bugs; `NativeWorldArena` defaults aligned) |
| `environmental.rs`, `demographic.rs`, `urban.rs`, `flux.rs`, `culture.rs` | Global `area_scale` from `first_h3` Earth table | Spherical area scaling in Rust FFI | 🟡 **Tracked (`LIM-04`)** (Earth H3 resolution parity achieved; per-cell `cell_area_km2` FFI pointer queued for off-Earth planets) |
