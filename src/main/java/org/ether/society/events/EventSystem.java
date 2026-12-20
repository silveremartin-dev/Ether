/*
 * MIT License
 * Copyright (c) 2024 Gemini AI Assistant
 * Copyright (c) 2024 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.Polity;
import org.ether.society.model.Biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manages historical milestones, contingency leader interventions, and stochastic events in the simulation.
 * 
 * Event Types:
 * - Historical Milestones: Pre-defined technological and civilizational markers
 * - Earth Historical Leaders: Deterministic historical figures (Alexander, Augustus, Hammurabi, etc.)
 * - Procedural Leader Outliers: Emergent high-sigma leaders and reformers in sandbox/procedural worlds
 * - Geophysical & Natural Disasters: Volcanism, floods, earthquakes, famines, pandemics
 */
public class EventSystem {
    private final List<HistoricalEvent> historicalEvents = new ArrayList<>();
    private final List<String> eventQueue = new CopyOnWriteArrayList<>();
    private long currentSeed = 42L;
    private final Random random = new Random(42L);

    /** Internal state: enable historical milestones (boolean). */
    private boolean enableHistoricalMilestones = true;
    /** Internal state: enable random events (boolean). */
    private boolean enableRandomEvents = true;
    /** Internal state: enable earth historical leaders (boolean). */
    private boolean enableEarthHistoricalLeaders = false;
    /** Internal state: enable procedural leaders (boolean). */
    private boolean enableProceduralLeaders = false;
    /** Internal state: enable chronicle singularity observer (boolean, disabled by default). */
    private boolean enableChronicleSingularityObserver = false;

    // Catalogs and Generators
    private final HistoricalInterventionRegistry historicalCatalog = HistoricalInterventionRegistry.getInstance();
    private final ProceduralLeaderGenerator proceduralLeaderGenerator = new ProceduralLeaderGenerator();
    private final NaturalDisasterHelper naturalDisasterEvaluator = new NaturalDisasterHelper(this);
    private final SpatialPhaseTransitionChronicleObserver phaseTransitionObserver = new SpatialPhaseTransitionChronicleObserver();
    private final List<HistoricalIntervention> activeInterventions = new CopyOnWriteArrayList<>();
    private final java.util.Set<String> firedInterventionIds = new java.util.HashSet<>();
    private long lastProceduralLeaderMonthKey = Long.MIN_VALUE;
    private long lastCellEventMonthKey = Long.MIN_VALUE;

    private final java.util.Set<String> firedHistoricalEvents = new java.util.HashSet<>();
    private final List<ActiveEvent> activeEvents = new CopyOnWriteArrayList<>();
    private final List<ActiveEvent> recentEventsHistory = new CopyOnWriteArrayList<>();
    private final List<ActiveEvent> chronicleHistory = new CopyOnWriteArrayList<>();
    private org.ether.society.model.ScenarioTimeline timeline;
    private org.ether.society.model.Scenario currentScenario;

    /**
     * Constructs a new {@link EventSystem} and initializes canonical historical events.
     */
    public EventSystem() {
        initializeHistoricalEvents();
    }

    public org.ether.society.model.Scenario getScenario() {
        return currentScenario;
    }

    public void setScenario(org.ether.society.model.Scenario scenario) {
        this.currentScenario = scenario;
        if (scenario != null) {
            long startYear = scenario.getStartDateYear();
            for (HistoricalEvent event : historicalEvents) {
                if (event.year() < startYear) {
                    firedHistoricalEvents.add(event.title());
                }
            }
        }
    }

    /**
     * Sets the PRNG seed for events and procedural generation.
     *
     * @param seed the seed parameter (long)
     */
    public void setSeed(long seed) {
        this.currentSeed = seed;
        this.random.setSeed(seed);
        this.proceduralLeaderGenerator.setSeed(seed);
        this.naturalDisasterEvaluator.setSeed(seed);
    }

    public boolean isEnableRandomEvents() {
        return enableRandomEvents;
    }

    public void setEnableRandomEvents(boolean enableRandomEvents) {
        this.enableRandomEvents = enableRandomEvents;
    }

    public boolean isEnableHistoricalMilestones() {
        return enableHistoricalMilestones;
    }

