/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.data;

import org.ether.society.analytics.CellularMapComparisonMetrics;
import org.ether.society.analytics.MapComparisonResult;
import org.ether.society.data.RegionalRasterTileRepository.BoundedRaster;
import org.ether.society.data.RegionalRasterTileRepository.RasterBounds;
import org.ether.society.database.H3Cell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies georeferencing, antimeridian wrap, ESRI World File parsing, arbitrary-resolution custom
 * layer discovery, bounded H3 raster aggregation, and 2D cellular comparison fidelity for
 * {@link RegionalRasterTileRepository}.
 */
class RegionalRasterTileIntegrityTest {

    @Test
    void testAntimeridianBoundsAndWorldFileRoundTrip(@TempDir Path tempDir) throws Exception {
        // Beringia window crossing +/-180 deg antimeridian: [44..76] x [139..-119] (102 deg span)
        RasterBounds beringia = new RasterBounds(44.0, 76.0, 139.0, -119.0);
        assertTrue(beringia.wrapsAntimeridian());
        assertFalse(beringia.isGlobal());
        assertEquals(102.0, beringia.lngSpan(), 1.0e-6);
        assertTrue(beringia.contains(65.0, 170.0));
        assertTrue(beringia.contains(65.0, -165.0));
        assertFalse(beringia.contains(65.0, 10.0));
        assertTrue(beringia.covers(45.0, 75.0, 140.0, -120.0));
        assertFalse(beringia.covers(45.0, 75.0, 130.0, -120.0));

        // UV monotonicity across the antimeridian: 139 -> 0.0, 180 -> 41/102, -119 -> 1.0
        assertEquals(0.0, beringia.toU(139.0), 1.0e-6);
        assertEquals(41.0 / 102.0, beringia.toU(180.0), 1.0e-6);
        assertEquals(1.0, beringia.toU(-119.0), 1.0e-6);

        // ESRI World File (.pgw) round-trip
        Path dummyPng = tempDir.resolve("beringia_-25000_elevation.png");
        beringia.writeWorldFile(dummyPng, 1530, 480);
        Path pgw = tempDir.resolve("beringia_-25000_elevation.pgw");
        assertTrue(Files.isRegularFile(pgw));

        RasterBounds parsed = RasterBounds.fromWorldFile(pgw, 1530, 480);
        assertNotNull(parsed);
        assertTrue(parsed.wrapsAntimeridian());
        assertEquals(44.0, parsed.minLat(), 1.0e-4);
        assertEquals(76.0, parsed.maxLat(), 1.0e-4);
        assertEquals(139.0, parsed.minLng(), 1.0e-4);
        assertEquals(-119.0, parsed.maxLng(), 1.0e-4);
    }

    @Test
    void testArbitraryResolutionCustomLayerAndPerLayerWorldFileOverride(@TempDir Path tempDir) throws Exception {
        RegionalRasterTileRepository.clearCache();
        Path customRegionDir = tempDir.resolve("custom_nile");
        Path epochDir = customRegionDir.resolve("-3000");
        Files.createDirectories(epochDir);

        // Manifest-free discovery via .pgw world file on an arbitrary non-standard resolution (333 x 217)
        RasterBounds bounds = new RasterBounds(20.0, 33.0, 23.0, 37.0);
        BufferedImage customImg = new BufferedImage(333, 217, BufferedImage.TYPE_USHORT_GRAY);
        short[] data = ((java.awt.image.DataBufferUShort) customImg.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < 217; y++) {
            for (int x = 0; x < 333; x++) {
                // High density corridor along x ~= 190 (lon ~ 31°E Nile valley)
                double dist = Math.abs(x - 190.0) / 15.0;
                double rho = 250.0 * Math.exp(-dist * dist);
                data[y * 333 + x] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(rho) & 0xFFFF);
            }
        }
        Path customPng = epochDir.resolve("custom_density.png");
        ImageIO.write(customImg, "png", customPng.toFile());
        bounds.writeWorldFile(customPng, 333, 217);

