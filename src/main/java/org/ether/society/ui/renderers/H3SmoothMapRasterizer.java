/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;

import java.util.List;

/**
 * 2D spatial rasterizer for continuous smooth texture interpolation across H3 cells.
 * Enforces crisp land/ocean thermodynamic boundaries to prevent cross-coastal biome bleeding.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class H3SmoothMapRasterizer {

    private H3SmoothMapRasterizer() {}

    private static final class RasterScratch {
        float[] rLand, gLand, bLand, wLand, rWater, gWater, bWater, wWater;
        int[] argb;
        float[] kernelLut;
        double lastKernelRadiusPx = -1.0;
        int lastRInt = -1;
        void ensureAndZero(int n) {
            if (rLand == null || rLand.length < n) {
                rLand = new float[n]; gLand = new float[n]; bLand = new float[n]; wLand = new float[n];
                rWater = new float[n]; gWater = new float[n]; bWater = new float[n]; wWater = new float[n];
                argb = new int[n];
            } else {
                java.util.Arrays.fill(rLand, 0, n, 0f); java.util.Arrays.fill(gLand, 0, n, 0f);
                java.util.Arrays.fill(bLand, 0, n, 0f); java.util.Arrays.fill(wLand, 0, n, 0f);
                java.util.Arrays.fill(rWater, 0, n, 0f); java.util.Arrays.fill(gWater, 0, n, 0f);
                java.util.Arrays.fill(bWater, 0, n, 0f); java.util.Arrays.fill(wWater, 0, n, 0f);
            }
        }
        float[] ensureKernelLut(double kernelRadiusPx, int rInt) {
            int kSide = 2 * rInt + 1;
            int need = kSide * kSide;
            if (kernelLut != null && kernelLut.length >= need && lastRInt == rInt && Math.abs(lastKernelRadiusPx - kernelRadiusPx) < 1e-6) {
                return kernelLut;
            }
            if (kernelLut == null || kernelLut.length < need) kernelLut = new float[need];
            else java.util.Arrays.fill(kernelLut, 0, need, 0f);
            double kernelRadiusSq = kernelRadiusPx * kernelRadiusPx;
            double invKernelRadius = 1.0 / kernelRadiusPx;
            for (int dy = -rInt; dy <= rInt; dy++) {
                double dy2 = (double) dy * dy;
                int kRow = (dy + rInt) * kSide;
                for (int dx = -rInt; dx <= rInt; dx++) {
                    double distSq = (double) dx * dx + dy2;
                    if (distSq <= kernelRadiusSq) {
                        float t = (float) (1.0 - Math.sqrt(distSq) * invKernelRadius);
                        kernelLut[kRow + dx + rInt] = t * t;
                    }
                }
            }
            lastKernelRadiusPx = kernelRadiusPx;
            lastRInt = rInt;
            return kernelLut;
        }
    }
    private static final ThreadLocal<RasterScratch> SCRATCH = ThreadLocal.withInitial(RasterScratch::new);

    /**
     * Rasterizes a continuous smooth 2D equirectangular texture from discrete H3 cells.
     */
    public static WritableImage rasterizeSmoothMap(List<H3Cell> cells, H3CellColorResolver colorResolver,
                                                   boolean showHillshading, boolean showSolarTerminator,
                                                   double minLat, double maxLat, double minLng, double maxLng,
                                                   WritableImage reusableTarget) {
        if (cells == null || cells.isEmpty()) return null;

        int width = cells.size() > 100000 ? 1440 : 720;
        int height = cells.size() > 100000 ? 720 : 360;
        int pixelCount = width * height;
        WritableImage img = (reusableTarget != null && (int) reusableTarget.getWidth() == width
                && (int) reusableTarget.getHeight() == height)
                ? reusableTarget
                : new WritableImage(width, height);
        PixelWriter pw = img.getPixelWriter();

        RasterScratch sc = SCRATCH.get();
        sc.ensureAndZero(pixelCount);
        float[] rLand = sc.rLand, gLand = sc.gLand, bLand = sc.bLand, wLand = sc.wLand;
        float[] rWater = sc.rWater, gWater = sc.gWater, bWater = sc.bWater, wWater = sc.wWater;

        double spanLng = maxLng - minLng;
        double spanLat = maxLat - minLat;
        if (spanLng <= 0) spanLng = 360.0;
        if (spanLat <= 0) spanLat = 180.0;

        double kernelRadiusPx = Math.max(2.5, ((double) width / Math.sqrt(cells.size())) * 1.5);
        int rInt = (int) Math.ceil(kernelRadiusPx);
        int kSide = 2 * rInt + 1;
        float[] kernelLut = sc.ensureKernelLut(kernelRadiusPx, rInt);

        for (int i = 0; i < cells.size(); i++) {
            H3Cell cell = cells.get(i);
            double lng = cell.getLongitude();
            double lat = cell.getLatitude();
            if (lat < minLat || lat > maxLat || lng < minLng || lng > maxLng) continue;

            int cx = (int) Math.clamp(Math.floor(((lng - minLng) / spanLng) * width), 0, width - 1);
            int cy = (int) Math.clamp(Math.floor(((maxLat - lat) / spanLat) * height), 0, height - 1);

            Biome biome = cell.getBiome();
            boolean isWater = (biome == Biome.OCEAN || biome == Biome.DEEP_OCEAN || (cell.getElevation() != null && cell.getElevation() <= 0));

            Color col = colorResolver.getBufferOrCellColor(cell);
            double f = 1.0;
            if (showHillshading || showSolarTerminator) {
                f = (showHillshading ? colorResolver.computeHillshadeFactor(cell) : 1.0)
                        * (showSolarTerminator ? colorResolver.computeSolarTerminatorFactor(cell) : 1.0);
            }

            float r = (float) Math.clamp(col.getRed() * f, 0.0, 1.0);
            float g = (float) Math.clamp(col.getGreen() * f, 0.0, 1.0);
            float b = (float) Math.clamp(col.getBlue() * f, 0.0, 1.0);

            int minX = Math.max(0, cx - rInt);
            int maxX = Math.min(width - 1, cx + rInt);
            int minY = Math.max(0, cy - rInt);
            int maxY = Math.min(height - 1, cy + rInt);

            for (int py = minY; py <= maxY; py++) {
                int kRow = (py - cy + rInt) * kSide + (rInt - cx);
                int rowOffset = py * width;
                for (int px = minX; px <= maxX; px++) {
                    float w = kernelLut[kRow + px];
                    if (w > 0.0f) {
                        int idx = rowOffset + px;
                        if (isWater) {
                            rWater[idx] += r * w;
                            gWater[idx] += g * w;
                            bWater[idx] += b * w;
                            wWater[idx] += w;
                        } else {
                            rLand[idx] += r * w;
                            gLand[idx] += g * w;
                            bLand[idx] += b * w;
                            wLand[idx] += w;
                        }
                    }
                }
            }
        }

        int[] argb = sc.argb;
        final int bgColor = 0xFF0F172A; // rgb(15, 23, 42)
        for (int idx = 0; idx < pixelCount; idx++) {
            float wl = wLand[idx];
            float ww = wWater[idx];
            if ((ww > wl || wl <= 0.0001f) && ww > 0.0001f) {
                int ri = Math.clamp((int) ((rWater[idx] / ww) * 255.0f + 0.5f), 0, 255);
                int gi = Math.clamp((int) ((gWater[idx] / ww) * 255.0f + 0.5f), 0, 255);
                int bi = Math.clamp((int) ((bWater[idx] / ww) * 255.0f + 0.5f), 0, 255);
                argb[idx] = 0xFF000000 | (ri << 16) | (gi << 8) | bi;
            } else if (wl > 0.0001f) {
                int ri = Math.clamp((int) ((rLand[idx] / wl) * 255.0f + 0.5f), 0, 255);
                int gi = Math.clamp((int) ((gLand[idx] / wl) * 255.0f + 0.5f), 0, 255);
                int bi = Math.clamp((int) ((bLand[idx] / wl) * 255.0f + 0.5f), 0, 255);
                argb[idx] = 0xFF000000 | (ri << 16) | (gi << 8) | bi;
            } else {
                argb[idx] = bgColor;
            }
        }
        pw.setPixels(0, 0, width, height, javafx.scene.image.PixelFormat.getIntArgbInstance(), argb, 0, width);

        return img;
    }
}
