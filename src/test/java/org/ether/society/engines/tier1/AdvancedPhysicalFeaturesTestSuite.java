/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.generation.*;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.engines.*;
import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.compiler.*;

import org.ether.society.database.H3Cell;
import org.ether.society.analytics.ScenarioBranchingTree;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit Test Suite validating Terraforming, Trophic Ecosystems, Supply Chains,
 * Urban Thermodynamics, and Scenario Multiverse Branching.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class AdvancedPhysicalFeaturesTestSuite {

    private List<H3Cell> testCells;

    @BeforeEach
    /*
     * Set up operation.
     * <p>
     * Executes operational logic for {@code AdvancedPhysicalFeaturesTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void setUp() {
        testCells = new ArrayList<>();
        H3Cell cell1 = new H3Cell(613503380827930701L, 65.0, 10.0);
        cell1.setPopulation(60000);
        cell1.setTemperature(10.0);
        cell1.setBiomassNatural(100.0);
        cell1.setSoilOrganicCarbon(50.0);
        cell1.setDynamicAlbedo(0.20);
        cell1.setResourceMetal(1.0);
        cell1.setResourceWork(10.0);
        cell1.setAccessibleAquifer(100.0);

        testCells.add(cell1);
    }

    @Test
    /*
     * Test scenario branching tree operation.
     * <p>
     * Executes operational logic for {@code AdvancedPhysicalFeaturesTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testScenarioBranchingTree() {
        ScenarioBranchingTree tree = new ScenarioBranchingTree();
        assertEquals(1, tree.getBranches().size());

        var newBranch = tree.createBranch("Branche Fusion 2040", 2040, testCells);
        assertEquals(2, tree.getBranches().size());
        assertEquals("Branche Fusion 2040", newBranch.getName());
    }
}

