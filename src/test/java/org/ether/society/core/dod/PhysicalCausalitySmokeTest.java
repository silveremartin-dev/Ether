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
}
