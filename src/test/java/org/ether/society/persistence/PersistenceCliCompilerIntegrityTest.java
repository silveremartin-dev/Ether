/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.persistence;

import org.ether.society.cli.HeadlessCliOptions;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.engines.compiler.DynamicEngineCompiler;
import org.ether.society.engines.tier2.theories.TradeNetworkRouter;
import org.ether.society.i18n.I18n;
import org.ether.society.i18n.Language;
import org.ether.society.model.ClimateEvent;
import org.ether.society.model.EventCategory;
import org.ether.society.model.Scenario;
import org.ether.society.network.codec.WorldBufferWireCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Persistence, WireCodec v3, CLI, DynamicEngineCompiler &amp; I18n Guardrail Suite (Lots 5–7).
 *
 * <p>Verifies exact Law-3/Law-5 binary round-trip fidelity, truncated/corrupted wire rejection,
 * CLI {@code --save-name} support, static state reset across runs, {@code DynamicEngineCompiler}
 * security sandbox and template compilation, and French {@code MessageFormat} apostrophe escaping.</p>
 */
public class PersistenceCliCompilerIntegrityTest {

    @Test
    @DisplayName("1. WorldBufferWireCodec v3: round-trips Law-3 bi-class capital, informationBitsLog, soils, fossils & global scalars")
    void testWorldBufferWireCodecV3RoundTripAndValidation() {
        WorldBuffer src = new WorldBuffer(2);
        src.getH3Indexes()[0] = 101L;
        src.getH3Indexes()[1] = 202L;
        src.getHumanPopulation()[0] = 42_000.0f;
        src.getCapitalStructural()[0] = 8_000_000.0f;
        src.getCapitalConverter()[0] = 2_000_000.0f;
        src.syncTotalCapitalSlot(0);
        src.getInformationBitsLog()[0] = 7.25f;
        src.getSoilOrganicCarbon()[0] = 55.5f;
        src.getSoilFertility()[0] = 0.88f;
        src.getResourceCoal()[0] = 1234.0f;
        src.getPolityId()[0] = 7;
        src.getCellAreaKm2Array()[0] = 1770.49f;
        src.setGlobalCo2Ppm(395.5);
        src.setPlanetRadiusKm(3389.5);
        src.setCurrentYear(1985.0);
        src.setStratosphericSootOpticalDepth(0.42);

        byte[] encoded = WorldBufferWireCodec.encodeChunk(src, 0, 2, 77L);
        assertTrue(encoded.length > 250, "V3 wire payload must include extended arrays and global scalars");

        WorldBuffer dst = new WorldBuffer(2);
        WorldBufferWireCodec.ChunkPayload meta = WorldBufferWireCodec.decodeChunkInto(encoded, dst);
        assertEquals(77L, meta.getTickId());
        assertEquals(42_000.0f, dst.getHumanPopulation()[0], 1e-3f);
        assertEquals(8_000_000.0f, dst.getCapitalStructural()[0], 1.0f);
        assertEquals(2_000_000.0f, dst.getCapitalConverter()[0], 1.0f);
        assertEquals(10_000_000.0f, dst.getResourceCapital()[0], 1.0f);
        assertEquals(7.25f, dst.getInformationBitsLog()[0], 1e-4f);
        assertEquals(55.5f, dst.getSoilOrganicCarbon()[0], 1e-3f);
        assertEquals(0.88f, dst.getSoilFertility()[0], 1e-4f);
        assertEquals(1234.0f, dst.getResourceCoal()[0], 1e-3f);
        assertEquals(7, dst.getPolityId()[0]);
        assertEquals(395.5, dst.getGlobalCo2Ppm(), 1e-6);
        assertEquals(3389.5, dst.getPlanetRadiusKm(), 1e-6);
        assertEquals(1985.0, dst.getCurrentYear(), 1e-6);
        assertEquals(0.42, dst.getStratosphericSootOpticalDepth(), 1e-6);

        // Truncated payload must throw IllegalArgumentException cleanly (not BufferUnderflowException)
        byte[] truncated = java.util.Arrays.copyOf(encoded, 40);
        assertThrows(IllegalArgumentException.class, () -> WorldBufferWireCodec.decodeChunkInto(truncated, dst));

        // Unsupported version byte must be rejected
        byte[] badVersion = encoded.clone();
        badVersion[4] = 99;
        assertThrows(IllegalArgumentException.class, () -> WorldBufferWireCodec.decodeChunkInto(badVersion, dst));
    }

