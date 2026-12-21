/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import com.uber.h3core.H3Core;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import org.ether.society.database.H3Cell;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.h3.H3Service;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * <h1>H3RasterAggregator</h1>
 * <p>
 * State-of-the-art spherical GIS aggregator transferring equirectangular rasters onto discrete
 * Uber H3 hexagonal meshes ({@link H3Cell}) using resolution-adaptive conservative integration:
 * </p>
 *
 * <ul>
 *   <li><b>Coarse-to-Medium H3 Regime</b> ($\text{pixels}/\text{hex} \ge 1.5$, e.g. $2048\times 1024$ onto H3 Res 0–4):
 *       Full parallel pixel-to-H3 spatial binning (with $2\times 2$ sub-pixel quadrature when $\text{pixels}/\text{hex} &lt; 20$),
 *       guaranteeing deterministic fixed-order reduction and exact spherical area weighting ($\propto \cos\phi$):
 *       <ul>
 *         <li><i>Extensive fields</i> (population density integral): $W_i = \sum_{s \in \text{hex}_i} \rho(s)\,A_{\text{sub}}(s)$,
 *             satisfying $\sum_{i \in \text{Globe}} W_i \equiv \sum_{x,y} \rho(x,y)\,A_{\text{px}}(y)$.</li>
 *         <li><i>Intensive scalar fields</i> (elevation, temperature, rainfall, seasonality, resources):
 *             $\bar{q}_i = \frac{\sum_{s \in \text{hex}_i} q(s)\,A_{\text{sub}}(s)}{\sum_{s \in \text{hex}_i} A_{\text{sub}}(s)}$.</li>
 *         <li><i>Categorical biomes</i>: spherical-area-weighted modal class $\arg\max_b \sum_{s \in \text{hex}_i} \mathbf{1}[b(s)=b]\,A_{\text{sub}}(s)$.</li>
 *       </ul></li>
 *   <li><b>Fine H3 / High-Resolution Regime</b> ($\text{pixels}/\text{hex} &lt; 1.5$, e.g. H3 Res 5–10 regional windows):
 *       7-point hexagonal Gauss-style cubature combined with continuous spherical bilinear interpolation
 *       of raster channels so sub-pixel gradients remain $C^0$-smooth without nearest-neighbor staircasing.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see ConservativeRasterResampler
 */
public final class H3RasterAggregator {

    /** Approximate mean hexagon circumradius in degrees latitude at H3 resolutions 0..10. */
    public static final double[] H3_RADIUS_DEG = H3RasterBinningCoordinator.H3_RADIUS_DEG;

    private H3RasterAggregator() {
        // Pure static GIS aggregator
    }

