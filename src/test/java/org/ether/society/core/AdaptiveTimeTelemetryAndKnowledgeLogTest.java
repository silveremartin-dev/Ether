/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.FullTelemetryStreamWriter;
import org.ether.society.analytics.HistorySnapshot;
import org.ether.society.core.dod.NetworkFlowKernel;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.events.ActiveEvent;
import org.ether.society.model.PhysicalUnitsHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verification tests for:
 * 1. Severity-aware quantized {@link AdaptiveTimeStepController} (epidemic/cataclysm zoom-in, minor event ignore, hysteresis, pre-braking).
 * 2. Always-on lossless {@link FullTelemetryStreamWriter} (.csv.gz with variable dtDays &amp; dynamic custom metrics).
 * 3. Canonical O(1) log-space knowledge law ({@code float[] informationBitsLog}) and SI unit conversions.
 */
class AdaptiveTimeTelemetryAndKnowledgeLogTest {

    @Test
    @DisplayName("AdaptiveTimeStepController ignores frequent minor events, zooms to 1 day on epidemics/cataclysms, and pre-brakes")
    void testAdaptiveTimeStepSeverityHysteresisAndPreBraking() {
        ActiveEvent minorFlood = new ActiveEvent("F1", "Local Flood", "FLOOD", 45.0, 2.0, 1200, 3, 10, 20.0, 5.2, 30);
        ActiveEvent chronicle = new ActiveEvent("C1", "Milestone", "ACHIEVEMENT", 45.0, 2.0, 1200, 3, 10, 20.0, 9.0, 1);
        ActiveEvent majorWar = new ActiveEvent("W1", "Continental War", "WAR", 48.0, 10.0, 1618, 4, 1, 30.0, 7.5, 365);
        ActiveEvent plague = new ActiveEvent("P1", "Black Death", "PANDEMIC", 44.0, 11.0, 1347, 9, 1, 30.0, 7.2, 365);
        ActiveEvent nuclear = new ActiveEvent("N1", "Nuclear Strike", "NUCLEAR", 40.0, -74.0, 2030, 1, 1, 30.0, 9.5, 30);

        assertEquals(AdaptiveTimeStepController.ShockSeverity.NONE, AdaptiveTimeStepController.classifyEventSeverity(minorFlood));
        assertEquals(AdaptiveTimeStepController.ShockSeverity.NONE, AdaptiveTimeStepController.classifyEventSeverity(chronicle));
        assertEquals(AdaptiveTimeStepController.ShockSeverity.MAJOR_CRISIS, AdaptiveTimeStepController.classifyEventSeverity(majorWar));
        assertEquals(AdaptiveTimeStepController.ShockSeverity.ACUTE_EPIDEMIC, AdaptiveTimeStepController.classifyEventSeverity(plague));
        assertEquals(AdaptiveTimeStepController.ShockSeverity.EXTREME_CATACLYSM, AdaptiveTimeStepController.classifyEventSeverity(nuclear));

        AdaptiveTimeStepController ctrl = new AdaptiveTimeStepController();
        ctrl.setEnabled(true);
        ctrl.setRungBounds(0, 7);

        // Step up to 25-year rung under calm dynamics
        for (int i = 0; i < 40; i++) {
            ctrl.evaluateNextStep(AdaptiveTimeStepController.ShockSeverity.NONE, Double.POSITIVE_INFINITY, 0.0001, 0.0001, 0.0001);
        }
        assertEquals(7, ctrl.getCurrentRungIndex(), "Should reach 25-year rung under calm Pleistocene drift");

        // Minor frequent event must NOT drop the time step
        ctrl.evaluateNextStep(AdaptiveTimeStepController.resolveMaxSeverity(List.of(minorFlood, chronicle)),
                Double.POSITIVE_INFINITY, 0.0001, 0.0001, 0.0001);
        assertEquals(7, ctrl.getCurrentRungIndex(), "Minor local events must not force zoom-in");

        // Pre-braking ahead of a scheduled major scenario event in 30 years (25 yr > 0.5 * 30 yr)
        ctrl.evaluateNextStep(AdaptiveTimeStepController.ShockSeverity.NONE, 30.0, 0.0001, 0.0001, 0.0001);
        assertEquals(6, ctrl.getCurrentRungIndex(), "Should pre-brake one rung ahead of upcoming scheduled event");

        // Epidemic snaps immediately to 1 day (rung 0) and holds via hysteresis
        SimulationTimeStep epiStep = ctrl.evaluateNextStep(
                AdaptiveTimeStepController.ShockSeverity.ACUTE_EPIDEMIC, Double.POSITIVE_INFINITY, 0.01, 0.01, 0.0);
        assertEquals(0, ctrl.getCurrentRungIndex(), "Acute epidemic must zoom to 1-day rung");
        assertEquals(1.0, epiStep.dtDays(), 1e-6);

        // During hysteresis hold (first 6 calm ticks), must remain at rung 0
        for (int i = 0; i < 6; i++) {
            ctrl.evaluateNextStep(AdaptiveTimeStepController.ShockSeverity.NONE, Double.POSITIVE_INFINITY, 0.0001, 0.0001, 0.0001);
        }
        assertEquals(0, ctrl.getCurrentRungIndex(), "Hysteresis must prevent immediate yo-yo step-up");
    }

