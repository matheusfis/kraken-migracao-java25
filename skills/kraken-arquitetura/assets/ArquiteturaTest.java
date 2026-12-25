package exemplo;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Impede que a organizacao do codigo se perca. TROCAR "exemplo" pelo pacote principal do servico. */
@AnalyzeClasses(packages = "exemplo", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule cada_camada_so_conhece_a_de_dentro = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("api").definedBy("..api..")
            .layer("aplicacao").definedBy("..aplicacao..")
            .layer("dominio").definedBy("..dominio..")
            .layer("infra").definedBy("..infra..")
            .whereLayer("api").mayNotBeAccessedByAnyLayer()
            .whereLayer("infra").mayNotBeAccessedByAnyLayer()
            .whereLayer("aplicacao").mayOnlyBeAccessedByLayers("api", "infra");

    @ArchTest
    static final ArchRule regra_de_negocio_nao_conhece_framework = noClasses()
            .that().resideInAPackage("..dominio..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "tools.jackson..", "com.fasterxml.jackson..")
            .because("o dominio precisa rodar em um teste sem subir nada")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule ninguem_volta_ao_javax_do_servidor = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "javax.ws.rs..", "javax.ejb..", "javax.inject..", "javax.persistence..", "javax.servlet..");
}
