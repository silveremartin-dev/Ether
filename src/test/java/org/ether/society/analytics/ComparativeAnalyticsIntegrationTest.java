/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.model.Scenario;
import org.ether.society.persistence.ScenarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("data-audit")
class ComparativeAnalyticsIntegrationTest {

    private SimulationRunRepository runRepository;
    private ScenarioRepository scenarioRepository;
    private RootCauseAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        runRepository = SimulationRunRepository.getInstance();
        seedPreRecordedHistoricalBenchmarks(runRepository);
        scenarioRepository = new ScenarioRepository();
        analyzer = new RootCauseAnalyzer();
    }

    private static void seedPreRecordedHistoricalBenchmarks(SimulationRunRepository repo) {
        java.util.Map<String, String> paramsA = new java.util.LinkedHashMap<>();
        paramsA.put("Capital", "Rome");
        SimulationRunRecord runA = new SimulationRunRecord("RUN-ROMAN-BASELINE-01", "Roman Empire Year 0 (Baseline)", "Canonical baseline", paramsA);
        java.util.Map<String, String> paramsB = new java.util.LinkedHashMap<>();
        paramsB.put("Capital", "Rome");
        paramsB.put("GpuHydroEngine", "Enabled");
        SimulationRunRecord runB = new SimulationRunRecord("RUN-ROMAN-GPUHYDRO-02", "Roman Empire Year 0 (Hydro)", "Accelerated irrigation", paramsB);
        java.util.Map<String, String> paramsC = new java.util.LinkedHashMap<>();
        paramsC.put("Capital", "Alexandria");
        paramsC.put("EpidemicModule", "Enabled");
        SimulationRunRecord runC = new SimulationRunRecord("RUN-ROMAN-RELOC-EPIDEMIC-03", "Roman Empire Year 0 (Epidemic)", "Epidemic shock", paramsC);
        for (int year = 0; year <= 100; year += 5) {
            runA.addSnapshot(year, (long) (1_000_000 * Math.pow(1.008, year)), 800_000 + year * 1500, 15.0 + year * 0.35, 85.0 - year * 0.15, 120 + year * 2);
            runB.addSnapshot(year, (long) (1_000_000 * Math.pow(1.014, year)), 1_200_000 + year * 4500, 15.0 + year * 0.42, 90.0 - year * 0.05, 140 + year * 3);
            double dip = (year >= 35 && year <= 55) ? 0.70 : 0.95;
            runC.addSnapshot(year, (long) (1_100_000 * Math.pow(1.006, year) * dip), 750_000 + year * 1100, 15.0 + year * 0.28, (year >= 35 && year <= 55) ? 45.0 : 70.0, 110 + year);
        }
        repo.registerRun(runA);
        repo.registerRun(runB);
        repo.registerRun(runC);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        if (scenarioRepository != null) {
            List<Scenario> all = scenarioRepository.findAll();
            if (all.removeIf(s -> "Test Scenario Alpha".equals(s.getName()))) {
                scenarioRepository.saveAll(all);
            }
        }
    }

    @Test
    @DisplayName("Should detect missing scenario execution and run it headlessly")
    void testHeadlessExecutionForMissingScenario() {
        Scenario scenario = new Scenario();
        scenario.setName("Test Scenario Alpha");
        scenario.setStartDateYear(100);
        scenario.setEndDateYear(110);
        scenario.setInitialHumanCount(5000);
        scenario.setInitialCapitalPerCapita(25.0);

        scenarioRepository.saveOrUpdate(scenario);

        // Verify status before run
        assertFalse(runRepository.hasRunForScenario("Test Scenario Alpha"), "Scenario should not have a run recorded initially");

        // Trigger Headless batch execution
        SimulationRunRecord record = HeadlessBatchRunner.executeScenarioHeadless(scenario);

        // Verify run registered
        assertNotNull(record, "HeadlessBatchRunner should produce a non-null record");
        assertTrue(runRepository.hasRunForScenario("Test Scenario Alpha"), "Repository should now contain run for Test Scenario Alpha");
        assertEquals(10, scenario.getEndDateYear() - scenario.getStartDateYear());
        assertFalse(record.getTimeSeriesData().isEmpty(), "Time series data should contain snapshots");
    }

    @Test
    @DisplayName("Should compute divergence T_divergence between baseline and target runs")
    void testRootCauseAnalyzerDivergence() {
        List<SimulationRunRecord> allRuns = runRepository.getAllRuns();
        assertTrue(allRuns.size() >= 2, "Repository should have at least 2 seeded benchmarks");

        SimulationRunRecord baseline = allRuns.get(0);
        SimulationRunRecord target = allRuns.get(1);

        RootCauseAnalyzer.ComparisonResult result = analyzer.compareRuns(baseline, target);
        assertNotNull(result, "ComparisonResult should not be null");
        assertNotNull(result.getPrimaryRootCauseExplanation(), "Explanation should not be null");

        String md = ComparativeReportGenerator.generateMarkdownReport(result);
        assertTrue(md.contains("Rapport d'Analyse Comparative") || md.contains("Comparative Analysis"), "Report should contain title header");
    }
}
