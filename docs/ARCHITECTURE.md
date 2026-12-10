# Ether v2 — Unified Thermodynamic & Reversible Cliodynamic Architecture

> **Ether Planetary & Cliodynamic Simulation Laboratory (`v2.0.0`)**  
> *Standard: `AGENTS.md` §1–§11 — Flux Conservation, Total Bidirectional Reversibility, Zero Prescribed Targets, Zero Proxy Telemetry, Strict Java–Rust FFM Parity*

---

## 1. Architectural Philosophy: Six Coupled Universal Laws

Ether v2 replaces target-tracking equilibrium relaxation (`x -> x*`) and homogeneous scalar capital (`resourceCapital`) with a **pure-flux, cell-autonomous, fully reversible six-law core** operating over an Uber H3 hexagonal geodesic mesh (`WorldBuffer` SoA + `AgentBuffer` + Rust `ether-core-native` FFM):

```mermaid
flowchart TD
    P0["Phase 0: Static Geophysics & 100-kyr Paleo Forcing<br/>(Natural Earth Rivers, ETOPO TRI, Soil Fertility, Wild Flora/Fauna, ERA5 Winds, EPICA Dome C)"]
    L1["Law 1: Planetary Ecology & RUSLE<br/>(EnvironmentalKernel + DeforestationErosionEngine)"]
    L2["Law 2: Reversible Allocation Simplex θ_i ∈ Δ^5<br/>(ActivityAllocationKernel: Forage/Pastoral/Agri/Extract/Craft/Coord)"]
    L3["Law 3: Pure-Flux Bi-Class Capital & Entropy<br/>(ThermodynamicCapitalKernel: K_struct, K_conv, ψ_conv, Allen Prices, Φ_m, S_dot)"]
    L4["Law 4: Metabolic Demography & Human Capital<br/>(DemographicKernel: DEB, 4-Stage Leslie, Galor-Weil Quantity-Quality)"]
    L5["Law 5: Anisotropic Conductance Network G_ij<br/>(NetworkFlowKernel + CultureKernel: Trade, Migration, Knowledge, Cultural Segmentation)"]
    L6["Law 6: Endogenous Polity Evolution<br/>(PolityEvolutionEngine: Nucleation, Borders, War-Fiscal Capacity, Inclusiveness, SDT)"]
    T["Direct Physical Telemetry (Zero Φ_exergy Proxies)"]

    P0 --> L1 & L2 & L5
    L1 --> L2 & L4
    L2 --> L1 & L3 & L6
    L3 --> L2 & L5 & L6
    L4 --> L2 & L3
    L5 --> L3 & L6
    L6 --> L2 & L3
    L1 & L2 & L3 & L4 & L5 & L6 --> T
```

---

## 2. Phase 0: Empirical Static Geophysics & 100-kyr Paleoclimate Inputs

Generated deterministically by `org.ether.society.data.StaticGeophysicsRasterGenerator` from authoritative datasets under `data/sources/`:

1. **Static Earth Geophysical & Biogeographical Rasters (`data/maps/ether/earth/static_geophysics/*.png`, 2048×1024 16-bit grayscale, EPSG:4326)**:
   - `earth_river_discharge.png`: Major rivers & alluvial floodplains (Natural Earth 10m) — drives gravity irrigation, alluvial silt replenishment (`LIM-01`), and riverine conductance $G_{ij}$.
   - `earth_terrain_ruggedness.png`: Sub-grid 5×5 elevation Terrain Ruggedness Index (ETOPO 2022) — drives mountain barriers in $G_{ij}$, RUSLE slope factor, and highland refugia.
   - `earth_coastal_shelter.png`: Coastal indentation & shallow-shelf natural harbor suitability.
   - `earth_soil_fertility.png`: Natural soil fertility / CEC (alluvial floodplains, chernozem/loess vs. leached tropical oxisols).
   - `earth_wild_flora_potential.png` & `earth_wild_fauna_potential.png`: Pleistocene/Holocene wild domesticable flora & large herbivore biogeography (Diamond 1997; Fuller et al. 2014; Larson et al. 2014; strictly `0.0` fauna in Australia).
   - `earth_wind_u.png` & `earth_wind_v.png`: Climatological planetary 10m zonal/meridional winds (directional sail conductance).
   - `earth_coal_outcrop_ratio.png`: Surface outcrop accessibility ratio vs. deep water-table seams.