        BoundedRaster loaded = RegionalRasterTileRepository.loadRegionalLayer(
                tempDir, "earth_-3000_ancient_egypt", 21.0, 32.0, 24.0, 36.0, -2950L, "custom_density");
        assertNotNull(loaded, "Manifest-free custom arbitrary-resolution layer should load via .pgw");
        assertEquals(333, loaded.image().getWidth());
        assertEquals(217, loaded.image().getHeight());
        assertEquals(-3000L, loaded.resolvedEpoch());
        assertEquals(20.0, loaded.bounds().minLat(), 1.0e-3);

        // Build real H3 Res 7 cells along Egypt and verify bounded 2D comparison achieves Pearson r > 0.98
        com.uber.h3core.H3Core h3 = org.ether.society.h3.H3Service.getInstance().getH3();
        List<H3Cell> cells = new ArrayList<>();
        for (double lat = 22.0; lat <= 31.0; lat += 1.0) {
            for (double lon = 25.0; lon <= 35.0; lon += 0.5) {
                H3Cell cell = new H3Cell();
                cell.setH3Index(h3.latLngToCell(lat, lon, 7));
                cell.setLatitude(lat);
                cell.setLongitude(lon);
                double areaKm2 = Math.max(1.0, cell.getCellAreaKm2());
                double u = bounds.toU(lon);
                double x = u * 333.0;
                double dist = Math.abs(x - 190.0) / 15.0;
                double rho = 250.0 * Math.exp(-dist * dist);
                long pop = Math.round(rho * areaKm2);
                cell.setPopulation((int) pop);
                cell.setHumanPopulation((double) pop);
                cells.add(cell);
            }
        }

