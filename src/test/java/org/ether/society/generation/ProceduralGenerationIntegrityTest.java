/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.generation;

import org.ether.society.core.H3BufferAndEventCoordinator;
import org.ether.society.core.PreComputePhase;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;
import org.ether.society.model.PhysicalUnitsHelper;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Procedural Generation, Exoplanet Isolation &amp; SI Unit Guardrail Suite.
 *
 * <p>Verifies that procedural planets use canonical SI units ({@code mm/yr} rainfall, metric tonnes
 * for metal/biomass), scale extensive stocks by spherical H3 cell area &amp; planetary radius,
 * preserve negative-elevation extraterrestrial outposts, and never leak Earth paleoclimate,
 * Earth polities, or phantom sterile-world biomass onto non-Earth bodies.</p>
 */
public class ProceduralGenerationIntegrityTest {

    @Test
    @DisplayName("1. Procedural Rainfall in mm/yr & Positive Miami NPP on Habitable Procedural Worlds")
    void testProceduralRainfallUnitsAndNpp() {
        PlanetPreset res1 = PlanetPreset.SUPER_EARTH.withResolution(1);

        List<H3Cell> cells = new ProceduralGenerator().generatePlanet(res1);
        assertFalse(cells.isEmpty(), "Procedural planet must generate cells");

        double maxRain = 0.0;
        double maxNpp = 0.0;
        for (H3Cell c : cells) {
            if (c.getBiome() != Biome.OCEAN && c.getBiome() != Biome.DEEP_OCEAN) {
                double r = c.getRainfallOr(0.0);
                maxRain = Math.max(maxRain, r);
                maxNpp = Math.max(maxNpp, PreComputePhase.calculateMiamiNPP(c.getTemperatureOr(15.0), r));
            }
        }
        assertTrue(maxRain > 100.0,
                "Procedural rainfall must be stored in mm/yr (not normalized [0,1]); maxRain=" + maxRain);
        assertTrue(maxNpp > 100.0,
                "Habitable procedural world must yield positive Miami NPP; maxNpp=" + maxNpp);
    }

    @Test
    @DisplayName("2. Negative-Elevation Extraterrestrial Outposts Preserved in WorldBuffer (Mars Chryse Planitia)")
    void testNegativeElevationExtraterrestrialOutpostNotWiped() {
        H3Cell chryse = new H3Cell();
        chryse.setH3Index(0x811f3ffffffffffL);
        chryse.setLatitude(22.4);
        chryse.setLongitude(-49.8);
        chryse.setElevation(-3600.0); // Mars Chryse Planitia is -3,600 m dry desert!
        chryse.setBiome(Biome.DESERT);
        chryse.setTemperature(-60.0);
        chryse.setRainfall(0.0);
        chryse.setPopulation(5_000);
        chryse.setHumanPopulation(5_000.0);

        WorldBuffer wb = new WorldBuffer(1);
        wb.setPlanetRadiusKm(PlanetPreset.MARS_LIKE.radiusKm());
        DODDataGenerator.populateWorldBuffer(List.of(chryse), wb, false);

        assertEquals(5_000.0f, wb.getHumanPopulation()[0], 1.0f,
                "Dry negative-elevation Martian outpost (Biome.DESERT) must NEVER be treated as ocean and zeroed");
    }

