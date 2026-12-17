/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.engine;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.h3.H3Service;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uniform Engine Factory Contract Test: executes the exact same physical invariants, safety checks,
 * determinism verification, and statelessness audit across EVERY registered {@link SimulationEngineModule}.
 */
public class EngineFactoryUniformityTest {

    private static WorldBuffer createCanonicalTestBuffer() {
        WorldBuffer wb = new WorldBuffer(2);
        H3Service h3 = H3Service.getInstance();
        wb.setCurrentYear(1850.0);
        wb.setSimulationTick(10L);
        for (int i = 0; i < 2; i++) {
            wb.getH3Indexes()[i] = h3.latLngToH3(48.85 + i * 0.5, 2.35 + i * 0.5, 4);
            wb.getCellAreaKm2Array()[i] = 1770.49f;
            wb.getBiomes()[i] = (byte) Biome.PLAINS.ordinal();
            wb.getElevation()[i] = 120.0f;
            wb.getTemperature()[i] = 14.0f;
            wb.getRainfall()[i] = 800.0f;
            wb.getHumanPopulation()[i] = 25_000.0f;
            wb.getResourceCapital()[i] = 12_500_000.0f;
            wb.getFoodResource()[i] = 300_000.0f;
            wb.getBiomassAgriculture()[i] = 500_000.0f;
            wb.getBiomassNatural()[i] = 800.0f;
            wb.getBiomassLivestock()[i] = 200.0f;
            wb.getWoodResource()[i] = 500.0f;
            wb.getMetalResource()[i] = 400.0f;
            wb.getClayResource()[i] = 600.0f;
            wb.getResourceCoal()[i] = 5_000.0f;
            wb.getResourceOil()[i] = 2_000.0f;
            wb.getResourceGas()[i] = 2_000.0f;
            wb.getResourceUranium()[i] = 50.0f;
            wb.getFreshwaterAquifer()[i] = 800.0f;
            wb.getSoilOrganicCarbon()[i] = 35.0f;
            wb.getLifespan()[i] = 45.0f;
            wb.getFertility()[i] = 3.8f;
            wb.getGiniIndex()[i] = 0.42f;
            wb.getPollutionLevel()[i] = 40.0f;
            wb.getInformationBits()[i] = 50_000.0f;
            wb.getEnergyFire()[i] = 250_000.0f;
        }
        wb.setNeighbors(0, 1);
        wb.setNeighbors(1, 0);
        return wb;
    }

    @Test
    @DisplayName("All registered SPI engines obey uniform contract: null-safety, finite outputs, non-negative stocks, bitwise determinism")
    public void testAllRegisteredEnginesObeyUniformContract() {
        List<SimulationEngineModule> engines = SimulationEngineRegistry.getInstance().getAllEngines();
        assertTrue(engines.size() >= 80, "Expected full SPI engine registry, got " + engines.size());

        for (SimulationEngineModule engine : engines) {
            String id = engine.id();
            assertNotNull(id, "Engine id() must not be null");
            assertFalse(id.isBlank(), "Engine id() must not be blank");
            assertNotNull(engine.tier(), "Engine tier() must not be null for " + id);

            // 1. Null and zero-capacity robustness
            assertDoesNotThrow(() -> engine.tick(null, 1.0, 12.0), "Null buffer crashed " + id);
            assertDoesNotThrow(() -> engine.tick(new WorldBuffer(0), 1.0, 12.0), "Empty buffer crashed " + id);

            // 2. Determinism & finite non-negative outputs over two identical runs after reset() + setSeed()
            engine.reset();
            engine.setSeed(12345L);
            WorldBuffer run1 = createCanonicalTestBuffer();
            engine.tick(run1, 1.0, 12.0);

            engine.reset();
            engine.setSeed(12345L);
            WorldBuffer run2 = createCanonicalTestBuffer();
            engine.tick(run2, 1.0, 12.0);

            for (int i = 0; i < 2; i++) {
                assertTrue(Float.isFinite(run1.getHumanPopulation()[i]) && run1.getHumanPopulation()[i] >= 0.0f,
                        id + " produced invalid humanPopulation: " + run1.getHumanPopulation()[i]);
                assertTrue(Float.isFinite(run1.getResourceCapital()[i]) && run1.getResourceCapital()[i] >= 0.0f,
                        id + " produced invalid resourceCapital: " + run1.getResourceCapital()[i]);
                assertTrue(Float.isFinite(run1.getBiomassNatural()[i]) && run1.getBiomassNatural()[i] >= 0.0f,
                        id + " produced invalid biomassNatural: " + run1.getBiomassNatural()[i]);
                assertTrue(Float.isFinite(run1.getTemperature()[i]),
                        id + " produced non-finite temperature: " + run1.getTemperature()[i]);

                assertEquals(Float.floatToIntBits(run1.getHumanPopulation()[i]),
                        Float.floatToIntBits(run2.getHumanPopulation()[i]),
                        id + " violated bitwise determinism on humanPopulation");
                assertEquals(Float.floatToIntBits(run1.getResourceCapital()[i]),
                        Float.floatToIntBits(run2.getResourceCapital()[i]),
                        id + " violated bitwise determinism on resourceCapital");
            }
            engine.reset();
        }
    }

    @Test
    @DisplayName("Zero mutable static boolean God-Mode switches across all registered SPI engines")
    public void testZeroStaticBooleanGodModeSwitches() {
        for (SimulationEngineModule engine : SimulationEngineRegistry.getInstance().getAllEngines()) {
            for (Field f : engine.getClass().getDeclaredFields()) {
                int mods = f.getModifiers();
                if (Modifier.isStatic(mods) && !Modifier.isFinal(mods)
                        && (f.getType() == boolean.class || f.getType() == Boolean.class)) {
                    fail("Forbidden mutable static boolean God-Mode switch found in "
                            + engine.id() + "." + f.getName());
                }
            }
        }
    }
}
