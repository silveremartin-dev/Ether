/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.analytics;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

/**
 * <h1>TelemetryEvolutionChartGenerator</h1>
 * <p>
 * Pure headless scientific time-series chart generator producing crisp multi-panel vector SVG
 * and high-DPI raster PNG evolution curves for single-run reports ({@link org.ether.society.util.SimulationReportGenerator})
 * and comparative A/B benchmark reports ({@link ComparativeReportGenerator}).
 * </p>
 *
 * <p>Supports:</p>
 * <ul>
 *   <li>Single-run multi-panel dashboards directly from {@link HistorySnapshot} time series,
 *       automatically including any custom user-defined {@code dynamicMetrics} when requested.</li>
 *   <li>Comparative Baseline vs. Target overlays from two {@link SimulationRunRecord} instances,
 *       with an optional vertical divergence marker at \(T_{\text{divergence}}\).</li>
 *   <li>Zero external plotting dependencies (pure deterministic SVG XML and Java2D {@link Graphics2D}).</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.6
 */
public final class TelemetryEvolutionChartGenerator {

    private static final int DEFAULT_PANEL_WIDTH = 460;
    private static final int DEFAULT_PANEL_HEIGHT = 240;
    private static final int OUTER_MARGIN = 24;
    private static final int TITLE_BAND_HEIGHT = 48;
    private static final int PANEL_GAP = 20;

    private static final String COLOR_BG = "#FFFFFF";
    private static final String COLOR_PANEL_BG = "#F8FAFC";
    private static final String COLOR_GRID = "#E2E8F0";
    private static final String COLOR_AXIS = "#64748B";
    private static final String COLOR_TEXT = "#0F172A";
    private static final String COLOR_SUBTEXT = "#475569";

    private static final String[] SERIES_PALETTE = {
        "#2563EB", // Royal Blue
        "#DC2626", // Crimson
        "#059669", // Emerald
        "#D97706", // Amber
        "#7C3AED", // Violet
        "#0891B2"  // Cyan
    };

    private TelemetryEvolutionChartGenerator() {
        // Pure utility class
    }

    /**
     * Immutable time-value data point along a simulation trajectory.
     *
     * @param timeYear decimal calendar year (e.g. {@code year + month / 12.0})
     * @param value    physical or cliodynamic scalar value
     */
    public record TimePoint(double timeYear, double value) {
    }

    /**
     * Named curve series rendered inside a chart panel.
     *
     * @param label  legend label
     * @param color  CSS hex color string (e.g. {@code "#2563EB"})
     * @param dashed {@code true} to render as a dashed stroke (e.g. comparison target or ground truth)
     * @param points ordered time-value points
     */
    public record CurveSeries(String label, String color, boolean dashed, List<TimePoint> points) {
    }

    /**
     * Specification of a single subplot panel within a multi-panel evolution dashboard.
     *
     * @param title               panel title
     * @param yAxisUnit           SI or cliodynamic unit label for the Y axis
     * @param series              one or more overlaid curves
     * @param verticalMarkerYear  optional divergence or event marker year ({@link Double#NaN} to omit)
     * @param verticalMarkerLabel optional label for the vertical marker
     */
    public record PanelSpec(
            String title,
            String yAxisUnit,
            List<CurveSeries> series,
            double verticalMarkerYear,
            String verticalMarkerLabel) {

        /** Convenience constructor without a vertical marker. */
        public PanelSpec(String title, String yAxisUnit, List<CurveSeries> series) {
            this(title, yAxisUnit, series, Double.NaN, null);
        }
    }

    /**
     * Builds the canonical 6-panel evolution dashboard from a single simulation's {@link HistorySnapshot} list.
     *
     * @param title     dashboard title
     * @param snapshots ordered list of {@link HistorySnapshot} points (requires at least 2 points)
     * @return self-contained SVG XML document
     */
    public static String generateHistoryDashboardSvg(String title, List<HistorySnapshot> snapshots) {
        List<PanelSpec> panels = buildDefaultHistoryPanels(snapshots);
        return renderPanelsToSvg(title, panels, 2);
    }

