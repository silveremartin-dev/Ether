/*
 * MIT License
 *
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.core;

import org.ether.society.analytics.SimulationHistoryCoordinator;
import org.ether.society.config.SimulationPerformanceConfig;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.data.HistoricalStateRegistry;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.ThermodynamicMigrationEngine;
import org.ether.society.events.ActiveEvent;
import org.ether.society.events.EventSystem;
import org.ether.society.model.ClimateEvent;
import org.ether.society.model.Scenario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * <h1>H3BufferAndEventCoordinator</h1>
 * <p>
 * Coordinates Data-Oriented Design (DOD) buffer synchronization ({@link WorldBuffer} $\leftrightarrow$ {@link H3Cell}
 * and {@link AgentBuffer} via {@link H3BufferSyncHelper}), scenario-scheduled climate/cataclysm event impacts,
 * political seeding, and historical world snapshot restoration for {@link H3SimulationEngine}.
 * </p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 * @see H3SimulationEngine
 * @see H3BufferSyncHelper
 */
public final class H3BufferAndEventCoordinator {

    private static final Logger logger = LoggerFactory.getLogger(H3BufferAndEventCoordinator.class);

    private H3BufferAndEventCoordinator() {
        // Static coordinator utility class
    }

    /**
     * Seeds initial population across cells when no raster map or pre-computed population exists.
     * Derives carrying capacity analytically from Miami Net Primary Production (Lieth 1975)
     * and hunter-gatherer density scaling (Tallavaara et al. 2015, PNAS):
     * $$\rho_{\text{HG}} \approx 0.0012 \cdot \text{NPP}^{0.75}\ \text{hab/km}^2$$
     *
     * @param cells           H3 cell list
     * @param currentScenario active scenario (may be null)
     * @param nations         mutable list of active polities
     */
    public static void initializePopulation(List<H3Cell> cells, Scenario currentScenario, List<Polity> nations) {
        if (cells == null || cells.isEmpty()) return;
        int existingCount = 0;
        for (H3Cell c : cells) {
            if (c != null && c.getPopulation() != null && c.getPopulation() > 0) {
                existingCount++;
            }
        }

        if (existingCount > 0) {
            initializePoliticalEntities(cells, nations, currentScenario);
            return;
        }

        for (H3Cell cell : cells) {
            if (cell == null) continue;
            double elev = cell.getElevationOr(0.0);
            if (elev < 0.0) continue;

            double temp = cell.getTemperatureOr(15.0);
            double rain = cell.getRainfallOr(500.0);
            if (temp < -20.0 || rain < 25.0) continue;

            double planetRadiusKm = (currentScenario != null && currentScenario.getPlanetPreset() != null && currentScenario.getPlanetPreset().radiusKm() > 0.0)
                    ? currentScenario.getPlanetPreset().radiusKm()
                    : (currentScenario != null ? currentScenario.getPlanetRadiusKm() : 0.0);
            double areaKm2 = org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(cell, planetRadiusKm);
            double npp = PreComputePhase.calculateMiamiNPP(temp, rain);
            double densityHg = 0.0012 * Math.pow(Math.max(10.0, npp), 0.75);
            int pop = (int) Math.round(densityHg * areaKm2);
            if (pop > 0) {
                cell.setPopulation(pop);
            }
        }

        initializePoliticalEntities(cells, nations, currentScenario);
    }

