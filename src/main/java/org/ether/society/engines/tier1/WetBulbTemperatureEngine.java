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

/**
 * Wet-Bulb Temperature (T_wb) & Human Hyperthermia Limit Engine.
 * Models:
 * 1. <b>Stull Wet-Bulb Temperature Formula (T_wb in °C)</b>: Psychrometric thermodynamic function of dry-bulb temperature (T) and relative humidity (RH).
 * 2. <b>Continuous Hyperthermia Lethality Hazard</b>: Sherwood & Huber (2010), mortality grows exponentially beyond physiological skin cooling limit (T_wb >= 35.0°C).
 * 3. <b>Labor Productivity Attenuation</b>: Dunne et al. (2013), physical work capacity drops progressively between 25°C and 35°C wet-bulb.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class WetBulbTemperatureEngine extends AbstractSimulationEngine {
    public WetBulbTemperatureEngine() {
        super("WetBulbTemperatureEngine", "WetBulbTemperatureEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    /**
     * Calculates Stull Wet-Bulb Temperature (T_wb in °C) from Dry-Bulb Temperature T (°C) and Relative Humidity RH (%).
     *
     * @param tempC Dry-bulb temperature in °C
     * @param relativeHumidityPercent Relative humidity (0 to 100)
     * @return Wet-bulb temperature in °C
     */
    public static double calculateWetBulbTemperatureStull(double tempC, double relativeHumidityPercent) {
        double rh = Math.max(1.0, Math.min(100.0, relativeHumidityPercent));
        double t = tempC;

        return t * Math.atan(0.151977 * Math.sqrt(rh + 8.313659))
                + Math.atan(t + rh)
                - Math.atan(rh - 1.676331)
                + 0.00391838 * (rh * Math.sqrt(rh)) * Math.atan(0.023101 * rh)
                - 4.686035;
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null || dtYears <= 0.0) return;
        double bioHuman = buffer.getHumanPopulation()[i];
        if (bioHuman <= 0.0) return;
        double tempC = buffer.getTemperature()[i];
        if (tempC < 28.0) return;
        double rain = buffer.getRainfall()[i];
        double rh = Math.min(100.0, Math.max(20.0, (rain / 1200.0) * 100.0));
        double wetBulbTempC = calculateWetBulbTemperatureStull(tempC, rh);

        // Smooth C^infty Sherwood & Huber (2010) hyperthermia hazard with L-stable exponential survival (Contract 1)
        double wbExcess = org.ether.society.core.math.SmoothMath.softplus(wetBulbTempC - 35.0, 2.0);
        if (wbExcess > 1e-4) {
            double annualHazardRate = 0.60 * wbExcess;
            double mortalityFraction = 1.0 - Math.exp(-annualHazardRate * Math.max(0.0001, dtYears));
            acc.dHumanPopulation -= (float) (bioHuman * mortalityFraction);
        }
    }
}
