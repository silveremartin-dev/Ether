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
import org.ether.society.model.PhysicalUnitsHelper;
import org.ether.society.model.SpatialSurfaceHelper;

/**
 * <h1>Stratum 2 — Collective Ecology, Land-Use Pressure &amp; Homeostasis Operator</h1>
 * <p>
 * Unifies Barnosky et al. (2011) anthropogenic habitat fragmentation &amp; megafauna pressure,
 * Boserup (1965) density-driven agro-ecological intensification, and Wiener (1948) cybernetic
 * pollution homeostasis into a single universal cross-taxa ecological feedback operator.
 * </p>
 * <p>
 * Couples wild standing biomass ({@code biomassNatural}) smoothly to anthropized land-use fraction
 * (monoculture conversion + dense settlement footprint), resolving modern ecological overestimation
 * ({@code megafaunaIndex} / Cat B #4) without hardcoded calendar gates.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class CollectiveEcologyAndSanitationOperator extends AbstractSimulationEngine {

    /**
     * Constructs the universal collective ecology &amp; homeostasis operator.
     */
    public CollectiveEcologyAndSanitationOperator() {
        super("CollectiveEcologyAndSanitationOperator", "Collective Ecology & Land-Use Pressure Law", EngineTier.TIER_2_COLLECTIVE_LAWS);
    }

    @Override
    public String getCategory() {
        return "Stratum 2: Collective Laws";
    }

    @Override
    public String getEquationsTooltip() {
        return """
               [Universal Land-Use Fragmentation & Homeostasis (Barnosky et al. 2011; Boserup 1965; Wiener 1948)]
               • Anthropized Land Fraction: f_anthro = clamp(B_agr / (B_agr + B_nat) + 0.35 tanh(ρ_pop / 50), 0, 1)
               • Habitat Pressure:          dB_nat/dt = -k_frag · f_anthro · B_nat (bounded by conservation)
               • Cybernetic Abatement:      High-Π_I societies damp industrial pollution via negative feedback
               """;
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || dtYears <= 0.0) {
            return;
        }
        double pop = buffer.getHumanPopulation()[i];
        if (pop <= 0.001) {
            return;
        }

        OrganismBiophysicalProfile organism = buffer.getOrganismProfile();
        double cellAreaKm2 = Math.max(1.0e-3, SpatialSurfaceHelper.resolveCellAreaKm2(buffer, i));
        double popDensityPerKm2 = pop / cellAreaKm2;
        double biomassNatT = Math.max(0.0, buffer.getBiomassNatural()[i]);
        double biomassAgriT = PhysicalUnitsHelper.kgToMetricTonnes(Math.max(0.0, buffer.getBiomassAgriculture()[i]));
        double piK = organism.computeExtendedPhenotypeRatio(buffer.getResourceCapital()[i], pop);

        // 1. Barnosky et al. (2011) anthropized land-use fragmentation pressure on wild ecosystems (fixes Cat B #4)
        double cropConversionShare = biomassAgriT / (biomassAgriT + biomassNatT + 1.0);
        double settlementFootprint = 0.35 * Math.tanh(popDensityPerKm2 / 50.0) * SmoothMath.sigmoid(piK, 0.35, 0.15);
        double anthropizedFraction = Math.clamp(cropConversionShare + settlementFootprint, 0.0, 1.0);

        if (biomassNatT > 0.0 && anthropizedFraction > 0.05) {
            double fragmentationLossRateYr = 0.015 * Math.pow(anthropizedFraction, 1.4);
            double deltaNatLossT = biomassNatT * (1.0 - Math.exp(-fragmentationLossRateYr * dtYears));
            acc.dBiomassNatural -= (float) deltaNatLossT;
        }

        // 2. Wiener (1948) cybernetic negative-feedback pollution abatement in high-information societies
        double pollution = Math.max(0.0, buffer.getPollutionLevel()[i]);
        if (pollution > 1.0 && buffer.getInformationBits() != null) {
            double piI = Math.max(0.0, buffer.getInformationBits()[i]) / Math.max(1.0, organism.basalInformationBitsPerIndividual());
            double regulatoryCapacity = SmoothMath.sigmoid(Math.log1p(piI), 5.0, 1.0) * SmoothMath.sigmoid(piK, 15.0, 5.0);
            if (regulatoryCapacity > 0.01) {
                double abatement = pollution * (1.0 - Math.exp(-0.08 * regulatoryCapacity * dtYears));
                acc.dPollutionLevel -= (float) abatement;
            }
        }
    }
}
