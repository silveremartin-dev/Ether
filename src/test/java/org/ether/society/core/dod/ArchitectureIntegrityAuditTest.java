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
        assertFalse(rustTier1.contains("world.rainfall as usize") || rustTier1.contains("rain_ptr"),
                "Rust tier1_batch.rs must NEVER write WorldBuffer.rainfall (MaximumEntropyProductionEngine Java is sole integrator)");

        // 3a-bis. rainfall[]: ONLY MaximumEntropyProductionEngine may write directly to rainfall[] in Tier 1
        Pattern rainWritePattern = Pattern.compile("(?:rainArr|getRainfall\\(\\))\\s*\\[[^\\]]+\\]\\s*(?:\\+|-|\\*|/)?=(?!=)");
        List<String> illegalRainWriters = new ArrayList<>();
        try (Stream<Path> walk = Files.list(TIER1_DIR)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String name = p.getFileName().toString();
                if ("MaximumEntropyProductionEngine.java".equals(name)) continue;
                String src = Files.readString(p, StandardCharsets.UTF_8);
                if (rainWritePattern.matcher(src).find()) {
                    illegalRainWriters.add(name);
                }
            }
        }
        assertTrue(illegalRainWriters.isEmpty(),
                "Only MaximumEntropyProductionEngine may write directly to WorldBuffer.rainfall in Tier 1; illegal writers: "
                        + illegalRainWriters);

        // 3a-ter. Zero mutable static god-mode multipliers in PhysicalLawEngine (AGENTS.md §7.3)
        String physLawSrc = Files.readString(TIER1_DIR.resolve("PhysicalLawEngine.java"), StandardCharsets.UTF_8);
        assertFalse(physLawSrc.contains("photosyntheticEfficiencyMultiplier") || physLawSrc.contains("entropyGenerationScale"),
                "PhysicalLawEngine must not hold mutable static god-mode multipliers (AGENTS.md §7.3)");

        // 3a-quater. Neither ThermodynamicMigrationEngine nor ThermodynamicPrimeMoversEngine may be in live SPI
        // (Law 5 NetworkFlowKernel and Law 3 ThermodynamicCapitalKernel are their sole unconditional owners)
        assertTrue(SimulationEngineRegistry.getInstance().getEngine("ThermodynamicMigrationEngine") == null,
                "ThermodynamicMigrationEngine must not be registered in live SPI (Law 5 NetworkFlowKernel is the sole migration owner)");
        assertTrue(SimulationEngineRegistry.getInstance().getEngine("ThermodynamicPrimeMoversEngine") == null,
                "ThermodynamicPrimeMoversEngine must not be registered in live SPI (Law 3 ThermodynamicCapitalKernel is the sole prime-mover owner)");

        // 3a-quinquies. Zero conditional self-disabling `if (usefulWorkFlux > 0) return;` hacks in engines/
        Pattern usefulWorkBypass = Pattern.compile("getUsefulWorkFlux\\(\\)[^;\\n]*>\\s*0");
        List<String> bypassViolations = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(ENGINES_DIR)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                if (usefulWorkBypass.matcher(src).find()) {
                    bypassViolations.add(p.toString());
                }
            }
        }
        assertTrue(bypassViolations.isEmpty(),
                "Engines must NEVER self-disable via `if (usefulWorkFlux > 0) return;` (unregister duplicate engine from SPI instead); found: "
                        + bypassViolations);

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
    @DisplayName("5. Rust crate enforces #![deny(dead_code, unused_imports, unused_variables)] and zero dead v1 kernels/solvers exist")
    void testRustDeadCodeGuardAndNoLegacyV1() throws IOException {
        String libRs = Files.readString(Path.of("native/ether-core-native/src/lib.rs"), StandardCharsets.UTF_8);
        assertTrue(libRs.contains("#![deny(dead_code, unused_imports, unused_variables)]"),
                "Rust lib.rs must keep #![deny(dead_code, unused_imports, unused_variables)] to block dead FFI code at compile time");

        assertFalse(Files.exists(Path.of("native/ether-core-native/src/urban.rs")), "Legacy urban.rs must not exist");
        assertFalse(Files.exists(Path.of("native/ether-core-native/src/flux.rs")), "Legacy flux.rs must not exist");
        assertFalse(Files.exists(Path.of("native/ether-core-native/src/environmental.rs")), "Diverged environmental.rs must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("UrbanKernel.java")), "Legacy UrbanKernel.java must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("FluxKernel.java")), "Legacy FluxKernel.java must not exist");
        assertFalse(Files.exists(TIER1_DIR.resolve("PhysicalPlanetaryAtmosphereSolver.java")),
                "Dead orphan PhysicalPlanetaryAtmosphereSolver.java must not exist");
    }

    @Test
    @DisplayName("6. Anti-Sigmoid / Anti-Softmax / Anti-Calendar-Cliff Ratchet across core/dod, Tier 1 & Tier 2")
    void testAntiSigmoidSoftmaxAndCalendarCliffRatchet() throws IOException {
        Path tier2Dir = ENGINES_DIR.resolve("tier2");
        Pattern tier2KpcMask = Pattern.compile("SmoothMath\\.sigmoid\\([^)]*(?:kpc|kPerCap|piK|k_pc)");
        Pattern handRolledSigmoid = Pattern.compile("1\\.0\\s*/\\s*\\(\\s*1\\.0\\s*\\+\\s*Math\\.exp\\(");
        Pattern smoothPatchCall = Pattern.compile("SmoothMath\\.(?:sigmoid|softmax|softmin)\\(");
        Pattern calendarCliff = Pattern.compile("(?:if\\s*\\([^)]*getCurrentYear\\(\\)\\s*[<>]=?\\s*-?\\d+|appliesAtYear\\s*\\([^)]*\\)\\s*\\{\\s*return\\s+currentYear\\s*[<>]=?)");

        List<String> tier2MaskViolations = new ArrayList<>();
        List<String> calendarViolations = new ArrayList<>();
        int tier2SmoothCount = 0;
        try (Stream<Path> walk = Files.walk(tier2Dir)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                if (tier2KpcMask.matcher(src).find() || handRolledSigmoid.matcher(src).find()) {
                    tier2MaskViolations.add(p.getFileName().toString());
                }
                if (calendarCliff.matcher(src).find()) {
                    calendarViolations.add(p.toString());
                }
                var m = smoothPatchCall.matcher(src);
                while (m.find()) tier2SmoothCount++;
            }
        }
        assertTrue(tier2MaskViolations.isEmpty(),
                "AGENTS.md §7.2 forbids internal k_pc/piK masking sigmoids & hand-rolled sigmoids in Tier 2 engines; found: "
                        + tier2MaskViolations);

        int coreSmoothCount = countPatternMatches(DOD_DIR, smoothPatchCall, calendarCliff, calendarViolations);
        int tier1SmoothCount = countPatternMatches(TIER1_DIR, smoothPatchCall, calendarCliff, calendarViolations);

        assertTrue(calendarViolations.isEmpty(),
                "AGENTS.md §5.2 forbids calendar-year if-cliffs in simulation engines; found: " + calendarViolations);
        assertTrue(coreSmoothCount <= 49,
                "Anti-sigmoid/softmax ratchet exceeded in core/dod (max 49, got " + coreSmoothCount
                        + "). Replace with first-principles laws instead of adding sigmoids!");
        assertTrue(tier1SmoothCount <= 68,
                "Anti-sigmoid/softmax ratchet exceeded in engines/tier1 (max 68, got " + tier1SmoothCount
                        + "). Replace with first-principles laws instead of adding sigmoids!");
        String primeMoversSrc = Files.readString(TIER1_DIR.resolve("ThermodynamicPrimeMoversEngine.java"), StandardCharsets.UTF_8);
        assertFalse(primeMoversSrc.contains("SmoothMath.sigmoid(") || primeMoversSrc.contains("SmoothMath.softplus("),
                "ThermodynamicPrimeMoversEngine must use zero sigmoids/softplus");

        // Explicit Hill-n threshold ratchet (a steep Hill-n is mathematically a log-sigmoid and MUST be registered in Doc 2!)
        Pattern hillCall = Pattern.compile("\\bhill\\(");
        int coreHillCount = countPatternMatches(DOD_DIR, hillCall, calendarCliff, calendarViolations);
        int tier1HillCount = countPatternMatches(TIER1_DIR, hillCall, calendarCliff, calendarViolations);
        int tier2HillCount = countPatternMatches(tier2Dir, hillCall, calendarCliff, calendarViolations);
        assertTrue(coreHillCount <= 9,
                "Hill-threshold ratchet exceeded in core/dod (max 9 incl. definition, got " + coreHillCount
                        + "). Document in Doc 2 or replace with a mechanistic law!");
        assertTrue(tier1HillCount <= 6,
                "Hill-threshold ratchet exceeded in engines/tier1 (max 6 incl. definition, got " + tier1HillCount
                        + "). Document in Doc 2 or replace with a mechanistic law!");
        assertTrue(tier2HillCount == 0,
                "Zero Hill-n threshold functions allowed in engines/tier2; got " + tier2HillCount);
        assertTrue(tier2SmoothCount <= 10,
                "Anti-sigmoid/softmax ratchet exceeded in engines/tier2 (max 10, got " + tier2SmoothCount
                        + "). Replace with literature equations instead of adding sigmoids!");
    }

    private static int countPatternMatches(Path dir, Pattern target, Pattern forbidden, List<String> forbiddenHits) throws IOException {
        int count = 0;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                if (forbidden.matcher(src).find()) {
                    forbiddenHits.add(p.toString());
                }
                var m = target.matcher(src);
                while (m.find()) count++;
            }
        }
        return count;
    }
}
