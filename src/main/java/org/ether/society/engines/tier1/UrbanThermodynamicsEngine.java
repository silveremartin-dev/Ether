/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Urban Thermodynamics & Infrastructure Grid Engine.
 * Models urban heat island effect (T_uhi, Oke 1982), high-voltage grid transmission losses (I^2 * R Joule heating),
 * and localized aquifer drawdowns in dense population centers.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class UrbanThermodynamicsEngine extends AbstractSimulationEngine {
    public UrbanThermodynamicsEngine() {
        super("UrbanThermodynamicsEngine", "UrbanThermodynamicsEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(UrbanThermodynamicsEngine.class);

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null || dtYears <= 0.0) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0) return;
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double popEq = pop / areaScale;
        double urbanDrawdownGate = org.ether.society.core.math.SmoothMath.sigmoid(popEq, 50000.0, 10000.0);
        if (urbanDrawdownGate > 1e-4) {
            double dtSafe = Math.max(0.0001, dtYears);
            double popDensityKm2 = buffer.getPopulationDensityPerKm2(i);
            double aquifer = Math.max(0.0, buffer.getFreshwaterAquifer()[i]);
            double nextAquifer = Math.max(0.0, aquifer - (popDensityKm2 * 0.05 * urbanDrawdownGate) * dtSafe);
            acc.dFreshwaterAquifer += (float) (nextAquifer - aquifer);
        }
    }

    @Override
    public void tick(WorldBuffer buf, double dtYears, double dtMonthly) {
        processUrbanThermodynamics(buf, dtYears);
    }

    /**
     * Process urban thermodynamics across DoD buffer (Oke 1973 Urban Heat Island anchored to baseline temperature).
     *
     * @param buffer WorldBuffer DoD state
     * @param deltaYears time step in years
     */
    public static void processUrbanThermodynamics(WorldBuffer buffer, double deltaYears) {
        if (buffer == null || buffer.getCapacity() == 0) return;

        double dtSafe = Math.max(0.0001, deltaYears);
        double thermalRelaxationFactor = 1.0 - Math.exp(-dtSafe / 0.5);

        float[] bioHuman = buffer.getHumanPopulation();
        float[] tempArr = buffer.getTemperature();
        float[] baseTempArr = buffer.getBaselineTemperature();
        float[] aquiferArr = buffer.getFreshwaterAquifer();
        int n = buffer.getCapacity();

        for (int i = 0; i < n; i++) {
            double pop = bioHuman[i];
            if (pop <= 0.0) continue;
            double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
            double popEq = pop / areaScale;
            double uhiWeight = org.ether.society.core.math.SmoothMath.sigmoid(popEq, 5000.0, 1500.0);
            if (uhiWeight > 1e-4) {
                // Oke (1973) Urban Heat Island anchored smoothly to baselineTemperature (zero cumulative divergence)
                double uhiDeltaT = 0.5 * Math.log10(Math.max(1.0, popEq / 1000.0)) * uhiWeight;
                double baseTemp = (baseTempArr != null && i < baseTempArr.length && !Float.isNaN(baseTempArr[i]))
                        ? baseTempArr[i]
                        : tempArr[i];
                double targetTemp = baseTemp + uhiDeltaT;
                tempArr[i] = (float) (tempArr[i] + (targetTemp - tempArr[i]) * thermalRelaxationFactor);
            }

            double urbanDrawdownGate = org.ether.society.core.math.SmoothMath.sigmoid(popEq, 50000.0, 10000.0);
            if (urbanDrawdownGate > 1e-4) {
                double popDensityKm2 = buffer.getPopulationDensityPerKm2(i);
                aquiferArr[i] = (float) Math.max(0.0, aquiferArr[i] - (popDensityKm2 * 0.05 * urbanDrawdownGate) * dtSafe);
            }
        }
    }
}
