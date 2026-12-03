/*
 * MIT License
 *
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 */
package org.swarmforge.core.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Automated ArchUnit architectural constitution suite for {@code swarmforge-core},
 * enforcing {@code AGENTS.md} directives:
 * <ul>
 *   <li>Zero {@code @Deprecated} annotations anywhere in production code (§9)</li>
 *   <li>Zero unseeded {@code Math.random()} calls in simulation core (§4)</li>
 *   <li>Strict separation of {@code swarmforge-core} from JavaFX and UI modules (§2)</li>
 *   <li>Pure stateless {@code *Helper}/{@code *Util}/{@code *Formatter} classes must be {@code final} (§8)</li>
 * </ul>
 */
public class ArchitectureConstitutionTest {

    private static JavaClasses coreProductionClasses;

    @BeforeAll
    static void importClasses() {
        coreProductionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.swarmforge.core");
    }

    @Test
    @DisplayName("AGENTS.md §9: Zero @Deprecated classes, methods, or fields in swarmforge-core")
    void zeroDeprecatedAnnotations() {
        noClasses().should().beAnnotatedWith(Deprecated.class).check(coreProductionClasses);
        methods().should().notBeAnnotatedWith(Deprecated.class).check(coreProductionClasses);
        fields().should().notBeAnnotatedWith(Deprecated.class).check(coreProductionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §4: Simulation core must never call unseeded Math.random()")
    void zeroUnseededMathRandomInCore() {
        noClasses()
                .should().callMethod(Math.class, "random")
                .check(coreProductionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §2: swarmforge-core must never depend on JavaFX or editor/client UI packages")
    void coreMustNotDependOnUi() {
        noClasses()
                .should().dependOnClassesThat().resideInAnyPackage("javafx..", "org.swarmforge.editor..", "org.swarmforge.client..")
                .check(coreProductionClasses);
    }

    @Test
    @DisplayName("AGENTS.md §8: Pure *Helper, *Util, and *Formatter classes in swarmforge-core must be final")
    void coreHelpersMustBeFinal() {
        classes()
                .that().haveSimpleNameEndingWith("Helper")
                .or().haveSimpleNameEndingWith("Util")
                .or().haveSimpleNameEndingWith("Formatter")
                .should().haveModifier(JavaModifier.FINAL)
                .allowEmptyShould(true)
                .check(coreProductionClasses);
    }
}
