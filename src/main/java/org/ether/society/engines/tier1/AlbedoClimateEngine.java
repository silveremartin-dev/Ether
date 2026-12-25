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
    /** Pending Northern Hemisphere stratospheric aerosol/soot optical depth (tau_NH). */
    private static volatile double globalSootOpticalDepthNorth = 0.0;
    /** Pending Southern Hemisphere stratospheric aerosol/soot optical depth (tau_SH). */
    private static volatile double globalSootOpticalDepthSouth = 0.0;
    /** Pending event-injected AMOC North Atlantic cooling pulse (°C) synced into WorldBuffer on next tick. */
    private static volatile double pendingAmocNorthPulseC = 0.0;
    /** Pending event-injected AMOC Southern Ocean bipolar seesaw pulse (°C) synced into WorldBuffer on next tick. */
    private static volatile double pendingAmocSouthPulseC = 0.0;
    /** Pending event-injected stratospheric SO2 aerosol loading (Tg, Crutzen 2006) synced into WorldBuffer on next tick. */
    private static volatile double globalSaiAerosolLoadingTg = 0.0;

    public static double getGlobalSootOpticalDepth() { return globalSootOpticalDepth; }
    public static double getGlobalSootOpticalDepthNorth() { return globalSootOpticalDepthNorth; }
    public static double getGlobalSootOpticalDepthSouth() { return globalSootOpticalDepthSouth; }
    public static void setGlobalSootOpticalDepth(double tau) {
        double clamped = Math.clamp(tau, 0.0, 15.0);
        globalSootOpticalDepth = clamped;
        globalSootOpticalDepthNorth = clamped;
        globalSootOpticalDepthSouth = clamped;
    }

    /**
     * Injects stratospheric optical depth anchored to the event epicenter latitude \(\phi_0\).
     * Tropical injections (\(|\phi_0| < 25^\circ\)) enter the Brewer-Dobson upwelling and mix
     * symmetrically across both hemispheres; extra-tropical injections (\(|\phi_0| \ge 25^\circ\))
     * circulate zonally around the source hemisphere while the ITCZ barrier damps cross-equatorial
     * transport (\(\sim 85\%\) source hemisphere, \(\sim 15\%\) opposite hemisphere), conserving
     * global mean optical depth \(\frac{1}{2}(\Delta\tau_{\text{NH}} + \Delta\tau_{\text{SH}}) = \Delta\tau\).
     *
     * @param deltaTauGlobal global-mean stratospheric optical depth increment (\(\ge 0\))
     * @param epicenterLatDeg event epicenter latitude in degrees (\([-90, +90]\))
     */
    public static void addHemisphericStratosphericOpticalDepth(double deltaTauGlobal, double epicenterLatDeg) {
        if (deltaTauGlobal <= 0.0) return;
        double cosLat = Math.cos(Math.toRadians(Math.clamp(epicenterLatDeg, -90.0, 90.0)));
        double tropicalWeight = cosLat * cosLat * cosLat * cosLat;
        double sourceFrac = 0.50 * tropicalWeight + 0.85 * (1.0 - tropicalWeight);
        double oppFrac = 1.0 - sourceFrac;
        double dNorth = (epicenterLatDeg >= 0.0) ? (2.0 * sourceFrac * deltaTauGlobal) : (2.0 * oppFrac * deltaTauGlobal);
        double dSouth = (epicenterLatDeg >= 0.0) ? (2.0 * oppFrac * deltaTauGlobal) : (2.0 * sourceFrac * deltaTauGlobal);
        globalSootOpticalDepthNorth = Math.clamp(globalSootOpticalDepthNorth + dNorth, 0.0, 15.0);
        globalSootOpticalDepthSouth = Math.clamp(globalSootOpticalDepthSouth + dSouth, 0.0, 15.0);
        globalSootOpticalDepth = 0.5 * (globalSootOpticalDepthNorth + globalSootOpticalDepthSouth);
    }

    /**
     * Injects a bipolar AMOC thermohaline slowdown pulse (e.g., Younger Dryas or 8.2 ka BP freshwater meltwater pulse).
     *
     * @param northShiftC North Atlantic cooling anomaly (°C, negative)
     * @param southShiftC Southern Ocean bipolar seesaw anomaly (°C, positive)
     */
    public static void addAmocEventForcing(double northShiftC, double southShiftC) {
        pendingAmocNorthPulseC = Math.clamp(pendingAmocNorthPulseC + northShiftC, -12.0, 6.0);
        pendingAmocSouthPulseC = Math.clamp(pendingAmocSouthPulseC + southShiftC, -6.0, 6.0);
    }

    public static double getGlobalSaiAerosolLoadingTg() { return globalSaiAerosolLoadingTg; }
    public static void setGlobalSaiAerosolLoadingTg(double tg) { globalSaiAerosolLoadingTg = Math.clamp(tg, 0.0, 200.0); }

    public static void resetAtmosphericForcing() {
        globalSootOpticalDepth = 0.0;
        globalSootOpticalDepthNorth = 0.0;
        globalSootOpticalDepthSouth = 0.0;
        pendingAmocNorthPulseC = 0.0;
        pendingAmocSouthPulseC = 0.0;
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
        double tauNorth = Math.max(buf.getStratosphericSootOpticalDepthNorth(), globalSootOpticalDepthNorth);
        double tauSouth = Math.max(buf.getStratosphericSootOpticalDepthSouth(), globalSootOpticalDepthSouth);
        if (tauNorth <= 0.0 && tauSouth <= 0.0) {
            double legacyTau = Math.max(buf.getStratosphericSootOpticalDepth(), globalSootOpticalDepth);
            tauNorth = legacyTau;
            tauSouth = legacyTau;
        }
        double saiTg = Math.max(buf.getStratosphericAerosolLoadingTg(), globalSaiAerosolLoadingTg);
        if (Math.abs(pendingAmocNorthPulseC) > 1.0e-4 || Math.abs(pendingAmocSouthPulseC) > 1.0e-4) {
            buf.setGlobalAmocNorthShiftC(buf.getGlobalAmocNorthShiftC() + pendingAmocNorthPulseC);
            buf.setGlobalAmocSouthShiftC(buf.getGlobalAmocSouthShiftC() + pendingAmocSouthPulseC);
            pendingAmocNorthPulseC = 0.0;
            pendingAmocSouthPulseC = 0.0;
        }
        globalSootOpticalDepth = 0.0;
        globalSootOpticalDepthNorth = 0.0;
        globalSootOpticalDepthSouth = 0.0;
        globalSaiAerosolLoadingTg = 0.0;

        // Cross-equatorial Brewer-Dobson stratospheric mixing (tau_mix ~ 2 yr) + gravitational settling decay (half-life ~ 1 yr)
        boolean hasStratosphericSoot = (tauNorth > 0.001 || tauSouth > 0.001);
        if (hasStratosphericSoot) {
            double tauMean = 0.5 * (tauNorth + tauSouth);
            double mixFactor = Math.exp(-0.50 * dtSafe);
            double settleFactor = Math.exp(-0.693 * dtSafe);
            double nextNorth = (tauMean + (tauNorth - tauMean) * mixFactor) * settleFactor;
            double nextSouth = (tauMean + (tauSouth - tauMean) * mixFactor) * settleFactor;
            buf.setHemisphericStratosphericOpticalDepth(nextNorth, nextSouth);
        }
        double saiCooling = 0.0;
        if (saiTg > 0.001) {
            saiCooling = -Math.min(4.5, 0.30 * saiTg);
            double nextSai = saiTg * Math.exp(-0.50 * dtSafe);
            buf.setStratosphericAerosolLoadingTg(nextSai);
        }

        if (baselineAlbedoCache == null || baselineAlbedoCache.length != n) {
            baselineAlbedoCache = new float[n];
            java.util.Arrays.fill(baselineAlbedoCache, Float.NaN);
        }

        // Unified single surface temperature integrator: sums GHG + polar-amplified Milankovitch + AMOC + albedo + aerosols
        // Relative to t0 baseline offsets so empirical non-Holocene t0 rasters (e.g. -8000 BCE) never jump at t0.
        // Order-invariant orbital offset: capture t0OrbitalShiftC strictly upon first value published by MilankovitchOrbitalEngine.
        float[] baseTempArr = buf.getBaselineTemperature();
        double rawGhgShiftC = buf.getGlobalGreenhouseDeltaTC();
        if (Double.isNaN(t0GhgShiftC)) {
            t0GhgShiftC = rawGhgShiftC;
        }
        double ghgShiftC = rawGhgShiftC - t0GhgShiftC;
        double orbitalShiftC = 0.0;
        if (buf.isOrbitalDeltaTPublished()) {
            double rawOrbitalShiftC = buf.getGlobalOrbitalDeltaTC();
            if (Double.isNaN(t0OrbitalShiftC)) {
                t0OrbitalShiftC = rawOrbitalShiftC;
            }
            orbitalShiftC = rawOrbitalShiftC - t0OrbitalShiftC;
        }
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

            double cellAerosolCooling = saiCooling;
            if (hasStratosphericSoot) {
                double nhWeight = 0.5 * (1.0 + Math.sin(Math.toRadians(lat)));
                double localTau = nhWeight * tauNorth + (1.0 - nhWeight) * tauSouth;
                cellAerosolCooling += -12.0 * (1.0 - Math.exp(-0.85 * localTau));
            }
            double targetTemp = baselineTemp + ghgShiftC + localOrbitalShift + localAmocShift + albedoAnomaly + cellAerosolCooling;
            double updatedTemp = currentTemp + (targetTemp - currentTemp) * thermalRelaxationFactor;
            tempArr[i] = (float) Math.clamp(updatedTemp, -250.0, 600.0);
        }
    }
}
