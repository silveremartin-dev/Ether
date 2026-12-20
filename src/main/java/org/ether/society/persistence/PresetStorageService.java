/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvère Martin-Michiellot
 */
package org.ether.society.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.ether.society.config.EtherPaths;
import org.ether.society.model.EcologyPreset;
import org.ether.society.model.Scenario;
import org.ether.society.generation.PlanetPreset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.stream.Stream;

/**
 * Service orchestrating the loading, exporting, and persistence of all
 * factory and user presets across Planets, Ecology, Scenarios, and Leaders.
 */
public final class PresetStorageService {
    private static final Logger logger = LoggerFactory.getLogger(PresetStorageService.class);
    private static final ObjectMapper mapper = EtherJsonHelper.getPrettyMapper();
    private static volatile List<PlanetPreset> cachedPlanetPresets;
    private static volatile List<EcologyPreset> cachedEcologyPresets;
    private static volatile List<Scenario> cachedScenarios;

    private PresetStorageService() {
        // Utility
    }

    /** Invalidates cached preset lists so subsequent loads re-scan disk. */
    public static void invalidateCache() {
        cachedPlanetPresets = null;
        cachedEcologyPresets = null;
        cachedScenarios = null;
    }

    /**
     * Get mapper.
     *
     * @return the resulting computation or state reference
     */
    public static ObjectMapper getMapper() {
        return mapper;
    }

