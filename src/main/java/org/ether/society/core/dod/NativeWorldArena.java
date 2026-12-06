/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/** Zero-copy native off-heap arena managing direct unmanaged segments for {@link WorldBuffer} and {@link AgentBuffer}. */
public class NativeWorldArena implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(NativeWorldArena.class);

        private final Arena arena;
        private final int capacity;
        private final int agentCapacity;
        private final MemorySegment worldStructSeg;
        private final MemorySegment agentStructSeg;

        // World primitive arrays segments
        private final MemorySegment h3IndexesSeg;
        private final MemorySegment neighborIndexesSeg;
        private final MemorySegment elevationSeg;
        private final MemorySegment temperatureSeg;
        private final MemorySegment rainfallSeg;
        private final MemorySegment biomesSeg;
        private final MemorySegment foodResourceSeg;
        private final MemorySegment waterResourceSeg;
        private final MemorySegment woodResourceSeg;
        private final MemorySegment metalResourceSeg;
        private final MemorySegment clayResourceSeg;
        private final MemorySegment humanPopulationSeg;
        private final MemorySegment biomassLivestockSeg;
        private final MemorySegment biomassFishSeg;
        private final MemorySegment biomassAgricultureSeg;
        private final MemorySegment biomassNaturalSeg;
        private final MemorySegment energyWindSeg;
        private final MemorySegment energySolarSeg;
        private final MemorySegment energyFireSeg;
        private final MemorySegment energySlavesSeg;
        private final MemorySegment energyFoodConsumedSeg;
        private final MemorySegment lifespanSeg;
        private final MemorySegment fertilitySeg;
        private final MemorySegment giniIndexSeg;
        /** Non-rival information stock segment (offset 200; Omran/Boserup parity). */
        private final MemorySegment informationBitsSeg;
        private final MemorySegment resourceCapitalSeg;
        private java.lang.ref.WeakReference<WorldBuffer> lastTopologyWorldRef = null;
        private final MemorySegment fluxPressureSeg;
        private final MemorySegment localPriceSeg;
        private final MemorySegment storageSeg;
        private final MemorySegment institutionalComplexitySeg;

        // Extended Geological, Pedological & Logistics Rasters (Point 8)
        private final MemorySegment resourceCoalSeg;
        private final MemorySegment resourceOilSeg;
        private final MemorySegment resourceGasSeg;
        private final MemorySegment resourceUraniumSeg;
        private final MemorySegment freshwaterAquiferSeg;
        private final MemorySegment soilDepthSeg;
        private final MemorySegment soilOrganicCarbonSeg;
        private final MemorySegment commercialFluxVolumeSeg;
        private final MemorySegment organismProfileSeg;
        private final MemorySegment cellAreaKm2Seg;

        // Agent primitive arrays segments
        private final MemorySegment hexIdsSeg;
        private final MemorySegment agentH3Seg;
        private final MemorySegment massSeg;
        private final MemorySegment energySeg;
        private final MemorySegment sigmaCostSeg;
        /** Generational-memory perceived infant mortality rate segment (offset 48, Becker/Caldwell). */
        private final MemorySegment perceivedImrSeg;
        private final MemorySegment ageSeg;
        private final MemorySegment birthsSeg;
        private final MemorySegment deathsSeg;
        private final MemorySegment genCountSeg;
        private final MemorySegment geneticsSeg;
        private final MemorySegment cultureSeg;
        private final MemorySegment ageStage0_14Seg;
        private final MemorySegment ageStage15_44Seg;
        private final MemorySegment ageStage45_64Seg;
        private final MemorySegment ageStage65PlusSeg;
        private final int maxCultureDims = 32;
        private int lastSyncedAgentLimit = 0;

        public NativeWorldArena(int capacity) {
            this(capacity, capacity);
        }

        public NativeWorldArena(int worldCapacity, int agentCapacity) {
            this.capacity = worldCapacity;
            this.agentCapacity = agentCapacity;
            this.arena = Arena.ofShared();

            long cap = worldCapacity;
            this.h3IndexesSeg = arena.allocate(cap * Long.BYTES, 64);
            this.neighborIndexesSeg = arena.allocate(cap * 6 * Integer.BYTES, 64);
            this.biomesSeg = arena.allocate(cap * Byte.BYTES, 64);
            this.organismProfileSeg = arena.allocate(8L * Double.BYTES, 64);
            this.elevationSeg = allocF(cap); this.temperatureSeg = allocF(cap); this.rainfallSeg = allocF(cap);
            this.foodResourceSeg = allocF(cap); this.waterResourceSeg = allocF(cap); this.woodResourceSeg = allocF(cap);
            this.metalResourceSeg = allocF(cap); this.clayResourceSeg = allocF(cap); this.humanPopulationSeg = allocF(cap);
            this.biomassLivestockSeg = allocF(cap); this.biomassFishSeg = allocF(cap); this.biomassAgricultureSeg = allocF(cap);
            this.biomassNaturalSeg = allocF(cap); this.energyWindSeg = allocF(cap); this.energySolarSeg = allocF(cap);
            this.energyFireSeg = allocF(cap); this.energySlavesSeg = allocF(cap); this.energyFoodConsumedSeg = allocF(cap);
            this.lifespanSeg = allocF(cap); this.fertilitySeg = allocF(cap); this.giniIndexSeg = allocF(cap);
            this.informationBitsSeg = allocF(cap); this.resourceCapitalSeg = allocF(cap); this.fluxPressureSeg = allocF(cap);
            this.localPriceSeg = allocF(cap); this.storageSeg = allocF(cap); this.institutionalComplexitySeg = allocF(cap);
            this.resourceCoalSeg = allocF(cap); this.resourceOilSeg = allocF(cap); this.resourceGasSeg = allocF(cap);
            this.resourceUraniumSeg = allocF(cap); this.freshwaterAquiferSeg = allocF(cap); this.soilDepthSeg = allocF(cap);
            this.soilOrganicCarbonSeg = allocF(cap); this.commercialFluxVolumeSeg = allocF(cap); this.cellAreaKm2Seg = allocF(cap);

            // Populate WorldBufferRaw struct in native memory (328 bytes)
            this.worldStructSeg = arena.allocate(328, 8);
            worldStructSeg.set(ValueLayout.JAVA_LONG, 0, cap);
            MemorySegment[] worldPtrs = {
                h3IndexesSeg, neighborIndexesSeg, elevationSeg, temperatureSeg, rainfallSeg, biomesSeg,
                foodResourceSeg, waterResourceSeg, woodResourceSeg, metalResourceSeg, clayResourceSeg, humanPopulationSeg,
                biomassLivestockSeg, biomassFishSeg, biomassAgricultureSeg, biomassNaturalSeg,
                energyWindSeg, energySolarSeg, energyFireSeg, energySlavesSeg, energyFoodConsumedSeg,
                lifespanSeg, fertilitySeg, giniIndexSeg, informationBitsSeg, resourceCapitalSeg,
                fluxPressureSeg, localPriceSeg, storageSeg, institutionalComplexitySeg,
                resourceCoalSeg, resourceOilSeg, resourceGasSeg, resourceUraniumSeg,
                freshwaterAquiferSeg, soilDepthSeg, soilOrganicCarbonSeg, commercialFluxVolumeSeg,
                organismProfileSeg, cellAreaKm2Seg
            };
            for (int k = 0; k < worldPtrs.length; k++) {
                worldStructSeg.set(ValueLayout.ADDRESS, 8L + (long) k * 8L, worldPtrs[k]);
            }

            // Initialize organism profile segment with canonical Homo sapiens baseline
            syncOrganismProfile(org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS);

            // Agent Buffer allocation
            long aCap = agentCapacity;
            this.hexIdsSeg = arena.allocate(aCap * Integer.BYTES, 64);
            this.agentH3Seg = arena.allocate(aCap * Long.BYTES, 64);
            this.massSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.energySeg = arena.allocate(aCap * Float.BYTES, 64);
            this.sigmaCostSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.perceivedImrSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.ageSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.birthsSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.deathsSeg = arena.allocate(aCap * Float.BYTES, 64);
            this.genCountSeg = arena.allocate(aCap * Integer.BYTES, 64);
            this.geneticsSeg = arena.allocate(aCap * 4 * Float.BYTES, 64);
            this.cultureSeg = arena.allocate(aCap * maxCultureDims * Float.BYTES, 64);
            this.ageStage0_14Seg = arena.allocate(aCap * Float.BYTES, 64);
            this.ageStage15_44Seg = arena.allocate(aCap * Float.BYTES, 64);
            this.ageStage45_64Seg = arena.allocate(aCap * Float.BYTES, 64);
            this.ageStage65PlusSeg = arena.allocate(aCap * Float.BYTES, 64);

            // Populate AgentBufferRaw struct in native memory (144 bytes, strictly aligned to buffers.rs)
            this.agentStructSeg = arena.allocate(144, 8);
            agentStructSeg.set(ValueLayout.JAVA_LONG, 0, aCap);
            agentStructSeg.set(ValueLayout.ADDRESS, 8, hexIdsSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 16, agentH3Seg);
            agentStructSeg.set(ValueLayout.ADDRESS, 24, massSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 32, energySeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 40, sigmaCostSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 48, perceivedImrSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 56, ageSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 64, birthsSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 72, deathsSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 80, genCountSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 88, geneticsSeg);
            agentStructSeg.set(ValueLayout.ADDRESS, 96, cultureSeg);
            agentStructSeg.set(ValueLayout.JAVA_LONG, 104, 9L);
            agentStructSeg.set(ValueLayout.ADDRESS, 112, ageStage0_14Seg);
            agentStructSeg.set(ValueLayout.ADDRESS, 120, ageStage15_44Seg);
            agentStructSeg.set(ValueLayout.ADDRESS, 128, ageStage45_64Seg);
            agentStructSeg.set(ValueLayout.ADDRESS, 136, ageStage65PlusSeg);
        }

        private void syncOrganismProfile(org.ether.society.model.OrganismBiophysicalProfile profile) {
            org.ether.society.model.OrganismBiophysicalProfile p = profile != null
                    ? profile
                    : org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS;
            double lifespanScale = p.referenceLifespanYears()
                    / org.ether.society.model.OrganismBiophysicalProfile.HOMO_SAPIENS.referenceLifespanYears();
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 0, p.basalMetabolicPowerWatts());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 8, p.annualBasalMetabolicEnergyGJ());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 16, p.minPrimiparityAgeYears());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 24, p.gestationBroodEnergyGJ());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 32, lifespanScale);
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 40, p.adultBodyMassKg());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 48, p.basalInformationBitsPerIndividual());
            organismProfileSeg.set(ValueLayout.JAVA_DOUBLE, 56, p.meanKinRelatedness());
        }

        private MemorySegment allocF(long count) { return arena.allocate(count * Float.BYTES, 64); }

        public void invalidateTopologyCache() { this.lastTopologyWorldRef = null; }
        private static void copyIn(float[] src, MemorySegment dst, int count) { if (src != null) MemorySegment.copy(src, 0, dst, ValueLayout.JAVA_FLOAT, 0, Math.min(count, src.length)); }
        private static void copyOut(MemorySegment src, float[] dst, int count) { if (dst != null) MemorySegment.copy(src, ValueLayout.JAVA_FLOAT, 0, dst, 0, Math.min(count, dst.length)); }

        /**
         * Fast bulk copy from Java {@link WorldBuffer} and {@link AgentBuffer} arrays into native memory.
         * Caches immutable topology arrays per {@link WorldBuffer} identity and skips unread rasters.
         */
        public void syncFromJavaBuffers(WorldBuffer wb, AgentBuffer ab) {
            syncOrganismProfile(wb.getOrganismProfile());
            int count = Math.min(capacity, wb.getCapacity());
            if (lastTopologyWorldRef == null || lastTopologyWorldRef.get() != wb) {
                if (wb.getH3Indexes() != null) MemorySegment.copy(wb.getH3Indexes(), 0, h3IndexesSeg, ValueLayout.JAVA_LONG, 0, count);
                copyIn(wb.getCellAreaKm2Array(), cellAreaKm2Seg, count);
                int[] nbrs = wb.getNeighborIndexes();
                if (nbrs != null) {
                    MemorySegment.copy(nbrs, 0, neighborIndexesSeg, ValueLayout.JAVA_INT, 0, Math.min(capacity * 6, nbrs.length));
                }
                hexIdsSeg.fill((byte) -1);
                lastSyncedAgentLimit = 0;
                lastTopologyWorldRef = new java.lang.ref.WeakReference<>(wb);
            }
            copyIn(wb.getElevation(), elevationSeg, count);
            if (wb.getBiomes() != null) MemorySegment.copy(wb.getBiomes(), 0, biomesSeg, ValueLayout.JAVA_BYTE, 0, count);
            copyIn(wb.getTemperature(), temperatureSeg, count);
            copyIn(wb.getRainfall(), rainfallSeg, count);
            copyIn(wb.getFoodResource(), foodResourceSeg, count);
            copyIn(wb.getWaterResource(), waterResourceSeg, count);
            copyIn(wb.getWoodResource(), woodResourceSeg, count);
            copyIn(wb.getHumanPopulation(), humanPopulationSeg, count);
            copyIn(wb.getBiomassLivestock(), biomassLivestockSeg, count);
            copyIn(wb.getBiomassNatural(), biomassNaturalSeg, count);
            copyIn(wb.getBiomassAgriculture(), biomassAgricultureSeg, count);
            copyIn(wb.getBiomassFish(), biomassFishSeg, count);
            copyIn(wb.getResourceCapital(), resourceCapitalSeg, count);
            copyIn(wb.getLifespan(), lifespanSeg, count);
            copyIn(wb.getInstitutionalComplexity(), institutionalComplexitySeg, count);
            copyIn(wb.getLocalPrice(), localPriceSeg, count);
            copyIn(wb.getEnergyFoodConsumed(), energyFoodConsumedSeg, count);
            copyIn(wb.getEnergyWind(), energyWindSeg, count);
            copyIn(wb.getEnergySolar(), energySolarSeg, count);
            copyIn(wb.getEnergyFire(), energyFireSeg, count);
            copyIn(wb.getMetalResource(), metalResourceSeg, count);
            copyIn(wb.getClayResource(), clayResourceSeg, count);
            copyIn(wb.getGiniIndex(), giniIndexSeg, count);
            copyIn(wb.getInformationBits(), informationBitsSeg, count);
            copyIn(wb.getResourceCoal(), resourceCoalSeg, count);
            copyIn(wb.getResourceOil(), resourceOilSeg, count);
            copyIn(wb.getResourceGas(), resourceGasSeg, count);
            copyIn(wb.getCommercialFluxVolume(), commercialFluxVolumeSeg, count);

            if (ab != null) {
                int aCount = Math.min(agentCapacity, ab.getActiveSlotLimit());
                if (ab.getHexIds() != null) {
                    MemorySegment.copy(ab.getHexIds(), 0, hexIdsSeg, ValueLayout.JAVA_INT, 0, aCount);
                    if (aCount < lastSyncedAgentLimit) {
                        long off = (long) aCount * Integer.BYTES;
                        long len = (long) (lastSyncedAgentLimit - aCount) * Integer.BYTES;
                        hexIdsSeg.asSlice(off, len).fill((byte) -1);
                    }
                    lastSyncedAgentLimit = aCount;
                }
                if (ab.getH3Indexes() != null) MemorySegment.copy(ab.getH3Indexes(), 0, agentH3Seg, ValueLayout.JAVA_LONG, 0, aCount);
                copyIn(ab.getMass(), massSeg, aCount);
                copyIn(ab.getEnergy(), energySeg, aCount);
                copyIn(ab.getSigmaCost(), sigmaCostSeg, aCount);
                copyIn(ab.getPerceivedImr(), perceivedImrSeg, aCount);
                copyIn(ab.getAge(), ageSeg, aCount);
                copyIn(ab.getBirths(), birthsSeg, aCount);
                copyIn(ab.getDeaths(), deathsSeg, aCount);
                if (ab.getGenerationCount() != null) MemorySegment.copy(ab.getGenerationCount(), 0, genCountSeg, ValueLayout.JAVA_INT, 0, aCount);
                copyIn(ab.getAgeStage0_14(), ageStage0_14Seg, aCount);
                copyIn(ab.getAgeStage15_44(), ageStage15_44Seg, aCount);
                copyIn(ab.getAgeStage45_64(), ageStage45_64Seg, aCount);
                copyIn(ab.getAgeStage65Plus(), ageStage65PlusSeg, aCount);
                float[][] gen = ab.getGenetics();
                if (gen != null) {
                    for (int d = 0; d < Math.min(4, gen.length); d++) {
                        if (gen[d] != null) MemorySegment.copy(gen[d], 0, geneticsSeg, ValueLayout.JAVA_FLOAT, (long) d * agentCapacity * Float.BYTES, Math.min(aCount, gen[d].length));
                    }
                }
                float[][] cul = ab.getCulture();
                if (cul != null) {
                    int cDims = Math.min(maxCultureDims, cul.length);
                    agentStructSeg.set(ValueLayout.JAVA_LONG, 104, (long) cDims);
                    for (int d = 0; d < cDims; d++) {
                        if (cul[d] != null) MemorySegment.copy(cul[d], 0, cultureSeg, ValueLayout.JAVA_FLOAT, (long) d * agentCapacity * Float.BYTES, Math.min(aCount, cul[d].length));
                    }
                }
            }
        }

        /**
         * Fast bulk copy from native memory back into Java arrays.
         */
        public void syncToJavaBuffers(WorldBuffer wb, AgentBuffer ab) {
            int count = Math.min(capacity, wb.getCapacity());
            copyOut(foodResourceSeg, wb.getFoodResource(), count);
            copyOut(woodResourceSeg, wb.getWoodResource(), count);
            copyOut(metalResourceSeg, wb.getMetalResource(), count);
            copyOut(clayResourceSeg, wb.getClayResource(), count);
            copyOut(resourceCoalSeg, wb.getResourceCoal(), count);
            copyOut(resourceOilSeg, wb.getResourceOil(), count);
            copyOut(resourceGasSeg, wb.getResourceGas(), count);
            copyOut(humanPopulationSeg, wb.getHumanPopulation(), count);
            copyOut(biomassLivestockSeg, wb.getBiomassLivestock(), count);
            copyOut(biomassNaturalSeg, wb.getBiomassNatural(), count);
            copyOut(biomassAgricultureSeg, wb.getBiomassAgriculture(), count);
            copyOut(resourceCapitalSeg, wb.getResourceCapital(), count);
            copyOut(institutionalComplexitySeg, wb.getInstitutionalComplexity(), count);
            copyOut(localPriceSeg, wb.getLocalPrice(), count);
            copyOut(energyFoodConsumedSeg, wb.getEnergyFoodConsumed(), count);
            copyOut(commercialFluxVolumeSeg, wb.getCommercialFluxVolume(), count);
            copyOut(giniIndexSeg, wb.getGiniIndex(), count);
            copyOut(lifespanSeg, wb.getLifespan(), count);

            if (ab != null) {
                int prevLimit = Math.min(agentCapacity, ab.getActiveSlotLimit());
                int aCount = prevLimit;
                int[] hexIds = ab.getHexIds();
                if (hexIds != null) {
                    int scanLimit = Math.min(Math.min(agentCapacity, hexIds.length), Math.max(1024, prevLimit * 2 + 64));
                    MemorySegment.copy(hexIdsSeg, ValueLayout.JAVA_INT, 0, hexIds, 0, scanLimit);
                    int newHwm = 0;
                    for (int idx = scanLimit - 1; idx >= 0; idx--) {
                        if (hexIds[idx] != -1) {
                            newHwm = idx + 1;
                            break;
                        }
                    }
                    ab.setActiveHighWaterMark(newHwm);
                    aCount = newHwm;
                    lastSyncedAgentLimit = newHwm;
                }
                if (ab.getH3Indexes() != null) MemorySegment.copy(agentH3Seg, ValueLayout.JAVA_LONG, 0, ab.getH3Indexes(), 0, aCount);
                copyOut(massSeg, ab.getMass(), aCount);
                copyOut(energySeg, ab.getEnergy(), aCount);
                copyOut(sigmaCostSeg, ab.getSigmaCost(), aCount);
                copyOut(perceivedImrSeg, ab.getPerceivedImr(), aCount);
                copyOut(ageSeg, ab.getAge(), aCount);
                copyOut(birthsSeg, ab.getBirths(), aCount);
                copyOut(deathsSeg, ab.getDeaths(), aCount);
                if (ab.getGenerationCount() != null) MemorySegment.copy(genCountSeg, ValueLayout.JAVA_INT, 0, ab.getGenerationCount(), 0, aCount);
                copyOut(ageStage0_14Seg, ab.getAgeStage0_14(), aCount);
                copyOut(ageStage15_44Seg, ab.getAgeStage15_44(), aCount);
                copyOut(ageStage45_64Seg, ab.getAgeStage45_64(), aCount);
                copyOut(ageStage65PlusSeg, ab.getAgeStage65Plus(), aCount);
                float[][] gen = ab.getGenetics();
                if (gen != null) {
                    for (int d = 0; d < Math.min(4, gen.length); d++) {
                        if (gen[d] != null) MemorySegment.copy(geneticsSeg, ValueLayout.JAVA_FLOAT, (long) d * agentCapacity * Float.BYTES, gen[d], 0, Math.min(aCount, gen[d].length));
                    }
                }
                float[][] cul = ab.getCulture();
                if (cul != null) {
                    int cDims = Math.min(maxCultureDims, cul.length);
                    for (int d = 0; d < cDims; d++) {
                        if (cul[d] != null) MemorySegment.copy(cultureSeg, ValueLayout.JAVA_FLOAT, (long) d * agentCapacity * Float.BYTES, cul[d], 0, Math.min(aCount, cul[d].length));
                    }
                }
            }
        }

        /**
         * Executes the entire Phase 1 kernel sequence in a single native FFM downcall.
         */
        public void tickPhase1(float dtYears, float dtSeconds, float targetCohortSize, long demogSeed,
                               float diffusionRate, float forcingRate, float mutationRate,
                               long cultureSeed, long tickCounter) {
            if (NativeRustBridge.phase1TickHandle != null) {
                try {
                    NativeRustBridge.phase1TickHandle.invokeExact(
                            worldStructSeg, agentStructSeg, dtYears, dtSeconds, targetCohortSize,
                            demogSeed, diffusionRate, forcingRate, mutationRate, cultureSeed, tickCounter);
                    return;
                } catch (Throwable t) {
                    throw new RuntimeException("Failed native Phase 1 tick", t);
                }
            }
            tickEnvironmental(dtYears);
            tickDemographic(targetCohortSize, dtYears, demogSeed);
            tickUrban(dtYears);
            tickFlux(dtSeconds);
            tickCulture(dtYears, diffusionRate, forcingRate, mutationRate, cultureSeed, tickCounter);
        }

        /**
         * Executes environmental photosynthesis and biomass tick via native Rust library.
         */
        public void tickEnvironmental(float dtYears) {
            if (NativeRustBridge.envTickHandle == null) return;
            try {
                NativeRustBridge.envTickHandle.invokeExact(worldStructSeg, dtYears);
            } catch (Throwable t) {
                throw new RuntimeException("Failed native environmental tick", t);
            }
        }

        /**
         * Executes urban agglomeration and institutional entropy tick via native Rust library.
         */
        public void tickUrban(float dtYears) {
            if (NativeRustBridge.urbanTickHandle == null) return;
            try {
                NativeRustBridge.urbanTickHandle.invokeExact(worldStructSeg, dtYears);
            } catch (Throwable t) {
                throw new RuntimeException("Failed native urban tick", t);
            }
        }

        /**
         * Executes finite-volume flux trade diffusion tick via native Rust library.
         */
        public void tickFlux(float dtSeconds) {
            if (NativeRustBridge.fluxTickHandle == null) return;
            try {
                NativeRustBridge.fluxTickHandle.invokeExact(worldStructSeg, dtSeconds);
            } catch (Throwable t) {
                throw new RuntimeException("Failed native flux tick", t);
            }
        }

        /**
         * Executes demographic metabolic cohorts tick via native Rust library.
         */
        public void tickDemographic(float targetCohortSize, float dtYears) {
            tickDemographic(targetCohortSize, dtYears, 42L);
        }

        /**
         * Executes demographic metabolic cohorts tick with explicit scenario seed via native Rust library.
         */
        public void tickDemographic(float targetCohortSize, float dtYears, long seed) {
            if (NativeRustBridge.demogTickFullHandle != null) {
                try {
                    NativeRustBridge.demogTickFullHandle.invokeExact(worldStructSeg, agentStructSeg, targetCohortSize, dtYears, seed);
                    return;
                } catch (Throwable t) {
                    throw new RuntimeException("Failed native full demographic tick", t);
                }
            }
            if (NativeRustBridge.demogTickHandle == null) return;
            try {
                NativeRustBridge.demogTickHandle.invokeExact(worldStructSeg, agentStructSeg, targetCohortSize, dtYears);
            } catch (Throwable t) {
                throw new RuntimeException("Failed native demographic tick", t);
            }
        }

        /**
         * Executes cultural Langevin SDE tensor drift tick via native Rust library.
         */
        public void tickCulture(float dtYears, float diffusionRate, float forcingRate) {
            if (NativeRustBridge.cultureTickHandle == null) return;
            try {
                NativeRustBridge.cultureTickHandle.invokeExact(worldStructSeg, agentStructSeg, dtYears, diffusionRate, forcingRate);
            } catch (Throwable t) {
                throw new RuntimeException("Failed native culture tick", t);
            }
        }

        /**
         * Executes cultural Langevin SDE tensor drift tick with explicit stochastic Wiener drift via native Rust library.
         */
        public void tickCulture(float dtYears, float diffusionRate, float forcingRate, float mutationRate, long seed, long tickCounter) {
            if (NativeRustBridge.cultureTickFullHandle != null) {
                try {
                    NativeRustBridge.cultureTickFullHandle.invokeExact(worldStructSeg, agentStructSeg, dtYears, diffusionRate, forcingRate, mutationRate, seed, tickCounter);
                    return;
                } catch (Throwable t) {
                    throw new RuntimeException("Failed native full culture tick", t);
                }
            }
            logger.warn("NativeRustBridge.cultureTickFullHandle is null! Falling back to 5-param culture tick");
            tickCulture(dtYears, diffusionRate, forcingRate);
        }

        /**
         * Executes the complete unified 5-kernel Phase 1 simulation cycle in native Rust with 0 GC overhead.
         */
        public void stepUnifiedCycle(float dtDays) {
            stepUnifiedCycle(dtDays, 42L, 1L);
        }

        /**
         * Executes the complete unified 5-kernel Phase 1 simulation cycle in native Rust with explicit scenario seed.
         */
        public void stepUnifiedCycle(float dtDays, long seed, long tickCounter) {
            float dtYears = (float) org.ether.society.model.PhysicalUnitsHelper.daysToYears(dtDays);
            float dtSeconds = (float) (dtDays * org.ether.society.model.PhysicalConstants.SECONDS_PER_DAY);
            tickPhase1(dtYears, dtSeconds, 150.0f, seed, 0.08f, 0.05f, 0.015f, seed, tickCounter);
        }

        /** Returns the C-ABI WorldBufferRaw MemorySegment for package-internal FFI bridges. */
        MemorySegment getWorldStructSegment() {
            return worldStructSeg;
        }

        @Override
        public void close() {
            arena.close();
        }
    }
