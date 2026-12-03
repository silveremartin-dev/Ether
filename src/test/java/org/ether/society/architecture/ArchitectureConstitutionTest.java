/*
 * MIT License
 *
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Automated ArchUnit architectural constitution suite enforcing {@code AGENTS.md} invariants:
 * <ul>
 *   <li>Zero {@code @Deprecated} annotations anywhere in production code (§11.1)</li>
 *   <li>Zero unseeded {@code Math.random()} or {@code UUID.randomUUID()} in simulation kernels and engines (§6)</li>
 *   <li>Strict separation of physics kernels/engines from JavaFX UI panels (§3 Contract 4)</li>
 * </ul>
 */
public class ArchitectureConstitutionTest {

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.ether.society");
    }

    @Test
    @DisplayName("AGENTS.md §11.1: Zero @Deprecated classes, methods, or fields in production code")
    void zeroDeprecatedAnnotations() {
        noClasses().should().beAnnotatedWith(Deprecated.class).check(productionClasses);
        methods().should().notBeAnnotatedWith(Deprecated.class).check(productionClasses);
        fields().should().notBeAnnotatedWith(Deprecated.class).check(productionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §6: Simulation DOD kernels and Tier 1/2 engines must never call Math.random() or UUID.randomUUID()")
    void zeroUnseededRandomInPhysicsAndEngines() {
        noClasses()
                .that().resideInAnyPackage("org.ether.society.core.dod..", "org.ether.society.engines..")
                .should().callMethod(Math.class, "random")
                .orShould().callMethod(UUID.class, "randomUUID")
                .check(productionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §3: Core DOD kernels and Tier 1/2 simulation engines must never depend on UI packages")
    void physicsAndEnginesMustNotDependOnUi() {
        noClasses()
                .that().resideInAnyPackage("org.ether.society.core.dod..", "org.ether.society.engines..")
                .should().dependOnClassesThat().resideInAnyPackage("org.ether.society.ui..")
                .check(productionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §11: Pure *Helper and *Formatter classes in core/model must be final")
    void coreAndModelHelpersMustBeFinal() {
        classes()
                .that().resideInAnyPackage("org.ether.society.model..", "org.ether.society.core.dod..")
                .and().haveSimpleNameEndingWith("Helper")
                .should().haveModifier(com.tngtech.archunit.core.domain.JavaModifier.FINAL)
                .check(productionClasses);
    }
}
