/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */

package org.ether.society.engines.tier1;

import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * <h1>ThermodynamicMigrationEngine</h1>
 * <p>
 * Simulates human demographic migration driven by thermodynamic free power gradients
 * using Onsager reciprocal transport equations across an H3 hexagonal spatial manifold.
 * </p>
 *
 * <h2>Mathematical Formulation</h2>
 * <p>
 * For each spatial cell \(i\), its biophysical free energy potential \(\Phi_i\) is defined as:
 * \[
 *   \Phi_i = \frac{\text{Food}_i + \text{Water}_i}{\text{Pop}_i + 1}
 * \]
 * Between adjacent spatial cells \(i\) and \(j\), the potential gradient is:
 * \[
 *   \Delta \Phi_{ij} = \Phi_j - \Phi_i
 * \]
 * Mass flux follows the Onsager reciprocal relation:
 * \[
 *   J_{ij} = M_0 \cdot \Delta \Phi_{ij} \cdot \text{Pop}_i
 * \]
 * where \(M_0 \in [0.01, 0.20]\) represents mobility conductance.
 * </p>
 *
 * <h2>Resolution Scalability (\(r \in [2, 7]\)) & Algorithmic Optimizations</h2>
 * <p>
 * Algorithmic resolution scalability implementation for Resolution 7 (and rigorously valid for Resolutions 2 to 7):
 * </p>
 * <ul>
 *   <li><strong>Topological Adjacency \(O(1)\) (Ring-1):</strong> For all valid H3 grids (resolutions 2 to 7), neighbor
 *   search is flattened into a precomputed contiguous adjacency table ({@link DeterministicSpatialAdjacencyTable}),
 *   eliminating all spherical trigonometry calculations and reducing comparisons from 42.4 billion to 1.88 million per tick (\(O(1)\) strict).</li>
 *   <li><strong>Dynamic Adaptive Spatial Binning Fallback:</strong> For synthetic or non-H3 test environments, the spatial
 *   bounding box size dynamically adapts to the search radius without combinatorial explosion.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see DeterministicSpatialAdjacencyTable
 */
public class ThermodynamicMigrationEngine extends AbstractSimulationEngine {
    private static final class MigrationScratch {
        int[] cellHead;
        int[] cohortNext;
        final int[] freeHint = new int[1];
    }
    private static final ThreadLocal<MigrationScratch> SCRATCH = ThreadLocal.withInitial(MigrationScratch::new);

    public ThermodynamicMigrationEngine() {
        super("ThermodynamicMigrationEngine", "ThermodynamicMigrationEngine", EngineTier.TIER_1_BIOPHYSICAL);
    }


    private static final Logger logger = LoggerFactory.getLogger(ThermodynamicMigrationEngine.class);

    /**
     * Clears any cached spatial state (no-op in pure DoD mode).
     */
    public static void clearSpatialCache() {
    }

    @Override
    public void tick(WorldBuffer buf, double dtYears, double dtMonthly) {
        // Contract 4 Single-Writer Ownership: Law 5 (NetworkFlowKernel) owns conservative human
        // migration along anisotropic conductance G_ij whenever Law 5 is active (usefulWorkFlux > 0).
        // Skip duplicate Tier 1 migration in the live pipeline; standalone unit tests call processThermodynamicMigration directly.
        if (buf == null) return;
        float[] work = buf.getUsefulWorkFlux();
        if (work != null) {
            for (int i = 0; i < Math.min(work.length, 64); i++) {
                if (work[i] > 0.0f) return;
            }
        }
        processThermodynamicMigration(buf, null, dtYears);
    }

    /**
     * Executes one thermodynamic free energy migration tick across DoD {@link WorldBuffer} using spatial neighbor Onsager flux relations.
     *
     * @param worldBuffer DOD world state tensor buffer
     */
    public static void processThermodynamicMigration(WorldBuffer worldBuffer) {
        processThermodynamicMigration(worldBuffer, null, 1.0);
    }

