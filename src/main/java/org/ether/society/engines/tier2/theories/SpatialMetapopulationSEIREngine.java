/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.h3.H3Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Spatial Metapopulation SEIR-V Compartmental Epidemiology Engine.
 *
 * <p>Models pathogen incubation (E), clinical infectious transmission (I), recovery/immunity (R),
 * and spatial cross-cell mobility diffusion:</p>
 * <pre>
 *   dS_i/dt = -β_i · S_i · (I_i / N_i) + Σ_j (M_ji S_j - M_ij S_i)
 *   dE_i/dt = β_i · S_i · (I_i / N_i) - σ · E_i
 *   dI_i/dt = σ · E_i - (γ + μ_v) · I_i
 *   dR_i/dt = γ · I_i
 * </pre>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SpatialMetapopulationSEIREngine extends AbstractSimulationEngine {

    public static final double SIGMA_LATENCY_RATE = 0.25; // Default incubation rate (1/4 days)
    public static final double GAMMA_RECOVERY_RATE = 0.10; // Default recovery rate (1/10 days)
    public static final double VIRULENCE_FATALITY = 0.05;  // Default mortality rate (CFR = 33%)
    public static final double DEFAULT_BETA = 0.39;        // Default transmission rate (R0 = 0.39 / 0.15 = 2.6)
    public static final double MOBILITY_COUPLING = 0.08;   // Cross-cell force-of-infection coupling along trade conductance

    private double activeBeta = DEFAULT_BETA;
    private double activeSigma = SIGMA_LATENCY_RATE;
    private double activeGamma = GAMMA_RECOVERY_RATE;
    private double activeMuV = VIRULENCE_FATALITY;

    private float[] exposedArray;
    private float[] infectedArray;
    private float[] recoveredArray;
    private int cachedCapacity = 0;

    public SpatialMetapopulationSEIREngine() {
        super("SpatialMetapopulationSEIREngine", "Spatial Metapopulation SEIR-V Epidemiology", EngineTier.TIER_1_BIOPHYSICAL);
    }

    @Override
    public void reset() {
        if (exposedArray != null) java.util.Arrays.fill(exposedArray, 0.0f);
        if (infectedArray != null) java.util.Arrays.fill(infectedArray, 0.0f);
        if (recoveredArray != null) java.util.Arrays.fill(recoveredArray, 0.0f);
        hasActiveInfections = false;
        pendingSeeds.clear();
        activeBeta = DEFAULT_BETA;
        activeSigma = SIGMA_LATENCY_RATE;
        activeGamma = GAMMA_RECOVERY_RATE;
        activeMuV = VIRULENCE_FATALITY;
    }

    private final java.util.Map<Integer, Float> pendingSeeds = new java.util.HashMap<>();

    private float[] nextExposedScratch = null;
    private float[] nextInfectedScratch = null;
    private float[] nextRecoveredScratch = null;
    private boolean hasActiveInfections = false;
    private boolean hasAnyRecovered = false;

    /**
     * Seeds initial infectious cases in a specific buffer cell slot using default pathogen kinetics.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     */
    public void seedInfection(int cellIndex, float count) {
        seedInfection(cellIndex, count, DEFAULT_BETA, SIGMA_LATENCY_RATE, GAMMA_RECOVERY_RATE, VIRULENCE_FATALITY);
    }

    /**
     * Seeds initial infectious cases with pathogen-specific Kermack-McKendrick SEIR parameters.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     * @param beta      transmission rate [1/day]
     * @param sigma     incubation progression rate [1/day]
     * @param gamma     recovery rate [1/day]
     * @param muV       disease-induced mortality rate [1/day]
     */
    public void seedInfection(int cellIndex, float count, double beta, double sigma, double gamma, double muV) {
        if (cellIndex < 0 || count <= 0.0f) return;
        this.activeBeta = Math.clamp(beta, 0.05, 2.0);
        this.activeSigma = Math.clamp(sigma, 0.05, 1.0);
        this.activeGamma = Math.clamp(gamma, 0.02, 0.5);
        this.activeMuV = Math.clamp(muV, 0.001, 0.5);
        hasActiveInfections = true;
        if (infectedArray != null && cellIndex < infectedArray.length) {
            infectedArray[cellIndex] = Math.max(infectedArray[cellIndex], count);
        } else {
            pendingSeeds.merge(cellIndex, count, Math::max);
        }
    }

    @Override
    public void tick(WorldBuffer buffer, double dtYears, double dtMonthly) {
        if (buffer == null) return;
        int capacity = buffer.getCapacity();
        if (capacity <= 0) return;

        if (infectedArray == null || cachedCapacity != capacity) {
            exposedArray = new float[capacity];
            infectedArray = new float[capacity];
            recoveredArray = new float[capacity];
            nextExposedScratch = new float[capacity];
            nextInfectedScratch = new float[capacity];
            nextRecoveredScratch = new float[capacity];
            cachedCapacity = capacity;
            hasActiveInfections = false;
        }
        if (!pendingSeeds.isEmpty()) {
            for (var entry : pendingSeeds.entrySet()) {
                int idx = entry.getKey();
                if (idx >= 0 && idx < capacity) {
                    infectedArray[idx] = Math.max(infectedArray[idx], entry.getValue());
                    hasActiveInfections = true;
                }
            }
            pendingSeeds.clear();
        }
        if (!hasActiveInfections && !hasAnyRecovered) {
            return;
        }

        double totalDtDays = Math.max(0.01, org.ether.society.model.PhysicalUnitsHelper.yearsToDays(dtYears));
        // Sub-step at <= 2.0 days so monthly and daily ticks converge to the exact same SEIR epidemic curve
        int subSteps = Math.max(1, (int) Math.ceil(totalDtDays / 2.0));
        double dtDays = totalDtDays / subSteps;
        float[] popArr = buffer.getHumanPopulation();
        int[] neighbors = buffer.getNeighborIndexes();
        float[] edgeCond = buffer.getEdgeConductance();
        float[] commFlux = buffer.getCommercialFluxVolume();

        double totalRemovalRate = activeGamma + activeMuV;
        double probProgressE = 1.0 - Math.exp(-activeSigma * dtDays);
        double probRemoval = 1.0 - Math.exp(-totalRemovalRate * dtDays);
        double recoveryShare = activeGamma / totalRemovalRate;
        // Generational susceptible renewal (~80 yr lifespan / durable post-infection immunity for acute plague/smallpox)
        double waningFactor = Math.exp(-0.012 * (dtDays / org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR));

        boolean anyRemaining = false;
        boolean anyRecoveredRemaining = false;
        for (int step = 0; step < subSteps; step++) {
            float[] nextExposed = nextExposedScratch;
            float[] nextInfected = nextInfectedScratch;
            float[] nextRecovered = nextRecoveredScratch;
            System.arraycopy(exposedArray, 0, nextExposed, 0, capacity);
            System.arraycopy(infectedArray, 0, nextInfected, 0, capacity);
            System.arraycopy(recoveredArray, 0, nextRecovered, 0, capacity);
            anyRemaining = false;
            anyRecoveredRemaining = false;

            for (int i = 0; i < capacity; i++) {
                float pop = popArr[i];
                if (pop <= 0.0f) {
                    nextExposed[i] = 0.0f;
                    nextInfected[i] = 0.0f;
                    nextRecovered[i] = 0.0f;
                    continue;
                }
                float exp = Math.min(pop, Math.max(0.0f, exposedArray[i]));
                float inf = Math.min(pop - exp, Math.max(0.0f, infectedArray[i]));
                float rec = Math.min(pop - exp - inf, Math.max(0.0f, recoveredArray[i]));
                float sus = Math.max(0.0f, pop - exp - inf - rec);

                // Local force of infection + conductance-weighted neighbor metapopulation coupling (Colizza & Vespignani 2007)
                double localPrevalence = inf / (double) pop;
                double externalPrevalence = 0.0;
                int nbBase = i * 6;
                if (neighbors != null && nbBase + 6 <= neighbors.length) {
                    double commBoost = (commFlux != null && i < commFlux.length && commFlux[i] > 0.0f)
                            ? (1.0 + 0.5 * Math.tanh(commFlux[i] / 50.0)) : 1.0;
                    for (int k = 0; k < 6; k++) {
                        int nIdx = neighbors[nbBase + k];
                        if (nIdx >= 0 && nIdx < capacity) {
                            float nInf = infectedArray[nIdx];
                            float nPop = popArr[nIdx];
                            if (nInf > 0.5f && nPop > 1.0f) {
                                float g = (edgeCond != null && nbBase + k < edgeCond.length) ? edgeCond[nbBase + k] : 1.0f;
                                if (g > 0.01f) {
                                    externalPrevalence += Math.min(3.0, g) * commBoost * (nInf / (double) nPop);
                                }
                            }
                        }
                    }
                }

                if (exp <= 1e-4f && inf <= 1e-4f && externalPrevalence <= 1e-7) {
                    if (rec > 0.0f) {
                        float waned = (float) (rec * waningFactor);
                        nextRecovered[i] = waned > 0.25f ? waned : 0.0f;
                        if (nextRecovered[i] > 0.25f) {
                            anyRecoveredRemaining = true;
                        }
                    }
                    continue;
                }

                double lambda = activeBeta * (localPrevalence + MOBILITY_COUPLING * (externalPrevalence / 6.0));
                double probExposure = 1.0 - Math.exp(-lambda * dtDays);
                float newExposed = (float) Math.clamp(sus * probExposure, 0.0, sus);
                float newInfectious = (float) Math.clamp(exp * probProgressE, 0.0, exp);
                float totalRemovals = (float) Math.clamp(inf * probRemoval, 0.0, inf);
                float recoveries = (float) (totalRemovals * recoveryShare);
                float deaths = totalRemovals - recoveries;

                float newPop = Math.max(0.0f, pop - deaths);
                float nextE = Math.min(newPop, Math.max(0.0f, exp + newExposed - newInfectious));
                float nextI = Math.min(Math.max(0.0f, newPop - nextE), Math.max(0.0f, inf + newInfectious - totalRemovals));
                // Bartlett (1957) Critical Community Size / discrete-host extinction floor:
                // eliminate numerical "atto-fox" persistence (< 1.0 whole human host cannot sustain a perpetual endemic wave).
                if (nextE < 1.0f) nextE = 0.0f;
                if (nextI < 1.0f) nextI = 0.0f;
                float nextR = Math.min(Math.max(0.0f, newPop - nextE - nextI), (float) ((rec + recoveries) * waningFactor));

                nextExposed[i] = nextE;
                nextInfected[i] = nextI;
                nextRecovered[i] = nextR;
                popArr[i] = newPop;

                if (nextE >= 1.0f || nextI >= 1.0f) {
                    anyRemaining = true;
                }
                if (nextR > 1.0f) {
                    anyRecoveredRemaining = true;
                }
            }

            // Ping-pong swap avoids O(N) array copy-back and per-tick allocations
            float[] prevExp = exposedArray;
            float[] prevInf = infectedArray;
            float[] prevRec = recoveredArray;
            exposedArray = nextExposed;
            infectedArray = nextInfected;
            recoveredArray = nextRecovered;
            nextExposedScratch = prevExp;
            nextInfectedScratch = prevInf;
            nextRecoveredScratch = prevRec;
            if (!anyRemaining && !anyRecoveredRemaining) {
                break;
            }
        }
        hasActiveInfections = anyRemaining;
        hasAnyRecovered = anyRecoveredRemaining;
    }

    /**
     * Get name.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getName() {
        return "Spatial Metapopulation SEIR-V Epidemiology";
    }

    /**
     * Get description.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getDescription() {
        return "Compartmental metapopulation epidemiology (Susceptible, Exposed, Infected, Recovered) with mobility diffusion across H3 cells.";
    }

    /**
     * Get equations tooltip.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getEquationsTooltip() {
        return """
               [Spatial Metapopulation SEIR-V Differential System]
               • Susceptible:  dS_i/dt = -β_i · S_i · (I_i / N_i) + Σ_j (M_ji S_j - M_ij S_i)
               • Exposed:      dE_i/dt = β_i · S_i · (I_i / N_i) - σ · E_i
               • Infectious:   dI_i/dt = σ · E_i - (γ + μ_v) · I_i
               • Recovered:    dR_i/dt = γ · I_i
               • Mobility:     M_ij = D_mobility · exp(-dist_ij / L_commute)
               Units: S, E, I, R [persons], β [1/d], σ [1/d], γ [1/d], μ_v [mortality 1/d]
               Ref: Kermack-McKendrick (1927), Colizza & Vespignani (2007) Nature Physics
               """;
    }

    /**
     * Get category.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getCategory() {
        return "Tier 1: Metapopulation Epidemiology";
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}



