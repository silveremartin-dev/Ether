/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.model.OrganismBiophysicalProfile;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/**
 * Reusable Off-Heap Panama FFM Arena dedicated to Stratum 2 Collective Law Operators
 * ({@code ether_stratum2_operators_tick}).
 *
 * <p>Eliminates per-tick off-heap allocation overhead and copies only the subset of
 * {@link WorldBuffer} tensors actually read or written by {@code operators.rs}, while caching
 * static topology arrays ({@code neighborIndexes}, {@code elevation}, {@code cellAreaKm2})
 * across ticks for the same {@link WorldBuffer} instance.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
final class Stratum2NativeArena {

    private static final int WORLD_STRUCT_BYTES = 328;
    private static final int ORGANISM_STRUCT_BYTES = 40;
    private static final int STRATUM2_STRUCT_BYTES = 72;

    private final Arena arena;
    private final int capacity;
    private final MemorySegment worldStruct;
    private final MemorySegment organismStruct;
    private final MemorySegment s2Struct;

    // Static topology segments (cached per WorldBuffer identity)
    private final MemorySegment neighborSeg;
    private final MemorySegment elevSeg;
    private final MemorySegment areaSeg;
    private int lastTopologyIdentityHash = 0;

    // Dynamic Stratum 2 read/write segments
    private final MemorySegment tempSeg;
    private final MemorySegment rainSeg;
    private final MemorySegment waterSeg;
    private final MemorySegment woodSeg;
    private final MemorySegment metalSeg;
    private final MemorySegment popSeg;
    private final MemorySegment bioAgrSeg;
    private final MemorySegment bioNatSeg;
    private final MemorySegment windSeg;
    private final MemorySegment solarSeg;
    private final MemorySegment fireSeg;
    private final MemorySegment giniSeg;
    private final MemorySegment capSeg;
    private final MemorySegment instSeg;
    private final MemorySegment coalSeg;
    private final MemorySegment oilSeg;
    private final MemorySegment gasSeg;
    private final MemorySegment commSeg;
    private final MemorySegment infoSeg;
    private final MemorySegment metalFluxSeg;
    private final MemorySegment polSeg;

    Stratum2NativeArena(int capacity) {
        this.capacity = capacity;
        this.arena = Arena.ofShared();
        this.worldStruct = arena.allocate(WORLD_STRUCT_BYTES, 8);
        this.worldStruct.fill((byte) 0);
        this.organismStruct = arena.allocate(ORGANISM_STRUCT_BYTES, 8);
        this.s2Struct = arena.allocate(STRATUM2_STRUCT_BYTES, 8);

        this.neighborSeg = arena.allocate(ValueLayout.JAVA_INT, (long) capacity * 6L);
        this.elevSeg = allocFloats(capacity);
        this.areaSeg = allocFloats(capacity);
        this.tempSeg = allocFloats(capacity);
        this.rainSeg = allocFloats(capacity);
        this.waterSeg = allocFloats(capacity);
        this.woodSeg = allocFloats(capacity);
        this.metalSeg = allocFloats(capacity);
        this.popSeg = allocFloats(capacity);
        this.bioAgrSeg = allocFloats(capacity);
        this.bioNatSeg = allocFloats(capacity);
        this.windSeg = allocFloats(capacity);
        this.solarSeg = allocFloats(capacity);
        this.fireSeg = allocFloats(capacity);
        this.giniSeg = allocFloats(capacity);
        this.capSeg = allocFloats(capacity);
        this.instSeg = allocFloats(capacity);
        this.coalSeg = allocFloats(capacity);
        this.oilSeg = allocFloats(capacity);
        this.gasSeg = allocFloats(capacity);
        this.commSeg = allocFloats(capacity);
        this.infoSeg = allocFloats(capacity);
        this.metalFluxSeg = allocFloats(capacity);
        this.polSeg = allocFloats(capacity);

        // Bind exact WorldBufferRaw C-ABI offsets (matching buffers.rs)
        worldStruct.set(ValueLayout.JAVA_LONG, 0, capacity);
        worldStruct.set(ValueLayout.ADDRESS, 16, neighborSeg);
        worldStruct.set(ValueLayout.ADDRESS, 24, elevSeg);
        worldStruct.set(ValueLayout.ADDRESS, 32, tempSeg);
        worldStruct.set(ValueLayout.ADDRESS, 40, rainSeg);
        worldStruct.set(ValueLayout.ADDRESS, 64, waterSeg);
        worldStruct.set(ValueLayout.ADDRESS, 72, woodSeg);
        worldStruct.set(ValueLayout.ADDRESS, 80, metalSeg);
        worldStruct.set(ValueLayout.ADDRESS, 96, popSeg);
        worldStruct.set(ValueLayout.ADDRESS, 120, bioAgrSeg);
        worldStruct.set(ValueLayout.ADDRESS, 128, bioNatSeg);
        worldStruct.set(ValueLayout.ADDRESS, 136, windSeg);
        worldStruct.set(ValueLayout.ADDRESS, 144, solarSeg);
        worldStruct.set(ValueLayout.ADDRESS, 152, fireSeg);
        worldStruct.set(ValueLayout.ADDRESS, 192, giniSeg);
        worldStruct.set(ValueLayout.ADDRESS, 208, capSeg);
        worldStruct.set(ValueLayout.ADDRESS, 240, instSeg);
        worldStruct.set(ValueLayout.ADDRESS, 248, coalSeg);
        worldStruct.set(ValueLayout.ADDRESS, 256, oilSeg);
        worldStruct.set(ValueLayout.ADDRESS, 264, gasSeg);
        worldStruct.set(ValueLayout.ADDRESS, 304, commSeg);
        worldStruct.set(ValueLayout.ADDRESS, 312, organismStruct);
        worldStruct.set(ValueLayout.ADDRESS, 320, areaSeg);

        // Bind Stratum2BuffersRaw C-ABI pointers
        s2Struct.set(ValueLayout.ADDRESS, 0, infoSeg);
        s2Struct.set(ValueLayout.ADDRESS, 8, metalFluxSeg);
        s2Struct.set(ValueLayout.ADDRESS, 16, polSeg);
    }

    int getCapacity() {
        return capacity;
    }

    synchronized void execute(WorldBuffer wb, int enableMask, float dtYears) throws Throwable {
        int idHash = System.identityHashCode(wb);
        if (idHash != lastTopologyIdentityHash) {
            uploadStaticTopology(wb);
            lastTopologyIdentityHash = idHash;
        }
        uploadDynamicFields(wb);

        OrganismBiophysicalProfile organism = wb.getOrganismProfile();
        double basalW = organism.basalMetabolicPowerWatts();
        organismStruct.set(ValueLayout.JAVA_DOUBLE, 0, basalW);
        organismStruct.set(ValueLayout.JAVA_DOUBLE, 8, org.ether.society.model.PhysicalUnitsHelper.wattsToGjPerYear(basalW));
        organismStruct.set(ValueLayout.JAVA_DOUBLE, 16, organism.referencePrimiparityYears());
        organismStruct.set(ValueLayout.JAVA_DOUBLE, 24, 0.35 * organism.broodMetabolicMultiple());
        organismStruct.set(ValueLayout.JAVA_DOUBLE, 32, organism.referenceLifespanYears() / 75.0);

        s2Struct.set(ValueLayout.JAVA_DOUBLE, 24, organism.adultBodyMassKg());
        s2Struct.set(ValueLayout.JAVA_DOUBLE, 32, organism.basalInformationBitsPerIndividual());
        s2Struct.set(ValueLayout.JAVA_DOUBLE, 40, organism.culturalCopyFidelity());
        s2Struct.set(ValueLayout.JAVA_DOUBLE, 48, organism.meanKinRelatedness());
        s2Struct.set(ValueLayout.JAVA_DOUBLE, 56, organism.basalLocomotionSpeedKmPerDay());
        s2Struct.set(ValueLayout.JAVA_INT, 64, enableMask);

        NativeRustBridge.stratum2TickHandle.invokeExact(worldStruct, s2Struct, dtYears);
        downloadMutatedFields(wb);
    }

    void close() {
        arena.close();
    }

    private MemorySegment allocFloats(int n) {
        return arena.allocate(ValueLayout.JAVA_FLOAT, n);
    }

    private void uploadStaticTopology(WorldBuffer wb) {
        copyIn(wb.getElevation(), elevSeg);
        copyIn(wb.getCellAreaKm2Array(), areaSeg);
        int[][] nbs = wb.getNeighborIndexes();
        int[] flat = new int[capacity * 6];
        java.util.Arrays.fill(flat, -1);
        if (nbs != null) {
            int limit = Math.min(capacity, nbs.length);
            for (int i = 0; i < limit; i++) {
                int[] row = nbs[i];
                if (row != null) {
                    int rLen = Math.min(6, row.length);
                    System.arraycopy(row, 0, flat, i * 6, rLen);
                }
            }
        }
        MemorySegment.copy(flat, 0, neighborSeg, ValueLayout.JAVA_INT, 0, flat.length);
    }

    private void uploadDynamicFields(WorldBuffer wb) {
        copyIn(wb.getTemperature(), tempSeg);
        copyIn(wb.getRainfall(), rainSeg);
        copyIn(wb.getWaterResource(), waterSeg);
        copyIn(wb.getWoodResource(), woodSeg);
        copyIn(wb.getMetalResource(), metalSeg);
        copyIn(wb.getHumanPopulation(), popSeg);
        copyIn(wb.getBiomassAgriculture(), bioAgrSeg);
        copyIn(wb.getBiomassNatural(), bioNatSeg);
        copyIn(wb.getEnergyWind(), windSeg);
        copyIn(wb.getEnergySolar(), solarSeg);
        copyIn(wb.getEnergyFire(), fireSeg);
        copyIn(wb.getGiniIndex(), giniSeg);
        copyIn(wb.getResourceCapital(), capSeg);
        copyIn(wb.getInstitutionalComplexity(), instSeg);
        copyIn(wb.getResourceCoal(), coalSeg);
        copyIn(wb.getResourceOil(), oilSeg);
        copyIn(wb.getResourceGas(), gasSeg);
        copyIn(wb.getCommercialFluxVolume(), commSeg);
        copyIn(wb.getInformationBits(), infoSeg);
        copyIn(wb.getMetalExtractionFlux(), metalFluxSeg);
        copyIn(wb.getPollutionLevel(), polSeg);
    }

    private void downloadMutatedFields(WorldBuffer wb) {
        copyOut(infoSeg, wb.getInformationBits());
        copyOut(capSeg, wb.getResourceCapital());
        copyOut(metalFluxSeg, wb.getMetalExtractionFlux());
        copyOut(giniSeg, wb.getGiniIndex());
        copyOut(commSeg, wb.getCommercialFluxVolume());
        copyOut(bioNatSeg, wb.getBiomassNatural());
        copyOut(bioAgrSeg, wb.getBiomassAgriculture());
        copyOut(polSeg, wb.getPollutionLevel());
        copyOut(waterSeg, wb.getWaterResource());
        copyOut(popSeg, wb.getHumanPopulation());
    }

    private void copyIn(float[] src, MemorySegment dst) {
        if (src != null) {
            MemorySegment.copy(src, 0, dst, ValueLayout.JAVA_FLOAT, 0, Math.min(capacity, src.length));
        }
    }

    private void copyOut(MemorySegment src, float[] dst) {
        if (dst != null) {
            MemorySegment.copy(src, ValueLayout.JAVA_FLOAT, 0, dst, 0, Math.min(capacity, dst.length));
        }
    }
}
