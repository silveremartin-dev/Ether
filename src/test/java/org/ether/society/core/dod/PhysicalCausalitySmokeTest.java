/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.engines.tier1.AlbedoClimateEngine;
import org.ether.society.engines.tier1.GreenhouseRadiativeEngine;
import org.ether.society.engines.tier1.MilankovitchOrbitalEngine;
import org.ether.society.engines.tier1.SoilNutrientNPKEngine;
import org.ether.society.engines.tier1.ThermohalineStommelAMOCEngine;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalUnitsHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Physical Causality, Conservation &amp; Structural Integrity Smoke Suite.
 *
 * <p>Verifies via minimal perturbation experiments that physical cables are genuinely wired end-to-end
 * (preventing silent disconnected engines, 0D telemetry illusions, Lavoisier loopholes, or orphan kernels).</p>
 */
public class PhysicalCausalitySmokeTest {

    @Test
    @DisplayName("1. Unified Radiative Chain: CO2 doubling warms WorldBuffer.temperature[] without clobbering or t0 jump")
    void testRadiativeChainAndZeroT0Jump() {
        WorldBuffer wb = new WorldBuffer(2);
        Arrays.fill(wb.getElevation(), 150.0f);
        Arrays.fill(wb.getTemperature(), 15.0f);
        Arrays.fill(wb.getRainfall(), 800.0f);
        Arrays.fill(wb.getBiomes(), (byte) Biome.PLAINS.ordinal());
        Arrays.fill(wb.getBiomassNatural(), 2_000.0f);
        Arrays.fill(wb.getCellAreaKm2Array(), 1770.49f);
        wb.setCurrentYear(2025.0);
        wb.setGlobalCo2Ppm(420.0); // Non-Holocene t0 raster

        GreenhouseRadiativeEngine ghg = new GreenhouseRadiativeEngine();
        MilankovitchOrbitalEngine orb = new MilankovitchOrbitalEngine();
        ThermohalineStommelAMOCEngine amoc = new ThermohalineStommelAMOCEngine();
        AlbedoClimateEngine albedo = new AlbedoClimateEngine();
        ghg.reset();
        amoc.reset();
        albedo.reset();

        // Tick 0 at constant 420 ppm: zero unphysical t0 jump relative to empirical 15.0 C raster
        ghg.tick(wb, 1.0, 12.0);
        orb.tick(wb, 1.0, 12.0);
        amoc.tick(wb, 1.0, 12.0);
        albedo.tick(wb, 1.0, 12.0);
        assertEquals(15.0f, wb.getTemperature()[0], 0.15f,
                "Non-Holocene t0 raster (420 ppm) must not exhibit a thermal jump at t0");

        // Now double CO2 (420 -> 840 ppm) and integrate 40 years through all 4 climate engines together
        wb.setGlobalCo2Ppm(840.0);
        for (int y = 0; y < 40; y++) {
            ghg.tick(wb, 1.0, 12.0);
            orb.tick(wb, 1.0, 12.0);
            amoc.tick(wb, 1.0, 12.0);
            albedo.tick(wb, 1.0, 12.0);
        }
        double deltaT = wb.getTemperature()[0] - 15.0;
        assertTrue(deltaT > 1.2 && deltaT < 4.0,
                "Doubling CO2 must warm live WorldBuffer.temperature[] by ~1.5-3.2 C via unified integrator; got " + deltaT);
    }

    @Test
    @DisplayName("2. Strict Lavoisier Closure: zero timber/clay/biomass forbids ex-nihilo capital formation in Law 3")
    void testStrictLavoisierCapitalClosure() {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getElevation()[0] = 100.0f;
        wb.getTemperature()[0] = 18.0f;
        wb.getRainfall()[0] = 800.0f;
        wb.getBiomes()[0] = (byte) Biome.PLAINS.ordinal();
        wb.getCellAreaKm2Array()[0] = 1770.49f;
        wb.getHumanPopulation()[0] = 50_000.0f;
        wb.getCapitalStructural()[0] = 500_000.0f;
        wb.getCapitalConverter()[0] = 50_000.0f;
        wb.syncTotalCapitalSlot(0);
        wb.getThetaCraft()[0] = 0.35f;
        wb.getResourceCoal()[0] = 100_000.0f;
        // Completely exhaust timber, natural biomass, and clay
        wb.getWoodResource()[0] = 0.0f;
        wb.getBiomassNatural()[0] = 0.0f;
        wb.getClayResource()[0] = 0.0f;

        float capBefore = wb.getResourceCapital()[0];
        new ThermodynamicCapitalKernel().tick(wb, SimulationTimeStep.ofYears(1.0));
        assertTrue(wb.getResourceCapital()[0] <= capBefore,
                "Law 3 ThermodynamicCapitalKernel must never create capital ex nihilo when wood, biomass & clay are zero");
    }

