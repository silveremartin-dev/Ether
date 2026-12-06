/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.awt.image.DataBufferUShort;

/**
 * Cartographic raster grid extraction and discrepancy heatmap visualization utility.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class MapComparisonRasterExtractor {

    private MapComparisonRasterExtractor() {
    }

    public static double[] extractLuminanceGridWindowed(
            BufferedImage img, int minX, int minY, int subW, int subH, int fullW, int fullH) {
        double[] grid = new double[subW * subH];
        int imgW = img.getWidth();
        int imgH = img.getHeight();
        DataBuffer db = img.getRaster().getDataBuffer();
        int bands = img.getRaster().getNumBands();
        int idx = 0;

        if (bands == 1 && db instanceof DataBufferUShort u16) {
            short[] data = u16.getData();
            double scale = 255.0 / 65535.0;
            for (int y = 0; y < subH; y++) {
                int srcRow = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH) * imgW;
                for (int x = 0; x < subW; x++) {
                    int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                    grid[idx++] = (data[srcRow + srcX] & 0xFFFF) * scale;
                }
            }
            return grid;
        }
        if (bands == 1 && db instanceof DataBufferByte u8) {
            byte[] data = u8.getData();
            for (int y = 0; y < subH; y++) {
                int srcRow = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH) * imgW;
                for (int x = 0; x < subW; x++) {
                    int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                    grid[idx++] = data[srcRow + srcX] & 0xFF;
                }
            }
            return grid;
        }
        if (db instanceof DataBufferInt dbi && (img.getType() == BufferedImage.TYPE_INT_ARGB || img.getType() == BufferedImage.TYPE_INT_RGB)) {
            int[] data = dbi.getData();
            for (int y = 0; y < subH; y++) {
                int srcRow = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH) * imgW;
                for (int x = 0; x < subW; x++) {
                    int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                    int rgb = data[srcRow + srcX];
                    grid[idx++] = 0.299 * ((rgb >> 16) & 0xFF) + 0.587 * ((rgb >> 8) & 0xFF) + 0.114 * (rgb & 0xFF);
                }
            }
            return grid;
        }
        for (int y = 0; y < subH; y++) {
            int srcY = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH);
            for (int x = 0; x < subW; x++) {
                int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                grid[idx++] = org.ether.society.data.H3RasterBinningCoordinator.sampleBufferedGrayNormalized(img, srcX, srcY) * 255.0;
            }
        }
        return grid;
    }

    public static int[] extractCategoryGridWindowed(
            BufferedImage img, int minX, int minY, int subW, int subH, int fullW, int fullH) {
        int[] cat = new int[subW * subH];
        int imgW = img.getWidth();
        int imgH = img.getHeight();
        DataBuffer db = img.getRaster().getDataBuffer();
        boolean is16Bit = img.getType() == BufferedImage.TYPE_USHORT_GRAY
                || (img.getRaster().getNumBands() == 1 && img.getSampleModel().getSampleSize(0) == 16);
        int idx = 0;
        if (is16Bit && db instanceof DataBufferUShort u16) {
            short[] data = u16.getData();
            for (int y = 0; y < subH; y++) {
                int srcRow = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH) * imgW;
                for (int x = 0; x < subW; x++) {
                    int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                    cat[idx++] = ((data[srcRow + srcX] & 0xFFFF) >= 512) ? 1 : 0;
                }
            }
            return cat;
        }
        if (!is16Bit && db instanceof DataBufferInt dbi && (img.getType() == BufferedImage.TYPE_INT_ARGB || img.getType() == BufferedImage.TYPE_INT_RGB)) {
            int[] data = dbi.getData();
            for (int y = 0; y < subH; y++) {
                int srcRow = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH) * imgW;
                for (int x = 0; x < subW; x++) {
                    int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                    int rgb = data[srcRow + srcX] | 0xFF000000;
                    int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                    cat[idx++] = (r == g && g == b) ? (r >= 2 ? 1 : 0) : rgb;
                }
            }
            return cat;
        }
        for (int y = 0; y < subH; y++) {
            int srcY = (int) Math.min(imgH - 1, ((long) (minY + y) * imgH) / fullH);
            for (int x = 0; x < subW; x++) {
                int srcX = (int) Math.min(imgW - 1, ((long) (minX + x) * imgW) / fullW);
                if (is16Bit) {
                    cat[idx++] = ((img.getRaster().getSample(srcX, srcY, 0) & 0xFFFF) >= 512) ? 1 : 0;
                } else {
                    int rgb = img.getRGB(srcX, srcY);
                    int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                    cat[idx++] = (r == g && g == b) ? (r >= 2 ? 1 : 0) : rgb;
                }
            }
        }
        return cat;
    }

    public static double[] extractLuminanceGrid(BufferedImage img, int width, int height) {
        return extractLuminanceGridWindowed(img, 0, 0, width, height, width, height);
    }

    public static int[] extractCategoryGrid(BufferedImage img, int width, int height) {
        return extractCategoryGridWindowed(img, 0, 0, width, height, width, height);
    }

    /**
     * Generates a 2D Discrepancy Heatmap highlighting spatial divergences between Map A and Map B.
     */
    public static BufferedImage generateDiscrepancyHeatmap(BufferedImage imgA, BufferedImage imgB) {
        if (imgA == null || imgB == null) return null;

        int width = Math.min(imgA.getWidth(), imgB.getWidth());
        int height = Math.min(imgA.getHeight(), imgB.getHeight());

        BufferedImage diffMap = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] out = ((DataBufferInt) diffMap.getRaster().getDataBuffer()).getData();

        double[] gridA = extractLuminanceGrid(imgA, width, height);
        double[] gridB = extractLuminanceGrid(imgB, width, height);

        int total = width * height;
        for (int idx = 0; idx < total; idx++) {
            double valA = gridA[idx];
            double valB = gridB[idx];
            double delta = valA - valB;

            int rgba;
            if (Math.abs(valA) < 5.0 && Math.abs(valB) < 5.0) {
                rgba = 0xFF0F172A;
            } else if (Math.abs(delta) <= 4.0) {
                rgba = 0xFF1E293B;
            } else if (Math.abs(delta) <= 12.0) {
                rgba = 0xFF064E3B;
            } else if (delta > 0) {
                double norm = Math.min(1.0, (delta - 12.0) / 168.0);
                int r = (int) (245 + norm * 10);
                int g = (int) (158 - norm * 110);
                int b = (int) (11 - norm * 11);
                rgba = (0xFF << 24) | (Math.min(255, r) << 16) | (Math.max(0, g) << 8) | Math.max(0, b);
            } else {
                double norm = Math.min(1.0, (-delta - 12.0) / 168.0);
                int r = (int) (56 - norm * 40);
                int g = (int) (189 - norm * 120);
                int b = (int) (248 + norm * 7);
                rgba = (0xFF << 24) | (Math.max(0, r) << 16) | (Math.max(0, g) << 8) | Math.min(255, b);
            }
            out[idx] = rgba;
        }
        return diffMap;
    }
}
