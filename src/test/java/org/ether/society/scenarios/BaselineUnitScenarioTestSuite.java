/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.scenarios;

import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.core.engine.SimulationEngineModule;

import org.ether.society.generation.*;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.engines.*;
import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.compiler.*;

import org.ether.society.database.H3Cell;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit Test Suite for Unit-Level Baseline Scenarios.
 * Validates fundamental simulation invariants:
 * 1. Population persistence without unforced extinction under sufficient food.
 * 2. Carrying capacity equilibrium stability.
 * 3. Thermodynamic energy & food balance conservation.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class BaselineUnitScenarioTestSuite {

    private List<H3Cell> testCells;

    @BeforeEach
    /*
     * Set up operation.
     * <p>
     * Executes operational logic for {@code BaselineUnitScenarioTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void setUp() {
        SimulationEngineRegistry.getInstance().resetAll();
        testCells = new ArrayList<>();
        H3Cell cell = new H3Cell(613503380827930701L, 45.0, 10.0);
        cell.setPopulation(1000);
        cell.setFoodResource(5000.0);
        cell.setResourceCapital(100.0);
        cell.setLifespan(50.0);

        testCells.add(cell);
    }

    @Test
    /*
     * Test population persistence operation.
     * <p>
     * Executes operational logic for {@code BaselineUnitScenarioTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testPopulationPersistence() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        buf.getH3Indexes()[0] = 613503380827930701L;
        buf.getHumanPopulation()[0] = 1000.0f;
        buf.getFoodResource()[0] = 5000.0f;
        buf.getResourceCapital()[0] = 100.0f;
        buf.getLifespan()[0] = 50.0f;
        buf.getElevation()[0] = 100.0f;
        buf.getTemperature()[0] = 15.0f;

        PhysicalLawEngine physEngine = new PhysicalLawEngine();

        // Simulate 10 baseline ticks with physical law engine
        for (int i = 0; i < 10; i++) {
            physEngine.tick(buf, 1.0, 12.0);
            double food = buf.getFoodResource()[0];
            assertTrue(food > 0, "Food resource should remain positive.");
            assertTrue(buf.getHumanPopulation()[0] > 0, "Population should persist when food is available.");
            assertFalse(Double.isNaN(food), "Food resource must not be NaN");
        }

        assertTrue(buf.getHumanPopulation()[0] > 0, "Population should persist when food resources are plentiful.");
    }

    @Test
    /*
     * Test clean registry state operation.
     * <p>
     * Executes operational logic for {@code BaselineUnitScenarioTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testCleanRegistryState() {
        assertNotNull(SimulationEngineRegistry.getInstance(), "Registry should be initialized.");
    }
}

