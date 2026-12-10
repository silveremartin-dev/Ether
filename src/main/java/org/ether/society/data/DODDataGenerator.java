package org.ether.society.data;

import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.util.DeterministicPRNG;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * <h1>DODData Generator</h1>
 * <p>
 * Geospatial data ingestion, raster sampling, and Structure-of-Arrays (SoA) buffer initialization
 * pipeline. Populates {@link WorldBuffer} and {@link AgentBuffer} exclusively from conserved
 * biophysical observables ({@code AGENTS.md} §10.1), with deterministic SplitMix64 seeding
 * ({@code AGENTS.md} §3) and smooth $C^1$ demographic boundary initialization ({@code AGENTS.md} §10.2).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class DODDataGenerator {
    private static final Logger logger = LoggerFactory.getLogger(DODDataGenerator.class);

    /**
     * Populates a {@link WorldBuffer} from a list of {@link H3Cell}s using exclusively conserved
     * biophysical state variables.
     *
     * @param cells  ordered list of H3 hexagonal cells
     * @param buffer destination contiguous world state buffer
     */
    public static void populateWorldBuffer(List<H3Cell> cells, WorldBuffer buffer) {
        populateWorldBuffer(cells, buffer, true);
    }

    /**
     * Populates a {@link WorldBuffer} from a list of {@link H3Cell}s, optionally skipping
     * Ring-1 H3 neighbor adjacency construction when only scalar/zonal telemetry reductions are needed.
     *
     * @param cells          ordered list of H3 hexagonal cells
     * @param buffer         destination contiguous world state buffer
     * @param buildNeighbors {@code true} for full simulation dynamics, {@code false} for fast telemetry extraction
     */
    public static void populateWorldBuffer(List<H3Cell> cells, WorldBuffer buffer, boolean buildNeighbors) {
        if (buildNeighbors) {
            logger.info("Populating WorldBuffer with {} cells...", cells.size());
        }

        double planetRadiusKm = buffer.getPlanetRadiusKm();
        for (int i = 0; i < cells.size() && i < buffer.getCapacity(); i++) {
            H3Cell cell = cells.get(i);

            long h3Idx = cell.getH3Index() != null ? cell.getH3Index() : 0L;
            buffer.getH3Indexes()[i] = h3Idx;
            double latVal = cell.getLatitudeOr(0.0);
            double lngVal = cell.getLongitudeOr(0.0);
            if (latVal != 0.0 || lngVal != 0.0 || h3Idx == 0L) {
                buffer.getLatitudes()[i] = (float) latVal;
                buffer.getLongitudes()[i] = (float) lngVal;
            }
            buffer.getCellAreaKm2Array()[i] = (float) org.ether.society.model.SpatialSurfaceHelper.resolveSphericalCellAreaKm2(h3Idx, planetRadiusKm);
            buffer.getElevation()[i] = cell.getElevation() != null ? cell.getElevation().floatValue() : 0.0f;
            buffer.getTemperature()[i] = cell.getTemperature() != null ? cell.getTemperature().floatValue() : 15.0f;
            buffer.getRainfall()[i] = cell.getRainfall() != null ? cell.getRainfall().floatValue() : 500.0f;
            buffer.getBiomes()[i] = (byte) (cell.getBiome() != null ? cell.getBiome().ordinal() : 0);

            buffer.getFoodResource()[i] = cell.getFoodResource() != null ? cell.getFoodResource().floatValue() : 0.0f;
            buffer.getWaterResource()[i] = cell.getWaterResource() != null ? cell.getWaterResource().floatValue() : 0.0f;
            buffer.getWoodResource()[i] = cell.getWoodResource() != null ? cell.getWoodResource().floatValue() : 0.0f;
            buffer.getMetalResource()[i] = cell.getResourceMetal() != null ? cell.getResourceMetal().floatValue() : 0.0f;
            buffer.getClayResource()[i] = cell.getResourceClay() != null ? cell.getResourceClay().floatValue() : 0.0f;

            boolean isWater = (cell.getBiome() == org.ether.society.model.Biome.OCEAN
                    || cell.getBiome() == org.ether.society.model.Biome.DEEP_OCEAN
                    || (cell.getElevation() != null && cell.getElevation() < 0.0));
            double humanPop = isWater ? 0.0
                    : ((cell.getHumanPopulation() != null && cell.getHumanPopulation() > 0)
                            ? cell.getHumanPopulation()
                            : (cell.getPopulation() != null ? cell.getPopulation().doubleValue() : 0.0));
            buffer.getHumanPopulation()[i] = (float) humanPop;
            buffer.getBiomassLivestock()[i] = cell.getBiomassLivestock() != null ? cell.getBiomassLivestock().floatValue() : 0.0f;
            buffer.getBiomassFish()[i] = cell.getBiomassFish() != null ? cell.getBiomassFish().floatValue() : 0.0f;
            buffer.getBiomassAgriculture()[i] = cell.getBiomassAgriculture() != null ? cell.getBiomassAgriculture().floatValue() : 0.0f;
            buffer.getBiomassNatural()[i] = cell.getBiomassNatural() != null ? cell.getBiomassNatural().floatValue() : 0.0f;

            buffer.getEnergyWind()[i] = cell.getEnergyWind() != null ? cell.getEnergyWind().floatValue() : 0.0f;
            buffer.getEnergySolar()[i] = cell.getEnergySolar() != null ? cell.getEnergySolar().floatValue() : 0.0f;
            buffer.getEnergyFire()[i] = cell.getEnergyFire() != null ? cell.getEnergyFire().floatValue() : 0.0f;
            buffer.getEnergySlaves()[i] = cell.getEnergySlaves() != null ? cell.getEnergySlaves().floatValue() : 0.0f;
            buffer.getEnergyFoodConsumed()[i] = cell.getEnergyFoodConsumed() != null ? cell.getEnergyFoodConsumed().floatValue() : 0.0f;

            buffer.getLifespan()[i] = cell.getLifespan() != null ? cell.getLifespan().floatValue() : 35.0f;
            buffer.getFertility()[i] = cell.getFertility() != null ? cell.getFertility().floatValue() : 4.5f;
            buffer.getGiniIndex()[i] = cell.getGiniIndex() != null ? cell.getGiniIndex().floatValue() : 0.20f;
            buffer.getResourceCapital()[i] = cell.getResourceCapital() != null ? cell.getResourceCapital().floatValue() : 0.0f;

            buffer.getResourceCoal()[i] = cell.getResourceCoal() != null ? cell.getResourceCoal().floatValue() : 0.0f;
            buffer.getResourceOil()[i] = cell.getResourceOil() != null ? cell.getResourceOil().floatValue() : 0.0f;
            buffer.getResourceGas()[i] = cell.getResourceGas() != null ? cell.getResourceGas().floatValue() : 0.0f;
            buffer.getResourceUranium()[i] = cell.getResourceUranium() != null ? cell.getResourceUranium().floatValue() : 0.0f;
            buffer.getFreshwaterAquifer()[i] = cell.getFreshwaterAquifer() != null ? cell.getFreshwaterAquifer().floatValue() : 0.0f;
            buffer.getSoilDepth()[i] = cell.getSoilDepth() != null ? cell.getSoilDepth().floatValue() : 1.0f;
            buffer.getSoilOrganicCarbon()[i] = cell.getSoilOrganicCarbon() != null ? cell.getSoilOrganicCarbon().floatValue() : 25.0f;
            buffer.getCommercialFluxVolume()[i] = cell.getTradeNetwork() != null ? cell.getTradeNetwork().floatValue() : 0.0f;
            buffer.getFluxPressure()[i] = cell.getMovementFriction() != null ? cell.getMovementFriction().floatValue() : 1.0f;
            buffer.getPollutionLevel()[i] = cell.getPollutionLevel() != null ? cell.getPollutionLevel().floatValue() : 0.0f;
            if (buffer.getFossilEnergyFlux() != null) {
                double popVal = cell.getPopulationOr(0);
                // Ether v2: seed somatic metabolic baseline at t0; fossil combustion is computed purely by Law 3
                // (ThermodynamicCapitalKernel) from K_conv, psi_conv, informationBits & Allen relative prices (eliminates LIM-11 t0 flash).
                if (popVal > 0.0 && buffer.getEnergyFoodConsumed()[i] <= 0.0f) {
                    buffer.getEnergyFoodConsumed()[i] = (float) (popVal * buffer.getOrganismProfile().annualBasalMetabolicEnergyGJ());
                }
                if (popVal > 0.0 && buffer.getEnergyFire()[i] <= 0.0f) {
                    buffer.getEnergyFire()[i] = (float) org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(
                            popVal * buffer.getOrganismProfile().powerWattsForRatio(2.15));
                }
                buffer.getFossilEnergyFlux()[i] = 0.0f;
            }
        }
        buffer.captureInitialBiomassNaturalIfUnset();

        if (buildNeighbors) {
            org.ether.society.h3.H3Service h3 = org.ether.society.h3.H3Service.getInstance();
            java.util.concurrent.ConcurrentHashMap<Long, Integer> indexMap = new java.util.concurrent.ConcurrentHashMap<>(cells.size());
            java.util.stream.IntStream.range(0, cells.size()).parallel().forEach(i -> {
                Long h3Idx = cells.get(i).getH3Index();
                if (h3Idx != null) indexMap.put(h3Idx, i);
            });

            java.util.stream.IntStream.range(0, cells.size()).parallel().forEach(i -> {
                Long h3Idx = cells.get(i).getH3Index();
                List<Long> neighbors = h3Idx != null ? h3.getNeighbors(h3Idx) : java.util.Collections.emptyList();
                int[] nbrFlat = buffer.getNeighborIndexes();
                int base = i * 6;
                for (int j = 0; j < 6; j++) {
                    nbrFlat[base + j] = (j < neighbors.size()) ? indexMap.getOrDefault(neighbors.get(j), -1) : -1;
                }
            });
            logger.info("WorldBuffer population complete.");
        }

        buffer.invalidatePartitionIndices();
    }

    /**
     * Synchronizes updated physical observables from a {@link WorldBuffer} back into
     * its corresponding {@link H3Cell} domain objects after DoD kernel execution.
     *
     * @param buffer source contiguous world state buffer
     * @param cells  destination ordered list of H3 hexagonal cells
     */
    public static void syncBufferToCells(WorldBuffer buffer, List<H3Cell> cells) {
        if (buffer == null || cells == null || cells.isEmpty()) return;
        int limit = Math.min(cells.size(), buffer.getCapacity());
        for (int i = 0; i < limit; i++) {
            H3Cell cell = cells.get(i);
            if (cell == null) continue;
            float pop = buffer.getHumanPopulation()[i];
            cell.setPopulation(Math.max(0, Math.round(pop)));
            cell.setHumanPopulation((double) pop);
            cell.setFoodResource((double) buffer.getFoodResource()[i]);
            cell.setWaterResource((double) buffer.getWaterResource()[i]);
            cell.setWoodResource((double) buffer.getWoodResource()[i]);
            cell.setGiniIndex((double) buffer.getGiniIndex()[i]);
            if (buffer.getResourceCapital() != null) cell.setResourceCapital((double) buffer.getResourceCapital()[i]);
            if (buffer.getMetalResource() != null) cell.setResourceMetal((double) buffer.getMetalResource()[i]);
            if (buffer.getClayResource() != null) cell.setResourceClay((double) buffer.getClayResource()[i]);
            if (buffer.getBiomassAgriculture() != null) cell.setBiomassAgriculture((double) buffer.getBiomassAgriculture()[i]);
            if (buffer.getBiomassNatural() != null) cell.setBiomassNatural((double) buffer.getBiomassNatural()[i]);
            if (buffer.getBiomassLivestock() != null) cell.setBiomassLivestock((double) buffer.getBiomassLivestock()[i]);
            if (buffer.getBiomassFish() != null) cell.setBiomassFish((double) buffer.getBiomassFish()[i]);
            if (buffer.getEnergyFire() != null) cell.setEnergyFire((double) buffer.getEnergyFire()[i]);
            if (buffer.getEnergyWind() != null) cell.setEnergyWind((double) buffer.getEnergyWind()[i]);
            if (buffer.getEnergySolar() != null) cell.setEnergySolar((double) buffer.getEnergySolar()[i]);
            if (buffer.getEnergyFoodConsumed() != null) cell.setEnergyFoodConsumed((double) buffer.getEnergyFoodConsumed()[i]);
            if (buffer.getFluxPressure() != null) cell.setMovementFriction((double) buffer.getFluxPressure()[i]);
            if (buffer.getCommercialFluxVolume() != null) cell.setTradeNetwork((double) buffer.getCommercialFluxVolume()[i]);
            if (buffer.getPollutionLevel() != null) cell.setPollutionLevel((double) buffer.getPollutionLevel()[i]);
        }
    }

    /**
     * Initializes the {@link AgentBuffer} based on population density in the {@link WorldBuffer}.
     */
    public static int initializeAgentBuffer(WorldBuffer world, AgentBuffer agents) {
        return initializeAgentBuffer(world, agents, 500);
    }

    /**
     * Initializes the {@link AgentBuffer} with custom target cohort size.
     */
    public static int initializeAgentBuffer(WorldBuffer world, AgentBuffer agents, int targetCohortSize) {
        return initializeAgentBuffer(world, agents, targetCohortSize, 0L);
    }

    /**
     * Initializes the {@link AgentBuffer} from conserved cellular population, agricultural biomass,
     * and built physical capital, seeded deterministically via {@link DeterministicPRNG}.
     *
     * @param world            populated world state buffer
     * @param agents           destination demographic cohort buffer
     * @param targetCohortSize target individual mass per cohort
     * @param seed             deterministic scenario seed
     * @return effective target cohort size applied (equals {@code targetCohortSize} unless OOM-cap safety floor engaged)
     */
    public static int initializeAgentBuffer(WorldBuffer world, AgentBuffer agents, int targetCohortSize, long seed) {
        logger.info("Initializing AgentBuffer from population density (target cohort size: {}, seed: {})...", targetCohortSize, seed);
        int agentIndex = 0;
        int maxCohorts = agents.getCapacity();
        double totalWorldPop = 0.0;
        int populatedCells = 0;
        for (int i = 0; i < world.getCapacity(); i++) {
            float p = world.getHumanPopulation()[i];
            if (p > 0.0f) {
                totalWorldPop += p;
                populatedCells++;
            }
        }
        double effectiveTarget = Math.max(1.0, targetCohortSize);
        if (populatedCells > 0 && maxCohorts > populatedCells) {
            double minTargetForCapacity = Math.ceil(totalWorldPop / (double) (maxCohorts - populatedCells));
            if (minTargetForCapacity > effectiveTarget) {
                logger.warn("OOM/capacity safety floor engaged: raising cohort size from {} to {} hab/cohort to conserve full population ({}) within {} AgentBuffer slots. Increase targetCohortSize in scenario setup to avoid safety clamping.",
                        targetCohortSize, (long) minTargetForCapacity, Math.round(totalWorldPop), maxCohorts);
                effectiveTarget = minTargetForCapacity;
            }
        }

        for (int i = 0; i < world.getCapacity(); i++) {
            float totalCellPop = world.getHumanPopulation()[i];
            if (totalCellPop <= 0 || agentIndex >= maxCohorts) continue;

            int numCohorts = Math.max(1, (int) Math.ceil(totalCellPop / effectiveTarget));
            int remainingSlots = maxCohorts - agentIndex;
            if (numCohorts > remainingSlots) {
                numCohorts = Math.max(1, remainingSlots);
            }
            float cohortMass = totalCellPop / (float) numCohorts;

            float capPerCap = world.getResourceCapital() != null ? (world.getResourceCapital()[i] / Math.max(1.0f, totalCellPop)) : 0.0f;
            float bioAgri = world.getBiomassAgriculture() != null ? world.getBiomassAgriculture()[i] : 0.0f;
            float bioNat = world.getBiomassNatural() != null ? world.getBiomassNatural()[i] : 0.0f;
            double agriShare = bioAgri / (bioAgri + bioNat * 0.01 + 1.0);
            // Smooth C^infty initial crude birth rate transition:
            // Forager ~0.028 -> Neolithic sedentary cereal weaning ~0.038 -> High-capital modern demographic transition ~0.018
            double neolithicWeight = SmoothMath.sigmoid(agriShare, 0.25, 0.10);
            double rawModSig = SmoothMath.sigmoid(capPerCap, 1200.0, 150.0);
            double zeroModSig = SmoothMath.sigmoid(0.0, 1200.0, 150.0);
            double modernTransitionWeight = Math.clamp((rawModSig - zeroModSig) / (1.0 - zeroModSig), 0.0, 1.0);
            float initialAnnualCbr = (float) ((0.028 * (1.0 - neolithicWeight) + 0.038 * neolithicWeight)
                    * (1.0 - 0.52 * modernTransitionWeight));

            for (int c = 0; c < numCohorts && agentIndex < agents.getCapacity(); c++) {
                agents.getHexIds()[agentIndex] = i;
                agents.getH3Indexes()[agentIndex] = world.getH3Indexes()[i];
                agents.getMass()[agentIndex] = cohortMass;
                agents.getEnergy()[agentIndex] = 100.0f;
                agents.getSigmaCost()[agentIndex] = 0.1f;

                long seedH3 = (seed != 0L ? (seed ^ world.getH3Indexes()[i]) : world.getH3Indexes()[i]) + (c * 31L);
                // Coale-Demeny Model West 4-stage Leslie initial age pyramid (pre-modern -> modern smooth transition)
                float f0 = (float) (0.38 - 0.10 * modernTransitionWeight);
                float f1 = (float) (0.43 + 0.02 * modernTransitionWeight);
                float f2 = (float) (0.14 + 0.05 * modernTransitionWeight);
                float f3 = Math.max(0.01f, 1.0f - f0 - f1 - f2);
                agents.getAgeStage0_14()[agentIndex] = f0;
                agents.getAgeStage15_44()[agentIndex] = f1;
                agents.getAgeStage45_64()[agentIndex] = f2;
                agents.getAgeStage65Plus()[agentIndex] = f3;
                // Generational-memory perceived IMR lags sanitation gains by ~1 generation (Caldwell 1976)
                agents.getPerceivedImr()[agentIndex] = (float) (0.28 - 0.12 * modernTransitionWeight);
                float initialAge = 7.5f * f0 + 29.5f * f1 + 54.5f * f2 + 74.0f * f3;
                agents.getAge()[agentIndex] = initialAge;
                if (agents.getBirths() != null) {
                    agents.getBirths()[agentIndex] = cohortMass * initialAnnualCbr;
                }

                int genDims = agents.getGenetics() != null ? agents.getGenetics().length : 4;
                for (int d = 0; d < genDims; d++) {
                    agents.getGenetics()[d][agentIndex] = (float) DeterministicPRNG.nextDouble(seedH3, 200 + d);
                }
                int cultDims = agents.getCulture() != null ? agents.getCulture().length : 4;
                for (int d = 0; d < cultDims; d++) {
                    agents.getCulture()[d][agentIndex] = (float) DeterministicPRNG.nextDouble(seedH3, 300 + d);
                }

                agentIndex++;
            }
        }

        agents.setActiveHighWaterMark(agentIndex);
        logger.info("Initialized {} demographic agent cohort nodes (effective target: {} hab/cohort).", agentIndex, (int) Math.round(effectiveTarget));
        return Math.max(1, (int) Math.round(effectiveTarget));
    }
}