    @Test
    @DisplayName("3. Live SEIR Metapopulation: Tier 1 SPI registered, propagates to neighbor cell, inflicts mortality")
    void testLiveSeirMetapopulationPropagation() {
        SimulationEngineModule regSeir = SimulationEngineRegistry.getInstance().getEngine("SpatialMetapopulationSEIREngine");
        assertNotNull(regSeir, "SpatialMetapopulationSEIREngine must be registered in SimulationEngineRegistry SPI");
        assertEquals(EngineTier.TIER_1_BIOPHYSICAL, regSeir.tier(),
                "SpatialMetapopulationSEIREngine must run in TIER_1_BIOPHYSICAL");

        WorldBuffer wb = new WorldBuffer(2);
        Arrays.fill(wb.getElevation(), 100.0f);
        Arrays.fill(wb.getHumanPopulation(), 50_000.0f);
        Arrays.fill(wb.getNeighborIndexes(), -1);
        wb.getNeighborIndexes()[0] = 1;
        wb.getNeighborIndexes()[6] = 0;
        wb.getEdgeConductance()[0] = 1.5f;
        wb.getEdgeConductance()[6] = 1.5f;

        SpatialMetapopulationSEIREngine seir = new SpatialMetapopulationSEIREngine();
        seir.seedInfection(0, 500.0f, 0.45, 0.25, 0.10, 0.06); // R0 = 2.81 > 1

        for (int m = 0; m < 6; m++) {
            seir.tick(wb, 30.4375 / 365.25, 1.0);
        }
        assertTrue(wb.getHumanPopulation()[0] < 45_000.0f,
                "Seeded epicenter cell 0 must suffer significant epidemic mortality; got " + wb.getHumanPopulation()[0]);
        assertTrue(wb.getHumanPopulation()[1] < 48_000.0f,
                "Adjacent connected cell 1 must catch endogenous SEIR wave; got " + wb.getHumanPopulation()[1]);
    }

    @Test
    @DisplayName("4. Liebig Nitrogen & Haber-Bosch: fossil-free soil plateaus below industrial Haber-Bosch fertility")
    void testLiebigHaberBoschCausality() {
        WorldBuffer noFuel = new WorldBuffer(1);
        WorldBuffer withGas = new WorldBuffer(1);
        for (WorldBuffer wb : new WorldBuffer[]{noFuel, withGas}) {
            wb.getBiomes()[0] = (byte) Biome.PLAINS.ordinal();
            wb.getTemperature()[0] = 18.0f;
            wb.getRainfall()[0] = 900.0f;
            wb.getCellAreaKm2Array()[0] = 1770.49f;
            wb.getHumanPopulation()[0] = 200_000.0f;
            wb.getResourceCapital()[0] = 200_000.0f * 2500.0f;
            wb.getBiomassAgriculture()[0] = 10_000_000.0f;
            wb.getSoilFertility()[0] = 0.50f;
            wb.getSoilOrganicCarbon()[0] = 45.0f;
            wb.getEnergyFire()[0] = (float) PhysicalUnitsHelper.wattsToGjPerYear(200_000.0 * 1500.0);
        }
        withGas.getResourceGas()[0] = 50_000.0f;

        SoilNutrientNPKEngine npk = new SoilNutrientNPKEngine();
        for (int y = 0; y < 5; y++) {
            npk.tick(noFuel, 1.0, 12.0);
            npk.tick(withGas, 1.0, 12.0);
        }
        assertTrue(withGas.getSoilFertility()[0] > noFuel.getSoilFertility()[0] + 0.20f,
                "Haber-Bosch with natural gas must significantly exceed pre-industrial nitrogen-limited soilFertility");
        assertTrue(withGas.getResourceGas()[0] < 50_000.0f,
                "Haber-Bosch must debit natural gas under Lavoisier conservation");
    }

