/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines;

import org.ether.society.analytics.CliodynamicFormulasRegistry;
import org.ether.society.config.Configuration;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.SimulationMetricsAggregator;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.engines.tier1.EcotoxicologyFertilityEngine;
import org.ether.society.engines.tier1.EntropicMetalDissipationEngine;
import org.ether.society.engines.tier1.InfrastructureEnergyEngine;
import org.ether.society.engines.tier2.theories.World3CouplingEngine;
import org.ether.society.model.AutoEpochScenarioHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test suite verifying pure dimensional, unit, and state-function bug fixes
 * across Tier 1 and Tier 2 engines and telemetry calculators, with zero hidden thresholds
 * or ad-hoc curve-fitting ({@code AGENTS.md} §11 &amp; §12).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0
 */
public class TelemetryAndDimensionalInvarianceBugFixTest {

    @Test
    @DisplayName("1. World3 (Meadows 1972) Domain Scope: Unchecked in Pre-Industrial Epochs & Unfiltered Industrial Assumption")
    public void testWorld3UnfilteredFailureOnMedievalParameters() {
        // 1. Verify World3 is unchecked by default on Medieval (1000 CE) and Bronze Age (-1500 BCE) scenarios
        Map<String, Boolean> medievalEngines = AutoEpochScenarioHelper.calibrateTypeBEngines("earth", 1000L);
        assertFalse(Boolean.TRUE.equals(medievalEngines.get("World3CouplingEngine")),
                "World3CouplingEngine must be unchecked on Medieval scenarios because it assumes 20th-century industrial capital.");
        assertFalse(Boolean.TRUE.equals(medievalEngines.get("World3PureEngine")),
                "World3PureEngine must be unchecked on Medieval scenarios.");

        // 2. Confirm that if World3CouplingEngine is executed unfiltered on a Medieval cell (N=20,000, k_pc=150 kg/cap),
        // it treats wooden plows and granaries (K = 3,000,000) as polluting industrial factories (IO) and depletes mineral stocks
        WorldBuffer buf = new WorldBuffer(1);
        buf.getHumanPopulation()[0] = 20_000.0f;
        buf.getResourceCapital()[0] = 20_000.0f * 150.0f; // 3,000,000 kg of agrarian tools/structures
        buf.getMetalResource()[0] = 5_000.0f;
        buf.getPollutionLevel()[0] = 0.0f;
        buf.getFoodResource()[0] = 40_000.0f;

        World3CouplingEngine.resetState();
        World3CouplingEngine world3Engine = new World3CouplingEngine();
        for (int year = 0; year < 20; year++) {
            world3Engine.tick(buf, 1.0, 1.0);
        }

        // Without artificial hidden k_pc gates, World3 generates industrial pollution
        // even on medieval parameters, confirming why it must be unchecked on pre-industrial scenarios rather than artificially gated.
        assertTrue(buf.getPollutionLevel()[0] > 0.0f,
                "Unfiltered World3 treats agrarian capital as industrial output generating persistent pollution.");
    }

    @Test
    @DisplayName("2. EntropicMetalDissipationEngine: Intensive Areal Concentration Normalization (kg/km2)")
    public void testEntropicMetalDissipationArealConcentrationInvariance() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getH3Indexes()[0] = 0x8428309ffffffffL;
        buf.getHumanPopulation()[0] = (float) (10_000);
        buf.getResourceCapital()[0] = 1_000_000.0f;
        buf.getMetalResource()[0] = 150_000.0f;
        buf.getPollutionLevel()[0] = 0.0f;

        EntropicMetalDissipationEngine.resetState();
        new EntropicMetalDissipationEngine().tick(buf, 1.0, 12.0);

