/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.SimulationHistoryCoordinator;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.model.Biome;

import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Package-private helper synchronizing Data-Oriented Design (DOD) arrays ({@link WorldBuffer}
 * and {@link AgentBuffer}) with {@link H3Cell} entity instances and restoring world snapshots.
 *
 * <p>Synchronizes conserved primary biophysical observables exclusively ({@code AGENTS.md} Section 10.1).</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see H3BufferAndEventCoordinator
 */
public final class H3BufferSyncHelper {

    private H3BufferSyncHelper() {
        // Static package-private helper
    }

    /**
     * Restores cell states and {@link WorldBuffer} from a historical world snapshot at or before {@code targetTicks}.
     *
     * @param historyManager history snapshot manager
     * @param cells          H3 cell list
     * @param worldBuffer    DOD world buffer
     * @param targetTicks    target simulation tick
     */
    static void restoreWorldSnapshotAtTick(
            SimulationHistoryCoordinator historyManager,
            List<H3Cell> cells,
            WorldBuffer worldBuffer,
            long targetTicks) {
        if (historyManager == null || cells == null || cells.isEmpty()) return;
        NavigableMap<Long, List<H3Cell>> snapshots = historyManager.getWorldSnapshots();
        if (!snapshots.isEmpty()) {
            Map.Entry<Long, List<H3Cell>> entry = snapshots.floorEntry(targetTicks);
            if (entry == null) {
                entry = snapshots.firstEntry();
            }
            if (entry != null && entry.getValue() != null) {
                List<H3Cell> snapshot = entry.getValue();
                Map<Long, H3Cell> map = snapshot.stream()
                        .filter(c -> c != null && c.getH3Index() != null)
                        .collect(Collectors.toMap(H3Cell::getH3Index, c -> c, (a, b) -> a));
                for (H3Cell c : cells) {
                    if (c == null || c.getH3Index() == null) continue;
                    H3Cell snap = map.get(c.getH3Index());
                    if (snap != null) {
                        c.setPopulation(snap.getPopulation());
                        c.setTemperature(snap.getTemperature());
                        c.setFoodResource(snap.getFoodResource());
                        c.setWaterResource(snap.getWaterResource());
                        c.setFreshwaterAquifer(snap.getFreshwaterAquifer());
                        c.setHumanPopulation(snap.getHumanPopulation());
                        c.setBiomassNatural(snap.getBiomassNatural());
                        c.setBiomassLivestock(snap.getBiomassLivestock());
                        c.setBiomassAgriculture(snap.getBiomassAgriculture());
                        c.setResourceCapital(snap.getResourceCapital());
                        c.setPollutionLevel(snap.getPollutionLevel());
                    }
                }
                if (worldBuffer != null) {
                    DODDataGenerator.populateWorldBuffer(cells, worldBuffer);
                }
            }
        }
    }

    /**
     * Synchronizes DOD {@link WorldBuffer} arrays into {@link H3Cell} entity instances.
     *
     * @param worldBuffer       DOD world buffer
     * @param cells             H3 cell list
     * @param performanceConfig performance configuration controlling parallel execution
     */
    public static void syncBufferToCells(
            WorldBuffer worldBuffer,
            List<H3Cell> cells,
            SimulationPerformanceConfig performanceConfig) {
        if (worldBuffer == null || cells == null) return;
        float[] pop = worldBuffer.getHumanPopulation();
        float[] food = worldBuffer.getFoodResource();
        float[] water = worldBuffer.getWaterResource();
        float[] wood = worldBuffer.getWoodResource();
        float[] gini = worldBuffer.getGiniIndex();
        float[] capital = worldBuffer.getResourceCapital();
        byte[] biomes = worldBuffer.getBiomes();

        Biome[] biomeValues = Biome.VALUES;
        int limit = Math.min(cells.size(), worldBuffer.getCapacity());

        boolean parallel = limit >= 10000 && performanceConfig != null
                && (performanceConfig.isEnableParallelExecution() || performanceConfig.getParallelThreadCount() > 1);
        if (parallel) {
            IntStream.range(0, limit).parallel().forEach(i -> syncSingleBufferElementToCell(
                    i, cells.get(i), worldBuffer, pop, food, water, wood, gini, capital, biomes, biomeValues));
        } else {
            for (int i = 0; i < limit; i++) {
                syncSingleBufferElementToCell(
                        i, cells.get(i), worldBuffer, pop, food, water, wood, gini, capital, biomes, biomeValues);
            }
        }
    }

