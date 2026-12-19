/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.PhysicalConstants;
import org.ether.society.model.PhysicalUnitsHelper;

/**
 * Stateless biophysical foraging and edible caloric flux helper for {@link DemographicKernel}.
 * <p>
 * Implements Holling Type II wild foraging, climate-modulated woody biomass residence time,
 * Hatton et al. (2015) trophic herbivore scaling, and agricultural/livestock/marine caloric
 * conversion strictly via {@link PhysicalUnitsHelper} (AGENTS.md Contract 2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class DemographicForagingHelper {

    private DemographicForagingHelper() {
    }

    /**
     * Computes continuous biophysical annual edible wild phytomass flux rate (\(\text{yr}^{-1}\))
     * per unit standing biomass from temperature and precipitation (zero discrete biome switches).
     *
     * @param tempC  mean surface temperature (°C)
     * @param rainMm annual precipitation (mm/yr)
     * @return annual edible wild flux fraction of standing biomass (\(\text{yr}^{-1}\))
     */
    public static double computeClimateEdibleWildFractionPerYear(double tempC, double rainMm) {
        double safeRain = Math.max(0.0, rainMm);
        double forestAffinity = SmoothMath.sigmoid(safeRain, 450.0, 166.67)
                * SmoothMath.sigmoid(tempC, 2.0, 4.0);
        double residenceYears = 4.0 + 21.0 * forestAffinity;
        double thermalSeason = 0.05 + 0.95 * SmoothMath.sigmoid(tempC, 2.0, 5.0);
        double moistureSeason = safeRain / (safeRain + 300.0);
        return (0.0005 / residenceYears) * thermalSeason * moistureSeason;
    }

    /**
     * Computes annual wild foraging caloric harvest flux (\(\text{GJ}\cdot\text{yr}^{-1}\)) under a
     * Holling Type II functional response (Holling 1959; Charnov 1976; Kelly 2013; Tallavaara et al. 2018).
     *
     * @param bioNaturalTons standing wild terrestrial biomass in metric tonnes
     * @param cellPop        population in the cell (individuals)
     * @param cellAreaKm2    geodesic cell area in \(\text{km}^2\)
     * @param tempC          mean surface air temperature (°C)
     * @param rainMm         annual precipitation (mm/yr)
     * @return annual wild edible food flux in \(\text{GJ}\cdot\text{yr}^{-1}\)
     */
    public static double computeHollingTypeIIWildHarvestGJ(
            double bioNaturalTons, double cellPop, double cellAreaKm2, double tempC, double rainMm) {
        if (bioNaturalTons <= 0.0 || cellPop <= 0.0) {
            return 0.0;
        }
        double safeAreaKm2 = Math.max(1e-3, cellAreaKm2);
        double ediblePlantFraction = computeClimateEdibleWildFractionPerYear(tempC, rainMm);
        double ediblePlantGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioNaturalTons * ediblePlantFraction, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FLORA_WILD_MJ_PER_KG);
        double prodDensityTPerKm2 = bioNaturalTons / safeAreaKm2;
        double herbivoreStandingTons = 0.01 * Math.pow(prodDensityTPerKm2, 0.75) * safeAreaKm2;
        double edibleGameGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                herbivoreStandingTons * 0.015, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG);
        double pathogenCanopyFactor = 1.0 - 0.45 * SmoothMath.sigmoid(tempC, 24.0, 3.0) * SmoothMath.sigmoid(rainMm, 1800.0, 350.0);
        double maxEdibleWildGJ = (ediblePlantGJ + edibleGameGJ) * pathogenCanopyFactor;
        double edibleDensityGJPerKm2 = maxEdibleWildGJ / safeAreaKm2;
        final double searchRateKm2PerYr = 1.8;
        final double handlingTimeYrPerGJ = 0.20;
        double perCapitaIntakeGJ = (searchRateKm2PerYr * edibleDensityGJPerKm2)
                / (1.0 + searchRateKm2PerYr * handlingTimeYrPerGJ * edibleDensityGJPerKm2);
        return Math.min(maxEdibleWildGJ, cellPop * perCapitaIntakeGJ);
    }

    /**
     * Computes annual edible caloric food harvest flux (\(\text{GJ/yr}\)) across all four biomass pools.
     *
     * @param bioNaturalTons   wild standing biomass (t)
     * @param bioAgriKg        cultivated crop biomass (kg)
     * @param bioLivestockTons domesticated livestock biomass (t)
     * @param bioFishTons      aquatic/marine fishery biomass (t)
     * @param cellPop          living population count
     * @param cellAreaKm2      geodesic cell area (\(\text{km}^2\))
     * @param tempC            mean air temperature (°C)
     * @param rainMm           annual precipitation (mm/yr)
     * @return total edible annual caloric flux in \(\text{GJ/yr}\)
     */
    public static double computeAnnualEdibleFoodFluxGJ(
            double bioNaturalTons, double bioAgriKg, double bioLivestockTons, double bioFishTons,
            double cellPop, double cellAreaKm2, double tempC, double rainMm) {
        double edibleNaturalGJ = computeHollingTypeIIWildHarvestGJ(bioNaturalTons, cellPop, cellAreaKm2, tempC, rainMm);
        double edibleAgriGJ = PhysicalUnitsHelper.biomassKgToEnergyGJ(
                bioAgriKg * 0.70, PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
        double edibleFaunaGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioLivestockTons * 0.15, PhysicalConstants.BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG);
        double edibleFishGJ = PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioFishTons * 0.25, PhysicalConstants.BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG);
        return edibleNaturalGJ + edibleAgriGJ + edibleFaunaGJ + edibleFishGJ;
    }
}