    @Test
    @DisplayName("FullTelemetryStreamWriter streams lossless tick-by-tick CSV.GZ with variable dtDays and custom metrics")
    void testFullTelemetryStreamWriter(@TempDir Path tempDir) throws IOException {
        Path gzPath = tempDir.resolve("telemetry_full.csv.gz");
        try (FullTelemetryStreamWriter writer = new FullTelemetryStreamWriter(gzPath)) {
            HistorySnapshot s0 = new HistorySnapshot(1800, 0, 1_000_000_000L, 1e9, 2e12, 32.0, 0.42, 2.1,
                    500_000.0, 0.55, 58.0, 12.0, 700.0, 22.0, 30.0, 500.0, 0.5, 10.0, 60.0,
                    2.0, 4500.0, 18000.0, 5.2, 40, 0.25, Map.of("customGini", 0.41));
            HistorySnapshot s1 = new HistorySnapshot(1800, 1, 1_001_000_000L, 1.01e9, 2.01e12, 32.1, 0.42, 2.11,
                    502_000.0, 0.55, 58.1, 12.0, 705.0, 22.1, 30.1, 505.0, 0.5, 10.0, 60.0,
                    2.0, 4499.0, 17995.0, 5.2, 40, 0.25, Map.of("customGini", 0.415, "midRunFormula", 3.14));

            writer.appendRow(0L, 1, 30.4375, s0);
            writer.appendRow(1L, 1, 1.0, s1); // Adaptive zoom-in to 1 day
            assertEquals(2L, writer.getRowsWritten());
        }

        assertTrue(Files.exists(gzPath));
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(gzPath)), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
            }
        }
        assertEquals(3, lines.size(), "Header + 2 data rows");
        assertTrue(lines.get(0).startsWith("tick,year,month,day,dtDays,"));
        assertTrue(lines.get(0).contains("customGini"));
        assertTrue(lines.get(1).startsWith("0,1800,0,1,30.4375,1000000000,"));
        assertTrue(lines.get(2).startsWith("1,1800,1,1,1,1001000000,"));
        assertTrue(lines.get(2).contains("midRunFormula=3.14"));
    }

    @Test
    @DisplayName("Canonical O(1) informationBitsLog supports SI roundtrip and evolves cleanly without 1e7 saturation")
    void testInformationBitsLogLawAndConversions() {
        double basal = 1000.0;
        double logNats = PhysicalUnitsHelper.informationBitsToLogNats(999_000.0, basal);
        assertEquals(Math.log(1000.0), logNats, 1e-6);
        assertEquals(3.0, PhysicalUnitsHelper.informationLogNatsToLog10Ratio(logNats), 1e-6);
        assertEquals(999_000.0, PhysicalUnitsHelper.informationLogNatsToBits(logNats, basal), 1.0);

        WorldBuffer wb = new WorldBuffer(2);
        wb.getHumanPopulation()[0] = 500_000.0f;
        wb.getElevation()[0] = 100.0f;
        wb.getHumanCapital()[0] = 12.0f;
        wb.getCapitalConverter()[0] = 5.0e8f;
        wb.getConverterPowerDensity()[0] = 5_000.0f; // Post-industrial high power density
        wb.getUsefulWorkFlux()[0] = 1.0e8f;
        wb.getInformationBitsLog()[0] = 10.0f;

        NetworkFlowKernel kernel = new NetworkFlowKernel();
        for (int t = 0; t < 20; t++) {
            kernel.tickWithDtYears(wb, 1.0);
        }
        assertTrue(wb.getInformationBitsLog()[0] > 10.0f,
                "High-psi connected cell must grow informationBitsLog smoothly in O(1), got " + wb.getInformationBitsLog()[0]);
        assertTrue(Float.isFinite(wb.getInformationBitsLog()[0]));
        assertTrue(wb.getInformationBits()[0] > 0.0f && Float.isFinite(wb.getInformationBits()[0]));
    }

    @Test
    @DisplayName("Cross-resolution H3 2D map comparison transparently aggregates finer mesh to parent resolution")
    void testCrossResolutionH3CellComparison() {
        org.ether.society.h3.H3Service h3 = org.ether.society.h3.H3Service.getInstance();
        long parent1 = h3.getH3().latLngToCell(48.85, 2.35, 3);
        long parent2 = h3.getH3().latLngToCell(35.68, 139.65, 3);
        long parent3 = h3.getH3().latLngToCell(-33.86, 151.21, 3);

        List<org.ether.society.database.H3Cell> coarse = List.of(
                makeCell(parent1, 48.85, 2.35, 18.0),
                makeCell(parent2, 35.68, 139.65, 24.0),
                makeCell(parent3, -33.86, 151.21, 12.0));

        List<org.ether.society.database.H3Cell> fine = new ArrayList<>();
        for (long child : h3.getH3().cellToChildren(parent1, 4)) fine.add(makeCell(child, 48.85, 2.35, 18.0));
        for (long child : h3.getH3().cellToChildren(parent2, 4)) fine.add(makeCell(child, 35.68, 139.65, 24.0));
        for (long child : h3.getH3().cellToChildren(parent3, 4)) fine.add(makeCell(child, -33.86, 151.21, 12.0));

        var res = org.ether.society.analytics.CellularMapComparisonMetrics.compareCellsToCells(coarse, fine, "temperature");
        assertTrue(res.getPearsonR() > 0.99, "Cross-resolution Res-3 vs Res-4 identical temperature field must have r > 0.99, got " + res.getPearsonR());
        assertTrue(res.getSsim() > 0.99, "Cross-resolution SSIM must be > 0.99, got " + res.getSsim());
    }

    @Test
    @DisplayName("Custom planet Hadley/Ferrel wind bands scale with planetary rotation period (Held & Hou 1980)")
    void testRotationScaledHadleyWinds() {
        long h3At28Deg = org.ether.society.h3.H3Service.getInstance().getH3().latLngToCell(28.0, 0.0, 3);
        WorldBuffer fastPlanet = new WorldBuffer(1);
        fastPlanet.getH3Indexes()[0] = h3At28Deg;
        fastPlanet.getElevation()[0] = -100.0f; // Ocean (unattenuated)
        fastPlanet.getRainfall()[0] = 800.0f;
        org.ether.society.data.StaticGeophysicsRasterLoader.populateProceduralFromWorldBuffer(fastPlanet, 12.0);

        WorldBuffer slowPlanet = new WorldBuffer(1);
        slowPlanet.getH3Indexes()[0] = h3At28Deg;
        slowPlanet.getElevation()[0] = -100.0f;
        slowPlanet.getRainfall()[0] = 800.0f;
        org.ether.society.data.StaticGeophysicsRasterLoader.populateProceduralFromWorldBuffer(slowPlanet, 96.0);

        // At 28 deg lat: fast 12h planet has Hadley edge ~22.6 deg -> westerlies (u > 0); slow 96h planet has Hadley edge ~64 deg -> easterlies (u < 0)
        assertTrue(fastPlanet.getPrevailingWindU()[0] > 0.0f,
                "Fast-rotating Super-Earth (12h) must already be in Ferrel westerlies at 28 deg lat, got " + fastPlanet.getPrevailingWindU()[0]);
        assertTrue(slowPlanet.getPrevailingWindU()[0] < 0.0f,
                "Slow-rotating planet (96h) must remain in tropical Hadley easterlies at 28 deg lat, got " + slowPlanet.getPrevailingWindU()[0]);
    }

    private static org.ether.society.database.H3Cell makeCell(long h3Idx, double lat, double lng, double tempC) {
        org.ether.society.database.H3Cell c = new org.ether.society.database.H3Cell();
        c.setH3Index(h3Idx);
        c.setLatitude(lat);
        c.setLongitude(lng);
        c.setTemperature(tempC);
        return c;
    }
}
