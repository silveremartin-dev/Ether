/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;

import java.util.List;

/**
 * Open-Channel River Hydrodynamics &amp; Floodplain Inundation Engine (Manning-Strickler Formula).
 * <p>
 * Models gravity-driven open-channel water velocity $v = \frac{1}{n} R_h^{2/3} S^{1/2}$ and alluvial
 * floodplain silt deposition using smooth ($C^\infty$) functions of continuous elevation $z$ and
 * meteoric/catchment runoff ({@code AGENTS.md} §3, §10.2), without discrete {@code Biome} slope switches.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class ManningStricklerHydrodynamicsEngine extends AbstractSimulationEngine {
    public ManningStricklerHydrodynamicsEngine() {
        super("ManningStricklerHydrodynamicsEngine", "ManningStricklerHydrodynamicsEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    /** Standard natural river channel Manning roughness coefficient ($\text{s}\cdot\text{m}^{-1/3}$). */
    public static final double MANNING_ROUGHNESS_N = 0.035;

    /**
     * Calculates open-channel flow velocity (m/s) using the Manning-Strickler equation.
     */
    public static double calculateFlowVelocity(double hydraulicRadiusM, double bedSlope, double manningN) {
        if (hydraulicRadiusM <= 0.0 || bedSlope <= 0.0 || manningN <= 0.0) {
            return 0.0;
        }
        double s = SmoothMath.softmax(1e-5, bedSlope, 1e4);
        double rh = SmoothMath.softmax(0.1, hydraulicRadiusM, 20.0);
        return (1.0 / manningN) * Math.pow(rh, 2.0 / 3.0) * Math.sqrt(s);
    }

    /**
     * Calculates river discharge $Q$ ($\text{m}^3/\text{s}$) for a rectangular channel of given width and depth.
     */
    public static double calculateDischarge(double widthM, double depthM, double bedSlope) {
        if (widthM <= 0.0 || depthM <= 0.0) return 0.0;
        double area = widthM * depthM;
        double wettedPerimeter = widthM + 2.0 * depthM;
        double rh = area / wettedPerimeter;
        double v = calculateFlowVelocity(rh, bedSlope, MANNING_ROUGHNESS_N);
        return v * area;
    }

    private int[] lowerCountCache;

    @Override
    public void reset() {
        lowerCountCache = null;
    }

    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null || buf.getCapacity() == 0) return;
        int n = buf.getCapacity();
        byte[] biomes = buf.getBiomes();
        float[] elevArr = buf.getElevation();
        float[] rainArr = buf.getRainfall();
        float[] waterArr = buf.getWaterResource();

        byte oceanOrd = (byte) Biome.OCEAN.ordinal();
        byte deepOceanOrd = (byte) Biome.DEEP_OCEAN.ordinal();

        int[] nbrs = buf.getNeighborIndexes();
        float[] riverDischArr = buf.getRiverDischarge();
        float[] socArr = buf.getSoilOrganicCarbon();
        float[] triArr = buf.getTerrainRuggedness();
        double dtSafe = Math.max(1.0e-4, dtYears);
        double waterRelax = 1.0 - Math.exp(-0.8 * dtSafe);

        // Precompute number of strictly lower land neighbors per cell (zero per-tick heap allocation via cached buffer)
        if (lowerCountCache == null || lowerCountCache.length != n) {
            lowerCountCache = new int[n];
        } else {
            java.util.Arrays.fill(lowerCountCache, 0);
        }
        int[] lowerCount = lowerCountCache;
        if (nbrs != null) {
            for (int j = 0; j < n; j++) {
                byte bj = biomes[j];
                if (bj == oceanOrd || bj == deepOceanOrd || elevArr[j] < 0.0f) continue;
                int jb = j * 6;
                if (jb + 6 > nbrs.length) continue;
                int cnt = 0;
                for (int d = 0; d < 6; d++) {
                    int nb = nbrs[jb + d];
                    if (nb >= 0 && nb < n && elevArr[nb] < elevArr[j] && biomes[nb] != oceanOrd && biomes[nb] != deepOceanOrd) {
                        cnt++;
                    }
                }
                lowerCount[j] = cnt;
            }
        }

        // Local H3 conservative downhill watershed routing
        for (int i = 0; i < n; i++) {
            byte b = biomes[i];
            if (b == oceanOrd || b == deepOceanOrd) continue;
            float elev = elevArr[i];
            if (elev < 0.0f) continue;

            double rainfall = Math.max(0.0, rainArr[i]);
            double upstreamRunoffMm = 0.0;
            double maxElevDropM = 0.0;
            int nbBase = i * 6;
            if (nbrs != null && nbBase + 6 <= nbrs.length) {
                for (int d = 0; d < 6; d++) {
                    int j = nbrs[nbBase + d];
                    if (j >= 0 && j < n && elevArr[j] > elev && biomes[j] != oceanOrd && biomes[j] != deepOceanOrd) {
                        double dropM = elevArr[j] - elev;
                        if (dropM > maxElevDropM) maxElevDropM = dropM;
                        double dropWeight = SmoothMath.sigmoid(dropM, 20.0, 15.0);
                        int split = Math.max(1, lowerCount[j]);
                        upstreamRunoffMm += (Math.max(0.0, rainArr[j]) * 0.35 * dropWeight) / split;
                    }
                }
            }
            double staticRiverQ = (riverDischArr != null && i < riverDischArr.length) ? Math.max(0.0, riverDischArr[i]) : 0.0;
            double lowlandFactor = 1.0 - SmoothMath.sigmoid(elev, 120.0, 40.0);
            double effectiveFlowRainfall = rainfall + upstreamRunoffMm;
            double cellDistM = Math.max(1000.0, Math.sqrt(Math.max(1.0, buf.getCellAreaKm2(i))) * 1000.0);
            double localTriSlope = (triArr != null && i < triArr.length && triArr[i] > 0.0f) ? (triArr[i] / 5000.0) : 0.0;
            double slope = Math.clamp(Math.max(0.0004, Math.max(maxElevDropM / cellDistM, localTriSlope)), 0.0004, 0.05);
            double estimatedDepth = SmoothMath.softmax(0.5, (effectiveFlowRainfall / 1000.0) * 3.0, 4.0);
            double estimatedWidth = SmoothMath.softmax(10.0, Math.sqrt(Math.max(0.0, effectiveFlowRainfall)) * 2.5, 0.5);
            double dischargeQ = Math.max(staticRiverQ, calculateDischarge(estimatedWidth, estimatedDepth, slope));
            double overbankGate = SmoothMath.sigmoid(dischargeQ, 50.0, 15.0) * lowlandFactor;
            if (overbankGate > 0.01) {
                double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buf, i));
                if (socArr != null && i < socArr.length) {
                    double socDeposit = 2.0 * Math.tanh(dischargeQ * 0.002 * dtSafe) * overbankGate;
                    socArr[i] = (float) Math.min(120.0, socArr[i] + socDeposit);
                }
                double alluvialWater = SmoothMath.softmin(1000.0 * areaScale, dischargeQ * 2.5 * areaScale * overbankGate, 0.02);
                if (alluvialWater > waterArr[i]) {
                    waterArr[i] = (float) (waterArr[i] + (alluvialWater - waterArr[i]) * waterRelax);
                }
            }
        }
    }
}
