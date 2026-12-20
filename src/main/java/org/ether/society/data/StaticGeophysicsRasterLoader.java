/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferUShort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cached loader and spherical sampler for Earth's static geophysical and biogeographical
 * 16-bit grayscale rasters under {@code data/maps/ether/earth/static_geophysics/}.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class StaticGeophysicsRasterLoader {

    private static final Logger logger = LoggerFactory.getLogger(StaticGeophysicsRasterLoader.class);
    private static final Path MAPS_ETHER_ROOT = Path.of("data/maps/ether");
    private static final Map<String, RasterGrid> CACHE = new ConcurrentHashMap<>();

    private record RasterGrid(int width, int height, short[] pixels) {
        float sampleNormalized(double lat, double lon) {
            if (width <= 0 || height <= 0 || pixels == null) {
                return 0.0f;
            }
            int x = Math.clamp((int) Math.floor(((lon + 180.0) / 360.0) * width), 0, width - 1);
            int y = Math.clamp((int) Math.floor(((90.0 - lat) / 180.0) * height), 0, height - 1);
            return (pixels[y * width + x] & 0xFFFF) / 65535.0f;
        }
    }

    private StaticGeophysicsRasterLoader() {
    }

    /**
     * Samples a normalized [0, 1] value from a named static geophysics raster at (lat, lon).
     *
     * @param layerFileName file name inside {@code static_geophysics/} (e.g. {@code earth_river_discharge.png})
     * @param lat           latitude in degrees
     * @param lon           longitude in degrees
     * @param fallback      default value if raster is unavailable
     * @return sampled normalized value in [0, 1]
     */
    public static float sampleNormalized(String layerFileName, double lat, double lon, float fallback) {
        return sampleNormalizedForPlanet("earth", layerFileName, lat, lon, fallback);
    }

    /**
     * Samples a normalized [0, 1] value from a planet-specific static geophysics raster at (lat, lon).
     *
     * @param planetKey    canonical planet key ({@code earth}, {@code mars}, {@code moon}, {@code mercury}, {@code venus}, {@code titan})
     * @param layerSuffix  file suffix (e.g. {@code river_discharge.png} or {@code earth_river_discharge.png})
     * @param lat          latitude in degrees
     * @param lon          longitude in degrees
     * @param fallback     default value if raster is unavailable
     * @return sampled normalized value in [0, 1]
     */
    public static float sampleNormalizedForPlanet(String planetKey, String layerSuffix, double lat, double lon, float fallback) {
        String planet = (planetKey != null && !planetKey.isBlank()) ? planetKey.toLowerCase(java.util.Locale.ROOT) : "earth";
        String cleanSuffix = layerSuffix.startsWith(planet + "_") ? layerSuffix : (layerSuffix.startsWith("earth_") ? planet + layerSuffix.substring(5) : planet + "_" + layerSuffix);
        String cacheKey = planet + "/" + cleanSuffix;
        RasterGrid grid = CACHE.computeIfAbsent(cacheKey, k -> loadGrid(planet, cleanSuffix));
        if (grid.pixels == null) {
            return fallback;
        }
        return grid.sampleNormalized(lat, lon);
    }

    /**
     * Samples river discharge proxy in [0, 1] (scaled to m^3/s via {@code 10^(5.0 * v) - 1}).
     */
    public static float sampleRiverDischargeM3s(double lat, double lon) {
        float v = sampleNormalized("earth_river_discharge.png", lat, lon, 0.0f);
        if (v <= 0.001f) {
            return 0.0f;
        }
        return (float) (Math.pow(10.0, 5.0 * v) - 1.0);
    }

    /**
     * Samples sub-grid Terrain Ruggedness Index in meters [0..1800 m].
     */
    public static float sampleTerrainRuggednessMeters(double lat, double lon) {
        return sampleNormalized("earth_terrain_ruggedness.png", lat, lon, 0.05f) * 1800.0f;
    }

    /**
     * Samples natural coastal harbor shelter suitability in [0, 1].
     */
    public static float sampleCoastalShelter(double lat, double lon) {
        return sampleNormalized("earth_coastal_shelter.png", lat, lon, 0.0f);
    }

    /**
     * Samples natural soil fertility / CEC index in [0, 1].
     */
    public static float sampleSoilFertility(double lat, double lon) {
        return sampleNormalized("earth_soil_fertility.png", lat, lon, 0.45f);
    }

    /**
     * Samples wild domesticable flora biogeographical potential in [0, 1].
     */
    public static float sampleWildFloraPotential(double lat, double lon) {
        return sampleNormalized("earth_wild_flora_potential.png", lat, lon, 0.10f);
    }

    /**
     * Samples wild domesticable large mammal biogeographical potential in [0, 1].
     */
    public static float sampleWildFaunaPotential(double lat, double lon) {
        return sampleNormalized("earth_wild_fauna_potential.png", lat, lon, 0.0f);
    }

    /**
     * Samples climatological zonal wind component u in m/s ([-20, +20]).
     */
    public static float sampleWindUMps(double lat, double lon) {
        return (sampleNormalized("earth_wind_u.png", lat, lon, 0.5f) - 0.5f) * 40.0f;
    }

    /**
     * Samples climatological meridional wind component v in m/s ([-20, +20]).
     */
    public static float sampleWindVMps(double lat, double lon) {
        return (sampleNormalized("earth_wind_v.png", lat, lon, 0.5f) - 0.5f) * 40.0f;
    }

    /**
     * Samples surface coal outcrop accessibility ratio in [0, 1].
     */
    public static float sampleCoalOutcropFraction(double lat, double lon) {
        return sampleNormalized("earth_coal_outcrop_ratio.png", lat, lon, 0.0f);
    }

    /**
     * Populates all static Earth geophysical &amp; biogeographical fields in {@link org.ether.society.core.dod.WorldBuffer}
     * once per buffer instance (O(N), zero per-tick cost).
     *
     * @param world target world buffer
     */
    public static void populateWorldBuffer(org.ether.society.core.dod.WorldBuffer world) {
        populateWorldBuffer(world, "earth");
    }

    /**
     * Populates all static planetary geophysical &amp; biogeographical fields in {@link org.ether.society.core.dod.WorldBuffer}
     * for any supported planet ({@code earth}, {@code mars}, {@code moon}, {@code mercury}, {@code venus}, {@code titan}).
     *
     * @param world     target world buffer
     * @param planetKey canonical planet identifier
     */
    public static void populateWorldBuffer(org.ether.society.core.dod.WorldBuffer world, String planetKey) {
        populateWorldBuffer(world, planetKey, 24.0);
    }

    /**
     * Populates static geophysics fields for {@code planetKey}, using {@code dayLengthHours} to scale
     * planetary Hadley/Ferrel/Polar circulation bands on custom procedural worlds (Held &amp; Hou 1980).
     *
     * @param world          target world buffer
     * @param planetKey      canonical planet identifier
     * @param dayLengthHours planetary rotation period in hours (e.g. {@code 24.0} for Earth)
     */
    public static void populateWorldBuffer(org.ether.society.core.dod.WorldBuffer world, String planetKey, double dayLengthHours) {
        if (world == null || world.isStaticGeophysicsLoaded()) {
            return;
        }
        String planet = (planetKey != null && !planetKey.isBlank()) ? planetKey.toLowerCase(java.util.Locale.ROOT) : "earth";
        Path planetStaticDir = MAPS_ETHER_ROOT.resolve(planet).resolve("static_geophysics");
        boolean hasPrebuiltRasters = Files.isDirectory(planetStaticDir)
                && Files.exists(planetStaticDir.resolve(planet + "_terrain_ruggedness.png"));

        if (!hasPrebuiltRasters) {
            populateProceduralFromWorldBuffer(world, dayLengthHours);
            return;
        }

        int cap = world.getCapacity();
        float[] river = world.getRiverDischarge();
        float[] tri = world.getTerrainRuggedness();
        float[] shelter = world.getCoastalShelter();
        float[] fert = world.getSoilFertility();
        float[] flora = world.getWildFloraPotential();
        float[] fauna = world.getWildFaunaPotential();
        float[] windU = world.getPrevailingWindU();
        float[] windV = world.getPrevailingWindV();
        float[] outcrop = world.getCoalOutcropFraction();
        float[] app = world.getSeasonalAppropriability();
        float[] temp = world.getTemperature();
        float[] rain = world.getRainfall();

        for (int i = 0; i < cap; i++) {
            double lat = world.getLatitude(i);
            double lon = world.getLongitude(i);
            float rvNorm = sampleNormalizedForPlanet(planet, "river_discharge.png", lat, lon, 0.0f);
            river[i] = rvNorm <= 0.001f ? 0.0f : (float) (Math.pow(10.0, 5.0 * rvNorm) - 1.0);
            tri[i] = sampleNormalizedForPlanet(planet, "terrain_ruggedness.png", lat, lon, 0.05f) * 1800.0f;
            shelter[i] = sampleNormalizedForPlanet(planet, "coastal_shelter.png", lat, lon, 0.0f);
            fert[i] = sampleNormalizedForPlanet(planet, "soil_fertility.png", lat, lon, 0.25f);
            flora[i] = sampleNormalizedForPlanet(planet, "wild_flora_potential.png", lat, lon, 0.0f);
            fauna[i] = sampleNormalizedForPlanet(planet, "wild_fauna_potential.png", lat, lon, 0.0f);
            windU[i] = (sampleNormalizedForPlanet(planet, "wind_u.png", lat, lon, 0.5f) - 0.5f) * 40.0f;
            windV[i] = (sampleNormalizedForPlanet(planet, "wind_v.png", lat, lon, 0.5f) - 0.5f) * 40.0f;
            outcrop[i] = sampleNormalizedForPlanet(planet, "coal_outcrop_ratio.png", lat, lon, 0.0f);
            double absLat = Math.abs(lat);
            double seasonalBand = Math.clamp((absLat - 8.0) / 28.0, 0.15, 1.0);
            double aridCheck = (rain[i] > 180.0f || river[i] > 50.0f) ? 1.0 : 0.25;
            double coldCheck = (temp[i] > -1.0f) ? 1.0 : 0.15;
            app[i] = "earth".equals(planet)
                    ? (float) Math.clamp((0.25 + 0.55 * seasonalBand + 0.20 * flora[i]) * aridCheck * coldCheck, 0.05, 1.0)
                    : 0.10f;
        }
        world.setStaticGeophysicsLoaded(true);
    }

    /**
     * Synthesizes all static geophysical &amp; biogeographical fields automatically on-the-fly directly from
     * a custom or procedural planet's H3 mesh (e.g. a user-defined Super-Earth, Ocean World, or Exoplanet)
     * whenever pre-generated static PNG rasters do not exist on disk.
     *
     * @param world target world buffer already populated with elevation, climate, biomass, and neighbors
     */
    public static void populateProceduralFromWorldBuffer(org.ether.society.core.dod.WorldBuffer world) {
        populateProceduralFromWorldBuffer(world, 24.0);
    }

    /**
     * Synthesizes all static geophysical &amp; biogeographical fields automatically on-the-fly directly from
     * a custom or procedural planet's H3 mesh, scaling Hadley/Ferrel/Polar wind belts by planetary rotation
     * period {@code dayLengthHours} (Held &amp; Hou 1980; Kaspi &amp; Showman 2015).
     *
     * @param world          target world buffer
     * @param dayLengthHours planetary rotation period in hours (defaults to {@code 24.0} if non-positive)
     */
    public static void populateProceduralFromWorldBuffer(org.ether.society.core.dod.WorldBuffer world, double dayLengthHours) {
        if (world == null) {
            return;
        }
        double rotHours = (Double.isFinite(dayLengthHours) && dayLengthHours > 1.0) ? dayLengthHours : 24.0;
        double rotScale = Math.sqrt(rotHours / 24.0);
        double hadleyLat = Math.clamp(32.0 * rotScale, 14.0, 68.0);
        double ferrelLat = Math.clamp(hadleyLat + 33.0 * rotScale, hadleyLat + 12.0, 84.0);
        int cap = world.getCapacity();
        float[] elev = world.getElevation();
        float[] temp = world.getTemperature();
        float[] rain = world.getRainfall();
        float[] bioNat = world.getBiomassNatural();
        float[] coal = world.getResourceCoal();
        int[] nbrs = world.getNeighborIndexes();

        float[] river = world.getRiverDischarge();
        float[] tri = world.getTerrainRuggedness();
        float[] shelter = world.getCoastalShelter();
        float[] fert = world.getSoilFertility();
        float[] flora = world.getWildFloraPotential();
        float[] fauna = world.getWildFaunaPotential();
        float[] windU = world.getPrevailingWindU();
        float[] windV = world.getPrevailingWindV();
        float[] outcrop = world.getCoalOutcropFraction();
        float[] app = world.getSeasonalAppropriability();

        boolean hasBiosphere = false;
        for (int i = 0; i < cap; i++) {
            if (bioNat[i] > 1.0f || rain[i] > 50.0f) {
                hasBiosphere = true;
                break;
            }
        }
        boolean hasAtmosphere = !world.isHostileEnvironment() || hasBiosphere;

        for (int i = 0; i < cap; i++) {
            double e = elev[i];
            double lat = world.getLatitude(i);
            double absLat = Math.abs(lat);
            double rad = Math.toRadians(lat);

            // 1. Sub-grid Terrain Ruggedness Index (TRI) & Coastal Shelter directly from Ring-1 H3 neighbors
            double sum = e;
            double sumSq = e * e;
            int nCount = 1;
            int landNb = (e >= 0.0) ? 1 : 0;
            int oceanNb = (e < 0.0) ? 1 : 0;
            double uphillRainInflow = 0.0;

            int base = i * 6;
            if (nbrs != null && base + 6 <= nbrs.length) {
                for (int d = 0; d < 6; d++) {
                    int j = nbrs[base + d];
                    if (j >= 0 && j < cap) {
                        double ej = elev[j];
                        sum += ej;
                        sumSq += ej * ej;
                        nCount++;
                        if (ej >= 0.0) {
                            landNb++;
                            if (ej > e && e >= 0.0) {
                                uphillRainInflow += Math.max(0.0, rain[j]) * 0.45;
                            }
                        } else {
                            oceanNb++;
                        }
                    }
                }
            }
            double meanE = sum / nCount;
            double stdE = Math.sqrt(Math.max(0.0, (sumSq / nCount) - meanE * meanE));
            tri[i] = (float) Math.clamp(stdE, 0.0, 2500.0);

            double landFrac = (double) landNb / nCount;
            double oceanFrac = (double) oceanNb / nCount;
            shelter[i] = (float) Math.clamp(4.0 * landFrac * oceanFrac, 0.0, 1.0);

            // 2. River discharge proxy from local + uphill neighbor runoff [m^3/s]
            double areaKm2 = Math.max(1.0, world.getCellAreaKm2(i));
            double runoffMm = (e >= 0.0) ? (Math.max(0.0, rain[i]) * 0.35 + uphillRainInflow) : 0.0;
            river[i] = (float) Math.clamp((runoffMm * areaKm2) / 31557.6, 0.0, 100_000.0);

            // 3. Natural soil fertility / CEC (biophysical on living worlds; abiotic regolith on hostile worlds)
            if (e < 0.0) {
                fert[i] = 0.0f;
            } else if (!hasBiosphere) {
                fert[i] = (float) Math.clamp(0.15 + 0.35 * (1.0 - Math.min(1.0, tri[i] / 1500.0)), 0.05, 0.60);
            } else {
                double chernozem = Math.exp(-Math.pow((rain[i] - 650.0) / 450.0, 2))
                        * Math.exp(-Math.pow((temp[i] - 12.0) / 10.0, 2));
                double alluvial = 0.45 * Math.tanh(river[i] / 500.0);
                double slopePen = 1.0 - 0.65 * Math.min(1.0, tri[i] / 1800.0);
                fert[i] = (float) Math.clamp((0.28 + 0.50 * chernozem + alluvial) * slopePen, 0.05, 1.0);
            }

            // 4. Wild domesticable flora & fauna niches (0 on sterile/hostile worlds; emergent temperate niches on living Super-Earths)
            if (!hasBiosphere || e < 0.0 || world.isHostileEnvironment()) {
                flora[i] = 0.0f;
                fauna[i] = 0.0f;
            } else {
                double floraNiche = Math.exp(-Math.pow((temp[i] - 16.0) / 9.0, 2))
                        * Math.exp(-Math.pow((rain[i] - 750.0) / 550.0, 2));
                double faunaNiche = Math.exp(-Math.pow((temp[i] - 11.0) / 11.0, 2))
                        * Math.exp(-Math.pow((rain[i] - 550.0) / 450.0, 2));
                flora[i] = (float) Math.clamp(0.10 + 0.85 * floraNiche, 0.0, 1.0);
                fauna[i] = (float) Math.clamp(0.85 * faunaNiche, 0.0, 1.0);
            }

            // 5. Planetary Hadley / Ferrel / Polar prevailing winds scaled by Rossby rotation period (Held & Hou 1980)
            if (hasAtmosphere) {
                double uBase;
                if (absLat > hadleyLat && absLat < ferrelLat) {
                    uBase = 10.5 * Math.sin(Math.PI * (absLat - hadleyLat) / Math.max(1.0, ferrelLat - hadleyLat));
                } else if (absLat <= hadleyLat) {
                    uBase = -8.0 * Math.cos(Math.PI * absLat / (2.0 * hadleyLat));
                } else {
                    uBase = -5.5 * Math.sin(Math.PI * (absLat - ferrelLat) / Math.max(1.0, 90.0 - ferrelLat));
                }
                double vBase = (absLat < hadleyLat) ? (-Math.signum(lat) * 3.0 * Math.sin(Math.PI * absLat / hadleyLat)) : 0.0;
                double atten = (e >= 0.0) ? 0.55 : 1.0;
                windU[i] = (float) (uBase * atten);
                windV[i] = (float) (vBase * atten);
            } else {
                windU[i] = 0.0f;
                windV[i] = 0.0f;
            }

            // 6. Surface coal outcrop ratio & seasonal appropriability
            outcrop[i] = (coal[i] > 0.0f)
                    ? (float) Math.clamp(0.15 + 0.50 * Math.min(1.0, tri[i] / 700.0) + 0.35 * Math.tanh(river[i] / 400.0), 0.0, 1.0)
                    : 0.0f;
            double seasonalBand = Math.clamp((absLat - 8.0) / 28.0, 0.15, 1.0);
            app[i] = hasBiosphere
                    ? (float) Math.clamp((0.25 + 0.55 * seasonalBand + 0.20 * flora[i]) * (temp[i] > -1.0f ? 1.0 : 0.15), 0.05, 1.0)
                    : 0.10f;
        }
        world.setStaticGeophysicsLoaded(true);
    }

    private static RasterGrid loadGrid(String planet, String fileName) {
        Path path = MAPS_ETHER_ROOT.resolve(planet).resolve("static_geophysics").resolve(fileName);
        if (!Files.exists(path)) {
            logger.debug("Static geophysics raster not found: {}", path);
            return new RasterGrid(0, 0, null);
        }
        try {
            BufferedImage img = ImageIO.read(path.toFile());
            if (img == null) {
                return new RasterGrid(0, 0, null);
            }
            int w = img.getWidth();
            int h = img.getHeight();
            short[] data = new short[w * h];
            if (img.getRaster().getNumBands() == 1 && img.getRaster().getDataBuffer() instanceof DataBufferUShort db) {
                System.arraycopy(db.getData(), 0, data, 0, Math.min(data.length, db.getData().length));
            } else {
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int g = img.getRGB(x, y) & 0xFF;
                        data[y * w + x] = (short) ((g * 257) & 0xFFFF);
                    }
                }
            }
            return new RasterGrid(w, h, data);
        } catch (IOException e) {
            logger.warn("Failed to read static raster {}: {}", path, e.getMessage());
            return new RasterGrid(0, 0, null);
        }
    }
}
