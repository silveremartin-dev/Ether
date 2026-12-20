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
     * Computes territorial bounding box from live {@link WorldBuffer} slots when available,
     * falling back to {@link Polity#getTerritory()} when no buffer is bound.
     *
     * @param polity target polity
     * @param wb     live world buffer (nullable)
     * @return territorial bounding box, or {@code null} if empty
     */
    public static WarDiplomacyEngine.BoundingBox computeBoundingBox(Polity polity, WorldBuffer wb) {
        if (polity == null) return null;
        int[] slots = polity.getTerritoryBufferIndices();
        if (wb != null && slots != null && slots.length > 0) {
            double minLat = Double.POSITIVE_INFINITY, maxLat = Double.NEGATIVE_INFINITY;
            double minLon = Double.POSITIVE_INFINITY, maxLon = Double.NEGATIVE_INFINITY;
            int cap = wb.getCapacity();
            boolean any = false;
            for (int slot : slots) {
                if (slot < 0 || slot >= cap) continue;
                double lat = wb.getLatitude(slot), lon = wb.getLongitude(slot);
                if (lat < minLat) minLat = lat;
                if (lat > maxLat) maxLat = lat;
                if (lon < minLon) minLon = lon;
                if (lon > maxLon) maxLon = lon;
                any = true;
            }
            if (any) return new WarDiplomacyEngine.BoundingBox(minLat, maxLat, minLon, maxLon);
        }
        return polity.getTerritory().isEmpty() ? null : WarDiplomacyEngine.BoundingBox.fromTerritory(polity.getTerritory());
    }

    /**
     * Computes boundary friction directly from contiguous {@link WorldBuffer} arrays.
     */
    public static double calculateBoundaryFriction(WorldBuffer wb, int s1, int s2) {
        float[] fp = wb.getFluxPressure();
        double f1 = (fp != null && fp[s1] > 0.0f) ? fp[s1] : 1.0;
        double f2 = (fp != null && fp[s2] > 0.0f) ? fp[s2] : 1.0;
        double baseFriction = Math.max(1.0, (f1 + f2) * 0.5);
        float[] elev = wb.getElevation();
        double e1 = elev != null ? elev[s1] : 0.0;
        double e2 = elev != null ? elev[s2] : 0.0;
        double declivityPenalty = 1.0 + (Math.abs(e1 - e2) / 1000.0) * 1.5;
        float[] water = wb.getWaterResource();
        double barrierMultiplier = (water != null && water[s1] > 100.0f && water[s2] > 100.0f) ? 1.8 : 1.0;
        return baseFriction * declivityPenalty * barrierMultiplier;
    }

    /**
     * Computes Boulding (1962) Loss-of-Strength Gradient projection penalty from the aggressor capital
     * to the contested frontline slot or cell.
     *
     * @param aggressor                   attacking polity
     * @param contact                     frontline border contact
     * @param wb                          live world buffer (nullable)
     * @param logisticalEngineeringFactor state logistical projection factor
     * @return dimensionless projection penalty in \([0, 0.65]\)
     */
    public static double computeLossOfStrengthPenalty(
            Polity aggressor, WarDiplomacyEngine.BorderContact contact, WorldBuffer wb, double logisticalEngineeringFactor) {
        if (aggressor == null || contact == null) return 0.0;
        double capLat, capLon, frontLat, frontLon;
        int capSlot = aggressor.getCapitalBufferIndex();
        int frontSlot = contact.contestedSlot();
        if (wb != null && capSlot >= 0 && capSlot < wb.getCapacity() && frontSlot >= 0 && frontSlot < wb.getCapacity()) {
            capLat = wb.getLatitude(capSlot);
            capLon = wb.getLongitude(capSlot);
            frontLat = wb.getLatitude(frontSlot);
            frontLon = wb.getLongitude(frontSlot);
        } else if (aggressor.getCapital() != null && contact.contestedCell() != null) {
            capLat = aggressor.getCapital().getLatitudeOr(0.0);
            capLon = aggressor.getCapital().getLongitudeOr(0.0);
            frontLat = contact.contestedCell().getLatitudeOr(0.0);
            frontLon = contact.contestedCell().getLongitudeOr(0.0);
        } else {
            return 0.0;
        }
        double dLatKm = (capLat - frontLat) * 111.0;
        double meanLatRad = Math.toRadians(0.5 * (capLat + frontLat));
        double dLonKm = (capLon - frontLon) * 111.0 * Math.cos(meanLatRad);
        double distFrontKm = Math.hypot(dLatKm, dLonKm);
        return Math.min(0.65, (distFrontKm / 4000.0) / Math.max(1.0, logisticalEngineeringFactor * 0.6));
    }

    /**
     * Resolves the {@link H3Cell} belonging to {@code owner} for a given {@link WorldBuffer} slot.
     */
    public static H3Cell resolveCellForSlot(Polity owner, WorldBuffer wb, int slot) {
        if (owner == null || wb == null || slot < 0 || slot >= wb.getCapacity()) return null;
        long h3 = wb.getH3Indexes()[slot];
        for (H3Cell c : owner.getTerritory()) {
            if (c != null && c.getH3Index() != null && c.getH3Index() == h3) return c;
        }
        return null;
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
        if (polity == null) {
            return 0.0;
        }
        int[] slots = polity.getTerritoryBufferIndices();
        boolean hasSlots = wb != null && slots != null && slots.length > 0;
        if (!hasSlots && (polity.getTerritory() == null || polity.getTerritory().isEmpty())) {
            return 0.0;
        }
        double totalUranium = 0.0;
        double weightedPiP = 0.0;
        double totalPop = 0.0;
        OrganismBiophysicalProfile organism = wb != null ? wb.getOrganismProfile() : OrganismBiophysicalProfile.HOMO_SAPIENS;
        if (hasSlots) {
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
     * Computes spatial border contact and average boundary friction between two polities in \(O(N_1)\),
     * using contiguous {@link WorldBuffer} arrays and zero-boxing primitive spatial bins when bound.
     *
     * @param n1 first polity
     * @param n2 second polity
     * @param b1 bounding box of first polity
     * @param b2 bounding box of second polity
     * @param wb live world buffer (nullable)
     * @return border contact descriptor, or {@code null} if non-adjacent
     */
    public static WarDiplomacyEngine.BorderContact findBorderContact(
            Polity n1, Polity n2, WarDiplomacyEngine.BoundingBox b1, WarDiplomacyEngine.BoundingBox b2, WorldBuffer wb) {
        if (n1 == null || n2 == null) return null;
        if (b1 != null && b2 != null && !b1.overlapsWithMargin(b2, 160.0)) return null;
        int[] s1 = n1.getTerritoryBufferIndices();
        int[] s2 = n2.getTerritoryBufferIndices();
        if (wb != null && s1 != null && s1.length > 0 && s2 != null && s2.length > 0) {
            return findBorderContactBuffer(s1, s2, n2.getCapitalBufferIndex(), wb);
        }
        if (n1.getTerritory().isEmpty() || n2.getTerritory().isEmpty()) return null;
        final double binSize = 1.5;
        Map<Long, List<H3Cell>> spatialBins2 = new HashMap<>();
        for (H3Cell c2 : n2.getTerritory()) {
            if (c2 == null) continue;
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
            if (c1 == null) continue;
            double lat1 = c1.getLatitudeOr(0.0);
            double lon1 = c1.getLongitudeOr(0.0);
            int bLat1 = (int) Math.floor(lat1 / binSize);
            int bLon1 = (int) Math.floor(lon1 / binSize);

            for (int dLat = -1; dLat <= 1; dLat++) {
                for (int dLon = -1; dLon <= 1; dLon++) {
                    long neighborKey = (((long) (bLat1 + dLat)) << 32) | ((bLon1 + dLon) & 0xFFFFFFFFL);
                    List<H3Cell> bucket = spatialBins2.get(neighborKey);
                    if (bucket == null) continue;
                    for (H3Cell c2 : bucket) {
                        double lat2 = c2.getLatitudeOr(0.0);
                        double lon2 = c2.getLongitudeOr(0.0);
                        double dLatKm = (lat1 - lat2) * 111.0;
                        if (Math.abs(dLatKm) > 150.0) continue;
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
                                return new WarDiplomacyEngine.BorderContact(totalFriction / count, bestContestedCell, -1);
                            }
                        }
                    }
                }
            }
        }
        return count > 0 ? new WarDiplomacyEngine.BorderContact(totalFriction / count, bestContestedCell, -1) : null;
    }

    private static WarDiplomacyEngine.BorderContact findBorderContactBuffer(
            int[] s1, int[] s2, int defCapSlot, WorldBuffer wb) {
        final double binSize = 1.5;
        int cap = wb.getCapacity();
        int tableSize = Integer.highestOneBit(Math.max(16, s2.length * 4 - 1)) << 1;
        int mask = tableSize - 1;
        long[] binKeys = new long[tableSize];
        int[] binHead = new int[tableSize];
        java.util.Arrays.fill(binHead, -1);
        int[] nextIdx = new int[s2.length];

        for (int k = 0; k < s2.length; k++) {
            int slot = s2[k];
            if (slot < 0 || slot >= cap) continue;
            int bLat = (int) Math.floor(wb.getLatitude(slot) / binSize);
            int bLon = (int) Math.floor(wb.getLongitude(slot) / binSize);
            long key = (((long) bLat) << 32) | (bLon & 0xFFFFFFFFL);
            int idx = ((int) (key ^ (key >>> 32))) & mask;
            while (binHead[idx] != -1 && binKeys[idx] != key) {
                idx = (idx + 1) & mask;
            }
            binKeys[idx] = key;
            nextIdx[k] = binHead[idx];
            binHead[idx] = k;
        }

        double totalFriction = 0.0;
        int count = 0;
        int bestContestedSlot = -1;
        double minFoundDistSq = Double.POSITIVE_INFINITY;

        for (int slot1 : s1) {
            if (slot1 < 0 || slot1 >= cap) continue;
            double lat1 = wb.getLatitude(slot1);
            double lon1 = wb.getLongitude(slot1);
            int bLat1 = (int) Math.floor(lat1 / binSize);
            int bLon1 = (int) Math.floor(lon1 / binSize);

            for (int dLat = -1; dLat <= 1; dLat++) {
                for (int dLon = -1; dLon <= 1; dLon++) {
                    long neighborKey = (((long) (bLat1 + dLat)) << 32) | ((bLon1 + dLon) & 0xFFFFFFFFL);
                    int idx = ((int) (neighborKey ^ (neighborKey >>> 32))) & mask;
                    while (binHead[idx] != -1 && binKeys[idx] != neighborKey) {
                        idx = (idx + 1) & mask;
                    }
                    int node = binHead[idx];
                    while (node != -1) {
                        int slot2 = s2[node];
                        node = nextIdx[node];
                        double lat2 = wb.getLatitude(slot2);
                        double lon2 = wb.getLongitude(slot2);
                        double dLatKm = (lat1 - lat2) * 111.0;
                        if (Math.abs(dLatKm) > 150.0) continue;
                        double meanLatRad = Math.toRadians((lat1 + lat2) * 0.5);
                        double dLonKm = (lon1 - lon2) * 111.0 * Math.cos(meanLatRad);
                        double distSq = dLatKm * dLatKm + dLonKm * dLonKm;
                        if (distSq <= 150.0 * 150.0) {
                            totalFriction += calculateBoundaryFriction(wb, slot1, slot2);
                            count++;
                            if (distSq < minFoundDistSq && slot2 != defCapSlot) {
                                minFoundDistSq = distSq;
                                bestContestedSlot = slot2;
                            }
                            if (count >= 100) {
                                return new WarDiplomacyEngine.BorderContact(totalFriction / count, null, bestContestedSlot);
                            }
                        }
                    }
                }
            }
        }
        return count > 0 ? new WarDiplomacyEngine.BorderContact(totalFriction / count, null, bestContestedSlot) : null;
    }
}
