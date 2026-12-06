/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier1;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.DerivativeAccumulator;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Mechanical Work &amp; Hydrodynamic Transport Engine.
 * <p>
 * Models mechanical freight work $W = \mu_{\text{eff}} \, m \, g \, d$ ($\text{J}/\text{kg}\cdot\text{km}$)
 * as a smooth ($C^\infty$) continuous function of bathymetry/elevation, aridity, and standing canopy density
 * rather than discrete {@code switch(biome)} jumps ({@code AGENTS.md} §3, §10.2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class PhysicsTransportEngine extends AbstractSimulationEngine {
    public PhysicsTransportEngine() {
        super("PhysicsTransportEngine", "PhysicsTransportEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }

    private static final Logger logger = LoggerFactory.getLogger(PhysicsTransportEngine.class);

    /**
     * Calculates the mechanical work ($\text{J}/\text{kg}\cdot\text{km}$) required to transport cargo across a cell
     * from continuous physical terrain observables (elevation, precipitation, canopy biomass).
     *
     * @param cell H3 terrain cell
     * @return mechanical energy expenditure in Joules per kg per kilometer
     */
    public static double calculateTransportWorkJoules(H3Cell cell) {
        if (cell == null) return 1000.0;

        Biome biome = cell.getBiome();
        double elev = cell.getElevationOr(0.0);
        boolean isWaterBody = (biome == Biome.OCEAN || biome == Biome.DEEP_OCEAN || biome == Biome.LAKE);

        double landFraction = isWaterBody ? 0.0 : SmoothMath.sigmoid(elev, 2.0, 5.0);
        // Hydrodynamic fluid drag mu_water ~ 0.001
        double waterFriction = 0.001;

        // Continuous terrestrial Coulomb + topographic slope + sand/canopy impedance
        double posElev = SmoothMath.softplus(elev, 0.05);
        double slopeImpedance = 0.16 * Math.tanh(posElev / 1600.0);
        double rain = cell.getRainfallOr(500.0);
        // Loose dune sand impedance in hyper-arid zones (< 180 mm/yr)
        double duneImpedance = 0.10 * (1.0 - SmoothMath.sigmoid(rain, 180.0, 50.0));
        // Dense forest/jungle understory impedance (area-scaled biomass density, Contract 3)
        long h3Idx = cell.getH3Index() != null ? cell.getH3Index() : 0L;
        double cellAreaKm2 = (h3Idx != 0L)
                ? org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, 0.0)
                : org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2;
        double areaScaleCell = Math.max(1e-4, cellAreaKm2 / org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2);
        double woodBio = cell.getWoodResourceOr(0.0) + cell.getBiomassNaturalOr(0.0) * 0.2;
        double canopyImpedance = 0.06 * Math.tanh(woodBio / (2500.0 * areaScaleCell));

        double landFriction = 0.05 + slopeImpedance + duneImpedance + canopyImpedance;
        double effectiveFriction = waterFriction + landFraction * (landFriction - waterFriction);

        return effectiveFriction * org.ether.society.model.PhysicalConstants.STANDARD_GRAVITY_M_PER_S2
                * org.ether.society.model.PhysicalUnitsHelper.METERS_PER_KM;
    }

    /**
     * Calculates the mechanical work (\(\text{J}/\text{kg}\cdot\text{km}\)) required to transport cargo across DoD cell {@code i}.
     */
    public static double calculateTransportWorkJoules(WorldBuffer buffer, int i) {
        if (buffer == null || i < 0 || i >= buffer.getCapacity()) return 1000.0;

        byte biomeOrd = buffer.getBiomes()[i];
        double elev = buffer.getElevation()[i];
        boolean isWaterBody = (biomeOrd == (byte) Biome.OCEAN.ordinal()
                || biomeOrd == (byte) Biome.DEEP_OCEAN.ordinal()
                || biomeOrd == (byte) Biome.LAKE.ordinal());

        double landFraction = isWaterBody ? 0.0 : SmoothMath.sigmoid(elev, 2.0, 5.0);
        double waterFriction = 0.001;

        double posElev = SmoothMath.softplus(elev, 0.05);
        double slopeImpedance = 0.16 * Math.tanh(posElev / 1600.0);
        double rain = buffer.getRainfall()[i];
        double duneImpedance = 0.10 * (1.0 - SmoothMath.sigmoid(rain, 180.0, 50.0));
        double areaScaleBuf = Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(buffer, i));
        double woodBio = buffer.getWoodResource()[i] + buffer.getBiomassNatural()[i] * 0.2;
        double canopyImpedance = 0.06 * Math.tanh(woodBio / (2500.0 * areaScaleBuf));

        double landFriction = 0.05 + slopeImpedance + duneImpedance + canopyImpedance;
        double effectiveFriction = waterFriction + landFraction * (landFriction - waterFriction);

        return effectiveFriction * org.ether.society.model.PhysicalConstants.STANDARD_GRAVITY_M_PER_S2
                * org.ether.society.model.PhysicalUnitsHelper.METERS_PER_KM;
    }

    @Override
    public boolean supportsCellularDerivatives() {
        return true;
    }

    @Override
    public void accumulateCellularDerivatives(WorldBuffer buffer, int i, double dtYears, double dtMonthly, DerivativeAccumulator acc) {
        if (buffer == null || acc == null) return;
        double pop = buffer.getHumanPopulation()[i];
        if (pop > 0.0) {
            double dtMonthlyRatio = Math.max(0.001, org.ether.society.model.PhysicalUnitsHelper.yearsToMonths(dtYears));
            double workPerKgKm = calculateTransportWorkJoules(buffer, i);
            double cargoMassKg = pop * 2.0 * dtMonthlyRatio;
            double cellWorkGJ = org.ether.society.model.PhysicalUnitsHelper.joulesToGigajoules(workPerKgKm * cargoMassKg);
            acc.dCommercialFluxVolume += (float) cellWorkGJ;
        }
    }

    /** Executes one monthly transport work evaluation step across DoD buffer. */
    public static void processPhysicsTransport(WorldBuffer buffer) {
        processPhysicsTransport(buffer, org.ether.society.model.PhysicalUnitsHelper.monthsToYears(1.0));
    }

    /**
     * Executes transport work evaluation step across DoD buffer, scaling cargo mass by {@code dtYears}.
     */
    public static void processPhysicsTransport(WorldBuffer buffer, double dtYears) {
        if (buffer == null || buffer.getCapacity() == 0) return;
        double dtMonthlyRatio = Math.max(0.001, org.ether.society.model.PhysicalUnitsHelper.yearsToMonths(dtYears));

        double totalWorkExpendedJoules = 0.0;
        int activeTransportCells = 0;
        float[] bioHuman = buffer.getHumanPopulation();
        float[] commFluxArr = buffer.getCommercialFluxVolume();
        int n = buffer.getCapacity();

        for (int i = 0; i < n; i++) {
            double pop = bioHuman[i];
            if (pop > 0.0) {
                double workPerKgKm = calculateTransportWorkJoules(buffer, i);
                double cargoMassKg = pop * 2.0 * dtMonthlyRatio;
                double cellWorkJoules = workPerKgKm * cargoMassKg;
                totalWorkExpendedJoules += cellWorkJoules;
                activeTransportCells++;

                double cellWorkGJ = org.ether.society.model.PhysicalUnitsHelper.joulesToGigajoules(cellWorkJoules);
                if (commFluxArr != null) {
                    commFluxArr[i] = (float) Math.max(0.0, commFluxArr[i] + cellWorkGJ);
                }
            }
        }

        if (activeTransportCells > 0) {
            logger.debug("Physics Transport: Expended {} GJ of mechanical freight work across {} cells.",
                    String.format(java.util.Locale.ROOT, "%.3f", org.ether.society.model.PhysicalUnitsHelper.joulesToGigajoules(totalWorkExpendedJoules)), activeTransportCells);
        }
    }
}
