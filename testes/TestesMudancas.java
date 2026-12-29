import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Testa o Mudancas.java: o que é só tecnologia não vira ponto, e cada tipo de mudança de regra vira.
 * Uso, na raiz deste repositório: java testes/TestesMudancas.java
 */
public class TestesMudancas {

    static final List<String> FALHAS = new ArrayList<>();
    static int certos;
    static Path raiz;
    static Path kraken = Path.of("").toAbsolutePath();

    record Saida(int codigo, String texto) { }

    public static void main(String[] args) throws Exception {
        raiz = Files.createTempDirectory("kraken-mudancas");
        try {
            if (args.length > 0) {
                for (String g : args) {
                    TestesMudancas.class.getDeclaredMethod(g).invoke(null);
                }
                FALHAS.forEach(f -> System.out.println("FALHOU " + f));
                System.out.println(certos + " certos, " + FALHAS.size() + " falhas.");
                return;
            }
            soTecnologia();
            regra();
            concorrencia();
            camada();
            transacao();
            pecas();
            testesETempo();
            entradas();
            mesmoNome();
            classeAnonima();
            explicacoes();
            doServidor();
            webXml();
            json();
            copias();
        } finally {
            try (Stream<Path> s = Files.walk(raiz)) {
                s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        FALHAS.forEach(f -> System.out.println("FALHOU " + f));
        System.out.println(certos + " certos, " + FALHAS.size() + " falhas.");
        System.exit(FALHAS.isEmpty() ? 0 : 1);
    }

    static void certo(String nome, boolean ok, Object detalhe) {
        if (ok) {
            certos++;
        } else {
            String d = String.valueOf(detalhe);
            FALHAS.add(nome + "\n    " + (d.length() > 1500 ? d.substring(0, 1500) + "..." : d));
        }
    }

    static Saida rodar(Path dir, String... comando) throws Exception {
        ProcessBuilder b = new ProcessBuilder(comando).directory(dir.toFile()).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        b.environment().remove("_JAVA_OPTIONS");
        Process p = b.start();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        p.getInputStream().transferTo(o);
        return new Saida(p.waitFor(), o.toString(StandardCharsets.UTF_8));
    }

    static Saida mudancas(Path p, String... mais) throws Exception {
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                kraken.resolve("skills/kraken-comparacao/scripts/Mudancas.java").toString()));
        c.addAll(List.of(mais));
        return rodar(p, c.toArray(String[]::new));
    }

