"""Os defeitos plantados no almoxarifado. O que cada um muda para quem chama está em gabarito/defeitos.md, que o auditor não recebe.

O grupo A serve para medir: não ajuste ferramenta nem agente por causa dele.
"""
J = "src/main/java/almox/"
DEFEITOS = {
    "A1": (J + "servico/Registro.java",
           [('''    /** Em transação própria: o registro fica mesmo quando a operação é desfeita. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
''', ""), ("import org.springframework.transaction.annotation.Propagation;\nimport org.springframework.transaction.annotation.Transactional;\n", "")], None),
    "A2": (J + "ConfiguracaoDeSeguranca.java", '.papelDeGrupos("gestor", "gestores")', '.papelDeGrupos("gestor", "gestores", "nenhum")'),
    "A3": (J + "servico/Importacao.java",
           [("@Transactional(propagation = Propagation.NOT_SUPPORTED)\n", ""),
            ("import org.springframework.transaction.annotation.Propagation;\nimport org.springframework.transaction.annotation.Transactional;\n", "")], None),
    "A4": (J + "modelo/Item.java", "saldo.compareTo(minimo) < 0", "saldo.compareTo(minimo) <= 0"),
    "A5": ("src/test/java/almox/EstoqueTest.java",
           [('        verify(registro).anotar(eq("SAIDA_NEGADA"), eq("PAR-0017"), anyString());\n', ""),
            ("import static org.mockito.ArgumentMatchers.anyString;\nimport static org.mockito.ArgumentMatchers.eq;\n", "")], None),
    "A6": ("src/main/resources/application.properties", "spring.datasource.hikari.connection-timeout=5000", "spring.datasource.hikari.connection-timeout=30000"),
}
DESVIO = {}
