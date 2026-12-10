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
* **Canonical Published Formulation**: Charney (1975, *QJRMS*, Eq. 1–3) radiative-convective heat balance $\Delta R = -S_0 \Delta\alpha \implies \Delta w = \Delta R / (c_p \Gamma)$ driving subsident drying over high-albedo desert surfaces, coupled in Claussen et al. (1999) to equilibrium vegetation-precipitation feedback $P^*(V)$ via 3D atmospheric circulation models.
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

### Entry 6: Dimensionless Exergy-Coupled Solow-Swan Extended-Phenotype Equilibrium & Lavoisier Stoichiometry
* **Subsystem**: `UrbanKernel.java` & `native/ether-core-native/src/urban.rs`
* **Canonical Literature**: Solow, R. M. (1956). *QJE*, 70(1), 65–94 (DOI: `10.2307/1884513`); Garrett, T. J. (2011). *Climatic Change*, 104(3), 437–455; Krausmann, F., et al. (2017). *PNAS*, 114(8), 1880–1885; Turner, J. S. (2000). *The Extended Organism*.
* **Canonical Published Formulation**: Monetary capital accumulation $\dot{K} = s A(t) K^\alpha L^{1-\alpha} - \delta K$ with an exogenous Solow residual $A(t)$ and no material mass balance.
* **Calibrated Simulation Formulation**:
  Expressed in dimensionless Buckingham-$\Pi$ ratios $\Pi_K = K / (N \cdot M_b)$ and $\Pi_P = P_{\text{watts}} / B_{\text{basal}}(M_b)$ via `OrganismBiophysicalProfile`:
  $$\dot{k}_{\text{pc}} = \delta_0 \, (M_b \, \Pi_K^*) - \delta_{\text{eff}}(C) \, k_{\text{pc}}$$
  $$\Pi_{K,\text{pow}}^* = \Pi_{K,0} + 8.923 \tanh\!\left(\frac{\operatorname{softplus}(\Pi_P - 3.588, 0.02)}{0.392}\right) + 0.954 \left(\frac{\operatorname{softplus}(\Pi_P - 4.124, 0.01)}{1.031}\right)^{1.95} + 1.85 \left(\operatorname{softplus}(\Pi_P - 6.0, 0.05)\right)^{1.65}$$
  with Krausmann raw-material debits ($5\%$ `metalResource`, $7\%$ `woodResource`, $10\%$ `clayResource`) on positive net additions $\Delta K^+ > 0$, active settlement requiring both areal density and minimum group size ($\sigma(\rho_{\text{eq}}; 12, 0.5)\,\sigma(N; 10, 0.35)$).
* **Physical Units**: $\Pi_K, \Pi_P$ [dimensionless], $M_b$ [$\text{kg}$], $B_{\text{basal}}(M_b)$ [$\text{W}$], $k_{\text{pc}}$ [$\text{kg/individual}$], $\delta_0 = 0.04\,\text{yr}^{-1}$, $\delta_{\text{eff}}(C) \in [0.04, 0.075]\,\text{yr}^{-1}$.
* **Root Cause of Divergence**: Eliminates exogenous `technologyLevel` / $A(t)$ (`AGENTS.md` §5.1) and human-only dimensional thresholds (`348 W`, `145 kg`), enabling cross-taxa execution (termites, beavers, primates, humans) and 20th-century autocatalytic capital-energy deepening while enforcing Lavoisier conservation across Java and Rust.
* **Empirical Validation Grounding**: Krausmann et al. (2017) global material stocks ($1900\text{–}2010$); Smil (2017); Maddison (2020); `CrossTaxaUniversalLawsTest`.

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

### Entry 8: Dimensionless Macroscopic Converter Capacity Parameterization ($\Pi_K \mapsto A_{\text{conv}}, T_H$)
* **Subsystems**: `ThermodynamicPrimeMoversEngine.java`, `RenewableEnergyPhysicsEngine.java`, `CollectiveExergyCapitalOperator.java`
* **Canonical Literature**: Carnot, S. (1824); Betz, A. (1926); Shockley, W., & Queisser, H. J. (1961) (DOI: `10.1063/1.1736034`); Ayres, R. U., & Warr, B. (2009).
* **Canonical Published Formulation**: Carnot, Weisbach, Betz, and Shockley-Queisser laws express power and efficiency in terms of explicit machine swept areas $(A_{\text{rotor}}, A_{\text{PV}})$ and boiler temperatures $T_H$, which are unobservables at macroscopic H3 resolution without factory-level asset registries.
* **Calibrated Simulation Formulation**:
  Maps dimensionless extended-phenotype ratio $\Pi_K = K_i / (N_i M_b)$ smoothly via $C^\infty$ sigmoids onto hydraulic efficiency, working fluid temperatures $T_H \in [390, 1\,840]\,\text{K}$, and endogenous installed converter capacity $S_{\text{cap}}(\Pi_K) = 1 + 0.018\,\operatorname{softplus}(\Pi_K - 15.0, 0.05)$ (replacing legacy fixed `220/520/340 W/cap` ceilings), bounded strictly by geological fuel stocks (`resourceCoal`, `resourceOil`, `resourceGas`, `resourceUranium`) and recording actual simulated $\dot{E}_{\text{fossil}}$ directly into `WorldBuffer.fossilEnergyFlux`.
* **Physical Units**: $\Pi_K$ [dimensionless], $T_C, T_H$ [$\text{K}$], $\text{LHV}_{\text{wood}} = 15\,\text{GJ/t}$, $\text{LHV}_{\text{coal}} = 24\,\text{GJ/t}$, $\text{LHV}_{\text{oil}} = 42\,\text{GJ/t}$, $\text{LHV}_{\text{gas}} = 50\,\text{GJ/t}$, $\dot{E}_{\text{fossil}}$ [$\text{GJ/yr}$].
* **Root Cause of Divergence**: Closes machine geometry from conserved `resourceCapital` without a forbidden `technologyLevel` state variable (`AGENTS.md` §5.1) and restores the 20th-century autocatalytic fossil-capital expansion loop.
* **Empirical Validation Grounding**: Smil (2017) prime-mover historical chronology; Ayres & Warr (2009) useful exergy series; `CrossTaxaUniversalLawsTest`.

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
* **Canonical Published Formulation**: Hotelling (1931) optimal depletion rule $\frac{\dot{p}(t)}{p(t)} = r$ with extraction $q(t) > 0$ active for all $t \ge 0$ whenever ore stock $S(t) > 0$, without a pyrometallurgical activation threshold.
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

### Entry 22: Multi-Theory Capital Envelope & Lavoisier-Carnot Closure (`TypeBEnginePassRunner`)
* **Subsystem**: `TypeBEnginePassRunner.java` *(the sole Tier 2 Type B orchestrator; Tier 1 DOD kernels run in `SimulationPipeline` and Tier 2 Type A debates are mutually exclusive)*
* **Canonical Literature**: Krausmann, F. et al. (2017). *PNAS*, 114(8), 1880–1885; Smil, V. (2017). *Energy and Civilization*.
* **Canonical Published Formulation**: Independent additive capital accumulation across $M$ standalone economic/institutional theories ($\Delta K_{\text{sum}} = \sum_{e=1}^M \Delta K_e$) with no cross-theory double-counting guard or cellular material stoichiometry debit.
* **Calibrated Simulation Formulation**:
  Combines overlapping Tier 2 Type B capital derivatives via non-diluting upper/lower envelopes, bounds net positive capital deepening by remaining Carnot exergy surplus above Phase 1 Solow-Swan replacement, and debits Krausmann in-use stock stoichiometry:
  $$\Delta K_{\text{env}}^+ = \max_{e \in \mathcal{E}_B} \Delta K_e^+, \qquad \Delta K_{\text{env}}^- = \min_{e \in \mathcal{E}_B} \Delta K_e^-, \qquad \Delta K_{\text{Carnot}} = s_{\text{marg}}\,\frac{\max(0, E_{\text{cell}} - E_{\text{basal}} - E_{\text{maint}} - E_{\text{repl,P1}})\,\Delta t}{e_{\text{embodied}}}$$
  $$\Delta K_{\text{phys}}^+ = \min(\Delta K_{\text{env}}^+,\, \Delta K_{\text{Carnot}}), \qquad (\Delta M_{\text{metal}}, \Delta M_{\text{wood}}, \Delta M_{\text{clay}}) = -(0.05, 0.07, 0.10)\cdot 10^{-3}\Delta K_{\text{phys}}^+$$
* **Physical Units**: $s_{\text{marg}} = 0.12$ [dimensionless], $e_{\text{embodied}} = 15\,\text{MJ/kg}$, $\Delta K$ [$\text{kg}$], $\Delta M$ [$\text{t}$].
* **Root Cause of Divergence**: Prevents $M$-fold capital double-counting and *ex nihilo* mass creation when multiple Tier 2 Type B institutional theories are co-executed (`AGENTS.md` §4.2). *(Individual institutional engine closures such as `TasmanianCulturalRegressionEngine` [Henrich 2004, Eq. 3: $\Delta z = \beta\ln(N^*/N_e)$ regularized via `softplus`] and `AcemogluRobinsonInstitutionsEngine` [expropriation wedge $\tau_{\text{extr}}(\text{Gini})$] operate strictly inside this envelope.)*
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
* **Canonical Published Formulation**: Marchetti & Nakicenovic (1979) logistic primary-energy substitution $\ln\!\left(\frac{f}{1-f}\right) = \alpha t + \beta$ or reserve-driven logit curves allowing unrestricted pre-modern coal transitions whenever coal deposits are co-located with population.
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
* **Subsystems**: `DemographicKernel.java` / `native/ether-core-native/src/demographic.rs` *(single kernel: Java + Rust FFI mirror)*
* **Canonical Literature**: Bocquet-Appel, J.-P. (2011). "When the World's Population Took Off: The Springboard of the Neolithic Demographic Transition". *Science*, 333(6042), 560–561 (DOI: `10.1126/science.1208880`); Bentley, G. R., Goldberg, T., & Jasieńska, G. (1993). *Population Studies*, 47(2), 269–281; van de Kaa, D. J. (1987). *Population Bulletin*, 42(1), 1–59.
* **Canonical Published Formulation**: Discrete empirical fertility regimes without a continuous state-space equation: mobile foragers $b \approx 20\text{--}25\,\text{‰/yr}$ (3.5–4.5 yr lactational-amenorrhea IBI), Neolithic/agrarian $b \approx 40\text{--}45\,\text{‰/yr}$, post-industrial $b \approx 10\text{--}20\,\text{‰/yr}$.
* **Calibrated Simulation Formulation**:
  $$b_{\text{forager}} = 0.022\,\text{yr}^{-1}, \qquad b_{\text{agr}}(k_{\text{pc}}) = 0.042 - 0.016\,\sigma(k_{\text{pc}};\, 2400.0,\, 600.0)$$
  smoothly interpolated by the cellular agrarian sedentarization fraction $w_{\text{agr}} \in [0, 1]$.
