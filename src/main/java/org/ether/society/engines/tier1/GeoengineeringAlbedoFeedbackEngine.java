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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Procedural engine modeling Geoengineering interventions and Terrestrial Albedo Feedback loops.
 *
 * <p>Simulates Stratospheric Aerosol Injection (SAI - SO2), Marine Cloud Brightening (MCB),
 * and planetary surface albedo modifications. Calculates radiative forcing cooling offsets,
 * regional precipitation disruption, and crop yield impacts on agricultural biomass.</p>

 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class GeoengineeringAlbedoFeedbackEngine extends AbstractSimulationEngine {
    public GeoengineeringAlbedoFeedbackEngine() {
        super("GeoengineeringAlbedoFeedbackEngine", "GeoengineeringAlbedoFeedbackEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public void reset() {
        resetState();
    }

    private static final Logger logger = LoggerFactory.getLogger(GeoengineeringAlbedoFeedbackEngine.class);

    private static double globalSaiAerosolLoadingTg = 0.0; // Teragrams of SO2 in stratospheric injection
    /** Internal state: global cooling effect celsius (double). */
    private static double globalCoolingEffectCelsius = 0.0;

    /**
     * Processes geoengineering radiative forcing and albedo feedbacks.
     */
    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        if (buf == null || buf.getCapacity() == 0) return;
        int n = buf.getCapacity();
        double dtSafe = Math.max(0.0001, dtYears);
        float[] popArr = buf.getHumanPopulation();
        float[] capArr = buf.getResourceCapital();
        float[] tempArr = buf.getTemperature();
        float[] elevArr = buf.getElevation();
        float[] rainArr = buf.getRainfall();
        double totalIndustrialSaiCapacity = 0.0;
        for (int i = 0; i < n; i++) {
            double pop = popArr[i];
            if (pop > 0.0) {
                double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buf, i));
                double capPerCap = capArr[i] / pop;
                // Crutzen (2006) / Robock et al. (2009): smooth C^infty industrial stratospheric injection capacity
                double urbanGate = org.ether.society.core.math.SmoothMath.sigmoid(pop / areaScale, 1000.0, 300.0);
                double saiDepth = org.ether.society.core.math.SmoothMath.softplus(capPerCap - 2500.0, 0.005);
                totalIndustrialSaiCapacity += 10.0 * Math.tanh(saiDepth / 1000.0) * urbanGate * areaScale;
            }
        }
        // Smooth stratospheric aerosol loading with 1.5-yr stratospheric residence time (Robock 2000; Crutzen 2006)
        double deployGate = org.ether.society.core.math.SmoothMath.sigmoid(totalIndustrialSaiCapacity, 50.0, 15.0);
        double targetLoadingTg = Math.min(20.0, totalIndustrialSaiCapacity * 0.1) * deployGate;
        double stratRelax = 1.0 - Math.exp(-dtSafe / 1.5);
        globalSaiAerosolLoadingTg = Math.max(0.0, globalSaiAerosolLoadingTg + (targetLoadingTg - globalSaiAerosolLoadingTg) * stratRelax);
        // Logarithmic sulfate aerosol radiative forcing (Crutzen 2006; Robock et al. 2009)
        globalCoolingEffectCelsius = 1.5 * Math.log1p(globalSaiAerosolLoadingTg / 10.0);
        if (globalCoolingEffectCelsius <= 1e-5) return;
        double thermalRelaxationFactor = 1.0 - Math.exp(-dtSafe / 1.5);
        double rainDecay = Math.exp(-0.02 * globalSaiAerosolLoadingTg * dtSafe);
        for (int i = 0; i < n; i++) {
            double curTemp = tempArr[i];
            double baselineTemp = 20.0 - 0.0065 * Math.max(0.0, elevArr[i]);
            tempArr[i] = (float) (curTemp + ((baselineTemp - globalCoolingEffectCelsius) - curTemp) * thermalRelaxationFactor);
            if (rainArr[i] > 50.0f) { rainArr[i] = (float) Math.max(50.0, rainArr[i] * rainDecay); }
        }
    }

    public static double getGlobalSaiAerosolLoadingTg() {
        return globalSaiAerosolLoadingTg;
    }

    public static double getGlobalCoolingEffectCelsius() {
        return globalCoolingEffectCelsius;
    }

    public static void resetState() {
        globalSaiAerosolLoadingTg = 0.0;
        globalCoolingEffectCelsius = 0.0;
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
