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

    @Override
    public void reset() {
        resetAtmosphericForcing();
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

        byte oceanOrd = (byte) Biome.OCEAN.ordinal();
        byte deepOceanOrd = (byte) Biome.DEEP_OCEAN.ordinal();

        // Coupled Stratospheric Aerosol, Volcanic Winter & SAI Cooling (Robock 2000, Crutzen 2006, Sigl et al. 2015)
        double tau = Math.max(buf.getStratosphericSootOpticalDepth(), globalSootOpticalDepth);
        double saiTg = Math.max(buf.getStratosphericAerosolLoadingTg(), globalSaiAerosolLoadingTg);
        double aerosolCooling = 0.0;
        if (tau > 0.001) {
            double transmittance = Math.exp(-0.85 * tau);
            aerosolCooling += -12.0 * (1.0 - transmittance);
            // Stratospheric residence time: exponential decay with ~1.0 year half-life
            double nextTau = tau * Math.exp(-0.693 * dtSafe);
            buf.setStratosphericSootOpticalDepth(nextTau);
            globalSootOpticalDepth = nextTau;
        }
        if (saiTg > 0.001) {
            // Crutzen (2006) stratospheric SO2 albedo cooling: ~-0.3 C per Tg SO2, saturating at -4.5 C
            aerosolCooling += -Math.min(4.5, 0.30 * saiTg);
            double nextSai = saiTg * Math.exp(-0.50 * dtSafe);
            buf.setStratosphericAerosolLoadingTg(nextSai);
            globalSaiAerosolLoadingTg = nextSai;
        }

        float[] baseTempArr = buf.getBaselineTemperature();
        double ghgShiftC = buf.getGlobalGreenhouseDeltaTC();
        double orbitalShiftC = buf.getGlobalOrbitalDeltaTC();
        for (int i = 0; i < n; i++) {
            float elev = elevArr[i];
            byte biome = biomes[i];
            if (elev <= 0.0f || biome == oceanOrd || biome == deepOceanOrd) continue;

            double bioNat = bioNatArr[i];
            double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buf, i));
            // Smooth C^infty surface albedo from vegetation canopy density & aridity (zero discrete biome switch)
            double rain = rainArr[i];
            double aridWeight = 1.0 - org.ether.society.core.math.SmoothMath.sigmoid(rain, 250.0, 80.0);
            double vegAlbedo = Math.max(0.12, 0.25 - 0.10 * Math.tanh(bioNat / (500.0 * areaScale)));
            double albedo = aridWeight * 0.35 + (1.0 - aridWeight) * vegAlbedo;
            double currentTemp = tempArr[i];
            if (Float.isNaN(baseTempArr[i])) {
                baseTempArr[i] = (float) currentTemp;
            }
            double baselineTemp = baseTempArr[i];
            double equilibriumTempAnomaly = (0.30 - albedo) * 6.0;
            // Sum additive radiative anomalies (GHG + orbital + surface albedo + stratospheric aerosols) without erasing upstream forcings
            double targetTemp = baselineTemp + ghgShiftC + orbitalShiftC + equilibriumTempAnomaly + aerosolCooling;
            double updatedTemp = currentTemp + (targetTemp - currentTemp) * thermalRelaxationFactor;
            tempArr[i] = (float) Math.clamp(updatedTemp, -250.0, 600.0);
        }
    }
}
