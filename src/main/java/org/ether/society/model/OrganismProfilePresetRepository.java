/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.model;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * External JSON Preset Registry for {@link OrganismBiophysicalProfile} Taxa.
 * <p>
 * Loads canonical and user-extended species profiles from {@code data/presets/taxa/organism_profiles.json}
 * (with classpath and built-in fallback), supports loading custom {@code "OTHER"} taxon profiles
 * from arbitrary JSON files, and resolves historically appropriate hominin taxa for deep-time epochs.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class OrganismProfilePresetRepository {

    private static final Logger logger = LoggerFactory.getLogger(OrganismProfilePresetRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path EXTERNAL_TAXA_JSON = Path.of("data/presets/taxa/organism_profiles.json");
    private static final String CLASSPATH_TAXA_JSON = "/data/presets/taxa/organism_profiles.json";

    /** Canonical identifier for a user-supplied custom JSON taxon profile. */
    public static final String OTHER_TAXON_ID = "OTHER";

    private OrganismProfilePresetRepository() {
    }

    /**
     * Loads all available taxon profiles from {@code data/presets/taxa/organism_profiles.json},
     * falling back to classpath resources and built-in canonical presets.
     *
     * @return ordered unmodifiable list of available biophysical taxon profiles
     */
    public static List<OrganismBiophysicalProfile> loadAllPresets() {
        Map<String, OrganismBiophysicalProfile> merged = new LinkedHashMap<>();
        for (OrganismBiophysicalProfile p : OrganismBiophysicalProfile.allPresets()) {
            merged.put(p.speciesIdentifier(), p);
        }
        List<OrganismBiophysicalProfile> fromJson = readJsonList();
        for (OrganismBiophysicalProfile p : fromJson) {
            if (p != null && p.speciesIdentifier() != null && !p.speciesIdentifier().isBlank()) {
                merged.put(p.speciesIdentifier().trim().toUpperCase(Locale.ROOT), p);
            }
        }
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
     * Resolves a taxon profile by ID from the JSON preset catalog, defaulting to {@code HOMO_SAPIENS}.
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
     * Loads a single custom {@link OrganismBiophysicalProfile} from a user-provided JSON file
     * (used when selecting the {@code "OTHER"} taxon option).
     *
     * @param jsonFile path to a JSON file encoding a single {@link OrganismBiophysicalProfile}
     * @return parsed biophysical profile
     * @throws IOException if the file cannot be read or parsed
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

    /**
     * Returns {@code true} if cultural/institutional Stratum 3 (Type B) human engines are applicable
     * to the given taxon identifier. Archaic hominins and non-human social species run autonomously
     * on Stratum 1 Kernels + Stratum 2 Collective Law Operators alone.
     *
     * @param taxonId taxon identifier
     * @return {@code true} only for {@code HOMO_SAPIENS} (or null/blank default)
     */
    public static boolean supportsHomoSapiensTypeBEngines(String taxonId) {
        return taxonId == null || taxonId.isBlank()
                || OrganismBiophysicalProfile.HOMO_SAPIENS.speciesIdentifier().equalsIgnoreCase(taxonId.trim());
    }

    private static List<OrganismBiophysicalProfile> readJsonList() {
        try {
            if (Files.exists(EXTERNAL_TAXA_JSON)) {
                return MAPPER.readValue(EXTERNAL_TAXA_JSON.toFile(), new TypeReference<>() {});
            }
            try (InputStream is = OrganismProfilePresetRepository.class.getResourceAsStream(CLASSPATH_TAXA_JSON)) {
                if (is != null) {
                    return MAPPER.readValue(is, new TypeReference<>() {});
                }
            }
        } catch (IOException ex) {
            logger.warn("Failed to load external taxon JSON presets, using built-in defaults: {}", ex.getMessage());
        }
        return List.of();
    }
}
