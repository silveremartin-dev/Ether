/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.data.ResourceDepositMapReader;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Discrete H3 Cellular Map Comparison Engine.
 * Evaluates spatial fidelity directly on discrete H3 hexagonal meshes without introducing
 * equirectangular rasterization discretization error.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class CellularMapComparisonMetrics {

    private CellularMapComparisonMetrics() {
        // Utility class
    }

    /**
     * Compares an H3 discrete cellular mesh directly against an authentic empirical ground-truth raster
     * by evaluating density at cell centroids without introducing equirectangular rasterization discretization error.
     *
     * @param cells list of simulation cells with spatial coordinates and population/density values
     * @param groundTruthRaster authentic empirical reference raster (HYDE 3.4 / WorldClim)
     * @param minLat minimum latitude (-90 to 90)
     * @param maxLat maximum latitude (-90 to 90)
     * @param minLng minimum longitude (-180 to 180)
     * @param maxLng maximum longitude (-180 to 180)
     * @param windowed whether the evaluation is restricted to a regional bounding box
     * @return quantitative comparison result over the cellular domain
     */
    public static MapComparisonResult compareCellsToRaster(
            List<H3Cell> cells, BufferedImage groundTruthRaster,
            double minLat, double maxLat, double minLng, double maxLng, boolean windowed) {
        return compareCellsToRaster(
                cells, groundTruthRaster,
                org.ether.society.data.RegionalRasterTileRepository.RasterBounds.GLOBAL,
                minLat, maxLat, minLng, maxLng, windowed);
    }

    /**
     * Compares an H3 discrete cellular mesh directly against an empirical ground-truth raster
     * with explicit geographic {@link org.ether.society.data.RegionalRasterTileRepository.RasterBounds}
     * (supporting both global and high-resolution regional tiles, including antimeridian-crossing windows).
     *
     * @param cells             list of simulation cells with spatial coordinates and population/density values
     * @param groundTruthRaster authentic empirical reference raster
     * @param rasterBounds      geographic bounds of {@code groundTruthRaster}
     * @param minLat            minimum evaluation latitude
     * @param maxLat            maximum evaluation latitude
     * @param minLng            minimum evaluation longitude
     * @param maxLng            maximum evaluation longitude
     * @param windowed          whether evaluation is restricted to the regional bounding box
     * @return quantitative comparison result over the cellular domain
     */
    public static MapComparisonResult compareCellsToRaster(
            List<H3Cell> cells, BufferedImage groundTruthRaster,
            org.ether.society.data.RegionalRasterTileRepository.RasterBounds rasterBounds,
            double minLat, double maxLat, double minLng, double maxLng, boolean windowed) {
        if (cells == null || cells.isEmpty() || groundTruthRaster == null) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "Empty inputs");
        }

        org.ether.society.data.RegionalRasterTileRepository.RasterBounds effectiveBounds =
                rasterBounds != null ? rasterBounds : org.ether.society.data.RegionalRasterTileRepository.RasterBounds.GLOBAL;
        org.ether.society.data.RegionalRasterTileRepository.RasterBounds evalWindow =
                windowed ? new org.ether.society.data.RegionalRasterTileRepository.RasterBounds(minLat, maxLat, minLng, maxLng) : null;

        int n = cells.size();
        double[] gridA = new double[n];
        double[] gridB = new double[n];
        int validCount = 0;
        double sumSqErr = 0.0;
        double maxDelta = 0.0;
        double maxDeltaLng = 0.0;
        double maxDeltaLat = 0.0;
        int matchCount = 0;
        int unionCount = 0;

        boolean isPhysical16Bit = groundTruthRaster.getType() == BufferedImage.TYPE_USHORT_GRAY
                || (groundTruthRaster.getRaster().getNumBands() == 1
                && groundTruthRaster.getSampleModel().getSampleSize(0) == 16);

        double[] obsMeans = isPhysical16Bit
                ? org.ether.society.data.H3RasterAggregator.aggregateDensityMeans(groundTruthRaster, effectiveBounds, cells)
                : org.ether.society.data.H3RasterAggregator.aggregateNormalizedScalarMeans(groundTruthRaster, effectiveBounds, cells);
        double maxSimLog = 0.1;
        double maxObsLog = 0.1;
        double maxObsVal = 0.0;
        for (int idx = 0; idx < n; idx++) {
            H3Cell c = cells.get(idx);
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            double lat = c.getLatitude();
            double lng = c.getLongitude();
            if (evalWindow != null && !evalWindow.contains(lat, lng)) continue;
            long pop = c.getPopulationOr(0);
            double area = Math.max(1.0, c.getCellAreaKm2());
            double simLog = Math.log10(1.0 + ((double) pop / area));
            if (simLog > maxSimLog) maxSimLog = simLog;
            if (obsMeans[idx] > maxObsVal) {
                maxObsVal = obsMeans[idx];
            }
            if (isPhysical16Bit) {
                double obsLog = Math.log10(1.0 + Math.max(0.0, obsMeans[idx]));
                if (obsLog > maxObsLog) maxObsLog = obsLog;
            }
        }
        if (maxObsVal <= 1.0e-9) {
            maxObsVal = 1.0;
        }
        double sharedMaxLog = Math.max(maxSimLog, maxObsLog);

        for (int idx = 0; idx < n; idx++) {
            H3Cell c = cells.get(idx);
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            double lat = c.getLatitude();
            double lng = c.getLongitude();
            if (evalWindow != null && !evalWindow.contains(lat, lng)) continue;

            long pop = c.getPopulationOr(0);
            double area = Math.max(1.0, c.getCellAreaKm2());
            double simDensity = (double) pop / area;
            double obsVal = Math.max(0.0, obsMeans[idx]);

            double simNorm;
            double obsNorm;
            boolean obsActive;
            if (isPhysical16Bit) {
                // Both simulated and decoded ground-truth densities are in identical SI units (inh/km^2):
                // project through the exact same shared logarithmic transfer onto [0, 255] (zero pedestal bias).
                simNorm = Math.clamp(Math.log10(1.0 + simDensity) / sharedMaxLog * 255.0, 0.0, 255.0);
                obsNorm = Math.clamp(Math.log10(1.0 + obsVal) / sharedMaxLog * 255.0, 0.0, 255.0);
                obsActive = (obsVal >= 0.01);
            } else {
                simNorm = Math.clamp(Math.log10(1.0 + simDensity) / maxSimLog * 255.0, 0.0, 255.0);
                obsNorm = Math.clamp((obsVal / maxObsVal) * 255.0, 0.0, 255.0);
                obsActive = (obsVal > 0.005);
            }

            boolean simActive = (pop > 0 && simDensity >= 0.01);

            if (simActive || obsActive) {
                unionCount++;
                if (simActive && obsActive) {
                    matchCount++;
                }
            }

            gridA[validCount] = simNorm;
            gridB[validCount] = obsNorm;

            double diff = Math.abs(simNorm - obsNorm);
            sumSqErr += diff * diff;
            if (diff > maxDelta) {
                maxDelta = diff;
                maxDeltaLng = lng;
                maxDeltaLat = lat;
            }
            validCount++;
        }

        if (validCount == 0) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "No valid cells in domain");
        }

        return computeGridMetrics(gridA, gridB, validCount, sumSqErr, matchCount, unionCount,
                -1.0, -1.0, maxDelta, maxDeltaLng, maxDeltaLat,
                "HIGH CARTOGRAPHIC FIDELITY - Direct cellular mesh accurately aligns with empirical ground truth.",
                "MODERATE CELLULAR FIDELITY - General regional structure aligned, localized demographic gradients exist.",
                "HIGH DIVERGENCE - Significant spatial distortion detected.");
    }

    /**
     * Directly compares two H3 cellular meshes (e.g. Scenario A vs Scenario B) across physical channels,
     * computing direct Pearson spatial correlation, ecumene overlap (Dice/Jaccard), SSIM, and RMSE
     * without any intermediate 2D equirectangular rasterization.
     *
     * @param cellsA list of H3 cells for scenario A
     * @param cellsB list of H3 cells for scenario B
     * @param channelKey target physical channel name (e.g. "density", "temperature", "aquifer")
     * @return quantitative comparison result over the cellular mesh domain
     */
    public static MapComparisonResult compareCellsToCells(
            List<H3Cell> cellsA,
            List<H3Cell> cellsB,
            String channelKey) {
        if (cellsA == null || cellsA.isEmpty() || cellsB == null || cellsB.isEmpty()) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "Empty cellular inputs");
        }

        String chLower = channelKey != null ? channelKey.toLowerCase(Locale.ROOT) : "";
        org.ether.society.h3.H3Service h3 = org.ether.society.h3.H3Service.getInstance();
        int resA = detectMeshResolution(cellsA, h3);
        int resB = detectMeshResolution(cellsB, h3);
        int commonRes = (resA >= 0 && resB >= 0) ? Math.min(resA, resB) : -1;

        double sharedMin = Double.POSITIVE_INFINITY, sharedMax = Double.NEGATIVE_INFINITY;
        double[] rawA;
        double[] rawB;
        double[] pairedLat;
        double[] pairedLng;
        int pairCount = 0;

        if (commonRes >= 0 && resA != resB) {
            // Transparent cross-resolution comparison: project finer H3 mesh onto the common coarser parent resolution
            java.util.Map<Long, double[]> aggA = aggregateToParentResolution(cellsA, resA, commonRes, chLower, h3);
            java.util.Map<Long, double[]> aggB = aggregateToParentResolution(cellsB, resB, commonRes, chLower, h3);
            int maxPairs = Math.min(aggA.size(), aggB.size());
            rawA = new double[maxPairs];
            rawB = new double[maxPairs];
            pairedLat = new double[maxPairs];
            pairedLng = new double[maxPairs];
            boolean isExtensiveStock = chLower.contains("agricult") || chLower.contains("aquifer")
                    || chLower.equals("water") || chLower.equals("freshwater");
            for (java.util.Map.Entry<Long, double[]> e : aggA.entrySet()) {
                double[] bStats = aggB.get(e.getKey());
                if (bStats == null) continue;
                double[] aStats = e.getValue();
                double va = isExtensiveStock ? aStats[0] : (aStats[0] / Math.max(1.0, aStats[1]));
                double vb = isExtensiveStock ? bStats[0] : (bStats[0] / Math.max(1.0, bStats[1]));
                rawA[pairCount] = va;
                rawB[pairCount] = vb;
                pairedLat[pairCount] = aStats[2] / Math.max(1.0, aStats[1]);
                pairedLng[pairCount] = aStats[3] / Math.max(1.0, aStats[1]);
                if (va < sharedMin) sharedMin = va;
                if (vb < sharedMin) sharedMin = vb;
                if (va > sharedMax) sharedMax = va;
                if (vb > sharedMax) sharedMax = vb;
                pairCount++;
            }
        } else {
            java.util.Map<Long, H3Cell> mapB = new java.util.HashMap<>(cellsB.size() * 2);
            for (H3Cell cb : cellsB) {
                if (cb != null && cb.getH3Index() != null) mapB.put(cb.getH3Index(), cb);
            }
            int maxPairs = cellsA.size();
            rawA = new double[maxPairs];
            rawB = new double[maxPairs];
            pairedLat = new double[maxPairs];
            pairedLng = new double[maxPairs];
            for (int i = 0; i < cellsA.size(); i++) {
                H3Cell ca = cellsA.get(i);
                if (ca == null) continue;
                H3Cell cb = (ca.getH3Index() != null && !mapB.isEmpty()) ? mapB.get(ca.getH3Index()) : (i < cellsB.size() ? cellsB.get(i) : null);
                if (cb == null) continue;
                double va = extractCellValue(ca, chLower), vb = extractCellValue(cb, chLower);
                rawA[pairCount] = va;
                rawB[pairCount] = vb;
                pairedLat[pairCount] = ca.getLatitude() != null ? ca.getLatitude() : 0.0;
                pairedLng[pairCount] = ca.getLongitude() != null ? ca.getLongitude() : 0.0;
                if (va < sharedMin) sharedMin = va;
                if (vb < sharedMin) sharedMin = vb;
                if (va > sharedMax) sharedMax = va;
                if (vb > sharedMax) sharedMax = vb;
                pairCount++;
            }
        }
        if (pairCount == 0) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "No valid cells in domain");
        }
        double range = Math.max(1e-9, sharedMax - sharedMin);

        double[] gridA = new double[pairCount], gridB = new double[pairCount];
        double sumSqErr = 0.0, maxDelta = 0.0, maxDeltaLng = 0.0, maxDeltaLat = 0.0;
        int matchCount = 0, unionCount = 0;

        for (int i = 0; i < pairCount; i++) {
            double va = rawA[i], vb = rawB[i];
            double normA = Math.clamp(((va - sharedMin) / range) * 255.0, 0.0, 255.0);
            double normB = Math.clamp(((vb - sharedMin) / range) * 255.0, 0.0, 255.0);
            boolean activeA = (va > sharedMin + 0.001 * range), activeB = (vb > sharedMin + 0.001 * range);
            if (activeA || activeB) {
                unionCount++;
                if (activeA && activeB) matchCount++;
            }
            gridA[i] = normA; gridB[i] = normB;
            double diff = Math.abs(normA - normB);
            sumSqErr += diff * diff;
            if (diff > maxDelta) {
                maxDelta = diff;
                maxDeltaLng = pairedLng[i];
                maxDeltaLat = pairedLat[i];
            }
        }

        return computeGridMetrics(gridA, gridB, pairCount, sumSqErr, matchCount, unionCount,
                -1.0, -1.0, maxDelta, maxDeltaLng, maxDeltaLat,
                "HIGH CELLULAR CONCORDANCE - Trajectories closely aligned across cellular mesh.",
                "MODERATE CELLULAR CONCORDANCE - Shared regional macro-structures with localized divergences.",
                "HIGH SCENARIO DIVERGENCE - Trajectories have diverged significantly.");
    }

    private static int detectMeshResolution(List<H3Cell> cells, org.ether.society.h3.H3Service h3) {
        for (H3Cell c : cells) {
            if (c != null && c.getH3Index() != null && c.getH3Index() != 0L) {
                try {
                    return h3.getResolution(c.getH3Index());
                } catch (Exception ignored) {
                    return -1;
                }
            }
        }
        return -1;
    }

    private static java.util.Map<Long, double[]> aggregateToParentResolution(
            List<H3Cell> cells, int sourceRes, int targetRes, String chLower, org.ether.society.h3.H3Service h3) {
        java.util.Map<Long, double[]> agg = new java.util.HashMap<>();
        for (H3Cell c : cells) {
            if (c == null || c.getH3Index() == null || c.getH3Index() == 0L) continue;
            long key = (sourceRes > targetRes) ? h3.cellToParent(c.getH3Index(), targetRes) : c.getH3Index();
            double val = extractCellValue(c, chLower);
            double lat = c.getLatitude() != null ? c.getLatitude() : 0.0;
            double lng = c.getLongitude() != null ? c.getLongitude() : 0.0;
            double[] slot = agg.computeIfAbsent(key, k -> new double[4]);
            slot[0] += val;
            slot[1] += 1.0;
            slot[2] += lat;
            slot[3] += lng;
        }
        return agg;
    }

    private static double extractCellValue(H3Cell c, String channelKey) {
        if (channelKey == null) {
            long pop = c.getPopulationOr(0);
            double area = Math.max(1.0, c.getCellAreaKm2());
            return Math.log10(1.0 + ((double) pop / area));
        }
        return switch (channelKey.trim().toLowerCase(Locale.ROOT)) {
            case "temperature", "temp", "temperatureanomaly" -> c.getTemperature() != null ? c.getTemperature() : 15.0;
            case "aquifers", "water", "freshwater", "aquifer" -> c.getFreshwaterAquifer() != null ? c.getFreshwaterAquifer() : 0.0;
            case "agriculture", "biomassagriculture", "biomass_agr" -> c.getBiomassAgriculture() != null ? c.getBiomassAgriculture() : 0.0;
            case "technology", "tech", "outillage" -> H3CellPhysicsAndStateHelper.computeEmergentTechnologyDiagnostic(c);
            default -> {
                long pop = c.getPopulationOr(0);
                double area = Math.max(1.0, c.getCellAreaKm2());
                yield Math.log10(1.0 + ((double) pop / area));
            }
        };
    }

    /**
     * Compares an H3 discrete cellular mesh against an empirical cultural/geophysical ground-truth raster
     * by evaluating cell-centroid values directly against raster samples without equirectangular re-projection artifacts.
     *
     * @param cells list of simulation cells
     * @param groundTruthRaster authentic empirical reference raster
     * @param channelKey target cultural or physical channel key
     * @param minLat minimum latitude
     * @param maxLat maximum latitude
     * @param minLng minimum longitude
     * @param maxLng maximum longitude
     * @param windowed whether restricted to regional bounding box
     * @return quantitative comparison result over the cellular mesh
     */
    public static MapComparisonResult compareCellsToChannelRaster(
            List<H3Cell> cells, BufferedImage groundTruthRaster, String channelKey,
            double minLat, double maxLat, double minLng, double maxLng, boolean windowed) {
        return compareCellsToChannelRaster(
                cells, groundTruthRaster,
                org.ether.society.data.RegionalRasterTileRepository.RasterBounds.GLOBAL,
                channelKey, minLat, maxLat, minLng, maxLng, windowed);
    }

    /**
     * Compares an H3 cellular mesh against a bounded or global normalized channel raster.
     *
     * @param cells             simulation cells
     * @param groundTruthRaster reference channel raster
     * @param rasterBounds      geographic bounds of {@code groundTruthRaster}
     * @param channelKey        target cultural or physical channel key
     * @param minLat            minimum latitude
     * @param maxLat            maximum latitude
     * @param minLng            minimum longitude
     * @param maxLng            maximum longitude
     * @param windowed          whether restricted to regional bounding box
     * @return quantitative comparison result over the cellular mesh
     */
    public static MapComparisonResult compareCellsToChannelRaster(
            List<H3Cell> cells, BufferedImage groundTruthRaster,
            org.ether.society.data.RegionalRasterTileRepository.RasterBounds rasterBounds,
            String channelKey,
            double minLat, double maxLat, double minLng, double maxLng, boolean windowed) {
        if (cells == null || cells.isEmpty() || groundTruthRaster == null) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "Empty inputs");
        }

        org.ether.society.data.RegionalRasterTileRepository.RasterBounds effectiveBounds =
                rasterBounds != null ? rasterBounds : org.ether.society.data.RegionalRasterTileRepository.RasterBounds.GLOBAL;
        org.ether.society.data.RegionalRasterTileRepository.RasterBounds evalWindow =
                windowed ? new org.ether.society.data.RegionalRasterTileRepository.RasterBounds(minLat, maxLat, minLng, maxLng) : null;

        String chLower = channelKey != null ? channelKey.toLowerCase(Locale.ROOT) : "";
        double maxSim = 1.0;
        for (H3Cell c : cells) {
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            double lat = c.getLatitude();
            double lng = c.getLongitude();
            if (evalWindow != null && !evalWindow.contains(lat, lng)) continue;
            double v = CellularSpatialProximityHelper.extractCulturalCellValue(c, chLower);
            if (v > maxSim) maxSim = v;
        }

        int n = cells.size();
        double[] gridA = new double[n];
        double[] gridB = new double[n];
        int validCount = 0;
        double sumSqErr = 0.0;
        double maxDelta = 0.0;
        double maxDeltaLng = 0.0;
        double maxDeltaLat = 0.0;
        int matchCount = 0;
        int unionCount = 0;

        double[] obsMeans = org.ether.society.data.H3RasterAggregator.aggregateNormalizedScalarMeans(
                groundTruthRaster, effectiveBounds, cells);

        for (int idx = 0; idx < n; idx++) {
            H3Cell c = cells.get(idx);
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            double lat = c.getLatitude();
            double lng = c.getLongitude();
            if (evalWindow != null && !evalWindow.contains(lat, lng)) continue;

            double simVal = CellularSpatialProximityHelper.extractCulturalCellValue(c, chLower);
            double simNorm = Math.clamp(simVal / maxSim * 255.0, 0.0, 255.0);

            double obsVal = obsMeans[idx];
            double obsNorm = Math.clamp(obsVal * 255.0, 0.0, 255.0);

            boolean simActive = (simVal > 0.001);
            boolean obsActive = (obsVal > 0.005);

            if (simActive || obsActive) {
                unionCount++;
                if (simActive && obsActive) {
                    matchCount++;
                }
            }

            gridA[validCount] = simNorm;
            gridB[validCount] = obsNorm;

            double diff = Math.abs(simNorm - obsNorm);
            sumSqErr += diff * diff;
            if (diff > maxDelta) {
                maxDelta = diff;
                maxDeltaLng = lng;
                maxDeltaLat = lat;
            }
            validCount++;
        }

        if (validCount == 0) {
            return new MapComparisonResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, "No valid cells in domain");
        }

        double softJaccard = -1.0, softDice = -1.0;
        if (CellularSpatialProximityHelper.isSporadicChannel(chLower)) {
            double[] softOverlap = CellularSpatialProximityHelper.computeSoftSpatialProximityOverlap(
                    cells, windowed, minLat, maxLat, minLng, maxLng, chLower, groundTruthRaster,
                    CellularSpatialProximityHelper::extractCulturalCellValue);
            softJaccard = softOverlap[0];
            softDice = softOverlap[1];
        }
        return computeGridMetrics(gridA, gridB, validCount, sumSqErr, matchCount, unionCount,
                softJaccard, softDice, maxDelta, maxDeltaLng, maxDeltaLat,
                "HIGH CELLULAR FIDELITY - Robust alignment with empirical cultural raster.",
                "MODERATE CELLULAR FIDELITY - General regional structure aligned.",
                "HIGH DIVERGENCE - Significant tensor drift detected.");
    }

    private static MapComparisonResult computeGridMetrics(
            double[] gridA, double[] gridB, int validCount, double sumSqErr, int matchCount, int unionCount,
            double minJaccard, double minDice, double maxDelta, double maxDeltaLng, double maxDeltaLat,
            String highSummary, String modSummary, String lowSummary) {
        double rmse = Math.sqrt(sumSqErr / validCount);
        double jaccardIndex = (unionCount > 0) ? (double) matchCount / unionCount : 1.0;
        double diceCoeff = (unionCount > 0) ? (2.0 * matchCount) / (matchCount + unionCount) : 1.0;
        if (minJaccard >= 0.0) jaccardIndex = Math.max(jaccardIndex, minJaccard);
        if (minDice >= 0.0) diceCoeff = Math.max(diceCoeff, minDice);

        double meanA = calculateMean(gridA, validCount), meanB = calculateMean(gridB, validCount);
        double num = 0.0, denA = 0.0, denB = 0.0;
        for (int i = 0; i < validCount; i++) {
            double dA = gridA[i] - meanA, dB = gridB[i] - meanB;
            num += dA * dB; denA += dA * dA; denB += dB * dB;
        }
        double pearsonR = (denA > 1e-9 && denB > 1e-9)
                ? (num / (Math.sqrt(denA) * Math.sqrt(denB)))
                : ((denA <= 1e-9 && denB <= 1e-9) ? 1.0 : 0.0);

        double varA = denA / validCount, varB = denB / validCount, covAB = num / validCount;
        double c1 = 0.01 * 0.01 * 255.0 * 255.0, c2 = 0.03 * 0.03 * 255.0 * 255.0;
        double ssim = Math.clamp(((2.0 * meanA * meanB + c1) * (2.0 * covAB + c2))
                / ((meanA * meanA + meanB * meanB + c1) * (varA + varB + c2)), -1.0, 1.0);

        double sumA = 0.0, sumB = 0.0;
        for (int i = 0; i < validCount; i++) {
            sumA += Math.max(1e-6, gridA[i]); sumB += Math.max(1e-6, gridB[i]);
        }
        double klDiv = 0.0;
        for (int i = 0; i < validCount; i++) {
            double p = Math.max(1e-6, gridA[i]) / sumA, q = Math.max(1e-6, gridB[i]) / sumB;
            klDiv += p * Math.log(p / q);
        }
        String summary = (rmse < 25.0 && pearsonR > 0.60 && jaccardIndex > 0.50) ? highSummary
                : (pearsonR > 0.40 ? modSummary : lowSummary);
        return new MapComparisonResult(rmse, pearsonR, ssim, jaccardIndex, diceCoeff, klDiv, maxDelta, maxDeltaLng, maxDeltaLat, summary);
    }

    private static double calculateMean(double[] arr, int len) {
        double sum = 0.0;
        for (int i = 0; i < len; i++) {
            sum += arr[i];
        }
        return sum / len;
    }
}
