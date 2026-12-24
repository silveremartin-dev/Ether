/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * <h1>RegionalRasterCatalogRegistry</h1>
 * <p>
 * Canonical registry of all 14 deduplicated high-resolution regional raster suites covering all
 * 17 H3 Resolution 5, 6, and 7 windowed scenarios, along with standardized {@code region_manifest.json}
 * and {@code README.md} documentation emitters.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RegionalHighResRasterGenerator
 * @see RegionalRasterTileRepository
 */
public final class RegionalRasterCatalogRegistry {

    private RegionalRasterCatalogRegistry() {
        // Pure static registry
    }

    /**
     * Immutable specification for one regional high-resolution raster tile suite.
     *
     * @param regionKey          canonical folder name under {@code data/maps/ether/earth/regions/}
     * @param displayName        human-readable geographic name
     * @param h3TargetResolution target H3 resolution (5, 6, or 7)
     * @param arcSecondsPerPixel target angular pixel size in arc-seconds
     * @param bounds             buffered geographic bounds (+1° margin around scenario window)
     * @param scenarios          scenario preset keys covered by this region
     * @param epochs             chronological epochs (start, intermediate statistical checkpoints, end)
     */
    public record RegionSpec(
            String regionKey,
            String displayName,
            int h3TargetResolution,
            double arcSecondsPerPixel,
            RasterBounds bounds,
            List<String> scenarios,
            List<Long> epochs) {

        /** Computes pixel width from longitudinal span and arc-seconds per pixel. */
        public int width() {
            return Math.max(64, (int) Math.round(bounds.lngSpan() * 3600.0 / arcSecondsPerPixel));
        }

        /** Computes pixel height from latitudinal span and arc-seconds per pixel. */
        public int height() {
            return Math.max(64, (int) Math.round(bounds.latSpan() * 3600.0 / arcSecondsPerPixel));
        }
    }

