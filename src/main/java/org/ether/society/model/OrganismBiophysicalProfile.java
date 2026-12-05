/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.model;

/**
 * Allometric Biophysical Profile for Human Demographic &amp; Metabolic Energetics.
 *
 * <p>Parameterizes basal metabolic power, ontogenetic maturation, lifespan, and reproductive
 * stoichiometry for <i>Homo sapiens</i> populations using peer-reviewed metabolic ecology laws.</p>
 *
 * <h2>Academic Grounding</h2>
 * <ul>
 *   <li><b>Kleiber (1932) &amp; West, Brown &amp; Enquist (1997, <i>Science</i> 276:122)</b>:
 *       Basal endosomatic metabolic power scales with adult body mass \(M_b\) as
 *       $$B_{\text{basal}}(M_b) = B_0 \cdot M_b^{3/4} \quad [\text{W/individual}]$$
 *       with mammalian endothermic normalization \(B_0 \approx 4.24\,\text{W}\cdot\text{kg}^{-3/4}\)
 *       (\(B_{\text{basal}}(65\,\text{kg}) = 97.0\,\text{W} \approx 2000\,\text{kcal/day} = 3.06\,\text{GJ/yr}\)).</li>
 *   <li><b>Brown, Gillooly, Allen, Savage &amp; West (2004, <i>Ecology</i> 85:1771)</b>:
 *       Biological timescales (ontogenetic maturation \(\tau_{\text{repro}}\), intrinsic lifespan \(\tau_{\text{life}}\))
 *       scale quarter-power allometrically as \(\tau(M_b) \propto M_b^{1/4}\).</li>
 *   <li><b>Lotka (1922, <i>PNAS</i> 8:147) &amp; Fischer-Kowalski &amp; Haberl (2007)</b>:
 *       Dimensionless Exosomatic-to-Endosomatic Metabolic Ratio \(\mathcal{M} = \frac{P_{\text{watts}}/N}{B_{\text{basal}}(M_b)}\).</li>
 * </ul>
 *
 * @param speciesIdentifier         canonical identifier of the biological population
 * @param adultBodyMassKg           mean adult individual body mass \(M_b\) in kilograms (\(\text{kg}\))
 * @param kleiberNormalizationWatts metabolic normalization constant \(B_0\) in \(\text{W}\cdot\text{kg}^{-3/4}\)
 * @param referencePrimiparityYears baseline reproductive onset age \(\tau_{\text{repro}}\) in Earth years
 * @param referenceLifespanYears    baseline intrinsic senescent lifespan \(\tau_{\text{life}}\) in Earth years
 * @param broodMetabolicMultiple    reproductive/gestation energetic cost as a multiple of annual basal metabolism
 * @author Silvere Martin-Michiellot
 * @version 1.0.0
 */
