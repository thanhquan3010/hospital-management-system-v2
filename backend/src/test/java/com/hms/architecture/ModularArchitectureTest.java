package com.hms.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;

import org.junit.jupiter.api.Test;

class ModularArchitectureTest {
    @Test
    void patientIdentityDoesNotDependOnEncounterModule() {
        var classes = new ClassFileImporter().importPackages("com.hms");

        noClasses()
                .that().resideInAPackage("com.hms.patientidentity..")
                .should().dependOnClassesThat().resideInAnyPackage("com.hms.encounter..")
                .check(classes);
    }

    @Test
    void encounterDoesNotDependOnPatientApiLayer() {
        var classes = new ClassFileImporter().importPackages("com.hms");

        noClasses()
                .that().resideInAPackage("com.hms.encounter..")
                .should().dependOnClassesThat().resideInAnyPackage("com.hms.patientidentity.api..")
                .check(classes);
    }
}
