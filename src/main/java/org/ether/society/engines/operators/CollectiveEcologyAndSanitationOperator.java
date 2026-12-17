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
 * <h1>Stratum 2 — Collective Ecology, Sanitation, Hydrology &amp; Ecotoxicology Operator</h1>
 * <p>
 * Unifies Barnosky et al. (2011) anthropogenic habitat fragmentation &amp; megafauna pressure,
 * Wiener (1948) cybernetic pollution homeostasis, Snow (1855) / Cutler &amp; Miller (2005)
 * density-vs-sanitation waterborne mortality, Balcan et al. (2009) spatial metapopulation SEIR
 * corridor transmission, Jacobsen &amp; Adams (1958) arid evaporative soil salinization,
 * Oke (1982) built-surface urban heat island energy balance, and Colborn (1996) / Swan (2021)
 * ecotoxicological fertility drag into a single universal cross-taxa ecological operator.
 * </p>
 * <p>
 * All terms are formulated in dimensionless ratios (\(\Pi_K, \Pi_I\)) and SI physical fields
 * without calendar gates, applying seamlessly across all biological taxa.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.1.0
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

    private float[] snapPop = new float[0];
    private float[] snapPol = new float[0];

    @Override
    public void prepareTick(WorldBuffer buffer, double dtYears) {
        if (buffer == null) return;
        int cap = buffer.getCapacity();
        if (snapPop.length < cap) { snapPop = new float[cap]; snapPol = new float[cap]; }
        if (buffer.getHumanPopulation() != null) System.arraycopy(buffer.getHumanPopulation(), 0, snapPop, 0, cap);
        if (buffer.getPollutionLevel() != null) System.arraycopy(buffer.getPollutionLevel(), 0, snapPol, 0, cap);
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

        boolean sixLawsActive = buffer.getUsefulWorkFlux() != null && buffer.getUsefulWorkFlux()[i] > 0.0f;

        // 1. Barnosky et al. (2011) anthropized land-use fragmentation pressure on wild ecosystems
        // Contract 4 Single Responsibility: yielded to Law 1 (EnvironmentalKernel land-area conservation) when active.
        if (!sixLawsActive) {
            double cropConversionShare = biomassAgriT / (biomassAgriT + biomassNatT + 1.0);
            double settlementFootprint = 0.35 * Math.tanh(popDensityPerKm2 / 50.0) * SmoothMath.sigmoid(piK, 0.35, 0.15);
            double anthropizedFraction = Math.clamp(cropConversionShare + settlementFootprint, 0.0, 1.0);

            if (biomassNatT > 0.0 && anthropizedFraction > 0.05) {
                double fragmentationLossRateYr = 0.015 * Math.pow(anthropizedFraction, 1.4);
                double deltaNatLossT = biomassNatT * (1.0 - Math.exp(-fragmentationLossRateYr * dtYears));
                acc.dBiomassNatural -= (float) deltaNatLossT;
            }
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

        // 3. Jacobsen & Adams (1958) arid evaporative soil salinization under intensive cultivation
        double tempC = buffer.getTemperature() != null ? buffer.getTemperature()[i] : 15.0;
        double precipMm = buffer.getRainfall() != null ? buffer.getRainfall()[i] : 800.0;
        if (biomassAgriT > 1.0 && tempC > 18.0 && precipMm < 400.0) {
            double aridityFactor = SmoothMath.sigmoid(tempC, 20.0, 3.0) * SmoothMath.sigmoid(350.0 - precipMm, 50.0, 40.0);
            double drainageMitigation = 1.0 - 0.65 * SmoothMath.sigmoid(piK, 25.0, 8.0);
            double salinizationRateYr = 0.008 * aridityFactor * drainageMitigation;
            double agriLossKg = buffer.getBiomassAgriculture()[i] * (1.0 - Math.exp(-salinizationRateYr * dtYears));
            acc.dBiomassAgriculture -= (float) agriLossKg;
        }

        // 4. Snow (1855) / Cutler & Miller (2005) sanitation vs crowding + Balcan (2009) corridor SEIR + Colborn (1996) ecotoxicology
        // Contract 4 Single Responsibility: baseline crowding waterborne mortality is owned by Law 4 (DemographicKernel mu_crowd) when active.
        double crowdingRisk = SmoothMath.sigmoid(popDensityPerKm2, 250.0, 80.0);
        double sanitationProtection = SmoothMath.sigmoid(piK, 18.0, 6.0);
        double waterborneMortalityYr = sixLawsActive ? 0.0 : (0.004 * crowdingRisk * (1.0 - 0.88 * sanitationProtection));

        // Ecotoxicological fertility/survival drag from persistent chemical pollution (Colborn 1996; Swan 2021)
        double ecotoxDragYr = 0.003 * SmoothMath.sigmoid(pollution, 60.0, 20.0);

        // Spatial metapopulation corridor contagion from Ring-1 neighbors (Balcan et al. 2009)
        double corridorContagionYr = 0.0;
        double flux = buffer.getCommercialFluxVolume() != null ? Math.max(0.0, buffer.getCommercialFluxVolume()[i]) : 0.0;
        int[] neighbors = buffer.getNeighborIndexes();
        int nbBase = i * 6;
        if (flux > 1.0 && crowdingRisk > 0.05 && neighbors != null && nbBase + 6 <= neighbors.length) {
            double neighborStress = 0.0;
            int validNb = 0;
            float[] nbPopArr = snapPop.length >= buffer.getCapacity() ? snapPop : buffer.getHumanPopulation();
            float[] nbPolArr = snapPol.length >= buffer.getCapacity() ? snapPol : buffer.getPollutionLevel();
            for (int k = 0; k < 6; k++) {
                int nb = neighbors[nbBase + k];
                if (nb >= 0 && nb < buffer.getCapacity() && nbPopArr[nb] > 1.0) {
                    neighborStress += Math.min(1.0, Math.max(0.0, nbPolArr[nb]) / 100.0);
                    validNb++;
                }
            }
            if (validNb > 0) {
                corridorContagionYr = 0.0015 * crowdingRisk * (1.0 - 0.80 * sanitationProtection)
                        * Math.tanh(flux / 500.0) * (neighborStress / validNb);
            }
        }

        // Oke (1982) built-surface heat island thermal load adds minor energetic/pollution pressure at extreme built density
        if (popDensityPerKm2 > 500.0 && piK > 5.0) {
            double uhiLoad = 0.002 * Math.log10(1.0 + popDensityPerKm2 * 0.01) * SmoothMath.sigmoid(piK, 10.0, 4.0);
            acc.dPollutionLevel += (float) (uhiLoad * dtYears);
        }

        // 5. Boserup (1965) density-driven niche-construction & hydrological habitat engineering (dams/canals/polders)
        // Universal across niche-constructing taxa (beaver dams, termite fungus gardens, human irrigation)
        double nicheIntensity = SmoothMath.sigmoid(popDensityPerKm2, 25.0, 12.0) * SmoothMath.sigmoid(piK, 0.35, 0.15);
        double waterStock = buffer.getWaterResource() != null ? Math.max(0.0, buffer.getWaterResource()[i]) : 100.0;
        if (nicheIntensity > 0.02 && waterStock > 5.0) {
            double hydrologicalRetention = 0.015 * nicheIntensity * SmoothMath.sigmoid(precipMm, 300.0, 100.0);
            acc.dWaterResource += (float) (waterStock * 0.01 * hydrologicalRetention * dtYears);
        }

        // 6. Coastal inundation / marine submersion physical exposure (IPCC elevation-driven retreat)
        double elevM = buffer.getElevation() != null ? buffer.getElevation()[i] : 50.0;
        if (elevM > 0.0 && elevM < 5.0 && tempC > 16.0) {
            double floodExposure = (1.0 - elevM / 5.0) * SmoothMath.sigmoid(tempC, 17.0, 2.5);
            double dikeProtection = SmoothMath.sigmoid(piK, 20.0, 6.0);
            double coastalDragYr = 0.004 * floodExposure * (1.0 - 0.85 * dikeProtection);
            acc.dResourceCapital -= (float) (buffer.getResourceCapital()[i] * (1.0 - Math.exp(-coastalDragYr * dtYears)));
        }

        double totalBioMortalityYr = waterborneMortalityYr + ecotoxDragYr + corridorContagionYr;
        if (totalBioMortalityYr > 1.0e-6) {
            double deltaPop = pop * (1.0 - Math.exp(-totalBioMortalityYr * dtYears));
            acc.dHumanPopulation -= (float) deltaPop;
        }
    }
}