    /**
     * Writes the canonical 6-panel evolution dashboard SVG to disk.
     *
     * @param title      dashboard title
     * @param snapshots  ordered list of {@link HistorySnapshot} points
     * @param outputFile target {@code .svg} file
     * @return the written file
     * @throws IOException if file writing fails
     */
    public static File writeHistoryDashboardSvg(String title, List<HistorySnapshot> snapshots, File outputFile) throws IOException {
        String svg = generateHistoryDashboardSvg(title, snapshots);
        ensureParentDir(outputFile);
        Files.writeString(outputFile.toPath(), svg, StandardCharsets.UTF_8);
        return outputFile;
    }

    /**
     * Writes the canonical 6-panel evolution dashboard as a high-DPI raster PNG image.
     *
     * @param title      dashboard title
     * @param snapshots  ordered list of {@link HistorySnapshot} points
     * @param outputFile target {@code .png} file
     * @return the written file
     * @throws IOException if image encoding fails
     */
    public static File writeHistoryDashboardPng(String title, List<HistorySnapshot> snapshots, File outputFile) throws IOException {
        List<PanelSpec> panels = buildDefaultHistoryPanels(snapshots);
        BufferedImage img = renderPanelsToBufferedImage(title, panels, 2);
        ensureParentDir(outputFile);
        ImageIO.write(img, "png", outputFile);
        return outputFile;
    }

    /**
     * Builds a comparative Baseline vs. Target multi-panel evolution SVG from a {@link RootCauseAnalyzer.ComparisonResult}.
     *
     * @param result comparison result containing baseline and target {@link SimulationRunRecord} trajectories
     * @return self-contained SVG XML document
     */
    public static String generateComparativeDashboardSvg(RootCauseAnalyzer.ComparisonResult result) {
        if (result == null || result.getBaselineRun() == null || result.getTargetRun() == null) {
            return renderPanelsToSvg("Comparative Evolution", List.of(), 2);
        }
        SimulationRunRecord base = result.getBaselineRun();
        SimulationRunRecord target = result.getTargetRun();
        double divYear = result.getDivergenceYear() != -1 ? result.getDivergenceYear() : Double.NaN;
        String divLabel = result.getDivergenceYear() != -1 ? ("T_div=" + result.getDivergenceYear()) : null;

        List<PanelSpec> panels = new ArrayList<>();
        panels.add(buildComparativePanel("Human Population", "persons", base, target,
                s -> (double) s.getPopulation(), divYear, divLabel));
        panels.add(buildComparativePanel("Gross World Product (GDP)", "GWP", base, target,
                s -> s.hasValue("gdpTotal") ? s.getValue("gdpTotal") : s.getValue("grossWorldProduct"), divYear, divLabel));
        panels.add(buildComparativePanel("Primary Energy Captured", "MW / EJ", base, target,
                s -> s.hasValue("energyCaptured") ? s.getValue("energyCaptured") : s.getValue("primaryEnergy"), divYear, divLabel));
        panels.add(buildComparativePanel("Social Cohesion / Stability", "score [0-100]", base, target,
                SimulationRunRecord.MetricSnapshot::getStability, divYear, divLabel));
        panels.add(buildComparativePanel("Gini Inequality Index", "Gini [0-1]", base, target,
                s -> s.getValue("giniIndex"), divYear, divLabel));
        panels.add(buildComparativePanel("Emergent Exergy-Capital Index", "Phi_exergy", base, target,
                SimulationRunRecord.MetricSnapshot::getAvgTech, divYear, divLabel));

        String title = "Comparative Trajectory Evolution: " + safeText(base.getScenarioName())
                + " vs. " + safeText(target.getScenarioName());
        return renderPanelsToSvg(title, panels, 2);
    }

    /**
     * Writes a comparative Baseline vs. Target evolution SVG to disk.
     *
     * @param result     comparison result
     * @param outputFile target {@code .svg} file
     * @return the written file
     * @throws IOException if writing fails
     */
    public static File writeComparativeDashboardSvg(RootCauseAnalyzer.ComparisonResult result, File outputFile) throws IOException {
        String svg = generateComparativeDashboardSvg(result);
        ensureParentDir(outputFile);
        Files.writeString(outputFile.toPath(), svg, StandardCharsets.UTF_8);
        return outputFile;
    }

