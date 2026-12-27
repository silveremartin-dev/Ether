/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.config.EtherPaths;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.data.ConservativeRasterResampler;
import org.ether.society.data.H3RasterAggregator;
import org.ether.society.data.H3RasterBinningCoordinator;
import org.ether.society.data.Hyde34GridReader;
import org.ether.society.data.Hyde34LandUseReader;
import org.ether.society.data.RasterBounds;
import org.ether.society.data.RegionalRasterTileRepository;
import org.ether.society.model.PhysicalConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Extracts regional empirical ground-truth trajectories inside windowed geographic bounds
 * {@code [minLat, maxLat, minLng, maxLng]} directly from Ether's pre-generated 16-bit planetary
 * rasters ({@code data/maps/ether/earth/<year>/earth_<year>_*.png}), falling back to raw HYDE 3.4
 * archives only when pre-generated epoch rasters are absent on disk.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see H3RasterAggregator
 * @see GroundTruthAuditGenerator
 */
public final class RegionalRasterBenchmarkExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(RegionalRasterBenchmarkExtractor.class);

    private static final int[] HYDE_ANCHOR_EPOCHS = {
            -10000, -5000, -3000, -1000, 0, 500, 1000, 1500, 1700, 1800, 1900, 1950, 2000, 2020
    };

    private static final int SEA_LEVEL_U16 = 31_326;

    private static volatile NavigableSet<Integer> cachedEarthEpochs;

    private record RegionalRasterRatios(
            double popFraction, double urbanRatio, double ecoRatio,
            double windowEcoMean, double globalEcoMean, double techRatio, double instRatio) {}

    private static final Map<String, RegionalRasterRatios> EPOCH_RATIO_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, RegionalRasterRatios> eldest) {
                    return size() > 128;
                }
            });

    private static final Map<String, Map<Integer, Double>> WINDOW_SERIES_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Map<Integer, Double>> eldest) {
                    return size() > 256;
                }
            });

    private RegionalRasterBenchmarkExtractor() {
        // Pure static helper
    }

    /**
     * Parses serialized regional window bounds from {@link SimulationRunRecord#getParameterMatrix()}.
     * @param run simulation run record
     * @return {@code double[]{minLat, maxLat, minLng, maxLng}} if windowed regional bounds exist, else {@code null}
     */
    public static double[] parseWindowBounds(SimulationRunRecord run) {
        if (run == null || run.getParameterMatrix() == null) return null;
        String raw = run.getParameterMatrix().get("Window Bounds");
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.replace("[", "").replace("]", "").trim().split(",");
        if (parts.length != 4) return null;
        try {
            double minLat = Double.parseDouble(parts[0].trim()), maxLat = Double.parseDouble(parts[1].trim());
            double minLng = Double.parseDouble(parts[2].trim()), maxLng = Double.parseDouble(parts[3].trim());
            if (minLat >= maxLat || minLng >= maxLng) return null;
            if (minLat <= -89.9 && maxLat >= 89.9 && minLng <= -179.9 && maxLng >= 179.9) return null;
            return new double[]{minLat, maxLat, minLng, maxLng};
        } catch (NumberFormatException ex) {
            LOGGER.debug("Unparseable Window Bounds '{}': {}", raw, ex.getMessage());
            return null;
        }
    }

    /**
     * Indicates whether the canonical benchmark variable can be regionally isolated from pre-generated
     * 2D epoch rasters ({@code density}, {@code ecological}, {@code technology}, {@code institutional}).
     *
     * @param benchKey canonical benchmark key
     * @return {@code true} if regional raster ground-truth extraction is supported
     */
    public static boolean supportsRegionalRaster(String benchKey) {
        if (benchKey == null || isUnrasteredExtensiveGlobalMetric(benchKey)) return false;
        return switch (benchKey) {
            case "worldPopulation", "population",
                 "deforestationRate", "forestCoverRemainingPct", "soilErosionRate", "megafaunaIndex",
                 "urbanizationRate", "literacyRate", "metalSmeltingPerCapita", "informationSpeed",
                 "agriculturalEroei", "realUnskilledWage", "lifeExpectancyAtBirth",
                 "giniInequality", "eliteOverproductionIndex", "politicalStressIndex",
                 "sociopoliticalInstability", "asabiyyahSocialCohesion", "currencyDebasement" -> true;
            default -> false;
        };
    }

    /**
     * Indicates whether a global/planetary benchmark indicator represents a planetary-system aggregate
     * that cannot be evaluated on an isolated regional window.
     *
     * @param benchKey canonical benchmark key
     * @return {@code true} if planetary-scalar comparison is inapplicable in a regional window
     */
    public static boolean isUnrasteredExtensiveGlobalMetric(String benchKey) {
        if (benchKey == null) return false;
        return switch (benchKey) {
            case "grossWorldProduct", "primaryEnergy", "globalTradeVolume",
                 "shippingFreightCostIndex", "fossilSharePrimaryEnergy",
                 "sovereignDebtBurden", "zeroContainmentScore" -> true;
            default -> false;
        };
    }

    /**
     * Indicates whether a benchmark metric has an authoritative regional 2D ground-truth raster
     * ({@code worldPopulation}) or is a globally uniform planetary/astronomical observable
     * ({@code co2Concentration}, {@code temperatureAnomaly}, {@code milankovitchInsolation})
     * suitable for inclusion in a regional window's headline MAPE without {@code LIM-05} global-average bias.
     *
     * @param benchKey canonical benchmark key
     * @return {@code true} if directly comparable in a regional window
     */
    public static boolean isDirectlyComparableInRegionalWindow(String benchKey) {
        if (benchKey == null) return false;
        return switch (benchKey) {
            case "worldPopulation", "population",
                 "co2Concentration", "temperatureAnomaly", "milankovitchInsolation" -> true;
            default -> false;
        };
    }

    /** Sums conserved regional population inside {@code [minLat, maxLat, minLng, maxLng]} from a count raster. */
    public static double sumConservedRegion(float[][] counts,
                                            double minLat, double maxLat,
                                            double minLng, double maxLng) {
        if (counts == null || counts.length == 0 || counts[0].length == 0) return Double.NaN;
        int h = counts.length, w = counts[0].length;
        int yMin = Math.clamp((int) Math.floor(((90.0 - maxLat) / 180.0) * h), 0, h - 1);
        int yMax = Math.clamp((int) Math.floor(((90.0 - minLat) / 180.0) * h), 0, h - 1);
        int xMin = Math.clamp((int) Math.floor(((minLng + 180.0) / 360.0) * w), 0, w - 1);
        int xMax = Math.clamp((int) Math.floor(((maxLng + 180.0) / 360.0) * w), 0, w - 1);
        double sum = 0.0;
        for (int y = yMin; y <= yMax; y++) {
            float[] row = counts[y];
            for (int x = xMin; x <= xMax; x++) {
                float v = row[x];
                if (v > 0.0f && Float.isFinite(v)) sum += v;
            }
        }
        return sum;
    }

    /**
     * Computes remaining climax forest retention (%) inside the spatial window from HYDE 3.4 land-use grids.
     */
    public static double computeRegionalForestRetentionPct(Hyde34LandUseReader.LandUseFields lu,
                                                           double minLat, double maxLat,
                                                           double minLng, double maxLng) {
        if (lu == null) return 99.0;
        int h = Hyde34LandUseReader.ETHER_HEIGHT, w = Hyde34LandUseReader.ETHER_WIDTH;
        int yMin = Math.clamp((int) Math.floor(((90.0 - maxLat) / 180.0) * h), 0, h - 1);
        int yMax = Math.clamp((int) Math.floor(((90.0 - minLat) / 180.0) * h), 0, h - 1);
        int xMin = Math.clamp((int) Math.floor(((minLng + 180.0) / 360.0) * w), 0, w - 1);
        int xMax = Math.clamp((int) Math.floor(((maxLng + 180.0) / 360.0) * w), 0, w - 1);
        double clearedAreaKm2 = 0.0, totalWindowAreaKm2 = 0.0;
        for (int y = yMin; y <= yMax; y++) {
            double pxArea = ConservativeRasterResampler.sphericalPixelAreaKm2(y, w, h);
            float[] crop = lu.croplandFrac()[y], past = lu.pastureFrac()[y], urb = lu.urbanFrac()[y];
            for (int x = xMin; x <= xMax; x++) {
                clearedAreaKm2 += Math.clamp(crop[x] + 0.5 * past[x] + urb[x], 0.0, 1.0) * pxArea;
                totalWindowAreaKm2 += pxArea;
            }
        }
        return totalWindowAreaKm2 <= 0.0 ? 99.0
                : Math.clamp(100.0 * (1.0 - (clearedAreaKm2 / totalWindowAreaKm2)), 10.0, 99.5);
    }

    /**
     * Extracts and interpolates a regional empirical benchmark series across {@code sampleYears}
     * by isolating {@code windowBounds} on the bracketing pre-generated {@code data/maps/ether/earth/<year>/} rasters.
     */
    public static Map<Integer, Double> extractRegionalSeries(String benchKey,
                                                             double[] windowBounds,
                                                             Collection<Integer> sampleYears) {
        if (benchKey == null || windowBounds == null || windowBounds.length != 4
                || sampleYears == null || sampleYears.isEmpty() || !supportsRegionalRaster(benchKey)) {
            return Collections.emptyMap();
        }
        List<Integer> yrs = sampleYears.stream().sorted().toList();
        int minYr = yrs.get(0), maxYr = yrs.get(yrs.size() - 1);
        double minLat = windowBounds[0], maxLat = windowBounds[1], minLng = windowBounds[2], maxLng = windowBounds[3];
        String seriesCacheKey = String.format(Locale.ROOT, "%s|%d..%d|%.3f,%.3f,%.3f,%.3f",
                benchKey, minYr, maxYr, minLat, maxLat, minLng, maxLng);
        Map<Integer, Double> cached = WINDOW_SERIES_CACHE.get(seriesCacheKey);
        if (cached != null) return cached;

        NavigableMap<Integer, Double> anchors = new TreeMap<>();
        if ("worldPopulation".equals(benchKey) || "population".equals(benchKey)) {
            extractHighResRegionalPopulationAnchors(benchKey, minLat, maxLat, minLng, maxLng, anchors);
        }
        if (anchors.isEmpty()) {
            NavigableSet<Integer> precomputedEpochs = resolvePrecomputedEarthEpochs();
            if (!precomputedEpochs.isEmpty()) {
                int startAnchor = precomputedEpochs.floor(minYr) != null ? precomputedEpochs.floor(minYr) : precomputedEpochs.first();
                int endAnchor = precomputedEpochs.ceiling(maxYr) != null ? precomputedEpochs.ceiling(maxYr) : precomputedEpochs.last();
                for (int ep : precomputedEpochs.subSet(startAnchor, true, endAnchor, true)) {
                    RegionalRasterRatios ratios = computeOrGetEpochRatios(ep, minLat, maxLat, minLng, maxLng);
                    if (ratios != null) {
                        double val = evaluateRegionalObservableAtEpoch(benchKey, ep, ratios);
                        if (Double.isFinite(val)) anchors.put(ep, val);
                    }
                }
            }
        }
        if (anchors.isEmpty()) {
            anchors.putAll(extractLegacyHydeFallback(benchKey, minLat, maxLat, minLng, maxLng));
        }
        if (anchors.isEmpty()) return Collections.emptyMap();

        Map<Integer, Double> interpolated = new LinkedHashMap<>();
        for (int yr : yrs) {
            Map.Entry<Integer, Double> floor = anchors.floorEntry(yr);
            Map.Entry<Integer, Double> ceil = anchors.ceilingEntry(yr);
            if (floor == null && ceil != null) interpolated.put(yr, ceil.getValue());
            else if (ceil == null && floor != null) interpolated.put(yr, floor.getValue());
            else if (floor != null) {
                if (floor.getKey().equals(ceil.getKey())) interpolated.put(yr, floor.getValue());
                else {
                    double t = (double) (yr - floor.getKey()) / (double) (ceil.getKey() - floor.getKey());
                    interpolated.put(yr, floor.getValue() + t * (ceil.getValue() - floor.getValue()));
                }
            }
        }
        Map<Integer, Double> result = Collections.unmodifiableMap(interpolated);
        WINDOW_SERIES_CACHE.put(seriesCacheKey, result);
        return result;
    }

    private static double evaluateRegionalObservableAtEpoch(String benchKey, int epochYear, RegionalRasterRatios r) {
        String lookupKey = "population".equals(benchKey) ? "worldPopulation"
                : ("forestCoverRemainingPct".equals(benchKey) ? "deforestationRate" : benchKey);
        double globalVal = HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                lookupKey, (double) epochYear, HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC);
        if (Double.isNaN(globalVal)) return Double.NaN;
        return switch (benchKey) {
            case "worldPopulation" -> globalVal * r.popFraction();
            case "population" -> (globalVal * 1_000_000.0) * r.popFraction();
            case "urbanizationRate" -> Math.clamp(globalVal * r.urbanRatio(), 0.0, 99.5);
            case "deforestationRate", "forestCoverRemainingPct" ->
                    Math.clamp(100.0 - (100.0 - globalVal) * r.ecoRatio(), 5.0, 100.0);
            case "soilErosionRate" -> Math.clamp(globalVal * r.ecoRatio(), 0.0, 75.0);
            case "megafaunaIndex" -> Math.clamp(
                    globalVal * ((1.0 - r.windowEcoMean()) / Math.max(0.05, 1.0 - r.globalEcoMean())), 0.0, 100.0);
            case "literacyRate" -> Math.clamp(globalVal * Math.pow(r.techRatio(), 1.35), 0.0, 99.5);
            case "metalSmeltingPerCapita", "informationSpeed", "agriculturalEroei", "realUnskilledWage" ->
                    globalVal * r.techRatio();
            case "lifeExpectancyAtBirth" ->
                    Math.clamp(20.0 + (globalVal - 20.0) * Math.sqrt(Math.max(0.25, r.techRatio())), 18.0, 85.0);
            case "giniInequality" -> Math.clamp(globalVal * Math.pow(r.instRatio(), 0.5), 0.15, 0.85);
            case "inequalityExtractionRatio" -> Math.clamp(globalVal * Math.pow(r.instRatio(), 0.35), 0.0, 100.0);
            case "eliteWealthMultiple" -> Math.max(1.0, globalVal * r.popFraction() * r.instRatio());
            case "eliteOverproductionIndex", "politicalStressIndex", "sociopoliticalInstability" ->
                    globalVal * r.instRatio();
            case "asabiyyahSocialCohesion" ->
                    Math.clamp(globalVal * (2.0 - Math.clamp(r.instRatio(), 0.5, 1.5)), 0.0, 1.0);
            case "currencyDebasement" -> globalVal;
            default -> globalVal;
        };
    }

    private static RegionalRasterRatios computeOrGetEpochRatios(
            int epochYear, double minLat, double maxLat, double minLng, double maxLng) {
        String key = String.format(Locale.ROOT, "%d|%.3f,%.3f,%.3f,%.3f",
                epochYear, minLat, maxLat, minLng, maxLng);
        RegionalRasterRatios cached = EPOCH_RATIO_CACHE.get(key);
        if (cached != null) return cached;

        Path epDir = resolveEarthRootDir().resolve(String.valueOf(epochYear));
        File densFile = epDir.resolve("earth_" + epochYear + "_density.png").toFile();
        if (!densFile.exists()) return null;

        try {
            BufferedImage densImg = ImageIO.read(densFile);
            H3RasterAggregator.RasterArgbBuffer densBuf = H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(densImg);
            if (densBuf == null) return null;

            BufferedImage ecoImg = readOptionalPng(epDir.resolve("earth_" + epochYear + "_ecological.png"));
            BufferedImage techImg = readOptionalPng(epDir.resolve("earth_" + epochYear + "_technology.png"));
            BufferedImage instImg = readOptionalPng(epDir.resolve("earth_" + epochYear + "_institutional.png"));
            BufferedImage elevImg = readOptionalPng(epDir.resolve("earth_" + epochYear + "_elevation.png"));
            var ecoBuf = ecoImg != null ? H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(ecoImg) : null;
            var techBuf = techImg != null ? H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(techImg) : null;
            var instBuf = instImg != null ? H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(instImg) : null;
            var elevBuf = elevImg != null ? H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(elevImg) : null;
            int[] ecoPx = ecoBuf != null ? ecoBuf.argb() : null, techPx = techBuf != null ? techBuf.argb() : null;
            int[] instPx = instBuf != null ? instBuf.argb() : null, elevPx = elevBuf != null ? elevBuf.argb() : null;
            int ecoW = ecoBuf != null ? ecoBuf.width() : 0, ecoH = ecoBuf != null ? ecoBuf.height() : 0;
            int techW = techBuf != null ? techBuf.width() : 0, techH = techBuf != null ? techBuf.height() : 0;
            int instW = instBuf != null ? instBuf.width() : 0, instH = instBuf != null ? instBuf.height() : 0;
            int elevW = elevBuf != null ? elevBuf.width() : 0, elevH = elevBuf != null ? elevBuf.height() : 0;

            int w = densBuf.width(), h = densBuf.height();
            int[] densPx = densBuf.argb();
            int yMin = Math.clamp((int) Math.floor(((90.0 - maxLat) / 180.0) * h), 0, h - 1);
            int yMax = Math.clamp((int) Math.floor(((90.0 - minLat) / 180.0) * h), 0, h - 1);
            int xMin = Math.clamp((int) Math.floor(((minLng + 180.0) / 360.0) * w), 0, w - 1);
            int xMax = Math.clamp((int) Math.floor(((maxLng + 180.0) / 360.0) * w), 0, w - 1);

            double gPopW = 0.0, wPopW = 0.0, gUrbW = 0.0, wUrbW = 0.0;
            double gLandA = 0.0, wLandA = 0.0, gEcoW = 0.0, wEcoW = 0.0;
            double gTechW = 0.0, wTechW = 0.0, gInstW = 0.0, wInstW = 0.0;

            for (int y = 0; y < h; y++) {
                double pxArea = ConservativeRasterResampler.sphericalPixelAreaKm2(y, w, h);
                boolean inY = (y >= yMin && y <= yMax);
                int rowOff = y * w;
                int elevRow = y * elevW, ecoRow = y * ecoW, techRow = y * techW, instRow = y * instW;
                for (int x = 0; x < w; x++) {
                    boolean inWin = inY && (x >= xMin && x <= xMax);
                    double rho = H3RasterBinningCoordinator.argbToDensityKm2(densPx[rowOff + x]);
                    boolean isLand = rho > 0.0;
                    if (!isLand && elevPx != null && x < elevW && y < elevH) {
                        int ev = elevPx[elevRow + x];
                        int u16 = ((ev & H3RasterBinningCoordinator.SENTINEL_MASK) == H3RasterBinningCoordinator.USHORT_GRAY_SENTINEL)
                                ? (ev & 0xFFFF) : (((ev >> 16) & 0xFF) * 257);
                        isLand = u16 >= SEA_LEVEL_U16;
                    }
                    if (isLand && ecoPx != null && x < ecoW && y < ecoH) {
                        double sEco = H3RasterBinningCoordinator.argbToRedOrGrayNorm(ecoPx[ecoRow + x]);
                        gLandA += pxArea;
                        gEcoW += sEco * pxArea;
                        if (inWin) {
                            wLandA += pxArea;
                            wEcoW += sEco * pxArea;
                        }
                    }
                    if (rho <= 0.0) continue;
                    double pw = rho * pxArea;
                    double urbFrac = SmoothMath.sigmoid(rho, 150.0, 45.0);
                    double sTech = (techPx != null && x < techW && y < techH)
                            ? H3RasterBinningCoordinator.argbToRedOrGrayNorm(techPx[techRow + x]) : 0.5;
                    double sInst = (instPx != null && x < instW && y < instH)
                            ? H3RasterBinningCoordinator.argbToRedOrGrayNorm(instPx[instRow + x]) : 0.5;
                    gPopW += pw;
                    gUrbW += pw * urbFrac;
                    gTechW += pw * sTech;
                    gInstW += pw * sInst;
                    if (inWin) {
                        wPopW += pw;
                        wUrbW += pw * urbFrac;
                        wTechW += pw * sTech;
                        wInstW += pw * sInst;
                    }
                }
            }
            if (gPopW <= 0.0) return null;
            double gUrbShare = gUrbW / gPopW, wUrbShare = wPopW > 0.0 ? (wUrbW / wPopW) : gUrbShare;
            double gEcoMean = gLandA > 0.0 ? (gEcoW / gLandA) : 0.15, wEcoMean = wLandA > 0.0 ? (wEcoW / wLandA) : gEcoMean;
            double gTechMean = gTechW / gPopW, wTechMean = wPopW > 0.0 ? (wTechW / wPopW) : gTechMean;
            double gInstMean = gInstW / gPopW, wInstMean = wPopW > 0.0 ? (wInstW / wPopW) : gInstMean;

            RegionalRasterRatios out = new RegionalRasterRatios(
                    wPopW / gPopW,
                    gUrbShare > 1e-5 ? (wUrbShare / gUrbShare) : 1.0,
                    gEcoMean > 1e-5 ? (wEcoMean / gEcoMean) : 1.0,
                    wEcoMean, gEcoMean,
                    gTechMean > 1e-5 ? (wTechMean / gTechMean) : 1.0,
                    gInstMean > 1e-5 ? (wInstMean / gInstMean) : 1.0);
            EPOCH_RATIO_CACHE.put(key, out);
            return out;
        } catch (IOException ex) {
            LOGGER.debug("Failed reading precomputed rasters for epoch {}: {}", epochYear, ex.getMessage());
            return null;
        }
    }

    private static void extractHighResRegionalPopulationAnchors(
            String benchKey, double minLat, double maxLat, double minLng, double maxLng,
            NavigableMap<Integer, Double> outAnchors) {
        Path root = RegionalRasterTileRepository.resolveRegionsRoot("earth");
        List<RegionalRasterTileRepository.RegionDescriptor> covering =
                RegionalRasterTileRepository.findCoveringRegions(root, null, minLat, maxLat, minLng, maxLng);
        if (covering.isEmpty()) return;
        for (long ep : covering.get(0).epochs()) {
            var raster = RegionalRasterTileRepository.loadRegionalLayer(root, null, minLat, maxLat, minLng, maxLng, ep, "density");
            if (raster == null || raster.image() == null) continue;
            double headcount = integrateBoundedDensityHeadcount(raster, minLat, maxLat, minLng, maxLng);
            if (Double.isFinite(headcount) && headcount > 0.0) {
                outAnchors.put((int) ep, "worldPopulation".equals(benchKey) ? (headcount / 1_000_000.0) : headcount);
            }
        }
    }

    private static double integrateBoundedDensityHeadcount(
            RegionalRasterTileRepository.BoundedRaster raster,
            double minLat, double maxLat, double minLng, double maxLng) {
        var buf = raster.toArgbBuffer();
        if (buf == null || buf.width() <= 0 || buf.height() <= 0) return Double.NaN;
        RasterBounds b = raster.bounds();
        int w = buf.width(), h = buf.height();
        int[] px = buf.argb();
        double dLat = b.latSpan() / h, dLngRad = Math.toRadians(b.lngSpan() / w);
        double r2 = PhysicalConstants.EARTH_RADIUS_KM * PhysicalConstants.EARTH_RADIUS_KM;
        int yMin = Math.clamp((int) Math.floor(((b.maxLat() - maxLat) / b.latSpan()) * h), 0, h - 1);
        int yMax = Math.clamp((int) Math.floor(((b.maxLat() - minLat) / b.latSpan()) * h), 0, h - 1);
        int xMin = Math.clamp((int) Math.floor(((minLng - b.minLng()) / b.lngSpan()) * w), 0, w - 1);
        int xMax = Math.clamp((int) Math.floor(((maxLng - b.minLng()) / b.lngSpan()) * w), 0, w - 1);
        double sum = 0.0;
        for (int y = yMin; y <= yMax; y++) {
            double pxAreaKm2 = r2 * dLngRad * Math.abs(Math.sin(Math.toRadians(b.maxLat() - y * dLat))
                    - Math.sin(Math.toRadians(b.maxLat() - (y + 1) * dLat)));
            for (int x = xMin, rowOff = y * w; x <= xMax; x++) {
                double rho = H3RasterBinningCoordinator.argbToDensityKm2(px[rowOff + x]);
                if (rho > 0.0 && Double.isFinite(rho)) sum += rho * pxAreaKm2;
            }
        }
        return sum;
    }

    private static BufferedImage readOptionalPng(Path path) {
        if (path == null || !Files.exists(path)) return null;
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException ex) {
            LOGGER.debug("Optional raster unreadable at {}: {}", path, ex.getMessage());
            return null;
        }
    }

    private static Path resolveEarthRootDir() {
        Path p = EtherPaths.getEarthDir();
        if (Files.isDirectory(p)) return p;
        Path fallback = Paths.get("data", "maps", "ether", "earth");
        return Files.isDirectory(fallback) ? fallback : p;
    }

    private static NavigableSet<Integer> resolvePrecomputedEarthEpochs() {
        NavigableSet<Integer> current = cachedEarthEpochs;
        if (current != null) return current;
        NavigableSet<Integer> found = new TreeSet<>();
        File dir = resolveEarthRootDir().toFile();
        File[] children = dir.exists() ? dir.listFiles(File::isDirectory) : null;
        if (children != null) {
            for (File c : children) {
                String name = c.getName();
                if (!name.matches("-?\\d+")) continue;
                int yr = Integer.parseInt(name);
                if (new File(c, "earth_" + yr + "_density.png").exists()) found.add(yr);
            }
        }
        cachedEarthEpochs = Collections.unmodifiableNavigableSet(found);
        return cachedEarthEpochs;
    }

    private static NavigableMap<Integer, Double> extractLegacyHydeFallback(
            String benchKey, double minLat, double maxLat, double minLng, double maxLng) {
        NavigableMap<Integer, Double> built = new TreeMap<>();
        if ("worldPopulation".equals(benchKey) || "population".equals(benchKey)) {
            for (int epoch : HYDE_ANCHOR_EPOCHS) {
                float[][] counts = Hyde34GridReader.readConservedPopulationCountsIfPresent(epoch);
                if (counts != null) {
                    double headcount = sumConservedRegion(counts, minLat, maxLat, minLng, maxLng);
                    if (Double.isFinite(headcount) && headcount >= 0.0) {
                        built.put(epoch, "worldPopulation".equals(benchKey) ? (headcount / 1_000_000.0) : headcount);
                    }
                }
            }
        } else if ("deforestationRate".equals(benchKey) || "forestCoverRemainingPct".equals(benchKey)) {
            for (int epoch : HYDE_ANCHOR_EPOCHS) {
                Hyde34LandUseReader.LandUseFields lu = Hyde34LandUseReader.loadForYear(epoch);
                if (lu != null) built.put(epoch, computeRegionalForestRetentionPct(lu, minLat, maxLat, minLng, maxLng));
            }
        }
        return built;
    }
}
