/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.awt.geom.Path2D;
import java.util.List;

/**
 * Shared streaming GeoJSON {@code Polygon} and {@code MultiPolygon} equirectangular geometry parser
 * used by CShapes, Natural Earth, and Cliopatria vector ingestors.
 */
public final class GeoJsonStreamingGeometryHelper {

    private GeoJsonStreamingGeometryHelper() {
        // Pure static utility
    }

    /**
     * Parses a GeoJSON {@code geometry} object (positioned at its {@code START_OBJECT} or {@code VALUE_NULL} token)
     * and appends projected equirectangular {@link Path2D} rings to {@code paths}.
     *
     * @param parser active Jackson streaming parser
     * @param imgW   target raster width in pixels
     * @param imgH   target raster height in pixels
     * @param paths  output list receiving parsed closed linear rings
     * @throws Exception if the underlying JSON stream fails
     */
    public static void parseGeometryObject(JsonParser parser, int imgW, int imgH, List<Path2D> paths) throws Exception {
        if (parser.currentToken() != JsonToken.START_OBJECT) {
            parser.skipChildren();
            return;
        }
        String geomType = null;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String gField = parser.currentName();
            if ("type".equalsIgnoreCase(gField)) {
                parser.nextToken();
                geomType = parser.getText();
            } else if ("coordinates".equalsIgnoreCase(gField)) {
                parser.nextToken();
                parseCoordinatesToPaths(parser, geomType, imgW, imgH, paths);
            } else {
                parser.nextToken();
                parser.skipChildren();
            }
        }
    }

    /**
     * Parses a GeoJSON {@code coordinates} array for {@code Polygon} or {@code MultiPolygon} geometries
     * and appends projected equirectangular {@link Path2D} rings to {@code paths}.
     *
     * @param parser   active Jackson streaming parser positioned at the start of {@code coordinates}
     * @param geomType GeoJSON geometry type ({@code "Polygon"} or {@code "MultiPolygon"})
     * @param imgW     target raster width in pixels
     * @param imgH     target raster height in pixels
     * @param paths    output list receiving parsed closed linear rings
     * @throws Exception if the underlying JSON stream fails
     */
    public static void parseCoordinatesToPaths(JsonParser parser, String geomType, int imgW, int imgH, List<Path2D> paths) throws Exception {
        if ("Polygon".equalsIgnoreCase(geomType)) {
            while (parser.nextToken() != JsonToken.END_ARRAY) {
                Path2D path = parseLinearRing(parser, imgW, imgH);
                if (path != null) {
                    paths.add(path);
                }
            }
        } else if ("MultiPolygon".equalsIgnoreCase(geomType)) {
            while (parser.nextToken() != JsonToken.END_ARRAY) {
                while (parser.nextToken() != JsonToken.END_ARRAY) {
                    Path2D path = parseLinearRing(parser, imgW, imgH);
                    if (path != null) {
                        paths.add(path);
                    }
                }
            }
        } else {
            parser.skipChildren();
        }
    }

    private static Path2D parseLinearRing(JsonParser parser, int imgW, int imgH) throws Exception {
        if (parser.currentToken() != JsonToken.START_ARRAY) {
            return null;
        }
        Path2D path = new Path2D.Double();
        boolean first = true;
        double scaleX = (imgW - 1) / 360.0;
        double scaleY = (imgH - 1) / 180.0;
        while (parser.nextToken() != JsonToken.END_ARRAY) {
            if (parser.currentToken() == JsonToken.START_ARRAY) {
                parser.nextToken();
                double lon = parser.getDoubleValue();
                parser.nextToken();
                double lat = parser.getDoubleValue();
                while (parser.nextToken() != JsonToken.END_ARRAY) {
                    // Skip optional Z/M coordinate if present
                }
                double px = (lon + 180.0) * scaleX;
                double py = (90.0 - lat) * scaleY;
                if (first) {
                    path.moveTo(px, py);
                    first = false;
                } else {
                    path.lineTo(px, py);
                }
            }
        }
        if (!first) {
            path.closePath();
            return path;
        }
        return null;
    }
}