    /**
     * Renders an arbitrary list of {@link PanelSpec} subplots into a self-contained SVG document.
     *
     * @param title   overall chart title
     * @param panels  ordered list of subplot panels
     * @param columns number of columns in the grid (e.g. {@code 2})
     * @return valid UTF-8 SVG XML string
     */
    public static String renderPanelsToSvg(String title, List<PanelSpec> panels, int columns) {
        int cols = Math.max(1, columns);
        int count = panels != null ? panels.size() : 0;
        int rows = Math.max(1, (int) Math.ceil((double) Math.max(1, count) / cols));

        int totalW = OUTER_MARGIN * 2 + cols * DEFAULT_PANEL_WIDTH + (cols - 1) * PANEL_GAP;
        int totalH = OUTER_MARGIN * 2 + TITLE_BAND_HEIGHT + rows * DEFAULT_PANEL_HEIGHT + (rows - 1) * PANEL_GAP;

        StringBuilder sb = new StringBuilder(8192);
        sb.append(String.format(Locale.ROOT,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\" font-family=\"'Segoe UI', Roboto, Helvetica, Arial, sans-serif\">\n",
                totalW, totalH, totalW, totalH));
        sb.append(String.format(Locale.ROOT, "  <rect x=\"0\" y=\"0\" width=\"%d\" height=\"%d\" fill=\"%s\"/>\n",
                totalW, totalH, COLOR_BG));
        sb.append(String.format(Locale.ROOT,
                "  <text x=\"%d\" y=\"%d\" font-size=\"17\" font-weight=\"700\" fill=\"%s\">%s</text>\n",
                OUTER_MARGIN, OUTER_MARGIN + 22, COLOR_TEXT, escapeXml(title != null ? title : "Simulation Evolution")));
        sb.append(String.format(Locale.ROOT,
                "  <line x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\" stroke=\"%s\" stroke-width=\"1\"/>\n",
                OUTER_MARGIN, OUTER_MARGIN + TITLE_BAND_HEIGHT - 10, totalW - OUTER_MARGIN, OUTER_MARGIN + TITLE_BAND_HEIGHT - 10, COLOR_GRID));

        if (count == 0) {
            sb.append(String.format(Locale.ROOT,
                    "  <text x=\"%d\" y=\"%d\" font-size=\"13\" fill=\"%s\">Insufficient time-series samples to render curves.</text>\n",
                    OUTER_MARGIN, OUTER_MARGIN + TITLE_BAND_HEIGHT + 40, COLOR_SUBTEXT));
            sb.append("</svg>\n");
            return sb.toString();
        }

        for (int idx = 0; idx < count; idx++) {
            int r = idx / cols;
            int c = idx % cols;
            int px = OUTER_MARGIN + c * (DEFAULT_PANEL_WIDTH + PANEL_GAP);
            int py = OUTER_MARGIN + TITLE_BAND_HEIGHT + r * (DEFAULT_PANEL_HEIGHT + PANEL_GAP);
            appendPanelSvg(sb, panels.get(idx), px, py, DEFAULT_PANEL_WIDTH, DEFAULT_PANEL_HEIGHT);
        }

        sb.append("</svg>\n");
        return sb.toString();
    }

