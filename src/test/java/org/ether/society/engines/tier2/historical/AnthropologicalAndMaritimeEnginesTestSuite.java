package org.ether.society.engines.tier2.historical;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test suite verifying anthropogenic, maritime, and evolutionary engines.
 */
public class AnthropologicalAndMaritimeEnginesTestSuite {

    @Test
    public void testAsymmetricColonialTradeDrainsBullion() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 5000.0f;
        buf.getMetalResource()[0] = 100.0f;
        buf.getResourceCapital()[0] = 500.0f;

        DerivativeAccumulator acc = new DerivativeAccumulator();
        new AsymmetricColonialTradeEngine().accumulateCellularDerivatives(buf, 0, 1.0, 1.0, acc);

        assertTrue(acc.dMetalResource < 0.0f,
                "Asymmetric colonial trade must drain metal bullion from cell via derivative accumulator");
        assertTrue(acc.dResourceCapital > 0.0f,
                "Asymmetric colonial trade must generate positive capital accumulation derivative");
    }
}
