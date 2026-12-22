package com.diegus.chatbotlallastra.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(
        packages = "com.diegus.chatbotlallastra",
        importOptions = ImportOption.DoNotIncludeTests.class)
@SuppressWarnings("unused")
class HexagonalArchitectureTest {
    @ArchTest
    static final ArchRule domainAndApplicationMustNotDependOnInfrastructure =
            noClasses().that().resideInAnyPackage("..domain..", "..application..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule domainAndApplicationMustNotDependOnSpring =
            noClasses().that().resideInAnyPackage("..domain..", "..application..")
                    .should().dependOnClassesThat().resideInAPackage("org.springframework..");

    @ArchTest
    static final ArchRule domainAndApplicationMustNotDependOnContactProperties =
            noClasses().that().resideInAnyPackage("..domain..", "..application..")
                    .should().dependOnClassesThat().haveSimpleName("ContactProperties");

    @ArchTest
    static final ArchRule domainAndApplicationMustNotDependOnSpringAiOrTransportTypes =
            noClasses().that().resideInAnyPackage("..domain..", "..application..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.ai..",
                            "org.springframework.web..",
                            "org.springframework.jdbc..",
                            "java.sql..",
                            "javax.sql..");

    @ArchTest
    static final ArchRule productionFieldsMustNotUseFieldInjection =
            fields().should().notBeAnnotatedWith("org.springframework.beans.factory.annotation.Autowired")
                    .andShould().notBeAnnotatedWith("jakarta.inject.Inject")
                    .andShould().notBeAnnotatedWith("jakarta.annotation.Resource")
                    .andShould().notBeAnnotatedWith("javax.inject.Inject")
                    .andShould().notBeAnnotatedWith("javax.annotation.Resource");

    @ArchTest
    static final ArchRule noConversationalChannelOrWebhookInfrastructure =
            noClasses().should().resideInAnyPackage("..whatsapp..", "..webhook..");
}
