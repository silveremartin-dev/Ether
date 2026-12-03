/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.database.components.BiomassState;
import org.ether.society.database.components.ClimateState;
import org.ether.society.database.components.DemographicState;
import org.ether.society.database.components.MineralState;
import org.ether.society.model.OrganismBiophysicalProfile;

/**
 * Adapter and diagnostic utility for {@link WorldBuffer}.
 * Bridges Data-Oriented Design (SoA primitive arrays) with object component models
 * and computes thermodynamic power flux and emergent technology diagnostics.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class WorldBufferComponentAdapter {

    private WorldBufferComponentAdapter() {
        // Utility class
    }

    /**
     * Extracts an immutable {@link ClimateState} component for a cell index.
     *
     * @param buffer source world buffer
     * @param index cell buffer index
     * @return climate state component
     */
    public static ClimateState getClimateState(WorldBuffer buffer, int index) {
        return new ClimateState(
                buffer.getTemperature()[index],
                buffer.getRainfall()[index],
                0.30,
                0.0,
                0.0
        );
    }

    /**
     * Updates buffer climate variables from an immutable {@link ClimateState} component.
     *
     * @param buffer target world buffer
     * @param index cell buffer index
     * @param state climate state component
     */
    public static void setClimateState(WorldBuffer buffer, int index, ClimateState state) {
        if (state == null) return;
        buffer.getTemperature()[index] = (float) state.temperature();
        buffer.getRainfall()[index] = (float) state.rainfall();
    }

    /**
     * Extracts an immutable {@link BiomassState} component for a cell index.
     *
     * @param buffer source world buffer
     * @param index cell buffer index
     * @return biomass state component
     */
    public static BiomassState getBiomassState(WorldBuffer buffer, int index) {
        return new BiomassState(
                buffer.getHumanPopulation()[index],
                buffer.getBiomassLivestock()[index],
                buffer.getBiomassFish()[index],
                buffer.getBiomassAgriculture()[index],
                buffer.getBiomassNatural()[index],
                buffer.getFoodResource()[index],
                buffer.getWaterResource()[index],
                buffer.getWoodResource()[index],
                10.0,
                0.0
        );
    }

    /**
     * Updates buffer biomass variables from an immutable {@link BiomassState} component.
     *
     * @param buffer target world buffer
     * @param index cell buffer index
     * @param state biomass state component
     */
    public static void setBiomassState(WorldBuffer buffer, int index, BiomassState state) {
        if (state == null) return;
        buffer.getHumanPopulation()[index] = (float) state.humanPopulation();
        buffer.getBiomassLivestock()[index] = (float) state.biomassLivestock();
        buffer.getBiomassFish()[index] = (float) state.biomassFish();
        buffer.getBiomassAgriculture()[index] = (float) state.biomassAgriculture();
        buffer.getBiomassNatural()[index] = (float) state.biomassNatural();
        buffer.getFoodResource()[index] = (float) state.foodResource();
        buffer.getWaterResource()[index] = (float) state.waterResource();
        buffer.getWoodResource()[index] = (float) state.woodResource();
    }

    /**
     * Extracts an immutable {@link DemographicState} component for a cell index.
     *
     * @param buffer source world buffer
     * @param index cell buffer index
     * @return demographic state component
     */
    public static DemographicState getDemographicState(WorldBuffer buffer, int index) {
        return new DemographicState(
                (int) buffer.getHumanPopulation()[index],
                buffer.getLifespan()[index],
                buffer.getFertility()[index],
                buffer.getGiniIndex()[index],
                1
        );
    }

    /**
     * Updates buffer demographic variables from an immutable {@link DemographicState} component.
     *
     * @param buffer target world buffer
     * @param index cell buffer index
     * @param state demographic state component
     */
    public static void setDemographicState(WorldBuffer buffer, int index, DemographicState state) {
        if (state == null) return;
        buffer.getLifespan()[index] = (float) state.lifespan();
        buffer.getFertility()[index] = (float) state.fertility();
        buffer.getGiniIndex()[index] = (float) state.giniIndex();
    }

    /**
     * Extracts an immutable {@link MineralState} component for a cell index.
     *
     * @param buffer source world buffer
     * @param index cell buffer index
     * @return mineral state component
     */
    public static MineralState getMineralState(WorldBuffer buffer, int index) {
        return new MineralState(
                buffer.getResourceCoal()[index],
                buffer.getResourceOil()[index],
                buffer.getResourceGas()[index],
                buffer.getResourceUranium()[index],
                buffer.getMetalResource()[index],
                0.0,
                0.0,
                87.0,
                buffer.getFreshwaterAquifer()[index],
                buffer.getFreshwaterAquifer()[index]
        );
    }

    /**
     * Updates buffer mineral variables from an immutable {@link MineralState} component.
     *
     * @param buffer target world buffer
     * @param index cell buffer index
     * @param state mineral state component
     */
    public static void setMineralState(WorldBuffer buffer, int index, MineralState state) {
        if (state == null) return;
        buffer.getResourceCoal()[index] = (float) state.resourceCoal();
        buffer.getResourceOil()[index] = (float) state.resourceOil();
        buffer.getResourceGas()[index] = (float) state.resourceGas();
        buffer.getResourceUranium()[index] = (float) state.resourceUranium();
        buffer.getMetalResource()[index] = (float) state.resourceMetal();
        buffer.getFreshwaterAquifer()[index] = (float) state.freshwaterAquifer();
    }

    /**
     * Calculates total somatic and exosomatic mechanical and thermal power flux per individual in Watts,
     * calibrated to Vaclav Smil (2017) <i>Energy and Civilization: A History</i>.
     *
     * @param buffer source world buffer
     * @param index cell buffer index
     * @return total continuous power dissipated per capita in Watts (\(\text{W}\))
     */
    public static float computeCellPowerWattsPerCapita(WorldBuffer buffer, int index) {
        if (index < 0 || index >= buffer.getCapacity()) return 0.0f;
        float pop = buffer.getHumanPopulation()[index];
        if (pop <= 0.001f) return 0.0f;
        OrganismBiophysicalProfile organismProfile = buffer.getOrganismProfile();
        double basalW = organismProfile.basalMetabolicPowerWatts();
        double kpc = Math.max(0.0, buffer.getResourceCapital()[index] / pop);
        // 1. Somatic basal + mechanical labor + domestic hearth/firewood thermal baseline (~348 W/cap in foraging bands, Smil 2017)
        double woodBiomassKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(
                Math.max(0.0, buffer.getBiomassNatural()[index]) + Math.max(0.0, buffer.getWoodResource()[index]));
        double woodThermalW = 212.0 * Math.tanh((woodBiomassKg + 50.0) / 50.0);
        // 2. Domesticated draft animal traction (oxen/horses/mules, Smil 2017: ~450 W peak, ~60 W continuous mean per animal) + plows
        double livestockPerCapTonnes = buffer.getBiomassLivestock() != null ? Math.max(0.0, buffer.getBiomassLivestock()[index] / pop) : 0.0;
        double draftAnimalW = 65.0 * Math.tanh(livestockPerCapTonnes / 0.25) * SmoothMath.sigmoid(kpc, 25.0, 12.0);
        double draftToolW = 25.0 * Math.tanh(SmoothMath.softplus(kpc - 80.0, 0.05) / 180.0);
        // 3. Waterwheels, windmills, sail & proto-industrial metallurgical furnaces (Smil 2017: Roman/Song/Edo hydraulic & charcoal regime)
        double explicitWindSolarW = 0.0;
        if (buffer.getEnergyWind() != null && buffer.getEnergySolar() != null) {
            explicitWindSolarW = org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(
                    Math.max(0.0, buffer.getEnergyWind()[index]) + Math.max(0.0, buffer.getEnergySolar()[index])) / pop;
        }
        double millAndCharcoalW = 220.0 * Math.tanh(SmoothMath.softplus(kpc - 320.0, 0.05) / 420.0)
                + explicitWindSolarW;
        // 4. Wrigley (1988, 2010) / Carnot (1824) Organic-to-Mineral Thermodynamic Gate:
        // Mineral prime movers (steam/coal & modern hydrocarbon/nuclear grids) require actual physical fossil/nuclear
        // stocks and active thermal combustion flux (energyFire) rather than bootstrapping ex nihilo from K/N alone.
        double coalT = buffer.getResourceCoal() != null ? Math.max(0.0, buffer.getResourceCoal()[index]) : 0.0;
        double oilT = buffer.getResourceOil() != null ? Math.max(0.0, buffer.getResourceOil()[index]) : 0.0;
        double gasT = buffer.getResourceGas() != null ? Math.max(0.0, buffer.getResourceGas()[index]) : 0.0;
        double uraniumT = buffer.getResourceUranium() != null ? Math.max(0.0, buffer.getResourceUranium()[index]) : 0.0;
        double mineralStockEqT = coalT + oilT + gasT + uraniumT * 500.0;
        double activeFireW = buffer.getEnergyFire() != null
                ? org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(Math.max(0.0, buffer.getEnergyFire()[index])) / pop
                : 0.0;
        double mineralGate = Math.tanh(mineralStockEqT / (50.0 + 0.05 * pop))
                * (0.15 + 0.85 * SmoothMath.sigmoid(activeFireW, 180.0, 60.0));
        // Coal/steam & early internal combustion prime movers (activates smoothly above kpc ~ 1000 kg/cap, up to +600 W/cap)
        double steamCoalW = 600.0 * Math.tanh(SmoothMath.softplus(kpc - 1000.0, 0.02) / 1800.0) * mineralGate;
        // 5. Modern electric/hydrocarbon/nuclear/solar grid (activates smoothly above kpc ~ 4000 kg/cap, up to +1350 W/cap)
        double modernGridW = 1350.0 * Math.tanh(SmoothMath.softplus(kpc - 4000.0, 0.01) / 10000.0) * mineralGate;
        return (float) (basalW + 39.0 + woodThermalW + draftAnimalW + draftToolW + millAndCharcoalW + steamCoalW + modernGridW);
    }

    /**
     * Computes total available edible caloric infrastructure (\(\text{GJ}\)) in cell {@code index},
     * combining stored granary reserves ({@code foodResource}) with standing harvestable crop grain
     * ({@code biomassAgriculture}), livestock, fisheries, and wild edible flora ({@code AGENTS.md} Contract 2 &amp; 4).
     *
     * @param buffer source world buffer
     * @param index  cell slot index
     * @return total available edible caloric energy in Gigajoules (\(\text{GJ}\))
     */
    public static double computeAvailableEdibleCaloricGJ(WorldBuffer buffer, int index) {
        if (buffer == null || index < 0 || index >= buffer.getCapacity()) {
            return 0.0;
        }
        double storedFoodGJ = buffer.getFoodResource() != null ? Math.max(0.0, buffer.getFoodResource()[index]) : 0.0;
        double bioAgriKg = buffer.getBiomassAgriculture() != null ? Math.max(0.0, buffer.getBiomassAgriculture()[index]) : 0.0;
        double bioLivestockTons = buffer.getBiomassLivestock() != null ? Math.max(0.0, buffer.getBiomassLivestock()[index]) : 0.0;
        double bioFishTons = buffer.getBiomassFish() != null ? Math.max(0.0, buffer.getBiomassFish()[index]) : 0.0;
        double bioNatTons = buffer.getBiomassNatural() != null ? Math.max(0.0, buffer.getBiomassNatural()[index]) : 0.0;

        double edibleAgriGJ = org.ether.society.model.PhysicalUnitsHelper.biomassKgToEnergyGJ(
                bioAgriKg * 0.70, org.ether.society.model.PhysicalConstants.BIOMASS_ENERGY_DENSITY_GRAIN_DRY_MJ_PER_KG);
        double edibleLivestockGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioLivestockTons * 0.15, org.ether.society.model.PhysicalConstants.BIOMASS_ENERGY_DENSITY_FAUNA_MJ_PER_KG);
        double edibleFishGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioFishTons * 0.25, org.ether.society.model.PhysicalConstants.BIOMASS_ENERGY_DENSITY_MARINE_MJ_PER_KG);
        double edibleWildGJ = org.ether.society.model.PhysicalUnitsHelper.biomassTonnesToEnergyGJ(
                bioNatTons * 0.0005, org.ether.society.model.PhysicalConstants.BIOMASS_ENERGY_DENSITY_FLORA_WILD_MJ_PER_KG);

        return storedFoodGJ + edibleAgriGJ + edibleLivestockGJ + edibleFishGJ + edibleWildGJ;
    }

    /**
     * Computes the strictly <i>a posteriori</i> Garrett-Lotka emergent exergy-capital diagnostic index
     * for a cell buffer index.
     *
     * @param buffer source world buffer
     * @param index primitive cell buffer index
     * @return dimensionless emergent technology diagnostic in \([0.0, 10.0]\)
     */
    public static float computeEmergentTechnologyDiagnostic(WorldBuffer buffer, int index) {
        if (index < 0 || index >= buffer.getCapacity()) return 0.0f;
        float pop = buffer.getHumanPopulation()[index];
        if (pop > 0.001f) {
            double powerW = computeCellPowerWattsPerCapita(buffer, index);
            double kpc = Math.max(0.0, buffer.getResourceCapital()[index] / pop);
            return (float) H3CellPhysicsAndStateHelper.computeGarrettLotkaEmergentIndex(
                    powerW, kpc, buffer.getOrganismProfile().basalMetabolicPowerWatts());
        }
        return 0.0f;
    }
}
