/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

/**
 * <h1>Data-Oriented Hexagonal Trade Flux &amp; Spatial Resource Diffusion Kernel</h1>
 * <p>
 * Simulates symmetric finite-volume resource exchange across adjacent H3 hexagonal neighbors.
 * Formulated under strict thermodynamic conservation laws:
 * <ul>
 *   <li><b>Local Price Formation</b>: \(P_i = \frac{N_i + 1}{F_i + 1}\) based on regional population and food stock.</li>
 *   <li><b>Onsager Trade Conductivity</b>: \(\sigma_{ij} = \frac{\sigma_0}{1 + 0.1 |\Delta h_{ij}|}\) subject to topographic friction.</li>
 *   <li><b>Symmetric Edge Flux</b>: \(\Phi_{ij} = -\Phi_{ji}\) guaranteeing 100% exact numerical mass conservation.</li>
 * </ul>
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class FluxKernel {

    private final float baseConductivity;
    private float[] cachedDeltaFood;
    private float[] cachedExportCapacity;
    private float[] cachedImportDemand;
    private double[] cachedKpc;
    private double[] cachedWaterwayBonus;

    /**
     * Constructs a FluxKernel with baseline transport conductivity \(\sigma_0 = 0.05\).
     */
    public FluxKernel() {
        this(0.05f);
    }

    /**
     * Constructs a FluxKernel with custom baseline transport conductivity.
     *
     * @param baseConductivity baseline transport conductivity (float)
     */
    public FluxKernel(float baseConductivity) {
        this.baseConductivity = Math.max(0.0f, baseConductivity);
    }

    /**
     * Executes one finite-volume trade diffusion cycle using the canonical {@link org.ether.society.core.SimulationTimeStep}.
     *
     * @param world    contiguous world buffer
     * @param timeStep canonical time step representation
     */
    public void tick(WorldBuffer world, org.ether.society.core.SimulationTimeStep timeStep) {
        float dtDays = timeStep != null ? timeStep.dtDaysF() : 30.0f;
        tickWithDtDays(world, dtDays);
    }

    /**
     * Executes one finite-volume trade diffusion cycle across contiguous WorldBuffer arrays.
     *
     * @param world contiguous world buffer
     * @param dtSeconds integration time step in seconds (or days if &le; 1000)
     */
    public void tick(WorldBuffer world, float dtSeconds) {
        float dtDays = dtSeconds > 1000.0f ? (float) (dtSeconds / org.ether.society.model.PhysicalConstants.SECONDS_PER_DAY) : dtSeconds;
        tickWithDtDays(world, dtDays);
    }

    private void tickWithDtDays(WorldBuffer world, float dtDays) {
        int capacity = world != null ? world.getCapacity() : 0;
        if (capacity == 0) return;

        float[] food = world.getFoodResource();
        float[] pop = world.getHumanPopulation();
        float[] prices = world.getLocalPrice();
        float[] elev = world.getElevation();
        int[] neighbors = world.getNeighborIndexes();
        float[] commFlux = world.getCommercialFluxVolume();

        if (food == null || prices == null || neighbors == null) return;

        // 1. Vectorized Price calculation (area-scaled regularization for Contract 3 invariance)
        for (int i = 0; i < capacity; i++) {
            float p = (pop != null && i < pop.length) ? pop[i] : 0.0f;
            float areaScale = (float) Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
            prices[i] = (p + areaScale) / (food[i] + areaScale);
        }

        if (cachedDeltaFood == null || cachedDeltaFood.length < capacity) {
            cachedDeltaFood = new float[capacity];
        } else {
            java.util.Arrays.fill(cachedDeltaFood, 0, capacity, 0.0f);
        }

        float dtSafeDays = Math.max(0.0001f, dtDays);
        // Preserve commercialFluxVolume relaxation state (decay gently rather than zeroing SpatialConstructalNetworkOperator state)
        if (commFlux != null) {
            float retain = (float) Math.exp(-0.5 * (dtSafeDays / org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR));
            int lim = Math.min(capacity, commFlux.length);
            for (int i = 0; i < lim; i++) commFlux[i] *= retain;
        }

        // 2. Symmetric edge flux across 6 H3 neighbors (guarantees exact numerical conservation: 6 * 0.15 = 0.90 <= 1.0)
        for (int i = 0; i < capacity; i++) {
            float pA = prices[i];
            float hA = (elev != null && i < elev.length) ? elev[i] : 0.0f;
            float foodA = food[i];

            int nbBase = i * 6;
            if (nbBase + 6 > neighbors.length) continue;

            float areaScaleEdge = (float) Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
            // Fick's law spatial scaling: conductance scales inversely with inter-cell distance dx ~ sqrt(A_cell)
            float baseCondScaled = baseConductivity / (float) Math.sqrt(areaScaleEdge);

            for (int j = 0; j < 6; j++) {
                int nIdx = neighbors[nbBase + j];
                // Symmetric edge condition: only process each edge once where i < nIdx
                if (nIdx < 0 || nIdx >= capacity || i >= nIdx) continue;

                float pB = prices[nIdx];
                float hB = (elev != null && nIdx < elev.length) ? elev[nIdx] : 0.0f;
                float foodB = food[nIdx];

                float gradient = pB - pA;
                float friction = 1.0f + Math.abs(hB - hA) * 0.1f;
                float conductivity = baseCondScaled / friction;

                float rawFlux = gradient * conductivity * dtSafeDays;

                float maxTransferA = foodA > 0.0f ? foodA * 0.15f : 0.0f;
                float maxTransferB = foodB > 0.0f ? foodB * 0.15f : 0.0f;

                float flux = Math.clamp(rawFlux, -maxTransferB, maxTransferA);

                cachedDeltaFood[i] -= flux;
                cachedDeltaFood[nIdx] += flux;

                if (commFlux != null && i < commFlux.length && nIdx < commFlux.length) {
                    float dailyFluxRate = Math.abs(flux) / dtSafeDays;
                    commFlux[i] += dailyFluxRate;
                    commFlux[nIdx] += dailyFluxRate;
                }
            }
        }

        // 3. Apply local Fickian neighbor diffusion bounded below by 0
        for (int i = 0; i < capacity; i++) {
            food[i] = Math.max(0.0f, food[i] + cachedDeltaFood[i]);
        }

        // 4. Non-local Constructal / Gravity Multi-Commodity Trade Redistribution (Bejan 1996, 2016; Tinbergen 1962; Scheidel 2014)
        // Strictly O(N) zero-sum mass-conserving advection (\sum \Delta M = 0) across food, wood, metals, and fossil fuels
        // directly on WorldBuffer (eliminating H3Cell split-brain and restoring Contract 3 spatial invariance).
        float[] capital = world.getResourceCapital();
        float[] water = world.getWaterResource();
        if (pop != null && capital != null) {
            if (cachedExportCapacity == null || cachedExportCapacity.length < capacity) {
                cachedExportCapacity = new float[capacity];
                cachedImportDemand = new float[capacity];
                cachedKpc = new double[capacity];
                cachedWaterwayBonus = new double[capacity];
            }
            for (int i = 0; i < capacity; i++) {
                float p = pop[i];
                if (p <= 0.001f) {
                    cachedKpc[i] = 0.0;
                    cachedWaterwayBonus[i] = 0.0;
                    continue;
                }
                cachedKpc[i] = Math.max(0.0, capital[i] / p);
                double areaScale = Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
                double waterVal = (water != null && i < water.length) ? Math.max(0.0, water[i]) : 0.0;
                cachedWaterwayBonus[i] = 0.35 + 0.65 * Math.tanh(waterVal / (5.0 * areaScale));
            }
            double dtYears = org.ether.society.model.PhysicalUnitsHelper.daysToYears(dtSafeDays);
            double annualMetabolicGJ = world.getOrganismProfile().annualBasalMetabolicEnergyGJ();
            double targetHorizonYr = Math.max(0.25, dtYears);
            double transferRate = 1.0 - Math.exp(-1.4 * dtYears);

            // 4a. Food [GJ] (activates smoothly above kpc ~ 120 kg/cap)
            advectCommodityZeroSum(capacity, food, pop, commFlux,
                    dtSafeDays, annualMetabolicGJ * targetHorizonYr, 1.5, transferRate, 120.0, 1.0);
            // 4b. Timber [t] & Base Metals [t] (pre-industrial & industrial bulk trade)
            advectCommodityZeroSum(capacity, world.getWoodResource(), pop, commFlux,
                    dtSafeDays, 0.25 * targetHorizonYr, 1.8, transferRate * 0.6, 150.0, 15.0);
            advectCommodityZeroSum(capacity, world.getMetalResource(), pop, commFlux,
                    dtSafeDays, 0.05 * targetHorizonYr, 1.8, transferRate * 0.6, 180.0, 20.0);
            // 4c. Fossil Hydrocarbons [t] (industrial maritime/rail/pipeline trade, activates smoothly above kpc ~ 400 kg/cap)
            advectCommodityZeroSum(capacity, world.getResourceCoal(), pop, commFlux,
                    dtSafeDays, 0.40 * targetHorizonYr, 1.8, transferRate * 0.7, 400.0, 24.0);
            advectCommodityZeroSum(capacity, world.getResourceOil(), pop, commFlux,
                    dtSafeDays, 0.25 * targetHorizonYr, 1.8, transferRate * 0.7, 600.0, 42.0);
            advectCommodityZeroSum(capacity, world.getResourceGas(), pop, commFlux,
                    dtSafeDays, 0.20 * targetHorizonYr, 1.8, transferRate * 0.7, 600.0, 50.0);
        }
    }

    private void advectCommodityZeroSum(
            int capacity, float[] stock, float[] pop,
            float[] commFlux, float dtSafeDays, double targetPerCapita, double surplusThresholdMult,
            double transferRate, double kpcHalfSat, double fluxWeight) {
        if (stock == null || stock.length < capacity || transferRate <= 0.0) {
            return;
        }
        double totalExportPool = 0.0;
        double totalImportPool = 0.0;
        double invKpcHalfSat = 1.0 / kpcHalfSat;
        for (int i = 0; i < capacity; i++) {
            float p = pop[i];
            if (p <= 0.001f) {
                cachedExportCapacity[i] = 0.0f;
                cachedImportDemand[i] = 0.0f;
                continue;
            }
            double kpc = cachedKpc[i];
            double x = kpc * invKpcHalfSat;
            double ww = cachedWaterwayBonus[i];
            if (kpc <= 0.0 || x * ww < 0.01) {
                cachedExportCapacity[i] = 0.0f;
                cachedImportDemand[i] = 0.0f;
                continue;
            }
            double connectivity = Math.tanh(x) * ww;
            if (connectivity < 0.01) {
                cachedExportCapacity[i] = 0.0f;
                cachedImportDemand[i] = 0.0f;
                continue;
            }
            double targetBuffer = p * targetPerCapita;
            double s = Math.max(0.0, stock[i]);
            double expCap = Math.max(0.0, s - surplusThresholdMult * targetBuffer) * transferRate * connectivity;
            double impDem = Math.max(0.0, targetBuffer - s) * connectivity;
            cachedExportCapacity[i] = (float) expCap;
            cachedImportDemand[i] = (float) impDem;
            totalExportPool += expCap;
            totalImportPool += impDem;
        }

        double matchedVolume = Math.min(totalExportPool, totalImportPool);
        if (matchedVolume > 1e-4 && totalExportPool > 1e-6 && totalImportPool > 1e-6) {
            double exportRatio = matchedVolume / totalExportPool;
            double importRatio = matchedVolume / totalImportPool;
            for (int i = 0; i < capacity; i++) {
                float expCap = cachedExportCapacity[i];
                if (expCap > 0.0f) {
                    float shipped = (float) (expCap * exportRatio);
                    stock[i] = Math.max(0.0f, stock[i] - shipped);
                    if (commFlux != null && i < commFlux.length) {
                        commFlux[i] += (float) ((shipped * fluxWeight) / dtSafeDays);
                    }
                }
                float impDem = cachedImportDemand[i];
                if (impDem > 0.0f) {
                    float received = (float) (impDem * importRatio);
                    stock[i] += received;
                    if (commFlux != null && i < commFlux.length) {
                        commFlux[i] += (float) ((received * fluxWeight) / dtSafeDays);
                    }
                }
            }
        }
    }
}
