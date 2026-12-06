package org.ether.society.data;

import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.DataBufferUShort;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * <h2>Geological Resource Map Rasterizer</h2>
 * <p>
 * Dedicated rasterizer for lithospheric mineral, fossil, geothermal, and hydrological resource layers.
 * Extracts and compiles global empirical and historical occurrences into high-resolution 2D cartographic tensors:
 * <ul>
 *   <li><b>Coal Basins</b>: USGS MRDS and empirical Permian/Carboniferous deposits (e.g., Shanxi, Newcastle, Ruhr, Appalachia).</li>
 *   <li><b>Petroleum &amp; Bitumen</b>: Giant petroleum systems (Ghawar, Burgan, Permian Basin) and historical surface seeps (Dead Sea, Hit, Baku, Pitch Lake).</li>
 *   <li><b>Natural Gas</b>: Major conventional gas reservoirs (South Pars, Urengoy, Groningen) and ancient bamboo brine drillings.</li>
 *   <li><b>Uranium &amp; Thorium</b>: IAEA NFCIS metallogenic provinces (Athabasca, Olympic Dam, Chu-Sarysu).</li>
 *   <li><b>Lunar Helium-3</b>: Regolith volatilization reserve maps.</li>
 *   <li><b>Base Metals (Iron &amp; Copper)</b>: Banded Iron Formations (Pilbara, Caraj-s, Krivoy Rog) and ancient smelting centers (Rio Tinto, Cyprus, Elba, Noricum).</li>
 *   <li><b>Precious Metals (Gold, Silver, PGEs)</b>: Hydraulic roman placer mines (Las Médulas), Witwatersrand, Potos-, Carlin Trend.</li>
 *   <li><b>Rare Earth Elements (REE &amp; Lithium)</b>: Carbonatites (Bayan Obo, Mountain Pass) and salt flat brines (Atacama, Uyuni).</li>
 *   <li><b>Mantle Heat Flow</b>: Ingestion of Davies 2013 spherical grid (2Â° resolution) via bilinear interpolation.</li>
 *   <li><b>Aquifers &amp; Groundwater Tables</b>: UNESCO WHYMAP shapefile polygon ingestion and paleo-recharge pluvial factors (\(\Delta t\)).</li>
 * </ul>
 * </p>
 *
 * @author Ether Architectural Refactoring Engine
 * @since 1.0.0
 * @see HistoricalMapGenerator
 * @see EmpiricalGeospatialDatasetIngestion
 * @see GeologicalResourceProvincesRegistry
 */
public final class GeologicalResourceMapRasterizer {

    private static final Logger logger = LoggerFactory.getLogger(GeologicalResourceMapRasterizer.class);

    private static volatile BufferedImage cachedCoalMap = null;
    private static volatile BufferedImage cachedOilMap = null;
    private static volatile BufferedImage cachedGasMap = null;
    private static volatile BufferedImage cachedUraniumMap = null;
    private static volatile BufferedImage cachedHe3Map = null;
    private static volatile BufferedImage cachedIronCopperMap = null;
    private static volatile BufferedImage cachedPreciousMetalsMap = null;
    private static volatile BufferedImage cachedRareEarthsMap = null;
    private static volatile BufferedImage cachedMantleHeatMap = null;
    private record MrdsRow(double lon, double lat, String comms) {}
    private static volatile List<MrdsRow> cachedMrdsRows = null;

    private GeologicalResourceMapRasterizer() {
        // Utility class
    }