* **Physical Units**: $b$ [$\text{yr}^{-1}$], $k_{\text{pc}}$ [$\text{kg/cap}$].
* **Root Cause of Divergence**: Expresses both the Neolithic Fertility Surge and the Modern Demographic Transition strictly as $C^\infty$ functions of conserved physical capital per capita (`AGENTS.md` §5.2) without calendar year gates.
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

### Entry 34: Cellular World3 Non-Renewable Resource Extraction Drag (`World3HybridEngine`)
* **Subsystems**: `World3HybridEngine.java`
* **Canonical Literature**: Meadows, D. H., Meadows, D. L., Randers, J., & Behrens, W. W. (1972). *The Limits to Growth*. Universe Books.
* **Canonical Published Formulation**: 0D global non-renewable resource pool $R(t)$ with piecewise tabular FCAOR (Fraction of Capital Allocated to Obtaining Resources) curve $f_{\text{FCAOR}}(R/R_0)$ and pollution-induced life expectancy multiplier table.
* **Calibrated Simulation Formulation**:
  $$f_{\text{FCAOR},i} = 0.05 + 0.85 \max\!\left(0,\, 1 - \frac{M_{\text{metal},i}}{50\,s_{\text{area},i}}\right)^2, \qquad K_{i,k+1} = K_{i,k}\,e^{-f_{\text{FCAOR},i}\,\Delta t_{\text{yr}}}$$
  $$L_{i,k+1} = 20 + \max(0, L_{i,k} - 20)\,\exp\!\left(-0.005\,\text{softplus}_{5.0}(P_i - 20)\,\Delta t_{\text{yr}}\right)$$
* **Physical Units**: $M_{\text{metal},i}$ [$\text{t}$], $K_i$ [$\text{kg}$], $L_i$ [$\text{yr}$], $P_i$ [dimensionless pollution index], $s_{\text{area},i}$ [dimensionless].
* **Root Cause of Divergence**: Adapts a 0D global tabular System Dynamics model onto variable-area H3 cells with $C^\infty$ smooth thresholds and $L$-stable exponential decay (`AGENTS.md` Contracts 1 & 3, §5). *(Note: exact literature formulations such as Nordhaus DICE $\psi_2 = 0.00236\Delta T^2$ and Myhre $\Delta F = 5.35\ln(C/280)$ are implemented verbatim and documented solely in `SIMULATION_EQUATIONS_AND_VARIABLES.md`.)*
* **Empirical Validation Grounding**: `Tier2NewEnginesValidationTest` & Meadows et al. (1972) Standard Run collapse sensitivity.

---

### Entry 35: Smooth Draft-Animal Fodder Competition & Tractor Reclamation (`DraftAnimalFodderAllocationEngine`)
* **Subsystems**: `DraftAnimalFodderAllocationEngine.java`
* **Canonical Literature**: Wrigley, E. A. (1988). *Continuity, Chance and Change*; Smil, V. (2017). *Energy and Civilization: A History*. MIT Press.
* **Canonical Published Formulation**: Historical accounting estimates showing draft animals consume $20\text{--}35\%$ of arable land/fodder in pre-industrial agrarian economies, followed by discrete 20th-century mechanization replacing draft livestock with tractors.
* **Calibrated Simulation Formulation**:
  $$w_{\text{draft}} = \sigma(p_{\text{eq}}; 50, 15)\,\sigma(k_{\text{pc}}; 40, 15)\,(1 - \sigma(P_{\text{pc}}; 1400, 300))$$
  $$w_{\text{tractor}} = \sigma(p_{\text{eq}}; 50, 15)\,\max\!\left(\sigma(P_{\text{pc}}; 1400, 300),\, \sigma(k_{\text{pc}}; 2800, 700)\right)$$
  with Lavoisier SI conservation debiting retired `biomassLivestock` [$\text{t}$] and crediting reclaimed `biomassAgriculture` [$\text{kg}$].
* **Physical Units**: $P_{\text{pc}}$ [$\text{W/cap}$], $k_{\text{pc}}$ [$\text{kg/cap}$], `biomassLivestock` [$\text{t}$], `biomassAgriculture` [$\text{kg}$].
* **Root Cause of Divergence**: Replaces a discrete historical regime switch with $C^\infty$-smooth physical-observable sigmoids (`AGENTS.md` §5.2).
* **Empirical Validation Grounding**: Wrigley (1988) English arable fodder share & US/European 1910–1960 horse-to-tractor transition (Smil 2017).

---

### Entry 36: $O(N)$ Zero-Sum Constructal Multi-Commodity Trade Advection (`FluxKernel` / `flux.rs`)
* **Subsystems**: `FluxKernel.java` / `native/ether-core-native/src/flux.rs` *(single kernel: Java + Rust FFI mirror)*
* **Canonical Literature**: Tinbergen, J. (1962). *Shaping the World Economy*; Bejan, A. (1996, 2016). *Constructal Law*; Scheidel, W. (2014). *ORBIS*.
* **Canonical Published Formulation**: All-pairs gravity trade matrix $\Phi_{ij} = G \frac{Y_i Y_j}{d_{ij}^\gamma}$ requiring $O(N^2)$ pairwise evaluations across all $N$ grid cells.
* **Calibrated Simulation Formulation**:
  Two-pass $O(N)$ zero-sum pool matching across each conserved commodity $c \in \{\text{food}, \text{wood}, \text{metal}, \text{coal}, \text{oil}, \text{gas}\}$ directly on `WorldBuffer`:
  $$\kappa_{c,i} = \tanh\!\left(\frac{k_{\text{pc},i}}{k_{1/2,c}}\right)\!\left(0.35 + 0.65\tanh\!\left(\frac{W_i}{5\,s_{\text{area},i}}\right)\right), \qquad \tau(\Delta t) = 1 - e^{-1.4\,\Delta t_{\text{yr}}}$$
  $$V_c = \min\!\left(\sum_i s_{c,i},\, \sum_i d_{c,i}\right), \qquad \Delta M_{c,i} = d_{c,i}\frac{V_c}{\sum_k d_{c,k}} - s_{c,i}\frac{V_c}{\sum_k s_{c,k}}, \qquad \sum_i \Delta M_{c,i} = 0$$
* **Physical Units**: `foodResource` [$\text{GJ}$]; `woodResource`, `metalResource`, `resourceCoal`, `resourceOil`, `resourceGas` [$\text{t}$]; $k_{1/2,c}$ [$\text{kg/cap}$].
* **Root Cause of Divergence**: $O(N^2)$ pairwise gravity loops are prohibited by the Computational ROI Filter (`AGENTS.md` §1.2, $N \approx 288\,122$ at H3 Res 4); two-pass pool matching achieves exact zero-sum mass conservation in $O(N)$ linear time and eliminates `H3Cell` split-brain.
* **Empirical Validation Grounding**: `Cycle9BiophysicalEquationsTest.testFluxKernelMultiCommodityZeroSumAdvection` (exact mass conservation to $<10^{-4}$ & Res-4 urban supply parity).

---

### Entry 37: Holling Type II Human Wild Foraging & Imported-Food Carrying Capacity (`DemographicKernel` / `demographic.rs`)
* **Subsystems**: `DemographicKernel.java` / `native/ether-core-native/src/demographic.rs` *(single kernel: Java + Rust FFI mirror)*
* **Canonical Literature**: Holling, C. S. (1959). *Canadian Entomologist*, 91(7), 385–398; Kelly, R. L. (2013). *The Lifeways of Hunter-Gatherers*; Tallavaara, M. et al. (2018). *PNAS*, 115(6), 1232–1237.
* **Canonical Published Formulation**: Holling Type II functional response $H(\rho) = \frac{a \rho}{1 + a h \rho}$ over directly consumable prey density $\rho$ (not total terrestrial lignocellulosic forest phytomass).
* **Calibrated Simulation Formulation**:
  Applies the non-lignocellulosic human-edible fraction $\eta_{\text{edible}} = 5 \times 10^{-4}$ to `biomassNatural` ($a = 1.8\,\text{km}^2/\text{yr}$, $h = 0.20\,\text{yr/GJ}$), bounds portable carcass-derived toolkit capital to $\le 5.0\,\text{kg/cap}$, includes traded granary stock $F_i / \max(0.25, \Delta t_{\text{yr}})$ in cellular carrying capacity $Q_{\text{avail}}$, and integrates somatic `energy[i]` via $L$-stable relaxation $E_{k+1} = E^* + (E_k - E^*)e^{-\lambda(s)\Delta t_{\text{yr}}}$.
* **Physical Units**: $B_{\text{nat}}$ [$\text{t}$], $A_{\text{cell}}$ [$\text{km}^2$], $H_{\text{pc}}$ [$\text{GJ/(pers}\cdot\text{yr)}$], $F_i$ [$\text{GJ}$].
* **Root Cause of Divergence**: `WorldBuffer` stores aggregate standing terrestrial phytomass (`biomassNatural`), >99.9% of which is indigestible lignocellulose; without $\eta_{\text{edible}}$, savannas yield $20\text{--}100\times$ historical forager densities. Including traded `food[h]` in $Q_{\text{avail}}$ restores Contract 3 spatial invariance for high-res urban hexes.
* **Empirical Validation Grounding**: Binford (2001) & Kelly (2013) savanna forager density ($\sim 0.05\text{--}0.25\,\text{hab/km}^2$); `Cycle9BiophysicalEquationsTest.testHollingTypeIIWildForagingBounds`.

---

### Entry 38: Wrigley-Carnot Organic-to-Mineral Prime-Mover Power Gate (`WorldBufferComponentAdapter` / `urban.rs`)
* **Subsystems**: `WorldBufferComponentAdapter.java` / `native/ether-core-native/src/urban.rs` *(single power evaluator: Java + Rust FFI mirror)*
* **Canonical Literature**: Carnot, S. (1824); Wrigley, E. A. (1988, 2010). *Energy and the English Industrial Revolution*. Cambridge University Press; Smil, V. (2017).
* **Canonical Published Formulation**: Historical energy-regime classification distinguishing solar-photosynthetic organic economies ($P_{\text{pc}} \lesssim 400\text{--}600\,\text{W}$) from fossil-mineral economies ($P_{\text{pc}} > 1\,000\text{--}3\,000\,\text{W}$) without a single cellular switching equation.
* **Calibrated Simulation Formulation**:
  $$\eta_{\text{mineral}} = \tanh\!\left(\frac{M_{\text{coal}} + M_{\text{oil}} + M_{\text{gas}} + 500 M_{\text{U}}}{50 + 0.05 N}\right)\!\left(0.15 + 0.85\,\sigma(P_{\text{fire,pc}}; 180\,\text{W}, 60\,\text{W})\right)$$
  $$P_{\text{mineral,pc}} = \eta_{\text{mineral}}\cdot\left(P_{\text{steam}}(k_{\text{pc}}) + P_{\text{grid}}(k_{\text{pc}})\right)$$