    private static void syncSingleBufferElementToCell(
            int i,
            H3Cell cell,
            WorldBuffer worldBuffer,
            float[] pop,
            float[] food,
            float[] water,
            float[] wood,
            float[] gini,
            float[] capital,
            byte[] biomes,
            Biome[] biomeValues) {
        if (cell == null) return;
        int prevPop = cell.getPopulationOr(0);
        int p = Math.max(0, Math.round(pop[i]));
        cell.setPopulation(p);
        cell.setHumanPopulation((double) pop[i]);
        cell.setFoodResource((double) food[i]);
        cell.setWaterResource((double) water[i]);
        cell.setWoodResource((double) wood[i]);
        cell.setGiniIndex((double) gini[i]);
        if (capital != null) cell.setResourceCapital((double) capital[i]);
        if (worldBuffer.getElevation() != null) cell.setElevation((double) worldBuffer.getElevation()[i]);
        if (worldBuffer.getTemperature() != null) cell.setTemperature((double) worldBuffer.getTemperature()[i]);
        if (worldBuffer.getRainfall() != null) cell.setRainfall((double) worldBuffer.getRainfall()[i]);
        if (worldBuffer.getLifespan() != null) cell.setLifespan((double) worldBuffer.getLifespan()[i]);
        if (worldBuffer.getFertility() != null) cell.setFertility((double) worldBuffer.getFertility()[i]);
        if (worldBuffer.getFluxPressure() != null) cell.setMovementFriction((double) worldBuffer.getFluxPressure()[i]);
        if (worldBuffer.getCommercialFluxVolume() != null) cell.setFluxPressure((double) worldBuffer.getCommercialFluxVolume()[i]);
        if (worldBuffer.getEnergyFire() != null) cell.setEnergyFire((double) worldBuffer.getEnergyFire()[i]);
        if (worldBuffer.getEnergyWind() != null) cell.setEnergyWind((double) worldBuffer.getEnergyWind()[i]);
        if (worldBuffer.getEnergySolar() != null) cell.setEnergySolar((double) worldBuffer.getEnergySolar()[i]);
        if (worldBuffer.getEnergySlaves() != null) cell.setEnergySlaves((double) worldBuffer.getEnergySlaves()[i]);
        if (worldBuffer.getEnergyFoodConsumed() != null) cell.setEnergyFoodConsumed((double) worldBuffer.getEnergyFoodConsumed()[i]);
        if (worldBuffer.getMetalResource() != null) cell.setResourceMetal((double) worldBuffer.getMetalResource()[i]);
        if (worldBuffer.getClayResource() != null) cell.setResourceClay((double) worldBuffer.getClayResource()[i]);
        if (worldBuffer.getBiomassAgriculture() != null) cell.setBiomassAgriculture((double) worldBuffer.getBiomassAgriculture()[i]);
        if (worldBuffer.getBiomassNatural() != null) cell.setBiomassNatural((double) worldBuffer.getBiomassNatural()[i]);
        if (worldBuffer.getBiomassLivestock() != null) cell.setBiomassLivestock((double) worldBuffer.getBiomassLivestock()[i]);
        if (worldBuffer.getBiomassFish() != null) cell.setBiomassFish((double) worldBuffer.getBiomassFish()[i]);
        if (worldBuffer.getResourceCoal() != null) cell.setResourceCoal((double) worldBuffer.getResourceCoal()[i]);
        if (worldBuffer.getResourceOil() != null) cell.setResourceOil((double) worldBuffer.getResourceOil()[i]);
        if (worldBuffer.getResourceGas() != null) cell.setResourceGas((double) worldBuffer.getResourceGas()[i]);
        if (worldBuffer.getResourceUranium() != null) cell.setResourceUranium((double) worldBuffer.getResourceUranium()[i]);
        if (worldBuffer.getFreshwaterAquifer() != null) cell.setFreshwaterAquifer((double) worldBuffer.getFreshwaterAquifer()[i]);
        if (worldBuffer.getSoilDepth() != null) cell.setSoilDepth((double) worldBuffer.getSoilDepth()[i]);
        if (worldBuffer.getSoilOrganicCarbon() != null) cell.setSoilOrganicCarbon((double) worldBuffer.getSoilOrganicCarbon()[i]);
        if (worldBuffer.getCommercialFluxVolume() != null) cell.setTradeNetwork((double) worldBuffer.getCommercialFluxVolume()[i]);
        if (worldBuffer.getPollutionLevel() != null) cell.setPollutionLevel((double) worldBuffer.getPollutionLevel()[i]);

        if (biomes != null) {
            int bIdx = biomes[i] & 0xFF;
            if (bIdx < biomeValues.length) {
                cell.setBiome(biomeValues[bIdx]);
            }
        }
        if (p != prevPop) {
            org.ether.society.database.H3CellPhysicsAndStateHelper.updateAgePyramidFromObservables(cell);
        }
    }

