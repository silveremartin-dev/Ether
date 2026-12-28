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
    private float[] oceanNavRangeKm;
    private float[] oceanNavRangeKmNext;
    private float[] oceanNavPsi;
    private float[] oceanNavPsiNext;
    private int[] oceanOriginPort;
    private int[] oceanOriginPortNext;

    /** @return latest Jacobi-propagated originating port cell index per hexagon (-1 if unreached) */
    public int[] getOceanOriginPort() {
        return oceanOriginPort;
    }

    /** @return latest continuous nautical reach strength in [0, 1] per hexagon */
    public float[] getOceanNavStrength() {
        return oceanNavReach;
    }

    /**
     * Resets persistent Jacobi maritime-reach buffers so scenario switches or restarts
     * never leak transoceanic navigation fields across runs.
     */
    public void resetState() {
        if (oceanNavReach != null) java.util.Arrays.fill(oceanNavReach, 0.0f);
        if (oceanNavReachNext != null) java.util.Arrays.fill(oceanNavReachNext, 0.0f);
        if (oceanNavRangeKm != null) java.util.Arrays.fill(oceanNavRangeKm, 0.0f);
        if (oceanNavRangeKmNext != null) java.util.Arrays.fill(oceanNavRangeKmNext, 0.0f);
        if (oceanNavPsi != null) java.util.Arrays.fill(oceanNavPsi, 0.0f);
        if (oceanNavPsiNext != null) java.util.Arrays.fill(oceanNavPsiNext, 0.0f);
        if (oceanOriginPort != null) java.util.Arrays.fill(oceanOriginPort, -1);
        if (oceanOriginPortNext != null) java.util.Arrays.fill(oceanOriginPortNext, -1);
    }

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
            oceanNavRangeKm = new float[cap];
            oceanNavRangeKmNext = new float[cap];
            oceanNavPsi = new float[cap];
            oceanNavPsiNext = new float[cap];
            oceanOriginPort = new int[cap];
            oceanOriginPortNext = new int[cap];
            java.util.Arrays.fill(oceanOriginPort, -1);
            java.util.Arrays.fill(oceanOriginPortNext, -1);
        }

        // 0. Propagate physical blue-water maritime reach across ocean cells along ERA5 prevailing winds
        propagateBlueWaterMaritimeReach(world, cap, dtYears);

        // 1. Update anisotropic edge conductance G_ij from terrain, rivers, sea level, winds & infrastructure
        updateAnisotropicConductance(world, cap);

        // 2. Strictly conservative finite-volume multi-commodity trade along G_ij (zero teleportation)
        double tradeRate = 1.0 - Math.exp(-1.2 * dtYears);
        float[] commFlux = world.getCommercialFluxVolume();
        double commRetain = Math.exp(-0.5 * dtYears);
        double commEmaAlpha = 1.0 - commRetain;
        if (commFlux != null) {
            float retainF = (float) commRetain;
            for (int i = 0; i < cap; i++) {
                commFlux[i] *= retainF;
            }
        }
        diffuseCommodityConservative(world, world.getFoodResource(), 1.0, tradeRate, dtYears, commFlux, commEmaAlpha, null, 1.0);
        diffuseCommodityConservative(world, world.getWoodResource(), 15.0, tradeRate * 0.45, dtYears, commFlux, commEmaAlpha, null, 1.0);
        // Never diffuse unmined crustal ore/coal/oil seams: cap tradable flow to actually extracted/produced flux per cell
        diffuseCommodityConservative(world, world.getMetalResource(), 20.0, tradeRate * 0.55, dtYears, commFlux, commEmaAlpha,
                world.getMetalExtractionFlux(), 1.0);
        float[] fossilFlux = world.getFossilEnergyFlux();
        if (fossilFlux != null) {
            boolean hasActiveFossilExtraction = false;
            for (int i = 0; i < cap; i++) {
                if (fossilFlux[i] > 1.0f) {
                    hasActiveFossilExtraction = true;
                    break;
                }
            }
            if (hasActiveFossilExtraction) {
                // Transport extractable fossil reserves (coal, oil, gas) from producer basins to industrial hubs
                // bounded by Hubbert geological extraction capacity * extraction workforce (not local domestic combustion!).
                diffuseFossilConservative(world, world.getResourceCoal(), 24.0, tradeRate * 0.45, dtYears, commFlux, commEmaAlpha, false);
                diffuseFossilConservative(world, world.getResourceOil(), 42.0, tradeRate * 0.65, dtYears, commFlux, commEmaAlpha, true);
                diffuseFossilConservative(world, world.getResourceGas(), 50.0, tradeRate * 0.55, dtYears, commFlux, commEmaAlpha, true);
            }
        }

        // 2b. Fisher-KPP (1937) / Diamond (1997) East-West Axis conservative domesticated livestock diffusion
        diffuseLivestockClimateFiltered(world, cap, dtYears);

        // 3. Conservative gradient-driven human migration along G_ij (Out-of-Africa + urban concentration & abandonment)
        advectHumanMigrationConservative(world, cap, dtYears);

        // 4. Super-exponential cumulative non-rival knowledge (Kremer 1993 + Henrich 2004 + Spolaore-Wacziarg 2009)
        evolveNonRivalKnowledge(world, cap, dtYears);

        // 5. Conservative transoceanic port-to-port contact once blue-water vessels physically bridge an ocean
        applyTransoceanicPortContact(world, cap, dtYears, commFlux, commEmaAlpha);
    }

    /**
     * Propagates continuous nautical reach strength {@code oceanNavReach} in \([0, 1]\) across ocean hexagons
     * via the unified exponential range-attenuation law (Birdsell 1977; Irwin 1992; Chaunu 1969):
     * $$\gamma_{ji} = \exp\!\left(-\frac{d_{ij}}{L_{\text{nav}}(\Pi_I, \psi_{\text{conv}}) \cdot f_{\text{vent}}}\right)$$
     *
     * <p>Zero discrete thresholds: Paleolithic bamboo rafts (\(L_{\text{nav}} \approx 45\,\text{km}\)) bridge
     * narrow straits (Wallace Line, Torres Strait, Tsushima) while attenuating to \(0\) across open oceans;
     * classical galleys (\(L_{\text{nav}} \approx 350\,\text{km}\)) bridge enclosed seas; caravels and steamships
     * (\(L_{\text{nav}} \ge 8\,000\,\text{km}\)) bridge the Atlantic and Pacific along ERA5 winds.</p>
     */
    private void propagateBlueWaterMaritimeReach(WorldBuffer world, int cap, double dtYears) {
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
        double planetRadiusKm = Math.max(100.0, world.getPlanetRadiusKm());
        double dtSafeYears = Math.max(1.0e-4, dtYears);
        float reachDecay = (float) Math.exp(-1.8 * dtSafeYears);
        float psiDecay = (float) Math.exp(-1.2 * dtSafeYears);

        for (int i = 0; i < cap; i++) {
            if (elev[i] > seaLevelM) {
                if (pop[i] > 1.0f) {
                    double logInfo = world.resolveInformationLogNats(i);
                    double psi = Math.max(1.5, psiConv[i]);
                    // Froude-Breguet hull/propulsion range + celestial navigation precision law (Irwin 1992; Smil 2017),
                    // bounded naturally by planetary half-circumference pi * R_planet (zero discrete era sigmoids).
                    double maxPlanetaryRangeKm = Math.PI * planetRadiusKm;
                    double lNavKm = Math.min(maxPlanetaryRangeKm,
                            25.0 * Math.cbrt(Math.max(1.0, psi / 2.0)) * Math.exp(Math.min(10.0, 1.35 * logInfo)));
                    oceanNavReachNext[i] = 1.0f;
                    oceanNavRangeKmNext[i] = (float) lNavKm;
                    oceanNavPsiNext[i] = (float) psi;
                    oceanOriginPortNext[i] = i;
                } else {
                    oceanNavReachNext[i] = 0.0f;
                    oceanNavRangeKmNext[i] = 0.0f;
                    oceanNavPsiNext[i] = 0.0f;
                    oceanOriginPortNext[i] = -1;
                }
                continue;
            }

            // Ocean cell: inherit strongest continuous downwind nautical reach from 6 H3 neighbors
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                oceanNavReachNext[i] = 0.0f;
                oceanNavRangeKmNext[i] = 0.0f;
                oceanNavPsiNext[i] = 0.0f;
                oceanOriginPortNext[i] = -1;
                continue;
            }
            double latI = world.getLatitude(i);
            double lonI = world.getLongitude(i);
            float bestReach = oceanNavReach[i] * reachDecay;
            float bestRange = oceanNavRangeKm[i];
            float bestPsi = oceanNavPsi[i] * psiDecay;
            int bestPort = bestReach > 1.0e-4f ? oceanOriginPort[i] : -1;

            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap) {
                    continue;
                }
                float rJ = oceanNavReach[j];
                float rangeJ = oceanNavRangeKm[j];
                int portJ = oceanOriginPort[j];
                if (rJ <= 1.0e-4f || rangeJ <= 1.0f || portJ < 0) {
                    continue;
                }
                double latJ = world.getLatitude(j);
                double lonJ = world.getLongitude(j);
                double dLatDeg = latI - latJ;
                double dLonDeg = lonI - lonJ;
                if (dLonDeg > 180.0) dLonDeg -= 360.0;
                if (dLonDeg < -180.0) dLonDeg += 360.0;
                double cosLat = Math.cos(Math.toRadians(0.5 * (latI + latJ)));
                double dxKm = dLonDeg * cosLat * (Math.PI / 180.0) * planetRadiusKm;
                double dyKm = dLatDeg * (Math.PI / 180.0) * planetRadiusKm;
                double distKm = Math.max(5.0, Math.hypot(dxKm, dyKm));

                double len = Math.hypot(dLonDeg, dLatDeg) + 1.0e-6;
                double windDot = ((windU[j] * dLonDeg + windV[j] * dLatDeg) / len) / 10.0;
                double steamOverride = SmoothMath.sigmoid(oceanNavPsi[j], 90.0, 25.0);
                double windFactor = (1.0 - steamOverride) * Math.clamp(0.85 + 0.45 * windDot, 0.40, 1.45) + steamOverride;
                double hopAtten = Math.exp(-distKm / Math.max(10.0, rangeJ * windFactor));
                float cand = (float) (rJ * hopAtten);
                if (cand > bestReach + 1.0e-6f || (Math.abs(cand - bestReach) <= 1.0e-6f && portJ < bestPort)) {
                    bestReach = cand;
                    bestRange = rangeJ;
                    bestPsi = oceanNavPsi[j];
                    bestPort = portJ;
                }
            }
            oceanNavReachNext[i] = bestPort >= 0 ? bestReach : 0.0f;
            oceanNavRangeKmNext[i] = bestPort >= 0 ? bestRange : 0.0f;
            oceanNavPsiNext[i] = bestPort >= 0 ? bestPsi : 0.0f;
            oceanOriginPortNext[i] = bestPort;
        }

        System.arraycopy(oceanNavReachNext, 0, oceanNavReach, 0, cap);
        System.arraycopy(oceanNavRangeKmNext, 0, oceanNavRangeKm, 0, cap);
        System.arraycopy(oceanNavPsiNext, 0, oceanNavPsi, 0, cap);
        System.arraycopy(oceanOriginPortNext, 0, oceanOriginPort, 0, cap);
    }

    /**
     * Strictly conservative Fisher-KPP (1937) / Diamond (1997) East-West Axis domesticated livestock
     * diffusion along terrestrial edges \(G_{ij}\), modulated by climatic temperature similarity
     * \(\exp(-\Delta T_{ij}^2 / (2 \sigma_T^2))\) (\(\sigma_T = 8^\circ\text{C}\)).
     */
    private void diffuseLivestockClimateFiltered(WorldBuffer world, int cap, double dtYears) {
        float[] livestock = world.getBiomassLivestock();
        float[] elev = world.getElevation();
        float[] temp = world.getTemperature();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        if (livestock == null || nbrs == null || cond == null) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();
        double rate = 1.0 - Math.exp(-0.15 * dtYears);
        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) continue;
            int base = i * 6;
            if (base + 6 > nbrs.length) continue;
            float lA = livestock[i];
            float tA = temp[i];
            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap || i >= j || elev[j] <= seaLevelM) continue;
                float g = cond[base + d];
                if (g <= 1.0e-4f) continue;
                double dT = tA - temp[j];
                double climateCompat = Math.exp(-(dT * dT) / 128.0); // sigma_T = 8 C (Diamond 1997)
                double raw = (lA - livestock[j]) * Math.min(0.10, 0.025 * g * rate * climateCompat);
                double flux = Math.clamp(raw, -livestock[j] * 0.10, lA * 0.10);
                deltaBuf[i] -= (float) flux;
                deltaBuf[j] += (float) flux;
            }
        }
        for (int i = 0; i < cap; i++) {
            if (deltaBuf[i] != 0.0f) {
                livestock[i] = Math.max(0.0f, livestock[i] + deltaBuf[i]);
            }
        }
    }

    /**
     * Executes strictly conservative maritime trade, domesticated livestock transfer, migration, and
     * non-rival knowledge diffusion between coastal landfalls and originating ports whose continuous
     * nautical reach {@code oceanNavReach} bridges a strait or ocean.
     */
    private void applyTransoceanicPortContact(WorldBuffer world, int cap, double dtYears,
                                              float[] commFlux, double commEmaAlpha) {
        int[] nbrs = world.getNeighborIndexes();
        if (nbrs == null) {
            return;
        }
        float[] elev = world.getElevation();
        float[] pop = world.getHumanPopulation();
        float[] info = world.getInformationBits();
        float[] food = world.getFoodResource();
        float[] metal = world.getMetalResource();
        float[] metalFluxCap = world.getMetalExtractionFlux();
        float[] livestock = world.getBiomassLivestock();
        float[] temp = world.getTemperature();
        double seaLevelM = world.getDynamicSeaLevelM();
        double contactTimeScale = 1.0 - Math.exp(-0.25 * dtYears);

        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);
        // Per-port migration budget (<= 5% of port population per tick) guarantees strict population conservation across all destinations
        for (int pIdx = 0; pIdx < cap; pIdx++) {
            snapPop[pIdx] = pop[pIdx] > 20.0f ? pop[pIdx] * 0.05f : 0.0f;
        }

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
                if (p >= 0 && p != i && p < cap && elev[p] > seaLevelM && pop[p] > 5.0f && r > bestReach) {
                    bestReach = r;
                    bestPort = p;
                }
            }
            if (bestPort < 0 || bestReach <= 1.0e-4f) {
                continue;
            }

            // Continuous C^infty contact coupling directly proportional to oceanNavReach in (0, 1]
            double contactStrength = bestReach * contactTimeScale;
            if (contactStrength <= 1.0e-5) {
                continue;
            }

            // 1. Non-rival maritime knowledge diffusion in O(1) log-space between distant ports (Spolaore & Wacziarg 2009)
            float[] infoLogArr = world.getInformationBitsLog();
            double portL = world.resolveInformationLogNats(bestPort);
            double localL = world.resolveInformationLogNats(i);
            if (pop[i] > 0.001f && portL > localL) {
                double newL = localL + (portL - localL) * Math.min(0.45, 0.60 * contactStrength);
                infoLogArr[i] = (float) newL;
                double basalInfoPort = Math.max(1.0, world.getOrganismProfile().basalInformationBitsPerIndividual());
                info[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToBits(newL, basalInfoPort);
            }

            // 2. Strictly conservative overseas/strait migration (budget-bounded per port so pop[bestPort] never clips at 0)
            double wDiff = welfarePot[i] - welfarePot[bestPort];
            if (wDiff > -0.25 && snapPop[bestPort] > 0.01f) {
                double mig = Math.min(pop[bestPort] * 0.003 * dtYears,
                        pop[bestPort] * 0.0015 * contactStrength * Math.max(0.05, Math.tanh(wDiff + 0.30)));
                mig = Math.min(mig, snapPop[bestPort]);
                if (mig > 0.01) {
                    snapPop[bestPort] -= (float) mig;
                    deltaBuf[bestPort] -= (float) mig;
                    deltaBuf[i] += (float) mig;
                }
            }

            // 2b. Strictly conservative bidirectional maritime domesticated livestock transfer (Diamond 1997 climate-filtered)
            if (livestock != null && (livestock[bestPort] > 0.5f || livestock[i] > 0.5f)) {
                double dT = temp[bestPort] - temp[i];
                double climateCompat = Math.exp(-(dT * dT) / 128.0);
                double rawL = (livestock[bestPort] - livestock[i]) * 0.015 * contactStrength * climateCompat;
                double fluxL = Math.clamp(rawL, -livestock[i] * 0.01, livestock[bestPort] * 0.01);
                if (Math.abs(fluxL) > 1.0e-4) {
                    livestock[bestPort] = Math.max(0.0f, livestock[bestPort] - (float) fluxL);
                    livestock[i] = Math.max(0.0f, livestock[i] + (float) fluxL);
                }
            }
            // 2c. Bidirectional transoceanic cultivar/crop exchange (Nunn & Qian 2011: potato, maize, cassava <-> wheat, rice)
            float[] flora = world.getWildFloraPotential();
            if (flora != null && (flora[bestPort] > 0.01f || flora[i] > 0.01f)) {
                double dT = temp[bestPort] - temp[i];
                double climateCompat = Math.exp(-(dT * dT) / 128.0);
                double diffF = Math.min(0.25, 0.04 * contactStrength * climateCompat);
                if (flora[bestPort] > flora[i]) {
                    flora[i] = (float) Math.min(1.0, flora[i] + (flora[bestPort] - flora[i]) * diffF);
                } else if (flora[i] > flora[bestPort]) {
                    flora[bestPort] = (float) Math.min(1.0, flora[bestPort] + (flora[i] - flora[bestPort]) * diffF);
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
                        // Exact dt-invariant L-stable EMA update: C_{k+1} = C_k * e^(-lambda*dt) + R * (1 - e^(-lambda*dt))
                        float halfCf = (float) (0.5 * (Math.abs(fluxF) / Math.max(1.0e-4, dtYears)) * commEmaAlpha);
                        commFlux[bestPort] += halfCf;
                        commFlux[i] += halfCf;
                    }
                }
            }
            if (metal != null) {
                // Never diffuse unmined crustal ore seams: cap tradable maritime metal to extracted flux
                double tradableMetalP = (metalFluxCap != null && bestPort < metalFluxCap.length)
                        ? Math.min(metal[bestPort], Math.max(0.0, metalFluxCap[bestPort]) * dtYears)
                        : metal[bestPort];
                double tradableMetalI = (metalFluxCap != null && i < metalFluxCap.length)
                        ? Math.min(metal[i], Math.max(0.0, metalFluxCap[i]) * dtYears)
                        : metal[i];
                double concP = tradableMetalP / (pop[bestPort] + 10.0);
                double concI = tradableMetalI / (pop[i] + 10.0);
                double rawM = (concP - concI) * Math.min(pop[bestPort] + 10.0, pop[i] + 10.0) * 0.025 * contactStrength;
                double fluxM = Math.clamp(rawM, -tradableMetalI * 0.015, tradableMetalP * 0.015);
                if (Math.abs(fluxM) > 1.0e-4) {
                    metal[bestPort] = Math.max(0.0f, metal[bestPort] - (float) fluxM);
                    metal[i] = Math.max(0.0f, metal[i] + (float) fluxM);
                    if (commFlux != null) {
                        float halfCf = (float) (0.5 * ((Math.abs(fluxM) * 20.0) / Math.max(1.0e-4, dtYears)) * commEmaAlpha);
                        commFlux[bestPort] += halfCf;
                        commFlux[i] += halfCf;
                    }
                }
            }
            // 3b. Strictly conservative transoceanic fossil fuel trade (coal bulk carriers, oil tankers, LNG carriers)
            // bounded by shared Hubbert + extraction-workforce capacity (zero unmined underground seam teleportation).
            float[] psiArrPort = world.getConverterPowerDensity();
            float[] tExtractPort = world.getThetaExtract();
            double psiEdgePort = (psiArrPort != null)
                    ? Math.max(Math.max(1.5, psiArrPort[bestPort]), Math.max(1.5, psiArrPort[i]))
                    : 1.5;
            double logEdgePort = Math.max(portL, localL);
            ThermodynamicCapitalKernel.FuelAccessProfile portAccess =
                    ThermodynamicCapitalKernel.computeFuelAccessProfile(psiEdgePort, logEdgePort, 0.0, 288.0);
            if (portAccess.deepMiningAccess() > 1.0e-3) {
                tradeMaritimeFossil(world.getResourceCoal(), bestPort, i, pop, tExtractPort, psiEdgePort,
                        portAccess.deepMiningAccess(), contactStrength, 24.0, dtYears, commFlux, commEmaAlpha, false);
            }
            if (portAccess.oilEngineAccess() > 1.0e-3) {
                tradeMaritimeFossil(world.getResourceOil(), bestPort, i, pop, tExtractPort, psiEdgePort,
                        portAccess.oilEngineAccess(), contactStrength, 42.0, dtYears, commFlux, commEmaAlpha, true);
                tradeMaritimeFossil(world.getResourceGas(), bestPort, i, pop, tExtractPort, psiEdgePort,
                        portAccess.oilEngineAccess(), contactStrength, 50.0, dtYears, commFlux, commEmaAlpha, true);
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
            double logInfoA = world.resolveInformationLogNats(i);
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
                double logInfoEdge = Math.max(logInfoA, world.resolveInformationLogNats(j));

                if (landA && landB) {
                    // Land-to-land conductance: smooth C^infty desert & topographic friction; boosted by rivers, roads & rail
                    double dElev = Math.abs(elev[j] - elev[i]);
                    double triEdge = 0.5 * (tri[i] + tri[j]);
                    double edgeHydro = Math.max(rain[i], rain[j]) + Math.max(river[i], river[j]) * 4.0;
                    double desertFriction = 1.0 + 2.5 * (1.0 - SmoothMath.sigmoid(edgeHydro, 120.0, 35.0));
                    double topoFriction = (1.0 + dElev / 350.0 + triEdge / 400.0) * desertFriction;
                    double riverBoost = 1.0 + 3.5 * Math.tanh(Math.min(river[i], river[j]) / 250.0);
                    double roadBoost = 1.0 + 1.5 * Math.max(roadA, Math.tanh((kStruct[j] / Math.max(1.0, pop[j])) / 350.0));
                    // Continuous Michaelis-Menten power-to-mass overland transport boost (no era staircase)
                    double railAirBoost = 1.0 + 10.0 * (psiEdge / (psiEdge + 120.0));
                    cond[base + d] = (float) Math.clamp((riverBoost * roadBoost * railAirBoost) / topoFriction, 0.005, 15.0);
                } else {
                    // Coastal / Ocean conductance: continuous Froude-propulsion + celestial navigation law
                    double coastalGate = Math.max(shelter[i], shelter[j]) + 0.15;
                    double navReachEdge = Math.max(oceanNavReach[i], oceanNavReach[j]);
                    double sailCapability = (logInfoEdge / (logInfoEdge + 2.2)) * (0.25 + 0.75 * coastalGate);
                    double propulsionRatio = psiEdge / (psiEdge + 90.0);
                    double blueWaterCapability = (logInfoEdge / (logInfoEdge + 4.0)) + 2.0 * propulsionRatio + 0.25;
                    // Directional ERA5 wind alignment along edge vector (i -> j) with +/-180 antimeridian wrapping
                    double dLon = world.getLongitude(j) - lonA;
                    if (dLon > 180.0) dLon -= 360.0;
                    else if (dLon < -180.0) dLon += 360.0;
                    double dLat = world.getLatitude(j) - latA;
                    double len = Math.hypot(dLon, dLat) + 1.0e-6;
                    double windDot = ((windU[i] * dLon + windV[i] * dLat) / len) / 10.0;
                    double windFactor = (1.0 - propulsionRatio) * Math.clamp(0.75 + 0.45 * windDot, 0.25, 1.50) + propulsionRatio;
                    double openOceanGate = (landA || landB) ? Math.max(0.15, navReachEdge) : navReachEdge;
                    double seaCond = (0.35 * sailCapability + 2.5 * blueWaterCapability) * openOceanGate * windFactor;
                    // Continuous high-power air/fast-freight sea bridging scaling smoothly with psiEdge
                    seaCond += 4.0 * (psiEdge * psiEdge) / (psiEdge * psiEdge + 220.0 * 220.0);
                    cond[base + d] = (float) Math.clamp(seaCond, 0.0, 12.0);
                }
            }
        }
    }

    private void diffuseCommodityConservative(WorldBuffer world, float[] stock, double fluxWeight,
                                              double rate, double dtYears, float[] commFlux, double commEmaAlpha,
                                              float[] tradableAnnualFluxCap, double fluxCapScale) {
        if (stock == null || rate <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        float[] pop = world.getHumanPopulation();
        float[] elev = world.getElevation();
        if (nbrs == null || cond == null || pop == null || elev == null) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();
        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) {
                continue;
            }
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                continue;
            }
            float pA = pop[i];
            float sA = stock[i];
            double tradableA = (tradableAnnualFluxCap != null && i < tradableAnnualFluxCap.length)
                    ? Math.min(sA, Math.max(0.0, tradableAnnualFluxCap[i]) * fluxCapScale * dtYears)
                    : sA;
            double concA = tradableA / (pA + 10.0);
            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap || i >= j || elev[j] <= seaLevelM) {
                    continue;
                }
                float pB = pop[j];
                // Trade only occurs when at least one endpoint is inhabited
                if (pA <= 0.001f && pB <= 0.001f) {
                    continue;
                }
                float g = cond[base + d];
                if (g <= 1.0e-4f) {
                    continue;
                }
                float sB = stock[j];
                double tradableB = (tradableAnnualFluxCap != null && j < tradableAnnualFluxCap.length)
                        ? Math.min(sB, Math.max(0.0, tradableAnnualFluxCap[j]) * fluxCapScale * dtYears)
                        : sB;
                double concB = tradableB / (pB + 10.0);
                double grad = concA - concB;
                if (Math.abs(grad) < 1.0e-5) {
                    continue;
                }
                double raw = grad * Math.min(pA + 10.0, pB + 10.0) * Math.min(0.14, 0.04 * g * rate);
                double maxOutA = tradableA * 0.15;
                double maxOutB = tradableB * 0.15;
                double flux = Math.clamp(raw, -maxOutB, maxOutA);
                deltaBuf[i] -= (float) flux;
                deltaBuf[j] += (float) flux;
                if (commFlux != null && Math.abs(flux) > 1.0e-5) {
                    // Exact dt-invariant L-stable EMA update: C_{k+1} = C_k * e^(-lambda*dt) + R * (1 - e^(-lambda*dt))
                    // Split 50/50 across endpoints so global sum equals exact total annualized edge trade flux [GJ/yr]
                    float halfCf = (float) (0.5 * ((Math.abs(flux) * fluxWeight) / Math.max(1.0e-4, dtYears)) * commEmaAlpha);
                    commFlux[i] += halfCf;
                    commFlux[j] += halfCf;
                }
            }
        }
        for (int i = 0; i < cap; i++) {
            stock[i] = Math.max(0.0f, stock[i] + deltaBuf[i]);
        }
    }

    private static void tradeMaritimeFossil(float[] stock, int portA, int portB, float[] pop,
                                            float[] tExtractArr, double psiEdgePort, double fuelAccess,
                                            double contactStrength, double lhvGjPerT, double dtYears,
                                            float[] commFlux, double commEmaAlpha, boolean isHydrocarbon) {
        if (stock == null || fuelAccess <= 1.0e-5 || contactStrength <= 1.0e-5) {
            return;
        }
        double sA = Math.max(0.0, stock[portA]);
        double sB = Math.max(0.0, stock[portB]);
        if (sA <= 1.0 && sB <= 1.0) {
            return;
        }
        double tExtA = (tExtractArr != null && portA < tExtractArr.length) ? tExtractArr[portA] : 0.0;
        double tExtB = (tExtractArr != null && portB < tExtractArr.length) ? tExtractArr[portB] : 0.0;
        double tradableA = ThermodynamicCapitalKernel.computeExtractableFossilTonnes(
                sA, pop[portA], tExtA, psiEdgePort, fuelAccess, dtYears, isHydrocarbon);
        double tradableB = ThermodynamicCapitalKernel.computeExtractableFossilTonnes(
                sB, pop[portB], tExtB, psiEdgePort, fuelAccess, dtYears, isHydrocarbon);
        if (tradableA <= 1.0e-3 && tradableB <= 1.0e-3) {
            return;
        }
        double concA = tradableA / (pop[portA] + 10.0);
        double concB = tradableB / (pop[portB] + 10.0);
        double raw = (concA - concB) * Math.min(pop[portA] + 10.0, pop[portB] + 10.0) * 0.04 * contactStrength;
        double maxOutA = tradableA * 0.15 * contactStrength;
        double maxOutB = tradableB * 0.15 * contactStrength;
        double flux = Math.clamp(raw, -maxOutB, maxOutA);
        if (Math.abs(flux) > 1.0e-3) {
            stock[portA] = (float) Math.max(0.0, sA - flux);
            stock[portB] = (float) Math.max(0.0, sB + flux);
            if (commFlux != null) {
                float halfCf = (float) (0.5 * ((Math.abs(flux) * lhvGjPerT) / Math.max(1.0e-4, dtYears)) * commEmaAlpha);
                commFlux[portA] += halfCf;
                commFlux[portB] += halfCf;
            }
        }
    }

    private void diffuseFossilConservative(WorldBuffer world, float[] stock, double lhvGjPerT,
                                           double rate, double dtYears, float[] commFlux, double commEmaAlpha,
                                           boolean isHydrocarbon) {
        if (stock == null || rate <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        float[] pop = world.getHumanPopulation();
        float[] elev = world.getElevation();
        float[] psiArr = world.getConverterPowerDensity();
        float[] tExtractArr = world.getThetaExtract();
        if (nbrs == null || cond == null || pop == null || elev == null || psiArr == null) {
            return;
        }
        double seaLevelM = world.getDynamicSeaLevelM();
        java.util.Arrays.fill(deltaBuf, 0, cap, 0.0f);

        for (int i = 0; i < cap; i++) {
            if (elev[i] <= seaLevelM) {
                continue;
            }
            int base = i * 6;
            if (base + 6 > nbrs.length) {
                continue;
            }
            float pA = pop[i];
            double sA = Math.max(0.0, stock[i]);
            double psiA = Math.max(1.5, psiArr[i]);
            double logA = world.resolveInformationLogNats(i);
            double tExtA = (tExtractArr != null && i < tExtractArr.length) ? tExtractArr[i] : 0.0;
            for (int d = 0; d < 6; d++) {
                int j = nbrs[base + d];
                if (j < 0 || j >= cap || i >= j || elev[j] <= seaLevelM) {
                    continue;
                }
                float pB = pop[j];
                if (pA <= 0.001f && pB <= 0.001f) {
                    continue;
                }
                float g = cond[base + d];
                if (g <= 1.0e-4f) {
                    continue;
                }
                double sB = Math.max(0.0, stock[j]);
                if (sA <= 1.0 && sB <= 1.0) {
                    continue;
                }
                double psiEdge = Math.max(psiA, Math.max(1.5, psiArr[j]));
                double logEdge = Math.max(logA, world.resolveInformationLogNats(j));
                ThermodynamicCapitalKernel.FuelAccessProfile access =
                        ThermodynamicCapitalKernel.computeFuelAccessProfile(psiEdge, logEdge, 0.0, 288.0);
                double edgeAccess = isHydrocarbon ? access.oilEngineAccess() : access.deepMiningAccess();
                if (edgeAccess <= 1.0e-3) {
                    continue;
                }
                double tExtB = (tExtractArr != null && j < tExtractArr.length) ? tExtractArr[j] : 0.0;
                double tradableA = ThermodynamicCapitalKernel.computeExtractableFossilTonnes(
                        sA, pA, tExtA, psiEdge, edgeAccess, dtYears, isHydrocarbon);
                double tradableB = ThermodynamicCapitalKernel.computeExtractableFossilTonnes(
                        sB, pB, tExtB, psiEdge, edgeAccess, dtYears, isHydrocarbon);
                if (tradableA <= 1.0e-3 && tradableB <= 1.0e-3) {
                    continue;
                }
                double concA = tradableA / (pA + 10.0);
                double concB = tradableB / (pB + 10.0);
                double grad = concA - concB;
                if (Math.abs(grad) < 1.0e-5) {
                    continue;
                }
                double raw = grad * Math.min(pA + 10.0, pB + 10.0) * Math.min(0.14, 0.05 * g * rate);
                double maxOutA = tradableA * 0.15;
                double maxOutB = tradableB * 0.15;
                double flux = Math.clamp(raw, -maxOutB, maxOutA);
                deltaBuf[i] -= (float) flux;
                deltaBuf[j] += (float) flux;
                if (commFlux != null && Math.abs(flux) > 1.0e-4) {
                    float halfCf = (float) (0.5 * ((Math.abs(flux) * lhvGjPerT) / Math.max(1.0e-4, dtYears)) * commEmaAlpha);
                    commFlux[i] += halfCf;
                    commFlux[j] += halfCf;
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
        float[] infoLog = world.getInformationBitsLog();
        float[] pop = world.getHumanPopulation();
        float[] humanCap = world.getHumanCapital();
        float[] kConv = world.getCapitalConverter();
        float[] psiArr = world.getConverterPowerDensity();
        float[] usefulArr = world.getUsefulWorkFlux();
        float[] comm = world.getCommercialFluxVolume();
        int[] nbrs = world.getNeighborIndexes();
        float[] cond = world.getEdgeConductance();
        if (infoLog == null || pop == null) {
            return;
        }

        OrganismBiophysicalProfile organism = world.getOrganismProfile();
        double basalInfo = Math.max(1.0, organism.basalInformationBitsPerIndividual());
        double fidelity = organism.culturalCopyFidelity();
        double emptyDecay = 1.0 - Math.exp(-0.15 * dtYears);

        System.arraycopy(pop, 0, snapPop, 0, cap);
        // Reconcile any external linear informationBits writes into canonical log-space snapshot in O(1) per cell
        for (int i = 0; i < cap; i++) {
            snapInfo[i] = (float) world.resolveInformationLogNats(i);
        }

        final double logBasalFloor = Math.log(2.0); // L_i = ln(1 + I_0 / I_0) = ln(2) when I_i = I_0

        for (int i = 0; i < cap; i++) {
            double p = snapPop[i];
            double curL = Math.max(0.0, snapInfo[i]);
            if (p <= 0.001) {
                double decayedL = Math.max(0.0, curL * (1.0 - emptyDecay));
                infoLog[i] = (float) decayedL;
                if (info != null) {
                    info[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToBits(decayedL, basalInfo);
                }
                continue;
            }
            if (curL < logBasalFloor) {
                curL = logBasalFloor;
            }

            // Effective connected social network size N_net along anisotropic conductance G_ij (Henrich 2004; Kremer 1993)
            double nbPopWeighted = 0.0;
            double nbLogInfoSum = 0.0;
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
                            nbLogInfoSum += w * Math.max(logBasalFloor, snapInfo[nb]);
                            nbWeightSum += w;
                        }
                    }
                }
            }
            double tradeNetworkBoost = 1.0 + 3.0 * Math.tanh(comm[i] / (50.0 * p + 100.0));
            // Contract 3 resolution invariance: exact 2D area normalization (1/s) on coarse grids (s >= 1, Res 0-4)
            // and 1D corridor-safe sublinear scaling min(4, s^-0.5) on fine grids (s < 1, Res 5-7) so narrow
            // riverine valleys (Nile/Tigris) never invent 100x phantom megacities while Res-3 preserves exact scaling.
            double areaScaleVsRes4 = Math.max(0.01, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(world, i));
            double resScale = (areaScaleVsRes4 >= 1.0)
                    ? (1.0 / areaScaleVsRes4)
                    : Math.min(4.0, 1.0 / Math.sqrt(areaScaleVsRes4));
            double nNet = (p + nbPopWeighted) * resScale * tradeNetworkBoost;
            double logNet = Math.log1p(nNet);

            // Pure O(1) log-space cumulative knowledge law (Kremer 1993 + Arthur 2009 + Landauer 1961 + Tainter 1988):
            // Supports arbitrary civilizational orders of magnitude (10^3 -> 10^300 bits) without float32 saturation.
            double psiConv = (psiArr != null) ? Math.max(1.5, psiArr[i]) : 5.0;
            // Denominator floor max(100, p) & physical cap (20 kW/cap) prevent sparse river-hydro cells from spiking L_I to >17 nats
            double usefulWPerCap = (usefulArr != null)
                    ? Math.min(20_000.0, org.ether.society.model.PhysicalUnitsHelper.gjPerYearToWatts(usefulArr[i]) / Math.max(100.0, p))
                    : 0.0;
            // Shannon-Landauer thermodynamic information capacity in nats (Shannon 1948; Landauer 1961; Chaisson 2001):
            // Strictly decoupled from circular converter power density psi_conv (preserving H-05 non-runaway):
            // bounded purely by connected network size N_net, convex STEM/university human capital h_i^2/(h_i^2+64),
            // and real per-capita useful work U/N (80 W/cap scale).
            // Scales from ~3.0 nats (Paleolithic) -> ~4.7 (Medieval, <5.85 steam) -> ~6.8 (1800) -> ~9.5-10.8 (1950-2023).
            double hVal = Math.max(0.0, humanCap[i]);
            double logChannelCeiling = 1.0
                    + 0.20 * logNet
                    + 4.50 * ((hVal * hVal) / (hVal * hVal + 49.0))
                    + 1.85 * Math.log1p(Math.max(0.0, usefulWPerCap) / 80.0);
            double ceilingL = Math.max(logBasalFloor + 0.25, logChannelCeiling);
            double headroom = Math.max(0.0, 1.0 - (curL / ceilingL));

            double hBoost = 1.0 + 0.35 * Math.max(0.0, humanCap[i]);
            double convBoost = 1.0 + 0.50 * Math.tanh(Math.max(0.0, kConv[i]) / (p * 150.0 + 10.0));
            double innovRate = 0.00025 * fidelity * Math.pow(logNet, 1.35) * hBoost * convBoost;
            // Henrich (2004) Tasmanian drift when effective network drops + Tainter overload decay above ceiling
            double retentionGate = SmoothMath.sigmoid(logNet, 4.8, 1.1);
            double forgetRate = (0.00025 + 0.025 * (1.0 - retentionGate)) * (1.0 - 0.7 * fidelity);
            double overloadDecay = (curL > ceilingL) ? 0.03 * (1.0 - ceilingL / curL) : 0.0;

            // L-stable log-space ODE step: dL/dt = innovRate * headroom + 0.008 * fidelity * logNet * headroom / (1 + curL) - (forget + overload) * (L - L0)
            double decayFrac = 1.0 - Math.exp(-(forgetRate + overloadDecay) * dtYears);
            double nextL = curL
                    + (innovRate * headroom + 0.008 * fidelity * logNet * headroom / (1.0 + curL)) * dtYears
                    - (curL - logBasalFloor) * decayFrac;

            // Non-rival horizontal diffusion in log-space along anisotropic G_ij (Spolaore & Wacziarg 2009)
            if (nbWeightSum > 1.0e-4) {
                double meanNbL = nbLogInfoSum / nbWeightSum;
                if (meanNbL > nextL) {
                    double diffAlpha = 1.0 - Math.exp(-0.06 * fidelity * tradeNetworkBoost * dtYears);
                    nextL += (meanNbL - nextL) * diffAlpha;
                }
            }
            nextL = Math.clamp(nextL, logBasalFloor, 690.0);
            infoLog[i] = (float) nextL;
            if (info != null) {
                info[i] = (float) org.ether.society.model.PhysicalUnitsHelper.informationLogNatsToBits(nextL, basalInfo);
            }
        }
    }
}
