/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Foreign Function &amp; Memory (FFM / Project Panama) High-Performance Multi-Platform Bridge
 * to the Ether Native Rust High-Speed Simulation Core across Windows (.dll), Linux (.so), and macOS (.dylib).
 *
 * <p>Exposes zero-copy C-ABI downcall handles for the 5 fundamental cliodynamic and biophysical kernels:
 * <ul>
 *   <li>{@code ether_environmental_tick}: Farquhar FvCB Photosynthesis &amp; Priestley-Taylor Biomass</li>
 *   <li>{@code ether_urban_tick}: Agglomeration Scale Economies &amp; Tainter Institutional Entropy</li>
 *   <li>{@code ether_flux_tick}: Finite-Volume Hexagonal Trade &amp; Resource Diffusion</li>
 *   <li>{@code ether_demographic_tick}: Lotka-Euler Demographic Cohorts &amp; Kleiber Metabolic Scaling</li>
 *   <li>{@code ether_culture_tick}: Langevin SDE Cultural Drift &amp; Anchored Institutional Tensors</li>
 * </ul>
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class NativeRustBridge {
    private static final Logger logger = LoggerFactory.getLogger(NativeRustBridge.class);

    private static boolean nativeAvailable = false;
    private static Path loadedBinaryPath = null;
    private static Arena nativeLibraryArena = null;

    // Downcall Method Handles
    static MethodHandle envTickHandle = null;
    static MethodHandle urbanTickHandle = null;
    static MethodHandle fluxTickHandle = null;
    static MethodHandle demogTickHandle = null;
    static MethodHandle demogTickFullHandle = null;
    static MethodHandle cultureTickHandle = null;
    static MethodHandle cultureTickFullHandle = null;
    static MethodHandle stratum2TickHandle = null;

    static {
        try {
            String osName = System.getProperty("os.name", "").toLowerCase();
            String osArch = System.getProperty("os.arch", "").toLowerCase();
            boolean isArm = osArch.contains("aarch64") || osArch.contains("arm64");

            List<Path> candidatePaths = new ArrayList<>();

            if (osName.contains("win")) {
                candidatePaths.add(Paths.get("native/ether-core-native/target/release/ether_core_native.dll").toAbsolutePath());
                candidatePaths.add(Paths.get("native/ether-core-native/target/x86_64-pc-windows-gnu/release/ether_core_native.dll").toAbsolutePath());
                candidatePaths.add(Paths.get("ether_core_native.dll").toAbsolutePath());
            } else if (osName.contains("mac") || osName.contains("darwin")) {
                if (isArm) {
                    candidatePaths.add(Paths.get("native/ether-core-native/target/aarch64-apple-darwin/release/libether_core_native.dylib").toAbsolutePath());
                } else {
                    candidatePaths.add(Paths.get("native/ether-core-native/target/x86_64-apple-darwin/release/libether_core_native.dylib").toAbsolutePath());
                }
                candidatePaths.add(Paths.get("native/ether-core-native/target/release/libether_core_native.dylib").toAbsolutePath());
                candidatePaths.add(Paths.get("libether_core_native.dylib").toAbsolutePath());
            } else {
                candidatePaths.add(Paths.get("/opt/ether/libether_core_native.so").toAbsolutePath());
                candidatePaths.add(Paths.get("libether_core_native.so").toAbsolutePath());
                if (isArm) {
                    candidatePaths.add(Paths.get("native/ether-core-native/target/aarch64-unknown-linux-gnu/release/libether_core_native.so").toAbsolutePath());
                } else {
                    candidatePaths.add(Paths.get("native/ether-core-native/target/x86_64-unknown-linux-gnu/release/libether_core_native.so").toAbsolutePath());
                }
                candidatePaths.add(Paths.get("native/ether-core-native/target/release/libether_core_native.so").toAbsolutePath());
            }

            for (Path p : candidatePaths) {
                if (Files.exists(p)) {
                    loadedBinaryPath = p;
                    break;
                }
            }

            if (loadedBinaryPath != null) {
                nativeLibraryArena = Arena.ofShared();
                SymbolLookup lookup = SymbolLookup.libraryLookup(loadedBinaryPath, nativeLibraryArena);
                Linker linker = Linker.nativeLinker();

                // 1. ether_environmental_tick(world_ptr: *mut WorldBufferRaw, dt_years: c_float)
                lookup.find("ether_environmental_tick").ifPresent(addr -> {
                    envTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT));
                });

                // 2. ether_urban_tick(world_ptr: *mut WorldBufferRaw, dt_years: c_float)
                lookup.find("ether_urban_tick").ifPresent(addr -> {
                    urbanTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT));
                });

                // 3. ether_flux_tick(world_ptr: *mut WorldBufferRaw, dt_seconds: c_float)
                lookup.find("ether_flux_tick").ifPresent(addr -> {
                    fluxTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT));
                });

                // 4. ether_demographic_tick(world_ptr: *mut, agents_ptr: *mut, target_cohort_size: float, dt_years: float)
                lookup.find("ether_demographic_tick").ifPresent(addr -> {
                    demogTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT));
                });

                lookup.find("ether_demographic_tick_full").ifPresent(addr -> {
                    demogTickFullHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_LONG));
                });

                // 5. ether_culture_tick(world_ptr: *mut, agents_ptr: *mut, dt_years: float, diff: float, force: float)
                lookup.find("ether_culture_tick").ifPresent(addr -> {
                    cultureTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT));
                });

                lookup.find("ether_culture_tick_full").ifPresentOrElse(addr -> {
                    cultureTickFullHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT,
                            ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG));
                    logger.debug("ether_culture_tick_full bound successfully.");
                }, () -> {
                    logger.warn("ether_culture_tick_full not found in loaded library.");
                });

                // 6. ether_stratum2_operators_tick(world_ptr: *mut WorldBufferRaw, s2_ptr: *mut Stratum2BuffersRaw, dt_years: c_float)
                lookup.find("ether_stratum2_operators_tick").ifPresent(addr -> {
                    stratum2TickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT));
                    logger.debug("ether_stratum2_operators_tick bound successfully.");
                });

                nativeAvailable = (envTickHandle != null && urbanTickHandle != null && fluxTickHandle != null
                        && demogTickHandle != null && cultureTickHandle != null);

                if (nativeAvailable) {
                    logger.info("⚡ Ether Native Rust multi-platform binary successfully bound via Panama FFM at {}", loadedBinaryPath);
                } else {
                    logger.warn("⚠️ Native binary found at {} but missing exported kernel symbols.", loadedBinaryPath);
                }
            } else {
                logger.info("ℹ️ Native Rust shared library not found. Running in pure High-Speed Vector API mode.");
            }
        } catch (Throwable t) {
            logger.info("ℹ️ Native Rust bridge disabled (pure JVM mode): {}", t.getMessage());
            nativeAvailable = false;
        }
    }

    /**
     * Checks if the Native Rust core shared library is compiled, loaded, and ready for execution.
     *
     * @return {@code true} if all 5 native kernel downcalls are bound; {@code false} otherwise
     */
    public static boolean isNativeAvailable() {
        return nativeAvailable;
    }

    /**
     * Checks if the Native Rust Stratum 2 Collective Law Operators downcall is bound and ready.
     *
     * @return {@code true} if {@code ether_stratum2_operators_tick} is available
     */
    public static boolean isStratum2NativeAvailable() {
        return nativeAvailable && stratum2TickHandle != null;
    }

    /**
     * Executes all enabled Stratum 2 Universal Collective Law Operators in parallel native Rust
     * ({@code native/ether-core-native/src/operators.rs}) via Project Panama FFM.
     *
     * @param buffer     contiguous {@link WorldBuffer} to update in-place
     * @param enableMask 5-bit operator mask (bit 0=Info, 1=Exergy, 2=Coop, 3=Constructal, 4=Ecology)
     * @param dtYears    elapsed time step in Julian years
     * @return {@code true} if executed natively in Rust; {@code false} to fall back to Java
     */
    public static boolean executeStratum2Native(WorldBuffer buffer, int enableMask, double dtYears) {
        if (!isStratum2NativeAvailable() || buffer == null || dtYears <= 0.0 || enableMask == 0) {
            return false;
        }
        int n = buffer.getCapacity();
        if (n <= 0) {
            return false;
        }
        try (NativeWorldArena worldArena = new NativeWorldArena(n, 0);
             Arena s2Arena = Arena.ofConfined()) {
            worldArena.syncFromJavaBuffers(buffer, null);

            MemorySegment infoSeg = MemorySegment.NULL;
            if (buffer.getInformationBits() != null) {
                infoSeg = s2Arena.allocate(ValueLayout.JAVA_FLOAT, n);
                MemorySegment.copy(buffer.getInformationBits(), 0, infoSeg, ValueLayout.JAVA_FLOAT, 0, n);
            }
            MemorySegment metalFluxSeg = MemorySegment.NULL;
            if (buffer.getMetalExtractionFlux() != null) {
                metalFluxSeg = s2Arena.allocate(ValueLayout.JAVA_FLOAT, n);
                MemorySegment.copy(buffer.getMetalExtractionFlux(), 0, metalFluxSeg, ValueLayout.JAVA_FLOAT, 0, n);
            }
            MemorySegment polSeg = MemorySegment.NULL;
            if (buffer.getPollutionLevel() != null) {
                polSeg = s2Arena.allocate(ValueLayout.JAVA_FLOAT, n);
                MemorySegment.copy(buffer.getPollutionLevel(), 0, polSeg, ValueLayout.JAVA_FLOAT, 0, n);
            }

            var organism = buffer.getOrganismProfile();
            // Stratum2BuffersRaw C-ABI layout (72 bytes, 8-byte aligned)
            MemorySegment s2Struct = s2Arena.allocate(72, 8);
            s2Struct.set(ValueLayout.ADDRESS, 0, infoSeg);
            s2Struct.set(ValueLayout.ADDRESS, 8, metalFluxSeg);
            s2Struct.set(ValueLayout.ADDRESS, 16, polSeg);
            s2Struct.set(ValueLayout.JAVA_DOUBLE, 24, organism.adultBodyMassKg());
            s2Struct.set(ValueLayout.JAVA_DOUBLE, 32, organism.basalInformationBitsPerIndividual());
            s2Struct.set(ValueLayout.JAVA_DOUBLE, 40, organism.culturalCopyFidelity());
            s2Struct.set(ValueLayout.JAVA_DOUBLE, 48, organism.meanKinRelatedness());
            s2Struct.set(ValueLayout.JAVA_DOUBLE, 56, organism.basalLocomotionSpeedKmPerDay());
            s2Struct.set(ValueLayout.JAVA_INT, 64, enableMask);

            stratum2TickHandle.invokeExact(worldArena.getWorldStructSegment(), s2Struct, (float) dtYears);

            worldArena.syncToJavaBuffers(buffer, null);
            if (buffer.getInformationBits() != null) {
                MemorySegment.copy(infoSeg, ValueLayout.JAVA_FLOAT, 0, buffer.getInformationBits(), 0, n);
            }
            if (buffer.getMetalExtractionFlux() != null) {
                MemorySegment.copy(metalFluxSeg, ValueLayout.JAVA_FLOAT, 0, buffer.getMetalExtractionFlux(), 0, n);
            }
            if (buffer.getPollutionLevel() != null) {
                MemorySegment.copy(polSeg, ValueLayout.JAVA_FLOAT, 0, buffer.getPollutionLevel(), 0, n);
            }
            return true;
        } catch (Throwable t) {
            logger.warn("Native Rust Stratum 2 execution failed, falling back to JVM: {}", t.getMessage());
            return false;
        }
    }

    /**
     * Retrieves the filesystem path to the currently loaded native binary (.dll, .so, .dylib).
     *
     * @return path to loaded native binary, or {@code null} if not loaded
     */
    public static Path getLoadedBinaryPath() {
        return loadedBinaryPath;
    }

    /**
     * Zero-Copy Native Off-Heap Arena managing direct unmanaged memory segments for a
     * {@link WorldBuffer} and {@link AgentBuffer} across high-frequency simulation ticks.
     */
    /**
     * Backward-compatible delegation subclass for {@link NativeWorldArena}.
     */
    public static class NativeWorldArena extends org.ether.society.core.dod.NativeWorldArena {
        public NativeWorldArena(int capacity) {
            super(capacity);
        }

        public NativeWorldArena(int worldCapacity, int agentCapacity) {
            super(worldCapacity, agentCapacity);
        }
    }
}
