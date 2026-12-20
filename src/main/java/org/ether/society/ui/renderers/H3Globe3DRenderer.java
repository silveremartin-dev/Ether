/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.renderers;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import org.ether.society.database.H3Cell;

import java.util.Arrays;
import java.util.List;

/**
 * 3D Orthographic Globe Renderer and continuous spherical texture projector.
 *
 * <p>Extracted from {@code H3MapCanvas} to fulfill SRP and decouple 3D spherical trigonometry,
 * depth buffer sorting, atmosphere scattering shaders, and planetary limb shadows
 * from the main canvas coordinator.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class H3Globe3DRenderer {

    private static final Color ATMO_GLOW_INNER = Color.rgb(56, 189, 248, 0.40);
    private static final Color ATMO_GLOW_MID = Color.rgb(14, 165, 233, 0.22);
    private static final Color ATMO_GLOW_OUTER = Color.rgb(56, 189, 248, 0.08);
    private static final Color HEX_GRID_STROKE = Color.rgb(15, 23, 42, 0.35);
    private static final Color[] BORDER_STROKE_LUT = new Color[16];
    static {
        for (int i = 0; i < 16; i++) {
            BORDER_STROKE_LUT[i] = Color.rgb(0, 0, 0, 0.04 + (i / 15.0) * 0.16);
        }
    }

    private static final double[] HEX_COS = new double[6];
    private static final double[] HEX_SIN = new double[6];
    static {
        for (int k = 0; k < 6; k++) {
            double a = (Math.PI / 3.0) * k - (Math.PI / 6.0);
            HEX_COS[k] = Math.cos(a);
            HEX_SIN[k] = Math.sin(a);
        }
    }

    private double[][] polyPxBuf = new double[0][6];
    private double[][] polyPyBuf = new double[0][6];
    private Color[] polyColorBuf = new Color[0];
    private boolean[] polyBorderBuf = new boolean[0];
    private long[] polySortKeys = new long[0];
    private final double[] strokePx = new double[6];
    private final double[] strokePy = new double[6];

    private double cachedGradCx = Double.NaN, cachedGradCy = Double.NaN, cachedGradR = Double.NaN;
    private RadialGradient cachedOceanGrad, cachedLimbGrad;

    private WritableImage cachedSmoothImage;
    private boolean smoothImageDirty = true;
    private long smoothImageVersion = 0L;
    private long cachedSrcVersion = -1L;

    private List<H3Cell> cachedGeomCellsRef;
    private int cachedGeomCount = -1;
    private double[] cachedUnitNx = new double[0];
    private double[] cachedUnitNy = new double[0];
    private double[] cachedUnitNz = new double[0];

    private void ensureUnitSphereGeometry(List<H3Cell> cells, int cellCount) {
        if (cachedGeomCellsRef == cells && cachedGeomCount == cellCount) {
            return;
        }
        if (cachedUnitNx.length < cellCount) {
            cachedUnitNx = new double[cellCount];
            cachedUnitNy = new double[cellCount];
            cachedUnitNz = new double[cellCount];
        }
        for (int i = 0; i < cellCount; i++) {
            H3Cell c = cells.get(i);
            double latRad = Math.toRadians(c.getLatitudeOr(0.0));
            double lngRad = Math.toRadians(c.getLongitudeOr(0.0));
            double cosLat = Math.cos(latRad);
            cachedUnitNx[i] = cosLat * Math.sin(lngRad);
            cachedUnitNy[i] = Math.sin(latRad);
            cachedUnitNz[i] = cosLat * Math.cos(lngRad);
        }
        cachedGeomCellsRef = cells;
        cachedGeomCount = cellCount;
    }

    /**
     * Marks the smooth texture image cache as dirty.
     */
    public void invalidateSmoothCache() {
        this.smoothImageDirty = true;
    }

    /**
     * Renders 3D orthographic spherical globe with hexagonal cells or continuous smooth surface.
     */
    public void draw3D(GraphicsContext gc, List<H3Cell> cells, H3CellColorResolver colorResolver,
                       boolean smoothMap, boolean showHexGrid, boolean showFloatingLayers,
                       boolean showHillshading, boolean showSolarTerminator,
                       double verticalExaggeration, double zoomFactor,
                       double centerLat, double centerLng,
                       double minLat, double maxLat, double minLng, double maxLng,
                       double canvasWidth, double canvasHeight) {
        if (cells == null || cells.isEmpty()) return;

        double radius = Math.min(canvasWidth, canvasHeight) * 0.45 * zoomFactor;
        double cx = canvasWidth / 2.0;
        double cy = canvasHeight / 2.0;

        double radRotationY = Math.toRadians(-centerLng);
        double radTilt = Math.toRadians(centerLat);

        // 1. Draw Ocean Base Sphere (Deep navy gradient body, cached by geometry)
        if (cx != cachedGradCx || cy != cachedGradCy || radius != cachedGradR || cachedOceanGrad == null) {
            cachedGradCx = cx; cachedGradCy = cy; cachedGradR = radius;
            cachedOceanGrad = new RadialGradient(
                    0, 0, cx - radius * 0.25, cy - radius * 0.25, radius * 1.25, false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.rgb(16, 50, 95)), new Stop(0.65, Color.rgb(10, 30, 65)), new Stop(1.0, Color.rgb(4, 15, 40)));
            cachedLimbGrad = new RadialGradient(
                    0, 0, cx, cy, radius, false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.rgb(0, 0, 0, 0.0)), new Stop(0.85, Color.rgb(0, 0, 0, 0.05)),
                    new Stop(0.98, Color.rgb(0, 0, 0, 0.45)), new Stop(1.0, Color.rgb(0, 0, 0, 0.70)));
        }
        gc.setFill(cachedOceanGrad);
        gc.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);

        // 2. Draw Atmosphere Glow Rings
        gc.setLineWidth(1.5);
        gc.setStroke(ATMO_GLOW_INNER);
        gc.strokeOval(cx - radius - 1, cy - radius - 1, (radius + 1) * 2, (radius + 1) * 2);

        gc.setLineWidth(4.0);
        gc.setStroke(ATMO_GLOW_MID);
        gc.strokeOval(cx - radius - 4, cy - radius - 4, (radius + 4) * 2, (radius + 4) * 2);

        gc.setLineWidth(9.0);
        gc.setStroke(ATMO_GLOW_OUTER);
        gc.strokeOval(cx - radius - 8, cy - radius - 8, (radius + 8) * 2, (radius + 8) * 2);

        int cellCount = cells.size();
        double hexRadiusRad = Math.sqrt(4.0 * Math.PI / Math.max(1, cellCount)) * 0.58;
        double screenCellRadius = (radius / Math.sqrt(Math.max(1, cellCount))) * 0.95;

        double effectiveHexRad = smoothMap ? hexRadiusRad * 1.04 : hexRadiusRad;
        double tanHexRad = Math.tan(effectiveHexRad);

        double cosR = Math.cos(radRotationY);
        double sinR = Math.sin(radRotationY);
        double cosT = Math.cos(radTilt);
        double sinT = Math.sin(radTilt);

        double viewWidth = canvasWidth;
        double viewHeight = canvasHeight;

        if (smoothMap) {
            WritableImage smoothImg = getOrUpdateSmoothMapImage(cells, colorResolver, showHillshading, showSolarTerminator, minLat, maxLat, minLng, maxLng);
            drawSmoothGlobeSurface(gc, cx, cy, radius, radRotationY, radTilt, centerLat, centerLng, minLat, maxLat, minLng, maxLng, showSolarTerminator, smoothImg);

            if (showHexGrid && screenCellRadius >= 3.5) {
                ensureUnitSphereGeometry(cells, cellCount);
                gc.setStroke(HEX_GRID_STROKE);
                gc.setLineWidth(0.6);
                for (int i = 0; i < cellCount; i++) {
                    double nx = cachedUnitNx[i];
                    double ny = cachedUnitNy[i];
                    double nz = cachedUnitNz[i];

                    double xr = nx * cosR + nz * sinR;
                    double zr = -nx * sinR + nz * cosR;
                    double yrt = ny * cosT - zr * sinT;
                    double zrt = ny * sinT + zr * cosT;

                    if (zrt <= 0.02) continue;

                    H3Cell cell = cells.get(i);

                    double elev = cell.getElevation() != null ? cell.getElevation() : 0.0;
                    double elevationRatio = (elev / 6371000.0) * verticalExaggeration;
                    double r = radius * (1.0 + elevationRatio);

                    double cxCenter = cx + xr * r;
                    double cyCenter = cy - yrt * r;

                    if (cxCenter < -40 || cxCenter > viewWidth + 40 || cyCenter < -40 || cyCenter > viewHeight + 40) {
                        continue;
                    }

                    projectHexVertices3D(nx, ny, nz, tanHexRad, cosR, sinR, cosT, sinT, cx, cy, r, strokePx, strokePy);
                    gc.strokePolygon(strokePx, strokePy, 6);
                }
            }

            gc.setFill(cachedLimbGrad);
            gc.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
            return;
        }

        if (polySortKeys.length < cellCount) {
            polyPxBuf = new double[cellCount][6];
            polyPyBuf = new double[cellCount][6];
            polyColorBuf = new Color[cellCount];
            polyBorderBuf = new boolean[cellCount];
            polySortKeys = new long[cellCount];
        }
        ensureUnitSphereGeometry(cells, cellCount);
        int visibleCount = 0;

        for (int i = 0; i < cellCount; i++) {
            double nx = cachedUnitNx[i];
            double ny = cachedUnitNy[i];
            double nz = cachedUnitNz[i];

            double xr = nx * cosR + nz * sinR;
            double zr = -nx * sinR + nz * cosR;
            double yrt = ny * cosT - zr * sinT;
            double zrt = ny * sinT + zr * cosT;

            if (zrt <= 0.02) continue;

            H3Cell cell = cells.get(i);

            double elev = cell.getElevation() != null ? cell.getElevation() : 0.0;
            double elevationRatio = (elev / 6371000.0) * verticalExaggeration;
            if (showFloatingLayers && colorResolver.hasThematicOverlay(cell, null)) {
                elevationRatio += 0.015;
            }
            double r = radius * (1.0 + elevationRatio);

            double cxCenter = cx + xr * r;
            double cyCenter = cy - yrt * r;

            if (cxCenter < -40 || cxCenter > viewWidth + 40 || cyCenter < -40 || cyCenter > viewHeight + 40) {
                continue;
            }

            projectHexVertices3D(nx, ny, nz, tanHexRad, cosR, sinR, cosT, sinT, cx, cy, r,
                    polyPxBuf[visibleCount], polyPyBuf[visibleCount]);

            Color baseColor = colorResolver.getBufferOrCellColor(cell);
            double lightFactor = 0.45 + 0.55 * Math.max(0.0, zrt);
            if (showHillshading) {
                lightFactor *= colorResolver.computeHillshadeFactor(cell);
            }
            if (showSolarTerminator) {
                lightFactor *= colorResolver.computeSolarTerminatorFactor(cell);
            }
            Color shadedColor = Color.color(
                    Math.clamp(baseColor.getRed() * lightFactor, 0.0, 1.0),
                    Math.clamp(baseColor.getGreen() * lightFactor, 0.0, 1.0),
                    Math.clamp(baseColor.getBlue() * lightFactor, 0.0, 1.0),
                    baseColor.getOpacity()
            );

            polyColorBuf[visibleCount] = shadedColor;
            polyBorderBuf[visibleCount] = showHexGrid && (screenCellRadius >= 3.0);
            polySortKeys[visibleCount] = (((long) Float.floatToRawIntBits((float) zrt)) << 32) | (visibleCount & 0xFFFFFFFFL);

            visibleCount++;
        }

        final int count = visibleCount;
        Arrays.sort(polySortKeys, 0, count);

        gc.save();
        gc.beginPath();
        gc.arc(cx, cy, radius, radius, 0, 360);
        gc.closePath();
        gc.clip();

        double borderAlpha = Math.clamp((screenCellRadius - 3.0) / 3.0 * 0.20, 0.04, 0.20);
        gc.setStroke(BORDER_STROKE_LUT[Math.clamp((int) ((borderAlpha - 0.04) / 0.16 * 15.0 + 0.5), 0, 15)]);
        gc.setLineWidth(0.4);

        for (int idx = 0; idx < count; idx++) {
            int i = (int) polySortKeys[idx];
            gc.setFill(polyColorBuf[i]);
            gc.fillPolygon(polyPxBuf[i], polyPyBuf[i], 6);

            if (polyBorderBuf[i]) {
                gc.strokePolygon(polyPxBuf[i], polyPyBuf[i], 6);
            }
        }

        gc.restore();

        gc.setFill(cachedLimbGrad);
        gc.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
    }

    private WritableImage cachedSmoothSrcRef = null;
    private int[] cachedSrcPixels = null;
    private int cachedSrcW = 0;
    private int cachedSrcH = 0;
    private WritableImage cachedGlobeImg = null;
    private int[] cachedGlobePixels = null;
    private int cachedGlobeDiam = 0;

    /**
     * Projects continuous 2D scalar raster image onto a shaded 3D sphere using reusable pixel buffers
     * to avoid per-frame multi-megabyte GC churn during 60 Hz globe rotation.
     */
    public void drawSmoothGlobeSurface(GraphicsContext gc, double cx, double cy, double radius,
                                       double radRotationY, double radTilt,
                                       double centerLat, double centerLng,
                                       double minLat, double maxLat, double minLng, double maxLng,
                                       boolean showSolarTerminator, WritableImage smoothImg) {
        if (smoothImg == null || radius < 5) return;

        int rInt = (int) Math.ceil(radius);
        int rawDiam = rInt * 2;
        // Cap offscreen raster diameter to <= 1600 px to prevent multi-GB OOM & Prism texture overflow at high zoom
        final int MAX_GLOBE_TEX_DIAM = 1600;
        int diam = Math.min(rawDiam, MAX_GLOBE_TEX_DIAM);
        double renderRadius = diam * 0.5;
        int imgW = (int) smoothImg.getWidth();
        int imgH = (int) smoothImg.getHeight();

        if (smoothImg != cachedSmoothSrcRef || cachedSrcVersion != smoothImageVersion || cachedSrcPixels == null || cachedSrcW != imgW || cachedSrcH != imgH) {
            PixelReader pr = smoothImg.getPixelReader();
            if (pr == null) return;
            if (cachedSrcPixels == null || cachedSrcPixels.length != imgW * imgH) {
                cachedSrcPixels = new int[imgW * imgH];
            }
            pr.getPixels(0, 0, imgW, imgH, PixelFormat.getIntArgbInstance(), cachedSrcPixels, 0, imgW);
            cachedSmoothSrcRef = smoothImg;
            cachedSrcVersion = smoothImageVersion;
            cachedSrcW = imgW;
            cachedSrcH = imgH;
        }
        int[] srcPixels = cachedSrcPixels;

        if (cachedGlobeImg == null || cachedGlobeDiam != diam) {
            cachedGlobeImg = new WritableImage(diam, diam);
            cachedGlobePixels = new int[diam * diam];
            cachedGlobeDiam = diam;
        } else {
            java.util.Arrays.fill(cachedGlobePixels, 0);
        }
        WritableImage globeImg = cachedGlobeImg;
        PixelWriter pw = globeImg.getPixelWriter();
        int[] globePixels = cachedGlobePixels;

        double cosR = Math.cos(radRotationY);
        double sinR = Math.sin(radRotationY);
        double cosT = Math.cos(radTilt);
        double sinT = Math.sin(radTilt);
        double invRadius = 1.0 / renderRadius;
        double halfDiam = renderRadius;

        double spanLng = maxLng - minLng;
        double spanLat = maxLat - minLat;
        if (spanLng <= 0) spanLng = 360.0;
        if (spanLat <= 0) spanLat = 180.0;
        double scaleX = imgW / spanLng;
        double scaleY = imgH / spanLat;
        final double radToDeg = 180.0 / Math.PI;

        for (int py = 0; py < diam; py++) {
            double dy = (halfDiam - py) * invRadius;
            double dy2 = dy * dy;
            if (dy2 >= 1.0) continue;
            double dxMax = Math.sqrt(Math.max(0.0, 1.0 - dy2));
            int minPx = Math.max(0, (int) Math.floor(halfDiam - dxMax * renderRadius));
            int maxPx = Math.min(diam - 1, (int) Math.ceil(halfDiam + dxMax * renderRadius));

            for (int px = minPx; px <= maxPx; px++) {
                double dx = (px - halfDiam) * invRadius;
                double r2 = dx * dx + dy2;
                if (r2 >= 1.0) continue;

                double zr = Math.sqrt(Math.max(0.0, 1.0 - r2));

                // Exact inverse transpose of forward tilt (y_rot = y*cosT - z*sinT, z_rot = y*sinT + z*cosT)
                double yrt = dy * cosT + zr * sinT;
                double zrt = -dy * sinT + zr * cosT;
                double xr = dx * cosR - zrt * sinR;
                double zr_orig = dx * sinR + zrt * cosR;

                double latDeg = Math.asin(Math.clamp(yrt, -1.0, 1.0)) * radToDeg;
                double lngDeg = Math.atan2(xr, zr_orig) * radToDeg;

                int texX = (int) Math.clamp(Math.floor((lngDeg - minLng) * scaleX), 0, imgW - 1);
                int texY = (int) Math.clamp(Math.floor((maxLat - latDeg) * scaleY), 0, imgH - 1);

                int srcColor = srcPixels[texY * imgW + texX];
                int a = (srcColor >> 24) & 0xff;
                int r = (srcColor >> 16) & 0xff;
                int g = (srcColor >> 8) & 0xff;
                int b = srcColor & 0xff;

                // Limb shading only (solar terminator is already applied once in H3SmoothMapRasterizer)
                double light = 0.40 + 0.60 * zr;

                int nr = (int) Math.clamp(r * light, 0, 255);
                int ng = (int) Math.clamp(g * light, 0, 255);
                int nb = (int) Math.clamp(b * light, 0, 255);

                globePixels[py * diam + px] = (a << 24) | (nr << 16) | (ng << 8) | nb;
            }
        }

        pw.setPixels(0, 0, diam, diam, PixelFormat.getIntArgbInstance(), globePixels, 0, diam);
        gc.drawImage(globeImg, cx - radius, cy - radius, radius * 2.0, radius * 2.0);
    }

    /**
     * Builds or retrieves cached continuous 2D raster image interpolation.
     */
    public WritableImage getOrUpdateSmoothMapImage(List<H3Cell> cells, H3CellColorResolver colorResolver,
                                                  boolean showHillshading, boolean showSolarTerminator,
                                                  double minLat, double maxLat, double minLng, double maxLng) {
        if (cells == null || cells.isEmpty()) return null;
        if (cachedSmoothImage != null && !smoothImageDirty) return cachedSmoothImage;
        this.cachedSmoothImage = H3SmoothMapRasterizer.rasterizeSmoothMap(
                cells, colorResolver, showHillshading, showSolarTerminator, minLat, maxLat, minLng, maxLng, this.cachedSmoothImage);
        this.smoothImageVersion++;
        this.smoothImageDirty = false;
        return this.cachedSmoothImage;
    }

    private static void projectHexVertices3D(double nx, double ny, double nz, double tanHexRad,
                                             double cosR, double sinR, double cosT, double sinT,
                                             double cx, double cy, double r, double[] px, double[] py) {
        double ux, uy, uz;
        if (Math.abs(ny) < 0.99) {
            double uLen = Math.hypot(nz, nx);
            ux = -nz / uLen; uy = 0.0; uz = nx / uLen;
        } else {
            double uLen = Math.hypot(nz, ny);
            ux = 0.0; uy = -nz / uLen; uz = ny / uLen;
        }
        double vx = ny * uz - nz * uy;
        double vy = nz * ux - nx * uz;
        double vz = nx * uy - ny * ux;
        for (int k = 0; k < 6; k++) {
            double cosA = HEX_COS[k];
            double sinA = HEX_SIN[k];
            double vx3 = nx + tanHexRad * (cosA * ux + sinA * vx);
            double vy3 = ny + tanHexRad * (cosA * uy + sinA * vy);
            double vz3 = nz + tanHexRad * (cosA * uz + sinA * vz);
            double vLen = Math.sqrt(vx3 * vx3 + vy3 * vy3 + vz3 * vz3);
            vx3 /= vLen; vy3 /= vLen; vz3 /= vLen;
            double vxr = vx3 * cosR + vz3 * sinR;
            double vzr = -vx3 * sinR + vz3 * cosR;
            double vyrt = vy3 * cosT - vzr * sinT;
            px[k] = cx + vxr * r;
            py[k] = cy - vyrt * r;
        }
    }
}