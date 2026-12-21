# ðŸ—ºï¸ Planetary Cartography, Paleoclimate & Empirical GIS Data Pipeline

**Document Version:** 2.2.0 (`v1.0.0-beta.13`)  
**Classification:** Geospatial Data Pipeline, Paleoclimate Forcing & Scientific Provenance  
**Standard:** Cartographic Tensor Provenance Directives (`AGENTS.md §9`)  
**Package Target:** `org.ether.society.data.*`, `org.ether.society.core.*`  

---

## ðŸ“‹ Table of Contents
1. [Geospatial Ingestion Architecture & Uber H3 Mapping](#1-geospatial-ingestion-architecture--uber-h3-mapping)
2. [The 25 Cartographic Simulation Tensor Layers](#2-the-25-cartographic-simulation-tensor-layers)
3. [Empirical Datasets & Academic Source Attributions](#3-empirical-datasets--academic-source-attributions)
4. [Paleoclimate Forcing & Quaternary Reconstructions](#4-paleoclimate-forcing--quaternary-reconstructions)
5. [Critical Peer Review & Epistemic Decoupling ($t_0$ vs. $t > t_0$)](#5-critical-peer-review--epistemic-decoupling-t_0-vs-t--t_0)
6. [High-Resolution Regional Windowed Rasters & Arbitrary-Resolution Custom Import](#6-high-resolution-regional-windowed-rasters--arbitrary-resolution-custom-import)

---

## 1. Geospatial Ingestion Architecture & Uber H3 Mapping

Ether ingests global geophysical, paleoclimatic, mineralogical, and demographic datasets across **6 planetary bodies** (`earth`, `mars`, `mercury`, `moon`, `titan`, `venus`, plus procedural exoplanet presets), normalizing them onto a continuous **Uber H3 hexagonal discrete global grid system (DGGS)**:

```
â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
â”‚                    PLANETARY GIS INGESTION PIPELINE                         â”‚
â”‚                                                                             â”‚
â”‚  Raw External Repositories                                                  â”‚
â”‚  (USGS, NOAA, GEBCO, NASA PDS, IAEA, BGR, Seshat, HYDE 3.4, PANGAEA, WHYMAP)â”‚
â”‚                                   â”‚                                         â”‚
â”‚                                   â–¼                                         â”‚
â”‚  Ingestion & Format Normalization                                           â”‚
â”‚  (GeoTIFF, ESRI ASCII Grid, NetCDF, GeoJSON, CSV, Excel, NASA PDS .lbl)     â”‚
â”‚                                   â”‚                                         â”‚
â”‚                                   â–¼                                         â”‚
â”‚  Coordinate & Spatial Reprojection (WGS84 EPSG:4326 -> Uber H3 Mesh)        â”‚
â”‚                                   â”‚                                         â”‚
â”‚                                   â–¼                                         â”‚
â”‚  Multidimensional Simulation Tensors & Raster Pre-Cache                     â”‚
â”‚  (`WorldBuffer` SoA, Packed Double Buffers, `data/cache/*.png`)              â”‚
â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
```

---

## 2. The 25 Cartographic Simulation Tensor Layers

Every historical epoch directory (`data/maps/ether/<planet>/<year>/`, from `-100,000 BP` to `2025+ CE`) is encoded across **25 standardized PNG raster layers** (**19 continuous 16-bit grayscale scalar PNGs** + **6 categorical 24-bit RGB PNGs**), accompanied by `provenance_and_sources.json`, `README.md`, `cultural_registry.json`, and `state_1d.json`:

| Format | Layer Category | Exact Raster Filenames (`<planet>_<year>_<layer>.png`) | Primary Empirical Source |
| :--- | :--- | :--- | :--- |
| **16-bit Grayscale (19)** | **Geophysical & Bioclimatic (4)** | `elevation`, `temperature`, `precipitation`, `seasonality` *(WorldClim Bio4, ingested by `PreComputeBiophysicalInitHelper`)* | NOAA ETOPO 2022, GEBCO, ERA5, PMIP4, WorldClim 2.1 |
| **16-bit Grayscale (19)** | **Mineral & Energy Reserves (10)** | `coal`, `oil`, `gas`, `uranium`, `helium3`, `iron_copper`, `precious_metals`, `rare_earths`, `geothermal`, `aquifers` | USGS MRDS, BGR, IAEA NFCIS, IHFC, UNESCO WHYMAP |
| **16-bit Grayscale (19)** | **Demographic & Geocultural Scalars (5)** | `density`, `technology`, `institutional`, `ecological`, `pathogen` | HYDE 3.4, Maddison 2020, Seshat, Omran/Preston |
| **24-bit RGB (6)** | **Categorical Geocultural & Biome Layers (6)** | `biomes`, `isogloss`, `kinship`, `rituals`, `sovereignty`, `tradenetwork` | WWF Olson Ecoregions, Glottolog 4.8, D-PLACE, Seshat, Cliopatria, Scheidel ORBIS |

---

## 3. Empirical Datasets & Academic Source Attributions

Ether strictly decouples speculative heuristics from empirical foundations by anchoring each tensor layer in published, peer-reviewed databases:

1. **HYDE 3.4 (History Database of the Global Environment)**:
   * *Citation*: Klein Goldewijk, K., et al. (2017). *Anthropogenic land use estimates for the Holocene – HYDE 3.2*. Earth System Science Data, 9(2), 927-953.
   * *Coverage*: Spatially explicit historical population, cropland, and grazing land from 10,000 BCE to 2025 CE.
2. **Maddison Project Database 2020**:
   * *Citation*: Bolt, J., & van Zanden, J. L. (2020). *Maddison Style Estimates of the Evolution of the World Economy*.
   * *Coverage*: Historical Gross Domestic Product (GDP), real wages, and population densities across millennia.
3. **Seshat: Global History Databank**:
   * *Citation*: Turchin, P., et al. (2018). *Quantitative historical analysis uncovers a single dimension of complexity that structures global variation in human social organization*. PNAS, 115(2), E144-E151.
   * *Coverage*: Imperial complexity, bureaucratic centralization, military technology, and internal crisis frequencies.
4. **PMIP4 / CMIP6 Paleoclimate Simulations**:
   * *Citation*: Kageyama, M., et al. (2018). *The PMIP4 contribution to CMIP6 – Part 4: Scientific objective and experimental design of the Last Glacial Maximum experiments*. Geoscientific Model Development, 10, 4035-4055.
   * *Coverage*: Atmospheric circulation, sea-surface temperature, and ice sheet extents for LGM (-21,000 BP) and Mid-Holocene (-6,000 BP).

---

## 4. Paleoclimate Forcing & Quaternary Reconstructions

During deep-time simulations (e.g. `earth_-100000_out_of_africa` or `earth_-10900_younger_dryas`), climate is driven by astronomical orbital parameters, ice sheet boundaries, and topological migration vectors:

1. **Milankovitch Orbital Cycles**:
   * **Eccentricity** ($e$, $\sim 100\,000\text{ yr}$ and $\sim 405\,000\text{ yr}$): Modulates seasonal insolation extremes.
   * **Obliquity** ($\varepsilon$, $\sim 41\,000\text{ yr}$, $22.1^\circ$ to $24.5^\circ$): Controls the equator-to-pole thermal gradient.
   * **Climatic Precession** ($\varpi$, $\sim 23\,000\text{ yr}$ and $\sim 19\,000\text{ yr}$): Dictates hemisphere-specific monsoon intensities.
2. **Ice Sheet Geometry & Sea Level Transgression**:
   * During the **Last Glacial Maximum (LGM, -21,000 BP)**, sea level dropped by $\approx -125\text{ meters}$, exposing continental shelves:
     * **Beringia**: Terrestrial land bridge connecting Siberia and Alaska.
     * **Sundaland**: Submerged shelf connecting Indochina, Sumatra, Java, and Borneo.
     * **Doggerland**: Dry land bridge across the North Sea connecting Britain to continental Europe.
   * In Ether, when global sea levels fluctuate, H3 hexagonal cells dynamically toggle between terrestrial (`elevation >= 0`) and maritime (`elevation < 0`), shifting friction and carrying capacities accordingly.
3. **Vector Geometries & Paleolithic Dispersal Corridors (`data/history/ether/earth/paleo/`)**:
   * **19 Global Migration Corridors (`migration_routes.json`)**:
     * *Out of Africa*: Southern Coastal Dispersal (Bab-el-Mandeb $\to$ South Arabian Coast $\to$ India $\to$ Sunda $\to$ Sahul) and Northern Levantine Route (Nile $\to$ Sinai $\to$ Levant $\to$ Balkans $\to$ Aurignacian Europe).
     * *Eurasia & Sahul*: Eurasian Steppe Mammoth Highway, Mediterranean Coastal Expansion, East Asian Coastal Expansion, and Austronesian Maritime Expansion.
     * *Sahara Paleoclimatic Corridor*: Green Sahara humid corridor connecting East Africa, Lake Mega-Chad, Ahaggar, and Maghreb.
     * *Americas Colonization*: Pacific Coastal Route (Kelp Highway), Ice-Free Corridor (McKenzie/Yukon), Clovis Interior Dispersal, Amazonian Riverine Basin, Andean Highland Spine, South American Atlantic Coastal Highway, and Fuegian Magellanic Terminal Route.
   * **Hominin Hearths (`hominin_hearths.json`)**: Georeferenced archaeological base camps and fossil sites across Africa (Omo Kibish, Florisbad), the Levant (Skhul, Qafzeh), Europe (Atapuerca, Neanderthal refugia), and Asia (Denisova Cave, Zhoukoudian).
   * **Quaternary Continental Ice Sheets (`ice_sheets.json`)**: Polygons defining the Laurentide, Cordilleran, Fennoscandian, Barents-Kara, and Patagonian ice caps.

---

## 5. Critical Peer Review & Epistemic Decoupling ($t_0$ vs. $t > t_0$)

To guarantee scientific falsifiability, Ether enforces a strict ontological separation between **Initial Boundary Conditions** and **Dynamical Physical Ticks**:

$$\text{Simulation State at } t = \underbrace{\mathbf{X}(t_0)}_{\text{Empirical Archaeological Tensor}} + \int_{t_0}^{t} \underbrace{\mathbf{F}\left(\mathbf{X}(\tau), \mathbf{u}(\tau)\right)}_{\text{Coupled Physical & Cliodynamic ODEs}} d\tau$$

1. **Planetary Encapsulation & Initial Conditions ($t = t_0$)**: Formed exclusively from archaeological, geological, and historical data manifests stored across three canonical roots (`AGENTS.md §9`): 2D rasters in `data/maps/ether/<planet>/<year>/`, historical catalogs in `data/history/ether/<planet>/` (`demographics/`, `events/`, `leaders/`, `paleo/`, `treaties/`), and 1D continuous baselines in `data/variables/` (`historical/` and `projections/`). No speculative forward-extrapolations are mixed into $t_0$.
2. **Dynamical Trajectory ($t > t_0$)**: Governed entirely by invariant conservation laws (Tier 1) and pluggable cliodynamic hypotheses (Tier 2).
3. **Falsification Protocol**: Any divergence between the simulated state $\mathbf{X}_{\text{sim}}(t)$ and the target empirical benchmark $\mathbf{X}_{\text{obs}}(t)$ is objectively quantified via Normalized Root Mean Square Error (NRMSE) and Kolmogorov-Smirnov distance ($D_{\text{KS}}$), allowing flawed sociological theories to be definitively falsified.

---

## 6. High-Resolution Regional Windowed Rasters & Arbitrary-Resolution Custom Import

While the global archive (`2048 x 1024 px`, $\approx 19.5\,\text{km/px}$ at the equator) is optimal for global H3 Resolutions 0–4, regional scenarios at **H3 Resolutions 5, 6, and 7** ($\sim 1.2\text{–}9.9\,\text{km}$ cell circumradius) require sub-5 km topographic coastlines, fluvial valleys, and demographic fidelity.

### 6.1 Directory Layout & Mandatory Raster Documentation
All regional high-resolution tiles live under `data/maps/ether/<planet>/regions/<regionKey>/`:
```text
data/maps/ether/earth/regions/
├── README.md                                  # Master regional catalog & custom import guide
└── <regionKey>/
    ├── region_manifest.json                   # Canonical WGS84 bounds, scenarios, epochs, layers, sources
    ├── README.md                              # Mandatory human-readable provenance & layer specification
    └── <epoch>/                               # Start, intermediate statistical checkpoints, and end epochs
        ├── <regionKey>_<epoch>_elevation.png  # 16-bit grayscale (NOAA ETOPO 2022 60" + Lambeck eustasy)
        ├── <regionKey>_<epoch>_elevation.pgw  # Companion ESRI World File
        ├── <regionKey>_<epoch>_temperature.png
        ├── <regionKey>_<epoch>_precipitation.png
        ├── <regionKey>_<epoch>_seasonality.png
        ├── <regionKey>_<epoch>_density.png    # 16-bit bijective log density (pycnophylactic vs. global)
        └── <regionKey>_<epoch>_biomes.png     # 24-bit RGB Holdridge/Whittaker biomes
```
Every regional folder **must** ship both a `region_manifest.json` and a `README.md` documenting geographic bounds, pixel resolution, covered scenarios, multi-epoch checkpoints, and empirical dataset provenance.

### 6.2 Canonical Coverage (All 17 H3 Res 5, 6 & 7 Scenarios)
`RegionalHighResRasterGenerator` produces **14 deduplicated regional tile suites** (with a $+1^\circ$ perimeter buffer to prevent edge-interpolation artifacts) covering all 17 windowed H3 Res 5/6/7 scenarios across their start, intermediate, and end epochs:
* **H3 Resolution 7 ($60'' \approx 1.85\,\text{km/px}$)**: `fertile_crescent`, `ancient_egypt`, `assyrian_empire`, `mesoamerica`, `ramesses_ii`, `tokugawa_japan`.
* **H3 Resolution 6 ($90''\text{–}120'' \approx 2.8\text{–}3.7\,\text{km/px}$)**: `eastern_mediterranean_bronze_age`, `maurya_india`, `roman_mediterranean` (shared across Augustus 0 CE, Roman Empire 0–476 CE, and Antonine Plague 165 CE), `mali_west_africa`.
* **H3 Resolution 5 ($150''\text{–}240'' \approx 4.6\text{–}7.4\,\text{km/px}$)**: `sahul`, `beringia` (natively crossing the $\pm 180^\circ$ antimeridian `[139°, -119°]`), `green_sahara`, `americas_precolumbian` (shared across 1200 CE Isolation and 1492 CE Counterfactual).

### 6.3 Zero-Seam Pycnophylactic Conservation & Multi-Epoch 2D Evaluation
* **Zero Boundary Seam**: Regional tiles are activated by `RegionalRasterTileRepository` strictly when `regionBounds.covers(scenarioBounds)` and `scenario.isClippingEnabled()`. For every epoch, regional `density` is masked to crisp 60″ ETOPO land coastlines (`elev >= 0`) and rescaled so its spherical population integral $\iint_{\text{region}} \rho_{\text{hires}}\,dA$ equals the exact global $2048 \times 1024$ integral $\iint_{\text{region}} \rho_{\text{global}}\,dA$.
* **Multi-Epoch 2D Statistical Comparison**: `SpatialRasterFidelityAuditHelper`, `CellularMapComparisonMetrics`, and `MapComparisonMetrics` automatically resolve bounded regional density rasters at start, intermediate, and end evaluation horizons via `RegionalRasterTileRepository.RasterBounds`, ensuring apples-to-apples Pearson $r$, SSIM, RMSE, and Jaccard scoring at native H3 Res 5–7 resolution.

### 6.4 Importing Any Custom Raster at Any Resolution
Users and researchers may drop **any** custom PNG raster (arbitrary width $\times$ height, 8-bit grayscale, 16-bit unsigned grayscale, or 24-bit RGB) for **any** built-in or custom layer name into `data/maps/ether/<planet>/regions/<custom_region>/<epoch>/<layer>.png` (or `<prefix>_<layer>.png`):
1. **Companion ESRI World File (`.pgw`, `.tfw`, or `.wld`)**: Automatically parsed by `RasterBounds.fromWorldFile(...)` (including antimeridian-crossing longitudes) and takes precedence per layer, enabling mixed pixel resolutions across different layers inside the same region.
2. **Manifest Fallback (`region_manifest.json`)**: When no per-layer world file is present, bounds are inherited from `minLat`, `maxLat`, `minLng`, `maxLng` in `region_manifest.json`.
3. **Automatic Per-Layer Fallback**: Any layer absent from a regional folder transparently falls back to the canonical global `2048 x 1024` empirical raster without failing initialization.