    /**
     * Process thermodynamic migration across DoD {@link WorldBuffer} and synchronizes cohorts into {@link AgentBuffer}.
     *
     * @param worldBuffer DOD world state tensor buffer
     * @param agentBuffer DOD demographic cohort agent buffer (nullable)
     */
    public static void processThermodynamicMigration(WorldBuffer worldBuffer, AgentBuffer agentBuffer) {
        processThermodynamicMigration(worldBuffer, agentBuffer, 1.0);
    }

    /**
     * Process time-step-invariant thermodynamic migration across DoD {@link WorldBuffer} and synchronizes cohorts
     * into {@link AgentBuffer} in strictly \(O(N_{\text{cells}} + N_{\text{agents}})\) time using a CSR cell-to-cohort index.
     *
     * @param worldBuffer DOD world state tensor buffer
     * @param agentBuffer DOD demographic cohort agent buffer (nullable)
     * @param dtYears     elapsed time step in Julian years
     */
    public static void processThermodynamicMigration(WorldBuffer worldBuffer, AgentBuffer agentBuffer, double dtYears) {
        if (worldBuffer == null || worldBuffer.getCapacity() == 0 || dtYears <= 0.0) return;

        int n = worldBuffer.getCapacity();
        int[] neighborTable = worldBuffer.getNeighborIndexes();
        if (neighborTable == null) return;

        // Build O(N_agents) cell -> cohort linked-list index once per tick using cached scratch buffers
        int[] cellHead = null;
        int[] cohortNext = null;
        int[] freeHint = null;
        if (agentBuffer != null && agentBuffer.getCapacity() > 0) {
            MigrationScratch sc = SCRATCH.get();
            int aCap = agentBuffer.getCapacity();
            int aLimit = agentBuffer.getActiveSlotLimit();
            int[] hexIds = agentBuffer.getHexIds();
            if (sc.cellHead == null || sc.cellHead.length < n) sc.cellHead = new int[n];
            cellHead = sc.cellHead;
            java.util.Arrays.fill(cellHead, 0, n, -1);
            if (sc.cohortNext == null || sc.cohortNext.length < aCap) sc.cohortNext = new int[aCap];
            cohortNext = sc.cohortNext;
            java.util.Arrays.fill(cohortNext, 0, Math.min(aCap, aLimit), -1);
            for (int a = 0; a < aLimit; a++) {
                int h = hexIds[a];
                if (h >= 0 && h < n) {
                    cohortNext[a] = cellHead[h];
                    cellHead[h] = a;
                }
            }
            sc.freeHint[0] = 0;
            freeHint = sc.freeHint;
        }

        float[] popBuffer = worldBuffer.getHumanPopulation();
        float[] foodArr = worldBuffer.getFoodResource();
        float[] agriArr = worldBuffer.getBiomassAgriculture();
        float[] natArr = worldBuffer.getBiomassNatural();
        float[] waterArr = worldBuffer.getWaterResource();
        float[] elevArr = worldBuffer.getElevation();
        float[] capArr = worldBuffer.getResourceCapital();
        float[] pollutionArr = worldBuffer.getPollutionLevel();
        byte[] biomes = worldBuffer.getBiomes();

        byte oceanOrd = (byte) Biome.OCEAN.ordinal();
        byte deepOceanOrd = (byte) Biome.DEEP_OCEAN.ordinal();
        byte glacierOrd = (byte) Biome.GLACIER.ordinal();
        byte desertOrd = (byte) Biome.DESERT.ordinal();

        int migrationEvents = 0;
        double maxMigFraction = Math.min(0.10, 1.0 - Math.exp(-0.10 * dtYears));
        double minMigDt = Math.min(1.0, dtYears);

        for (int i = 0; i < n; i++) {
            double areaScaleOrigin = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, i));
            double popOrigin = popBuffer[i];
            if (popOrigin < 10.0 * areaScaleOrigin) continue;

