/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.model;

import com.uber.h3core.AreaUnit;
import com.uber.h3core.H3Core;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.h3.H3Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Single authoritative geodesic spherical and 3D topographic surface area helper across H3 hexagonal/pentagonal
 * meshes ($r \in \{0,\dots,15\}$), equirectangular rasters, and planetary bodies.
 *
 * <p>Enforces Architectural Contract 3 ({@code AGENTS.md} §3.3):
 * <ul>
 *   <li><b>Exact Spherical Geodesic Cell Solid Angle</b>: Evaluates individual H3 cell spherical Girard excess
 *       solid angle $\Omega(h) = \text{cellArea}(h, \text{rads}^2)$ via Uber H3 Core, accounting for icosahedral
 *       face-center vs. vertex curvature variation ($\sim 1.98\times$) and the 12 icosahedral pentagons across
 *       all resolutions $0 \dots 15$:
 *       $$A_{\text{sph}}(h, R) = \Omega(h) \cdot R^2$$</li>
 *   <li><b>Spherical Equirectangular Quadrangle Conservation</b>: Uses the identical WGS84 authalic Earth radius
 *       $R_{\oplus} = 6\,371.007180918475\text{ km}$ for pixel solid angles
 *       $\Omega_{\text{px}}(y) = \frac{2\pi}{W}(\sin\phi_+ - \sin\phi_-)$, guaranteeing exact planetary closure
 *       $\sum_{h \in \mathcal{H}_r} A_{\text{sph}}(h) \equiv \sum_{y,x} A_{\text{px}}(y) \equiv 4\pi R^2$.</li>
 *   <li><b>3D Topographic Slope Surface Expansion</b>: Separates horizontal 2D spherical footprint $A_{\text{sph}}$
 *       from 3D inclined terrain surface $A_{3\text{D}} = A_{\text{sph}} \sqrt{1 + 0.15\,\operatorname{softplus}(f_{\text{move}}; 1.0, 5.0)^{1.8}}$.</li>
 * </ul>
 * Hardcoded cell areas (such as {@code 36.13}, {@code 100.0}, {@code 1770.49}, or {@code 12393.43}) are strictly
 * forbidden outside this class.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.1.0-academic
 */