    /**
     * Returns the canonical catalog of all 14 deduplicated regional tile suites covering all 17 Res 5/6/7 scenarios.
     *
     * @return immutable list of {@link RegionSpec}
     */
    public static List<RegionSpec> getCanonicalRegionSpecs() {
        return List.of(
                // --- H3 Resolution 7 (60 arc-seconds = ~1.85 km/px) ---
                new RegionSpec(
                        "fertile_crescent",
                        "Fertile Crescent (Levant & Upper Mesopotamia)",
                        7, 60.0,
                        new RasterBounds(29.0, 39.5, 33.0, 47.5),
                        List.of("earth_-8000_fertile_crescent"),
                        List.of(-8000L, -7000L, -6000L, -5000L)),
                new RegionSpec(
                        "ancient_egypt",
                        "Ancient Egypt (Nile Valley & Delta)",
                        7, 60.0,
                        new RasterBounds(20.0, 33.0, 23.0, 37.0),
                        List.of("earth_-3000_ancient_egypt"),
                        List.of(-3000L, -2500L, -2000L, -1500L, -1000L)),
                new RegionSpec(
                        "assyrian_empire",
                        "Assyrian Empire (Mesopotamia & Zagros)",
                        7, 60.0,
                        new RasterBounds(27.0, 41.0, 37.0, 53.0),
                        List.of("earth_-1900_assyrian_empire"),
                        List.of(-1900L, -1600L, -1300L, -1000L, -800L, -600L)),
                new RegionSpec(
                        "mesoamerica",
                        "Mesoamerica (Olmec, Maya & Teotihuacan)",
                        7, 60.0,
                        new RasterBounds(11.0, 25.0, -106.0, -84.0),
                        List.of("earth_-1500_mesoamerica"),
                        List.of(-1500L, -1000L, -500L, 0L, 300L, 600L, 900L)),
                new RegionSpec(
                        "ramesses_ii",
                        "New Kingdom Egypt & Levant (Ramesses II)",
                        7, 60.0,
                        new RasterBounds(17.0, 37.0, 23.0, 43.0),
                        List.of("earth_-1279_ramesses_ii"),
                        List.of(-1279L, -1240L, -1200L)),
                new RegionSpec(
                        "tokugawa_japan",
                        "Tokugawa Japan (Edo Archipelago)",
                        7, 60.0,
                        new RasterBounds(29.0, 46.0, 127.0, 147.0),
                        List.of("earth_+1639_tokugawa_japan"),
                        List.of(1639L, 1700L, 1760L, 1800L, 1840L, 1860L)),

                // --- H3 Resolution 6 (90-120 arc-seconds = ~2.8-3.7 km/px) ---
                new RegionSpec(
                        "eastern_mediterranean_bronze_age",
                        "Eastern Mediterranean (Late Bronze Age Collapse)",
                        6, 90.0,
                        new RasterBounds(25.0, 44.0, 17.0, 46.0),
                        List.of("earth_-1200_bronze_age_collapse_1200bc"),
                        List.of(-1200L, -1100L, -1000L, -900L)),
                new RegionSpec(
                        "maurya_india",
                        "Maurya Empire (Indian Subcontinent)",
                        6, 90.0,
                        new RasterBounds(7.0, 36.0, 67.0, 91.0),
                        List.of("earth_-300_maurya_empire"),
                        List.of(-300L, -200L, -100L, 0L, 100L)),
                new RegionSpec(
                        "roman_mediterranean",
                        "Mediterranean Basin & Western Europe (Bronze Age to Late Antiquity)",
                        6, 120.0,
                        new RasterBounds(24.0, 56.0, -11.0, 46.0),
                        List.of("earth_+0_pax_romana_augustus_0", "earth_+0_roman_empire", "earth_+165_antonine_plague_165"),
                        List.of(-1800L, -1500L, -1200L, -1000L, -800L, -500L, -300L, -150L, -50L, 0L, 40L, 60L, 100L, 150L, 160L, 180L, 200L, 300L, 400L, 480L)),
                new RegionSpec(
                        "mali_west_africa",
                        "Mali Empire (West African Sahel & Niger Bend)",
                        6, 90.0,
                        new RasterBounds(4.0, 26.0, -19.0, 16.0),
                        List.of("earth_+1324_mali_empire"),
                        List.of(1324L, 1400L, 1450L, 1500L, 1550L, 1600L)),

                // --- H3 Resolution 5 (150-240 arc-seconds = ~4.6-7.4 km/px) ---
                new RegionSpec(
                        "sahul",
                        "Pleistocene Sahul (Australia & New Guinea)",
                        5, 150.0,
                        new RasterBounds(-43.0, -9.0, 111.0, 156.0),
                        List.of("earth_-50000_sahul"),
                        List.of(-50000L, -40000L, -30000L, -20000L, -10000L)),
                new RegionSpec(
                        "beringia",
                        "Pleistocene Beringia (Antimeridian Land Bridge)",
                        5, 240.0,
                        new RasterBounds(44.0, 76.0, 139.0, -119.0),
                        List.of("earth_-25000_beringia"),
                        List.of(-25000L, -20000L, -15000L, -10000L)),
                new RegionSpec(
                        "green_sahara",
                        "Green Sahara (African Humid Period)",
                        5, 180.0,
                        new RasterBounds(-1.0, 43.0, -21.0, 46.0),
                        List.of("earth_-6000_green_sahara"),
                        List.of(-6000L, -5000L, -4000L, -3500L)),
                new RegionSpec(
                        "americas_precolumbian",
                        "Pre-Columbian & Counterfactual Americas",
                        5, 180.0,
                        new RasterBounds(-46.0, 31.0, -111.0, -34.0),
                        List.of("earth_+1200_americas_isolation_1200", "earth_+1492_whatif_americas_no_contact"),
                        List.of(1200L, 1300L, 1400L, 1492L, 1500L, 1600L, 1700L, 1800L, 1850L))
        );
    }

