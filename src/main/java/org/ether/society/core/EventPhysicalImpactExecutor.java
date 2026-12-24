/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.ThermodynamicMigrationEngine;
import org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine;
import org.ether.society.i18n.I18n;
import org.ether.society.model.Biome;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.ether.society.core.EventCellularShockHelper.*;

/**
 * <h1>EventPhysicalImpactExecutor</h1>
 * <p>
 * Centralized, fully headless, 100% DoD physical execution engine for planetary events,
 * astronomical forcings, cataclysms, and ecological shocks operating directly on
 * {@link WorldBuffer} and {@link AgentBuffer}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
public final class EventPhysicalImpactExecutor {

    private static final byte BIOME_OCEAN = (byte) Biome.OCEAN.ordinal();
    private static final byte BIOME_DEEP_OCEAN = (byte) Biome.DEEP_OCEAN.ordinal();
    private static final byte BIOME_GLACIER = (byte) Biome.GLACIER.ordinal();
    private static final byte BIOME_SNOW = (byte) Biome.SNOW.ordinal();
    private static final byte BIOME_TUNDRA = (byte) Biome.TUNDRA.ordinal();
    private static final byte BIOME_DESERT = (byte) Biome.DESERT.ordinal();

    private EventPhysicalImpactExecutor() {
        // Static headless utility class
    }

    /**
     * Checks whether slot {@code i} in {@link WorldBuffer} is an oceanic water cell.
     */
    public static boolean isWaterSlot(WorldBuffer wb, int i) {
        byte[] biomes = wb.getBiomes();
        if (biomes != null) {
            byte b = biomes[i];
            return b == BIOME_OCEAN || b == BIOME_DEEP_OCEAN;
        }
        float[] elev = wb.getElevation();
        return elev != null && elev[i] < 0.0f;
    }

    /**
     * Checks whether slot {@code i} in {@link WorldBuffer} is coastal (low elevation or bordering an ocean slot).
     */
    public static boolean isCoastalSlot(WorldBuffer wb, int i) {
        if (isWaterSlot(wb, i)) return false;
        float[] elev = wb.getElevation();
        if (elev != null && elev[i] <= 25.0f) return true;
        int[] neighbors = wb.getNeighborIndexes();
        byte[] biomes = wb.getBiomes();
        if (neighbors != null && biomes != null) {
            int n = wb.getCapacity();
            int base = i * 6;
            if (base + 5 < neighbors.length) {
                for (int k = 0; k < 6; k++) {
                    int nb = neighbors[base + k];
                    if (nb >= 0 && nb < n && (biomes[nb] == BIOME_OCEAN || biomes[nb] == BIOME_DEEP_OCEAN)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Finds the nearest simulation cell to the specified latitude and longitude coordinates (UI god-mode helper).
     */
    public static H3Cell findNearestCell(List<H3Cell> cells, double lat, double lng) {
        if (cells == null || cells.isEmpty()) return null;
        H3Cell nearest = null;
        double minD = Double.MAX_VALUE;
        for (H3Cell c : cells) {
            if (c == null) continue;
            double d = Math.hypot(c.getLatitudeOr(0.0) - lat, c.getLongitudeOr(0.0) - lng);
            if (d < minD) {
                minD = d;
                nearest = c;
            }
        }
        return nearest;
    }

    /**
     * Checks if the event type is strictly terrestrial (cannot originate in open ocean).
     */
    public static boolean isTerrestrialEventType(String type) {
        if (type == null) return false;
        String u = type.toUpperCase(Locale.ROOT);
        return u.contains("EARTHQUAKE") || u.contains("VOLCANO") || u.contains("FLOOD")
                || u.contains("DROUGHT") || u.contains("HEATWAVE") || u.contains("LOCUST")
                || u.contains("CROP_BLIGHT") || u.contains("BLIGHT") || u.contains("WILDLIFE")
                || u.contains("WILDFIRE");
    }

    /**
     * Checks if the event type requires oceanic or coastal coordinates.
     */
    public static boolean isOceanicEventType(String type) {
        if (type == null) return false;
        String u = type.toUpperCase(Locale.ROOT);
        return u.contains("TSUNAMI") || u.contains("FISHERY")
                || u.contains("CYCLONE") || u.contains("HURRICANE") || u.contains("TYPHOON");
    }

    /**
     * Checks if slot {@code i} of {@link WorldBuffer} is bioclimatically and geographically plausible for an event type.
     */
    public static boolean isBioclimaticallyPlausible(String upperType, WorldBuffer wb, int i) {
        if (wb == null || upperType == null) return true;

        double lat = Math.abs(wb.getLatitude(i));
        double temp = wb.getTemperature() != null ? wb.getTemperature()[i] : 15.0;
        byte biome = wb.getBiomes() != null ? wb.getBiomes()[i] : 0;
        double elev = wb.getElevation() != null ? wb.getElevation()[i] : 0.0;
        boolean isWater = biome == BIOME_OCEAN || biome == BIOME_DEEP_OCEAN;
        boolean isCoastal = !isWater && (elev <= 25.0 || isCoastalSlot(wb, i));

        if (upperType.contains("LOCUST")) {
            if (isWater || lat > 45.0 || temp < 10.0) return false;
            return biome != BIOME_GLACIER && biome != BIOME_SNOW && biome != BIOME_TUNDRA;
        }
        if (upperType.contains("FISHERY")) {
            if (!isWater && !isCoastal) return false;
            return isWater || elev <= 150.0;
        }
        if (upperType.contains("TSUNAMI")) {
            return isWater || isCoastal || elev <= 35.0;
        }
        if (upperType.contains("CROP_BLIGHT") || upperType.contains("BLIGHT")) {
            if (isWater) return false;
            if (biome == BIOME_GLACIER || biome == BIOME_SNOW || biome == BIOME_DESERT) {
                return wb.getBiomassAgriculture() != null && wb.getBiomassAgriculture()[i] > 5.0f;
            }
            return true;
        }
        if (upperType.contains("WILDLIFE")) {
            return !isWater;
        }
        if (upperType.contains("CYCLONE") || upperType.contains("HURRICANE") || upperType.contains("TYPHOON")) {
            if (lat < 4.0 || lat > 42.0) return false;
            return isWater || isCoastal || elev <= 400.0;
        }
        if (upperType.contains("WILDFIRE")) {
            if (isWater || biome == BIOME_GLACIER || biome == BIOME_SNOW) return false;
            return wb.getBiomassNatural() != null && wb.getBiomassNatural()[i] > 5.0f;
        }
        return true;
    }

    /**
     * Executes physical, climatic, epidemiological, or infrastructural forcing across the DOD grid.
     */
    public static void executeEventForcing(
            H3SimulationEngine engine,
            String type,
            String name,
            double mag,
            double lat,
            double lng,
            double depth,
            double radiusKm,
            int durationDays) {
        if (engine == null || engine.getWorldBuffer() == null || type == null) {
            return;
        }
        applyPhysicalForcingToGrid(
                engine.getWorldBuffer(),
                engine.getAgentBuffer(),
                engine.getNations(),
                type,
                name,
                mag,
                lat,
                lng,
                depth,
                radiusKm,
                durationDays
        );
    }

    /**
     * Applies physical forcing directly to DOD {@link WorldBuffer} and {@link AgentBuffer} (100% DoD).
     * Fully headless: zero dependency on JavaFX, GUI, or {@link H3Cell} copies.
     */
    public static void applyPhysicalForcingToGrid(
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            List<Polity> nations,
            String type,
            String name,
            double mag,
            double lat,
            double lng,
            double depth,
            double radiusKm,
            int durationDays) {

        if (worldBuffer == null || worldBuffer.getCapacity() == 0 || type == null) return;

        String upperType = type.toUpperCase(Locale.ROOT);
        String lowerName = name != null ? name.toLowerCase(Locale.ROOT) : "";
        int totalCells = worldBuffer.getCapacity();

        double effectiveRadiusKm = radiusKm > 0.0 ? radiusKm : calculateDefaultRadiusKm(upperType, lowerName, mag);

        applyAtmosphericGlobalForcing(upperType, mag, durationDays, lat, lng);

        float[] cellSurvival = null;
        double totalEventDeaths = 0.0;
        boolean anyAgentMortality = false;
        var seirMod = org.ether.society.core.engine.SimulationEngineRegistry.getInstance().getEngine("SpatialMetapopulationSEIREngine");
        SpatialMetapopulationSEIREngine seirEngine = (seirMod instanceof SpatialMetapopulationSEIREngine s) ? s : null;

        Polity[] slotOwners = null;
        if (upperType.startsWith("LEADER_") && nations != null && !nations.isEmpty()) {
            slotOwners = new Polity[totalCells];
            for (Polity p : nations) {
                if (p == null) continue;
                int[] slots = p.getTerritoryBufferIndices();
                if (slots == null) continue;
                for (int slot : slots) {
                    if (slot >= 0 && slot < totalCells) slotOwners[slot] = p;
                }
            }
        }

        float[] popArr = worldBuffer.getHumanPopulation();
        double safeDepth = Math.max(0.0, depth);
        for (int i = 0; i < totalCells; i++) {
            double distKm = ThermodynamicMigrationEngine.calculateHaversineDistance(
                    worldBuffer.getLatitude(i), worldBuffer.getLongitude(i), lat, lng);
            double distance3dKm = Math.hypot(distKm, safeDepth);

            if (distance3dKm <= effectiveRadiusKm) {
                if (!isBioclimaticallyPlausible(upperType, worldBuffer, i)) {
                    continue;
                }
                double attenuation = Math.max(0.0, 1.0 - (distance3dKm / effectiveRadiusKm));
                int prevPop = popArr != null ? Math.max(0, Math.round(popArr[i])) : 0;
                Polity owner = slotOwners != null ? slotOwners[i] : null;

                int lostPop = applyCellularShock(worldBuffer, i, upperType, lowerName, mag, attenuation, prevPop, seirEngine, owner);

                if (lostPop > 0 && prevPop > 0 && popArr != null) {
                    int remaining = Math.max(0, prevPop - lostPop);
                    totalEventDeaths += (prevPop - remaining);
                    popArr[i] = remaining;

                    if (agentBuffer != null) {
                        if (cellSurvival == null) {
                            cellSurvival = new float[totalCells];
                            Arrays.fill(cellSurvival, 1.0f);
                        }
                        cellSurvival[i] = (float) remaining / (float) prevPop;
                        anyAgentMortality = true;
                    }
                }
            }
        }

        if (totalEventDeaths > 0.0 && worldBuffer.getMortalityLedger() != null) {
            var shockType = org.ether.society.model.PhysicalShockType.fromString(upperType);
            switch (shockType) {
                case PANDEMIC -> worldBuffer.getMortalityLedger().recordEpidemicSeirDeaths(totalEventDeaths);
                case WAR, NUCLEAR_STRIKE, NUCLEAR_WINTER -> worldBuffer.getMortalityLedger().recordWarfareCollateralDeaths(totalEventDeaths);
                case FAMINE, DROUGHT, LOCUST_SWARM, CROP_BLIGHT -> worldBuffer.getMortalityLedger().recordFamineCaloricDeaths(totalEventDeaths);
                default -> worldBuffer.getMortalityLedger().recordNaturalBaselineDeaths(totalEventDeaths);
            }
        }

        if (anyAgentMortality && agentBuffer != null && cellSurvival != null) {
            int cap = agentBuffer.getActiveSlotLimit();
            int[] hexIds = agentBuffer.getHexIds();
            float[] mass = agentBuffer.getMass();
            float[] deaths = agentBuffer.getDeaths();
            float invDt = (float) (1.0 / Math.max(1e-4, worldBuffer.getLastTickDtYears() > 0.0 ? worldBuffer.getLastTickDtYears() : (1.0 / 12.0)));
            for (int a = 0; a < cap; a++) {
                int hId = hexIds[a];
                if (hId >= 0 && hId < totalCells && mass[a] > 0.0f) {
                    float surv = cellSurvival[hId];
                    if (surv < 1.0f) {
                        float oldM = mass[a];
                        float newM = oldM * surv;
                        mass[a] = newM;
                        deaths[a] += (oldM - newM) * invDt;
                    }
                }
            }
        }
    }

    /**
     * Executes localized terraforming brush outcome across cells in headless mode.
     */
    public record HeadlessBrushOutcome(H3Cell cell, String type, String title, String description, double magnitude) {}

    public static HeadlessBrushOutcome applyTerraformBrush(List<H3Cell> cells, WorldBuffer worldBuffer, int selectedIdx, double lat, double lng) {
        H3Cell nearest = findNearestCell(cells, lat, lng);
        if (nearest == null) return null;
        int nearestIdx = cells != null ? cells.indexOf(nearest) : -1;
        boolean hasSlot = worldBuffer != null && nearestIdx >= 0 && nearestIdx < worldBuffer.getCapacity();

        String brushType;
        String brushTitle;
        String brushDesc;
        double brushMag;
        double nLat = nearest.getLatitudeOr(0.0);
        double nLng = nearest.getLongitudeOr(0.0);

        switch (selectedIdx) {
            case 0 -> {
                double newPop = (hasSlot ? worldBuffer.getHumanPopulation()[nearestIdx] : nearest.getPopulationOr(0)) + 50000.0;
                nearest.setPopulation((int) Math.round(newPop));
                nearest.setHumanPopulation(newPop);
                if (hasSlot) worldBuffer.getHumanPopulation()[nearestIdx] = (float) newPop;
                brushType = "POP_BOOST";
                brushTitle = I18n.getOrDefault("godmode.brush.pop", "Population Boost (+50,000)");
                brushDesc = String.format(Locale.ROOT, "Added +50,000 inhabitants at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 50000.0;
            }
            case 1 -> {
                double newFood = (hasSlot ? worldBuffer.getFoodResource()[nearestIdx] : (nearest.getFoodResource() != null ? nearest.getFoodResource() : 0.0)) + 500.0;
                nearest.setFoodResource(newFood);
                if (hasSlot) worldBuffer.getFoodResource()[nearestIdx] = (float) newFood;
                brushType = "AGRI_BOOST";
                brushTitle = I18n.getOrDefault("godmode.brush.agri", "Agricultural Injection (+500 GJ)");
                brushDesc = String.format(Locale.ROOT, "Injected +500 GJ food stock at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 500.0;
            }
            case 2 -> {
                double newAquifer = (hasSlot && worldBuffer.getFreshwaterAquifer() != null
                        ? worldBuffer.getFreshwaterAquifer()[nearestIdx]
                        : (nearest.getFreshwaterAquifer() != null ? nearest.getFreshwaterAquifer() : 0.0)) + 2000.0;
                nearest.setFreshwaterAquifer(newAquifer);
                if (hasSlot && worldBuffer.getFreshwaterAquifer() != null) worldBuffer.getFreshwaterAquifer()[nearestIdx] = (float) newAquifer;
                if (hasSlot && worldBuffer.getWaterResource() != null) worldBuffer.getWaterResource()[nearestIdx] += 200.0f;
                brushType = "WATER_RECHARGE";
                brushTitle = I18n.getOrDefault("godmode.brush.water", "Aquifer Recharge (+2,000 m³)");
                brushDesc = String.format(Locale.ROOT, "Recharged freshwater aquifer (+2,000 m³) at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 2000.0;
            }
            case 3 -> {
                double newTemp = (hasSlot ? worldBuffer.getTemperature()[nearestIdx] : nearest.getTemperatureOr(15.0)) + 10.0;
                nearest.setTemperature(newTemp);
                if (hasSlot) worldBuffer.getTemperature()[nearestIdx] = (float) newTemp;
                brushType = "HEAT_INJECTION";
                brushTitle = I18n.getOrDefault("godmode.brush.heat", "Local Heatwave (+10.0°C)");
                brushDesc = String.format(Locale.ROOT, "Local thermal rise (+10.0°C) at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 10.0;
            }
            case 4 -> {
                double newTemp = (hasSlot ? worldBuffer.getTemperature()[nearestIdx] : nearest.getTemperatureOr(15.0)) - 10.0;
                nearest.setTemperature(newTemp);
                if (hasSlot) worldBuffer.getTemperature()[nearestIdx] = (float) newTemp;
                brushType = "COLD_INJECTION";
                brushTitle = I18n.getOrDefault("godmode.brush.cold", "Local Cooling (-10.0°C)");
                brushDesc = String.format(Locale.ROOT, "Local cooling (-10.0°C) at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 10.0;
            }
            default -> {
                nearest.setPollutionLevel(0.0);
                if (hasSlot && worldBuffer.getPollutionLevel() != null) worldBuffer.getPollutionLevel()[nearestIdx] = 0.0f;
                brushType = "CLEAN_ECO";
                brushTitle = I18n.getOrDefault("godmode.brush.clean", "Full Ecological Cleanup");
                brushDesc = String.format(Locale.ROOT, "Full ecological cleanup at (Lat: %.2f°, Lng: %.2f°)", nLat, nLng);
                brushMag = 1.0;
            }
        }

        return new HeadlessBrushOutcome(nearest, brushType, brushTitle, brushDesc, brushMag);
    }
}