    @Test
    @DisplayName("2. CLI --save-name, ClimateEvent magnitude=1.0 preservation & Scenario copy completeness")
    void testCliSaveNameAndModelRoundTripInvariants() {
        HeadlessCliOptions opts = HeadlessCliOptions.parse(new String[]{"--scenario", "earth_1800", "--save-name", "colab_test_run"}, null, null);
        assertEquals("colab_test_run", opts.customSaveName, "--save-name flag (used by Colab) must populate customSaveName");
        assertTrue(opts.saveEnabled);

        HeadlessCliOptions optsEq = HeadlessCliOptions.parse(new String[]{"--save-name=colab_eq_run"}, null, null);
        assertEquals("colab_eq_run", optsEq.customSaveName);

        // ClimateEvent magnitude 1.0 must stay 1.0 (never silently inflated to 10.0!)
        ClimateEvent ev = new ClimateEvent(EventCategory.NATURAL, "EARTHQUAKE", "Minor Quake", 1800, 1, 1, 40.0, 14.0, 5.0, 1.0, 1);
        assertEquals(1.0, ev.getMagnitude(), 1e-9, "Valid magnitude 1.0 must never be multiplied by 10.0");

        // Scenario copy preserves event & adaptive flags
        Scenario orig = new Scenario();
        orig.setName("Copy Test");
        orig.setHistoricalNaturalEventsEnabled(false);
        orig.setHistoricalAnthropicEventsEnabled(false);
        orig.setAdaptiveTimeStepEnabled(true);
        Scenario copied = orig.copy();
        assertFalse(copied.isHistoricalNaturalEventsEnabled());
        assertFalse(copied.isHistoricalAnthropicEventsEnabled());
        assertTrue(copied.isAdaptiveTimeStepEnabled());
    }

    @Test
    @DisplayName("3. DynamicEngineCompiler: security blocks Unicode/FFM/whitespace bypasses & template compiles cleanly")
    void testDynamicEngineCompilerSecurityAndTemplateCompiles() throws Exception {
        // Security checks
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity("class A { void f() { \\u0052untime.getRuntime(); } }"),
                "Unicode escape bypass must be rejected");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity("class A { void f() { System . exit(0); } }"),
                "Whitespace-split System . exit must be rejected");
        assertNotNull(DynamicEngineCompiler.validateSourceCodeSecurity("import java.lang.foreign.Linker; class A {}"),
                "Panama FFM java.lang.foreign must be rejected");

        // Generated template must pass security AND compile via javac!
        String template = DynamicEngineCompiler.generateEngineTemplateCode("GuardrailSampleCustomEngine");
        assertNull(DynamicEngineCompiler.validateSourceCodeSecurity(template),
                "Generated template must pass security validation");

        Path tmpDir = Files.createTempDirectory("ether_dyn_test_");
        Path srcFile = tmpDir.resolve("GuardrailSampleCustomEngine.java");
        try {
            Files.writeString(srcFile, template);
            DynamicEngineCompiler.CompilationResult res = DynamicEngineCompiler.compileAndLoadEngine(srcFile.toFile());
            assertTrue(res.success(), "Generated engine template MUST compile and load cleanly; error: " + res.message());
            assertNotNull(res.plugin());
        } finally {
            Files.deleteIfExists(srcFile);
            Files.deleteIfExists(tmpDir);
        }
    }

    @Test
    @DisplayName("4. Cross-Run Reset & French I18n MessageFormat Escaping")
    void testCrossRunResetAndI18nFrenchMessageFormat() {
        // TradeNetworkRouter.reset() invoked via SimulationEngineRegistry.resetAll()
        SimulationEngineRegistry.getInstance().resetAll();
        assertEquals(0.0, TradeNetworkRouter.getCumulativeTradedFood(), 1e-9);

        // French MessageFormat pattern with escaped apostrophe l''An {0} ({1}) must substitute placeholders!
        I18n.setLanguage(Language.FRENCH);
        String formatted = I18n.get("leader.proc.desc_format", "1492", "Réformateur");
        assertTrue(!formatted.contains("{0}") && formatted.contains("1492") && formatted.contains("Réformateur"),
                "French MessageFormat pattern must substitute {0} and {1} (apostrophe properly escaped); got: " + formatted);
    }
}
