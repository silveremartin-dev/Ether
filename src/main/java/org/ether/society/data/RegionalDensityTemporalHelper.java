/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.data.RegionalRasterTileRepository.BoundedRaster;
import org.ether.society.data.RegionalRasterTileRepository.RegionDescriptor;
import org.ether.society.model.Scenario;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * <h1>RegionalDensityTemporalHelper</h1>
 * <p>
 * Stateless temporal resolution helper for high-resolution regional demographic density rasters,
 * unified directly with Ether's canonical {@link TemporalTensorRepository.DataFallbackStrategy}.
 * </p>
 *
 * <h2>Anti-Catastrophe Pre-Anticipation Guard</h2>
 * <p>
 * When {@link TemporalTensorRepository.DataFallbackStrategy#CONTINUOUS_INTERPOLATION} brackets two
 * regional epochs $t_1 &lt; t &lt; t_2$ across a sudden demographic collapse ($M(t_2) &lt; 0.85\,M(t_1)$,
 * such as a pandemic, Bronze Age collapse, Columbian shock, or impact), this helper holds $t_1$
 * ({@code PREVIOUS_EARLIER_EPOCH}) so future shocks are never bled backward in time.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RegionalRasterTileRepository
 * @see TemporalTensorRepository.DataFallbackStrategy
 */
public final class RegionalDensityTemporalHelper {

    /** Fractional regional mass threshold below which an epoch interval is treated as a discontinuous shock. */
    private static final double CATASTROPHE_RETENTION_THRESHOLD = 0.85;

    private RegionalDensityTemporalHelper() {
        // Pure stateless helper
    }

    /**
     * Loads a high-resolution regional demographic {@code density} raster for any arbitrary intermediate
     * year {@code targetYear} using {@code CONTINUOUS_INTERPOLATION} with anti-catastrophe protection.
     *
     * @param planetKey  canonical planet key (e.g. {@code "earth"})
     * @param scenario   windowed scenario
     * @param targetYear exact evaluation year
     * @return resolved {@link BoundedRaster}, or {@code null} if no covering region exists
     */
    public static BoundedRaster loadInterpolatedRegionalDensity(String planetKey, Scenario scenario, long targetYear) {
        return loadInterpolatedRegionalDensity(
                planetKey, scenario, targetYear, TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION);
    }

    /**
     * Loads a regional demographic {@code density} raster using the specified {@link TemporalTensorRepository.DataFallbackStrategy}.
     *
     * @param planetKey  canonical planet key
     * @param scenario   windowed scenario
     * @param targetYear exact evaluation year
     * @param strategy   canonical Ether temporal fallback strategy
     * @return resolved {@link BoundedRaster}, or {@code null} if absent
     */
    public static BoundedRaster loadInterpolatedRegionalDensity(
            String planetKey,
            Scenario scenario,
            long targetYear,
            TemporalTensorRepository.DataFallbackStrategy strategy) {
        if (scenario == null || !scenario.isClippingEnabled()) {
            return null;
        }
        return loadInterpolatedRegionalDensity(
                RegionalRasterTileRepository.resolveRegionsRoot(planetKey),
                scenario.getPresetKey(),
                scenario.getMinLat(),
                scenario.getMaxLat(),
                scenario.getMinLng(),
                scenario.getMaxLng(),
                targetYear,
                strategy);
    }

    /**
     * Loads an exact or causally interpolated regional {@code density} raster from an explicit regions root.
     *
     * @param regionsRoot root directory containing regional tile folders
     * @param presetKey   optional scenario preset key
     * @param minLat      scenario southern latitude bound
     * @param maxLat      scenario northern latitude bound
     * @param minLng      scenario western longitude bound
     * @param maxLng      scenario eastern longitude bound
     * @param targetYear  exact evaluation year
     * @return resolved {@link BoundedRaster}, or {@code null} if absent
     */
    public static BoundedRaster loadInterpolatedRegionalDensity(
            Path regionsRoot,
            String presetKey,
            double minLat,
            double maxLat,
            double minLng,
            double maxLng,
            long targetYear) {
        return loadInterpolatedRegionalDensity(
                regionsRoot, presetKey, minLat, maxLat, minLng, maxLng, targetYear,
                TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION);
    }

    /**
     * Loads an exact or strategy-resolved regional {@code density} raster from an explicit regions root.
     *
     * @param regionsRoot root directory containing regional tile folders
     * @param presetKey   optional scenario preset key
     * @param minLat      scenario southern latitude bound
     * @param maxLat      scenario northern latitude bound
     * @param minLng      scenario western longitude bound
     * @param maxLng      scenario eastern longitude bound
     * @param targetYear  exact evaluation year
     * @param strategy    canonical Ether {@link TemporalTensorRepository.DataFallbackStrategy}
     * @return resolved {@link BoundedRaster}, or {@code null} if absent
     */
    public static BoundedRaster loadInterpolatedRegionalDensity(
            Path regionsRoot,
            String presetKey,
            double minLat,
            double maxLat,
            double minLng,
            double maxLng,
            long targetYear,
            TemporalTensorRepository.DataFallbackStrategy strategy) {
        if (regionsRoot == null || !Files.isDirectory(regionsRoot)) {
            return null;
        }
        TemporalTensorRepository.DataFallbackStrategy effectiveStrategy = strategy != null
                ? strategy
                : TemporalTensorRepository.DataFallbackStrategy.PREVIOUS_EARLIER_EPOCH;
        List<RegionDescriptor> matching = RegionalRasterTileRepository.findCoveringRegions(
                regionsRoot, presetKey, minLat, maxLat, minLng, maxLng);

        for (RegionDescriptor candidate : matching) {
            List<Long> epochs = RegionalRasterTileRepository.listNumericEpochs(candidate.directory());
            if (epochs.isEmpty()) {
                BoundedRaster fallback = RegionalRasterTileRepository.loadLayerFromRegion(candidate, targetYear, "density");
                if (fallback != null) return fallback;
                continue;
            }
            Long lower = null;
            Long upper = null;
            for (long ep : epochs) {
                if (ep <= targetYear) lower = ep;
                if (ep >= targetYear && upper == null) upper = ep;
            }

            if (effectiveStrategy == TemporalTensorRepository.DataFallbackStrategy.PREVIOUS_EARLIER_EPOCH) {
                long chosen = (lower != null) ? lower : epochs.get(0);
                Path f = RegionalRasterTileRepository.findLayerFileInDirectory(
                        candidate.directory().resolve(String.valueOf(chosen)), candidate.regionKey(), chosen, "density");
                BoundedRaster r = RegionalRasterTileRepository.loadBoundedImage(
                        f, candidate.bounds(), candidate.regionKey(), "density", chosen);
                if (r != null) return r;
            }

            if (effectiveStrategy == TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION
                    && lower != null && upper != null && !lower.equals(upper)) {
                Path fLo = RegionalRasterTileRepository.findLayerFileInDirectory(
                        candidate.directory().resolve(String.valueOf(lower)), candidate.regionKey(), lower, "density");
                Path fHi = RegionalRasterTileRepository.findLayerFileInDirectory(
                        candidate.directory().resolve(String.valueOf(upper)), candidate.regionKey(), upper, "density");
                BoundedRaster rLo = RegionalRasterTileRepository.loadBoundedImage(
                        fLo, candidate.bounds(), candidate.regionKey(), "density", lower);
                BoundedRaster rHi = RegionalRasterTileRepository.loadBoundedImage(
                        fHi, candidate.bounds(), candidate.regionKey(), "density", upper);
                if (rLo != null && rHi != null
                        && rLo.image().getWidth() == rHi.image().getWidth()
                        && rLo.image().getHeight() == rHi.image().getHeight()) {
                    double massLo = estimateTotalDensitySum(rLo.image());
                    double massHi = estimateTotalDensitySum(rHi.image());
                    if (massLo > 0.0 && massHi < CATASTROPHE_RETENTION_THRESHOLD * massLo) {
                        return rLo;
                    }
                    double alpha = (double) (targetYear - lower) / (double) (upper - lower);
                    BufferedImage blended = interpolate16BitDensityImages(rLo.image(), rHi.image(), alpha);
                    return new BoundedRaster(blended, rLo.bounds(), rLo.sourcePath(),
                            candidate.regionKey(), "density", targetYear);
                }
            }
            BoundedRaster nearest = RegionalRasterTileRepository.loadLayerFromRegion(candidate, targetYear, "density");
            if (nearest != null) {
                return nearest;
            }
        }
        return null;
    }

    private static double estimateTotalDensitySum(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        double sum = 0.0;
        if (img.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferUShort dbus) {
            short[] s = dbus.getData();
            for (short v : s) {
                int u16 = v & 0xFFFF;
                if (u16 > 0) sum += Hyde34GridReader.decodeU16ToDensityKm2(u16);
            }
        } else {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    sum += Hyde34GridReader.samplePixelDensityKm2(img, x, y);
                }
            }
        }
        return sum;
    }

    private static BufferedImage interpolate16BitDensityImages(BufferedImage imgLo, BufferedImage imgHi, double alpha) {
        int w = imgLo.getWidth();
        int h = imgLo.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_USHORT_GRAY);
        short[] dst = ((java.awt.image.DataBufferUShort) out.getRaster().getDataBuffer()).getData();
        double oneMinus = 1.0 - alpha;

        boolean fastLo = imgLo.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferUShort;
        boolean fastHi = imgHi.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferUShort;
        if (fastLo && fastHi) {
            short[] sLo = ((java.awt.image.DataBufferUShort) imgLo.getRaster().getDataBuffer()).getData();
            short[] sHi = ((java.awt.image.DataBufferUShort) imgHi.getRaster().getDataBuffer()).getData();
            int len = Math.min(dst.length, Math.min(sLo.length, sHi.length));
            for (int i = 0; i < len; i++) {
                double dLo = Hyde34GridReader.decodeU16ToDensityKm2(sLo[i] & 0xFFFF);
                double dHi = Hyde34GridReader.decodeU16ToDensityKm2(sHi[i] & 0xFFFF);
                dst[i] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(oneMinus * dLo + alpha * dHi) & 0xFFFF);
            }
        } else {
            int idx = 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double dLo = Hyde34GridReader.samplePixelDensityKm2(imgLo, x, y);
                    double dHi = Hyde34GridReader.samplePixelDensityKm2(imgHi, x, y);
                    dst[idx++] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(oneMinus * dLo + alpha * dHi) & 0xFFFF);
                }
            }
        }
        return out;
    }
}