    public void setEnableHistoricalMilestones(boolean enableHistoricalMilestones) {
        this.enableHistoricalMilestones = enableHistoricalMilestones;
    }

    public boolean isEnableEarthHistoricalLeaders() {
        return enableEarthHistoricalLeaders;
    }

    public void setEnableEarthHistoricalLeaders(boolean enableEarthHistoricalLeaders) {
        this.enableEarthHistoricalLeaders = enableEarthHistoricalLeaders;
    }

    public boolean isEnableProceduralLeaders() {
        return enableProceduralLeaders;
    }

    public void setEnableProceduralLeaders(boolean enableProceduralLeaders) {
        this.enableProceduralLeaders = enableProceduralLeaders;
    }

    public boolean isEnableChronicleSingularityObserver() {
        return enableChronicleSingularityObserver;
    }

    public void setEnableChronicleSingularityObserver(boolean enableChronicleSingularityObserver) {
        this.enableChronicleSingularityObserver = enableChronicleSingularityObserver;
    }

    public SpatialPhaseTransitionChronicleObserver getPhaseTransitionObserver() {
        return phaseTransitionObserver;
    }

    private void initializeHistoricalEvents() {
        historicalEvents.addAll(DefaultHistoricalEventsRegistry.getCanonicalEvents());
    }

    /**
     * Resets event history, cooldowns, and PRNG.
     */
    public void reset() {
        firedHistoricalEvents.clear();
        firedInterventionIds.clear();
        eventQueue.clear();
        activeEvents.clear();
        recentEventsHistory.clear();
        chronicleHistory.clear();
        activeInterventions.clear();
        naturalDisasterEvaluator.reset();
        phaseTransitionObserver.reset();
        this.lastProceduralLeaderMonthKey = Long.MIN_VALUE;
        this.lastCellEventMonthKey = Long.MIN_VALUE;
        this.totalSpatialEventsRecorded = 0;
        this.random.setSeed(currentSeed);
        this.proceduralLeaderGenerator.setSeed(currentSeed);
    }

    /**
     * Records an active spatial event in the event queue and chronicle.
     *
     * @param event the event parameter (ActiveEvent)
     */
    public void recordSpatialEvent(ActiveEvent event) {
        if (event == null) return;
        activeEvents.removeIf(ActiveEvent::isExpired);
        activeEvents.add(event);
        eventQueue.add(event.getFullMessage());
        recentEventsHistory.add(event);
        totalSpatialEventsRecorded++;
        chronicleHistory.add(event);
        while (recentEventsHistory.size() > 100) {
            recentEventsHistory.remove(0);
        }
        while (chronicleHistory.size() > 500) {
            chronicleHistory.remove(0);
        }
        if (timeline != null) {
            timeline.addEntry(
                event.getYear(),
                event.getType() != null ? event.getType() : "SPATIAL_EVENT",
                event.getTitle() != null ? event.getTitle() : "Event",
                event.getTitle() != null ? event.getTitle() : "",
                false,
                event.getLatitude(),
                event.getLongitude(),
                event.getMagnitude(),
                Math.max(1, event.getDurationDays())
            );
        }
    }

    public org.ether.society.model.ScenarioTimeline getTimeline() {
        return timeline;
    }

    public void setTimeline(org.ether.society.model.ScenarioTimeline timeline) {
        this.timeline = timeline;
    }

    public List<ActiveEvent> getActiveEvents() {
        activeEvents.removeIf(ActiveEvent::isExpired);
        return new ArrayList<>(activeEvents);
    }

    public List<ActiveEvent> getRecentEventsHistory() {
        return new ArrayList<>(recentEventsHistory);
    }

    public List<ActiveEvent> getChronicleHistory() {
        return new ArrayList<>(chronicleHistory);
    }

    public List<HistoricalIntervention> getActiveInterventions() {
        return new ArrayList<>(activeInterventions);
    }

    public void injectCustomIntervention(HistoricalIntervention intervention) {
        if (intervention == null) return;
        activeInterventions.add(intervention);
        ActiveEvent ae = new ActiveEvent(intervention, intervention.getYearStart(), 0, 1);
        recordSpatialEvent(ae);
    }

