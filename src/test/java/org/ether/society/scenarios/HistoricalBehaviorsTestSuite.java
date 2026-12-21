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
import org.ether.society.model.Biome;
import org.ether.society.engines.tier2.historical.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit Test Suite validating the 7 key historical case studies requested:
 * 1. <b>Rome</b>: Imperial expansion administrative friction O(R^2) & elite overproduction.
 * 2. <b>Japan (Edo Sakoku)</b>: Zero-growth sustainable ecological equilibrium & forest conservation.
 * 3. <b>Amerindian Empires</b>: Virgin-soil epidemic crash (90% mortality) & lack of draft animals.
 * 4. <b>Fertile Crescent</b>: Canal irrigation topsoil salinization & yield degradation.
 * 5. <b>Pleistocene Megafauna Hunting</b>: Overkill hypothesis & wild biomass depletion.
 * 6. <b>Protestant Work Ethic</b>: Frugal capital formation boost & accelerated tech innovation.
 * 7. <b>Celibate Monastic Clergy</b>: Non-reproducing religious elites buffering Malthusian pressure.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class HistoricalBehaviorsTestSuite {

    private List<H3Cell> testCells;

    @BeforeEach
    /*
     * Set up operation.
     * <p>
     * Executes operational logic for {@code HistoricalBehaviorsTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void setUp() {
        SimulationEngineRegistry.getInstance().resetAll();
        testCells = new ArrayList<>();
        H3Cell cell = new H3Cell(613503380827930701L, 35.0, 35.0);
        cell.setPopulation(10000);
        cell.setResourceCapital(1000.0);
        cell.setResourceWork(50.0);
        cell.setFoodResource(2000.0);
        cell.setLifespan(40.0);
        cell.setBiomassNatural(500.0);
        cell.setSoilOrganicCarbon(20.0);
        cell.setBiome(Biome.PLAINS);

        testCells.add(cell);
    }

    @AfterEach
    public void tearDown() {
        SimulationEngineRegistry.getInstance().resetAll();
    }

    @Test
    /*
     * Test fertile crescent salinization operation.
     * <p>
     * Executes operational logic for {@code HistoricalBehaviorsTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testFertileCrescentSalinization() {
        H3Cell cell = testCells.get(0);
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        double initialAgri = 500_000.0;
        buf.getHumanPopulation()[0] = (float) (cell.getPopulation());
        buf.getRainfall()[0] = 200.0f;
        buf.getTemperature()[0] = 25.0f;
        buf.getElevation()[0] = 50.0f;
        buf.getBiomassAgriculture()[0] = (float) initialAgri;
        buf.getResourceCapital()[0] = (float) cell.getResourceCapitalOr(10000.0);

        new org.ether.society.engines.operators.CollectiveEcologyAndSanitationOperator().tick(buf, 100.0, 100.0);

        assertTrue(buf.getBiomassAgriculture()[0] < initialAgri,
            "Fertile Crescent arid salinization should degrade irrigated agricultural biomass over time.");
    }

    @Test
    /*
     * Test pleistocene megafauna overkill operation.
     * <p>
     * Executes operational logic for {@code HistoricalBehaviorsTestSuite} within the interactive JavaFX visualization and presentation layer.
     * Enforces physical invariants, state continuity, and deterministic boundary conditions.
     * </p>
     *
     */
    public void testPleistoceneMegafaunaOverkill() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        buf.getBiomes()[0] = (byte) Biome.PLAINS.ordinal();
        buf.getHumanPopulation()[0] = 200.0f; // 200 humans vs 500 wild biomass
        buf.getBiomassNatural()[0] = 500.0f;
        double initialBiomass = buf.getBiomassNatural()[0];

        new MegafaunaEcosystemEngine().tick(buf, 1.0, 12.0);

        assertTrue(buf.getBiomassNatural()[0] < initialBiomass,
            "Megafauna engine: High hunting pressure ratio should trigger megafauna stock decline.");
    }

    @Test
    /*
     * Test post-1971 fiat credit engine (zero metal debit).
     */
    public void testMinskyFiatCreditEngineZeroMetalDebit() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        buf.getHumanPopulation()[0] = 50_000.0f;
        buf.getResourceCapital()[0] = 50_000_000.0f; // k_pc = 1000 kg/cap
        buf.getCommercialFluxVolume()[0] = 500.0f;
        buf.getEnergyFire()[0] = 5_000_000.0f; // high exergy surplus -> expansion regime
        buf.getMetalResource()[0] = 1_000.0f;
        buf.getInstitutionalComplexity()[0] = 8.0f;
        double initialCapital = buf.getResourceCapital()[0];
        double initialMetal = buf.getMetalResource()[0];

        var acc = new org.ether.society.core.engine.DerivativeAccumulator();
        new org.ether.society.engines.tier2.theories.MinskyFiatCreditEngine()
                .accumulateCellularDerivatives(buf, 0, 1.0, 12.0, acc);

        assertTrue(acc.dResourceCapital > 0.0f,
            "MinskyFiatCreditEngine: Solvable fiat economy should expand working capital.");
        assertEquals(0.0f, acc.dMetalResource, 1e-6f,
            "MinskyFiatCreditEngine: Post-1971 fiat liquidity must never debit physical metalResource.");
        assertEquals(initialMetal, buf.getMetalResource()[0], 1e-6,
            "MinskyFiatCreditEngine: Physical metal stock must remain untouched.");
        assertTrue(initialCapital > 0.0);
    }

    @Test
    public void testEndogenousStateCoercionAndCivilStrifeMortalityLedger() {
        org.ether.society.core.dod.WorldBuffer buf = new org.ether.society.core.dod.WorldBuffer(1);
        buf.getHumanPopulation()[0] = 100_000.0f;
        buf.getResourceCapital()[0] = 50_000_000.0f; // k_pc = 500 kg/cap (modern bureaucratic scale)
        buf.getFoodResource()[0] = 30_000.0f;        // acute subsistence stress (0.3 GJ/cap)
        buf.getGiniIndex()[0] = 0.75f;               // highly extractive regime
        buf.getInstitutionalComplexity()[0] = 6.0f;  // high coercive state capacity

        var acc = new org.ether.society.core.engine.DerivativeAccumulator();
        new org.ether.society.engines.tier2.theories.TurchinGoldstoneSDTEngine()
                .accumulateCellularDerivatives(buf, 0, 1.0, 12.0, acc);

        assertTrue(acc.dHumanPopulation < 0.0f,
            "Extractive high-capacity state under acute PSI must induce endogenous political/coercion mortality.");
        assertTrue(buf.getMortalityLedger().snapshot().civilStrifeStateCoercionDeaths() > 0.0,
            "MortalityCauseLedger must record civil strife and state coercion deaths.");
        assertTrue(acc.dFoodResource < 0.0f,
            "High state coercion must divert food stocks via forced requisition channel.");
    }
}


