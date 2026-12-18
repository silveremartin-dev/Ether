/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.util;

import org.ether.society.analytics.HistorySnapshot;
import org.ether.society.analytics.TelemetryEvolutionChartGenerator;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.engines.tier1.PlanetaryBoundariesEvaluator;
import org.ether.society.engines.tier2.theories.CliodynamicAdvisor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/**
 * Automated Cliodynamic Simulation Report Generator.
 * Compiles planetary telemetry, thermodynamic boundaries, multi-panel SVG variable evolution curves,
 * and event logs into a Markdown report.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.6
 */
public class SimulationReportGenerator {

    /**
     * Generates a planetary assessment Markdown report and companion SVG evolution curves when history is available.
     *
     * @param engine     active simulation engine (nullable for dry-run template reports)
     * @param outputFile target Markdown report file (auto-named if {@code null})
     * @return the generated Markdown report file
     * @throws IOException if report or chart writing fails
     */
    public static File generateReport(H3SimulationEngine engine, File outputFile) throws IOException {
        List<HistorySnapshot> snapshots = (engine != null
                && engine.getHistoryManager() != null
                && engine.getHistoryManager().getHistory() != null)
                ? engine.getHistoryManager().getHistory().getSnapshots()
                : List.of();
        return generateReport(engine, snapshots, outputFile);
    }

    /**
     * Generates a planetary assessment Markdown report using an explicit {@link HistorySnapshot} trajectory
     * to render companion multi-panel SVG variable evolution curves alongside the report.
     *
     * @param engine           active simulation engine (nullable)
     * @param historySnapshots ordered telemetry trajectory snapshots (nullable or empty to omit charts)
     * @param outputFile       target Markdown report file (auto-named if {@code null})
     * @return the generated Markdown report file
     * @throws IOException if report or chart writing fails
     */
    public static File generateReport(H3SimulationEngine engine, List<HistorySnapshot> historySnapshots, File outputFile) throws IOException {
        if (outputFile == null) {
            outputFile = new File("ether_cliodynamic_report_" + System.currentTimeMillis() + ".md");
        }

        long year = engine != null ? engine.getTimeManager().getCurrentYear()
                : ((historySnapshots != null && !historySnapshots.isEmpty())
                        ? historySnapshots.get(historySnapshots.size() - 1).year()
                        : 2026);
        var cells = engine != null ? engine.getCells() : null;

        StringBuilder sb = new StringBuilder();
        sb.append("# 🌍 Ether - Cliodynamic & Thermodynamic Planetary Assessment Report\n\n");
        sb.append("**Simulation Year:** ").append(year).append("\n");
        sb.append("**Active Cells Count:** ").append(cells != null ? cells.size() : 0).append("\n\n");

        sb.append("--- \n\n");
        sb.append("## 📊 Assessment of Planetary Boundaries\n\n");

        var boundaries = PlanetaryBoundariesEvaluator.assessBoundaries(cells);
        sb.append(String.format(Locale.ROOT, "- **Climate Forcing Risk**: %.1f%%\n", boundaries.climateChangeRisk() * 100));
        sb.append(String.format(Locale.ROOT, "- **Biosphere Integrity Risk**: %.1f%%\n", boundaries.biosphereIntegrityRisk() * 100));
        sb.append(String.format(Locale.ROOT, "- **Freshwater Depletion Risk**: %.1f%%\n", boundaries.freshwaterDepletionRisk() * 100));
        sb.append(String.format(Locale.ROOT, "- **Biogeochemical N-P-K Cycle Risk**: %.1f%%\n", boundaries.biogeochemicalNPKRisk() * 100));
        sb.append(String.format(Locale.ROOT, "- **Stratospheric Aerosol Risk**: %.1f%%\n\n", boundaries.atmosphericAerosolRisk() * 100));

        if (historySnapshots != null && historySnapshots.size() >= 2) {
            String baseName = outputFile.getName();
            int dotIdx = baseName.lastIndexOf('.');
            String stem = (dotIdx > 0) ? baseName.substring(0, dotIdx) : baseName;
            File svgFile = new File(outputFile.getAbsoluteFile().getParentFile(), stem + "_evolution.svg");
            TelemetryEvolutionChartGenerator.writeHistoryDashboardSvg(
                    "Ether Variable Evolution (" + historySnapshots.get(0).year() + " -> "
                            + historySnapshots.get(historySnapshots.size() - 1).year() + ")",
                    historySnapshots,
                    svgFile);

            HistorySnapshot first = historySnapshots.get(0);
            HistorySnapshot last = historySnapshots.get(historySnapshots.size() - 1);
            sb.append("## 📈 Variable Evolution Curves\n\n");
            sb.append("![Simulation Variable Evolution](").append(svgFile.getName()).append(")\n\n");
            sb.append("| Variable | Start (Year ").append(first.year()).append(") | End (Year ").append(last.year()).append(") | Samples |\n");
            sb.append("| :--- | ---: | ---: | ---: |\n");
            sb.append(String.format(Locale.ROOT, "| Human Population | %,d | %,d | %d |\n",
                    first.totalPopulation(), last.totalPopulation(), historySnapshots.size()));
            sb.append(String.format(Locale.ROOT, "| Gross World Product (GDP) | %,.1f | %,.1f | %d |\n",
                    first.gdpTotal(), last.gdpTotal(), historySnapshots.size()));
            sb.append(String.format(Locale.ROOT, "| Captured Primary Energy (MW) | %,.1f | %,.1f | %d |\n",
                    first.energyCaptured(), last.energyCaptured(), historySnapshots.size()));
            sb.append(String.format(Locale.ROOT, "| Life Expectancy (years) | %.1f | %.1f | %d |\n",
                    first.avgLifespan(), last.avgLifespan(), historySnapshots.size()));
            sb.append(String.format(Locale.ROOT, "| Gini Inequality Index | %.3f | %.3f | %d |\n\n",
                    first.globalGini(), last.globalGini(), historySnapshots.size()));
        }

        sb.append("## 🧠 Cliodynamic Advisor & Physical Alerts\n\n");
        var alerts = CliodynamicAdvisor.generateAdvisorAlerts(cells, year);
        for (var alert : alerts) {
            sb.append("### [").append(alert.severity()).append("] ").append(alert.title()).append("\n");
            sb.append(alert.description()).append("\n\n");
        }

        File parent = outputFile.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) {
            Files.createDirectories(parent.toPath());
        }
        Files.writeString(outputFile.toPath(), sb.toString(), StandardCharsets.UTF_8);

        return outputFile;
    }
}