    @Test
    @DisplayName("5. Atomic Replacement Audit: zero dead legacy v1 UrbanKernel/FluxKernel classes on classpath")
    void testZeroLegacyOrphanKernels() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("org.ether.society.core.dod.UrbanKernel"),
                "Legacy v1 UrbanKernel must remain permanently deleted (replaced by Law 3 ThermodynamicCapitalKernel)");
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("org.ether.society.core.dod.FluxKernel"),
                "Legacy v1 FluxKernel must remain permanently deleted (replaced by Law 5 NetworkFlowKernel)");
    }

    @Test
    @DisplayName("6. Debug Artifact: --debug flag parses cleanly and DebugDiagnosticsWriter emits zero alerts")
    void testDebugDiagnosticsWriter() {
        var opts = org.ether.society.cli.HeadlessCliOptions.parse(new String[]{"--debug", "--scenario=test"}, null, null);
        assertTrue(opts.debug, "--debug flag must enable debug mode");

        WorldBuffer wb = new WorldBuffer(2);
        wb.getHumanPopulation()[0] = 10_000.0f;
        wb.getTemperature()[0] = 15.0f;
        wb.getTemperature()[1] = 14.0f;
        wb.getSoilFertility()[0] = 0.65f;
        wb.getSoilFertility()[1] = 0.55f;
        wb.getInformationBitsLog()[0] = 2.5f;

        String json = org.ether.society.analytics.DebugDiagnosticsWriter.buildJson(
                wb, "unit_test_scenario", "unit_test_save", 10L, 1500L);
        assertTrue(json.contains("\"seirTier1Active\": true"), "Debug artifact must verify SEIR is Tier 1 active");
        assertTrue(json.contains("\"deadSubsystemAlerts\": []"), "Healthy buffer must emit zero deadSubsystemAlerts; got:\n" + json);
    }

    @Test
    @DisplayName("7. Medieval No-Steam & No-Unmined-Coal-Diffusion Guard (1347 CE physical observables)")
    void testMedievalNoSteamAndNoUnminedCoalDiffusion() {
        WorldBuffer wb = new WorldBuffer(2);
        Arrays.fill(wb.getElevation(), 100.0f);
        Arrays.fill(wb.getTemperature(), 14.0f);
        Arrays.fill(wb.getHumanPopulation(), 50_000.0f);
        Arrays.fill(wb.getResourceCapital(), 50_000.0f * 350.0f); // Medieval k_pc = 350 kg/cap (piK ~ 5.38)
        wb.getResourceCoal()[0] = 500_000.0f;
        wb.getResourceCoal()[1] = 0.0f;
        wb.getWoodResource()[0] = 50_000.0f;
        wb.getMetalResource()[0] = 500.0f;
        Arrays.fill(wb.getNeighborIndexes(), -1);
        wb.getNeighborIndexes()[0] = 1;
        wb.getNeighborIndexes()[6] = 0;

        wb.ensureBiClassCapitalInitialized();
        assertTrue(wb.getConverterPowerDensity()[0] < 20.0f,
                "Medieval cell (k_pc=350) must initialize below 20 W/kg (no premature steam); got "
                        + wb.getConverterPowerDensity()[0]);

        new NetworkFlowKernel().tick(wb, SimulationTimeStep.ofYears(1.0));
        assertEquals(0.0f, wb.getResourceCoal()[1], 1e-3f,
                "Unmined geological coal seam must NOT diffuse into neighbor cell when fossilThermalFlux == 0");
    }

    @Test
    @DisplayName("8. Arid Hydraulic Physics: Newton HDD hearth & Krausmann clay/mudbrick substitutability when timber=0")
    void testAridHydraulicClaySubstitutabilityAndClimateHearth() {
        // 8a. Newton Heating Degree Days: hot arid cell (26 C) burns strictly less domestic hearth wood than cold cell (0 C)
        WorldBuffer hot = new WorldBuffer(1);
        WorldBuffer cold = new WorldBuffer(1);
        for (WorldBuffer wb : new WorldBuffer[]{hot, cold}) {
            wb.getElevation()[0] = 50.0f;
            wb.getHumanPopulation()[0] = 10_000.0f;
            wb.getResourceCapital()[0] = 600_000.0f;
            wb.getWoodResource()[0] = 50_000.0f;
            wb.getClayResource()[0] = 250_000.0f;
            wb.getMetalResource()[0] = 500.0f;
            wb.getThetaCraft()[0] = 0.15f;
            wb.getThetaAgri()[0] = 0.75f;
            wb.ensureBiClassCapitalInitialized();
        }
        hot.getTemperature()[0] = 26.0f;
        cold.getTemperature()[0] = 0.0f;
        ThermodynamicCapitalKernel capKernel = new ThermodynamicCapitalKernel();
        capKernel.tick(hot, SimulationTimeStep.ofYears(1.0));
        capKernel.tick(cold, SimulationTimeStep.ofYears(1.0));
        assertTrue(hot.getWoodResource()[0] > cold.getWoodResource()[0] + 1_000.0f,
                "Hot 26 C cell must burn substantially less hearth firewood than 0 C cell (Newton HDD); hot="
                        + hot.getWoodResource()[0] + " cold=" + cold.getWoodResource()[0]);

        // 8b. Krausmann structural substitutability: sedentary arid mudbrick/clay cell with ZERO timber must still sustain capital
        WorldBuffer arid = new WorldBuffer(1);
        arid.getElevation()[0] = 30.0f;
        arid.getTemperature()[0] = 25.0f;
        arid.getHumanPopulation()[0] = 25_000.0f;
        arid.getResourceCapital()[0] = 1_500_000.0f;
        arid.getWoodResource()[0] = 0.0f;
        arid.getBiomassNatural()[0] = 0.0f;
        arid.getClayResource()[0] = 350_000.0f;
        arid.getMetalResource()[0] = 500.0f;
        arid.getRiverDischarge()[0] = 5_000.0f;
        arid.getThetaForage()[0] = 0.02f;
        arid.getThetaPastoral()[0] = 0.03f;
        arid.getThetaCraft()[0] = 0.15f;
        arid.getThetaAgri()[0] = 0.75f;
        arid.ensureBiClassCapitalInitialized();
        float initialClay = arid.getClayResource()[0];
        for (int y = 0; y < 20; y++) {
            capKernel.tick(arid, SimulationTimeStep.ofYears(1.0));
        }
        assertTrue(arid.getResourceCapital()[0] >= 1_200_000.0f,
                "Sedentary timberless arid hydraulic cell with abundant clay/mudbrick must not suffer capital collapse; got "
                        + arid.getResourceCapital()[0]);
        assertTrue(arid.getClayResource()[0] < initialClay,
                "Mudbrick/clay substitution must strictly debit clayResource under Lavoisier conservation");
    }

    @Test
    @DisplayName("9. End-to-End Arid Hydraulic Regression: Ancient Egypt (-3000 BCE, H3 Res 4, 60 yr) zero population collapse")
    void testAncientEgyptAridHydraulicPopulationStability() throws Exception {
        org.ether.society.core.SimulationPipeline.resetGlobalSimulationState();
        var opts = org.ether.society.cli.HeadlessCliOptions.parse(
                new String[]{"--scenario", "earth_-3000_ancient_egypt", "--res", "4"}, null, null);
        org.ether.society.model.Scenario sc = org.ether.society.cli.HeadlessScenarioResolver.resolveAndConfigure(opts);
        org.ether.society.config.Configuration cfg = org.ether.society.config.ConfigurationLoader.loadDefault();
        org.ether.society.core.H3SimulationEngine engine = new org.ether.society.core.H3SimulationEngine(cfg);
        java.util.List<org.ether.society.database.H3Cell> cells =
                org.ether.society.core.ScenarioGridInitializer.initializeCellsForScenario(sc, null, null);
        engine.initializeFromScenario(sc, cells);
        org.ether.society.config.SimulationPerformanceConfig perf = sc.toPerformanceConfig();
        perf.setExecutionEngineMode(NativeRustBridge.isNativeAvailable()
                ? org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE
                : org.ether.society.config.SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD);
        perf.setStrictDeterminism(true);
        engine.setPerformanceConfig(perf);

        WorldBuffer wb = engine.getWorldBuffer();
        double pop0 = 0.0;
        for (int i = 0; i < wb.getCapacity(); i++) pop0 += Math.max(0.0, wb.getHumanPopulation()[i]);
        assertTrue(pop0 > 200_000.0, "Ancient Egypt -3000 BCE must initialize > 200k population; got " + pop0);

        engine.stepForward(60);

        double pop60 = 0.0;
        double maxNileSoc = 0.0;
        java.util.Set<Integer> activePolityIds = new java.util.HashSet<>();
        int[] polIds = wb.getPolityId();
        for (int i = 0; i < wb.getCapacity(); i++) {
            pop60 += Math.max(0.0, wb.getHumanPopulation()[i]);
            if (wb.getRiverDischarge()[i] > 500.0f) {
                maxNileSoc = Math.max(maxNileSoc, wb.getSoilOrganicCarbon()[i]);
            }
            if (polIds != null && polIds[i] >= 0) {
                activePolityIds.add(polIds[i]);
            }
        }
        assertTrue(pop60 >= pop0 * 0.90,
                "Ancient Egypt -3000 BCE must NOT suffer population collapse over 60 yr (pop0="
                        + Math.round(pop0) + ", pop60=" + Math.round(pop60) + ")");
        assertTrue(maxNileSoc >= 28.0,
                "Alluvial Nile floodplain must maintain fertile SOC >= 28 under CENTURY+alluvial silt; got " + maxNileSoc);
        assertFalse(activePolityIds.isEmpty(),
                "Historical polities initialized at -3000 BCE must be synchronized into WorldBuffer.polityId[] (>= 0)");
        float maxInfoLog = 0.0f;
        for (int i = 0; i < wb.getCapacity(); i++) {
            if (wb.getInformationBitsLog()[i] > maxInfoLog) maxInfoLog = wb.getInformationBitsLog()[i];
        }
        assertTrue(maxInfoLog < 5.2f,
                "Ancient Egypt -3000 BCE must remain on stable organic information ceiling (H-05 guard < 5.2 nats); got " + maxInfoLog);
    }

    @Test
    @DisplayName("10. Pathogen-Specific SEIR: Acute Lethal Plague vs Slow Debilitating Leprosy/Malaria Morbidity Burden")
    void testPathogenSpecificSeirWaningAndMorbidityBurden() {
        // 10a. Slow chronic disabling disease (Leprosy): very low mortality, persistent prevalence, reduces usefulWorkFlux via morbidity + caregiver burden
        WorldBuffer lepWb = new WorldBuffer(1);
        lepWb.getHumanPopulation()[0] = 10_000.0f;
        lepWb.getUsefulWorkFlux()[0] = 10_000.0f;
        var seir = new org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine();
        seir.seedInfection(0, 1_500.0f, org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.LEPROSY);
        seir.tick(lepWb, 1.0, 12.0);
        assertTrue(lepWb.getHumanPopulation()[0] > 9_800.0f,
                "Leprosy must remain slow and nearly non-lethal over 1 year; pop=" + lepWb.getHumanPopulation()[0]);
        assertTrue(lepWb.getUsefulWorkFlux()[0] < 9_000.0f,
                "Active disabling leprosy prevalence must attenuate usefulWorkFlux via labor incapacitation + caregiver burden; work="
                        + lepWb.getUsefulWorkFlux()[0]);

        // 10b. Acute lethal plague vs fast-waning COVID vs Cocoliztli profiles carry distinct immunity waning & lethality
        var plague = org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.resolve("black death plague");
        var covid = org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.resolve("covid-19 pandemic");
        var malaria = org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.resolve("malaria endemic");
        var cocoliztli = org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.resolve("cocoliztli 1545");
        var smallpox = org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine.PathogenProfile.resolve("variole nouveau monde");
        assertEquals("SMALLPOX", smallpox.id(), "1492 New World epidemic must resolve to authentic SMALLPOX pathogen");
        assertEquals("COCOLIZTLI", cocoliztli.id(), "1545/1576 Cocoliztli must resolve to authentic COCOLIZTLI pathogen");
        assertTrue(plague.muV() > covid.muV() * 10.0, "Plague fatality rate must vastly exceed COVID-19");
        assertTrue(covid.waningPerYear() > plague.waningPerYear() * 20.0, "COVID-19 immunity waning must be much faster than plague");
        assertTrue(malaria.waningPerYear() >= 0.8 && malaria.morbidityBurden() > 0.5, "Malaria must model rapid reinfection and chronic morbidity burden");
    }
}