* **Physical Units**: $M_{\text{coal}}, M_{\text{oil}}, M_{\text{gas}}, M_{\text{U}}$ [$\text{t}$], $P_{\text{fire,pc}}, P_{\text{mineral,pc}}$ [$\text{W/cap}$].
* **Root Cause of Divergence**: Prevents `UrbanKernel` from spontaneously bootstrapping steam/grid power *ex nihilo* from $k_{\text{pc}}$ alone in pre-industrial scenarios (e.g., `columbian_contact` 1692 CE) when no active fossil combustion is occurring.
* **Empirical Validation Grounding**: Cycle 9 before/after audit (`columbian_contact` `fossilSharePrimaryEnergy` MAPE reduced from $849.7\%$ to $33.0\%$; `maurya_empire` `informationSpeed` MAPE reduced from $13\,489\%$ to $27.0\%$).

---

## 📊 4. Central Summary Matrix of All Calibrated Subsystems (Entries 1 to 38 — Canonical vs. Calibrated Side-by-Side)

| # | Category | Subsystem | Canonical Literature | Canonical Published Formulation | Calibrated Simulation Formulation | Root Cause / Mesh Closure |
|---|---|---|---|---|---|---|
| **1** | Tier 1 | `DynamicEnergyBudgetEngine` | Kooijman (2010), Cahill (1970) | Individual $(E, V)$ reserve/structure ODEs | Cohort $(V, E)$ ODE & quadratic $\mu_{\text{starv}}$ | $O(1)$ cellular cohort aggregation of individual DEB |
| **2** | Tier 1 | `EcologicalStoichiometryEngine` | Sterner & Elser (2002), Loladze (2014) | Piecewise Liebig $\min(N/N_0, P/P_0, K/K_0)$ | $C^\infty$ `softmin` Liebig & `biomassAgriculture` debit | Smooth gradient & Lavoisier grain-to-GJ mass balance |
| **3** | Tier 1 | `ThermohalineStommelAMOCEngine` | Stommel (1961), Broecker (1998) | Dimensionless 2-box $(T, S)$ flow $q = k|\alpha\Delta T - \beta\Delta S|$ | Dimensional Sverdrup 2-box & $-0.22$ seesaw anchored to $T_{\text{base}}$ | Physical units & orbital meltwater without 3D OGCM |
| **4** | Tier 1 | `CharneyVegetationAlbedoEngine` | Charney (1975), Claussen (1999) | Radiative subsidence $\Delta R = -S_0\Delta\alpha \Rightarrow \Delta w = \Delta R/(c_p\Gamma)$ & $P^*(V)$ | Analytical Sahara $\alpha(V)$ fold bifurcation normalized by $A_{\text{cell}}$ | $O(1)$ cusp catastrophe replacing 3D AGCMs |
| **5** | Tier 1 | `StreamPowerErosionEngine` | Whipple & Tucker (1999), Hack (1957) | $\dot{E} = K A_{\text{DEM}}^m S^n$ over routed drainage graph | $\dot{E} = K A_{\text{Hack}}^m S(z)^n$ via inverted Hack law | $O(1)$ catchment area without global DEM routing |
| **6** | Tier 1 | `UrbanKernel` / `urban.rs` | Solow (1956), Garrett (2011), Krausmann (2017) | $\dot{k} = s A k^\alpha - (\delta + n)k$ with abstract TFP $A(t)$ | $\dot{k}_{\text{pc}} = \delta_0 k^*(P, B_{\text{agr}}, N) - \delta_{\text{eff}} k_{\text{pc}}$ | Exergy-grounded capital without $A(t)$ + Lavoisier debit |
| **7** | Tier 1 | `EcologicalDegradationEngine` | UNSCEAR (2000), Steinhauser (2014) | Multi-species chemical + radionuclide decay pools | Two-pool $e^{-\Delta t}$ chem + $\text{softplus}(P-1000)e^{-0.0231\Delta t}$ $^{137}\text{Cs}$ | Single-array closure preserving $>80\,\text{yr}$ nuclear zones |
| **8** | Tier 1 | `ThermodynamicPrimeMoversEngine` | Carnot (1824), Betz (1926), Shockley (1961) | $\eta_C = 1 - T_C/T_H$, $P_w = \frac{1}{2}\rho A v^3 C_p$ given explicit $(A, T_H)$ | $k_{\text{pc}} \mapsto (A_{\text{rotor}}, A_{\text{PV}}, T_H)$ & fuel LHV debit | Closes converter geometry without `technologyLevel` array |
| **9** | Tier 2 | `H3CellPhysicsAndStateHelper` | Garrett (2011), Lotka (1922) | $P = \lambda W$ linking power to monetary wealth $W$ | $\Phi_{\text{exergy}}(p, k_{\text{active}})$ read-only diagnostic | Currency-free thermodynamic diagnostic index |
| **10** | Tier 1 | `AquiferDepletionEngine` | Darcy (1856), Gleeson et al. (2012) | 2D Boussinesq PDE $S_y \partial_t h = \nabla\cdot(T\nabla h) + R - Q$ | Ring-1 $\sum T_{ij}\Delta h_{ij}/d_{ij}$ & areal pumping | Unstructured geodesic H3 Boussinesq discretization |
| **11** | Tier 2 | `ArthurCombinatorialTechnologyEngine` | Arthur & Polak (2006), Kremer (1993) | Discrete combinatorial graph of $N_m$ technology modules | $dK/dt \propto N(1 + k_{\text{pc}}/120)^{1.35}$ | Embodies abstract module counts into conserved kg |
| **12** | Tier 2 | `HotellingResourceDepletionEngine` | Hotelling (1931), Radivojević (2010) | $\dot{p}/p = r$ optimal extraction without smelting threshold | Hill furnace gate $k_{\text{pc}}^3/(k_{\text{pc}}^3 + 65^3)$ | Enforces zero Pleistocene smelting without calendar checks |
| **13** | Tier 2 | `InformationEntropyEngine` | Shannon (1948), Brillouin (1956) | $C = B\log_2(1 + S/N)$ given explicit bandwidth $B$ | $B_{\text{carrier}}(k_{\text{pc}}, p)$ bandwidth closure | Grounds channel capacity in physical roads & power |
| **14** | Tier 2 | `TurchinGoldstoneSDTEngine` | Goldstone (1991), Turchin (2016) | $\Psi = \text{MMP} \cdot \text{EMP} \cdot \text{SFD}$ over currency wages | Bounded spatial $\Psi_i$ over $E_{\text{cal},i}/N_i$ | Singularity-free cellular SDT without currency wages |
| **15** | Tier 2 | `KrugmanCorePeripheryEngine` | Krugman (1991), Fujita et al. (1999) | $O(N^2)$ Dixit-Stiglitz all-pairs price/wage equilibrium | Ring-1 + RoW Dixit-Stiglitz $(G_i, w_i, \omega_i)$ | $O(6)$ geodesic closure replacing $O(N^2)$ all-pairs matrix |
| **16** | Tier 1 | `EntropicMetalDissipationEngine` | Bihouix (2014), Baccini & Brunner (2012) | Mass-flow dissipation $\dot{M}_{\text{loss}} = \delta_{\text{diss}} M$ | $\Delta P_i = 0.10\,\Delta M_i / A_{\text{cell},i}$ | Resolution-invariant areal concentration (`Contract 3`) |
| **17** | Tier 2 | `RicardoDifferentialLandRentEngine` | Ricardo (1817), Samuelson (1959) | Monetary land rent $R = p\cdot MP_L - w$ | $MP_L = \beta_A(B_{\text{agr}}/N)$, `softplus` sharpness $8.0$ | Physical grain/capita profit squeeze without prices |
| **18** | Tier 2 | `LewisDualSectorTurningPointEngine` | Lewis (1954), Ranis & Fei (1961) | Piecewise kink at $MP_{L,A} = \bar{w}_S$ | $C^\infty$ `sigmoid` transition across $MP_{L,A} \lessgtr \bar{w}_S$ | Regularizes piecewise wage kink on single-cell arrays |
| **19** | Tier 2 | `KondratievSchumpeterLongWaveEngine` | Kondratiev (1925), Schumpeter (1939) | Empirical 45–60 yr calendar wave | $\sin(2\pi(\tau \bmod 52)/52)\,\sigma(k_{\text{pc}})$ & $15\%$ scrap | Calendar-free infrastructure phase & Lavoisier metal scrap |
| **20** | Tier 2 | `PomeranzGreatDivergenceEngine` | Pomeranz (2000), Wrigley (2010) | Ghost-acreage land balance $A_{\text{ghost}} = E_{\text{coal}}/y_{\text{wood}}$ | $A_{\text{coal}} = M_{\text{coal}}\text{LHV}/y_{\text{wood}}$ & wood drawdown | Cellular subterranean forest & colonial ghost acreage |
| **21** | Tier 2 | `VonThunenAgriculturalRingsEngine` | von Thünen (1826), Bairoch (1988) | Continuous 2D radial rent $R(r) = Y(p - c - t r)$ | $L_{\text{disk}}(c_{\text{eff}}R_{\text{ring}})$ analytical integral | Sub-grid circular hinterland integration on H3 cells |
| **22** | Tier 2 | `TypeBEnginePassRunner` | Krausmann (2017), Smil (2017) | Additive multi-theory sum $\Delta K = \sum_{e=1}^M \Delta K_e$ | $\Delta K^+_{\text{phys}} = \min(\max_e \Delta K^+_e, \Delta K_{\text{Carnot}})$ + Krausmann debit | Zero $M$-fold double-counting & Carnot/Krausmann bounds |
| **23** | Telemetry | `CliodynamicFormulasRegistry` | Maddison (2020), Smil (2017) | Empirical national accounts $Y_{\text{Int\$}}(t), L(t), D/Y(t)$ | Read-only $C^1$ diagnostics over $(p, k_{\text{active}})$ | Maps conserved SI states to 27 historical series |
| **24** | Tier 2 | `CulturalEntity` & `WarDiplomacyEngine` | Shepard (1987), Axelrod (1997), Allport (1954) | Symmetric $s_{ij} = \exp(-d_{ij})$ homophily | Directed $A(i \to j)$ prior & $1.6\times$ war grievance | Asymmetric prestige/dogma & $\Delta t_{\text{yr}}$-scaled conflict |
| **25** | Telemetry | `CliodynamicFormulasRegistry` | Scheidel (2014), Standage (1998), Amdahl | Separate courier ($v_{\text{mat}}$) & EM ($v_{\text{wave}}$) speeds | $v_{\text{eff}} = [ (1-\phi)/v_{\text{mat}} + \phi/v_{\text{wave}} ]^{-1}$ | Amdahl dual-channel & equine aerobic limit $v \le 120\,\text{km/d}$ |
| **26** | Telemetry | `CliodynamicFormulasRegistry` | Wrigley (2010), Allen (2009), Smil (2017) | Price/reserve-driven logistic fuel substitution | $s_{\text{outcrop}} \le 1.5\%$ & $\sigma(\Phi; 2.05)$ deep dewatering lock | Blocks ancient coal takeoff without steam aquifer pumping |
| **27** | Telemetry | `CliodynamicFormulasRegistry` | Bolt & van Zanden (2020), Sargent & Velde (2002) | Monotonic Gresham debasement $dP/dt < 0$ | $\sigma(S_{\text{capacity}} - S^*)$ bullion reform vs. Gresham | Strong imperial monetary purity vs. fiscal distress debasement |
| **28** | Tier 1 | `EnvironmentalKernel` & `DemographicKernel` | Omran (1971), Cutler & Miller (2005), Smil (2017) | Intensive per-capita water & food storage rates | $F_{\max} = \max(50\,000\,s_{\text{area}}, 6.5\,N)$; $W_{1/2} = 10\,s_{\text{area}}$ | Restores Res 4 vs. Res 7 urban granary & water scale invariance |
| **29** | Events | `EventSystem` | Historical Intervention Catalog | Aggregate window multiplier & `capitalBonusGJ` | Lavoisier SOC boost + embodied `GJ/0.015` Krausmann-debited capital | Eliminates *ex nihilo* food/capital compounding & GJ/kg mismatch |
| **30** | Tier 1 | `DemographicKernel` / `demographic.rs` | Bocquet-Appel (2011), Bentley (1993), van de Kaa (1987) | Discrete empirical CBR regimes ($22 \to 42 \to 26\,\text{‰}$) | $b_{\text{forager}}=0.022$, $b_{\text{agr}}=0.042-0.016\sigma(k_{\text{pc}};2400,600)$ | Smooth $C^\infty$ Neolithic & modern fertility transition |
| **31** | Tier 1 | `EnvironmentalKernel` / `environmental.rs` | Smil (2017), Lieth (1975) | Gross grain $15\,\text{MJ/kg}$ ($\sim 30\%$ loss), $20\text{--}25\,\text{GJ/ha/yr}$ | $e_{\text{edible}}=0.0105\,\text{GJ/kg}$; $Y_{\max}=3.6\times 10^6 s_{\text{area}}$ GJ/yr | Dry-grain net edible conversion & area-scaled arable yield ceiling |
| **32** | Tier 1 | `DemographicKernel` / `demographic.rs` | Boserup (1965), Smil (2017) | Discrete foraging $\to$ plow $\to$ industrial stages | $M_{\text{trophic}} = 1 + 1.22\sigma(45,18) + 5.60\sigma(1200,450)$ | Smooth $C^\infty$ harvest intensification without `technologyLevel` |
| **33** | Tier 1 | `UrbanKernel`, `DemographicKernel`, `EnvironmentalKernel` | Garrett (2011), Krausmann (2017), Wood (1994), Carvalhais (2014) | Monetary $P=\lambda W$, Coale-Trussell $\sigma\approx 10$, FAO spoilage | Explicit $k^*(P)$, $\sigma_{\text{fert}}=13$, IMR $[15,320]\text{‰}$, $\lambda_{\text{spoil}}=0.03$ | Explicit core DOD kernel empirical closure parameters |
| **34** | Tier 2 | `World3HybridEngine` | Meadows et al. (1972) | 0D tabular FCAOR($R/R_0$) & pollution lifespan table | $f_{\text{FCAOR},i}$ quadratic in $M_{\text{metal}}/(50s_{\text{area}})$ & $e^{-\lambda\Delta t}$ | Cellular H3 & $L$-stable $C^\infty$ System Dynamics closure |
| **35** | Tier 2 | `DraftAnimalFodderAllocationEngine` | Wrigley (1988), Smil (2017) | Discrete pre-industrial fodder share ($20\text{--}35\%$) vs. tractors | $w_{\text{draft}}, w_{\text{tractor}}$ `sigmoid` blend + Lavoisier t$\to$kg shift | Smooth $C^\infty$ mechanization without calendar or step cliffs |
| **36** | Tier 1 | `FluxKernel` / `flux.rs` | Tinbergen (1962), Bejan (1996), Scheidel (2014) | $O(N^2)$ pairwise gravity matrix $\Phi_{ij} = G Y_i Y_j / d_{ij}^\gamma$ | $O(N)$ two-pass zero-sum advection across 6 bulk commodities | Satisfies §1.2 ROI filter & eliminates `H3Cell` split-brain |
| **37** | Tier 1 | `DemographicKernel` / `demographic.rs` | Holling (1959), Kelly (2013), Tallavaara (2018) | Holling II $H(\rho) = a\rho/(1+ah\rho)$ over edible prey | $\eta_{\text{edible}}=5\times 10^{-4}$, $Q_{\text{avail}}=Q_{\text{renew}}+F_i/\Delta t$, $L$-stable $E_k$ | Lignocellulose trophic filter & Res 4–7 urban fertility invariance |
| **38** | Tier 1 | `WorldBufferComponentAdapter` / `urban.rs` | Carnot (1824), Wrigley (1988, 2010), Smil (2017) | Organic ($<600\,\text{W}$) vs. mineral ($>1000\,\text{W}$) regimes | $\eta_{\text{mineral}} = \tanh(M_{\text{foss}}/(50+0.05N))(0.15+0.85\sigma(P_{\text{fire}}))$ | Prevents pre-industrial *ex nihilo* steam/grid bootstrapping |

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
| `environmental.rs`, `demographic.rs`, `urban.rs`, `flux.rs`, `culture.rs` & `NativeWorldArena.java` | Per-cell `cell_area_km2` FFI pointer (`WorldBufferRaw` offset `320`, 328 bytes) | Exact geodesic spherical area per cell in Rust (Earth pentagons + off-Earth planets) | ✅ **Remediated (`LIM-04` Closed)** (exact per-cell Java ↔ Rust parity with fallback) |

