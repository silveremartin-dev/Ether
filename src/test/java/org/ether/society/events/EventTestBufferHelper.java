/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Test-only bridge converting mock {@link H3Cell} fixtures into DOD {@link WorldBuffer} instances
 * so event and contingency tests exercise the canonical 100% DoD {@link EventSystem} API directly.
 */
public final class EventTestBufferHelper {

    private static final byte DEFAULT_LAND_BIOME = (byte) Biome.PLAINS.ordinal();

    private EventTestBufferHelper() {}

    public static WorldBuffer fromCells(List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) {
            return new WorldBuffer(0);
        }
        int n = cells.size();
        WorldBuffer wb = new WorldBuffer(n);
        for (int i = 0; i < n; i++) {
            H3Cell c = cells.get(i);
            if (c == null) continue;
            wb.getH3Indexes()[i] = c.getH3Index() != null ? c.getH3Index() : (1_000_000L + i);
            wb.getCellAreaKm2Array()[i] = (float) org.ether.society.model.SpatialSurfaceHelper.CANONICAL_EARTH_RES4_AREA_KM2;
            wb.getLatitudes()[i] = c.getLatitude() != null ? c.getLatitude().floatValue() : 0.0f;
            wb.getLongitudes()[i] = c.getLongitude() != null ? c.getLongitude().floatValue() : 0.0f;
            wb.getBiomes()[i] = c.getBiome() != null ? (byte) c.getBiome().ordinal() : DEFAULT_LAND_BIOME;
            wb.getElevation()[i] = c.getElevation() != null ? c.getElevation().floatValue() : 100.0f;
            wb.getTemperature()[i] = c.getTemperature() != null ? c.getTemperature().floatValue() : 15.0f;
            wb.getRainfall()[i] = c.getRainfall() != null ? c.getRainfall().floatValue() : 800.0f;
            wb.getHumanPopulation()[i] = c.getPopulation() != null ? c.getPopulation().floatValue()
                    : (c.getHumanPopulation() != null ? c.getHumanPopulation().floatValue() : 0.0f);
            wb.getResourceCapital()[i] = c.getResourceCapital() != null ? c.getResourceCapital().floatValue() : 0.0f;
            wb.getFoodResource()[i] = c.getFoodResource() != null ? c.getFoodResource().floatValue() : 0.0f;
            wb.getWaterResource()[i] = c.getWaterResource() != null ? c.getWaterResource().floatValue() : 100.0f;
            wb.getGiniIndex()[i] = c.getGiniIndex() != null ? c.getGiniIndex().floatValue() : 0.30f;
            wb.getMetalResource()[i] = (c.getResourceMetal() != null && c.getResourceMetal() > 0.0) ? c.getResourceMetal().floatValue() : 100_000.0f;
            wb.getWoodResource()[i] = (c.getWoodResource() != null && c.getWoodResource() > 0.0) ? c.getWoodResource().floatValue() : 100_000.0f;
            if (wb.getFluxPressure() != null) {
                wb.getFluxPressure()[i] = c.getMovementFriction() != null ? c.getMovementFriction().floatValue() : 1.0f;
            }
        }
        return wb;
    }

    public static List<Polity> extractPolities(List<H3Cell> cells) {
        if (cells == null || cells.isEmpty()) return List.of();
        Map<Long, Integer> h3ToSlot = new HashMap<>(cells.size() * 2);
        Set<Polity> polities = new LinkedHashSet<>();
        for (int i = 0; i < cells.size(); i++) {
            H3Cell c = cells.get(i);
            if (c == null) continue;
            if (c.getH3Index() == null || c.getH3Index() == 0L) {
                c.setH3Index(1_000_000L + i);
            }
            h3ToSlot.put(c.getH3Index(), i);
            if (c.getOwner() != null) {
                Polity owner = c.getOwner();
                if (!owner.getTerritory().contains(c)) {
                    owner.addCell(c);
                }
                polities.add(owner);
            }
        }
        for (Polity p : polities) {
            p.syncBufferIndices(h3ToSlot);
        }
        return new ArrayList<>(polities);
    }

    public static void checkEvents(EventSystem sys, int year, int month, int day, long totalPop, double totalFood, List<H3Cell> cells) {
        WorldBuffer wb = fromCells(cells);
        List<Polity> polities = extractPolities(cells);
        sys.checkEvents(year, month, day, totalPop, totalFood, wb, null, polities);
        if (cells != null && !cells.isEmpty()) {
            for (int i = 0; i < cells.size(); i++) {
                H3Cell c = cells.get(i);
                if (c == null) continue;
                c.setPopulation(Math.max(0, Math.round(wb.getHumanPopulation()[i])));
                c.setHumanPopulation((double) wb.getHumanPopulation()[i]);
                c.setResourceCapital((double) wb.getResourceCapital()[i]);
                c.setFoodResource((double) wb.getFoodResource()[i]);
                c.setTemperature((double) wb.getTemperature()[i]);
                if (wb.getFluxPressure() != null) {
                    c.setMovementFriction((double) wb.getFluxPressure()[i]);
                }
            }
        }
    }
}
