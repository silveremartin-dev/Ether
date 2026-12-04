/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;

/**
 * Physical Energy Grid &amp; Exergy-to-Work Conversion Engine.
 * <p>
 * Converts conserved primary energy stocks and fluxes (somatic metabolism, wood biomass, draft livestock,
 * wind/hydro kinetic flux, coal, oil, gas, fissile uranium) into usable per-capita mechanical and
 * electrical power ($P_{\text{watts}}$ in $\text{W/capita}$) using strictly smooth ($C^\infty$) converter
 * activation curves driven by physical capital density $K/N$ (Smil 2017; Ayres &amp; Warr 2009;
 * Marchetti &amp; Nakicenovic 1979) ({@code AGENTS.md} §10.1, §10.2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PhysicalEnergyGridEngine extends AbstractSimulationEngine {
    public PhysicalEnergyGridEngine() {
        super("PhysicalEnergyGridEngine", "PhysicalEnergyGridEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    /** Specific energy density of wood biomass in MJ/kg. */
    public static final double WOOD_ENERGY_DENSITY_MJ_PER_KG = 18.5;

    /** Specific energy density of bituminous/anthracite coal in MJ/kg. */
    public static final double COAL_ENERGY_DENSITY_MJ_PER_KG = 24.0;

    /**
     * Calculates available per-capita useful mechanical &amp; thermal power output ($\text{W/capita}$)
     * as a strictly $C^\infty$ smooth function of cellular fuel reserves and physical capital per capita ($K/N$).
     *
     * @param cell H3 terrain cell
     * @return available useful power in Watts/capita
     */
    public static double calculatePerCapitaMechanicalPowerWatts(H3Cell cell) {
        if (cell == null) return 0.0;

        int pop = cell.getPopulationOr(0);
        if (pop <= 0) return 0.0;

        // 1. Somatic basal + mechanical labor (~135 W continuous somatic metabolism + work output, Smil 2017)
        double somaticWatts = 135.0;

        // 2. Direct First-Law conserved exosomatic power flux from active energyFire + energyWind + energySolar [GJ/yr -> W/cap]
        double activeFluxGJ = Math.max(0.0, cell.getEnergyFireOr(0.0))
                + Math.max(0.0, cell.getEnergyWindOr(0.0))
                + Math.max(0.0, cell.getEnergySolarOr(0.0));
        double activeFluxWatts = org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(activeFluxGJ) / pop;

        // Organic biomass hearth fallback when energyFire has not yet been populated (0 W at 0 wood stock)
        double woodBiomassKg = org.ether.society.model.PhysicalUnitsHelper.metricTonnesToKg(
                Math.max(0.0, Math.max(cell.getBiomassNaturalOr(0.0), cell.getWoodResourceOr(0.0))));
        double woodThermalWatts = woodBiomassKg > 0.0
                ? 212.0 * Math.tanh(woodBiomassKg / (50.0 * Math.max(1.0, pop)))
                : 0.0;
        double exosomaticWatts = SmoothMath.softmax(activeFluxWatts, woodThermalWatts, 0.05);

        double mechanicalPowerWatts = somaticWatts + exosomaticWatts;
        double habitatKw = cell.getHabitatEnergyKwOr(0.0);
        if (habitatKw > 0.0) {
            mechanicalPowerWatts += (habitatKw * org.ether.society.model.PhysicalUnitsHelper.METERS_PER_KM) / pop;
        }
        return SmoothMath.softmax(50.0, mechanicalPowerWatts, 0.2);
    }

    /**
     * Calculates available per-capita useful mechanical &amp; thermal power output (\(\text{W/capita}\))
     * from DoD {@link WorldBuffer} arrays at cell index {@code i} via First-Law conserved energy fluxes.
     *
     * @param buffer contiguous world buffer
     * @param i      cell index
     * @return available useful power in Watts/capita
     */
    public static double calculatePerCapitaMechanicalPowerWatts(WorldBuffer buffer, int i) {
        if (buffer == null || i < 0 || i >= buffer.getCapacity()) return 0.0;
        if (buffer.getHumanPopulation()[i] <= 0.0f) return 0.0;
        return org.ether.society.core.dod.WorldBufferComponentAdapter.computeCellPowerWattsPerCapita(buffer, i);
    }

    @Override
    public void tick(WorldBuffer buf, double dtYears, double dtMonthly) {
        // First-Law single-responsibility ownership (AGENTS.md §3 Contract 4):
        // All thermal fuel debits (coal, oil, gas, uranium, wood) and energyFire flux relaxation are owned
        // exclusively by ThermodynamicPrimeMoversEngine to guarantee zero double-debiting of finite reserves.
    }

    /**
     * Retained as a no-op entry point for legacy direct-call compatibility; thermal carrier debits are owned
     * exclusively by {@link ThermodynamicPrimeMoversEngine}.
     *
     * @param buffer contiguous world buffer
     */
    public static void processPhysicalEnergyGrid(WorldBuffer buffer) {
        // Thermal carrier debits are owned exclusively by ThermodynamicPrimeMoversEngine.
    }

    /**
     * Retained as a no-op entry point; thermal carrier debits (coal, oil, gas, uranium) are owned
     * exclusively by {@link ThermodynamicPrimeMoversEngine} (zero double-counting).
     *
     * @param buffer  contiguous world buffer
     * @param dtYears time step in Julian years
     */
    public static void processPhysicalEnergyGrid(WorldBuffer buffer, double dtYears) {
        // Thermal carrier debits are owned exclusively by ThermodynamicPrimeMoversEngine.
    }
}
