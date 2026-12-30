package xyz.byqy.vane.bootstrap;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * 架构分层门禁（docs/01 §4.3、ADR-034）：防止门户与公共层绕过应用服务直连业务仓储。
 */
class ArchitectureRulesTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("xyz.byqy.vane");

    @Test
    void commonDoesNotDependOnBusinessModules() {
        noClasses()
                .that().resideInAPackage("..vane.common..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..vane.iam..", "..vane.system..", "..vane.content..",
                        "..vane.file..", "..vane.audit..", "..vane.api..", "..vane.portal..")
                .check(CLASSES);
    }

    @Test
    void portalDoesNotDependOnDomainRepositories() {
        noClasses()
                .that().resideInAPackage("..vane.portal..")
                .should().dependOnClassesThat()
                .haveNameMatching(".*\\.domain\\..*Repository")
                .check(CLASSES);
    }
}