public final class SpatialSurfaceHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(SpatialSurfaceHelper.class);

    /** Exact WGS84 authalic sphere radius ($\text{km}$) used by Uber H3 v4 geodesic integration. */
    public static final double EARTH_AUTHALIC_RADIUS_KM = 6371.007180918475;

    /** Canonical Earth H3 Resolution 4 normalization reference area ($\text{km}^2$) for stoichiometric scaling ratios. */
    public static final double CANONICAL_EARTH_RES4_AREA_KM2 = 1770.49;

    /** Minimum numerical cell area guard ($\text{km}^2$) preventing division-by-zero on micro-resolutions ($r = 15$). */
    public static final double MIN_SAFE_CELL_AREA_KM2 = 1.0e-7;

    /**
     * Authoritative Uber H3 v4 authalic mean hexagon areas ($\text{km}^2$) for resolutions $0 \dots 15$,
     * used strictly when no concrete 64-bit H3 cell index is available.
     */
    private static final double[] H3_AUTHALIC_AVG_HEX_AREA_KM2 = initAuthalicHexagonAreaTable();

    private SpatialSurfaceHelper() {
        // Pure static geodesic surface authority
    }

    private static double[] initAuthalicHexagonAreaTable() {
        double[] fallback = {
            4357449.416078381, 609788.441794133, 86801.780398997, 12393.434655088,
            1770.347654491, 252.903858182, 36.129062164, 5.161293360,
            0.737327598, 0.105332513, 0.015047502, 0.002149643,
            0.000307092, 0.000043870, 0.000006267, 0.000000895
        };
        try {
            H3Core h3 = H3Service.getInstance().getH3();
            double r2 = EARTH_AUTHALIC_RADIUS_KM * EARTH_AUTHALIC_RADIUS_KM;
            for (int r = 0; r <= 15; r++) {
                double rads2 = h3.getHexagonAreaAvg(r, AreaUnit.rads2);
                if (rads2 > 0.0 && Double.isFinite(rads2)) {
                    fallback[r] = rads2 * r2;
                }
            }
        } catch (RuntimeException ex) {
            LOGGER.debug("Using analytical authalic H3 area table fallback: {}", ex.getMessage());
        }
        return fallback;
    }

    /**
     * Resolves the effective planetary radius in kilometers, defaulting to {@link #EARTH_AUTHALIC_RADIUS_KM}
     * when {@code planetRadiusKm <= 0} or close to nominal Earth ($6\,371\text{ km}$).
     *
     * @param planetRadiusKm planetary mean radius in kilometers
     * @return strictly positive planetary radius in kilometers
     */
    public static double resolveEffectivePlanetRadiusKm(double planetRadiusKm) {
        if (planetRadiusKm <= 0.0 || !Double.isFinite(planetRadiusKm)
                || Math.abs(planetRadiusKm - PhysicalConstants.EARTH_RADIUS_KM) < 1.0) {
            return EARTH_AUTHALIC_RADIUS_KM;
        }
        return Math.max(1.0, planetRadiusKm);
    }

    /**
     * Computes the spherical surface scaling factor $(R / R_{\oplus})^2$ for a planetary body.
     *
     * @param planetRadiusKm planetary mean radius in kilometers ($\le 0$ defaults to Earth)
     * @return dimensionless spherical surface area ratio relative to Earth
     */
    public static double computePlanetarySurfaceScale(double planetRadiusKm) {
        double rEff = resolveEffectivePlanetRadiusKm(planetRadiusKm);
        double ratio = rEff / EARTH_AUTHALIC_RADIUS_KM;
        return Math.max(1.0e-4, ratio * ratio);
    }

    /**
     * Extracts the embedded Uber H3 resolution level ($0 \dots 15$) from a 64-bit H3 index.
     * Defaults to canonical Resolution 4 when the index is uninitialized ({@code 0L}).
     *
     * @param h3Index 64-bit H3 index
     * @return H3 resolution in $[0, 15]$
     */
    public static int extractH3Resolution(long h3Index) {
        if (h3Index == 0L) {
            return 4;
        }
        int res = (int) ((h3Index >>> 52) & 0x0FL);
        return (res >= 0 && res <= 15) ? res : 4;
    }

    /**
     * Resolves the exact 2D spherical geodesic footprint area ($\text{km}^2$) of a specific H3 cell
     * (hexagon or icosahedral pentagon) at any resolution $0 \dots 15$ on a sphere of radius {@code planetRadiusKm}:
     * $$A_{\text{sph}}(h, R) = \Omega(h) \cdot R^2$$
     * Falls back deterministically to {@link #CANONICAL_EARTH_RES4_AREA_KM2} when {@code h3Index == 0L}
     * (synthetic unit micro-buffers), or to the authalic resolution mean if {@code h3Index} is non-H3.
     *
     * @param h3Index        64-bit H3 cell index
     * @param planetRadiusKm planetary radius in kilometers ($\le 0$ defaults to Earth)
     * @return exact spherical geodesic cell surface area in $\text{km}^2$
     */
    public static double resolveSphericalCellAreaKm2(long h3Index, double planetRadiusKm) {
        double scale = computePlanetarySurfaceScale(planetRadiusKm);
        if (h3Index == 0L) {
            return Math.max(MIN_SAFE_CELL_AREA_KM2, CANONICAL_EARTH_RES4_AREA_KM2 * scale);
        }
        int mode = (int) ((h3Index >>> 59) & 0x0FL);
        if (mode == 1) {
            try {
                H3Core h3 = H3Service.getInstance().getH3();
                if (h3.isValidCell(h3Index)) {
                    double rEff = resolveEffectivePlanetRadiusKm(planetRadiusKm);
                    double rads2 = h3.cellArea(h3Index, AreaUnit.rads2);
                    if (rads2 > 0.0 && Double.isFinite(rads2)) {
                        return Math.max(MIN_SAFE_CELL_AREA_KM2, rads2 * rEff * rEff);
                    }
                }
            } catch (RuntimeException ex) {
                LOGGER.debug("Falling back to authalic mean area for h3Index {}: {}", h3Index, ex.getMessage());
            }
        }
        int res = extractH3Resolution(h3Index);
        return Math.max(MIN_SAFE_CELL_AREA_KM2, resolveCellAreaKm2(res) * scale);
    }

    /**
     * Alias for {@link #resolveSphericalCellAreaKm2(long, double)}: horizontal 2D spherical footprint
     * without 3D topographic mountain slope expansion.
     *
     * @param h3Index        64-bit H3 cell index
     * @param planetRadiusKm planetary radius in kilometers
     * @return 2D spherical geodesic cell area in $\text{km}^2$
     */
    public static double resolvePlanarCellAreaKm2(long h3Index, double planetRadiusKm) {
        return resolveSphericalCellAreaKm2(h3Index, planetRadiusKm);
    }

    /**
     * Resolves the canonical Earth authalic mean hexagon area ($\text{km}^2$) for a given H3 resolution ($0 \dots 15$).
     *
     * @param h3Resolution H3 resolution level ($0 \dots 15$)
     * @return authalic mean hexagon area on Earth in $\text{km}^2$
     */
    public static double resolveCellAreaKm2(int h3Resolution) {
        if (h3Resolution < 0) {
            return H3_AUTHALIC_AVG_HEX_AREA_KM2[0];
        }
        if (h3Resolution <= 15) {
            return H3_AUTHALIC_AVG_HEX_AREA_KM2[h3Resolution];
        }
        return Math.max(MIN_SAFE_CELL_AREA_KM2,
                H3_AUTHALIC_AVG_HEX_AREA_KM2[15] * Math.pow(7.0, 15 - h3Resolution));
    }

    /**
     * Resolves the 2D spherical geodesic cell area ($\text{km}^2$) from an array of 64-bit H3 indices.
     *
     * @param h3Indexes array of 64-bit H3 identifiers
     * @param index     slot index
     * @return spherical cell area in $\text{km}^2$
     */
    public static double resolveCellAreaKm2(long[] h3Indexes, int index) {
        long idx = (h3Indexes != null && index >= 0 && index < h3Indexes.length) ? h3Indexes[index] : 0L;
        return resolveSphericalCellAreaKm2(idx, 0.0);
    }

    /**
     * Resolves the effective 3D topographic surface area ($\text{km}^2$) of an {@link H3Cell}, combining
     * exact 2D spherical geodesic footprint with $C^\infty$ slope expansion:
     * $$A_{3\text{D}}(h, R) = A_{\text{sph}}(h, R) \cdot \sqrt{1 + 0.15 \cdot \operatorname{softplus}(f_{\text{move}}; 1.0, 5.0)^{1.8}}$$
     *
     * @param cell           source H3 cell
     * @param planetRadiusKm planetary radius in kilometers ($\le 0$ defaults to Earth)
     * @return effective 3D inclined cell surface area in $\text{km}^2$
     */
    public static double resolveEffectiveCellAreaKm2(H3Cell cell, double planetRadiusKm) {
        if (cell == null) {
            return CANONICAL_EARTH_RES4_AREA_KM2 * computePlanetarySurfaceScale(planetRadiusKm);
        }
        long h3Idx = cell.getH3Index() != null ? cell.getH3Index() : 0L;
        double sphericalBaseKm2 = resolveSphericalCellAreaKm2(h3Idx, planetRadiusKm);
        double friction = cell.getMovementFrictionOr(1.0);
        double excessFriction = SmoothMath.softplus(friction, 1.0, 5.0);
        double slopeFactor3D = Math.sqrt(1.0 + 0.15 * Math.pow(excessFriction, 1.8));
        return Math.max(MIN_SAFE_CELL_AREA_KM2, sphericalBaseKm2 * slopeFactor3D);
    }

    /**
     * Resolves the authoritative 2D spherical surface area ($\text{km}^2$) of cell {@code index} in {@link WorldBuffer}.
     * Reads the precomputed {@code cellAreaKm2} array in $O(1)$, falling back deterministically to {@link #resolveSphericalCellAreaKm2}.
     *
     * @param buffer source world buffer
     * @param index  cell slot index
     * @return strictly positive spherical cell surface area in $\text{km}^2$
     */
    public static double resolveCellAreaKm2(WorldBuffer buffer, int index) {
        if (buffer == null || index < 0 || index >= buffer.getCapacity()) {
            return CANONICAL_EARTH_RES4_AREA_KM2;
        }
        float[] areas = buffer.getCellAreaKm2Array();
        if (areas != null && index < areas.length && areas[index] > 0.0f && Float.isFinite(areas[index])) {
            return Math.max(MIN_SAFE_CELL_AREA_KM2, areas[index]);
        }
        long[] h3 = buffer.getH3Indexes();
        long idx = (h3 != null && index < h3.length) ? h3[index] : 0L;
        return resolveSphericalCellAreaKm2(idx, buffer.getPlanetRadiusKm());
    }

    /**
     * Resolves the arithmetic mean spherical cell surface area ($\text{km}^2$) across a {@link WorldBuffer}.
     *
     * @param buffer source world buffer
     * @return mean spherical cell surface area in $\text{km}^2$
     */
    public static double resolveMeanCellAreaKm2(WorldBuffer buffer) {
        if (buffer == null || buffer.getCapacity() <= 0) {
            return CANONICAL_EARTH_RES4_AREA_KM2;
        }
        float[] areas = buffer.getCellAreaKm2Array();
        if (areas != null && areas.length > 0 && areas[0] > 0.0f) {
            double sum = 0.0;
            int valid = 0;
            for (float a : areas) {
                if (a > 0.0f && Float.isFinite(a)) {
                    sum += a;
                    valid++;
                }
            }
            if (valid > 0) {
                return Math.max(MIN_SAFE_CELL_AREA_KM2, sum / valid);
            }
        }
        long[] h3 = buffer.getH3Indexes();
        long first = (h3 != null && h3.length > 0) ? h3[0] : 0L;
        return resolveSphericalCellAreaKm2(first, buffer.getPlanetRadiusKm());
    }

    /**
     * Integrates exact spherical territory area ($\text{km}^2$) across all inhabited cells in {@link WorldBuffer}.
     *
     * @param buffer source world buffer
     * @return sum of spherical areas of cells with {@code humanPopulation > 0} in $\text{km}^2$
     */
    public static double resolveOccupiedTerritoryAreaKm2(WorldBuffer buffer) {
        if (buffer == null || buffer.getHumanPopulation() == null) {
            return 0.0;
        }
        float[] pop = buffer.getHumanPopulation();
        double sumArea = 0.0;
        int n = Math.min(pop.length, buffer.getCapacity());
        for (int i = 0; i < n; i++) {
            if (pop[i] > 0.0f) {
                sumArea += resolveCellAreaKm2(buffer, i);
            }
        }
        return sumArea;
    }

    /**
     * Computes living human population density ($\text{individuals/km}^2$) for cell {@code index}.
     *
     * @param buffer source world buffer
     * @param index  cell slot index
     * @return human population density in $\text{individuals/km}^2$
     */
    public static double resolvePopulationDensityPerKm2(WorldBuffer buffer, int index) {
        if (buffer == null || buffer.getHumanPopulation() == null || index < 0 || index >= buffer.getCapacity()) {
            return 0.0;
        }
        double pop = Math.max(0.0, buffer.getHumanPopulation()[index]);
        return pop / resolveCellAreaKm2(buffer, index);
    }

    /**
     * Computes intensive areal density ($X / A_i$) of an extensive cell quantity over cell {@code index}.
     *
     * @param buffer            source world buffer
     * @param index             cell slot index
     * @param extensiveQuantity extensive cell stock or flux
     * @return areal density per $\text{km}^2$
     */
    public static double resolveArealDensityPerKm2(WorldBuffer buffer, int index, double extensiveQuantity) {
        return extensiveQuantity / resolveCellAreaKm2(buffer, index);
    }

    /**
     * Computes the dimensionless cell area ratio relative to canonical Earth H3 Resolution 4 ($1\,770.49\text{ km}^2$).
     *
     * @param buffer source world buffer
     * @param index  cell slot index
     * @return dimensionless area scale factor $A_i / 1770.49$
     */
    public static double resolveAreaScaleVsRes4(WorldBuffer buffer, int index) {
        return resolveCellAreaKm2(buffer, index) / CANONICAL_EARTH_RES4_AREA_KM2;
    }

    /**
     * Computes the exact spherical quadrangle surface area ($\text{km}^2$) of an equirectangular raster pixel
     * at row {@code y} ($0$ at $+90^\circ\text{N}$) in a global $[-180^\circ, 180^\circ] \times [-90^\circ, 90^\circ]$ grid:
     * $$A_{\text{px}}(y, W, H, R) = \frac{2\pi}{W}\, R^2 \big(\sin\phi_+(y) - \sin\phi_-(y)\big)$$
     *
     * @param y              pixel row index in $[0, \text{height}-1]$
     * @param width          raster width in pixels
     * @param height         raster height in pixels
     * @param planetRadiusKm planetary radius in kilometers ($\le 0$ defaults to Earth)
     * @return exact spherical quadrangle area in $\text{km}^2$
     */
    public static double computeSphericalPixelAreaKm2(int y, int width, int height, double planetRadiusKm) {
        if (width <= 0 || height <= 0 || y < 0 || y >= height) {
            return 0.0;
        }
        double phiTop = Math.PI * 0.5 - ((double) y / height) * Math.PI;
        double phiBot = Math.PI * 0.5 - ((double) (y + 1) / height) * Math.PI;
        double sinSpan = Math.max(0.0, Math.sin(phiTop) - Math.sin(phiBot));
        double dLonRad = (2.0 * Math.PI) / width;
        double rEff = resolveEffectivePlanetRadiusKm(planetRadiusKm);
        return rEff * rEff * dLonRad * sinSpan;
    }
}
