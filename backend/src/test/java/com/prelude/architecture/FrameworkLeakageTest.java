package com.prelude.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.prelude", importOptions = ImportOption.DoNotIncludeTests.class)
class FrameworkLeakageTest {

    private static final String[] EXTERNAL_FRAMEWORKS = {
        "org.springframework.ai..",
        "org.bsc.langgraph4j..",
        "io.modelcontextprotocol..",
        "software.amazon.awssdk..",
    };

    private static final String[] SPRING_STEREOTYPES = {
        "org.springframework.stereotype..",
    };

    private static final String[] JACKSON_FRAMEWORKS = {
        "com.fasterxml.jackson..",
        "tools.jackson..",
    };

    private static final String[] PERSISTENCE_FRAMEWORKS = {
        "com.baomidou.mybatisplus..",
        "org.apache.ibatis..",
    };

    private static final String[] WEB_FRAMEWORKS = {
        "org.springframework.web..",
        "jakarta.servlet..",
        "javax.servlet..",
    };

    @ArchTest
    static final ArchRule DOMAIN_STAYS_FRAMEWORK_FREE = noClasses()
        .that().resideInAPackage("..domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            concat(
                concat(EXTERNAL_FRAMEWORKS, PERSISTENCE_FRAMEWORKS),
                concat(SPRING_STEREOTYPES, JACKSON_FRAMEWORKS)
            )
        );

    @ArchTest
    static final ArchRule API_STAYS_PERSISTENCE_FREE = noClasses()
        .that().resideInAPackage("..api..")
        .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE_FRAMEWORKS);

    @ArchTest
    static final ArchRule ASSETS_APPLICATION_STAYS_AWS_FREE = noClasses()
        .that().resideInAPackage("com.prelude.assets..")
        .and().resideOutsideOfPackages("..infrastructure..")
        .should().dependOnClassesThat().resideInAnyPackage("software.amazon.awssdk..");

    @ArchTest
    static final ArchRule APPLICATION_STAYS_PERSISTENCE_FREE = noClasses()
        .that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE_FRAMEWORKS);

    /**
     * Package rules miss module-root beans, so service and component stereotypes apply the
     * same persistence ban to every use case outside infrastructure and web adapters.
     */
    @ArchTest
    static final ArchRule SERVICE_BEANS_STAY_PERSISTENCE_FREE = noClasses()
        .that().areAnnotatedWith("org.springframework.stereotype.Service")
        .or().areAnnotatedWith("org.springframework.stereotype.Component")
        .and().resideOutsideOfPackages("..infrastructure..", "..persistence..", "..web..", "..api..")
        .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE_FRAMEWORKS);

    @ArchTest
    static final ArchRule API_STAYS_WEB_FREE = noClasses()
        .that().resideInAPackage("..api..")
        .should().dependOnClassesThat().resideInAnyPackage(WEB_FRAMEWORKS);

    /**
     * Use cases stay transport-neutral: they cannot name multipart uploads, HTTP sessions,
     * SSE emitters, or WebSocket transport types.
     */
    @ArchTest
    static final ArchRule APPLICATION_STAYS_TRANSPORT_FREE = noClasses()
        .that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework.web.multipart..",
            "jakarta.servlet.http..",
            "javax.servlet.http..",
            "org.springframework.web.socket..",
            "org.springframework.web.servlet.mvc.method.annotation.SseEmitter"
        );

    @ArchTest
    static final ArchRule ROOT_STAYS_MODULE_FREE = noClasses()
        .that().resideInAPackage("com.prelude")
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.prelude.identity..",
            "com.prelude.llm..",
            "com.prelude.assets..",
            "com.prelude.documents..",
            "com.prelude.jobs..",
            "com.prelude.resume..",
            "com.prelude.position..",
            "com.prelude.interview..",
            "com.prelude.voice..",
            "com.prelude.artifact..",
            "com.prelude.activity..",
            "com.prelude.context..",
            "com.prelude.agent..",
            "com.prelude.settings..",
            "com.prelude.telemetry..",
            "com.prelude.tools.."
        );

    private static String[] concat(String[] first, String[] second) {
        String[] merged = new String[first.length + second.length];
        System.arraycopy(first, 0, merged, 0, first.length);
        System.arraycopy(second, 0, merged, first.length, second.length);
        return merged;
    }
}
