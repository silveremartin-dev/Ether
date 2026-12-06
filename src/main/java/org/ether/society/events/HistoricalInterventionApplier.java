/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.PhysicalUnitsHelper;
import org.ether.society.model.SpatialSurfaceHelper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Package-private collaborator applying active {@link HistoricalIntervention} biophysical and
 * institutional deltas onto {@link H3Cell}, {@link WorldBuffer}, and {@link Polity} state
 * while enforcing Lavoisier raw-material debit and Contract 3 resolution invariance.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.7
 */
final class HistoricalInterventionApplier {

    private HistoricalInterventionApplier() {}

    static void applyActiveInterventions(List<HistoricalIntervention> activeInterventions,
                                         int year, int month, int day,
                                         List<H3Cell> cells, WorldBuffer worldBuffer) {
        if (cells == null || cells.isEmpty()) return;

        activeInterventions.removeIf(hi -> {
            if (hi.isExpired(year, month, day)) {
                hi.setCompleted(true);
                return true;
            }
            return false;
        });

        int wbCap = worldBuffer != null ? worldBuffer.getCapacity() : 0;
        double dtYears = (worldBuffer != null && worldBuffer.getLastTickDtYears() > 0.0)
                ? worldBuffer.getLastTickDtYears()
                : (1.0 / 12.0);
        for (HistoricalIntervention hi : activeInterventions) {
            if (!hi.isActive(year, month, day)) continue;
            double stepFraction = Math.min(1.0, dtYears / Math.max(1.0, hi.getDurationYears()));
            Set<Polity> affectedPolities = new LinkedHashSet<>();

            for (int i = 0; i < cells.size(); i++) {
                H3Cell cell = cells.get(i);
                if (cell == null || cell.getLatitude() == null || cell.getLongitude() == null) continue;
                if (!hi.isInsideRadius(cell.getLatitude(), cell.getLongitude())) continue;
                boolean hasWb = (worldBuffer != null && i < wbCap);

                if (hi.getMovementFrictionMultiplier() < 1.0) {
                    double targetFloor = Math.max(0.2, hi.getMovementFrictionMultiplier());
                    double friction = hasWb && worldBuffer.getFluxPressure() != null
                            ? worldBuffer.getFluxPressure()[i]
                            : (cell.getMovementFriction() != null ? cell.getMovementFriction() : 1.0);
                    double newFriction = Math.max(targetFloor, friction - (friction - targetFloor) * stepFraction);
                    cell.setMovementFriction(newFriction);
                    if (hasWb && worldBuffer.getFluxPressure() != null) {
                        worldBuffer.getFluxPressure()[i] = (float) newFriction;
                    }
                }
                if (hi.getCapitalBonusGJ() != 0) {
                    double pop = hasWb && worldBuffer.getHumanPopulation() != null
                            ? worldBuffer.getHumanPopulation()[i]
                            : (cell.getPopulation() != null ? cell.getPopulation() : 0.0);
                    double areaScale = hasWb ? Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, i)) : 1.0;
                    if (pop > 1.0 * areaScale) {
                        double rawDeltaCapKg = (hi.getCapitalBonusGJ() / 0.015) * areaScale * stepFraction;
                        double maxCellDelta = Math.max(10.0 * areaScale, pop * 15.0 * dtYears);
                        double deltaCap = Math.clamp(rawDeltaCapKg, -maxCellDelta, maxCellDelta);
                        if (deltaCap > 0.0 && hasWb && worldBuffer.getMetalResource() != null && worldBuffer.getWoodResource() != null) {
                            double metalNeededT = PhysicalUnitsHelper.kgToMetricTonnes(deltaCap * 0.05);
                            double woodNeededT = PhysicalUnitsHelper.kgToMetricTonnes(deltaCap * 0.07);
                            double availMetalT = Math.max(0.0, worldBuffer.getMetalResource()[i]);
                            double availWoodT = Math.max(0.0, worldBuffer.getWoodResource()[i]);
                            double matRatio = Math.min(1.0, Math.min(
                                    metalNeededT > 1e-9 ? availMetalT / metalNeededT : 1.0,
                                    woodNeededT > 1e-9 ? availWoodT / woodNeededT : 1.0));
                            deltaCap *= matRatio;
                            worldBuffer.getMetalResource()[i] = (float) Math.max(0.0, availMetalT - metalNeededT * matRatio);
                            worldBuffer.getWoodResource()[i] = (float) Math.max(0.0, availWoodT - woodNeededT * matRatio);
                        }
                        double cap = hasWb && worldBuffer.getResourceCapital() != null
                                ? worldBuffer.getResourceCapital()[i]
                                : (cell.getResourceCapital() != null ? cell.getResourceCapital() : 0.0);
                        double newCap = Math.max(0.0, cap + deltaCap);
                        cell.setResourceCapital(newCap);
                        if (hasWb && worldBuffer.getResourceCapital() != null) {
                            worldBuffer.getResourceCapital()[i] = (float) newCap;
                        }
                    }
                }
                if (hi.getCarryingCapacityMultiplier() > 1.0) {
                    double pop = hasWb && worldBuffer.getHumanPopulation() != null
                            ? worldBuffer.getHumanPopulation()[i]
                            : (cell.getPopulation() != null ? cell.getPopulation() : 0.0);
                    double areaScale = hasWb ? Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, i)) : 1.0;
                    if (pop > 1.0 * areaScale && hasWb && worldBuffer.getSoilOrganicCarbon() != null) {
                        double socBoost = Math.min(1.5, (hi.getCarryingCapacityMultiplier() - 1.0) * 10.0 * stepFraction);
                        worldBuffer.getSoilOrganicCarbon()[i] = (float) Math.min(150.0, worldBuffer.getSoilOrganicCarbon()[i] + socBoost);
                    }
                }
                Polity owner = cell.getOwner();
                if (owner != null) affectedPolities.add(owner);
            }

            double polityStepScale = stepFraction;
            for (Polity owner : affectedPolities) {
                if (hi.getStateCapacityDelta() != 0) owner.setStateCapacity(Math.clamp(owner.getStateCapacity() + hi.getStateCapacityDelta() * polityStepScale, 0.0, 1.0));
                if (hi.getAsabiyyahDelta() != 0) owner.setAsabiyyah(Math.clamp(owner.getAsabiyyah() + hi.getAsabiyyahDelta() * polityStepScale, 0.0, 1.0));
                if (hi.getPoliticalInstabilityDelta() != 0) owner.setPoliticalInstability(Math.clamp(owner.getPoliticalInstability() + hi.getPoliticalInstabilityDelta() * polityStepScale, 0.0, 1.0));
                if (hi.getEliteOverproductionDelta() != 0) owner.setEliteOverproduction(Math.clamp(owner.getEliteOverproduction() + hi.getEliteOverproductionDelta() * polityStepScale, 0.0, 1.0));
            }
        }
    }
}
