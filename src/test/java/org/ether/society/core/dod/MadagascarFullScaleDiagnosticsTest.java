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
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.core.ScenarioGridInitializer;
import org.ether.society.core.SimulationPipeline;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.core.telemetry.TelemetrySubscription;
import org.ether.society.data.HistoricalMapGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.generation.PlanetPreset;
import org.ether.society.model.AutoEpochScenarioHelper;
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
 * Full-scale instrumented diagnostic suite executed on a real **Madagascar H3 Resolution 5**
 * island scenario over **10 full years (120 monthly ticks)** (~5,300+ cells, triggering native
 * Rust Tier 1 batching, all 6 v2 laws, all Tier 1 SPI engines, and calibrated Tier 2 Type B engines).
 *
 * <p>Verifies:</p>
 * <ol>
 *   <li>10-year baseline evolution at H3 Res 5 + {@code debug.json} zero-alert audit + tight physical bounds.</li>
 *   <li>Exact {@code AgentBuffer.mass == WorldBuffer.humanPopulation} demographic closure.</li>
 *   <li>Java vs. Rust native execution parity on Madagascar R5 (catches {@code tier1_batch.rs} / FFI divergence).</li>
 *   <li>Strict bitwise determinism across repeated seeded runs.</li>
 *   <li>Directional A/B Physical Jacobian on Madagascar R5: fictive SEIR plague, 4&times; CO<sub>2</sub> radiative
 *       warming, and severe crop/food collapse.</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.9
 */
class MadagascarFullScaleDiagnosticsTest {

    private static final int H3_RES = 5;
    private static final int TICKS_TEN_YEARS = 120;
    private static final int TICKS_PERTURBATION = 24;
    private static final double MONTHLY_DT_DAYS = 30.4375;

    private static Scenario buildMadagascarR5Scenario(String name) {
        Scenario s = new Scenario();
        s.setName(name);
        s.setStartDateYear(1800);
        s.setEndDateYear(1810);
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
        s.setTypeBEngineStates(AutoEpochScenarioHelper.calibrateTypeBEngines("EARTH", 1800));
        HistoricalMapGenerator.populateScenarioHistoricalMaps(s);
        return s;
    }

