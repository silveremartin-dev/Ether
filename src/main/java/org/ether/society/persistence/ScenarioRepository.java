/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.persistence;

import org.ether.society.model.Scenario;
import java.util.List;
import java.util.Optional;

/**
 * <h1>Scenario Repository</h1>
 * <p>
 * Core operational component for the Ether civilizational and planetary simulation framework.<br>
 * Integrates cellular dynamics, data structures, and deterministic state transitions.
 * </p>
 * 
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class ScenarioRepository extends JsonRepository<Scenario> {

    /**
     * Scenario repository.
     *
     */
    public ScenarioRepository() {
        super("scenarios.json", Scenario.class);
    }

    /**
     * Get all scenarios.
     *
     * @return the resulting computation or state reference
     */
    public List<Scenario> getAllScenarios() {
        return PresetStorageService.loadAllScenarios();
    }

    /**
     * Save or update.
     *
     * @param scenario the scenario parameter (Scenario)
     */
    public void saveOrUpdate(Scenario scenario) {
        if (scenario == null) return;
        List<Scenario> all = findAll();
        all.removeIf(s -> s != null && java.util.Objects.equals(s.getName(), scenario.getName()));
        all.add(scenario);
        saveAll(all);
    }

    @Override
    public void delete(Scenario scenario) {
        if (scenario == null) return;
        List<Scenario> all = findAll();
        boolean removed = all.removeIf(s -> s != null && java.util.Objects.equals(s.getName(), scenario.getName()));
        if (removed) {
            saveAll(all);
        }
    }

    /**
     * Find by name.
     *
     * @param name the name parameter (String)
     * @return the resulting computation or state reference
     */
    public Optional<Scenario> findByName(String name) {
        return findAll().stream()
                .filter(s -> s != null && java.util.Objects.equals(s.getName(), name))
                .findFirst();
    }
}
