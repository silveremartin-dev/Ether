/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.analytics.DebugDiagnosticsWriter;
import org.ether.society.config.Configuration;
import org.ether.society.config.ConfigurationLoader;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.ScenarioGridInitializer;
import org.ether.society.core.SimulationPipeline;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.data.HistoricalMapGenerator;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.database.H3Cell;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Full-scale instrumented diagnostic suite executed on a real **Madagascar H3 Resolution 3**
 * island scenario over **2 full years (24 monthly ticks)**.
 *
 * <p>Unlike tiny synthetic 10-cell fixtures, this suite exercises the complete production stack
 * ({@link HistoricalMapGenerator}, {@link ScenarioGridInitializer}, {@link H3SimulationEngine},
 * all 6 v2 laws, all Tier 1 SPI engines, Java/Rust FFI, full-tick telemetry, and
 * {@link DebugDiagnosticsWriter}) and verifies directional A/B physical sensitivity under:</p>
 * <ol>
 *   <li>Baseline 2-year evolution + {@code debug.json} zero-alert audit.</li>
 *   <li>Fictive Madagascar SEIR plague outbreak (endogenous mortality &amp; spread).</li>
 *   <li>4&times; CO<sub>2</sub> radiative forcing (unified {@code Greenhouse -> AlbedoClimate} warming).</li>
 *   <li>Severe agricultural &amp; food stock collapse (biophysical demographic response).</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.9
 */
class MadagascarFullScaleDiagnosticsTest {

    private static final int H3_RES = 3;
    private static final int TICKS_TWO_YEARS = 24;
    private static final double MONTHLY_DT_DAYS = 30.4375;

    private static Scenario buildMadagascarR3Scenario(String name) {
        Scenario s = new Scenario();
        s.setName(name);
        s.setStartDateYear(1800);
        s.setEndDateYear(1802);
        s.setPlanetPreset(PlanetPreset.EARTH_LIKE.withResolution(H3_RES));
        s.setH3Resolution(H3_RES);
        s.setTemporalResolutionDays(MONTHLY_DT_DAYS);
        s.setSeed(18002026L);
        s.setClippingEnabled(true);
        s.setMinLat(-26.0);
        s.setMaxLat(-11.0);
        s.setMinLng(43.0);
        s.setMaxLng(51.0);
        s.setBoundaryMode("DYNAMIC_RESERVOIR");
        HistoricalMapGenerator.populateScenarioHistoricalMaps(s);
        return s;
    }

    private static H3SimulationEngine createInitializedEngine(Scenario scenario) throws Exception {
        SimulationPipeline.resetGlobalSimulationState();
        Configuration cfg = ConfigurationLoader.loadDefault();
        H3SimulationEngine engine = new H3SimulationEngine(cfg);
        List<H3Cell> cells = ScenarioGridInitializer.initializeCellsForScenario(scenario, null, null);
        assertTrue(cells.size() >= 30,
                "Madagascar H3 Resolution 3 must yield a realistic regional mesh (>= 30 cells); got " + cells.size());
        engine.initializeFromScenario(scenario, cells);
        engine.setTelemetrySubscription(TelemetrySubscription.allCanonicalBenchmarks(1));
        return engine;
    }

    private static double computeTotalPop(WorldBuffer wb) {
        double sum = 0.0;
        float[] pop = wb.getHumanPopulation();
        for (int i = 0; i < wb.getCapacity(); i++) {
            if (Float.isFinite(pop[i]) && pop[i] > 0.0f) sum += pop[i];
        }
        return sum;
    }

    private static double computeMeanTemp(WorldBuffer wb) {
        double sum = 0.0;
        float[] temp = wb.getTemperature();
        for (int i = 0; i < wb.getCapacity(); i++) {
            sum += temp[i];
        }
        return wb.getCapacity() > 0 ? sum / wb.getCapacity() : Double.NaN;
    }

    private static int findMostPopulatedLandCell(WorldBuffer wb) {
        int best = -1;
        float bestPop = -1.0f;
        float[] pop = wb.getHumanPopulation();
        float[] elev = wb.getElevation();
        for (int i = 0; i < wb.getCapacity(); i++) {
            if (elev[i] > 0.0f && pop[i] > bestPop) {
                bestPop = pop[i];
                best = i;
            }
        }
        return best;
    }

