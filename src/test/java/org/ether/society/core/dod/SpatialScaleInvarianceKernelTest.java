/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies Contract 3 (Spatial Scale Invariance) between H3 Res 4 (~1,770 km²) and H3 Res 7 (~5.16 km²)
 * in {@link EnvironmentalKernel} and {@link DemographicKernel}:
 * <ol>
 *   <li>Urban Res 7 cells preserve imported/stored granaries without artificial 145 GJ truncation.</li>
 *   <li>Res 7 water security and demographic trajectories match Res 4 when extensive stocks scale with cell area.</li>
 * </ol>
 */
public class SpatialScaleInvarianceKernelTest {

    // Valid H3 Res 4 and Res 7 cell indices over Tokyo/Edo (35.68°N, 139.69°E)
    private static final long H3_RES4_INDEX = 0x842f5a3ffffffffL;
    private static final long H3_RES7_INDEX = 0x872f5a300ffffffL;

    @Test
    @DisplayName("EnvironmentalKernel preserves urban granaries in H3 Res 7 without 145 GJ truncation")
    public void testUrbanGranaryPreservedAtRes7() {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getH3Indexes()[0] = H3_RES7_INDEX;
        wb.getCellAreaKm2Array()[0] = 5.16129f;
        wb.getBiomes()[0] = 3; // temperate land
        wb.getTemperature()[0] = 15.0f;
        wb.getRainfall()[0] = 1500.0f;
        wb.getElevation()[0] = 20.0f;
        wb.getHumanPopulation()[0] = 10_000.0f; // 10,000 urban residents in 5 km²
        wb.getResourceCapital()[0] = 4_500_000.0f; // 450 kg/cap
        wb.getFoodResource()[0] = 25_000.0f; // ~8 months of stored/imported grain
        wb.getWaterResource()[0] = 0.5f;

        EnvironmentalKernel envKernel = new EnvironmentalKernel();
        envKernel.tick(wb, 0, SimulationTimeStep.ofDays(30.4375));

        // Before fix, food was truncated to 50000 * (5.16 / 1770.49) = 145.75 GJ!
        assertTrue(wb.getFoodResource()[0] > 20_000.0f,
                "Res 7 urban granary MUST NOT be truncated to 145 GJ; got: " + wb.getFoodResource()[0]);
    }

    @Test
    @DisplayName("DemographicKernel preserves identical water security and survival across Res 4 and Res 7")
    public void testDemographicScaleInvarianceRes4VsRes7() {
        double areaRes4 = 1770.35;
        double areaRes7 = 5.16129;
        double ratio = areaRes7 / areaRes4;

        double finalPopRatio4 = runDemographicEquilibrium(H3_RES4_INDEX, (float) areaRes4, 1.0);
        double finalPopRatio7 = runDemographicEquilibrium(H3_RES7_INDEX, (float) areaRes7, ratio);

        assertEquals(finalPopRatio4, finalPopRatio7, 0.05,
                String.format("Res 4 (%.4f) and Res 7 (%.4f) population retention ratios must match under Contract 3!",
                        finalPopRatio4, finalPopRatio7));
    }

    private static double runDemographicEquilibrium(long h3Index, float areaKm2, double areaScale) {
        float initialPop = (float) (10_000.0 * areaScale);
        WorldBuffer wb = new WorldBuffer(1);
        wb.getH3Indexes()[0] = h3Index;
        wb.getCellAreaKm2Array()[0] = areaKm2;
        wb.getBiomes()[0] = 3;
        wb.getTemperature()[0] = 15.0f;
        wb.getRainfall()[0] = 1500.0f;
        wb.getElevation()[0] = 20.0f;
        wb.getHumanPopulation()[0] = initialPop;
        wb.getResourceCapital()[0] = initialPop * 450.0f;
        wb.getFoodResource()[0] = initialPop * 3.0f;
        wb.getWaterResource()[0] = (float) (50.0 * areaScale);
        wb.getBiomassNatural()[0] = (float) (100_000.0 * areaScale);
        wb.getBiomassAgriculture()[0] = (float) (5_000_000.0 * areaScale);

        AgentBuffer ab = new AgentBuffer(1);
        ab.getHexIds()[0] = 0;
        ab.getMass()[0] = initialPop;
        ab.getEnergy()[0] = 80.0f;
        ab.getAge()[0] = 25.0f;
        ab.getCulture()[1][0] = 0.55f;

        EnvironmentalKernel envKernel = new EnvironmentalKernel();
        DemographicKernel demoKernel = new DemographicKernel();
        SimulationTimeStep stepDt = SimulationTimeStep.ofDays(30.4375);

        for (int step = 0; step < 240; step++) { // 20 years monthly
            envKernel.tick(wb, step % 12, stepDt);
            demoKernel.tick(wb, ab, stepDt);
        }
        return wb.getHumanPopulation()[0] / initialPop;
    }
}
