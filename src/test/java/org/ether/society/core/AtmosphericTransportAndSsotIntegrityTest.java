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
        assertFalse(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.VOLCANO, 7.5, 365),
                "Regional VEI-5 eruption (Vesuvius 79 CE, mag=7.5) must NOT trigger global stratospheric forcing");
        assertFalse(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.VOLCANO, 7.8, 3),
                "Short local lahar eruption (Nevado del Ruiz 1985, mag=7.8, 3 d) must NOT trigger global stratospheric forcing");
        assertTrue(EventCellularShockHelper.hasGlobalAtmosphericReach(PhysicalShockType.VOLCANO, 8.5, 365),
                "VEI-6+ stratospheric volcano (Pinatubo/Tambora, mag>=8.0, >=180 d) must have hemispheric/global reach");

        // 2. Tropical volcano (Tambora -8 deg, mag=9.5) mixes symmetrically across both hemispheres (Brewer-Dobson)
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.VOLCANO, 9.5, 365, -8.25, 118.0);
        double tamboraN = AlbedoClimateEngine.getGlobalSootOpticalDepthNorth();
        double tamboraS = AlbedoClimateEngine.getGlobalSootOpticalDepthSouth();
        assertTrue(tamboraN > 0.25 && tamboraS > 0.25, "Tropical VEI-7 eruption must inject into both hemispheres");
        assertEquals(tamboraN, tamboraS, 0.12, "Tropical injection should be nearly symmetric across hemispheres");

        // 3. Extra-tropical boreal volcano (Laki +64 deg, mag=8.2) concentrates in Northern Hemisphere (ITCZ damping)
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.VOLCANO, 8.2, 365, 64.06, -17.33);
        double lakiN = AlbedoClimateEngine.getGlobalSootOpticalDepthNorth();
        double lakiS = AlbedoClimateEngine.getGlobalSootOpticalDepthSouth();
        assertTrue(lakiN > 3.5 * lakiS, "Boreal extra-tropical eruption must be strongly NH-dominant");

        // 3b. Regional VEI-5 volcano (Vesuvius 79 CE, mag=7.5) must inject ZERO global stratospheric optical depth
        AlbedoClimateEngine.resetAtmosphericForcing();
        EventCellularShockHelper.applyAtmosphericGlobalForcing(PhysicalShockType.VOLCANO, 7.5, 365, 40.82, 14.43);
        assertEquals(0.0, AlbedoClimateEngine.getGlobalSootOpticalDepthNorth(), 1.0e-9,
                "Regional VEI-5 volcano must not inject planetary stratospheric cooling");
        assertEquals(0.0, AlbedoClimateEngine.getGlobalSootOpticalDepthSouth(), 1.0e-9,
                "Regional VEI-5 volcano must not inject planetary stratospheric cooling");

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

    @Test
    void testPreComputeBiomassNaturalMatchesClimaticPnvScale() {
        org.ether.society.database.H3Cell pristine = new org.ether.society.database.H3Cell();
        pristine.setH3Index(0x841f915ffffffffL);
        pristine.setBiome(org.ether.society.model.Biome.FOREST);
        pristine.setTemperature(15.0);
        pristine.setRainfall(1000.0);
        pristine.setElevation(100.0);
        pristine.setPopulation(0);
        pristine.setBiomassNatural(500.0); // legacy toy raster scale

        org.ether.society.database.H3Cell farmed = new org.ether.society.database.H3Cell();
        farmed.setH3Index(0x841f915ffffffffL);
        farmed.setBiome(org.ether.society.model.Biome.PLAINS);
        farmed.setTemperature(18.0);
        farmed.setRainfall(900.0);
        farmed.setElevation(50.0);
        farmed.setPopulation(150_000);
        farmed.setResourceCapital(150_000.0 * 180.0);
        farmed.setBiomassNatural(500.0);

        org.ether.society.model.Scenario sc = new org.ether.society.model.Scenario();
        sc.setInitialCapitalPerCapita(180.0);
        PreComputeBiophysicalInitHelper.seedInitialPhysicalState(sc, List.of(pristine, farmed));

        double pRadiusKm = (sc.getPlanetPreset() != null && sc.getPlanetPreset().radiusKm() > 0.0)
                ? sc.getPlanetPreset().radiusKm() : sc.getPlanetRadiusKm();
        double areaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(pristine.getH3Index(), pRadiusKm);
        double pnvPristine = EnvironmentalKernel.computePotentialNaturalBiomassTonnes(15.0, 1000.0, areaKm2);
        double pnvFarmed = EnvironmentalKernel.computePotentialNaturalBiomassTonnes(18.0, 900.0, areaKm2);

        assertEquals(pnvPristine, pristine.getBiomassNatural(), pnvPristine * 0.02,
                "Uninhabited forest cell must initialize at 100% climatic PNV, not legacy 500 t scale");
        assertTrue(farmed.getBiomassNatural() >= pnvFarmed * 0.14 && farmed.getBiomassNatural() < pnvFarmed * 0.75,
                "Densely farmed agrarian cell must initialize with physical partial land clearing (15-75% of PNV)");
    }

    @Test
    void testUrbanFireAndDamFailureDefaultRadiiAreCityOrBasinScale() {
        double meirekiRadius = EventCellularShockHelper.calculateDefaultRadiusKm("disaster_urban_fire", "Great Fire of Meireki", 8.0);
        assertTrue(meirekiRadius >= 15.0 && meirekiRadius <= 45.0,
                "Urban fire radius must be metropolitan scale (15-45 km), not continental 800 km, got: " + meirekiRadius);

        double indRadius = EventCellularShockHelper.calculateDefaultRadiusKm("disaster_industrial_accident", "Bhopal", 8.5);
        assertTrue(indRadius >= 15.0 && indRadius <= 45.0,
                "Industrial accident radius must be facility/metro scale (15-45 km), got: " + indRadius);

        double damRadius = EventCellularShockHelper.calculateDefaultRadiusKm("disaster_dam_failure", "Banqiao", 8.5);
        assertTrue(damRadius >= 30.0 && damRadius <= 120.0,
                "Dam failure radius must be river-basin corridor scale (30-120 km), got: " + damRadius);
    }

    @Test
    void testAlbedoClimateEngineOrderInvarianceAtHoloceneOptimum() {
        // Order A: AlbedoClimateEngine runs BEFORE MilankovitchOrbitalEngine (the previous bug case at -8000 BCE)
        WorldBuffer wbA = new WorldBuffer(1);
        wbA.setCurrentYear(-8000.0);
        wbA.getBiomes()[0] = (byte) org.ether.society.model.Biome.PLAINS.ordinal();
        wbA.getElevation()[0] = 200.0f;
        wbA.getTemperature()[0] = 18.0f;
        wbA.getRainfall()[0] = 350.0f;
        wbA.getBiomassNatural()[0] = 50_000.0f;

        AlbedoClimateEngine albedoA = new AlbedoClimateEngine();
        org.ether.society.engines.tier1.MilankovitchOrbitalEngine milanA = new org.ether.society.engines.tier1.MilankovitchOrbitalEngine();
        for (int yr = 0; yr < 5; yr++) {
            albedoA.tick(wbA, 1.0, 12.0);
            milanA.tick(wbA, 1.0, 12.0);
        }

        // Order B: MilankovitchOrbitalEngine runs BEFORE AlbedoClimateEngine
        WorldBuffer wbB = new WorldBuffer(1);
        wbB.setCurrentYear(-8000.0);
        wbB.getBiomes()[0] = (byte) org.ether.society.model.Biome.PLAINS.ordinal();
        wbB.getElevation()[0] = 200.0f;
        wbB.getTemperature()[0] = 18.0f;
        wbB.getRainfall()[0] = 350.0f;
        wbB.getBiomassNatural()[0] = 50_000.0f;

        AlbedoClimateEngine albedoB = new AlbedoClimateEngine();
        org.ether.society.engines.tier1.MilankovitchOrbitalEngine milanB = new org.ether.society.engines.tier1.MilankovitchOrbitalEngine();
        for (int yr = 0; yr < 5; yr++) {
            milanB.tick(wbB, 1.0, 12.0);
            albedoB.tick(wbB, 1.0, 12.0);
        }

        assertEquals(18.0, wbA.getTemperature()[0], 0.05,
                "Albedo->Milankovitch order at -8000 BCE must not inject phantom +2 C orbital jump");
        assertEquals(wbB.getTemperature()[0], wbA.getTemperature()[0], 0.05,
                "Surface temperature trajectory must be invariant to Albedo vs Milankovitch execution order");
    }

    @Test
    void testReferenceDatasetAnchorIntegrityGuardrail() {
        var pchip = HistoricalValidationKernel.InterpolationMethod.PCHIP_MONOTONE_CUBIC;

        // 1. globalTradeVolume is indexed at 1913 = 100; 1914 WWI onset cannot spike to 265
        double trade1913 = HistoricalValidationKernel.getInterpolatedBenchmarkValue("globalTradeVolume", 1913, pchip);
        double trade1914 = HistoricalValidationKernel.getInterpolatedBenchmarkValue("globalTradeVolume", 1914, pchip);
        assertEquals(100.0, trade1913, 1.0, "globalTradeVolume(1913) must equal 100.0 reference index");
        assertTrue(trade1914 <= 105.0 && trade1914 >= 60.0,
                "globalTradeVolume(1914) must reflect WWI contraction, not corrupted 265 spike, got: " + trade1914);

        // 2. informationSpeed must be strictly monotonically non-decreasing across modern communication revolutions
        int[] speedYears = {1800, 1850, 1900, 1914, 1950, 2000};
        double prevSpeed = 0.0;
        for (int yr : speedYears) {
            double spd = HistoricalValidationKernel.getInterpolatedBenchmarkValue("informationSpeed", yr, pchip);
            assertTrue(spd >= prevSpeed, "informationSpeed must not regress between modern eras at year " + yr
                    + " (prev=" + prevSpeed + ", cur=" + spd + ")");
            prevSpeed = spd;
        }

        // 3. Maddison 1990 GK USD GWP per capita must exceed biological subsistence (~$350/cap) across 1..2025 CE
        int[] gwpYears = {1, 1000, 1500, 1700, 1820, 1870, 1950, 2020};
        for (int yr : gwpYears) {
            double gwpB = HistoricalValidationKernel.getInterpolatedBenchmarkValue("grossWorldProduct", yr, pchip);
            double popM = HistoricalValidationKernel.getInterpolatedBenchmarkValue("worldPopulation", yr, pchip);
            double gwpPerCap = (gwpB * 1000.0) / popM;
            assertTrue(gwpPerCap >= 350.0,
                    "Maddison 1990 GK$ GWP/capita at " + yr + " CE must be >= $350, got: " + gwpPerCap);
        }

        // 4. Pre-dispersal Pleistocene megafauna baseline must equal 100% (not corrupted 20-25%)
        double mega300k = HistoricalValidationKernel.getInterpolatedBenchmarkValue("megafaunaIndex", -300000, pchip);
        assertEquals(100.0, mega300k, 1.0, "Middle Pleistocene megafauna baseline (-300 ka BP) must be 100%");

        // 5. Paleolithic realUnskilledWage must use the canonical 100-index subsistence baseline (not fractional 1.0)
        double wage50k = HistoricalValidationKernel.getInterpolatedBenchmarkValue("realUnskilledWage", -50000, pchip);
        double wage20k = HistoricalValidationKernel.getInterpolatedBenchmarkValue("realUnskilledWage", -20000, pchip);
        assertEquals(100.0, wage50k, 1.0, "Paleolithic realUnskilledWage(-50000) must be on 100-index scale");
        assertEquals(100.0, wage20k, 1.0, "Paleolithic realUnskilledWage(-20000) must be on 100-index scale");
    }

    @Test
    void testMegafaunaEcosystemEngineDoesNotDepleteUninhabitedSteppe() {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getH3Indexes()[0] = 0x872d10a10ffffffL;
        wb.getElevation()[0] = 350.0f;
        wb.getTemperature()[0] = 19.0f;
        wb.getRainfall()[0] = 280.0f;
        wb.getBiomes()[0] = (byte) org.ether.society.model.Biome.PLAINS.ordinal();
        wb.getHumanPopulation()[0] = 0.0f;
        wb.getBiomassNatural()[0] = 684.0f;
        wb.getSoilOrganicCarbon()[0] = 45.0f;

        var engine = new org.ether.society.engines.tier1.MegafaunaEcosystemEngine();
        var acc = new org.ether.society.core.engine.DerivativeAccumulator();
        engine.accumulateCellularDerivatives(wb, 0, 1.0, 1.0 / 12.0, acc);

        assertTrue(Math.abs(acc.dBiomassNatural) < 1.0f,
                "Uninhabited open steppe must suffer near-zero hunting depletion, got dBiomassNatural=" + acc.dBiomassNatural);
        assertTrue(Math.abs(acc.dSoilOrganicCarbon) < 0.1f,
                "Uninhabited open steppe must suffer near-zero SOC depletion, got dSoilOrganicCarbon=" + acc.dSoilOrganicCarbon);
    }

    @Test
    void testPandemicSeirMagnitudeScalingSeparatesThirdPlagueFromBlackDeath() {
        WorldBuffer wbThird = new WorldBuffer(1);
        wbThird.getHumanPopulation()[0] = 100_000.0f;
        wbThird.getResourceCapital()[0] = 20_000_000.0f;
        var seirThird = new org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine();
        seirThird.seedInfection(0, 1_000.0f,
                org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.PLAGUE, 7.4);

        WorldBuffer wbBlackDeath = new WorldBuffer(1);
        wbBlackDeath.getHumanPopulation()[0] = 100_000.0f;
        wbBlackDeath.getResourceCapital()[0] = 20_000_000.0f;
        var seirBlackDeath = new org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine();
        seirBlackDeath.seedInfection(0, 1_000.0f,
                org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.PLAGUE, 9.8);

        for (int m = 0; m < 24; m++) {
            seirThird.tick(wbThird, 1.0 / 12.0, 1.0 / 12.0);
            seirBlackDeath.tick(wbBlackDeath, 1.0 / 12.0, 1.0 / 12.0);
        }
        double lossThirdPct = 100.0 * (100_000.0 - wbThird.getHumanPopulation()[0]) / 100_000.0;
        double lossBlackDeathPct = 100.0 * (100_000.0 - wbBlackDeath.getHumanPopulation()[0]) / 100_000.0;

        assertTrue(lossBlackDeathPct > 20.0,
                "Black Death (mag 9.8) must remain catastrophic (>20% mortality), got: " + lossBlackDeathPct);
        assertTrue(lossThirdPct < 5.0 && lossThirdPct < lossBlackDeathPct * 0.25,
                "Third Plague (mag 7.4) must be far milder (<5%) than Black Death, got: " + lossThirdPct);
    }
}