    /** Writes {@code region_manifest.json} for a generated region directory. */
    public static void writeRegionManifest(Path regionDir, RegionSpec spec, int w, int h) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append(String.format(Locale.US, "  \"regionKey\": \"%s\",%n", spec.regionKey()));
        sb.append(String.format(Locale.US, "  \"displayName\": \"%s\",%n", spec.displayName()));
        sb.append("  \"planet\": \"earth\",\n");
        sb.append(String.format(Locale.US, "  \"h3TargetResolution\": %d,%n", spec.h3TargetResolution()));
        sb.append(String.format(Locale.US, "  \"minLat\": %.4f,%n", spec.bounds().minLat()));
        sb.append(String.format(Locale.US, "  \"maxLat\": %.4f,%n", spec.bounds().maxLat()));
        sb.append(String.format(Locale.US, "  \"minLng\": %.4f,%n", spec.bounds().minLng()));
        sb.append(String.format(Locale.US, "  \"maxLng\": %.4f,%n", spec.bounds().maxLng()));
        sb.append(String.format(Locale.US, "  \"width\": %d,%n", w));
        sb.append(String.format(Locale.US, "  \"height\": %d,%n", h));
        sb.append(String.format(Locale.US, "  \"arcSecondsPerPixel\": %.1f,%n", spec.arcSecondsPerPixel()));
        sb.append("  \"scenarios\": [");
        for (int i = 0; i < spec.scenarios().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(spec.scenarios().get(i)).append('"');
        }
        sb.append("],\n  \"epochs\": [");
        for (int i = 0; i < spec.epochs().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(spec.epochs().get(i));
        }
        sb.append("],\n");
        sb.append("  \"layers\": [\"elevation\", \"temperature\", \"precipitation\", \"seasonality\", \"density\", \"biomes\"],\n");
        sb.append("  \"sources\": [\"NOAA ETOPO 2022 60s\", \"WorldClim v2.1 5m\", \"HYDE 3.4 5m\", \"Lambeck et al. 2014\"]\n}\n");
        Files.writeString(regionDir.resolve("region_manifest.json"), sb.toString(), StandardCharsets.UTF_8);
    }

    /** Writes human-readable provenance {@code README.md} for one region directory. */
    public static void writeRegionReadme(Path regionDir, RegionSpec spec, int w, int h) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# Regional High-Resolution Raster Suite: ").append(spec.displayName()).append("\n\n");
        sb.append("- **Region Key**: `").append(spec.regionKey()).append("`\n");
        sb.append("- **Target H3 Resolution**: Res ").append(spec.h3TargetResolution()).append("\n");
        sb.append(String.format(Locale.US, "- **Geographic Bounds (WGS84)**: Lat `[%.2f, %.2f]`, Lon `[%.2f, %.2f]`%s%n",
                spec.bounds().minLat(), spec.bounds().maxLat(), spec.bounds().minLng(), spec.bounds().maxLng(),
                spec.bounds().wrapsAntimeridian() ? " *(crosses antimeridian)*" : ""));
        sb.append(String.format(Locale.US, "- **Pixel Dimensions**: `%d x %d` (`%.0f\"` / pixel)%n", w, h, spec.arcSecondsPerPixel()));
        sb.append("- **Covered Scenarios**: ").append(String.join(", ", spec.scenarios().stream().map(s -> "`" + s + "`").toList())).append("\n");
        sb.append("- **Multi-Epoch Checkpoints**: ").append(spec.epochs()).append("\n");
        sb.append("- **Layers**: `elevation` (16-bit), `temperature` (16-bit), `precipitation` (16-bit), `seasonality` (16-bit), `density` (16-bit pycnophylactic), `biomes` (24-bit RGB), each paired with an ESRI `.pgw` world file.\n");
        sb.append("- **Provenance**: NOAA ETOPO 2022 60s, WorldClim v2.1 5m, HYDE 3.4 5m, Lambeck et al. (2014) eustatic sea-level curve.\n");
        Files.writeString(regionDir.resolve("README.md"), sb.toString(), StandardCharsets.UTF_8);
    }

    /** Writes the master catalog {@code README.md} inside {@code data/maps/ether/earth/regions/}. */
    public static void writeRootReadme(Path regionsRoot, List<RegionSpec> specs) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# Ether High-Resolution Regional Windowed Rasters\n\n");
        sb.append("This directory contains arbitrary-resolution regional raster suites covering all 17 H3 Resolution 5, 6, and 7 windowed scenarios.\n");
        sb.append("Each region includes multi-epoch checkpoints (start, intermediate statistical comparison horizons, and end epochs) with pycnophylactic population conservation against the global `2048x1024` baseline.\n\n");
        sb.append("## Regional Catalog\n\n");
        sb.append("| Region Key | H3 Res | Dimensions | Pixel Size | Bounds (Lat x Lon) | Epochs | Scenarios |\n");
        sb.append("| :--- | :---: | :---: | :---: | :--- | :---: | :--- |\n");
        for (RegionSpec s : specs) {
            sb.append(String.format(Locale.US,
                    "| `%s` | %d | %dx%d | %.0f\" | `[%.1f..%.1f] x [%.1f..%.1f]` | %d | %s |%n",
                    s.regionKey(), s.h3TargetResolution(), s.width(), s.height(), s.arcSecondsPerPixel(),
                    s.bounds().minLat(), s.bounds().maxLat(), s.bounds().minLng(), s.bounds().maxLng(),
                    s.epochs().size(), String.join(", ", s.scenarios())));
        }
        sb.append("\n## Importing Custom Arbitrary-Resolution Rasters\n\n");
        sb.append("Drop any custom PNG (any pixel width/height, 8-bit or 16-bit grayscale, or 24-bit RGB) into:\n");
        sb.append("`data/maps/ether/<planet>/regions/<your_region>/<epoch>/<layer>.png`\n");
        sb.append("alongside a companion ESRI World File (`<layer>.pgw` / `.tfw` / `.wld`) or a `region_manifest.json` declaring `minLat`, `maxLat`, `minLng`, `maxLng`.\n");
        sb.append("Per-layer world files automatically override manifest bounds, so mixed resolutions across layers are natively supported.\n");
        Files.writeString(regionsRoot.resolve("README.md"), sb.toString(), StandardCharsets.UTF_8);
    }
}
