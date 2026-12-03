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
        int[][] neighbors = world.getNeighborIndexes();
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
        if (commFlux != null) {
            java.util.Arrays.fill(commFlux, 0, Math.min(capacity, commFlux.length), 0.0f);
        }

        // 2. Symmetric edge flux across 6 H3 neighbors (guarantees exact numerical conservation: 6 * 0.15 = 0.90 <= 1.0)
        for (int i = 0; i < capacity; i++) {
            float pA = prices[i];
            float hA = (elev != null && i < elev.length) ? elev[i] : 0.0f;
            float foodA = food[i];

            int[] myNeighbors = neighbors[i];
            if (myNeighbors == null) continue;

            for (int j = 0; j < 6 && j < myNeighbors.length; j++) {
                int nIdx = myNeighbors[j];
                // Symmetric edge condition: only process each edge once where i < nIdx
                if (nIdx < 0 || nIdx >= capacity || i >= nIdx) continue;

                float pB = prices[nIdx];
                float hB = (elev != null && nIdx < elev.length) ? elev[nIdx] : 0.0f;
                float foodB = food[nIdx];

                float gradient = pB - pA;
                float friction = 1.0f + Math.abs(hB - hA) * 0.1f;
                float areaScaleEdge = (float) Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
                // Fick's law spatial scaling: conductance scales inversely with inter-cell distance dx ~ sqrt(A_cell)
                float conductivity = (baseConductivity / (float) Math.sqrt(areaScaleEdge)) / friction;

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

        // 4. Non-local Constructal / Gravity Food Trade Redistribution (Bejan 1996, 2016; Tinbergen 1962; Scheidel 2014)
        // Strictly O(N) zero-sum mass-conserving advection (\sum \Delta F = 0) connecting agricultural surplus basins
        // to high-density urban deficit centers proportionally to physical transport infrastructure connectivity \kappa_i.
        float[] capital = world.getResourceCapital();
        float[] water = world.getWaterResource();
        if (pop != null && capital != null) {
            if (cachedExportCapacity == null || cachedExportCapacity.length < capacity) {
                cachedExportCapacity = new float[capacity];
                cachedImportDemand = new float[capacity];
            }
            double dtYears = org.ether.society.model.PhysicalUnitsHelper.daysToYears(dtSafeDays);
            double annualMetabolicGJ = world.getOrganismProfile().annualBasalMetabolicEnergyGJ();
            double targetHorizonYr = Math.max(0.25, dtYears);
            double transferRate = Math.min(0.45, 0.35 * Math.min(1.0, dtYears * 4.0));

            double totalExportPool = 0.0;
            double totalImportPool = 0.0;
            for (int i = 0; i < capacity; i++) {
                float p = pop[i];
                if (p <= 0.001f) {
                    cachedExportCapacity[i] = 0.0f;
                    cachedImportDemand[i] = 0.0f;
                    continue;
                }
                double kpc = Math.max(0.0, capital[i] / p);
                double areaScale = Math.max(1e-4, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
                double waterVal = (water != null && i < water.length) ? Math.max(0.0, water[i]) : 0.0;
                double waterwayBonus = 0.35 + 0.65 * Math.tanh(waterVal / (5.0 * areaScale));
                double connectivity = Math.tanh(kpc / 120.0) * waterwayBonus;
                if (connectivity < 0.02) {
                    cachedExportCapacity[i] = 0.0f;
                    cachedImportDemand[i] = 0.0f;
                    continue;
                }
                double targetBufferGJ = p * annualMetabolicGJ * targetHorizonYr;
                double f = Math.max(0.0, food[i]);
                double expCap = Math.max(0.0, f - 1.5 * targetBufferGJ) * transferRate * connectivity;
                double impDem = Math.max(0.0, targetBufferGJ - f) * connectivity;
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
                        food[i] = Math.max(0.0f, food[i] - shipped);
                        if (commFlux != null && i < commFlux.length) {
                            commFlux[i] += shipped / dtSafeDays;
                        }
                    }
                    float impDem = cachedImportDemand[i];
                    if (impDem > 0.0f) {
                        float received = (float) (impDem * importRatio);
                        food[i] += received;
                        if (commFlux != null && i < commFlux.length) {
                            commFlux[i] += received / dtSafeDays;
                        }
                    }
                }
            }
        }
    }
}
