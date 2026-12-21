# Regional High-Resolution Raster Suite: Pleistocene Beringia (Antimeridian Land Bridge)

- **Region Key**: `beringia`
- **Target H3 Resolution**: Res 5
- **Geographic Bounds (WGS84)**: Lat `[44.00, 76.00]`, Lon `[139.00, -119.00]` *(crosses antimeridian)*
- **Pixel Dimensions**: `1530 x 480` (`240"` / pixel)
- **Covered Scenarios**: `earth_-25000_beringia`
- **Multi-Epoch Checkpoints**: [-25000, -20000, -15000, -10000]
- **Layers**: `elevation` (16-bit), `temperature` (16-bit), `precipitation` (16-bit), `seasonality` (16-bit), `density` (16-bit pycnophylactic), `biomes` (24-bit RGB), each paired with an ESRI `.pgw` world file.
- **Provenance**: NOAA ETOPO 2022 60s, WorldClim v2.1 5m, HYDE 3.4 5m, Lambeck et al. (2014) eustatic sea-level curve.