    /**
     * Synchronizes domain states from {@link H3Cell} objects back into {@link WorldBuffer} and {@link AgentBuffer}.
     *
     * @param worldBuffer       DOD world buffer
     * @param agentBuffer       DOD agent buffer
     * @param cells             H3 cell list
     * @param performanceConfig performance configuration controlling parallel execution
     */
    static void syncCellsToBuffer(
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            List<H3Cell> cells,
            SimulationPerformanceConfig performanceConfig) {
        if (worldBuffer == null || cells == null) return;

        float[] pop = worldBuffer.getHumanPopulation();
        float[] food = worldBuffer.getFoodResource();
        float[] water = worldBuffer.getWaterResource();
        float[] wood = worldBuffer.getWoodResource();
        float[] metal = worldBuffer.getMetalResource();
        float[] clay = worldBuffer.getClayResource();
        float[] gini = worldBuffer.getGiniIndex();
        float[] capital = worldBuffer.getResourceCapital();
        float[] lifespan = worldBuffer.getLifespan();
        float[] fertility = worldBuffer.getFertility();
        float[] biomassAgri = worldBuffer.getBiomassAgriculture();
        float[] biomassNat = worldBuffer.getBiomassNatural();
        float[] biomassLivestock = worldBuffer.getBiomassLivestock();
        float[] biomassFish = worldBuffer.getBiomassFish();
        byte[] biomes = worldBuffer.getBiomes();

        int limit = Math.min(cells.size(), worldBuffer.getCapacity());
        boolean popModified = false;
        boolean[] cellPopModified = new boolean[limit];

        boolean parallel = limit >= 10000 && performanceConfig != null
                && (performanceConfig.isEnableParallelExecution() || performanceConfig.getParallelThreadCount() > 1);
        if (parallel) {
            IntStream.range(0, limit).parallel().forEach(i -> syncSingleCellToBufferElement(
                    i, cells.get(i), worldBuffer, pop, food, water, wood, metal, clay, gini, capital,
                    lifespan, fertility, biomassAgri, biomassNat, biomassLivestock, biomassFish, biomes, cellPopModified));
            for (int i = 0; i < limit; i++) {
                if (cellPopModified[i]) {
                    popModified = true;
                    break;
                }
            }
        } else {
            for (int i = 0; i < limit; i++) {
                if (syncSingleCellToBufferElement(
                        i, cells.get(i), worldBuffer, pop, food, water, wood, metal, clay, gini, capital,
                        lifespan, fertility, biomassAgri, biomassNat, biomassLivestock, biomassFish, biomes, cellPopModified)) {
                    popModified = true;
                }
            }
        }

        if (agentBuffer != null && pop != null && popModified) {
            reconcileAgentBufferCohorts(worldBuffer, agentBuffer, pop, limit, cellPopModified);
        }
    }

