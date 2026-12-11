package br.org.educacao.identity;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("br.org.educacao.identity");

    @Test
    void domainNaoDependeDeFrameworksNemAdapters() {
        ArchRuleDefinition.noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..adapters..", "..infrastructure..",
                        "org.springframework..", "jakarta.persistence..",
                        "jakarta.validation..", "com.fasterxml.jackson..",
                        "tools.jackson..",
                        "org.apache.kafka..")
                .check(CLASSES);
    }

    @Test
    void applicationNaoDependeDeAdapters() {
        ArchRuleDefinition.noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("..adapters..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void semFieldInjection() {
        ArchRuleDefinition.noFields()
                .should().beAnnotatedWith(Autowired.class)
                .check(CLASSES);
    }
}