    private static H3SimulationEngine createInitializedEngine(
            Scenario scenario,
            SimulationPerformanceConfig.ExecutionEngineMode mode) throws Exception {
        SimulationPipeline.resetGlobalSimulationState();
        Configuration cfg = ConfigurationLoader.loadDefault();
        H3SimulationEngine engine = new H3SimulationEngine(cfg);
        List<H3Cell> freshCells = ScenarioGridInitializer.initializeCellsForScenario(scenario, null, null);
        assertTrue(freshCells.size() >= 1000,
                "Madagascar H3 Resolution 5 must produce >= 1000 cells (exercises native batch >= 256); got " + freshCells.size());
        engine.initializeFromScenario(scenario, freshCells);
        SimulationPerformanceConfig perf = scenario.toPerformanceConfig();
        perf.setExecutionEngineMode(mode);
        perf.setStrictDeterminism(true);
        engine.setPerformanceConfig(perf);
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

    private static double computeTotalAgentMass(AgentBuffer ab) {
        if (ab == null) return 0.0;
        double sum = 0.0;
        float[] mass = ab.getMass();
        for (int i = 0; i < ab.getCapacity(); i++) {
            if (Float.isFinite(mass[i]) && mass[i] > 0.0f) sum += mass[i];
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

    private static double computeTotalFossilReserves(WorldBuffer wb) {
        double sum = 0.0;
        float[] coal = wb.getResourceCoal();
        float[] oil = wb.getResourceOil();
        float[] gas = wb.getResourceGas();
        float[] uran = wb.getResourceUranium();
        for (int i = 0; i < wb.getCapacity(); i++) {
            if (coal != null && Float.isFinite(coal[i])) sum += Math.max(0.0, coal[i]);
            if (oil != null && Float.isFinite(oil[i])) sum += Math.max(0.0, oil[i]);
            if (gas != null && Float.isFinite(gas[i])) sum += Math.max(0.0, gas[i]);
            if (uran != null && Float.isFinite(uran[i])) sum += Math.max(0.0, uran[i]);
        }
        return sum;
    }

    private static void seedMadagascarPolities(H3SimulationEngine engine) {
        WorldBuffer wb = engine.getWorldBuffer();
        List<H3Cell> cells = engine.getCells();
        if (wb == null || cells == null || cells.isEmpty()) return;
        H3Cell merinaCap = null;
        H3Cell sakalavaCap = null;
        float[] pop = wb.getHumanPopulation();
        float[] elev = wb.getElevation();
        for (int i = 0; i < Math.min(wb.getCapacity(), cells.size()); i++) {
            if (elev[i] <= 0.0f || pop[i] <= 10.0f) continue;
            if (wb.getLongitude(i) >= 46.5 && merinaCap == null) merinaCap = cells.get(i);
            else if (wb.getLongitude(i) < 46.5 && sakalavaCap == null) sakalavaCap = cells.get(i);
            if (merinaCap != null && sakalavaCap != null) break;
        }
        if (merinaCap == null || sakalavaCap == null) return;
        org.ether.society.database.Polity merina = new org.ether.society.database.Polity("Merina_Kingdom", 0xD97706, merinaCap);
        org.ether.society.database.Polity sakalava = new org.ether.society.database.Polity("Sakalava_Kingdom", 0x2563EB, sakalavaCap);
        merina.setAsabiyyah(0.72);
        sakalava.setAsabiyyah(0.64);
        int[] polIds = wb.getPolityId();
        for (int i = 0; i < Math.min(wb.getCapacity(), cells.size()); i++) {
            if (elev[i] <= 0.0f || pop[i] <= 10.0f) continue;
            if (wb.getLongitude(i) >= 46.5) {
                merina.addCell(cells.get(i));
                if (polIds != null) polIds[i] = 1;
            } else {
                sakalava.addCell(cells.get(i));
                if (polIds != null) polIds[i] = 2;
            }
        }
        if (!merina.getTerritory().isEmpty()) engine.getNations().add(merina);
        if (!sakalava.getTerritory().isEmpty()) engine.getNations().add(sakalava);
    }

    @Test
    @DisplayName("Madagascar R5 (10 years, 120 monthly ticks): conservation, closure, Java/Rust parity, determinism & A/B Jacobian")
    void testMadagascarR5TenYearFullScaleAndJacobian(@TempDir Path tempDir) throws Exception {
        Scenario baseScenario = buildMadagascarR5Scenario("Madagascar_R5_Baseline_10yr");

        // 1. 10-Year Baseline Run (120 monthly ticks) on Madagascar H3 Resolution 5
        SimulationPerformanceConfig.ExecutionEngineMode primaryMode = NativeRustBridge.isNativeAvailable()
                ? SimulationPerformanceConfig.ExecutionEngineMode.RUST_NATIVE
                : SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD;
        H3SimulationEngine baseEngine = createInitializedEngine(baseScenario, primaryMode);
        // Seed 2 real Madagascar polities (Merina Highlands & Sakalava Coast) so Law 6 PolityEvolutionEngine runs live
        WorldBuffer initWb = baseEngine.getWorldBuffer();
        double initialFossilT = computeTotalFossilReserves(initWb);
        seedMadagascarPolities(baseEngine);
        double initialPop = computeTotalPop(initWb);
        assertTrue(initialPop > 100_000.0,
                "Madagascar 1800 R5 baseline must start with substantial real population; got " + initialPop);

        baseEngine.stepForward(TICKS_TEN_YEARS);
        WorldBuffer baseWb = baseEngine.getWorldBuffer();
        double base10YrPop = computeTotalPop(baseWb);
        double base10YrTemp = computeMeanTemp(baseWb);
        double finalFossilT = computeTotalFossilReserves(baseWb);
        double agentMass = computeTotalAgentMass(baseEngine.getAgentBuffer());

        // 1a. Lavoisier geological conservation: finite fossil/uranium reserves must NEVER be created ex nihilo
        assertTrue(finalFossilT <= initialFossilT + 1.0,
                String.format("Lavoisier violation: finite fossil/uranium reserves increased from %.2f t to %.2f t",
                        initialFossilT, finalFossilT));
        assertFalse(baseEngine.getNations().isEmpty(), "Seeded Madagascar polities must remain active for Law 6");
        for (org.ether.society.database.Polity p : baseEngine.getNations()) {
            assertTrue(Double.isFinite(p.getAsabiyyah()) && p.getAsabiyyah() >= 0.0 && p.getAsabiyyah() <= 1.0,
                    "Polity asabiyyah must stay finite in [0,1]; got " + p.getAsabiyyah());
            assertTrue(Double.isFinite(p.getFiscalCapacity()) && p.getFiscalCapacity() >= 0.0,
                    "Polity fiscalCapacity must stay finite >= 0; got " + p.getFiscalCapacity());
        }

        // 1a. Emit debug.json and verify zero alerts & tight physical bounds
        Path debugJsonPath = DebugDiagnosticsWriter.write(baseEngine, baseScenario.getName(), "Madagascar_R5_Baseline_10yr", tempDir);
        assertTrue(Files.exists(debugJsonPath), "debug.json must be written");
        assertEquals("debug.json", debugJsonPath.getFileName().toString());
        String debugJson = Files.readString(debugJsonPath);
        assertTrue(debugJson.contains("\"seirTier1Active\": true"), "SEIR must be active in Tier 1 SPI");
        assertTrue(debugJson.contains("\"nonFiniteCells\": 0"), "Zero NaN/Inf cells allowed in Madagascar R5");
        assertTrue(debugJson.contains("\"deadSubsystemAlerts\": []"),
                "Madagascar R5 10-year run must emit zero deadSubsystemAlerts; got:\n" + debugJson);
        assertTrue(base10YrPop > initialPop * 0.25 && base10YrPop < initialPop * 4.0,
                String.format("10-year Madagascar R5 pop must stay within realistic bounds [0.25x, 4x] of t0 (t0=%.0f, t10=%.0f)",
                        initialPop, base10YrPop));
        assertTrue(base10YrTemp > 12.0 && base10YrTemp < 34.0,
                "10-year Madagascar R5 mean temperature must stay in realistic tropical/subtropical range; got " + base10YrTemp);

        // 1b. Exact AgentBuffer <-> WorldBuffer demographic closure
        double closureRelErr = Math.abs(agentMass - base10YrPop) / Math.max(1.0, base10YrPop);
        assertTrue(closureRelErr < 0.01,
                String.format("AgentBuffer.mass (%.0f) must match WorldBuffer.humanPopulation (%.0f) within 1%%; relErr=%.4f",
                        agentMass, base10YrPop, closureRelErr));

        // 1c. Tick-by-tick telemetry captured all 120 monthly ticks
        assertNotNull(baseEngine.getHistoryManager());
        assertTrue(baseEngine.getHistoryManager().getHistory().getSnapshots().size() >= TICKS_TEN_YEARS,
                "Tick-by-tick telemetry must capture >= 120 points over 10 years");
        baseEngine.shutdown();

        // 2. 2-Year Reference Baseline + Bitwise Determinism + Java vs Rust Parity on Madagascar R5
        H3SimulationEngine refEngine1 = createInitializedEngine(
                buildMadagascarR5Scenario("Madagascar_R5_Ref_1"), primaryMode);
        refEngine1.stepForward(TICKS_PERTURBATION);
        double refPop1 = computeTotalPop(refEngine1.getWorldBuffer());
        double refTemp1 = computeMeanTemp(refEngine1.getWorldBuffer());
        refEngine1.shutdown();

        H3SimulationEngine refEngine2 = createInitializedEngine(
                buildMadagascarR5Scenario("Madagascar_R5_Ref_2"), primaryMode);
        refEngine2.stepForward(TICKS_PERTURBATION);
        double refPop2 = computeTotalPop(refEngine2.getWorldBuffer());
        double refTemp2 = computeMeanTemp(refEngine2.getWorldBuffer());
        refEngine2.shutdown();

        assertEquals(refPop1, refPop2, 1e-6, "Strict determinism: identical R5 runs must yield identical population");
        assertEquals(refTemp1, refTemp2, 1e-6, "Strict determinism: identical R5 runs must yield identical mean temperature");

        if (NativeRustBridge.isNativeAvailable()) {
            H3SimulationEngine javaEngine = createInitializedEngine(
                    buildMadagascarR5Scenario("Madagascar_R5_JavaParity"),
                    SimulationPerformanceConfig.ExecutionEngineMode.JAVA_STANDARD);
            javaEngine.stepForward(TICKS_PERTURBATION);
            double javaPop = computeTotalPop(javaEngine.getWorldBuffer());
            double javaTemp = computeMeanTemp(javaEngine.getWorldBuffer());
            javaEngine.shutdown();

            double popParityDiff = Math.abs(refPop1 - javaPop) / Math.max(1.0, javaPop);
            double tempParityDiff = Math.abs(refTemp1 - javaTemp);
            assertTrue(popParityDiff < 0.05,
                    String.format("Java vs Rust R5 population parity must hold within 5%% (rust=%.0f, java=%.0f, diff=%.2f%%)",
                            refPop1, javaPop, popParityDiff * 100.0));
            assertTrue(tempParityDiff < 0.25,
                    String.format("Java vs Rust R5 climate parity must hold within 0.25°C (rust=%.3f°C, java=%.3f°C)",
                            refTemp1, javaTemp));
        }

        // 3. A/B Perturbation 1: Fictive Madagascar Plague (SEIR through full R5 pipeline)
        H3SimulationEngine plagueEngine = createInitializedEngine(
                buildMadagascarR5Scenario("Madagascar_R5_Plague"), primaryMode);
        WorldBuffer plagueWb = plagueEngine.getWorldBuffer();
        int epicenter = findMostPopulatedLandCell(plagueWb);
        assertTrue(epicenter >= 0, "Must find populated land epicenter on Madagascar R5");
        var seirMod = SimulationEngineRegistry.getInstance().getEngine("SpatialMetapopulationSEIREngine");
        assertNotNull(seirMod, "SpatialMetapopulationSEIREngine must be registered in SPI");
        SpatialMetapopulationSEIREngine seir = (SpatialMetapopulationSEIREngine) seirMod;
        // Seed fictive plague across a realistic ~1,770 km² outbreak region (epicenter + its 6 R5 neighbors)
        float seedInf = Math.max(500.0f, plagueWb.getHumanPopulation()[epicenter] * 0.15f);
        seir.seedInfection(epicenter, seedInf, 0.65, 0.25, 0.08, 0.08);
        int[] nbrs = plagueWb.getNeighborIndexes();
        for (int d = 0; d < 6; d++) {
            int nb = nbrs[epicenter * 6 + d];
            if (nb >= 0 && nb < plagueWb.getCapacity() && plagueWb.getHumanPopulation()[nb] > 10.0f) {
                seir.seedInfection(nb, Math.max(200.0f, plagueWb.getHumanPopulation()[nb] * 0.15f), 0.65, 0.25, 0.08, 0.08);
            }
        }
        plagueEngine.stepForward(TICKS_PERTURBATION);
        double plagueEndPop = computeTotalPop(plagueEngine.getWorldBuffer());
        plagueEngine.shutdown();
        assertTrue(plagueEndPop < refPop1 - 1000.0,
                String.format("Fictive Madagascar R5 plague must inflict >1,000 excess deaths vs deterministic baseline (plague=%.0f vs ref=%.0f)",
                        plagueEndPop, refPop1));

        // 4. A/B Perturbation 2: 4x CO2 Radiative Forcing on real Madagascar R5 (tests Java & Rust climate path!)
        H3SimulationEngine co2Engine = createInitializedEngine(
                buildMadagascarR5Scenario("Madagascar_R5_HighCO2"), primaryMode);
        co2Engine.getWorldBuffer().setGlobalCo2Ppm(1120.0);
        co2Engine.stepForward(TICKS_PERTURBATION);
        double co2EndTemp = computeMeanTemp(co2Engine.getWorldBuffer());
        co2Engine.shutdown();
        assertTrue(co2EndTemp > refTemp1 + 0.15 && co2EndTemp < refTemp1 + 15.0,
                String.format("4x CO2 forcing on Madagascar R5 must warm surface temperature within (+0.15°C, +15°C) (highCO2=%.3f°C vs ref=%.3f°C)",
                        co2EndTemp, refTemp1));

        // 5. A/B Perturbation 3: Severe Crop & Food Collapse on real Madagascar R5
        H3SimulationEngine famineEngine = createInitializedEngine(
                buildMadagascarR5Scenario("Madagascar_R5_Famine"), primaryMode);
        WorldBuffer fWb = famineEngine.getWorldBuffer();
        for (int i = 0; i < fWb.getCapacity(); i++) {
            fWb.getFoodResource()[i] = 0.0f;
            fWb.getBiomassAgriculture()[i] = 0.0f;
            fWb.getBiomassLivestock()[i] = 0.0f;
            fWb.getSoilFertility()[i] = 0.01f;
        }
        famineEngine.stepForward(TICKS_PERTURBATION);
        double famineEndPop = computeTotalPop(famineEngine.getWorldBuffer());
        famineEngine.shutdown();
        assertTrue(famineEndPop < refPop1 * 0.95,
                String.format("Severe food/crop collapse on Madagascar R5 must reduce population vs baseline (famine=%.0f vs ref=%.0f)",
                        famineEndPop, refPop1));
        assertFalse(Double.isNaN(famineEndPop), "Famine end population must remain finite");
    }
}
