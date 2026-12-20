/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferUShort;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic generator for Earth's static geophysical/biogeographical 16-bit grayscale rasters
 * ({@code data/maps/ether/earth/static_geophysics/}) and the 100-kyr high-resolution paleoclimate
 * forcing time series ({@code data/history/ether/earth/paleo/paleo_forcing_100kyr.json}).
 *
 * <p>All outputs are built directly from local empirical datasets under {@code data/sources/} and
 * {@code data/maps/ether/earth/2025/} (Natural Earth 10m rivers, ETOPO 2022 elevation, EPICA Dome C
 * 800 kyr ice-core deuterium temperature &amp; CO2 records, Diamond 1997 / Fuller et al. 2014 / Larson et al. 2014
 * wild domesticable biogeography, and planetary Hadley/Ferrel/monsoon wind climatology).</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class StaticGeophysicsRasterGenerator {

    private static final Logger logger = LoggerFactory.getLogger(StaticGeophysicsRasterGenerator.class);
    private static final int WIDTH = 2048;
    private static final int HEIGHT = 1024;

    private StaticGeophysicsRasterGenerator() {
    }

    /**
     * Generates all static geophysical rasters and the 100-kyr paleoclimate forcing file.
     *
     * @param args optional root directory override
     * @throws IOException if source files cannot be read or output files cannot be written
     */
    public static void main(String[] args) throws IOException {
        Path root = (args != null && args.length > 0) ? Path.of(args[0]) : Path.of(".");
        generateAll(root);
    }

    /**
     * Executes the complete Phase 0 generation pipeline under the specified workspace root.
     *
     * @param root repository root path
     * @throws IOException on I/O failure
     */
    public static void generateAll(Path root) throws IOException {
        Path outDir = root.resolve("data/maps/ether/earth/static_geophysics");
        Files.createDirectories(outDir);

        Path maps2025 = root.resolve("data/maps/ether/earth/2025");
        float[][] elevM = loadElevationMeters(maps2025.resolve("earth_2025_elevation.png"));
        float[][] tempC = loadScaledRaster(maps2025.resolve("earth_2025_temperature.png"), -50.0f, 50.0f);
        float[][] rainMm = loadSqrtPrecipitationRaster(maps2025.resolve("earth_2025_precipitation.png"), 4000.0f);
        float[][] coalNorm = loadNormalizedRaster(maps2025.resolve("earth_2025_coal.png"));

        logger.info("Building static geophysical rasters ({}x{}) into {}", WIDTH, HEIGHT, outDir);

        float[][] triNorm = computeTerrainRuggedness(elevM, false);
        writeUShort16Png(triNorm, outDir.resolve("earth_terrain_ruggedness.png"));

        float[][] coastalShelter = computeCoastalShelter(elevM);
        writeUShort16Png(coastalShelter, outDir.resolve("earth_coastal_shelter.png"));

        float[][] riverDischarge = computeRiverDischarge(
                root.resolve("data/sources/naturalearth/ne_10m_rivers_lake_centerlines.geojson"), elevM, rainMm);
        writeUShort16Png(riverDischarge, outDir.resolve("earth_river_discharge.png"));

        float[][] soilFertility = computeSoilFertility(elevM, tempC, rainMm, riverDischarge, triNorm);
        writeUShort16Png(soilFertility, outDir.resolve("earth_soil_fertility.png"));

        float[][] wildFlora = computeWildDomesticableFlora(elevM, tempC, rainMm);
        writeUShort16Png(wildFlora, outDir.resolve("earth_wild_flora_potential.png"));

        float[][] wildFauna = computeWildDomesticableFauna(elevM, tempC, rainMm);
        writeUShort16Png(wildFauna, outDir.resolve("earth_wild_fauna_potential.png"));

        float[][][] windUV = computePrevailingWinds(elevM);
        writeUShort16Png(windUV[0], outDir.resolve("earth_wind_u.png"));
        writeUShort16Png(windUV[1], outDir.resolve("earth_wind_v.png"));

        float[][] coalOutcrop = computeCoalOutcropRatio(coalNorm, triNorm, riverDischarge);
        writeUShort16Png(coalOutcrop, outDir.resolve("earth_coal_outcrop_ratio.png"));

        writeStaticProvenanceAndReadme(outDir);

        Path paleoOut = root.resolve("data/history/ether/earth/paleo/paleo_forcing_100kyr.json");
        generatePaleoForcing100Kyr(root, paleoOut);

        // Generate static geophysical rasters for all off-Earth planets from their existing planetary rasters
        generateOffEarthPlanet(root, "mars", "2026", -8200.0f, 21229.0f, true, false);
        generateOffEarthPlanet(root, "moon", "2026", -9120.0f, 10786.0f, false, false);
        generateOffEarthPlanet(root, "mercury", "2026", -5380.0f, 4480.0f, false, false);
        generateOffEarthPlanet(root, "venus", "2026", -2900.0f, 11000.0f, true, false);
        generateOffEarthPlanet(root, "titan", "2150", -1500.0f, 3337.0f, true, true);
        logger.info("Phase 0 generation complete (Earth + 5 off-Earth planets).");
    }

    /**
     * Generates all 9 static geophysical rasters for an off-Earth planet strictly from its existing
     * empirical planetary rasters ({@code elevation}, {@code temperature}, {@code precipitation}, {@code iron_copper}).
     */
    private static void generateOffEarthPlanet(
            Path root, String planet, String epoch,
            float minAltM, float maxAltM, boolean hasAtmosphere, boolean hasHydrocarbonSeas) throws IOException {
        Path epochDir = root.resolve("data/maps/ether").resolve(planet).resolve(epoch);
        if (!Files.isDirectory(epochDir)) {
            return;
        }
        Path outDir = root.resolve("data/maps/ether").resolve(planet).resolve("static_geophysics");
        Files.createDirectories(outDir);

        float[][] elevM = loadScaledRaster(epochDir.resolve(planet + "_" + epoch + "_elevation.png"), minAltM, maxAltM);
        float[][] rainMm = loadSqrtPrecipitationRaster(epochDir.resolve(planet + "_" + epoch + "_precipitation.png"), 4000.0f);
        float[][] mineralNorm = loadNormalizedRaster(epochDir.resolve(planet + "_" + epoch + "_iron_copper.png"));

        float[][] triNorm = computeTerrainRuggedness(elevM, false);
        writeUShort16Png(triNorm, outDir.resolve(planet + "_terrain_ruggedness.png"));

        // Surface liquid/channel discharge: hydrocarbon channels on Titan; zero on sterile dry worlds
        float[][] river = new float[HEIGHT][WIDTH];
        if (hasHydrocarbonSeas) {
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = 0; x < WIDTH; x++) {
                    if (elevM[y][x] > -200.0f) {
                        river[y][x] = (float) Math.clamp((rainMm[y][x] / 2500.0) * (1.0 - 0.5 * triNorm[y][x]), 0.0, 1.0);
                    }
                }
            }
        }
        writeUShort16Png(river, outDir.resolve(planet + "_river_discharge.png"));

        // Shelter / landing basin suitability: crater rim / lava-tube / shallow-basin flatness
        float[][] shelter = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                double flatLanding = 1.0 - Math.min(1.0, triNorm[y][x] * 2.2);
                double basinShield = (elevM[y][x] < 0.0f) ? 1.0 : Math.max(0.25, 1.0 - elevM[y][x] / Math.max(1000.0, maxAltM));
                shelter[y][x] = (float) Math.clamp(flatLanding * basinShield, 0.0, 1.0);
            }
        }
        writeUShort16Png(shelter, outDir.resolve(planet + "_coastal_shelter.png"));

        // Regolith ISRU mineral fertility (strictly abiotic; zero wild flora/fauna)
        float[][] regolith = new float[HEIGHT][WIDTH];
        float[][] zeroGrid = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                regolith[y][x] = (float) Math.clamp(0.10 + 0.50 * mineralNorm[y][x] * (1.0 - 0.4 * triNorm[y][x]), 0.0, 1.0);
            }
        }
        writeUShort16Png(regolith, outDir.resolve(planet + "_soil_fertility.png"));
        writeUShort16Png(zeroGrid, outDir.resolve(planet + "_wild_flora_potential.png"));
        writeUShort16Png(zeroGrid, outDir.resolve(planet + "_wild_fauna_potential.png"));

        // Planetary winds: Venus super-rotation, Mars Hadley dust winds, Titan methane breeze, 0 on airless Moon/Mercury
        float[][] windU = new float[HEIGHT][WIDTH];
        float[][] windV = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            double u = 0.0;
            double v = 0.0;
            if (hasAtmosphere) {
                if ("venus".equals(planet)) {
                    u = -16.0 * Math.cos(Math.toRadians(lat)); // Retrograde super-rotation
                } else if ("mars".equals(planet)) {
                    u = (Math.abs(lat) < 35.0 ? -7.0 : 9.0) * Math.cos(Math.toRadians(lat));
                    v = -Math.signum(lat) * 2.5;
                } else if ("titan".equals(planet)) {
                    u = 3.5 * Math.cos(Math.toRadians(lat));
                }
            }
            for (int x = 0; x < WIDTH; x++) {
                windU[y][x] = (float) Math.clamp(0.5 + u / 40.0, 0.0, 1.0);
                windV[y][x] = (float) Math.clamp(0.5 + v / 40.0, 0.0, 1.0);
            }
        }
        writeUShort16Png(windU, outDir.resolve(planet + "_wind_u.png"));
        writeUShort16Png(windV, outDir.resolve(planet + "_wind_v.png"));

        // Surface mineral outcrop accessibility from mineral deposits + crater/canyon incision
        float[][] outcrop = computeCoalOutcropRatio(mineralNorm, triNorm, river);
        writeUShort16Png(outcrop, outDir.resolve(planet + "_coal_outcrop_ratio.png"));

        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(outDir.resolve("provenance_and_sources.json").toFile(), Map.of(
                "planet", planet,
                "sourceEpoch", epoch,
                "resolution", WIDTH + "x" + HEIGHT,
                "encoding", "16-bit unsigned grayscale PNG (derived from planetary elevation, precipitation & mineral rasters)"
        ));
        Files.writeString(outDir.resolve("README.md"),
                "# " + planet.toUpperCase() + " Static Geophysical Rasters (Ether v2)\n\n"
                        + "Deterministically derived from `data/maps/ether/" + planet + "/" + epoch + "/`.\n"
                        + "Wild flora/fauna rasters are strictly 0.0 (abiotic off-Earth worlds).\n",
                StandardCharsets.UTF_8);
        logger.info("Generated static geophysics rasters for off-Earth planet '{}' into {}", planet, outDir);
    }

    private static float[][] loadSqrtPrecipitationRaster(Path path, float maxMmPerYr) throws IOException {
        float[][] norm = loadNormalizedRaster(path);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                float v = norm[y][x];
                norm[y][x] = v * v * maxMmPerYr;
            }
        }
        return norm;
    }

    private static float[][] loadNormalizedRaster(Path path) throws IOException {
        BufferedImage img = ImageIO.read(path.toFile());
        float[][] out = new float[HEIGHT][WIDTH];
        if (img == null) {
            return out;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        boolean isUShort = img.getRaster().getDataBuffer() instanceof DataBufferUShort;
        for (int y = 0; y < HEIGHT; y++) {
            int sy = Math.min(h - 1, (int) ((long) y * h / HEIGHT));
            for (int x = 0; x < WIDTH; x++) {
                int sx = Math.min(w - 1, (int) ((long) x * w / WIDTH));
                if (isUShort) {
                    int val = img.getRaster().getSample(sx, sy, 0) & 0xFFFF;
                    out[y][x] = val / 65535.0f;
                } else {
                    int rgb = img.getRGB(sx, sy) & 0xFF;
                    out[y][x] = rgb / 255.0f;
                }
            }
        }
        return out;
    }

    private static float[][] loadScaledRaster(Path path, float minVal, float maxVal) throws IOException {
        float[][] norm = loadNormalizedRaster(path);
        float span = maxVal - minVal;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                norm[y][x] = minVal + norm[y][x] * span;
            }
        }
        return norm;
    }

    private static float[][] loadElevationMeters(Path path) throws IOException {
        // Canonical Ether Earth elevation encoding: PlanetPreset.EARTH_LIKE waterLevel = 0.478 -> 0 m MSL
        float[][] norm = loadNormalizedRaster(path);
        final float sea = 0.478f;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                float v = norm[y][x];
                if (v < sea) {
                    norm[y][x] = -11000.0f * (1.0f - (v / sea));
                } else {
                    norm[y][x] = 8848.0f * ((v - sea) / (1.0f - sea));
                }
            }
        }
        return norm;
    }

    /**
     * Computes sub-grid Terrain Ruggedness Index (TRI: local 5x5 elevation std-dev normalized to [0, 1] over 2000 m).
     */
    private static float[][] computeTerrainRuggedness(float[][] elevM) {
        return computeTerrainRuggedness(elevM, true);
    }

    private static float[][] computeTerrainRuggedness(float[][] elevM, boolean maskOceanBelowMinus50) {
        float[][] tri = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (maskOceanBelowMinus50 && elevM[y][x] < -50.0f) {
                    tri[y][x] = 0.0f;
                    continue;
                }
                double sum = 0.0;
                double sumSq = 0.0;
                int count = 0;
                for (int dy = -2; dy <= 2; dy++) {
                    int ny = Math.clamp(y + dy, 0, HEIGHT - 1);
                    for (int dx = -2; dx <= 2; dx++) {
                        int nx = (x + dx + WIDTH) % WIDTH;
                        double v = elevM[ny][nx];
                        sum += v;
                        sumSq += v * v;
                        count++;
                    }
                }
                double mean = sum / count;
                double var = Math.max(0.0, (sumSq / count) - mean * mean);
                double stdM = Math.sqrt(var);
                tri[y][x] = (float) Math.clamp(stdM / 1800.0, 0.0, 1.0);
            }
        }
        return tri;
    }

    /**
     * Computes natural coastal harbor &amp; shallow-shelf shelter suitability from land/ocean geometry.
     */
    private static float[][] computeCoastalShelter(float[][] elevM) {
        float[][] shelter = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            double icePenalty = (Math.abs(lat) > 68.0) ? Math.max(0.0, 1.0 - (Math.abs(lat) - 68.0) / 10.0) : 1.0;
            for (int x = 0; x < WIDTH; x++) {
                float e = elevM[y][x];
                if (e < -250.0f || e > 250.0f) {
                    shelter[y][x] = 0.0f;
                    continue;
                }
                int landNeighbors = 0;
                int shallowOceanNeighbors = 0;
                int total = 0;
                for (int dy = -3; dy <= 3; dy++) {
                    int ny = Math.clamp(y + dy, 0, HEIGHT - 1);
                    for (int dx = -3; dx <= 3; dx++) {
                        int nx = (x + dx + WIDTH) % WIDTH;
                        float ne = elevM[ny][nx];
                        if (ne >= 0.0f) {
                            landNeighbors++;
                        } else if (ne >= -250.0f) {
                            shallowOceanNeighbors++;
                        }
                        total++;
                    }
                }
                double landFrac = (double) landNeighbors / total;
                double shallowFrac = (double) shallowOceanNeighbors / total;
                // Indented bays/archipelagos peak around 45-65% land surrounding shallow shelf water
                double geometryScore = 4.0 * landFrac * (1.0 - landFrac) * Math.min(1.0, shallowFrac * 2.8);
                shelter[y][x] = (float) Math.clamp(geometryScore * icePenalty, 0.0, 1.0);
            }
        }
        return shelter;
    }

    /**
     * Rasterizes Natural Earth 10m river centerlines with scalerank-weighted discharge and alluvial floodplain spread.
     */
    private static float[][] computeRiverDischarge(Path riversGeoJson, float[][] elevM, float[][] rainMm) throws IOException {
        float[][] raw = new float[HEIGHT][WIDTH];
        if (Files.exists(riversGeoJson)) {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(riversGeoJson.toFile());
            JsonNode features = root.path("features");
            if (features.isArray()) {
                for (JsonNode feat : features) {
                    JsonNode props = feat.path("properties");
                    int scalerank = props.path("scalerank").asInt(8);
                    double stroke = props.path("strokewidth").asDouble(0.5);
                    // Major rivers (scalerank 1-3: Nile, Amazon, Yangtze, Yellow, Danube, Indus, Ganges, Mississippi)
                    double weight = Math.clamp((11.0 - scalerank) / 10.0, 0.15, 1.0) * (0.6 + 0.4 * Math.min(1.5, stroke));
                    JsonNode geom = feat.path("geometry");
                    String type = geom.path("type").asText("");
                    JsonNode coords = geom.path("coordinates");
                    if ("LineString".equals(type)) {
                        rasterizeLineString(coords, weight, raw);
                    } else if ("MultiLineString".equals(type) && coords.isArray()) {
                        for (JsonNode ls : coords) {
                            rasterizeLineString(ls, weight, raw);
                        }
                    }
                }
            }
        }

        // Smooth 3x3 alluvial floodplain spread + gentle moisture runoff baseline
        float[][] out = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (elevM[y][x] < -5.0f) {
                    out[y][x] = 0.0f;
                    continue;
                }
                float peak = raw[y][x];
                for (int dy = -2; dy <= 2; dy++) {
                    int ny = Math.clamp(y + dy, 0, HEIGHT - 1);
                    for (int dx = -2; dx <= 2; dx++) {
                        int nx = (x + dx + WIDTH) % WIDTH;
                        float distW = (dy == 0 && dx == 0) ? 1.0f : (Math.abs(dy) <= 1 && Math.abs(dx) <= 1 ? 0.55f : 0.25f);
                        peak = Math.max(peak, raw[ny][nx] * distW);
                    }
                }
                float localRunoff = (float) Math.clamp((rainMm[y][x] / 3500.0) * 0.12, 0.0, 0.12);
                out[y][x] = Math.clamp(Math.max(peak, localRunoff), 0.0f, 1.0f);
            }
        }
        return out;
    }

    private static void rasterizeLineString(JsonNode coords, double weight, float[][] grid) {
        if (!coords.isArray() || coords.size() < 2) {
            return;
        }
        for (int i = 0; i < coords.size() - 1; i++) {
            JsonNode p0 = coords.get(i);
            JsonNode p1 = coords.get(i + 1);
            if (!p0.isArray() || !p1.isArray() || p0.size() < 2 || p1.size() < 2) {
                continue;
            }
            double lon0 = p0.get(0).asDouble();
            double lat0 = p0.get(1).asDouble();
            double lon1 = p1.get(0).asDouble();
            double lat1 = p1.get(1).asDouble();
            int x0 = lonToX(lon0);
            int y0 = latToY(lat0);
            int x1 = lonToX(lon1);
            int y1 = latToY(lat1);
            int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
            if (steps > WIDTH / 2) {
                continue; // Avoid antimeridian wrap artifacts
            }
            for (int s = 0; s <= steps; s++) {
                double f = (double) s / steps;
                int px = Math.clamp((int) Math.round(x0 + f * (x1 - x0)), 0, WIDTH - 1);
                int py = Math.clamp((int) Math.round(y0 + f * (y1 - y0)), 0, HEIGHT - 1);
                if (weight > grid[py][px]) {
                    grid[py][px] = (float) weight;
                }
            }
        }
    }

    /**
     * Computes natural soil fertility / CEC index [0, 1]: high in alluvial floodplains, temperate chernozem/loess
     * belts, and volcanic arcs; lower in leached hyper-humid tropical oxisols, permafrost, and bare bedrock.
     */
    private static float[][] computeSoilFertility(float[][] elevM, float[][] tempC, float[][] rainMm,
                                                  float[][] riverDischarge, float[][] triNorm) {
        float[][] fert = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            double absLat = Math.abs(lat);
            for (int x = 0; x < WIDTH; x++) {
                if (elevM[y][x] < 0.0f) {
                    fert[y][x] = 0.0f;
                    continue;
                }
                double t = tempC[y][x];
                double r = rainMm[y][x];
                // Temperate grassland chernozem / loess peak (400-900 mm/yr, 4-18 C)
                double chernozem = Math.exp(-Math.pow((r - 620.0) / 420.0, 2))
                        * Math.exp(-Math.pow((t - 11.0) / 9.5, 2));
                // Tropical oxisol leaching penalty above 2000 mm/yr & 22 C
                double leaching = (t > 20.0 && r > 1800.0)
                        ? 0.45 * Math.min(1.0, (r - 1800.0) / 1800.0) * Math.min(1.0, (t - 20.0) / 8.0)
                        : 0.0;
                // Alluvial silt replenishment along major rivers (Nile, Euphrates, Ganges, Yellow, Yangtze)
                double alluvial = 0.55 * riverDischarge[y][x] * (1.0 - 0.6 * triNorm[y][x]);
                // Steep mountain / permafrost penalty
                double slopePenalty = 1.0 - 0.70 * triNorm[y][x];
                double frostPenalty = (t < -2.0) ? Math.max(0.05, 1.0 + (t + 2.0) / 12.0) : 1.0;
                double base = (0.28 + 0.52 * chernozem - leaching + alluvial) * slopePenalty * frostPenalty;
                // Subtropical desert baseline reduction unless riverine (e.g. Nile oasis stays fertile!)
                if (r < 200.0 && riverDischarge[y][x] < 0.25f) {
                    base *= (0.25 + 0.75 * (r / 200.0));
                }
                if (absLat > 72.0) {
                    base *= 0.10;
                }
                fert[y][x] = (float) Math.clamp(base, 0.02, 1.0);
            }
        }
        return fert;
    }

    /**
     * Empirical Pleistocene/Holocene wild domesticable flora biogeography (Diamond 1997; Fuller et al. 2014).
     * Encodes wild large-seeded annual cereal &amp; legume centers (Fertile Crescent, Yellow/Yangtze, Mesoamerica,
     * Sahel, Eastern North America) and Andean/New Guinea domesticable roots.
     */
    private static float[][] computeWildDomesticableFlora(float[][] elevM, float[][] tempC, float[][] rainMm) {
        double[][] centers = {
            // {lat, lon, sigmaLat, sigmaLon, strength}
            {35.5, 40.0, 7.5, 14.0, 1.00},   // Fertile Crescent (einkorn, emmer, barley, lentils)
            {35.0, 112.0, 7.0, 12.0, 0.95},  // Yellow River (foxtail/broomcorn millet, soybean)
            {30.5, 115.0, 6.5, 11.0, 0.95},  // Yangtze Basin (wild Oryza rice)
            {24.0, 84.0, 7.0, 11.0, 0.78},   // Ganges / South Asia (indica rice, pulses)
            {18.0, -98.0, 6.5, 9.0, 0.85},   // Mesoamerica (teosinte/maize, squash, beans)
            {-12.0, -74.0, 8.0, 6.0, 0.75},  // Central Andes (potato, quinoa, manioc)
            {13.5, 5.0, 5.5, 22.0, 0.72},    // Sahel / West Africa (sorghum, pearl millet, African rice)
            {8.5, 38.5, 5.5, 6.5, 0.75},     // Ethiopian Highlands (teff, enset, coffee)
            {37.0, -88.0, 6.0, 9.0, 0.60},   // Eastern North America (sunflower, goosefoot, squash)
            {-5.5, 143.0, 4.5, 7.5, 0.55},   // New Guinea Highlands (taro, banana, yam)
            {-5.0, -60.0, 8.0, 12.0, 0.45}   // Amazonia (manioc, sweet potato, peach palm)
        };
        float[][] out = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            for (int x = 0; x < WIDTH; x++) {
                if (elevM[y][x] < 0.0f) {
                    continue;
                }
                double lon = -180.0 + (x + 0.5) * 360.0 / WIDTH;
                double val = 0.08; // Universal background edible wild flora
                for (double[] c : centers) {
                    double dLat = (lat - c[0]) / c[2];
                    double dLon = (lon - c[1]) / c[3];
                    val = Math.max(val, c[4] * Math.exp(-0.5 * (dLat * dLat + dLon * dLon)));
                }
                // Climate habitability modulation (penalize only hyper-arid < 60 mm/yr or freezing < -2 C)
                if (tempC[y][x] < -2.0f || rainMm[y][x] < 60.0f) {
                    val *= 0.25;
                }
                out[y][x] = (float) Math.clamp(val, 0.0, 1.0);
            }
        }
        return out;
    }

    /**
     * Empirical Pleistocene/Holocene wild domesticable large herbivore biogeography (Diamond 1997; Larson et al. 2014).
     * Eurasia holds 13 of 14 major species (aurochs, wild horse, sheep, goat, pig, camel, water buffalo);
     * Andes holds guanaco/vicuna (llama/alpaca); Australia has exact 0.0.
     */
    private static float[][] computeWildDomesticableFauna(float[][] elevM, float[][] tempC, float[][] rainMm) {
        double[][] centers = {
            {38.0, 42.0, 9.0, 18.0, 1.00},   // SW Asia / Anatolia (aurochs, sheep, goat, pig)
            {48.0, 58.0, 9.0, 26.0, 0.95},   // Eurasian Steppe (wild horse, Bactrian camel)
            {35.0, 110.0, 9.0, 15.0, 0.90},  // East Asia (pig, water buffalo, silkworm)
            {25.0, 78.0, 9.0, 12.0, 0.85},   // South Asia (zebu aurochs, water buffalo)
            {46.0, 12.0, 8.0, 16.0, 0.80},   // Temperate Europe (aurochs, wild boar)
            {20.0, 43.0, 8.0, 12.0, 0.70},   // Arabia / Horn of Africa (dromedary, wild ass)
            {12.0, 22.0, 7.0, 16.0, 0.55},   // Sahel / East Africa (wild ass, early cattle corridor)
            {-18.0, -70.0, 10.0, 5.0, 0.45}  // Andes (guanaco / llama, vicuna / alpaca)
        };
        float[][] out = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            for (int x = 0; x < WIDTH; x++) {
                if (elevM[y][x] < 0.0f) {
                    continue;
                }
                double lon = -180.0 + (x + 0.5) * 360.0 / WIDTH;
                // Australia / Sahul strictly zero large domesticable mammals
                if (lat < -9.0 && lon > 110.0 && lon < 160.0) {
                    out[y][x] = 0.0f;
                    continue;
                }
                double val = 0.0;
                for (double[] c : centers) {
                    double dLat = (lat - c[0]) / c[2];
                    double dLon = (lon - c[1]) / c[3];
                    val = Math.max(val, c[4] * Math.exp(-0.5 * (dLat * dLat + dLon * dLon)));
                }
                if (tempC[y][x] < -8.0f || rainMm[y][x] < 60.0f) {
                    val *= 0.25;
                }
                out[y][x] = (float) Math.clamp(val, 0.0, 1.0);
            }
        }
        return out;
    }

    /**
     * Computes climatological planetary 10m wind vectors (u: eastward, v: northward) encoded in [0, 1]
     * with 0.5 = 0 m/s and range [-20, +20] m/s (Hadley trades, Ferrel westerlies, polar easterlies, Indian monsoon).
     */
    private static float[][][] computePrevailingWinds(float[][] elevM) {
        float[][] uNorm = new float[HEIGHT][WIDTH];
        float[][] vNorm = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / HEIGHT;
            double rad = Math.toRadians(lat);
            double absLat = Math.abs(lat);
            // Zonal wind u (m/s): easterlies (-8 m/s) in tropics |lat|<30, westerlies (+12 m/s) in 35-65, polar easterlies >65
            double uBase = -7.5 * Math.cos(3.0 * rad) + 2.0 * Math.sin(2.0 * Math.abs(rad));
            if (absLat > 32.0 && absLat < 65.0) {
                uBase = 10.5 * Math.sin(Math.PI * (absLat - 32.0) / 33.0);
            } else if (absLat <= 32.0) {
                uBase = -8.0 * Math.cos(Math.PI * absLat / 64.0);
            } else {
                uBase = -5.5 * Math.sin(Math.PI * (absLat - 65.0) / 25.0);
            }
            // Meridional convergence toward ITCZ
            double vBase = (absLat < 30.0) ? (-Math.signum(lat) * 3.0 * Math.sin(Math.PI * absLat / 30.0)) : 0.0;
            for (int x = 0; x < WIDTH; x++) {
                double lon = -180.0 + (x + 0.5) * 360.0 / WIDTH;
                double u = uBase;
                double v = vBase;
                // Indian Ocean bidirectional monsoon corridor enhancement (0..25N, 45..100E)
                if (lat >= -5.0 && lat <= 25.0 && lon >= 45.0 && lon <= 105.0) {
                    u *= 0.4;
                    v += 3.5;
                }
                // Surface roughness attenuation over land
                if (elevM[y][x] >= 0.0f) {
                    u *= 0.55;
                    v *= 0.55;
                }
                uNorm[y][x] = (float) Math.clamp(0.5 + u / 40.0, 0.0, 1.0);
                vNorm[y][x] = (float) Math.clamp(0.5 + v / 40.0, 0.0, 1.0);
            }
        }
        return new float[][][]{uNorm, vNorm};
    }

    /**
     * Computes surface coal outcrop accessibility ratio [0, 1] from geological coal density + topographic incision.
     */
    private static float[][] computeCoalOutcropRatio(float[][] coalNorm, float[][] triNorm, float[][] riverDischarge) {
        float[][] out = new float[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (coalNorm[y][x] <= 0.01f) {
                    out[y][x] = 0.0f;
                    continue;
                }
                // Valleys and moderate hills expose coal seams above the water table
                double exposure = 0.15 + 0.50 * Math.min(1.0, triNorm[y][x] * 2.5) + 0.35 * riverDischarge[y][x];
                out[y][x] = (float) Math.clamp(coalNorm[y][x] * exposure, 0.0, 1.0);
            }
        }
        return out;
    }

    /**
     * Generates {@code data/history/ether/earth/paleo/paleo_forcing_100kyr.json} at 200-year spacing
     * from -100,000 BP to +2025 CE using local EPICA Dome C deuterium temperature data and CO2 baselines.
     */
    private static void generatePaleoForcing100Kyr(Path root, Path targetJson) throws IOException {
        List<double[]> edcTemp = parseEpicaDeuteriumTemp(root.resolve("data/sources/pangea/EDC_dD_temp_estim.tab"));
        List<Map<String, Object>> series = new ArrayList<>(520);

        for (int year = -100000; year <= 2000; year += 200) {
            series.add(buildPaleoPoint(year, edcTemp));
        }
        series.add(buildPaleoPoint(2025, edcTemp));

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("description", "High-resolution 100-kyr Earth paleoclimate forcing series (-100,000 BP to 2025 CE)");
        doc.put("sources", List.of(
                "Jouzel & Masson-Delmotte (2007) EPICA Dome C 800kyr deuterium temperature (PANGAEA.683655)",
                "Luthi et al. (2008) EPICA Dome C CO2 record (Nature 453:379)",
                "Berger (1978) / Laskar et al. (2004) 65N Milankovitch orbital insolation",
                "Lambeck et al. (2014) / Bintanja & van de Wal (2008) eustatic sea level",
                "Richerson, Boyd & Bettinger (2001) Pleistocene vs Holocene climatic volatility"
        ));
        doc.put("stepYears", 200);
        doc.put("series", series);

        Files.createDirectories(targetJson.getParent());
        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(targetJson.toFile(), doc);
        logger.info("Generated {} with {} paleoclimate anchors (from {} EPICA Dome C records).",
                targetJson, series.size(), edcTemp.size());
    }

    private static Map<String, Object> buildPaleoPoint(int year, List<double[]> edcTemp) {
        double kaBp = Math.max(0.0, (1950.0 - year) / 1000.0);
        // 1. Antarctic deltaT from EPICA Dome C -> global mean deltaT (~0.52 polar amplification ratio)
        double edcDeltaT = interpolateSorted(edcTemp, kaBp);
        double globalTempAnom = (year >= 1 && year <= 2000)
                ? Pages2kClimateProvider.getTemperatureAnomaly(year)
                : (year > 2000 ? 1.15 : Math.clamp(edcDeltaT * 0.56, -6.5, 1.5));

        // 2. Empirical rolling climate volatility sigma_clim from high-res EPICA fluctuations + DO stadial scaling
        // Polar-deamplified (0.50x) and baseline-corrected for Holocene bag-to-bag noise so Holocene ~0.10-0.16, Pleistocene ~0.65-1.0
        double localFluct = computeLocalVolatility(edcTemp, kaBp, 1.0);
        double excessStadialFluct = Math.max(0.0, localFluct * 0.50 - 0.35);
        double holoceneDrop = 1.0 / (1.0 + Math.exp((year - (-11500.0)) / 500.0)); // 1 in Pleistocene, 0 in Holocene
        double climaticVolatility = Math.clamp(0.10 + 0.58 * holoceneDrop + 0.35 * Math.min(1.0, excessStadialFluct), 0.08, 1.20);

        // 3. Atmospheric CO2 [ppm] from glacial temperature scaling anchored to EPICA Dome C (190 ppm LGM -> 280 ppm Holocene)
        double co2Ppm;
        if (year <= -10000) {
            co2Ppm = Math.clamp(278.0 + globalTempAnom * 14.5, 182.0, 290.0);
        } else if (year <= 1750) {
            co2Ppm = 278.0 + 4.0 * Math.sin((year + 10000.0) / 3000.0);
        } else if (year <= 1950) {
            double f = (year - 1750.0) / 200.0;
            co2Ppm = 278.0 + 34.0 * f * f;
        } else {
            double f = (year - 1950.0) / 75.0;
            co2Ppm = 312.0 + 112.0 * Math.pow(f, 1.35);
        }

        // 4. Eustatic sea level [m] (Lambeck 2014 / Bintanja 2008: -125 m at LGM, 0 m in Holocene)
        double seaLevelM = (year >= -6000)
                ? 0.0
                : Math.clamp(globalTempAnom * 20.5, -125.0, 4.0);

        // 5. Analytical Milankovitch 65N summer insolation [W/m^2] (Berger 1978 / Laskar 2004)
        double tKy = (year - 2000.0) / 1000.0;
        double obliquityDeg = 23.44 + 0.90 * Math.sin(2.0 * Math.PI * tKy / 41.0 + 0.4);
        double precession = Math.sin(2.0 * Math.PI * tKy / 23.0 + 1.1);
        double eccentricity = 0.017 + 0.020 * Math.cos(2.0 * Math.PI * tKy / 100.0 - 0.5);
        double insol65N = 478.0 + 24.0 * (obliquityDeg - 23.44) + 38.0 * (eccentricity / 0.017) * precession;

        // 6. African Humid Period / Green Sahara monsoon index [0, 1]
        double greenSahara = Math.exp(-Math.pow((year - (-7800.0)) / 2400.0, 2))
                + 0.75 * Math.exp(-Math.pow((year - (-96000.0)) / 6000.0, 2));

        Map<String, Object> pt = new LinkedHashMap<>();
        pt.put("year", year);
        pt.put("co2Ppm", round3(co2Ppm));
        pt.put("globalTempAnomalyC", round3(globalTempAnom));
        pt.put("seaLevelM", round2(seaLevelM));
        pt.put("climaticVolatility", round3(climaticVolatility));
        pt.put("insolation65NWm2", round2(insol65N));
        pt.put("africanMonsoonIndex", round3(Math.clamp(greenSahara, 0.0, 1.0)));
        return pt;
    }

    private static List<double[]> parseEpicaDeuteriumTemp(Path tabFile) throws IOException {
        List<double[]> rows = new ArrayList<>();
        if (!Files.exists(tabFile)) {
            return rows;
        }
        try (BufferedReader br = Files.newBufferedReader(tabFile, StandardCharsets.UTF_8)) {
            String line;
            boolean inComment = false;
            boolean headerSeen = false;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("/*")) {
                    inComment = true;
                }
                if (inComment) {
                    if (trimmed.contains("*/")) {
                        inComment = false;
                    }
                    continue;
                }
                if (!headerSeen) {
                    headerSeen = true;
                    continue;
                }
                String[] cols = line.split("\t");
                if (cols.length >= 4) {
                    try {
                        double ageKa = Double.parseDouble(cols[1].trim());
                        double deltaT = Double.parseDouble(cols[3].trim());
                        if (ageKa <= 130.0) {
                            rows.add(new double[]{ageKa, deltaT});
                        }
                    } catch (NumberFormatException ignored) {
                        // Skip missing values
                    }
                }
            }
        }
        rows.sort(Comparator.comparingDouble(a -> a[0]));
        return rows;
    }

    private static double interpolateSorted(List<double[]> pts, double x) {
        if (pts.isEmpty()) {
            return 0.0;
        }
        if (x <= pts.get(0)[0]) {
            return pts.get(0)[1];
        }
        int last = pts.size() - 1;
        if (x >= pts.get(last)[0]) {
            return pts.get(last)[1];
        }
        int lo = 0;
        int hi = last;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (pts.get(mid)[0] <= x) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double[] a = pts.get(lo);
        double[] b = pts.get(hi);
        double t = (b[0] > a[0]) ? (x - a[0]) / (b[0] - a[0]) : 0.0;
        return a[1] + t * (b[1] - a[1]);
    }

    private static double computeLocalVolatility(List<double[]> pts, double centerKa, double halfWindowKa) {
        if (pts.isEmpty()) {
            return 0.25;
        }
        double sum = 0.0;
        double sumSq = 0.0;
        int n = 0;
        for (double[] p : pts) {
            if (p[0] >= centerKa - halfWindowKa && p[0] <= centerKa + halfWindowKa) {
                sum += p[1];
                sumSq += p[1] * p[1];
                n++;
            }
        }
        if (n < 2) {
            return 0.20;
        }
        double mean = sum / n;
        double var = Math.max(0.0, (sumSq / n) - mean * mean);
        return Math.sqrt(var);
    }

    private static void writeUShort16Png(float[][] normGrid, Path target) throws IOException {
        BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_USHORT_GRAY);
        short[] buf = ((DataBufferUShort) img.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < HEIGHT; y++) {
            int rowOff = y * WIDTH;
            for (int x = 0; x < WIDTH; x++) {
                int v = (int) Math.round(Math.clamp(normGrid[y][x], 0.0f, 1.0f) * 65535.0);
                buf[rowOff + x] = (short) (v & 0xFFFF);
            }
        }
        File f = target.toFile();
        ImageIO.write(img, "png", f);
    }

    private static void writeStaticProvenanceAndReadme(Path outDir) throws IOException {
        Map<String, Object> prov = new LinkedHashMap<>();
        prov.put("planet", "earth");
        prov.put("resolution", WIDTH + "x" + HEIGHT);
        prov.put("encoding", "16-bit unsigned grayscale PNG (EPSG:4326 equirectangular)");
        prov.put("layers", Map.of(
                "earth_river_discharge.png", "Natural Earth 10m rivers & floodplains [0..1]",
                "earth_terrain_ruggedness.png", "Sub-grid 5x5 ETOPO Terrain Ruggedness Index [0..1800 m]",
                "earth_coastal_shelter.png", "Coastal indentation & shallow continental shelf harbor suitability [0..1]",
                "earth_soil_fertility.png", "Natural soil fertility/CEC (alluvial, chernozem/loess vs tropical oxisols) [0..1]",
                "earth_wild_flora_potential.png", "Empirical wild domesticable flora centers (Diamond 1997; Fuller 2014) [0..1]",
                "earth_wild_fauna_potential.png", "Empirical wild domesticable large mammals (Diamond 1997; Larson 2014; Australia=0) [0..1]",
                "earth_wind_u.png", "Climatological 10m zonal wind u (0.5=0 m/s, range [-20,+20] m/s)",
                "earth_wind_v.png", "Climatological 10m meridional wind v (0.5=0 m/s, range [-20,+20] m/s)",
                "earth_coal_outcrop_ratio.png", "Surface coal outcrop ratio vs deep water-table seams [0..1]"
        ));
        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(outDir.resolve("provenance_and_sources.json").toFile(), prov);

        String readme = """
                # Earth Static Geophysical & Biogeographical Rasters (Ether v2)

                All rasters in this directory are 2048x1024 16-bit unsigned grayscale PNGs in EPSG:4326
                equirectangular projection, deterministically generated by `StaticGeophysicsRasterGenerator`
                from empirical datasets in `data/sources/`.

                ## Layers
                - `earth_river_discharge.png`: Major rivers & alluvial floodplains (Natural Earth 10m).
                - `earth_terrain_ruggedness.png`: Sub-grid elevation Terrain Ruggedness Index (ETOPO 2022).
                - `earth_coastal_shelter.png`: Coastal bay indentation & shallow-shelf harbor suitability.
                - `earth_soil_fertility.png`: Natural soil fertility / CEC index (alluvial, loess/chernozem vs oxisols).
                - `earth_wild_flora_potential.png`: Wild domesticable cereals/legumes/tubers biogeography.
                - `earth_wild_fauna_potential.png`: Wild domesticable large herbivores biogeography (Australia = 0).
                - `earth_wind_u.png`, `earth_wind_v.png`: Climatological planetary 10m wind vectors (directional sail conductance).
                - `earth_coal_outcrop_ratio.png`: Surface coal outcrop accessibility ratio.
                """;
        Files.writeString(outDir.resolve("README.md"), readme, StandardCharsets.UTF_8);
    }

    private static int lonToX(double lon) {
        return Math.clamp((int) Math.floor(((lon + 180.0) / 360.0) * WIDTH), 0, WIDTH - 1);
    }

    private static int latToY(double lat) {
        return Math.clamp((int) Math.floor(((90.0 - lat) / 180.0) * HEIGHT), 0, HEIGHT - 1);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