    /**
     * Check for events occurring at the current simulation step with exact date resolution (year, month, day).
     *
     * @param year current calendar year
     * @param month current calendar month index (0-11)
     * @param day current calendar day of month (1-30/31)
     * @param totalPopulation global simulation population
     * @param totalFood global aggregated food reserve (GJ)
     * @param worldBuffer domain active {@link WorldBuffer}
     */
    public void checkEvents(int year, int month, int day, long totalPopulation, double totalFood, WorldBuffer worldBuffer) {
        checkEvents(year, month, day, totalPopulation, totalFood, worldBuffer, null, null);
    }

    /**
     * Evaluates historical milestones, leader interventions, and stochastic natural disasters,
     * propagating physical forcing directly into DOD {@link WorldBuffer} and {@link AgentBuffer} (100% DoD).
     */
    public void checkEvents(
            int year,
            int month,
            int day,
            long totalPopulation,
            double totalFood,
            WorldBuffer worldBuffer,
            AgentBuffer agentBuffer,
            List<Polity> nations) {
        // 1. Historical milestone markers with exact temporal trigger
        if (enableHistoricalMilestones) {
            for (HistoricalEvent event : historicalEvents) {
                if (currentScenario != null && event.year() < currentScenario.getStartDateYear()) {
                    firedHistoricalEvents.add(event.title());
                    continue;
                }
                if (event.isDue(year, month, day) && !firedHistoricalEvents.contains(event.title())) {
                    if (currentScenario != null && currentScenario.isClippingEnabled()
                            && !currentScenario.isCoordinateWithinBounds(event.latitude(), event.longitude())) {
                        continue;
                    }
                    int slot = naturalDisasterEvaluator.findBestPopulatedOrLandSlotNear(worldBuffer, event.latitude(), event.longitude());
                    double lat = slot >= 0 ? worldBuffer.getLatitude(slot) : event.latitude();
                    double lng = slot >= 0 ? worldBuffer.getLongitude(slot) : event.longitude();
                    ActiveEvent ae = new ActiveEvent(
                        "HIST_" + year + "_" + event.month() + "_" + event.day(),
                        "📜 HISTORIQUE : " + event.title() + " - " + event.message(),
                        "HISTORICAL",
                        lat, lng, year, month, day, 25.0, 7.5
                    );
                    recordSpatialEvent(ae);
                    firedHistoricalEvents.add(event.title());
                }
            }
        }

        // 2. Earth Historical Contingency Leaders (exact year-month-day evaluation)
        if (enableEarthHistoricalLeaders) {
            List<HistoricalIntervention> starters = historicalCatalog.getInterventionsDueAt(year, month, day);
            for (HistoricalIntervention hi : starters) {
                if (currentScenario != null && hi.getYearStart() < currentScenario.getStartDateYear()) {
                    firedInterventionIds.add(hi.getId());
                    continue;
                }
                if (!firedInterventionIds.contains(hi.getId())) {
                    if (currentScenario != null && currentScenario.isClippingEnabled()
                            && !currentScenario.isCoordinateWithinBounds(hi.getLatitude(), hi.getLongitude())) {
                        continue;
                    }
                    activeInterventions.add(hi);
                    firedInterventionIds.add(hi.getId());
                    int snapSlot = naturalDisasterEvaluator.findBestPopulatedOrLandSlotNear(worldBuffer, hi.getLatitude(), hi.getLongitude());
                    double sLat = snapSlot >= 0 ? worldBuffer.getLatitude(snapSlot) : hi.getLatitude();
                    double sLng = snapSlot >= 0 ? worldBuffer.getLongitude(snapSlot) : hi.getLongitude();
                    String tagPrefix = "👑 LEADER HISTORIQUE";
                    ActiveEvent ae = new ActiveEvent(
                        hi.getId(),
                        tagPrefix + " [Mag. " + String.format(Locale.ROOT, "%.1f", hi.getMagnitude()) + "] : " + hi.getName() + " (" + hi.getArchetype().getDisplayName() + ")",
                        "LEADER",
                        sLat, sLng, year, month, day, 30.0, hi.getMagnitude()
                    );
                    recordSpatialEvent(ae);
                }
            }
        }

        // 3. Procedural Leader Outliers (evaluated monthly with exact year-month-day date; month is 0-based 0..11)
        int normProcMonth = (month >= 0 && month < 12) ? (month + 1) : Math.clamp(month, 1, 12);
        long procMonthKey = (long) year * 12L + (normProcMonth - 1);
        if (enableProceduralLeaders && procMonthKey != lastProceduralLeaderMonthKey) {
            lastProceduralLeaderMonthKey = procMonthKey;
            HistoricalIntervention procLeader = proceduralLeaderGenerator.evaluateEmergence(year, month, day, totalPopulation, worldBuffer);
            if (procLeader != null && !firedInterventionIds.contains(procLeader.getId())) {
                activeInterventions.add(procLeader);
                firedInterventionIds.add(procLeader.getId());
                String tagPrefix = "👑 ÉMERGENCE DIRIGEANT";
                ActiveEvent ae = new ActiveEvent(
                    procLeader.getId(),
                    tagPrefix + " [Mag. " + String.format(Locale.ROOT, "%.1f", procLeader.getMagnitude()) + "] : " + procLeader.getName() + " (" + procLeader.getArchetype().getDisplayName() + ")",
                    "LEADER",
                    procLeader.getLatitude(), procLeader.getLongitude(), year, month, day, 30.0, procLeader.getMagnitude()
                );
                recordSpatialEvent(ae);
            }
        }

        // 4. Apply Active Interventions Effects directly on WorldBuffer & Polities
        applyActiveInterventions(year, month, day, worldBuffer, nations);

        // 5. Stochastic natural disasters (physical exogenous shocks only - famines are endogenous in Tier 1)
        if (enableRandomEvents) {
            naturalDisasterEvaluator.checkPlague(year, month, day, totalPopulation, worldBuffer, agentBuffer, nations);
            naturalDisasterEvaluator.checkNaturalDisasters(year, month, day, totalPopulation, worldBuffer, agentBuffer, nations);
        }
        naturalDisasterEvaluator.checkAchievements(year, month, day, totalPopulation, firedHistoricalEvents);
    }

