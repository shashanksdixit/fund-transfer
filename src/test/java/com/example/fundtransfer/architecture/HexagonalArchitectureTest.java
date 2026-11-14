package com.example.fundtransfer.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.example.fundtransfer", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    private static final String BASE = "com.example.fundtransfer";

    @ArchTest
    static final ArchRule domain_depends_only_on_jdk = classes()
            .that().resideInAPackage(BASE + ".domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", BASE + ".domain..")
            .because("the domain is the core of the hexagon and must stay pure Java, free of Spring, Jakarta and JPA")
            // domain package has no classes yet; remove once the first domain class exists
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule application_depends_only_on_domain_and_jdk = classes()
            .that().resideInAPackage(BASE + ".application..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", BASE + ".domain..", BASE + ".application..")
            .because("use cases and ports may only use the domain; frameworks and adapters are plugged in from outside via config")
            // application packages have no classes yet; remove once the first port or service exists
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule web_adapter_does_not_depend_on_persistence_adapter = noClasses()
            .that().resideInAPackage(BASE + ".adapter.in.web..")
            .should().dependOnClassesThat().resideInAPackage(BASE + ".adapter.out.persistence..")
            .because("adapters talk to each other only through application ports, never directly")
            // web adapter has no classes yet; remove once the first controller exists
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule persistence_adapter_does_not_depend_on_web_adapter = noClasses()
            .that().resideInAPackage(BASE + ".adapter.out.persistence..")
            .should().dependOnClassesThat().resideInAPackage(BASE + ".adapter.in.web..")
            .because("adapters talk to each other only through application ports, never directly")
            // persistence adapter has no classes yet; remove once the first JPA entity or repository exists
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule generated_api_only_used_by_web_adapter = classes()
            .that().resideInAPackage("..adapter.in.web.generated..")
            .should().onlyBeAccessed().byAnyPackage("..adapter.in.web..")
            .because("generated API interfaces and DTOs are a web concern and must not leak into the application or domain")
            // no code is generated from the OpenAPI contract yet; remove once the generator is set up
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_entities_only_in_persistence_adapter = classes()
            .that().areAnnotatedWith("jakarta.persistence.Entity")
            .should().resideInAPackage("..adapter.out.persistence..")
            .because("domain objects are not JPA entities; persistence models live in the persistence adapter and are mapped there")
            // no @Entity classes exist yet; remove once the first JPA entity exists
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule no_cycles_between_top_level_packages = slices()
            .matching(BASE + ".(*)..")
            .should().beFreeOfCycles()
            .because("cyclic dependencies between top-level packages would break the inward-pointing hexagonal layering")
            // no top-level package contains classes yet; remove once domain/application/adapter classes exist
            .allowEmptyShould(true);
}
