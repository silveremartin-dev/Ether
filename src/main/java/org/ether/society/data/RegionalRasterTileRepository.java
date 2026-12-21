/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.ether.society.config.EtherPaths;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * <h1>RegionalRasterTileRepository</h1>
 * <p>
 * Discovery, georeferencing, and loading repository for arbitrary-resolution regional windowed rasters
 * stored under {@code data/maps/ether/<planet>/regions/<regionKey>/}.
 * </p>
 *
 * <h2>Supported Georeferencing Formats</h2>
 * <ul>
 *   <li><b>Manifest-driven regional tiles</b>: {@code region_manifest.json} declaring geographic
 *       bounds ({@code minLat}, {@code maxLat}, {@code minLng}, {@code maxLng}), compatible scenario
 *       preset keys, available epochs, and layer tags.</li>
 *   <li><b>ESRI World Files (arbitrary custom resolution)</b>: Companion {@code .pgw}, {@code .tfw},
 *       or {@code .wld} files placed alongside any PNG raster override per-layer bounds automatically,
 *       allowing users to import any custom raster layer at any resolution without code changes.</li>
 * </ul>
 *
 * <p>
 * Antimeridian-crossing windows (where {@code minLng > maxLng}, such as Beringia
 * {@code [140°, -120°]}) are natively supported across containment checks, UV coordinate mapping,
 * and ESRI World File parsing.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see H3RasterAggregator
 */
public final class RegionalRasterTileRepository {

