/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.engines.tier1.ThermodynamicMigrationEngine;
import org.ether.society.i18n.I18n;
import org.ether.society.database.Polity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.ether.society.core.EventCellularShockHelper.*;

/**
 * <h1>EventPhysicalImpactExecutor</h1>
 * <p>
 * Centralized, fully headless physical execution engine for planetary events,
 * astronomical forcings, cataclysms, and ecological shocks.
 * </p>
 * <p>
 * <b>Epistemic Modeling Principle — Exogenous Boundary Forcings vs. Emergence:</b><br>
 * In macroeconomic and Earth System Models (ESMs, CMIP6, IPCC), external shocks such as
 * explosive volcanic eruptions (e.g., 1815 Tambora, 1257 Samalas) or extraterrestrial impacts
 * are not artificial ad-hoc overrides of internal dynamics; they constitute authentic
 * <i>exogenous boundary conditions</i>. Ether strictly routes these external events through
 * biophysical conservation channels:
 * <ul>
 *   <li>Atmospheric aerosol optical depth \(\tau\) attenuating top-of-atmosphere solar irradiance:
 *       \(S = S_0 \cdot e^{-\tau}\) (Beer-Lambert law).</li>
 *   <li>Thermodynamic surface cooling and precipitation reduction impacting net primary productivity (NPP).</li>
 *   <li>Physical infrastructure and agricultural capital degradation through exponential survival curves:
 *       \(K(t^+) = K(t^-) \cdot e^{-\alpha \cdot \text{magnitude}}\).</li>
 * </ul>
 * Governs both scheduled scenario shocks and live exploratory sandbox interventions,
 * ensuring complete bitwise and mathematical parity between GUI and headless executions
 * ({@code AGENTS.md} §1, §7, §10).
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class EventPhysicalImpactExecutor {

    private static final Logger logger = LoggerFactory.getLogger(EventPhysicalImpactExecutor.class);

    private EventPhysicalImpactExecutor() {
        // Static headless utility class
    }

    /**
     * Finds the nearest simulation cell to the specified latitude and longitude coordinates.
     *
     * @param cells cell list
     * @param lat target latitude in degrees
     * @param lng target longitude in degrees
     * @return nearest H3Cell, or {@code null} if list is empty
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
     * Checks if a cell is bioclimatically and geographically plausible for a physical event type.
     * Prevents biological, geographical, and physical anomalies (e.g. desert locusts in arctic tundra,
     * fishery collapses in landlocked deserts, tsunamis on high mountains, or wildfires in open ocean).
     *
     * @param upperType uppercase event type string
     * @param cell simulation cell
     * @return true if shock can physically manifest on this cell
     */
    public static boolean isBioclimaticallyPlausible(String upperType, H3Cell cell) {
        if (cell == null || upperType == null) return true;

        double lat = Math.abs(cell.getLatitudeOr(0.0));
        double temp = cell.getTemperatureOr(15.0);
        org.ether.society.model.Biome biome = cell.getBiome();
        double elev = cell.getElevationOr(0.0);
        boolean isCoastal = (cell.getIsCoastal() != null && cell.getIsCoastal()) || elev <= 25.0;
        boolean isWater = biome == org.ether.society.model.Biome.OCEAN || biome == org.ether.society.model.Biome.DEEP_OCEAN;

        if (upperType.contains("LOCUST")) {
            // Desert locusts (Schistocerca gregaria) require warm arid/semi-arid/subtropical conditions.
            // Biologically impossible in polar, glacial, tundra, or freezing boreal zones.
            if (isWater) return false;
            if (lat > 45.0) return false;
            if (temp < 10.0) return false;
            if (biome == org.ether.society.model.Biome.GLACIER
                    || biome == org.ether.society.model.Biome.SNOW
                    || biome == org.ether.society.model.Biome.TUNDRA) {
                return false;
            }
            return true;
        }

        if (upperType.contains("FISHERY")) {
            // Fishery collapses occur strictly in marine, coastal, or large aquatic environments.
            // Physically impossible in landlocked deserts, mountain ranges, or dry continental interiors.
            if (!isWater && !isCoastal) return false;
            if (!isWater && elev > 150.0) return false;
            return true;
        }

        if (upperType.contains("TSUNAMI")) {
            // Tsunamis strictly affect marine and low-lying coastal cells.
            if (!isWater && !isCoastal && elev > 35.0) return false;
            return true;
        }

        if (upperType.contains("CROP_BLIGHT") || upperType.contains("BLIGHT")) {
            // Crop blights affect cultivated crops and standing agricultural biomass.
            // Impossible in open deep oceans, barren salt flats, or polar ice caps.
            if (isWater) return false;
            if (biome == org.ether.society.model.Biome.GLACIER || biome == org.ether.society.model.Biome.SNOW || biome == org.ether.society.model.Biome.DESERT) {
                double ag = cell.getBiomassAgricultureOr(0.0);
                return ag > 5.0;
            }
            return true;
        }

        if (upperType.contains("WILDLIFE")) {
            // Wildlife die-offs affect terrestrial fauna, game, and herds.
            // Impossible in open oceans.
            if (isWater) return false;
            return true;
        }

        if (upperType.contains("CYCLONE") || upperType.contains("HURRICANE") || upperType.contains("TYPHOON")) {
            // Tropical cyclones form in warm tropical/subtropical waters (5° to 38° latitude).
            // Impossible in polar zones or deep inland continental interiors.
            if (lat < 4.0 || lat > 42.0) return false;
            if (!isWater && !isCoastal && elev > 400.0) return false;
            return true;
        }

        if (upperType.contains("WILDFIRE")) {
            // Wildfires consume terrestrial vegetation (forests, savannas, grasslands, taiga).
            // Impossible in open oceans, glaciers, or barren rocky deserts without biomass.
            if (isWater) return false;
            if (biome == org.ether.society.model.Biome.GLACIER || biome == org.ether.society.model.Biome.SNOW) return false;
            double nat = cell.getBiomassNaturalOr(0.0);
            return nat > 5.0;
        }

        return true;
    }

    /**
     * Executes physical, climatic, epidemiological, or infrastructural forcing across cells.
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
        if (engine == null || engine.getCells() == null || engine.getCells().isEmpty() || type == null) {
            return;
        }

        applyPhysicalForcingToGrid(
                engine.getCells(),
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
     * Applies physical forcing directly to cellular collections and DOD buffers.
     * Fully headless: zero dependency on JavaFX, GUI, or audio rendering.
     */
    public static void applyPhysicalForcingToGrid(
            List<H3Cell> cells,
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

        if (cells == null || cells.isEmpty() || type == null) return;

        String upperType = type.toUpperCase(Locale.ROOT);
        String lowerName = name != null ? name.toLowerCase(Locale.ROOT) : "";
        int totalCells = cells.size();

        double effectiveRadiusKm = radiusKm > 0.0 ? radiusKm : calculateDefaultRadiusKm(upperType, lowerName, mag);

        applyAtmosphericGlobalForcing(upperType, mag, durationDays);

        float[] cellSurvival = null;
        boolean anyAgentMortality = false;
        var seirMod = org.ether.society.core.engine.SimulationEngineRegistry.getInstance().getEngine("SpatialMetapopulationSEIREngine");
        org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine seirEngine =
                (seirMod instanceof org.ether.society.engines.tier2.theories.SpatialMetapopulationSEIREngine s) ? s : null;

        for (int i = 0; i < totalCells; i++) {
            H3Cell cell = cells.get(i);
            if (cell == null) continue;

            double cellLat = cell.getLatitudeOr(0.0);
            double cellLng = cell.getLongitudeOr(0.0);
            double distKm = ThermodynamicMigrationEngine.calculateHaversineDistance(cellLat, cellLng, lat, lng);
            double distance3dKm = Math.hypot(distKm, Math.max(0.0, depth));

            if (distance3dKm <= effectiveRadiusKm) {
                if (!isBioclimaticallyPlausible(upperType, cell)) {
                    continue;
                }
                double attenuation = Math.max(0.0, 1.0 - (distance3dKm / effectiveRadiusKm));
                // Sync live DOD WorldBuffer state into cell prior to shock so shocks never operate on stale t0 H3Cell values
                if (worldBuffer != null && i < worldBuffer.getCapacity()) {
                    cell.setPopulation(Math.max(0, Math.round(worldBuffer.getHumanPopulation()[i])));
                    cell.setHumanPopulation((double) worldBuffer.getHumanPopulation()[i]);
                    cell.setTemperature((double) worldBuffer.getTemperature()[i]);
                    cell.setResourceCapital((double) worldBuffer.getResourceCapital()[i]);
                    cell.setFoodResource((double) worldBuffer.getFoodResource()[i]);
                    cell.setBiomassAgriculture((double) worldBuffer.getBiomassAgriculture()[i]);
                    cell.setBiomassNatural((double) worldBuffer.getBiomassNatural()[i]);
                    cell.setBiomassFish((double) worldBuffer.getBiomassFish()[i]);
                    cell.setBiomassLivestock((double) worldBuffer.getBiomassLivestock()[i]);
                    if (worldBuffer.getPollutionLevel() != null) {
                        cell.setPollutionLevel((double) worldBuffer.getPollutionLevel()[i]);
                    }
                    if (worldBuffer.getFreshwaterAquifer() != null) {
                        cell.setFreshwaterAquifer((double) worldBuffer.getFreshwaterAquifer()[i]);
                    }
                    if (worldBuffer.getWoodResource() != null) {
                        cell.setWoodResource((double) worldBuffer.getWoodResource()[i]);
                    }
                    if (worldBuffer.getElevation() != null) {
                        cell.setElevation((double) worldBuffer.getElevation()[i]);
                    }
                    if (worldBuffer.getRainfall() != null) {
                        cell.setRainfall((double) worldBuffer.getRainfall()[i]);
                    }
                    if (worldBuffer.getFluxPressure() != null) {
                        cell.setMovementFriction((double) worldBuffer.getFluxPressure()[i]);
                    }
                }
                int prevPop = cell.getPopulationOr(0);

                int lostPop = applyCellularShock(cell, upperType, lowerName, mag, attenuation, prevPop);

                if (lostPop > 0 && prevPop > 0) {
                    int remaining = Math.max(0, prevPop - lostPop);
                    H3CellPhysicsAndStateHelper.synchronizeCohortsToPopulation(cell, remaining);
                    cell.setHumanPopulation((double) remaining);

                    if (agentBuffer != null) {
                        if (cellSurvival == null) {
                            cellSurvival = new float[totalCells];
                            Arrays.fill(cellSurvival, 1.0f);
                        }
                        cellSurvival[i] = (float) remaining / (float) prevPop;
                        anyAgentMortality = true;
                    }
                }

                if (seirEngine != null && cell.getEpidemicInfectedOr(0) > 0) {
                    seirEngine.seedInfection(i, (float) cell.getEpidemicInfectedOr(0));
                }

                if (worldBuffer != null && i < worldBuffer.getCapacity()) {
                    if (cell.getTemperature() != null) worldBuffer.getTemperature()[i] = cell.getTemperature().floatValue();
                    if (cell.getResourceCapital() != null) worldBuffer.getResourceCapital()[i] = cell.getResourceCapital().floatValue();
                    if (cell.getFoodResource() != null) worldBuffer.getFoodResource()[i] = cell.getFoodResource().floatValue();
                    if (cell.getPopulation() != null) worldBuffer.getHumanPopulation()[i] = cell.getPopulation().floatValue();
                    if (cell.getBiomassAgriculture() != null) worldBuffer.getBiomassAgriculture()[i] = cell.getBiomassAgriculture().floatValue();
                    if (cell.getBiomassNatural() != null) worldBuffer.getBiomassNatural()[i] = cell.getBiomassNatural().floatValue();
                    if (cell.getBiomassFish() != null) worldBuffer.getBiomassFish()[i] = cell.getBiomassFish().floatValue();
                    if (cell.getBiomassLivestock() != null) worldBuffer.getBiomassLivestock()[i] = cell.getBiomassLivestock().floatValue();
                    if (cell.getPollutionLevel() != null && worldBuffer.getPollutionLevel() != null) {
                        worldBuffer.getPollutionLevel()[i] = cell.getPollutionLevel().floatValue();
                    }
                    if (cell.getFreshwaterAquifer() != null && worldBuffer.getFreshwaterAquifer() != null) {
                        worldBuffer.getFreshwaterAquifer()[i] = cell.getFreshwaterAquifer().floatValue();
                    }
                    if (cell.getWoodResource() != null && worldBuffer.getWoodResource() != null) {
                        worldBuffer.getWoodResource()[i] = cell.getWoodResource().floatValue();
                    }
                    if (cell.getElevation() != null && worldBuffer.getElevation() != null) {
                        worldBuffer.getElevation()[i] = cell.getElevation().floatValue();
                    }
                    if (cell.getRainfall() != null && worldBuffer.getRainfall() != null) {
                        worldBuffer.getRainfall()[i] = cell.getRainfall().floatValue();
                    }
                    if (cell.getMovementFriction() != null && worldBuffer.getFluxPressure() != null) {
                        worldBuffer.getFluxPressure()[i] = cell.getMovementFriction().floatValue();
                    }
                }
            }
        }

        if (anyAgentMortality && agentBuffer != null && cellSurvival != null) {
            int cap = agentBuffer.getActiveSlotLimit();
            int[] hexIds = agentBuffer.getHexIds();
            float[] mass = agentBuffer.getMass();
            float[] deaths = agentBuffer.getDeaths();
            float invDt = (float) (1.0 / Math.max(1e-4, worldBuffer != null ? worldBuffer.getLastTickDtYears() : (1.0 / 12.0)));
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
