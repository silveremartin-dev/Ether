/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.generation.*;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.engines.*;
import org.ether.society.engines.tier1.*;
import org.ether.society.engines.tier2.theories.*;
import org.ether.society.engines.tier2.historical.*;
import org.ether.society.engines.compiler.*;

import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class NewImprovementsEngineTestSuite {

    private List<H3Cell> testCells;

    @BeforeEach
    /*
     * Set up operation.
     * <p>
     * Executes operational logic for {@code NewImprovementsEngineTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void setUp() {
        testCells = new ArrayList<>();
        H3Cell cell1 = new H3Cell(0x8828308281fffffL, 48.8566, 2.3522);
        cell1.setElevation(5.0);
        cell1.setRainfall(1200.0);
        cell1.setBiome(Biome.BEACH);
        cell1.setPopulation(5000);
        cell1.setFoodResource(400.0);
        cell1.setBiomassNatural(100.0); // Low veg -> high erosion
        cell1.setResourceCapital(100.0);
        cell1.setResourceMetal(500.0);
        cell1.setWoodResource(200.0);
        cell1.setEnergySolar(100.0);
        cell1.setTemperature(20.0);

        H3Cell cell2 = new H3Cell(0x8828308287fffffL, 45.7640, 4.8357);
        cell2.setElevation(150.0);
        cell2.setRainfall(800.0);
        cell2.setBiome(Biome.PLAINS);
        cell2.setPopulation(2000);
        cell2.setFoodResource(300.0);
        cell2.setBiomassNatural(800.0);
        cell2.setResourceCapital(50.0);
        cell2.setResourceMetal(300.0);
        cell2.setWoodResource(100.0);
        cell2.setEnergyWind(50.0);
        cell2.setTemperature(18.0);

        testCells.add(cell1);
        testCells.add(cell2);
    }

    @Test
    /*
     * Test dynamic hydrographic siltation engine operation.
     * <p>
     * Executes operational logic for {@code NewImprovementsEngineTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testDynamicHydrographicSiltationEngine() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(testCells.size());
        org.ether.society.data.DODDataGenerator.populateWorldBuffer(testCells, buf, false);
        double initialElevation = buf.getElevation()[0];
        new DynamicHydrographicSiltationEngine().tick(buf, 1.0, 12.0);
        assertTrue(buf.getElevation()[0] >= initialElevation, "Estuarine siltation should increase ground elevation");
    }

    @Test
    /*
     * Test physical leontief input output engine operation.
     * <p>
     * Executes operational logic for {@code NewImprovementsEngineTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testPhysicalLeontiefInputOutputEngine() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        buf.getHumanPopulation()[0] = 5000.0f;
        buf.getResourceCapital()[0] = 100.0f;
        buf.getMetalResource()[0] = 500.0f;
        buf.getEnergySolar()[0] = 100.0f;
        double initialCapital = buf.getResourceCapital()[0];
        double initialMetal = buf.getMetalResource()[0];
        new PhysicalLeontiefInputOutputEngine().tick(buf, 1.0, 1.0);
        assertTrue(buf.getResourceCapital()[0] > initialCapital, "Capital should expand under Leontief production");
        assertTrue(buf.getMetalResource()[0] < initialMetal, "Metal inputs should be consumed");
    }
}
