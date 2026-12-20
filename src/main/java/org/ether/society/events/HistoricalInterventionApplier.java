/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.events;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.database.Polity;
import org.ether.society.model.PhysicalUnitsHelper;
import org.ether.society.model.SpatialSurfaceHelper;

import java.util.List;

/**
 * Package-private collaborator applying active {@link HistoricalIntervention} biophysical and
 * institutional deltas directly onto {@link WorldBuffer} and {@link Polity} state (100% DoD)
 * while enforcing Lavoisier raw-material debit and Contract 3 resolution invariance.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.8
 */
final class HistoricalInterventionApplier {

    private HistoricalInterventionApplier() {}

    static void applyActiveInterventions(List<HistoricalIntervention> activeInterventions,
                                         int year, int month, int day,
                                         WorldBuffer worldBuffer, List<Polity> nations) {
        if (worldBuffer == null || worldBuffer.getCapacity() == 0) return;

        activeInterventions.removeIf(hi -> {
            if (hi.isExpired(year, month, day)) {
                hi.setCompleted(true);
                return true;
            }
            return false;
        });

        int wbCap = worldBuffer.getCapacity();
        double dtYears = worldBuffer.getLastTickDtYears() > 0.0
                ? worldBuffer.getLastTickDtYears()
                : (1.0 / 12.0);
        float[] fluxArr = worldBuffer.getFluxPressure();
        float[] popArr = worldBuffer.getHumanPopulation();
        float[] metalArr = worldBuffer.getMetalResource();
        float[] woodArr = worldBuffer.getWoodResource();
        float[] capArr = worldBuffer.getResourceCapital();
        float[] socArr = worldBuffer.getSoilOrganicCarbon();

        for (HistoricalIntervention hi : activeInterventions) {
            if (!hi.isActive(year, month, day)) continue;
            double stepFraction = Math.min(1.0, dtYears / Math.max(1.0, hi.getDurationYears()));

            for (int i = 0; i < wbCap; i++) {
                if (!hi.isInsideRadius(worldBuffer.getLatitude(i), worldBuffer.getLongitude(i))) continue;

                if (hi.getMovementFrictionMultiplier() < 1.0 && fluxArr != null) {
                    double targetFloor = Math.max(0.2, hi.getMovementFrictionMultiplier());
                    double friction = fluxArr[i];
                    fluxArr[i] = (float) Math.max(targetFloor, friction - (friction - targetFloor) * stepFraction);
                }
                if (hi.getCapitalBonusGJ() != 0 && popArr != null && capArr != null) {
                    double pop = popArr[i];
                    double areaScale = Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, i));
                    if (pop > 1.0 * areaScale) {
                        double rawDeltaCapKg = (hi.getCapitalBonusGJ() / 0.015) * areaScale * stepFraction;
                        double maxCellDelta = Math.max(10.0 * areaScale, pop * 15.0 * dtYears);
                        double deltaCap = Math.clamp(rawDeltaCapKg, -maxCellDelta, maxCellDelta);
                        if (deltaCap > 0.0 && metalArr != null && woodArr != null) {
                            double metalNeededT = PhysicalUnitsHelper.kgToMetricTonnes(deltaCap * 0.05);
                            double woodNeededT = PhysicalUnitsHelper.kgToMetricTonnes(deltaCap * 0.07);
                            double availMetalT = Math.max(0.0, metalArr[i]);
                            double availWoodT = Math.max(0.0, woodArr[i]);
                            double matRatio = Math.min(1.0, Math.min(
                                    metalNeededT > 1e-9 ? availMetalT / metalNeededT : 1.0,
                                    woodNeededT > 1e-9 ? availWoodT / woodNeededT : 1.0));
                            deltaCap *= matRatio;
                            metalArr[i] = (float) Math.max(0.0, availMetalT - metalNeededT * matRatio);
                            woodArr[i] = (float) Math.max(0.0, availWoodT - woodNeededT * matRatio);
                        }
                        float[] kStruct = worldBuffer.getCapitalStructural();
                        float[] kConv = worldBuffer.getCapitalConverter();
                        if (kStruct != null) {
                            if (kStruct[i] <= 0.0f && (kConv == null || kConv[i] <= 0.0f) && capArr[i] > 0.0f) {
                                kStruct[i] = capArr[i];
                            }
                            kStruct[i] = (float) Math.max(0.0, kStruct[i] + deltaCap);
                            worldBuffer.syncTotalCapitalSlot(i);
                        } else {
                            capArr[i] = (float) Math.max(0.0, capArr[i] + deltaCap);
                        }
                    }
                }
                if (hi.getCarryingCapacityMultiplier() > 1.0 && popArr != null && socArr != null) {
                    double pop = popArr[i];
                    double areaScale = Math.max(1e-5, SpatialSurfaceHelper.resolveAreaScaleVsRes4(worldBuffer, i));
                    if (pop > 1.0 * areaScale) {
                        double socBoost = Math.min(1.5, (hi.getCarryingCapacityMultiplier() - 1.0) * 10.0 * stepFraction);
                        socArr[i] = (float) Math.min(150.0, socArr[i] + socBoost);
                    }
                }
            }

            if (nations != null && !nations.isEmpty()
                    && (hi.getStateCapacityDelta() != 0 || hi.getAsabiyyahDelta() != 0
                    || hi.getPoliticalInstabilityDelta() != 0 || hi.getEliteOverproductionDelta() != 0)) {
                for (Polity owner : nations) {
                    if (owner == null) continue;
                    int[] slots = owner.getTerritoryBufferIndices();
                    if (slots == null || slots.length == 0) continue;
                    boolean inside = false;
                    for (int slot : slots) {
                        if (slot >= 0 && slot < wbCap
                                && hi.isInsideRadius(worldBuffer.getLatitude(slot), worldBuffer.getLongitude(slot))) {
                            inside = true;
                            break;
                        }
                    }
                    if (inside) {
                        if (hi.getStateCapacityDelta() != 0) owner.setStateCapacity(Math.clamp(owner.getStateCapacity() + hi.getStateCapacityDelta() * stepFraction, 0.0, 1.0));
                        if (hi.getAsabiyyahDelta() != 0) owner.setAsabiyyah(Math.clamp(owner.getAsabiyyah() + hi.getAsabiyyahDelta() * stepFraction, 0.0, 1.0));
                        if (hi.getPoliticalInstabilityDelta() != 0) owner.setPoliticalInstability(Math.clamp(owner.getPoliticalInstability() + hi.getPoliticalInstabilityDelta() * stepFraction, 0.0, 1.0));
                        if (hi.getEliteOverproductionDelta() != 0) owner.setEliteOverproduction(Math.clamp(owner.getEliteOverproduction() + hi.getEliteOverproductionDelta() * stepFraction, 0.0, 1.0));
                    }
                }
            }
        }
    }
}
