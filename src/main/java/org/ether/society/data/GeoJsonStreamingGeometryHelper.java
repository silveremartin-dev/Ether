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
        com.fasterxml.jackson.databind.JsonNode deferredCoords = null;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String gField = parser.currentName();
            if ("type".equalsIgnoreCase(gField)) {
                parser.nextToken();
                geomType = parser.getText();
            } else if ("coordinates".equalsIgnoreCase(gField)) {
                parser.nextToken();
                if (geomType != null) {
                    parseCoordinatesToPaths(parser, geomType, imgW, imgH, paths);
                } else {
                    // Valid RFC 8259 GeoJSON where "coordinates" precedes "type" (safe on codec-less JsonFactory)
                    deferredCoords = org.ether.society.persistence.EtherJsonHelper.getMapper().readTree(parser);
                }
            } else {
                parser.nextToken();
                parser.skipChildren();
            }
        }
        if (deferredCoords != null && geomType != null) {
            try (JsonParser p2 = deferredCoords.traverse(org.ether.society.persistence.EtherJsonHelper.getMapper())) {
                p2.nextToken();
                parseCoordinatesToPaths(p2, geomType, imgW, imgH, paths);
            }
        }
    }

    /**
     * Parses a GeoJSON {@code coordinates} array for {@code Polygon} or {@code MultiPolygon} geometries
     * and appends projected equirectangular {@link Path2D} shapes (with {@link Path2D#WIND_EVEN_ODD}
     * so interior holes subtract cleanly on fill) to {@code paths}.
     */
    public static void parseCoordinatesToPaths(JsonParser parser, String geomType, int imgW, int imgH, List<Path2D> paths) throws Exception {
        if ("Polygon".equalsIgnoreCase(geomType)) {
            Path2D poly = parsePolygonWithHoles(parser, imgW, imgH);
            if (poly != null) {
                paths.add(poly);
            }
        } else if ("MultiPolygon".equalsIgnoreCase(geomType)) {
            while (parser.nextToken() != JsonToken.END_ARRAY) {
                if (parser.currentToken() == JsonToken.START_ARRAY) {
                    Path2D poly = parsePolygonWithHoles(parser, imgW, imgH);
                    if (poly != null) {
                        paths.add(poly);
                    }
                }
            }
        } else {
            parser.skipChildren();
        }
    }

    private static Path2D parsePolygonWithHoles(JsonParser parser, int imgW, int imgH) throws Exception {
        if (parser.currentToken() != JsonToken.START_ARRAY) {
            return null;
        }
        Path2D combined = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        boolean hasAny = false;
        while (parser.nextToken() != JsonToken.END_ARRAY) {
            if (appendLinearRing(parser, imgW, imgH, combined)) {
                hasAny = true;
            }
        }
        return hasAny ? combined : null;
    }

    private static boolean appendLinearRing(JsonParser parser, int imgW, int imgH, Path2D path) throws Exception {
        if (parser.currentToken() != JsonToken.START_ARRAY) {
            return false;
        }
        boolean first = true;
        double prevLon = 0.0;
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
                } else if (Math.abs(lon - prevLon) > 180.0) {
                    // Prevent horizontal antimeridian streak across the full map width
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
                prevLon = lon;
            }
        }
        if (!first) {
            path.closePath();
            return true;
        }
        return false;
    }
}
