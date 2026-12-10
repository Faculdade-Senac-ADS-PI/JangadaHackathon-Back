package br.com.caderneta;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Guarda a arquitetura dos módulos em Clean Architecture (lancamentos, relatorios e assistente):
 * se alguém fizer uma camada depender de outra que não deveria, o build quebra, mesmo que o código
 * compile e os testes passem.
 *
 * <pre>
 *   web ──► aplicacao ──► dominio          infraestrutura ──► aplicacao ──► dominio
 *   (as setas mostram quem pode depender de quem; nunca o contrário)
 * </pre>
 *
 * Entre os módulos limpos só valem dependências para a "base": relatorios e assistente podem usar o
 * domínio e a aplicação de lancamentos (que é onde mora o caderno); nunca a infraestrutura nem a web.
 */
@AnalyzeClasses(packages = "br.com.caderneta", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    private static final String[] FRAMEWORKS = {
            "org.springframework..", "jakarta..", "com.fasterxml..", "tools.jackson.."};

    /** Módulos que não fazem parte do núcleo limpo: domínio e aplicação não podem conhecê-los. */
    private static final String[] OUTROS_MODULOS = {
            "br.com.caderneta.core..", "br.com.caderneta.lojas..", "br.com.caderneta.clientes..",
            "br.com.caderneta.demo..", "br.com.caderneta.produtos.."};

    @ArchTest
    static final ArchRule dominioNaoConheceFrameworkNemOutrasCamadas = noClasses()
            .that().resideInAnyPackage("..lancamentos.dominio..", "..relatorios.dominio..", "..assistente.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
            .orShould().dependOnClassesThat().resideInAnyPackage(
                    "..lancamentos.aplicacao..", "..lancamentos.infraestrutura..", "..lancamentos.web..",
                    "..relatorios.aplicacao..", "..relatorios.infraestrutura..", "..relatorios.web..",
                    "..assistente.aplicacao..", "..assistente.infraestrutura..", "..assistente.web..")
            .orShould().dependOnClassesThat().resideInAnyPackage(OUTROS_MODULOS)
            .because("o domínio é Java puro: só regras de negócio, sem banco, HTTP ou framework");

    @ArchTest
    static final ArchRule aplicacaoNaoConheceFrameworkNemInfraNemWeb = noClasses()
            .that().resideInAnyPackage("..lancamentos.aplicacao..", "..relatorios.aplicacao..",
                    "..assistente.aplicacao..")
            .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
            .orShould().dependOnClassesThat().resideInAnyPackage(
                    "..lancamentos.infraestrutura..", "..lancamentos.web..",
                    "..relatorios.infraestrutura..", "..relatorios.web..",
                    "..assistente.infraestrutura..", "..assistente.web..")
            .orShould().dependOnClassesThat().resideInAnyPackage(OUTROS_MODULOS)
            .because("os casos de uso falam com o mundo externo só por interfaces (portas)");

    @ArchTest
    static final ArchRule webNaoConheceAInfraestrutura = noClasses()
            .that().resideInAnyPackage("..lancamentos.web..", "..relatorios.web..", "..assistente.web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..lancamentos.infraestrutura..", "..relatorios.infraestrutura..", "..assistente.infraestrutura..")
            .because("a web chama os casos de uso; quem implementa as portas é detalhe escondido");

    @ArchTest
    static final ArchRule infraestruturaNaoConheceAWeb = noClasses()
            .that().resideInAnyPackage("..lancamentos.infraestrutura..", "..relatorios.infraestrutura..",
                    "..assistente.infraestrutura..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..lancamentos.web..", "..relatorios.web..", "..assistente.web..")
            .because("a persistência não pode depender de como os dados são exibidos");

    @ArchTest
    static final ArchRule ninguemUsaInfraestruturaOuWebDeOutroModulo = noClasses()
            .that().resideOutsideOfPackages("..lancamentos..")
            .should().dependOnClassesThat().resideInAnyPackage("..lancamentos.infraestrutura..", "..lancamentos.web..")
            .because("os outros módulos só enxergam o que o módulo de lançamentos expõe na camada de aplicação");

    @ArchTest
    static final ArchRule modulosSimplesSoUsamAAplicacaoDosLancamentos = noClasses()
            .that().resideInAnyPackage("..clientes..", "..lojas..", "..demo..", "..core..", "..produtos..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..lancamentos.dominio..", "..relatorios.dominio..", "..assistente.dominio..",
                    "..relatorios.infraestrutura..", "..assistente.infraestrutura..",
                    "..relatorios.web..", "..assistente.web..")
            .because("clientes, lojas, produtos e demo falam com os módulos limpos só pelos casos de uso (aplicação)");
}
