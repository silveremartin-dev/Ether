/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.database.H3Cell;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.generation.ProceduralGenerator;
import org.ether.society.model.Scenario;

import java.util.List;

/**
 * Geometric bounding box locator for spatial benchmark sub-grids.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class SpatialWindowBoundingBoxFinder {

    private SpatialWindowBoundingBoxFinder() {
    }

    public record BoundingBox(double minLat, double maxLat, double minLng, double maxLng) {}

    public static BoundingBox findDenseLandBoundingBox(Scenario s, double spanLat, double spanLng) {
        return findBoundingBox(s, spanLat, spanLng, 55.0, true, new BoundingBox(-20.0, 20.0, -20.0, 20.0));
    }

    public static BoundingBox findIsolatedIslandBoundingBox(Scenario s, double spanLat, double spanLng) {
        return findBoundingBox(s, spanLat, spanLng, 50.0, false, new BoundingBox(-25.0, -15.0, 40.0, 50.0));
    }

    private static BoundingBox findBoundingBox(Scenario s, double spanLat, double spanLng,
                                               double maxAbsLat, boolean maximizeDensity, BoundingBox fallback) {
        int h3Res = s.getH3Resolution() > 0 ? Math.min(3, s.getH3Resolution()) : 1;
        PlanetPreset preset = s.getPlanetPreset() != null
                ? s.getPlanetPreset().withResolution(h3Res)
                : PlanetPreset.EARTH_LIKE.withResolution(h3Res);
        List<H3Cell> allCells = ProceduralGenerator.getInstance().generatePlanet(preset);

        // O(N + G) 1-degree 2D prefix-sum histogram (replaces O(N^2) nested cell loops)
        final int rows = 180;
        final int cols = 360;
        int[][] prefix = new int[rows + 1][cols + 1];
        for (H3Cell c : allCells) {
            if (c.getElevation() != null && c.getElevation() > 0.0) {
                int r = Math.clamp((int) Math.floor(c.getLatitude() + 90.0), 0, rows - 1);
                int col = Math.clamp((int) Math.floor(c.getLongitude() + 180.0), 0, cols - 1);
                prefix[r + 1][col + 1]++;
            }
        }
        for (int r = 1; r <= rows; r++) {
            int rowAcc = 0;
            for (int col = 1; col <= cols; col++) {
                rowAcc += prefix[r][col];
                prefix[r][col] = prefix[r - 1][col] + rowAcc;
            }
        }

        int halfR = (int) Math.ceil(spanLat / 2.0);
        int halfC = (int) Math.ceil(spanLng / 2.0);
        H3Cell bestCenter = null;
        int bestScore = maximizeDensity ? -1 : Integer.MAX_VALUE;
        for (H3Cell c : allCells) {
            if (c.getElevation() != null && c.getElevation() > 0.05 && Math.abs(c.getLatitude()) <= maxAbsLat) {
                int r = Math.clamp((int) Math.floor(c.getLatitude() + 90.0), 0, rows - 1);
                int col = Math.clamp((int) Math.floor(c.getLongitude() + 180.0), 0, cols - 1);
                int r0 = Math.max(0, r - halfR), r1 = Math.min(rows - 1, r + halfR);
                int c0 = Math.max(0, col - halfC), c1 = Math.min(cols - 1, col + halfC);
                int count = prefix[r1 + 1][c1 + 1] - prefix[r0][c1 + 1] - prefix[r1 + 1][c0] + prefix[r0][c0];
                if (maximizeDensity ? (count > bestScore) : (count >= 5 && count < bestScore)) {
                    bestScore = count;
                    bestCenter = c;
                }
            }
        }
        if (bestCenter == null) {
            return fallback;
        }
        double centerLat = bestCenter.getLatitude();
        double centerLng = bestCenter.getLongitude();
        return new BoundingBox(
                Math.max(-75.0, centerLat - spanLat / 2.0),
                Math.min(75.0, centerLat + spanLat / 2.0),
                Math.max(-170.0, centerLng - spanLng / 2.0),
                Math.min(170.0, centerLng + spanLng / 2.0)
        );
    }
}