    private static List<MrdsRow> getOrLoadMrdsRows() {
        List<MrdsRow> cached = cachedMrdsRows;
        if (cached != null) return cached;
        List<MrdsRow> rows = new ArrayList<>();
        Path zipPath = Paths.get("data", "maps", "usgs_mrds", "mrds-csv.zip");
        if (!Files.exists(zipPath)) {
            cachedMrdsRows = List.of();
            return cachedMrdsRows;
        }
        try (ZipFile zipFile = new ZipFile(zipPath.toFile())) {
            var entry = zipFile.getEntry("mrds.csv");
            if (entry != null) {
                try (var br = new java.io.BufferedReader(new java.io.InputStreamReader(zipFile.getInputStream(entry), StandardCharsets.UTF_8))) {
                    br.readLine();
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.isEmpty()) continue;
                        List<String> parts = EmpiricalGeospatialDatasetIngestion.fastParseCsv(line);
                        if (parts.size() <= 14) continue;
                        try {
                            double lat = Double.parseDouble(parts.get(5).replace("\"", "").trim());
                            double lon = Double.parseDouble(parts.get(6).replace("\"", "").trim());
                            if (lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180) {
                                String comms = (parts.get(11) + " " + parts.get(12) + " " + parts.get(13) + " " + parts.get(14)).toLowerCase(java.util.Locale.ROOT);
                                rows.add(new MrdsRow(lon, lat, comms));
                            }
                        } catch (NumberFormatException ignored) { logger.debug("Skipped malformed MRDS row: {}", ignored.getMessage()); }
                    }
                }
            }
        } catch (Exception e) { logger.warn("Could not read MRDS CSV dataset: {}", e.getMessage()); }
        cachedMrdsRows = rows;
        return rows;
    }

    /**
     * Loads mineral and ore deposits from the local USGS MRDS compressed archive (parsed once and cached).
     *
     * @param commodityKeywords variable list of keywords to match (e.g. "coal", "iron", "gold")
     * @return list of coordinate tuples [longitude, latitude, radiusPx, intensity]
     */
    public static List<double[]> loadMRDSDeposits(String... commodityKeywords) {
        List<double[]> list = new ArrayList<>();
        if (commodityKeywords == null || commodityKeywords.length == 0) return list;
        String[] lowerKws = new String[commodityKeywords.length];
        for (int i = 0; i < commodityKeywords.length; i++) {
            lowerKws[i] = commodityKeywords[i].toLowerCase(java.util.Locale.ROOT);
        }
        for (MrdsRow row : getOrLoadMrdsRows()) {
            for (String kw : lowerKws) {
                if (row.comms().contains(kw)) {
                    list.add(new double[]{row.lon(), row.lat(), 6.0, 1.0});
                    break;
                }
            }
        }
        return list;
    }

    /**
     * Accumulates radial spot intensities onto a 2D float grid using \(O(1)\) local kernel falloff.
     *
     * @param width grid width in pixels
     * @param height grid height in pixels
     * @param spots list of coordinate spots [lon, lat, radiusPx, intensity]
     * @param defaultRadiusPx fallback radius in pixels
     * @return accumulated scalar intensity grid
     */
    private static float[][] accumulateSpotGrid(int width, int height, List<double[]> spots, double defaultRadiusPx) {
        float[][] grid = new float[height][width];
        for (double[] spot : spots) {
            double lon = spot[0];
            double lat = spot[1];
            double radiusPx = spot.length > 2 ? spot[2] : defaultRadiusPx;
            double intensity = spot.length > 3 ? spot[3] : 1.0;

            int cx = (int) Math.round(((lon + 180.0) / 360.0) * (width - 1));
            int cy = (int) Math.round(((90.0 - lat) / 180.0) * (height - 1));

            int r = (int) Math.ceil(radiusPx);
            int minY = Math.max(0, cy - r);
            int maxY = Math.min(height - 1, cy + r);
            int minX = cx - r;
            int maxX = cx + r;

            double radiusSq = radiusPx * radiusPx;
            double invR = 1.0 / radiusPx;

            for (int py = minY; py <= maxY; py++) {
                double dy = py - cy;
                double dySq = dy * dy;
                for (int px = minX; px <= maxX; px++) {
                    double dx = px - cx;
                    double dSq = dx * dx + dySq;
                    if (dSq <= radiusSq) {
                        int wrapPx = (px % width + width) % width;
                        double dist = Math.sqrt(dSq);
                        double norm = 1.0 - (dist * invR);
                        float val = (float) (norm * Math.sqrt(norm) * intensity);
                        grid[py][wrapPx] += val;
                    }
                }
            }
        }
        return grid;
    }

    /**
     * Rasterizes a continuous spatial spot list onto an image buffer using quadratic falloff and exponential brightness clamping.
     *
     * @param img destination buffered image
     * @param spots list of coordinate spots [lon, lat, radiusPx, intensity]
     * @param themeColor color tint
     * @param defaultRadiusPx fallback radius in pixels
     */
    public static void rasterizeSpotListToAlpha(BufferedImage img, List<double[]> spots, Color themeColor, double defaultRadiusPx) {
        writeSpotGridToImage(img, accumulateSpotGrid(img.getWidth(), img.getHeight(), spots, defaultRadiusPx), 0.0f, 0.85);
    }

    /**
     * Rasterizes a tiered spot list with intensity-differentiated thresholds.
     *
     * @param img destination buffered image
     * @param spots list of coordinate spots [lon, lat, radiusPx, intensity]
     * @param lowColor low intensity color
     * @param medColor medium intensity color
     * @param highColor high intensity color
     * @param defaultRadiusPx fallback radius in pixels
     */
    public static void rasterizeTieredSpotList(BufferedImage img, List<double[]> spots, Color lowColor, Color medColor, Color highColor, double defaultRadiusPx) {
        writeSpotGridToImage(img, accumulateSpotGrid(img.getWidth(), img.getHeight(), spots, defaultRadiusPx), 0.005f, 0.75);
    }

    private static void writeSpotGridToImage(BufferedImage img, float[][] grid, float threshold, double decay) {
        int width = img.getWidth();
        int height = img.getHeight();
        var dataBuf = img.getRaster().getDataBuffer();
        if (dataBuf instanceof DataBufferUShort dbus) {
            short[] data = dbus.getData();
            for (int py = 0; py < height; py++) {
                float[] row = grid[py];
                int base = py * width;
                for (int px = 0; px < width; px++) {
                    float v = row[px];
                    data[base + px] = v > threshold
                            ? (short) Math.clamp(Math.round(Math.clamp(1.0 - Math.exp(-v * decay), 0.0, 1.0) * 65535.0), 0L, 65535L) : 0;
                }
            }
        } else if (dataBuf instanceof DataBufferInt dbi) {
            int[] data = dbi.getData();
            for (int py = 0; py < height; py++) {
                float[] row = grid[py];
                int base = py * width;
                for (int px = 0; px < width; px++) {
                    float v = row[px];
                    if (v > threshold) {
                        int g = (int) Math.clamp(Math.clamp(1.0 - Math.exp(-v * decay), 0.0, 1.0) * 255.0, 0.0, 255.0);
                        data[base + px] = 0xFF000000 | (g << 16) | (g << 8) | g;
                    } else data[base + px] = 0xFF000000;
                }
            }
        } else if (img.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferUShort u16) {
            short[] data = u16.getData();
            for (int py = 0; py < height; py++) {
                float[] row = grid[py]; int base = py * width;
                for (int px = 0; px < width; px++) { float v = row[px]; data[base + px] = (v > threshold) ? (short) Math.clamp(Math.round(Math.clamp(1.0 - Math.exp(-v * decay), 0.0, 1.0) * 65535.0), 0L, 65535L) : 0; }
            }
        } else {
            boolean is16Bit = img.getType() == BufferedImage.TYPE_USHORT_GRAY
                    || (img.getRaster().getNumBands() == 1 && img.getSampleModel().getSampleSize(0) == 16);
            var raster = img.getRaster();
            for (int py = 0; py < height; py++) {
                for (int px = 0; px < width; px++) {
                    float v = grid[py][px];
                    if (v > threshold) {
                        double norm = Math.clamp(1.0 - Math.exp(-v * decay), 0.0, 1.0);
                        if (is16Bit) raster.setSample(px, py, 0, (int) Math.clamp(Math.round(norm * 65535.0), 0L, 65535L));
                        else { int g = (int) Math.clamp(norm * 255.0, 0.0, 255.0); img.setRGB(px, py, (g << 16) | (g << 8) | g); }
                    } else if (is16Bit) raster.setSample(px, py, 0, 0);
                    else img.setRGB(px, py, 0x000000);
                }
            }
        }
    }

    /**
     * Rasterizes the global coal deposit tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeCoalMap(String type, Scenario scenario) {
        if (cachedCoalMap != null) return cachedCoalMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = EmpiricalGeospatialDatasetIngestion.getEmpiricalCoalOccurrences();
        if (spots.isEmpty()) {
            spots = loadMRDSDeposits("coal", "lignite", "anthracite", "bituminous");
        }
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.SURFACE_COAL_OUTCROPS);

        rasterizeSpotListToAlpha(img, spots, Color.WHITE, 8.0);
        cachedCoalMap = img;
        return img;
    }

    /**
     * Rasterizes the global petroleum and bitumen deposits tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeOilMap(String type, Scenario scenario) {
        if (cachedOilMap != null) return cachedOilMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = new ArrayList<double[]>();
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.MAJOR_CRUSTAL_OIL_BASINS);
        var empirical = EmpiricalGeospatialDatasetIngestion.getEmpiricalOilOccurrences();
        if (!empirical.isEmpty()) {
            spots.addAll(empirical);
        } else {
            spots.addAll(loadMRDSDeposits("petroleum", "oil", "hydrocarbon"));
        }
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.ANCIENT_BITUMEN_SPOTS);

        rasterizeSpotListToAlpha(img, spots, Color.WHITE, 9.0);
        cachedOilMap = img;
        return img;
    }

    /**
     * Rasterizes the global natural gas deposit tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeGasMap(String type, Scenario scenario) {
        if (cachedGasMap != null) return cachedGasMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = new ArrayList<double[]>();
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.MAJOR_GAS_BASINS);
        var empirical = EmpiricalGeospatialDatasetIngestion.getEmpiricalGasOccurrences();
        if (!empirical.isEmpty()) {
            spots.addAll(empirical);
        }
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.ANCIENT_GAS_SPOTS);

        rasterizeSpotListToAlpha(img, spots, Color.WHITE, 8.0);
        cachedGasMap = img;
        return img;
    }

    /**
     * Rasterizes the global uranium and thorium deposit tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeUraniumMap(String type, Scenario scenario) {
        if (cachedUraniumMap != null) return cachedUraniumMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = loadMRDSDeposits("uranium", "thorium");
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.IAEA_MAJOR_URANIUM_DEPOSITS);
        rasterizeSpotListToAlpha(img, spots, Color.WHITE, 6.0);
        cachedUraniumMap = img;
        return img;
    }

    /**
     * Rasterizes the lunar Helium-3 tensor (16-bit grayscale baseline for extraterrestrial bodies).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 BufferedImage
     */
    public static BufferedImage rasterizeHelium3Map(String type, Scenario scenario) {
        if (cachedHe3Map != null) return cachedHe3Map;
        cachedHe3Map = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);
        return cachedHe3Map;
    }

    /**
     * Rasterizes the global iron and copper mineral deposit tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeIronCopperMap(String type, Scenario scenario) {
        if (cachedIronCopperMap != null) return cachedIronCopperMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = loadMRDSDeposits("iron", "copper", "magnetite", "hematite", "chalcopyrite");
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.MAJOR_IRON_COPPER_METALS);
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.ANCIENT_IRON_COPPER_METALS);

        rasterizeTieredSpotList(img, spots, new Color(80, 80, 80), new Color(160, 160, 160), new Color(240, 240, 240), 6.0);
        cachedIronCopperMap = img;
        return img;
    }

    /**
     * Rasterizes the global precious metals deposit tensor (Gold, Silver, PGEs) in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizePreciousMetalsMap(String type, Scenario scenario) {
        if (cachedPreciousMetalsMap != null) return cachedPreciousMetalsMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);

        var spots = new ArrayList<double[]>();
        for (double[] m : loadMRDSDeposits("gold", "silver", "platinum", "palladium", "electrum")) {
            spots.add(new double[]{m[0], m[1], 5.0, 1.2});
        }
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.PRECIOUS_METALS_PROVINCES);

        rasterizeTieredSpotList(img, spots, new Color(90, 90, 90), new Color(175, 175, 175), new Color(255, 255, 255), 8.0);
        cachedPreciousMetalsMap = img;
        return img;
    }

    /**
     * Rasterizes the global rare earth elements and lithium deposit tensor in 16-bit grayscale ({@link BufferedImage#TYPE_USHORT_GRAY}).
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeRareEarthsMap(String type, Scenario scenario) {
        if (cachedRareEarthsMap != null) return cachedRareEarthsMap;
        BufferedImage img = new BufferedImage(2048, 1024, BufferedImage.TYPE_USHORT_GRAY);
        var spots = loadMRDSDeposits("rare earth", "bastnasite", "monazite", "xenotime", "neodymium",
                "dysprosium", "yttrium", "lanthanum", "cerium", "lithium", "spodumene", "carbonatite", "loparite", "allanite");
        Collections.addAll(spots, GeologicalResourceProvincesRegistry.MAJOR_REE_DEPOSITS);
        rasterizeSpotListToAlpha(img, spots, Color.WHITE, 5.0);
        cachedRareEarthsMap = img;
        return img;
    }

    /**
     * Rasterizes the global lithospheric mantle heat flow tensor (\(\text{mW/m}^2\)).
     * Ingests the empirical 2-degree Davies 2013 spherical grid with continuous bilinear interpolation.
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeMantleHeatMap(String type, Scenario scenario) {
        if (cachedMantleHeatMap != null) return cachedMantleHeatMap;
        cachedMantleHeatMap = GeologicalResourceProvincesRegistry.rasterizeDaviesMantleHeatFlow();
        return cachedMantleHeatMap;
    }

    /**
     * Recharges aquifer water factor historically across geological eras (Green Sahara, LGM, etc.).
     *
     * @param lon longitude in degrees
     * @param lat latitude in degrees
     * @param year historical epoch year
     * @return groundwater recharge factor multiplier
     */
    public static double getPaleoAquiferRechargeFactor(double lon, double lat, long year) {
        return UnescoWhymapAquiferRasterizer.getPaleoAquiferRechargeFactor(lon, lat, year);
    }

    /**
     * Reads or proceduralizes the UNESCO WHYMAP global groundwater aquifer baseline grid.
     *
     * @return 2048x1024 float array of base groundwater capacities
     */
    public static synchronized float[][] getOrComputeBaseWhymapGrid() {
        return UnescoWhymapAquiferRasterizer.getOrComputeBaseWhymapGrid();
    }

    /**
     * Rasterizes the UNESCO WHYMAP global groundwater aquifer and freshwater table tensor.
     *
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 grayscale BufferedImage
     */
    public static BufferedImage rasterizeAquiferMap(String type, Scenario scenario) {
        return UnescoWhymapAquiferRasterizer.rasterizeAquiferMap(type, scenario);
    }

    /**
     * Procedurally rasterizes an arbitrary extensible resource tensor for extra dimensions (\(N > 9\)).
     *
     * @param index tensor layer index
     * @param type scenario type
     * @param scenario scenario model
     * @return rasterized 2048x1024 BufferedImage
     */
    public static BufferedImage rasterizeExtensibleResourceTensorMap(int index, String type, Scenario scenario) {
        int width = 2048, height = 1024;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((java.awt.image.DataBufferInt) img.getRaster().getDataBuffer()).getData();

        long seed = scenario != null ? scenario.getCulturalSeed() : 12345L;
        java.util.Random rnd = new java.util.Random(seed ^ (index * 0x85EBCA6BL));
        double phaseLng = rnd.nextDouble() * Math.PI * 2.0;
        double phaseLat = rnd.nextDouble() * Math.PI * 2.0;
        double scale = 0.004 + (index % 4) * 0.002;
        float hueBase = (float) ((index * 0.173 + 0.5) % 1.0);

        for (int y = 0; y < height; y++) {
            double lat = 90.0 - (y / (double) height) * 180.0;
            int rowOff = y * width;
            for (int x = 0; x < width; x++) {
                double lon = -180.0 + (x / (double) width) * 360.0;
                if (!HistoricalMapGenerator.isLand(lon, lat)) {
                    pixels[rowOff + x] = 0x0F172A;
                    continue;
                }
                double val = Math.sin(lon * scale + phaseLng) * Math.cos(lat * scale + phaseLat) * 0.5 + 0.5;
                pixels[rowOff + x] = Color.HSBtoRGB(hueBase, 0.7f, (float) (val * 0.85));
            }
        }
        return img;
    }
}

