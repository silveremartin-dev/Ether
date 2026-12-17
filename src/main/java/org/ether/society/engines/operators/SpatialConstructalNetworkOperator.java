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
import org.ether.society.model.SpatialSurfaceHelper;

/**
 * <h1>Stratum 2 — Spatial Constructal Flow, Allometry &amp; Network Exchange Operator</h1>
 * <p>
 * Unifies Bejan (1996, 2016) Constructal flow conductance, West &amp; Bettencourt (2007) urban
 * superlinear interaction scaling (\(N^{1.15}\)) vs. sublinear infrastructure scaling (\(N^{0.85}\)),
 * Tinbergen (1962) gravity trade flux, and Von Thünen / Krugman spatial agglomeration into a single
 * dimensionless cross-taxa operator.
 * </p>
 * <p>
 * Updates {@code commercialFluxVolume} directly from physical transport conductance, organism
 * locomotion scaling (\(v \propto M_b^{1/6}\)), and inter-cell surplus gradients so post-hoc
 * trade and zero-containment telemetry read real physical exchange volumes (Cat B #1).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class SpatialConstructalNetworkOperator extends AbstractSimulationEngine {

    /**
     * Constructs the universal spatial constructal &amp; network operator.
     */
    public SpatialConstructalNetworkOperator() {
        super("SpatialConstructalNetworkOperator", "Spatial Constructal Flow & Allometry Law", EngineTier.TIER_2_COLLECTIVE_LAWS);
    }

    @Override
    public String getCategory() {
        return "Stratum 2: Collective Laws";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Universal Constructal Flow & Allometric Scaling (Bejan 1996; Bettencourt et al. 2007; Tinbergen 1962)]
               • Locomotion Scaling:    v_0 = 28 · (M_b / 65)^(1/6) [km/day]
               • Network Conductance:   G_flow ∝ v_eff(Π_K, Π_P) · N^1.15 / (1 + terrain_friction)
               • Physical Trade Flux:   dV_trade/dt relaxes smoothly to Constructal gravity exchange volume
               """;
    }

    private float[] snapPop = new float[0];

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (buffer == null) return;
        int cap = buffer.getCapacity();
        if (snapPop.length < cap) snapPop = new float[cap];
        if (buffer.getHumanPopulation() != null) System.arraycopy(buffer.getHumanPopulation(), 0, snapPop, 0, cap);
        if (dtYears > 0.0) {
            cachedEmptyDecay = 1.0 - Math.exp(-0.5 * dtYears);
            cachedFluxRelax = 1.0 - Math.exp(-1.2 * dtYears);
            cachedDt = dtYears;
        }
    }

    private double cachedEmptyDecay = 0.0;
    private double cachedFluxRelax = 0.0;
    private double cachedDt = -1.0;

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) {
            return;
        }
        // Contract 4 Single Responsibility: when Law 5 (NetworkFlowKernel) is active on this cell,
        // it is the sole owner of conservative anisotropic conductance trade flux (commercialFluxVolume).
        if (buffer.getUsefulWorkFlux() != null && buffer.getUsefulWorkFlux()[i] > 0.0f) {
            return;
        }
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.001) {
            double curFlux = buffer.getCommercialFluxVolume()[i];
            if (curFlux > 0.0) {
                double emptyDecay = (dtYears == cachedDt) ? cachedEmptyDecay : (1.0 - Math.exp(-0.5 * dtYears));
                acc.dCommercialFluxVolume -= (float) (curFlux * emptyDecay);
            }
            return;
        }

        OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double piK = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);
        double piP = organism.computeMetabolicRatio(buffer.computeCellPowerWattsPerCapita(i));
        double areaScale = Math.max(1.0e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double popDensityEq = pop / areaScale;

        // 1. Constructal transport conductance scaled by Bejan-Marden locomotion speed v_0(M_b)
        // Includes Archimedes buoyancy, Froude hull hydrodynamics (tonnage scaling), and ice-free waterways
        double baseSpeedRatio = organism.basalLocomotionSpeedKmPerDay() / 28.0;
        double transportCapitalBoost = 1.0 + 3.5 * Math.tanh(piK / 4.0) + 12.0 * SmoothMath.sigmoid(piP, 5.5, 1.5);
        double elevM = buffer.getElevation() != null ? buffer.getElevation()[i] : 0.0;
        double tempC = buffer.getTemperature() != null ? buffer.getTemperature()[i] : 15.0;
        boolean iceFreeWaterway = elevM <= 25.0 && tempC > 0.0;
        double froudeHullFactor = iceFreeWaterway ? (1.0 + 0.65 * SmoothMath.sigmoid(piK, 6.0, 2.5)) : 1.0;
        double terrainFriction = iceFreeWaterway
                ? (0.35 + 0.65 * (1.0 - SmoothMath.sigmoid(piK, 0.50, 0.20))) / froudeHullFactor
                : 1.0 + 0.45 * (Math.max(0.0, elevM) / 1500.0);

        // 2. Inter-cell Tinbergen gravity gradient across Ring-1 neighbors
        double neighborMassSum = 0.0;
        int[] neighbors = buffer.getNeighborIndexes();
        int nbBase = i * 6;
        if (neighbors != null && nbBase + 6 <= neighbors.length) {
            float[] nbPopArr = snapPop.length >= buffer.getCapacity() ? snapPop : buffer.getHumanPopulation();
            for (int k = 0; k < 6; k++) {
                int nb = neighbors[nbBase + k];
                if (nb >= 0 && nb < buffer.getCapacity()) {
                    neighborMassSum += Math.max(0.0, nbPopArr[nb]);
                }
            }
        }
        // Superlinear interaction intensity (Bettencourt et al. 2007: N^1.15 vs linear N)
        double superlinearScale = Math.pow(Math.max(1.0, popDensityEq), 0.15);
        double exchangeActivation = SmoothMath.sigmoid(piK, 0.30, 0.12) * SmoothMath.sigmoid(popDensityEq, 30.0, 12.0);
        double targetFluxVolume = exchangeActivation
                * (baseSpeedRatio * transportCapitalBoost * superlinearScale / terrainFriction)
                * Math.sqrt(Math.max(0.0, pop * Math.max(1.0, neighborMassSum))) * 0.0025;

        double curFlux = buffer.getCommercialFluxVolume()[i];
        double relax = (dtYears == cachedDt) ? cachedFluxRelax : (1.0 - Math.exp(-1.2 * dtYears));
        acc.dCommercialFluxVolume += (float) ((targetFluxVolume - curFlux) * relax);
    }
}
