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
 * <p>Prevents silent regressions that escape single-metric telemetry checks:</p>
 * <ul>
 *   <li>Zero {@code @Deprecated} zombie classes or methods in {@code core/dod} and {@code engines}.</li>
 *   <li>Zero orphan Tier 1 {@link SimulationEngineModule} implementations missing from SPI registration.</li>
 *   <li>Strict {@link WorldBuffer} single-owner write contracts (e.g., {@code AlbedoClimateEngine} as sole
 *       Tier 1 surface-temperature integrator; zero duplicate {@code boserupIntensification}).</li>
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
    @DisplayName("2. Zero orphan Tier 1 SimulationEngineModule classes missing from SPI manifest")
    void testAllTier1EnginesRegisteredInSpi() throws IOException {
        String spiContent = Files.readString(SPI_MANIFEST, StandardCharsets.UTF_8);
        Set<String> registeredIds = SimulationEngineRegistry.getInstance().getAllEngines().stream()
                .map(SimulationEngineModule::id)
                .collect(java.util.stream.Collectors.toSet());

        List<String> unregistered = new ArrayList<>();
        try (Stream<Path> walk = Files.list(TIER1_DIR)) {
            for (Path p : walk.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                boolean isConcreteModule = src.contains("implements SimulationEngineModule")
                        && !src.contains("abstract class ")
                        && !src.contains("interface ");
                if (!isConcreteModule) continue;

                String simpleName = p.getFileName().toString().replace(".java", "");
                String fqcn = "org.ether.society.engines.tier1." + simpleName;
                if (!spiContent.contains(fqcn)) {
                    unregistered.add(fqcn + " (missing in META-INF/services)");
                } else if (!registeredIds.contains(simpleName)) {
                    unregistered.add(simpleName + " (failed SPI load into SimulationEngineRegistry)");
                }
            }
        }
        assertTrue(unregistered.isEmpty(),
                "Every concrete Tier 1 SimulationEngineModule must be SPI-registered & loaded; orphans: " + unregistered);
    }

    @Test
    @DisplayName("3. WorldBuffer Single-Writer Ownership Contract (temperature & harvest deduplication)")
    void testWorldBufferFieldOwnershipContracts() throws IOException {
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

        String demogSrc = Files.readString(DOD_DIR.resolve("DemographicKernel.java"), StandardCharsets.UTF_8);
        Pattern boserupCode = Pattern.compile("\\bboserupIntensification\\s*=");
        assertFalse(boserupCode.matcher(demogSrc).find(),
                "DemographicKernel must not reintroduce duplicate boserupIntensification multiplier (Contract 4)");
    }

    @Test
    @DisplayName("4. Rust crate enforces #![deny(dead_code, unused_imports)] and zero legacy v1 kernels exist")
    void testRustDeadCodeGuardAndNoLegacyV1() throws IOException {
        String libRs = Files.readString(Path.of("native/ether-core-native/src/lib.rs"), StandardCharsets.UTF_8);
        assertTrue(libRs.contains("#![deny(dead_code, unused_imports)]"),
                "Rust lib.rs must keep #![deny(dead_code, unused_imports)] to block dead FFI code at compile time");

        assertFalse(Files.exists(Path.of("native/ether-core-native/src/urban.rs")), "Legacy urban.rs must not exist");
        assertFalse(Files.exists(Path.of("native/ether-core-native/src/flux.rs")), "Legacy flux.rs must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("UrbanKernel.java")), "Legacy UrbanKernel.java must not exist");
        assertFalse(Files.exists(DOD_DIR.resolve("FluxKernel.java")), "Legacy FluxKernel.java must not exist");
    }
}
