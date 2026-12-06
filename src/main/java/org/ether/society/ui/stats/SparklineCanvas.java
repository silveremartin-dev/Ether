/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.stats;

import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;

/**
 * Minimalist financial sparkline chart canvas (70x20 px) showing recent trend.
 *
 * <p>Extracted from {@link org.ether.society.ui.StatsPanel} to satisfy the Single Responsibility Principle (SRP).
 * Renders a compact 24-point historical micro-trend line with color coded momentum:
 * green for upward slope, red for downward slope, and cyan for homeostatic stability.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SparklineCanvas extends Canvas {

    private final double[] history = new double[24];
    private int count = 0;
    private int head = 0;

    /**
     * Initializes sparkline canvas with standard 70x20 dimensions.
     */
    public SparklineCanvas() {
        super(70, 20);
        drawEmpty();
    }

    /**
     * Appends a new sample to the circular history buffer and triggers redraw.
     *
     * @param val metric value sample
     */
    public void addValue(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) return;
        history[head] = val;
        head = (head + 1) % history.length;
        if (count < history.length) count++;
        redraw();
    }

    private static final Color EMPTY_LINE_COLOR = Color.rgb(100, 116, 139, 0.4);

    private void drawEmpty() {
        var gc = getGraphicsContext2D();
        gc.clearRect(0, 0, getWidth(), getHeight());
        gc.setStroke(EMPTY_LINE_COLOR);
        gc.setLineWidth(1.0);
        gc.strokeLine(2, getHeight() / 2, getWidth() - 2, getHeight() / 2);
    }

    private void redraw() {
        var gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        gc.clearRect(0, 0, w, h);

        if (count < 2) {
            drawEmpty();
            return;
        }

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;

        if (orderedBuf.length < count) {
            orderedBuf = new double[count];
            xBuf = new double[count + 2];
            yBuf = new double[count + 2];
        }
        for (int i = 0; i < count; i++) {
            int idx = (head - count + i + history.length) % history.length;
            orderedBuf[i] = history[idx];
            if (orderedBuf[i] < min) min = orderedBuf[i];
            if (orderedBuf[i] > max) max = orderedBuf[i];
        }

        double range = max - min;
        if (range <= 0.00001) {
            gc.setStroke(FLAT_STROKE);
            gc.setLineWidth(1.5);
            gc.strokeLine(2, h / 2, w - 2, h / 2);
            return;
        }

        double firstVal = orderedBuf[0];
        double lastVal = orderedBuf[count - 1];
        Color lineColor;
        Color fillColor;
        if (lastVal > firstVal * 1.002) {
            lineColor = UP_LINE;
            fillColor = UP_FILL;
        } else if (lastVal < firstVal * 0.998) {
            lineColor = DOWN_LINE;
            fillColor = DOWN_FILL;
        } else {
            lineColor = STABLE_LINE;
            fillColor = STABLE_FILL;
        }

        double padY = 3.0;
        double usableH = h - (padY * 2);
        double stepX = (w - 6.0) / (count - 1);

        for (int i = 0; i < count; i++) {
            xBuf[i] = 3.0 + i * stepX;
            double norm = (orderedBuf[i] - min) / range;
            yBuf[i] = h - padY - (norm * usableH);
        }

        xBuf[count] = xBuf[count - 1];
        yBuf[count] = h;
        xBuf[count + 1] = xBuf[0];
        yBuf[count + 1] = h;

        gc.setFill(fillColor);
        gc.fillPolygon(xBuf, yBuf, count + 2);

        gc.setStroke(lineColor);
        gc.setLineWidth(1.5);
        gc.strokePolyline(xBuf, yBuf, count);

        gc.setFill(lineColor);
        double lastX = xBuf[count - 1];
        double lastY = yBuf[count - 1];
        gc.fillOval(lastX - 2.0, lastY - 2.0, 4.0, 4.0);
    }

    private static final Color FLAT_STROKE = Color.rgb(148, 163, 184, 0.8);
    private static final Color UP_LINE = Color.rgb(34, 197, 94);
    private static final Color UP_FILL = Color.rgb(34, 197, 94, 0.15);
    private static final Color DOWN_LINE = Color.rgb(239, 68, 68);
    private static final Color DOWN_FILL = Color.rgb(239, 68, 68, 0.15);
    private static final Color STABLE_LINE = Color.rgb(56, 189, 248);
    private static final Color STABLE_FILL = Color.rgb(56, 189, 248, 0.12);
    private double[] orderedBuf = new double[0];
    private double[] xBuf = new double[0];
    private double[] yBuf = new double[0];
}
