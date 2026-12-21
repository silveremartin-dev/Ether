# Regional High-Resolution Raster Suite: Pre-Columbian & Counterfactual Americas

- **Region Key**: `americas_precolumbian`
- **Target H3 Resolution**: Res 5
- **Geographic Bounds (WGS84)**: Lat `[-46.00, 31.00]`, Lon `[-111.00, -34.00]`
- **Pixel Dimensions**: `1540 x 1540` (`180"` / pixel)
- **Covered Scenarios**: `earth_+1200_americas_isolation_1200`, `earth_+1492_whatif_americas_no_contact`
- **Multi-Epoch Checkpoints**: [1200, 1300, 1400, 1492, 1500, 1600, 1700, 1800, 1850]
- **Layers**: `elevation` (16-bit), `temperature` (16-bit), `precipitation` (16-bit), `seasonality` (16-bit), `density` (16-bit pycnophylactic), `biomes` (24-bit RGB), each paired with an ESRI `.pgw` world file.
- **Provenance**: NOAA ETOPO 2022 60s, WorldClim v2.1 5m, HYDE 3.4 5m, Lambeck et al. (2014) eustatic sea-level curve.
