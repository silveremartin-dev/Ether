/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.historical;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * NASA HANDY Model Variant B7.1 (Human and Nature Dynamics - Motesharrei, Rivas &amp; Kalnay 2014).
 * Pure standalone differential model coupling Elites (Y), Commoners (X), Nature Carrying Capacity (x),
 * and Accumulated Wealth (K).
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class HandyNasaPureEngine extends AbstractSimulationEngine {
    public HandyNasaPureEngine() {
        super("HandyNasaPureEngine", "HandyNasaPureEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }


    /** Internal state: commoners x (double). */
    private double commonersX = 100.0;
    /** Internal state: elites y (double). */
    private double elitesY = 1.0;
    private double natureX = 100.0; // Nature carrying capacity
    /** Internal state: wealth k (double). */
    private double wealthK = 0.0;

    @Override
    public void reset() {
        this.commonersX = 100.0;
        this.elitesY = 1.0;
        this.natureX = 100.0;
        this.wealthK = 0.0;
    }

    /**
     * Process tick.
     *
     * @param deltaYears the delta years parameter (double)
     */
    public void processTick(double deltaYears) {
        // Step 1: Read institutional, demographic, and economic state tensors
        // Step 2: Evaluate non-linear cliodynamic feedback equations and threshold conditions
        // Step 3: Apply state transitions and update local cell attributes
        double gammaX = 0.03; // Commoners birth rate
        double gammaY = 0.03; // Elites birth rate
        double alphaX = 0.01; // Commoners death rate
        double alphaY = 0.01; // Elites death rate
        double delta = 0.005; // Depletion rate of nature
        double beta = 0.01;  // Regeneration rate of nature

        // Nature regeneration vs depletion (normalized logistic carrying capacity lambda = 100.0)
        natureX = Math.max(0.0, natureX + (beta * natureX * (1.0 - natureX / 100.0) - delta * (commonersX + elitesY) * natureX) * deltaYears);

        // Wealth production by commoners
        wealthK = Math.max(0.0, wealthK + (delta * commonersX * natureX) * deltaYears);

        // Consumption ratio: Elites consume kappa times more than commoners
        double kappa = 10.0;
        double totalConsumptionNeeded = (commonersX + kappa * elitesY);
        if (wealthK < totalConsumptionNeeded && totalConsumptionNeeded > 0.0) {
            // Famine penalizes commoners first
            alphaX += 0.05 * (1.0 - wealthK / totalConsumptionNeeded);
        }

        commonersX = Math.max(0.0, commonersX + (gammaX * commonersX - alphaX * commonersX) * deltaYears);
        elitesY = Math.max(0.0, elitesY + (gammaY * elitesY - alphaY * elitesY) * deltaYears);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly,
                                              org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) return;
        float pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.0f) return;

        double dtSafe = Math.max(0.0001, dtYears);
        // Spatialized HANDY (Motesharrei, Rivas & Kalnay 2014): inequality-amplified nature depletion & elite overshoot
        double gini = buffer.getGiniIndex() != null ? Math.clamp(buffer.getGiniIndex()[i], 0.0, 0.95) : 0.35;
        double areaKm2 = Math.max(0.1, buffer.getCellAreaKm2(i));
        double density = pop / areaKm2;
        double eliteAmplifier = 1.0 + 3.0 * gini * gini;
        double bioNat = buffer.getBiomassNatural()[i];
        if (bioNat > 0.0 && density > 1.0) {
            double depleteRate = 0.0004 * eliteAmplifier * Math.log1p(density);
            double nextBio = bioNat * Math.exp(-depleteRate * dtSafe);
            acc.dBiomassNatural += (float) (nextBio - bioNat);
        }
        double cap = buffer.getResourceCapital()[i];
        if (cap > 0.0 && gini > 0.55) {
            double overshootDrag = 0.03 * (gini - 0.55) * dtSafe;
            acc.dResourceCapital -= (float) (cap * (1.0 - Math.exp(-overshootDrag)));
        }
    }

    /**
     * Get commoners x.
     *
     * @return the resulting computation or state reference
     */
    public double getCommonersX() { return commonersX; }
    /**
     * Get elites y.
     *
     * @return the resulting computation or state reference
     */
    public double getElitesY() { return elitesY; }
    /**
     * Get nature x.
     *
     * @return the resulting computation or state reference
     */
    public double getNatureX() { return natureX; }
    /**
     * Get wealth k.
     *
     * @return the resulting computation or state reference
     */
    public double getWealthK() { return wealthK; }

    @Override
    public void tick(org.ether.society.core.dod.WorldBuffer buf, double dtYears, double dtMonthly) {
        processTick(dtYears);
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}
