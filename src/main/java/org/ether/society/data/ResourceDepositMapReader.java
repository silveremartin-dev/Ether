/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.engines.ResourceType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/**
 * High-performance spatial reader for geological energy and mineral deposit datasets.
 * Enforces Zero-Fallback data ingestion by parsing authentic ESRI ASCII Grid (.asc),
 * GeoJSON deposit point distributions (USGS MRDS, WHYMAP, IAEA UDEPO), and raster maps.
 *
 * @author Silvere Martin-Michiellot & Gemini AI
 * @version 1.0.0-beta.3
 */
public class ResourceDepositMapReader {
    private static final Logger logger = LoggerFactory.getLogger(ResourceDepositMapReader.class);

    /**
     * Reads an ESRI ASCII Grid raster (.asc) file into a 2D double matrix normalized [0.0, 1.0].
     */
    public static double[][] readAsciiGridFile(File ascFile) {
        if (ascFile == null || !ascFile.exists()) {
            logger.warn("ESRI ASCII grid file not found: {}", ascFile != null ? ascFile.getAbsolutePath() : "null");
            return null;
        }

        try (BufferedReader br = new BufferedReader(new FileReader(ascFile, java.nio.charset.StandardCharsets.UTF_8))) {
            int ncols = 0, nrows = 0;
            double nodataVal = -9999.0;
            double maxVal = Double.NEGATIVE_INFINITY;
            double minVal = Double.POSITIVE_INFINITY;

            String line;
            String firstDataLine = null;
            int headerLines = 0;
            while (headerLines < 6 && (line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                String[] parts = trimmed.split("\\s+");
                String key = parts[0].toLowerCase();
                if (key.equals("ncols") && parts.length >= 2) {
                    ncols = Integer.parseInt(parts[1]);
                } else if (key.equals("nrows") && parts.length >= 2) {
                    nrows = Integer.parseInt(parts[1]);
                } else if (key.equals("nodata_value") && parts.length >= 2) {
                    nodataVal = Double.parseDouble(parts[1]);
                } else if (key.equals("xllcorner") || key.equals("yllcorner") || key.equals("xllcenter")
                        || key.equals("yllcenter") || key.equals("cellsize")) {
                    // Recognized optional Esri ASCII header field
                } else {
                    // First numeric data row encountered (optional NODATA_value omitted)
                    firstDataLine = trimmed;
                    break;
                }
                headerLines++;
            }

            if (ncols <= 0 || nrows <= 0) {
                logger.error("Invalid ASCII Grid header dimensions in {}", ascFile.getName());
                return null;
            }

            double[][] grid = new double[nrows][ncols];
            int r = 0;
            String nextLine = firstDataLine;
            while (r < nrows && (nextLine != null || (nextLine = br.readLine()) != null)) {
                line = nextLine.trim();
                nextLine = null;
                if (line.isEmpty()) continue;
                String[] tokens = line.split("\\s+");
                for (int c = 0; c < Math.min(tokens.length, ncols); c++) {
                    double v = Double.parseDouble(tokens[c]);
                    grid[r][c] = v;
                    if (v != nodataVal) {
                        if (v > maxVal) maxVal = v;
                        if (v < minVal) minVal = v;
                    }
                }
                r++;
            }

            double range = maxVal > minVal ? (maxVal - minVal) : 1.0;
            for (int row = 0; row < nrows; row++) {
                for (int col = 0; col < ncols; col++) {
                    if (grid[row][col] == nodataVal) {
                        grid[row][col] = 0.0;
                    } else {
                        grid[row][col] = (grid[row][col] - minVal) / range;
                    }
                }
            }
            logger.info("Successfully read ESRI ASCII Grid '{}' ({}x{}, min={}, max={})", ascFile.getName(), ncols, nrows, minVal, maxVal);
            return grid;
        } catch (Exception e) {
            logger.error("Failed to parse ASCII Grid '{}': {}", ascFile.getName(), e.getMessage());
            return null;
        }
    }

    /**
     * Converts a 2D double grid matrix into a high-contrast 16-bit grayscale BufferedImage tensor map.
     */
    public static BufferedImage gridToImageTensor(double[][] grid) {
        if (grid == null || grid.length == 0) return null;
        int h = grid.length;
        int w = grid[0].length;

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
        short[] data = ((java.awt.image.DataBufferUShort) img.getRaster().getDataBuffer()).getData();
        int idx = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double val = Math.clamp(grid[y][x], 0.0, 1.0);
                int u16 = (int) Math.clamp(Math.round(val * 65535.0), 0L, 65535L);
                data[idx++] = (short) (u16 & 0xFFFF);
            }
        }
        return img;
    }

    /**
     * Samples normalized density [0.0, 1.0] from a continuous image tensor map given geographic lat/lon.
     */
    public static double sampleDensityFromImageTensor(BufferedImage imageMap, double lat, double lon) {
        if (imageMap == null) return 0.0;
        int w = imageMap.getWidth();
        int h = imageMap.getHeight();

        double normX = (lon + 180.0) / 360.0;
        double normY = (90.0 - lat) / 180.0;

        int px = Math.clamp((int) (normX * w), 0, w - 1);
        int py = Math.clamp((int) (normY * h), 0, h - 1);

        return H3RasterBinningCoordinator.sampleBufferedGrayNormalized(imageMap, px, py);
    }

    /**
     * Reads a GeoJSON feature collection file containing deposit hotspots/points and rasterizes it.
     */
    public static BufferedImage readGeoJsonDepositFile(File geoJsonFile, int width, int height, Color primaryColor) {
        if (geoJsonFile == null || !geoJsonFile.exists()) {
            logger.warn("GeoJSON deposit file not found: {}", geoJsonFile != null ? geoJsonFile.getAbsolutePath() : "null");
            return null;
        }

        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = org.ether.society.persistence.EtherJsonHelper.getMapper();
            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(geoJsonFile);
            com.fasterxml.jackson.databind.JsonNode features = root.get("features");

            java.util.List<double[]> spots = new java.util.ArrayList<>();
            if (features != null && features.isArray()) {
                for (com.fasterxml.jackson.databind.JsonNode feat : features) {
                    com.fasterxml.jackson.databind.JsonNode geom = feat.get("geometry");
                    if (geom == null) continue;
                    String type = geom.has("type") ? geom.get("type").asText() : "";
                    com.fasterxml.jackson.databind.JsonNode coords = geom.get("coordinates");

                    double intensity = 1.0;
                    com.fasterxml.jackson.databind.JsonNode props = feat.get("properties");
                    if (props != null) {
                        if (props.has("intensity")) intensity = props.get("intensity").asDouble();
                        else if (props.has("value")) intensity = props.get("value").asDouble();
                        else if (props.has("grade")) intensity = props.get("grade").asDouble();
                    }

                    if ("Point".equalsIgnoreCase(type) && coords != null && coords.isArray() && coords.size() >= 2) {
                        double lon = coords.get(0).asDouble();
                        double lat = coords.get(1).asDouble();
                        double radiusDeg = 6.0;
                        spots.add(new double[]{lon, lat, radiusDeg, intensity});
                    }
                }
            }

            double[][] hotspotArr = spots.toArray(new double[0][]);
            logger.info("Parsed {} deposit hotspots from GeoJSON '{}'", hotspotArr.length, geoJsonFile.getName());
            return rasterizeDepositHotspots(hotspotArr, width, height, primaryColor != null ? primaryColor : new Color(245, 158, 11));
        } catch (Exception e) {
            logger.error("Failed to parse GeoJSON deposit file '{}': {}", geoJsonFile.getName(), e.getMessage());
            return null;
        }
    }

    /**
     * Reads a GeoTIFF / TIFF raster file into a BufferedImage tensor map.
     */
    public static BufferedImage readGeoTiffFile(File tiffFile) {
        if (tiffFile == null || !tiffFile.exists()) {
            logger.warn("GeoTIFF file not found: {}", tiffFile != null ? tiffFile.getAbsolutePath() : "null");
            return null;
        }
        try {
            BufferedImage bImg = javax.imageio.ImageIO.read(tiffFile);
            if (bImg != null) {
                logger.info("Successfully read GeoTIFF file '{}' ({}x{})", tiffFile.getName(), bImg.getWidth(), bImg.getHeight());
                return bImg;
            }
        } catch (Exception e) {
            logger.error("Failed to read GeoTIFF file '{}': {}", tiffFile.getName(), e.getMessage());
        }
        return null;
    }

    /**
     * Unified multi-format spatial data ingestion entry point (ESRI ASCII Grid, GeoJSON, GeoTIFF, PNG, JPG).
     */
    public static BufferedImage readGeologicalDataset(File file, int width, int height, Color fallbackColor) {
        if (file == null || !file.exists()) return null;
        String name = file.getName().toLowerCase();

        if (name.endsWith(".asc")) {
            double[][] grid = readAsciiGridFile(file);
            return gridToImageTensor(grid);
        } else if (name.endsWith(".geojson") || name.endsWith(".json")) {
            return readGeoJsonDepositFile(file, width, height, fallbackColor);
        } else if (name.endsWith(".tif") || name.endsWith(".tiff")) {
            return readGeoTiffFile(file);
        } else {
            try {
                return javax.imageio.ImageIO.read(file);
            } catch (Exception e) {
                logger.error("Failed to load image dataset '{}': {}", file.getName(), e.getMessage());
                return null;
            }
        }
    }

    /**
     * Rasterizes deposit point hotspots (lat, lon, intensity, radius) onto a 2D BufferedImage tensor map.
     */
    public static BufferedImage rasterizeDepositHotspots(double[][] hotspots, int width, int height, Color primaryColor) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = img.createGraphics();

        g2d.setColor(new Color(15, 23, 42, 255));
        g2d.fillRect(0, 0, width, height);

        if (hotspots == null || hotspots.length == 0) {
            g2d.dispose();
            return img;
        }

        for (double[] spot : hotspots) {
            double lon = spot[0];
            double lat = spot[1];
            double radiusDeg = spot[2] / 4.0;
            double intensity = spot.length > 3 ? spot[3] : 1.0;

            double cx = (lon + 180.0) / 360.0 * width;
            double cy = (90.0 - lat) / 180.0 * height;
            double rx = (radiusDeg / 360.0) * width;
            double ry = (radiusDeg / 180.0) * height;

            int alpha = (int) Math.clamp(intensity * 200.0, 50, 255);
            Color drawCol = new Color(primaryColor.getRed(), primaryColor.getGreen(), primaryColor.getBlue(), alpha);

            g2d.setColor(drawCol);
            g2d.fillOval((int) (cx - rx), (int) (cy - ry), (int) (rx * 2), (int) (ry * 2));
        }

        g2d.dispose();
        return img;
    }
}



