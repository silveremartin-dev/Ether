/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.model.Scenario;
import org.ether.society.persistence.ScenarioRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit & Integration Test Suite for the Scenario Testing Protocol ("Début connu, Fin à comparer, Expliquer et Corriger").
 * Verifies:
 * 1. Known Start - Expected End execution & telemetry tracking.
 * 2. Root cause divergence analysis & T_divergence detection.
 * 3. Automated Parameter Correction generation & application.
 * 4. Iterative Auto-Calibration convergence loop.
 *
 * @author Silvere Martin-Michiellot
 */
@Tag("slow")
class ScenarioTestProtocolTest {

    private ScenarioTestProtocol protocolEngine;
    private ScenarioRepository scenarioRepository;

    @BeforeEach
    void setUp() {
        protocolEngine = new ScenarioTestProtocol();
        scenarioRepository = new ScenarioRepository();
    }

    @org.junit.jupiter.api.AfterEach
    void cleanupRepository() {
        if (scenarioRepository != null) {
            java.util.List<Scenario> all = scenarioRepository.findAll();
            boolean changed = all.removeIf(s -> "Iterative Calibration Test".equals(s.getName())
                    || "Roman Empire Validation Protocol".equals(s.getName())
                    || "Fertile Crescent Calibration".equals(s.getName())
                    || "Modern Horizon Benchmark Test".equals(s.getName()));
            if (changed) {
                scenarioRepository.saveAll(all);
            }
        }
    }

    private void configureFastRegionalScenario(Scenario s) {
        s.setClippingEnabled(true);
        s.setMinLat(36.0);
        s.setMaxLat(46.0);
        s.setMinLng(6.0);
        s.setMaxLng(18.0);
        s.setH3Resolution(2);
    }

    @Test
    @DisplayName("Test Known Start - Expected End Protocol Execution and Divergence Analysis")
    void testKnownStartExpectedEndProtocol() {
        Scenario scenario = new Scenario();
        scenario.setName("Roman Empire Validation Protocol");
        scenario.setStartDateYear(0);
        scenario.setEndDateYear(1);
        scenario.setInitialHumanCount(50_000_000L);
        scenario.setInitialCapitalPerCapita(40.0);
        scenario.setInitialFoodReserveMonths(3.0); // Intentionally low food reserve
        configureFastRegionalScenario(scenario);

        // Create target expected run (synthetic historical trajectory)
        String targetRunId = "TARGET-ROMAN-EMPIRE-BENCHMARK";
        Map<String, String> targetParams = new LinkedHashMap<>();
        targetParams.put("Population Initiale", "50,000,000");
        targetParams.put("Réserves Food F0", "12.0 mois");
        targetParams.put("Capital Physique K0", "50.0 kg/hab");

        SimulationRunRecord targetRun = new SimulationRunRecord(targetRunId, scenario.getName(), "Expected Historical Target", targetParams);
        targetRun.addSnapshot(0, 50_000_000L, 50_000_000.0, 10.0, 85.0, 500);
        targetRun.addSnapshot(1, 51_000_000L, 51_000_000.0, 10.5, 84.0, 520);

        // Run Protocol
        ScenarioTestProtocol.ProtocolReport report = protocolEngine.runProtocol(scenario, targetRun);

        assertNotNull(report, "Protocol report should not be null");
        assertNotNull(report.getExecutionRecord(), "Execution record should be generated");
        assertNotNull(report.getComparisonResult(), "Comparison result should not be null");
        assertNotNull(report.getComparisonResult().getPrimaryRootCauseExplanation(), "Explanation must be present");
        assertFalse(report.getComparisonResult().getProposedCorrections().isEmpty(), "Correction proposals should be generated for parameter mismatch");

        // Verify report formatting
        String summary = report.getSummary();
        assertTrue(summary.contains("Protocol Report"), "Summary should contain header");
        assertTrue(summary.contains("Roman Empire Validation Protocol"), "Summary should mention scenario name");
    }

    @Test
    @DisplayName("Test Automated Parameter Correction Application ('Corriger')")
    void testParameterCorrectionApplication() {
        Scenario scenario = new Scenario();
        scenario.setName("Fertile Crescent Calibration");
        scenario.setStartDateYear(-8000);
        scenario.setEndDateYear(-6000);
        scenario.setInitialHumanCount(25_000L);
        scenario.setInitialFoodReserveMonths(4.0);
        scenario.setInitialCapitalPerCapita(15.0);

        double originalFood = scenario.getInitialFoodReserveMonths();

        RootCauseAnalyzer.ParameterCorrection foodCorrection = new RootCauseAnalyzer.ParameterCorrection(
            "initialFoodReserveMonths", "4.0 mois", "8.0 mois", 2.0, "Correction for food deficit"
        );
        RootCauseAnalyzer.ParameterCorrection capCorrection = new RootCauseAnalyzer.ParameterCorrection(
            "initialCapitalPerCapita", "15.0 kg/hab", "30.0 kg/hab", 2.0, "Correction for capital deficit"
        );

        protocolEngine.applyCorrections(scenario, java.util.List.of(foodCorrection, capCorrection));

        assertEquals(8.0, scenario.getInitialFoodReserveMonths(), 0.01, "Food reserve months should be updated to 8.0");
        assertEquals(30.0, scenario.getInitialCapitalPerCapita(), 0.01, "Capital per capita should be updated to 30.0");
    }

    @Test
    @DisplayName("Test Iterative Self-Calibration Loop ('AutoCalibrate')")
    void testIterativeAutoCalibrationLoop() {
        Scenario scenario = new Scenario();
        scenario.setName("Iterative Calibration Test");
        scenario.setStartDateYear(1000);
        scenario.setEndDateYear(1001);
        scenario.setInitialHumanCount(1_200_000L);
        scenario.setInitialFoodReserveMonths(2.0);
        configureFastRegionalScenario(scenario);

        // Target record expecting higher food / growth relative to 1.22M baseline
        SimulationRunRecord targetRun = new SimulationRunRecord("TARGET-ITERATIVE", scenario.getName(), "Target", Map.of("Réserves Food F0", "12.0 mois"));
        targetRun.addSnapshot(1000, 1_200_000L, 100_000.0, 10.0, 80.0, 100);
        targetRun.addSnapshot(1001, 2_500_000L, 110_000.0, 12.0, 80.0, 150);

        ScenarioTestProtocol.ProtocolReport finalReport = protocolEngine.autoCalibrate(scenario, targetRun, 2, 50.0);

        assertNotNull(finalReport, "Final report should be generated");
        assertTrue(scenario.getInitialFoodReserveMonths() > 2.0, "Scenario food reserves should have increased after auto-calibration iterations");
    }

    @Test
    @DisplayName("Test Benchmark Protocol Execution against Historical Validation Kernel")
    void testBenchmarkProtocolExecution() {
        Scenario scenario = new Scenario();
        scenario.setName("Modern Horizon Benchmark Test");
        scenario.setStartDateYear(1900);
        scenario.setEndDateYear(1901);
        scenario.setInitialHumanCount(1_600_000_000L);
        configureFastRegionalScenario(scenario);

        ScenarioTestProtocol.ProtocolReport report = protocolEngine.runProtocolAgainstBenchmark(
            scenario, HistoricalValidationKernel.EpochWindow.MODERN_INDUSTRIAL
        );

        assertNotNull(report, "Benchmark protocol report should not be null");
        assertNotNull(report.getExecutionRecord(), "Execution record must be created");
        assertNotNull(report.getComparisonResult(), "Comparison result must be populated");
    }
}