    private static void reconcileAgentBufferCohorts(
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            float[] pop,
            int limit,
            boolean[] cellPopModified) {
        int agentCap = agentBuffer.getCapacity();
        int activeLimit = agentBuffer.getActiveSlotLimit();
        int[] hexIds = agentBuffer.getHexIds();
        float[] mass = agentBuffer.getMass();

        float[] currentCohortSum = new float[limit];
        for (int a = 0; a < activeLimit; a++) {
            int h = hexIds[a];
            if (h >= 0 && h < limit && mass[a] > 0.0f) {
                currentCohortSum[h] += mass[a];
            }
        }
        for (int a = 0; a < activeLimit; a++) {
            int h = hexIds[a];
            if (h >= 0 && h < limit && cellPopModified[h]) {
                float sum = currentCohortSum[h];
                if (pop[h] <= 0.001f) {
                    mass[a] = 0.0f;
                    hexIds[a] = -1;
                } else if (sum > 0.001f && Math.abs(pop[h] - sum) > 0.01f) {
                    mass[a] *= Math.max(0.0f, pop[h] / sum);
                }
            }
        }
        int freeSearchStart = 0;
        boolean spawnedAny = false;
        long[] worldH3 = worldBuffer.getH3Indexes();
        long[] agentH3 = agentBuffer.getH3Indexes();
        float[] agentEnergy = agentBuffer.getEnergy();
        float[] agentAge = agentBuffer.getAge();
        float[] s0 = agentBuffer.getAgeStage0_14();
        float[] s1 = agentBuffer.getAgeStage15_44();
        float[] s2 = agentBuffer.getAgeStage45_64();
        float[] s3 = agentBuffer.getAgeStage65Plus();
        for (int h = 0; h < limit; h++) {
            if (cellPopModified[h] && currentCohortSum[h] <= 0.001f && pop[h] > 0.001f) {
                while (freeSearchStart < agentCap && hexIds[freeSearchStart] != -1) {
                    freeSearchStart++;
                }
                if (freeSearchStart < agentCap) {
                    hexIds[freeSearchStart] = h;
                    agentBuffer.recordActiveSlot(freeSearchStart);
                    if (worldH3 != null && h < worldH3.length) {
                        agentH3[freeSearchStart] = worldH3[h];
                    }
                    mass[freeSearchStart] = pop[h];
                    agentEnergy[freeSearchStart] = 85.0f;
                    agentAge[freeSearchStart] = 24.5f;
                    if (s0 != null) s0[freeSearchStart] = 0.35f;
                    if (s1 != null) s1[freeSearchStart] = 0.45f;
                    if (s2 != null) s2[freeSearchStart] = 0.15f;
                    if (s3 != null) s3[freeSearchStart] = 0.05f;
                    currentCohortSum[h] = pop[h];
                    freeSearchStart++;
                    spawnedAny = true;
                }
            }
        }
        if (spawnedAny) {
            agentBuffer.markFullNativeStateDirty();
        }
    }