    /**
     * Initializes sovereign geopolitical polities ({@link Polity}) from authentic historical transitions
     * ({@link HistoricalStateRegistry}) for the active scenario year.
     * Enforces Deep-Time Invariant ({@code AGENTS.md} §8): zero sovereign states prior to $-4000$ BCE.
     *
     * @param cells           H3 cell list
     * @param nations         mutable list of polities
     * @param currentScenario active scenario
     */
    public static void initializePoliticalEntities(List<H3Cell> cells, List<Polity> nations, Scenario currentScenario) {
        if (cells == null || cells.isEmpty() || nations == null) return;
        nations.clear();

        if (currentScenario == null) return;
        boolean isEarth = currentScenario.getPlanetPreset() == null
                || "earth".equalsIgnoreCase(currentScenario.getPlanetPreset().getCanonicalPlanet())
                || "earth".equalsIgnoreCase(currentScenario.getPlanetPreset().elevationMapSource());
        if (!isEarth) {
            return;
        }
        long year = currentScenario.getStartDateYear();
        if (year < -4000L) {
            logger.info("Deep prehistory (Year {} BCE): Sovereign administrative polities baseline == 0.", Math.abs(year));
            return;
        }

        try {
            HistoricalStateRegistry.HistoricalEpoch epoch = HistoricalStateRegistry.getActiveEpoch(year);
            if (epoch == null || epoch.polities() == null || epoch.polities().isEmpty()) {
                logger.info("No formal polities cataloged for year {} CE in HistoricalStateRegistry.", year);
                return;
            }

            double[] instRaster = PreComputePhase.decodeNormalizedTensorLayer(currentScenario, 6, cells);
            java.util.Map<Long, Double> instByH3 = null;
            if (instRaster != null) {
                instByH3 = new java.util.HashMap<>(cells.size() * 2);
                for (int idx = 0; idx < cells.size(); idx++) {
                    H3Cell c = cells.get(idx);
                    if (c != null && c.getH3Index() != null) {
                        instByH3.put(c.getH3Index(), instRaster[idx]);
                    }
                }
            }

            for (HistoricalStateRegistry.PolityState ps : epoch.polities()) {
                H3Cell coreCell = null;
                double minDistanceSq = Double.MAX_VALUE;
                for (H3Cell c : cells) {
                    if (c == null || c.getElevationOr(0.0) < 0.0) continue;
                    double dLat = c.getLatitudeOr(0.0) - ps.coreLat();
                    double dLon = (c.getLongitudeOr(0.0) - ps.coreLon()) * Math.cos(Math.toRadians(ps.coreLat()));
                    double distSq = dLat * dLat + dLon * dLon;
                    if (distSq < minDistanceSq) {
                        minDistanceSq = distSq;
                        coreCell = c;
                    }
                }

                double maxRadiusSq = ps.radiusDeg() * ps.radiusDeg();
                if (coreCell != null && minDistanceSq <= maxRadiusSq) {
                    Polity polity = new Polity(ps.name(), ps.colorRgb(), coreCell);
                    for (H3Cell c : cells) {
                        if (c == null || c.getOwner() != null || c.getElevationOr(0.0) < 0.0) continue;
                        double dLat = c.getLatitudeOr(0.0) - ps.coreLat();
                        double dLon = (c.getLongitudeOr(0.0) - ps.coreLon()) * Math.cos(Math.toRadians(ps.coreLat()));
                        if (dLat * dLat + dLon * dLon <= maxRadiusSq) {
                            polity.addCell(c);
                        }
                    }
                    initializePolityStateFromTerritory(polity, instByH3);
                    nations.add(polity);
                }
            }
            seedHistoricalCoalitionAffinities(nations, currentScenario);
            logger.info("Initialized {} authentic historical polities for epoch '{}' (Year {} CE).",
                    nations.size(), epoch.label(), year);
        } catch (Exception e) {
            logger.warn("HistoricalStateRegistry query skipped for year {}: {}", year, e.getMessage());
        }
    }

    /**
     * Initializes a polity's cliodynamic &amp; fiscal state ({@code stateCapacity}, {@code asabiyyah},
     * {@code eliteOverproduction}, {@code politicalInstability}, {@code treasuryBullion}) directly from
     * its real territorial observables instead of hardcoded constructor defaults.
     */
    private static void initializePolityStateFromTerritory(Polity polity, java.util.Map<Long, Double> instByH3) {
        if (polity == null || polity.getTerritory().isEmpty()) return;
        double totalAreaKm2 = 0.0;
        double totalPop = 0.0;
        double totalCap = 0.0;
        double weightedGini = 0.0;
        double weightedInst = 0.0;
        double totalPrecious = 0.0;
        for (H3Cell c : polity.getTerritory()) {
            if (c == null) continue;
            totalAreaKm2 += org.ether.society.model.SpatialSurfaceHelper.resolveEffectiveCellAreaKm2(c, 0.0);
            double p = c.getPopulationOr(0);
            if (p > 0.0) {
                totalPop += p;
                totalCap += c.getResourceCapitalOr(0.0);
                weightedGini += p * c.getGiniIndexOr(0.35);
                if (instByH3 != null && c.getH3Index() != null) {
                    weightedInst += p * Math.clamp(instByH3.getOrDefault(c.getH3Index(), 0.5), 0.0, 1.0);
                }
            }
            totalPrecious += c.getResourcePreciousMetalOr(0.0);
        }
        double meanKpc = totalPop > 0.0 ? (totalCap / totalPop) : 100.0;
        double meanGini = totalPop > 0.0 ? (weightedGini / totalPop) : 0.35;
        double meanInst = (instByH3 != null && totalPop > 0.0) ? (weightedInst / totalPop) : -1.0;

        double kpcStateCap = 0.25 + 0.55 * org.ether.society.core.math.SmoothMath.sigmoid(meanKpc, 600.0, 400.0);
        double stateCap = Math.clamp(
                meanInst >= 0.0 ? (0.55 * kpcStateCap + 0.45 * (0.20 + 0.70 * meanInst)) : kpcStateCap,
                0.20, 0.90);
        double areaPenalty = 0.08 * Math.log10(1.0 + totalAreaKm2 / 5.0e5);
        double scalePressure = 0.15 * Math.tanh(totalPop / 1.0e7);
        double asabiyyah = Math.clamp(0.82 - areaPenalty - scalePressure, 0.30, 0.85);
        double eoi = Math.clamp(
                0.85 + 0.80 * Math.max(0.0, meanGini - 0.25) / 0.25 + 0.15 * Math.tanh(totalPop / 2.0e7), 0.80, 2.50);
        double instability = Math.clamp(
                0.18 + 0.22 * (1.0 - asabiyyah) + 0.15 * Math.max(0.0, eoi - 1.0), 0.10, 0.70);
        double bullionKg = Math.max(50.0, totalPop * 1.0e-4 * (0.5 + stateCap) + totalPrecious * 0.01);

        polity.setStateCapacity(stateCap);
        polity.setAsabiyyah(asabiyyah);
        polity.setEliteOverproduction(eoi);
        polity.setPoliticalInstability(instability);
        polity.setTreasuryBullion(bullionKg);
    }