    /**
     * Unified immutable snapshot of an ARGB raster backed by a flat primitive pixel array
     * and explicit geographic {@link RegionalRasterTileRepository.RasterBounds} (defaulting to global Plate Carrée).
     */
    public record RasterArgbBuffer(
            int width,
            int height,
            int[] argb,
            RegionalRasterTileRepository.RasterBounds bounds) {

        /**
         * Canonical 3-argument constructor defaulting to global Plate Carrée bounds $[-90, 90] \times [-180, 180]$.
         *
         * @param width  raster width in pixels
         * @param height raster height in pixels
         * @param argb   flat pixel array
         */
        public RasterArgbBuffer(int width, int height, int[] argb) {
            this(width, height, argb, RegionalRasterTileRepository.RasterBounds.GLOBAL);
        }

        /**
         * Extracts a flat ARGB (or 16-bit tagged grayscale) pixel buffer from a headless {@link BufferedImage}
         * with global Plate Carrée bounds.
         *
         * @param img source buffered image (may be {@code null})
         * @return extracted buffer, or {@code null} when input is null/empty
         */
        public static RasterArgbBuffer fromBufferedImage(BufferedImage img) {
            return fromBufferedImage(img, RegionalRasterTileRepository.RasterBounds.GLOBAL);
        }

        /**
         * Extracts a flat ARGB (or 16-bit tagged grayscale) pixel buffer from a headless {@link BufferedImage}
         * with explicit geographic {@link RegionalRasterTileRepository.RasterBounds}.
         * Preserves full 16-bit unsigned resolution (65,536 levels) when the source image is
         * {@link BufferedImage#TYPE_USHORT_GRAY}.
         *
         * @param img    source buffered image (may be {@code null})
         * @param bounds geographic bounding box of the raster (defaults to global when {@code null})
         * @return extracted buffer, or {@code null} when input is null/empty
         */
        public static RasterArgbBuffer fromBufferedImage(
                BufferedImage img, RegionalRasterTileRepository.RasterBounds bounds) {
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return null;
            RegionalRasterTileRepository.RasterBounds effectiveBounds =
                    bounds != null ? bounds : RegionalRasterTileRepository.RasterBounds.GLOBAL;
            int w = img.getWidth();
            int h = img.getHeight();
            int[] pixels = new int[w * h];
            if (img.getType() == BufferedImage.TYPE_USHORT_GRAY
                    || (img.getRaster().getNumBands() == 1 && img.getSampleModel().getSampleSize(0) == 16)) {
                var raster = img.getRaster();
                if (raster.getDataBuffer() instanceof java.awt.image.DataBufferUShort dbus) {
                    short[] src = dbus.getData();
                    int len = Math.min(pixels.length, src.length);
                    for (int i = 0; i < len; i++) {
                        pixels[i] = H3RasterBinningCoordinator.USHORT_GRAY_SENTINEL | (src[i] & 0xFFFF);
                    }
                } else {
                    int idx = 0;
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            pixels[idx++] = H3RasterBinningCoordinator.USHORT_GRAY_SENTINEL | (raster.getSample(x, y, 0) & 0xFFFF);
                        }
                    }
                }
                return new RasterArgbBuffer(w, h, pixels, effectiveBounds);
            }
            img.getRGB(0, 0, w, h, pixels, 0, w);
            return new RasterArgbBuffer(w, h, pixels, effectiveBounds);
        }

        /**
         * Extracts a flat ARGB pixel buffer from a JavaFX {@link Image}.
         *
         * @param img source JavaFX image (may be {@code null})
         * @return extracted buffer, or {@code null} when input is null/unreadable
         */
        public static RasterArgbBuffer fromFxImage(Image img) {
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return null;
            PixelReader reader = img.getPixelReader();
            if (reader == null) return null;
            int w = (int) img.getWidth();
            int h = (int) img.getHeight();
            int[] pixels = new int[w * h];
            reader.getPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, w);
            return new RasterArgbBuffer(w, h, pixels, RegionalRasterTileRepository.RasterBounds.GLOBAL);
        }

        /** Samples exact nearest-pixel ARGB integer at spherical coordinates (lat, lon). */
        public int sampleNearestArgb(double lat, double lon) {
            RegionalRasterTileRepository.RasterBounds b =
                    bounds != null ? bounds : RegionalRasterTileRepository.RasterBounds.GLOBAL;
            double u = b.toU(lon);
            double v = b.toV(lat);
            int px = Math.min((int) (u * width), width - 1);
            int py = Math.min((int) (v * height), height - 1);
            return argb[py * width + px];
        }

        /** Bilinearly samples a scalar channel extractor at spherical coordinates (lat, lon). */
        public double sampleBilinearChannel(double lat, double lon, IntToDoubleScalar extractor) {
            RegionalRasterTileRepository.RasterBounds b =
                    bounds != null ? bounds : RegionalRasterTileRepository.RasterBounds.GLOBAL;
            double gx = b.toU(lon) * width - 0.5;
            double gy = b.toV(lat) * height - 0.5;

            int x0 = (int) Math.floor(gx);
            int y0 = (int) Math.floor(gy);
            double fx = gx - x0;
            double fy = gy - y0;

            int ix0;
            int ix1;
            if (b.isGlobal()) {
                ix0 = ((x0 % width) + width) % width;
                ix1 = (((x0 + 1) % width) + width) % width;
            } else {
                ix0 = Math.clamp(x0, 0, width - 1);
                ix1 = Math.clamp(x0 + 1, 0, width - 1);
            }
            int iy0 = Math.clamp(y0, 0, height - 1);
            int iy1 = Math.clamp(y0 + 1, 0, height - 1);

            double v00 = extractor.apply(argb[iy0 * width + ix0]);
            double v10 = extractor.apply(argb[iy0 * width + ix1]);
            double v01 = extractor.apply(argb[iy1 * width + ix0]);
            double v11 = extractor.apply(argb[iy1 * width + ix1]);

            return (1.0 - fx) * (1.0 - fy) * v00
                    + fx * (1.0 - fy) * v10
                    + (1.0 - fx) * fy * v01
                    + fx * fy * v11;
        }
    }

    @FunctionalInterface
    public interface IntToDoubleScalar {
        double apply(int argb);
    }

    /**
     * Aggregates an empirical demographic density raster onto a target list of H3 cells,
     * integrating density over each hexagon's spherical footprint ($\iint_{\text{hex}} \rho\,dA$).
     * Falls back seamlessly to 7-point bilinear hexagonal cubature $\times \text{cellAreaKm2}$
     * for ultra-fine regional H3 resolutions or non-H3 synthetic cells.
     *
     * @param densityImg empirical population density raster (grayscale brightness $\in [0, 1]$)
     * @param cells      target list of simulation cells
     * @return deterministic array of integrated areal weights aligned with {@code cells} indices
     */
    public static double[] aggregateDensityWeights(BufferedImage densityImg, List<H3Cell> cells) {
        return aggregateDensityInternal(densityImg, RegionalRasterTileRepository.RasterBounds.GLOBAL, cells, false);
    }

    /**
     * Aggregates a bounded regional or global empirical demographic density raster onto H3 cells.
     *
     * @param densityImg empirical population density raster
     * @param bounds     geographic bounds of the raster
     * @param cells      target list of simulation cells
     * @return deterministic array of integrated areal weights aligned with {@code cells} indices
     */
    public static double[] aggregateDensityWeights(
            BufferedImage densityImg, RegionalRasterTileRepository.RasterBounds bounds, List<H3Cell> cells) {
        return aggregateDensityInternal(densityImg, bounds, cells, false);
    }

    /**
     * Aggregates an empirical density raster onto a target list of H3 cells, returning the
     * area-weighted mean normalized density $\bar{\rho}_i = \frac{\iint_{\text{hex}_i} \rho\,dA}{\iint_{\text{hex}_i} dA} \in [0, 1]$
     * per hexagon for metrology and cellular-to-raster comparison.
     *
     * @param densityImg empirical population density raster (grayscale brightness $\in [0, 1]$)
     * @param cells      target list of simulation cells
     * @return deterministic array of mean densities $\in [0, 1]$ aligned with {@code cells} indices
     */
    public static double[] aggregateDensityMeans(BufferedImage densityImg, List<H3Cell> cells) {
        return aggregateDensityInternal(densityImg, RegionalRasterTileRepository.RasterBounds.GLOBAL, cells, true);
    }

    /**
     * Aggregates a bounded regional or global density raster onto H3 cells, returning mean density per hexagon.
     *
     * @param densityImg empirical population density raster
     * @param bounds     geographic bounds of the raster
     * @param cells      target list of simulation cells
     * @return deterministic array of mean densities aligned with {@code cells} indices
     */
    public static double[] aggregateDensityMeans(
            BufferedImage densityImg, RegionalRasterTileRepository.RasterBounds bounds, List<H3Cell> cells) {
        return aggregateDensityInternal(densityImg, bounds, cells, true);
    }

    /**
     * Aggregates any normalized 8-bit or 16-bit grayscale channel raster onto H3 cells as mean values in {@code [0, 1]}
     * (without HYDE population density decoding).
     *
     * @param channelImg scalar grayscale raster
     * @param cells      target list of simulation cells
     * @return mean normalized scalar per cell in {@code [0, 1]}
     */
    public static double[] aggregateNormalizedScalarMeans(BufferedImage channelImg, List<H3Cell> cells) {
        return aggregateNormalizedScalarMeans(channelImg, RegionalRasterTileRepository.RasterBounds.GLOBAL, cells);
    }

    /**
     * Aggregates a bounded regional or global normalized grayscale channel raster onto H3 cells in {@code [0, 1]}.
     *
     * @param channelImg scalar grayscale raster
     * @param bounds     geographic bounds of the raster
     * @param cells      target list of simulation cells
     * @return mean normalized scalar per cell in {@code [0, 1]}
     */
    public static double[] aggregateNormalizedScalarMeans(
            BufferedImage channelImg, RegionalRasterTileRepository.RasterBounds bounds, List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) return new double[0];
        double[] out = new double[cells.size()];
        RasterArgbBuffer buf = RasterArgbBuffer.fromBufferedImage(channelImg, bounds);
        if (buf == null) return out;
        H3RasterBinningCoordinator.GridTopology topo = H3RasterBinningCoordinator.analyzeTopology(cells, buf.width(), buf.height());
        int res = Math.clamp(topo.h3Res() >= 0 ? topo.h3Res() : 4, 0, 15);
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            if (c != null && c.getLatitude() != null && c.getLongitude() != null) {
                out[i] = evaluateScalarCubature(buf, c.getLatitude(), c.getLongitude(), res,
                        H3RasterBinningCoordinator::argbToGrayNorm);
            }
        }
        return out;
    }

    private static double[] aggregateDensityInternal(
            BufferedImage densityImg, RegionalRasterTileRepository.RasterBounds bounds, List<H3Cell> cells, boolean returnMean) {
        if (cells == null || cells.isEmpty()) return new double[0];
        double[] out = new double[cells.size()];
        RasterArgbBuffer buf = RasterArgbBuffer.fromBufferedImage(densityImg, bounds);
        if (buf == null) return out;

        boolean isGlobal = buf.bounds() == null || buf.bounds().isGlobal();
        H3RasterBinningCoordinator.GridTopology topo = H3RasterBinningCoordinator.analyzeTopology(cells, buf.width(), buf.height());
        if (isGlobal && topo.usePixelBinning()) {
            double[] sumW = new double[cells.size()], sumArea = new double[cells.size()];
            H3RasterBinningCoordinator.binDensityPixelsToCells(buf, topo, sumW, sumArea);

            for (int i = 0; i < cells.size(); i++) {
                H3Cell c = cells.get(i);
                if (sumArea[i] > 0.0) {
                    out[i] = returnMean ? (sumW[i] / sumArea[i]) : sumW[i];
                } else if (c != null && c.getLatitude() != null && c.getLongitude() != null) {
                    double meanRho = evaluateScalarCubature(buf, c.getLatitude(), c.getLongitude(), topo.h3Res(),
                            H3RasterBinningCoordinator::argbToDensityKm2);
                    if (returnMean) {
                        out[i] = meanRho;
                    } else {
                        long h3Idx = c.getH3Index() != null ? c.getH3Index() : 0L;
                        double areaKm2 = (h3Idx != 0L)
                                ? org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, 0.0)
                                : org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(
                                        Math.clamp(topo.h3Res() >= 0 ? topo.h3Res() : 4, 0, 15));
                        out[i] = meanRho * areaKm2;
                    }
                }
            }
            return out;
        }

        // Fine resolution / synthetic grid fallback: 7-point bilinear cubature over exact per-cell 2D spherical geodesic footprint
        int res = Math.max(0, Math.min(15, topo.h3Res() >= 0 ? topo.h3Res() : 4));
        double fallbackMeanAreaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(res);
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            if (c == null || c.getLatitude() == null || c.getLongitude() == null) continue;
            double meanRho = evaluateScalarCubature(buf, c.getLatitude(), c.getLongitude(), Math.min(10, res),
                    H3RasterBinningCoordinator::argbToDensityKm2);
            if (returnMean) {
                out[i] = meanRho;
            } else {
                long h3Idx = c.getH3Index() != null ? c.getH3Index() : 0L;
                double hexSphericalAreaKm2 = (h3Idx != 0L)
                        ? org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, 0.0)
                        : fallbackMeanAreaKm2;
                out[i] = meanRho * hexSphericalAreaKm2;
            }
        }
        return out;
    }

    /**
     * Computes the exact global spherical area integral of a density raster across all pixels:
     * $$W_{\text{globe}} = \sum_{y=0}^{h-1} A_{\text{px}}(y) \sum_{x=0}^{w-1} \rho(x, y)$$
     * Mathematically invariant with respect to H3 grid resolution for resolution-independent
     * conservation in windowed regional simulations.
     *
     * @param densityImg empirical population density raster
     * @return global spherical-area-weighted integral
     */
    public static double computeGlobalDensityIntegral(BufferedImage densityImg) {
        RasterArgbBuffer buf = RasterArgbBuffer.fromBufferedImage(densityImg);
        if (buf == null) return 0.0;

        int w = buf.width();
        int h = buf.height();
        int[] px = buf.argb();
        double total = 0.0;

        for (int y = 0; y < h; y++) {
            double pxArea = ConservativeRasterResampler.sphericalPixelAreaKm2(y, w, h);
            int rowOff = y * w;
            double rowSum = 0.0;
            for (int x = 0; x < w; x++) {
                rowSum += H3RasterBinningCoordinator.argbToDensityKm2(px[rowOff + x]);
            }
            total += rowSum * pxArea;
        }
        return total;
    }

    /**
     * Maps any combination of equirectangular raster layers (elevation, biomes, resources, climate,
     * precipitation, seasonality) onto {@link H3Cell}s via spherical-area-weighted conservative binning
     * or 7-point bilinear hexagonal cubature.
     */
    public static void mapRastersToCells(
            List<H3Cell> cells,
            RasterArgbBuffer elevBuf,
            RasterArgbBuffer biomeBuf,
            RasterArgbBuffer resBuf,
            RasterArgbBuffer climateBuf,
            RasterArgbBuffer rainBuf,
            RasterArgbBuffer seasonBuf,
            double minAlt,
            double maxAlt) {
        if (cells == null || cells.isEmpty()) return;

        // Reference raster dimensions (preferring highest-resolution non-null layer)
        int refW = 0, refH = 0;
        boolean allGlobal = true;
        RasterArgbBuffer[] allBufs = {elevBuf, biomeBuf, resBuf, climateBuf, rainBuf, seasonBuf};
        for (RasterArgbBuffer b : allBufs) {
            if (b != null) {
                if (b.bounds() != null && !b.bounds().isGlobal()) {
                    allGlobal = false;
                }
                if (b.width() * b.height() > refW * refH) {
                    refW = b.width();
                    refH = b.height();
                }
            }
        }
        if (refW == 0 || refH == 0) return;

        H3RasterBinningCoordinator.GridTopology topo = H3RasterBinningCoordinator.analyzeTopology(cells, refW, refH);
        int n = cells.size();

        double[] sumElev = null, areaElev = null, sumR = null, sumG = null, sumB = null, areaRes = null;
        double[] sumTemp = null, areaClim = null, sumClimRain = null, sumRain = null, areaRain = null, sumSeas = null, areaSeas = null;
        double[][] biomeAreas = null;
        if (allGlobal && topo.usePixelBinning()) {
            sumElev = elevBuf != null ? new double[n] : null; areaElev = elevBuf != null ? new double[n] : null;
            biomeAreas = biomeBuf != null ? new double[n][Biome.VALUES.length] : null;
            sumR = resBuf != null ? new double[n] : null; sumG = resBuf != null ? new double[n] : null;
            sumB = resBuf != null ? new double[n] : null; areaRes = resBuf != null ? new double[n] : null;
            sumTemp = climateBuf != null ? new double[n] : null; areaClim = climateBuf != null ? new double[n] : null;
            sumClimRain = (climateBuf != null && rainBuf == null) ? new double[n] : null;
            sumRain = rainBuf != null ? new double[n] : null; areaRain = rainBuf != null ? new double[n] : null;
            sumSeas = seasonBuf != null ? new double[n] : null; areaSeas = seasonBuf != null ? new double[n] : null;
            H3RasterBinningCoordinator.binAllLayersToCells(topo, refW, refH, elevBuf, minAlt, maxAlt, sumElev, areaElev,
                    biomeBuf, biomeAreas, resBuf, sumR, sumG, sumB, areaRes,
                    climateBuf, sumTemp, sumClimRain, areaClim, rainBuf, sumRain, areaRain, seasonBuf, sumSeas, areaSeas);
        }

        int res = Math.clamp(topo.h3Res() >= 0 ? topo.h3Res() : 4, 0, 10);
        for (int i = 0; i < n; i++) {
            H3Cell cell = cells.get(i);
            if (cell == null) continue;
            double lat = cell.getLatitudeOr(Double.NaN), lng = cell.getLongitudeOr(Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lng)) continue;

            if (elevBuf != null) {
                cell.setElevation((areaElev != null && areaElev[i] > 0.0) ? (sumElev[i] / areaElev[i])
                        : evaluateScalarCubature(elevBuf, lat, lng, res, argb -> PlanetPreset.waterLevelToMeters(argbToMaxChannelNorm(argb), minAlt, maxAlt)));
            }
            if (biomeBuf != null) {
                Biome modal = biomeAreas != null ? selectModalBiome(biomeAreas[i]) : null;
                cell.setBiome(modal != null ? modal : evaluateBiomeCubature(biomeBuf, lat, lng, res));
            } else if (elevBuf != null) {
                applyElevationDerivedBiome(cell, maxAlt);
            }
            if (resBuf != null) {
                boolean binned = areaRes != null && areaRes[i] > 0.0;
                double rNorm = binned ? (sumR[i] / areaRes[i]) : evaluateScalarCubature(resBuf, lat, lng, res, argb -> ((argb >> 16) & 0xFF) / 255.0);
                double gNorm = binned ? (sumG[i] / areaRes[i]) : evaluateScalarCubature(resBuf, lat, lng, res, argb -> ((argb >> 8) & 0xFF) / 255.0);
                double bNorm = binned ? (sumB[i] / areaRes[i]) : evaluateScalarCubature(resBuf, lat, lng, res, argb -> (argb & 0xFF) / 255.0);
                applyResourceNorms(cell, rNorm, gNorm, bNorm);
            }
            if (climateBuf != null) {
                boolean binned = areaClim != null && areaClim[i] > 0.0;
                cell.setTemperature(binned ? (sumTemp[i] / areaClim[i])
                        : evaluateScalarCubature(climateBuf, lat, lng, res, argb -> -50.0 + H3RasterBinningCoordinator.argbToRedOrGrayNorm(argb) * 100.0));
                if (rainBuf == null) {
                    cell.setRainfall(binned ? (sumClimRain[i] / areaClim[i])
                            : evaluateScalarCubature(climateBuf, lat, lng, res, argb -> (((argb >> 8) & 0xFF) / 255.0) * 3000.0));
                }
            }
            if (rainBuf != null) {
                cell.setRainfall((areaRain != null && areaRain[i] > 0.0) ? (sumRain[i] / areaRain[i])
                        : evaluateScalarCubature(rainBuf, lat, lng, res, argb -> {
                            double rNorm = argbToMaxChannelNorm(argb);
                            return rNorm * rNorm * 4000.0;
                        }));
            }
            if (seasonBuf != null) {
                double seasonalDelta = (areaSeas != null && areaSeas[i] > 0.0) ? (sumSeas[i] / areaSeas[i])
                        : evaluateScalarCubature(seasonBuf, lat, lng, res, argb -> 1.0 + argbToMaxChannelNorm(argb) * 60.0);
                // Store normalized seasonality [0, 1] without corrupting mean annual temperature
                cell.setSeasonality(Math.clamp(seasonalDelta / 60.0, 0.0, 1.0));
            }
        }
    }

    // -------------------------------------------------------------------------
    // 7-Point Hexagonal Cubature + Bilinear Continuous Interpolation
    // -------------------------------------------------------------------------

    private static double evaluateScalarCubature(
            RasterArgbBuffer buf, double lat, double lon, int res, IntToDoubleScalar extractor) {
        double radiusDeg = H3_RADIUS_DEG[Math.clamp(res, 0, H3_RADIUS_DEG.length - 1)] * 0.6;
        double cosLat = Math.max(0.15, Math.cos(Math.toRadians(lat)));

        double sum = 0.25 * buf.sampleBilinearChannel(lat, lon, extractor);
        for (int k = 0; k < 6; k++) {
            double ang = k * (Math.PI / 3.0);
            double sLat = Math.clamp(lat + radiusDeg * Math.sin(ang), -89.99, 89.99);
            double sLon = normalizeLon(lon + (radiusDeg / cosLat) * Math.cos(ang));
            sum += 0.125 * buf.sampleBilinearChannel(sLat, sLon, extractor);
        }
        return sum;
    }

    private static Biome evaluateBiomeCubature(RasterArgbBuffer buf, double lat, double lon, int res) {
        double radiusDeg = H3_RADIUS_DEG[Math.clamp(res, 0, H3_RADIUS_DEG.length - 1)] * 0.6;
        double cosLat = Math.max(0.15, Math.cos(Math.toRadians(lat)));

        double[] votes = new double[Biome.VALUES.length];
        Biome centerBiome = ImageMapLoader.matchBiomeArgb(buf.sampleNearestArgb(lat, lon));
        votes[centerBiome.ordinal()] += 0.251; // Slight tie-breaker favors centroid

        for (int k = 0; k < 6; k++) {
            double ang = k * (Math.PI / 3.0);
            double sLat = Math.clamp(lat + radiusDeg * Math.sin(ang), -89.99, 89.99);
            double sLon = normalizeLon(lon + (radiusDeg / cosLat) * Math.cos(ang));
            Biome ringBiome = ImageMapLoader.matchBiomeArgb(buf.sampleNearestArgb(sLat, sLon));
            votes[ringBiome.ordinal()] += 0.125;
        }
        Biome best = selectModalBiome(votes);
        return best != null ? best : centerBiome;
    }

    private static Biome selectModalBiome(double[] votes) {
        Biome best = null;
        double bestW = 0.0;
        for (int b = 0; b < Biome.VALUES.length; b++) {
            if (votes[b] > bestW) {
                bestW = votes[b];
                best = Biome.VALUES[b];
            }
        }
        return best;
    }

    private static void applyElevationDerivedBiome(H3Cell cell, double maxAlt) {
        double elev = cell.getElevation() != null ? cell.getElevation() : 0.0;
        if (elev < 0) cell.setBiome(Biome.OCEAN);
        else if (elev > 0.85 * maxAlt) cell.setBiome(Biome.SNOW);
        else if (elev > 0.65 * maxAlt) cell.setBiome(Biome.MOUNTAINS);
        else if (elev > 0.35 * maxAlt) cell.setBiome(Biome.HILLS);
        else cell.setBiome(Biome.PLAINS);
    }

    private static void applyResourceNorms(H3Cell cell, double rNorm, double gNorm, double bNorm) {
        double areaScale = Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(cell, 0.0)
                / org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2);
        cell.setResourceMetal(rNorm * 1000.0 * areaScale);
        cell.setResourceClay((0.25 + 0.75 * (rNorm * 0.5 + gNorm * 0.5)) * 350_000.0 * areaScale);
        cell.setWoodResource(gNorm * 1000.0 * areaScale);
        cell.setBiomassNatural(gNorm * 1000.0 * areaScale);
        cell.setFoodResource(gNorm * 500.0 * areaScale);
        cell.setWaterResource(bNorm * 1000.0 * areaScale);
        cell.setBiomassFish(bNorm * 1000.0 * areaScale);
    }

    static int sampleNormalized(RasterArgbBuffer buf, double u, double v) {
        return H3RasterBinningCoordinator.sampleNormalized(buf, u, v);
    }

    public static double argbToGrayNorm(int argb) {
        return H3RasterBinningCoordinator.argbToGrayNorm(argb);
    }

    public static double argbToMaxChannelNorm(int argb) {
        return H3RasterBinningCoordinator.argbToMaxChannelNorm(argb);
    }

    public static double normalizeLon(double lon) {
        return H3RasterBinningCoordinator.normalizeLon(lon);
    }
}