    /**
     * Propagates cellular demographic deltas applied to {@link WorldBuffer#getHumanPopulation()} during
     * Tier 1 and Tier 2 engine passes back onto {@link AgentBuffer#getMass()} cohorts, ensuring that
     * {@link org.ether.society.core.dod.DemographicKernel} never wipes out epidemic, heatwave, warfare,
     * or cliodynamic mortality/births on the subsequent tick.
     *
     * @param worldBuffer      active world buffer
     * @param agentBuffer      active agent cohort buffer
     * @param popBeforeEngines snapshot of {@code humanPopulation} prior to Tier 1/2 engine execution
     * @param limit            number of active cell slots
     */
    public static void reconcileEngineDemographicDeltas(
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            float[] popBeforeEngines,
            int limit,
            double dtYears,
            boolean[] modifiedScratch,
            float[] cohortSumScratch) {
        float[] popAfter = worldBuffer.getHumanPopulation();
        int n = Math.min(limit, Math.min(popAfter.length, popBeforeEngines.length));
        boolean anyChanged = false;
        for (int i = 0; i < n; i++) {
            if (Math.abs(popAfter[i] - popBeforeEngines[i]) > 0.01f) {
                anyChanged = true;
                break;
            }
        }
        if (!anyChanged) {
            return;
        }
        boolean[] modified = (modifiedScratch != null && modifiedScratch.length >= n) ? modifiedScratch : new boolean[n];
        java.util.Arrays.fill(modified, 0, n, false);
        for (int i = 0; i < n; i++) {
            if (Math.abs(popAfter[i] - popBeforeEngines[i]) > 0.01f) {
                modified[i] = true;
            }
        }
        int agentCap = agentBuffer.getCapacity();
        int activeLimit = agentBuffer.getActiveSlotLimit();
        int[] hexIds = agentBuffer.getHexIds();
        float[] mass = agentBuffer.getMass();
        float[] deaths = agentBuffer.getDeaths();
        float[] births = agentBuffer.getBirths();
        float[] currentCohortSum = (cohortSumScratch != null && cohortSumScratch.length >= n) ? cohortSumScratch : new float[n];
        java.util.Arrays.fill(currentCohortSum, 0, n, 0.0f);
        float invDtYears = (float) (1.0 / Math.max(1e-4, dtYears));
        // Fused pass 1: scale modified cell cohorts AND accumulate post-scaling cohort sum in a single sweep
        for (int a = 0; a < activeLimit; a++) {
            int h = hexIds[a];
            if (h < 0 || h >= n) continue;
            float m = mass[a];
            if (m <= 0.0f) continue;
            if (modified[h]) {
                float before = popBeforeEngines[h];
                float after = popAfter[h];
                if (after <= 0.001f) {
                    deaths[a] += m * invDtYears;
                    births[a] = 0.0f;
                    mass[a] = 0.0f;
                    hexIds[a] = -1;
                    continue;
                } else if (before > 0.001f) {
                    float newM = Math.max(0.0f, m * (after / before));
                    mass[a] = newM;
                    if (newM < m) {
                        deaths[a] += (m - newM) * invDtYears;
                    } else if (newM > m) {
                        births[a] += (newM - m) * invDtYears;
                    }
                    m = newM;
                }
            }
            currentCohortSum[h] += m;
        }
        // Check whether any modified cell still needs residual normalization or cohort spawning
        boolean needsResidualPass = false;
        for (int h = 0; h < n; h++) {
            if (modified[h] && currentCohortSum[h] > 0.001f && Math.abs(popAfter[h] - currentCohortSum[h]) > 0.01f) {
                needsResidualPass = true;
                break;
            }
        }
        if (needsResidualPass) {
            for (int a = 0; a < activeLimit; a++) {
                int h = hexIds[a];
                if (h >= 0 && h < n && modified[h]) {
                    float sum = currentCohortSum[h];
                    if (popAfter[h] <= 0.001f) {
                        mass[a] = 0.0f;
                        hexIds[a] = -1;
                    } else if (sum > 0.001f && Math.abs(popAfter[h] - sum) > 0.01f) {
                        mass[a] *= Math.max(0.0f, popAfter[h] / sum);
                    }
                }
            }
        }
        int freeSearchStart = 0;
        boolean spawnedAny = false;
        long[] worldH3 = worldBuffer.getH3Indexes();
        long[] agentH3 = agentBuffer.getH3Indexes();
        float[] agentEnergy = agentBuffer.getEnergy();
        float[] agentAge = agentBuffer.getAge();
        float[] s0 = agentBuffer.getAgeStage0_14();
        float[] s1 = agentBuffer.getAgeStage15_44();
        float[] s2 = agentBuffer.getAgeStage45_64();
        float[] s3 = agentBuffer.getAgeStage65Plus();
        for (int h = 0; h < n; h++) {
            if (modified[h] && currentCohortSum[h] <= 0.001f && popAfter[h] > 0.001f) {
                while (freeSearchStart < agentCap && hexIds[freeSearchStart] != -1) {
                    freeSearchStart++;
                }
                if (freeSearchStart < agentCap) {
                    hexIds[freeSearchStart] = h;
                    agentBuffer.recordActiveSlot(freeSearchStart);
                    if (worldH3 != null && h < worldH3.length) {
                        agentH3[freeSearchStart] = worldH3[h];
                    }
                    mass[freeSearchStart] = popAfter[h];
                    agentEnergy[freeSearchStart] = 85.0f;
                    agentAge[freeSearchStart] = 24.5f;
                    if (s0 != null) s0[freeSearchStart] = 0.35f;
                    if (s1 != null) s1[freeSearchStart] = 0.45f;
                    if (s2 != null) s2[freeSearchStart] = 0.15f;
                    if (s3 != null) s3[freeSearchStart] = 0.05f;
                    currentCohortSum[h] = popAfter[h];
                    freeSearchStart++;
                    spawnedAny = true;
                }
            }
        }
        if (spawnedAny) {
            agentBuffer.markFullNativeStateDirty();
        }
    }

