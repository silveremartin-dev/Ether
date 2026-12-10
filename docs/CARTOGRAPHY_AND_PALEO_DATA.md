# ðŸ—ºï¸ Planetary Cartography, Paleoclimate & Empirical GIS Data Pipeline

**Document Version:** 2.1.0 (`v1.0.0-beta.8`)  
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

