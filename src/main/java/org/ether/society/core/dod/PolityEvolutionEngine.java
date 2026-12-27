/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.core.dod;

import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.util.DeterministicPRNG;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * <h1>Law 6 — Endogenous Polity Genesis, Conductance-Bounded Borders, War-Fiscal Co-Evolution &amp; Fragmentation</h1>
 * <p>
 * Enables autonomous emergence, expansion, geopolitical competition, institutional opening, and
 * Tainter/SDT fragmentation of sovereign polities from zero initial states (e.g. \(-100\,000\,\text{BP}\)
 * Grand Run) while remaining seamlessly compatible with pre-seeded historical polities.
 * </p>
 * <ul>
 *   <li><b>Endogenous Nucleation</b> (Mayshar, Moav &amp; Pascali 2022): stateless cells with high seasonal
 *       appropriability, caloric surplus, and coordination labor (\(\theta_{\text{coord}}\)) nucleate polities.</li>
 *   <li><b>Logistical Border Stabilization</b> (Turchin 2003, 2013): expansion along anisotropic conductance
 *       \(G_{ij}\) halts organically at mountain/desert/ocean barriers or where projection cost exceeds fiscal yield.</li>
 *   <li><b>War-Fiscal Co-Evolution &amp; Open-Access Inclusiveness</b> (Tilly 1990; Besley &amp; Persson 2009;
 *       North, Wallis &amp; Weingast 2009; Acemoglu &amp; Robinson 2012): border competition builds
 *       {@code fiscalCapacity} and real {@code sovereignDebtGJ}, while rising urban craft &amp; human capital
 *       drives {@code institutionalInclusiveness} (compressing apex elite extraction, resolving {@code LIM-12}).</li>
 * </ul>
 *
 * @author Silvere Martin-Michiellot
 * @version 2.0.0
 */
public final class PolityEvolutionEngine {

    private static final int MAX_POLITIES = 128;

    private PolityEvolutionEngine() {
    }

    /**
     * Executes one polity evolution pass directly on {@link WorldBuffer} and the active polity list.
     *
     * @param polities  mutable list of active polities
     * @param world     contiguous world buffer
     * @param h3ToCell  optional map from H3 index to {@link H3Cell} for UI territory sync (may be null)
     * @param seed      deterministic scenario seed
     * @param dtYears   time step in Julian years
     */
    public static void tick(List<Polity> polities, WorldBuffer world, Map<Long, H3Cell> h3ToCell, long seed, double dtYears) {
        tick(polities, world, h3ToCell, seed, dtYears, null, null);
    }