---

### Entry 31: 4-Stage Leslie Aggregation, Hill Preventive Check & Apex Foraging Off-Take (`DemographicKernel`, `demographic.rs`)
* **Subsystems**: `DemographicKernel.java`, `native/ether-core-native/src/demographic.rs`
* **Canonical Literature**: Leslie, P. H. (1945) *Biometrika* 33(3); Siler, W. (1979) *Ecology* 60(4); Lee, R. D. (1987); Wood, J. W. (1998); Hatton, I. A. et al. (2015) *Science* 349:aac6284; Tallavaara, M. et al. (2018) *PNAS* 115(6):1232.
* **Canonical Published Formulation**: 100-year single-year Leslie age matrices ($100 \times 100$ per cohort) and full multispecies food-web ODEs for terrestrial herbivore off-take.
* **Calibrated Simulation Formulation**:
  1. Aggregates age structure into 4 continuous $L$-stable Leslie stages (`0–14`, `15–44`, `45–64`, `65+`) with closed-form abridged life-table $e_0$ (Preston et al. 2001) and generational-lag perceived IMR ($\tau_{\text{gen}} = 25\,s_{\text{life}}\,\text{yr}$, Caldwell 1976).
  2. Macro-reduced Malthusian preventive check $f_{\text{Hill}}(P) = 1 / (1 + (P / 1.15)^4)$ centered at $P_0 = 1.15$ (preserving physiological fertility for $P \le 0.85$ while enforcing sharp saturation above carrying capacity).
  3. Human apex off-take of Hatton $3/4$ wild herbivore standing stock fixed at $f_{\text{apex}} = 0.015\,\text{yr}^{-1}$ (~15% human share of the ~10% predator/prey annual turnover) and equatorial canopy/pathogen attenuation capped at $0.45$ (Tallavaara et al. 2018).
* **Physical Units**: $\tau_{\text{gen}} = 25.0\,\text{yr}$, $P_0 = 1.15$ [dimensionless], $f_{\text{apex}} = 0.015\,\text{yr}^{-1}$, $e_{\text{game}} = 7.0\,\text{GJ/t}$.
* **Root Cause of Divergence**: Achieves exact $O(1)$ per-cohort memory/CPU complexity across $2.88 \times 10^5$ H3 cells while preserving demographic momentum, delayed fertility transition, subarctic hunting viability, and equatorial pathogen bounds.
* **Empirical Validation Grounding**: Coale-Demeny Model West life tables; UN WPP (1950–2025); Kelly (2013) Table 3-6; Tallavaara et al. (2018).

---

### Entry 32: Continuous Pollution Assimilation, Ozone UV-B Response & Biophysical Agronomic Ceilings
* **Subsystems**: `World3CouplingEngine.java`, `EcologicalDegradationEngine.java`, `OzoneLayerDepletionEngine.java`, `SelectiveBreedingEngine.java`, `SoilNutrientNPKEngine.java`, `PhysicalMediaPrintingEngine.java`
* **Canonical Literature**: Meadows, D. H. et al. (1972) *The Limits to Growth*; Molina, M. J. & Rowland, F. S. (1974) *Nature* 249:810; Teramura, A. H. & Sullivan, J. H. (1994) *Photosynthesis Research* 39:463; Caldwell, M. M. et al. (2007) *Photochem. Photobiol. Sci.* 6:252; Lieth, H. (1975) Miami NPP; Rockström, J. et al. (2009) *Nature* 461:472.
* **Canonical Published Formulation**: Multi-compartment stratospheric chemistry (Chapman/Rowland-Molina ODEs) and separate persistent chemical vs. radionuclide transport pools.
* **Calibrated Simulation Formulation**:
  1. `World3CouplingEngine`: converts `resourceCapital` [kg] to metric tonnes (`PhysicalUnitsHelper.kgToMetricTonnes`), divides by exact spherical `cellAreaKm2`, and applies Monod biospheric assimilation $\lambda_{\text{ass}}(P) = 0.05 / (1 + P/500)$.
  2. `EcologicalDegradationEngine`: replaces the single-scalar `pollution > 1000` step with continuous Michaelis-Menten assimilation $\lambda(P) = 0.023105 + (0.80 - 0.023105)\frac{600}{600+P}$ and drives emissions directly from active combustion flux `energyFire / cellAreaKm2` (zero emissions from unburned underground stocks).
  3. `OzoneLayerDepletionEngine`: replaces the `pollution > 5000` cliff (`-63%/yr` wipeout) with continuous Hill-2 UV-B crop attenuation $\lambda_{\text{UV-B}}(P) = 0.12 \frac{(P/4000)^2}{1 + (P/4000)^2}$ (bounded to empirical 5–12%/yr crop yield penalty under severe stratospheric ozone loss).
  4. `SelectiveBreedingEngine` & `SoilNutrientNPKEngine`: replace hardcoded `360000 + 550000` ceilings with biophysical Miami NPP $\times A_{\text{cell}} \times 250\,\text{kg/(t/km}^2\text{)}$ (`Contract 3`).
  5. `PhysicalMediaPrintingEngine`: replaces discontinuous `kpc > 25 / 350 / 1500` steps with $C^\infty$ `softplus` + Michaelis-Menten material availability.
* **Physical Units**: $A_{\text{cell}}$ [$\text{km}^2$], `capitalTonnes` [$\text{t}$], `energyFire` [$\text{GJ/yr}$], $\lambda$ [$\text{yr}^{-1}$].
* **Root Cause of Divergence**: Eliminates artificial step discontinuities, kg-vs-tonne dimensional bugs, and cross-engine ceiling contradictions while maintaining $O(1)$ per-cell complexity.
* **Empirical Validation Grounding**: Teramura & Sullivan (1994); Caldwell et al. (2007); Lieth (1975); UN FAO historical cereal yields.

