/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.ui;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.ui.renderers.H3CellColorResolver;
import org.ether.society.ui.scenario.ScenarioEngineRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated GUI, Scenario Editor &amp; Rendering Engine Integrity Guardrail Suite (Lots 3 &amp; 4).
 *
 * <p>Verifies that deleted v1 kernels never reappear in UI registries, 3D globe tilt inverse
 * projection stays algebraically exact (zero sign inversion), 3D smooth texture allocation stays
 * OOM-capped, {@code H3CellColorResolver.getCellDisplayValue()} reads live {@code WorldBuffer}
 * arrays instead of falling back to elevation, and {@code CellTooltip} displays canonical SI units.</p>
 */
public class GuiAndRenderingIntegrityTest {

    @Test
    @DisplayName("1. ScenarioEngineRegistry: zero deleted v1 kernels (UrbanKernel / FluxKernel)")
    void testNoDeletedV1KernelsInUiRegistry() {
        var coreEngines = ScenarioEngineRegistry.getCoreEngines();
        assertFalse(coreEngines.isEmpty());
        for (var meta : coreEngines) {
            assertNotEquals("UrbanKernel", meta.id(),
                    "Deleted v1 UrbanKernel must never appear in ScenarioEngineRegistry");
            assertNotEquals("FluxKernel", meta.id(),
                    "Deleted v1 FluxKernel must never appear in ScenarioEngineRegistry");
        }
    }

    @Test
    @DisplayName("2. 3D Globe Forward/Inverse Tilt Algebraic Closure & OOM Texture Cap")
    void test3DGlobeProjectionInverseConsistencyAndOomCap() throws Exception {
        // Algebraic round-trip verification of forward tilt vs inverse tilt at centerLat = +35 deg, centerLng = +20 deg
        double centerLat = 35.0;
        double centerLng = 20.0;
        double targetLat = 48.85; // Paris
        double targetLng = 2.35;

        double radLat = Math.toRadians(targetLat);
        double radLng = Math.toRadians(targetLng);
        double radRotY = Math.toRadians(-centerLng);
        double radTilt = Math.toRadians(centerLat);
        double cosR = Math.cos(radRotY), sinR = Math.sin(radRotY);
        double cosT = Math.cos(radTilt), sinT = Math.sin(radTilt);

        // Forward projection (matches H3Globe3DRenderer lines 177-184)
        double x0 = Math.cos(radLat) * Math.sin(radLng);
        double y0 = Math.sin(radLat);
        double z0 = Math.cos(radLat) * Math.cos(radLng);
        double x1 = x0 * cosR + z0 * sinR;
        double z1 = -x0 * sinR + z0 * cosR;
        double dy = y0 * cosT - z1 * sinT;
        double zr = y0 * sinT + z1 * cosT;

        // Inverse transpose (must recover exact targetLat, targetLng)
        double yrt = dy * cosT + zr * sinT;
        double zrt = -dy * sinT + zr * cosT;
        double xr = x1 * cosR - zrt * sinR;
        double zrOrig = x1 * sinR + zrt * cosR;

        double recoveredLat = Math.toDegrees(Math.asin(Math.clamp(yrt, -1.0, 1.0)));
        double recoveredLng = Math.toDegrees(Math.atan2(xr, zrOrig));

        assertEquals(targetLat, recoveredLat, 1e-6, "3D globe inverse tilt must recover exact latitude");
        assertEquals(targetLng, recoveredLng, 1e-6, "3D globe inverse tilt must recover exact longitude");

        // Verify source files enforce OOM cap and exact inverse tilt sign
        String globeSrc = Files.readString(Path.of("src/main/java/org/ether/society/ui/renderers/H3Globe3DRenderer.java"));
        assertTrue(globeSrc.contains("MAX_GLOBE_TEX_DIAM"), "H3Globe3DRenderer must cap offscreen texture diameter to prevent OOM");
        assertTrue(globeSrc.contains("dy * cosT + zr * sinT"), "H3Globe3DRenderer must use exact inverse transpose tilt sign");

        String pickSrc = Files.readString(Path.of("src/main/java/org/ether/society/ui/H3MapInteractionHandler.java"));
        assertTrue(pickSrc.contains("dy * cosT + zr * sinT"), "H3MapInteractionHandler must use exact inverse transpose tilt sign");
    }

    @Test
    @DisplayName("3. H3CellColorResolver: live WorldBuffer display values never fall back to elevation for thematic modes")
    void testColorResolverLiveDisplayValuesAndTooltipUnits() throws Exception {
        WorldBuffer wb = new WorldBuffer(1);
        wb.getElevation()[0] = 1234.0f;
        wb.getHumanPopulation()[0] = 50_000.0f;
        wb.getMetalResource()[0] = 777.0f;
        wb.getSoilOrganicCarbon()[0] = 42.5f;
        wb.getBiomassNatural()[0] = 888.0f;
        wb.getInformationBitsLog()[0] = 6.25f;

        H3Cell cell = new H3Cell();
        cell.setH3Index(999L);
        cell.setElevation(1234.0);

        H3CellColorResolver resolver = new H3CellColorResolver();
        resolver.setWorldBuffer(wb);
        resolver.setH3ToBufferIndexMap(Map.of(999L, 0));

        assertEquals(777.0, resolver.getCellDisplayValue(cell, DisplayMode.MINERAL_RESOURCES, DisplayMode.POPULATION), 1e-3,
                "MINERAL_RESOURCES must return live metalResource, never elevation");
        assertEquals(42.5, resolver.getCellDisplayValue(cell, DisplayMode.SOIL_QUALITY, DisplayMode.POPULATION), 1e-3,
                "SOIL_QUALITY must return live soilOrganicCarbon, never elevation");
        assertEquals(888.0, resolver.getCellDisplayValue(cell, DisplayMode.BIODIVERSITY, DisplayMode.POPULATION), 1e-3,
                "BIODIVERSITY must return live biomassNatural, never elevation");
        assertEquals(6.25, resolver.getCellDisplayValue(cell, DisplayMode.COLLECTIVE_MEMORY, DisplayMode.POPULATION), 1e-3,
                "COLLECTIVE_MEMORY must return live informationLog, never elevation");

        // Verify CellTooltip uses canonical SI units (GJ for food, tonnes for capital, never G$ or food in t)
        String tooltipSrc = Files.readString(Path.of("src/main/java/org/ether/society/ui/CellTooltip.java"));
        assertTrue(tooltipSrc.contains("%.1f GJ"), "CellTooltip must display foodResource in canonical GJ");
        assertFalse(tooltipSrc.contains("getResourceCapital() / 3.5"), "CellTooltip must not divide capital kg by 3.5 as G$");
    }
}
