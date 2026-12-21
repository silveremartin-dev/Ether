package org.ether.society.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.Inflater;

/**
 * Direct high-performance reader for official NOAA ETOPO 2022 Global Relief Model GeoTIFFs
 * (tiled 21600x10800 Float32 rasters with Deflate + Floating-Point horizontal predictor).
 * Decodes exact topography (-11000 m to +8848 m) without external library dependencies.
 */
public final class EtopoGeoTiffReader {
    private static final Logger logger = LoggerFactory.getLogger(EtopoGeoTiffReader.class);

    private static final Object CACHE_LOCK = new Object();
    private static volatile float[][] cached2048x1024Grid = null;

    private EtopoGeoTiffReader() {}

    /**
     * Reads and samples ETOPO 2022 to target grid [height][width] in meters.
     */
    public static float[][] loadEtopoGrid(int targetW, int targetH) {
        if (targetW == 2048 && targetH == 1024 && cached2048x1024Grid != null) {
            return cached2048x1024Grid;
        }

        synchronized (CACHE_LOCK) {
            if (targetW == 2048 && targetH == 1024 && cached2048x1024Grid != null) {
                return cached2048x1024Grid;
            }

            File etopoFile = org.ether.society.config.EtherPaths.resolveSourceFile("usgs/ETOPO_2022_v1_60s_N90W180_bed.tif");
            if (!etopoFile.exists()) {
                etopoFile = org.ether.society.config.EtherPaths.resolveSourceFile("usgs/ETOPO_2022_v1_60s_N90W180_surface.tif");
            }
            if (!etopoFile.exists()) {
                logger.warn("NOAA ETOPO 2022 GeoTIFF file not found in data/sources/usgs/ or data/maps/usgs/.");
                return null;
            }

            long t0 = System.currentTimeMillis();
            float[][] grid = new float[targetH][targetW];

            try (RandomAccessFile raf = new RandomAccessFile(etopoFile, "r")) {
                byte[] header = new byte[8];
                raf.readFully(header);
                boolean isLittleEndian = (header[0] == 'I' && header[1] == 'I');

                long ifdOffset = isLittleEndian
                        ? (header[4] & 0xFFL) | ((header[5] & 0xFFL) << 8) | ((header[6] & 0xFFL) << 16) | ((header[7] & 0xFFL) << 24)
                        : ((header[4] & 0xFFL) << 24) | ((header[5] & 0xFFL) << 16) | ((header[6] & 0xFFL) << 8) | (header[7] & 0xFFL);

                raf.seek(ifdOffset);
                int numEntries = isLittleEndian ? (raf.readUnsignedByte() | (raf.readUnsignedByte() << 8))
                                                : ((raf.readUnsignedByte() << 8) | raf.readUnsignedByte());

                int imgW = 0, imgH = 0, tileW = 0, tileH = 0, compression = 0, predictor = 1;
                long[] tileOffsets = null;
                long[] tileByteCounts = null;

                for (int i = 0; i < numEntries; i++) {
                    byte[] entry = new byte[12];
                    raf.readFully(entry);
                    ByteBuffer bb = ByteBuffer.wrap(entry).order(isLittleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
                    int tag = bb.getShort() & 0xFFFF;
                    int type = bb.getShort() & 0xFFFF;
                    long count = bb.getInt() & 0xFFFFFFFFL;
                    long valOrOffset = bb.getInt() & 0xFFFFFFFFL;

                    if (tag == 256) imgW = (int) valOrOffset;
                    else if (tag == 257) imgH = (int) valOrOffset;
                    else if (tag == 259) compression = (int) valOrOffset;
                    else if (tag == 317) predictor = (int) valOrOffset;
                    else if (tag == 322) tileW = (int) valOrOffset;
                    else if (tag == 323) tileH = (int) valOrOffset;
                    else if (tag == 324) {
                        tileOffsets = new long[(int) count];
                        long savedPos = raf.getFilePointer();
                        raf.seek(valOrOffset);
                        for (int c = 0; c < count; c++) {
                            if (type == 3) {
                                tileOffsets[c] = isLittleEndian ? (raf.readUnsignedByte() | (raf.readUnsignedByte() << 8))
                                                                : ((raf.readUnsignedByte() << 8) | raf.readUnsignedByte());
                            } else if (type == 4) {
                                byte[] buf4 = new byte[4];
                                raf.readFully(buf4);
                                tileOffsets[c] = ByteBuffer.wrap(buf4).order(isLittleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN).getInt() & 0xFFFFFFFFL;
                            }
                        }
                        raf.seek(savedPos);
                    } else if (tag == 325) {
                        tileByteCounts = new long[(int) count];
                        long savedPos = raf.getFilePointer();
                        raf.seek(valOrOffset);
                        for (int c = 0; c < count; c++) {
                            if (type == 3) {
                                tileByteCounts[c] = isLittleEndian ? (raf.readUnsignedByte() | (raf.readUnsignedByte() << 8))
                                                                   : ((raf.readUnsignedByte() << 8) | raf.readUnsignedByte());
                            } else if (type == 4) {
                                byte[] buf4 = new byte[4];
                                raf.readFully(buf4);
                                tileByteCounts[c] = ByteBuffer.wrap(buf4).order(isLittleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN).getInt() & 0xFFFFFFFFL;
                            }
                        }
                        raf.seek(savedPos);
                    }
                }

                if (tileOffsets == null || tileByteCounts == null || imgW <= 0 || imgH <= 0 || tileW <= 0 || tileH <= 0) {
                    logger.warn("Corrupted or unsupported ETOPO TIFF structure.");
                    return grid;
                }

                int numTilesX = (imgW + tileW - 1) / tileW;
                int numTilesY = (imgH + tileH - 1) / tileH;

                byte[] compBuffer = new byte[tileW * tileH * 8];
                byte[] decompBuffer = new byte[tileW * tileH * 4];
                float[] tileFloats = new float[tileW * tileH];
                Inflater inflater = new Inflater();
                int bytesPerRow = tileW * 4;
                ConservativeRasterResampler.IntensiveStreamingAccumulator accum =
                        new ConservativeRasterResampler.IntensiveStreamingAccumulator(imgW, imgH, targetW, targetH);

                try {
                    for (int ty = 0; ty < numTilesY; ty++) {
                        for (int tx = 0; tx < numTilesX; tx++) {
                            int tileIdx = ty * numTilesX + tx;
                            long offset = tileOffsets[tileIdx];
                            int byteCount = (int) tileByteCounts[tileIdx];

                            raf.seek(offset);
                            raf.readFully(compBuffer, 0, byteCount);

                            int decompSize = tileW * tileH * 4;
                            if (compression == 8 || compression == 32946) {
                                inflater.reset();
                                inflater.setInput(compBuffer, 0, byteCount);
                                inflater.inflate(decompBuffer, 0, decompSize);
                            } else {
                                System.arraycopy(compBuffer, 0, decompBuffer, 0, byteCount);
                            }

                            for (int row = 0; row < tileH; row++) {
                                int rowOffset = row * bytesPerRow;
                                if (predictor == 3) {
                                    // Adobe TIFF Tech Note 3 / libtiff fpAcc: continuous horizontal differencing across full row
                                    for (int bi = 1; bi < bytesPerRow; bi++) {
                                        decompBuffer[rowOffset + bi] = (byte) ((decompBuffer[rowOffset + bi] & 0xFF) + (decompBuffer[rowOffset + bi - 1] & 0xFF));
                                    }
                                    for (int col = 0; col < tileW; col++) {
                                        byte b0 = decompBuffer[rowOffset + 0 * tileW + col];
                                        byte b1 = decompBuffer[rowOffset + 1 * tileW + col];
                                        byte b2 = decompBuffer[rowOffset + 2 * tileW + col];
                                        byte b3 = decompBuffer[rowOffset + 3 * tileW + col];
                                        int bits = ((b0 & 0xFF) << 24) | ((b1 & 0xFF) << 16) | ((b2 & 0xFF) << 8) | (b3 & 0xFF);
                                        tileFloats[row * tileW + col] = Float.intBitsToFloat(bits);
                                    }
                                } else {
                                    for (int col = 0; col < tileW; col++) {
                                        int idx = rowOffset + col * 4;
                                        byte b0 = decompBuffer[idx];
                                        byte b1 = decompBuffer[idx + 1];
                                        byte b2 = decompBuffer[idx + 2];
                                        byte b3 = decompBuffer[idx + 3];
                                        int bits = isLittleEndian
                                                ? ((b0 & 0xFF) | ((b1 & 0xFF) << 8) | ((b2 & 0xFF) << 16) | ((b3 & 0xFF) << 24))
                                                : (((b0 & 0xFF) << 24) | ((b1 & 0xFF) << 16) | ((b2 & 0xFF) << 8) | (b3 & 0xFF));
                                        tileFloats[row * tileW + col] = Float.intBitsToFloat(bits);
                                    }
                                }
                            }

                            int minX = tx * tileW;
                            int minY = ty * tileH;
                            int maxX = Math.min(minX + tileW, imgW);
                            int maxY = Math.min(minY + tileH, imgH);
                            accum.addTile(tileFloats, minX, minY, maxX, maxY, tileW);
                        }
                    }
                } finally {
                    inflater.end();
                }

                grid = accum.toGrid();
                logger.info("Direct NOAA ETOPO 2022 relief model ({}x{}) conservatively integrated to {}x{} in {} ms.",
                        imgW, imgH, targetW, targetH, (System.currentTimeMillis() - t0));

                if (targetW == 2048 && targetH == 1024) {
                    cached2048x1024Grid = grid;
                }
                return grid;
            } catch (Exception e) {
                logger.error("Error reading NOAA ETOPO 2022 GeoTIFF: {}", e.getMessage(), e);
                return null;
            }
        }
    }

    /**
     * Reads and bilinearly samples a regional geographic window directly from the native 60-arc-second
     * ($21\,600 \times 10\,800$) NOAA ETOPO 2022 GeoTIFF, decoding only the intersecting TIFF tiles.
     * Supports antimeridian-crossing windows ({@code bounds.wrapsAntimeridian()}).
     *
     * @param bounds  geographic window to extract
     * @param targetW target raster width in pixels
     * @param targetH target raster height in pixels
     * @return elevation matrix {@code [targetH][targetW]} in meters, or {@code null} if ETOPO is unavailable
     */
    public static float[][] loadEtopoWindow(
            RegionalRasterTileRepository.RasterBounds bounds, int targetW, int targetH) {
        if (bounds == null || targetW <= 0 || targetH <= 0) {
            return null;
        }
        File etopoFile = org.ether.society.config.EtherPaths.resolveSourceFile("usgs/ETOPO_2022_v1_60s_N90W180_surface.tif");
        if (!etopoFile.exists()) {
            etopoFile = org.ether.society.config.EtherPaths.resolveSourceFile("usgs/ETOPO_2022_v1_60s_N90W180_bed.tif");
        }
        if (!etopoFile.exists()) {
            logger.warn("NOAA ETOPO 2022 GeoTIFF file not found for windowed extraction.");
            return null;
        }

        long t0 = System.currentTimeMillis();
        float[][] grid = new float[targetH][targetW];

        try (RandomAccessFile raf = new RandomAccessFile(etopoFile, "r")) {
            byte[] header = new byte[8];
            raf.readFully(header);
            boolean isLittleEndian = (header[0] == 'I' && header[1] == 'I');

            long ifdOffset = isLittleEndian
                    ? (header[4] & 0xFFL) | ((header[5] & 0xFFL) << 8) | ((header[6] & 0xFFL) << 16) | ((header[7] & 0xFFL) << 24)
                    : ((header[4] & 0xFFL) << 24) | ((header[5] & 0xFFL) << 16) | ((header[6] & 0xFFL) << 8) | (header[7] & 0xFFL);

            raf.seek(ifdOffset);
            int numEntries = isLittleEndian ? (raf.readUnsignedByte() | (raf.readUnsignedByte() << 8))
                    : ((raf.readUnsignedByte() << 8) | raf.readUnsignedByte());

            int imgW = 0, imgH = 0, tileW = 0, tileH = 0, compression = 0, predictor = 1;
            long[] tileOffsets = null;
            long[] tileByteCounts = null;

            for (int i = 0; i < numEntries; i++) {
                byte[] entry = new byte[12];
                raf.readFully(entry);
                ByteBuffer bb = ByteBuffer.wrap(entry).order(isLittleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
                int tag = bb.getShort() & 0xFFFF;
                int type = bb.getShort() & 0xFFFF;
                long count = bb.getInt() & 0xFFFFFFFFL;
                long valOrOffset = bb.getInt() & 0xFFFFFFFFL;

                if (tag == 256) imgW = (int) valOrOffset;
                else if (tag == 257) imgH = (int) valOrOffset;
                else if (tag == 259) compression = (int) valOrOffset;
                else if (tag == 317) predictor = (int) valOrOffset;
                else if (tag == 322) tileW = (int) valOrOffset;
                else if (tag == 323) tileH = (int) valOrOffset;
                else if (tag == 324) {
                    tileOffsets = readTagArray(raf, valOrOffset, type, (int) count, isLittleEndian);
                } else if (tag == 325) {
                    tileByteCounts = readTagArray(raf, valOrOffset, type, (int) count, isLittleEndian);
                }
            }

            if (tileOffsets == null || tileByteCounts == null || imgW <= 0 || imgH <= 0 || tileW <= 0 || tileH <= 0) {
                logger.warn("Corrupted or unsupported ETOPO TIFF structure during windowed read.");
                return null;
            }

            int numTilesX = (imgW + tileW - 1) / tileW;
            int numTilesY = (imgH + tileH - 1) / tileH;
            int tyStart = Math.clamp((int) Math.floor(((90.0 - bounds.maxLat()) / 180.0) * imgH) / tileH, 0, numTilesY - 1);
            int tyEnd = Math.clamp((int) Math.ceil(((90.0 - bounds.minLat()) / 180.0) * imgH) / tileH, 0, numTilesY - 1);

            java.util.List<int[]> txRanges = new java.util.ArrayList<>(2);
            if (bounds.wrapsAntimeridian()) {
                int txW = Math.clamp((int) Math.floor(((bounds.minLng() + 180.0) / 360.0) * imgW) / tileW, 0, numTilesX - 1);
                int txE = Math.clamp((int) Math.ceil(((bounds.maxLng() + 180.0) / 360.0) * imgW) / tileW, 0, numTilesX - 1);
                txRanges.add(new int[]{txW, numTilesX - 1});
                txRanges.add(new int[]{0, txE});
            } else {
                int txStart = Math.clamp((int) Math.floor(((bounds.minLng() + 180.0) / 360.0) * imgW) / tileW, 0, numTilesX - 1);
                int txEnd = Math.clamp((int) Math.ceil(((bounds.maxLng() + 180.0) / 360.0) * imgW) / tileW, 0, numTilesX - 1);
                txRanges.add(new int[]{txStart, txEnd});
            }

            java.util.Map<Integer, float[]> decodedTiles = new java.util.HashMap<>();
            byte[] compBuffer = new byte[tileW * tileH * 8];
            byte[] decompBuffer = new byte[tileW * tileH * 4];
            Inflater inflater = new Inflater();
            int bytesPerRow = tileW * 4;

            try {
                for (int ty = tyStart; ty <= tyEnd; ty++) {
                    for (int[] range : txRanges) {
                        for (int tx = range[0]; tx <= range[1]; tx++) {
                            int tileIdx = ty * numTilesX + tx;
                            if (decodedTiles.containsKey(tileIdx)) continue;
                            long offset = tileOffsets[tileIdx];
                            int byteCount = (int) tileByteCounts[tileIdx];

                            raf.seek(offset);
                            raf.readFully(compBuffer, 0, byteCount);

                            int decompSize = tileW * tileH * 4;
                            if (compression == 8 || compression == 32946) {
                                inflater.reset();
                                inflater.setInput(compBuffer, 0, byteCount);
                                inflater.inflate(decompBuffer, 0, decompSize);
                            } else {
                                System.arraycopy(compBuffer, 0, decompBuffer, 0, byteCount);
                            }

                            float[] tileFloats = new float[tileW * tileH];
                            for (int row = 0; row < tileH; row++) {
                                int rowOffset = row * bytesPerRow;
                                if (predictor == 3) {
                                    for (int bi = 1; bi < bytesPerRow; bi++) {
                                        decompBuffer[rowOffset + bi] = (byte) ((decompBuffer[rowOffset + bi] & 0xFF)
                                                + (decompBuffer[rowOffset + bi - 1] & 0xFF));
                                    }
                                    for (int col = 0; col < tileW; col++) {
                                        byte b0 = decompBuffer[rowOffset + 0 * tileW + col];
                                        byte b1 = decompBuffer[rowOffset + 1 * tileW + col];
                                        byte b2 = decompBuffer[rowOffset + 2 * tileW + col];
                                        byte b3 = decompBuffer[rowOffset + 3 * tileW + col];
                                        int bits = ((b0 & 0xFF) << 24) | ((b1 & 0xFF) << 16) | ((b2 & 0xFF) << 8) | (b3 & 0xFF);
                                        tileFloats[row * tileW + col] = Float.intBitsToFloat(bits);
                                    }
                                } else {
                                    for (int col = 0; col < tileW; col++) {
                                        int idx = rowOffset + col * 4;
                                        byte b0 = decompBuffer[idx];
                                        byte b1 = decompBuffer[idx + 1];
                                        byte b2 = decompBuffer[idx + 2];
                                        byte b3 = decompBuffer[idx + 3];
                                        int bits = isLittleEndian
                                                ? ((b0 & 0xFF) | ((b1 & 0xFF) << 8) | ((b2 & 0xFF) << 16) | ((b3 & 0xFF) << 24))
                                                : (((b0 & 0xFF) << 24) | ((b1 & 0xFF) << 16) | ((b2 & 0xFF) << 8) | (b3 & 0xFF));
                                        tileFloats[row * tileW + col] = Float.intBitsToFloat(bits);
                                    }
                                }
                            }
                            decodedTiles.put(tileIdx, tileFloats);
                        }
                    }
                }
            } finally {
                inflater.end();
            }

            final int fImgW = imgW, fImgH = imgH, fTileW = tileW, fTileH = tileH, fNumTilesX = numTilesX;
            for (int y = 0; y < targetH; y++) {
                double lat = bounds.pixelCenterLat(y, targetH);
                double gy = Math.clamp((90.0 - lat) / 180.0, 0.0, 1.0) * fImgH - 0.5;
                int y0 = Math.clamp((int) Math.floor(gy), 0, fImgH - 1);
                int y1 = Math.clamp(y0 + 1, 0, fImgH - 1);
                double fy = Math.clamp(gy - Math.floor(gy), 0.0, 1.0);
                for (int x = 0; x < targetW; x++) {
                    double lon = bounds.pixelCenterLon(x, targetW);
                    double gx = Math.clamp((lon + 180.0) / 360.0, 0.0, 1.0) * fImgW - 0.5;
                    int x0 = (((int) Math.floor(gx)) % fImgW + fImgW) % fImgW;
                    int x1 = (x0 + 1) % fImgW;
                    double fx = Math.clamp(gx - Math.floor(gx), 0.0, 1.0);

                    float v00 = sampleTiled(decodedTiles, x0, y0, fTileW, fTileH, fNumTilesX);
                    float v10 = sampleTiled(decodedTiles, x1, y0, fTileW, fTileH, fNumTilesX);
                    float v01 = sampleTiled(decodedTiles, x0, y1, fTileW, fTileH, fNumTilesX);
                    float v11 = sampleTiled(decodedTiles, x1, y1, fTileW, fTileH, fNumTilesX);

                    grid[y][x] = (float) ((1.0 - fx) * (1.0 - fy) * v00
                            + fx * (1.0 - fy) * v10
                            + (1.0 - fx) * fy * v01
                            + fx * fy * v11);
                }
            }

            logger.info("Extracted windowed NOAA ETOPO 2022 60s ({} tiles) to {}x{} in {} ms.",
                    decodedTiles.size(), targetW, targetH, (System.currentTimeMillis() - t0));
            return grid;
        } catch (Exception e) {
            logger.error("Error reading windowed NOAA ETOPO 2022 GeoTIFF: {}", e.getMessage(), e);
            return null;
        }
    }

    private static long[] readTagArray(RandomAccessFile raf, long offset, int type, int count, boolean isLittleEndian) throws Exception {
        long[] arr = new long[count];
        long savedPos = raf.getFilePointer();
        raf.seek(offset);
        for (int c = 0; c < count; c++) {
            if (type == 3) {
                arr[c] = isLittleEndian ? (raf.readUnsignedByte() | (raf.readUnsignedByte() << 8))
                        : ((raf.readUnsignedByte() << 8) | raf.readUnsignedByte());
            } else if (type == 4) {
                byte[] buf4 = new byte[4];
                raf.readFully(buf4);
                arr[c] = ByteBuffer.wrap(buf4).order(isLittleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN).getInt() & 0xFFFFFFFFL;
            }
        }
        raf.seek(savedPos);
        return arr;
    }

    private static float sampleTiled(
            java.util.Map<Integer, float[]> tiles, int px, int py, int tileW, int tileH, int numTilesX) {
        int tx = px / tileW;
        int ty = py / tileH;
        float[] tile = tiles.get(ty * numTilesX + tx);
        if (tile == null) {
            return 0.0f;
        }
        int lx = px - tx * tileW;
        int ly = py - ty * tileH;
        return tile[ly * tileW + lx];
    }

    /**
     * Renders high-precision 16-bit grayscale elevation image ({@link BufferedImage#TYPE_USHORT_GRAY}, [0..65535]) where:
     * <ul>
     *   <li>Bathymetry [-11000m .. 0m] &rarr; [0 .. 31326] (~0.35 m vertical resolution)</li>
     *   <li>Topography [0m .. +8848m] &rarr; [31326 .. 65535] (~0.26 m vertical resolution)</li>
     * </ul>
     * Sea level (0m) is calibrated at normalized datum 0.478 (u16 = 31326).
     */
    public static BufferedImage renderGrayscaleElevationImage(float[][] etopoGrid, int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_USHORT_GRAY);
        short[] data = ((java.awt.image.DataBufferUShort) img.getRaster().getDataBuffer()).getData();
        int idx = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float altM = etopoGrid[y][x];
                double norm;
                if (altM <= 0.0f) {
                    norm = 0.478 * (1.0 + Math.max(-11000.0f, altM) / 11000.0);
                } else {
                    norm = 0.478 + 0.522 * Math.min(1.0, altM / 8848.0);
                }
                int u16 = (int) Math.clamp(Math.round(norm * 65535.0), 0L, 65535L);
                data[idx++] = (short) (u16 & 0xFFFF);
            }
        }
        return img;
    }

    /**
     * Creates a binary land/ocean mask (255=land, 0=ocean) based on elevation relative to sea level.
     * @param seaLevelOffsetMeters Sea level relative to present day (e.g. 0.0 for present, -20.0 to -120.0 for ice ages).
     */
    public static BufferedImage createLandMask(float[][] etopoGrid, int width, int height, double seaLevelOffsetMeters) {
        BufferedImage mask = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        byte[] data = ((java.awt.image.DataBufferByte) mask.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < height; y++) {
            float[] row = etopoGrid[y];
            int base = y * width;
            for (int x = 0; x < width; x++) {
                data[base + x] = (row[x] >= seaLevelOffsetMeters) ? (byte) 0xFF : 0;
            }
        }
        return mask;
    }
}
