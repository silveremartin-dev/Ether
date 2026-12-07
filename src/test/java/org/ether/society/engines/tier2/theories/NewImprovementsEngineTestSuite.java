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
     * Test bifurcation chaos engine operation.
     * <p>
     * Executes operational logic for {@code NewImprovementsEngineTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testBifurcationChaosEngine() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(2);
        buf.getHumanPopulation()[0] = 5000.0f;
        buf.getFoodResource()[0] = 400.0f;
        buf.getHumanPopulation()[1] = 2000.0f;
        buf.getFoodResource()[1] = 300.0f;
        // meanPop = 3500. diffs = +1500, -1500. diff^2 = 2.25e6.
        // variance = (2.25e6 + 2.25e6) / 2 = 2,250,000.0.
        new BifurcationChaosEngine().tick(buf, 1.0, 1.0);
        assertEquals(2_250_000.0, BifurcationChaosEngine.getGlobalSystemVariance(), 1e-1,
                "Analytical variance for {5000, 2000} must equal exactly 2.25e6");
        assertFalse(Double.isNaN(BifurcationChaosEngine.getGlobalLyapunovExponent()),
                "Lyapunov exponent must not be NaN");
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

    @Test
    public void testGeoengineeringAlbedoFeedbackEngine() {
        GeoengineeringAlbedoFeedbackEngine.resetState();
        org.ether.society.core.dod.WorldBuffer baseBuf = new org.ether.society.core.dod.WorldBuffer(testCells.size());
        org.ether.society.data.DODDataGenerator.populateWorldBuffer(testCells, baseBuf, false);
        double initialTemp = baseBuf.getTemperature()[0]; // 20.0 C

        GeoengineeringAlbedoFeedbackEngine engine = new GeoengineeringAlbedoFeedbackEngine();
        // Case 1: Initial state without massive tech cluster, cooling effect should be 0.0
        engine.tick(baseBuf, 1.0, 12.0);
        assertEquals(0.0, GeoengineeringAlbedoFeedbackEngine.getGlobalCoolingEffectCelsius(), 1e-4,
                "Baseline without active SAI deployment should have zero artificial cooling");
        assertEquals(initialTemp, baseBuf.getTemperature()[0], 1e-4, "Temperature should remain unchanged without SAI");

        // Case 2: Deploy planetary SAI with active high-tech industrial civilizations on canonical Res 4 cells
        org.ether.society.core.dod.WorldBuffer indBuf = new org.ether.society.core.dod.WorldBuffer(30);
        for (int i = 0; i < 30; i++) {
            indBuf.getCellAreaKm2Array()[i] = (float) org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2;
            indBuf.getHumanPopulation()[i] = 10000.0f;
            indBuf.getResourceCapital()[i] = 4500.0f * 10000.0f; // k_pc = 4500 kg/cap > 2500 kg/cap SAI threshold
            indBuf.getTemperature()[i] = 20.0f;
            indBuf.getRainfall()[i] = 1000.0f;
        }

        engine.tick(indBuf, 1.0, 12.0);
        // Crutzen (2006) / Robock et al. (2009): C^infty stratospheric loading with 1.5-yr residence time and logarithmic forcing
        double loadingTg = GeoengineeringAlbedoFeedbackEngine.getGlobalSaiAerosolLoadingTg();
        double expectedCooling = 1.5 * Math.log1p(loadingTg / 10.0);
        assertTrue(loadingTg > 5.0 && loadingTg <= 20.0,
                "SAI aerosol loading must build substantially for 30 high-tech Res 4 nodes (actual=" + loadingTg + " Tg)");
        assertEquals(expectedCooling, GeoengineeringAlbedoFeedbackEngine.getGlobalCoolingEffectCelsius(), 1e-6,
                "Stratospheric cooling must follow Crutzen/Robock logarithmic radiative forcing 1.5 * ln(1 + M/10)");
        assertTrue(indBuf.getTemperature()[0] < 20.0f,
                "Cell temperature must cool toward the stratospheric aerosol forcing offset");
    }
}
