/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compile-time / static-analysis architectural integrity audit suite.
 *
 * <p>Enforces AGENTS.md structural invariants across the entire simulation stack:</p>
 * <ul>
 *   <li>Zero {@code @Deprecated} zombie classes or methods in {@code core/dod} and {@code engines}.</li>
 *   <li>Zero orphan Tier 1 or Tier 2 {@link SimulationEngineModule} implementations missing from SPI/registry.</li>
 *   <li>Strict {@link WorldBuffer} single-writer contracts across Java &amp; Rust
 *       ({@code temperature}, {@code energyWind}, {@code energySolar}, {@code biomassNatural}, harvest).</li>
 *   <li>Zero unseeded {@code new Random()} / {@code Math.random()} in {@code core/dod} and {@code engines}.</li>
 *   <li>Strict Rust {@code #![deny(dead_code, unused_imports)]} enforcement and zero legacy v1 kernels.</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.9
 */
class ArchitectureIntegrityAuditTest {

    private static final Path DOD_DIR = Path.of("src/main/java/org/ether/society/core/dod");
    private static final Path ENGINES_DIR = Path.of("src/main/java/org/ether/society/engines");
    private static final Path TIER1_DIR = Path.of("src/main/java/org/ether/society/engines/tier1");
    private static final Path SPI_MANIFEST = Path.of(
            "src/main/resources/META-INF/services/org.ether.society.core.engine.SimulationEngineModule");

    @Test
    @DisplayName("1. Zero @Deprecated zombie classes or methods in core/dod and engines")
    void testZeroDeprecatedInCoreAndEngines() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Path root : List.of(DOD_DIR, ENGINES_DIR)) {
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                    String src = Files.readString(p, StandardCharsets.UTF_8);
                    if (src.contains("@Deprecated")) {
                        violations.add(p.toString());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "Zero @Deprecated code allowed in core/dod or engines (Atomic Replacement Rule); found: " + violations);
    }

    @Test
    @DisplayName("2. Zero orphan Tier 1 OR Tier 2 SimulationEngineModule classes missing from SPI/registry")
    void testAllTier1AndTier2EnginesRegisteredInSpi() throws IOException {
        Set<String> registeredIds = SimulationEngineRegistry.getInstance().getAllEngines().stream()
                .map(SimulationEngineModule::id)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> registeredClassNames = SimulationEngineRegistry.getInstance().getAllEngines().stream()
                .map(m -> m.getClass().getSimpleName())
                .collect(java.util.stream.Collectors.toSet());

        List<String> unregistered = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(ENGINES_DIR)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String pathStr = p.toString().replace('\\', '/');
                if (pathStr.contains("/compiler/")) continue; // Dynamic user engine compiler
                String src = Files.readString(p, StandardCharsets.UTF_8);
                boolean isConcreteModule = (src.contains("implements SimulationEngineModule")
                        || src.contains("extends AbstractSimulationEngine"))
                        && !src.contains("abstract class ")
                        && !src.contains("interface ");
                if (!isConcreteModule) continue;

                String simpleName = p.getFileName().toString().replace(".java", "");
                if (!registeredIds.contains(simpleName) && !registeredClassNames.contains(simpleName)) {
                    unregistered.add(pathStr);
                }
            }
        }
        assertTrue(unregistered.isEmpty(),
                "Every concrete Tier 1 & Tier 2 SimulationEngineModule must be registered in SimulationEngineRegistry; orphans: "
                        + unregistered);
    }

    @Test
    @DisplayName("3. WorldBuffer Single-Writer Ownership Contracts across Java & Rust")
    void testWorldBufferFieldOwnershipContracts() throws IOException {
        // 3a. Temperature: ONLY AlbedoClimateEngine in Tier 1, and ZERO writes in Rust tier1_batch.rs
        Pattern tempWritePattern = Pattern.compile("(?:tempArr|getTemperature\\(\\))\\s*\\[[^\\]]+\\]\\s*(?:\\+|-|\\*|/)?=(?!=)");
        List<String> illegalTempWriters = new ArrayList<>();
        try (Stream<Path> walk = Files.list(TIER1_DIR)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String name = p.getFileName().toString();
                if ("AlbedoClimateEngine.java".equals(name)) continue;
                String src = Files.readString(p, StandardCharsets.UTF_8);
                if (tempWritePattern.matcher(src).find()) {
                    illegalTempWriters.add(name);
                }
            }
        }
        assertTrue(illegalTempWriters.isEmpty(),
                "Only AlbedoClimateEngine may write directly to WorldBuffer.temperature in Tier 1; illegal writers: "
                        + illegalTempWriters);

        String rustTier1 = Files.readString(Path.of("native/ether-core-native/src/tier1_batch.rs"), StandardCharsets.UTF_8);
        assertFalse(rustTier1.contains("world.temperature as usize") || rustTier1.contains("temp_ptr"),
                "Rust tier1_batch.rs must NEVER write WorldBuffer.temperature (AlbedoClimateEngine Java is sole integrator)");

        // 3b. energyWind: RenewableEnergyPhysicsEngine must NOT overwrite energyWind (owned by AtmosphericCirculationHadleyEngine)
        String renewSrc = Files.readString(TIER1_DIR.resolve("RenewableEnergyPhysicsEngine.java"), StandardCharsets.UTF_8);
        assertFalse(renewSrc.contains("windArr["),
                "RenewableEnergyPhysicsEngine must not overwrite energyWind[] (sole owner: AtmosphericCirculationHadleyEngine)");

        // 3c. biomassNatural: CharneyVegetationAlbedoEngine must NOT overwrite bioNatArr[] (owned by EnvironmentalKernel)
        String charneySrc = Files.readString(TIER1_DIR.resolve("CharneyVegetationAlbedoEngine.java"), StandardCharsets.UTF_8);
        assertFalse(charneySrc.contains("bioNatArr[i] ="),
                "CharneyVegetationAlbedoEngine must not directly overwrite biomassNatural[] (sole owner: EnvironmentalKernel)");

        // 3d. DemographicKernel must not reintroduce duplicate boserupIntensification multiplier
        String demogSrc = Files.readString(DOD_DIR.resolve("DemographicKernel.java"), StandardCharsets.UTF_8);
        Pattern boserupCode = Pattern.compile("\\bboserupIntensification\\s*=");
        assertFalse(boserupCode.matcher(demogSrc).find(),
                "DemographicKernel must not reintroduce duplicate boserupIntensification multiplier (Contract 4)");
    }

    @Test
    @DisplayName("4. Strict Determinism: zero unseeded Random() or Math.random() in core/dod and engines")
    void testZeroUnseededRandomnessInEngines() throws IOException {
        Pattern unseeded = Pattern.compile("new\\s+(?:java\\.util\\.)?Random\\s*\\(\\s*\\)|Math\\.random\\s*\\(\\s*\\)");
        List<String> violations = new ArrayList<>();
        for (Path root : List.of(DOD_DIR, ENGINES_DIR)) {
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                    String src = Files.readString(p, StandardCharsets.UTF_8);
                    if (unseeded.matcher(src).find()) {
                        violations.add(p.toString());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "AGENTS.md §6 forbids unseeded Random() or Math.random() in simulation engines; found: " + violations);
    }

    @Test
    @DisplayName("5. Rust crate enforces #![deny(dead_code, unused_imports)] and zero dead v1 kernels/solvers exist")
    void testRustDeadCodeGuardAndNoLegacyV1() throws IOException {
        String libRs = Files.readString(Path.of("native/ether-core-native/src/lib.rs"), StandardCharsets.UTF_8);
        assertTrue(libRs.contains("#![deny(dead_code, unused_imports)]"),
                "Rust lib.rs must keep #![deny(dead_code, unused_imports)] to block dead FFI code at compile time");

        assertFalse(Files.exists(Path.of("native/ether-core-native/src/urban.rs")), "Legacy urban.rs must not exist");
        assertFalse(Files.exists(Path.of("native/ether-core-native/src/flux.rs")), "Legacy flux.rs must not exist");
        assertFalse(Files.exists(Path.of("native/ether-core-native/src/environmental.rs")), "Diverged environmental.rs must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("UrbanKernel.java")), "Legacy UrbanKernel.java must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("FluxKernel.java")), "Legacy FluxKernel.java must not exist");
        assertFalse(Files.exists(TIER1_DIR.resolve("PhysicalPlanetaryAtmosphereSolver.java")),
                "Dead orphan PhysicalPlanetaryAtmosphereSolver.java must not exist");
    }
}