    /**
     * Renders an arbitrary list of {@link PanelSpec} subplots into a headless {@link BufferedImage}.
     *
     * @param title   overall chart title
     * @param panels  ordered list of subplot panels
     * @param columns number of columns in the grid
     * @return rendered ARGB {@link BufferedImage}
     */
    public static BufferedImage renderPanelsToBufferedImage(String title, List<PanelSpec> panels, int columns) {
        int cols = Math.max(1, columns);
        int count = panels != null ? panels.size() : 0;
        int rows = Math.max(1, (int) Math.ceil((double) Math.max(1, count) / cols));

        int totalW = OUTER_MARGIN * 2 + cols * DEFAULT_PANEL_WIDTH + (cols - 1) * PANEL_GAP;
        int totalH = OUTER_MARGIN * 2 + TITLE_BAND_HEIGHT + rows * DEFAULT_PANEL_HEIGHT + (rows - 1) * PANEL_GAP;

        BufferedImage img = new BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g.setColor(Color.WHITE);
            g.fillRect(0, 0, totalW, totalH);

            g.setColor(Color.decode(COLOR_TEXT));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            g.drawString(title != null ? title : "Simulation Evolution", OUTER_MARGIN, OUTER_MARGIN + 22);

            g.setColor(Color.decode(COLOR_GRID));
            g.drawLine(OUTER_MARGIN, OUTER_MARGIN + TITLE_BAND_HEIGHT - 10, totalW - OUTER_MARGIN, OUTER_MARGIN + TITLE_BAND_HEIGHT - 10);

            for (int idx = 0; idx < count; idx++) {
                int r = idx / cols;
                int c = idx % cols;
                int px = OUTER_MARGIN + c * (DEFAULT_PANEL_WIDTH + PANEL_GAP);
                int py = OUTER_MARGIN + TITLE_BAND_HEIGHT + r * (DEFAULT_PANEL_HEIGHT + PANEL_GAP);
                drawPanelGraphics2D(g, panels.get(idx), px, py, DEFAULT_PANEL_WIDTH, DEFAULT_PANEL_HEIGHT);
            }
        } finally {
            g.dispose();
        }
        return img;
    }

    /**
     * Builds default multi-panel specifications from {@link HistorySnapshot} records,
     * including up to 2 extra panels for custom user-defined {@code dynamicMetrics} if present.
     */
    public static List<PanelSpec> buildDefaultHistoryPanels(List<HistorySnapshot> snapshots) {
        if (snapshots == null || snapshots.size() < 2) {
            return List.of();
        }
        List<PanelSpec> panels = new ArrayList<>();
        panels.add(new PanelSpec("Human Population", "persons", List.of(
                extractSeries("Population", SERIES_PALETTE[0], false, snapshots, s -> (double) s.totalPopulation())
        )));
        panels.add(new PanelSpec("Gross World Product & Built Capital", "GWP / Capital", List.of(
                extractSeries("GDP", SERIES_PALETTE[0], false, snapshots, HistorySnapshot::gdpTotal),
                extractSeries("Built Capital", SERIES_PALETTE[2], true, snapshots, HistorySnapshot::totalWealth)
        )));
        panels.add(new PanelSpec("Primary Energy & Carbon Footprint", "MW / GtCO2", List.of(
                extractSeries("Energy (MW)", SERIES_PALETTE[3], false, snapshots, HistorySnapshot::energyCaptured),
                extractSeries("Carbon Footprint", SERIES_PALETTE[1], true, snapshots, HistorySnapshot::carbonFootprint)
        )));
        panels.add(new PanelSpec("Life Expectancy & Fertility", "years / TFR", List.of(
                extractSeries("Life Expectancy", SERIES_PALETTE[2], false, snapshots, HistorySnapshot::avgLifespan),
                extractSeries("Fertility Rate", SERIES_PALETTE[4], true, snapshots, HistorySnapshot::fertilityRate)
        )));
        panels.add(new PanelSpec("Inequality & Conflict / Collapse Risk", "index / %", List.of(
                extractSeries("Gini x100", SERIES_PALETTE[4], false, snapshots, s -> s.globalGini() * 100.0),
                extractSeries("Conflict (%)", SERIES_PALETTE[1], true, snapshots, HistorySnapshot::conflictLevel),
                extractSeries("Collapse Risk (%)", SERIES_PALETTE[3], true, snapshots, HistorySnapshot::collapseVulnerability)
        )));
        panels.add(new PanelSpec("Systemic Complexity & Collective Memory", "index / bits", List.of(
                extractSeries("Complexity", SERIES_PALETTE[5], false, snapshots, HistorySnapshot::systemComplexity),
                extractSeries("Collective Memory", SERIES_PALETTE[0], true, snapshots, HistorySnapshot::collectiveMemory)
        )));

        // Automatically include custom user-defined dynamic metrics if present in snapshots
        Map<String, List<TimePoint>> customSeries = new LinkedHashMap<>();
        for (HistorySnapshot snap : snapshots) {
            if (snap.dynamicMetrics() != null && !snap.dynamicMetrics().isEmpty()) {
                double t = snap.year() + (snap.month() / 12.0);
                for (Map.Entry<String, Double> e : snap.dynamicMetrics().entrySet()) {
                    if (e.getValue() != null && Double.isFinite(e.getValue())) {
                        customSeries.computeIfAbsent(e.getKey(), k -> new ArrayList<>())
                                .add(new TimePoint(t, e.getValue()));
                    }
                }
            }
        }
        int customCount = 0;
        for (Map.Entry<String, List<TimePoint>> e : customSeries.entrySet()) {
            if (e.getValue().size() >= 2 && customCount < 4) {
                String color = SERIES_PALETTE[customCount % SERIES_PALETTE.length];
                panels.add(new PanelSpec("Custom Telemetry: " + e.getKey(), "value",
                        List.of(new CurveSeries(e.getKey(), color, false, e.getValue()))));
                customCount++;
            }
        }
        return panels;
    }

    private static CurveSeries extractSeries(
            String label, String color, boolean dashed,
            List<HistorySnapshot> snapshots, ToDoubleFunction<HistorySnapshot> extractor) {
        List<TimePoint> pts = new ArrayList<>(snapshots.size());
        for (HistorySnapshot s : snapshots) {
            double t = s.year() + (s.month() / 12.0);
            double v = extractor.applyAsDouble(s);
            if (Double.isFinite(v)) {
                pts.add(new TimePoint(t, v));
            }
        }
        return new CurveSeries(label, color, dashed, pts);
    }

    private static PanelSpec buildComparativePanel(
            String title, String unit,
            SimulationRunRecord base, SimulationRunRecord target,
            ToDoubleFunction<SimulationRunRecord.MetricSnapshot> extractor,
            double divYear, String divLabel) {
        List<CurveSeries> series = new ArrayList<>(2);
        series.add(extractRunSeries("Baseline: " + safeText(base.getScenarioName()), SERIES_PALETTE[0], false, base, extractor));
        series.add(extractRunSeries("Target: " + safeText(target.getScenarioName()), SERIES_PALETTE[1], true, target, extractor));
        return new PanelSpec(title, unit, series, divYear, divLabel);
    }

    private static CurveSeries extractRunSeries(
            String label, String color, boolean dashed,
            SimulationRunRecord run, ToDoubleFunction<SimulationRunRecord.MetricSnapshot> extractor) {
        List<TimePoint> pts = new ArrayList<>();
        TreeMap<Integer, SimulationRunRecord.MetricSnapshot> hist = run.getTimeSeriesData();
        if (hist != null) {
            for (Map.Entry<Integer, SimulationRunRecord.MetricSnapshot> e : hist.entrySet()) {
                double v = extractor.applyAsDouble(e.getValue());
                if (Double.isFinite(v)) {
                    pts.add(new TimePoint(e.getKey(), v));
                }
            }
        }
        return new CurveSeries(label, color, dashed, pts);
    }

    private record Bounds(double minX, double maxX, double minY, double maxY) {
    }

    private static Bounds computeBounds(PanelSpec panel) {
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (CurveSeries s : panel.series()) {
            for (TimePoint p : s.points()) {
                if (p.timeYear() < minX) minX = p.timeYear();
                if (p.timeYear() > maxX) maxX = p.timeYear();
                if (p.value() < minY) minY = p.value();
                if (p.value() > maxY) maxY = p.value();
            }
        }
        if (!Double.isFinite(minX) || !Double.isFinite(minY)) {
            return new Bounds(0.0, 1.0, 0.0, 1.0);
        }
        if (Math.abs(maxX - minX) < 1e-9) {
            maxX = minX + 1.0;
        }
        if (Math.abs(maxY - minY) < 1e-9) {
            double pad = Math.max(1.0, Math.abs(minY) * 0.1);
            minY -= pad;
            maxY += pad;
        } else {
            double pad = (maxY - minY) * 0.08;
            minY = (minY >= 0.0 && minY - pad < 0.0) ? 0.0 : (minY - pad);
            maxY += pad;
        }
        return new Bounds(minX, maxX, minY, maxY);
    }

    private static void appendPanelSvg(StringBuilder sb, PanelSpec panel, int x, int y, int w, int h) {
        int padL = 62;
        int padR = 16;
        int padT = 34;
        int padB = 34;
        int plotX = x + padL;
        int plotY = y + padT;
        int plotW = w - padL - padR;
        int plotH = h - padT - padB;

        sb.append(String.format(Locale.ROOT,
                "  <rect x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\" rx=\"6\" fill=\"%s\" stroke=\"%s\" stroke-width=\"1\"/>\n",
                x, y, w, h, COLOR_PANEL_BG, COLOR_GRID));
        sb.append(String.format(Locale.ROOT,
                "  <text x=\"%d\" y=\"%d\" font-size=\"12\" font-weight=\"600\" fill=\"%s\">%s</text>\n",
                x + 12, y + 18, COLOR_TEXT, escapeXml(panel.title())));
        if (panel.yAxisUnit() != null && !panel.yAxisUnit().isBlank()) {
            sb.append(String.format(Locale.ROOT,
                    "  <text x=\"%d\" y=\"%d\" font-size=\"10\" fill=\"%s\" text-anchor=\"end\">%s</text>\n",
                    x + w - 12, y + 18, COLOR_SUBTEXT, escapeXml(panel.yAxisUnit())));
        }

        Bounds b = computeBounds(panel);

        // Horizontal gridlines & Y ticks
        int yTicks = 4;
        for (int t = 0; t <= yTicks; t++) {
            double frac = (double) t / yTicks;
            double gy = plotY + plotH - frac * plotH;
            double val = b.minY() + frac * (b.maxY() - b.minY());
            sb.append(String.format(Locale.ROOT,
                    "  <line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"%s\" stroke-width=\"1\"/>\n",
                    plotX, gy, plotX + plotW, gy, COLOR_GRID));
            sb.append(String.format(Locale.ROOT,
                    "  <text x=\"%d\" y=\"%.1f\" font-size=\"9.5\" fill=\"%s\" text-anchor=\"end\">%s</text>\n",
                    plotX - 6, gy + 3.5, COLOR_AXIS, escapeXml(formatCompact(val))));
        }

        // Vertical X ticks (start, mid, end)
        int xTicks = 4;
        for (int t = 0; t <= xTicks; t++) {
            double frac = (double) t / xTicks;
            double gx = plotX + frac * plotW;
            double yr = b.minX() + frac * (b.maxX() - b.minX());
            sb.append(String.format(Locale.ROOT,
                    "  <text x=\"%.1f\" y=\"%d\" font-size=\"9.5\" fill=\"%s\" text-anchor=\"middle\">%s</text>\n",
                    gx, plotY + plotH + 14, COLOR_AXIS, formatYear(yr)));
        }

        // Optional vertical divergence marker
        if (Double.isFinite(panel.verticalMarkerYear())
                && panel.verticalMarkerYear() >= b.minX()
                && panel.verticalMarkerYear() <= b.maxX()) {
            double mx = plotX + ((panel.verticalMarkerYear() - b.minX()) / (b.maxX() - b.minX())) * plotW;
            sb.append(String.format(Locale.ROOT,
                    "  <line x1=\"%.1f\" y1=\"%d\" x2=\"%.1f\" y2=\"%d\" stroke=\"#F59E0B\" stroke-width=\"1.5\" stroke-dasharray=\"4,3\"/>\n",
                    mx, plotY, mx, plotY + plotH));
            if (panel.verticalMarkerLabel() != null && !panel.verticalMarkerLabel().isBlank()) {
                sb.append(String.format(Locale.ROOT,
                        "  <text x=\"%.1f\" y=\"%d\" font-size=\"9\" font-weight=\"600\" fill=\"#B45309\">%s</text>\n",
                        Math.min(mx + 3.0, plotX + plotW - 45.0), plotY + 11, escapeXml(panel.verticalMarkerLabel())));
            }
        }

        // Plot polylines
        for (CurveSeries s : panel.series()) {
            if (s.points().size() < 2) continue;
            StringBuilder pts = new StringBuilder(s.points().size() * 14);
            for (TimePoint p : s.points()) {
                double sx = plotX + ((p.timeYear() - b.minX()) / (b.maxX() - b.minX())) * plotW;
                double sy = plotY + plotH - ((p.value() - b.minY()) / (b.maxY() - b.minY())) * plotH;
                pts.append(String.format(Locale.ROOT, "%.1f,%.1f ", sx, sy));
            }
            String dashAttr = s.dashed() ? " stroke-dasharray=\"5,3\"" : "";
            sb.append(String.format(Locale.ROOT,
                    "  <polyline fill=\"none\" stroke=\"%s\" stroke-width=\"2\"%s points=\"%s\"/>\n",
                    s.color(), dashAttr, pts.toString().trim()));
        }

        // Compact legend at bottom-left of panel
        int legendX = plotX;
        int legendY = y + h - 6;
        for (CurveSeries s : panel.series()) {
            sb.append(String.format(Locale.ROOT,
                    "  <rect x=\"%d\" y=\"%d\" width=\"10\" height=\"3\" fill=\"%s\"/>\n",
                    legendX, legendY - 5, s.color()));
            sb.append(String.format(Locale.ROOT,
                    "  <text x=\"%d\" y=\"%d\" font-size=\"9\" fill=\"%s\">%s</text>\n",
                    legendX + 13, legendY - 1, COLOR_SUBTEXT, escapeXml(truncate(s.label(), 22))));
            legendX += 115;
            if (legendX > x + w - 80) break;
        }
    }

    private static void drawPanelGraphics2D(Graphics2D g, PanelSpec panel, int x, int y, int w, int h) {
        int padL = 62;
        int padR = 16;
        int padT = 34;
        int padB = 34;
        int plotX = x + padL;
        int plotY = y + padT;
        int plotW = w - padL - padR;
        int plotH = h - padT - padB;

        g.setColor(Color.decode(COLOR_PANEL_BG));
        g.fillRoundRect(x, y, w, h, 8, 8);
        g.setColor(Color.decode(COLOR_GRID));
        g.drawRoundRect(x, y, w, h, 8, 8);

        g.setColor(Color.decode(COLOR_TEXT));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        g.drawString(panel.title(), x + 12, y + 18);

        Bounds b = computeBounds(panel);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        FontMetrics fm = g.getFontMetrics();

        for (int t = 0; t <= 4; t++) {
            double frac = t / 4.0;
            int gy = (int) Math.round(plotY + plotH - frac * plotH);
            double val = b.minY() + frac * (b.maxY() - b.minY());
            g.setColor(Color.decode(COLOR_GRID));
            g.drawLine(plotX, gy, plotX + plotW, gy);
            g.setColor(Color.decode(COLOR_AXIS));
            String lbl = formatCompact(val);
            g.drawString(lbl, plotX - 6 - fm.stringWidth(lbl), gy + 4);
        }

        for (int t = 0; t <= 4; t++) {
            double frac = t / 4.0;
            int gx = (int) Math.round(plotX + frac * plotW);
            String yr = formatYear(b.minX() + frac * (b.maxX() - b.minX()));
            g.setColor(Color.decode(COLOR_AXIS));
            g.drawString(yr, gx - fm.stringWidth(yr) / 2, plotY + plotH + 14);
        }

        for (CurveSeries s : panel.series()) {
            if (s.points().size() < 2) continue;
            g.setColor(Color.decode(s.color()));
            if (s.dashed()) {
                g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1.0f, new float[]{5f, 3f}, 0f));
            } else {
                g.setStroke(new BasicStroke(2.0f));
            }
            Path2D.Double path = new Path2D.Double();
            boolean first = true;
            for (TimePoint p : s.points()) {
                double sx = plotX + ((p.timeYear() - b.minX()) / (b.maxX() - b.minX())) * plotW;
                double sy = plotY + plotH - ((p.value() - b.minY()) / (b.maxY() - b.minY())) * plotH;
                if (first) {
                    path.moveTo(sx, sy);
                    first = false;
                } else {
                    path.lineTo(sx, sy);
                }
            }
            g.draw(path);
        }
        g.setStroke(new BasicStroke(1.0f));
    }

    private static String formatCompact(double v) {
        double abs = Math.abs(v);
        if (abs >= 1e9) return String.format(Locale.ROOT, "%.1fG", v / 1e9);
        if (abs >= 1e6) return String.format(Locale.ROOT, "%.1fM", v / 1e6);
        if (abs >= 1e3) return String.format(Locale.ROOT, "%.1fk", v / 1e3);
        if (abs >= 10.0) return String.format(Locale.ROOT, "%.1f", v);
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String formatYear(double yr) {
        long rounded = Math.round(yr);
        if (rounded < 0) return Math.abs(rounded) + " BCE";
        return rounded + " CE";
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : (s.substring(0, maxLen - 1) + "...");
    }

    private static String safeText(String s) {
        return s != null ? s : "Unknown";
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static void ensureParentDir(File file) throws IOException {
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) {
            Files.createDirectories(parent.toPath());
        }
    }
}