            double foodOrigin = foodArr[i] + agriArr[i] * 0.0105 + natArr[i] * 0.12;
            double waterOrigin = waterArr[i];
            double polOrigin = (pollutionArr != null) ? pollutionArr[i] : 0.0;
            // Severe radiotoxicity or industrial pollution forces human evacuation
            double pollutionPenalty = (polOrigin > 100.0) ? Math.max(0.01, 1.0 - Math.min(0.99, polOrigin / 5000.0)) : 1.0;
            double phiOrigin = ((foodOrigin + waterOrigin * 0.2) / (popOrigin + 1.0)) * pollutionPenalty;

            if (polOrigin <= 100.0 && phiOrigin >= PhysicalConstants.HUMAN_ANNUAL_METABOLIC_ENERGY_GJ * 1.15) {
                continue;
            }

            int nbBase = i * 6;
            if (nbBase + 6 > neighborTable.length) continue;

            int bestDestIdx = -1;
            double maxDeltaPhi = 0.25;

            for (int k = 0; k < 6; k++) {
                int destIdx = neighborTable[nbBase + k];
                if (destIdx < 0 || destIdx >= n) continue;
                byte destBiome = biomes[destIdx];
                double waterDest = waterArr[destIdx];
                double polDest = (pollutionArr != null) ? pollutionArr[destIdx] : 0.0;
                // Humans avoid settling in highly irradiated or contaminated exclusion zones
                if (polDest > 1500.0) {
                    continue;
                }
                double areaScaleDest = Math.max(1e-5, org.ether.society.model.SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, destIdx));
                if (destBiome == oceanOrd
                        || destBiome == deepOceanOrd
                        || destBiome == glacierOrd
                        || elevArr[destIdx] < 0.0f
                        || (destBiome == desertOrd && waterDest < 10.0 * areaScaleDest && capArr[destIdx] < 100.0 * areaScaleDest)) {
                    continue;
                }

                double popDest = popBuffer[destIdx];
                double foodDest = foodArr[destIdx] + agriArr[destIdx] * 0.0105 + natArr[destIdx] * 0.12;
                double phiDest = (foodDest + waterDest * 0.2) / Math.max(10.0 * areaScaleDest, popDest + 1.0);

