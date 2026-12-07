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
    static MethodHandle phase1TickHandle = null;
    static MethodHandle tier1BatchTickHandle = null;
    private static final ThreadLocal<NativeWorldArena> THREAD_STRATUM2_ARENA = new ThreadLocal<>();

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

                // 7. ether_phase1_tick(...) single-downcall Phase 1 pipeline
                lookup.find("ether_phase1_tick").ifPresent(addr -> {
                    phase1TickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT,
                            ValueLayout.JAVA_LONG,
                            ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT,
                            ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG));
                    logger.debug("ether_phase1_tick bound successfully.");
                });

                // 8. ether_tier1_batch_tick(world_ptr, t1_ptr, dt_years)
                lookup.find("ether_tier1_batch_tick").ifPresent(addr -> {
                    tier1BatchTickHandle = linker.downcallHandle(addr, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_FLOAT));
                    logger.debug("ether_tier1_batch_tick bound successfully.");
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
     * Checks if the Native Rust Tier 1 whole-buffer biophysical batch downcall is bound and ready.
     *
     * @return {@code true} if {@code ether_tier1_batch_tick} is available
     */
    public static boolean isTier1BatchNativeAvailable() {
        return nativeAvailable && tier1BatchTickHandle != null;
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
        return executeStratum2Native(buffer, enableMask, dtYears, null);
    }

    /**
     * Executes all enabled Stratum 2 Universal Collective Law Operators in parallel native Rust
     * reusing a shared {@link NativeWorldArena} when provided (eliminating duplicate off-heap allocations).
     */
    public static boolean executeStratum2Native(WorldBuffer buffer, int enableMask, double dtYears, NativeWorldArena sharedArena) {
        if (!isStratum2NativeAvailable() || buffer == null || dtYears <= 0.0 || enableMask == 0) {
            return false;
        }
        int n = buffer.getCapacity();
        if (n <= 0) {
            return false;
        }
        try {
            NativeWorldArena arena;
            if (sharedArena != null && sharedArena.getCapacity() == n) {
                arena = sharedArena;
            } else {
                arena = THREAD_STRATUM2_ARENA.get();
                if (arena == null || arena.getCapacity() != n) {
                    if (arena != null) {
                        arena.close();
                    }
                    arena = new NativeWorldArena(n, 0);
                    THREAD_STRATUM2_ARENA.set(arena);
                }
            }
            arena.tickStratum2(buffer, enableMask, (float) dtYears);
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
}