    @Test
    @DisplayName("Madagascar R3 (2 years, 24 monthly ticks): baseline conservation, debug.json, and A/B physical Jacobian")
    void testMadagascarR3FullScaleAndDirectionalJacobian(@TempDir Path tempDir) throws Exception {
        // 1. Baseline 2-year run on real Madagascar H3 Resolution 3
        Scenario baseScenario = buildMadagascarR3Scenario("Madagascar_R3_Baseline");
        H3SimulationEngine baseEngine = createInitializedEngine(baseScenario);
        double initialPop = computeTotalPop(baseEngine.getWorldBuffer());
        assertTrue(initialPop > 10_000.0,
                "Madagascar 1800 baseline must start with substantial real population; got " + initialPop);

        baseEngine.stepForward(TICKS_TWO_YEARS);
        WorldBuffer baseWb = baseEngine.getWorldBuffer();
        double baseEndPop = computeTotalPop(baseWb);
        double baseEndTemp = computeMeanTemp(baseWb);

        // Emit debug.json into tempDir and verify zero alerts & physical sanity
        Path debugJsonPath = DebugDiagnosticsWriter.write(baseEngine, baseScenario.getName(), "Madagascar_R3_Baseline", tempDir);
        assertTrue(Files.exists(debugJsonPath), "debug.json must be written");
        assertEquals("debug.json", debugJsonPath.getFileName().toString());
        String debugJson = Files.readString(debugJsonPath);
        assertTrue(debugJson.contains("\"seirTier1Active\": true"), "SEIR must be active in Tier 1 SPI");
        assertTrue(debugJson.contains("\"nonFiniteCells\": 0"), "Zero NaN/Inf cells allowed in Madagascar R3");
        assertTrue(debugJson.contains("\"deadSubsystemAlerts\": []"),
                "Madagascar R3 2-year run must emit zero deadSubsystemAlerts; got:\n" + debugJson);
        assertTrue(baseEndPop > 0.0 && Double.isFinite(baseEndPop), "Baseline final pop must be positive and finite");
        assertTrue(baseEndTemp > 10.0 && baseEndTemp < 35.0,
                "Madagascar R3 mean temperature must stay in realistic tropical/subtropical range; got " + baseEndTemp);

        // Verify tick-by-tick telemetry captured the full 2-year run
        assertNotNull(baseEngine.getHistoryManager());
        assertTrue(baseEngine.getHistoryManager().getHistory().getSnapshots().size() >= TICKS_TWO_YEARS,
                "Tick-by-tick telemetry must capture >= 24 points over 24 monthly ticks");
        baseEngine.shutdown();

        // 2. A/B Perturbation 1: Fictive Madagascar Plague (live SEIR through full engine pipeline)
        Scenario plagueScenario = buildMadagascarR3Scenario("Madagascar_R3_Plague");
        H3SimulationEngine plagueEngine = createInitializedEngine(plagueScenario);
        WorldBuffer plagueWb = plagueEngine.getWorldBuffer();
        int epicenter = findMostPopulatedLandCell(plagueWb);
        assertTrue(epicenter >= 0, "Must find populated land epicenter on Madagascar R3");
        var seirMod = SimulationEngineRegistry.getInstance().getEngine("SpatialMetapopulationSEIREngine");
        assertNotNull(seirMod, "SpatialMetapopulationSEIREngine must be registered in SPI");
        assertTrue(seirMod instanceof SpatialMetapopulationSEIREngine);
        SpatialMetapopulationSEIREngine seir = (SpatialMetapopulationSEIREngine) seirMod;
        // Seed severe fictive plague across Madagascar epicenter (high R0 & IFR)
        float seedInfected = Math.max(500.0f, plagueWb.getHumanPopulation()[epicenter] * 0.05f);
        seir.seedInfection(epicenter, seedInfected, 0.55, 0.25, 0.08, 0.08);
        plagueEngine.stepForward(TICKS_TWO_YEARS);
        double plagueEndPop = computeTotalPop(plagueEngine.getWorldBuffer());
        plagueEngine.shutdown();
        assertTrue(plagueEndPop < baseEndPop * 0.97,
                String.format("Fictive Madagascar R3 plague must reduce population vs baseline (plague=%.0f vs base=%.0f)",
                        plagueEndPop, baseEndPop));

        // 3. A/B Perturbation 2: 4x CO2 Radiative Forcing on real Madagascar R3
        Scenario co2Scenario = buildMadagascarR3Scenario("Madagascar_R3_HighCO2");
        H3SimulationEngine co2Engine = createInitializedEngine(co2Scenario);
        co2Engine.getWorldBuffer().setGlobalCo2Ppm(1120.0);
        co2Engine.stepForward(TICKS_TWO_YEARS);
        double co2EndTemp = computeMeanTemp(co2Engine.getWorldBuffer());
        co2Engine.shutdown();
        assertTrue(co2EndTemp > baseEndTemp + 0.10,
                String.format("4x CO2 forcing on Madagascar R3 must measurably warm surface temperature (highCO2=%.3f°C vs base=%.3f°C)",
                        co2EndTemp, baseEndTemp));

        // 4. A/B Perturbation 3: Severe Crop & Food Collapse on real Madagascar R3
        Scenario famineScenario = buildMadagascarR3Scenario("Madagascar_R3_Famine");
        H3SimulationEngine famineEngine = createInitializedEngine(famineScenario);
        WorldBuffer fWb = famineEngine.getWorldBuffer();
        for (int i = 0; i < fWb.getCapacity(); i++) {
            fWb.getFoodResource()[i] = 0.0f;
            fWb.getBiomassAgriculture()[i] = 0.0f;
            fWb.getBiomassLivestock()[i] = 0.0f;
            fWb.getSoilFertility()[i] = 0.01f;
        }
        famineEngine.stepForward(TICKS_TWO_YEARS);
        double famineEndPop = computeTotalPop(famineEngine.getWorldBuffer());
        famineEngine.shutdown();
        assertTrue(famineEndPop < baseEndPop * 0.95,
                String.format("Severe food/crop collapse on Madagascar R3 must reduce population vs baseline (famine=%.0f vs base=%.0f)",
                        famineEndPop, baseEndPop));
        assertFalse(Double.isNaN(famineEndPop), "Famine end population must remain finite");
    }
}