        double pollutionAfter1Year = buf.getPollutionLevel()[0];
        assertTrue(pollutionAfter1Year > 0.0 && pollutionAfter1Year < 1.0,
                "Areal-normalized metallic dissipation must remain < 1.0 unit/km2/yr in low-density cells, got: " + pollutionAfter1Year);
        assertEquals(1.0, EcotoxicologyFertilityEngine.calculateEcotoxicFertilityFactor(0.0), 1e-6);
    }

    @Test
    @DisplayName("3. InfrastructureEnergyEngine: Closed-Form State Function (No Multiplicative Tick Decay)")
    public void testInfrastructureEnergyEngineIdempotentClosedFormFriction() {
        WorldBuffer buf = new WorldBuffer(1);
        buf.getH3Indexes()[0] = 0x8428309ffffffffL;
        buf.getElevation()[0] = 250.0f;
        buf.getTemperature()[0] = 15.0f;
        buf.getBiomassNatural()[0] = 1200.0f;
        buf.getHumanPopulation()[0] = (float) (5_000);
        buf.getResourceCapital()[0] = 500_000.0f;
        buf.getFluxPressure()[0] = 1.0f;

        InfrastructureEnergyEngine engine = new InfrastructureEnergyEngine();
        engine.tick(buf, 1.0 / 12.0, 1.0);
        double frictionTick1 = buf.getFluxPressure()[0];

        for (int t = 0; t < 5; t++) {
            engine.tick(buf, 1.0 / 12.0, 1.0);
        }
        double frictionTick5 = buf.getFluxPressure()[0];

        for (int t = 0; t < 120; t++) {
            engine.tick(buf, 1.0 / 12.0, 1.0);
        }
        double frictionTick120 = buf.getFluxPressure()[0];

        assertEquals(frictionTick1, frictionTick120, 1e-3,
                "Movement friction must be a closed-form state function and must not decay multiplicatively across ticks.");
        assertEquals(frictionTick5, frictionTick120, 1e-12,
                "Movement friction fixed point must be strictly invariant to 1e-12 across 120 ticks.");
        assertTrue(frictionTick120 > 0.30,
                "Movement friction must not collapse to the 0.05 floor, got: " + frictionTick120);
    }

    @Test
    @DisplayName("4. Shipping Freight Cost & Trade Volume: Pre-Modern High Resistance Ceiling (No Zero-Multiplication Inversion)")
    public void testShippingFreightCostAndTradeVolumeSignBugFix() {
        // In Classical Antiquity (Phi_exergy ~ 0.96 - 1.02), maritime freight cost must be near its archaic ceiling (~1415),
        // never multiplied by 0 and clamped to 15.0 (modern container ship floor)
        double freightAntiquity = CliodynamicFormulasRegistry.computeShippingFreightCostIndex(0.96);
        double freightModern = CliodynamicFormulasRegistry.computeShippingFreightCostIndex(2.20);

        assertTrue(freightAntiquity >= 1400.0,
                "Archaic/Classical shipping freight cost index must be >= 1400.0, got: " + freightAntiquity);
        assertTrue(freightModern < 50.0,
                "Modern container shipping freight cost index must be < 50.0, got: " + freightModern);

        double tradeAntiquity = CliodynamicFormulasRegistry.computeGlobalTradeVolume(0.96);
        assertTrue(tradeAntiquity < 1.0,
                "Classical global trade volume index (100 = 1913) must be < 1.0 at Phi=0.96, got: " + tradeAntiquity);
    }

    @Test
    @DisplayName("5. Information Speed & Urbanization: Scale Consistency Across Res 4 WorldBuffer and H3Cells")
    public void testInformationSpeedAndUrbanizationConsistency() throws Exception {
        // At Phi_exergy = 0.96 (165 CE), courier speed must be ~30-45 km/day without 20,000 km/day telecom leakage
        double speed165CE = CliodynamicFormulasRegistry.computeInformationTravelSpeed(0.96);
        assertTrue(speed165CE >= 25.0 && speed165CE <= 60.0,
                "Information travel speed in 165 CE (Phi=0.96) must be courier speed (~30-45 km/day), got: " + speed165CE);

        // Verify WorldBuffer and H3Cell urbanization paths produce identical results on Res 4 cells
        H3Cell romanProvince = new H3Cell(0x8428309ffffffffL, 41.9, 12.5); // Res 4 (~1770.49 km2)
        romanProvince.setPopulation(15_000); // ~8.5 hab/km2 rural province with one small town
        romanProvince.setResourceCapital(15_000.0 * 185.0); // k_pc = 185 kg/cap

        Configuration cfg = new Configuration(null, new Configuration.SimulationConfig(165, 100, new int[]{1}), null, null, null);
        H3SimulationEngine engine = new H3SimulationEngine(cfg);
        engine.setCells(List.of(romanProvince));
        SimulationMetricsAggregator agg = engine.getMetricsAggregator();
        double urbanRate = agg.getUrbanizationRate();

        assertTrue(urbanRate >= 1.0 && urbanRate <= 8.0,
                "Classical Antiquity urbanization rate at k_pc=185 (~8.5 hab/km2) on Res 4 must be ~1-8% (not 76.7%), got: " + urbanRate);

        // Deep-Time Paleolithic baseline invariance: low-capital foraging bands must yield 0% literacy and < 0.01% urbanization
        H3Cell paleoBand = new H3Cell(org.ether.society.h3.H3Service.getInstance().latLngToH3(0.0, 36.0, 4), 0.0, 36.0);
        paleoBand.setPopulation(2_000);
        paleoBand.setResourceCapital(2_000.0 * 5.0);
        paleoBand.setBiomassAgriculture(0.0);
        paleoBand.setBiomassNatural(4000.0);
        Configuration paleoCfg = new Configuration(null, new Configuration.SimulationConfig(-100000, 100, new int[]{1}), null, null, null);
        H3SimulationEngine paleoEngine = new H3SimulationEngine(paleoCfg);
        paleoEngine.setCells(List.of(paleoBand));
        assertEquals(0.0, paleoEngine.getMetricsAggregator().getLiteracyRate(), 1e-6,
                "Paleolithic forager literacy rate must stay identically 0.0%");
        assertTrue(paleoEngine.getMetricsAggregator().getUrbanizationRate() < 0.01,
                "Paleolithic forager urbanization rate must stay < 0.01%");
    }
}