---

### 33. Cycle 10 Second-Pass Forensic Audit: Single-Responsibility Ownership, First-Law Stock-vs-Flux Integrity, $L$-Stable Contraction & $C^\infty$ Smoothness Across All 164 Engines

* **Models & Authors**: Smil (2017, *Energy and Civilization*), North (1958, *J. Econ. Hist.* 18:537), Preston et al. (2001, *Demography*), Tainter (1988, *The Collapse of Complex Societies*), Nordhaus (2017, *PNAS* 114:1518), Berger (1978, *J. Atmos. Sci.* 35:2362).
* **Canonical Published Formulation**:
  * Thermal fuel combustion (`coal`, `oil`, `gas`, `uranium`) is debited exactly once and credited to active power flux (`energyFire`); geological reserves (`tonnes`) are stocks, never annual power fluxes (`GJ/yr`).
  * Period life expectancy $e_0$ (`world.lifespan`) is uniquely determined by the 4-stage abridged life table in `DemographicKernel` when `isDemographicKernelManaged()` is true; cultivated crop harvest into `foodResource` is uniquely owned by `DemographicKernel` (`AGENTS.md` §3 Contract 4).
  * Stiff complexity contraction and systemic instability damping use $L$-stable exponential integrators ($y_{k+1} = y_k e^{-\lambda \Delta t}$) rather than explicit Euler $(1 - \lambda \Delta t)$.
* **Calibrated Simulation Formulation**:
  * `PhysicalEnergyGridEngine`: Replaced obsolete hardcoded `kpc` thresholds (`1800/4000/28000`) with direct delegation to `WorldBufferComponentAdapter.computeTotalPowerPerCapitaWatts(buffer, i)`, and removed duplicate `resourceGas` / `resourceUranium` debits (single-owned by `ThermodynamicPrimeMoversEngine`).
  * `MaritimeHighwayEngine`: Removed underground `resourceCoal * 24 + resourceOil * 42` stock addition from power flux; now reads First-Law conserved `computeTotalPowerPerCapitaWatts` with `SmoothMath.softplus(powerW - 300, 0.05)`.
  * `NavalHydrodynamicsFreightEngine`: Fixed Contract 2 dimensional mismatch (`energyFire` in `GJ/yr` converted via `PhysicalUnitsHelper.gjPerYearToWatts(fireArr[i]) / p`) and replaced binary ternary cliffs (`maxKpc > 150`, `maxKpc > 1800 && maxPw > 600`) with $C^\infty$ Michaelis-Menten / logistic curves.
  * `BifurcationChaosEngine`: Replaced hard binary cliffs (`Lyapunov > 0.45 && Variance > 5000`, `pop/areaScale > 100 && gini > 0.6`) and linear Euler decay `pop * (1 - 0.02 * dt)` with $C^\infty$ sigmoids, $L$-stable `Math.exp(-0.02 * localChaos * dt)`, and `if (!buf.isDemographicKernelManaged())`.
  * `StructuralDemographicBifurcationEngine` & `RicardoDifferentialLandRentEngine`: Replaced inverted industrial state-fragility formula (`sf = 1 + 1.5 * sigmoid(kpc - 500)` assigning max fragility to all modern economies) with Turchin (2003, 2016) caloric-surplus & fiscal-inequality distress (`softplus`), guarded crisis mortality with `!buffer.isDemographicKernelManaged()` (eliminating unphysical `-15%` single-tick population wipeouts during full `DemographicKernel` runs while preserving standalone Scheidel 2017 leveling tests), and upgraded `RicardoDifferentialLandRentEngine` to $L$-stable exponential decay (`Math.exp(-r * dt)`).
  * `NetEnergyEROEIEngine`, `ScottAgainstTheGrainPureEngine`, `World3HybridEngine`, `WienerCyberneticHomeostasisEngine`: Guarded `acc.dLifespan` and duplicate crop-harvest `acc.dFoodResource` writes with `if (!buffer.isDemographicKernelManaged())`.
  * `UrbanKernel.java` & `native/ether-core-native/src/urban.rs`: Upgraded Tainter complexity contraction to $L$-stable `Math.exp(-0.05 * maintenanceDrag * dtInYears)` and `PhysicalUnitsHelper.kgToMetricTonnes(netAddedKg)`.
  * `BergmannAllenMorphologyEngine`, `PhysicsTransportEngine`, `MetallurgyEnthalpyEngine`, `ThermohalineStommelAMOCEngine`, `NordhausDiceHybridEngine`, `NordhausDicePureEngine`: Replaced inline SI literals (`* 1000.0`, `* 9.81`) with `PhysicalUnitsHelper` / `PhysicalConstants.STANDARD_GRAVITY_M_PER_S2` and $C^0$ kinks `Math.max(0, x - c)` with `SmoothMath.softplus`.
* **Physical Units**: Power `[W/cap]`, energy flux `[GJ/yr]`, mass `[kg]` / `[t]`, gravity `[m/s^2]`, time `[yr]`.
* **Root Cause of Divergence**: Residual legacy engines bypassed `DemographicKernel` single-ownership (`StructuralDemographicBifurcationEngine` triggered `-15%` crisis wipeouts on industrial cells via inverted `sf(kpc > 500)`, `BifurcationChaosEngine` directly decremented `popArr`, legacy sanitation overwrote `lifespan`) and double-debited `resourceGas`/`resourceUranium` in `PhysicalEnergyGridEngine`, causing premature population decline after 1954 in `great_acceleration_1950`.
* **Empirical Validation Grounding**: Verified via `Cycle9BiophysicalEquationsTest`, `DemographicKernelTest`, `ArchitectureConstitutionTest`, `cargo test --release`, and the 4-scenario high-resolution long-horizon audit (`great_acceleration_1950`, `columbian_contact`, `green_sahara`, `maurya_empire`).

---

### 34. Cycle 10b Exact Lotka-Leslie $R_0$ Identity, Coale-Demeny Mortality, Non-Circular $t_0$ Carnot Power, Parallel Information Channels & Tier 2 Forestry Envelope

* **Models & Authors**: Lotka (1922); Leslie (1945); Coale & Demeny (1983, *Regional Model Life Tables*, Model West); Preston et al. (2001); Becker (1960); Caldwell (1976); Carnot (1824); Smil (2017); Ramankutty & Foley (1999, *Global Biogeochem. Cycles* 13:997).
* **Canonical Published Formulation**:
  * In a continuous-time 4-stage Leslie matrix with transition rates $\alpha_0 = 1/(15 s_{\text{life}})$, $\alpha_1 = 1/(30 s_{\text{life}})$ and mortality hazards $\mu_0, \mu_1$, exact expected reproductive survival across Stage 0 and Stage 1 is $S_{\text{repro}} = (1 - \tilde{q}_0)\frac{\alpha_0}{\alpha_0+\mu_0}\frac{\alpha_1}{\alpha_1+\mu_1}$, ensuring $R_0 = \frac{1}{2}\,N_{\text{surv}}^* \cdot f_{\text{Hill}}(P)$ identically across all mortality regimes.
  * Coale-Demeny Model West unsanitary mortality produces pre-industrial $e_0 \approx 26\text{–}32\,\text{yr}$ and sanitized modern $e_0 \approx 72\text{–}76\,\text{yr}$.
  * Parallel physical courier and electromagnetic communication channels combine by parallel superposition $(1 - \phi_{\text{wave}}) v_{\text{mat}} + \phi_{\text{wave}} v_{\text{wave}}$, never series harmonic Amdahl coupling.
* **Calibrated Simulation Formulation**:
  * `DemographicKernel.java` & `native/ether-core-native/src/demographic.rs`: Upgraded `perceivedAdultSurv` to exact Lotka-Leslie $S_{\text{repro}}$, calibrated Coale-Demeny Model West unsanitary mortality (`muChild = 0.0015 + 0.0185 * unsanitaryExposure`, `muBg = 0.0012 + 0.0138 * unsanitaryExposure`, `mu3` anchored at age 78), and updated Becker-Caldwell generational target `desiredSurvivingChildren = 2.15 + 1.15 * min(1, perceivedImr / 0.20)`.
  * `ThermodynamicPrimeMoversEngine.computeInitialExosomaticPowerWattsPerCapita(H3Cell)` & `PreComputePhase.java`: Broke circular $t_0$ `energyFire = 0` initialization by computing initial Carnot prime-mover power directly from geological reserves and installed capital.
  * `CliodynamicFormulasRegistry.computeInformationTravelSpeed`: Replaced series Amdahl harmonic mean with parallel channel superposition.
  * `PolanyiFictitiousCommoditiesEngine`, `InnisStaplesThesisEngine`, `PomeranzGreatDivergenceEngine`, `TypeBEnginePassRunner`: Added Ramankutty-Foley arable enclosure saturation, fixed Contract 2 tonnes-to-kg conversion in `InnisStaplesThesisEngine`, upgraded all three to $L$-stable exponential extraction, and enforced a non-diluting lower envelope (`minNegNatBio`) on Tier 2 `dBiomassNatural` in `TypeBEnginePassRunner`.
* **Physical Units**: Survival fraction `[dimensionless]`, mortality hazards `[yr^-1]`, power `[W/cap]`, energy flux `[GJ/yr]`, biomass `[t]` / `[kg]`, information speed `[km/day]`.
* **Root Cause of Divergence**: Cycle 10 4-scenario audit exposed a systematic $-15\%$ to $-35\%$ $R_0$ deficit from omitting $\frac{\alpha_1}{\alpha_1+\mu_1}$, circular `energyFire = 0` initialization at $t_0$ (98.3% T0 offset on `fossilSharePrimaryEnergy` in 1950), series Amdahl bottlenecking on `informationSpeed` (100% MAPE), and additive $-9.2\%/\text{yr}$ Tier 2 forest extraction (`-80%` `naturalBiomass` in 26 years).
* **Empirical Validation Grounding**: Verified via `Cycle9BiophysicalEquationsTest`, `DemographicKernelTest`, `ArchitectureConstitutionTest`, `cargo test --release`, and out-of-sample 4-scenario high-resolution validation.

---

### 35. Cycle 10c Pre-Industrial Waterwheel Ceiling (Smil 2017), Pure Generational-Lag Transition Fertility (Caldwell 1976) & Pre-Modern Sovereign Debt Calibration

