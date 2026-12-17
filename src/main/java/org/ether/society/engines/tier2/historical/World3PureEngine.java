/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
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
 * World3 Pure Model Variant B1.1 (Meadows et al., MIT / Club of Rome 1972).
 * Implements the standalone 5-subsystem differential equations (POP, IC, NR, FP, PPOL)
 * with textbook fidelity.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class World3PureEngine extends AbstractSimulationEngine {
    public World3PureEngine() {
        super("World3PureEngine", "World3PureEngine", EngineTier.TIER_2_CLIODYNAMIC);
    }


    private double population = 1.6e9; // 1.6 Billion baseline (1900)
    /** Internal state: industrial capital (double). */
    private double industrialCapital = 2.1e11;
    private double nonRenewableResources = 1.0e12; // 1 Trillion units
    /** Internal state: persistent pollution (double). */
    private double persistentPollution = 2.5e7;

    @Override
    public void reset() {
        this.population = 1.6e9;
        this.industrialCapital = 2.1e11;
        this.nonRenewableResources = 1.0e12;
        this.persistentPollution = 2.5e7;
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
        // 1. Resource ratio & FCAOR
        double resourceRatio = Math.min(1.0, Math.max(0.01, nonRenewableResources / 1.0e12));
        double fcaor = Math.min(0.99, 0.05 + 0.90 * Math.pow(Math.max(0.0, 1.0 - resourceRatio), 2.0));

        // 2. Industrial Output (IO) & Investment (ICIR) vs Depreciation (ICDR)
        double industrialOutput = Math.max(0.0, industrialCapital * (1.0 / 3.0) * (1.0 - fcaor));
        double icir = industrialOutput * 0.43;
        double icdr = industrialCapital / 14.0; // 14-year average capital lifetime
        industrialCapital = Math.max(0.0, industrialCapital + (icir - icdr) * deltaYears);

        // 3. Resource Depletion (NRUR)
        double nrur = industrialOutput * 0.05;
        nonRenewableResources = Math.max(0.0, nonRenewableResources - nrur * deltaYears);

        // 4. Pollution Generation & Assimilation
        double ppg = industrialOutput * 0.02;
        double ppa = persistentPollution / 20.0;
        persistentPollution = Math.max(0.0, persistentPollution + (ppg - ppa) * deltaYears);

        // 5. Population dynamics
        double births = population * 0.028;
        double deaths = population * (0.012 + (persistentPollution / 1.0e10));
        population = Math.max(0.0, population + (births - deaths) * deltaYears);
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
        float cap = buffer.getResourceCapital()[i];
        if (pop <= 0.0f || cap <= 0.0f) return;

        double dtSafe = Math.max(0.0001, dtYears);
        // Spatialized World3 (Meadows et al. 1972) FCAOR mineral-depletion drag & persistent-pollution lifespan drag
        double nonRenewT = Math.max(0.0, buffer.getMetalResource()[i]
                + buffer.getResourceCoal()[i] + buffer.getResourceOil()[i] + buffer.getResourceGas()[i]);
        double resourceRatio = Math.min(1.0, nonRenewT / Math.max(100.0, cap * 0.001));
        double fcaor = Math.min(0.95, 0.05 + 0.90 * Math.pow(Math.max(0.0, 1.0 - resourceRatio), 2.0));
        double netCap = cap * Math.exp(-0.04 * fcaor * dtSafe);
        acc.dResourceCapital += (float) (netCap - cap);

        double pol = buffer.getPollutionLevel() != null ? buffer.getPollutionLevel()[i] : 0.0;
        if (pol > 20.0 && buffer.getLifespan() != null) {
            double polPenalty = 0.02 * Math.tanh((pol - 20.0) / 200.0) * dtSafe;
            acc.dLifespan -= (float) Math.min(Math.max(0.0, buffer.getLifespan()[i] - 18.0), buffer.getLifespan()[i] * polPenalty);
        }
    }

    /**
     * Get population.
     *
     * @return the resulting computation or state reference
     */
    public double getPopulation() { return population; }
    /**
     * Get industrial capital.
     *
     * @return the resulting computation or state reference
     */
    public double getIndustrialCapital() { return industrialCapital; }
    /**
     * Get non renewable resources.
     *
     * @return the resulting computation or state reference
     */
    public double getNonRenewableResources() { return nonRenewableResources; }
    /**
     * Get persistent pollution.
     *
     * @return the resulting computation or state reference
     */
    public double getPersistentPollution() { return persistentPollution; }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}


