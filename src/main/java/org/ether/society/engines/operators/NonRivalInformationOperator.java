/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.operators;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.OrganismBiophysicalProfile;

/**
 * <h1>Stratum 2 — Non-Rival Information &amp; Cultural Transmission Operator</h1>
 * <p>
 * Unifies non-rival information dynamics across all biological taxa (resolving {@code LIM-06}):
 * Henrich (2004) demographic transmission &amp; Tasmanian drift, Arthur (2009) combinatorial
 * recombination, Cavalli-Sforza &amp; Feldman (1981) spatial diffusion, and Shannon (1948) /
 * Landauer (1961) energetic channel ceilings.
 * </p>
 * <p>
 * Expressed strictly in dimensionless ratios (\(\Pi_P, \Pi_K, \Pi_I = I / I_{\text{basal}}(M_b)\))
 * with zero calendar gating or human-only dimensional constants. Unlike conserved matter and energy,
 * information is non-rival: post-collapse or post-war survivors retain technical know-how even when
 * physical capital \(K\) is destroyed, decaying only if effective network size \(N_{\text{eff}}\)
 * falls below the Henrich transmission threshold.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class NonRivalInformationOperator extends AbstractSimulationEngine {

    /**
     * Constructs the universal non-rival information operator.
     */
    public NonRivalInformationOperator() {
        super("NonRivalInformationOperator", "Non-Rival Information & Cultural Transmission", EngineTier.TIER_2_COLLECTIVE_LAWS);
    }

    @Override
    public String getCategory() {
        return "Stratum 2: Collective Laws";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Universal Non-Rival Information Dynamics (Henrich 2004; Arthur 2009; Shannon 1948)]
               • Recombination:  dI/dt = r_rec · η · ln(1 + N_eff) · √(Π_P) · √(1 + Π_K) - λ_loss(N_eff) · (I - I_0)
               • Non-Rival Retention: Physical capital destruction does not erase surviving cohort know-how.
               • Dimensionless Ratio: Π_I = I / I_basal(M_b), scaling cross-taxa from insects to humans.
               """;
    }

    private float[] snapPop = new float[0];
    private float[] snapInfo = new float[0];

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (buffer == null) return;
        int cap = buffer.getCapacity();
        if (snapPop.length < cap) { snapPop = new float[cap]; snapInfo = new float[cap]; }
        if (buffer.getHumanPopulation() != null) System.arraycopy(buffer.getHumanPopulation(), 0, snapPop, 0, cap);
        if (buffer.getInformationBits() != null) System.arraycopy(buffer.getInformationBits(), 0, snapInfo, 0, cap);
        if (dtYears > 0.0) {
            cachedEmptyDecay = 1.0 - Math.exp(-0.20 * dtYears);
            cachedEmptyDecayDt = dtYears;
        }
    }

    private double cachedEmptyDecay = 0.0;
    private double cachedEmptyDecayDt = -1.0;

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0 || buffer.getInformationBits() == null) {
            return;
        }
        // Single responsibility: when Ether v2 Law 3/5 (ThermodynamicCapitalKernel + NetworkFlowKernel) is active,
        // NetworkFlowKernel owns Kremer-Henrich-Spolaore non-rival knowledge evolution along anisotropic G_ij.
        if (buffer.getUsefulWorkFlux() != null && buffer.getUsefulWorkFlux()[i] > 0.0f) {
            return;
        }
        double pop = buffer.getHumanPopulation()[i];
        double infoCurrent = Math.max(0.0, buffer.getInformationBits()[i]);
        OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double basalBits = Math.max(1.0, organism.basalInformationBitsPerIndividual());

        if (pop <= 0.001) {
            // Uninhabited cells lose non-materialized cultural memory exponentially
            if (infoCurrent > 0.0) {
                double decayFactor = (dtYears == cachedEmptyDecayDt) ? cachedEmptyDecay : (1.0 - Math.exp(-0.20 * dtYears));
                double decay = infoCurrent * decayFactor;
                acc.dInformationBits -= (float) decay;
            }
            return;
        }

        // Lazy initialization of living cells to at least basal biological/cultural information floor
        if (infoCurrent < basalBits) {
            double piKInit = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);
            double piPInit = organism.computeMetabolicRatio(buffer.computeCellPowerWattsPerCapita(i));
            double equilibriumInit = basalBits * (1.0 + 4.5 * Math.pow(Math.max(0.0, piKInit), 1.15) * Math.sqrt(piPInit));
            acc.dInformationBits += (float) Math.max(basalBits - infoCurrent, equilibriumInit - infoCurrent);
            return;
        }

        // 1. Effective social network size N_eff including Ring-1 neighbor contact (Henrich 2004)
        double neighborPop = 0.0;
        double neighborInfoWeighted = 0.0;
        int[] neighbors = buffer.getNeighborIndexes();
        int nbBase = i * 6;
        if (neighbors != null && nbBase + 6 <= neighbors.length) {
            float[] nbPopArr = snapPop.length >= buffer.getCapacity() ? snapPop : buffer.getHumanPopulation();
            float[] nbInfoArr = snapInfo.length >= buffer.getCapacity() ? snapInfo : buffer.getInformationBits();
            for (int k = 0; k < 6; k++) {
                int nb = neighbors[nbBase + k];
                if (nb >= 0 && nb < buffer.getCapacity()) {
                    double nbPop = Math.max(0.0, nbPopArr[nb]);
                    if (nbPop > 0.001) {
                        neighborPop += nbPop;
                        neighborInfoWeighted += nbPop * Math.max(0.0, nbInfoArr[nb]);
                    }
                }
            }
        }
        double nEff = pop + 0.25 * neighborPop;
        double fidelity = organism.culturalCopyFidelity();

        // 2. Dimensionless exergy & extended-phenotype drivers (Arthur 2009; Landauer 1961)
        double piK = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);
        double piP = organism.computeMetabolicRatio(buffer.computeCellPowerWattsPerCapita(i));
        double logNetwork = Math.log1p(nEff);

        // Combinatorial innovation rate bounded by Shannon/Landauer exergetic channel capacity
        double channelCeilingBits = basalBits * (1.0 + 25.0 * Math.pow(piP, 2.2) * (1.0 + 0.8 * piK) * logNetwork);
        double headroom = Math.max(0.0, 1.0 - (infoCurrent / Math.max(basalBits, channelCeilingBits)));
        double innovationRate = 0.045 * fidelity * logNetwork * Math.sqrt(piP) * Math.sqrt(1.0 + piK) * headroom;
        double dInfoInnovation = basalBits * innovationRate * dtYears;

        // 3. Henrich (2004) Tasmanian cultural drift when effective network size N_eff drops
        double retentionGate = SmoothMath.sigmoid(logNetwork, 4.5, 1.1);
        double forgettingRateYr = (0.004 + 0.045 * (1.0 - retentionGate)) * (1.0 - 0.7 * fidelity);
        double dInfoDecay = Math.max(0.0, infoCurrent - basalBits) * (1.0 - Math.exp(-forgettingRateYr * dtYears));

        // 4. Spatial horizontal cultural diffusion (Cavalli-Sforza & Feldman 1981)
        double dInfoDiffusion = 0.0;
        if (neighborPop > 0.001) {
            double meanNeighborInfo = neighborInfoWeighted / neighborPop;
            if (meanNeighborInfo > infoCurrent) {
                double tradeBoost = 1.0 + Math.tanh(Math.max(0.0, buffer.getCommercialFluxVolume()[i]) / 500.0);
                double diffAlpha = 1.0 - Math.exp(-0.08 * fidelity * tradeBoost * dtYears);
                dInfoDiffusion = (meanNeighborInfo - infoCurrent) * diffAlpha;
            }
        }

        acc.dInformationBits += (float) (dInfoInnovation + dInfoDiffusion - dInfoDecay);
    }
}
