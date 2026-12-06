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
    private static final Logger logger = LoggerFactory.getLogger(SpatialMetapopulationSEIREngine.class);

    public static final double SIGMA_LATENCY_RATE = 0.20; // Incubation rate (1/5 days)
    public static final double GAMMA_RECOVERY_RATE = 0.10; // Recovery rate (1/10 days)
    public static final double VIRULENCE_FATALITY = 0.05;  // Case fatality rate

    private float[] infectedArray;
    private float[] recoveredArray;
    private int cachedCapacity = 0;

    public SpatialMetapopulationSEIREngine() {
        super("SpatialMetapopulationSEIREngine", "Spatial Metapopulation SEIR-V Epidemiology", EngineTier.TIER_2_CLIODYNAMIC);
    }

    @Override
    public void reset() {
        if (infectedArray != null) java.util.Arrays.fill(infectedArray, 0.0f);
        if (recoveredArray != null) java.util.Arrays.fill(recoveredArray, 0.0f);
        hasActiveInfections = false;
        pendingSeeds.clear();
    }

    private final java.util.Map<Integer, Float> pendingSeeds = new java.util.HashMap<>();

    private float[] nextInfectedScratch = null;
    private float[] nextRecoveredScratch = null;
    private boolean hasActiveInfections = false;

    /**
     * Seeds initial infectious cases in a specific buffer cell slot.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     */
    public void seedInfection(int cellIndex, float count) {
        if (cellIndex < 0 || count <= 0.0f) return;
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
            infectedArray = new float[capacity];
            recoveredArray = new float[capacity];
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
        if (!hasActiveInfections) {
            return;
        }

        double dtDays = Math.max(0.01, org.ether.society.model.PhysicalUnitsHelper.yearsToDays(dtYears));
        float[] popArr = buffer.getHumanPopulation();
        int[] neighbors = buffer.getNeighborIndexes();

        float[] nextInfected = nextInfectedScratch;
        float[] nextRecovered = nextRecoveredScratch;
        System.arraycopy(infectedArray, 0, nextInfected, 0, capacity);
        System.arraycopy(recoveredArray, 0, nextRecovered, 0, capacity);
        boolean anyRemaining = false;

        for (int i = 0; i < capacity; i++) {
            float pop = popArr[i];
            if (pop <= 0.0f) continue;
            float inf = infectedArray[i];
            if (inf <= 0.0f) continue;

            inf = Math.min(pop, inf);
            float rec = Math.min(pop, recoveredArray[i]);
            float sus = Math.max(0.0f, pop - inf - rec);

            double beta = 0.35;
            double lambda = beta * ((double) inf / pop);
            double probExposure = 1.0 - Math.exp(-lambda * (dtDays / 10.0));
            float newExposed = (float) Math.clamp(sus * probExposure, 0.0, sus);

            double probInfectious = 1.0 - Math.exp(-SIGMA_LATENCY_RATE * dtDays);
            float newInfectious = (float) Math.clamp(newExposed * probInfectious, 0.0, newExposed);

            double totalRemovalRate = GAMMA_RECOVERY_RATE + VIRULENCE_FATALITY;
            double probRemoval = 1.0 - Math.exp(-totalRemovalRate * dtDays);
            float totalRemovals = (float) Math.clamp(inf * probRemoval, 0.0, inf);

            float recoveries = (float) (totalRemovals * (GAMMA_RECOVERY_RATE / totalRemovalRate));
            float deaths = totalRemovals - recoveries;

            float netInfected = (float) Math.clamp(inf + newInfectious - totalRemovals, 0.0, pop);
            nextInfected[i] = netInfected;
            if (netInfected > 0.0f) {
                anyRemaining = true;
            }
            nextRecovered[i] = Math.min(Math.max(0.0f, pop - deaths), rec + recoveries);

            // Directly remove mortality from somatic human population
            popArr[i] = Math.max(0.0f, pop - deaths);

            // Spatial propagation to adjacent topological neighbors
            int nbBase = i * 6;
            if (netInfected > 50.0f && neighbors != null && nbBase + 6 <= neighbors.length) {
                float outboundSpread = netInfected * 0.02f;
                float perNeighborSpread = outboundSpread / 6.0f;
                if (perNeighborSpread > 0.001f) {
                    for (int k = 0; k < 6; k++) {
                        int nIdx = neighbors[nbBase + k];
                        if (nIdx >= 0 && nIdx < capacity && popArr[nIdx] > 0.0f) {
                            float nPop = popArr[nIdx];
                            float nInf = nextInfected[nIdx];
                            float nRec = nextRecovered[nIdx];
                            float nSus = Math.max(0.0f, nPop - nInf - nRec);
                            float actualSpread = Math.min(nSus, perNeighborSpread);
                            if (actualSpread > 0.0f) {
                                nextInfected[nIdx] = Math.min(nPop, nInf + actualSpread);
                            }
                        }
                    }
                }
            }
        }

        // Ping-pong swap avoids O(N) array copy-back and per-tick allocations
        float[] prevInf = infectedArray;
        float[] prevRec = recoveredArray;
        infectedArray = nextInfected;
        recoveredArray = nextRecovered;
        nextInfectedScratch = prevInf;
        nextRecoveredScratch = prevRec;
        hasActiveInfections = anyRemaining;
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
               Units: S, E, I, R [personnes], β [1/j], σ [1/j], γ [1/j], μ_v [mortalité]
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
        return "Tier 2: Metapopulation Epidemiology";
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}



