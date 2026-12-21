/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.model.SpatialSurfaceHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * <h1>RasterBounds</h1>
 * <p>
 * Immutable geographic bounding box Value Object for equirectangular rasters in WGS84 degrees.
 * Natively supports antimeridian-crossing windows where {@code minLng > maxLng} (such as Beringia
 * {@code [139°, -119°]}), exact spherical pixel solid-angle areas, and ESRI World File
 * ({@code .pgw} / {@code .tfw} / {@code .wld}) georeferencing I/O.
 * </p>
 *
 * @param minLat southern edge latitude in degrees $[-90, 90]$
 * @param maxLat northern edge latitude in degrees $[-90, 90]$
 * @param minLng western edge longitude in degrees $[-180, 180]$
 * @param maxLng eastern edge longitude in degrees $[-180, 180]$
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.13
 * @see RegionalRasterTileRepository
 */
public record RasterBounds(double minLat, double maxLat, double minLng, double maxLng) {

    private static final Logger logger = LoggerFactory.getLogger(RasterBounds.class);

    /** Full-globe Plate Carrée bounds $[-90, 90] \times [-180, 180]$. */
    public static final RasterBounds GLOBAL = new RasterBounds(-90.0, 90.0, -180.0, 180.0);

    /**
     * Returns {@code true} if these bounds span the entire globe.
     *
     * @return {@code true} for full-globe rasters
     */
    public boolean isGlobal() {
        return minLat <= -89.999 && maxLat >= 89.999 && !wrapsAntimeridian()
                && minLng <= -179.999 && maxLng >= 179.999;
    }

    /**
     * Returns {@code true} when the horizontal window crosses the $\pm 180^\circ$ antimeridian.
     *
     * @return {@code true} when {@code minLng > maxLng}
     */
    public boolean wrapsAntimeridian() {
        return minLng > maxLng;
    }

    /**
     * Returns the latitudinal span in degrees.
     *
     * @return positive latitude span in degrees
     */
    public double latSpan() {
        return Math.max(1.0e-9, maxLat - minLat);
    }

    /**
     * Returns the longitudinal span in degrees (accounting for antimeridian wrap).
     *
     * @return positive longitude span in degrees in $(0, 360]$
     */
    public double lngSpan() {
        double span = wrapsAntimeridian() ? (360.0 - minLng + maxLng) : (maxLng - minLng);
        return Math.max(1.0e-9, span);
    }

    /**
     * Returns the angular area proxy ($\Delta\phi \cdot \Delta\lambda$) in square degrees.
     *
     * @return bounding area in $\text{deg}^2$
     */
    public double angularAreaDeg2() {
        return latSpan() * lngSpan();
    }

    /**
     * Checks whether a spherical point {@code (lat, lon)} lies inside these bounds.
     *
     * @param lat latitude in degrees
     * @param lon longitude in degrees
     * @return {@code true} if inside bounds
     */
    public boolean contains(double lat, double lon) {
        if (lat < minLat - 1.0e-6 || lat > maxLat + 1.0e-6) {
            return false;
        }
        if (isGlobal()) {
            return true;
        }
        double nLon = normalizeLongitude(lon);
        if (wrapsAntimeridian()) {
            return nLon >= minLng - 1.0e-6 || nLon <= maxLng + 1.0e-6;
        }
        return nLon >= minLng - 1.0e-6 && nLon <= maxLng + 1.0e-6;
    }

    /**
     * Checks whether this bounding box completely encloses the requested target window.
     *
     * @param targetMinLat southern target latitude
     * @param targetMaxLat northern target latitude
     * @param targetMinLng western target longitude
     * @param targetMaxLng eastern target longitude
     * @return {@code true} if every point of the target window lies inside this box
     */
    public boolean covers(double targetMinLat, double targetMaxLat, double targetMinLng, double targetMaxLng) {
        double eps = 1.0e-4;
        if (minLat > targetMinLat + eps || maxLat < targetMaxLat - eps) {
            return false;
        }
        if (isGlobal()) {
            return true;
        }
        boolean targetWraps = targetMinLng > targetMaxLng;
        if (wrapsAntimeridian()) {
            if (targetWraps) {
                return minLng <= targetMinLng + eps && maxLng >= targetMaxLng - eps;
            }
            return (targetMinLng >= minLng - eps) || (targetMaxLng <= maxLng + eps);
        }
        if (targetWraps) {
            return false;
        }
        return minLng <= targetMinLng + eps && maxLng >= targetMaxLng - eps;
    }

    /**
     * Maps a longitude in degrees to normalized horizontal raster coordinate $u \in [0, 1]$.
     *
     * @param lon longitude in degrees
     * @return normalized horizontal coordinate $u \in [0, 1]$
     */
    public double toU(double lon) {
        if (isGlobal()) {
            return Math.clamp((normalizeLongitude(lon) + 180.0) / 360.0, 0.0, 1.0);
        }
        double nLon = normalizeLongitude(lon);
        double offset;
        if (wrapsAntimeridian()) {
            offset = (nLon >= minLng) ? (nLon - minLng) : (nLon + 360.0 - minLng);
            if (nLon < minLng && nLon > maxLng) {
                double distWest = minLng - nLon;
                double distEast = nLon - maxLng;
                return distEast <= distWest ? 1.0 : 0.0;
            }
        } else {
            offset = nLon - minLng;
        }
        return Math.clamp(offset / lngSpan(), 0.0, 1.0);
    }