    private void applyActiveInterventions(int year, int month, int day, WorldBuffer worldBuffer, List<Polity> nations) {
        HistoricalInterventionApplier.applyActiveInterventions(activeInterventions, year, month, day, worldBuffer, nations);
    }

    /**
     * Evaluates macro-ecological deforestation and desertification alerts directly on {@link WorldBuffer}.
     */
    public void checkCellEvents(int year, int month, int day, WorldBuffer buffer) {
        if (!enableRandomEvents || buffer == null || buffer.getCapacity() == 0) return;
        int normCellMonth = (month >= 0 && month < 12) ? (month + 1) : Math.clamp(month, 1, 12);
        long cellMonthKey = (long) year * 12L + (normCellMonth - 1);
        if (cellMonthKey == lastCellEventMonthKey) return;
        lastCellEventMonthKey = cellMonthKey;

        double pDefor = org.ether.society.util.DeterministicPRNG.nextDouble(currentSeed, year, month, 61L);
        double pDesert = org.ether.society.util.DeterministicPRNG.nextDouble(currentSeed, year, month, 62L);
        if (pDefor >= 0.01 && pDesert >= 0.01) {
            return;
        }

        byte[] biomes = buffer.getBiomes();
        if (biomes == null) return;
        int n = buffer.getCapacity();
        byte ocean = (byte) Biome.OCEAN.ordinal();
        byte deepOcean = (byte) Biome.DEEP_OCEAN.ordinal();
        byte forest = (byte) Biome.FOREST.ordinal();
        byte jungle = (byte) Biome.JUNGLE.ordinal();
        byte desert = (byte) Biome.DESERT.ordinal();

        int forestCount = 0;
        int desertCount = 0;
        int totalLandCells = 0;
        int sampleForestSlot = -1;
        int sampleDesertSlot = -1;

        for (int i = 0; i < n; i++) {
            byte b = biomes[i];
            if (b != ocean && b != deepOcean) {
                totalLandCells++;
                if (b == forest || b == jungle) {
                    forestCount++;
                    if (pDefor < 0.01) {
                        long streamForest = (long) year * 1000L + forestCount;
                        if (sampleForestSlot < 0 || org.ether.society.util.DeterministicPRNG.nextDouble(currentSeed, year, streamForest, 51L) < 0.05) {
                            sampleForestSlot = i;
                        }
                    }
                } else if (b == desert) {
                    desertCount++;
                    if (pDesert < 0.01) {
                        long streamDesert = (long) year * 1000L + desertCount;
                        if (sampleDesertSlot < 0 || org.ether.society.util.DeterministicPRNG.nextDouble(currentSeed, year, streamDesert, 52L) < 0.05) {
                            sampleDesertSlot = i;
                        }
                    }
                }
            }
        }

        if (totalLandCells > 0 && pDefor < 0.01) {
            double forestRatio = (double) forestCount / totalLandCells;
            if (forestRatio < 0.1) {
                int targetSlot = sampleForestSlot >= 0 ? sampleForestSlot : naturalDisasterEvaluator.getRandomLandSlot(buffer, (long) year * 100L + month);
                if (targetSlot >= 0) {
                    recordSpatialEvent(new ActiveEvent(
                        "ECO_DEFOR_" + year,
                        "⚠️ ÉCOLOGIE : Déforestation critique! Plus que " + String.format(Locale.ROOT, "%.1f%%", forestRatio * 100) + " de forêts.",
                        "ECOLOGICAL", buffer.getLatitude(targetSlot), buffer.getLongitude(targetSlot), year, month, day, 20.0, 4.5
                    ));
                }
            }
        }

        if (totalLandCells > 0 && pDesert < 0.01) {
            double desertRatio = (double) desertCount / totalLandCells;
            if (desertRatio > 0.4) {
                int targetSlot = sampleDesertSlot >= 0 ? sampleDesertSlot : naturalDisasterEvaluator.getRandomLandSlot(buffer, (long) year * 100L + month + 1L);
                if (targetSlot >= 0) {
                    recordSpatialEvent(new ActiveEvent(
                        "ECO_DESERT_" + year,
                        "🏜️ ÉCOLOGIE : Désertification rampante! " + String.format(Locale.ROOT, "%.1f%%", desertRatio * 100) + " des terres sont de véritables déserts.",
                        "ECOLOGICAL", buffer.getLatitude(targetSlot), buffer.getLongitude(targetSlot), year, month, day, 20.0, 5.0
                    ));
                }
            }
        }
    }