2. **100-kyr Paleoclimate Forcing Series (`data/history/ether/earth/paleo/paleo_forcing_100kyr.json`)**:
   - 512 anchors (200-yr step, $-100\,000\,\text{BP} \to +2025\,\text{CE}$) built from **EPICA Dome C** (3,102 deuterium records + $\text{CO}_2$), **PAGES 2k** (1–2000 CE), **Berger/Laskar** $65^\circ\text{N}$ insolation, **Lambeck/Bintanja** eustatic sea level (`-125 m..0 m`), and empirical rolling **climatic volatility $\sigma_{\text{clim}}(t)$** (high in glacial Pleistocene, dropping sharply at $-11\,700\,\text{BP}$ Holocene).
3. **Runtime Loaders & UI Integration**:
   - `PaleoForcing100KyrService` ($O(\log K)$ zero-allocation runtime interpolation) and `StaticGeophysicsRasterLoader` (cached spherical sampler populating `WorldBuffer` once at $t_0$).
   - Exposed directly in the Resources/Environment UI preview (`ResourcePreviewCanvasBuilder` & `ResourcePreviewPixelRenderer`, modes 15–22, localized across all 6 i18n bundles).

---

## 3. Data-Oriented State Layout (`WorldBuffer` v2, `Polity` v2 & Rust `WorldBufferV2ExtRaw`)

All cellular state resides in contiguous primitive arrays in `org.ether.society.core.dod.WorldBuffer`, mirrored 1-to-1 in C-ABI `WorldBufferRaw` + `WorldBufferV2ExtRaw` (`native/ether-core-native/src/buffers.rs`):

- **Reversible Activity Allocation Simplex $\boldsymbol{\theta}_i \in \Delta^5$**: `thetaForage`, `thetaPastoral`, `thetaAgri`, `thetaExtract`, `thetaCraft`, and implicit `thetaCoord = 1 - sum` (strictly conserving $\sum_{k=0}^5 \theta_k = 1$).
- **Two-Class Physical Capital & Thermodynamic Quality**:
  - `capitalStructural` $K_{\text{struct}}$ [$\text{kg}$]: passive built environment (housing, granaries, roads, canals, ports) — never ignites fossil fuels.
  - `capitalConverter` $K_{\text{conv}}$ [$\text{kg}$]: active exergy converters (mills, furnaces, steam engines, turbines, grids).
  - `converterPowerDensity` $\psi_{\text{conv}}$ [$\text{W/kg}$]: Smil (2017) fleet power-to-mass density physically unlocking steam ($>50\,\text{W/kg}$), aviation ($>200\,\text{W/kg}$), and orbital rocketry ($>5\,000\,\text{W/kg}$).
- **Direct Physical Flux & Human Capital Fields**: `humanCapital` [$\text{yr}$], `usefulWorkFlux` [$\text{GJ/yr}$], `entropyProductionRate` [$\text{W/K}$], `netEroi`, `realWageBasket` [baskets/worker/yr], `fossilEnergyFlux` [$\text{GJ/yr}$], `metalExtractionFlux` [$\text{t/yr}$], `polityId` [`int[]`], `edgeConductance` [`float[6N]`].
- **Orthogonal Polity State (`Polity.java`)**: `fiscalCapacity`, `institutionalInclusiveness`, `sovereignDebtGJ`, `militaryTechDensity`, `projectionLengthKm`, `asabiyyah`, `eliteOverproduction`, `politicalInstability`.

---

## 4. The Six Coupled Universal Laws

1. **Law 1 — Planetary 100-kyr Climate & RUSLE Ecology (`EnvironmentalKernel`, `DeforestationErosionEngine`)**:
   - Drives Farquhar FvCB C3/C4 photosynthesis with dynamic `globalCo2Ppm` (orbital background + anthropogenic fossil emissions), dynamic sea level (exposing/flooding Beringia, Sunda, Sahul), and empirical `climaticVolatility`.
   - Zero hardcoded agriculture trigger: cultivated biomass grows strictly from allocated labor `thetaAgri * pop` and reverts to wild `biomassNatural` via ecological succession when fields are abandoned.
   - RUSLE crop-canopy C-factor (`0.22`), sub-grid TRI slope factor, Montgomery pedogenic humus balance, and alluvial river silt replenishment resolve `LIM-01` and `LIM-09`.