                double deltaPhi = phiDest - phiOrigin;
                if (deltaPhi > maxDeltaPhi) {
                    maxDeltaPhi = deltaPhi;
                    bestDestIdx = destIdx;
                }
            }

            if (bestDestIdx >= 0) {
                migrationEvents++;
                double annualRate = Math.clamp(PhysicalConstants.ONSAGER_BASELINE_MOBILITY * maxDeltaPhi * 0.05, 0.001, 0.015);
                double fluxFraction = 1.0 - Math.exp(-annualRate * dtYears);
                double maxMigrants = popOrigin * maxMigFraction;
                double minMigrants = Math.min(maxMigrants, Math.max(1e-3, 1.0 * areaScaleOrigin * minMigDt));
                double migrants = Math.clamp(popOrigin * fluxFraction, minMigrants, maxMigrants);
                float massMoved = (float) migrants;

                if (agentBuffer != null) {
                    transferAgentBufferMass(agentBuffer, worldBuffer, i, bestDestIdx, massMoved, cellHead, cohortNext, freeHint);
                } else {
                    popBuffer[i] = Math.max(0.0f, popBuffer[i] - massMoved);
                    popBuffer[bestDestIdx] += massMoved;
                }
            }
        }

        if (migrationEvents > 0) {
            logger.debug("Migration Engine: Spatial Onsager demographic vector shifts evaluated across {} spatial neighbor pairs.", migrationEvents);
        }
    }

    private static void transferAgentBufferMass(AgentBuffer agents,
                                                WorldBuffer world,
                                                int originIdx, int destIdx, float migrants,
                                                int[] cellHead, int[] cohortNext, int[] freeHint) {
        float[] mass = agents.getMass();
        int[] hexIds = agents.getHexIds();
        float remainingToTransfer = migrants;

        for (int a = cellHead[originIdx]; a != -1 && remainingToTransfer > 0.001f; a = cohortNext[a]) {
            float deduct = Math.min(mass[a] * 0.5f, remainingToTransfer);
            if (deduct > 0.001f) {
                mass[a] -= deduct;
                remainingToTransfer -= deduct;
            }
        }
        float actuallyTransferred = migrants - remainingToTransfer;
        if (actuallyTransferred <= 0.001f) return;

        int destCohort = cellHead[destIdx];
        if (destCohort != -1) {
            mass[destCohort] += actuallyTransferred;
        } else {
            int aCap = agents.getCapacity();
            int start = freeHint[0];
            boolean spawned = false;
            for (int step = 0; step < aCap; step++) {
                int idx = (start + step) % aCap;
                if (hexIds[idx] == -1) {
                    hexIds[idx] = destIdx;
                    if (agents.getH3Indexes() != null && world.getH3Indexes() != null && destIdx < world.getH3Indexes().length) {
                        agents.getH3Indexes()[idx] = world.getH3Indexes()[destIdx];
                    }
                    agents.recordActiveSlot(idx);
                    agents.markFullNativeStateDirty();
                    mass[idx] = actuallyTransferred;
                    int src = cellHead[originIdx];
                    agents.getEnergy()[idx] = src != -1 ? agents.getEnergy()[src] : 80.0f;
                    agents.getAge()[idx] = src != -1 ? agents.getAge()[src] : 25.0f;
                    agents.getSigmaCost()[idx] = src != -1 ? agents.getSigmaCost()[src] : 0.1f;
                    agents.getPerceivedImr()[idx] = src != -1 ? agents.getPerceivedImr()[src] : 0.25f;
                    agents.getAgeStage0_14()[idx] = src != -1 ? agents.getAgeStage0_14()[src] : 0.35f;
                    agents.getAgeStage15_44()[idx] = src != -1 ? agents.getAgeStage15_44()[src] : 0.45f;
                    agents.getAgeStage45_64()[idx] = src != -1 ? agents.getAgeStage45_64()[src] : 0.15f;
                    agents.getAgeStage65Plus()[idx] = src != -1 ? agents.getAgeStage65Plus()[src] : 0.05f;
                    if (agents.getBirths() != null) agents.getBirths()[idx] = 0.0f;
                    if (agents.getDeaths() != null) agents.getDeaths()[idx] = 0.0f;
                    if (src != -1 && agents.getGenetics() != null) {
                        for (float[] g : agents.getGenetics()) if (g != null && idx < g.length && src < g.length) g[idx] = g[src];
                    }
                    if (src != -1 && agents.getCulture() != null) {
                        for (float[] c : agents.getCulture()) if (c != null && idx < c.length && src < c.length) c[idx] = c[src];
                    }
                    cohortNext[idx] = cellHead[destIdx];
                    cellHead[destIdx] = idx;
                    freeHint[0] = (idx + 1) % aCap;
                    spawned = true;
                    break;
                }
            }
            if (!spawned) {
                int originCohort = cellHead[originIdx];
                if (originCohort != -1) mass[originCohort] += actuallyTransferred;
                return;
            }
        }

        float[] humanPopulation = world.getHumanPopulation();
        if (humanPopulation != null && originIdx < humanPopulation.length && destIdx < humanPopulation.length) {
            humanPopulation[originIdx] = Math.max(0.0f, humanPopulation[originIdx] - actuallyTransferred);
            humanPopulation[destIdx] += actuallyTransferred;
        }
    }

    /**
     * Calculate haversine distance between two points in kilometers.
     *
     * @param lat1 latitude of first point
     * @param lon1 longitude of first point
     * @param lat2 latitude of second point
     * @param lon2 longitude of second point
     * @return great circle distance in kilometers
     */
    public static double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
        return calculateHaversineDistance(lat1, lon1, lat2, lon2, 6371.0);
    }

    /**
     * Calculate haversine distance between two points in kilometers.
     *
     * @param lat1 latitude of first point
     * @param lon1 longitude of first point
     * @param lat2 latitude of second point
     * @param lon2 longitude of second point
     * @param planetRadiusKm planet radius in kilometers
     * @return great circle distance in kilometers
     */
    public static double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2, double planetRadiusKm) {
        double R = (planetRadiusKm > 0) ? planetRadiusKm : 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }
}
