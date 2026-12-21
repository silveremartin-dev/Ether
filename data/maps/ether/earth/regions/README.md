# Ether High-Resolution Regional Windowed Rasters

This directory contains arbitrary-resolution regional raster suites covering all 17 H3 Resolution 5, 6, and 7 windowed scenarios.
Each region includes multi-epoch checkpoints (start, intermediate statistical comparison horizons, and end epochs) with pycnophylactic population conservation against the global `2048x1024` baseline.

## Regional Catalog

| Region Key | H3 Res | Dimensions | Pixel Size | Bounds (Lat x Lon) | Epochs | Scenarios |
| :--- | :---: | :---: | :---: | :--- | :---: | :--- |
| `fertile_crescent` | 7 | 870x630 | 60" | `[29.0..39.5] x [33.0..47.5]` | 4 | earth_-8000_fertile_crescent |
| `ancient_egypt` | 7 | 840x780 | 60" | `[20.0..33.0] x [23.0..37.0]` | 5 | earth_-3000_ancient_egypt |
| `assyrian_empire` | 7 | 960x840 | 60" | `[27.0..41.0] x [37.0..53.0]` | 6 | earth_-1900_assyrian_empire |
| `mesoamerica` | 7 | 1320x840 | 60" | `[11.0..25.0] x [-106.0..-84.0]` | 7 | earth_-1500_mesoamerica |
| `ramesses_ii` | 7 | 1200x1200 | 60" | `[17.0..37.0] x [23.0..43.0]` | 2 | earth_-1279_ramesses_ii |
| `tokugawa_japan` | 7 | 1200x1020 | 60" | `[29.0..46.0] x [127.0..147.0]` | 6 | earth_+1639_tokugawa_japan |
| `eastern_mediterranean_bronze_age` | 6 | 1160x760 | 90" | `[25.0..44.0] x [17.0..46.0]` | 4 | earth_-1200_bronze_age_collapse_1200bc |
| `maurya_india` | 6 | 960x1160 | 90" | `[7.0..36.0] x [67.0..91.0]` | 5 | earth_-300_maurya_empire |
| `roman_mediterranean` | 6 | 1710x960 | 120" | `[24.0..56.0] x [-11.0..46.0]` | 10 | earth_+0_pax_romana_augustus_0, earth_+0_roman_empire, earth_+165_antonine_plague_165 |
| `mali_west_africa` | 6 | 1400x880 | 90" | `[4.0..26.0] x [-19.0..16.0]` | 4 | earth_+1324_mali_empire |
| `sahul` | 5 | 1080x816 | 150" | `[-43.0..-9.0] x [111.0..156.0]` | 5 | earth_-50000_sahul |
| `beringia` | 5 | 1530x480 | 240" | `[44.0..76.0] x [139.0..-119.0]` | 4 | earth_-25000_beringia |
| `green_sahara` | 5 | 1340x880 | 180" | `[-1.0..43.0] x [-21.0..46.0]` | 4 | earth_-6000_green_sahara |
| `americas_precolumbian` | 5 | 1540x1540 | 180" | `[-46.0..31.0] x [-111.0..-34.0]` | 9 | earth_+1200_americas_isolation_1200, earth_+1492_whatif_americas_no_contact |

## Importing Custom Arbitrary-Resolution Rasters

Drop any custom PNG (any pixel width/height, 8-bit or 16-bit grayscale, or 24-bit RGB) into:
`data/maps/ether/<planet>/regions/<your_region>/<epoch>/<layer>.png`
alongside a companion ESRI World File (`<layer>.pgw` / `.tfw` / `.wld`) or a `region_manifest.json` declaring `minLat`, `maxLat`, `minLng`, `maxLng`.
Per-layer world files automatically override manifest bounds, so mixed resolutions across layers are natively supported.