2. **Law 2 — Reversible Time-Energy Allocation (`ActivityAllocationKernel`)**:
   - Evaluates physical marginal net energy return $R_k$ [$\text{GJ/(worker·yr)}$] across all 6 activities (Holling II foraging, trophic-level-2 pastoralism, $\sigma_{\text{clim}}^2$-gated cultivation, Hall 2014 EROI extraction, Bairoch/Bettencourt craft, Mayshar-Moav-Pascali appropriable coordination).
   - Evolves $\boldsymbol{\theta}_i$ bidirectionally via $L$-stable replicator dynamics + conductance-weighted bioclimatic diffusion + exploration $\mu$, enabling both multiple independent agricultural/urban inventions AND spontaneous abandonment (`LIM-07` resolved).
3. **Law 3 — Pure-Flux Bi-Class Capital, Allen Relative Prices & Entropy (`ThermodynamicCapitalKernel`)**:
   - Eliminates `kStar` completely: $\dot{K} = I - \delta(\Phi_m) K$, where Chaisson's free energy rate density $\Phi_m = P_{\text{tot}} / (N M_b + K_{\text{struct}} + K_{\text{conv}})$ governs physical maintenance and Tainter collapse.
   - Investment from craft labor and useful work is bounded by Krausmann/Lavoisier material debits and split between $K_{\text{struct}}$ and $K_{\text{conv}}$ by Robert Allen's (2009) factor-price ratio $w_{\text{real}} / (p_{\text{fuel}} c_{\text{conv}})$ and local `informationBits` — resolving both post-plague capital rebound (`LIM-08`) and the Roman Aeolipile / 1800 synchronous coal flash (`LIM-11`).
4. **Law 4 — Metabolic Demography & Unified Growth Theory (`DemographicKernel`)**:
   - Retains DEB, 4-stage Leslie cohorts, Kleiber/Brown MTE, and cross-taxa `OrganismBiophysicalProfile`, augmented by Galor & Weil (2000) quantity-quality fertility trade-off driven by `humanCapital`.
5. **Law 5 — Anisotropic Conductance Network & Free Cultural Segmentation (`NetworkFlowKernel`, `CultureKernel`)**:
   - Computes anisotropic edge conductance $G_{ij}$ from slope, TRI, rivers, deserts, coastal shelter, directional ERA5 winds under sail, roads, rail, and aviation.
   - Strictly conservative finite-volume trade ($\Phi_{ij} = -\Phi_{ji}$, zero global teleportation), conservative gradient-driven human migration (Out-of-Africa, urban nucleation & abandonment), Kremer-Henrich-Spolaore non-rival knowledge diffusion, and conductance-segmented cultural drift (zero static terrain anchors).
6. **Law 6 — Endogenous Polity Genesis & Competition (`PolityEvolutionEngine`)**:
   - Nucleates sovereign polities from zero initial states when appropriable surplus and $\theta_{\text{coord}}$ cross physical thresholds; expands along $G_{ij}$ up to logistical radius $L_{\text{proj}}(\psi_{\text{conv}})$; co-evolves Tilly/Besley-Persson `fiscalCapacity` and real `sovereignDebtGJ` under border conflict, North-Wallis-Weingast `institutionalInclusiveness` (`LIM-12` resolved), and Turchin SDT fragmentation.

---

## 5. Quantized Multi-Scale Adaptive Time Stepping

`AdaptiveTimeStepController` (integrated into `SimulationTimeCoordinator`) provides an opt-in multi-scale stepping mode alongside the fixed-step fallback:
- Clean quantized calendar rungs: **`1 week`, `1 month`, `1 quarter`, `1 year`, `5 years`, `10 years`, `25 years`** (zero irregular fractional durations).
- **Automatic catastrophe zoom-in**: whenever a catastrophic event fires or relative population/capital/knowledge rates spike, $\Delta t$ snaps immediately to `1 month` (or `1 week`) to preserve full transient fidelity.