* **Models & Authors**: Smil (2017, *Energy and Civilization*, Table 4.1); Krausmann et al. (2017, *PNAS* 114:1880); Caldwell (1976); Preston et al. (2001); Reinhart & Rogoff (2009); Stasavage (2011).
* **Canonical Published Formulation**:
  * Pre-industrial hydraulic waterwheels delivered ~2–10 kW per mill across ~500–1,000 inhabitants (~5–20 W/capita regional average, Smil 2017), keeping organic-economy physical capital equilibrium near $150\text{–}300\,\text{kg/cap}$ (Krausmann et al. 2017).
  * In stationary pre-industrial regimes ($\tilde{q}_0 = q_0$), desired surviving family size hovers near slow-growth replacement ($\sim 2.2\text{–}2.45$ surviving children, yielding $+0.1\text{–}0.3\%/\text{yr}$ under Malthusian pressure), while the 20th-century demographic transition boom ($+1.5\text{–}2.0\%/\text{yr}$) emerges endogenously from the 25-year generational lag $(1 - q_0)/(1 - \tilde{q}_0) > 1$ as sanitary mortality plunges.
  * Patrimonial pre-modern states (Antiquity/Song China) carried ~1.5–3.0% GDP sovereign debt, rising to ~10–30% only with late medieval funded war loans (*Monte Comune*, *Prestiti*; Stasavage 2011).
* **Calibrated Simulation Formulation**:
  * `ThermodynamicPrimeMoversEngine` (both `accumulateCellularDerivatives` and `computeInitialExosomaticPowerWattsPerCapita`): Lowered pre-industrial waterwheel ceiling from `160 W/cap` to `20.0 W/cap` (Smil 2017).
  * `WorldBufferComponentAdapter` & `native/ether-core-native/src/urban.rs`: Aligned organic watermill/wind/charcoal fallback ceiling from `220 W/cap` to `25.0 W/cap`.
  * `DemographicKernel` & `native/ether-core-native/src/demographic.rs`: Updated stationary target to `desiredSurvivingChildren = 2.15 + 0.30 * min(1.0, perceivedImr / 0.25)`.
  * `CliodynamicFormulasRegistry.computeSovereignDebtBurden`: Anchored patrimonial baseline to `1.5%` GDP with funded-debt transition above $\Phi \ge 1.12$.
* **Physical Units**: Power `[W/cap]`, surviving children `[dimensionless]`, sovereign debt `[% GDP]`.
* **Root Cause of Divergence**: Out-of-sample Cycle 10b audit (`antonine_plague_165`, `song_dynasty`, `black_death_1347`) showed `millPowerW = 160 W/cap` + `220 W/cap` fallback drove medieval $k^*$ to `841 kg/cap` (causing `+128%` to `+587%` 20-year inflation in `metalSmelting`, `literacy`, `urbanization`, and `GWP`), while `desiredSurvivingChildren = 3.30` produced overly fast `+1.2%/yr` pre-industrial growth and `preModernDebt = 8.5%` created a `479%` T0 offset in 1000 CE Song China.
* **Empirical Validation Grounding**: Verified via `Cycle9BiophysicalEquationsTest`, `DemographicKernelTest`, `ArchitectureConstitutionTest`, `cargo test --release`, and multi-epoch validation across pre-industrial, industrial, and contemporary scenarios.

---

### 36. Cycle 10d Resolution-Invariant Polity Asabiyyah, State-Breakdown Strife Threshold & Domestic Hearth Exergy Deduction

* **Models & Authors**: Ibn Khaldun (1377); Taagepera (1978, *Social Science Research* 7:108); Turchin (2003, *Historical Dynamics*); Turchin & Nefedov (2009, *Secular Cycles*); Carnot (1824); Ayres & Warr (2009); Smil (2017, *Energy and Civilization*).
* **Canonical Published Formulation**:
  * Imperial administrative reach decays with **physical territory area** $[\text{km}^2]$ (Taagepera 1978), never H3 cell count (`AGENTS.md` §3 Contract 3); Asabiyyah follows a bounded mean-reverting secular cycle rather than a one-way ratchet toward zero.
  * Civil strife excess mortality occurs only during active state breakdown when political instability exceeds state capacity ($\Psi > C_{\text{state}}$; Turchin & Nefedov 2009), not continuously during integrative/peaceful regimes.
  * Low-grade domestic cooking/space-heating firewood ($\sim 212\,\text{W/cap}$ above $135\,\text{W/cap}$ somatic metabolism $= 348\,\text{W/cap}$; Smil 2017) cannot be converted into industrial built physical capital (Carnot 1824; Ayres & Warr 2009).
* **Calibrated Simulation Formulation**:
  * `Polity.updateCliodynamicsCycle` (both `H3Cell` and `WorldBuffer` overloads): Replaced H3 cell-count `sizePenalty = log10(valid) * 0.015` (which guaranteed negative Asabiyyah derivative for every polity $> 10$ cells) with true physical area `totalAreaKm2` (`0.08 * log10(1 + totalAreaKm2 / 5e5)`), $L$-stable generational relaxation ($\tau = 40\,\text{yr}$) toward $A^* \in [0.15, 0.92]$, smooth $C^\infty$ `scalePressure = 0.25 * tanh(totalPop / 1e7)` (removing the binary `totalPop > 1_000_000` cliff), and bounded `politicalInstability`.
  * `CliodynamicsEngine.updateCliodynamics`: Gated civil strife mortality smoothly on `breakdownExcess = SmoothMath.softplus(psi - stateCap, 10.0)` when `psi > stateCap`, eliminating the unconditional `-1.5%/yr` planetary population drain on every polity.
  * `TypeBEnginePassRunner`: Deducted the somatic + domestic hearth baseline (`348 W/cap`) from `cellEnergyGjYr` before computing `netExergySurplusGj` for Tier 2 capital deepening, preventing pre-industrial firewood heat from manufacturing industrial capital stocks in Antiquity.
  * `CliodynamicFormulasRegistry.computeInformationTravelSpeed`: Tightened electromagnetic wave sigmoid width (`0.07 -> 0.025`) to prevent pre-industrial telegraph velocity leakage below $\Phi < 2.0$.
* **Physical Units**: Area $[\text{km}^2]$, time $[\text{yr}]$, exergy flux $[\text{GJ/yr}]$, power $[\text{W/cap}]$, velocity $[\text{km/day}]$.
* **Root Cause of Divergence**: Direct inspection of `maurya_empire` and `great_acceleration_1950` `history.json` revealed: (1) `Polity.java` collapsed `asabiyyah -> 0.05` and pegged `PSI = 1.0` on every state $> 10$ cells, causing `CliodynamicsEngine` to kill `-1.5%/yr` across all polities (`-90%` in Maurya, `-43%` in 1950–2025); (2) `TypeBEnginePassRunner` converted domestic firewood into `+56 kg/cap/yr` capital, inflating Maurya `kpc` from `200` to `32,011 kg/cap` in -107 BCE.
* **Empirical Validation Grounding**: Verified via `Cycle9BiophysicalEquationsTest`, `DemographicKernelTest`, `ArchitectureConstitutionTest`, and the 4-scenario multi-epoch long-horizon audit (`great_acceleration_1950`, `columbian_contact`, `green_sahara`, `maurya_empire`).

---

### 37. Sublinear Thermodynamic Dissipation Saturation in Industrial Prime Movers & Autocatalytic Capital Deepening

* **Models & Authors**: Carnot (1824); Ayres & Warr (2009, *The Economic Growth Engine*); Garrett (2011, *Climatic Change* 104:437); Smil (2017, *Energy and Civilization*).
* **Canonical Published Formulation**:
  * Industrial prime-mover capacity scales with installed physical capital density $\Pi_K = K / (N M_b)$, while exergy-driven capital deepening scales with active metabolic power ratio $\Pi_P = P / B_{\text{basal}}$.
  * In coupled ODE integration, unbounded linear scaling ($\Pi_P \propto \Pi_K$ coupled with $\dot{\Pi}_K \propto \Pi_P$) produces a supercritical positive feedback loop ($\dot{\Pi}_K \propto +\lambda \Pi_K$) that exhausts regional fossil reserves in a single unphysical multi-exajoule flash.
* **Calibrated Simulation Formulation**:
  * `ThermodynamicPrimeMoversEngine` (both `accumulateCellularDerivatives` and `computeInitialExosomaticPowerWattsPerCapita`): Replaced unbounded linear `1.0 + 0.018 * softplus(Pi_K - 15)` with sublinear saturating `installedCapacityScale = 1.0 + 6.5 * tanh(softplus(Pi_K - 15.0, 0.25) / 180.0)` (bounding peak OECD-scale per-capita thermal dissipation to realistic Smil 2017 levels ~6–12 kW/cap).
  * `UrbanKernel.java` & `native/ether-core-native/src/urban.rs`: Replaced superlinear `1.85 * pow(softplus(Pi_P - 6.0, 5.0), 1.65)` with sublinear `45.0 * tanh(softplus(Pi_P - 6.0, 5.0) / 14.0)`.
  * `CollectiveExergyCapitalOperator.java` & `native/ether-core-native/src/operators.rs`: Bounded `exergySurplusRatio = 25.0 * tanh(softplus(Pi_P - 3.6, 5.0) / 25.0)`.
* **Physical Units**: Dimensionless ratios $\Pi_K, \Pi_P$, power $[\text{W/cap}]$, energy flux $[\text{GJ/yr}]$, physical capital $[\text{kg}]$.
* **Root Cause of Divergence**: `TargetScenariosOscillationAuditTest` on `world_wars_totalitarian_1914` revealed a transient `18,523 EJ` primary energy flash and `8.69M` GWP spike caused by linear `installedCapacityScale(Pi_K)` feeding linear `exergySurplusRatio(Pi_P)`.
* **Empirical Validation Grounding**: Verified on all 5 canonical scenarios in `TargetScenariosOscillationAuditTest` (`world_wars_totalitarian_1914`: Pop `1.80B -> 2.07B` [MAPE 2.72%, 0 flips], Primary Energy `82.7 -> 78.0 EJ` [0 flips], GWP `1,533 -> 2,187` [0 flips]; plus `pax_romana_augustus_0`, `antonine_plague_165`, `black_death_1347`, `ramesses_ii` all 100% STABLE) and `CrossTaxaUniversalLawsTest` + `cargo test --release`.

---

### 38. Biophysical & Epoch-Raster Cellular/Polity Initialization Closures (Elimination of 15 Uniform Global Constants)

