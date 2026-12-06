/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.model;

import org.ether.society.generation.PlanetPreset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * <h1>FutureAndExoplanetScenarioRegistry</h1>
 * <p>
 * Canonical built-in scenario presets for Future Earth trajectories ($+2026\,\text{CE}$ to $+2150\,\text{CE}$),
 * Solar System colonization, and Exoplanetary civilizational configurations.<br>
 * Also orchestrates the unified {@link #getBuiltInScenarios()} assembly and {@link #resolvePresetKey(String, String)} lookup.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see Scenario
 * @see org.ether.society.persistence.PresetStorageService
 */
public final class FutureAndExoplanetScenarioRegistry {

    private FutureAndExoplanetScenarioRegistry() {
        // Static catalog utility class
    }

    /**
     * Resolves the canonical preset key for a scenario given its explicit key or display name.
     *
     * @param presetKey explicit preset key (may be null)
     * @param name      scenario name (may be null)
     * @return normalized preset key string
     */
    public static String resolvePresetKey(String presetKey, String name) {
        if (presetKey != null && !presetKey.isBlank()) {
            return presetKey.trim();
        }
        if (name != null && !name.isBlank()) {
            return org.ether.society.persistence.PresetStorageService.slugify(name);
        }
        return "unnamed_scenario";
    }

    /**
     * Assembles and returns the complete list of canonical built-in scenarios sorted chronologically.
     *
     * @return chronologically sorted list of built-in {@link Scenario} instances
     */
    public static List<Scenario> getBuiltInScenarios() {
        List<Scenario> list = new ArrayList<>(org.ether.society.persistence.PresetStorageService.loadAllScenarios());

        // Sort all canonical presets chronologically by start year
        list.sort(Comparator.comparingLong(Scenario::getStartDateYear));

        // Enforce precalculated map import mode for all canonical built-in scenarios
        for (Scenario sc : list) {
            if (sc.getTensorProceduralModes() == null || sc.getTensorProceduralModes().isEmpty()) {
                List<Boolean> modes = new ArrayList<>();
                int dims = sc.getCultureVectorDimensions() > 0 ? sc.getCultureVectorDimensions() : 9;
                for (int i = 0; i < dims; i++) {
                    modes.add(false); // false = Import of precalculated map
                }
                sc.setTensorProceduralModes(modes);
            }
        }

        return list;
    }
}