    /**
     * Executes one polity evolution pass directly on {@link WorldBuffer} and the active polity list,
     * optionally using {@link NetworkFlowKernel}'s continuous nautical reach fields for overseas
     * maritime empire projection (Boulding 1962; Braudel 1972; Turchin 2003).
     *
     * @param polities         mutable list of active polities
     * @param world            contiguous world buffer
     * @param h3ToCell         optional map from H3 index to {@link H3Cell} for UI territory sync (may be null)
     * @param seed             deterministic scenario seed
     * @param dtYears          time step in Julian years
     * @param oceanOriginPort  optional originating port index per ocean cell from {@link NetworkFlowKernel}
     * @param oceanNavStrength optional continuous nautical reach strength in \([0, 1]\) per ocean cell
     */
    public static void tick(List<Polity> polities, WorldBuffer world, Map<Long, H3Cell> h3ToCell, long seed, double dtYears,
                            int[] oceanOriginPort, float[] oceanNavStrength) {
        if (polities == null || world == null || dtYears <= 0.0) {
            return;
        }
        int cap = world.getCapacity();
        if (cap == 0) {
            return;
        }
        int[] polityIdArr = world.getPolityId();
        float[] popArr = world.getHumanPopulation();
        float[] appArr = world.getSeasonalAppropriability();
        float[] kStructArr = world.getCapitalStructural();
        float[] psiConvArr = world.getConverterPowerDensity();
        float[] humanCapArr = world.getHumanCapital();
        float[] thetaCraftArr = world.getThetaCraft();
        float[] usefulWorkArr = world.getUsefulWorkFlux();
        float[] giniArr = world.getGiniIndex();
        int[] nbrs = world.getNeighborIndexes();
        float[] edgeCond = world.getEdgeConductance();
        long[] h3Arr = world.getH3Indexes();

        // 1. Seed WorldBuffer.polityId[] from pre-loaded polities ONLY on initial unassigned buffer (preserves secessions)
        boolean anyAssigned = false;
        for (int i = 0; i < cap; i++) {
            if (polityIdArr[i] >= 0) {
                anyAssigned = true;
                break;
            }
        }
        if (!anyAssigned) {
            for (int pIdx = 0; pIdx < polities.size(); pIdx++) {
                Polity p = polities.get(pIdx);
                if (p == null) continue;
                int[] slots = p.getTerritoryBufferIndices();
                if (slots != null) {
                    for (int s : slots) {
                        if (s >= 0 && s < cap && polityIdArr[s] == -1) {
                            polityIdArr[s] = pIdx;
                        }
                    }
                }
            }
        }

        // 2. Endogenous Polity Nucleation (stateless cells crossing appropriable surplus & coordination threshold)
        if (polities.size() < MAX_POLITIES) {
            int maxNewPerTick = 2;
            int created = 0;
            for (int i = 0; i < cap && created < maxNewPerTick && polities.size() < MAX_POLITIES; i++) {
                if (polityIdArr[i] != -1) continue;
                float pop = popArr[i];
                if (pop <= 1.0f || world.getPopulationDensityPerKm2(i) < 1.5) continue;
                double tCoord = world.getThetaCoord(i);
                double kpc = kStructArr[i] / pop;
                if (tCoord >= 0.035 && appArr[i] >= 0.35f && kpc >= 35.0) {
                    // Require distance from existing polities so a single basin nucleates cleanly
                    boolean adjacentPolity = false;
                    int base = i * 6;
                    if (nbrs != null && base + 6 <= nbrs.length) {
                        for (int d = 0; d < 6; d++) {
                            int nb = nbrs[base + d];
                            if (nb >= 0 && nb < cap && polityIdArr[nb] != -1) {
                                adjacentPolity = true;
                                break;
                            }
                        }
                    }
                    if (!adjacentPolity) {
                        int newId = polities.size();
                        long h3 = h3Arr != null ? h3Arr[i] : i;
                        int rgb = deterministicPolityColor(seed, h3);
                        H3Cell capCell = (h3ToCell != null) ? h3ToCell.get(h3) : null;
                        String name = "Polity-" + Long.toHexString(h3 & 0xFFFFL).toUpperCase();
                        Polity np = new Polity(name, rgb, capCell);
                        np.setFiscalCapacity(0.15);
                        np.setInstitutionalInclusiveness(0.12);
                        polities.add(np);
                        polityIdArr[i] = newId;
                        created++;
                    }
                }
            }
        }

        int nPol = polities.size();
        if (nPol == 0) {
            return;
        }

        // 3. Aggregate per-polity physical statistics & border military contact pressure
        double[] polPop = new double[nPol];
        double[] polWorkGJ = new double[nPol];
        double[] polCraftSum = new double[nPol];
        double[] polHumanCapSum = new double[nPol];
        double[] polPsiSum = new double[nPol];
        double[] polGiniSum = new double[nPol];
        double[] polAreaKm2 = new double[nPol];
        int[] polCells = new int[nPol];
        int[] polRivalBorders = new int[nPol];

        for (int i = 0; i < cap; i++) {
            int pid = polityIdArr[i];
            if (pid < 0 || pid >= nPol) continue;
            float p = popArr[i];
            polCells[pid]++;
            polAreaKm2[pid] += world.getCellAreaKm2(i);
            polPop[pid] += p;
            polWorkGJ[pid] += Math.max(0.0, usefulWorkArr[i]);
            polCraftSum[pid] += thetaCraftArr[i] * p;
            polHumanCapSum[pid] += humanCapArr[i] * p;
            polPsiSum[pid] += psiConvArr[i] * p;
            polGiniSum[pid] += giniArr[i] * p;

            int base = i * 6;
            if (nbrs != null && base + 6 <= nbrs.length) {
                for (int d = 0; d < 6; d++) {
                    int nb = nbrs[base + d];
                    if (nb >= 0 && nb < cap) {
                        int nbPid = polityIdArr[nb];
                        if (nbPid >= 0 && nbPid != pid && edgeCond[base + d] > 0.15f) {
                            polRivalBorders[pid]++;
                        }
                    }
                }
            }
        }

        // 4. Co-evolution of Fiscal Capacity (Tilly/Besley-Persson), Inclusiveness (NWW/Acemoglu) & SDT Instability
        double relax = 1.0 - Math.exp(-0.08 * dtYears);
        for (int pid = 0; pid < nPol; pid++) {
            Polity pol = polities.get(pid);
            if (pol == null || polCells[pid] == 0 || polPop[pid] <= 1.0) continue;

            double pop = polPop[pid];
            double meanCraft = polCraftSum[pid] / pop;
            double meanH = polHumanCapSum[pid] / pop;
            double meanPsi = polPsiSum[pid] / pop;
            double meanGini = Math.clamp(polGiniSum[pid] / pop, 0.15, 0.85);
            double borderThreat = Math.tanh(polRivalBorders[pid] / (Math.sqrt(polCells[pid]) * 2.5 + 1.0));

            // Continuous C^infty Froude-power logistical projection radius L_proj [km]
            // (foot/relay ~450 km -> courier ~1500 km -> rail/steam ~3800 km -> modern air ~9500 km)
            double lProj = 450.0 + 9050.0 * (1.0 - Math.exp(-Math.pow(Math.max(0.0, meanPsi) / 180.0, 0.65)));
            pol.setMilitaryTechDensity(meanPsi);
            pol.setProjectionLengthKm(lProj);

            // Tilly (1990) & Besley-Persson (2009): war/border threat + commercial surplus drives fiscal capacity
            double targetFiscal = Math.clamp(0.12 + 0.42 * borderThreat + 0.35 * Math.tanh(meanCraft * 3.0) + 0.15 * Math.tanh(meanH / 8.0), 0.08, 0.95);
            pol.setFiscalCapacity(pol.getFiscalCapacity() + (targetFiscal - pol.getFiscalCapacity()) * relax);

            // North-Wallis-Weingast (2009) & Acemoglu-Robinson (2012): urban craft + human capital drives open-access inclusiveness
            double targetInclusive = Math.clamp(0.06 + 0.48 * Math.tanh(meanCraft * 2.8) + 0.42 * Math.tanh(meanH / 9.0), 0.05, 0.95);
            pol.setInstitutionalInclusiveness(pol.getInstitutionalInclusiveness() + (targetInclusive - pol.getInstitutionalInclusiveness()) * (relax * 0.7));

            // Real Sovereign Debt dynamics (L-stable exponential amortization for large adaptive dt)
            double annualOutputGJ = Math.max(10.0, polWorkGJ[pid]);
            double warDeficit = borderThreat * 0.06 * annualOutputGJ * dtYears * pol.getFiscalCapacity();
            double repayRate = 0.04 + 0.06 * pol.getFiscalCapacity();
            double decay = Math.exp(-repayRate * dtYears);
            double deficitScale = (repayRate * dtYears > 1.0e-4) ? ((1.0 - decay) / (repayRate * dtYears)) : 1.0;
            double nextDebt = Math.clamp(pol.getSovereignDebtGJ() * decay + warDeficit * deficitScale, 0.0, annualOutputGJ * 2.2);
            pol.setSovereignDebtGJ(nextDebt);

            // Ibn Khaldun (1377) Asabiyyah & Turchin (2003) SDT:
            // Frontier pressure builds collective solidarity, while territorial overextension, wealth inequality,
            // sedentary urban commercialization (meanCraft), and intra-elite overproduction erode it.
            double polityRadiusKm = Math.sqrt(Math.max(1.0, polAreaKm2[pid]) / Math.PI);
            double overextension = Math.tanh(Math.max(0.0, polityRadiusKm / Math.max(150.0, lProj) - 0.85));
            double debtStress = Math.min(1.0, nextDebt / annualOutputGJ);
            double urbanAtomization = 0.22 * Math.tanh(meanCraft * 3.5);
            double eliteFracture = 0.14 * Math.tanh(Math.max(0.0, pol.getEliteOverproduction() - 1.0));
            double targetAsab = Math.clamp(
                    0.78 - 0.28 * overextension - 0.25 * Math.max(0.0, meanGini - 0.35)
                            - urbanAtomization - eliteFracture + 0.10 * borderThreat,
                    0.20, 0.92);
            pol.setAsabiyyah(pol.getAsabiyyah() + (targetAsab - pol.getAsabiyyah()) * relax);

            double targetEoi = Math.clamp(0.75 + 1.8 * Math.max(0.0, meanGini - 0.30) * (1.0 - 0.45 * pol.getInstitutionalInclusiveness()) + 0.45 * overextension, 0.4, 3.5);
            pol.setEliteOverproduction(pol.getEliteOverproduction() + (targetEoi - pol.getEliteOverproduction()) * relax);

            double psi = Math.clamp((1.0 - pol.getAsabiyyah()) * Math.max(0.25, pol.getEliteOverproduction() - 0.5) * (0.35 + 0.45 * debtStress + 0.35 * overextension + 0.35 * borderThreat), 0.0, 1.0);
            pol.setPoliticalInstability(psi);
            pol.setStateCapacity(Math.clamp(0.5 * pol.getFiscalCapacity() + 0.3 * pol.getAsabiyyah() + 0.2 * pol.getInstitutionalInclusiveness(), 0.05, 1.0));
        }

        // 5. Conductance-Bounded Territorial Expansion, Maritime Empire Projection & Physical Conflict Attrition
        float[] kConvArr = world.getCapitalConverter();
        float[] elevArr = world.getElevation();
        double seaLevelM = world.getDynamicSeaLevelM();
        double expandProbScale = Math.min(0.40, 0.15 * dtYears);
        List<int[]> pendingClaims = new ArrayList<>();
        for (int i = 0; i < cap; i++) {
            int pid = polityIdArr[i];
            if (pid >= 0 && pid < nPol) {
                Polity pol = polities.get(pid);
                if (pol != null) {
                    // Turchin & Nefedov (2009) / Scheidel (2017) physical conflict & civil-crisis attrition:
                    // severe internal instability (PSI) and active rival border warfare erode structural/converter capital
                    // and inflict bounded crisis mortality (smooth C^infty, zero step cliff).
                    double psi = pol.getPoliticalInstability();
                    double borderThreat = Math.tanh(polRivalBorders[pid] / (Math.sqrt(Math.max(1, polCells[pid])) * 2.5 + 1.0));
                    double crisisIntensity = org.ether.society.core.math.SmoothMath.sigmoid(psi, 0.62, 0.10) * (0.4 + 0.6 * borderThreat);
                    if (crisisIntensity > 1.0e-3) {
                        double popMortFrac = 1.0 - Math.exp(-0.008 * crisisIntensity * dtYears);
                        double capLossFrac = 1.0 - Math.exp(-0.025 * crisisIntensity * dtYears);
                        if (popArr[i] > 1.0f) {
                            popArr[i] = Math.max(0.0f, popArr[i] * (float) (1.0 - popMortFrac));
                        }
                        if (kStructArr != null && kStructArr[i] > 0.0f) {
                            kStructArr[i] = Math.max(0.0f, kStructArr[i] * (float) (1.0 - capLossFrac));
                        }
                        if (kConvArr != null && kConvArr[i] > 0.0f) {
                            kConvArr[i] = Math.max(0.0f, kConvArr[i] * (float) (1.0 - capLossFrac));
                        }
                        world.syncTotalCapitalSlot(i);
                    }

                    // Smooth C^infty peripheral secession probability under extreme instability (Turchin 2003)
                    double secessionGate = org.ether.society.core.math.SmoothMath.sigmoid(psi, 0.78, 0.05);
                    if (secessionGate > 0.05 && polCells[pid] > 6) {
                        double roll = DeterministicPRNG.nextDouble(seed, world.getSimulationTick(), i + 991L);
                        if (roll < 0.04 * secessionGate * dtYears) {
                            pendingClaims.add(new int[]{i, -1});
                            continue;
                        }
                    }

                    // Terrestrial expansion into adjacent high-conductance populated cells within logistical reach
                    double maxAreaKm2 = Math.max(4000.0, pol.getProjectionLengthKm() * pol.getProjectionLengthKm() * 0.45);
                    if (polAreaKm2[pid] < maxAreaKm2) {
                        int base = i * 6;
                        if (nbrs != null && base + 6 <= nbrs.length) {
                            for (int d = 0; d < 6; d++) {
                                int nb = nbrs[base + d];
                                if (nb < 0 || nb >= cap || popArr[nb] < 100.0f) continue;
                                float g = edgeCond[base + d];
                                if (g < 0.25f) continue;
                                int nbPid = polityIdArr[nb];
                                if (nbPid == -1) {
                                    double roll = DeterministicPRNG.nextDouble(seed, world.getSimulationTick(), ((long) i << 4) | d);
                                    if (roll < expandProbScale * Math.min(1.5, g) * pol.getStateCapacity()) {
                                        pendingClaims.add(new int[]{nb, pid});
                                    }
                                } else if (nbPid != pid && nbPid < nPol) {
                                    Polity rival = polities.get(nbPid);
                                    if (rival != null) {
                                        double powerA = pol.getStateCapacity() * pol.getAsabiyyah() * (1.0 + 0.1 * Math.log1p(pol.getMilitaryTechDensity()));
                                        double powerB = rival.getStateCapacity() * rival.getAsabiyyah() * (1.0 + 0.1 * Math.log1p(rival.getMilitaryTechDensity()));
                                        if (powerA > powerB * 1.25) {
                                            double roll = DeterministicPRNG.nextDouble(seed, world.getSimulationTick(), ((long) i << 4) | d);
                                            if (roll < expandProbScale * 0.25 * Math.min(1.5, g) * (powerA - powerB)) {
                                                pendingClaims.add(new int[]{nb, pid});
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Boulding (1962) / Braudel (1972) Maritime Empire Overseas Projection along continuous nautical reach:
            // enables Carthage, Venice, Portugal, Spain & Britain to project sovereignty onto islands/overseas coasts.
            if (oceanOriginPort != null && oceanNavStrength != null && elevArr != null
                    && elevArr[i] > seaLevelM && popArr[i] >= 100.0f && nbrs != null) {
                int base = i * 6;
                if (base + 6 <= nbrs.length) {
                    int bestPort = -1;
                    float bestNav = 0.0f;
                    for (int d = 0; d < 6; d++) {
                        int o = nbrs[base + d];
                        if (o >= 0 && o < cap && elevArr[o] <= seaLevelM && oceanOriginPort[o] >= 0 && oceanNavStrength[o] > bestNav) {
                            bestNav = oceanNavStrength[o];
                            bestPort = oceanOriginPort[o];
                        }
                    }
                    if (bestPort >= 0 && bestPort < cap && bestNav > 0.05f) {
                        int marPid = polityIdArr[bestPort];
                        if (marPid >= 0 && marPid < nPol && marPid != pid) {
                            Polity marPol = polities.get(marPid);
                            if (marPol != null) {
                                double marPower = marPol.getStateCapacity() * marPol.getAsabiyyah() * bestNav
                                        * (1.0 + 0.1 * Math.log1p(marPol.getMilitaryTechDensity()));
                                if (pid == -1) {
                                    double roll = DeterministicPRNG.nextDouble(seed, world.getSimulationTick(), ((long) i << 5) | 29L);
                                    if (roll < expandProbScale * 0.35 * marPower) {
                                        pendingClaims.add(new int[]{i, marPid});
                                    }
                                } else if (pid < nPol) {
                                    Polity localPol = polities.get(pid);
                                    if (localPol != null) {
                                        double locPower = localPol.getStateCapacity() * localPol.getAsabiyyah()
                                                * (1.0 + 0.1 * Math.log1p(localPol.getMilitaryTechDensity()));
                                        if (marPower > locPower * 1.35) {
                                            double roll = DeterministicPRNG.nextDouble(seed, world.getSimulationTick(), ((long) i << 5) | 31L);
                                            if (roll < expandProbScale * 0.15 * (marPower - locPower)) {
                                                pendingClaims.add(new int[]{i, marPid});
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (int[] claim : pendingClaims) {
            polityIdArr[claim[0]] = claim[1];
        }

        // 6. Synchronize Polity.territoryBufferIndices authoritatively from WorldBuffer.polityId[]
        int finalPolCount = polities.size();
        if (finalPolCount > 0) {
            int[] counts = new int[finalPolCount];
            for (int i = 0; i < cap; i++) {
                int pid = polityIdArr[i];
                if (pid >= 0 && pid < finalPolCount) {
                    counts[pid]++;
                }
            }
            int[][] slotLists = new int[finalPolCount][];
            int[] cursors = new int[finalPolCount];
            for (int pid = 0; pid < finalPolCount; pid++) {
                slotLists[pid] = counts[pid] > 0 ? new int[counts[pid]] : new int[0];
            }
            for (int i = 0; i < cap; i++) {
                int pid = polityIdArr[i];
                if (pid >= 0 && pid < finalPolCount) {
                    slotLists[pid][cursors[pid]++] = i;
                }
            }
            for (int pid = 0; pid < finalPolCount; pid++) {
                Polity pol = polities.get(pid);
                if (pol == null) continue;
                int[] owned = slotLists[pid];
                int curCap = pol.getCapitalBufferIndex();
                int nextCap = (curCap >= 0 && curCap < cap && polityIdArr[curCap] == pid)
                        ? curCap
                        : (owned.length > 0 ? owned[0] : -1);
                pol.setTerritoryBufferIndicesFromWorld(owned, nextCap);
            }
        }
    }

    private static int deterministicPolityColor(long seed, long h3) {
        int r = 60 + (int) (DeterministicPRNG.nextDouble(seed, h3, 1L) * 175.0);
        int g = 60 + (int) (DeterministicPRNG.nextDouble(seed, h3, 2L) * 175.0);
        int b = 60 + (int) (DeterministicPRNG.nextDouble(seed, h3, 3L) * 175.0);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}