* **Models & Authors**: Jenny, H. (1941, *Factors of Soil Formation*); Post, W. M., et al. (1982, *Nature* 298:156, DOI: `10.1038/298156a0`); Jobbágy, E. G., & Jackson, R. B. (2000, *Ecol. Appl.* 10:423, DOI: `10.1890/1051-0761(2000)010[0423:TVDOSO]2.0.CO;2`); Sachs, J., & Malaney, P. (2002, *Nature* 415:680, DOI: `10.1038/415680a`); Taagepera (1978); Turchin (2003).
* **Canonical Published Formulation**: Soil pedogenesis, organic carbon accumulation, evaporative salinization, coastal upwelling fisheries, vector-borne mortality, and state capacity are spatially heterogeneous functions of climate, topography, biosphere inventory, and historical land-use rather than uniform planetary constants (`soilOrganicCarbon = 25.0`, `soilDepth = 1.0`, `soilSalinity = 0.0`, `lifespan = 40.0`, `fertility = 6.0`, `gini = 0.0`, `tradeNetwork = 0.0`, `biomassFish = 1200`, uniform `capitalK0`, and `Polity` defaults `0.8 / 1.0 / 0.50 / 0.10 / 0.0`).
* **Calibrated Simulation Formulation**:
  * **Natural Equilibrium Soil Organic Carbon (`PreComputePhase.computeNaturalEquilibriumSoc` & `CompiledTelemetryPlan`)**:
    $$\text{SOC}_{\text{nat}}(T, P_{\text{eff}}, z, |\phi|) = \operatorname{clamp}\!\left(\frac{\text{NPP}_{\text{Miami}}(T, P_{\text{eff}})/30}{0.45 \cdot 2^{(T-10)/10}\,(1 - 0.12\sin(2|\phi|))} \cdot \frac{\sigma(T; -8, 3)}{1 + (z/1800)^2} \cdot \frac{\text{SOC}_{\text{planet}}}{1500},\; 0,\; 180\,\frac{\text{SOC}_{\text{planet}}}{1500}\right)$$
    depleted at $t_0$ by $d_{\text{anth}} = 0.5\big(0.28\,\sigma_{\text{neo}}\tanh(\rho/30)\big) + 0.5\big(0.35\,\sigma_{\text{neo}}\,r_{\text{eco}}\big)$ using epoch raster slot 7 (`_ecological.png`). `soilErosionRate` evaluates $(1 - \text{SOC}/\max(10, \text{SOC}_{\text{nat}}))\times 100$.
  * **Soil Depth, Silicate Clay & Evaporative Salinity (`PreComputePhase`)**:
    $$h_{\text{soil}} = (0.10 + 1.90\,w_{\text{weath}})\frac{1}{1+(z/1800)^2}, \qquad M_{\text{clay}} = 350\,h_{\text{soil}}\,w_{\text{weath}}\,s_{\text{area}}, \qquad S_{\text{sal}} = 0.08\tanh\!\left(\frac{\max(0, \text{PET}\cdot s_{\text{subtrop}}/P - 2.5)}{4}\right)\left(1 - \min(1, z/800)\right)$$
  * **Raster-Spatialized Physical Capital, Trade, Lifespan, Fertility & Gini (`PreComputePhase`)**:
    * `resourceCapital`: weighted by $w_i = 0.20 + 1.60\,r_{\text{tech},i}^{1.5}$ (slot 4 `_technology.png`), normalized to preserve exact population-weighted global mean $K_0$.
    * `tradeNetwork`: $100\,r_{\text{trade},i}$ (slot 5 `_tradenetwork.png`).
    * `lifespan`: baseline $e_0(k_{\text{pc}})$ minus pathogen/tropical vector penalty $5.5\,r_{\text{path},i}\,(1 - 0.85\,\sigma(k_{\text{pc}}; 8000, 3000))$ (slot 8 `_pathogen.png`).
    * `giniIndex`: baseline $G(k_{\text{pc}}) + 0.06\,r_{\text{inst},i}\,\sigma_{\text{neo}}$ (slot 6 `_institutional.png`).
  * **Scale-Invariant Coastal/Lacustrine Fisheries (`PreComputeClimateAndResourceHelper`)**: scaled by $s_{\text{area}}$, `aquaticBiomassGtC / 6.0`, marine temperature gate $\sigma(T; -1.5, 2.5)$, and latitudinal upwelling $0.65 + 0.55\sin(2|\phi|)$.
  * **Territorial `Polity` Initialization (`H3BufferAndEventCoordinator.initializePolityStateFromTerritory`)**: computes `stateCapacity` (55% $k_{\text{pc}}$ + 45% mean slot-6 `_institutional.png`), `asabiyyah` ($0.82 - 0.08\log_{10}(1 + A/5\times 10^5) - 0.15\tanh(N/10^7)$), `eliteOverproduction`, `politicalInstability`, and non-zero `treasuryBullion` ($\ge 50\,\text{kg}$) directly from territorial cells.
* **Physical Units**: $\text{SOC}$ [$\text{tC/ha}$], $h_{\text{soil}}$ [$\text{m}$], $M_{\text{clay}}, B_{\text{fish}}$ [$\text{t}$], $e_0$ [$\text{yr}$], $K$ [$\text{kg}$], `treasuryBullion` [$\text{kg}$].
* **Root Cause of Divergence**: Full codebase audit revealed 15 state variables starting at uniform global constants across all epochs and planets (causing 51.6% LGM soil erosion at $t_0$, global 1800 CE coal boom-bust, and tick-0 polity bankruptcy).
* **Known Limitations & A Priori Parameterization Disclosure**:
  1. **Seasonality Ingestion**: `H3Cell.seasonality` now ingests empirical WorldClim Bio4 `_seasonality.png` directly in `PreComputePhase` (falling back to `sin(2|lat|)` only on procedural planets or inside `CompiledTelemetryPlan` where `WorldBuffer` does not yet carry a separate `float[] seasonality` array).
  2. **A Priori Macroscopic Closure Weights**: The mixing coefficients (`0.20 + 1.60 * tech^1.5`, `0.5/0.5` tillage-ecological blend, `5.5 yr` pathogen penalty, `0.55/0.45` institutional blend, and `Polity` equilibrium intercepts) are Category B macroscopic closures—not micro-econometrically estimated constants—and require cross-epoch validation across `-20,000 BP` to `2025 CE`.

---

### 39. Biophysical Agricultural Emergence Gate, Paleolithic `UrbanKernel` Offset, Glacial ESS Albedo & Pareto Apex Wealth Closure

* **Subsystems**: `EnvironmentalKernel.java` / `environmental.rs`, `UrbanKernel.java` / `urban.rs`, `TelemetryDagNodeHelper.java`, `CliodynamicFormulasRegistry.java`.
* **Models & Authors**: Richerson, P. J., Boyd, R., & Bettinger, R. L. (2001, *Am. Antiq.* 66:387, DOI: `10.2307/2694241`); Binford (1968); Boserup (1965); PALAEOSENS Project Members (2012, *Nature* 491:683, DOI: `10.1038/nature11574`); Hansen et al. (2008); Scheidel (2014, 2017); Milanovic, Lindert & Williamson (2011).
* **Calibrated Simulation Formulations**:
  1. **Biophysical `cultivationShare` & Ring-1 Wave-of-Advance Diffusion (`EnvironmentalKernel` & `environmental.rs`)**: Replaced `tanh(k_pc / 15)` (which leaked 26% cultivated agriculture at $k_{\text{pc}} = 4\,\text{kg/cap}$ in `-20,000 BP`) with local emergence coupled to Ring-1 climatically compatible neighbor diffusion (Ammerman & Cavalli-Sforza 1984; Diamond 1997):
     $$g_{\text{diff}}(i) = \max_{j \in \text{Ring}_1(i)} \left[\tanh\!\left(\frac{B_{\text{agri},j}}{10^4\,s_{\text{area},j}}\right)\exp\!\left(-\frac{|T_i - T_j|}{8} - \frac{|P_i - P_j|}{600}\right)\right]$$
     $$f_{\text{cult}} = \sigma(\text{NPP}; 450, 120)\,f_{\text{frost}}(T)\cdot\max\!\big(\sigma(k_{\text{pc}}; 28.0, 3.5),\;\sigma(\rho; 1.20, 0.18),\;0.85\,g_{\text{diff}}(i)\big)$$
  2. **Paleolithic `UrbanKernel` Power Offset (`UrbanKernel` & `urban.rs`)**: Shifted mechanical/industrial $\Pi_P$ onsets above the $348\,\text{W/cap}$ ($\Pi_P = 3.588$) Paleolithic somatic+hearth baseline to $\Pi_P = 4.30$ (scale $1.20$), $\Pi_P = 4.80$ (scale $1.40$), and $\Pi_P = 7.50$ (scale $18.0$) so small Paleolithic fluctuations cannot trigger a coal/oil singularity.
  3. **Glacial Ice-Sheet Albedo ESS Factor (`TelemetryDagNodeHelper`)**: Multiplies Myhre $\text{CO}_2$ anomaly by $1 + 0.85\,\sigma(245 - C_{\text{CO}_2}; 0, 10)$ below $250\,\text{ppm}$ to reflect paleoclimate Earth System Sensitivity ($\approx -3.07^\circ\text{C}$ at $190\,\text{ppm}$ LGM).
  4. **Pedestrian Floor & Pareto Apex Multiple (`CliodynamicFormulasRegistry`)**: Lowered Paleolithic material courier floor in `computeInformationTravelSpeed` from `28.0` to `4.0 km/day` via `4 + 24*sigmoid(Phi, 0.98, 0.03)` while keeping electromagnetic `phiWave` width at `0.07` (RES-01); parameterized Scheidel apex wealth multiple with macroscopic Pareto tail factor $c_{\text{Pareto}} = 0.05\,G^2$.
* **Root Cause of Divergence**: Google Colab LGM run (`-20,000 BP`, `lgm_solutrean`) exposed phantom agriculture at $k_{\text{pc}} = 4\,\text{kg/cap}$ triggering an industrial singularity in `-19,639 BP` ($\Phi = 2.80$, $173.9\text{M}$ pop), Myhre-only LGM cooling (`-1.66 C` vs `-2.77 C`), and `28.1 km/day` Paleolithic information speed.
* **Known Limitations**:
  1. **Single-Hop Ring-1 Diffusion Speed**: `g_diff(i)` propagates one H3 ring per relaxation step; explicit velocity scaling across H3 resolutions 3–6 remains a Category B discretization sensitivity to verify in multiscale convergence tests.
  2. **Scalar vs. 2D Surface `temperatureAnomaly`**: Glacial ESS amplification is a global $\text{CO}_2$-driven proxy rather than integrating the true 2D `WorldBuffer.temperature` surface anomaly directly.
  3. **Empirical Sigmoid Width in `informationSpeed`**: The electromagnetic transition width `0.07` (RES-01) is an empirically calibrated logistic width validated against 1850 telegraph benchmarks (`PostHocCliodynamicMetricsExtractorTest`), not a first-principles physical derivation.
  4. **Macroscopic Pareto Constant**: `c_Pareto = 0.05` in `computeEliteWealthMultiple` approximates top-tail concentration without agent-level wealth distributions.
* **Empirical Validation Grounding**: Verified via `PostHocCliodynamicMetricsExtractorTest` (10/10, 29 canonical variables), `ArchitectureConstitutionTest` (4/4), `AutoEpochScenarioTest` (8/8), `Cycle9BiophysicalEquationsTest` (12/12), `CrossTaxaUniversalLawsTest` (16/16), and `cargo test --release` (2/2).

---

### 40. Category A vs. Category B Epistemic Audit of Paleolithic Stability, Pedogenic Soil Production & Forager IER Closures

