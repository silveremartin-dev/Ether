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
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * <h1>RegionalRasterTileRepository</h1>
 * <p>
 * Discovery, georeferencing, and loading repository for arbitrary-resolution regional windowed rasters
 * stored under {@code data/maps/ether/<planet>/regions/<regionKey>/}. Supports both
 * {@code region_manifest.json} manifests and per-layer ESRI World Files ({@code .pgw}/{@code .tfw}/{@code .wld}).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RasterBounds
 * @see RegionalDensityTemporalHelper
 */
public final class RegionalRasterTileRepository {

    private static final Logger logger = LoggerFactory.getLogger(RegionalRasterTileRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<Path, List<RegionDescriptor>> CATALOG_CACHE = new ConcurrentHashMap<>();

    private RegionalRasterTileRepository() {
        // Pure static repository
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
     * or discovered via companion ESRI world files.
     *
     * @param regionKey directory key
     * @param directory filesystem path
     * @param bounds    WGS84 geographic bounds
     * @param scenarios compatible scenario preset keys
     * @param epochs    available numeric epoch checkpoints
     */
    public record RegionDescriptor(
            String regionKey,
            Path directory,
            RasterBounds bounds,
            Set<String> scenarios,
            List<Long> epochs) {
    }

    /** Clears the cached regional manifest catalog (primarily for unit tests). */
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
     * Loads a bounded regional raster layer covering the given scenario window at or near {@code targetYear}.
     *
     * @param planetKey  canonical planet key
     * @param scenario   windowed scenario (returns {@code null} when {@code !scenario.isClippingEnabled()})
     * @param targetYear target epoch year
     * @param layerName  layer tag without extension (built-in or custom)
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
     * Loads a bounded regional raster layer from an explicit regions root directory.
     *
     * @param regionsRoot root directory containing regional tile folders
     * @param presetKey   optional scenario preset key for exact preference matching
     * @param minLat      scenario southern latitude bound
     * @param maxLat      scenario northern latitude bound
     * @param minLng      scenario western longitude bound
     * @param maxLng      scenario eastern longitude bound
     * @param targetYear  target epoch year
     * @param layerName   layer tag (built-in or custom)
     * @return loaded {@link BoundedRaster}, or {@code null} if absent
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
        List<RegionDescriptor> matching = findCoveringRegions(regionsRoot, presetKey, minLat, maxLat, minLng, maxLng);
        for (RegionDescriptor candidate : matching) {
            BoundedRaster loaded = loadLayerFromRegion(candidate, targetYear, normalizedLayer);
            if (loaded != null) {
                return loaded;
            }
        }
        return null;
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

    public static List<RegionDescriptor> findCoveringRegions(
            Path regionsRoot, String presetKey, double minLat, double maxLat, double minLng, double maxLng) {
        List<RegionDescriptor> descriptors = discoverRegions(regionsRoot);
        List<RegionDescriptor> matching = new ArrayList<>();
        for (RegionDescriptor d : descriptors) {
            if (d.bounds().covers(minLat, maxLat, minLng, maxLng)) {
                matching.add(d);
            }
        }
        String pKey = presetKey != null ? presetKey.trim().toLowerCase(Locale.ROOT) : "";
        matching.sort(Comparator
                .comparing((RegionDescriptor d) -> !(!pKey.isEmpty() && d.scenarios().contains(pKey)))
                .thenComparingDouble(d -> d.bounds().angularAreaDeg2()));
        return matching;
    }

    static BoundedRaster loadLayerFromRegion(RegionDescriptor region, long targetYear, String normalizedLayer) {
        Path regionDir = region.directory();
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
        Path staticFile = findLayerFileInDirectory(regionDir, region.regionKey(), targetYear, normalizedLayer);
        if (staticFile != null) {
            return loadBoundedImage(staticFile, region.bounds(), region.regionKey(), normalizedLayer, targetYear);
        }
        return null;
    }

    static Path findLayerFileInDirectory(Path dir, String regionKey, long epoch, String normalizedLayer) {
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
            logger.debug("Directory scan failed for {}: {}", dir, e.getMessage());
            return null;
        }
    }

    static List<Long> listNumericEpochs(Path regionDir) {
        List<Long> epochs = new ArrayList<>();
        try (Stream<Path> s = Files.list(regionDir)) {
            s.filter(Files::isDirectory).forEach(p -> {
                String name = p.getFileName().toString();
                if (name.matches("^-?\\d+$")) {
                    epochs.add(Long.parseLong(name));
                }
            });
        } catch (IOException e) {
            logger.debug("Failed listing numeric epoch subdirectories in {}: {}", regionDir, e.getMessage());
        }
        Collections.sort(epochs);
        return epochs;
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
                            if (n.isTextual()) scenarios.add(n.asText().trim().toLowerCase(Locale.ROOT));
                        }
                    }
                    List<Long> epochs = new ArrayList<>();
                    JsonNode epNode = root.path("epochs");
                    if (epNode.isArray()) {
                        for (JsonNode n : epNode) {
                            if (n.isNumber()) epochs.add(n.asLong());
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

    private static String stripPngSuffix(String name) {
        return name.endsWith(".png") ? name.substring(0, name.length() - 4) : name;
    }
}
