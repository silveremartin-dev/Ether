/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies exact {@code (year, month, day)} temporal trigger boundaries across
 * {@link EventSystem}, {@link HistoricalIntervention}, and {@link HistoricalEvent},
 * ensuring zero pre-startYear backfill, zero off-by-one-month drift (0-based sim month vs 1-based catalog),
 * zero missed events on multi-day/monthly/annual steps, and single-application Polity updates.
 */
public class EventSystemTemporalTriggerTest {

    @Test
    @DisplayName("HistoricalIntervention exact (year, month, day) activation, non-early trigger, and expiration")
    void testHistoricalInterventionExactYearMonthDayBounds() {
        // Intervention starting June 15, Year 100 CE for 10 years -> active [100-06-15, 110-06-15)
        HistoricalIntervention hi = new HistoricalIntervention(
                "TEST_JUNE_15", "June Reform", "Mid-year reform",
                100, 10, 41.9, 12.5, 500.0, LeaderArchetype.INSTITUTIONAL_REFORMER, 7.0);
        hi.setMonthStart(6); // June (1-based)
        hi.setDayStart(15);

        // 0-based simulation months: 4 = May, 5 = June, 6 = July
        assertFalse(hi.isDue(99, 11, 31), "Must NOT trigger in Dec of Year 99");
        assertFalse(hi.isDue(100, 4, 30), "Must NOT trigger in May (simMonth=4) of Year 100");
        assertFalse(hi.isDue(100, 5, 14), "Must NOT trigger on June 14 (simMonth=5, day=14)");

        // Exact date and immediately after (e.g. monthly tick jumping from June 1 to July 1)
        assertTrue(hi.isDue(100, 5, 15), "MUST trigger on exact June 15 (simMonth=5, day=15)");
        assertTrue(hi.isDue(100, 6, 1), "MUST trigger on July 1 (simMonth=6, day=1) when step jumps over June 15");
        assertTrue(hi.isActive(105, 0, 1), "MUST remain active mid-duration");
        assertFalse(hi.isExpired(110, 5, 14), "Must NOT expire on June 14, Year 110");
        assertTrue(hi.isExpired(110, 5, 15), "MUST expire on June 15, Year 110");
        assertFalse(hi.isActive(110, 5, 15), "Must NOT be active after expiration");
    }

    @Test
    @DisplayName("EventSystem never backfills historical milestones prior to scenario startDateYear")
    void testNoPreStartYearBackfill() {
        EventSystem es = new EventSystem();
        Scenario roman = new Scenario();
        roman.setStartDateYear(0);
        roman.setEndDateYear(200);
        es.setScenario(roman);
        es.setEnableHistoricalMilestones(true);
        es.setEnableEarthHistoricalLeaders(false);
        es.setEnableProceduralLeaders(false);
        es.setEnableRandomEvents(false);

        List<H3Cell> cells = List.of(createCell(41.9, 12.5, 10_000, null));
        // Tick 1: Year 0, Month 0 (Jan), Day 15
        EventTestBufferHelper.checkEvents(es, 0, 0, 15, 10_000L, 50_000.0, cells);

        for (ActiveEvent evt : es.getChronicleHistory()) {
            assertTrue(evt.getYear() >= 0, "Prehistoric event leaked at Year 0: " + evt.getTitle());
            assertFalse(evt.getTitle().contains("Schöningen") || evt.getTitle().contains("Chauvet")
                            || evt.getTitle().contains("Lascaux") || evt.getTitle().contains("Göbekli"),
                    "Pre-startYear milestone must never fire at Year 0: " + evt.getTitle());
        }
    }

    @Test
    @DisplayName("Polity institutional deltas apply ONCE per Polity per tick regardless of cell count (Contract 3)")
    void testPolityDeltaNotMultipliedByCellCount() {
        EventSystem es = new EventSystem();
        es.setEnableHistoricalMilestones(false);
        es.setEnableEarthHistoricalLeaders(false);
        es.setEnableProceduralLeaders(false);
        es.setEnableRandomEvents(false);

        H3Cell capitalCell = createCell(41.9, 12.5, 1000, null);
        Polity rome = new Polity("Rome", 0xCC0000, capitalCell);
        rome.setAsabiyyah(0.50);
        rome.setPoliticalInstability(0.50);

        // 500 cells inside the leader's radius all owned by the SAME Polity
        List<H3Cell> cells = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            cells.add(createCell(41.9, 12.5, 1000, rome));
        }

        HistoricalIntervention hi = new HistoricalIntervention(
                "TEST_POLITY_ONCE", "Reform", "Test",
                10, 10, 41.9, 12.5, 500.0, LeaderArchetype.INSTITUTIONAL_REFORMER, 7.0);
        hi.setAsabiyyahDelta(0.24);
        hi.setPoliticalInstabilityDelta(-0.24);
        es.injectCustomIntervention(hi);

        // Execute 1 tick at Year 10, Jan (simMonth=0), Day 1
        EventTestBufferHelper.checkEvents(es, 10, 0, 1, 500_000L, 1_000_000.0, cells);

        // Over 10 years * 12 = 120 monthly ticks, 1 tick should shift by +0.24 / 120 = +0.002 (NOT 500 * 0.02 = saturated 1.0!)
        assertEquals(0.502, rome.getAsabiyyah(), 1e-4, "Asabiyyah must shift once per Polity, not 500x");
        assertEquals(0.498, rome.getPoliticalInstability(), 1e-4, "Instability must shift once per Polity, not 500x");
    }

    private static H3Cell createCell(double lat, double lng, int pop, Polity owner) {
        H3Cell c = new H3Cell();
        c.setLatitude(lat);
        c.setLongitude(lng);
        c.setBiome(Biome.PLAINS);
        c.setPopulation(pop);
        c.setOwner(owner);
        return c;
    }
}