* **Subsystems**: `CollectiveExergyCapitalOperator.java` / `operators.rs`, `MetallurgyEnthalpyEngine.java`, `PreComputeBiophysicalInitHelper.java`, `DeforestationErosionEngine.java`, `StreamPowerErosionEngine.java` / `tier1_batch.rs`, `CliodynamicFormulasRegistry.java`.
* **Models & Authors**: Ayres, R. U., & Warr, B. (2009, *The Economic Growth Engine*); Heimsath, A. M., Dietrich, W. E., Nishiizumi, K., & Finkel, R. C. (1997, *Nature* 388:358–361, DOI: `10.1038/41056`); Montgomery, D. R. (2007, *PNAS* 104(33):13268–13272, DOI: `10.1073/pnas.0611508104`); Borgerhoff Mulder, M., et al. (2009, *Science* 326:682–688, DOI: `10.1126/science.1178336`); Milanovic, B., Lindert, P. H., & Williamson, J. G. (2011, *Econ. J.* 121:255–272, DOI: `10.1111/j.1468-0297.2010.02403.x`); Wischmeier & Smith (1978).
* **Strict Category A vs. Category B Separation** (per `AGENTS.md` §8.3):
  1. **`CollectiveExergyCapitalOperator` & `operators.rs`**:
     * *Category A defect fixed*: `softplus(Pi_P - 3.6, 5.0)` leaked $+0.1325 \times 97 \approx +12.9\,\text{W/cap}$ of phantom exergy surplus directly at the Paleolithic somatic+hearth baseline ($\Pi_P = 3.5876$) and diverged from `UrbanKernel`'s onset ($\Pi_P = 4.30$).
     * *Category B closure parameters*: Power onset $\Pi_P = 4.30$ (sharpness `12.0`) and sedentary capital gate $\sigma(\Pi_K; 0.45, 0.12)$ ($\sim 29\,\text{kg/cap}$ for humans) are macroscopic H3 closure thresholds, **not** published constants from Ayres & Warr (2009).
  2. **`MetallurgyEnthalpyEngine`**:
     * *Category A defect fixed*: `curCap / areaScale` used extensive cell capital instead of intensive per-capita capital `capPerCapita` ($\text{kg/cap}$), triggering Chalcolithic smelting on any 100-person Paleolithic band.
     * *Category B closure parameters*: Per-capita pyrotechnological furnace threshold $\sigma(k_{\text{pc}}; 65.0, 12.0)$ ($\text{kg/cap}$) is a macroscopic closure representing permanent kilns/crucibles/bellows rather than a micro-thermochemical constant.
  3. **`PreComputeBiophysicalInitHelper`**:
     * *Category A defect fixed*: `neolithicShare` (`11.0 kg/cap`) contradicted `EnvironmentalKernel.capGate` (`28.0 kg/cap`), seeding Neolithic cereals at $t_0$ in `-20,000 BP`.
     * *Category B closure parameters*: Aligned to $\sigma(k_{\text{pc}}; 28.0, 3.5)$ (Entry 38/39).
  4. **`StreamPowerErosionEngine` / `tier1_batch.rs` & `DeforestationErosionEngine`**:
     * *Literature-grounded physics*: Natural pedogenic soil production $P_{\text{soil}} = 10^{-4}\,\text{m/yr}$ ($0.1\,\text{mm/yr}$, Heimsath et al. 1997; Montgomery 2007) subtracted prior to net topsoil SOC loss ($\Delta z_{\text{net}} = \max(0, \Delta z - P_{\text{soil}}\Delta t)$); RUSLE erosion in `DeforestationErosionEngine` gated on actual canopy loss $1 - B_{\text{nat}}/B_{\text{nat},0}$ or active tillage.
     * *Category B closure parameters*: Tillage exposure half-saturation `50.0 * areaScale` [$\text{t}$] and exponential SOC-to-incision coupling `exp(-50.0 * netTopsoilLossM)` are macroscopic H3 closures.
  5. **`CliodynamicFormulasRegistry.computeInequalityExtractionRatioPct` (Milanovic IER)**:
     * *Category A defect fixed*: Dividing interpersonal forager wealth Gini (`~0.19`, Borgerhoff Mulder et al. 2009) by income-IPF $G^*(\alpha) = 0.054$ at $p = 368\,\text{W/cap}$ saturated IER to `100%` for egalitarian Paleolithic bands.
     * *Category B closure parameters*: Smooth extractive-regime filter $\sigma(G; 0.24, 0.015)\,\sigma(\alpha; 1.15, 0.03)$ is a macroscopic closure (not in Milanovic et al. 2011) that evaluates to $\approx 0$ for egalitarian foraging bands and $\equiv 1.000$ for all agrarian, classical, and modern economies ($\alpha \ge 1.4, G \ge 0.30$).
* **Physical Units**: Dimensionless ratios $\Pi_P, \Pi_K, \alpha, G$, capital density $[\text{kg/cap}]$, soil production rate $[\text{m/yr}]$, biomass $[\text{t}]$, IER $[\%]$.
* **Known Limitations**:
  1. **Dense-Refugia `packGate` Sensitivity**: In `lgm_solutrean` (`-20,000 → -19,500 BP`), high-density LGM refugia exceeding `packGate = 1.20 hab/km²` still initiate localized proto-Neolithic agriculture (`k_pc` stabilizing at `~172 kg/cap` instead of `< 15 kg/cap`, with `soilErosionRate ~ 63.8%` from tillage). A future mechanistic replacement should couple agricultural emergence to Holocene climatic stability ($\text{Var}(T, P)$, Richerson et al. 2001) rather than static density alone.
  2. **Threshold Elimination Roadmap**: All Category B sigmoid thresholds listed above (`Pi_P = 4.30`, `Pi_K = 0.45`, `65 kg/cap`, `G = 0.24`) remain candidates for replacement by explicit thermodynamic/micro-founded state variables (e.g., separate income vs. wealth Gini, explicit kiln/hearth temperature distribution).
* **Empirical Validation Grounding**: Verified across `lgm_solutrean` (`-20,000 → -19,500 BP`: `fossilShare = 0.00%`, `lifeExpectancy = 29.03 yr` vs `29.01 yr` ref [`d = 0.019, ns`], `literacy = 0.84%`, `2D Pearson r = +0.868`), `CrossTaxaUniversalLawsTest` (16/16), `PostHocCliodynamicMetricsExtractorTest` (10/10), `ClosedLoopResourceConservationTest` (15/15), and `cargo test --release` (2/2).

---

### 41. Cross-Scenario Category B Calibration & Structural Limits Ledger (Accumulated Prior to Global Re-Calibration)

Per `AGENTS.md` §8.3, Category B calibration discrepancies and structural model limits observed across independent scenario runs are accumulated here **without per-scenario ad-hoc patching**, so any future revision addresses universal cross-epoch mechanics:

| ID | Observed Across Scenario(s) | Empirical Discrepancy | Root Mechanism (Category B / Structural Limit) | Status |
|---|---|---|---|---|
| **CAL-01** | `lgm_solutrean` (`-20,000 → -19,500 BP`) | `k_pc` rises to `172 kg/cap` and `pop` to `7.6M` (no industrial runaway, `fossilShare = 0%`). | Static density gate `packGate = 1.20 hab/km²` (Entry 39) triggers localized proto-Neolithic agriculture in dense LGM refugia; lacks Holocene climatic-stability variance gate (Richerson et al. 2001). | Documented (Entry 39/40) |
| **CAL-02** | `black_death_1347` (`1347 → 1492 CE`, H3 Res 4, 288k cells) | `k_pc` decays `680 → 417 kg/cap` (`-39%`), flipping Pearson $r$ negative on 15 $\Phi$-coupled observables (`Mean r = -0.262`, despite 2D spatial $r = +0.995$, SSIM `0.990`). | `UrbanKernel` / `CollectiveExergyCapitalOperator` $\Pi_P = 4.30$ threshold (Entry 39/40) creates a dead zone at authentic Late Medieval power ($\Pi_P = 4.06$, `393 W/cap`), suppressing post-plague capital-per-capita deepening. | Documented (Entry 40) |
| **CAL-03** | `black_death_1347` (`1347 → 1492 CE`), `bronze_age_collapse_1200bc` (`-1200 → -905 BCE`, H3 Res 4) | `soilErosionRate` climbs `17.6% → 51.3%` (`1347`) and `0.9% → 54.7%` (`-1200`, vs `22.1%` ref, `139.1%` MAPE). | `DeforestationErosionEngine` `tillageExposure` (Entry 40) applies bare-slope clear-cut decay (`-12%/yr`) to tilled farmland without crop-canopy RUSLE C-factor attenuation or organic humus return (Montgomery 2007). | Confirmed across 2 epochs |
| **CAL-04** | `black_death_1347` (`1347 → 1492 CE`), `bronze_age_collapse_1200bc` (`-1200 → -905 BCE`, pop `4.1M → 11.0M` vs `4.7M` ref) | Catastrophic shocks (Black Death `-10%`, Bronze Age Mega-Drought) are too shallow / single-wave and rebound too rapidly (`+1.5%/yr`). | Single-pulse catalog events lack multi-wave historical shock sequences, and post-shock `densityFeedback -> 1` yields overly fast pre-industrial demographic rebound. | Confirmed across 2 epochs |
| **CAL-05** | `industrial_1800` (`1800 → 1897 CE`, H3 Res 4, 288k cells: `Pop 1.22B vs 1.25B [ns]`, 2D $r=+0.960$) | `fossilSharePrimaryEnergy` starts at `~58%` in 1800 and **falls** (`r = -0.915`) while `primaryEnergy` spikes to `130.8` vs `26.2 EJ`, `GWP 4,763` vs `739`, `literacy 82.8%` vs `17.8%`, `lifeExp 68.4` vs `40.0 yr`, `infoSpeed 221k` vs `4.9k`. | `ThermodynamicPrimeMoversEngine` ignites coal globally wherever reserves and $\Pi_K$ coexist at $t_0$ without regional steam-engine diffusion lag outside NW Europe, creating a 1830s premature modern flash followed by local coal depletion. | High-priority Cat B (H3 Res 4 confirmed) |
| **CAL-06** | `industrial_1800` (`77.4M` vs `1.14M`, Res 4) vs `black_death_1347` (`184k` vs `288k`) vs `bronze_age_collapse` (`59` vs `58k`) | `eliteWealthMultiple` matches Medieval Eurasia (`10^5`) but overshoots ~67× in 19th-century global empires and undershoots in small regional Bronze Age windows. | Constant macroscopic Pareto factor $c_{\text{Pareto}} = 0.05$ (Entry 39) scales linearly with `largestPolityPop` and `surplusRatio` without modern institutional dispersion dampening or regional-window scaling. | Confirmed across 3 epochs |
| **CAL-07** | `bronze_age_collapse_1200bc` (`-1200 → -905 BCE`, H3 Res 4) | `currencyDebasement = 85.1%` vs `0.0%` pre-coinage ref (`T0 Offset = 8318%`). | `CliodynamicFormulasRegistry.computeCurrencyDebasement` uses `mintingGate = sigmoid(Phi, 0.955, 0.010)`, activating coinage purity in the Late Bronze Age (`Phi = 1.02`) prior to historical Iron-Age Lydian coinage (~650 BCE). | Newly Logged |