    /**
     * Converts a preset/scenario name to a clean, canonical filename slug.
     */
    public static String slugify(String name) {
        if (name == null || name.isBlank()) return "custom";
        String normalized = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();
        
        // Built-in planetary preset slug mappings (strictly anchored to avoid colliding with custom names)
        String trimmed = normalized.trim();
        if (trimmed.equals("terran") || trimmed.equals("earth") || trimmed.contains("terre (terran)")) return "earth_modern";
        if (trimmed.contains("-1 000") || trimmed.equals("earth_iron_1000bp")) return "earth_iron_1000bp";
        if (trimmed.contains("-1 900") || trimmed.equals("earth_bronze_1900bp")) return "earth_bronze_1900bp";
        if (trimmed.contains("-3 000") || trimmed.equals("earth_lh_3000bp")) return "earth_lh_3000bp";
        if (trimmed.contains("-6 000") || trimmed.contains("sahara vert")) return "earth_mh_6000bp";
        if (trimmed.contains("-10 000") || trimmed.equals("earth_eh_10000bp")) return "earth_eh_10000bp";
        if (trimmed.contains("-20 000") || trimmed.equals("earth_lgm_20000bp")) return "earth_lgm_20000bp";
        if (trimmed.contains("-25 000") || trimmed.contains("beringie")) return "earth_lgm_onset_25000bp";
        if (trimmed.contains("-50 000") || trimmed.contains("sahul")) return "earth_mis3_50000bp";
        if (trimmed.contains("-100 000") || trimmed.contains("interglaciaire")) return "earth_lig_100000bp";
        if (trimmed.equals("mars") || trimmed.startsWith("mars (")) return "mars";
        if (trimmed.equals("venus") || trimmed.startsWith("venus (")) return "venus";
        if (trimmed.equals("lune") || trimmed.equals("moon") || trimmed.startsWith("moon (") || trimmed.startsWith("lune (")) return "moon";
        if (trimmed.equals("mercure") || trimmed.equals("mercury") || trimmed.startsWith("mercury (")) return "mercury";
        if (trimmed.equals("titan") || trimmed.startsWith("titan (")) return "titan";
        if (trimmed.equals("super-terre") || trimmed.equals("super_earth")) return "super_earth";
        if (trimmed.equals("eyeball") || trimmed.equals("eyeball_world")) return "eyeball_world";
        if (trimmed.equals("oceania") || trimmed.equals("ocean world")) return "oceania";
        if (trimmed.equals("boreas") || trimmed.equals("glaciaire")) return "boreas";
        if (trimmed.equals("archipel") || trimmed.equals("archipelago")) return "archipelago";

        String slug = trimmed.replaceAll("[^a-z0-9\\-_]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "");
        return slug.isBlank() ? "preset_" + (name.hashCode() & 0x7FFFFFFF) : slug;
    }

    // --- Planetary Presets ---

    /**
     * Load all planet presets.
     *
     * @return the resulting computation or state reference
     */
    public static List<PlanetPreset> loadAllPlanetPresets() {
        List<PlanetPreset> cached = cachedPlanetPresets;
        if (cached != null) return new ArrayList<>(cached);
        Map<String, PlanetPreset> presets = new LinkedHashMap<>();

        // 1. Load built-ins as baseline
        for (PlanetPreset p : PlanetPreset.getPresets()) {
            presets.put(p.name(), p);
        }

        // 2. Load from data/presets/planets/
        Path planetsDir = EtherPaths.getPresetsPlanetsDir();
        if (Files.exists(planetsDir)) {
            try (Stream<Path> stream = Files.list(planetsDir)) {
                stream.filter(p -> p.toString().endsWith(".json"))
                        .forEach(p -> {
                            try {
                                PlanetPreset loaded = mapper.readValue(p.toFile(), PlanetPreset.class);
                                if (loaded != null && loaded.name() != null) {
                                    presets.put(loaded.name(), loaded);
                                }
                            } catch (Exception e) {
                                logger.warn("Could not read planet preset JSON {}: {}", p.getFileName(), e.getMessage());
                            }
                        });
            } catch (IOException e) {
                logger.warn("Could not scan planet presets directory: {}", e.getMessage());
            }
        }

        // 3. Merge user custom presets from user directory
        Path userPresetFile = EtherPaths.getUserPresetsDir().resolve("planet_presets.json");
        if (Files.exists(userPresetFile) && userPresetFile.toFile().length() > 2) {
            try {
                List<PlanetPreset> userList = mapper.readValue(userPresetFile.toFile(),
                        mapper.getTypeFactory().constructCollectionType(List.class, PlanetPreset.class));
                if (userList != null) {
                    for (PlanetPreset up : userList) {
                        if (up != null && up.name() != null) {
                            presets.put(up.name(), up);
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("Could not load user planet presets: {}", e.getMessage());
            }
        }

        List<PlanetPreset> result = List.copyOf(presets.values());
        cachedPlanetPresets = result;
        return new ArrayList<>(result);
    }

    // a”€a”€ Ecology Presets a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€

    /**
     * Load all ecology presets.
     *
     * @return the resulting computation or state reference
     */
    public static List<EcologyPreset> loadAllEcologyPresets() {
        List<EcologyPreset> cached = cachedEcologyPresets;
        if (cached != null) return new ArrayList<>(cached);
        Map<String, EcologyPreset> presets = new LinkedHashMap<>();

        // 1. Load built-in baseline
        for (EcologyPreset ep : EcologyPreset.getBuiltInPresets()) {
            presets.put(ep.name(), ep);
        }

        // 2. Load from data/presets/ecology/
        Path ecoDir = EtherPaths.getPresetsEcologyDir();
        if (Files.exists(ecoDir)) {
            try (Stream<Path> stream = Files.list(ecoDir)) {
                stream.filter(p -> p.toString().endsWith(".json"))
                        .forEach(p -> {
                            try {
                                EcologyPreset loaded = mapper.readValue(p.toFile(), EcologyPreset.class);
                                if (loaded != null && loaded.name() != null) {
                                    presets.put(loaded.name(), loaded);
                                }
                            } catch (Exception e) {
                                logger.warn("Could not read ecology preset JSON {}: {}", p.getFileName(), e.getMessage());
                            }
                        });
            } catch (IOException e) {
                logger.warn("Could not scan ecology presets directory: {}", e.getMessage());
            }
        }

        List<EcologyPreset> result = List.copyOf(presets.values());
        cachedEcologyPresets = result;
        return new ArrayList<>(result);
    }

    /**
     * Persists a custom {@link EcologyPreset} to {@code data/presets/ecology/} and invalidates the cache.
     *
     * @param preset ecology preset to save
     * @throws IOException if the JSON file cannot be written
     */
    public static synchronized void saveEcologyPreset(EcologyPreset preset) throws IOException {
        if (preset == null || preset.name() == null || preset.name().isBlank()) return;
        Path ecoDir = EtherPaths.getPresetsEcologyDir();
        Files.createDirectories(ecoDir);
        Path target = EtherPaths.resolveSafeChildPath(ecoDir, slugify(preset.name()) + ".json");
        EtherJsonHelper.writePrettyAtomic(target, preset);
        cachedEcologyPresets = null;
    }

    /**
     * Deletes a custom {@link EcologyPreset} JSON file from {@code data/presets/ecology/} and invalidates the cache.
     *
     * @param preset ecology preset to delete
     * @return {@code true} if a backing file was deleted
     * @throws IOException if the file deletion fails
     */
    public static synchronized boolean deleteEcologyPreset(EcologyPreset preset) throws IOException {
        if (preset == null || preset.name() == null || preset.name().isBlank()) return false;
        Path ecoDir = EtherPaths.getPresetsEcologyDir();
        Path target = EtherPaths.resolveSafeChildPath(ecoDir, slugify(preset.name()) + ".json");
        boolean deleted = Files.deleteIfExists(target);
        cachedEcologyPresets = null;
        return deleted;
    }

    // a”€a”€ Scenario Presets a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€

    /**
     * Load all scenarios.
     *
     * @return the resulting computation or state reference
     */
    public static List<Scenario> loadAllScenarios() {
        List<Scenario> cached = cachedScenarios;
        if (cached != null) return new ArrayList<>(cached);
        Map<String, Scenario> scenarios = new LinkedHashMap<>();
        java.util.function.Function<Scenario, String> keyExtractor = s -> {
            String key = s.getPresetKey();
            if (key == null || key.isBlank()) {
                key = s.resolvePresetKey();
            }
            if (key != null && !key.isBlank()) {
                String clean = key.toLowerCase(Locale.ROOT).trim();
                // Strip redundant planet prefix
                clean = clean.replaceAll("^(earth|mars|moon|venus|mercury|titan|super_earth|eyeball_world|oceania|boreas|archipelago)_+", "");
                return clean;
            }
            return slugify(s.getName());
        };

        // 1. Load from data/presets/scenarios/
        Path scDir = EtherPaths.getPresetsScenariosDir();
        if (Files.exists(scDir)) {
            try (Stream<Path> stream = Files.list(scDir)) {
                stream.filter(p -> p.toString().endsWith(".json"))
                        .forEach(p -> {
                            try {
                                Scenario loaded = mapper.readValue(p.toFile(), Scenario.class);
                                if (loaded != null) {
                                    String fileSlug = p.getFileName().toString().replaceFirst("\\.json$", "");
                                    if (loaded.getName() == null || loaded.getName().isBlank()) {
                                        loaded.setName(fileSlug);
                                    }
                                    if (loaded.getPresetKey() == null || loaded.getPresetKey().isBlank()) {
                                        loaded.setPresetKey(fileSlug);
                                    }
                                    scenarios.put(keyExtractor.apply(loaded), loaded);
                                }
                            } catch (Exception e) {
                                logger.warn("Could not read scenario preset JSON {}: {}", p.getFileName(), e.getMessage());
                            }
                        });
            } catch (IOException e) {
                logger.warn("Could not scan scenario presets directory: {}", e.getMessage());
            }
        }

        // 3. Merge user saved scenarios
        Path userScFile = EtherPaths.getUserPresetsDir().resolve("scenarios.json");
        if (Files.exists(userScFile) && userScFile.toFile().length() > 2) {
            try {
                List<Scenario> userList = mapper.readValue(userScFile.toFile(),
                        mapper.getTypeFactory().constructCollectionType(List.class, Scenario.class));
                if (userList != null) {
                    for (Scenario us : userList) {
                        if (us != null && us.getName() != null) {
                            scenarios.put(keyExtractor.apply(us), us);
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("Could not load user scenarios: {}", e.getMessage());
            }
        }

        // 4. Secondary deduplication by (Planet + StartYear + Normalized Key)
        Map<String, Scenario> deduplicated = new LinkedHashMap<>();
        for (Scenario s : scenarios.values()) {
            String pName = s.getPlanetPreset() != null ? s.getPlanetPreset().getCanonicalPlanet() : "earth";
            String dedupKey = pName + ":" + s.getStartDateYear() + ":" + keyExtractor.apply(s);
            deduplicated.put(dedupKey, s);
        }

        Map<String, Scenario> uniqueByName = new LinkedHashMap<>();
        for (Scenario s : deduplicated.values()) {
            if (s.getName() != null) {
                uniqueByName.put(s.getName().trim(), s);
            }
        }
        List<Scenario> result = new ArrayList<>(uniqueByName.values());
        result.sort(Comparator.comparingLong(Scenario::getStartDateYear));
        cachedScenarios = List.copyOf(result);
        return result;
    }

    // a”€a”€ Factory Presets Disk Synchronization a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€a”€

    /**
     * Exports all factory presets (planets, ecology, scenarios) to the project data/presets directory
     * and classpath resources directory to guarantee version control and file availability.
     */
    public static void exportAllFactoryPresets() {
        exportPlanetPresets();
        exportEcologyPresets();
        invalidateCache();
    }

    private static void exportPlanetPresets() {
        Path targetDir = EtherPaths.getPresetsPlanetsDir();
        Path resDir = Path.of("src", "main", "resources", "data", "presets", "planets");
        for (PlanetPreset p : PlanetPreset.getPresets()) {
            String filename = slugify(p.name()) + ".json";
            writeJsonSafely(targetDir.resolve(filename), p);
            if (Files.exists(Path.of("src", "main", "resources"))) {
                writeJsonSafely(resDir.resolve(filename), p);
            }
        }
    }

    private static void exportEcologyPresets() {
        Path targetDir = EtherPaths.getPresetsEcologyDir();
        Path resDir = Path.of("src", "main", "resources", "data", "presets", "ecology");
        for (EcologyPreset ep : EcologyPreset.getBuiltInPresets()) {
            String filename = slugify(ep.name()) + ".json";
            writeJsonSafely(targetDir.resolve(filename), ep);
            if (Files.exists(Path.of("src", "main", "resources"))) {
                writeJsonSafely(resDir.resolve(filename), ep);
            }
        }
    }

    /**
     * Formats scenario preset filename in standard pattern: <planet>_<year>_<location_and_topic>.json
     */
    public static String getStandardizedScenarioFilename(Scenario s) {
        String planetSlug = "earth";
        if (s.getPlanetPreset() != null && s.getPlanetPreset().name() != null) {
            String pName = s.getPlanetPreset().name().toLowerCase(Locale.ROOT);
            if (pName.contains("super-terre") || pName.contains("super_earth") || pName.contains("gaia")) planetSlug = "super_earth";
            else if (pName.contains("mars") || pName.contains("ares")) planetSlug = "mars";
            else if (pName.contains("venus") || pName.contains("vénus") || pName.contains("hesperos")) planetSlug = "venus";
            else if (pName.contains("moon") || pName.contains("lune") || pName.contains("selene")) planetSlug = "moon";
            else if (pName.contains("mercury") || pName.contains("mercure") || pName.contains("hermes")) planetSlug = "mercury";
            else if (pName.contains("titan")) planetSlug = "titan";
            else if (pName.contains("synchrone") || pName.contains("eyeball")) planetSlug = "eyeball_world";
            else if (pName.contains("ocean") || pName.contains("océan") || pName.contains("oceania")) planetSlug = "oceania";
            else if (pName.contains("boreas")) planetSlug = "boreas";
            else if (pName.contains("archipel") || pName.contains("archipelago")) planetSlug = "archipelago";
            else if (pName.contains("terre") || pName.contains("earth") || pName.contains("glaciaire") || pName.contains("interglaciaire")) planetSlug = "earth";
        }
        long startYear = s.getStartDateYear();
        String yearPart = (startYear >= 0 ? "+" + startYear : String.valueOf(startYear));
        String key = s.getPresetKey() != null && !s.getPresetKey().isBlank() ? s.getPresetKey() : slugify(s.getName());
        String cleanKey = key.replaceAll("^(earth|mars|moon|venus|mercury|titan|super_earth|eyeball_world|oceania|boreas|archipelago)_+", "");
        return planetSlug + "_" + yearPart + "_" + cleanKey + ".json";
    }

    private static void writeJsonSafely(Path targetFile, Object data) {
        try {
            if (targetFile.getParent() != null && !Files.exists(targetFile.getParent())) {
                Files.createDirectories(targetFile.getParent());
            }
            Path tmp = targetFile.resolveSibling(targetFile.getFileName() + ".tmp");
            mapper.writeValue(tmp.toFile(), data);
            Files.move(tmp, targetFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.warn("Could not write preset file {}: {}", targetFile, e.getMessage());
        }
    }
}