    private static final Logger logger = LoggerFactory.getLogger(RegionalRasterTileRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<Path, List<RegionDescriptor>> CATALOG_CACHE = new ConcurrentHashMap<>();

    private RegionalRasterTileRepository() {
        // Pure static repository
    }

    /**
     * Geographic bounding box of an equirectangular raster in WGS84 degrees.
     * Supports antimeridian-crossing windows where {@code minLng > maxLng} (e.g. {@code 140°E .. 120°W}).
     *
     * @param minLat southern edge latitude in degrees $[-90, 90]$
     * @param maxLat northern edge latitude in degrees $[-90, 90]$
     * @param minLng western edge longitude in degrees $[-180, 180]$
     * @param maxLng eastern edge longitude in degrees $[-180, 180]$
     */
    public record RasterBounds(double minLat, double maxLat, double minLng, double maxLng) {

        /** Full-globe Plate Carrée bounds $[-90, 90] \times [-180, 180]$. */
        public static final RasterBounds GLOBAL = new RasterBounds(-90.0, 90.0, -180.0, 180.0);

        /**
         * Returns {@code true} if these bounds span the entire globe.
         *
         * @return {@code true} for full-globe rasters
         */
        public boolean isGlobal() {
            return minLat <= -89.999 && maxLat >= 89.999 && !wrapsAntimeridian()
                    && minLng <= -179.999 && maxLng >= 179.999;
        }

        /**
         * Returns {@code true} when the horizontal window crosses the $\pm 180^\circ$ antimeridian.
         *
         * @return {@code true} when {@code minLng > maxLng}
         */
        public boolean wrapsAntimeridian() {
            return minLng > maxLng;
        }

        /**
         * Returns the latitudinal span in degrees.
         *
         * @return positive latitude span in degrees
         */
        public double latSpan() {
            return Math.max(1.0e-9, maxLat - minLat);
        }

        /**
         * Returns the longitudinal span in degrees (accounting for antimeridian wrap).
         *
         * @return positive longitude span in degrees in $(0, 360]$
         */
        public double lngSpan() {
            double span = wrapsAntimeridian() ? (360.0 - minLng + maxLng) : (maxLng - minLng);
            return Math.max(1.0e-9, span);
        }

        /**
         * Returns the angular area proxy ($\Delta\phi \cdot \Delta\lambda$) in square degrees.
         *
         * @return bounding area in $\text{deg}^2$
         */
        public double angularAreaDeg2() {
            return latSpan() * lngSpan();
        }

        /**
         * Checks whether a spherical point {@code (lat, lon)} lies inside these bounds.
         *
         * @param lat latitude in degrees
         * @param lon longitude in degrees
         * @return {@code true} if inside bounds
         */
        public boolean contains(double lat, double lon) {
            if (lat < minLat - 1.0e-6 || lat > maxLat + 1.0e-6) {
                return false;
            }
            if (isGlobal()) {
                return true;
            }
            double nLon = normalizeLongitude(lon);
            if (wrapsAntimeridian()) {
                return nLon >= minLng - 1.0e-6 || nLon <= maxLng + 1.0e-6;
            }
            return nLon >= minLng - 1.0e-6 && nLon <= maxLng + 1.0e-6;
        }

        /**
         * Checks whether this bounding box completely encloses the requested target window.
         *
         * @param targetMinLat southern target latitude
         * @param targetMaxLat northern target latitude
         * @param targetMinLng western target longitude
         * @param targetMaxLng eastern target longitude
         * @return {@code true} if every point of the target window lies inside this box
         */
        public boolean covers(double targetMinLat, double targetMaxLat, double targetMinLng, double targetMaxLng) {
            double eps = 1.0e-4;
            if (minLat > targetMinLat + eps || maxLat < targetMaxLat - eps) {
                return false;
            }
            if (isGlobal()) {
                return true;
            }
            boolean targetWraps = targetMinLng > targetMaxLng;
            if (wrapsAntimeridian()) {
                if (targetWraps) {
                    return minLng <= targetMinLng + eps && maxLng >= targetMaxLng - eps;
                }
                // Non-wrapping target inside a wrapping region must lie wholly on one side of the antimeridian
                return (targetMinLng >= minLng - eps) || (targetMaxLng <= maxLng + eps);
            }
            if (targetWraps) {
                return false;
            }
            return minLng <= targetMinLng + eps && maxLng >= targetMaxLng - eps;
        }

        /**
         * Maps a longitude in degrees to normalized horizontal raster coordinate $u \in [0, 1]$.
         *
         * @param lon longitude in degrees
         * @return normalized horizontal coordinate $u \in [0, 1]$
         */
        public double toU(double lon) {
            if (isGlobal()) {
                return Math.clamp((normalizeLongitude(lon) + 180.0) / 360.0, 0.0, 1.0);
            }
            double nLon = normalizeLongitude(lon);
            double offset;
            if (wrapsAntimeridian()) {
                offset = (nLon >= minLng) ? (nLon - minLng) : (nLon + 360.0 - minLng);
                if (nLon < minLng && nLon > maxLng) {
                    // Outside window in the excluded longitude gap: clamp to nearest edge
                    double distWest = minLng - nLon;
                    double distEast = nLon - maxLng;
                    return distEast <= distWest ? 1.0 : 0.0;
                }
            } else {
                offset = nLon - minLng;
            }
            return Math.clamp(offset / lngSpan(), 0.0, 1.0);
        }

        /**
         * Maps a latitude in degrees to normalized vertical raster coordinate $v \in [0, 1]$
         * (with $v = 0$ at {@code maxLat} and $v = 1$ at {@code minLat}).
         *
         * @param lat latitude in degrees
         * @return normalized vertical coordinate $v \in [0, 1]$
         */
        public double toV(double lat) {
            return Math.clamp((maxLat - lat) / latSpan(), 0.0, 1.0);
        }

        /**
         * Computes the center longitude of pixel column {@code x} for a raster of given width.
         *
         * @param x     column index in $[0, \text{width} - 1]$
         * @param width raster width in pixels
         * @return longitude in degrees normalized to $[-180, 180]$
         */
        public double pixelCenterLon(int x, int width) {
            double lon = minLng + ((x + 0.5) / width) * lngSpan();
            return normalizeLongitude(lon);
        }

        /**
         * Computes the center latitude of pixel row {@code y} for a raster of given height.
         *
         * @param y      row index in $[0, \text{height} - 1]$
         * @param height raster height in pixels
         * @return latitude in degrees in $[-90, 90]$
         */
        public double pixelCenterLat(int y, int height) {
            return maxLat - ((y + 0.5) / height) * latSpan();
        }

        /**
         * Computes the exact spherical surface area ($\text{km}^2$) of one pixel at row {@code y}
         * for a raster of dimensions {@code width x height} spanning these bounds.
         *
         * @param y      row index in $[0, \text{height} - 1]$
         * @param width  raster width in pixels
         * @param height raster height in pixels
         * @return spherical pixel area in $\text{km}^2$
         */
        public double sphericalPixelAreaKm2(int y, int width, int height) {
            double latNorth = Math.toRadians(maxLat - ((double) y / height) * latSpan());
            double latSouth = Math.toRadians(maxLat - ((double) (y + 1) / height) * latSpan());
            double dLonRad = Math.toRadians(lngSpan() / width);
            double rKm = org.ether.society.model.SpatialSurfaceHelper.EARTH_AUTHALIC_RADIUS_KM;
            return rKm * rKm * dLonRad * Math.abs(Math.sin(latNorth) - Math.sin(latSouth));
        }

        /**
         * Parses an ESRI World File ({@code .pgw}, {@code .tfw}, {@code .wld}) into exact {@link RasterBounds}.
         *
         * @param worldFile path to the 6-line ESRI world file
         * @param width     associated image width in pixels
         * @param height    associated image height in pixels
         * @return parsed bounds, or {@code null} if unreadable or malformed
         */
        public static RasterBounds fromWorldFile(Path worldFile, int width, int height) {
            if (worldFile == null || !Files.isRegularFile(worldFile) || width <= 0 || height <= 0) {
                return null;
            }
            try {
                List<String> lines = Files.readAllLines(worldFile, StandardCharsets.UTF_8);
                List<Double> vals = new ArrayList<>(6);
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty()) {
                        vals.add(Double.parseDouble(trimmed));
                        if (vals.size() == 6) break;
                    }
                }
                if (vals.size() < 6) {
                    return null;
                }
                double dx = vals.get(0);
                double dy = vals.get(3);
                double x0 = vals.get(4);
                double y0 = vals.get(5);
                if (dx <= 0.0 || dy >= 0.0) {
                    return null;
                }
                double minLng = x0 - 0.5 * dx;
                double maxLngRaw = minLng + width * dx;
                double maxLng = (maxLngRaw > 180.0001) ? (maxLngRaw - 360.0) : maxLngRaw;
                double maxLat = y0 - 0.5 * dy;
                double minLat = maxLat + height * dy;
                return new RasterBounds(
                        Math.clamp(minLat, -90.0, 90.0),
                        Math.clamp(maxLat, -90.0, 90.0),
                        normalizeLongitude(minLng),
                        normalizeLongitude(maxLng));
            } catch (Exception e) {
                logger.debug("Failed to parse ESRI world file {}: {}", worldFile, e.getMessage());
                return null;
            }
        }

