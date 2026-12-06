/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.math.SmoothMath;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.model.OrganismBiophysicalProfile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stateless spatial border-contact, Boulding Loss-of-Strength Gradient, and exosomatic/nuclear
 * deterrence helper for {@link WarDiplomacyEngine}.
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class WarDiplomacyDeterrenceHelper {

    private WarDiplomacyDeterrenceHelper() {
    }

    /**
     * Computes Boulding (1962) Loss-of-Strength Gradient projection penalty from the aggressor capital
     * to the contested frontline cell.
     *
     * @param aggressor                 attacking polity
     * @param contestedCell             frontline contested cell
     * @param logisticalEngineeringFactor state logistical projection factor
     * @return dimensionless projection penalty in \([0, 0.65]\)
     */
    public static double computeLossOfStrengthPenalty(Polity aggressor, H3Cell contestedCell, double logisticalEngineeringFactor) {
        if (aggressor == null || aggressor.getCapital() == null || contestedCell == null) {
            return 0.0;
        }
        double dLatKm = (aggressor.getCapital().getLatitudeOr(0.0) - contestedCell.getLatitudeOr(0.0)) * 111.0;
        double meanLatRad = Math.toRadians(0.5 * (aggressor.getCapital().getLatitudeOr(0.0) + contestedCell.getLatitudeOr(0.0)));
        double dLonKm = (aggressor.getCapital().getLongitudeOr(0.0) - contestedCell.getLongitudeOr(0.0)) * 111.0 * Math.cos(meanLatRad);
        double distFrontKm = Math.hypot(dLatKm, dLonKm);
        return Math.min(0.65, (distFrontKm / 4000.0) / Math.max(1.0, logisticalEngineeringFactor * 0.6));
    }

    /**
     * Computes exosomatic and nuclear deterrence margin for a polity from live {@link WorldBuffer}
     * uranium reserves (\(U > 0\)) and dimensionless exosomatic power ratio (\(\Pi_P > 5.2\)).
     *
     * @param polity   polity being evaluated
     * @param wb       live world buffer (nullable)
     * @param h3ToSlot H3 index to slot map (nullable)
     * @return dimensionless deterrence margin
     */
    public static double computePolityDeterrence(Polity polity, WorldBuffer wb, Map<Long, Integer> h3ToSlot) {
        if (polity == null || polity.getTerritory() == null || polity.getTerritory().isEmpty()) {
            return 0.0;
        }
        double totalUranium = 0.0;
        double weightedPiP = 0.0;
        double totalPop = 0.0;
        OrganismBiophysicalProfile organism = wb != null ? wb.getOrganismProfile() : OrganismBiophysicalProfile.HOMO_SAPIENS;
        int[] slots = polity.getTerritoryBufferIndices();
        if (wb != null && slots != null && slots.length > 0) {
            float[] uranArr = wb.getResourceUranium();
            float[] popArr = wb.getHumanPopulation();
            int cap = wb.getCapacity();
            int limit = Math.min(slots.length, 120);
            for (int k = 0; k < limit; k++) {
                int slot = slots[k];
                if (slot < 0 || slot >= cap) continue;
                if (uranArr != null) {
                    totalUranium += Math.max(0.0, uranArr[slot]);
                }
                double p = Math.max(0.0, popArr[slot]);
                if (p > 0.0) {
                    weightedPiP += p * organism.computeMetabolicRatio(wb.computeCellPowerWattsPerCapita(slot));
                    totalPop += p;
                }
            }
        } else {
            int sampled = 0;
            for (H3Cell cell : polity.getTerritory()) {
                if (cell == null) {
                    continue;
                }
                if (wb != null && h3ToSlot != null) {
                    Integer slot = h3ToSlot.get(cell.getH3Index());
                    if (slot != null && slot >= 0 && slot < wb.getCapacity()) {
                        if (wb.getResourceUranium() != null) {
                            totalUranium += Math.max(0.0, wb.getResourceUranium()[slot]);
                        }
                        double p = Math.max(0.0, wb.getHumanPopulation()[slot]);
                        if (p > 0.0) {
                            weightedPiP += p * organism.computeMetabolicRatio(wb.computeCellPowerWattsPerCapita(slot));
                            totalPop += p;
                        }
                        sampled++;
                        if (sampled >= 120) {
                            break;
                        }
                        continue;
                    }
                }
                totalUranium += Math.max(0.0, cell.getResourceUraniumOr(0.0));
                sampled++;
                if (sampled >= 120) {
                    break;
                }
            }
        }
        double meanPiP = totalPop > 0.0 ? (weightedPiP / totalPop) : 1.0;
        double industrialGate = SmoothMath.sigmoid(meanPiP, 5.2, 0.8);
        double nuclearGate = totalUranium > 0.01 ? SmoothMath.sigmoid(totalUranium, 0.5, 0.25) : 0.0;
        return 0.28 * industrialGate + 0.75 * industrialGate * nuclearGate;
    }

    /**
     * Computes spatial border contact and average boundary friction between two polities in \(O(N_1)\).
     *
     * @param n1 first polity
     * @param n2 second polity
     * @param b1 bounding box of first polity
     * @param b2 bounding box of second polity
     * @return border contact descriptor, or {@code null} if non-adjacent
     */
    public static WarDiplomacyEngine.BorderContact findBorderContact(
            Polity n1, Polity n2, WarDiplomacyEngine.BoundingBox b1, WarDiplomacyEngine.BoundingBox b2) {
        if (n1 == null || n2 == null || n1.getTerritory().isEmpty() || n2.getTerritory().isEmpty()) {
            return null;
        }
        if (b1 != null && b2 != null && !b1.overlapsWithMargin(b2, 160.0)) {
            return null;
        }
        final double binSize = 1.5;
        Map<Long, List<H3Cell>> spatialBins2 = new HashMap<>();
        for (H3Cell c2 : n2.getTerritory()) {
            if (c2 == null) {
                continue;
            }
            int bLat = (int) Math.floor(c2.getLatitudeOr(0.0) / binSize);
            int bLon = (int) Math.floor(c2.getLongitudeOr(0.0) / binSize);
            long key = (((long) bLat) << 32) | (bLon & 0xFFFFFFFFL);
            spatialBins2.computeIfAbsent(key, k -> new ArrayList<>()).add(c2);
        }

        double totalFriction = 0.0;
        int count = 0;
        H3Cell bestContestedCell = null;
        double minFoundDistSq = Double.POSITIVE_INFINITY;

        for (H3Cell c1 : n1.getTerritory()) {
            if (c1 == null) {
                continue;
            }
            double lat1 = c1.getLatitudeOr(0.0);
            double lon1 = c1.getLongitudeOr(0.0);
            int bLat1 = (int) Math.floor(lat1 / binSize);
            int bLon1 = (int) Math.floor(lon1 / binSize);

            for (int dLat = -1; dLat <= 1; dLat++) {
                for (int dLon = -1; dLon <= 1; dLon++) {
                    long neighborKey = (((long) (bLat1 + dLat)) << 32) | ((bLon1 + dLon) & 0xFFFFFFFFL);
                    List<H3Cell> bucket = spatialBins2.get(neighborKey);
                    if (bucket == null) {
                        continue;
                    }
                    for (H3Cell c2 : bucket) {
                        double lat2 = c2.getLatitudeOr(0.0);
                        double lon2 = c2.getLongitudeOr(0.0);
                        double dLatKm = (lat1 - lat2) * 111.0;
                        if (Math.abs(dLatKm) > 150.0) {
                            continue;
                        }
                        double meanLatRad = Math.toRadians((lat1 + lat2) * 0.5);
                        double dLonKm = (lon1 - lon2) * 111.0 * Math.cos(meanLatRad);
                        double distSq = dLatKm * dLatKm + dLonKm * dLonKm;
                        if (distSq <= 150.0 * 150.0) {
                            totalFriction += WarDiplomacyEngine.calculateBoundaryFriction(c1, c2);
                            count++;
                            if (distSq < minFoundDistSq && c2 != n2.getCapital()) {
                                minFoundDistSq = distSq;
                                bestContestedCell = c2;
                            }
                            if (count >= 100) {
                                return new WarDiplomacyEngine.BorderContact(totalFriction / count, bestContestedCell);
                            }
                        }
                    }
                }
            }
        }
        return count > 0 ? new WarDiplomacyEngine.BorderContact(totalFriction / count, bestContestedCell) : null;
    }
}
