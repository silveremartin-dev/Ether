/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import com.uber.h3core.util.LatLng;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.h3.H3Service;
import org.ether.society.i18n.I18n;
import org.ether.society.ui.DisplayMode;
import org.ether.society.ui.ViewMode;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Renders vector GIS overlays, topographic contours, directional flux vector fields,
 * mineral/aquifer resource badges, coordinate HUD badges, and analytical distribution legends.
 *
 * <p>Extracted from {@code H3MapCanvas} to fulfill SRP and decouple spatial vector geometries
 * from raw raster canvas pixel pipelines.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class H3VectorLayerRenderer {

    /**
     * 3D projected coordinate structure containing screen coordinates and depth factor.
     */
    public static class ProjectedPoint {
        public double screenX, screenY, z;

        public ProjectedPoint() {}

        public ProjectedPoint(double screenX, double screenY, double z) {
            this.screenX = screenX;
            this.screenY = screenY;
            this.z = z;
        }
    }

    private static final Color RESOURCE_GOLD_COLOR = Color.rgb(234, 179, 8, 0.85);
    private static final Color RESOURCE_METAL_COLOR = Color.rgb(148, 163, 184, 0.85);
    private static final Color RESOURCE_AQUIFER_COLOR = Color.rgb(6, 182, 212, 0.80);
    private static final Color RESOURCE_CAPITAL_COLOR = Color.rgb(168, 85, 247, 0.80);
    private static final Color HUD_BG = Color.rgb(15, 23, 42, 0.8), HUD_BORDER = Color.rgb(56, 189, 248, 0.4), HUD_TEXT = Color.rgb(226, 232, 240);
    private static final Color CONTOUR_STROKE = Color.rgb(56, 189, 248, 0.75);
    private static final Color FLOW_STROKE = Color.rgb(251, 146, 60, 0.85), FLOW_FILL = Color.rgb(251, 146, 60, 0.90);
    private static final Color LEGEND_BG = Color.rgb(15, 23, 42, 0.94), LEGEND_BORDER = Color.rgb(56, 189, 248, 0.50);
    private static final Color LEGEND_CYAN = Color.rgb(56, 189, 248), LEGEND_HISTO = Color.rgb(56, 189, 248, 0.45);
    private static final Color LEGEND_AMBER = Color.rgb(245, 158, 11), LEGEND_SLATE = Color.rgb(148, 163, 184), LEGEND_RED = Color.rgb(248, 113, 113);
    private static final Color LEGEND_BAR_STROKE = Color.rgb(255, 255, 255, 0.4);
    private static final Font FONT_CONSOLAS_11 = Font.font("Consolas", 11);
    private static final Font FONT_LEGEND_TITLE = Font.font("Segoe UI", FontWeight.BOLD, 11);
    private static final Font FONT_LEGEND_STATS = Font.font("Segoe UI", FontWeight.BOLD, 9.5);
    private static final LinearGradient LEGEND_SPECTRUM_GRAD = new LinearGradient(
            0.0, 0.0, 1.0, 0.0, true, CycleMethod.NO_CYCLE,
            new Stop(0.0, Color.rgb(30, 58, 138)), new Stop(0.25, Color.rgb(6, 182, 212)),
            new Stop(0.50, Color.rgb(34, 197, 94)), new Stop(0.75, Color.rgb(234, 179, 8)),
            new Stop(1.0, Color.rgb(239, 68, 68)));

    private final double[] markerXPoints = new double[4], markerYPoints = new double[4];
    private final double[] triX = new double[3], triY = new double[3];
    private final ProjectedPoint scratchPoint = new ProjectedPoint(), scratchPoint2 = new ProjectedPoint();
    private double[] legendValuesBuf = new double[0];

    /**
     * Projects spherical coordinates \((lat, lng, elevation)\) to 2D orthographic screen space
     * using precomputed camera rotation trigonometry.
     */
    public static boolean project3DInto(double lat, double lng, double elevation,
                                        double cosR, double sinR, double cosT, double sinT,
                                        double radius, double cx, double cy,
                                        double verticalExaggeration, ProjectedPoint out) {
        double latRad = Math.toRadians(lat);
        double lngRad = Math.toRadians(lng);
        double cosLat = Math.cos(latRad);
        double x = cosLat * Math.sin(lngRad);
        double y = Math.sin(latRad);
        double z = cosLat * Math.cos(lngRad);
        double xr = x * cosR + z * sinR;
        double zr = -x * sinR + z * cosR;
        double yrt = y * cosT - zr * sinT;
        double zrt = y * sinT + zr * cosT;
        if (zrt <= 0.02) return false;
        double r = radius * (1.0 + (elevation / 6371000.0) * verticalExaggeration);
        out.screenX = cx + xr * r;
        out.screenY = cy - yrt * r;
        out.z = zrt;
        return true;
    }

    /**
     * Projects spherical coordinates \((lat, lng, elevation)\) to 2D orthographic screen space.
     */
    public static ProjectedPoint project3D(double lat, double lng, double elevation,
                                          double radRotationY, double radTilt,
                                          double radius, double cx, double cy,
                                          double verticalExaggeration) {
        ProjectedPoint p = new ProjectedPoint();
        return project3DInto(lat, lng, elevation,
                Math.cos(radRotationY), Math.sin(radRotationY), Math.cos(radTilt), Math.sin(radTilt),
                radius, cx, cy, verticalExaggeration, p) ? p : null;
    }

    /**
     * Draws subtle coordinate overlay badge (Center Lat/Lng, Bounds, Zoom) on canvas.
     */
    public void drawCoordinateOverlay(GraphicsContext gc, double minLat, double maxLat,
                                      double minLng, double maxLng, double scale,
                                      double offsetX, double offsetY, double centerLat,
                                      double centerLng, double zoomFactor,
                                      double canvasWidth, double canvasHeight) {
        double viewTopLat = maxLat - (0 - offsetY) / scale;
        double viewBottomLat = maxLat - (canvasHeight - offsetY) / scale;
        double viewLeftLng = minLng + (0 - offsetX) / scale;
        double viewRightLng = minLng + (canvasWidth - offsetX) / scale;

        double cTopLat = Math.min(90.0, Math.max(-90.0, viewTopLat));
        double cBotLat = Math.min(90.0, Math.max(-90.0, viewBottomLat));
        double cLeftLng = Math.min(180.0, Math.max(-180.0, viewLeftLng));
        double cRightLng = Math.min(180.0, Math.max(-180.0, viewRightLng));

        String coordsText = String.format(
            " Center: %.2f°N, %.2f°E | Bounds: [%.2f°N, %.2f°E] → [%.2f°N, %.2f°E] | Zoom: %.1fx",
            centerLat, centerLng, cTopLat, cLeftLng, cBotLat, cRightLng, zoomFactor
        );

        gc.setFont(FONT_CONSOLAS_11);
        gc.setFill(HUD_BG);
        gc.fillRoundRect(12, 12, 540, 24, 8, 8);
        gc.setStroke(HUD_BORDER);
        gc.setLineWidth(1);
        gc.strokeRoundRect(12, 12, 540, 24, 8, 8);
        gc.setFill(HUD_TEXT);
        gc.fillText(coordsText, 20, 28);
    }

    private List<double[]> cachedContourSegments = null;
    private double cachedContourStep = -1.0;
    private List<H3Cell> cachedContourCellsRef = null;
    private double cachedMaxElev = 0.0;
    private List<H3Cell> cachedMaxElevCellsRef = null;

    /**
     * Draws hypsometric contour line isolines across adjacent hexagonal boundaries, caching H3 edge
     * geometry across frames for static elevation fields to avoid per-frame JNI overhead during pan/zoom.
     */
    public void drawContours(GraphicsContext gc, boolean showContours, List<H3Cell> cells,
                             Map<Long, H3Cell> cellMap, H3Service h3Service, ViewMode viewMode,
                             double zoomFactor, double minLat, double maxLat, double minLng,
                             double scale, double offsetX, double offsetY,
                             double canvasWidth, double canvasHeight,
                             double centerLat, double centerLng, double verticalExaggeration) {
        if (!showContours || cells == null || cellMap == null || h3Service == null) return;

        gc.setStroke(CONTOUR_STROKE);
        gc.setLineWidth(Math.max(1.0, 1.2 * Math.sqrt(Math.max(0.5, zoomFactor))));

        if (cachedMaxElevCellsRef != cells) {
            double maxE = 0.0;
            for (H3Cell c : cells) {
                if (c != null && c.getElevation() != null && c.getElevation() > maxE) maxE = c.getElevation();
            }
            cachedMaxElev = maxE;
            cachedMaxElevCellsRef = cells;
        }
        double maxElev = cachedMaxElev;
        double adaptiveZoomScale = Math.max(0.5, zoomFactor);
        double step = (maxElev > 100) ? Math.min(1000.0, (maxElev / 6.0) / adaptiveZoomScale) : (50.0 / adaptiveZoomScale);
        if (step < 20) step = 20;
        double quantizedStep = Math.round(step / 10.0) * 10.0;

        if (cachedContourSegments == null || cachedContourCellsRef != cells
                || Math.abs(cachedContourStep - quantizedStep) > 1e-3) {
            List<double[]> built = new java.util.ArrayList<>();
            for (H3Cell cell : cells) {
                if (cell == null || cell.getH3Index() == null) continue;
                double elev = cell.getElevation() != null ? cell.getElevation() : 0;
                int level = (int) (elev / quantizedStep);
                try {
                    List<Long> neighbors = h3Service.getNeighbors(cell.getH3Index());
                    for (Long nIdx : neighbors) {
                        H3Cell neighbor = cellMap.get(nIdx);
                        if (neighbor == null) continue;
                        double nElev = neighbor.getElevation() != null ? neighbor.getElevation() : 0;
                        if (elev <= 0 && nElev <= 0) continue;
                        if (level > (int) (nElev / quantizedStep)) {
                            long edge = h3Service.getDirectedEdge(cell.getH3Index(), nIdx);
                            List<LatLng> boundary = h3Service.getEdgeBoundary(edge);
                            if (boundary != null && boundary.size() >= 2) {
                                LatLng p1 = boundary.get(0);
                                LatLng p2 = boundary.get(1);
                                if (Math.abs(p1.lng - p2.lng) <= 180.0) {
                                    built.add(new double[] { p1.lat, p1.lng, p2.lat, p2.lng, level * quantizedStep });
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                    org.slf4j.LoggerFactory.getLogger(H3VectorLayerRenderer.class).debug("Non-fatal condition in H3VectorLayerRenderer: {}", ignored.getMessage());
                }
            }
            cachedContourSegments = built;
            cachedContourStep = quantizedStep;
            cachedContourCellsRef = cells;
        }

        if (viewMode == ViewMode.VIEW_2D) {
            for (double[] seg : cachedContourSegments) {
                double x1 = (seg[1] - minLng) * scale + offsetX;
                double y1 = (maxLat - seg[0]) * scale + offsetY;
                double x2 = (seg[3] - minLng) * scale + offsetX;
                double y2 = (maxLat - seg[2]) * scale + offsetY;
                gc.strokeLine(x1, y1, x2, y2);
            }
        } else if (viewMode == ViewMode.VIEW_3D) {
            double radius = Math.min(canvasWidth, canvasHeight) * 0.45 * zoomFactor;
            double cx = canvasWidth / 2, cy = canvasHeight / 2;
            double radRotY = Math.toRadians(-centerLng), radTilt = Math.toRadians(centerLat);
            double cosR = Math.cos(radRotY), sinR = Math.sin(radRotY), cosT = Math.cos(radTilt), sinT = Math.sin(radTilt);
            for (double[] seg : cachedContourSegments) {
                if (project3DInto(seg[0], seg[1], seg[4], cosR, sinR, cosT, sinT, radius, cx, cy, verticalExaggeration, scratchPoint)
                        && project3DInto(seg[2], seg[3], seg[4], cosR, sinR, cosT, sinT, radius, cx, cy, verticalExaggeration, scratchPoint2)) {
                    gc.strokeLine(scratchPoint.screenX, scratchPoint.screenY, scratchPoint2.screenX, scratchPoint2.screenY);
                }
            }
        }
    }

    /**
     * Draws directional vector field lines for demographic, trade, or cultural fluxes.
     */
    public void drawFlowVectors(GraphicsContext gc, boolean showFlowVectors, List<H3Cell> cells,
                                Map<Long, H3Cell> cellMap, H3Service h3Service, ViewMode viewMode,
                                double zoomFactor, double minLng, double maxLat,
                                double scale, double offsetX, double offsetY,
                                double canvasWidth, double canvasHeight,
                                double centerLat, double centerLng) {
        if (!showFlowVectors || cells == null || cellMap == null || zoomFactor < 0.3) return;

        gc.setLineWidth(1.5);
        gc.setStroke(FLOW_STROKE);
        gc.setFill(FLOW_FILL);

        double arrowLength = Math.max(8.0, 14.0 * zoomFactor);
        double radius = Math.min(canvasWidth, canvasHeight) * 0.45 * zoomFactor;
        double screenCx = canvasWidth / 2.0, screenCy = canvasHeight / 2.0;
        double radRotY = Math.toRadians(-centerLng), radTilt = Math.toRadians(centerLat);
        double cosR = Math.cos(radRotY), sinR = Math.sin(radRotY), cosT = Math.cos(radTilt), sinT = Math.sin(radTilt);

        if (cachedFlowCellsRef != cells || cachedFlowNeighbors == null || cachedFlowNeighbors.length != cells.size()) {
            int nCells = cells.size();
            cachedFlowNeighbors = new H3Cell[nCells][];
            for (int ci = 0; ci < nCells; ci++) {
                H3Cell c = cells.get(ci);
                if (c == null || c.getH3Index() == null || h3Service == null || cellMap == null) continue;
                List<Long> nbs = h3Service.getNeighbors(c.getH3Index());
                if (nbs == null || nbs.isEmpty()) continue;
                H3Cell[] arr = new H3Cell[nbs.size()];
                int cnt = 0;
                for (Long nIdx : nbs) { H3Cell nb = cellMap.get(nIdx); if (nb != null) arr[cnt++] = nb; }
                if (cnt > 0) cachedFlowNeighbors[ci] = cnt == arr.length ? arr : Arrays.copyOf(arr, cnt);
            }
            cachedFlowCellsRef = cells;
        }
        int cellSize = cells.size();
        for (int ci = 0; ci < cellSize; ci++) {
            H3Cell cell = cells.get(ci);
            if (cell == null || cell.getH3Index() == null) continue;
            double flux = cell.getFluxPressure();
            if (flux <= 0.001) continue;

            double cellLat = cell.getLatitudeOr(0.0), cellLng = cell.getLongitudeOr(0.0);
            double screenX, screenY;
            if (viewMode == ViewMode.VIEW_2D) {
                screenX = (cellLng - minLng) * scale + offsetX;
                screenY = (maxLat - cellLat) * scale + offsetY;
                if (screenX < -20 || screenX > canvasWidth + 20 || screenY < -20 || screenY > canvasHeight + 20) continue;
            } else if (viewMode == ViewMode.VIEW_3D) {
                if (!project3DInto(cellLat, cellLng, cell.getElevationOr(0.0), cosR, sinR, cosT, sinT, radius, screenCx, screenCy, 25.0, scratchPoint)) continue;
                screenX = scratchPoint.screenX; screenY = scratchPoint.screenY;
            } else continue;

            H3Cell[] neighbors = cachedFlowNeighbors[ci];
            if (neighbors == null) continue;
            double maxNeighborFlux = flux;
            H3Cell targetNeighbor = null;
            for (H3Cell neighbor : neighbors) {
                if (neighbor.getFluxPressure() > maxNeighborFlux) { maxNeighborFlux = neighbor.getFluxPressure(); targetNeighbor = neighbor; }
            }
            double angle = targetNeighbor != null
                    ? Math.atan2(-(targetNeighbor.getLatitudeOr(0.0) - cellLat), targetNeighbor.getLongitudeOr(0.0) - cellLng)
                    : Math.toRadians((cell.getH3Index() % 360));
            double endX = screenX + arrowLength * Math.cos(angle), endY = screenY + arrowLength * Math.sin(angle);
            gc.strokeLine(screenX, screenY, endX, endY);
            if (viewMode == ViewMode.VIEW_2D) {
                double headLen = arrowLength * 0.35;
                gc.strokeLine(endX, endY, endX + headLen * Math.cos(angle + ARROW_HEAD_ANGLE), endY + headLen * Math.sin(angle + ARROW_HEAD_ANGLE));
                gc.strokeLine(endX, endY, endX + headLen * Math.cos(angle - ARROW_HEAD_ANGLE), endY + headLen * Math.sin(angle - ARROW_HEAD_ANGLE));
            }
        }
    }
    private static final double ARROW_HEAD_ANGLE = Math.toRadians(150.0);
    private List<H3Cell> cachedFlowCellsRef; private H3Cell[][] cachedFlowNeighbors;
    private String cachedMinStr = "Min: 0.0", cachedAvgStr = "Avg: 0.0", cachedMedStr = "Med: 0.0", cachedMaxStr = "Max: 1.0";

    /**
     * Draws mineral, precious metal, and deep aquifer geological badges.
     */
    public void drawResourceOverlay(GraphicsContext gc, boolean showResourceOverlay, List<H3Cell> cells,
                                    WorldBuffer worldBuffer, Map<Long, Integer> h3ToBufferIndexMap,
                                    ViewMode viewMode, double zoomFactor, double minLng, double maxLat,
                                    double scale, double offsetX, double offsetY,
                                    double canvasWidth, double canvasHeight,
                                    double centerLat, double centerLng) {
        if (!showResourceOverlay || cells == null) return;

        double markerSize = Math.max(3.0, 6.0 * zoomFactor);
        double radius3d = Math.min(canvasWidth, canvasHeight) * 0.45 * zoomFactor;
        double screenCx3d = canvasWidth / 2.0;
        double screenCy3d = canvasHeight / 2.0;
        double radRotY3d = Math.toRadians(-centerLng);
        double radTilt3d = Math.toRadians(centerLat);
        double cosR3d = Math.cos(radRotY3d), sinR3d = Math.sin(radRotY3d);
        double cosT3d = Math.cos(radTilt3d), sinT3d = Math.sin(radTilt3d);

        for (int i = 0; i < cells.size(); i++) {
            H3Cell cell = cells.get(i);
            if (cell == null) continue;
            double metal = cell.getResourceMetal() != null ? cell.getResourceMetal() : 0;
            double precious = cell.getResourcePreciousMetal() != null ? cell.getResourcePreciousMetal() : 0;
            double capital = cell.getResourceCapital() != null ? cell.getResourceCapital() : 0;
            double aquifer = cell.getFreshwaterAquifer() != null ? cell.getFreshwaterAquifer() : 0;

            if (worldBuffer != null && h3ToBufferIndexMap != null && !h3ToBufferIndexMap.isEmpty()) {
                Integer idx = h3ToBufferIndexMap.get(cell.getH3Index());
                if (idx != null && idx >= 0 && idx < worldBuffer.getCapacity()) {
                    if (worldBuffer.getWaterResource() != null) aquifer = Math.max(aquifer, worldBuffer.getWaterResource()[idx]);
                }
            }

            if (metal <= 5.0 && precious <= 0.0 && capital <= 5.0 && aquifer <= 10.0) continue;

            double cx = 0, cy = 0;
            boolean visible = false;
            double lat = cell.getLatitude() != null ? cell.getLatitude() : 0.0;
            double lng = cell.getLongitude() != null ? cell.getLongitude() : 0.0;

            if (viewMode == ViewMode.VIEW_2D) {
                cx = (lng - minLng) * scale + offsetX;
                cy = (maxLat - lat) * scale + offsetY;
                if (cx >= -20 && cx <= canvasWidth + 20 && cy >= -20 && cy <= canvasHeight + 20) {
                    visible = true;
                }
            } else if (viewMode == ViewMode.VIEW_3D) {
                if (project3DInto(lat, lng, cell.getElevation() != null ? cell.getElevation() : 0,
                        cosR3d, sinR3d, cosT3d, sinT3d, radius3d, screenCx3d, screenCy3d, 25.0, scratchPoint)) {
                    cx = scratchPoint.screenX;
                    cy = scratchPoint.screenY;
                    visible = true;
                }
            }

            if (!visible) continue;

            if (precious > 0 || metal > 10.0) {
                gc.setFill(precious > 0 ? RESOURCE_GOLD_COLOR : RESOURCE_METAL_COLOR);
                markerXPoints[0] = cx; markerXPoints[1] = cx + markerSize; markerXPoints[2] = cx; markerXPoints[3] = cx - markerSize;
                markerYPoints[0] = cy - markerSize; markerYPoints[1] = cy; markerYPoints[2] = cy + markerSize; markerYPoints[3] = cy;
                gc.fillPolygon(markerXPoints, markerYPoints, 4);
            } else if (aquifer > 30.0) {
                gc.setFill(RESOURCE_AQUIFER_COLOR);
                gc.fillOval(cx - markerSize * 0.7, cy - markerSize * 0.7, markerSize * 1.4, markerSize * 1.4);
            } else if (capital > 10.0) {
                gc.setFill(RESOURCE_CAPITAL_COLOR);
                gc.fillRect(cx - markerSize * 0.6, cy - markerSize * 0.6, markerSize * 1.2, markerSize * 1.2);
            }
        }
    }

    private long lastLegendCalcNanos = 0L;
    private DisplayMode cachedLegendMode = null;
    private int cachedLegendCellCount = -1;
    private double cachedMinVal = 0.0, cachedMaxVal = 1.0, cachedMeanVal = 0.0, cachedMedianVal = 0.0;
    private int[] cachedBinCounts = new int[20];
    private int cachedMaxBinCount = 1;

    /**
     * Draws statistical distribution histogram and continuous color spectrum legend badge.
     */
    public void drawLegendOverlay(GraphicsContext gc, List<H3Cell> cells,
                                  DisplayMode primaryMode, H3CellColorResolver colorResolver,
                                  double canvasWidth, double canvasHeight) {
        if (cells == null || cells.isEmpty() || primaryMode == null || colorResolver == null) return;

        double legendWidth = 320.0;
        double legendHeight = 112.0;
        double marginRight = 30.0;
        double marginBottom = 35.0;
        double lx = Math.max(10.0, canvasWidth - legendWidth - marginRight);
        double ly = Math.max(10.0, canvasHeight - legendHeight - marginBottom);

        gc.setFill(LEGEND_BG);
        gc.fillRoundRect(lx, ly, legendWidth, legendHeight, 10, 10);
        gc.setStroke(LEGEND_BORDER);
        gc.setLineWidth(1.4);
        gc.strokeRoundRect(lx, ly, legendWidth, legendHeight, 10, 10);

        gc.setFill(LEGEND_CYAN);
        gc.setFont(FONT_LEGEND_TITLE);
        gc.fillText(I18n.getOrDefault("sim.legend.title", "LEGEND — ") + primaryMode.getDisplayName().toUpperCase(), lx + 12, ly + 18);

        long nowNanos = System.nanoTime();
        int cellCount = cells.size();
        if (cachedLegendMode != primaryMode || cachedLegendCellCount != cellCount
                || (nowNanos - lastLegendCalcNanos) > 250_000_000L) {
            double minVal = Double.MAX_VALUE, maxVal = -Double.MAX_VALUE, sum = 0.0;
            if (legendValuesBuf.length < cellCount) legendValuesBuf = new double[cellCount];
            double[] values = legendValuesBuf;
            for (int i = 0; i < cellCount; i++) {
                double v = colorResolver.getCellDisplayValue(cells.get(i), primaryMode, primaryMode);
                values[i] = v;
                if (v < minVal) minVal = v;
                if (v > maxVal) maxVal = v;
                sum += v;
            }
            cachedMinVal = (minVal == Double.MAX_VALUE) ? 0.0 : minVal;
            cachedMaxVal = (maxVal == -Double.MAX_VALUE) ? 1.0 : maxVal;
            cachedMeanVal = sum / cellCount;
            Arrays.sort(values, 0, cellCount);
            cachedMedianVal = (cellCount % 2 == 0)
                    ? (values[cellCount / 2 - 1] + values[cellCount / 2]) / 2.0 : values[cellCount / 2];
            double rng = Math.max(1e-6, cachedMaxVal - cachedMinVal);
            Arrays.fill(cachedBinCounts, 0);
            int maxBin = 1;
            for (int i = 0; i < cellCount; i++) {
                int binIdx = (int) Math.clamp(((values[i] - cachedMinVal) / rng) * cachedBinCounts.length, 0, cachedBinCounts.length - 1);
                if (++cachedBinCounts[binIdx] > maxBin) maxBin = cachedBinCounts[binIdx];
            }
            cachedMaxBinCount = maxBin;
            cachedLegendMode = primaryMode; cachedLegendCellCount = cellCount;
            cachedMinStr = String.format("Min: %.1f", cachedMinVal); cachedAvgStr = String.format("Avg: %.1f", cachedMeanVal);
            cachedMedStr = String.format("Med: %.1f", cachedMedianVal); cachedMaxStr = String.format("Max: %.1f", cachedMaxVal);
            lastLegendCalcNanos = nowNanos;
        }
        double minVal = cachedMinVal, maxVal = cachedMaxVal, meanVal = cachedMeanVal, medianVal = cachedMedianVal;
        double range = Math.max(1e-6, maxVal - minVal);
        double barX = lx + 12, barWidth = legendWidth - 24;
        int numBins = cachedBinCounts.length, maxBinCount = cachedMaxBinCount;
        double histoY = ly + 46, histoMaxH = 18.0, binW = barWidth / numBins;

        gc.setFill(LEGEND_HISTO);
        for (int b = 0; b < numBins; b++) {
            if (cachedBinCounts[b] == 0) continue;
            double bh = ((double) cachedBinCounts[b] / maxBinCount) * histoMaxH;
            gc.fillRect(barX + b * binW, histoY - bh, binW - 0.8, bh);
        }

        double barY = ly + 48, barHeight = 14;
        gc.setFill(LEGEND_SPECTRUM_GRAD);
        gc.fillRoundRect(barX, barY, barWidth, barHeight, 4, 4);
        gc.setStroke(LEGEND_BAR_STROKE);
        gc.strokeRoundRect(barX, barY, barWidth, barHeight, 4, 4);

        double meanX = barX + Math.clamp((meanVal - minVal) / range, 0.0, 1.0) * barWidth;
        triX[0] = meanX - 4; triX[1] = meanX + 4; triX[2] = meanX;
        triY[0] = barY - 5; triY[1] = barY - 5; triY[2] = barY;
        gc.setFill(LEGEND_CYAN);
        gc.fillPolygon(triX, triY, 3);

        double medX = barX + Math.clamp((medianVal - minVal) / range, 0.0, 1.0) * barWidth;
        triX[0] = medX - 4; triX[1] = medX + 4; triX[2] = medX;
        triY[0] = barY + barHeight + 5; triY[1] = barY + barHeight + 5; triY[2] = barY + barHeight;
        gc.setFill(LEGEND_AMBER);
        gc.fillPolygon(triX, triY, 3);

        gc.setFont(FONT_LEGEND_STATS);
        gc.setFill(LEGEND_SLATE); gc.fillText(cachedMinStr, barX, ly + 88);
        gc.setFill(LEGEND_CYAN); gc.fillText(cachedAvgStr, barX + barWidth * 0.28, ly + 88);
        gc.setFill(LEGEND_AMBER); gc.fillText(cachedMedStr, barX + barWidth * 0.54, ly + 88);
        gc.setFill(LEGEND_RED); gc.fillText(cachedMaxStr, barX + barWidth - (cachedMaxStr.length() * 5.8), ly + 88);
    }
}

