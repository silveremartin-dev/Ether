/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Dynamic Albedo, Orbital Precession (Green Sahara) & Climate Disaster Engine.
 * Modifies local surface albedo, orbital precession cycles, and climate catastrophe events:
 * <ul>
 *   <li><b>Humid Periods / Green Sahara (Orbital Precession)</b>: Simulates Milankovitch precession cycles
 *       (21,000-year cycle). Peak orbital insolation intensifies sub-tropical monsoons, transforming continental
 *       deserts (12°N to 30°N) into fertile grassland/savanna and filling mega-lakes & aquifers.</li>
 *   <li><b>Climate Disasters</b>:
 *       <ul>
 *         <li><b>Volcanic Winter</b>: Stratospheric SO₂ aerosol cooling lowering global temperatures.</li>
 *         <li><b>Floods & Megastorms</b>: Coastal surges damaging infrastructure and triggering water-borne diseases.</li>
 *       </ul>
 *   </li>
 *   <li><b>Ice-Albedo & Vegetation-Albedo Feedback</b>: Vegetation expansion lowers albedo, amplifying local warming/humidity; ice cover increases albedo, cooling.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class AlbedoClimateEngine extends AbstractSimulationEngine {
    /** Pending event-injected stratospheric soot optical depth (tau) synced into WorldBuffer on next tick. */
    private static volatile double globalSootOpticalDepth = 0.0;
    /** Pending event-injected stratospheric SO2 aerosol loading (Tg, Crutzen 2006) synced into WorldBuffer on next tick. */
    private static volatile double globalSaiAerosolLoadingTg = 0.0;

    public static double getGlobalSootOpticalDepth() { return globalSootOpticalDepth; }
    public static void setGlobalSootOpticalDepth(double tau) { globalSootOpticalDepth = Math.clamp(tau, 0.0, 15.0); }
    public static double getGlobalSaiAerosolLoadingTg() { return globalSaiAerosolLoadingTg; }
    public static void setGlobalSaiAerosolLoadingTg(double tg) { globalSaiAerosolLoadingTg = Math.clamp(tg, 0.0, 200.0); }

    public static void resetAtmosphericForcing() {
        globalSootOpticalDepth = 0.0;
        globalSaiAerosolLoadingTg = 0.0;
    }

    /** Per-instance baseline albedo cache captured at t0 so empirical WorldClim temperatures have zero t0 drift. */
    private float[] baselineAlbedoCache;
    private double t0GhgShiftC = Double.NaN;
    private double t0OrbitalShiftC = Double.NaN;

    @Override
    public void reset() {
        resetAtmosphericForcing();
        baselineAlbedoCache = null;
        t0GhgShiftC = Double.NaN;
        t0OrbitalShiftC = Double.NaN;
    }
    public AlbedoClimateEngine() {
        super("AlbedoClimateEngine", "AlbedoClimateEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null || buf.getCapacity() == 0) return;
        int n = buf.getCapacity();
        double dtSafe = Math.max(0.0001, dtYears);
        double thermalRelaxationFactor = 1.0 - Math.exp(-dtSafe / 2.0);

        float[] elevArr = buf.getElevation();
        byte[] biomes = buf.getBiomes();
        float[] rainArr = buf.getRainfall();
        float[] tempArr = buf.getTemperature();
        float[] bioNatArr = buf.getBiomassNatural();
        float[] latArr = buf.getLatitudes();
        float[] lngArr = buf.getLongitudes();
        long[] h3Arr = buf.getH3Indexes();

        byte oceanOrd = (byte) Biome.OCEAN.ordinal();
        byte deepOceanOrd = (byte) Biome.DEEP_OCEAN.ordinal();

        // Consume any one-shot static forcing injection into WorldBuffer and clear static hooks to prevent cross-run leakage
        double tau = Math.max(buf.getStratosphericSootOpticalDepth(), globalSootOpticalDepth);
        double saiTg = Math.max(buf.getStratosphericAerosolLoadingTg(), globalSaiAerosolLoadingTg);
        globalSootOpticalDepth = 0.0;
        globalSaiAerosolLoadingTg = 0.0;
        double aerosolCooling = 0.0;
        if (tau > 0.001) {
            double transmittance = Math.exp(-0.85 * tau);
            aerosolCooling += -12.0 * (1.0 - transmittance);
            double nextTau = tau * Math.exp(-0.693 * dtSafe);
            buf.setStratosphericSootOpticalDepth(nextTau);
        }
        if (saiTg > 0.001) {
            aerosolCooling += -Math.min(4.5, 0.30 * saiTg);
            double nextSai = saiTg * Math.exp(-0.50 * dtSafe);
            buf.setStratosphericAerosolLoadingTg(nextSai);
        }

        if (baselineAlbedoCache == null || baselineAlbedoCache.length != n) {
            baselineAlbedoCache = new float[n];
            java.util.Arrays.fill(baselineAlbedoCache, Float.NaN);
        }

        // Unified single surface temperature integrator: sums GHG + polar-amplified Milankovitch + AMOC + albedo + aerosols
        // Relative to t0 baseline offsets so empirical non-Holocene t0 rasters (e.g. LGM 185 ppm or 2025 420 ppm) never jump at t0.
        float[] baseTempArr = buf.getBaselineTemperature();
        double rawGhgShiftC = buf.getGlobalGreenhouseDeltaTC();
        double rawOrbitalShiftC = buf.getGlobalOrbitalDeltaTC();
        if (Double.isNaN(t0GhgShiftC)) {
            t0GhgShiftC = rawGhgShiftC;
        }
        if (Double.isNaN(t0OrbitalShiftC)) {
            t0OrbitalShiftC = rawOrbitalShiftC;
        }
        double ghgShiftC = rawGhgShiftC - t0GhgShiftC;
        double orbitalShiftC = rawOrbitalShiftC - t0OrbitalShiftC;
        double amocNorthShiftC = buf.getGlobalAmocNorthShiftC();
        double amocSouthShiftC = buf.getGlobalAmocSouthShiftC();
        boolean hasAmocShift = Math.abs(amocNorthShiftC) > 1.0e-4 || Math.abs(amocSouthShiftC) > 1.0e-4;

        for (int i = 0; i < n; i++) {
            float elev = elevArr[i];
            byte biome = biomes[i];
            boolean isOcean = (elev <= 0.0f || biome == oceanOrd || biome == deepOceanOrd);

            double currentTemp = tempArr[i];
            if (Float.isNaN(baseTempArr[i])) {
                baseTempArr[i] = (float) currentTemp;
            }
            double baselineTemp = baseTempArr[i];

            double lat = 0.0;
            double lng = 0.0;
            if (h3Arr != null && h3Arr[i] != 0L) {
                float cachedLat = latArr[i];
                if (!Float.isNaN(cachedLat)) {
                    lat = cachedLat;
                    lng = Float.isNaN(lngArr[i]) ? 0.0 : lngArr[i];
                } else {
                    lat = buf.getLatitude(i);
                    lng = buf.getLongitude(i);
                }
            }
            double polarAmp = 0.5 + 1.0 * (1.0 - Math.cos(Math.toRadians(lat)));
            double localOrbitalShift = orbitalShiftC * polarAmp;

            double localAmocShift = 0.0;
            if (hasAmocShift) {
                if (lat >= 10.0 && lng >= -125.0 && lng <= 95.0) {
                    double nw = org.ether.society.core.math.SmoothMath.sigmoid(lat, 40.0, 4.0)
                            * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(lat, 75.0, 4.0))
                            * org.ether.society.core.math.SmoothMath.sigmoid(lng, -65.0, 8.0)
                            * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(lng, 35.0, 8.0));
                    localAmocShift = amocNorthShiftC * nw;
                } else if (lat <= 10.0 && lng >= -140.0 && lng <= 110.0) {
                    double sw = org.ether.society.core.math.SmoothMath.sigmoid(lat, -70.0, 5.0)
                            * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(lat, -30.0, 5.0))
                            * org.ether.society.core.math.SmoothMath.sigmoid(lng, -60.0, 10.0)
                            * (1.0 - org.ether.society.core.math.SmoothMath.sigmoid(lng, 30.0, 10.0));
                    localAmocShift = amocSouthShiftC * sw;
                }
            }

            double albedoAnomaly = 0.0;
            if (!isOcean) {
                double bioNat = bioNatArr[i];
                double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buf, i));
                double rain = rainArr[i];
                double aridWeight = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(rain, 250.0, 80.0);
                double vegAlbedo = Math.max(0.12, 0.25 - 0.10 * Math.tanh(bioNat / (500.0 * areaScale)));
                double landAlbedo = aridWeight * 0.35 + (1.0 - aridWeight) * vegAlbedo;
                // Smooth C^infty snow/ice-albedo feedback below 0 C
                double snowWeight = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(currentTemp, 0.0, 2.5);
                double albedo = snowWeight * 0.65 + (1.0 - snowWeight) * landAlbedo;
                if (Float.isNaN(baselineAlbedoCache[i])) {
                    baselineAlbedoCache[i] = (float) albedo;
                }
                albedoAnomaly = (baselineAlbedoCache[i] - albedo) * 6.0;
            }

            double targetTemp = baselineTemp + ghgShiftC + localOrbitalShift + localAmocShift + albedoAnomaly + aerosolCooling;
            double updatedTemp = currentTemp + (targetTemp - currentTemp) * thermalRelaxationFactor;
            tempArr[i] = (float) Math.clamp(updatedTemp, -250.0, 600.0);
        }
    }
}
