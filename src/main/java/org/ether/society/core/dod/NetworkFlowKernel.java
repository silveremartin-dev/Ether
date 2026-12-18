/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.model.OrganismBiophysicalProfile;

/**
 * <h1>Law 5 — Anisotropic Conductance Network, Conservative Trade, Gradient Migration &amp; Knowledge Diffusion</h1>
 * <p>
 * Computes physical edge transport conductance \(G_{ij}\) across every H3 neighbor pair from elevation
 * gradient, sub-grid Terrain Ruggedness Index (TRI), navigable river discharge, coastal shelter,
 * directional ERA5 prevailing winds (under sail), road/canal \(K_{\text{struct}}\), and converter power
 * density \(\psi_{\text{conv}}\) (sail \(\to\) steam/rail \(\to\) aviation).
 * </p>
 * <p>
 * Drives four strictly conserved / physically bounded network processes on \(G_{ij}\) with <b>zero global
 * teleportation</b>:
 * </p>
 * <ol>
 *   <li><b>Finite-Volume Multi-Commodity Trade</b> (\(\Phi_{ij} = -\Phi_{ji}\)) across food, wood, metal,
 *       coal, oil, and gas, conserving total planetary mass to floating-point precision.</li>
 *   <li><b>Gradient-Driven Human Migration</b>: conservative population flow up net welfare gradients
 *       \(V_j - V_i\), enabling Out-of-Africa peopling across glacial land bridges, emergent urban
 *       concentration, AND spontaneous urban abandonment.</li>
 *   <li><b>Super-Exponential Cumulative Non-Rival Knowledge</b> ({@code informationBits}, Kremer 1993;
 *       Henrich 2004; Arthur 2009; Spolaore &amp; Wacziarg 2009): grows with connected network size
 *       \(N_{\text{net}}\) and human capital \(h_i\), and diffuses strictly along \(G_{ij}\) weighted by
 *       cultural/linguistic proximity (solving {@code LIM-11}).</li>
 * </ol>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public class NetworkFlowKernel {

    private float[] deltaBuf;
    private float[] snapPop;
    private float[] snapInfo;
    private float[] welfarePot;
    private float[] oceanNavReach;
    private float[] oceanNavReachNext;
    private float[] oceanNavPsi;
    private float[] oceanNavPsiNext;
    private int[] oceanOriginPort;
    private int[] oceanOriginPortNext;

    /**
     * Executes one anisotropic network flow step using the canonical {@link SimulationTimeStep}.
     *
     * @param world    contiguous world buffer
     * @param timeStep canonical time step
     */
    public void tick(WorldBuffer world, SimulationTimeStep timeStep) {
        if (world == null) {
            return;
        }
        double dtYears = timeStep != null ? timeStep.dtYears() : (1.0 / 12.0);
        tickWithDtYears(world, dtYears);
    }

    /**
     * Executes one anisotropic network flow step with explicit {@code dtYears}.
     *
     * @param world   contiguous world buffer
     * @param dtYears time step in Julian years
     */
    public void tickWithDtYears(WorldBuffer world, double dtYears) {
        if (world == null || dtYears <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        if (cap == 0) {
            return;
        }
        if (deltaBuf == null || deltaBuf.length < cap) {
            deltaBuf = new float[cap];
            snapPop = new float[cap];
            snapInfo = new float[cap];
            welfarePot = new float[cap];
            oceanNavReach = new float[cap];
            oceanNavReachNext = new float[cap];
            oceanNavPsi = new float[cap];
            oceanNavPsiNext = new float[cap];
            oceanOriginPort = new int[cap];
            oceanOriginPortNext = new int[cap];
            java.util.Arrays.fill(oceanOriginPort, -1);
            java.util.Arrays.fill(oceanOriginPortNext, -1);
        }

        // 0. Propagate physical blue-water maritime reach across ocean cells along ERA5 prevailing winds
        propagateBlueWaterMaritimeReach(world, cap);

        // 1. Update anisotropic edge conductance G_ij from terrain, rivers, sea level, winds & infrastructure
        updateAnisotropicConductance(world, cap);

        // 2. Strictly conservative finite-volume multi-commodity trade along G_ij (zero teleportation)
        double tradeRate = 1.0 - Math.exp(-1.2 * dtYears);
        float[] commFlux = world.getCommercialFluxVolume();
        if (commFlux != null) {
            float retain = (float) Math.exp(-0.5 * dtYears);
            for (int i = 0; i < cap; i++) {
                commFlux[i] *= retain;
            }
        }
        diffuseCommodityConservative(world, world.getFoodResource(), 1.0, tradeRate, dtYears, commFlux);
        diffuseCommodityConservative(world, world.getWoodResource(), 15.0, tradeRate * 0.45, dtYears, commFlux);
        diffuseCommodityConservative(world, world.getMetalResource(), 20.0, tradeRate * 0.55, dtYears, commFlux);
        diffuseCommodityConservative(world, world.getResourceCoal(), 24.0, tradeRate * 0.65, dtYears, commFlux);
        diffuseCommodityConservative(world, world.getResourceOil(), 42.0, tradeRate * 0.70, dtYears, commFlux);

        // 3. Conservative gradient-driven human migration along G_ij (Out-of-Africa + urban concentration & abandonment)
        advectHumanMigrationConservative(world, cap, dtYears);

        // 4. Super-exponential cumulative non-rival knowledge (Kremer 1993 + Henrich 2004 + Spolaore-Wacziarg 2009)
        evolveNonRivalKnowledge(world, cap, dtYears);

        // 5. Conservative transoceanic port-to-port contact once blue-water vessels physically bridge an ocean
        applyTransoceanicPortContact(world, cap, dtYears, commFlux);
    }

    /**
     * Propagates open-ocean blue-water nautical reach cell-by-cell across ocean hexagons along ERA5
     * prevailing winds (Jacobi double-buffered, O(N), zero heap allocation, strictly deterministic).
     *
     * <p>Pre-caravel societies ({@code logInfo < 4.35}, {@code psiConv < 85 W/kg}) remain strictly
     * coastal; once maritime knowledge crosses the open-ocean navigation threshold, fleets propagate
     * downwind along trade winds and westerlies until they physically make landfall on distant coasts.</p>
     */
    private void propagateBlueWaterMaritimeReach(WorldBuffer world, int cap) {
        int[] nbrs = world.getNeighborIndexes();
        if (nbrs == null) {
            return;
        }
        float[] elev = world.getElevation();
        float[] pop = world.getHumanPopulation();
        float[] info = world.getInformationBits();
        float[] psiConv = world.getConverterPowerDensity();
        float[] windU = world.getPrevailingWindU();
        float[] windV = world.getPrevailingWindV();
        double seaLevelM = world.getDynamicSeaLevelM();
        double basalInfo = Math.max(1.0, world.getOrganismProfile().basalInformationBitsPerIndividual());

        for (int i = 0; i < cap; i++) {
            if (elev[i] > seaLevelM) {
                if (pop[i] > 10.0f) {
                    double logInfo = Math.log1p(Math.max(0.0, info[i]) / basalInfo);
                    double psi = Math.max(1.5, psiConv[i]);
                    double blueWaterGate = Math.max(
                            SmoothMath.sigmoid(logInfo, 4.35, 0.35),
                            SmoothMath.sigmoid(psi, 85.0, 20.0));
                    if (blueWaterGate > 0.25) {
                        oceanNavReachNext[i] = (float) (logInfo * blueWaterGate);
                        oceanNavPsiNext[i] = (float) psi;
                        oceanOriginPortNext[i] = i;
                    } else {
                        oceanNavReachNext[i] = 0.0f;
                        oceanNavPsiNext[i] = 0.0f;
                        oceanOriginPortNext[i] = -1;
                    }
                } else {
                    oceanNavReachNext[i] = 0.0f;
                    oceanNavPsiNext[i] = 0.0f;
                    oceanOriginPortNext[i] = -1;
                }
                continue;
            }

            // Ocean cell: inherit strongest downwind blue-water maritime reach from 6 H3 neighbors
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                oceanNavReachNext[i] = 0.0f;
                oceanNavPsiNext[i] = 0.0f;
                oceanOriginPortNext[i] = -1;
                continue;
            }
            double latI = world.getLatitude(i);
            double lonI = world.getLongitude(i);
            float bestReach = oceanNavReach[i] * 0.90f;
            float bestPsi = oceanNavPsi[i] * 0.90f;
            int bestPort = bestReach > 3.6f ? oceanOriginPort[i] : -1;

            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap) {
                    continue;
                }
                float rJ = oceanNavReach[j];
                int portJ = oceanOriginPort[j];
                if (rJ <= 3.6f || portJ < 0) {
                    continue;
                }
                double dLon = lonI - world.getLongitude(j);
                double dLat = latI - world.getLatitude(j);
                double len = Math.hypot(dLon, dLat) + 1.0e-6;
                double windDot = ((windU[j] * dLon + windV[j] * dLat) / len) / 10.0;
                double steamOverride = SmoothMath.sigmoid(oceanNavPsi[j], 90.0, 25.0);
                double hopAtten = (1.0 - steamOverride) * (0.982 + 0.012 * Math.clamp(windDot, -1.0, 1.0))
                        + steamOverride * 0.996;
                float cand = (float) (rJ * hopAtten);
                if (cand > bestReach + 1.0e-5f || (Math.abs(cand - bestReach) <= 1.0e-5f && portJ < bestPort)) {
                    bestReach = cand;
                    bestPsi = oceanNavPsi[j];
                    bestPort = portJ;
                }
            }
            oceanNavReachNext[i] = bestPort >= 0 ? bestReach : 0.0f;
            oceanNavPsiNext[i] = bestPort >= 0 ? bestPsi : 0.0f;
            oceanOriginPortNext[i] = bestPort;
        }

        System.arraycopy(oceanNavReachNext, 0, oceanNavReach, 0, cap);
        System.arraycopy(oceanNavPsiNext, 0, oceanNavPsi, 0, cap);
        System.arraycopy(oceanOriginPortNext, 0, oceanOriginPort, 0, cap);
    }

    /**
     * Executes strictly conservative transoceanic trade, migration, and non-rival knowledge diffusion
     * between coastal landfalls and the originating blue-water ports whose fleets have physically
     * crossed the ocean mesh along ERA5 winds.
     */
    private void applyTransoceanicPortContact(WorldBuffer world, int cap, double dtYears, float[] commFlux) {
        int[] nbrs = world.getNeighborIndexes();
        if (nbrs == null) {
            return;
        }
        float[] elev = world.getElevation();
        float[] pop = world.getHumanPopulation();
        float[] info = world.getInformationBits();
        float[] food = world.getFoodResource();
        float[] metal = world.getMetalResource();
        double seaLevelM = world.getDynamicSeaLevelM();
        double contactTimeScale = 1.0 - Math.exp(-0.25 * dtYears);

        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) {
                continue;
            }
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                continue;
            }
            float bestReach = 0.0f;
            int bestPort = -1;
            for (int d = 0; d < 6; d++) {
                int o = nbrs[base + d];
                if (o < 0 || o >= cap || elev[o] > seaLevelM) {
                    continue;
                }
                int p = oceanOriginPort[o];
                float r = oceanNavReach[o];
                if (p >= 0 && p != i && p < cap && elev[p] > seaLevelM && pop[p] > 50.0f && r > bestReach) {
                    bestReach = r;
                    bestPort = p;
                }
            }
            if (bestPort < 0 || bestReach < 4.0f) {
                continue;
            }

            double contactStrength = SmoothMath.sigmoid(bestReach, 4.15, 0.30) * contactTimeScale;
            if (contactStrength <= 1.0e-5) {
                continue;
            }

            // 1. Non-rival maritime knowledge diffusion between distant ports (Spolaore & Wacziarg 2009)
            if (pop[i] > 0.001f && info[bestPort] > info[i]) {
                info[i] += (float) ((info[bestPort] - info[i]) * Math.min(0.25, 0.12 * contactStrength));
            }

            // 2. Strictly conservative overseas migration (frontier settlement up net welfare gradient)
            double wDiff = welfarePot[i] - welfarePot[bestPort];
            if (wDiff > -0.25 && pop[bestPort] > 200.0f) {
                double mig = Math.min(pop[bestPort] * 0.003 * dtYears,
                        pop[bestPort] * 0.0012 * contactStrength * Math.max(0.05, Math.tanh(wDiff + 0.30)));
                if (mig > 0.01) {
                    deltaBuf[bestPort] -= (float) mig;
                    deltaBuf[i] += (float) mig;
                }
            }

            // 3. Strictly conservative maritime commodity trade (Food & Metal)
            if (food != null) {
                double concP = food[bestPort] / (pop[bestPort] + 10.0);
                double concI = food[i] / (pop[i] + 10.0);
                double rawF = (concP - concI) * Math.min(pop[bestPort] + 10.0, pop[i] + 10.0) * 0.02 * contactStrength;
                double fluxF = Math.clamp(rawF, -food[i] * 0.015, food[bestPort] * 0.015);
                if (Math.abs(fluxF) > 1.0e-4) {
                    food[bestPort] = Math.max(0.0f, food[bestPort] - (float) fluxF);
                    food[i] = Math.max(0.0f, food[i] + (float) fluxF);
                    if (commFlux != null) {
                        float cf = (float) (Math.abs(fluxF) / Math.max(0.01, dtYears));
                        commFlux[bestPort] += cf;
                        commFlux[i] += cf;
                    }
                }
            }
            if (metal != null) {
                double concP = metal[bestPort] / (pop[bestPort] + 10.0);
                double concI = metal[i] / (pop[i] + 10.0);
                double rawM = (concP - concI) * Math.min(pop[bestPort] + 10.0, pop[i] + 10.0) * 0.025 * contactStrength;
                double fluxM = Math.clamp(rawM, -metal[i] * 0.015, metal[bestPort] * 0.015);
                if (Math.abs(fluxM) > 1.0e-4) {
                    metal[bestPort] = Math.max(0.0f, metal[bestPort] - (float) fluxM);
                    metal[i] = Math.max(0.0f, metal[i] + (float) fluxM);
                    if (commFlux != null) {
                        float cf = (float) ((Math.abs(fluxM) * 20.0) / Math.max(0.01, dtYears));
                        commFlux[bestPort] += cf;
                        commFlux[i] += cf;
                    }
                }
            }
        }

        for (int i = 0; i < cap; i++) {
            if (deltaBuf[i] != 0.0f) {
                pop[i] = Math.max(0.0f, pop[i] + deltaBuf[i]);
            }
        }
    }

    private void updateAnisotropicConductance(WorldBuffer world, int cap) {
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        if (nbrs == null || cond == null) {
            return;
        }
        float[] elev = world.getElevation();
        float[] tri = world.getTerrainRuggedness();
        float[] river = world.getRiverDischarge();
        float[] shelter = world.getCoastalShelter();
        float[] rain = world.getRainfall();
        float[] kStruct = world.getCapitalStructural();
        float[] psiConv = world.getConverterPowerDensity();
        float[] pop = world.getHumanPopulation();
        float[] info = world.getInformationBits();
        float[] windU = world.getPrevailingWindU();
        float[] windV = world.getPrevailingWindV();
        double seaLevelM = world.getDynamicSeaLevelM();
        double basalInfo = Math.max(1.0, world.getOrganismProfile().basalInformationBitsPerIndividual());

        for (int i = 0; i < cap; i++) {
            int base = i * 6;
            if (base + 6 > nbrs.length || base + 6 > cond.length) {
                continue;
            }
            boolean landA = elev[i] > seaLevelM;
            double popA = Math.max(1.0, pop[i]);
            double roadA = Math.tanh((kStruct[i] / popA) / 350.0);
            double psiA = Math.max(1.5, psiConv[i]);
            double logInfoA = Math.log1p(Math.max(0.0, info[i]) / basalInfo);
            double latA = world.getLatitude(i);
            double lonA = world.getLongitude(i);

            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap) {
                    cond[base + d] = 0.0f;
                    continue;
                }
                boolean landB = elev[j] > seaLevelM;
                double psiEdge = Math.max(Math.max(psiA, Math.max(1.5, psiConv[j])),
                        Math.max(oceanNavPsi[i], oceanNavPsi[j]));
                double logInfoEdge = Math.max(Math.max(logInfoA, Math.log1p(Math.max(0.0, info[j]) / basalInfo)),
                        Math.max(oceanNavReach[i], oceanNavReach[j]));

                if (landA && landB) {
                    // Land-to-land conductance: penalized by slope, TRI mountains & desert; boosted by rivers, roads & rail
                    double dElev = Math.abs(elev[j] - elev[i]);
                    double triEdge = 0.5 * (tri[i] + tri[j]);
                    double desertFriction = (rain[i] < 120.0f && rain[j] < 120.0f && river[i] < 30.0f && river[j] < 30.0f) ? 3.5 : 1.0;
                    double topoFriction = (1.0 + dElev / 350.0 + triEdge / 400.0) * desertFriction;
                    double riverBoost = 1.0 + 3.5 * Math.tanh(Math.min(river[i], river[j]) / 250.0);
                    double roadBoost = 1.0 + 1.5 * Math.max(roadA, Math.tanh((kStruct[j] / Math.max(1.0, pop[j])) / 350.0));
                    double railAirBoost = 1.0 + 4.0 * SmoothMath.sigmoid(psiEdge, 80.0, 25.0)
                            + 6.0 * SmoothMath.sigmoid(psiEdge, 220.0, 50.0);
                    cond[base + d] = (float) Math.clamp((riverBoost * roadBoost * railAirBoost) / topoFriction, 0.005, 15.0);
                } else {
                    // Coastal / Ocean conductance: strictly gated by maritime capability + directional prevailing wind under sail
                    double coastalGate = Math.max(shelter[i], shelter[j]) + 0.15;
                    double sailCapability = SmoothMath.sigmoid(logInfoEdge, 2.2, 0.5) * (0.25 + 0.75 * coastalGate);
                    double blueWaterCapability = SmoothMath.sigmoid(logInfoEdge, 4.2, 0.6)
                            + 2.0 * SmoothMath.sigmoid(psiEdge, 85.0, 25.0);
                    double steamOverride = SmoothMath.sigmoid(psiEdge, 90.0, 25.0);
                    // Directional ERA5 wind alignment along edge vector (i -> j)
                    double dLon = world.getLongitude(j) - lonA;
                    double dLat = world.getLatitude(j) - latA;
                    double len = Math.hypot(dLon, dLat) + 1.0e-6;
                    double windDot = ((windU[i] * dLon + windV[i] * dLat) / len) / 10.0;
                    double windFactor = (1.0 - steamOverride) * Math.clamp(0.75 + 0.45 * windDot, 0.25, 1.50) + steamOverride;
                    double seaCond = (0.35 * sailCapability + 2.5 * blueWaterCapability) * windFactor;
                    // Aviation bridges any ocean once psiConv >= 220 W/kg
                    seaCond += 4.0 * SmoothMath.sigmoid(psiEdge, 220.0, 50.0);
                    cond[base + d] = (float) Math.clamp(seaCond, 0.0, 12.0);
                }
            }
        }
    }

    private void diffuseCommodityConservative(WorldBuffer world, float[] stock, double fluxWeight,
                                              double rate, double dtYears, float[] commFlux) {
        if (stock == null || rate <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        float[] pop = world.getHumanPopulation();
        if (nbrs == null || cond == null || pop == null) {
            return;
        }
        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                continue;
            }
            float sA = stock[i];
            float pA = pop[i];
            double concA = sA / (pA + 10.0);
            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap || i >= j) {
                    continue;
                }
                float g = cond[base + d];
                if (g <= 1.0e-4f) {
                    continue;
                }
                float sB = stock[j];
                float pB = pop[j];
                double concB = sB / (pB + 10.0);
                double grad = concA - concB;
                if (Math.abs(grad) < 1.0e-5) {
                    continue;
                }
                double raw = grad * Math.min(pA + 10.0, pB + 10.0) * Math.min(0.14, 0.04 * g * rate);
                double maxOutA = sA * 0.15;
                double maxOutB = sB * 0.15;
                double flux = Math.clamp(raw, -maxOutB, maxOutA);
                deltaBuf[i] -= (float) flux;
                deltaBuf[j] += (float) flux;
                if (commFlux != null && Math.abs(flux) > 1.0e-5) {
                    float cf = (float) ((Math.abs(flux) * fluxWeight) / Math.max(0.01, dtYears));
                    commFlux[i] += cf;
                    commFlux[j] += cf;
                }
            }
        }
        for (int i = 0; i < cap; i++) {
            stock[i] = Math.max(0.0f, stock[i] + deltaBuf[i]);
        }
    }

    private void advectHumanMigrationConservative(WorldBuffer world, int cap, double dtYears) {
        float[] pop = world.getHumanPopulation();
        float[] elev = world.getElevation();
        float[] wage = world.getRealWageBasket();
        float[] temp = world.getTemperature();
        float[] food = world.getFoodResource();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        if (pop == null || nbrs == null || cond == null) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();
        double migRate = 1.0 - Math.exp(-0.08 * dtYears);
        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) {
                welfarePot[i] = -10.0f;
                continue;
            }
            double areaKm2 = Math.max(0.01, world.getCellAreaKm2(i));
            double dens = pop[i] / areaKm2;
            double habitability = SmoothMath.sigmoid(temp[i], -6.0, 3.0) * (1.0 - SmoothMath.sigmoid(temp[i], 38.0, 3.0));
            double foodPerCap = food[i] / (pop[i] + 1.0);
            double crowding = Math.log1p(dens / 15.0) * 0.35;
            welfarePot[i] = (float) ((wage[i] + 0.5 * Math.tanh(foodPerCap / 3.0)) * habitability - crowding);
        }

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) {
                continue;
            }
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                continue;
            }
            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap || i >= j || elev[j] <= seaLevelM) {
                    continue;
                }
                float g = cond[base + d];
                if (g <= 0.01f) {
                    continue;
                }
                double diffW = welfarePot[j] - welfarePot[i];
                double rawFlow;
                if (diffW > 0.05) {
                    rawFlow = pop[i] * Math.min(0.12, 0.025 * g * migRate * Math.tanh(diffW));
                } else if (diffW < -0.05) {
                    rawFlow = -pop[j] * Math.min(0.12, 0.025 * g * migRate * Math.tanh(-diffW));
                } else {
                    // Gentle diffusive expansion into empty habitable frontier cells (Out-of-Africa)
                    rawFlow = (pop[i] - pop[j]) * Math.min(0.05, 0.004 * g * migRate);
                }
                double flux = Math.clamp(rawFlow, -pop[j] * 0.14, pop[i] * 0.14);
                deltaBuf[i] -= (float) flux;
                deltaBuf[j] += (float) flux;
            }
        }

        for (int i = 0; i < cap; i++) {
            pop[i] = Math.max(0.0f, pop[i] + deltaBuf[i]);
        }
    }

    private void evolveNonRivalKnowledge(WorldBuffer world, int cap, double dtYears) {
        float[] info = world.getInformationBits();
        float[] pop = world.getHumanPopulation();
        float[] humanCap = world.getHumanCapital();
        float[] kConv = world.getCapitalConverter();
        float[] psiArr = world.getConverterPowerDensity();
        float[] usefulArr = world.getUsefulWorkFlux();
        float[] comm = world.getCommercialFluxVolume();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        if (info == null || pop == null) {
            return;
        }

        System.arraycopy(pop, 0, snapPop, 0, cap);
        System.arraycopy(info, 0, snapInfo, 0, cap);

        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double fidelity = organism.culturalCopyFidelity();
        double emptyDecay = 1.0 - Math.exp(-0.15 * dtYears);

        for (int i = 0; i < cap; i++) {
            double p = snapPop[i];
            double curI = Math.max(0.0, snapInfo[i]);
            if (p <= 0.001) {
                info[i] = (float) Math.max(0.0, curI * (1.0 - emptyDecay));
                continue;
            }
            if (curI < basalInfo) {
                curI = basalInfo;
            }

            // Effective connected social network size N_net along anisotropic conductance G_ij (Henrich 2004; Kremer 1993)
            double nbPopWeighted = 0.0;
            double nbInfoSum = 0.0;
            double nbWeightSum = 0.0;
            int base = i * 6;
            if (nbrs != null && cond != null && base + 6 <= nbrs.length) {
                for (int d = 0; d < 6; d++) {
                    int nb = nbrs[base + d];
                    if (nb >= 0 && nb < cap && snapPop[nb] > 0.001f) {
                        double g = Math.min(3.0, Math.max(0.0, cond[base + d]));
                        if (g > 0.01) {
                            nbPopWeighted += snapPop[nb] * Math.min(1.0, 0.35 * g);
                            double w = snapPop[nb] * g;
                            nbInfoSum += w * Math.max(basalInfo, snapInfo[nb]);
                            nbWeightSum += w;
                        }
                    }
                }
            }
            double tradeNetworkBoost = 1.0 + 3.0 * Math.tanh(comm[i] / (50.0 * p + 100.0));
            // Contract 3 resolution invariance: normalize connected network population to canonical Res-4 cell area
            // so coarse H3 Res-3 provincial cells do not inflate logNet and trigger premature antiquity/medieval steam.
            double areaScaleVsRes4 = Math.max(0.01, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
            double nNet = ((p + nbPopWeighted) / areaScaleVsRes4) * tradeNetworkBoost;
            double logNet = Math.log1p(nNet);

            // Kremer (1993) + Arthur (2009) cumulative knowledge growth bounded by Landauer (1961) / Tainter (1988)
            // energetic & institutional channel capacity ceiling: prevents pre-industrial agrarian empires (-334 BCE,
            // 536 CE, 1206 CE, -3000 BCE) from crossing industrial steam thresholds without high-power-density converters.
            double psiConv = (psiArr != null) ? Math.max(1.5, psiArr[i]) : 5.0;
            double usefulWPerCap = (usefulArr != null)
                    ? (org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(usefulArr[i]) / Math.max(1.0, p))
                    : 0.0;
            double logChannelCeiling = 1.0
                    + 0.20 * logNet
                    + 0.85 * Math.tanh(Math.max(0.0, humanCap[i]) / 8.0)
                    + 1.15 * Math.tanh(usefulWPerCap / 350.0)
                    + 2.80 * SmoothMath.sigmoid(psiConv, 38.0, 8.0)
                    + 2.20 * SmoothMath.sigmoid(psiConv, 180.0, 50.0);
            double channelCeilingBits = basalInfo * (1.0 + Math.expm1(Math.clamp(logChannelCeiling, 0.5, 11.5)));
            double headroom = Math.max(0.0, 1.0 - (curI / Math.max(basalInfo, channelCeilingBits)));

            double hBoost = 1.0 + 0.35 * Math.max(0.0, humanCap[i]);
            double convBoost = 1.0 + 0.50 * Math.tanh(Math.max(0.0, kConv[i]) / (p * 150.0 + 10.0));
            double growthRate = 0.00025 * fidelity * Math.pow(logNet, 1.35) * hBoost * convBoost * headroom;
            // Henrich (2004) Tasmanian drift when effective network drops + Tainter overload decay above ceiling
            double retentionGate = SmoothMath.sigmoid(logNet, 4.8, 1.1);
            double forgetRate = (0.00025 + 0.025 * (1.0 - retentionGate)) * (1.0 - 0.7 * fidelity);
            double overloadDecay = (curI > channelCeilingBits) ? 0.03 * (1.0 - channelCeilingBits / curI) : 0.0;

            double nextI = basalInfo + (curI - basalInfo) * Math.exp((growthRate - forgetRate - overloadDecay) * dtYears)
                    + basalInfo * 0.008 * fidelity * logNet * headroom * dtYears;

            // Spatial horizontal diffusion along anisotropic G_ij (Spolaore & Wacziarg 2009)
            if (nbWeightSum > 1.0e-4) {
                double meanNbInfo = nbInfoSum / nbWeightSum;
                if (meanNbInfo > nextI) {
                    double diffAlpha = 1.0 - Math.exp(-0.06 * fidelity * tradeNetworkBoost * dtYears);
                    nextI += (meanNbInfo - nextI) * diffAlpha;
                }
            }
            info[i] = (float) Math.clamp(nextI, basalInfo, basalInfo * 1.0e7);
        }
    }
}