public record OrganismBiophysicalProfile(
        String speciesIdentifier,
        double adultBodyMassKg,
        double kleiberNormalizationWatts,
        double referencePrimiparityYears,
        double referenceLifespanYears,
        double broodMetabolicMultiple
) {

    /** Seconds per Julian year (\(365.25 \times 86\,400\)). */
    public static final double SECONDS_PER_YEAR = 31_557_600.0;

    /** Standard endothermic Kleiber normalization \(B_0 = 4.24\,\text{W}\cdot\text{kg}^{-3/4}\) (Kleiber 1932). */
    public static final double ENDOTHERM_KLEIBER_B0_WATTS = 4.24;

    /** Standard ectothermic Kleiber normalization \(B_0 = 0.14\,\text{W}\cdot\text{kg}^{-3/4}\) (Brown et al. 2004). */
    public static final double ECTOTHERM_KLEIBER_B0_WATTS = 0.14;

    /**
     * Canonical <i>Homo sapiens</i> biophysical profile (\(M_b = 65\,\text{kg}\), \(B_{\text{basal}} \approx 97.0\,\text{W}\)).
     */
    public static final OrganismBiophysicalProfile HOMO_SAPIENS = new OrganismBiophysicalProfile(
            "HOMO_SAPIENS",
            65.0,
            ENDOTHERM_KLEIBER_B0_WATTS,
            15.5,
            72.0,
            1.40
    );

    /**
     * Cold-adapted <i>Homo neanderthalensis</i> profile (\(M_b = 76\,\text{kg}\), elevated cold-climate basal
     * metabolism \(B_0 = 4.65\,\text{W}\cdot\text{kg}^{-3/4}\); Froehle &amp; Churchill 2009; Sorensen &amp; Leonard 2001).
     */
    public static final OrganismBiophysicalProfile HOMO_NEANDERTHALENSIS = new OrganismBiophysicalProfile(
            "HOMO_NEANDERTHALENSIS",
            76.0,
            4.65,
            14.5,
            55.0,
            1.45
    );

    /**
     * High-altitude / Eurasian <i>Homo denisova</i> profile (\(M_b = 72\,\text{kg}\), \(B_0 = 4.50\)).
     */
    public static final OrganismBiophysicalProfile HOMO_DENISOVA = new OrganismBiophysicalProfile(
            "HOMO_DENISOVA",
            72.0,
            4.50,
            15.0,
            60.0,
            1.42
    );

    /**
     * Endurance-foraging <i>Homo erectus</i> profile (\(M_b = 58\,\text{kg}\), Acheulean &amp; early hearth; Antón et al. 2014).
     */
    public static final OrganismBiophysicalProfile HOMO_ERECTUS = new OrganismBiophysicalProfile(
            "HOMO_ERECTUS",
            58.0,
            4.10,
            13.5,
            52.0,
            1.35
    );

    /**
     * Early Pleistocene <i>Homo habilis</i> profile (\(M_b = 37\,\text{kg}\), Oldowan lithic percussion).
     */
    public static final OrganismBiophysicalProfile HOMO_HABILIS = new OrganismBiophysicalProfile(
            "HOMO_HABILIS",
            37.0,
            3.95,
            12.0,
            44.0,
            1.30
    );

    /**
     * Insular dwarf <i>Homo floresiensis</i> profile (\(M_b = 25\,\text{kg}\), Wallacean island refugium).
     */
    public static final OrganismBiophysicalProfile HOMO_FLORESIENSIS = new OrganismBiophysicalProfile(
            "HOMO_FLORESIENSIS",
            25.0,
            4.10,
            11.5,
            48.0,
            1.28
    );

    /**
     * Plio-Pleistocene <i>Australopithecus afarensis</i> profile (\(M_b = 35\,\text{kg}\), savanna bipedal hominin).
     */
    public static final OrganismBiophysicalProfile AUSTRALOPITHECUS_AFARENSIS = new OrganismBiophysicalProfile(
            "AUSTRALOPITHECUS_AFARENSIS",
            35.0,
            3.85,
            11.0,
            40.0,
            1.25
    );

    /**
     * Canonical eusocial fungus-farming termite colony profile (<i>Macrotermes</i>, \(M_b = 1.5\times 10^{-5}\,\text{kg}\)):
     * high kin relatedness, massive extended-phenotype mound construction (\(\Pi_K \gg 1\)), ectothermic metabolism.
     */
    public static final OrganismBiophysicalProfile MACROTERMES_TERMITE = new OrganismBiophysicalProfile(
            "MACROTERMES_TERMITE",
            1.5e-5,
            ECTOTHERM_KLEIBER_B0_WATTS,
            0.25,
            2.0,
            0.60
    );

    /**
     * Canonical ecosystem-engineering beaver colony profile (<i>Castor fiber</i>, \(M_b = 20\,\text{kg}\)):
     * hydraulic dam extended-phenotype engineering, kin family clans.
     */
    public static final OrganismBiophysicalProfile CASTOR_BEAVER = new OrganismBiophysicalProfile(
            "CASTOR_BEAVER",
            20.0,
            ENDOTHERM_KLEIBER_B0_WATTS,
            2.5,
            14.0,
            1.15
    );

    /**
     * Canonical social primate band profile (<i>Pan troglodytes</i>, \(M_b = 45\,\text{kg}\)):
     * fission-fusion foraging bands with low-bandwidth social learning.
     */
    public static final OrganismBiophysicalProfile PAN_TROGLODYTES = new OrganismBiophysicalProfile(
            "PAN_TROGLODYTES",
            45.0,
            ENDOTHERM_KLEIBER_B0_WATTS,
            13.0,
            45.0,
            1.30
    );

    /**
     * Constructs a custom allometrically scaled collective organism from body mass \(M_b\) and metabolic normalization \(B_0\).
     *
     * @param id                        species identifier
     * @param bodyMassKg                adult individual body mass \(M_b > 0\) in \(\text{kg}\)
     * @param kleiberNormalizationWatts metabolic prefactor \(B_0 > 0\) in \(\text{W}\cdot\text{kg}^{-3/4}\)
     * @return allometrically scaled biophysical profile
     */
    public static OrganismBiophysicalProfile fromAllometricScaling(
            String id, double bodyMassKg, double kleiberNormalizationWatts) {
        double safeMass = Math.max(1.0e-9, bodyMassKg);
        double quarterPowerRatio = Math.pow(safeMass / 65.0, 0.25);
        return new OrganismBiophysicalProfile(
                id,
                safeMass,
                Math.max(0.05, kleiberNormalizationWatts),
                15.5 * quarterPowerRatio,
                72.0 * quarterPowerRatio,
                1.25
        );
    }

    /**
     * Computes Kleiber's (1932) basal endosomatic metabolic power per individual in Watts (\(\text{J/s}\)).
     *
     * <p>$$B_{\text{basal}}(M_b) = B_0 \cdot M_b^{3/4}$$</p>
     *
     * @return basal metabolic rate in Watts per individual
     */
    public double basalMetabolicPowerWatts() {
        return kleiberNormalizationWatts * Math.pow(Math.max(1.0e-12, adultBodyMassKg), 0.75);
    }

    /**
     * Computes annual basal endosomatic metabolic energy intake per individual in Gigajoules (\(\text{GJ/yr}\))
     * via {@link PhysicalUnitsHelper#wattsToGjPerYear(double)} (AGENTS.md Contract 2).
     *
     * @return annual basal metabolic energy in \(\text{GJ/individual/yr}\)
     */
    public double annualBasalMetabolicEnergyGJ() {
        return PhysicalUnitsHelper.wattsToGjPerYear(basalMetabolicPowerWatts());
    }

    /**
     * Baseline reproductive onset age in Earth years.
     *
     * @return reproductive age threshold in years
     */
    public double minPrimiparityAgeYears() {
        return referencePrimiparityYears;
    }

    /**
     * Computes energetic cost of producing one surviving offspring/brood unit in Gigajoules (\(\text{GJ}\)).
     *
     * @return gestation/brood metabolic investment in \(\text{GJ}\)
     */
    public double gestationBroodEnergyGJ() {
        return annualBasalMetabolicEnergyGJ() * broodMetabolicMultiple;
    }



    /**
     * Computes the dimensionless Lotka-Fischer-Kowalski Exosomatic-to-Endosomatic Metabolic Ratio \(\Pi_P = \mathcal{M}\).
     *
     * <p>$$\Pi_P = \frac{\max(B_{\text{basal}}, P_{\text{watts}}/N)}{B_{\text{basal}}(M_b)} \ge 1.0$$</p>
     *
     * @param totalPowerWattsPerIndividual total somatic + exosomatic power captured per individual (\(\text{W}\))
     * @return dimensionless metabolic power ratio \(\Pi_P \ge 1.0\)
     */
    public double computeMetabolicRatio(double totalPowerWattsPerIndividual) {
        double basal = Math.max(1.0e-12, basalMetabolicPowerWatts());
        return Math.max(1.0, totalPowerWattsPerIndividual / basal);
    }

    /**
     * Converts a dimensionless power ratio \(\Pi_P\) into individual power flux in Watts (\(\text{W}\)).
     *
     * @param piP dimensionless power ratio \(\Pi_P = P / B_{\text{basal}}\)
     * @return power flux in Watts per individual
     */
    public double powerWattsForRatio(double piP) {
        return Math.max(0.0, piP) * basalMetabolicPowerWatts();
    }

    /**
     * Computes the dimensionless Extended-Phenotype Mass Ratio \(\Pi_K = \frac{K}{N \cdot M_b}\)
     * (Dawkins 1982; Turner 2000; Krausmann et al. 2017).
     *
     * @param capitalMassKg total built/modified physical structure mass in kilograms (\(\text{kg}\))
     * @param population    living individual count \(N\)
     * @return dimensionless extended-phenotype ratio \(\Pi_K \ge 0\)
     */
    public double computeExtendedPhenotypeRatio(double capitalMassKg, double population) {
        if (population <= 0.0 || capitalMassKg <= 0.0) {
            return 0.0;
        }
        return capitalMassKg / (population * Math.max(1.0e-12, adultBodyMassKg));
    }

    /**
     * Converts a dimensionless extended-phenotype ratio \(\Pi_K\) into physical mass per individual (\(\text{kg/individual}\)).
     *
     * @param piK dimensionless extended-phenotype ratio \(\Pi_K = K / (N \cdot M_b)\)
     * @return built physical mass per individual in kilograms
     */
    public double extendedPhenotypeKgForRatio(double piK) {
        return Math.max(0.0, piK) * Math.max(1.0e-12, adultBodyMassKg);
    }

    /**
     * Computes Constructal allometric terrestrial locomotion speed in \(\text{km/day}\)
     * (Bejan &amp; Marden 2006, \(v \propto M_b^{1/6}\)), normalized to \(28\,\text{km/day}\) for \(65\,\text{kg}\).
     *
     * @return baseline somatic locomotion speed in \(\text{km/day}\)
     */
    public double basalLocomotionSpeedKmPerDay() {
        return 28.0 * Math.pow(Math.max(1.0e-9, adultBodyMassKg) / 65.0, 1.0 / 6.0);
    }

    /**
     * Computes baseline neural/epigenetic information stock per individual in bits
     * scaled allometrically with body mass (\(\propto M_b^{3/4}\)).
     *
     * @return baseline information stock in \(\text{bits/individual}\)
     */
    public double basalInformationBitsPerIndividual() {
        return 1000.0 * Math.pow(Math.max(1.0e-9, adultBodyMassKg) / 65.0, 0.75);
    }

    /**
     * Returns all canonical predefined biophysical taxon profiles (hominins and non-human social species).
     *
     * @return immutable list of canonical taxon profiles
     */
    public static java.util.List<OrganismBiophysicalProfile> allPresets() {
        return java.util.List.of(
                HOMO_SAPIENS,
                HOMO_NEANDERTHALENSIS,
                HOMO_DENISOVA,
                HOMO_ERECTUS,
                HOMO_HABILIS,
                HOMO_FLORESIENSIS,
                AUSTRALOPITHECUS_AFARENSIS,
                PAN_TROGLODYTES,
                CASTOR_BEAVER,
                MACROTERMES_TERMITE
        );
    }

    /**
     * Resolves a canonical taxon profile by its species identifier, defaulting to {@link #HOMO_SAPIENS}.
     *
     * @param speciesId canonical identifier (case-insensitive)
     * @return matching biophysical profile
     */
    public static OrganismBiophysicalProfile fromId(String speciesId) {
        if (speciesId == null || speciesId.isBlank()) {
            return HOMO_SAPIENS;
        }
        String key = speciesId.trim().toUpperCase(java.util.Locale.ROOT);
        for (OrganismBiophysicalProfile p : allPresets()) {
            if (p.speciesIdentifier().equals(key)) {
                return p;
            }
        }
        return HOMO_SAPIENS;
    }

    /**
     * Returns characteristic intra-group Hamilton kin relatedness \(r \in (0, 1]\) for this taxon.
     *
     * @return mean kin relatedness coefficient \(r\)
     */
    public double meanKinRelatedness() {
        return switch (speciesIdentifier) {
            case "MACROTERMES_TERMITE" -> 0.50;
            case "CASTOR_BEAVER" -> 0.35;
            case "HOMO_FLORESIENSIS" -> 0.25;
            case "HOMO_NEANDERTHALENSIS", "HOMO_HABILIS" -> 0.22;
            case "HOMO_ERECTUS", "AUSTRALOPITHECUS_AFARENSIS" -> 0.20;
            case "HOMO_DENISOVA" -> 0.18;
            case "PAN_TROGLODYTES" -> 0.15;
            default -> 0.08;
        };
    }

    /**
     * Returns characteristic cross-generational behavioral/cultural copy fidelity \(\eta \in (0, 1)\).
     *
     * @return transmission fidelity \(\eta\)
     */
    public double culturalCopyFidelity() {
        return switch (speciesIdentifier) {
            case "MACROTERMES_TERMITE" -> 0.98;
            case "HOMO_SAPIENS" -> 0.92;
            case "HOMO_DENISOVA" -> 0.80;
            case "HOMO_NEANDERTHALENSIS" -> 0.78;
            case "HOMO_ERECTUS" -> 0.68;
            case "HOMO_FLORESIENSIS", "CASTOR_BEAVER" -> 0.65;
            case "HOMO_HABILIS" -> 0.58;
            case "AUSTRALOPITHECUS_AFARENSIS" -> 0.48;
            case "PAN_TROGLODYTES" -> 0.45;
            default -> 0.85;
        };
    }

    /**
     * Returns {@code true} if this profile represents an endothermic taxon with metabolic thermoregulation.
     *
     * @return {@code true} for endotherms
     */
    public boolean isEndotherm() {
        return kleiberNormalizationWatts >= 1.0;
    }
}
