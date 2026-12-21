/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.config.EtherPaths;
import org.ether.society.data.RegionalRasterTileRepository.RasterBounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * <h1>RegionalHighResRasterGenerator</h1>
 * <p>
 * Deterministic offline generator producing high-resolution regional windowed raster suites
 * ({@code elevation}, {@code temperature}, {@code precipitation}, {@code seasonality}, {@code density},
 * {@code biomes}) with companion ESRI World Files ({@code .pgw}), {@code region_manifest.json},
 * and per-region {@code README.md} documentation for all 17 H3 Resolution 5, 6, and 7 scenarios.
 * </p>
 *
 * <h2>Authoritative Empirical Sources &amp; Mass Conservation</h2>
 * <ul>
 *   <li><b>Elevation</b>: Native 60-arc-second ($21\,600 \times 10\,800$, ~1.85 km/px) NOAA ETOPO 2022
 *       windowed extraction ({@link EtopoGeoTiffReader#loadEtopoWindow}) plus Lambeck et al. (2014)
 *       eustatic sea-level offset for Pleistocene/Early Holocene epochs.</li>
 *   <li><b>Climate &amp; Biomes</b>: WorldClim v2.1 5-arc-minute empirical baseline
 *       ({@link WorldClimEmpiricalRasterLoader}) with {@link PaleoClimateAnomalyModel} anomalies
 *       and {@link EmpiricalBiomeClassifier} Whittaker/Holdridge classification evaluated on the
 *       high-resolution topography.</li>
 *   <li><b>Demographic Density (Multi-Epoch &amp; Pycnophylactic)</b>: Generated across every
 *       scenario's start, intermediate statistical comparison checkpoints, and end epochs. Uses native
 *       5-arc-minute ($4\,320 \times 2\,160$) HYDE 3.4 grids where available ($t \ge -10\,000$), masked
 *       to crisp 60-arc-second ETOPO land coastlines and pycnophylactically normalized so the regional
 *       spherical population integral matches the canonical global $2048 \times 1024$ epoch raster
 *       exactly (zero boundary seam, zero mass drift).</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RegionalRasterTileRepository
 */
public final class RegionalHighResRasterGenerator {

    private static final Logger logger = LoggerFactory.getLogger(RegionalHighResRasterGenerator.class);

    private static final List<String> STANDARD_LAYERS = List.of(
            "elevation", "temperature", "precipitation", "seasonality", "density", "biomes");

    /**
     * Specification for one regional high-resolution tile suite.
     *
     * @param regionKey          canonical folder name under {@code data/maps/ether/earth/regions/}
     * @param displayName        human-readable geographic name
     * @param h3TargetResolution target H3 resolution (5, 6, or 7)
     * @param arcSecondsPerPixel target angular pixel size in arc-seconds
     * @param bounds             buffered geographic bounds (+1° margin around scenario window)
     * @param scenarios          scenario preset keys covered by this region
     * @param epochs             chronological epochs (start, intermediate statistical checkpoints, end)
     */
    public record RegionSpec(
            String regionKey,
            String displayName,
            int h3TargetResolution,
            double arcSecondsPerPixel,
            RasterBounds bounds,
            List<String> scenarios,
            List<Long> epochs) {

        public int width() {
            return Math.max(64, (int) Math.round(bounds.lngSpan() * 3600.0 / arcSecondsPerPixel));
        }

        public int height() {
            return Math.max(64, (int) Math.round(bounds.latSpan() * 3600.0 / arcSecondsPerPixel));
        }
    }

    /**
     * Canonical catalog of all 14 deduplicated regional tile suites covering all 17 H3 Res 5, 6, and 7 scenarios.
     */
    public static List<RegionSpec> getCanonicalRegionSpecs() {
        return List.of(
                // --- H3 Resolution 7 (60 arc-seconds = ~1.85 km/px) ---
                new RegionSpec(
                        "fertile_crescent",
                        "Fertile Crescent (Levant & Upper Mesopotamia)",
                        7, 60.0,
                        new RasterBounds(29.0, 39.5, 33.0, 47.5),
                        List.of("earth_-8000_fertile_crescent"),
                        List.of(-8000L, -7000L, -6000L, -5000L)),
                new RegionSpec(
                        "ancient_egypt",
                        "Ancient Egypt (Nile Valley & Delta)",
                        7, 60.0,
                        new RasterBounds(20.0, 33.0, 23.0, 37.0),
                        List.of("earth_-3000_ancient_egypt"),
                        List.of(-3000L, -2500L, -2000L, -1500L, -1000L)),
                new RegionSpec(
                        "assyrian_empire",
                        "Assyrian Empire (Mesopotamia & Zagros)",
                        7, 60.0,
                        new RasterBounds(27.0, 41.0, 37.0, 53.0),
                        List.of("earth_-1900_assyrian_empire"),
                        List.of(-1900L, -1600L, -1300L, -1000L, -800L, -600L)),
                new RegionSpec(
                        "mesoamerica",
                        "Mesoamerica (Olmec, Maya & Teotihuacan)",
                        7, 60.0,
                        new RasterBounds(11.0, 25.0, -106.0, -84.0),
                        List.of("earth_-1500_mesoamerica"),
                        List.of(-1500L, -1000L, -500L, 0L, 300L, 600L, 900L)),
                new RegionSpec(
                        "ramesses_ii",
                        "New Kingdom Egypt & Levant (Ramesses II)",
                        7, 60.0,
                        new RasterBounds(17.0, 37.0, 23.0, 43.0),
                        List.of("earth_-1279_ramesses_ii"),
                        List.of(-1279L, -1200L)),
                new RegionSpec(
                        "tokugawa_japan",
                        "Tokugawa Japan (Edo Archipelago)",
                        7, 60.0,
                        new RasterBounds(29.0, 46.0, 127.0, 147.0),
                        List.of("earth_+1639_tokugawa_japan"),
                        List.of(1639L, 1700L, 1760L, 1800L, 1840L, 1860L)),

                // --- H3 Resolution 6 (90-120 arc-seconds = ~2.8-3.7 km/px) ---
                new RegionSpec(
                        "eastern_mediterranean_bronze_age",
                        "Eastern Mediterranean (Late Bronze Age Collapse)",
                        6, 90.0,
                        new RasterBounds(25.0, 44.0, 17.0, 46.0),
                        List.of("earth_-1200_bronze_age_collapse_1200bc"),
                        List.of(-1200L, -1100L, -1000L, -900L)),
                new RegionSpec(
                        "maurya_india",
                        "Maurya Empire (Indian Subcontinent)",
                        6, 90.0,
                        new RasterBounds(7.0, 36.0, 67.0, 91.0),
                        List.of("earth_-300_maurya_empire"),
                        List.of(-300L, -200L, -100L, 0L, 100L)),
                new RegionSpec(
                        "roman_mediterranean",
                        "Roman Mediterranean & Western Europe",
                        6, 120.0,
                        new RasterBounds(24.0, 56.0, -11.0, 46.0),
                        List.of("earth_+0_pax_romana_augustus_0", "earth_+0_roman_empire", "earth_+165_antonine_plague_165"),
                        List.of(0L, 40L, 60L, 100L, 160L, 180L, 200L, 300L, 400L, 480L)),
                new RegionSpec(
                        "mali_west_africa",
                        "Mali Empire (West African Sahel & Niger Bend)",
                        6, 90.0,
                        new RasterBounds(4.0, 26.0, -19.0, 16.0),
                        List.of("earth_+1324_mali_empire"),
                        List.of(1324L, 1400L, 1500L, 1600L)),

                // --- H3 Resolution 5 (150-240 arc-seconds = ~4.6-7.4 km/px) ---
                new RegionSpec(
                        "sahul",
                        "Pleistocene Sahul (Australia & New Guinea)",
                        5, 150.0,
                        new RasterBounds(-43.0, -9.0, 111.0, 156.0),
                        List.of("earth_-50000_sahul"),
                        List.of(-50000L, -40000L, -30000L, -20000L, -10000L)),
                new RegionSpec(
                        "beringia",
                        "Pleistocene Beringia (Antimeridian Land Bridge)",
                        5, 240.0,
                        new RasterBounds(44.0, 76.0, 139.0, -119.0),
                        List.of("earth_-25000_beringia"),
                        List.of(-25000L, -20000L, -15000L, -10000L)),
                new RegionSpec(
                        "green_sahara",
                        "Green Sahara (African Humid Period)",
                        5, 180.0,
                        new RasterBounds(-1.0, 43.0, -21.0, 46.0),
                        List.of("earth_-6000_green_sahara"),
                        List.of(-6000L, -5000L, -4000L, -3500L)),
                new RegionSpec(
                        "americas_precolumbian",
                        "Pre-Columbian & Counterfactual Americas",
                        5, 180.0,
                        new RasterBounds(-46.0, 31.0, -111.0, -34.0),
                        List.of("earth_+1200_americas_isolation_1200", "earth_+1492_whatif_americas_no_contact"),
                        List.of(1200L, 1300L, 1400L, 1492L, 1500L, 1600L, 1700L, 1800L, 1850L))
        );
    }

    /**
     * Command-line entry point regenerating all 14 high-resolution regional tile suites into
     * {@code data/maps/ether/earth/regions/}. Pass optional region keys as arguments to regenerate a subset.
     *
     * @param args optional list of {@code regionKey} filters (empty = regenerate all 14 regions)
     * @throws Exception on I/O error
     */
    public static void main(String[] args) throws Exception {
        Path regionsRoot = Paths.get("data", "maps", "ether", "earth", "regions");
        Files.createDirectories(regionsRoot);
        WorldClimEmpiricalRasterLoader.ensureInitialized();

        List<String> filter = (args != null && args.length > 0) ? List.of(args) : List.of();
        List<RegionSpec> specs = getCanonicalRegionSpecs();
        Map<Long, float[][]> hydeNativeCache = new LinkedHashMap<>();

        long totalStart = System.currentTimeMillis();
        int generatedRegions = 0;
        int generatedEpochs = 0;

        for (RegionSpec spec : specs) {
            if (!filter.isEmpty() && !filter.contains(spec.regionKey())) {
                continue;
            }
            generateRegion(regionsRoot, spec, hydeNativeCache);
            generatedRegions++;
            generatedEpochs += spec.epochs().size();
        }

        writeRootReadme(regionsRoot, specs);
        RegionalRasterTileRepository.clearCache();

        logger.info("RegionalHighResRasterGenerator completed: {} regions, {} epochs generated in {} ms.",
                generatedRegions, generatedEpochs, (System.currentTimeMillis() - totalStart));
    }

    /**
     * Generates all epochs, PNG rasters, companion {@code .pgw} world files, {@code region_manifest.json},
     * and {@code README.md} for a single region specification.
     */
    public static void generateRegion(
            Path regionsRoot, RegionSpec spec, Map<Long, float[][]> hydeNativeCache) throws IOException {
        long t0 = System.currentTimeMillis();
        int w = spec.width();
        int h = spec.height();
        RasterBounds bounds = spec.bounds();

        logger.info("Generating region '{}' ({}x{}, {:.0f}\" / px, {} epochs)...",
                spec.regionKey(), w, h, spec.arcSecondsPerPixel(), spec.epochs().size());

        float[][] baseEtopo = EtopoGeoTiffReader.loadEtopoWindow(bounds, w, h);
        if (baseEtopo == null) {
            throw new IllegalStateException("ETOPO 2022 60s source unavailable for region " + spec.regionKey());
        }

        Path regionDir = regionsRoot.resolve(spec.regionKey());
        Files.createDirectories(regionDir);

        for (long epoch : spec.epochs()) {
            Path epochDir = regionDir.resolve(String.valueOf(epoch));
            Files.createDirectories(epochDir);

            // 1. Elevation (ETOPO 2022 60s + Lambeck et al. 2014 eustatic sea-level offset)
            double seaLevelOffsetM = computeEustaticSeaLevelOffsetMeters(epoch);
            float[][] elevGrid = new float[h][w];
            for (int y = 0; y < h; y++) {
                float[] srcRow = baseEtopo[y];
                float[] dstRow = elevGrid[y];
                for (int x = 0; x < w; x++) {
                    dstRow[x] = (float) (srcRow[x] - seaLevelOffsetM);
                }
            }
            BufferedImage elevImg = EtopoGeoTiffReader.renderGrayscaleElevationImage(elevGrid, w, h);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "elevation", elevImg, bounds);

            // 2. Temperature, Precipitation, Seasonality & Biomes evaluated on high-res topography
            BufferedImage tempImg = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
            BufferedImage precipImg = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
            BufferedImage seasImg = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
            BufferedImage biomeImg = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

            short[] tempData = ((java.awt.image.DataBufferUShort) tempImg.getRaster().getDataBuffer()).getData();
            short[] precipData = ((java.awt.image.DataBufferUShort) precipImg.getRaster().getDataBuffer()).getData();
            short[] seasData = ((java.awt.image.DataBufferUShort) seasImg.getRaster().getDataBuffer()).getData();
            int[] biomeData = ((java.awt.image.DataBufferInt) biomeImg.getRaster().getDataBuffer()).getData();

            IntStream.range(0, h).parallel().forEach(y -> {
                double lat = bounds.pixelCenterLat(y, h);
                int rowOff = y * w;
                float[] elevRow = elevGrid[y];
                for (int x = 0; x < w; x++) {
                    double lon = bounds.pixelCenterLon(x, w);
                    double elevM = elevRow[x];
                    double tempC = WorldClimEmpiricalRasterLoader.getTemperature(lat, lon, elevM, epoch);
                    double precipMm = WorldClimEmpiricalRasterLoader.getPrecipitation(lat, lon, elevM, epoch);
                    double seasC = WorldClimEmpiricalRasterLoader.getSeasonality(lat, lon, elevM, epoch);

                    int tU16 = (int) Math.clamp(Math.round(((tempC + 50.0) / 100.0) * 65535.0), 0L, 65535L);
                    int pU16 = (int) Math.clamp(Math.round(Math.sqrt(Math.clamp(precipMm, 0.0, 4000.0) / 4000.0) * 65535.0), 0L, 65535L);
                    int sU16 = (int) Math.clamp(Math.round(((seasC - 1.0) / 60.0) * 65535.0), 0L, 65535L);

                    tempData[rowOff + x] = (short) (tU16 & 0xFFFF);
                    precipData[rowOff + x] = (short) (pU16 & 0xFFFF);
                    seasData[rowOff + x] = (short) (sU16 & 0xFFFF);

                    if (elevM < 0.0) {
                        biomeData[rowOff + x] = (elevM < -2000.0)
                                ? PaleoClimateMapRasterizer.BIOME_DEEP_OCEAN
                                : PaleoClimateMapRasterizer.BIOME_OCEAN;
                    } else {
                        biomeData[rowOff + x] = EmpiricalBiomeClassifier.classifyBiome(tempC, precipMm, elevM, lat, lon, epoch);
                    }
                }
            });

            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "temperature", tempImg, bounds);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "precipitation", precipImg, bounds);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "seasonality", seasImg, bounds);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "biomes", biomeImg, bounds);

            // 3. Pycnophylactic high-resolution demographic density (HYDE 3.4 5' native + 60s coastline mask)
            BufferedImage densityImg = generatePycnophylacticDensityTile(bounds, w, h, elevGrid, epoch, hydeNativeCache);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "density", densityImg, bounds);
        }

        writeRegionManifest(regionDir, spec, w, h);
        writeRegionReadme(regionDir, spec, w, h);
        logger.info("Finished region '{}' ({} epochs) in {} ms.",
                spec.regionKey(), spec.epochs().size(), (System.currentTimeMillis() - t0));
    }

    private static BufferedImage generatePycnophylacticDensityTile(
            RasterBounds bounds, int w, int h, float[][] elevGrid, long epoch, Map<Long, float[][]> hydeNativeCache) {
        // Target regional mass from canonical global 2048x1024 epoch density raster (zero-seam invariant)
        BufferedImage globalDensity = loadGlobalDensityForEpoch(epoch);
        double targetRegionalMass = (globalDensity != null)
                ? computeGlobalWindowMass(globalDensity, bounds)
                : -1.0;

        double[][] rawDensityKm2 = new double[h][w];
        boolean usedNativeHyde = false;

        if (epoch >= -10000L) {
            long hydeYear = Hyde34GridReader.findNearestHydeYear(epoch);
            float[][] hydeCounts = hydeNativeCache.computeIfAbsent(hydeYear, RegionalHighResRasterGenerator::loadNativeHydeCounts);
            if (hydeCounts != null && hydeCounts.length > 0 && hydeCounts[0].length > 0) {
                int srcH = hydeCounts.length;
                int srcW = hydeCounts[0].length;
                for (int y = 0; y < h; y++) {
                    double lat = bounds.pixelCenterLat(y, h);
                    double gy = Math.clamp((90.0 - lat) / 180.0, 0.0, 1.0) * srcH - 0.5;
                    int y0 = Math.clamp((int) Math.floor(gy), 0, srcH - 1);
                    int y1 = Math.clamp(y0 + 1, 0, srcH - 1);
                    double fy = Math.clamp(gy - Math.floor(gy), 0.0, 1.0);
                    double srcArea0 = Math.max(1.0e-6, ConservativeRasterResampler.sphericalPixelAreaKm2(y0, srcW, srcH));
                    double srcArea1 = Math.max(1.0e-6, ConservativeRasterResampler.sphericalPixelAreaKm2(y1, srcW, srcH));

                    for (int x = 0; x < w; x++) {
                        if (elevGrid[y][x] < 0.0f) {
                            rawDensityKm2[y][x] = 0.0;
                            continue;
                        }
                        double lon = bounds.pixelCenterLon(x, w);
                        double gx = Math.clamp((lon + 180.0) / 360.0, 0.0, 1.0) * srcW - 0.5;
                        int x0 = (((int) Math.floor(gx)) % srcW + srcW) % srcW;
                        int x1 = (x0 + 1) % srcW;
                        double fx = Math.clamp(gx - Math.floor(gx), 0.0, 1.0);

                        double d00 = hydeCounts[y0][x0] / srcArea0;
                        double d10 = hydeCounts[y0][x1] / srcArea0;
                        double d01 = hydeCounts[y1][x0] / srcArea1;
                        double d11 = hydeCounts[y1][x1] / srcArea1;
                        rawDensityKm2[y][x] = Math.max(0.0,
                                (1.0 - fx) * (1.0 - fy) * d00 + fx * (1.0 - fy) * d10
                                        + (1.0 - fx) * fy * d01 + fx * fy * d11);
                    }
                }
                usedNativeHyde = true;
            }
        }

        if (!usedNativeHyde && globalDensity != null) {
            H3RasterAggregator.RasterArgbBuffer gBuf = H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(globalDensity);
            for (int y = 0; y < h; y++) {
                double lat = bounds.pixelCenterLat(y, h);
                for (int x = 0; x < w; x++) {
                    if (elevGrid[y][x] < 0.0f) {
                        rawDensityKm2[y][x] = 0.0;
                        continue;
                    }
                    double lon = bounds.pixelCenterLon(x, w);
                    rawDensityKm2[y][x] = Math.max(0.0,
                            gBuf.sampleBilinearChannel(lat, lon, H3RasterBinningCoordinator::argbToDensityKm2));
                }
            }
        }

        // Pycnophylactic mass conservation against global 2048x1024 density integral over this window
        double rawRegionalMass = 0.0;
        for (int y = 0; y < h; y++) {
            double pxArea = bounds.sphericalPixelAreaKm2(y, w, h);
            double rowSum = 0.0;
            for (int x = 0; x < w; x++) {
                rowSum += rawDensityKm2[y][x];
            }
            rawRegionalMass += rowSum * pxArea;
        }
        double scale = (targetRegionalMass > 0.0 && rawRegionalMass > 0.0)
                ? (targetRegionalMass / rawRegionalMass)
                : 1.0;

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
        short[] data = ((java.awt.image.DataBufferUShort) img.getRaster().getDataBuffer()).getData();
        int idx = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int u16 = Hyde34GridReader.encodeDensityKm2ToU16(rawDensityKm2[y][x] * scale);
                data[idx++] = (short) (u16 & 0xFFFF);
            }
        }
        return img;
    }

    private static float[][] loadNativeHydeCounts(long hydeYear) {
        String yearTag = DataDownloaderService.getHydeYearTag(hydeYear);
        java.io.File zipFile = EtherPaths.resolveSourceFile("hyde34/" + yearTag + "_pop.zip");
        if (!zipFile.exists() && hydeYear == 0L) {
            zipFile = EtherPaths.resolveSourceFile("hyde34/0AD_pop.zip");
        }
        if (zipFile.exists() && zipFile.isFile()) {
            try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(
                    new java.io.BufferedInputStream(new java.io.FileInputStream(zipFile), 65536))) {
                java.util.zip.ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    String name = entry.getName().toLowerCase(Locale.ROOT);
                    if (name.startsWith("popc_") && name.endsWith(".asc")) {
                        Hyde34GridReader.ParsedAsciiGrid parsed = Hyde34GridReader.parseAsciiGrid(zis);
                        return parsed != null ? parsed.data() : null;
                    }
                }
            } catch (Exception e) {
                logger.warn("Could not read native HYDE 3.4 5' archive for {}: {}", hydeYear, e.getMessage());
            }
        }
        return null;
    }

    private static BufferedImage loadGlobalDensityForEpoch(long epoch) {
        Path earthDir = Paths.get("data", "maps", "ether", "earth");
        Path exact = earthDir.resolve(String.valueOf(epoch)).resolve("earth_" + epoch + "_density.png");
        if (Files.isRegularFile(exact)) {
            try {
                return ImageIO.read(exact.toFile());
            } catch (IOException ignored) {
                // Fall through to closest
            }
        }
        try (var s = Files.list(earthDir)) {
            Long closest = s.filter(Files::isDirectory)
                    .map(p -> {
                        try { return Long.parseLong(p.getFileName().toString()); }
                        catch (NumberFormatException e) { return null; }
                    })
                    .filter(java.util.Objects::nonNull)
                    .min(java.util.Comparator.comparingLong(y -> Math.abs(y - epoch)))
                    .orElse(null);
            if (closest != null) {
                Path f = earthDir.resolve(String.valueOf(closest)).resolve("earth_" + closest + "_density.png");
                if (Files.isRegularFile(f)) {
                    return ImageIO.read(f.toFile());
                }
            }
        } catch (IOException ignored) {
            // Return null
        }
        return null;
    }

    private static double computeGlobalWindowMass(BufferedImage globalDensity, RasterBounds bounds) {
        H3RasterAggregator.RasterArgbBuffer gBuf = H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(globalDensity);
        if (gBuf == null) return 0.0;
        int gw = gBuf.width();
        int gh = gBuf.height();
        int[] px = gBuf.argb();
        double total = 0.0;
        for (int y = 0; y < gh; y++) {
            double lat = 90.0 - (y + 0.5) * 180.0 / gh;
            if (lat < bounds.minLat() || lat > bounds.maxLat()) continue;
            double area = ConservativeRasterResampler.sphericalPixelAreaKm2(y, gw, gh);
            int rowOff = y * gw;
            double rowSum = 0.0;
            for (int x = 0; x < gw; x++) {
                double lon = -180.0 + (x + 0.5) * 360.0 / gw;
                if (bounds.contains(lat, lon)) {
                    rowSum += H3RasterBinningCoordinator.argbToDensityKm2(px[rowOff + x]);
                }
            }
            total += rowSum * area;
        }
        return total;
    }

    /**
     * Lambeck et al. (2014, PNAS) piecewise-linear eustatic sea-level curve (meters relative to present).
     */
    static double computeEustaticSeaLevelOffsetMeters(long year) {
        if (year >= -6000L) return 0.0;
        double[][] anchors = {
                {-100000.0, -35.0},
                {-65000.0,  -85.0},
                {-50000.0,  -75.0},
                {-30000.0,  -95.0},
                {-25000.0, -115.0},
                {-20000.0, -125.0},
                {-15000.0,  -95.0},
                {-10000.0,  -40.0},
                {-8000.0,   -15.0},
                {-6000.0,     0.0}
        };
        if (year <= anchors[0][0]) return anchors[0][1];
        for (int i = 0; i < anchors.length - 1; i++) {
            if (year >= anchors[i][0] && year <= anchors[i + 1][0]) {
                double t = (year - anchors[i][0]) / (anchors[i + 1][0] - anchors[i][0]);
                return anchors[i][1] + t * (anchors[i + 1][1] - anchors[i][1]);
            }
        }
        return 0.0;
    }

    private static void writePngAndWorldFile(
            Path epochDir, String regionKey, long epoch, String layer, BufferedImage img, RasterBounds bounds) throws IOException {
        Path pngPath = epochDir.resolve(regionKey + "_" + epoch + "_" + layer + ".png");
        ImageIO.write(img, "png", pngPath.toFile());
        bounds.writeWorldFile(pngPath, img.getWidth(), img.getHeight());
    }

    private static void writeRegionManifest(Path regionDir, RegionSpec spec, int w, int h) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append(String.format(Locale.US, "  \"regionKey\": \"%s\",%n", spec.regionKey()));
        sb.append(String.format(Locale.US, "  \"displayName\": \"%s\",%n", spec.displayName()));
        sb.append("  \"planet\": \"earth\",\n");
        sb.append(String.format(Locale.US, "  \"h3TargetResolution\": %d,%n", spec.h3TargetResolution()));
        sb.append(String.format(Locale.US, "  \"minLat\": %.4f,%n", spec.bounds().minLat()));
        sb.append(String.format(Locale.US, "  \"maxLat\": %.4f,%n", spec.bounds().maxLat()));
        sb.append(String.format(Locale.US, "  \"minLng\": %.4f,%n", spec.bounds().minLng()));
        sb.append(String.format(Locale.US, "  \"maxLng\": %.4f,%n", spec.bounds().maxLng()));
        sb.append(String.format(Locale.US, "  \"width\": %d,%n", w));
        sb.append(String.format(Locale.US, "  \"height\": %d,%n", h));
        sb.append(String.format(Locale.US, "  \"arcSecondsPerPixel\": %.1f,%n", spec.arcSecondsPerPixel()));
        sb.append("  \"scenarios\": [");
        for (int i = 0; i < spec.scenarios().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(spec.scenarios().get(i)).append('"');
        }
        sb.append("],\n");
        sb.append("  \"epochs\": [");
        for (int i = 0; i < spec.epochs().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(spec.epochs().get(i));
        }
        sb.append("],\n");
        sb.append("  \"layers\": [\"elevation\", \"temperature\", \"precipitation\", \"seasonality\", \"density\", \"biomes\"],\n");
        sb.append("  \"sources\": [\"NOAA ETOPO 2022 60s\", \"WorldClim v2.1 5m\", \"HYDE 3.4 5m\", \"Lambeck et al. 2014\"]\n");
        sb.append("}\n");
        Files.writeString(regionDir.resolve("region_manifest.json"), sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeRegionReadme(Path regionDir, RegionSpec spec, int w, int h) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# Regional High-Resolution Raster Suite: ").append(spec.displayName()).append("\n\n");
        sb.append("- **Region Key**: `").append(spec.regionKey()).append("`\n");
        sb.append("- **Target H3 Resolution**: Res ").append(spec.h3TargetResolution()).append("\n");
        sb.append(String.format(Locale.US, "- **Geographic Bounds (WGS84)**: Lat `[%.2f, %.2f]`, Lon `[%.2f, %.2f]`%s%n",
                spec.bounds().minLat(), spec.bounds().maxLat(), spec.bounds().minLng(), spec.bounds().maxLng(),
                spec.bounds().wrapsAntimeridian() ? " *(crosses antimeridian)*" : ""));
        sb.append(String.format(Locale.US, "- **Pixel Dimensions**: `%d x %d` (`%.0f\"` / pixel)%n", w, h, spec.arcSecondsPerPixel()));
        sb.append("- **Covered Scenarios**: ").append(String.join(", ", spec.scenarios().stream().map(s -> "`" + s + "`").toList())).append("\n");
        sb.append("- **Multi-Epoch Checkpoints**: ").append(spec.epochs()).append("\n");
        sb.append("- **Layers**: `elevation` (16-bit), `temperature` (16-bit), `precipitation` (16-bit), `seasonality` (16-bit), `density` (16-bit pycnophylactic), `biomes` (24-bit RGB), each paired with an ESRI `.pgw` world file.\n");
        sb.append("- **Provenance**: NOAA ETOPO 2022 60s, WorldClim v2.1 5m, HYDE 3.4 5m, Lambeck et al. (2014) eustatic sea-level curve.\n");
        Files.writeString(regionDir.resolve("README.md"), sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeRootReadme(Path regionsRoot, List<RegionSpec> specs) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# Ether High-Resolution Regional Windowed Rasters\n\n");
        sb.append("This directory contains arbitrary-resolution regional raster suites covering all 17 H3 Resolution 5, 6, and 7 windowed scenarios.\n");
        sb.append("Each region includes multi-epoch checkpoints (start, intermediate statistical comparison horizons, and end epochs) with pycnophylactic population conservation against the global `2048x1024` baseline.\n\n");
        sb.append("## Regional Catalog\n\n");
        sb.append("| Region Key | H3 Res | Dimensions | Pixel Size | Bounds (Lat x Lon) | Epochs | Scenarios |\n");
        sb.append("| :--- | :---: | :---: | :---: | :--- | :---: | :--- |\n");
        for (RegionSpec s : specs) {
            sb.append(String.format(Locale.US,
                    "| `%s` | %d | %dx%d | %.0f\" | `[%.1f..%.1f] x [%.1f..%.1f]` | %d | %s |%n",
                    s.regionKey(), s.h3TargetResolution(), s.width(), s.height(), s.arcSecondsPerPixel(),
                    s.bounds().minLat(), s.bounds().maxLat(), s.bounds().minLng(), s.bounds().maxLng(),
                    s.epochs().size(), String.join(", ", s.scenarios())));
        }
        sb.append("\n## Importing Custom Arbitrary-Resolution Rasters\n\n");
        sb.append("Drop any custom PNG (any pixel width/height, 8-bit or 16-bit grayscale, or 24-bit RGB) into:\n");
        sb.append("`data/maps/ether/<planet>/regions/<your_region>/<epoch>/<layer>.png`\n");
        sb.append("alongside a companion ESRI World File (`<layer>.pgw` / `.tfw` / `.wld`) or a `region_manifest.json` declaring `minLat`, `maxLat`, `minLng`, `maxLng`.\n");
        sb.append("Per-layer world files automatically override manifest bounds, so mixed resolutions across layers are natively supported.\n");
        Files.writeString(regionsRoot.resolve("README.md"), sb.toString(), StandardCharsets.UTF_8);
    }
}
