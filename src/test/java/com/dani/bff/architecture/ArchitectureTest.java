package com.dani.bff.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.conditions.ArchConditions.onlyHaveDependenciesWhere;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static io.github.danielemasone.archrules.DependencyRules.allowOnlyInternalDependencies;
import static io.github.danielemasone.archrules.PackageBoundaries.forbidInternalDependencies;
import static io.github.danielemasone.archrules.PackageSelector.required;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.PackageMatcher;
import com.tngtech.archunit.core.domain.PackageMatchers;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import io.github.danielemasone.archrules.PackageSelector;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final String APPLICATION_PACKAGE = "com.dani.bff";
    private static final String APPLICATION_SCOPE = APPLICATION_PACKAGE + "..";
    private static final String API_SEGMENT = "..api..";
    private static final List<String> API_INTERNAL_DESTINATIONS = List.of(
            "com.dani.bff.api..",
            "com.dani.bff.config..",
            "com.dani.bff.dto..",
            "com.dani.bff.error..",
            "com.dani.bff.service..");

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages(APPLICATION_PACKAGE);

    @Test
    void dtoClassesAreImmutableRecords() {
        ArchRule rule = classes()
                .that().resideInAPackage("..dto..")
                .should(beRecords());

        rule.check(classes);
    }

    @Test
    void apiLayerOnlyDependsOnAllowedInternalPackages() {
        allowOnlyInternalDependencies(APPLICATION_SCOPE, List.of(required(API_SEGMENT)),
                API_INTERNAL_DESTINATIONS.stream().map(PackageSelector::required).toList())
                .check(classes);
    }

    @Test
    void apiLayerOnlyUsesApprovedExternalAndSamePackageDependencies() {
        PackageMatcher application = PackageMatcher.of(APPLICATION_SCOPE);
        PackageMatchers internal = PackageMatchers.of(API_INTERNAL_DESTINATIONS);
        PackageMatchers external = PackageMatchers.of(
                "io.swagger.v3.oas.annotations..", "java..", "org.springframework..", "reactor..");

        classes().that().resideInAPackage(API_SEGMENT)
                .should(onlyHaveDependenciesWhere(describe("target an approved external or same-package destination",
                        dependency -> {
                            String targetPackage = dependency.getTargetClass().getPackageName();
                            if (!application.matches(targetPackage)) {
                                return external.test(targetPackage);
                            }
                            // The library delegates external edges and automatically allows exact-package edges.
                            return !targetPackage.equals(dependency.getOriginClass().getPackageName())
                                    || internal.test(targetPackage);
                        })))
                .check(classes);
    }

    @Test
    void serviceAndGatewayLayersDoNotDependOnApi() {
        // The target selector also matches dependency targets outside the application import.
        forbidInternalDependencies(List.of("..service..", "..gateway.."), List.of(API_SEGMENT))
                .check(classes);
    }

    private static ArchCondition<JavaClass> beRecords() {
        return new ArchCondition<>("be Java records") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!item.reflect().isRecord()) {
                    events.add(SimpleConditionEvent.violated(item, item.getName() + " should be a Java record"));
                }
            }
        };
    }
}