        /**
         * Writes a standard 6-line ESRI World File ({@code .pgw}) alongside a PNG image.
         *
         * @param pngPath path to the PNG raster
         * @param width   raster width in pixels
         * @param height  raster height in pixels
         * @throws IOException if writing fails
         */
        public void writeWorldFile(Path pngPath, int width, int height) throws IOException {
            String fileName = pngPath.getFileName().toString();
            String base = fileName.endsWith(".png") ? fileName.substring(0, fileName.length() - 4) : fileName;
            Path pgwPath = pngPath.getParent().resolve(base + ".pgw");
            double dx = lngSpan() / width;
            double dy = -latSpan() / height;
            double x0 = minLng + 0.5 * dx;
            double y0 = maxLat + 0.5 * dy;
            String content = String.format(Locale.US,
                    "%.10f%n0.0000000000%n0.0000000000%n%.10f%n%.10f%n%.10f%n",
                    dx, dy, x0, y0);
            Files.writeString(pgwPath, content, StandardCharsets.UTF_8);
        }

        private static double normalizeLongitude(double lon) {
            double r = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
            return (lon > 179.9999 && r < -179.9999) ? 180.0 : r;
        }
    }

    /**
     * Loaded raster image paired with its exact geographic bounds and provenance metadata.
     *
     * @param image         loaded headless {@link BufferedImage}
     * @param bounds        geographic bounding box of the raster
     * @param sourcePath    path on disk (may be {@code null} for synthetic/Base64 images)
     * @param regionKey     canonical regional tile directory key (or {@code "global"})
     * @param layerName     layer name (e.g. {@code "elevation"}, {@code "density"}, or any custom layer)
     * @param resolvedEpoch closest epoch year resolved on disk
     */
    public record BoundedRaster(
            BufferedImage image,
            RasterBounds bounds,
            Path sourcePath,
            String regionKey,
            String layerName,
            long resolvedEpoch) {

        /**
         * Converts this bounded raster into a {@link H3RasterAggregator.RasterArgbBuffer} preserving bounds.
         *
         * @return bounded ARGB buffer, or {@code null} if the image is null
         */
        public H3RasterAggregator.RasterArgbBuffer toArgbBuffer() {
            return H3RasterAggregator.RasterArgbBuffer.fromBufferedImage(image, bounds);
        }
    }

    /**
     * Metadata descriptor for one regional tile directory parsed from {@code region_manifest.json}
     * or discovered via world files.
     */
    public record RegionDescriptor(
            String regionKey,
            Path directory,
            RasterBounds bounds,
            Set<String> scenarios,
            List<Long> epochs) {
    }

    /**
     * Clears the cached regional manifest catalog (primarily for unit tests).
     */
    public static void clearCache() {
        CATALOG_CACHE.clear();
    }

    /**
     * Resolves the canonical {@code regions/} root directory for a planet.
     *
     * @param planetKey canonical planet key (e.g. {@code "earth"})
     * @return path to {@code data/maps/ether/<planet>/regions}
     */
    public static Path resolveRegionsRoot(String planetKey) {
        String p = (planetKey == null || planetKey.isBlank()) ? "earth" : planetKey.toLowerCase(Locale.ROOT);
        Path primary = EtherPaths.getEtherDir().resolve(p).resolve("regions");
        if (Files.isDirectory(primary)) {
            return primary;
        }
        return Paths.get("data", "maps", "ether", p, "regions");
    }

    /**
     * Attempts to load a bounded regional raster layer covering the given scenario window at or near
     * {@code targetYear}. Supports both built-in layers ({@code elevation}, {@code temperature},
     * {@code precipitation}, {@code seasonality}, {@code density}, {@code biomes}) and any custom
     * user-provided layer name at any arbitrary resolution.
     *
     * @param planetKey  canonical planet key (e.g. {@code "earth"})
     * @param scenario   windowed scenario (returns {@code null} when {@code !scenario.isClippingEnabled()})
     * @param targetYear target epoch year
     * @param layerName  layer tag without extension (e.g. {@code "elevation"}, {@code "density"}, or custom)
     * @return loaded {@link BoundedRaster}, or {@code null} if no covering regional tile exists
     */
    public static BoundedRaster loadRegionalLayer(String planetKey, Scenario scenario, long targetYear, String layerName) {
        if (scenario == null || !scenario.isClippingEnabled()) {
            return null;
        }
        return loadRegionalLayer(
                resolveRegionsRoot(planetKey),
                scenario.getPresetKey(),
                scenario.getMinLat(),
                scenario.getMaxLat(),
                scenario.getMinLng(),
                scenario.getMaxLng(),
                targetYear,
                layerName);
    }

    /**
     * Attempts to load a bounded regional raster layer from an explicit regions root directory.
     *
     * @param regionsRoot root directory containing regional tile folders
     * @param presetKey   optional scenario preset key for exact preference matching
     * @param minLat      scenario southern latitude bound
     * @param maxLat      scenario northern latitude bound
     * @param minLng      scenario western longitude bound
     * @param maxLng      scenario eastern longitude bound
     * @param targetYear  target epoch year
     * @param layerName   layer tag (e.g. {@code "elevation"}, {@code "density"}, or any custom layer)
     * @return loaded {@link BoundedRaster}, or {@code null} if no covering regional tile or layer exists
     */
    public static BoundedRaster loadRegionalLayer(
            Path regionsRoot,
            String presetKey,
            double minLat,
            double maxLat,
            double minLng,
            double maxLng,
            long targetYear,
            String layerName) {
        if (regionsRoot == null || !Files.isDirectory(regionsRoot) || layerName == null || layerName.isBlank()) {
            return null;
        }
        String normalizedLayer = stripPngSuffix(layerName.trim().toLowerCase(Locale.ROOT));
        List<RegionDescriptor> descriptors = discoverRegions(regionsRoot);
        if (descriptors.isEmpty()) {
            return null;
        }

        // Filter to regions covering the requested window, preferring explicit scenario match then smallest area
        List<RegionDescriptor> matching = new ArrayList<>();
        for (RegionDescriptor d : descriptors) {
            if (d.bounds().covers(minLat, maxLat, minLng, maxLng)) {
                matching.add(d);
            }
        }
        if (matching.isEmpty()) {
            return null;
        }

        String pKey = presetKey != null ? presetKey.trim().toLowerCase(Locale.ROOT) : "";
        matching.sort(Comparator
                .comparing((RegionDescriptor d) -> !(pKey.isEmpty() ? false : d.scenarios().contains(pKey)))
                .thenComparingDouble(d -> d.bounds().angularAreaDeg2()));

        for (RegionDescriptor candidate : matching) {
            BoundedRaster loaded = loadLayerFromRegion(candidate, targetYear, normalizedLayer);
            if (loaded != null) {
                return loaded;
            }
        }
        return null;
    }

    /**
     * Loads a high-resolution regional demographic {@code density} raster for any arbitrary intermediate
     * year {@code targetYear}, honoring Ether's canonical {@link TemporalTensorRepository.DataFallbackStrategy}
     * with an explicit <b>anti-catastrophe pre-anticipation guard</b>: when {@code CONTINUOUS_INTERPOLATION}
     * brackets a sudden demographic collapse ($M(t_2) &lt; 0.85\,M(t_1)$, e.g. plague, Bronze Age collapse,
     * Columbian shock, or impact), it holds {@code t1} ({@code PREVIOUS_EARLIER_EPOCH}) so future shocks are
     * never pre-anticipated before they occur.
     *
     * @param planetKey  canonical planet key (e.g. {@code "earth"})
     * @param scenario   windowed scenario
     * @param targetYear exact evaluation year
     * @return exact or causally interpolated {@link BoundedRaster}, or {@code null} if no covering region exists
     */
    public static BoundedRaster loadInterpolatedRegionalDensity(String planetKey, Scenario scenario, long targetYear) {
        return loadInterpolatedRegionalDensity(
                planetKey, scenario, targetYear, TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION);
    }

    /**
     * Loads a regional demographic {@code density} raster using the specified {@link TemporalTensorRepository.DataFallbackStrategy}.
     *
     * @param planetKey canonical planet key
     * @param scenario  windowed scenario
     * @param targetYear exact evaluation year
     * @param strategy  canonical Ether temporal fallback strategy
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
                resolveRegionsRoot(planetKey),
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
        List<RegionDescriptor> descriptors = discoverRegions(regionsRoot);
        List<RegionDescriptor> matching = new ArrayList<>();
        for (RegionDescriptor d : descriptors) {
            if (d.bounds().covers(minLat, maxLat, minLng, maxLng)) {
                matching.add(d);
            }
        }
        if (matching.isEmpty()) {
            return null;
        }
        String pKey = presetKey != null ? presetKey.trim().toLowerCase(Locale.ROOT) : "";
        matching.sort(Comparator
                .comparing((RegionDescriptor d) -> !(pKey.isEmpty() ? false : d.scenarios().contains(pKey)))
                .thenComparingDouble(d -> d.bounds().angularAreaDeg2()));

        for (RegionDescriptor candidate : matching) {
            List<Long> epochs = listNumericEpochs(candidate.directory());
            if (epochs.isEmpty()) {
                BoundedRaster fallback = loadLayerFromRegion(candidate, targetYear, "density");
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
                Path f = findLayerFileInDirectory(candidate.directory().resolve(String.valueOf(chosen)),
                        candidate.regionKey(), chosen, "density");
                BoundedRaster r = loadBoundedImage(f, candidate.bounds(), candidate.regionKey(), "density", chosen);
                if (r != null) return r;
            }

            if (effectiveStrategy == TemporalTensorRepository.DataFallbackStrategy.CONTINUOUS_INTERPOLATION
                    && lower != null && upper != null && !lower.equals(upper)) {
                Path fLo = findLayerFileInDirectory(candidate.directory().resolve(String.valueOf(lower)),
                        candidate.regionKey(), lower, "density");
                Path fHi = findLayerFileInDirectory(candidate.directory().resolve(String.valueOf(upper)),
                        candidate.regionKey(), upper, "density");
                BoundedRaster rLo = loadBoundedImage(fLo, candidate.bounds(), candidate.regionKey(), "density", lower);
                BoundedRaster rHi = loadBoundedImage(fHi, candidate.bounds(), candidate.regionKey(), "density", upper);
                if (rLo != null && rHi != null
                        && rLo.image().getWidth() == rHi.image().getWidth()
                        && rLo.image().getHeight() == rHi.image().getHeight()) {
                    // Anti-catastrophe pre-anticipation guard: never bleed a future >15% demographic crash backward in time
                    double massLo = estimateTotalDensitySum(rLo.image());
                    double massHi = estimateTotalDensitySum(rHi.image());
                    if (massLo > 0.0 && massHi < 0.85 * massLo) {
                        return rLo;
                    }
                    double alpha = (double) (targetYear - lower) / (double) (upper - lower);
                    BufferedImage blended = interpolate16BitDensityImages(rLo.image(), rHi.image(), alpha);
                    return new BoundedRaster(blended, rLo.bounds(), rLo.sourcePath(),
                            candidate.regionKey(), "density", targetYear);
                }
            }
            BoundedRaster nearest = loadLayerFromRegion(candidate, targetYear, "density");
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

    /**
     * Loads a single raster PNG along with its companion ESRI World File ({@code .pgw}/{@code .tfw}/{@code .wld})
     * if present, falling back to {@code fallbackBounds} (or {@link RasterBounds#GLOBAL}).
     *
     * @param pngPath        path to the raster image
     * @param fallbackBounds fallback bounds when no companion world file is present
     * @param regionKey      region identifier label
     * @param layerName      layer name label
     * @param resolvedEpoch  epoch year label
     * @return loaded {@link BoundedRaster}, or {@code null} on I/O failure
     */
    public static BoundedRaster loadBoundedImage(
            Path pngPath,
            RasterBounds fallbackBounds,
            String regionKey,
            String layerName,
            long resolvedEpoch) {
        if (pngPath == null || !Files.isRegularFile(pngPath)) {
            return null;
        }
        try {
            BufferedImage img = ImageIO.read(pngPath.toFile());
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                return null;
            }
            RasterBounds worldBounds = resolveCompanionWorldFileBounds(pngPath, img.getWidth(), img.getHeight());
            RasterBounds effectiveBounds = worldBounds != null
                    ? worldBounds
                    : (fallbackBounds != null ? fallbackBounds : RasterBounds.GLOBAL);
            return new BoundedRaster(img, effectiveBounds, pngPath, regionKey, layerName, resolvedEpoch);
        } catch (Exception e) {
            logger.warn("Failed reading bounded regional raster {}: {}", pngPath, e.getMessage());
            return null;
        }
    }

    private static BoundedRaster loadLayerFromRegion(RegionDescriptor region, long targetYear, String normalizedLayer) {
        Path regionDir = region.directory();

        // 1. Resolve closest numeric epoch directory
        List<Long> availableEpochs = listNumericEpochs(regionDir);
        if (!availableEpochs.isEmpty()) {
            long closest = availableEpochs.stream()
                    .min(Comparator.comparingLong(e -> Math.abs(e - targetYear)))
                    .orElse(targetYear);
            Path epochDir = regionDir.resolve(String.valueOf(closest));
            Path layerFile = findLayerFileInDirectory(epochDir, region.regionKey(), closest, normalizedLayer);
            if (layerFile != null) {
                return loadBoundedImage(layerFile, region.bounds(), region.regionKey(), normalizedLayer, closest);
            }
        }

        // 2. Fallback: static / un-epoched custom layer directly in the region root directory
        Path staticFile = findLayerFileInDirectory(regionDir, region.regionKey(), targetYear, normalizedLayer);
        if (staticFile != null) {
            return loadBoundedImage(staticFile, region.bounds(), region.regionKey(), normalizedLayer, targetYear);
        }
        return null;
    }

    private static Path findLayerFileInDirectory(Path dir, String regionKey, long epoch, String normalizedLayer) {
        if (dir == null || !Files.isDirectory(dir)) {
            return null;
        }
        Path canonical = dir.resolve(regionKey + "_" + epoch + "_" + normalizedLayer + ".png");
        if (Files.isRegularFile(canonical)) {
            return canonical;
        }
        Path direct = dir.resolve(normalizedLayer + ".png");
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        String suffix = "_" + normalizedLayer + ".png";
        try (Stream<Path> s = Files.list(dir)) {
            Optional<Path> match = s
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        return fn.equals(normalizedLayer + ".png") || fn.endsWith(suffix);
                    })
                    .sorted()
                    .findFirst();
            return match.orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private static RasterBounds resolveCompanionWorldFileBounds(Path pngPath, int width, int height) {
        String fileName = pngPath.getFileName().toString();
        String base = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        Path parent = pngPath.getParent();
        if (parent == null) {
            return null;
        }
        for (String ext : new String[]{".pgw", ".tfw", ".wld"}) {
            Path wf = parent.resolve(base + ext);
            if (Files.isRegularFile(wf)) {
                RasterBounds parsed = RasterBounds.fromWorldFile(wf, width, height);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return null;
    }

    private static List<RegionDescriptor> discoverRegions(Path regionsRoot) {
        return CATALOG_CACHE.computeIfAbsent(regionsRoot.toAbsolutePath().normalize(), root -> {
            List<RegionDescriptor> list = new ArrayList<>();
            try (Stream<Path> dirs = Files.list(root)) {
                dirs.filter(Files::isDirectory).sorted().forEach(dir -> {
                    RegionDescriptor desc = parseRegionDescriptor(dir);
                    if (desc != null) {
                        list.add(desc);
                    }
                });
            } catch (IOException e) {
                logger.debug("Failed scanning regional raster root {}: {}", root, e.getMessage());
            }
            return Collections.unmodifiableList(list);
        });
    }

    private static RegionDescriptor parseRegionDescriptor(Path regionDir) {
        String regionKey = regionDir.getFileName().toString();
        Path manifestPath = regionDir.resolve("region_manifest.json");
        if (Files.isRegularFile(manifestPath)) {
            try {
                JsonNode root = MAPPER.readTree(manifestPath.toFile());
                double minLat = root.path("minLat").asDouble(Double.NaN);
                double maxLat = root.path("maxLat").asDouble(Double.NaN);
                double minLng = root.path("minLng").asDouble(Double.NaN);
                double maxLng = root.path("maxLng").asDouble(Double.NaN);
                if (Double.isFinite(minLat) && Double.isFinite(maxLat)
                        && Double.isFinite(minLng) && Double.isFinite(maxLng)) {
                    Set<String> scenarios = new HashSet<>();
                    JsonNode scNode = root.path("scenarios");
                    if (scNode.isArray()) {
                        for (JsonNode n : scNode) {
                            if (n.isTextual()) {
                                scenarios.add(n.asText().trim().toLowerCase(Locale.ROOT));
                            }
                        }
                    }
                    List<Long> epochs = new ArrayList<>();
                    JsonNode epNode = root.path("epochs");
                    if (epNode.isArray()) {
                        for (JsonNode n : epNode) {
                            if (n.isNumber()) {
                                epochs.add(n.asLong());
                            }
                        }
                    }
                    return new RegionDescriptor(regionKey, regionDir,
                            new RasterBounds(minLat, maxLat, minLng, maxLng),
                            Collections.unmodifiableSet(scenarios),
                            Collections.unmodifiableList(epochs));
                }
            } catch (Exception e) {
                logger.warn("Malformed region_manifest.json in {}: {}", regionDir, e.getMessage());
            }
        }

        // Manifest-free fallback: infer bounds from the first PNG + world file in the region or its epoch folders
        RasterBounds inferred = inferBoundsFromWorldFiles(regionDir);
        if (inferred != null) {
            return new RegionDescriptor(regionKey, regionDir, inferred, Set.of(), listNumericEpochs(regionDir));
        }
        return null;
    }

    private static RasterBounds inferBoundsFromWorldFiles(Path regionDir) {
        try (Stream<Path> walk = Files.walk(regionDir, 2)) {
            List<Path> pngs = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted()
                    .toList();
            for (Path png : pngs) {
                BufferedImage img = ImageIO.read(png.toFile());
                if (img == null) continue;
                RasterBounds bounds = resolveCompanionWorldFileBounds(png, img.getWidth(), img.getHeight());
                if (bounds != null) {
                    return bounds;
                }
            }
        } catch (Exception e) {
            logger.debug("World-file inference skipped for {}: {}", regionDir, e.getMessage());
        }
        return null;
    }

    private static List<Long> listNumericEpochs(Path regionDir) {
        List<Long> epochs = new ArrayList<>();
        try (Stream<Path> s = Files.list(regionDir)) {
            s.filter(Files::isDirectory).forEach(p -> {
                try {
                    epochs.add(Long.parseLong(p.getFileName().toString()));
                } catch (NumberFormatException ignored) {
                    // Skip non-numeric subdirectories
                }
            });
        } catch (IOException ignored) {
            // Return empty
        }
        Collections.sort(epochs);
        return epochs;
    }

    private static String stripPngSuffix(String name) {
        return name.endsWith(".png") ? name.substring(0, name.length() - 4) : name;
    }
}
