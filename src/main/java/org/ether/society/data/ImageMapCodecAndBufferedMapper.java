/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Headless {@link BufferedImage} cell mapper, ESRI World File (`.tfw`) exporter, Base64 PNG codec,
 * and raster integrity validator supporting {@link ImageMapLoader}.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see ImageMapLoader
 */
final class ImageMapCodecAndBufferedMapper {

    private static final Logger logger = LoggerFactory.getLogger(ImageMapCodecAndBufferedMapper.class);

    private static final int MAX_BASE64_CACHE_SIZE = 120;
    private static final Map<String, Image> base64ImageCache = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
                    return size() > MAX_BASE64_CACHE_SIZE;
                }
            }
    );

    private ImageMapCodecAndBufferedMapper() {
        // Static helper class
    }

    /**
     * Maps headless {@link BufferedImage} rasters to simulation cells without requiring JavaFX runtime or Color instances.
     *
     * @param cells the target H3 hex cells to populate
     * @param elevImg the elevation raster
     * @param biomeImg the categorical biome raster
     * @param resourceImg the geology &amp; resource raster
     * @param climateImg the mean annual temperature raster
     * @param rainfallImg the precipitation raster
     * @param seasonalityImg the seasonal thermal amplitude raster
     * @param minAlt the minimum elevation baseline in meters
     * @param maxAlt the maximum elevation ceiling in meters
     */
    static void mapBufferedImagesToCells(List<H3Cell> cells, BufferedImage elevImg, BufferedImage biomeImg,
                                         BufferedImage resourceImg, BufferedImage climateImg,
                                         BufferedImage rainfallImg, BufferedImage seasonalityImg,
                                         double minAlt, double maxAlt) {
        if (elevImg == null && biomeImg == null && resourceImg == null
                && climateImg == null && rainfallImg == null && seasonalityImg == null) {
            logger.warn("No buffered map images provided for cell mapping");
            return;
        }

        H3RasterAggregator.mapRastersToCells(
                cells,
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(elevImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(biomeImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(resourceImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(climateImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(rainfallImg),
                H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(seasonalityImg),
                minAlt,
                maxAlt);

        logger.info("Mapped data from BufferedImage rasters via spherical H3 aggregation to {} cells", cells.size());
    }

    /**
     * Exports a JavaFX {@link Image} map to a PNG file along with an ESRI World File (`.tfw`).
     *
     * @param image the JavaFX Image
     * @param targetPngFile destination file
     */
    static void exportJavaFxMapToPngAndWorldFile(Image image, File targetPngFile) {
        if (image == null || targetPngFile == null) return;
        try {
            int width = (int) image.getWidth();
            int height = (int) image.getHeight();
            BufferedImage bufferedImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            PixelReader reader = image.getPixelReader();
            if (reader != null) {
                int[] pixels = ((java.awt.image.DataBufferInt) bufferedImage.getRaster().getDataBuffer()).getData();
                reader.getPixels(0, 0, width, height, javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
            }
            exportBufferedMapToPngAndWorldFile(bufferedImage, targetPngFile);
        } catch (Exception e) {
            logger.error("Failed to export map image and world file", e);
        }
    }

    /**
     * Exports a headless {@link BufferedImage} to PNG along with a standard ESRI World File (`.tfw`).
     *
     * @param bufferedImage the buffered image
     * @param targetPngFile destination file
     */
    static void exportBufferedMapToPngAndWorldFile(BufferedImage bufferedImage, File targetPngFile) {
        if (bufferedImage == null || targetPngFile == null) return;
        try {
            int width = bufferedImage.getWidth();
            int height = bufferedImage.getHeight();
            ImageIO.write(bufferedImage, "png", targetPngFile);

            String baseName = targetPngFile.getAbsolutePath();
            if (baseName.endsWith(".png")) {
                baseName = baseName.substring(0, baseName.length() - 4);
            }
            File worldFile = new File(baseName + ".tfw");

            double dx = 360.0 / width;
            double dy = -180.0 / height;
            double x0 = -180.0 + (dx / 2.0);
            double y0 = 90.0 + (dy / 2.0);

            try (PrintWriter pw = new PrintWriter(new FileWriter(worldFile, java.nio.charset.StandardCharsets.UTF_8))) {
                pw.printf(Locale.US, "%.8f%n", dx);
                pw.println("0.0");
                pw.println("0.0");
                pw.printf(Locale.US, "%.8f%n", dy);
                pw.printf(Locale.US, "%.8f%n", x0);
                pw.printf(Locale.US, "%.8f%n", y0);
            }

            logger.info("Exported buffered map image to {} and World File to {}",
                    targetPngFile.getAbsolutePath(), worldFile.getAbsolutePath());
        } catch (Exception e) {
            logger.error("Failed to export buffered map image and world file", e);
        }
    }

    /**
     * Converts a JavaFX {@link Image} to a compressed Base64 PNG string for JSON preset persistence.
     *
     * @param image the JavaFX Image
     * @return Base64 encoded PNG string, or {@code null} on error
     */
    static String imageToBase64Png(Image image) {
        if (image == null) return null;
        try {
            int width = (int) image.getWidth();
            int height = (int) image.getHeight();
            if (width <= 0 || height <= 0) return null;
            BufferedImage bImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            PixelReader reader = image.getPixelReader();
            if (reader != null) {
                int[] pixels = ((java.awt.image.DataBufferInt) bImage.getRaster().getDataBuffer()).getData();
                reader.getPixels(0, 0, width, height, javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(bImage, "png", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            logger.error("Failed to convert image to Base64 PNG", e);
            return null;
        }
    }

    /**
     * Converts a Base64 PNG string back into a JavaFX {@link Image} with bounded LRU caching.
     *
     * @param base64 the Base64 PNG string
     * @return the reconstructed JavaFX Image, or {@code null}
     */
    static Image base64PngToImage(String base64) {
        if (base64 == null || base64.isBlank()) return null;
        Image cached = base64ImageCache.get(base64);
        if (cached != null) {
            return cached;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(base64.trim());
            BufferedImage bImg = ImageIO.read(new ByteArrayInputStream(bytes));
            if (is16BitGrayscale(bImg)) {
                javafx.scene.image.WritableImage wImg = convert16BitGrayToFxImage(bImg);
                base64ImageCache.put(base64, wImg);
                return wImg;
            }
            Image img = new Image(new ByteArrayInputStream(bytes));
            base64ImageCache.put(base64, img);
            return img;
        } catch (Exception e) {
            logger.error("Failed to convert Base64 PNG to image", e);
            return null;
        }
    }

    /**
     * Checks whether a {@link BufferedImage} is a 16-bit single-band grayscale raster.
     *
     * @param bImg image to inspect
     * @return {@code true} if 16-bit grayscale
     */
    static boolean is16BitGrayscale(BufferedImage bImg) {
        return bImg != null && (bImg.getType() == BufferedImage.TYPE_USHORT_GRAY
                || (bImg.getRaster().getNumBands() == 1 && bImg.getSampleModel().getSampleSize(0) == 16));
    }

    /**
     * Converts a 16-bit grayscale {@link BufferedImage} into an 8-bit ARGB JavaFX {@link javafx.scene.image.WritableImage}.
     *
     * @param bImg 16-bit grayscale source image
     * @return converted JavaFX WritableImage
     */
    static javafx.scene.image.WritableImage convert16BitGrayToFxImage(BufferedImage bImg) {
        int w = bImg.getWidth();
        int h = bImg.getHeight();
        javafx.scene.image.WritableImage wImg = new javafx.scene.image.WritableImage(w, h);
        int[] argb = new int[w * h];
        if (bImg.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferUShort u16) {
            short[] data = u16.getData();
            int len = Math.min(argb.length, data.length);
            for (int i = 0; i < len; i++) {
                int g8 = (data[i] & 0xFFFF) >>> 8;
                argb[i] = (0xFF << 24) | (g8 << 16) | (g8 << 8) | g8;
            }
        } else {
            var raster = bImg.getRaster();
            for (int y = 0; y < h; y++) {
                int rowOff = y * w;
                for (int x = 0; x < w; x++) {
                    int g8 = (raster.getSample(x, y, 0) & 0xFFFF) >>> 8;
                    argb[rowOff + x] = (0xFF << 24) | (g8 << 16) | (g8 << 8) | g8;
                }
            }
        }
        wImg.getPixelWriter().setPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), argb, 0, w);
        return wImg;
    }

    /**
     * Validates raster dimensions, {@link PixelReader} availability, and corner/center pixel readability.
     *
     * @param image the JavaFX Image to validate
     * @return structured {@link ImageMapLoader.ImageValidationResult}
     */
    static ImageMapLoader.ImageValidationResult validateMapImage(Image image) {
        if (image == null) {
            return new ImageMapLoader.ImageValidationResult(false, "Image not provided (null)", 0, 0, 0.0);
        }
        if (image.isError()) {
            String err = image.getException() != null ? image.getException().getMessage() : "Unreadable format or file";
            return new ImageMapLoader.ImageValidationResult(false, "Corrupted or unreadable file: " + err, 0, 0, 0.0);
        }
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) {
            return new ImageMapLoader.ImageValidationResult(false, "Invalid image dimensions (0x0)", w, h, 0.0);
        }
        PixelReader reader = image.getPixelReader();
        if (reader == null) {
            return new ImageMapLoader.ImageValidationResult(false, "Unable to read pixel matrix (null PixelReader)", w, h, 0.0);
        }
        try {
            reader.getColor(0, 0);
            reader.getColor(w / 2, h / 2);
            reader.getColor(w - 1, h - 1);
        } catch (Exception ex) {
            return new ImageMapLoader.ImageValidationResult(false, "Failed to read raster pixels: " + ex.getMessage(), w, h, 0.0);
        }
        double ratio = (double) w / (double) h;
        return new ImageMapLoader.ImageValidationResult(true, String.format("Valid (%dx%d, ratio %.2f)", w, h, ratio), w, h, ratio);
    }
}