    static void java(Path p, String classe, String corpo) throws IOException {
        Path f = p.resolve((classe.endsWith("Test") ? "src/test" : "src/main") + "/java/ex/" + classe + ".java");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "package ex;\n" + corpo + "\n");
    }

    /** Um repositório com o código antigo em src, a tag antes-do-java25 e a pasta src vazia para o novo. */
    static Path antigo(String nome, String... classes) throws Exception {
        Path p = raiz.resolve(nome);
        Files.createDirectories(p);
        for (int i = 0; i < classes.length; i += 2) {
            java(p, classes[i], classes[i + 1]);
        }
        return guardar(p);
    }

    static Path guardar(Path p) throws Exception {
        for (String[] c : new String[][] {{"init", "-q"}, {"add", "-A"}, {"-c", "user.name=t", "-c", "user.email=t@t", "commit", "-q", "-m", "antigo"}, {"tag", "antes-do-java25"}}) {
            List<String> g = new ArrayList<>(List.of("git"));
            g.addAll(List.of(c));
            Saida s = rodar(p, g.toArray(String[]::new));
            if (s.codigo != 0) {
                throw new IllegalStateException(s.texto);
            }
        }
        try (Stream<Path> s = Files.walk(p.resolve("src"))) {
            s.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
        }
        return p;
    }

    static final String CONTA = "public class Conta {\n"
            + "  private static final double TETO = 3000;\n"
            + "  public String situacao(Pedido p, String canal, double total) {\n"
            + "    if (total > TETO && !\"INTERNO\".equals(canal)) { return \"EM_ANALISE\"; }\n"
            + "    return p.getValor() == null ? \"SEM_VALOR\" : \"CONFIRMADA\";\n  }\n"
            + "  public java.math.BigDecimal desconto(java.math.BigDecimal v) { return v.multiply(new java.math.BigDecimal(\"0.93\")).setScale(2, java.math.RoundingMode.HALF_EVEN); }\n"
            + "}";
    static final String PEDIDO = "import javax.validation.constraints.*;\npublic class Pedido { @NotNull @Size(max = 30) private String nome; private Integer valor;\n"
            + "  public Integer getValor() { return valor; } }";
    static final String RECURSO = "import javax.ws.rs.*;\nimport javax.ws.rs.core.*;\nimport javax.inject.Inject;\n@Path(\"/pedidos\") public class PedidoResource {\n  @Inject Conta conta;\n"
            + "  @GET @Path(\"/{id}\") public Response um(@PathParam(\"id\") String id, @QueryParam(\"canal\") @DefaultValue(\"WEB\") String canal) {\n"
            + "    Pedido p = conta.achar(id);\n    if (p == null) { throw new Falha(404, \"NAO_ACHEI\", \"Pedido \" + id + \" não encontrado\"); }\n"
            + "    if (id.length() > 12) { throw new Falha(400, \"ID_LONGO\", \"x\"); }\n    return Response.status(Response.Status.OK).entity(p).build();\n  }\n}";

    static void soTecnologia() throws Exception {
        Path p = antigo("tecnologia", "Conta", CONTA, "Pedido", PEDIDO, "PedidoResource", RECURSO);
        java(p, "Conta", "import org.springframework.stereotype.Service;\n@Service " + CONTA
                .replace("private static final double TETO = 3000;", "")
                .replace("total > TETO", "total > Limites.TETO_SEM_ANALISE").replace("Pedido p,", "Pedido pedido,").replace("p.getValor()", "pedido.getValor()"));
        java(p, "Limites", "public class Limites { static final double TETO_SEM_ANALISE = 3000; }");
        java(p, "Pedido", PEDIDO.replace("javax.", "jakarta."));
        java(p, "PedidoController", "import org.springframework.web.bind.annotation.*;\nimport org.springframework.http.*;\n@RestController @RequestMapping(\"/api\") public class PedidoController {\n"
                + "  private final Conta conta;\n  PedidoController(Conta conta) { this.conta = conta; }\n"
                + "  @GetMapping(\"/pedidos/{id}\") public ResponseEntity<Pedido> um(@PathVariable(\"id\") String id, @RequestParam(name = \"canal\", defaultValue = \"WEB\") String canal) {\n"
                + "    Pedido pedido = conta.achar(id);\n    if (pedido == null) { throw new Falha(404, \"NAO_ACHEI\", \"Pedido \" + id + \" não encontrado\"); }\n"
                + "    if (id.length() > 12) { throw new Falha(400, \"ID_LONGO\", \"x\"); }\n    return ResponseEntity.status(HttpStatus.OK).body(pedido);\n  }\n}");
        Saida s = mudancas(p);
        certo("trocar só a tecnologia, nome de variável e lugar da constante não dá ponto", s.codigo == 0 && s.texto.contains("NENHUM PONTO PARA EXPLICAR"), s.texto);
        certo("conta os métodos iguais", s.texto.contains("Métodos com regra: 2 iguais, 0 mudaram, 0 sem par"), s.texto);
        String controle = Files.readString(p.resolve("src/main/java/ex/PedidoController.java"));
        java(p, "PedidoController", controle.replace("package ex;\n", "").replace("if (pedido == null) { throw new Falha(404, \"NAO_ACHEI\", \"Pedido \" + id + \" não encontrado\"); }",
                "if (pedido != null) { conta.anotar(); } else { throw new Falha(404, \"NAO_ACHEI\", \"Pedido \" + id + \" não encontrado\"); }"));
        s = mudancas(p);
        certo("condição negada vai para uma lista só", s.texto.contains("1 PONTO PARA EXPLICAR") && s.texto.contains("CONDIÇÕES ESCRITAS AO CONTRÁRIO: 1") && !s.texto.contains("CONDIÇÃO QUE SUMIU"), s.texto);
        java(p, "PedidoController", controle.replace("package ex;\n", "").replace("if (id.length() > 12) { throw new Falha(400, \"ID_LONGO\", \"x\"); }\n", "")
                .replace("    Pedido pedido = conta", "    if (id.length() > 12) { throw new Falha(400, \"ID_LONGO\", \"x\"); }\n    Pedido pedido = conta"));
        s = mudancas(p);
        certo("trocar a ordem dos erros é ponto", s.texto.contains("ORDEM DOS ERROS MUDOU: PedidoResource.um e PedidoController.um") && s.texto.contains("1 PONTO"), s.texto);
    }

    static void regra() throws Exception {
        Path p = antigo("regra", "Conta", CONTA, "Pedido", PEDIDO, "PedidoResource", RECURSO);
        java(p, "Conta", "import org.springframework.stereotype.Service;\n@Service " + CONTA.replace("total > TETO && !", "total >= TETO || !").replace("HALF_EVEN", "HALF_UP"));
        java(p, "Pedido", PEDIDO.replace("javax.", "jakarta.").replace("max = 30", "max = 40").replace("private Integer valor", "@NotNull private Integer valor"));
        java(p, "PedidoController", "import org.springframework.web.bind.annotation.*;\nimport org.springframework.http.*;\n@RestController public class PedidoController {\n"
                + "  private final Conta conta;\n  PedidoController(Conta conta) { this.conta = conta; }\n"
                + "  @GetMapping(\"/api/pedidos/{id}\") public ResponseEntity<Pedido> um(@PathVariable(\"id\") String id, @RequestParam(name = \"via\", defaultValue = \"APP\") String via) {\n"
                + "    Pedido pedido = conta.achar(id);\n    if (pedido == null) { throw new Falha(409, \"NAO_ACHEI\", \"Pedido não encontrado\"); }\n"
                + "    if (id.length() > 15) { throw new Falha(400, \"ID_LONGO\", \"x\"); }\n    if (via.isEmpty()) { throw new Falha(400, \"SEM_VIA\", \"y\"); }\n    return ResponseEntity.ok(pedido);\n  }\n}");
        Saida s = mudancas(p, "--antes", "antes-do-java25");
        certo("sai com 1 quando há ponto", s.codigo == 1, s.texto);
        for (String x : List.of("MÉTODO MUDOU: Conta.situacao", "MÉTODO MUDOU: Conta.desconto", "antes: `if (total > TETO && !\"INTERNO\".equals(canal)) {`", "PARÂMETRO QUE SUMIU: `canal`",
                "ERRO QUE SUMIU: `throw new Falha(404, \"NAO_ACHEI\", ...)`", "`throw new Falha(409, \"NAO_ACHEI\", \"Pedido não encontrado\")`", "CONDIÇÃO QUE SUMIU: `id.length() > 12`",
                "parecido agora: `id.length() > 15`", "`\" não encontrado\"`", "`\"WEB\"`", "CONSTANTE QUE SUMIU: `RoundingMode.HALF_EVEN`", "VALIDAÇÃO QUE SUMIU: `Pedido.nome @Size(max = 30)`",
                "VALIDAÇÃO NOVA: `Pedido.valor @NotNull", "CONDIÇÃO NOVA: `via.isEmpty()`", "ERRO NOVO: `throw new Falha(400, \"SEM_VIA\", \"y\")`")) {
            certo("aponta " + x, s.texto.contains(x) || x.startsWith("CONSTANTE") && s.texto.contains("RoundingMode.HALF_EVEN"), s.texto);
        }
    }

    static void concorrencia() throws Exception {
        Path p = antigo("concorrencia", "Data", "@javax.enterprise.context.RequestScoped public class Data { static final java.text.SimpleDateFormat DIA = new java.text.SimpleDateFormat(\"dd\");\n"
                + "  private String canal; private java.util.List<String> avisos = new java.util.ArrayList<>();\n"
                + "  String um(java.util.Date d, String c) { canal = c; avisos.add(c); synchronized (DIA) { return DIA.format(d) + canal; } } }",
                "Cache", "@javax.enterprise.context.ApplicationScoped public class Cache { private java.util.Map<String, String> m = new java.util.HashMap<>(); void por(String a) { m.put(a, a); m.put(\"x\", a); } }");
        String novo = "@org.springframework.stereotype.Component public class Data { static final java.text.SimpleDateFormat DIA = new java.text.SimpleDateFormat(\"dd\");\n"
                + "  private String canal; private java.util.List<String> avisos = new java.util.ArrayList<>();\n"
                + "  String um(java.util.Date d, String c) { canal = c; avisos.add(c); return DIA.format(d) + canal; } }";
        java(p, "Data", novo);
        java(p, "Cache", "@org.springframework.stereotype.Component public class Cache { private java.util.Map<String, String> m = new java.util.HashMap<>(); void por(String a) { m.put(a, a); m.put(\"x\", a); } }");
        Saida s = mudancas(p);
        certo("campo por chamada que virou de todos", s.texto.contains("CAMPO DIVIDIDO entre chamadas: Data.canal, trocado em src/main/java/ex/Data.java:4"), s.texto);
        certo("lista por chamada que virou de todos", s.texto.contains("CAMPO DIVIDIDO entre chamadas: Data.avisos"), s.texto);
        certo("objeto que não se divide", s.texto.contains("OBJETO QUE NÃO SE DIVIDE entre chamadas: SimpleDateFormat DIA"), s.texto);
        java(p, "Data", novo.replace("private java.util.List", "private final java.util.List"));
        certo("lista fixa por chamada que virou de todos", mudancas(p).texto.contains("COLEÇÃO DIVIDIDA entre chamadas: ArrayList avisos de Data"), "");
        certo("trava que sumiu", s.texto.contains("TRAVA QUE SUMIU: `synchronized (DIA)`"), s.texto);
        certo("o que já era dividido no antigo não vira ponto", !s.texto.contains("Cache"), s.texto);
        java(p, "Data", novo.replace("Component public", "Component @org.springframework.web.context.annotation.RequestScope public").replace("return DIA.format(d) + canal;", "synchronized (DIA) { return DIA.format(d) + canal; }"));
        s = mudancas(p);
        certo("com uma instância por chamada e a trava no lugar, nada a explicar", s.codigo == 0, s.texto);
        java(p, "Data", novo.replace("private String canal; private java.util.List<String> avisos = new java.util.ArrayList<>();", "").replace("canal = c; avisos.add(c); return DIA.format(d) + canal;",
                "String canal = c; java.util.List<String> avisos = new java.util.ArrayList<>(); avisos.add(c); synchronized (DIA) { return DIA.format(d) + canal; }"));
        s = mudancas(p);
        certo("variável do método não é campo dividido", !s.texto.contains("DIVIDID") && !s.texto.contains("NÃO SE DIVIDE"), s.texto);
    }

    static void camada() throws Exception {
        Path p = antigo("camada", "R", "import javax.ws.rs.*;\n@Path(\"/r\") public class R { @POST public String um(@FormParam(\"nome\") String nome) { return nome + nome; } }",
                "Rastreio", "@javax.ws.rs.ext.Provider public class Rastreio implements javax.ws.rs.container.ContainerResponseFilter { public void filter(Object a, Object b) { x.add(\"X-R\", 1); } }");
        Path copia = p.resolve("src/main/java/ex/compatibilidade");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Path original = kraken.resolve("skills/kraken-rotas-mvc/assets/compatibilidade");
        Saida c = rodar(p, java, kraken.resolve("skills/kraken-rotas-mvc/scripts/Camada.java").toString(), "copiar", original.toString(), "ex.compatibilidade");
        certo("copia a camada", c.codigo == 0 && !c.texto.contains("LOG:"), c.texto);
        logDaCamada(p, java, original);
        java(p, "RController", "import org.springframework.web.bind.annotation.*;\nimport ex.compatibilidade.ContratoLegado;\n@RestController @ContratoLegado(\"/api\") public class RController { @PostMapping(\"/api/r\") public String um(@ex.compatibilidade.Formulario(\"nome\") String nome) { return nome + nome; } }");
        java(p, "Rastreio", "@org.springframework.stereotype.Component public class Rastreio extends ex.compatibilidade.FiltroDeResposta { void responder(Object r) { r.setHeader(\"X-R\", \"1\"); } }");
        Path modelo = kraken.resolve("skills/kraken-base-spring/assets/application.properties");
        Path props = p.resolve("src/main/resources/application.properties");
        Files.createDirectories(props.getParent());
        Files.writeString(props, Files.readString(modelo).replace("server.request.header.forwarded.strategy=none\n", ""));
        Saida s = mudancas(p);
        certo("propriedade do modelo que falta", s.texto.contains("PROPRIEDADES DO MODELO QUE FALTAM no application.properties: 1") && s.texto.contains("`server.request.header.forwarded.strategy=none`: Com none, o Spring Boot"), s.texto);
        Files.writeString(props, Files.readString(modelo));
        s = mudancas(p);
        certo("camada igual não vira ponto e fica fora da conta", s.codigo == 0 && s.texto.contains("fora a camada de compatibilidade"), s.texto);
        java(p, "RController", "import org.springframework.web.bind.annotation.*;\n@RestController public class RController { @PostMapping(\"/api/r\") public String um(@RequestParam(\"nome\") String nome) { return nome + nome; } }");
        java(p, "Rastreio", "@org.springframework.stereotype.Component public class Rastreio extends org.springframework.web.filter.OncePerRequestFilter { void responder(Object r) { r.setHeader(\"X-R\", \"1\"); } }");
        Path pedido = copia.resolve("Pedido.java");
        Files.writeString(pedido, Files.readString(pedido).replaceFirst("texto == null \\? ", "texto == null || texto.isBlank() ? "));
        Files.delete(copia.resolve("Etiquetas.java").toFile().exists() ? copia.resolve("Etiquetas.java") : copia.resolve("Tipo.java"));
        s = mudancas(p);
        certo("mostra a linha trocada na camada", s.texto.contains("CAMADA DE COMPATIBILIDADE ALTERADA: src/main/java/ex/compatibilidade/Pedido.java") && s.texto.contains("texto.isBlank()"), s.texto);
        certo("mostra o comando que copia a camada de novo", s.texto.contains("scripts/Camada.java\" copiar \"") && s.texto.contains("ex.compatibilidade src/main/java."), s.texto);
        certo("diz qual lado é a skill", s.texto.contains("- na skill: `") && s.texto.contains("- neste serviço: `"), s.texto);
        certo("mostra a classe que falta na camada", s.texto.contains("CAMADA DE COMPATIBILIDADE: falta "), s.texto);
        certo("controller sem a anotação", s.texto.contains("CONTROLLER SEM @ContratoLegado: RController"), s.texto);
        certo("formulário lido com @RequestParam", s.texto.contains("CAMPO DE FORMULÁRIO LIDO COM @RequestParam: `nome`"), s.texto);
        certo("filtro de resposta fora da camada", s.texto.contains("FILTRO DE RESPOSTA FORA DA CAMADA: Rastreio"), s.texto);
        s = mudancas(p, "--camada", p.toString());
        certo("sem a original, avisa e segue", s.texto.contains("AVISO: Não achei a camada original") && s.codigo == 1, s.texto);
    }

    /** O pacote da camada fica dentro do pacote do serviço, e herda o DEBUG dele. */
    static void logDaCamada(Path p, String java, Path original) throws Exception {
        Path recursos = Files.createDirectories(p.resolve("src/main/resources"));
        String[] conferir = {java, kraken.resolve("skills/kraken-rotas-mvc/scripts/Camada.java").toString(), "conferir", original.toString(), "ex.compatibilidade"};
        Saida c = rodar(p, conferir);
        certo("camada igual e log quieto", c.codigo == 0 && c.texto.contains("CAMADA IGUAL") && !c.texto.contains("LOG:"), c.texto);
        String xml = "<configuration><!-- <logger name=\"ex.compatibilidade\" level=\"INFO\"/> --><logger name=\"exemplo\" level=\"TRACE\"/><logger level=\"debug\" name=\"ex\"/>%s</configuration>";
        Files.writeString(recursos.resolve("logback.xml"), xml.formatted(""));
        c = rodar(p, conferir);
        certo("DEBUG no pacote do serviço pega a camada", c.codigo == 1 && c.texto.contains("CAMADA IGUAL") && c.texto.contains("logback.xml dá nível DEBUG a ex,") && c.texto.contains("<logger name=\"ex.compatibilidade\" level=\"INFO\"/>"), c.texto);
        Files.writeString(recursos.resolve("logback.xml"), xml.formatted("<logger name=\"ex.compatibilidade\" level=\"INFO\"/>"));
        c = rodar(p, conferir);
        certo("com a linha para a camada, passa", c.codigo == 0 && !c.texto.contains("LOG:"), c.texto);
        Files.writeString(recursos.resolve("application.properties"), "logging.level.ex.compatibilidade=TRACE\n");
        c = rodar(p, conferir);
        certo("o application.properties vale mais que o logback.xml", c.codigo == 1 && c.texto.contains("Acrescente logging.level.ex.compatibilidade=INFO"), c.texto);
        Files.delete(recursos.resolve("application.properties"));
        Files.delete(recursos.resolve("logback.xml"));
    }

    static void transacao() throws Exception {
        String gravar = "public class Gravador { public void gravar(String a) { banco.incluir(a); banco.incluir(a + \"-2\"); } }";
        Path p = antigo("transacao", "Gravador", "import javax.ejb.*;\n@Stateless " + gravar);
        java(p, "Gravador", "@org.springframework.stereotype.Service " + gravar);
        Saida s = mudancas(p);
        certo("EJB que perdeu a transação", s.codigo == 1 && s.texto.contains("TRANSAÇÃO QUE SUMIU: Gravador"), s.texto);
        java(p, "Gravador", "@org.springframework.stereotype.Service @org.springframework.transaction.annotation.Transactional " + gravar);
        s = mudancas(p);
        certo("com @Transactional, nada a explicar", s.codigo == 0, s.texto);
    }

    /** O que as outras skills mandam copiar sai da lista quando está igual, e o jeito novo de escrever a mesma coisa também. */
    static void pecas() throws Exception {
        String anotar = "public void anotar(String a) { banco.incluir(a); banco.incluir(a + \"-3\"); }";
        Path p = antigo("pecas",
                "Gravador", "import javax.ejb.*;\n@Stateless public class Gravador { public void gravar(String a) { try { outro.anotar(a); } catch (EJBException e) { registro.erro(a + \"-2\"); } } }",
                "Registro", "import javax.ejb.*;\n@Stateless @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW) public class Registro { " + anotar + " }",
                "R", "@javax.ws.rs.Path(\"/r\") public class R { @javax.ws.rs.GET public Object um(java.util.List<Object> l) { if (l.get(0) instanceof String && l.size() < 7) { return Response.ok(l).header(\"Cache-Control\", \"no-store\").build(); } return null; } }",
                "Json", "public class Json { Object um() { return m.setPropertyNamingStrategy(PropertyNamingStrategy.SNAKE_CASE).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS); } }");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (String[] c : new String[][] {{"kraken-seguranca/assets/seguranca", "ex.seguranca"}, {"kraken-integracoes/assets/ejb", "ex.ejb"}}) {
            Saida s = rodar(p, java, kraken.resolve("skills/kraken-rotas-mvc/scripts/Camada.java").toString(), "copiar", kraken.resolve("skills").resolve(c[0]).toString(), c[1]);
            certo("copia " + c[0], s.codigo == 0, s.texto);
        }
        java(p, "Gravador", "@ex.ejb.EjbAntigo public class Gravador { public void gravar(String a) { try { outro.anotar(a); } catch (EjbException e) { registro.erro(a + \"-2\"); } } }");
        java(p, "Registro", "@Service @Transactional(propagation = Propagation.REQUIRES_NEW) public class Registro { " + anotar + " }");
        java(p, "RController", "@RestController public class RController { @GetMapping(\"/r\") public Object um(java.util.List<Object> l) { if (l.getFirst() instanceof String texto && l.size() < 7) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(l); } return null; } }");
        java(p, "Json", "public class Json { Object um() { return m.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS); } }");
        Saida s = mudancas(p);
        certo("peça igual fica fora da conta", s.texto.contains("com 4 classes, fora 8 copiadas de outras skills,") && !s.texto.contains("/seguranca/") && !s.texto.contains("/ejb/"), s.texto);
        certo("@EjbAntigo abre transação", !s.texto.contains("TRANSAÇÃO QUE SUMIU"), s.texto);
        certo("captura da exceção do EJB é a mesma", !s.texto.contains("TRATAMENTO DE ERRO"), s.texto);
        certo("transação própria com o nome do Spring", !s.texto.contains("REQUIRES_NEW"), s.texto);
        certo("getFirst e instanceof com nome são só jeito de escrever", !s.texto.contains("CONDIÇÃO"), s.texto);
        certo("cabeçalho pelo método pronto", !s.texto.contains("Cache-Control"), s.texto);
        certo("opções do Jackson com a classe nova", !s.texto.contains("CONSTANTE"), s.texto);

        Path regras = p.resolve("src/main/java/ex/seguranca/Regras.java");
        Files.writeString(regras, Files.readString(regras).replaceFirst("endereco\\.equals\\(caminho\\)", "endereco.equalsIgnoreCase(caminho)"));
        java(p, "Papeis", "public class Papeis { boolean um(int n) { return n > 41; } }");
        java(p, "Registro", "@Service @Transactional public class Registro { " + anotar + " }");
        s = mudancas(p);
        certo("peça alterada vira ponto, com a linha", s.texto.contains("PEÇA DA SKILL ALTERADA: src/main/java/ex/seguranca/Regras.java") && s.texto.contains("endereco.equalsIgnoreCase(caminho)"), s.texto);
        certo("classe do serviço com o nome de uma peça não é peça", s.texto.contains("n > 41") && !s.texto.contains("ALTERADA: src/main/java/ex/Papeis.java"), s.texto);
        certo("transação própria que sumiu", s.texto.contains("ANOTAÇÃO QUE SUMIU") && s.texto.contains("com REQUIRES_NEW"), s.texto);
        certo("transação própria que sumiu diz o que muda para quem chama", s.texto.contains("ficava no banco mesmo quando a chamada terminava em erro"), s.texto);
    }

    static void testesETempo() throws Exception {
        String cliente = "public class Cliente { void um(java.net.HttpURLConnection c) { c.setConnectTimeout(2000); c.setReadTimeout(5 * 1000); c.connect(); } }";
        String teste = "import org.junit.Test;\npublic class ContaTest {\n  @Test public void soma() { assertEquals(new BigDecimal(\"2232.72\"), x.total()); assertTrue(x.ok()); }\n"
                + "  @Test(expected = IllegalStateException.class) public void falha() { x.falhar(); }\n  @Test public void outro() { assertEquals(7, x.n()); }\n}";
        Path p = antigo("testes", "Cliente", cliente, "ContaTest", teste);
        String novo = teste.replace("org.junit.Test", "org.junit.jupiter.api.Test").replace("@Test(expected = IllegalStateException.class) public void falha() { x.falhar(); }",
                "@Test void falha() { assertThrows(IllegalStateException.class, () -> x.falhar()); }");
        java(p, "Cliente", cliente.replace("c.setConnectTimeout(2000); c.setReadTimeout(5 * 1000);", "c.connectTimeout(java.time.Duration.ofSeconds(2)); c.readTimeout(java.time.Duration.ofMillis(5000));"));
        java(p, "ContaTest", novo);
        Saida s = mudancas(p);
        certo("mesmo tempo limite, escrito de outro jeito", !s.texto.contains("TEMPO LIMITE"), s.texto);
        certo("teste levado para o JUnit 6 não é enfraquecido", !s.texto.contains("TESTE"), s.texto);
        java(p, "ContaTest", teste);
        Files.writeString(p.resolve("pom.xml"), "<project/>");
        certo("teste que ficou no JUnit 4 não roda", mudancas(p).texto.contains("TESTE QUE NÃO RODA: 3 testes do JUnit 4, como ContaTest.soma"), mudancas(p).texto);
        Files.writeString(p.resolve("pom.xml"), "<project><artifactId>junit-vintage-engine</artifactId></project>");
        certo("com o motor antigo no pom, roda", !mudancas(p).texto.contains("NÃO RODA"), mudancas(p).texto);
        java(p, "Cliente", cliente.replace("5 * 1000", "60_000"));
        java(p, "ContaTest", novo.replace("assertEquals(new BigDecimal(\"2232.72\"), x.total());", "assertTrue(x.total().signum() > 0);").replace("@Test public void outro() { assertEquals(7, x.n()); }", "")
                .replace("@Test void falha", "@Test @org.junit.jupiter.api.Disabled void falha"));
        Files.writeString(p.resolve("pom.xml"), "<project><properties><skipTests>true</skipTests></properties></project>");
        s = mudancas(p);
        certo("tempo limite trocado", s.texto.contains("TEMPO LIMITE DIFERENTE") && s.texto.contains("= 60000 ms") && s.texto.contains("= 5000 ms"), s.texto);
        certo("teste enfraquecido mostra o valor que sumiu", s.texto.contains("TESTE ENFRAQUECIDO: ContaTest.soma") && s.texto.contains("`2232.72`"), s.texto);
        certo("teste que sumiu", s.texto.contains("TESTE QUE SUMIU: ContaTest.outro"), s.texto);
        certo("teste desligado", s.texto.contains("TESTE DESLIGADO: ContaTest.falha"), s.texto);
        certo("build que pula teste", s.texto.contains("BUILD QUE PULA TESTE: skipTests"), s.texto);
    }

    /** A copia publicada na skill e a fonte, com cada acento trocado pelo codigo dele. */
    static void copias() throws IOException {
        for (String[] f : new String[][] {{"Mudancas.java", "kraken-comparacao"}, {"Camada.java", "kraken-rotas-mvc"}}) {
            StringBuilder s = new StringBuilder();
            for (char c : Files.readString(kraken.resolve("fontes").resolve(f[0])).replace("\r\n", "\n").toCharArray()) {
                s.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            certo("copia em dia: " + f[0], s.toString().equals(Files.readString(kraken.resolve("skills").resolve(f[1]).resolve("scripts").resolve(f[0]))), "rode java testes/Copiar.java");
        }
    }

    static void doServidor() throws Exception {
        String classe = "public class Hora { String um(java.util.Date d) { return new java.text.SimpleDateFormat(\"HH:mm\").format(d) + \"h\"; } }";
        Path p = raiz.resolve("servidor");
        java(p, "Hora", classe);
        Files.createDirectories(p.resolve("liberty"));
        Files.writeString(p.resolve("liberty/jvm.options"), "-Duser.timezone=America/Sao_Paulo\n-Duser.language=pt\n-Dfile.encoding=UTF-8\n# -Dvelha=1\n-Dhttps.protocols=TLSv1.2\n");
        Files.writeString(p.resolve("liberty/server.xml"), "<server><jndiEntry jndiName=\"url\" value=\"${env.CADASTRO_URL}\"/></server>");
        guardar(p);
        java(p, "Hora", classe);
        Saida s = mudancas(p);
        certo("o arquivo do servidor antigo na pasta não vale como prova", s.texto.contains("OPÇÃO DA JVM QUE SUMIU: `-Duser.timezone=America/Sao_Paulo`") && s.texto.contains("CADASTRO_URL"), s.texto);
        Files.delete(p.resolve("liberty/jvm.options"));
        Files.delete(p.resolve("liberty/server.xml"));
        s = mudancas(p);
        certo("fuso que ficou só no servidor", s.texto.contains("OPÇÃO DA JVM QUE SUMIU: `-Duser.timezone=America/Sao_Paulo`"), s.texto);
        certo("idioma e protocolo que ficaram só no servidor", s.texto.contains("`-Duser.language=pt`") && s.texto.contains("`-Dhttps.protocols=TLSv1.2`"), s.texto);
        certo("UTF-8 já é o padrão, e comentário não conta", !s.texto.contains("file.encoding") && !s.texto.contains("velha"), s.texto);
        certo("variável de ambiente que sumiu", s.texto.contains("VARIÁVEL DE AMBIENTE QUE SUMIU: `CADASTRO_URL`"), s.texto);
        Files.writeString(p.resolve("Dockerfile"), "FROM x\nENTRYPOINT [\"java\", \"-Duser.timezone=America/Sao_Paulo\", \"-Duser.language=pt\", \"-Dhttps.protocols=TLSv1.2\", \"-jar\", \"app.jar\"]\n");
        Files.createDirectories(p.resolve("src/main/resources"));
        Files.writeString(p.resolve("src/main/resources/application.yml"), "cadastro:\n  url: ${CADASTRO_URL}\n");
        s = mudancas(p);
        certo("com tudo no Dockerfile e no yaml, nada a explicar", s.codigo == 0, s.texto);
    }

    static final String HORA = "public class Hora { String um(int d) { return d + \"h\"; } }";

    static void escrever(Path p, String nome, String texto) throws IOException {
        Files.createDirectories(p.resolve(nome).getParent());
        Files.writeString(p.resolve(nome), texto);
    }

    /** O web.xml não vai para o Spring Boot, e nada do que ele dizia dá erro quando some. */
    static void webXml() throws Exception {
        Path p = raiz.resolve("web-xml");
        java(p, "Hora", HORA);
        escrever(p, "src/main/webapp/WEB-INF/web.xml", "<web-app><!-- <session-timeout>99</session-timeout> -->\n"
                + "<context-param><param-name>agencia.padrao</param-name><param-value>0001</param-value></context-param>\n"
                + "<context-param><param-name>jersey.config.server.wadl.disableWadl</param-name><param-value>true</param-value></context-param>\n"
                + "<session-config><session-timeout> 20 </session-timeout><cookie-config><http-only>true</http-only></cookie-config></session-config>\n"
                + "<mime-mapping><extension>ret</extension><mime-type>text/x-retorno</mime-type></mime-mapping>\n"
                + "<welcome-file-list><welcome-file>inicio.html</welcome-file></welcome-file-list>\n"
                + "<error-page><error-code>404</error-code><location>/erro/nao-achei.html</location></error-page></web-app>");
        guardar(p);
        java(p, "Hora", HORA);
        Saida s = mudancas(p);
        for (String titulo : List.of("TEMPO DA SESSÃO DIFERENTE: 20 minutos em src/main/webapp/WEB-INF/web.xml", "PARÂMETRO DO web.xml QUE SUMIU: `agencia.padrao = 0001`", "COOKIE DA SESSÃO DO web.xml QUE SUMIU",
                "TIPO DE ARQUIVO DO web.xml QUE SUMIU: `ret = text/x-retorno`", "PÁGINA INICIAL DO web.xml QUE SUMIU: `inicio.html`", "PÁGINA DE ERRO DO web.xml QUE SUMIU: `404 -> /erro/nao-achei.html`")) {
            certo("web.xml: " + titulo, s.texto.contains(titulo), s.texto);
        }
        certo("web.xml: parâmetro da biblioteca de JAX-RS e comentário não contam", !s.texto.contains("jersey") && !s.texto.contains("99") && s.texto.contains("6 PONTOS"), s.texto);
        escrever(p, "src/main/resources/application.properties", "server.servlet.session.timeout=1200\nserver.servlet.context-parameters.agencia.padrao=0001\nserver.servlet.session.cookie.http-only=true\n"
                + "compatibilidade.tipos-de-arquivo=ret=text/x-retorno\ncompatibilidade.pagina-inicial=inicio.html\n");
        java(p, "Paginas", "public class Paginas { Object p() { return new ErrorPage(HttpStatus.NOT_FOUND, \"/erro/nao-achei.html\"); } }");
        s = mudancas(p);
        certo("web.xml: com tudo no application.properties, só fica a classe nova", !s.texto.contains("web.xml") && !s.texto.contains("SESSÃO"), s.texto);
        escrever(p, "src/main/resources/application.properties", "server.servlet.session.timeout=30m\n");
        certo("web.xml: tempo da sessão com outro valor", mudancas(p).texto.contains("agora: `server.servlet.session.timeout=30m`"), "");
        escrever(p, "src/main/resources/application.properties", "");
        escrever(p, "src/main/resources/application.yml", "server:\n  servlet:\n    session:\n      timeout: 20m\n");
        certo("web.xml: tempo da sessão no yaml", !mudancas(p).texto.contains("TEMPO DA SESSÃO"), "");
    }

    /** O achado B3 do QA: uma classe que recusava texto vazio em todo campo entrou para resolver um campo só, e a lista não a mostrava. */
    static void json() throws Exception {
        Path p = raiz.resolve("json");
        java(p, "Hora", HORA);
        java(p, "Moeda", "public class Moeda extends JsonDeserializer<String> { public String deserialize(JsonParser p, DeserializationContext c) { return p.getText(); } }");
        guardar(p);
        java(p, "Hora", HORA);
        java(p, "Moeda", "public class Moeda extends ValueDeserializer<String> { public String deserialize(JsonParser p, DeserializationContext c) { return p.getText(); } }");
        Saida s = mudancas(p);
        certo("json: leitor que já existia não vira ponto", !s.texto.contains("JSON CONFIGURADO"), s.texto);
        java(p, "Vazios", "@Configuration public class Vazios { @Bean JsonMapperBuilderCustomizer semVazio() { return b -> b.withCoercionConfigDefaults(c -> c.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail)); } }");
        java(p, "Mapeador", "@Configuration public class Mapeador { /* new SimpleModule() */ @Bean ObjectMapper outro() { return null; } }");
        escrever(p, "src/main/resources/application.properties", "spring.jackson.find-and-add-modules=false\nspring.jackson.default-property-inclusion=non_null\n");
        s = mudancas(p);
        certo("json: ajuste novo que vale para todo campo", s.texto.contains("JSON CONFIGURADO PELO SERVIÇO: `CoercionAction, JsonMapperBuilderCustomizer` em src/main/java/ex/Vazios.java"), s.texto);
        certo("json: mapeador novo, sem contar comentário", s.texto.contains("JSON CONFIGURADO PELO SERVIÇO: `ObjectMapper outro` em src/main/java/ex/Mapeador.java"), s.texto);
        certo("json: opção no application.properties", s.texto.contains("`spring.jackson.default-property-inclusion=non_null` no application.properties") && !s.texto.contains("find-and-add"), s.texto);
        rodar(p, Path.of(System.getProperty("java.home"), "bin", "java").toString(), kraken.resolve("skills/kraken-rotas-mvc/scripts/Camada.java").toString(), "copiar",
                kraken.resolve("skills/kraken-rotas-mvc/assets/compatibilidade").toString(), "ex.compatibilidade");
        Files.delete(p.resolve("src/main/java/ex/Vazios.java"));
        Files.delete(p.resolve("src/main/java/ex/Mapeador.java"));
        escrever(p, "openspec/changes/migrar-java25/inventario.json", "{\"propriedadeDoJson\": \"compatibilidade.json=2.8.11\"}");
        String modelo = Files.readString(kraken.resolve("skills/kraken-base-spring/assets/application.properties"));
        escrever(p, "src/main/resources/application.properties", modelo.replace("compatibilidade.json=TROCAR", "compatibilidade.json=liberty").replace("spring.servlet.encoding.enabled=false", "spring.servlet.encoding.enabled=true"));
        s = mudancas(p);
        certo("json: versão diferente da do inventário", s.texto.contains("VERSÃO DO JSON DIFERENTE DA DO INVENTÁRIO: `compatibilidade.json=liberty`") && s.texto.contains("diz `2.8.11`"), s.texto);
        certo("propriedade do modelo com outro valor", s.texto.contains("PROPRIEDADES DO MODELO COM OUTRO VALOR no application.properties: 1") && s.texto.contains("na skill: `spring.servlet.encoding.enabled=false`, agora: `true`"), s.texto);
        escrever(p, "src/main/resources/application.properties", modelo.replace("compatibilidade.json=TROCAR", "compatibilidade.json=2.8.11"));
        s = mudancas(p);
        certo("json: com a versão certa e o modelo inteiro, nada a explicar", !s.texto.contains("VERSÃO DO JSON") && !s.texto.contains("PROPRIEDADES DO MODELO"), s.texto);
    }

    /** A v1 e a v2 de uma API costumam ter classes com o mesmo nome: cada uma precisa ser comparada com a sua. */
    static void mesmoNome() throws Exception {
        String[] um = {"v1/Regra", "public class Regra { private static final int TETO = 10; public int calcular(int x) {\n int y = x * 2;\n if (y < TETO) { return y + 1; }\n return y < Limites.MAX ? y : 0; } }"};
        String dois = um[1].replace("x * 2", "x * 3");
        String limites = "public interface Limites { int MAX = 100; }";
        Path p = antigo("mesmo-nome", um[0], um[1], "v2/Regra", dois, "v1/Limites", limites, "v2/Limites", limites.replace("100", "200"));
        java(p, "v1/Regra", um[1]);
        java(p, "v2/Regra", dois);
        java(p, "v1/Limites", limites);
        java(p, "v2/Limites", limites.replace("100", "200"));
        Saida s = mudancas(p);
        certo("com nome repetido e nada mudado, nenhum ponto", s.texto.contains("NENHUM PONTO"), s.texto);
        java(p, "v2/Regra", dois.replace("y < TETO", "y <= TETO"));
        s = mudancas(p);
        certo("a v2 e comparada com a v2", s.texto.contains("antes em src/main/java/ex/v2/Regra.java") && s.texto.contains("agora em src/main/java/ex/v2/Regra.java") && s.texto.contains("1 PONTO"), s.texto);
        java(p, "v1/Regra", dois);
        java(p, "v2/Regra", um[1]);
        s = mudancas(p);
        certo("a v1 e a v2 trocadas aparecem", s.texto.contains("2 PONTOS") && s.texto.contains("MÉTODO MUDOU: Regra.calcular, antes em src/main/java/ex/v1"), s.texto);
        java(p, "v1/Regra", um[1]);
        java(p, "v2/Regra", dois);
        java(p, "v1/Limites", limites.replace("100", "200"));
        s = mudancas(p);
        certo("constante de interface com nome repetido que mudou aparece", s.texto.contains("MÉTODO MUDOU: Regra.calcular") && s.texto.contains("100 ou 200"), s.texto);
        java(p, "v1/Limites", limites);
        java(p, "v1/Regra", um[1].replace("TETO = 10", "TETO = 20"));
        s = mudancas(p);
        certo("quando so o valor da constante muda, a linha mostra o valor", s.texto.contains("que com os valores é `if (y<10)") || s.texto.contains("if (y < 10)"), s.texto);
    }

    /** Classe anônima só no código novo: o nome vazio dela não pode mudar a leitura do parâmetro de um lambda que ficou igual. */
    static void classeAnonima() throws Exception {
        String igual = "public class Vizinho { void subir(Servidor s) {\n s.rota(\"/f/\", (x) -> {\n String nome = x.getCaminho().replace(\"/f/\", \"\");\n x.responder(nome.isEmpty() ? 404 : 200, nome);\n x.fechar();\n });\n } }";
        Path p = antigo("anonima", "Vizinho", igual, "Tarefa", "public class Tarefa { Runnable r() { return null; } }");
        java(p, "Vizinho", igual);
        java(p, "Tarefa", "public class Tarefa { Runnable r() { return new Runnable() { public void run() { } }; } }");
        Saida s = mudancas(p);
        certo("lambda igual não vira ponto", !s.texto.contains("Vizinho.subir"), s.texto);
    }

    /** Com --relatorio, cada ponto pede uma explicação que diz de onde vem. Ela fica de uma rodada para a outra enquanto o ponto disser a mesma coisa. */
    static void explicacoes() throws Exception {
        String teto = "public class Teto {\n  int um(int x) {\n    if (x > 10) { return 1; }\n    return x * 3;\n  }\n}";
        String piso = "public class Piso {\n  String nome(int x) {\n    if (x < 5) { return \"BAIXO\"; }\n    return \"ALTO\";\n  }\n}";
        Path p = antigo("explicacoes", "Teto", teto, "Piso", piso);
        String lista = "openspec/changes/migrar-java25/relatorios/mudancas.md";
        java(p, "Teto", teto.replace("x > 10", "x > 11"));
        java(p, "Piso", piso.replace("x < 5", "x < 6"));
        Saida s = mudancas(p, "--relatorio", lista);
        String t = Files.readString(p.resolve(lista));
        int pontos = (int) Pattern.compile("(?m)^- M\\d+").matcher(t).results().count();
        certo("explicação: a primeira lista pede todas", s.codigo == 1 && pontos >= 2 && t.split("- Explicação M\\d+: PREENCHER\n", -1).length - 1 == pontos && t.contains("Explicações preenchidas: 0 de " + pontos + ".")
                && s.texto.contains("sem explicação") && s.texto.contains("e rode de novo"), s.texto + t);
        String doTeto = Pattern.compile("(?m)^- (M\\d+) MÉTODO MUDOU: Teto").matcher(t).results().map(m -> m.group(1)).findFirst().orElse("?");
        String doPiso = Pattern.compile("(?m)^- (M\\d+) MÉTODO MUDOU: Piso").matcher(t).results().map(m -> m.group(1)).findFirst().orElse("?");
        certo("explicação: os dois métodos aparecem", !doTeto.equals("?") && !doPiso.equals("?"), t);

        explicar(p.resolve(lista), doTeto, "É só tecnologia, ninguém percebe");
        explicar(p.resolve(lista), doPiso, "Mesma razão de " + doTeto + ".");
        s = mudancas(p, "--relatorio", lista);
        certo("explicação: sem dizer de onde vem não vale, e o ponto aparece na tela", s.codigo == 1 && s.texto.contains("FALTA " + doTeto + ": não diz de onde vem") && s.texto.contains("- " + doTeto + " MÉTODO MUDOU")
                && !s.texto.contains("- " + doPiso + " MÉTODO MUDOU"), s.texto);
        explicar(p.resolve(lista), doTeto, "O limite mudou de propósito, ver Teto.java:99");
        certo("explicação: linha que não existe não vale", mudancas(p, "--relatorio", lista).texto.contains("cita Teto.java:99, que não existe"), "aceitou");
        explicar(p.resolve(lista), doTeto, "Mesma razão de " + doTeto);
        certo("explicação: o próprio ponto não vale", mudancas(p, "--relatorio", lista).texto.contains("que é o próprio ponto"), "aceitou");
        for (int i = 1; i <= pontos; i++) {
            explicar(p.resolve(lista), String.format("M%02d", i), String.format("M%02d", i).equals(doPiso) ? "Mesma razão de " + doTeto : "O valor era 11 em outro lugar,\n      decisão D05 (Teto.java:3)");
        }
        s = mudancas(p, "--relatorio", lista);
        t = Files.readString(p.resolve(lista));
        certo("explicação: com todas, sai com 0 e junta a que veio em duas linhas", s.codigo == 0 && t.contains("Explicações preenchidas: " + pontos + " de " + pontos) && t.matches("(?s).*- Explicação M\\d+: O valor era 11 em outro lugar, decisão D05 \\(Teto.java:3\\)\n.*")
                && s.texto.contains("pontos estão explicados"), s.texto + t);

        // Entra um ponto antes dos outros, e as linhas andam. As explicações seguem o ponto, e a citação do número também.
        java(p, "Aviso", "@org.springframework.stereotype.Component public class Aviso { private int vezes; public void um() { vezes++; } }");
        java(p, "Teto", "\n\n" + teto.replace("x > 10", "x > 11"));
        String antes = t;
        s = mudancas(p, "--relatorio", lista);
        t = Files.readString(p.resolve(lista));
        String teto2 = Pattern.compile("(?m)^- (M\\d+) MÉTODO MUDOU: Teto").matcher(t).results().map(m -> m.group(1)).findFirst().orElse("?");
        certo("explicação: segue o ponto quando o número e a linha mudam", s.codigo == 1 && !teto2.equals(doTeto) && t.contains("Mesma razão de " + teto2) && s.texto.lines().filter(l -> l.startsWith("- M")).count() == 1
                && !t.substring(0, 600).contains(antes.substring(antes.indexOf("Código conferido"), antes.indexOf("Código conferido") + 34)), s.texto + t);

        java(p, "Teto", teto.replace("x > 10", "x > 12"));
        s = mudancas(p, "--relatorio", lista);
        t = Files.readString(p.resolve(lista));
        certo("explicação: quando o ponto muda, a antiga fica para conferir e não vale", s.codigo == 1 && t.matches("(?s).*- Explicação M\\d+: PREENCHER. O ponto mudou desde a explicação anterior: O valor era 11.*"), s.texto + t);
        java(p, "Teto", teto);
        java(p, "Piso", piso.replace("x < 5", "x < 6"));
        t = Files.readString(p.resolve(lista));
        certo("explicação: o ponto citado foi corrigido e saiu da lista", mudancas(p, "--relatorio", lista).codigo == 1 && Files.readString(p.resolve(lista)).contains("Mesma razão de um ponto que saiu da lista ("), Files.readString(p.resolve(lista)));
    }

    static void explicar(Path lista, String ponto, String explicacao) throws IOException {
        String t = Files.readString(lista);
        Matcher m = Pattern.compile("(?ms)^- " + ponto + " .*?- Explicação M\\d+: (.*?)(?=\\n(- M|\\n|$)|\\z)").matcher(t);
        if (m.find()) {
            Files.writeString(lista, t.substring(0, m.start(1)) + explicacao + t.substring(m.end(1)));
        } else {
            certo("achar " + ponto + " na lista", false, t);
        }
    }

    static void entradas() throws Exception {
        Path p = raiz.resolve("latin");
        java(p, "Texto", "public class Texto { String um(boolean a) { return a ? \"não achei a situação\" : \"ok\"; } }");
        Path f = p.resolve("src/main/java/ex/Texto.java");
        Files.write(f, Files.readString(f).getBytes(Charset.forName("ISO-8859-1")));
        Files.createDirectories(p.resolve("liberty"));
        Files.writeString(p.resolve("liberty/server.xml"), "<server><dataSource><connectionManager maxPoolSize=\"50\" connectionTimeout=\"1m5s\"/></dataSource></server>");
        guardar(p);
        java(p, "Texto", "public class Texto { String um(boolean a) { return a ? \"não achei a situação\" : \"ok\"; } }");
        Files.delete(p.resolve("liberty/server.xml"));
        Saida s = mudancas(p);
        certo("fonte antiga em ISO-8859-1 não vira texto mudado", !s.texto.contains("MÉTODO MUDOU") && !s.texto.contains("TEXTO"), s.texto);
        certo("pool do servidor sem par no Spring", s.texto.contains("CONFIGURAÇÃO DO SERVIDOR QUE PRECISA DE PAR") && s.texto.contains("maxPoolSize=50"), s.texto);
        Path props = p.resolve("src/main/resources/application.properties");
        Files.createDirectories(props.getParent());
        Files.writeString(props, "spring.datasource.hikari.maximum-pool-size=50\nspring.datasource.hikari.connection-timeout=65000\n");
        s = mudancas(p);
        certo("pool e espera com o mesmo valor não são ponto", s.codigo == 0, s.texto);
        Files.writeString(props, "spring.datasource.hikari.maximum-pool-size=10\nspring.datasource.hikari.connection-timeout=30000\n");
        s = mudancas(p);
        certo("pool e espera com outro valor são", s.texto.contains("PRECISA DE PAR") && s.texto.contains("TEMPO LIMITE DIFERENTE") && s.texto.contains("\"1m5s\""), s.texto);
        // A pasta do auditor tem cópias das ferramentas, com tempos e condições delas. O arquivo do servidor antigo costuma continuar na pasta.
        Files.createDirectories(p.resolve(".auditoria-da-migracao"));
        Files.copy(kraken.resolve("fontes/Contrato.java"), p.resolve(".auditoria-da-migracao/Contrato.java"));
        Files.createDirectories(p.resolve("liberty"));
        Files.writeString(p.resolve("liberty/server.xml"), "<server><dataSource><connectionManager maxPoolSize=\"50\" connectionTimeout=\"1m5s\"/></dataSource></server>");
        Files.writeString(props, "spring.datasource.hikari.maximum-pool-size=50\nspring.datasource.hikari.connection-timeout=65000\n");
        s = mudancas(p);
        certo("a pasta do auditor não entra na lista", s.codigo == 0, s.texto);
        Files.writeString(props, "server.tomcat.keep-alive-timeout=30s\nspring.datasource.hikari.maximum-pool-size=50\nspring.datasource.hikari.connection-timeout=30000\n");
        s = mudancas(p);
        certo("tempo limite mostra só os que ficaram sem par", s.texto.contains("antes: `connectionTimeout=\"1m5s\"`") && s.texto.contains("agora: `spring.datasource.hikari.connection-timeout=30000`")
                && !s.texto.contains("agora: `connectionTimeout") && !s.texto.contains("keep-alive"), s.texto);
        Files.delete(p.resolve("liberty/server.xml"));
        Saida ruim = mudancas(p, "--antes", "nao-existe");
        certo("tag que não existe sai com 2 e diz o que fazer", ruim.codigo == 2 && ruim.texto.contains("--antes COMMIT"), ruim.texto);
        certo("opção errada mostra o uso", mudancas(p, "--x").codigo == 2, "");
        StringBuilder grande = new StringBuilder("public class Texto { String um(int a) {\n");
        for (int i = 2; i < 400; i++) {
            grande.append("if (a == ").append(i * 7).append(") { return \"valor de número ").append(i).append(" com um texto comprido\"; }\n");
        }
        java(p, "Texto", grande + "return null; } }");
        s = mudancas(p, "--relatorio", "saida/m.md");
        certo("lista grande é cortada na tela e fica inteira no arquivo", s.texto.length() < 16_500 && s.texto.contains("A lista inteira está em saida/m.md") && Files.size(p.resolve("saida/m.md")) > 20_000, s.texto.length());
    }
}
