/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.engines.tier1.AlbedoClimateEngine;
import org.ether.society.engines.tier1.ThermohalineStommelAMOCEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.WeakReference;

/**
 * Stateless Project Panama FFM dispatcher for parallel Rust Tier 1 whole-buffer biophysical engines
 * ({@code native/ether-core-native/src/tier1_batch.rs}).
 *
 * <p>Executes enabled whole-buffer Tier 1 engines in a single native downcall using Rayon parallelism:
 * bit 0 = {@code MaximumEntropyProductionEngine}, bit 1 = {@code ManningStricklerHydrodynamicsEngine},
 * bit 2 = {@code StreamPowerErosionEngine}, bit 3 = {@code ThermohalineStommelAMOCEngine},
 * bit 4 = {@code AlbedoClimateEngine}. Static spatial topology ({@code h3}, {@code biomes},
 * {@code cellAreaKm2}, {@code latitudes}, {@code longitudes}) is uploaded once per {@link WorldBuffer}.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class NativeTier1BatchDispatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(NativeTier1BatchDispatcher.class);

    public static final int BIT_MEP = 1;
    public static final int BIT_MANNING = 2;
    public static final int BIT_STREAM_POWER = 4;
    public static final int BIT_AMOC = 8;
    public static final int BIT_ALBEDO = 16;

    private static final ThreadLocal<Tier1AuxArena> THREAD_TIER1_ARENA = new ThreadLocal<>();

    private NativeTier1BatchDispatcher() {
        // Pure static FFM dispatcher
    }

    /**
     * Maps a canonical Tier 1 engine ID to its native Rust batch bitmask, or {@code 0} if JVM-only.
     *
     * @param engineId canonical simulation engine identifier
     * @return single-bit mask in {@code {1, 2, 4, 8, 16}}, or {@code 0}
     */
    public static int nativeBitForEngineId(String engineId) {
        if (engineId == null) return 0;
        return switch (engineId) {
            case "ManningStricklerHydrodynamicsEngine" -> BIT_MANNING;
            case "StreamPowerErosionEngine" -> BIT_STREAM_POWER;
            // MaximumEntropyProductionEngine (baselineRainCache), ThermohalineStommelAMOCEngine,
            // and AlbedoClimateEngine run on the unified Java climate/hydrology integrators to
            // guarantee 100% single-writer Java-Rust parity (no Saharan desert flooding in Rust).
            default -> 0;
        };
    }

    /**
     * Executes all enabled native Tier 1 whole-buffer biophysical engines in parallel Rust.
     *
     * @param wb         contiguous world buffer to update in-place
     * @param enableMask 5-bit engine enablement mask
     * @param dtYears    elapsed time step in Julian years
     * @return {@code true} if executed natively in Rust; {@code false} to fall back to JVM
     */
    public static boolean executeTier1Batch(WorldBuffer wb, int enableMask, double dtYears) {
        if (!NativeRustBridge.isTier1BatchNativeAvailable() || wb == null || enableMask == 0 || dtYears <= 0.0) {
            return false;
        }
        int n = wb.getCapacity();
        if (n <= 0) {
            return false;
        }
        try {
            // Advance O(1) global 2-box Stommel AMOC ODE in Java if bit 3 is active
            double amocNorthShift = 0.0;
            double amocSouthShift = 0.0;
            if ((enableMask & BIT_AMOC) != 0) {
                double meltSv = ThermohalineStommelAMOCEngine.calculateMeltwaterAnomalySv(wb.getCurrentYear(), 0.0);
                ThermohalineStommelAMOCEngine.StommelState st = ThermohalineStommelAMOCEngine.stepStommelDynamics(meltSv, dtYears);
                amocNorthShift = st.northAtlanticCoolingShiftC();
                amocSouthShift = st.southernOceanWarmingShiftC();
            }

            // Advance O(1) stratospheric soot & SAI aerosol cooling in Java if bit 4 is active
            double aerosolCooling = 0.0;
            if ((enableMask & BIT_ALBEDO) != 0) {
                double dtSafe = Math.max(0.0001, dtYears);
                double tau = Math.max(wb.getStratosphericSootOpticalDepth(), AlbedoClimateEngine.getGlobalSootOpticalDepth());
                if (tau > 0.001) {
                    aerosolCooling += -12.0 * (1.0 - Math.exp(-0.85 * tau));
                    double nextTau = tau * Math.exp(-0.693 * dtSafe);
                    wb.setStratosphericSootOpticalDepth(nextTau);
                    AlbedoClimateEngine.setGlobalSootOpticalDepth(nextTau);
                }
                double saiTg = Math.max(wb.getStratosphericAerosolLoadingTg(), AlbedoClimateEngine.getGlobalSaiAerosolLoadingTg());
                if (saiTg > 0.001) {
                    aerosolCooling += -Math.min(4.5, 0.30 * saiTg);
                    double nextSai = saiTg * Math.exp(-0.50 * dtSafe);
                    wb.setStratosphericAerosolLoadingTg(nextSai);
                    AlbedoClimateEngine.setGlobalSaiAerosolLoadingTg(nextSai);
                }
            }

            Tier1AuxArena aux = THREAD_TIER1_ARENA.get();
            if (aux == null || aux.capacity != n) {
                if (aux != null) aux.close();
                aux = new Tier1AuxArena(n);
                THREAD_TIER1_ARENA.set(aux);
            }
            aux.execute(wb, enableMask, (float) dtYears, amocNorthShift, amocSouthShift, aerosolCooling);
            return true;
        } catch (Throwable t) {
            LOGGER.warn("Native Rust Tier 1 batch execution failed, falling back to JVM: {}", t.getMessage());
            return false;
        }
    }

    private static final class Tier1AuxArena implements AutoCloseable {
        final int capacity;
        private final Arena arena;
        private final MemorySegment worldStructSeg, t1StructSeg;
        private final MemorySegment h3Seg, biomesSeg, cellAreaSeg, latSeg, lngSeg;
        private final MemorySegment elevSeg, tempSeg, rainSeg, waterSeg, bioNatSeg, bioAgriSeg, baseTempSeg, socSeg;
        private WeakReference<WorldBuffer> lastTopoRef = null;

        Tier1AuxArena(int cap) {
            this.capacity = cap;
            this.arena = Arena.ofConfined();
            this.h3Seg = arena.allocate((long) cap * Long.BYTES, 64);
            this.biomesSeg = arena.allocate((long) cap * Byte.BYTES, 64);
            this.cellAreaSeg = allocF(cap);
            this.latSeg = allocF(cap);
            this.lngSeg = allocF(cap);
            this.elevSeg = allocF(cap);
            this.tempSeg = allocF(cap);
            this.rainSeg = allocF(cap);
            this.waterSeg = allocF(cap);
            this.bioNatSeg = allocF(cap);
            this.bioAgriSeg = allocF(cap);
            this.baseTempSeg = allocF(cap);
            this.socSeg = allocF(cap);

            // Populate WorldBufferRaw (328 bytes) with only the arrays read/written by Tier 1 batch
            this.worldStructSeg = arena.allocate(328, 8);
            worldStructSeg.fill((byte) 0);
            worldStructSeg.set(ValueLayout.JAVA_LONG, 0, cap);
            worldStructSeg.set(ValueLayout.ADDRESS, 8, h3Seg);
            worldStructSeg.set(ValueLayout.ADDRESS, 24, elevSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 32, tempSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 40, rainSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 48, biomesSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 64, waterSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 120, bioAgriSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 128, bioNatSeg);
            worldStructSeg.set(ValueLayout.ADDRESS, 320, cellAreaSeg);

            // Populate Tier1BatchBuffersRaw (64 bytes)
            this.t1StructSeg = arena.allocate(64, 8);
            t1StructSeg.set(ValueLayout.ADDRESS, 0, latSeg);
            t1StructSeg.set(ValueLayout.ADDRESS, 8, lngSeg);
            t1StructSeg.set(ValueLayout.ADDRESS, 16, baseTempSeg);
            t1StructSeg.set(ValueLayout.ADDRESS, 24, socSeg);
        }

        private MemorySegment allocF(int cap) {
            return arena.allocate((long) cap * Float.BYTES, 64);
        }

        private static void copyIn(float[] src, MemorySegment dst, int n) {
            if (src != null) MemorySegment.copy(src, 0, dst, ValueLayout.JAVA_FLOAT, 0, Math.min(n, src.length));
        }

        private static void copyOut(MemorySegment src, float[] dst, int n) {
            if (dst != null) MemorySegment.copy(src, ValueLayout.JAVA_FLOAT, 0, dst, 0, Math.min(n, dst.length));
        }

        void execute(WorldBuffer wb, int mask, float dtYears, double amocNorth, double amocSouth, double aerosolCooling) throws Throwable {
            int n = Math.min(capacity, wb.getCapacity());
            if (lastTopoRef == null || lastTopoRef.get() != wb) {
                long[] h3 = wb.getH3Indexes();
                if (h3 != null) MemorySegment.copy(h3, 0, h3Seg, ValueLayout.JAVA_LONG, 0, Math.min(n, h3.length));
                byte[] biomes = wb.getBiomes();
                if (biomes != null) MemorySegment.copy(biomes, 0, biomesSeg, ValueLayout.JAVA_BYTE, 0, Math.min(n, biomes.length));
                // Populate cached cell areas & latitudes/longitudes once for H3 cells so Rust reads pure float[]
                float[] areas = wb.getCellAreaKm2Array();
                float[] lats = wb.getLatitudes();
                if (h3 != null) {
                    for (int i = 0; i < n; i++) {
                        if (h3[i] != 0L) {
                            if (areas != null && areas[i] <= 0.0f) {
                                areas[i] = (float) wb.getCellAreaKm2(i);
                            }
                            if (lats != null && Float.isNaN(lats[i])) {
                                wb.getLatitude(i);
                            }
                        }
                    }
                }
                copyIn(areas, cellAreaSeg, n);
                copyIn(lats, latSeg, n);
                copyIn(wb.getLongitudes(), lngSeg, n);
                lastTopoRef = new WeakReference<>(wb);
            }

            boolean b0 = (mask & BIT_MEP) != 0;
            boolean b1 = (mask & BIT_MANNING) != 0;
            boolean b2 = (mask & BIT_STREAM_POWER) != 0;
            boolean b3 = (mask & BIT_AMOC) != 0;
            boolean b4 = (mask & BIT_ALBEDO) != 0;

            if (b1 || b2 || b4) copyIn(wb.getElevation(), elevSeg, n);
            if (b0 || b3 || b4) copyIn(wb.getTemperature(), tempSeg, n);
            if (b0 || b1 || b4) copyIn(wb.getRainfall(), rainSeg, n);
            if (b1) copyIn(wb.getWaterResource(), waterSeg, n);
            if (b2 || b4) copyIn(wb.getBiomassNatural(), bioNatSeg, n);
            if (b2) copyIn(wb.getBiomassAgriculture(), bioAgriSeg, n);
            if (b3 || b4) copyIn(wb.getBaselineTemperature(), baseTempSeg, n);
            if (b1 || b2) copyIn(wb.getSoilOrganicCarbon(), socSeg, n);

            t1StructSeg.set(ValueLayout.JAVA_DOUBLE, 32, amocNorth);
            t1StructSeg.set(ValueLayout.JAVA_DOUBLE, 40, amocSouth);
            t1StructSeg.set(ValueLayout.JAVA_DOUBLE, 48, aerosolCooling);
            t1StructSeg.set(ValueLayout.JAVA_INT, 56, mask);

            NativeRustBridge.tier1BatchTickHandle.invokeExact(worldStructSeg, t1StructSeg, dtYears);

            if (b0) copyOut(rainSeg, wb.getRainfall(), n);
            if (b1) copyOut(waterSeg, wb.getWaterResource(), n);
            if (b2) copyOut(elevSeg, wb.getElevation(), n);
            if (b1 || b2) copyOut(socSeg, wb.getSoilOrganicCarbon(), n);
            if (b3 || b4) copyOut(tempSeg, wb.getTemperature(), n);
            if (b4) copyOut(baseTempSeg, wb.getBaselineTemperature(), n);
        }

        @Override
        public void close() {
            arena.close();
        }
    }
}
