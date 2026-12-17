package org.ether.society.engines.tier2.historical;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Direct unit tests for the refactored historical and hybrid engines using {@link WorldBuffer}.
 */
public class HistoricalAndHybridEnginesDirectTest {

    @Test
    public void testMilitaryTechShockEngine() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 1000.0f;
        buf.getResourceCapital()[0] = 1_500_000.0f; // kPerCap = 1500.0 -> peak shock intensity

        DerivativeAccumulator acc = new DerivativeAccumulator();
        new MilitaryTechShockEngine().accumulateCellularDerivatives(buf, 0, 1.0, 1.0, acc);

        assertTrue(acc.dResourceCapital > 0.0f,
                "Military tech shock resonance should stimulate capital investment");
    }

    @Test
    public void testNordhausDicePureEngineCellular() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getTemperature()[0] = 20.0f; // +5C above 15C baseline
        buf.getResourceCapital()[0] = 10000.0f;

        DerivativeAccumulator acc = new DerivativeAccumulator();
        new NordhausDicePureEngine().accumulateCellularDerivatives(buf, 0, 1.0, 1.0, acc);

        assertTrue(acc.dResourceCapital < 0.0f, "Warming anomaly should inflict DICE capital damage");
    }

    @Test
    public void testWorld3AndHandyCellularUpgrades() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 10000.0f;
        buf.getResourceCapital()[0] = 1_000_000.0f;
        buf.getMetalResource()[0] = 5.0f;
        buf.getPollutionLevel()[0] = 150.0f;
        buf.getLifespan()[0] = 65.0f;
        buf.getGiniIndex()[0] = 0.75f;
        buf.getBiomassNatural()[0] = 500.0f;

        DerivativeAccumulator w3Acc = new DerivativeAccumulator();
        new World3PureEngine().accumulateCellularDerivatives(buf, 0, 1.0, 1.0, w3Acc);
        assertTrue(w3Acc.dResourceCapital < 0.0f, "World3 FCAOR depletion must drag capital");
        assertTrue(w3Acc.dLifespan < 0.0f, "World3 persistent pollution must reduce lifespan");

        DerivativeAccumulator hAcc = new DerivativeAccumulator();
        new HandyNasaPureEngine().accumulateCellularDerivatives(buf, 0, 1.0, 1.0, hAcc);
        assertTrue(hAcc.dBiomassNatural < 0.0f, "HANDY elite-amplified depletion must reduce natural biomass");
        assertTrue(hAcc.dResourceCapital < 0.0f, "HANDY high-Gini overshoot must drag capital");
    }
}
