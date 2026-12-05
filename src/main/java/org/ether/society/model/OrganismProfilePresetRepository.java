/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.model;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.ether.society.config.EtherPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Directory-Scanning JSON Preset Repository for {@link OrganismBiophysicalProfile} Taxa.
 *
 * <p>Follows the same drop-in directory convention as planetary, ecology, and scenario presets:
 * automatically scans every {@code *.json} file (one JSON file per taxon) inside
 * {@link EtherPaths#getPresetsTaxaDir()} ({@code data/presets/taxa/}) and
 * {@link EtherPaths#getUserPresetsTaxaDir()} ({@code ~/.ether_society/user_presets/taxa/}),
 * merging them over built-in canonical presets. Also supports ad-hoc loading of a standalone
 * {@code "OTHER"} JSON file.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class OrganismProfilePresetRepository {

    private static final Logger logger = LoggerFactory.getLogger(OrganismProfilePresetRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** Canonical identifier for an ad-hoc user-supplied JSON taxon profile. */
    public static final String OTHER_TAXON_ID = "OTHER";

    private OrganismProfilePresetRepository() {
    }

    /**
     * Loads all available taxon profiles by merging built-in canonical presets with every
     * {@code *.json} file found in {@code data/presets/taxa/} and the user drop-in directory
     * {@code <user_presets>/taxa/}.
     *
     * @return ordered unmodifiable list of available biophysical taxon profiles
     */
    public static List<OrganismBiophysicalProfile> loadAllPresets() {
        Map<String, OrganismBiophysicalProfile> merged = new LinkedHashMap<>();
        for (OrganismBiophysicalProfile p : OrganismBiophysicalProfile.allPresets()) {
            merged.put(p.speciesIdentifier().toUpperCase(Locale.ROOT), p);
        }
        scanDirectoryInto(EtherPaths.getPresetsTaxaDir(), merged);
        scanDirectoryInto(EtherPaths.getUserPresetsTaxaDir(), merged);
        return Collections.unmodifiableList(new ArrayList<>(merged.values()));
    }

    /**
     * Returns all selectable taxon identifiers for UI dropdowns, including {@link #OTHER_TAXON_ID}.
     *
     * @return ordered list of taxon IDs ending with {@code "OTHER"}
     */
    public static List<String> getSelectableTaxonIds() {
        List<String> ids = new ArrayList<>();
        for (OrganismBiophysicalProfile p : loadAllPresets()) {
            ids.add(p.speciesIdentifier());
        }
        ids.add(OTHER_TAXON_ID);
        return Collections.unmodifiableList(ids);
    }

    /**
     * Resolves a taxon profile by ID from the scanned JSON directories, defaulting to {@code HOMO_SAPIENS}.
     *
     * @param speciesId species identifier
     * @return resolved {@link OrganismBiophysicalProfile}
     */
    public static OrganismBiophysicalProfile resolveById(String speciesId) {
        if (speciesId == null || speciesId.isBlank()) {
            return OrganismBiophysicalProfile.HOMO_SAPIENS;
        }
        String key = speciesId.trim().toUpperCase(Locale.ROOT);
        for (OrganismBiophysicalProfile p : loadAllPresets()) {
            if (p.speciesIdentifier().equalsIgnoreCase(key)) {
                return p;
            }
        }
        return OrganismBiophysicalProfile.fromId(key);
    }

    /**
     * Loads a single custom {@link OrganismBiophysicalProfile} from a user-provided JSON file.
     *
     * @param jsonFile path to a JSON file encoding a single {@link OrganismBiophysicalProfile}
     * @return parsed biophysical profile
     * @throws IOException if the file cannot be read or contains invalid biophysical parameters
     */
    public static OrganismBiophysicalProfile loadCustomProfileFromJson(Path jsonFile) throws IOException {
        if (jsonFile == null || !Files.exists(jsonFile)) {
            throw new IOException("Custom taxon JSON file not found: " + jsonFile);
        }
        OrganismBiophysicalProfile parsed = MAPPER.readValue(jsonFile.toFile(), OrganismBiophysicalProfile.class);
        if (parsed == null || parsed.adultBodyMassKg() <= 0.0 || parsed.kleiberNormalizationWatts() <= 0.0) {
            throw new IOException("Invalid OrganismBiophysicalProfile parameters in " + jsonFile);
        }
        return parsed;
    }

    /**
     * Resolves the paleoanthropologically appropriate default hominin taxon for a given Earth epoch.
     * Epochs prior to \(-300\,000\text{ BP}\) default to archaic hominins rather than <i>Homo sapiens</i>.
     *
     * @param planetKey planetary preset key
     * @param year      start calendar year (negative = BCE/BP)
     * @return canonical taxon identifier
     */
    public static String defaultTaxonForEpoch(String planetKey, long year) {
        boolean isEarth = planetKey == null || "earth".equalsIgnoreCase(planetKey.trim());
        if (!isEarth) {
            return OrganismBiophysicalProfile.HOMO_SAPIENS.speciesIdentifier();
        }
        if (year < -2_000_000L) {
            return OrganismBiophysicalProfile.AUSTRALOPITHECUS_AFARENSIS.speciesIdentifier();
        }
        if (year < -1_500_000L) {
            return OrganismBiophysicalProfile.HOMO_HABILIS.speciesIdentifier();
        }
        if (year < -300_000L) {
            return OrganismBiophysicalProfile.HOMO_ERECTUS.speciesIdentifier();
        }
        return OrganismBiophysicalProfile.HOMO_SAPIENS.speciesIdentifier();
    }

    private static void scanDirectoryInto(Path directory, Map<String, OrganismBiophysicalProfile> target) {
        if (directory == null || !Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            List<Path> jsonFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .toList();
            for (Path file : jsonFiles) {
                try {
                    OrganismBiophysicalProfile loaded = MAPPER.readValue(file.toFile(), OrganismBiophysicalProfile.class);
                    if (loaded != null && loaded.speciesIdentifier() != null && !loaded.speciesIdentifier().isBlank()
                            && loaded.adultBodyMassKg() > 0.0 && loaded.kleiberNormalizationWatts() > 0.0) {
                        target.put(loaded.speciesIdentifier().trim().toUpperCase(Locale.ROOT), loaded);
                    }
                } catch (IOException ex) {
                    logger.warn("Skipping invalid taxon JSON file {}: {}", file.getFileName(), ex.getMessage());
                }
            }
        } catch (IOException ex) {
            logger.warn("Could not scan taxa preset directory {}: {}", directory, ex.getMessage());
        }
    }
}
