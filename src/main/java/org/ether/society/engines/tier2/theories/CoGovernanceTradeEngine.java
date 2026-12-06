/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Co-Governance, Atmospheric Commons &amp; Network Trade Engine.
 *
 * <p>Models bilateral resource treaties, global carbon quota agreements,
 * and thermodynamic exchange networks between planetary regions.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class CoGovernanceTradeEngine extends AbstractSimulationEngine {


    /** Internal state: global carbon quota treaty active (boolean). */
    private static boolean globalCarbonQuotaTreatyActive = false;
    /** Internal state: international resource trade volume (double). */
    private static double internationalResourceTradeVolume = 1.0;

    public CoGovernanceTradeEngine() {
        super("CoGovernanceTradeEngine", "Co-Governance & Atmospheric Commons", EngineTier.TIER_2_CLIODYNAMIC);
    }

    private double cachedDecayFactor = 1.0;
    private double cachedDecayDt = -1.0;

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (dtYears > 0.0) {
            cachedDecayFactor = Math.exp(-0.02 * dtYears);
            cachedDecayDt = dtYears;
        }
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (globalCarbonQuotaTreatyActive && buffer != null && buffer.getPollutionLevel() != null) {
            float pol = buffer.getPollutionLevel()[i];
            if (pol > 200.0f) {
                double decayFactor = (dtYears == cachedDecayDt) ? cachedDecayFactor : Math.exp(-0.02 * dtYears);
                double decayed = pol * decayFactor;
                acc.dPollutionLevel += (float) (decayed - pol);
            }
        }
    }

    public static void resetState() {
        globalCarbonQuotaTreatyActive = false;
        internationalResourceTradeVolume = 1.0;
    }

    @Override
    public void reset() {
        resetState();
    }

    public static boolean isGlobalCarbonQuotaTreatyActive() {
        return globalCarbonQuotaTreatyActive;
    }

    public static void setGlobalCarbonQuotaTreatyActive(boolean active) {
        globalCarbonQuotaTreatyActive = active;
    }

    public static double getInternationalResourceTradeVolume() {
        return internationalResourceTradeVolume;
    }

    public static void setInternationalResourceTradeVolume(double volume) {
        internationalResourceTradeVolume = Math.max(0.0, volume);
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
