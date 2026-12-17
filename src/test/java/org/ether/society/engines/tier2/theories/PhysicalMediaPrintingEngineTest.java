/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link PhysicalMediaPrintingEngine}: verifies that movable-type metal and wood-pulp
 * capital accelerate non-rival {@code informationBits} and {@code institutionalComplexity} over {@link WorldBuffer}.
 */
public class PhysicalMediaPrintingEngineTest {

    @Test
    @DisplayName("Movable-type metal and pulp capital accelerate informationBits beyond scribal baseline")
    public void testPrintingThroughputScalesWithMetalWoodAndCapital() {
        WorldBuffer buf = new WorldBuffer(2);
        // Cell 0: Pre-print scribal village (low capital, no metal)
        buf.getHumanPopulation()[0] = 2_000.0f;
        buf.getResourceCapital()[0] = 100_000.0f; // 50 kg/cap
        buf.getMetalResource()[0] = 0.0f;
        buf.getWoodResource()[0] = 10.0f;
        buf.getInformationBits()[0] = 1_000.0f;

        // Cell 1: Gutenberg / industrial print center (high capital, metal type, wood pulp)
        buf.getHumanPopulation()[1] = 2_000.0f;
        buf.getResourceCapital()[1] = 4_000_000.0f; // 2000 kg/cap
        buf.getMetalResource()[1] = 500.0f;
        buf.getWoodResource()[1] = 500.0f;
        buf.getInformationBits()[1] = 1_000.0f;

        PhysicalMediaPrintingEngine engine = new PhysicalMediaPrintingEngine();
        DerivativeAccumulator scribalAcc = new DerivativeAccumulator();
        DerivativeAccumulator printAcc = new DerivativeAccumulator();
        engine.accumulateCellularDerivatives(buf, 0, 1.0, 12.0, scribalAcc);
        engine.accumulateCellularDerivatives(buf, 1, 1.0, 12.0, printAcc);

        assertTrue(printAcc.dInformationBits > scribalAcc.dInformationBits * 3.0f,
                "Printing center with metal type and wood pulp must generate >3x higher informationBits flux than scribal baseline");
        assertTrue(printAcc.dInstitutionalComplexity > scribalAcc.dInstitutionalComplexity,
                "Printing center must accumulate higher institutional complexity than scribal baseline");
    }

    @Test
    @DisplayName("Zero-population and null-buffer safety")
    public void testNullAndZeroPopulationSafety() {
        PhysicalMediaPrintingEngine engine = new PhysicalMediaPrintingEngine();
        assertDoesNotThrow(() -> engine.tick(null, 1.0, 12.0));
        assertDoesNotThrow(() -> engine.tick(new WorldBuffer(0), 1.0, 12.0));

        WorldBuffer empty = new WorldBuffer(1);
        DerivativeAccumulator acc = new DerivativeAccumulator();
        engine.accumulateCellularDerivatives(empty, 0, 1.0, 12.0, acc);
        assertEquals(0.0f, acc.dInformationBits, 1e-6f);
        assertEquals(0.0f, acc.dInstitutionalComplexity, 1e-6f);
    }
}
