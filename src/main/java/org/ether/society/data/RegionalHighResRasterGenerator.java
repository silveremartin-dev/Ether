/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.config.EtherPaths;
import org.ether.society.data.RegionalRasterCatalogRegistry.RegionSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RegionalRasterCatalogRegistry
 * @see RegionalRasterTileRepository
 */
public final class RegionalHighResRasterGenerator {

    private static final Logger logger = LoggerFactory.getLogger(RegionalHighResRasterGenerator.class);

    private RegionalHighResRasterGenerator() {
        // Pure static generator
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
        List<RegionSpec> specs = RegionalRasterCatalogRegistry.getCanonicalRegionSpecs();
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

        RegionalRasterCatalogRegistry.writeRootReadme(regionsRoot, specs);
        RegionalRasterTileRepository.clearCache();

        logger.info("RegionalHighResRasterGenerator completed: {} regions, {} epochs generated in {} ms.",
                generatedRegions, generatedEpochs, (System.currentTimeMillis() - totalStart));
    }

    /**
     * Generates all epochs, PNG rasters, companion {@code .pgw} world files, {@code region_manifest.json},
     * and {@code README.md} for a single region specification.
     *
     * @param regionsRoot     output root directory
     * @param spec            region catalog specification
     * @param hydeNativeCache shared cache of native 5' HYDE 3.4 count grids
     * @throws IOException on I/O error
     */
    public static void generateRegion(
            Path regionsRoot, RegionSpec spec, Map<Long, float[][]> hydeNativeCache) throws IOException {
        long t0 = System.currentTimeMillis();
        int w = spec.width();
        int h = spec.height();
        RasterBounds bounds = spec.bounds();

        logger.info("Generating region '{}' ({}x{}, {} arcsec/px, {} epochs)...",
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

            generateClimateAndBiomeTiles(epochDir, spec.regionKey(), epoch, bounds, w, h, elevGrid);

            BufferedImage densityImg = generatePycnophylacticDensityTile(bounds, w, h, elevGrid, epoch, hydeNativeCache);
            writePngAndWorldFile(epochDir, spec.regionKey(), epoch, "density", densityImg, bounds);
        }

        RegionalRasterCatalogRegistry.writeRegionManifest(regionDir, spec, w, h);
        RegionalRasterCatalogRegistry.writeRegionReadme(regionDir, spec, w, h);
        logger.info("Finished region '{}' ({} epochs) in {} ms.",
                spec.regionKey(), spec.epochs().size(), (System.currentTimeMillis() - t0));
    }

    private static void generateClimateAndBiomeTiles(
            Path epochDir, String regionKey, long epoch, RasterBounds bounds, int w, int h, float[][] elevGrid) throws IOException {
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

        writePngAndWorldFile(epochDir, regionKey, epoch, "temperature", tempImg, bounds);
        writePngAndWorldFile(epochDir, regionKey, epoch, "precipitation", precipImg, bounds);
        writePngAndWorldFile(epochDir, regionKey, epoch, "seasonality", seasImg, bounds);
        writePngAndWorldFile(epochDir, regionKey, epoch, "biomes", biomeImg, bounds);
    }

    private static BufferedImage generatePycnophylacticDensityTile(
            RasterBounds bounds, int w, int h, float[][] elevGrid, long epoch, Map<Long, float[][]> hydeNativeCache) {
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
            } catch (IOException e) {
                logger.debug("Exact global density read failed for {}: {}", exact, e.getMessage());
            }
        }
        try (var s = Files.list(earthDir)) {
            Long closest = s.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.matches("^-?\\d+$"))
                    .map(Long::parseLong)
                    .min(java.util.Comparator.comparingLong(y -> Math.abs(y - epoch)))
                    .orElse(null);
            if (closest != null) {
                Path f = earthDir.resolve(String.valueOf(closest)).resolve("earth_" + closest + "_density.png");
                if (Files.isRegularFile(f)) {
                    return ImageIO.read(f.toFile());
                }
            }
        } catch (IOException e) {
            logger.debug("Fallback global density directory scan failed: {}", e.getMessage());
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

    static double computeEustaticSeaLevelOffsetMeters(long year) {
        if (year >= -6000L) return 0.0;
        double[][] anchors = {
                {-100000.0, -35.0}, {-65000.0, -85.0}, {-50000.0, -75.0}, {-30000.0, -95.0},
                {-25000.0, -115.0}, {-20000.0, -125.0}, {-15000.0, -95.0}, {-10000.0, -40.0},
                {-8000.0, -15.0}, {-6000.0, 0.0}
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
}
