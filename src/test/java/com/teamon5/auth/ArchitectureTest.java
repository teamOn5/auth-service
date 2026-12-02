package com.teamon5.auth;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.teamon5.auth");

    @Test
    void 도메인은_JPA_웹_Redis를_모른다() {
        noClasses().that().resideInAPackage("com.teamon5.auth.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..",
                        "org.springframework.web..",
                        "org.springframework.data..",
                        "redis.clients.."
                )
                .check(classes);
    }

    @Test
    void 애플리케이션은_저장소_구현을_모른다() {
        noClasses().that().resideInAPackage("com.teamon5.auth.application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..",
                        "com.teamon5.auth.adaptor.."
                )
                .check(classes);
    }

    @Test
    void 컨트롤러는_저장소를_직접_호출하지_않는다() {
        noClasses().that().resideInAPackage("com.teamon5.auth.adaptor.in..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.teamon5.auth.adaptor.out..",
                        "org.springframework.data.."
                )
                .check(classes);
    }

    @Test
    void 계정_포트_어댑터는_계정_데이터베이스를_조인하지_않는다() {
        noClasses().that().resideInAPackage("com.teamon5.auth.adaptor.out.account..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..",
                        "org.springframework.data.."
                )
                .check(classes);
    }
}