    @Test
    @DisplayName("3. Contract 2 SI Units (metric tonnes for resourceMetal) & Contract 3 Planetary Radius Propagation")
    void testMetalUnitTonnesAndPlanetaryRadiusPropagation() {
        Scenario marsScenario = new Scenario();
        marsScenario.setName("Mars Colony Test");
        marsScenario.setStartDateYear(2050);
        marsScenario.setEndDateYear(2150);
        marsScenario.setPlanetPreset(PlanetPreset.MARS_LIKE);
        assertEquals(PlanetPreset.MARS_LIKE.radiusKm(), marsScenario.getPlanetRadiusKm(), 0.1,
                "Scenario.setPlanetPreset must synchronize planetRadiusKm");

        // Verify PlanetResourcePopulator scales by planetary radius & H3 cell area
        H3Cell cellMars = new H3Cell();
        cellMars.setH3Index(0x821f37fffffffffL); // Res 2
        cellMars.setBiome(Biome.MOUNTAINS);
        H3Cell cellEarth = new H3Cell();
        cellEarth.setH3Index(0x821f37fffffffffL); // Same H3 index, Earth radius
        cellEarth.setBiome(Biome.MOUNTAINS);

        ProceduralGenerator.PlanetPoint pt = new ProceduralGenerator.PlanetPoint(
                0.8, 3000.0, 10.0, 0.5, 0.3, Biome.MOUNTAINS, 0.2, 0.5, 0.5, 0.5);
        PlanetResourcePopulator.populateResources(cellMars, pt, PlanetPreset.MARS_LIKE);
        PlanetResourcePopulator.populateResources(cellEarth, pt, PlanetPreset.EARTH_LIKE);

        double ratioExpected = Math.pow(PlanetPreset.MARS_LIKE.radiusKm() / PlanetPreset.EARTH_LIKE.radiusKm(), 2.0);
        assertTrue(cellEarth.getResourceMetal() > cellMars.getResourceMetal(),
                "Earth cell must scale larger than Mars cell for same H3 index");
        assertTrue(cellMars.getResourceMetal() > 0.0 && ratioExpected < 0.35);

        // Verify PreComputePhase converts kg capital -> metric tonnes metal (NOT 1000x inflated kg!)
        H3Cell c = new H3Cell();
        c.setH3Index(0x841f36bffffffffL);
        c.setLatitude(20.0);
        c.setLongitude(10.0);
        c.setElevation(100.0);
        c.setBiome(Biome.DESERT);
        c.setTemperature(-55.0);
        c.setRainfall(0.0);
        c.setPopulation(1_000);
        c.setHumanPopulation(1_000.0);
        marsScenario.setInitialCapitalPerCapita(10_000.0); // 10,000 kg/cap -> 10,000,000 kg total -> 1,500 t metal (15%)

        H3Cell barren = new H3Cell();
        barren.setH3Index(0x841f369ffffffffL);
        barren.setLatitude(25.0);
        barren.setLongitude(15.0);
        barren.setElevation(200.0);
        barren.setBiome(Biome.DESERT);
        barren.setTemperature(-60.0);
        barren.setRainfall(0.0);
        barren.setPopulation(0);

        new PreComputePhase(marsScenario).execute(List.of(c, barren));

        assertEquals(10_000_000.0, c.getResourceCapital(), 100.0);
        assertEquals(PhysicalUnitsHelper.kgToMetricTonnes(10_000_000.0 * 0.15), c.getResourceMetal(), 1.0,
                "resourceMetal must be stored in metric tonnes (kg/1000), never raw kg");
        assertEquals(0.0, barren.getFoodResourceOr(0.0), 1e-6,
                "Uninhabited sterile Martian cell (NPP=0) must receive zero phantom wild food floor");
        assertEquals(0.0, barren.getBiomassNaturalOr(0.0), 1e-6,
                "Uninhabited sterile Martian cell (NPP=0) must receive zero phantom wild biomass floor");
    }

    @Test
    @DisplayName("4. Non-Earth Isolation: Zero Earth Polities on Mars & Titan Canonical Planet Key")
    void testNonEarthPolityIsolationAndTitanCanonicalKey() {
        assertEquals("titan", PlanetPreset.TITAN_LIKE.getCanonicalPlanet(),
                "PlanetPreset.TITAN_LIKE must resolve canonical planet key 'titan'");

        Scenario mars = new Scenario();
        mars.setName("Mars 1500 Test");
        mars.setStartDateYear(1500);
        mars.setEndDateYear(1600);
        mars.setPlanetPreset(PlanetPreset.MARS_LIKE);

        H3Cell c = new H3Cell();
        c.setH3Index(0x841f36bffffffffL);
        c.setLatitude(41.9);
        c.setLongitude(12.5);
        c.setElevation(200.0);
        c.setBiome(Biome.DESERT);
        c.setPopulation(5_000);

        List<Polity> nations = new ArrayList<>();
        H3BufferAndEventCoordinator.initializePoliticalEntities(List.of(c), nations, mars);
        assertTrue(nations.isEmpty(),
                "Earth historical polities from HistoricalStateRegistry must NEVER spawn on non-Earth planets");
    }
}
