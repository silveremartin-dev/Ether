/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.model.Biome;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Strict Java vs. Native Rust FFI parity regression tests for Law 4 ({@link DemographicKernel} vs. {@code demographic.rs})
 * and Law 5 ({@link CultureKernel} vs. {@code culture.rs}), including {@code humanCapital}, {@code fertility},
 * abridged life-table {@code e0}, anisotropic {@code edgeConductance}, and populated-only neighbor diffusion.
 */
public class JavaRustKernelParityTest {

    private static WorldBuffer createPairWorld() {
        WorldBuffer wb = new WorldBuffer(4);
        Arrays.fill(wb.getElevation(), 150.0f);
        Arrays.fill(wb.getTemperature(), 18.0f);
        Arrays.fill(wb.getRainfall(), 850.0f);
        Arrays.fill(wb.getBiomes(), (byte) Biome.PLAINS.ordinal());
        Arrays.fill(wb.getCellAreaKm2Array(), 1770.49f);
        Arrays.fill(wb.getFoodResource(), 25_000.0f);
        Arrays.fill(wb.getWaterResource(), 500.0f);
        Arrays.fill(wb.getBiomassNatural(), 4_000.0f);
        Arrays.fill(wb.getBiomassAgriculture(), 120_000.0f);
        Arrays.fill(wb.getResourceCapital(), 800_000.0f);
        Arrays.fill(wb.getHumanCapital(), 10.5f);
        Arrays.fill(wb.getInformationBitsLog(), 8.5f);
        Arrays.fill(wb.getHumanPopulation(), 2_000.0f);
        wb.getHumanPopulation()[3] = 0.0f; // Empty neighbor to verify zero hidden anchor pull

        int[] nbrs = wb.getNeighborIndexes();
        float[] cond = wb.getEdgeConductance();
        Arrays.fill(nbrs, -1);
        Arrays.fill(cond, 0.0f);
        // Cell 0 <-> Cell 1 (high conductance 1.5), Cell 1 <-> Cell 2 (low barrier 0.15), Cell 0 <-> Cell 3 (empty)
        nbrs[0] = 1; cond[0] = 1.5f;
        nbrs[1] = 3; cond[1] = 2.0f;
        nbrs[6] = 0; cond[6] = 1.5f;
        nbrs[7] = 2; cond[7] = 0.15f;
        nbrs[12] = 1; cond[12] = 0.15f;
        nbrs[18] = 0; cond[18] = 2.0f;
        return wb;
    }

    private static AgentBuffer createPairAgents() {
        AgentBuffer ab = new AgentBuffer(16, 4);
        for (int i = 0; i < 3; i++) {
            ab.getHexIds()[i] = i;
            ab.getMass()[i] = 2_000.0f;
            ab.getEnergy()[i] = 85.0f;
            ab.getAge()[i] = 25.0f;
            ab.getAgeStage0_14()[i] = 0.30f;
            ab.getAgeStage15_44()[i] = 0.42f;
            ab.getAgeStage45_64()[i] = 0.20f;
            ab.getAgeStage65Plus()[i] = 0.08f;
            ab.getPerceivedImr()[i] = 0.08f;
            for (int d = 0; d < 4; d++) {
                ab.getCulture()[d][i] = (i == 0) ? 0.90f : (i == 1 ? 0.50f : 0.10f);
            }
        }
        ab.setActiveHighWaterMark(3);
        return ab;
    }

    @Test
    void testDemographicAndCultureJavaRustParity() {
        Assumptions.assumeTrue(NativeRustBridge.isNativeAvailable(), "Native Rust library must be loaded");

        WorldBuffer wJava = createPairWorld();
        AgentBuffer aJava = createPairAgents();
        WorldBuffer wRust = createPairWorld();
        AgentBuffer aRust = createPairAgents();

        SimulationTimeStep step = SimulationTimeStep.ofDays(30.4375);
        float dtYears = (float) step.dtYears();

        DemographicKernel demog = new DemographicKernel();
        demog.setBaseSeed(777L);
        demog.setTargetCohortSize(5_000.0f); // Prevent mitosis variance so cohort slots stay 1:1
        CultureKernel culture = new CultureKernel();
        culture.setBaseSeed(777L);
        culture.setForcingRate(0.0f);
        culture.setMutationRate(0.0f); // Deterministic pure diffusion + demography comparison

        for (int t = 0; t < 12; t++) {
            wJava.setSimulationTick(t);
            demog.tick(wJava, aJava, step);
            culture.tick(wJava, aJava, step);
        }

        try (NativeWorldArena arena = new NativeWorldArena(wRust.getCapacity(), aRust.getCapacity())) {
            for (int t = 0; t < 12; t++) {
                arena.syncFromJavaBuffers(wRust, aRust);
                arena.tickPhase1(dtYears, (float) step.dtSeconds(), 5_000.0f, 777L,
                        culture.getDiffusionRate(), 0.0f, 0.0f, 777L, t);
                arena.syncToJavaBuffers(wRust, aRust);
            }
        }

        for (int i = 0; i < 3; i++) {
            assertEquals(wJava.getHumanPopulation()[i], wRust.getHumanPopulation()[i],
                    wJava.getHumanPopulation()[i] * 0.005f, "Population Java-Rust parity on cell " + i);
            assertEquals(wJava.getLifespan()[i], wRust.getLifespan()[i], 0.25f,
                    "Abridged life-table e0 Java-Rust parity on cell " + i);
            assertEquals(wJava.getFertility()[i], wRust.getFertility()[i], 0.05f,
                    "Fertility (with humanCapital Q-Q attenuation) Java-Rust parity on cell " + i);
            assertEquals(aJava.getCulture()[0][i], aRust.getCulture()[0][i], 1.0e-3f,
                    "Anisotropic conductance-weighted culture Java-Rust parity on cell " + i);
        }
    }
}