    private static boolean syncSingleCellToBufferElement(
            int i,
            H3Cell cell,
            WorldBuffer worldBuffer,
            float[] pop,
            float[] food,
            float[] water,
            float[] wood,
            float[] metal,
            float[] clay,
            float[] gini,
            float[] capital,
            float[] lifespan,
            float[] fertility,
            float[] biomassAgri,
            float[] biomassNat,
            float[] biomassLivestock,
            float[] biomassFish,
            byte[] biomes,
            boolean[] cellPopModified) {
        if (cell == null) return false;
        boolean modified = false;
        if (pop != null && cell.getPopulation() != null) {
            int cellIntPop = cell.getPopulation();
            int bufferRoundedPop = Math.max(0, Math.round(pop[i]));
            if (cellIntPop != bufferRoundedPop) {
                int delta = cellIntPop - bufferRoundedPop;
                pop[i] = Math.max(0.0f, pop[i] + delta);
                cellPopModified[i] = true;
                modified = true;
            }
        }
        if (food != null && cell.getFoodResource() != null) food[i] = cell.getFoodResource().floatValue();
        if (water != null && cell.getWaterResource() != null) water[i] = cell.getWaterResource().floatValue();
        if (wood != null && cell.getWoodResource() != null) wood[i] = cell.getWoodResource().floatValue();
        if (metal != null && cell.getResourceMetal() != null) metal[i] = cell.getResourceMetal().floatValue();
        if (clay != null && cell.getResourceClay() != null) clay[i] = cell.getResourceClay().floatValue();
        if (gini != null && cell.getGiniIndex() != null) gini[i] = cell.getGiniIndex().floatValue();
        if (capital != null && cell.getResourceCapital() != null) capital[i] = cell.getResourceCapital().floatValue();
        if (lifespan != null && cell.getLifespan() != null) lifespan[i] = cell.getLifespan().floatValue();
        if (cell.getResourceCoal() != null && worldBuffer.getResourceCoal() != null) worldBuffer.getResourceCoal()[i] = cell.getResourceCoal().floatValue();
        if (cell.getResourceOil() != null && worldBuffer.getResourceOil() != null) worldBuffer.getResourceOil()[i] = cell.getResourceOil().floatValue();
        if (cell.getResourceGas() != null && worldBuffer.getResourceGas() != null) worldBuffer.getResourceGas()[i] = cell.getResourceGas().floatValue();
        if (cell.getResourceUranium() != null && worldBuffer.getResourceUranium() != null) worldBuffer.getResourceUranium()[i] = cell.getResourceUranium().floatValue();
        if (cell.getFreshwaterAquifer() != null && worldBuffer.getFreshwaterAquifer() != null) worldBuffer.getFreshwaterAquifer()[i] = cell.getFreshwaterAquifer().floatValue();
        if (cell.getSoilDepth() != null && worldBuffer.getSoilDepth() != null) worldBuffer.getSoilDepth()[i] = cell.getSoilDepth().floatValue();
        if (cell.getSoilOrganicCarbon() != null && worldBuffer.getSoilOrganicCarbon() != null) worldBuffer.getSoilOrganicCarbon()[i] = cell.getSoilOrganicCarbon().floatValue();
        if (cell.getTradeNetwork() != null && worldBuffer.getCommercialFluxVolume() != null) worldBuffer.getCommercialFluxVolume()[i] = cell.getTradeNetwork().floatValue();
        if (cell.getPollutionLevel() != null && worldBuffer.getPollutionLevel() != null) worldBuffer.getPollutionLevel()[i] = cell.getPollutionLevel().floatValue();
        if (fertility != null && cell.getFertility() != null) fertility[i] = cell.getFertility().floatValue();
        if (biomassAgri != null && cell.getBiomassAgriculture() != null) biomassAgri[i] = cell.getBiomassAgriculture().floatValue();
        if (biomassNat != null && cell.getBiomassNatural() != null) biomassNat[i] = cell.getBiomassNatural().floatValue();
        if (biomassLivestock != null && cell.getBiomassLivestock() != null) biomassLivestock[i] = cell.getBiomassLivestock().floatValue();
        if (biomassFish != null && cell.getBiomassFish() != null) biomassFish[i] = cell.getBiomassFish().floatValue();
        if (biomes != null && cell.getBiome() != null) biomes[i] = (byte) cell.getBiome().ordinal();
        return modified;
    }
}
