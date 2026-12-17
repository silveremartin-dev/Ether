/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.dod.WorldBuffer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Standard cellular {@link WorldBuffer} unit tests for:
 * 1. {@link World3Engine} (Meadows et al. 1972 FCAOR resource depletion &amp; persistent pollution).
 * 2. {@link NordhausDiceEngine} (Nordhaus 1992 quadratic temperature-anomaly capital damage).
 * 3. {@link HandyNasaEngine} (Motesharrei et al. 2014 elite-amplified nature depletion &amp; overshoot).
 */
public class MacroeconomicAndLimitsPureEnginesTest {

    @Test
    @DisplayName("World3Engine: FCAOR mineral depletion drags capital and persistent pollution reduces lifespan on WorldBuffer")
    public void testWorld3CellularDynamics() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 10_000.0f;
        buf.getResourceCapital()[0] = 1_000_000.0f;
        buf.getMetalResource()[0] = 5.0f;
        buf.getPollutionLevel()[0] = 150.0f;
        buf.getLifespan()[0] = 65.0f;

        World3Engine engine = new World3Engine();
        for (int i = 0; i < 10; i++) {
            engine.tick(buf, 1.0, 12.0);
        }

        assertTrue(buf.getResourceCapital()[0] < 1_000_000.0f,
                "Low non-renewable resource ratio must exert FCAOR capital drag");
        assertTrue(buf.getLifespan()[0] < 65.0f,
                "High persistent pollution must reduce cellular lifespan");
    }

    @Test
    @DisplayName("NordhausDiceEngine: Quadratic warming anomaly inflicts capital damage on WorldBuffer")
    public void testNordhausDiceCellularDynamics() {
        WorldBuffer buf = new WorldBuffer(2);
        buf.getTemperature()[0] = 22.0f; // +7 C warming anomaly
        buf.getResourceCapital()[0] = 100_000.0f;
        buf.getTemperature()[1] = 10.0f; // Cool baseline
        buf.getResourceCapital()[1] = 100_000.0f;

        NordhausDiceEngine engine = new NordhausDiceEngine();
        for (int i = 0; i < 5; i++) {
            engine.tick(buf, 1.0, 12.0);
        }

        assertTrue(buf.getResourceCapital()[0] < buf.getResourceCapital()[1],
                "Warming anomaly must inflict strictly larger quadratic DICE capital damage than cool baseline");
    }

    @Test
    @DisplayName("HandyNasaEngine: High Gini amplifies natural biomass depletion and triggers elite overshoot capital drag on WorldBuffer")
    public void testHandyNasaCellularDynamics() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 50_000.0f;
        buf.getResourceCapital()[0] = 500_000.0f;
        buf.getGiniIndex()[0] = 0.80f;
        buf.getBiomassNatural()[0] = 1_000.0f;

        HandyNasaEngine engine = new HandyNasaEngine();
        for (int i = 0; i < 10; i++) {
            engine.tick(buf, 1.0, 12.0);
        }

        assertTrue(buf.getBiomassNatural()[0] < 1_000.0f,
                "Elite-amplified extraction must deplete standing natural biomass");
        assertTrue(buf.getResourceCapital()[0] < 500_000.0f,
                "High-Gini overshoot must exert capital contraction drag");
    }
}
