/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.HistoricalValidationKernel;
import org.ether.society.core.dod.EnvironmentalKernel;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.telemetry.CompiledTelemetryPlan;
import org.ether.society.core.telemetry.TelemetryAstCompiler;
import org.ether.society.core.telemetry.TelemetryEvaluationResult;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.engines.tier1.AlbedoClimateEngine;
import org.ether.society.engines.tier1.SoilNutrientNPKEngine;
import org.ether.society.model.PhysicalShockType;
import org.ether.society.ui.execution.ExecutionContextHardwareHelper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies epicenter-anchored stratospheric/AMOC planetary transport, HYDE 3.4 Single Source of Truth,
 * climatic PNV forest cover, uncapped maritime freight cost, mineral NPK independence from SOC,
 * and architecture auto-benchmarking.
 */
@Tag("fast")
class AtmosphericTransportAndSsotIntegrityTest {

    @Test
    void testEpicenterAnchoredStratosphericAndAmocTransport() {
        // 1. Short regional tropospheric winter (1709 European Frost, 90 days) must NOT have global reach
        assertFalse(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.CLIMATE_ANOMALY, 7.5, 90),
                "90-day regional European winter must remain tropospheric/local");
        assertTrue(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.CLIMATE_ANOMALY, 7.5, 3650),
                "Multi-year 8.2 ka BP climate shift (3650 d) must have planetary/hemispheric reach");
        assertTrue(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.VOLCANO, 6.5, 30),
                "VEI-6+ stratospheric volcano must have hemispheric/global reach");

        // 2. Tropical volcano (Tambora -8 deg) mixes symmetrically across both hemispheres (Brewer-Dobson)
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.VOLCANO, 7.0, 30, -8.25, 118.0);
        double tamboraN = AlbedoClimateEngine.getGlobalSootOpticalDepthNorth();
        double tamboraS = AlbedoClimateEngine.getGlobalSootOpticalDepthSouth();
        assertTrue(tamboraN > 0.25 && tamboraS > 0.25, "Tropical VEI-7 eruption must inject into both hemispheres");
        assertEquals(tamboraN, tamboraS, 0.08, "Tropical injection should be nearly symmetric across hemispheres");

        // 3. Extra-tropical boreal volcano (Laki +64 deg) concentrates in Northern Hemisphere (ITCZ damping)
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.VOLCANO, 6.0, 240, 64.06, -17.33);
        double lakiN = AlbedoClimateEngine.getGlobalSootOpticalDepthNorth();
        double lakiS = AlbedoClimateEngine.getGlobalSootOpticalDepthSouth();
        assertTrue(lakiN > 3.5 * lakiS, "Boreal extra-tropical eruption must be strongly NH-dominant");

        // 4. North Atlantic AMOC shutdown (8.2 ka BP at 50N, -50E) drives bipolar AMOC shift on WorldBuffer
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.CLIMATE_ANOMALY, 7.5, 3650, 50.0, -50.0);
        WorldBuffer wb = new WorldBuffer(1);
        wb.getBiomes()[0] = (byte) org.ether.society.model.Biome.FOREST.ordinal();
        wb.getElevation()[0] = 100.0f;
        wb.getTemperature()[0] = 15.0f;
        wb.getRainfall()[0] = 800.0f;
        new AlbedoClimateEngine().tick(wb, 1.0, 12.0);
        assertTrue(wb.getGlobalAmocNorthShiftC() < -1.0, "North Atlantic 8.2 ka BP event must trigger AMOC cooling");
        assertTrue(wb.getGlobalAmocSouthShiftC() > 0.2, "North Atlantic 8.2 ka BP event must trigger Southern bipolar seesaw");
        AlbedoClimateEngine.resetAtmosphericForcing();
    }

    @Test
    void testHyde34SingleSourceOfTruthFor632CE() {
        double pop632 = HistoricalValidationKernel.getInterpolatedBenchmarkValue(
                "worldPopulation", 632, HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC);
        assertTrue(pop632 >= 260.0 && pop632 <= 280.0,
                "632 CE worldPopulation benchmark must match HYDE 3.4 (~267-271M), got: " + pop632);
    }

    @Test
    void testClimaticPnvForestCoverAndUncappedFreightIndex() {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getBiomes()[0] = (byte) org.ether.society.model.Biome.FOREST.ordinal();
        wb.getElevation()[0] = 100.0f;
        wb.getTemperature()[0] = 15.0f;
        wb.getRainfall()[0] = 1000.0f;
        wb.getHumanPopulation()[0] = 1000.0f;
        double pnv = EnvironmentalKernel.computePotentialNaturalBiomassTonnes(15.0, 1000.0, wb.getCellAreaKm2(0));
        // Set standing natural biomass to 50% of climatic PNV (even if t0 baseline is identical)
        wb.getBiomassNatural()[0] = (float) (0.50 * pnv);
        wb.captureInitialBiomassNaturalIfUnset();
        wb.getConverterPowerDensity()[0] = 2.0f;
        wb.getEdgeConductance()[0] = 0.5f;

        TelemetrySubscription sub = TelemetrySubscription.ofMetrics(
                Set.of("deforestationRate", "forestBiomassGt", "shippingFreightCostIndex"), 1);
        CompiledTelemetryPlan plan = TelemetryAstCompiler.compile(sub);
        TelemetryEvaluationResult res = plan.execute(
                wb, null, List.of(), List.of(), new org.ether.society.core.dod.StatisticsKernel(),
                10L, 1639L, 1000L, 280.0, 1.0, 1.0);

        assertEquals(50.0, res.getMetrics().get("deforestationRate"), 2.0,
                "deforestationRate must reflect climatic PNV ratio (~50%), not 100% t0 clamp");
        assertTrue(res.getMetrics().get("forestBiomassGt") > 0.0, "forestBiomassGt must report positive absolute phytomass");
        assertTrue(res.getMetrics().get("shippingFreightCostIndex") > 900.0,
                "Medieval low-power shipping freight cost must exceed 900 (no artificial 497/1250 compression)");
    }

    @Test
    void testSoilNutrientMineralPkNotDoubleCountedWithSocAndAutoBenchmark() {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getHumanPopulation()[0] = 500.0f;
        wb.getBiomassAgriculture()[0] = 50_000.0f;
        wb.getResourceCapital()[0] = 200_000.0f;
        wb.getSoilOrganicCarbon()[0] = 12.0f; // low SOC
        wb.getSoilFertility()[0] = 0.50f;
        SoilNutrientNPKEngine.processSoilNutrients(wb, 1.0);
        assertTrue(wb.getSoilFertility()[0] >= 0.50f,
                "Low SOC must not double-crush mineral P/K soilFertility (SOC already enters EnvironmentalKernel directly)");

        assertNotNull(ExecutionContextHardwareHelper.runQuickArchitectureAutoBenchmark(),
                "Quick architecture auto-benchmark must select a valid HardwareMode");
    }
}