    /**
     * Seeds initial bilateral diplomatic affinities between historical coalition members and rival blocs
     * (e.g., Entente/Allies vs. Central Powers/Axis) when not already specified in the scenario matrix.
     */
    private static void seedHistoricalCoalitionAffinities(List<Polity> nations, Scenario scenario) {
        if (nations == null || scenario == null || nations.size() < 2) return;
        for (int i = 0; i < nations.size() - 1; i++) {
            String nA = nations.get(i).getName();
            int blocA = resolveCoalitionBloc(nA);
            if (blocA == 0) continue;
            for (int j = i + 1; j < nations.size(); j++) {
                String nB = nations.get(j).getName();
                int blocB = resolveCoalitionBloc(nB);
                if (blocB == 0) continue;
                if (scenario.getPairwiseAffinity(nA, nB) == 50.0) {
                    double target = (blocA == blocB) ? 90.0 : 15.0;
                    scenario.adjustPairwiseAffinity(nA, nB, target - 50.0);
                }
            }
        }
    }

    private static int resolveCoalitionBloc(String polityName) {
        if (polityName == null) return 0;
        String lower = polityName.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("(entente)") || lower.contains("(allies)")) return 1;
        if (lower.contains("(central powers)") || lower.contains("(axis)")) return 2;
        return 0;
    }

    /**
     * Checks and triggers scheduled scenario climate or cataclysm events for the current simulation year.
     *
     * @param currentScenario        active scenario
     * @param timeManager            simulation time manager
     * @param tickCounter            current tick index
     * @param firedScenarioEventKeys set of already-triggered event keys
     * @param eventSystem            event system recorder
     * @param cells                  H3 cell list
     * @param worldBuffer            DOD world buffer
     * @param agentBuffer            DOD agent buffer
     */
    public static void checkScenarioClimateEvents(
            Scenario currentScenario,
            SimulationTimeCoordinator timeManager,
            long tickCounter,
            Set<String> firedScenarioEventKeys,
            EventSystem eventSystem,
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer) {
        if (currentScenario == null || currentScenario.getClimateEvents() == null || currentScenario.getClimateEvents().isEmpty()) {
            return;
        }
        int currentYear = timeManager.getCurrentYear();
        int currentMonth = timeManager.getCurrentMonth();
        int currentDay = timeManager.getCurrentDay();
        for (ClimateEvent evt : currentScenario.getClimateEvents()) {
            if (evt == null) continue;
            org.ether.society.model.EventCategory cat = evt.getCategory();
            // User/God-Mode injected events always execute even when historical catalog toggles are disabled
            if (!evt.isUserInjected()) {
                if (cat == org.ether.society.model.EventCategory.NATURAL && !currentScenario.isHistoricalNaturalEventsEnabled()) {
                    continue;
                }
                if (cat == org.ether.society.model.EventCategory.ANTHROPIC && !currentScenario.isHistoricalAnthropicEventsEnabled()) {
                    continue;
                }
            }
            org.ether.society.model.PhysicalShockType shockType = org.ether.society.model.PhysicalShockType.fromString(evt.getType());
            boolean globalReach = EventCellularShockHelper.hasGlobalAtmosphericReach(shockType, evt.getMagnitude(), evt.getDurationDays());
            if (currentScenario.isClippingEnabled() && !globalReach
                    && !currentScenario.isCoordinateWithinBounds(evt.getLatitude(), evt.getLongitude())) {
                continue;
            }
            if (evt.isDue(currentYear, currentMonth, currentDay)) {
                String eventKey = evt.computeScenarioEventKey();
                if (!firedScenarioEventKeys.contains(eventKey)) {
                    firedScenarioEventKeys.add(eventKey);
                    String type = evt.getType() != null ? evt.getType().toLowerCase() : "";
                    String displayTitle;
                    if (cat == org.ether.society.model.EventCategory.CHRONICLE_MILESTONE || type.contains("milestone") || type.contains("hist")) {
                        displayTitle = org.ether.society.i18n.I18n.get("event.prefix.milestone") + " " + evt.getName();
                    } else if (type.contains("nuclear") || type.contains("strike")) {
                        displayTitle = org.ether.society.i18n.I18n.get("event.prefix.nuclear") + " " + evt.getName() + " (Mag: " + evt.getMagnitude() + ")";
                    } else if (cat == org.ether.society.model.EventCategory.ANTHROPIC) {
                        displayTitle = org.ether.society.i18n.I18n.get("event.prefix.anthropic") + " " + evt.getName() + " (Mag: " + evt.getMagnitude() + ")";
                    } else {
                        displayTitle = org.ether.society.i18n.I18n.get("event.prefix.natural") + " " + evt.getName() + " (" + evt.getType() + " - Mag: " + evt.getMagnitude() + ")";
                    }
                    ActiveEvent ae = new ActiveEvent(
                            "SCENARIO_EVT_" + currentYear + "_" + evt.getMonth() + "_" + evt.getDay() + "_" + tickCounter,
                            displayTitle,
                            evt.getType().toUpperCase(),
                            evt.getLatitude(), evt.getLongitude(),
                            currentYear, currentMonth, currentDay, 25.0, evt.getMagnitude(),
                            evt.getDurationDays()
                    );
                    eventSystem.recordSpatialEvent(ae);
                    logger.info("🌋 [Tick {}] Scenario event triggered: {} (Category: {}, Date {}-{}-{}, Duration: {} d)",
                            tickCounter, evt.getName(), cat, currentYear,
                            String.format("%02d", evt.getMonth()), String.format("%02d", evt.getDay()), evt.getDurationDays());

                    // Chronicle milestones are strictly informative: zero physical shock on grid (AGENTS.md §10)
                    if (cat != org.ether.society.model.EventCategory.CHRONICLE_MILESTONE) {
                        applyClimateEventImpact(evt, worldBuffer, agentBuffer);
                    }
                }
            }
        }
    }

    /**
     * Applies physical, demographic, and capital shocks from a triggered {@link ClimateEvent} directly to DOD buffers.
     * Delegates strictly to the central headless {@link EventPhysicalImpactExecutor}.
     *
     * @param evt         climate or cataclysm event
     * @param worldBuffer DOD world buffer
     * @param agentBuffer DOD agent buffer
     */
    public static void applyClimateEventImpact(
            ClimateEvent evt,
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer) {
        if (evt == null || worldBuffer == null || worldBuffer.getCapacity() == 0) return;
        EventPhysicalImpactExecutor.applyPhysicalForcingToGrid(
                worldBuffer,
                agentBuffer,
                null,
                evt.getType(),
                evt.getName(),
                evt.getMagnitude(),
                evt.getLatitude(),
                evt.getLongitude(),
                evt.getDepth(),
                0.0,
                evt.getDurationDays()
        );
    }

    /**
     * Restores cell states and {@link WorldBuffer} from a historical world snapshot at or before {@code targetTicks}.
     *
     * @param historyManager history snapshot manager
     * @param cells          H3 cell list
     * @param worldBuffer    DOD world buffer
     * @param targetTicks    target simulation tick
     */
    public static void restoreWorldSnapshotAtTick(
            SimulationHistoryCoordinator historyManager,
            List<H3Cell> cells,
            WorldBuffer worldBuffer,
            long targetTicks) {
        H3BufferSyncHelper.restoreWorldSnapshotAtTick(historyManager, cells, worldBuffer, targetTicks);
    }

    /**
     * Synchronizes DOD {@link WorldBuffer} arrays into {@link H3Cell} entity instances.
     *
     * @param worldBuffer       DOD world buffer
     * @param cells             H3 cell list
     * @param performanceConfig performance configuration controlling parallel execution
     */
    public static void syncBufferToCells(
            WorldBuffer worldBuffer,
            List<H3Cell> cells,
            SimulationPerformanceConfig performanceConfig) {
        H3BufferSyncHelper.syncBufferToCells(worldBuffer, cells, performanceConfig);
    }

    /**
     * Synchronizes domain states from {@link H3Cell} objects back into {@link WorldBuffer} and {@link AgentBuffer}.
     *
     * @param worldBuffer       DOD world buffer
     * @param agentBuffer       DOD agent buffer
     * @param cells             H3 cell list
     * @param performanceConfig performance configuration controlling parallel execution
     */
    public static void syncCellsToBuffer(
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            List<H3Cell> cells,
            SimulationPerformanceConfig performanceConfig) {
        H3BufferSyncHelper.syncCellsToBuffer(worldBuffer, agentBuffer, cells, performanceConfig);
    }
}