    /**
     * Maps a latitude in degrees to normalized vertical raster coordinate $v \in [0, 1]$
     * (with $v = 0$ at {@code maxLat} and $v = 1$ at {@code minLat}).
     *
     * @param lat latitude in degrees
     * @return normalized vertical coordinate $v \in [0, 1]$
     */
    public double toV(double lat) {
        return Math.clamp((maxLat - lat) / latSpan(), 0.0, 1.0);
    }

    /**
     * Computes the center longitude of pixel column {@code x} for a raster of given width.
     *
     * @param x     column index in $[0, \text{width} - 1]$
     * @param width raster width in pixels
     * @return longitude in degrees normalized to $[-180, 180]$
     */
    public double pixelCenterLon(int x, int width) {
        double lon = minLng + ((x + 0.5) / width) * lngSpan();
        return normalizeLongitude(lon);
    }

    /**
     * Computes the center latitude of pixel row {@code y} for a raster of given height.
     *
     * @param y      row index in $[0, \text{height} - 1]$
     * @param height raster height in pixels
     * @return latitude in degrees in $[-90, 90]$
     */
    public double pixelCenterLat(int y, int height) {
        return maxLat - ((y + 0.5) / height) * latSpan();
    }

    /**
     * Computes the exact spherical surface area ($\text{km}^2$) of one pixel at row {@code y}
     * for a raster of dimensions {@code width x height} spanning these bounds.
     *
     * @param y      row index in $[0, \text{height} - 1]$
     * @param width  raster width in pixels
     * @param height raster height in pixels
     * @return spherical pixel area in $\text{km}^2$
     */
    public double sphericalPixelAreaKm2(int y, int width, int height) {
        double latNorth = Math.toRadians(maxLat - ((double) y / height) * latSpan());
        double latSouth = Math.toRadians(maxLat - ((double) (y + 1) / height) * latSpan());
        double dLonRad = Math.toRadians(lngSpan() / width);
        double rKm = SpatialSurfaceHelper.EARTH_AUTHALIC_RADIUS_KM;
        return rKm * rKm * dLonRad * Math.abs(Math.sin(latNorth) - Math.sin(latSouth));
    }

    /**
     * Parses an ESRI World File ({@code .pgw}, {@code .tfw}, {@code .wld}) into exact {@link RasterBounds}.
     *
     * @param worldFile path to the 6-line ESRI world file
     * @param width     associated image width in pixels
     * @param height    associated image height in pixels
     * @return parsed bounds, or {@code null} if unreadable or malformed
     */
    public static RasterBounds fromWorldFile(Path worldFile, int width, int height) {
        if (worldFile == null || !Files.isRegularFile(worldFile) || width <= 0 || height <= 0) {
            return null;
        }
        try {
            List<String> lines = Files.readAllLines(worldFile, StandardCharsets.UTF_8);
            List<Double> vals = new ArrayList<>(6);
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    vals.add(Double.parseDouble(trimmed));
                    if (vals.size() == 6) break;
                }
            }
            if (vals.size() < 6) {
                return null;
            }
            double dx = vals.get(0);
            double dy = vals.get(3);
            double x0 = vals.get(4);
            double y0 = vals.get(5);
            if (dx <= 0.0 || dy >= 0.0) {
                return null;
            }
            double minLng = x0 - 0.5 * dx;
            double maxLngRaw = minLng + width * dx;
            double maxLng = (maxLngRaw > 180.0001) ? (maxLngRaw - 360.0) : maxLngRaw;
            double maxLat = y0 - 0.5 * dy;
            double minLat = maxLat + height * dy;
            return new RasterBounds(
                    Math.clamp(minLat, -90.0, 90.0),
                    Math.clamp(maxLat, -90.0, 90.0),
                    normalizeLongitude(minLng),
                    normalizeLongitude(maxLng));
        } catch (Exception e) {
            logger.debug("Failed to parse ESRI world file {}: {}", worldFile, e.getMessage());
            return null;
        }
    }

    /**
     * Writes a standard 6-line ESRI World File ({@code .pgw}) alongside a PNG image.
     *
     * @param pngPath path to the PNG raster
     * @param width   raster width in pixels
     * @param height  raster height in pixels
     * @throws IOException if writing fails
     */
    public void writeWorldFile(Path pngPath, int width, int height) throws IOException {
        String fileName = pngPath.getFileName().toString();
        String base = fileName.endsWith(".png") ? fileName.substring(0, fileName.length() - 4) : fileName;
        Path pgwPath = pngPath.getParent().resolve(base + ".pgw");
        double dx = lngSpan() / width;
        double dy = -latSpan() / height;
        double x0 = minLng + 0.5 * dx;
        double y0 = maxLat + 0.5 * dy;
        String content = String.format(Locale.US,
                "%.10f%n0.0000000000%n0.0000000000%n%.10f%n%.10f%n%.10f%n",
                dx, dy, x0, y0);
        Files.writeString(pgwPath, content, StandardCharsets.UTF_8);
    }

    private static double normalizeLongitude(double lon) {
        double r = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
        return (lon > 179.9999 && r < -179.9999) ? 180.0 : r;
    }
}
