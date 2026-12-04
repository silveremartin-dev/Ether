/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Ecological Degradation, Climate Stress, Pollution &amp; Overfishing Engine (Tier 1 Core Physics).
 * <p>
 * Strictly governed by smooth ($C^\infty$) conservation and regeneration equations of physical
 * observables ($N, K, B_{\text{nat}}, B_{\text{agr}}, B_{\text{fish}}, W_{\text{wood}}$, soil carbon, water)
 * with zero {@code technologyLevel} parameters and zero Tier 2 static coupling ({@code AGENTS.md} §7.2, §10.1, §10.2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class EcologicalDegradationEngine extends AbstractSimulationEngine {
    public EcologicalDegradationEngine() {
        super("EcologicalDegradationEngine", "EcologicalDegradationEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(EcologicalDegradationEngine.class);

    /** Standard human annual metabolic energy consumption ($3.362\,\text{GJ/capita/year}$). */
    public static final double HUMAN_ANNUAL_METABOLIC_ENERGY_GJ = PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ;

    /**
     * Executes one monthly ecological degradation tick across all cells.
     */

    /**
     * Computes local biophysical human carrying capacity strictly from soil organic carbon,
     * meteoric rainfall, freshwater availability, cultivated biomass, and physical capital per capita ($C^\infty$).
     *
     * @param cell H3 cell
     * @return biophysical carrying capacity (individuals)
     */
    public static double calculateCarryingCapacity(H3Cell cell) {
        if (cell == null) return 100.0;

        double soc = cell.getSoilOrganicCarbonOr(20.0);
        double soilFactor = SmoothMath.softmax(0.2, soc / 50.0, 5.0);
        double rain = cell.getRainfallOr(500.0);
        double rainFactor = SmoothMath.smoothClamp(rain / 500.0, 0.1, 2.0, 5.0);
        long h3Idx = cell.getH3Index() != null ? cell.getH3Index() : 0L;
        double cellAreaKm2 = (h3Idx != 0L)
                ? org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, 0.0)
                : org.ether.society.model.SpatialSurfaceHelper.resolveCellAreaKm2(3);
        double areaScale = Math.max(1e-4, cellAreaKm2 / org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2);
        double water = cell.getWaterResourceOr(100.0 * areaScale);
        double waterFactor = 0.8 + 0.4 * (water / (25.0 * areaScale + Math.max(0.0, water)));
        double baseCap = 50.0 * areaScale * soilFactor * rainFactor * waterFactor;

        int pop = Math.max(1, cell.getPopulationOr(1));
        double capPerCap = cell.getResourceCapitalOr(0.0) / pop;
        double agBiomass = cell.getBiomassAgricultureOr(0.0);
        double agGate = SmoothMath.sigmoid(agBiomass / areaScale, 10.0, 4.0);
        double agMultiplier = 1.0 + agGate * (0.5 + 2.0 * (1.0 - Math.exp(-agBiomass / (500.0 * areaScale))));

        // Marine & coastal fishery carrying capacity boost (shellfish, fish, marine algae)
        double marineStock = cell.getBiomassFishOr(0.0) + cell.getCoastalMarineResourceOr(0.0);
        double marineMultiplier = 1.0 + 1.2 * Math.tanh(marineStock / (800.0 * areaScale));

        // Terrestrial fauna / pastoral livestock carrying capacity boost (hunting & pastoralism)
        double liveStock = cell.getBiomassLivestockOr(0.0);
        double pastoralMultiplier = 1.0 + 0.8 * Math.tanh(liveStock / (600.0 * areaScale));

        double capitalMultiplier = 1.0 + 3.0 * (1.0 - Math.exp(-capPerCap / 250.0));

        return Math.max(2.0, baseCap * agMultiplier * marineMultiplier * pastoralMultiplier * capitalMultiplier);
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(org.ether.society.core.dod.WorldBuffer buffer, int i, double dtYears, double dtMonthly, org.ether.society.core.engine.DerivativeAccumulator acc) {
        if (dtYears <= 0.0) return;
        double safeDt = Math.max(0.0001, dtYears);
        double dtMonthlyRatio = org.ether.society.model.PhysicalUnitsHelper.yearsToMonths(safeDt);
        double areaScale = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double pop = buffer.getHumanPopulation()[i];

        double currPollution = Math.max(0.0, buffer.getPollutionLevel()[i]);
        // Continuous C^infty Michaelis-Menten biospheric assimilation (Meadows et al. 1972; Rockström et al. 2009):
        // fast chemical washout (lambda_0 = 0.80/yr) saturating smoothly toward slow radiolytic/geological decay
        // (137Cs lambda_min = 0.023105/yr) at extreme persistent loading, with zero arbitrary step at 1000.
        double lambdaWashout = 0.023105 + (0.80 - 0.023105) * (600.0 / (600.0 + currPollution));
        double attenuatedPollution = currPollution * Math.exp(-lambdaWashout * safeDt);
        double newPollution = attenuatedPollution;

        if (pop > 0.0) {
            double areaKm2 = Math.max(1e-3, buffer.getCellAreaKm2(i));
            double popDensity = buffer.getPopulationDensityPerKm2(i);
            // First-Law combustion-driven emissions: active thermal flux energyFire [GJ/yr/km^2] rather than static underground stocks
            double activeFireGJPerKm2 = (buffer.getEnergyFire() != null ? Math.max(0.0, buffer.getEnergyFire()[i]) : 0.0) / areaKm2;
            double combustionEmission = 25.0 * Math.tanh(activeFireGJPerKm2 / 50_000.0);
            double urbanEmission = 12.0 * Math.tanh(popDensity / 500.0);
            double annualEmission = combustionEmission + urbanEmission;
            newPollution = Math.max(0.0, attenuatedPollution + annualEmission * safeDt);
        }
        acc.dPollutionLevel += (float) (newPollution - currPollution);

        if (newPollution > 0.0) {
            double pollutionToxicity = newPollution / (300.0 + newPollution);
            if (!buffer.isDemographicKernelManaged()) {
                acc.dLifespan -= (float) (14.4 * pollutionToxicity * (1.0 - Math.exp(-safeDt)));
                acc.dFertility -= (float) (0.5 * pollutionToxicity * (1.0 - Math.exp(-safeDt)));
            }
            double natBio = buffer.getBiomassNatural()[i];
            if (natBio > 0.0) {
                double lossFrac = 1.0 - Math.exp(-0.02 * pollutionToxicity * safeDt);
                acc.dBiomassNatural -= (float) (natBio * lossFrac);
            }
        }
    }
}
