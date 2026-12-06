/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.data;

/**
 * High-Precision Paleogeographical Coordinates & Geometry Catalog for Ether Simulation Engine.
 * 
 * <p>Centralizes empirical archaeological hearths, Quaternary continental ice sheet boundary polygons,
 * and paleolithic migration corridor polylines (Kelp Highway, Ice-Free Corridor, Beringia Steppe).
 * Coordinates are dynamically loaded from external JSON datasets via {@link PaleoGeometryRegistry}.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class PaleoGeographyCoordinatesRegistry {

    private PaleoGeographyCoordinatesRegistry() {
        // Static utility catalog
    }

    // =========================================================================
    // CHAIKIN SMOOTHING ALGORITHM
    // =========================================================================

    /**
     * Applies Chaikin's corner cutting algorithm to generate organic polygon contours.
     *
     * @param poly input coordinate polygon vertices [N][2] {lon, lat}
     * @param iterations subdivision iteration count
     * @return smoothed coordinate polygon vertices
     */
    public static double[][] chaikinSmoothPolygon(double[][] poly, int iterations) {
        if (poly == null || poly.length < 3 || iterations <= 0) return poly;
        double[][] current = poly;
        for (int iter = 0; iter < iterations; iter++) {
            int n = current.length;
            double[][] next = new double[2 * n][2];
            for (int i = 0; i < n; i++) {
                double[] p0 = current[i];
                double[] p1 = current[(i + 1) % n];
                next[2 * i][0] = 0.75 * p0[0] + 0.25 * p1[0];
                next[2 * i][1] = 0.75 * p0[1] + 0.25 * p1[1];
                next[2 * i + 1][0] = 0.25 * p0[0] + 0.75 * p1[0];
                next[2 * i + 1][1] = 0.25 * p0[1] + 0.75 * p1[1];
            }
            current = next;
        }
        return current;
    }

    // =========================================================================
    // ARCHAEOLOGICAL HOMININ HEARTHS (-100,000 BP)
    // =========================================================================

    /** Archaeological Middle Stone Age (MSA) Sapiens hearths across Africa. */
    public static final double[][] HEARTHS_SAPIENS_AFRICA = PaleoGeometryRegistry.loadHearth("HEARTHS_SAPIENS_AFRICA");

    /** Early Sapiens pioneer settlements in the Levantine and Arabian corridors. */
    public static final double[][] HEARTHS_SAPIENS_PIONEERS = PaleoGeometryRegistry.loadHearth("HEARTHS_SAPIENS_PIONEERS");

    /** Western and Southern European Neanderthal hearth sites. */
    public static final double[][] HEARTHS_NEANDERTHAL_WEST = PaleoGeometryRegistry.loadHearth("HEARTHS_NEANDERTHAL_WEST");

    /** Near Eastern and Zagros Mousterian Neanderthal sites. */
    public static final double[][] HEARTHS_NEANDERTHAL_ZAGROS = PaleoGeometryRegistry.loadHearth("HEARTHS_NEANDERTHAL_ZAGROS");

    /** Altai, Siberian, and Tibetan Denisovan / Archaic hearths. */
    public static final double[][] HEARTHS_DENISOVAN_ALTAI = PaleoGeometryRegistry.loadHearth("HEARTHS_DENISOVAN_ALTAI");

    /** South and Southeast Asian archaic hominin refugia. */
    public static final double[][] HEARTHS_EASTERN_ARCHAIC = PaleoGeometryRegistry.loadHearth("HEARTHS_EASTERN_ARCHAIC");

    // =========================================================================
    // QUATERNARY CONTINENTAL ICE SHEET POLYGONS
    // =========================================================================

    /** Laurentide ice sheet polygon at Last Glacial Maximum (LGM, ~20,000 BP). */
    public static final double[][] POLY_LAURENTIDE_LGM = PaleoGeometryRegistry.loadIceSheet("POLY_LAURENTIDE_LGM");

    /** Laurentide ice sheet polygon during Marine Isotope Stage 3 (MIS3, ~50,000 BP). */
    public static final double[][] POLY_LAURENTIDE_MIS3 = PaleoGeometryRegistry.loadIceSheet("POLY_LAURENTIDE_MIS3");

    /** Laurentide ice sheet polygon during Younger Dryas (YD, ~10,900 BP). */
    public static final double[][] POLY_LAURENTIDE_YD = PaleoGeometryRegistry.loadIceSheet("POLY_LAURENTIDE_YD");

    /** Fennoscandian ice sheet polygon at LGM (~20,000 BP). */
    public static final double[][] POLY_FENNOSCANDIA_LGM = PaleoGeometryRegistry.loadIceSheet("POLY_FENNOSCANDIA_LGM");

    /** Fennoscandian ice sheet polygon during MIS3 (~50,000 BP). */
    public static final double[][] POLY_FENNOSCANDIA_MIS3 = PaleoGeometryRegistry.loadIceSheet("POLY_FENNOSCANDIA_MIS3");

    /** Fennoscandian ice sheet polygon during Younger Dryas (~10,900 BP). */
    public static final double[][] POLY_FENNOSCANDIA_YD = PaleoGeometryRegistry.loadIceSheet("POLY_FENNOSCANDIA_YD");

    /** Fennoscandian ice sheet polygon in the Early Holocene (~8,000 BP). */
    public static final double[][] POLY_FENNOSCANDIA_EARLY_HOLOCENE = PaleoGeometryRegistry.loadIceSheet("POLY_FENNOSCANDIA_EARLY_HOLOCENE");

    /** Alpine glacial ice sheet polygon at LGM. */
    public static final double[][] POLY_ALPS_LGM = PaleoGeometryRegistry.loadIceSheet("POLY_ALPS_LGM");

    /** Patagonian ice sheet polygon at LGM. */
    public static final double[][] POLY_PATAGONIA_LGM = PaleoGeometryRegistry.loadIceSheet("POLY_PATAGONIA_LGM");

    /** Beringia unglaciated steppe refuge polygon during LGM. */
    public static final double[][] POLY_BERINGIA_REFUGE = PaleoGeometryRegistry.loadIceSheet("POLY_BERINGIA_REFUGE");

    // =========================================================================
    // CONTINENTAL MIGRATION ARTERIES
    // =========================================================================

    /** Pacific Coastal Kelp Highway route across the rim of the Americas. */
    public static final double[][] ROUTE_PACIFIC_KELP_HIGHWAY = PaleoGeometryRegistry.loadRoute("ROUTE_PACIFIC_KELP_HIGHWAY");

    /** Continental interior ice-free corridor (opening ~13.8k to 12.5k BP). */
    public static final double[][] ROUTE_ICE_FREE_CORRIDOR = PaleoGeometryRegistry.loadRoute("ROUTE_ICE_FREE_CORRIDOR");

    /** Columbia-Snake River migration corridor. */
    public static final double[][] ROUTE_COLUMBIA_SNAKE = PaleoGeometryRegistry.loadRoute("ROUTE_COLUMBIA_SNAKE");

    /** Missouri River migration corridor. */
    public static final double[][] ROUTE_MISSOURI_RIVER = PaleoGeometryRegistry.loadRoute("ROUTE_MISSOURI_RIVER");

    /** Mississippi-Ohio confluence corridor. */
    public static final double[][] ROUTE_MISSISSIPPI_OHIO = PaleoGeometryRegistry.loadRoute("ROUTE_MISSISSIPPI_OHIO");

    /** Lower Mississippi River artery. */
    public static final double[][] ROUTE_LOWER_MISSISSIPPI = PaleoGeometryRegistry.loadRoute("ROUTE_LOWER_MISSISSIPPI");

    /** Southeastern coastal migration corridor. */
    public static final double[][] ROUTE_SOUTHEAST_FLORIDA = PaleoGeometryRegistry.loadRoute("ROUTE_SOUTHEAST_FLORIDA");

    /** Andean spine migration corridor. */
    public static final double[][] ROUTE_ANDES_CORRIDOR = PaleoGeometryRegistry.loadRoute("ROUTE_ANDES_CORRIDOR");

    /** Amazon mainstem artery. */
    public static final double[][] ROUTE_AMAZON_MAINSTEM = PaleoGeometryRegistry.loadRoute("ROUTE_AMAZON_MAINSTEM");

    /** Amazon-Madeira tributary artery. */
    public static final double[][] ROUTE_AMAZON_MADEIRA = PaleoGeometryRegistry.loadRoute("ROUTE_AMAZON_MADEIRA");

    /** Brazilian savanna corridor. */
    public static final double[][] ROUTE_BRAZIL_SAVANNA = PaleoGeometryRegistry.loadRoute("ROUTE_BRAZIL_SAVANNA");

    /** Beringia mammoth steppe corridor across Siberia, Chukotka and Alaska. */
    public static final double[][] ROUTE_BERINGIA_STEPPE_CORRIDOR = PaleoGeometryRegistry.loadRoute("ROUTE_BERINGIA_STEPPE_CORRIDOR");

    /** Southern coastal dispersal route out of Africa across the Indian Ocean rim to Sahul (~65,000–50,000 BP). */
    public static final double[][] ROUTE_OUT_OF_AFRICA_SOUTHERN_DISPERSAL = PaleoGeometryRegistry.loadRoute("ROUTE_OUT_OF_AFRICA_SOUTHERN_DISPERSAL");

    /** Levantine & Danubian expansion corridor into Europe (~45,000 BP Aurignacian). */
    public static final double[][] ROUTE_OUT_OF_AFRICA_NORTHERN_LEVANTINE = PaleoGeometryRegistry.loadRoute("ROUTE_OUT_OF_AFRICA_NORTHERN_LEVANTINE");

    /** Eurasian mammoth steppe highway across Central Asia to Lake Baikal and Yana (~45,000–25,000 BP). */
    public static final double[][] ROUTE_EURASIAN_STEPPE_MAMMOTH_HIGHWAY = PaleoGeometryRegistry.loadRoute("ROUTE_EURASIAN_STEPPE_MAMMOTH_HIGHWAY");

    /** Mediterranean coastal expansion artery (~45,000–40,000 BP). */
    public static final double[][] ROUTE_MEDITERRANEAN_COASTAL_EXPANSION = PaleoGeometryRegistry.loadRoute("ROUTE_MEDITERRANEAN_COASTAL_EXPANSION");

    /** East Asian coastal paleolithic expansion artery into Korea and Japan (~38,000 BP). */
    public static final double[][] ROUTE_EAST_ASIAN_COASTAL_EXPANSION = PaleoGeometryRegistry.loadRoute("ROUTE_EAST_ASIAN_COASTAL_EXPANSION");

    /** Trans-Saharan green paleocorridor across the Lake Mega-Chad and Ahaggar during humid phases. */
    public static final double[][] ROUTE_SAHARA_GREEN_PALEOCORRIDOR = PaleoGeometryRegistry.loadRoute("ROUTE_SAHARA_GREEN_PALEOCORRIDOR");

    /** Austronesian maritime voyaging expansion across Wallacea, Melanesia, Polynesia and Madagascar. */
    public static final double[][] ROUTE_AUSTRONESIAN_MARITIME_EXPANSION = PaleoGeometryRegistry.loadRoute("ROUTE_AUSTRONESIAN_MARITIME_EXPANSION");
}