        MapComparisonResult res = CellularMapComparisonMetrics.compareCellsToRaster(
                cells, loaded.image(), loaded.bounds(), 21.0, 32.0, 24.0, 36.0, true);
        assertTrue(res.getPearsonR() > 0.98,
                "Expected high Pearson correlation on bounded high-res raster, got " + res.getPearsonR());
    }

    @Test
    void testGeneratedRegionalSuitesOnDiskHaveManifestsAndWorldFiles() {
        Path regionsRoot = Path.of("data", "maps", "ether", "earth", "regions");
        if (!Files.isDirectory(regionsRoot)) {
            return; // Optional on CI runners without map assets extracted
        }
        RegionalRasterTileRepository.clearCache();
        assertTrue(Files.isRegularFile(regionsRoot.resolve("README.md")), "Master regions README.md must exist");
        for (RegionalHighResRasterGenerator.RegionSpec spec : RegionalHighResRasterGenerator.getCanonicalRegionSpecs()) {
            Path dir = regionsRoot.resolve(spec.regionKey());
            assertTrue(Files.isDirectory(dir), "Missing regional directory: " + spec.regionKey());
            assertTrue(Files.isRegularFile(dir.resolve("region_manifest.json")), "Missing manifest: " + spec.regionKey());
            assertTrue(Files.isRegularFile(dir.resolve("README.md")), "Missing README: " + spec.regionKey());
            long firstEpoch = spec.epochs().get(0);
            BoundedRaster elev = RegionalRasterTileRepository.loadRegionalLayer(
                    regionsRoot, spec.scenarios().get(0),
                    spec.bounds().minLat() + 1.0, spec.bounds().maxLat() - 1.0,
                    spec.bounds().wrapsAntimeridian() ? spec.bounds().minLng() + 1.0 : spec.bounds().minLng() + 1.0,
                    spec.bounds().wrapsAntimeridian() ? spec.bounds().maxLng() - 1.0 : spec.bounds().maxLng() - 1.0,
                    firstEpoch, "elevation");
            assertNotNull(elev, "Failed to load generated regional elevation for " + spec.regionKey());
            assertEquals(spec.width(), elev.image().getWidth());
            assertEquals(spec.height(), elev.image().getHeight());
        }
    }

    @Test
    void testCanonicalRegionCatalogCoversAll17Res567Scenarios() {
        List<RegionalHighResRasterGenerator.RegionSpec> specs = RegionalHighResRasterGenerator.getCanonicalRegionSpecs();
        assertEquals(14, specs.size(), "Expected 14 deduplicated canonical regions");
        long totalScenarios = specs.stream().mapToLong(s -> s.scenarios().size()).sum();
        assertEquals(17, totalScenarios, "Expected all 17 Res 5/6/7 scenarios to be covered");
        for (RegionalHighResRasterGenerator.RegionSpec s : specs) {
            assertTrue(s.epochs().size() >= 2, "Each region must include at least start and end epochs: " + s.regionKey());
            assertTrue(s.width() >= 256 && s.height() >= 256, "Valid high-res dimensions for " + s.regionKey());
        }
    }

    @Test
    void testPhysicalTemporalInterpolationBetweenBracketingRegionalEpochs(@TempDir Path tempDir) throws Exception {
        RegionalRasterTileRepository.clearCache();
        Path regionDir = tempDir.resolve("interp_egypt");
        Path ep1Dir = regionDir.resolve("-3000");
        Path ep2Dir = regionDir.resolve("-2000");
        Files.createDirectories(ep1Dir);
        Files.createDirectories(ep2Dir);

        RasterBounds bounds = new RasterBounds(20.0, 33.0, 23.0, 37.0);
        BufferedImage img1 = new BufferedImage(32, 32, BufferedImage.TYPE_USHORT_GRAY);
        BufferedImage img2 = new BufferedImage(32, 32, BufferedImage.TYPE_USHORT_GRAY);
        short[] d1 = ((java.awt.image.DataBufferUShort) img1.getRaster().getDataBuffer()).getData();
        short[] d2 = ((java.awt.image.DataBufferUShort) img2.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < d1.length; i++) {
            d1[i] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(20.0) & 0xFFFF);
            d2[i] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(100.0) & 0xFFFF);
        }
        Path p1 = ep1Dir.resolve("interp_egypt_-3000_density.png");
        Path p2 = ep2Dir.resolve("interp_egypt_-2000_density.png");
        ImageIO.write(img1, "png", p1.toFile());
        ImageIO.write(img2, "png", p2.toFile());
        bounds.writeWorldFile(p1, 32, 32);
        bounds.writeWorldFile(p2, 32, 32);

        // Evaluate at midpoint -2500 (alpha = 0.5 -> expected physical density = 60.0 inh/km^2)
        BoundedRaster mid = RegionalRasterTileRepository.loadInterpolatedRegionalDensity(
                tempDir, "earth_-3000_ancient_egypt", 21.0, 32.0, 24.0, 36.0, -2500L);
        assertNotNull(mid);
        assertEquals(-2500L, mid.resolvedEpoch());
        double midDensity = Hyde34GridReader.samplePixelDensityKm2(mid.image(), 16, 16);
        assertEquals(60.0, midDensity, 0.25, "Expected exact linear physical density interpolation (60.0 inh/km^2)");

        // Anti-catastrophe pre-anticipation guard: sudden demographic crash (100 -> 30 inh/km^2 between -2000 and -1000)
        // must NOT bleed backward in time — midpoint -1500 must hold the pre-catastrophe -2000 density (100 inh/km^2).
        Path ep3Dir = regionDir.resolve("-1000");
        Files.createDirectories(ep3Dir);
        BufferedImage img3 = new BufferedImage(32, 32, BufferedImage.TYPE_USHORT_GRAY);
        short[] d3 = ((java.awt.image.DataBufferUShort) img3.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < d3.length; i++) {
            d3[i] = (short) (Hyde34GridReader.encodeDensityKm2ToU16(30.0) & 0xFFFF);
        }
        Path p3 = ep3Dir.resolve("interp_egypt_-1000_density.png");
        ImageIO.write(img3, "png", p3.toFile());
        bounds.writeWorldFile(p3, 32, 32);

        RegionalRasterTileRepository.clearCache();
        BoundedRaster preCrash = RegionalRasterTileRepository.loadInterpolatedRegionalDensity(
                tempDir, "earth_-3000_ancient_egypt", 21.0, 32.0, 24.0, 36.0, -1500L);
        assertNotNull(preCrash);
        assertEquals(-2000L, preCrash.resolvedEpoch(), "Must hold pre-catastrophe epoch without pre-anticipation");
        assertEquals(100.0, Hyde34GridReader.samplePixelDensityKm2(preCrash.image(), 16, 16), 0.25);
    }
}
