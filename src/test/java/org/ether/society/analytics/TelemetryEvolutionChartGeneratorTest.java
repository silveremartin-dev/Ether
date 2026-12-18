/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import org.ether.society.util.SimulationReportGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link TelemetryEvolutionChartGenerator} and its integration into
 * {@link SimulationReportGenerator} and {@link ComparativeReportGenerator}.
 */
class TelemetryEvolutionChartGeneratorTest {

    private static List<HistorySnapshot> sampleHistory() {
        return List.of(
                new HistorySnapshot(1800, 0, 1_000_000_000L, 1.2e9, 2.0e12, 32.0, 0.42, 2.1,
                        500_000.0, 0.55, 58.0, 12.0, 700.0, 22.0, 30.0, 500.0, 0.5, 10.0, 60.0,
                        2.0, 4500.0, 18000.0, 5.2, 40, 0.25, Map.of("customExergyRatio", 1.15)),
                new HistorySnapshot(1900, 0, 1_650_000_000L, 2.1e9, 5.5e12, 38.0, 0.46, 3.8,
                        1_800_000.0, 0.62, 62.0, 15.0, 2_200.0, 45.0, 52.0, 4_000.0, 2.0, 14.0, 58.0,
                        8.0, 4100.0, 17500.0, 4.6, 85, 0.32, Map.of("customExergyRatio", 2.40)),
                new HistorySnapshot(2000, 0, 6_100_000_000L, 8.0e9, 4.0e13, 67.0, 0.39, 7.5,
                        13_000_000.0, 0.72, 71.0, 8.0, 40_000.0, 78.0, 84.0, 1.0e6, 25.0, 22.0, 55.0,
                        32.0, 3400.0, 16200.0, 2.7, 195, 0.28, Map.of("customExergyRatio", 6.80))
        );
    }

    @Test
    @DisplayName("Generates valid multi-panel SVG and PNG evolution dashboards including custom dynamic metrics")
    void testHistoryDashboardSvgAndPng(@TempDir Path tempDir) throws IOException {
        List<HistorySnapshot> history = sampleHistory();

        File svgFile = tempDir.resolve("history_dashboard.svg").toFile();
        TelemetryEvolutionChartGenerator.writeHistoryDashboardSvg("Industrial Transition", history, svgFile);
        assertTrue(svgFile.exists() && svgFile.length() > 1000);

        String svg = Files.readString(svgFile.toPath(), StandardCharsets.UTF_8);
        assertTrue(svg.startsWith("<svg "));
        assertTrue(svg.contains("Human Population"));
        assertTrue(svg.contains("Gross World Product &amp; Built Capital"));
        assertTrue(svg.contains("Custom Telemetry: customExergyRatio"));
        assertTrue(svg.contains("<polyline "));
        assertTrue(svg.trim().endsWith("</svg>"));

        File pngFile = tempDir.resolve("history_dashboard.png").toFile();
        TelemetryEvolutionChartGenerator.writeHistoryDashboardPng("Industrial Transition", history, pngFile);
        assertTrue(pngFile.exists() && pngFile.length() > 2000);
    }

    @Test
    @DisplayName("SimulationReportGenerator embeds companion SVG evolution curves when history is provided")
    void testSimulationReportEmbedsEvolutionChart(@TempDir Path tempDir) throws IOException {
        File mdFile = tempDir.resolve("planet_assessment.md").toFile();
        SimulationReportGenerator.generateReport(null, sampleHistory(), mdFile);

        File expectedSvg = tempDir.resolve("planet_assessment_evolution.svg").toFile();
        assertTrue(mdFile.exists());
        assertTrue(expectedSvg.exists() && expectedSvg.length() > 1000);

        String md = Files.readString(mdFile.toPath(), StandardCharsets.UTF_8);
        assertTrue(md.contains("## 📈 Variable Evolution Curves"));
        assertTrue(md.contains("![Simulation Variable Evolution](planet_assessment_evolution.svg)"));
        assertTrue(md.contains("Human Population"));
    }

    @Test
    @DisplayName("ComparativeReportGenerator writes companion Baseline vs. Target SVG curves with divergence marker")
    void testComparativeReportWithCharts(@TempDir Path tempDir) throws IOException {
        SimulationRunRecord baseline = new SimulationRunRecord("run-base", "Baseline 1800", "Canonical", Map.of());
        baseline.addSnapshot(1800, 1_000_000_000L, 1.0, 2.0, 70.0, 500, Map.of("gdpTotal", 700.0, "energyCaptured", 500.0, "giniIndex", 0.40));
        baseline.addSnapshot(1900, 1_650_000_000L, 1.5, 4.0, 68.0, 800, Map.of("gdpTotal", 2200.0, "energyCaptured", 1800.0, "giniIndex", 0.44));
        baseline.addSnapshot(2000, 6_100_000_000L, 2.5, 7.5, 72.0, 1500, Map.of("gdpTotal", 40000.0, "energyCaptured", 13000.0, "giniIndex", 0.39));

        SimulationRunRecord target = new SimulationRunRecord("run-target", "Counterfactual Shock", "Shock", Map.of("shock", "true"));
        target.addSnapshot(1800, 1_000_000_000L, 1.0, 2.0, 70.0, 500, Map.of("gdpTotal", 700.0, "energyCaptured", 500.0, "giniIndex", 0.40));
        target.addSnapshot(1900, 1_200_000_000L, 1.1, 3.0, 52.0, 650, Map.of("gdpTotal", 1400.0, "energyCaptured", 1100.0, "giniIndex", 0.55));
        target.addSnapshot(2000, 3_800_000_000L, 1.8, 5.2, 58.0, 1100, Map.of("gdpTotal", 21000.0, "energyCaptured", 7500.0, "giniIndex", 0.52));

        RootCauseAnalyzer.ComparisonResult result = new RootCauseAnalyzer().compareRuns(baseline, target);

        File reportFile = tempDir.resolve("ab_comparison.md").toFile();
        ComparativeReportGenerator.generateMarkdownReportWithCharts(result, reportFile);

        File expectedSvg = tempDir.resolve("ab_comparison_comparison_curves.svg").toFile();
        assertTrue(reportFile.exists());
        assertTrue(expectedSvg.exists() && expectedSvg.length() > 1000);

        String md = Files.readString(reportFile.toPath(), StandardCharsets.UTF_8);
        assertTrue(md.contains("![Comparative Variable Evolution](ab_comparison_comparison_curves.svg)"));

        String svg = Files.readString(expectedSvg.toPath(), StandardCharsets.UTF_8);
        assertTrue(svg.contains("Comparative Trajectory Evolution"));
        assertTrue(svg.contains("stroke-dasharray=\"5,3\""));
    }
}
