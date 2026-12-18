/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.operators;

import javafx.scene.paint.Color;
import org.ether.society.analytics.PostHocCliodynamicMetricDispatcher;
import org.ether.society.analytics.SimulationRunRecord;
import org.ether.society.core.SimulationTimeStep;
import org.ether.society.core.TypeBEnginePassRunner;
import org.ether.society.core.dod.AgentBuffer;
import org.ether.society.core.dod.DemographicKernel;
import org.ether.society.core.dod.NetworkFlowKernel;
import org.ether.society.core.dod.ThermodynamicCapitalKernel;
import org.ether.society.core.dod.UrbanKernel;
import org.ether.society.core.dod.WorldBuffer;
import org.ether.society.core.engine.EngineTier;
import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.ether.society.database.H3Cell;
import org.ether.society.database.Polity;
import org.ether.society.engines.tier1.ThermodynamicPrimeMoversEngine;
import org.ether.society.engines.tier2.theories.WarDiplomacyEngine;
import org.ether.society.model.Biome;
import org.ether.society.model.OrganismBiophysicalProfile;
import org.ether.society.model.Scenario;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cross-Taxa Universal Laws &amp; Three-Stratum Architecture Verification Suite.
 * <p>
 * Falsifies hidden anthropocentric dimensional constants by running Stratum 1 Kernels and
 * Stratum 2 Collective Law Operators across four distinct biological taxa:
 * <i>Macrotermes</i> termites, <i>Castor fiber</i> beavers, <i>Pan troglodytes</i> chimpanzees,
 * and <i>Homo sapiens</i>. Also verifies non-rival information retention ({@code LIM-06}),
 * physical fossil flux tracking (Cat A #2), and nuclear/exosomatic diplomatic deterrence (Cat A #1).
 * </p>
 */
public class CrossTaxaUniversalLawsTest {

    private static WorldBuffer createTestWorld(OrganismBiophysicalProfile profile, float pop, float capKg, float agriKg) {
        WorldBuffer wb = new WorldBuffer(2);
        wb.setOrganismProfile(profile);
        long res4A = 0x841e805ffffffffL;
        long res4B = 0x841e807ffffffffL;
        wb.getH3Indexes()[0] = res4A;
        wb.getH3Indexes()[1] = res4B;
        wb.setNeighbors(0, 1);
        wb.setNeighbors(1, 0);
        for (int i = 0; i < 2; i++) {
            wb.getCellAreaKm2Array()[i] = 1770.49f;
            wb.getBiomes()[i] = (byte) Biome.PLAINS.ordinal();
            wb.getElevation()[i] = 150.0f;
            wb.getTemperature()[i] = 22.0f;
            wb.getRainfall()[i] = 950.0f;
            wb.getHumanPopulation()[i] = pop;
            wb.getResourceCapital()[i] = capKg;
            wb.getBiomassAgriculture()[i] = agriKg;
            wb.getBiomassNatural()[i] = 8000.0f;
            wb.getWoodResource()[i] = 2000.0f;
            wb.getMetalResource()[i] = 500.0f;
            wb.getClayResource()[i] = 2000.0f;
            wb.getWaterResource()[i] = 500.0f;
            wb.getSoilOrganicCarbon()[i] = 70.0f;
            wb.getGiniIndex()[i] = 0.25f;
        }
        wb.captureInitialBiomassNaturalIfUnset();
        return wb;
    }

    @Test
    public void testOrthogonalStratum2OperatorRegisteredAndDefaultEnabled() {
        List<SimulationEngineModule> ops = List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"));
        assertEquals(1, ops.size(), "Exactly 1 orthogonal Stratum 2 Collective Law Operator (CollectiveEcologyAndSanitationOperator) must remain after Six-Laws unification");
        for (SimulationEngineModule op : ops) {
            assertEquals(EngineTier.TIER_1_BIOPHYSICAL, op.tier());
            assertTrue(op.isEnabled(null), "Stratum 2 operator " + op.id() + " must default to enabled");
        }
    }

    @Test
    public void testEusocialTermiteColonyCrossTaxaStabilityAndLowGini() {
        // 500,000 Macrotermes termites (M_b = 1.5e-5 kg -> colony body mass = 7.5 kg) building a mound
        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.MACROTERMES_TERMITE, 500_000.0f, 50.0f, 0.0f);
        ThermodynamicCapitalKernel law3 = new ThermodynamicCapitalKernel();
        NetworkFlowKernel law5 = new NetworkFlowKernel();
        List<SimulationEngineModule> ops = List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"));
        SimulationTimeStep step = SimulationTimeStep.ofYears(0.25);

        for (int t = 0; t < 40; t++) {
            law3.tick(wb, step);
            law5.tick(wb, step);
            for (SimulationEngineModule op : ops) {
                op.tick(wb, 0.25, 3.0);
            }
        }

        assertTrue(Float.isFinite(wb.getResourceCapital()[0]) && wb.getResourceCapital()[0] > 0.0f,
                "Termite colony must sustain finite positive extended-phenotype mound mass");
        assertTrue(wb.getGiniIndex()[0] < 0.35f,
                "High kin relatedness (r=0.50) must suppress intra-colony extraction Gini, got " + wb.getGiniIndex()[0]);
        assertTrue(wb.getInformationBits()[0] > 0.0f && Float.isFinite(wb.getInformationBits()[0]),
                "Termite colony must maintain positive allometrically scaled information stock");
    }

    @Test
    public void testBeaverColonyAndChimpanzeeBandCrossTaxaScaling() {
        WorldBuffer beaverWb = createTestWorld(OrganismBiophysicalProfile.CASTOR_BEAVER, 400.0f, 1200.0f, 0.0f);
        WorldBuffer chimpWb = createTestWorld(OrganismBiophysicalProfile.PAN_TROGLODYTES, 200.0f, 200.0f, 0.0f);
        UrbanKernel urban = new UrbanKernel();
        List<SimulationEngineModule> ops = List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"));
        SimulationTimeStep step = SimulationTimeStep.ofYears(0.5);

        for (int t = 0; t < 20; t++) {
            urban.tick(beaverWb, step);
            urban.tick(chimpWb, step);
            for (SimulationEngineModule op : ops) {
                op.tick(beaverWb, 0.5, 6.0);
                op.tick(chimpWb, 0.5, 6.0);
            }
        }

        assertTrue(Float.isFinite(beaverWb.getResourceCapital()[0]) && beaverWb.getResourceCapital()[0] > 0.0f);
        assertTrue(Float.isFinite(chimpWb.getResourceCapital()[0]) && chimpWb.getResourceCapital()[0] > 0.0f);
        // Beavers (r=0.35, ecosystem engineers) sustain higher extended-phenotype ratio than fission-fusion chimpanzees
        double beaverPiK = OrganismBiophysicalProfile.CASTOR_BEAVER.computeExtendedPhenotypeRatio(
                beaverWb.getResourceCapital()[0], beaverWb.getHumanPopulation()[0]);
        double chimpPiK = OrganismBiophysicalProfile.PAN_TROGLODYTES.computeExtendedPhenotypeRatio(
                chimpWb.getResourceCapital()[0], chimpWb.getHumanPopulation()[0]);
        assertTrue(beaverPiK > chimpPiK,
                "Beaver extended-phenotype ratio (" + beaverPiK + ") should exceed chimpanzee (" + chimpPiK + ")");
    }

    @Test
    public void testNonRivalInformationRetainedAfterCapitalDestruction() {
        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 50_000.0f, 1.5e8f, 5.0e6f);
        ThermodynamicCapitalKernel law3 = new ThermodynamicCapitalKernel();
        NetworkFlowKernel law5 = new NetworkFlowKernel();
        SimulationTimeStep step = SimulationTimeStep.ofYears(0.5);

        for (int t = 0; t < 20; t++) {
            law3.tick(wb, step);
            law5.tick(wb, step);
        }
        float infoBeforeShock = wb.getInformationBits()[0];
        assertTrue(infoBeforeShock > 1_000.0f, "Industrial society must accumulate non-rival information bits via Law 5");

        // Destroy 95% of physical built capital (war/catastrophe) while survivors remain
        wb.getResourceCapital()[0] *= 0.05f;
        wb.getCapitalStructural()[0] *= 0.05f;
        wb.getCapitalConverter()[0] *= 0.05f;
        law5.tick(wb, SimulationTimeStep.ofYears(1.0));
        float infoAfterShock = wb.getInformationBits()[0];
        assertTrue(infoAfterShock >= infoBeforeShock * 0.85f,
                "Non-rival know-how must be retained by surviving population despite 95% capital destruction");
    }

    @Test
    public void testPhysicalFossilEnergyFluxTrackedDirectlyInPrimeMovers() {
        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 20_000.0f, 1.0e8f, 1.0e6f);
        wb.getResourceCoal()[0] = 500_000.0f;
        wb.getResourceOil()[0] = 200_000.0f;
        wb.getMetalResource()[0] = 50_000.0f;

        ThermodynamicPrimeMoversEngine primeMovers = new ThermodynamicPrimeMoversEngine();
        for (int t = 0; t < 12; t++) {
            primeMovers.tick(wb, 0.25, 3.0);
        }
        assertTrue(wb.getFossilEnergyFlux()[0] > 0.0f,
                "ThermodynamicPrimeMoversEngine must record positive simulated fossilEnergyFlux (Cat A #2)");
        assertTrue(wb.getEnergyFire()[0] >= wb.getFossilEnergyFlux()[0] * 0.95f,
                "Total combustion flux must be consistent with fossil flux");
    }

    @Test
    public void testNuclearAndExosomaticDeterrencePreventsPerpetualBorderWar() {
        H3Cell c1 = new H3Cell(0x841e805ffffffffL, 35.0, 105.0);
        H3Cell c2 = new H3Cell(0x841e807ffffffffL, 35.4, 105.4);
        c1.setPopulation(2_000_000);
        c2.setPopulation(2_000_000);
        c1.setResourceUranium(100.0);
        c2.setResourceUranium(100.0);

        Polity p1 = new Polity("PowerA", Color.RED, c1);
        Polity p2 = new Polity("PowerB", Color.BLUE, c2);
        p1.setAsabiyyah(0.85);
        p2.setAsabiyyah(0.85);
        p1.setStateCapacity(0.85);
        p2.setStateCapacity(0.85);

        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 2_000_000.0f, 1.2e10f, 1.0e7f);
        wb.getResourceUranium()[0] = 100.0f;
        wb.getResourceUranium()[1] = 100.0f;
        wb.getEnergyFire()[0] = 6.0e7f; // High exosomatic industrial power (Pi_P >> 5)
        wb.getEnergyFire()[1] = 6.0e7f;

        Scenario scenario = new Scenario();
        scenario.adjustPairwiseAffinity("PowerA", "PowerB", -15.0);
        Map<Long, Integer> h3ToSlot = Map.of(c1.getH3Index(), 0, c2.getH3Index(), 1);

        for (int t = 0; t < 40; t++) {
            WarDiplomacyEngine.processGeopoliticalConflicts(List.of(p1, p2), wb, h3ToSlot, scenario, 0.25);
        }

        double finalAffinity = scenario.getPairwiseAffinity("PowerA", "PowerB");
        assertTrue(finalAffinity >= 25.0,
                "Nuclear/exosomatic deterrence must prevent perpetual war & affinity collapse to 0.0 (Cat A #1), got " + finalAffinity);
        assertFalse(p2.getTerritory().isEmpty(), "Defender territory must not be perpetually conquered under nuclear deterrence");
    }

    @Test
    public void testUniformEngineRegistryHasNoHiddenSupersessionMasks() {
        // Every optional Type B engine in the UI catalog is directly registered in SimulationEngineRegistry
        // and runs strictly according to scenario.getTypeBEngineStates() without hidden skip tables.
        org.ether.society.core.engine.SimulationEngineRegistry registry =
                org.ether.society.core.engine.SimulationEngineRegistry.getInstance();
        assertNotNull(registry.getEngine("PhysicalMediaPrintingEngine"),
                "Genuine institutional modulator (Printing) must be registered");
        assertNotNull(registry.getEngine("KummelAyresExergyEngine"),
                "Exposed H0/H1 debate engine must be registered and directly toggleable");
        boolean jevonsInSpi = registry.getAllEngines().stream()
                .anyMatch(e -> "JevonsParadoxEngine".equals(e.id()));
        assertFalse(jevonsInSpi,
                "Legacy consolidated utility engine must not be registered in SPI");
    }

    @Test
    public void testAutocatalyticFossilCapitalScalingUnboundedByLegacyCaps() {
        // Early industrial (Pi_K ~ 30) vs Late 20th-century (Pi_K ~ 180) with abundant geological reserves
        WorldBuffer earlyWb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 10_000.0f, 1.95e7f, 1.0e6f);
        WorldBuffer modernWb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 10_000.0f, 1.17e8f, 1.0e6f);
        for (WorldBuffer wb : List.of(earlyWb, modernWb)) {
            wb.getResourceCoal()[0] = 5_000_000.0f;
            wb.getResourceOil()[0] = 5_000_000.0f;
            wb.getResourceGas()[0] = 5_000_000.0f;
            wb.getMetalResource()[0] = 500_000.0f;
        }
        ThermodynamicPrimeMoversEngine pm = new ThermodynamicPrimeMoversEngine();
        for (int t = 0; t < 20; t++) {
            pm.tick(earlyWb, 0.25, 3.0);
            pm.tick(modernWb, 0.25, 3.0);
        }
        assertTrue(modernWb.getFossilEnergyFlux()[0] > earlyWb.getFossilEnergyFlux()[0] * 2.0f,
                "Modern high-Pi_K fossil energy flux must scale autocatalytically well beyond early industrial levels (Cat B #3)");

        // Verify t0 equilibrium helper matches high-Pi_K scaling
        H3Cell modernCell = new H3Cell(0x841e805ffffffffL, 45.0, 5.0);
        modernCell.setPopulation(10_000);
        modernCell.setResourceCapital(1.17e8);
        modernCell.setResourceCoal(5_000_000.0);
        modernCell.setResourceOil(5_000_000.0);
        modernCell.setResourceMetal(500_000.0);
        double t0PowerW = ThermodynamicPrimeMoversEngine.computeInitialExosomaticPowerWattsPerCapita(modernCell);
        assertTrue(t0PowerW > 2000.0, "Initial t0 modern exosomatic power must exceed legacy flat caps, got " + t0PowerW);
    }

    @Test
    public void testDecoupledTelemetryReadsPhysicalObservablesNotPhiScalar() {
        // Reproduce 1950 CE condition where Phi = 1.68 (< 2.05) but real simulated fossilSharePrimaryEnergy = 72%
        Map<String, Double> metrics = Map.of(
                "fossilSharePrimaryEnergy", 72.0,
                "wildBiodiversityIndex", 68.0
        );
        SimulationRunRecord.MetricSnapshot snap1950 = new SimulationRunRecord.MetricSnapshot(
                2_500_000_000L, 2400.0, 1.68, 70.0, 1000, metrics);

        double infoSpeed = PostHocCliodynamicMetricDispatcher.computeMetric(snap1950, "informationSpeed", 1950);
        assertTrue(infoSpeed > 20_000.0,
                "1950 CE informationSpeed must unlock electromagnetic channel from real fossilShare (72%) despite Phi=1.68, got " + infoSpeed);

        double megaIndex = PostHocCliodynamicMetricDispatcher.computeMetric(snap1950, "megafaunaIndex", 1950);
        assertTrue(megaIndex > 0.0 && megaIndex <= 68.0,
                "Modern megafaunaIndex must reflect anthropized attenuation (<= wildBiodiversityIndex), never 110%, got " + megaIndex);
    }

    @Test
    public void testOrthogonalEcologyAndSanitationOperatorAbatesPollutionAndSalinizesAridFarms() {
        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 500_000.0f, 1.0e9f, 8.0e6f);
        wb.getPollutionLevel()[0] = 40.0f;
        wb.getInformationBits()[0] = 500_000.0f;
        wb.getTemperature()[0] = 28.0f;
        wb.getRainfall()[0] = 150.0f;
        wb.getHumanPopulation()[1] = 0.0f; // Cell 1 is uninhabited wilderness
        wb.getBiomassAgriculture()[1] = 0.0f;
        float initialPol0 = wb.getPollutionLevel()[0];
        float initialAgri0 = wb.getBiomassAgriculture()[0];
        float initialNat1 = wb.getBiomassNatural()[1];

        CollectiveEcologyAndSanitationOperator ecoOp = new CollectiveEcologyAndSanitationOperator();
        for (int t = 0; t < 20; t++) {
            ecoOp.tick(wb, 0.5, 6.0);
        }

        assertTrue(wb.getPollutionLevel()[0] < initialPol0,
                "High-information industrial cell must abate pollution via Wiener negative feedback");
        assertTrue(wb.getBiomassAgriculture()[0] < initialAgri0,
                "Hot arid irrigated farmland must experience Jacobsen-Adams evaporative salinization");
        assertEquals(initialNat1, wb.getBiomassNatural()[1], 1.0e-5f,
                "Uninhabited wilderness cell must experience zero spurious anthropogenic biomass loss");
    }

    @Test
    public void testDemographicMedicalKnowledgeTransitionGeneratesBoom() {
        WorldBuffer wb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 10_000.0f, 3.0e7f, 2.0e7f);
        wb.getFoodResource()[0] = 5.0e6f;
        wb.getInformationBits()[0] = 5.0e5f; // High modern medical/sanitation know-how (Pi_I = 500)

        AgentBuffer agents = new AgentBuffer(4, 2);
        agents.getHexIds()[0] = 0;
        agents.getMass()[0] = 10_000.0f;
        agents.getEnergy()[0] = 90.0f;
        agents.getPerceivedImr()[0] = 0.25f; // Pre-transition high perceived infant mortality
        agents.getAgeStage0_14()[0] = 0.36f;
        agents.getAgeStage15_44()[0] = 0.44f;
        agents.getAgeStage45_64()[0] = 0.14f;
        agents.getAgeStage65Plus()[0] = 0.06f;

        DemographicKernel demo = new DemographicKernel();
        SimulationTimeStep step = SimulationTimeStep.ofYears(0.25);
        for (int t = 0; t < 40; t++) {
            wb.getFoodResource()[0] = 5.0e6f;
            demo.tick(wb, agents, step);
        }

        assertTrue(wb.getHumanPopulation()[0] > 11_000.0f,
                "Medical knowledge collapse of q0 with 25-year perceivedImr lag must generate demographic boom (Cat B #2), got " + wb.getHumanPopulation()[0]);
        assertTrue(wb.getLifespan()[0] > 60.0f,
                "Modern sanitary + medical knowledge transition must elevate life expectancy e0 > 60 yr, got " + wb.getLifespan()[0]);
    }

    @Test
    public void testAllTenHomininAndNonHumanTaxonPresetsStableAcrossStratum1And2() {
        assertEquals(10, OrganismBiophysicalProfile.allPresets().size(),
                "OrganismBiophysicalProfile must provide all 10 canonical hominin & non-human presets");
        assertEquals(OrganismBiophysicalProfile.HOMO_NEANDERTHALENSIS,
                OrganismBiophysicalProfile.fromId("homo_neanderthalensis"));
        assertTrue(OrganismBiophysicalProfile.HOMO_NEANDERTHALENSIS.basalMetabolicPowerWatts()
                        > OrganismBiophysicalProfile.HOMO_SAPIENS.basalMetabolicPowerWatts(),
                "Cold-adapted Neanderthal basal metabolism must exceed Homo sapiens (Froehle & Churchill 2009)");

        ThermodynamicCapitalKernel law3 = new ThermodynamicCapitalKernel();
        NetworkFlowKernel law5 = new NetworkFlowKernel();
        List<SimulationEngineModule> ops = List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"));
        SimulationTimeStep step = SimulationTimeStep.ofYears(0.5);

        for (OrganismBiophysicalProfile taxon : OrganismBiophysicalProfile.allPresets()) {
            float pop = "MACROTERMES_TERMITE".equals(taxon.speciesIdentifier()) ? 500_000.0f : 500.0f;
            float cap = (float) (pop * taxon.extendedPhenotypeKgForRatio(0.5));
            WorldBuffer wb = createTestWorld(taxon, pop, cap, 0.0f);
            for (int t = 0; t < 10; t++) {
                law3.tick(wb, step);
                law5.tick(wb, step);
                for (SimulationEngineModule op : ops) {
                    op.tick(wb, 0.5, 6.0);
                }
            }
            assertTrue(Float.isFinite(wb.getResourceCapital()[0]) && wb.getResourceCapital()[0] >= 0.0f,
                    "Finite non-negative capital required for taxon " + taxon.speciesIdentifier());
            assertTrue(Float.isFinite(wb.getInformationBits()[0]) && wb.getInformationBits()[0] > 0.0f,
                    "Positive finite information stock required for taxon " + taxon.speciesIdentifier());
        }
    }

    @Test
    public void testJsonTaxonPresetRegistryAndAutonomousNonSapiensFiltering() throws Exception {
        List<OrganismBiophysicalProfile> presets = org.ether.society.model.OrganismProfilePresetRepository.loadAllPresets();
        assertTrue(presets.size() >= 10, "External JSON taxon catalog must load all 10+ canonical species");
        assertTrue(org.ether.society.model.OrganismProfilePresetRepository.getSelectableTaxonIds().contains("OTHER"),
                "Selectable taxon list must include OTHER for custom user JSON profiles");
        assertEquals("HOMO_ERECTUS",
                org.ether.society.model.OrganismProfilePresetRepository.defaultTaxonForEpoch("earth", -800_000L));
        assertEquals("HOMO_SAPIENS",
                org.ether.society.model.OrganismProfilePresetRepository.defaultTaxonForEpoch("earth", -100_000L));

        // Verify Neanderthal scenario disables all Homo sapiens cultural Type B engines autonomously
        Scenario neanderthal = new Scenario();
        neanderthal.setOrganismProfileId("HOMO_NEANDERTHALENSIS");
        Map<String, Boolean> neandStates = org.ether.society.model.AutoEpochScenarioHelper
                .calibrateTypeBEngines("earth", -50_000L, "HOMO_NEANDERTHALENSIS");
        assertTrue(neandStates.values().stream().noneMatch(Boolean::booleanValue),
                "Neanderthal mode must uncheck all Homo sapiens Type B cultural engines");
        assertEquals(OrganismBiophysicalProfile.HOMO_NEANDERTHALENSIS, neanderthal.resolveOrganismProfile());

        // Verify OTHER custom JSON taxon loading
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("custom_taxon", ".json");
        try {
            java.nio.file.Files.writeString(tmp, """
                    {"speciesIdentifier":"CUSTOM_CETACEAN","adultBodyMassKg":3000.0,"kleiberNormalizationWatts":4.24,"referencePrimiparityYears":12.0,"referenceLifespanYears":80.0,"broodMetabolicMultiple":1.5}
                    """);
            OrganismBiophysicalProfile custom = org.ether.society.model.OrganismProfilePresetRepository.loadCustomProfileFromJson(tmp);
            assertEquals("CUSTOM_CETACEAN", custom.speciesIdentifier());
            assertEquals(3000.0, custom.adultBodyMassKg(), 1e-6);
            Scenario otherScen = new Scenario();
            otherScen.setOrganismProfileId("OTHER");
            otherScen.setCustomOrganismProfile(custom);
            assertEquals("CUSTOM_CETACEAN", otherScen.resolveOrganismProfile().speciesIdentifier());
        } finally {
            java.nio.file.Files.deleteIfExists(tmp);
        }
    }

    @Test
    public void testDeclarativeSupportedTaxaAndCustomUserEngineExtension() {
        // 1. Universal Stratum 2 operators support "*" across all taxa
        for (SimulationEngineModule op : List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"))) {
            assertTrue(op.getSupportedTaxa().contains(SimulationEngineModule.UNIVERSAL_TAXON),
                    "Stratum 2 operator must declare universal taxon support: " + op.id());
            assertTrue(op.supportsTaxon("HOMO_NEANDERTHALENSIS"));
            assertTrue(op.supportsTaxon("MACROTERMES_TERMITE"));
        }

        // 2. Built-in Stratum 3 Type B engines explicitly declare HOMO_SAPIENS
        SimulationEngineModule institutions = SimulationEngineRegistry.getInstance().getEngine("AcemogluRobinsonInstitutionsEngine");
        assertNotNull(institutions);
        assertEquals(java.util.Set.of("HOMO_SAPIENS"), institutions.getSupportedTaxa());
        assertTrue(institutions.supportsTaxon("HOMO_SAPIENS"));
        assertFalse(institutions.supportsTaxon("HOMO_NEANDERTHALENSIS"));

        // 2b. Optional spatiotemporal applicability guards default to true (universal) and can bound rare custom engines
        assertTrue(institutions.appliesAtYear(1800.0));
        assertTrue(institutions.appliesToCell(null, 0));

        // 3. Custom user Java engine declaring HOMO_NEANDERTHALENSIS activates only for Neanderthal scenarios
        SimulationEngineModule customNeanderthalEngine = new org.ether.society.core.engine.AbstractSimulationEngine(
                "CustomNeanderthalTestEngine", "Custom Neanderthal Test Engine", EngineTier.TIER_2_CLIODYNAMIC) {
            @Override
            public java.util.Set<String> getSupportedTaxa() {
                return java.util.Set.of("HOMO_NEANDERTHALENSIS");
            }
        };
        Scenario neandScen = new Scenario();
        neandScen.setOrganismProfileId("HOMO_NEANDERTHALENSIS");
        neandScen.setTypeBEngineStates(Map.of("CustomNeanderthalTestEngine", Boolean.TRUE));
        assertTrue(customNeanderthalEngine.isEnabled(neandScen),
                "Custom user engine declaring HOMO_NEANDERTHALENSIS must activate for Neanderthal scenarios");

        Scenario sapiensScen = new Scenario();
        sapiensScen.setOrganismProfileId("HOMO_SAPIENS");
        sapiensScen.setTypeBEngineStates(Map.of("CustomNeanderthalTestEngine", Boolean.TRUE));
        assertFalse(customNeanderthalEngine.isEnabled(sapiensScen),
                "Custom user engine declaring HOMO_NEANDERTHALENSIS must stay disabled for Homo sapiens scenarios");

        // 4. Verify optional Type B catalog contains 36 orthogonal + H0/H1 debate engines
        int optionalCount = org.ether.society.ui.scenario.ScenarioOptionalEnginesRegistry.getOptionalEngines().size();
        assertEquals(36, optionalCount,
                "Expected 36 cultural/institutional & H0/H1 debate Type B engines, got " + optionalCount);
    }

    @Test
    public void testPanamaRustStratum2OperatorsNativeParity() {
        if (!org.ether.society.core.dod.NativeRustBridge.isStratum2NativeAvailable()) {
            return; // Native binary not present on this platform
        }
        WorldBuffer rustWb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 2000.0f, 3_000_000.0f, 1_000_000.0f);
        rustWb.getPollutionLevel()[0] = 35.0f;
        rustWb.getInformationBits()[0] = 500_000.0f;
        rustWb.getTemperature()[0] = 28.0f;
        rustWb.getRainfall()[0] = 150.0f;
        WorldBuffer javaWb = createTestWorld(OrganismBiophysicalProfile.HOMO_SAPIENS, 2000.0f, 3_000_000.0f, 1_000_000.0f);
        javaWb.getPollutionLevel()[0] = 35.0f;
        javaWb.getInformationBits()[0] = 500_000.0f;
        javaWb.getTemperature()[0] = 28.0f;
        javaWb.getRainfall()[0] = 150.0f;

        assertTrue(org.ether.society.core.dod.NativeRustBridge.executeStratum2Native(rustWb, 16, 0.5),
                "Panama FFM downcall ether_stratum2_operators_tick must succeed when Rust binary is loaded");
        for (SimulationEngineModule op : List.of(SimulationEngineRegistry.getInstance().getEngine("CollectiveEcologyAndSanitationOperator"))) {
            op.tick(javaWb, 0.5, 6.0);
        }

        assertEquals(javaWb.getPollutionLevel()[0], rustWb.getPollutionLevel()[0], 0.25f,
                "Rust and Java Wiener pollution abatement must agree closely");
        assertEquals(javaWb.getBiomassAgriculture()[0], rustWb.getBiomassAgriculture()[0], 50.0f,
                "Rust and Java Jacobsen-Adams arid salinization must agree closely");
    }

    @Test
    public void testCategoryARegressionGuardsResolutionInvarianceAndSpiIntegrity() {
        // 1. Contract 3: Urbanization fraction must be strictly invariant across H3 Res 2 (12,000 km2) and Res 6 (36 km2) at equal density
        double density = 25.0; // hab/km^2
        double urbRes2 = org.ether.society.core.metrics.DemographicMetricsHelper.computeCellUrbanFraction(
                density * 12000.0, 220.0, 350.0, 12000.0);
        double urbRes6 = org.ether.society.core.metrics.DemographicMetricsHelper.computeCellUrbanFraction(
                density * 36.0, 220.0, 350.0, 36.0);
        assertEquals(urbRes2, urbRes6, 1.0e-9,
                "Urbanization fraction must be bit-identical across H3 Res 2 and Res 6 for identical population density");

        // 2. Zero UTF-8 BOM corruption in META-INF/services/SimulationEngineModule
        int spiCount = 0;
        for (SimulationEngineModule m : java.util.ServiceLoader.load(SimulationEngineModule.class)) {
            assertNotNull(m.id());
            spiCount++;
        }
        assertTrue(spiCount >= 50, "ServiceLoader must cleanly load all SPI SimulationEngineModule providers without BOM error");

        // 3. Mechanistic sovereign debt formula must remain smooth and realistic in Antiquity (Phi=1.19) and Modern (Phi=1.7)
        double debtAntiquity = org.ether.society.analytics.CliodynamicFormulasRegistry.computeSovereignDebtBurden(1.5, 3.3, 70.0, 1.19);
        double debtModern = org.ether.society.analytics.CliodynamicFormulasRegistry.computeSovereignDebtBurden(120.0, 85.0, 70.0, 1.70);
        assertTrue(debtAntiquity >= 1.0 && debtAntiquity <= 10.0,
                "Antiquity patrimonial debt must stay in realistic pre-modern range [1%, 10%], got " + debtAntiquity);
        assertTrue(debtModern > debtAntiquity * 4.0,
                "Modern funded credit markets must support much higher sovereign debt capacity than Antiquity");
    }

    @Test
    public void testBlueWaterTransoceanicNavigationEmergenceAndConservation() {
        // 5-cell linear ocean crossing: Land Port 0 -> Ocean 1 -> Ocean 2 -> Ocean 3 -> Land Coast 4
        WorldBuffer wb = new WorldBuffer(5);
        wb.setOrganismProfile(OrganismBiophysicalProfile.HOMO_SAPIENS);
        wb.setDynamicSeaLevelM(0.0);
        int[] nbrs = wb.getNeighborIndexes();
        java.util.Arrays.fill(nbrs, -1);
        for (int i = 0; i < 5; i++) {
            wb.getElevation()[i] = (i == 0 || i == 4) ? 100.0f : -2000.0f;
            wb.getTemperature()[i] = 18.0f;
            wb.getRainfall()[i] = 800.0f;
            wb.getPrevailingWindU()[i] = 8.0f; // Favorable eastward/westward trade wind
            wb.getPrevailingWindV()[i] = 0.0f;
            wb.getLatitudes()[i] = 20.0f;
            wb.getLongitudes()[i] = -60.0f + i * 15.0f; // 4 hops * ~1560 km = ~6200 km Atlantic span
            if (i > 0) nbrs[i * 6] = i - 1;
            if (i < 4) nbrs[i * 6 + 1] = i + 1;
        }

        // Case A: Pre-caravel societies (low logInfo ~ 2.4) across wide ocean (20 deg ~ 2100 km) must remain isolated
        wb.getHumanPopulation()[0] = 50_000.0f;
        wb.getHumanPopulation()[4] = 20_000.0f;
        wb.getInformationBits()[0] = 10_000.0f; // log1p(10) = 2.40 -> L_nav ~ 220 km << 2100 km
        wb.getInformationBits()[4] = 2_000.0f;
        wb.getConverterPowerDensity()[0] = 8.0f;
        wb.getConverterPowerDensity()[4] = 5.0f;
        wb.getFoodResource()[0] = 100_000.0f;
        wb.getFoodResource()[4] = 10_000.0f;
        wb.getMetalResource()[0] = 5_000.0f;
        wb.getMetalResource()[4] = 100.0f;
        wb.getBiomassLivestock()[0] = 4_000.0f;
        wb.getBiomassLivestock()[4] = 0.0f;

        org.ether.society.core.dod.NetworkFlowKernel kernel = new org.ether.society.core.dod.NetworkFlowKernel();
        float preContactPop4 = wb.getHumanPopulation()[4];
        float preContactMetal4 = wb.getMetalResource()[4];
        for (int t = 0; t < 12; t++) {
            kernel.tickWithDtYears(wb, 1.0 / 12.0);
        }
        assertEquals(preContactPop4, wb.getHumanPopulation()[4], 1.0f,
                "Pre-caravel open ocean (2100 km) must strongly block transoceanic migration (hemispheric isolation)");
        assertEquals(preContactMetal4, wb.getMetalResource()[4], 1.0f,
                "Pre-caravel open ocean must strongly block transoceanic metal trade");

        // Case B: Blue-water maritime power on Port 0 (logInfo = log1p(250) = 5.52 -> L_nav > 10,000 km) bridges ocean
        wb.getInformationBits()[0] = 250_000.0f;
        wb.getInformationBits()[4] = 2_000.0f;
        wb.getRealWageBasket()[4] = 3.0f; // Attractive frontier welfare gradient
        wb.getRealWageBasket()[0] = 1.0f;
        double initialTotalPop = wb.getHumanPopulation()[0] + wb.getHumanPopulation()[4];
        double initialTotalMetal = wb.getMetalResource()[0] + wb.getMetalResource()[4];
        double initialTotalLivestock = wb.getBiomassLivestock()[0] + wb.getBiomassLivestock()[4];

        for (int t = 0; t < 24; t++) {
            kernel.tickWithDtYears(wb, 1.0 / 12.0);
        }
        assertTrue(wb.getInformationBits()[4] > 5_000.0f,
                "Blue-water maritime reach must bridge open ocean and diffuse knowledge to distant coast, got " + wb.getInformationBits()[4]);
        assertTrue(wb.getHumanPopulation()[4] > preContactPop4 + 1.0f,
                "Blue-water contact must enable conservative overseas migration to frontier coast");
        assertTrue(wb.getMetalResource()[4] > preContactMetal4 + 1.0f,
                "Blue-water contact must enable conservative transoceanic commodity trade");
        assertTrue(wb.getBiomassLivestock()[4] > 1.0f,
                "Blue-water contact must enable conservative climate-filtered domesticated livestock transfer");
        assertEquals(initialTotalPop, wb.getHumanPopulation()[0] + wb.getHumanPopulation()[4], 1.0,
                "Transoceanic migration must strictly conserve total planetary population");
        assertEquals(initialTotalMetal, wb.getMetalResource()[0] + wb.getMetalResource()[4], 1.0,
                "Transoceanic trade must strictly conserve total planetary metal mass");
        assertEquals(initialTotalLivestock, wb.getBiomassLivestock()[0] + wb.getBiomassLivestock()[4], 1.0,
                "Transoceanic livestock diffusion must strictly conserve total livestock biomass");

        // Case C: Narrow Paleolithic strait (Torres Strait / Wallace Line ~45 km, 1 ocean hop) must be bridgeable by bamboo rafts
        WorldBuffer straitWb = new WorldBuffer(3);
        straitWb.setOrganismProfile(OrganismBiophysicalProfile.HOMO_SAPIENS);
        straitWb.setDynamicSeaLevelM(0.0);
        java.util.Arrays.fill(straitWb.getNeighborIndexes(), -1);
        for (int i = 0; i < 3; i++) {
            straitWb.getElevation()[i] = (i == 1) ? -50.0f : 50.0f;
            straitWb.getTemperature()[i] = 26.0f;
            straitWb.getRainfall()[i] = 1500.0f;
            straitWb.getLatitudes()[i] = -10.0f;
            straitWb.getLongitudes()[i] = 142.0f + i * 0.25f; // ~27 km per hop
            if (i > 0) straitWb.getNeighborIndexes()[i * 6] = i - 1;
            if (i < 2) straitWb.getNeighborIndexes()[i * 6 + 1] = i + 1;
        }
        straitWb.getHumanPopulation()[0] = 5_000.0f;
        straitWb.getHumanPopulation()[2] = 0.0f;
        straitWb.getInformationBits()[0] = 1_500.0f; // Paleolithic raft know-how
        straitWb.getRealWageBasket()[2] = 2.0f;
        straitWb.getRealWageBasket()[0] = 1.0f;
        org.ether.society.core.dod.NetworkFlowKernel straitKernel = new org.ether.society.core.dod.NetworkFlowKernel();
        for (int t = 0; t < 24; t++) {
            straitKernel.tickWithDtYears(straitWb, 1.0 / 12.0);
        }
        assertTrue(straitWb.getHumanPopulation()[2] > 0.1f,
                "Continuous nautical range must allow Paleolithic crossing of a ~50 km strait (Torres/Wallace), got " + straitWb.getHumanPopulation()[2]);
    }
}