    /**
     * Evaluates spatial phase transitions directly across {@link WorldBuffer} and emits calibrated chronicle events.
     *
     * @param year     current simulation year
     * @param month    current simulation month
     * @param buffer   active DOD world buffer
     * @param nations  active polities for institutional PSI evaluation
     * @param scenario current scenario configuration
     */
    public void checkPhaseTransitions(int year, int month, WorldBuffer buffer, List<Polity> nations, org.ether.society.model.Scenario scenario) {
        if (!enableChronicleSingularityObserver || buffer == null || buffer.getCapacity() == 0) {
            return;
        }
        phaseTransitionObserver.evaluatePhaseTransitions(year, month, buffer, nations, this, scenario, random);
    }

    public void triggerEvent(String message) {
        eventQueue.add(message);
    }

    public List<String> flushEvents() {
        List<String> events = new ArrayList<>(eventQueue);
        eventQueue.clear();
        return events;
    }

    public List<String> peekEvents() {
        return new ArrayList<>(eventQueue);
    }

    /**
     * Returns the current number of queued event notifications without copying the underlying list.
     *
     * @return queued event count
     */
    public int getEventQueueSize() {
        return eventQueue.size();
    }

    /** Monotonic total count of spatial events recorded (never saturates at 100-item ring cap). */
    private int totalSpatialEventsRecorded = 0;

    /**
     * Returns the monotonic total count of spatial events recorded so far.
     *
     * @return monotonic spatial event count
     */
    public int getRecentSpatialEventCount() {
        return totalSpatialEventsRecorded;
    }

    /**
     * Returns spatial events recorded since {@code fromCount} (inclusive) even after the 100-item ring buffer wraps.
     *
     * @param fromCount previous value returned by {@link #getRecentSpatialEventCount()}
     * @return list of newly fired {@link ActiveEvent} instances
     */
    public List<ActiveEvent> getRecentSpatialEventsSince(int fromCount) {
        int delta = totalSpatialEventsRecorded - fromCount;
        int size = recentEventsHistory.size();
        if (delta <= 0 || size == 0) {
            return java.util.Collections.emptyList();
        }
        int take = Math.min(size, delta);
        return new ArrayList<>(recentEventsHistory.subList(size - take, size));
    }
}
