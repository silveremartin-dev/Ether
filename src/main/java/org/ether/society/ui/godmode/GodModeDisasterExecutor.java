/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.ui.godmode;

import org.ether.society.core.EventPhysicalImpactExecutor;
import org.ether.society.core.H3SimulationEngine;
import org.ether.society.data.DODDataGenerator;
import org.ether.society.database.H3Cell;
import org.ether.society.model.ClimateEvent;

/**
 * UI-facing Console Facade for God Mode disaster injection, terraforming brushes, and interventions.
 *
 * <p>Strictly delegates all physical, thermodynamic, epidemiological, and demographic forcing
 * to the headless {@link EventPhysicalImpactExecutor} in the core simulation engine.</p>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public final class GodModeDisasterExecutor {

    private GodModeDisasterExecutor() {
        // Utility class
    }

    /**
     * Finds the closest simulation cell to the specified latitude and longitude coordinates.
     */
    public static H3Cell findNearestCell(H3SimulationEngine engine, double lat, double lng) {
        if (engine == null || engine.getCells() == null) return null;
        return EventPhysicalImpactExecutor.findNearestCell(engine.getCells(), lat, lng);
    }

    /**
     * Checks if the event type is strictly terrestrial (cannot occur in deep ocean).
     */
    public static boolean isTerrestrialEventType(String type) {
        return EventPhysicalImpactExecutor.isTerrestrialEventType(type);
    }

    /**
     * Checks if the event type requires oceanic or coastal coordinates.
     */
    public static boolean isOceanicEventType(String type) {
        return EventPhysicalImpactExecutor.isOceanicEventType(type);
    }

    /**
     * Executes physical, climatic, or sociological forcing across spatial simulation cells.
     */
    public static void executePhysicalForcing(H3SimulationEngine engine, String type, double mag, double lat, double lng, double radiusKm) {
        executePhysicalForcing(engine, type, type, mag, lat, lng, radiusKm, ClimateEvent.getDefaultDurationDaysForType(type));
    }

    /**
     * Executes physical, climatic, epidemiological, or sociological forcing across spatial simulation cells,
     * preserving the full event name (required for pathogen profile resolution) and duration.
     */
    public static void executePhysicalForcing(
            H3SimulationEngine engine,
            String type,
            String name,
            double mag,
            double lat,
            double lng,
            double radiusKm,
            int durationDays) {
        if (engine == null || type == null) return;
        int effectiveDuration = durationDays > 0 ? durationDays : ClimateEvent.getDefaultDurationDaysForType(type);
        String effectiveName = (name != null && !name.isBlank()) ? name : type;
        EventPhysicalImpactExecutor.executeEventForcing(engine, type, effectiveName, mag, lat, lng, 10.0, radiusKm, effectiveDuration);
    }

    /**
     * Applies demographic injection at epicenter coordinates, reconciling both {@code WorldBuffer}
     * and {@code AgentBuffer} (Contract 4) so the change persists across {@code DemographicKernel} ticks.
     */
    public static H3Cell injectPopulationAtEpicenter(H3SimulationEngine engine, double lat, double lng, int popCount) {
        H3Cell nearest = findNearestCell(engine, lat, lng);
        if (nearest != null) {
            int newPop = Math.max(0, nearest.getPopulationOr(0) + popCount);
            nearest.setPopulation(newPop);
            nearest.setHumanPopulation((double) newPop);
            if (engine.getWorldBuffer() != null && engine.getCells() != null) {
                int idx = engine.getCells().indexOf(nearest);
                if (idx >= 0 && idx < engine.getWorldBuffer().getCapacity()) {
                    float[] popArr = engine.getWorldBuffer().getHumanPopulation();
                    float[] preSnap = popArr.clone();
                    popArr[idx] = (float) newPop;
                    if (engine.getAgentBuffer() != null) {
                        int cap = engine.getWorldBuffer().getCapacity();
                        double dtYr = engine.getWorldBuffer().getLastTickDtYears() > 0.0 ? engine.getWorldBuffer().getLastTickDtYears() : (1.0 / 12.0);
                        org.ether.society.core.H3BufferSyncHelper.reconcileEngineDemographicDeltas(
                                engine.getWorldBuffer(), engine.getAgentBuffer(), preSnap, cap, dtYr, new boolean[cap], new float[cap]);
                    }
                }
            }
        }
        return nearest;
    }

    /**
     * Injects global agricultural food stocks into all simulation cells.
     */
    public static void injectGlobalFood(H3SimulationEngine engine, double amount) {
        if (engine != null && engine.getWorldBuffer() != null && engine.getWorldBuffer().getFoodResource() != null) {
            float[] food = engine.getWorldBuffer().getFoodResource();
            for (int i = 0; i < engine.getWorldBuffer().getCapacity(); i++) {
                food[i] = (float) Math.max(0.0, food[i] + amount);
            }
            engine.syncBufferToCells();
        } else if (engine != null && engine.getCells() != null) {
            for (H3Cell c : engine.getCells()) {
                if (c == null) continue;
                c.setFoodResource((c.getFoodResource() != null ? c.getFoodResource() : 0.0) + amount);
            }
        }
    }

    /**
     * Executes cataclysmic mass extinction cutting world population by percentage,
     * reconciling {@code WorldBuffer} and {@code AgentBuffer} (Contract 4).
     */
    public static void triggerMassExtinction(H3SimulationEngine engine, double fractionRemaining) {
        double safeFrac = Math.clamp(fractionRemaining, 0.0, 1.0);
        if (engine != null && engine.getWorldBuffer() != null && engine.getWorldBuffer().getHumanPopulation() != null) {
            float[] popArr = engine.getWorldBuffer().getHumanPopulation();
            float[] preSnap = popArr.clone();
            int cap = engine.getWorldBuffer().getCapacity();
            for (int i = 0; i < cap; i++) {
                popArr[i] = (float) Math.max(0.0, popArr[i] * safeFrac);
            }
            if (engine.getAgentBuffer() != null) {
                double dtYr = engine.getWorldBuffer().getLastTickDtYears() > 0.0 ? engine.getWorldBuffer().getLastTickDtYears() : (1.0 / 12.0);
                org.ether.society.core.H3BufferSyncHelper.reconcileEngineDemographicDeltas(
                        engine.getWorldBuffer(), engine.getAgentBuffer(), preSnap, cap, dtYr, new boolean[cap], new float[cap]);
            }
            engine.syncBufferToCells();
        } else if (engine != null && engine.getCells() != null) {
            for (H3Cell c : engine.getCells()) {
                if (c == null) continue;
                c.setPopulation((int) (c.getPopulationOr(0) * safeFrac));
            }
        }
    }

    /**
     * Record representing a local terraform brush modification outcome.
     */
    public record BrushOutcome(H3Cell cell, String type, String title, String description, double magnitude) {}

    /**
     * Applies a localized ecological or physical terraform brush to the nearest cell.
     */
    public static BrushOutcome applyTerraformBrush(H3SimulationEngine engine, int selectedIdx, double lat, double lng) {
        if (engine == null || engine.getCells() == null) return null;
        EventPhysicalImpactExecutor.HeadlessBrushOutcome outcome = EventPhysicalImpactExecutor.applyTerraformBrush(
                engine.getCells(), engine.getWorldBuffer(), selectedIdx, lat, lng);
        if (outcome == null) return null;
        return new BrushOutcome(outcome.cell(), outcome.type(), outcome.title(), outcome.description(), outcome.magnitude());
    }
}
