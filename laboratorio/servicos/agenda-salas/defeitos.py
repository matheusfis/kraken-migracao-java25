"""Os defeitos plantados na agenda de salas. O que cada um muda para quem chama está em gabarito/defeitos.md, que o auditor não recebe.

As ferramentas e os agentes foram ajustados olhando o grupo P. O grupo H serve para medir: não ajuste nada por causa dele.
"""
J = "src/main/java/agenda/"
DEFEITOS = {
    "P1": (J + "servico/ReservaService.java",
           '''        boolean acimaDoLimite = !"INTERNO".equals(canal) && preco.total().doubleValue() > LIMITE_SEM_ANALISE;
        reserva.setSituacao(feriado != null || acimaDoLimite ? SituacaoReserva.EM_ANALISE : SituacaoReserva.CONFIRMADA);''',
           '''        boolean precisaDeAnalise = feriado != null || preco.total().doubleValue() > LIMITE_SEM_ANALISE;
        reserva.setSituacao(precisaDeAnalise && !"INTERNO".equals(canal) ? SituacaoReserva.EM_ANALISE : SituacaoReserva.CONFIRMADA);'''),
    "P2": (J + "servico/FeriadosCliente.java", "c.setReadTimeout(5000);", "c.setReadTimeout(60_000);"),
    "P3": (J + "servico/Comprovante.java",
           [('private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");', 'private static final SimpleDateFormat DIA = new SimpleDateFormat("dd/MM/yyyy");'),
            ("DIA.format(reserva.getInicio().toInstant().atZone(ZoneId.systemDefault()))", "DIA.format(reserva.getInicio())"),
            ("import java.time.ZoneId;\n", ""), ("import java.time.format.DateTimeFormatter;\n", "import java.text.SimpleDateFormat;\n")], None),
    "P4": ("src/test/java/agenda/servico/CalculadoraDePrecoTest.java",
           [('assertEquals(new BigDecimal("2232.72"), c.total());', "assertTrue(c.total().signum() > 0);"),
            ("import static org.junit.jupiter.api.Assertions.assertEquals;", "import static org.junit.jupiter.api.Assertions.assertEquals;\nimport static org.junit.jupiter.api.Assertions.assertTrue;")], None),
    "P5": (J + "servico/ReservaService.java", '"Reserva " + codigo + " não encontrada"', '"Reserva não encontrada"'),
    "P6": (J + "compatibilidade/Pedido.java", "return texto == null ? List.of(Tipo.QUALQUER)", "return texto == null || texto.isBlank() ? List.of(Tipo.QUALQUER)"),
    "H1": (J + "servico/ReservaService.java", "if (horas < antecedenciaHoras) {", "if (horas <= antecedenciaHoras) {"),
    "H2": (J + "servico/FeriadosCliente.java",
           [("""        } catch (Exception e) {
            LOG.warn("Servico de feriados fora do ar: " + e.getMessage());
            return null;
        } finally {""", """        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {"""),
            ("    private static final Logger LOG = LoggerFactory.getLogger(FeriadosCliente.class);\n\n", ""), ("import org.slf4j.Logger;\nimport org.slf4j.LoggerFactory;\n", ""),
            ("import java.io.InputStreamReader;\n", "import java.io.IOException;\nimport java.io.InputStreamReader;\nimport java.io.UncheckedIOException;\n")], None),
    "H3": (J + "servico/FeriadosCliente.java", """            c.setRequestProperty("X-Rastreio", rastreio);\n""", ""),
    "H4": (J + "servico/ReservaService.java",
           [("    private final int antecedenciaHoras;\n", "    private final int antecedenciaHoras;\n    private String canal;\n"),
            ("""        LOG.info("Nova reserva canal=" + canal""", """        this.canal = canal;\n        LOG.info("Nova reserva canal=" + canal"""),
            ("conferirLugares(pedido, sala, canal, avisos);", "conferirLugares(pedido, sala, avisos);"),
            ("private static void conferirLugares(PedidoReserva pedido, Sala sala, String canal, List<String> avisos)", "private void conferirLugares(PedidoReserva pedido, Sala sala, List<String> avisos)"),
            ("""boolean acimaDoLimite = !"INTERNO".equals(canal)""", """boolean acimaDoLimite = !"INTERNO".equals(this.canal)""")], None),
    "H5": (J + "AgendaDeSalas.java",
           [("""        // O jvm.options do servidor fixava o fuso e o idioma. Data e moeda da resposta dependem deles.
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
        Locale.setDefault(Locale.of("pt", "BR"));
""", ""), ("import java.util.Locale;\nimport java.util.TimeZone;\n", "")], None),
    "H6": (J + "repositorio/Reservas.java",
           [("private final AtomicInteger proximo = new AtomicInteger(1000);", "private int proximo = 1000;"), ("proximo.incrementAndGet()", "++proximo"),
            ("import java.util.concurrent.atomic.AtomicInteger;\n", "")], None),
}
DESVIO = {"P5": ("| DESVIO-90 | ROTA-002-*, ROTA-003-*, ROTA-004-* | `$.mensagem` | `(qualquer)` | `Reserva não encontrada` "
          "| A mensagem repetia o código digitado | Time de Salas | 26/12/2026 |\n")}
