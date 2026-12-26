/*
 * MIT License
 *
 * Copyright (c) 2024 Silvere Martin-Michiellot
 * AUTHOR: Silvere Martin-Michiellot
 */
package org.ether.society.engines.tier2.theories;

import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.database.H3Cell;
import org.ether.society.database.H3CellPhysicsAndStateHelper;
import org.ether.society.h3.H3Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Spatial Metapopulation SEIR-V Compartmental Epidemiology Engine.
 *
 * <p>Models pathogen incubation (E), clinical infectious transmission (I), recovery/immunity (R),
 * and spatial cross-cell mobility diffusion:</p>
 * <pre>
 *   dS_i/dt = -β_i · S_i · (I_i / N_i) + Σ_j (M_ji S_j - M_ij S_i)
 *   dE_i/dt = β_i · S_i · (I_i / N_i) - σ · E_i
 *   dI_i/dt = σ · E_i - (γ + μ_v) · I_i
 *   dR_i/dt = γ · I_i
 * </pre>
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class SpatialMetapopulationSEIREngine extends AbstractSimulationEngine {

    public static final double SIGMA_LATENCY_RATE = 0.25; // Default incubation rate (1/4 days)
    public static final double GAMMA_RECOVERY_RATE = 0.10; // Default recovery rate (1/10 days)
    public static final double VIRULENCE_FATALITY = 0.05;  // Default mortality rate (CFR = 33%)
    public static final double DEFAULT_BETA = 0.39;        // Default transmission rate (R0 = 0.39 / 0.15 = 2.6)
    public static final double MOBILITY_COUPLING = 0.08;   // Cross-cell force-of-infection coupling along trade conductance
    public static final double DEFAULT_WANING_PER_YEAR = 0.015;
    public static final double DEFAULT_MORBIDITY_BURDEN = 1.0;

    /**
     * Pathogen-specific epidemiological parameter bundle (Anderson &amp; May 1991; Keeling &amp; Rohani 2008;
     * Sachs &amp; Malaney 2002). Distinguishes acute lethal epidemics (plague, smallpox), fast-waning respiratory
     * viruses (influenza, COVID-19), and slow debilitating chronic diseases (malaria, leprosy) that impair
     * productive labor and require caregiver time from the healthy population without rapid lethality.
     *
     * @param id              canonical pathogen identifier
     * @param beta            transmission rate [1/day]
     * @param sigma           incubation progression rate [1/day]
     * @param gamma           recovery rate [1/day]
     * @param muV             disease-induced mortality rate [1/day]
     * @param waningPerYear   immunity loss / susceptible renewal rate [1/year]
     * @param morbidityBurden labor incapacitation + caregiver burden multiplier per infected fraction [dimensionless]
     * @param acuteVirulence  initial epicenter shock virulence factor for index-wave seeding
     */
    public record PathogenProfile(
            String id,
            double beta,
            double sigma,
            double gamma,
            double muV,
            double waningPerYear,
            double morbidityBurden,
            double acuteVirulence) {

        public static final PathogenProfile PLAGUE = new PathogenProfile(
                "PLAGUE", 0.38, 0.25, 0.10, 0.045, 0.015, 1.20, 0.35);
        public static final PathogenProfile SMALLPOX = new PathogenProfile(
                "SMALLPOX", 0.34, 0.08, 0.07, 0.025, 0.005, 1.25, 0.22);
        /** 1545/1576 Mexican Cocoliztli enteric hemorrhagic fever (Salmonella enterica Paratyphi C; Vågene et al. 2018). */
        public static final PathogenProfile COCOLIZTLI = new PathogenProfile(
                "COCOLIZTLI", 0.44, 0.14, 0.08, 0.060, 0.008, 1.35, 0.45);
        /** Measles (Morbillivirus): extreme R0 (~12-18), lifelong immunity, severe naive-host caregiver collapse in 1530s Americas. */
        public static final PathogenProfile MEASLES = new PathogenProfile(
                "MEASLES", 0.95, 0.10, 0.12, 0.015, 0.002, 1.15, 0.16);
        /** Epidemic Typhus (Rickettsia prowazekii): louse-borne war/famine/Columbian pathogen with high morbidity and 10-30% untreated CFR. */
        public static final PathogenProfile TYPHUS = new PathogenProfile(
                "TYPHUS", 0.28, 0.10, 0.06, 0.015, 0.05, 1.25, 0.18);
        /** Yellow Fever (Flavivirus): mosquito-borne tropical hemorrhagic fever introduced to the Americas via Atlantic shipping. */
        public static final PathogenProfile YELLOW_FEVER = new PathogenProfile(
                "YELLOW_FEVER", 0.22, 0.20, 0.10, 0.018, 0.005, 1.20, 0.20);
        /** Epidemic Syphilis (Treponema pallidum; 1495 Naples / Europe Columbian return exchange): sub-acute/chronic debilitating infection. */
        public static final PathogenProfile SYPHILIS = new PathogenProfile(
                "SYPHILIS", 0.035, 0.04, 0.003, 0.0004, 0.15, 0.90, 0.03);
        public static final PathogenProfile ANTONINE = new PathogenProfile(
                "ANTONINE", 0.26, 0.10, 0.08, 0.016, 0.008, 1.10, 0.16);
        /** Pandemic Influenza (1957 H2N2, 1968 H3N2): population-wide IFR ~0.25% (muV / (gamma + muV)). */
        public static final PathogenProfile INFLUENZA = new PathogenProfile(
                "INFLUENZA", 0.28, 0.50, 0.18, 0.00045, 0.35, 0.65, 0.035);
        /** SARS-CoV-2 (2020 COVID-19): population-wide IFR ~0.41% (muV / (gamma + muV)). */
        public static final PathogenProfile COVID = new PathogenProfile(
                "COVID", 0.32, 0.20, 0.12, 0.0005, 0.50, 0.70, 0.055);
        public static final PathogenProfile MALARIA = new PathogenProfile(
                "MALARIA", 0.045, 0.07, 0.018, 0.0008, 1.00, 0.65, 0.02);
        public static final PathogenProfile LEPROSY = new PathogenProfile(
                "LEPROSY", 0.004, 0.002, 0.0005, 0.00005, 0.005, 1.35, 0.005);
        /** Water-borne Cholera (Vibrio cholerae; Codeço 2001): ~80% mild/asymptomatic, population-wide IFR ~1.4% (not untreated severe CFR). */
        public static final PathogenProfile CHOLERA = new PathogenProfile(
                "CHOLERA", 0.26, 0.50, 0.15, 0.0022, 0.25, 0.75, 0.06);
        /** Chronic HIV/AIDS: slow sexually/blood-transmitted progression, low hex-neighbor spatial coupling. */
        public static final PathogenProfile HIV = new PathogenProfile(
                "HIV", 0.0022, 0.001, 0.0002, 0.00004, 0.0, 0.80, 0.01);
        public static final PathogenProfile DEFAULT = new PathogenProfile(
                "DEFAULT", DEFAULT_BETA, SIGMA_LATENCY_RATE, GAMMA_RECOVERY_RATE, VIRULENCE_FATALITY,
                DEFAULT_WANING_PER_YEAR, DEFAULT_MORBIDITY_BURDEN, 0.12);

        /**
         * Resolves the published epidemiological profile from an event name or pathogen tag (case-insensitive).
         *
         * @param name event name or pathogen identifier
         * @return matching {@link PathogenProfile}
         */
        public static PathogenProfile resolve(String name) {
            if (name == null || name.isEmpty()) return DEFAULT;
            String lowerName = name.toLowerCase(java.util.Locale.ROOT);
            if (lowerName.contains("cocoliztli") || lowerName.contains("paratyphi")) return COCOLIZTLI;
            if (lowerName.contains("measles") || lowerName.contains("rougeole")) return MEASLES;
            if (lowerName.contains("typhus") || lowerName.contains("rickettsia")) return TYPHUS;
            if (lowerName.contains("yellow fever") || lowerName.contains("fièvre jaune")) return YELLOW_FEVER;
            if (lowerName.contains("syphilis") || lowerName.contains("treponema") || lowerName.contains("mal de naples")) return SYPHILIS;
            if (lowerName.contains("vih") || lowerName.contains("sida") || lowerName.contains("hiv") || lowerName.contains("aids")) return HIV;
            if (lowerName.contains("cholera") || lowerName.contains("choléra")) return CHOLERA;
            if (lowerName.contains("lepr") || lowerName.contains("lèpre") || lowerName.contains("hansen")) return LEPROSY;
            if (lowerName.contains("malaria") || lowerName.contains("paludisme") || lowerName.contains("plasmodium")) return MALARIA;
            if (lowerName.contains("antonine")) return ANTONINE;
            if (lowerName.contains("grippe") || lowerName.contains("influenza") || lowerName.contains("flu")) return INFLUENZA;
            if (lowerName.contains("peste") || lowerName.contains("black death") || lowerName.contains("plague") || lowerName.contains("pestis")) return PLAGUE;
            if (lowerName.contains("variole") || lowerName.contains("smallpox") || lowerName.contains("nouveau monde") || lowerName.contains("columbian")) return SMALLPOX;
            if (lowerName.contains("covid") || lowerName.contains("sars") || lowerName.contains("corona")) return COVID;
            return DEFAULT;
        }
    }

    private double activeBeta = DEFAULT_BETA;
    private double activeSigma = SIGMA_LATENCY_RATE;
    private double activeGamma = GAMMA_RECOVERY_RATE;
    private double activeMuV = VIRULENCE_FATALITY;
    private double activeWaningPerYear = DEFAULT_WANING_PER_YEAR;
    private double activeMorbidityBurden = DEFAULT_MORBIDITY_BURDEN;

    private boolean activeEndemicZoonosis = false;
    private boolean endemicImmunityInitialized = false;
    private boolean activeWaterBorne = false;

    private float[] exposedArray;
    private float[] infectedArray;
    private float[] recoveredArray;
    private int cachedCapacity = 0;

    public SpatialMetapopulationSEIREngine() {
        super("SpatialMetapopulationSEIREngine", "Spatial Metapopulation SEIR-V Epidemiology", EngineTier.TIER_1_BIOPHYSICAL);
    }

    @Override
    public void reset() {
        if (exposedArray != null) java.util.Arrays.fill(exposedArray, 0.0f);
        if (infectedArray != null) java.util.Arrays.fill(infectedArray, 0.0f);
        if (recoveredArray != null) java.util.Arrays.fill(recoveredArray, 0.0f);
        hasActiveInfections = false;
        hasAnyRecovered = false;
        activeEndemicZoonosis = false;
        endemicImmunityInitialized = false;
        activeWaterBorne = false;
        pendingSeeds.clear();
        activeBeta = DEFAULT_BETA;
        activeSigma = SIGMA_LATENCY_RATE;
        activeGamma = GAMMA_RECOVERY_RATE;
        activeMuV = VIRULENCE_FATALITY;
        activeWaningPerYear = DEFAULT_WANING_PER_YEAR;
        activeMorbidityBurden = DEFAULT_MORBIDITY_BURDEN;
    }

    private final java.util.Map<Integer, Float> pendingSeeds = new java.util.HashMap<>();

    private float[] nextExposedScratch = null;
    private float[] nextInfectedScratch = null;
    private float[] nextRecoveredScratch = null;
    private boolean hasActiveInfections = false;
    private boolean hasAnyRecovered = false;

    /**
     * Seeds initial infectious cases in a specific buffer cell slot using default pathogen kinetics.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     */
    public void seedInfection(int cellIndex, float count) {
        seedInfection(cellIndex, count, DEFAULT_BETA, SIGMA_LATENCY_RATE, GAMMA_RECOVERY_RATE, VIRULENCE_FATALITY);
    }

    /**
     * Seeds initial infectious cases with pathogen-specific Kermack-McKendrick SEIR parameters.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     * @param beta      transmission rate [1/day]
     * @param sigma     incubation progression rate [1/day]
     * @param gamma     recovery rate [1/day]
     * @param muV       disease-induced mortality rate [1/day]
     */
    public void seedInfection(int cellIndex, float count, double beta, double sigma, double gamma, double muV) {
        seedInfection(cellIndex, count, beta, sigma, gamma, muV, DEFAULT_WANING_PER_YEAR, DEFAULT_MORBIDITY_BURDEN);
    }

    /**
     * Seeds initial infectious cases using a complete {@link PathogenProfile}.
     *
     * @param cellIndex target cell buffer index
     * @param count     number of initial active infectious cases
     * @param profile   pathogen-specific epidemiological profile
     */
    public void seedInfection(int cellIndex, float count, PathogenProfile profile) {
        seedInfection(cellIndex, count, profile, 9.5);
    }

    /**
     * Seeds initial infectious cases using a pathogen profile modulated by the historical event magnitude
     * so localized city outbreaks (mag ~7.0) and modern quarantined pandemics (mag ~7.4-7.8) do not trigger
     * full medieval Black-Death (mag >= 9.5) continental extinction waves.
     *
     * @param cellIndex      target cell buffer index
     * @param count          number of initial active infectious cases
     * @param profile        pathogen-specific epidemiological profile
     * @param eventMagnitude historical catalog magnitude (6.0-10.0)
     */
    public void seedInfection(int cellIndex, float count, PathogenProfile profile, double eventMagnitude) {
        PathogenProfile p = (profile != null) ? profile : PathogenProfile.DEFAULT;
        boolean isEndemicZoonosis = "SMALLPOX".equals(p.id()) || "MEASLES".equals(p.id());
        if (isEndemicZoonosis && !this.activeEndemicZoonosis) {
            this.endemicImmunityInitialized = false;
        }
        this.activeEndemicZoonosis = isEndemicZoonosis;
        this.activeWaterBorne = "CHOLERA".equals(p.id());
        double severity = Math.clamp((eventMagnitude - 6.0) / 3.5, 0.15, 1.0);
        double baseRemoval = Math.max(1e-6, p.gamma() + p.muV());
        double r0Base = p.beta() / baseRemoval;
        double effMuV = (r0Base > 1.1) ? (p.muV() * severity * severity) : (p.muV() * Math.max(0.35, severity));
        double effBeta = (r0Base > 1.1)
                ? (p.gamma() + effMuV) * (1.0 + (r0Base - 1.0) * Math.pow(severity, 1.5))
                : p.beta();
        seedInfection(cellIndex, count, effBeta, p.sigma(), p.gamma(), effMuV, p.waningPerYear(), p.morbidityBurden());
    }

    /**
     * Seeds initial infectious cases with full pathogen-specific Kermack-McKendrick SEIR + immunity waning + morbidity parameters.
     *
     * @param cellIndex       target cell buffer index
     * @param count           number of initial active infectious cases
     * @param beta            transmission rate [1/day]
     * @param sigma           incubation progression rate [1/day]
     * @param gamma           recovery rate [1/day]
     * @param muV             disease-induced mortality rate [1/day]
     * @param waningPerYear   immunity loss / susceptible renewal rate [1/year]
     * @param morbidityBurden labor incapacitation + caregiver burden multiplier per infected fraction
     */
    public void seedInfection(
            int cellIndex,
            float count,
            double beta,
            double sigma,
            double gamma,
            double muV,
            double waningPerYear,
            double morbidityBurden) {
        if (cellIndex < 0 || count <= 0.0f) return;
        this.activeBeta = Math.clamp(beta, 0.0005, 2.0);
        this.activeSigma = Math.clamp(sigma, 0.0005, 1.0);
        this.activeGamma = Math.clamp(gamma, 0.0002, 0.5);
        this.activeMuV = Math.clamp(muV, 0.0, 0.5);
        this.activeWaningPerYear = Math.clamp(waningPerYear, 0.0, 2.0);
        this.activeMorbidityBurden = Math.clamp(morbidityBurden, 0.0, 2.0);
        hasActiveInfections = true;
        if (infectedArray != null && cellIndex < infectedArray.length) {
            infectedArray[cellIndex] = Math.max(infectedArray[cellIndex], count);
        } else {
            pendingSeeds.merge(cellIndex, count, Math::max);
        }
    }

    @Override
    public void tick(WorldBuffer buffer, double dtYears, double dtMonthly) {
        if (buffer == null) return;
        int capacity = buffer.getCapacity();
        if (capacity <= 0) return;

        if (infectedArray == null || cachedCapacity != capacity) {
            exposedArray = new float[capacity];
            infectedArray = new float[capacity];
            recoveredArray = new float[capacity];
            nextExposedScratch = new float[capacity];
            nextInfectedScratch = new float[capacity];
            nextRecoveredScratch = new float[capacity];
            cachedCapacity = capacity;
            hasActiveInfections = false;
        }
        if (!pendingSeeds.isEmpty()) {
            for (var entry : pendingSeeds.entrySet()) {
                int idx = entry.getKey();
                if (idx >= 0 && idx < capacity) {
                    infectedArray[idx] = Math.max(infectedArray[idx], entry.getValue());
                    hasActiveInfections = true;
                }
            }
            pendingSeeds.clear();
        }
        if (!hasActiveInfections && !hasAnyRecovered) {
            return;
        }
        // Fast O(N) exact analytical immunity waning when no active infections remain (avoids 4,566 sub-steps at dt=25yr)
        if (!hasActiveInfections) {
            if (activeWaningPerYear <= 0.0) {
                return;
            }
            float fullWaning = (float) Math.exp(-activeWaningPerYear * dtYears);
            boolean stillRecovered = false;
            float[] popRo = buffer.getHumanPopulation();
            for (int i = 0; i < capacity; i++) {
                float r = recoveredArray[i];
                if (r > 0.0f) {
                    float nextR = (popRo[i] > 0.0f) ? (r * fullWaning) : 0.0f;
                    recoveredArray[i] = nextR > 1.0f ? nextR : 0.0f;
                    if (recoveredArray[i] > 1.0f) {
                        stillRecovered = true;
                    }
                }
            }
            hasAnyRecovered = stillRecovered;
            return;
        }

        double totalDtDays = Math.max(0.01, org.ether.society.model.PhysicalUnitsHelper.yearsToDays(dtYears));
        // Sub-step at <= 2.0 days so monthly and daily ticks converge to the exact same SEIR epidemic curve
        int subSteps = Math.max(1, (int) Math.ceil(totalDtDays / 2.0));
        double dtDays = totalDtDays / subSteps;
        float[] popArr = buffer.getHumanPopulation();
        float[] capArr = buffer.getResourceCapital();
        float[] psiArr = buffer.getConverterPowerDensity();
        float[] livestockArr = buffer.getBiomassLivestock();
        int[] neighbors = buffer.getNeighborIndexes();
        float[] edgeCond = buffer.getEdgeConductance();
        float[] commFlux = buffer.getCommercialFluxVolume();

        // Diamond (1997) / McNeill (1976) / Crosby (1976) endemic zoonotic pre-immunity:
        // Agro-pastoral populations with long-standing domesticated livestock cohabitation (livestock/pop > 0.18 t/cap)
        // carry partial adult herd immunity R(t0) to Old World crowd diseases (Smallpox, Measles), whereas isolated
        // livestock-free regions remain immunologically naive ("virgin soil", R(t0) ~ 0) with zero continent hardcoding.
        if (activeEndemicZoonosis && !endemicImmunityInitialized && livestockArr != null) {
            for (int i = 0; i < capacity; i++) {
                float pop = popArr[i];
                if (pop > 1.0f && infectedArray[i] <= 0.5f && livestockArr[i] > 0.0f) {
                    double livePerCap = livestockArr[i] / (double) pop;
                    double endemicShare = 0.72 * (livePerCap / (livePerCap + 0.18));
                    if (endemicShare > 0.02) {
                        recoveredArray[i] = Math.max(recoveredArray[i], (float) (pop * endemicShare));
                        hasAnyRecovered = true;
                    }
                }
            }
            endemicImmunityInitialized = true;
        }

        double totalRemovalRate = activeGamma + activeMuV;
        double probProgressE = 1.0 - Math.exp(-activeSigma * dtDays);
        double probRemoval = 1.0 - Math.exp(-totalRemovalRate * dtDays);
        double recoveryShare = activeGamma / totalRemovalRate;
        // Pathogen-specific immunity waning / susceptible renewal rate [1/year]
        double waningFactor = Math.exp(-activeWaningPerYear * (dtDays / org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR));

        boolean anyRemaining = false;
        boolean anyRecoveredRemaining = false;
        double tickSeirDeaths = 0.0;
        for (int step = 0; step < subSteps; step++) {
            float[] nextExposed = nextExposedScratch;
            float[] nextInfected = nextInfectedScratch;
            float[] nextRecovered = nextRecoveredScratch;
            System.arraycopy(exposedArray, 0, nextExposed, 0, capacity);
            System.arraycopy(infectedArray, 0, nextInfected, 0, capacity);
            System.arraycopy(recoveredArray, 0, nextRecovered, 0, capacity);
            anyRemaining = false;
            anyRecoveredRemaining = false;

            for (int i = 0; i < capacity; i++) {
                float pop = popArr[i];
                if (pop <= 0.0f) {
                    nextExposed[i] = 0.0f;
                    nextInfected[i] = 0.0f;
                    nextRecovered[i] = 0.0f;
                    continue;
                }
                float exp = Math.min(pop, Math.max(0.0f, exposedArray[i]));
                float inf = Math.min(pop - exp, Math.max(0.0f, infectedArray[i]));
                float rec = Math.min(pop - exp - inf, Math.max(0.0f, recoveredArray[i]));
                float sus = Math.max(0.0f, pop - exp - inf - rec);

                // Local force of infection + conductance-weighted neighbor metapopulation coupling (Colizza & Vespignani 2007)
                double localPrevalence = inf / (double) pop;
                double externalPrevalence = 0.0;
                int nbBase = i * 6;
                if (neighbors != null && nbBase + 6 <= neighbors.length) {
                    double commBoost = (commFlux != null && i < commFlux.length && commFlux[i] > 0.0f)
                            ? (1.0 + 0.5 * Math.tanh(commFlux[i] / 50.0)) : 1.0;
                    for (int k = 0; k < 6; k++) {
                        int nIdx = neighbors[nbBase + k];
                        if (nIdx >= 0 && nIdx < capacity) {
                            float nInf = infectedArray[nIdx];
                            float nPop = popArr[nIdx];
                            if (nInf > 0.5f && nPop > 1.0f) {
                                float g = (edgeCond != null && nbBase + k < edgeCond.length) ? edgeCond[nbBase + k] : 1.0f;
                                if (g > 0.01f) {
                                    externalPrevalence += Math.min(3.0, g) * commBoost * (nInf / (double) nPop);
                                }
                            }
                        }
                    }
                }

                if (exp <= 1e-4f && inf <= 1e-4f && externalPrevalence <= 1e-7) {
                    if (rec > 0.0f) {
                        float waned = (float) (rec * waningFactor);
                        nextRecovered[i] = waned > 0.25f ? waned : 0.0f;
                        if (nextRecovered[i] > 0.25f) {
                            anyRecoveredRemaining = true;
                        }
                    }
                    continue;
                }

                double kpc = (capArr != null && i < capArr.length) ? Math.max(0.0, capArr[i]) / Math.max(1.0, pop) : 0.0;
                double psiConv = (psiArr != null && i < psiArr.length) ? Math.max(1.5, psiArr[i]) : 2.0;
                // Codeço (2001) & Preston (1975) Michaelis-Menten sanitation/infrastructure attenuation:
                // Water-borne pathogens (Cholera) depend on urban crowding and lack of piped sanitation, while modern
                // sanitation/medical capital smoothly reduces effective transmission and case fatality.
                double sanitationAtten = 1.0 - 0.55 * (kpc / (kpc + 1500.0)) * (psiConv / (psiConv + 120.0));
                double popDens = pop / Math.max(1.0, buffer.getCellAreaKm2(i));
                double waterExposure = activeWaterBorne
                        ? (0.25 + 0.75 * (popDens / (popDens + 35.0))) * sanitationAtten
                        : 1.0;

                double lambda = activeBeta * waterExposure * (localPrevalence + MOBILITY_COUPLING * (externalPrevalence / 6.0));
                double probExposure = 1.0 - Math.exp(-lambda * dtDays);
                float newExposed = (float) Math.clamp(sus * probExposure, 0.0, sus);
                float newInfectious = (float) Math.clamp(exp * probProgressE, 0.0, exp);
                // Crosby (1976) mechanistic naive-host caregiver-collapse amplification:
                // When an immunologically naive population (R/N -> 0) suffers high simultaneous active prevalence (I/N),
                // adult incapacitation collapses local nursing, water, and food provisioning, amplifying effective fatality.
                double naiveShare = Math.clamp(1.0 - (rec / (double) pop), 0.0, 1.0);
                double careCollapse = Math.clamp(activeMorbidityBurden * localPrevalence * naiveShare, 0.0, 1.0);
                double effMuV = activeMuV * sanitationAtten * (1.0 + 0.85 * careCollapse);
                double localRemovalRate = activeGamma + effMuV;
                double localProbRemoval = 1.0 - Math.exp(-localRemovalRate * dtDays);
                double localRecoveryShare = (localRemovalRate > 1e-12) ? (activeGamma / localRemovalRate) : 1.0;
                float totalRemovals = (float) Math.clamp(inf * localProbRemoval, 0.0, inf);
                float recoveries = (float) (totalRemovals * localRecoveryShare);
                float deaths = totalRemovals - recoveries;
                if (deaths > 0.0f) {
                    tickSeirDeaths += deaths;
                }

                float newPop = Math.max(0.0f, pop - deaths);
                float nextE = Math.min(newPop, Math.max(0.0f, exp + newExposed - newInfectious));
                float nextI = Math.min(Math.max(0.0f, newPop - nextE), Math.max(0.0f, inf + newInfectious - totalRemovals));
                // Bartlett (1957) Critical Community Size / discrete-host extinction floor:
                // eliminate numerical "atto-fox" persistence (< 1.0 whole human host cannot sustain a perpetual endemic wave).
                if (nextE < 1.0f) nextE = 0.0f;
                if (nextI < 1.0f) nextI = 0.0f;
                float nextR = Math.min(Math.max(0.0f, newPop - nextE - nextI), (float) ((rec + recoveries) * waningFactor));

                nextExposed[i] = nextE;
                nextInfected[i] = nextI;
                nextRecovered[i] = nextR;
                popArr[i] = newPop;

                if (nextE >= 1.0f || nextI >= 1.0f) {
                    anyRemaining = true;
                }
                if (nextR > 1.0f) {
                    anyRecoveredRemaining = true;
                }
            }

            // Ping-pong swap avoids O(N) array copy-back and per-tick allocations
            float[] prevExp = exposedArray;
            float[] prevInf = infectedArray;
            float[] prevRec = recoveredArray;
            exposedArray = nextExposed;
            infectedArray = nextInfected;
            recoveredArray = nextRecovered;
            nextExposedScratch = prevExp;
            nextInfectedScratch = prevInf;
            nextRecoveredScratch = prevRec;
            if (!anyRemaining) {
                if (anyRecoveredRemaining && activeWaningPerYear > 0.0 && step + 1 < subSteps) {
                    double remYears = ((subSteps - 1 - step) * dtDays) / org.ether.society.model.PhysicalUnitsHelper.DAYS_PER_JULIAN_YEAR;
                    float remWaning = (float) Math.exp(-activeWaningPerYear * remYears);
                    boolean stillRec = false;
                    for (int i = 0; i < capacity; i++) {
                        float r = recoveredArray[i];
                        if (r > 0.0f) {
                            float nr = r * remWaning;
                            recoveredArray[i] = nr > 1.0f ? nr : 0.0f;
                            if (recoveredArray[i] > 1.0f) stillRec = true;
                        }
                    }
                    anyRecoveredRemaining = stillRec;
                }
                break;
            }
        }
        if (tickSeirDeaths > 0.0 && buffer.getMortalityLedger() != null) {
            buffer.getMortalityLedger().recordEpidemicSeirDeaths(tickSeirDeaths);
        }
        hasActiveInfections = anyRemaining;
        hasAnyRecovered = anyRecoveredRemaining;

        // O(1) Morbidity & Caregiver Labor Burden (Sachs & Malaney 2002):
        // Active symptomatic hosts cannot perform productive labor and divert caregiver hours from healthy kin,
        // attenuating useful mechanical/somatic work flux proportionally to active prevalence (e.g., malaria, leprosy).
        if (hasActiveInfections && activeMorbidityBurden > 0.0) {
            float[] usefulWork = buffer.getUsefulWorkFlux();
            if (usefulWork != null) {
                for (int i = 0; i < capacity; i++) {
                    float inf = infectedArray[i];
                    float pop = popArr[i];
                    if (inf >= 1.0f && pop > 1.0f && usefulWork[i] > 0.0f) {
                        double burdenShare = Math.clamp(activeMorbidityBurden * (inf / (double) pop), 0.0, 0.85);
                        usefulWork[i] = (float) (usefulWork[i] * (1.0 - burdenShare));
                    }
                }
            }
        }
    }

    /**
     * Get name.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getName() {
        return "Spatial Metapopulation SEIR-V Epidemiology";
    }

    /**
     * Get description.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getDescription() {
        return "Compartmental metapopulation epidemiology (Susceptible, Exposed, Infected, Recovered) with mobility diffusion across H3 cells.";
    }

    /**
     * Get equations tooltip.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getEquationsTooltip() {
        return """
               [Spatial Metapopulation SEIR-V Differential System]
               • Susceptible:  dS_i/dt = -β_i · S_i · (I_i / N_i) + Σ_j (M_ji S_j - M_ij S_i)
               • Exposed:      dE_i/dt = β_i · S_i · (I_i / N_i) - σ · E_i
               • Infectious:   dI_i/dt = σ · E_i - (γ + μ_v) · I_i
               • Recovered:    dR_i/dt = γ · I_i
               • Mobility:     M_ij = D_mobility · exp(-dist_ij / L_commute)
               Units: S, E, I, R [persons], β [1/d], σ [1/d], γ [1/d], μ_v [mortality 1/d]
               Ref: Kermack-McKendrick (1927), Colizza & Vespignani (2007) Nature Physics
               """;
    }

    /**
     * Get category.
     *
     * @return the resulting computation or state reference
     */
    @Override
    public String getCategory() {
        return "Tier 1: Metapopulation Epidemiology";
    }

    @Override
    public java.util.Set<String> getSupportedTaxa() {
        return java.util.Set.of("HOMO_SAPIENS");
    }
}



