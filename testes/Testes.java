import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;

/**
 * Testa as ferramentas e confere o pacote. Uso, na raiz deste repositorio: java testes/Testes.java [grupo]
 * Para olhar as pastas que os testes criaram: java -Dkraken.manter=true testes/Testes.java [grupo]
 * Precisa so de um JDK 17 ou mais novo. Sobe servicos de mentira na propria maquina e apaga tudo no fim.
 * Os textos esperados estao sem acento de proposito: as ferramentas rodam com -Dkraken.semAcento=true.
 */
public class Testes {

    static final Path SCRIPTS = Path.of("skills/kraken-especificacao/scripts");
    /** As ferramentas que a skill copia para ferramentas/, dentro da mudanca. */
    static final List<String> FERRAMENTAS = List.of("Inventario.java", "Contrato.java", "Espec.java", "Guarda.java");
    static final Path MODELOS = Path.of("skills/kraken-especificacao/assets");
    static final String MUDANCA = "openspec/changes/migrar-java25";
    static final List<String> FALHAS = Collections.synchronizedList(new ArrayList<>());
    static final java.util.concurrent.atomic.AtomicInteger CERTOS = new java.util.concurrent.atomic.AtomicInteger();
    static Path classes;
    static Path raiz;

    interface Grupo {
        void rodar() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        if (!Files.isDirectory(SCRIPTS)) {
            System.err.println("Rode na raiz do repositorio: java testes/Testes.java");
            System.exit(2);
        }
        long inicio = System.currentTimeMillis();
        raiz = Files.createTempDirectory("kraken-testes");
        classes = Files.createDirectories(raiz.resolve("classes"));
        List<String> cmd = new ArrayList<>(List.of("-d", classes.toString(), "-encoding", "US-ASCII", "-nowarn"));
        for (String f : FERRAMENTAS) {
            cmd.add(SCRIPTS.resolve(f).toString());
        }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, cmd.toArray(String[]::new)) != 0) {
            System.err.println("As ferramentas nao compilam.");
            System.exit(1);
        }
        Map<String, Grupo> grupos = new java.util.LinkedHashMap<>();
        grupos.put("inventario", Testes::inventario);
        grupos.put("contrato", Testes::contrato);
        grupos.put("muda", Testes::mudaDepois);
        grupos.put("regras", Testes::regras);
        grupos.put("saidas", Testes::saidas);
        grupos.put("qa", Testes::pedidosDoQa);
        grupos.put("especificacao", Testes::especificacao);
        grupos.put("ataques", Testes::ataques);
        grupos.put("ataques2", Testes::ataques2);
        grupos.put("ataques3", Testes::ataques3);
        grupos.put("ataques4", Testes::ataques4);
        grupos.put("ataques5", Testes::ataques5);
        grupos.put("ataques6", Testes::ataques6);
        grupos.put("ataques7", Testes::ataques7);
        grupos.put("rodada8", Testes::rodada8);
        grupos.put("rodada9", Testes::rodada9);
        grupos.put("rodada10", Testes::rodada10);
        grupos.put("rodada11", Testes::rodada11);
        grupos.put("rodada12", Testes::rodada12);
        grupos.put("rodada13", Testes::rodada13);
        grupos.put("rodada14", Testes::rodada14);
        grupos.put("modulo", Testes::modulo);
        grupos.put("guarda", Testes::guarda);
        grupos.put("pacote", Testes::pacote);
        if (args.length > 0) {
            grupos.keySet().retainAll(Arrays.asList(args));
        }
        var pool = Executors.newFixedThreadPool(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));
        Map<String, Future<?>> fs = new java.util.LinkedHashMap<>();
        grupos.forEach((n, g) -> fs.put(n, pool.submit(() -> {
            g.rodar();
            return null;
        })));
        for (Map.Entry<String, Future<?>> f : fs.entrySet()) {
            try {
                f.getValue().get(5, TimeUnit.MINUTES);
            } catch (Exception e) {
                FALHAS.add(f.getKey() + " parou no meio: " + (e.getCause() == null ? e : e.getCause()));
            }
        }
        pool.shutdownNow();
        if (Boolean.getBoolean("kraken.manter")) {
            System.out.println("Pasta dos testes mantida em " + raiz);
        } else {
            apagar(raiz);
        }
        FALHAS.stream().sorted().forEach(f -> System.out.println("FALHOU " + f));
        System.out.println(CERTOS.get() + " certos, " + FALHAS.size() + " com falha, em " + (System.currentTimeMillis() - inicio) / 1000 + " s.");
        System.exit(FALHAS.isEmpty() ? 0 : 1);
    }

    static void certo(String nome, boolean ok, Object detalhe) {
        if (ok) {
            CERTOS.incrementAndGet();
        } else {
            FALHAS.add(nome + "\n   " + String.valueOf(detalhe).strip().replace("\n", "\n   "));
        }
    }

    record Saida(int codigo, String texto) { }

    static Saida rodar(Path dir, String ferramenta, String... args) throws Exception {
        return rodar(dir, Map.of(), ferramenta, args);
    }

    static Saida rodar(Path dir, Map<String, String> ambiente, String ferramenta, String... args) throws Exception {
        ProcessBuilder b = processo(dir, ferramenta, args).redirectErrorStream(true);
        b.environment().putAll(ambiente);
        Process p = b.start();
        p.getOutputStream().close();
        String t = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Saida(p.waitFor(), t);
    }

    static ProcessBuilder processo(Path dir, String ferramenta, String... args) {
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-XX:TieredStopAtLevel=1", "-Dkraken.semAcento=true", "-Dkraken.virada=20",
                "-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8", "-cp", classes.toString(), ferramenta));
        c.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile());
        b.environment().remove("JAVA_TOOL_OPTIONS");
        b.environment().remove("_JAVA_OPTIONS");
        return b;
    }

    /** A lista do Mudancas.java, que o fim exige. O codigo do projeto de teste nao muda, e ela sai sem ponto nenhum. */
    static void listarMudancas(Path p) throws Exception {
        listarMudancas(p, "main");
    }

    static void listarMudancas(Path p, String antes) throws Exception {
        Saida s = mudancas(p, antes);
        certo("lista do que mudou: sem ponto nenhum", s.codigo() == 0, fim(s.texto()));
    }

    static Saida mudancas(Path p, String antes) throws Exception {
        ProcessBuilder b = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), Path.of("skills/kraken-comparacao/scripts/Mudancas.java").toAbsolutePath().toString(),
                "--antes", antes, "--relatorio", MUDANCA + "/relatorios/mudancas.md").directory(p.toFile()).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        b.environment().remove("_JAVA_OPTIONS");
        Process x = b.start();
        String t = new String(x.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Saida(x.waitFor(), t);
    }

    static void espera(String nome, Saida s, int codigo, String... trechos) {
        String falta = Stream.of(trechos).filter(t -> !s.texto.contains(t)).collect(Collectors.joining("\" e \""));
        certo(nome, s.codigo == codigo && falta.isEmpty(), "saiu " + s.codigo + ", esperava " + codigo + (falta.isEmpty() ? "" : "; faltou \"" + falta + "\"") + "\n" + fim(s.texto));
    }

    static String fim(String t) {
        return t.length() > 1500 ? "..." + t.substring(t.length() - 1500) : t;
    }

    static Path escrever(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        return Files.writeString(p, s);
    }

    static void trocar(Path p, String de, String para) throws IOException {
        String t = Files.readString(p);
        if (!t.contains(de)) {
            throw new IllegalStateException(p + " nao tem: " + de);
        }
        Files.writeString(p, t.replace(de, para));
    }

    static void apagar(Path p) throws IOException {
        try (Stream<Path> s = Files.walk(p)) {
            for (Path x : s.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(x);
            }
        }
    }

    static Path copiar(Path de, Path para) throws IOException {
        try (Stream<Path> s = Files.walk(de)) {
            for (Path x : s.toList()) {
                Path y = para.resolve(de.relativize(x).toString());
                if (Files.isDirectory(x)) {
                    Files.createDirectories(y);
                } else {
                    Files.copy(x, y);
                }
            }
        }
        return para;
    }

    // ----------------------------------------------------- o servico de mentira

    static final String RECURSO = """
        package ex;
        import java.util.*;
        import javax.validation.Valid;
        import javax.ws.rs.*;
        import javax.ws.rs.core.*;
        @Path(Rotas.ITENS)
        @Produces(MediaType.APPLICATION_JSON)
        public class ItemResource {
            private String cliente;
            @javax.inject.Inject private Servico servico;
            private static final int MAX = 10;
            @GET @Path("{id}")
            public Item um(@PathParam("id") long id) { if (id == 9) { return null; } return servico.um(id); }
            @GET
            public List<Item> lista(@QueryParam("nome") String nome, @QueryParam("tag") List<String> tags, @QueryParam("ativo") boolean ativo,
                    @QueryParam("cor") Cor cor, @QueryParam("pagina") @DefaultValue("1") int pagina) { return servico.lista(); }
            @GET @Path("eco")
            public Map<String, String> eco(@HeaderParam("X-Cliente") String c) { this.cliente = c; return Map.of("cliente", cliente); }
            @POST @Consumes(MediaType.APPLICATION_JSON)
            public Response cria(@Valid Item i, @Context UriInfo u) { return Response.created(u.getAbsolutePathBuilder().path("1").build()).entity(i).build(); }
            @DELETE @Path("{id}")
            public void apaga(@PathParam("id") long id) { }
        }
        """;

    static Path projeto(String nome) throws IOException {
        Path p = Files.createDirectories(raiz.resolve(nome));
        Path src = p.resolve("src/main/java/ex");
        escrever(src.resolve("ItemResource.java"), RECURSO);
        escrever(src.resolve("Rotas.java"), "package ex;\ninterface Rotas { String RAIZ = \"/\"; String ITENS = RAIZ + \"itens\"; }\n");
        escrever(src.resolve("App.java"), "package ex;\n@javax.ws.rs.ApplicationPath(\"/api\") public class App extends javax.ws.rs.core.Application { }\n");
        escrever(src.resolve("Item.java"), "package ex;\nimport java.util.*;\npublic class Item {\n  @javax.validation.constraints.NotNull private String nome;\n  private int vPeso;\n  private Date quando;\n"
                + "  private double nota;\n  private Cor cor;\n  public String getNome() { return nome; }\n  public int getvPeso() { return vPeso; }\n  public String getIOF() { return \"\"; }\n}\n");
        escrever(src.resolve("Cor.java"), "package ex;\npublic enum Cor { AZUL, VERDE; public static Cor fromString(String s) { return valueOf(s.toUpperCase()); } @Override public String toString() { return \"cor\"; } }\n");
        escrever(src.resolve("Servico.java"), "package ex;\n@javax.enterprise.context.RequestScoped public class Servico {\n  private final java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(\"dd MMM\");\n"
                + "  java.util.List<Item> lista() { return null; }\n  Item um(long id) { byte[] b = \"a\".getBytes(); return null; }\n}\n");
        escrever(p.resolve("src/main/liberty/config/server.xml"), "<server><featureManager><feature>jaxrs-2.0</feature></featureManager><webApplication location=\"x.war\" contextRoot=\"/app\"/></server>\n");
        escrever(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><packaging>war</packaging></project>\n");
        return p;
    }

    /** Monta um campo da resposta com o token em base64: codigo de 4 letras e nome de 6. */
    static String legado(String token, java.nio.charset.Charset charset) {
        if (token == null) {
            return "";
        }
        String s = new String(java.util.Base64.getDecoder().decode(token), charset);
        return ",\"agencia\":\"" + s.substring(0, 4) + "\",\"nome\":\"" + s.substring(4, 10).trim() + "\"";
    }

    /** Um servico HTTP que imita o antigo. Cada defeito ligado faz ele responder como uma migracao mal feita. */
    static class Servico implements AutoCloseable {
        final HttpServer srv;
        final Set<String> defeitos = ConcurrentHashMap.newKeySet();
        final HttpClient http = HttpClient.newHttpClient();
        volatile String outro = "";
        volatile String campo = "";
        volatile String dia = null;
        final java.util.concurrent.atomic.AtomicInteger contador = new java.util.concurrent.atomic.AtomicInteger(100);
        final Set<String> apagados = ConcurrentHashMap.newKeySet();
        /** A ordem das violacoes, que vem de um Set e muda quando o servico reinicia. */
        final java.util.concurrent.atomic.AtomicInteger ordem = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger relogio = new java.util.concurrent.atomic.AtomicInteger();
        /** Para o CSV e o Last-Modified responderem como em outro dia. */
        volatile int diasAFrente = 0;

        /** O cabecalho com o token que segue para o outro sistema. Os defeitos sao os de uma migracao que abre e fecha o token de novo, ou o perde. */
        String[] repassado(String token) {
            boolean perde = token == null || defeitos.contains("token-esquecido");
            return perde ? new String[] {"X-Origem", "itens"} : new String[] {"X-Origem", "itens", "X-Token", defeitos.contains("token-trocado") ? token.replace("=", "") + "A" : token};
        }

        final java.util.concurrent.atomic.AtomicInteger pedidos = new java.util.concurrent.atomic.AtomicInteger(100);
        final java.util.concurrent.atomic.AtomicInteger visitas = new java.util.concurrent.atomic.AtomicInteger(11);
        /** Dado de verdade: o POST acrescenta, e a consulta passa a trazer mais uma linha. */
        final List<String> movimentos = Collections.synchronizedList(new ArrayList<>(List.of("inicial")));
        final Set<String> jaVistos = ConcurrentHashMap.newKeySet();
        final java.util.concurrent.atomic.AtomicInteger minutos = new java.util.concurrent.atomic.AtomicInteger();
        /** As chamadas aos enderecos que trazem a hora sem segundo e a pilha da excecao. */
        final Map<String, java.util.concurrent.atomic.AtomicInteger> vezes = new ConcurrentHashMap<>();
        final java.time.LocalTime subiu = java.time.LocalTime.now();
        /** A senha do usuario gestora no BASIC. Nasce no teste, na hora. */
        volatile String senha;

        /** Volta o servico ao estado do comeco, como quem volta o banco de teste antes de gravar tudo de novo. */
        void zerar() {
            contador.set(100);
            apagados.clear();
            pedidos.set(100);
            visitas.set(11);
            minutos.set(0);
            movimentos.retainAll(List.of("inicial"));
            jaVistos.clear();
        }

        Servico(String... defeitos) throws IOException {
            this.defeitos.addAll(List.of(defeitos));
            srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            srv.setExecutor(Executors.newCachedThreadPool());
            srv.createContext("/", this::atender);
            srv.start();
        }

        String base() {
            return "http://127.0.0.1:" + srv.getAddress().getPort();
        }

        int vez(String c) {
            return vezes.computeIfAbsent(c, k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
        }

        String pilha(String c) {
            return vez(c) > 1 ? "sun.reflect.GeneratedMethodAccessor" + vezes.get(c).get() + ".invoke(Unknown Source)" : "sun.reflect.NativeMethodAccessorImpl.invoke0(Native Method)";
        }

        void atender(HttpExchange t) throws IOException {
            String m = t.getRequestMethod();
            String c = t.getRequestURI().toString();
            byte[] corpo = t.getRequestBody().readAllBytes();
            int status = 200;
            String r = "";
            String tipo = "application/json";
            java.nio.charset.Charset conjunto = StandardCharsets.UTF_8;
            int limite = defeitos.contains("limites-tomcat") ? limiteDoTomcat(t, corpo) : 0;
            if (limite > 0) {
                status = limite;
            } else if (c.equals("/__defeitos/limpar")) {
                defeitos.clear();
            } else if (c.equals("/app/api/itens/erro") && defeitos.contains("pilha")) {
                // A pagina do Liberty para a excecao sem tratador: a pilha muda sozinha depois de algumas chamadas.
                status = 500;
                r = "<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Transitional//EN\">\n<html><body><div id=\"error\"> Exception thrown by application class 'ex.ItemResource.erro:42'</div>"
                        + "<div id=\"stack\">at ex.ItemResource.erro(ItemResource.java:42)<br>at " + pilha(c) + "<br>at [internal classes]</div></body></html>";
                tipo = "text/html;charset=ISO-8859-1";
            } else if (c.equals("/app/api/itens/erro-json")) {
                // O proprio servico escreve a pilha no JSON: aqui ela e corpo da resposta, e continua comparada.
                status = 500;
                r = "{\"erro\":\"falhou\",\"pilha\":\"at com.ibm.ws.x at " + pilha(c) + "\"}";
            } else if (c.matches("/app/api/itens/(horario|recibo|plantao)")) {
                // A hora sem segundo: igual nas duas chamadas seguidas da gravacao, outra na terceira. A abertura e de negocio, e o plantao
                // e um horario de negocio que caiu no minuto da chamada.
                java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
                String agora = subiu.plusMinutes(vez(c) > 2 ? 1 : 0).format(f);
                String abre = subiu.plusHours(defeitos.contains("abre") ? 7 : 6).format(f);
                r = c.endsWith("plantao") ? "{\"inicio\":\"" + subiu.format(f) + "\"}" : c.endsWith("horario") ? "{\"em\":\"" + agora + "\",\"abre\":\"" + abre + "\"}"
                        : "Recibo emitido as " + agora + "\nLoja abre as " + abre + "\n";
                tipo = c.endsWith("recibo") ? "text/plain;charset=UTF-8" : tipo;
            } else if (c.equals("/app/api/itens/erro")) {
                status = 500;
                r = defeitos.contains("mensagem") ? "Error 500: Saldo insuficiente para o item" : defeitos.contains("pagina") ? "Error 500: java.lang.IllegalStateException: SRVE0777E: Exception thrown by application class 'ex.ItemResource.erro:42'" : "";
                tipo = "text/html;charset=ISO-8859-1";
            } else if (defeitos.contains("sem-post") && m.equals("POST") || defeitos.contains("sem-delete") && m.equals("DELETE")) {
                status = 500;
            } else if (c.equals("/app/api/itens/movimentos")) {
                if (m.equals("POST")) {
                    if (!defeitos.contains("nao-grava")) {
                        movimentos.add("novo");
                    }
                    status = 204;
                } else {
                    r = "[\"" + String.join("\",\"", movimentos) + "\"]";
                }
            } else if (c.equals("/app/api/itens/protegido")) {
                // BASIC: base64 de usuario:senha, como o Liberty confere no registro de usuarios.
                String a = t.getRequestHeaders().getFirst("Authorization");
                boolean ok = senha != null && ("Basic " + java.util.Base64.getEncoder().encodeToString(("gestora:" + senha).getBytes(StandardCharsets.UTF_8))).equals(a);
                status = ok ? 200 : 401;
                r = ok ? "{\"ok\":true,\"comToken\":" + (t.getRequestHeaders().getFirst("X-Token") != null) + legado(t.getRequestHeaders().getFirst("X-Legado"), defeitos.contains("token-em-utf8") ? StandardCharsets.UTF_8 : StandardCharsets.ISO_8859_1) + "}" : "{\"erro\":\"usuario ou senha\"}";
            } else if (c.equals("/app/api/itens/minuto")) {
                // Muda de tres em tres chamadas, como um minuto do relogio: igual nas duas chamadas seguidas da gravacao, outro na segunda volta.
                r = "{\"minuto\":" + minutos.incrementAndGet() / 3 + "}";
            } else if (c.equals("/app/api/itens/proxy")) {
                // Como o Liberty atras do proxy: esquema do X-Forwarded-Proto e Host do pedido, com a porta da copia.
                t.getResponseHeaders().add("Location", (defeitos.contains("primeiro-pedido") ? "http://" : "https://") + (defeitos.contains("porta-solta") ? "localhost:" + srv.getAddress().getPort() : t.getRequestHeaders().getFirst("Host")) + "/app/api/itens/1");
                status = 303;
            } else if (c.startsWith("/app/api/itens/comprovante?item=")) {
                r = "Comprovante do item IT-" + c.replaceAll(".*=", "") + "\nSituacao: aberto\n";
                tipo = "text/plain;charset=UTF-8";
            } else if (c.equals("/app/api/itens/ficha")) {
                // Com o defeito, da segunda chamada em diante sobra um campo da chamada anterior.
                r = defeitos.contains("sobra") && !jaVistos.add(c) ? "{\"nome\":\"a\",\"sobra\":1}" : "{\"nome\":\"a\"}";
            } else if (c.equals("/app/api/itens/hoje")) {
                r = "{\"dia\":\"" + java.time.LocalDate.now() + "\"}";
            } else if (c.equals("/app/api/itens/xml")) {
                // XML em ISO-8859-1 com a hora da criacao, que muda a cada chamada, e o preco, que e valor de negocio.
                String quando = defeitos.contains("xml-formato") ? java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                        : java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")) + "." + String.format("%06d", relogio.incrementAndGet());
                r = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><item><nome>Situa\u00e7\u00e3o</nome><criadoEm>" + quando + "</criadoEm><preco>"
                        + (defeitos.contains("xml-preco") ? "1.60" : "1.50") + "</preco></item>";
                tipo = "application/xml;charset=ISO-8859-1";
                conjunto = StandardCharsets.ISO_8859_1;
            } else if (c.equals("/app/api/itens/csv")) {
                // CSV com a data de hoje, e o Last-Modified de hoje: os dois mudam em outro dia.
                r = "id;nome;dia\n1;a;" + java.time.LocalDate.now().plusDays(diasAFrente) + "\n";
                tipo = "text/csv;charset=UTF-8";
                t.getResponseHeaders().add("Last-Modified",
                        java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC).plusDays(diasAFrente)));
            } else if ((c.equals("/app/api/itens/upload") || c.equals("/app/api/arquivos")) && m.equals("POST")) {
                r = recebido(t.getRequestHeaders().getFirst("Content-Type"), corpo);
            } else if (c.equals("/app/api/itens/rodape")) {
                // Texto com a data do jeito do HTTP, que tem espacos, numa hora fixa: so a data muda de um dia para outro.
                r = "Relatorio de itens\nGerado em " + java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(
                        java.time.LocalDate.now().plusDays(diasAFrente).atTime(10, 0).atZone(java.time.ZoneOffset.UTC)) + "\nTotal: " + (defeitos.contains("rodape-total") ? 3 : 2) + "\n";
                tipo = "text/plain;charset=UTF-8";
            } else if (c.equals("/app/api/itens/visitas")) {
                // Um contador que muda a cada chamada, depois de uma data que tem o mesmo numero dentro.
                r = "<item><data>2020-12-01</data><visitas>" + visitas.incrementAndGet() + "</visitas></item>";
                tipo = "application/xml";
            } else if (c.equals("/app/api/itens/pedido") && m.equals("POST")) {
                // O numero do pedido e gerado; a quantidade e de negocio e, na primeira chamada, tem o mesmo valor.
                r = "<pedido><id>" + pedidos.incrementAndGet() + "</id><quantidade>101</quantidade></pedido>";
                tipo = "application/xml";
            } else if (c.equals("/app/api/itens/violacoes") && m.equals("POST")) {
                // Duas regras violadas no mesmo campo saem na ordem de um Set, que muda quando o servico reinicia. Uma so, nao.
                status = 400;
                r = new String(corpo, StandardCharsets.UTF_8).contains("curto") ? "{\"erros\":[\"nome curto\"]}"
                        : ordem.get() % 2 == 0 ? "{\"erros\":[\"nome vazio\",\"nome curto\"]}" : "{\"erros\":[\"nome curto\",\"nome vazio\"]}";
            } else if (c.equals("/app/api/itens/relatorio")) {
                r = "<!doctype html><html><body>Itens: " + (defeitos.contains("pagina") ? 1 : 2) + "</body></html>";
                tipo = "text/html;charset=UTF-8";
            } else if (c.matches("/app/api/itens/eco")) {
                String cli = String.valueOf(t.getRequestHeaders().getFirst("X-Cliente"));
                if (defeitos.contains("campo")) {
                    campo = cli;
                    dormir(3);
                    cli = campo;
                }
                r = "{\"cliente\":\"" + cli + "\"}";
            } else if (c.matches("/app/api/itens/agora")) {
                r = "{\"em\":\"" + (defeitos.contains("formato") ? "ontem" : System.nanoTime() % 900000 + 100000) + "\"}";
            } else if (c.matches("/app/api/itens/cotacao")) {
                // Cliente de outro sistema que poe a data de hoje no caminho e um identificador novo em cada chamada.
                try {
                    HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(outro + "/taxa/" + java.time.LocalDate.now() + "/cotacao?x=" + (defeitos.contains("saida") ? "2" : "1")))
                            .header("X-Request-Id", java.util.UUID.randomUUID().toString()).header("X-Sistema", "itens");
                    r = "{\"de\":" + http.send(b.build(), HttpResponse.BodyHandlers.ofString()).body() + "}";
                } catch (Exception e) {
                    status = 502;
                }
            } else if (c.matches("/app/api/itens/externo.*")) {
                try {
                    String x = defeitos.contains("saida") ? "2" : "1";
                    r = "{\"de\":" + http.send(HttpRequest.newBuilder(URI.create(outro + "/taxa?x=" + x)).header("X-Sistema", "itens")
                            .headers(repassado(t.getRequestHeaders().getFirst("X-Token"))).build(), HttpResponse.BodyHandlers.ofString()).body() + "}";
                } catch (Exception e) {
                    status = 502;
                }
            } else if (c.matches("/app/api/itens/\\d+") && m.equals("GET")) {
                if (defeitos.contains("lento")) {
                    dormir(2500);
                }
                status = c.endsWith("404") || c.endsWith("99") ? 404 : 200;
                r = status == 404 ? "" : defeitos.contains("ordem") ? "{\"preco\":1.50,\"nome\":\"a\"}" : defeitos.contains("numero") ? "{\"nome\":\"a\",\"preco\":1.5}" : "{\"nome\":\"a\",\"preco\":1.50}";
                r = defeitos.contains("gerado") && status == 200 ? r.replaceFirst("^\\{", "{\"codigo\":" + c.replaceAll(".*/", "") + ",") : r;
                r = defeitos.contains("status") && status == 404 ? "{}" : r;
                status = defeitos.contains("status") && status == 404 ? 200 : status;
                if (dia != null && status == 200) {
                    r = r.replaceFirst("}$", ",\"dia\":\"" + dia + "\"}");
                }
            } else if (c.matches("/app/api/itens/\\d+") && m.equals("DELETE")) {
                status = defeitos.contains("vazio") ? 200 : defeitos.contains("estado") && !apagados.add(c) ? 404 : 204;
            } else if (c.matches("/app/api/itens(\\?.*)?") && m.equals("GET")) {
                r = c.contains("{") ? "[\"cru\"]" : defeitos.contains("lista") ? "[]" : "[\"" + (c.contains("?") ? c.replaceAll(".*\\?", "").replace("\"", "") : "") + "\"]";
            } else if (c.matches("/app/api/itens") && m.equals("POST")) {
                String b = new String(corpo, StandardCharsets.UTF_8);
                status = b.contains("campoQueNaoExiste") || !b.startsWith("{") || !b.endsWith("}") ? 500 : b.contains("\"nome\"") ? 201 : 400;
                Matcher chave = Pattern.compile("\"id\":\\s*\"([^\"]*)\"").matcher(b);
                status = status == 201 && defeitos.contains("repetido") && chave.find() && !jaVistos.add("chave " + chave.group(1)) ? 409 : status;
                int numero = status == 201 && defeitos.contains("gerado") ? contador.incrementAndGet() : 1;
                r = status != 201 ? "" : defeitos.contains("gerado") ? "{\"codigo\":" + numero + ",\"nome\":\"a\"}" : "{\"nome\":\"a\",\"doc\":\"529.982.247-25\"}";
                Matcher sala = Pattern.compile("\"salaId\":\\s*(\\d+)").matcher(b);
                if (status == 201 && defeitos.contains("gerado") && sala.find()) {
                    // O numero da sala veio no pedido, e o codigo da situacao nao tem digito: nenhum dos dois muda sozinho.
                    r = r.replaceFirst("}$", ",\"salaId\":" + sala.group(1) + ",\"codigoSituacao\":\"ATIVO\"}");
                }
                if (status == 201) {
                    t.getResponseHeaders().add("Location", (defeitos.contains("location") ? "" : base()) + "/app/api/itens/" + numero);
                    t.getResponseHeaders().add("Set-Cookie", "sessao=abc123; Path=/");
                }
            } else if (c.equals("/health") && m.equals("GET")) {
                r = "{\"outcome\":\"UP\",\"checks\":[]}";
            } else {
                status = defeitos.contains("pagina200") ? 200 : 404;
                if (c.equals("/nao-existe-iso") && defeitos.contains("pagina")) {
                    tipo = "text/html;charset=ISO-8859-1";
                    r = "Error 404: SRVE0190E: Arquivo n\u00e3o localizado: /nao-existe-iso";
                    conjunto = StandardCharsets.ISO_8859_1;
                    t.getResponseHeaders().add("Content-Language", "pt-BR");
                } else if (defeitos.contains("pagina") || defeitos.contains("tomcat")) {
                    tipo = "text/html;charset=UTF-8";
                    r = defeitos.contains("pagina") ? "<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Transitional//EN\">\n<html><head><title>Context Root Not Found</title></head><body>SRVE0255E</body></html>"
                            : "<!doctype html><html lang=\"en\"><head><title>HTTP Status 404 - Not Found</title></head><body><h1>HTTP Status 404 - Not Found</h1></body></html>";
                }
            }
            if (!r.isEmpty()) {
                t.getResponseHeaders().add("Content-Type", tipo);
            }
            if (defeitos.contains("cabecalho")) {
                t.getResponseHeaders().add("X-Novo", "1");
            }
            if (defeitos.contains("liberty")) {
                t.getResponseHeaders().add("X-Powered-By", "Servlet/3.1");
            }
            byte[] b = r.getBytes(conjunto);
            boolean sem = b.length == 0 || m.equals("HEAD");
            t.sendResponseHeaders(status, sem ? -1 : b.length);
            if (!sem) {
                t.getResponseBody().write(b);
            }
            t.close();
        }

        /** O Tomcat 11 do Spring Boot 4.2 sem configuracao: recusa mais de 1000 parametros, mais de 50 partes e cabecalho de parte com mais de 512 bytes. */
        static int limiteDoTomcat(HttpExchange t, byte[] corpo) {
            String q = t.getRequestURI().getRawQuery();
            int parametros = q == null || q.isEmpty() ? 0 : q.split("&", -1).length;
            String tipo = String.valueOf(t.getRequestHeaders().getFirst("Content-Type"));
            String s = new String(corpo, StandardCharsets.ISO_8859_1);
            if (tipo.startsWith("application/x-www-form-urlencoded") && !s.isEmpty()) {
                parametros += s.split("&", -1).length;
            }
            Matcher mb = Pattern.compile("boundary=([^;]+)").matcher(tipo);
            if (tipo.startsWith("multipart/") && mb.find()) {
                int partes = 0;
                for (String p : s.split(Pattern.quote("--" + mb.group(1).trim()))) {
                    int i = p.indexOf("\r\n\r\n");
                    if (i < 0) {
                        continue;
                    }
                    partes++;
                    if (i - 2 > 512) {
                        return 400;
                    }
                }
                if (partes > 50) {
                    return 413;
                }
                parametros += partes;
            }
            return parametros > 1000 ? 400 : 0;
        }

        /** O que o upload recebeu: no multipart, tamanho e resumo de cada parte, pelo nome; no resto, do corpo inteiro. */
        static String recebido(String tipo, byte[] corpo) {
            String t = String.valueOf(tipo);
            Matcher mb = Pattern.compile("boundary=([^;]+)").matcher(t);
            if (!t.startsWith("multipart/") || !mb.find()) {
                return "{\"bytes\":" + corpo.length + ",\"resumo\":\"" + resumo(corpo) + "\"}";
            }
            String s = new String(corpo, StandardCharsets.ISO_8859_1);
            List<String> partes = new ArrayList<>();
            int nomeLongo = 0;
            for (String p : s.split(Pattern.quote("--" + mb.group(1).trim()))) {
                int i = p.indexOf("\r\n\r\n");
                if (i < 0 || p.length() < i + 6) {
                    continue;
                }
                Matcher f = Pattern.compile("filename=\"([^\"]*)\"").matcher(p.substring(0, i));
                if (f.find() && f.group(1).length() > 100) {
                    nomeLongo = Math.max(nomeLongo, f.group(1).length());
                }
                Matcher n = Pattern.compile(" name=\"([^\"]*)\"").matcher(p.substring(0, i));
                byte[] conteudo = p.substring(i + 4, p.length() - 2).getBytes(StandardCharsets.ISO_8859_1);
                partes.add("\"" + (n.find() ? n.group(1) : "?") + "\":{\"bytes\":" + conteudo.length + ",\"resumo\":\"" + resumo(conteudo) + "\"}");
            }
            if (nomeLongo > 0) {
                partes.add("\"nomeLongo\":" + nomeLongo);
            }
            return "{" + String.join(",", partes) + "}";
        }

        static String resumo(byte[] b) {
            try {
                return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(b)).substring(0, 12);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        static void dormir(long ms) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void close() {
            srv.stop(0);
        }
    }

    static final String CASOS = """
        [
          {"id": "ROTA-001-lista", "metodo": "GET", "caminho": "/app/api/itens?nome=a"},
          {"id": "ROTA-001-cru", "metodo": "GET", "caminho": "/app/api/itens?nome={a|b}"},
          {"id": "ROTA-002-ok", "metodo": "POST", "caminho": "/app/api/itens", "cabecalhos": {"Content-Type": "application/json"},
           "corpo": {"nome": "a", "vPeso": 1}, "guarda": {"novo": "cabecalho:location"}},
          {"id": "ROTA-003-eco-a", "metodo": "GET", "caminho": "/app/api/itens/eco", "cabecalhos": {"X-Cliente": "um"}},
          {"id": "ROTA-003-eco-b", "metodo": "GET", "caminho": "/app/api/itens/eco", "cabecalhos": {"X-Cliente": "dois"}},
          {"id": "ROTA-004-ok", "metodo": "DELETE", "caminho": "/app/api/itens/1", "repetir": false},
          {"id": "ROTA-005-ok", "metodo": "GET", "caminho": "/app/api/itens/1"},
          {"id": "ROTA-005-nao-existe", "metodo": "GET", "caminho": "/app/api/itens/404"}
        ]
        """;

    static Path gravado(String nome, Servico antigo) throws Exception {
        return gravado(nome, antigo, CASOS, 8);
    }

    static Path gravado(String nome, Servico antigo, String casos, int quantos) throws Exception {
        Path p = projeto(nome);
        rodar(p, "Inventario");
        escrever(p.resolve(MUDANCA + "/contrato/casos.json"), casos);
        Saida s = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
        espera(nome + ": gravar os casos", s, 0, quantos + " gravados, 0 ja existiam, 0 com problema");
        return p;
    }

    // -------------------------------------------------------------- inventario

    static void inventario() throws Exception {
        Path p = projeto("inventario");
        Saida s = rodar(p, "Inventario");
        espera("inventario: conta as rotas", s, 0, "Rotas: 5.");
        String j = Files.readString(p.resolve(MUDANCA + "/inventario.json"));
        for (String r : List.of("/app/api/itens/{id}", "/app/api/itens/eco", "\"caminho\": \"/app/api/itens\"")) {
            certo("inventario: resolve contexto, ApplicationPath e constante em " + r, j.contains(r), j);
        }
        for (String c : List.of("A1", "A3", "A4", "A5", "A6", "A8", "A9", "B1", "B3", "B5", "C1", "C3", "D1", "D2", "D3", "D6", "F1", "F2", "F3", "F11", "G2", "G3", "G4")) {
            certo("inventario: sinal " + c, s.texto.matches("(?s).*Sinais: .*\\b" + c + "\\b.*"), s.texto);
        }
        certo("inventario: campo de endpoint e formatador em classe por chamada sao A1", j.contains("ItemResource.cliente") && j.contains("Servico.f"), j);
        certo("inventario: dependencia injetada nao e A1", !j.contains("ItemResource.servico"), j);
        certo("inventario: valores do enum vao para o parametro", j.replaceAll("\\s", "").contains("\"valores\":[\"AZUL\",\"VERDE\"]"), j);

        trocar(p.resolve("src/main/java/ex/ItemResource.java"), "@GET @Path(\"eco\")", "@GET @Path(\"aaa\") public String novo() { return \"\"; }\n    @GET @Path(\"ecos\")");
        s = rodar(p, "Inventario");
        espera("inventario: rota que sumiu", s, 0, "SUMIU: ROTA-003 GET /app/api/itens/eco");
        j = Files.readString(p.resolve(MUDANCA + "/inventario.json"));
        certo("inventario: codigo nao muda quando entra rota nova", Pattern.compile("\"id\": \"ROTA-001\",\\s*\"verbo\": \"GET\",\\s*\"caminho\": \"/app/api/itens\"").matcher(j).find(), j);

        escrever(p.resolve(MUDANCA + "/rotas-extra.json"), "[{\"verbo\": \"GET\", \"caminho\": \"/app/saude\", \"onde\": \"web.xml:3\", \"motivo\": \"servlet\"}]");
        s = rodar(p, "Inventario");
        espera("inventario: rota declarada a mao", s, 0, "Rotas: 7.");
        escrever(p.resolve(MUDANCA + "/rotas-extra.json"), "[{\"verbo\": \"GET\", \"caminho\": \"/app/saude\"}]");
        certo("inventario: rota a mao sem motivo e recusada", rodar(p, "Inventario").codigo != 0, "aceitou");
        Files.delete(p.resolve(MUDANCA + "/rotas-extra.json"));

        Path src = p.resolve("src/main/java/ex");
        escrever(src.resolve("Contrato2.java"), "package ex;\nimport javax.ws.rs.*;\npublic interface Contrato2 { @PURGA @Path(\"x/{a: [0-9]+}\") String x(@PathParam(\"a\") String a); }\n");
        escrever(src.resolve("PURGA.java"), "package ex;\n@javax.ws.rs.HttpMethod(\"PURGE\") public @interface PURGA { }\n");
        escrever(src.resolve("Impl.java"), "package ex;\n@javax.ws.rs.Path(\"impl\") public class Impl implements Contrato2 { public String x(String a) { return a; } }\n");
        escrever(src.resolve("Sub.java"), "package ex;\npublic class Sub { @javax.ws.rs.GET public String s() { return null; } }\n");
        escrever(src.resolve("Pai.java"), "package ex;\n@javax.ws.rs.Path(\"pai\") public class Pai { @javax.ws.rs.Path(\"sub\") public Sub sub() { return new Sub(); } }\n");
        escrever(src.resolve("S.java"), "package ex;\n@javax.servlet.annotation.WebServlet(\"/s\") public class S extends javax.servlet.http.HttpServlet { }\n");
        escrever(p.resolve("src/main/webapp/ajuda.html"), "oi");
        s = rodar(p, "Inventario");
        espera("inventario: avisa o que nao enxerga", s, 0, "entrada HTTP fora do JAX-RS", "arquivo(s) que o servidor entrega direto de src/main/webapp");
        j = Files.readString(p.resolve(MUDANCA + "/inventario.json"));
        certo("inventario: rota aberta por outra classe entra com o caminho inteiro", j.contains("(aberta por Pai.sub)"), j);
        certo("inventario: verbo proprio e anotacao na interface", j.contains("\"PURGE\"") && j.contains("/app/api/impl/x/{a: [0-9]+}"), j);

        Path lib = Files.createDirectories(raiz.resolve("lib"));
        escrever(lib.resolve("src/javax/ws/rs/Path.java"), "package javax.ws.rs;\n@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME) public @interface Path { String value(); }\n");
        escrever(lib.resolve("src/lib/Usa.java"), "package lib;\n@javax.ws.rs.Path(\"x\") public class Usa { }\n");
        ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", lib.toString(), "-nowarn", lib.resolve("src/javax/ws/rs/Path.java").toString(), lib.resolve("src/lib/Usa.java").toString());
        Path jar = Files.createDirectories(p.resolve("target/libs")).resolve("lib-antiga-1.0.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            z.putNextEntry(new ZipEntry("lib/Usa.class"));
            z.write(Files.readAllBytes(lib.resolve("lib/Usa.class")));
        }
        rodar(p, "Inventario", "--jars", "target/libs");
        String md = Files.readString(p.resolve(MUDANCA + "/inventario.md"));
        certo("inventario: lib presa ao javax", md.contains("lib-antiga-1.0.jar") && md.contains("javax.ws.rs"), md);
        Path vazio = Files.createDirectories(raiz.resolve("vazio"));
        espera("inventario: projeto sem Java", rodar(vazio, "Inventario"), 0, "Rotas: 0.", "Nenhum arquivo Java");
        certo("inventario: opcao errada", rodar(p, "Inventario", "--nada", "x").codigo == 2, "aceitou");
    }

    // ---------------------------------------------------------------- contrato

    static void contrato() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("rascunho");
            rodar(p, "Inventario");
            espera("sugerir: rascunho de cada rota", rodar(p, "Contrato", "sugerir"), 1, "5 rascunhos e 0 variacoes");
            espera("gravar: recusa rascunho", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 1, "RASCUNHO ROTA-001-ok");

            p = gravado("contrato", antigo);
            Path m = p.resolve(MUDANCA);
            Path semGravacao = copiar(p, raiz.resolve("sem-antigo"));
            apagar(semGravacao.resolve(MUDANCA + "/contrato/respostas"));
            espera("gravar: sem o antigo no ar, para antes de gravar", rodar(semGravacao, "Contrato", "gravar", "--base", "http://127.0.0.1:1"), 2, "Ninguem atende em http://127.0.0.1:1", "Nada foi gravado");
            espera("gravar: avisa dado pessoal sem mostrar", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-002-ok"), 0, "cara de CPF");
            certo("gravar: esconde o valor do cookie", Files.readString(m.resolve("contrato/respostas/ROTA-002-ok.json")).contains("sessao=[VALOR]"), "mostrou");
            espera("comparar: igual", rodar(p, "Contrato", "comparar", "--base", novo.base()), 0, "VEREDITO: IGUAL (8 casos)", "0 diferentes");
            espera("gravar: segunda vez nao regrava", rodar(p, "Contrato", "gravar", "--base", novo.base()), 0, "0 gravados, 8 ja existiam");

            Map<String, String> defeitos = Map.of("status", "status em status: 404 -> 200", "numero", "escrita do numero", "cabecalho", "cabecalho a mais", "location", "cabecalho:location",
                    "lista", "tamanho da lista", "vazio", "204 -> 200");
            for (Map.Entry<String, String> d : defeitos.entrySet()) {
                novo.defeitos.add(d.getKey());
                espera("comparar: acha o defeito " + d.getKey(), rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "DIFERENTE", d.getValue());
                novo.defeitos.clear();
            }
            novo.defeitos.add("ordem");
            espera("comparar: ordem dos campos so avisa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "Atencao: 1");
            espera("comparar: ordem dos campos reprova no modo estrito", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--estrito"), 1, "ordem dos campos");
            novo.defeitos.clear();
            novo.defeitos.add("campo");
            espera("comparar: campo compartilhado passa em sequencia", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "IGUAL");
            espera("comparar: campo compartilhado reprova com chamadas juntas", rodar(p, "Contrato", "comparar", "--base", novo.base()), 1, "chamadas ao mesmo tempo)", "ROTA-003-eco");
            novo.defeitos.clear();
            espera("comparar: so uma parte nao conta como completo", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "ROTA-005-*"), 0, "IGUAL NA PARTE COMPARADA (2 casos)");
            certo("comparar: relatorio parcial fica separado", Files.exists(m.resolve("relatorios/comparacao-parcial.md")), "nao existe");
            espera("comparar: filtro que nao acha nada", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "ROTA-777-*"), 1, "INCOMPLETO");
            espera("comparar: servico fora do ar", rodar(p, "Contrato", "comparar", "--base", "http://127.0.0.1:1", "--juntas", "0"), 1, "sem resposta: ninguem atende nesse endereco");

            espera("sugerir: variacoes", rodar(p, "Contrato", "sugerir"), 0, "0 rascunhos e ");
            String casos = Files.readString(m.resolve("contrato/casos.json"));
            for (String v : List.of("ROTA-001-v-sem-nome", "ROTA-001-v-repetido-nome", "ROTA-001-v-virgula-tag", "ROTA-001-v-um-ativo", "ROTA-001-v-caixa-cor", "ROTA-001-v-vazio-pagina",
                    "ROTA-002-v-campo-desconhecido", "ROTA-002-v-outro-charset", "ROTA-002-v-json-quebrado", "ROTA-002-v-nulo-vpeso", "ROTA-002-v-sem-nome", "ROTA-003-v-sem-x-cliente", "ROTA-005-v-invalido-id",
                    "GERAL-v-barra-final", "GERAL-v-caractere-cru", "GERAL-v-metodo-errado", "GERAL-v-cabecalho-grande", "GERAL-v-wadl")) {
                certo("sugerir: tem " + v, casos.contains("\"" + v + "\""), "faltou");
            }
            espera("sugerir: rodar de novo nao repete", rodar(p, "Contrato", "sugerir"), 0, "0 rascunhos e 0 variacoes");
            espera("gravar: variacoes", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 0, " 8 ja existiam, 0 com problema");
            espera("comparar: variacoes iguais", rodar(p, "Contrato", "comparar", "--base", novo.base()), 0, "VEREDITO: IGUAL");

            espera("cobertura: completa", rodar(p, "Contrato", "cobertura"), 0, "Rotas sem caso: 0");
            Path log = escrever(p.resolve("target/acesso.log"), "10.0.0.1 - - [24/Dec/2026:10:00:00 -0300] \"GET /app/api/itens/77 HTTP/1.1\" 503 12\n"
                    + "10.0.0.1 - - [24/Dec/2026:10:00:01 -0300] \"GET /app/relatorio/52998224725 HTTP/1.1\" 200 12\nlinha qualquer\n");
            Saida s = rodar(p, "Contrato", "cobertura", "--log", log.toString());
            espera("cobertura: log mostra rota de fora e status nunca gravado", s, 1, "FORA DO INVENTARIO", "/app/relatorio/{}", "503 (1) NUNCA GRAVADO");
            certo("cobertura: nao mostra o trecho variavel do log", !s.texto.contains("52998224725"), s.texto);
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"ROTA-005-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/1\"}]");
            espera("cobertura: rota sem caso", rodar(p, "Contrato", "cobertura"), 1, "SEM CASO", "Rotas sem caso: 4");
            espera("comparar: caso tirado da lista reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "saiu do arquivo de casos");
        }
    }

    static final String MUDAM = """
        [
          {"id": "GERAL-movimentos", "metodo": "GET", "caminho": "/app/api/itens/movimentos"},
          {"id": "GERAL-ficha", "metodo": "GET", "caminho": "/app/api/itens/ficha"},
          {"id": "GERAL-lanca", "metodo": "POST", "caminho": "/app/api/itens/movimentos", "repetir": false},
          {"id": "GERAL-movimentos-depois", "metodo": "GET", "caminho": "/app/api/itens/movimentos"}
        ]
        """;

    /** Servico que guarda dado: a consulta do comeco responde outra coisa depois dos casos que gravam, e isso nao e mistura. */
    static void mudaDepois() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico(); Servico outro = new Servico(); Servico parte = new Servico(); Servico nada = new Servico()) {
            Path p = gravado("muda", antigo, MUDAM, 4);
            Path r = p.resolve(MUDANCA + "/contrato/respostas");
            certo("muda depois: a gravacao marca a consulta que mudou", Files.readString(r.resolve("GERAL-movimentos.json")).contains("\"mudaDepois\": true"), Files.readString(r.resolve("GERAL-movimentos.json")));
            certo("muda depois: a que ja veio depois da escrita nao e marcada", Files.readString(r.resolve("GERAL-movimentos-depois.json")).contains("\"mudaDepois\": false"), "marcou");
            certo("muda depois: a que nao muda nao e marcada", Files.readString(r.resolve("GERAL-ficha.json")).contains("\"mudaDepois\": false"), "marcou");
            espera("muda depois: a rodada ao mesmo tempo passa", rodar(p, "Contrato", "comparar", "--base", novo.base()), 0, "VEREDITO: IGUAL (4 casos)", "0 diferentes. 1 caso traz outro dado depois dos casos que gravam, como no antigo");
            outro.defeitos.add("sobra");
            espera("muda depois: dado que sobra e fica igual na segunda vez passa na sequencia", rodar(p, "Contrato", "comparar", "--base", outro.base(), "--juntas", "0"), 0, "IGUAL");
            outro.movimentos.remove(1);
            outro.jaVistos.clear();
            espera("muda depois: dado que sobra e fica igual na segunda vez reprova no fim", rodar(p, "Contrato", "comparar", "--base", outro.base()), 1,
                    "GERAL-ficha: campo a mais", "1 caso respondeu certo na primeira vez e diferente na segunda", "GERAL-ficha. Pode ser dado que sobra");
            // Gravacao feita em duas partes: a ferramenta nao sabe se o antigo muda, reprova e diz o que fazer.
            Path q = gravado("muda-parte", parte, MUDAM.replaceFirst("(?s),\\s*\\{\"id\": \"GERAL-lanca\".*", "]"), 2);
            escrever(q.resolve(MUDANCA + "/contrato/casos.json"), MUDAM);
            espera("muda depois: gravar o que falta, com aviso de que so a gravacao completa marca", rodar(q, "Contrato", "gravar", "--base", parte.base()), 0,
                    "2 gravados, 2 ja existiam", "AVISO: gravacao parcial", "--regravar '*'");
            espera("muda depois: o conferir cobra a gravacao completa", rodar(q, "Espec", "conferir"), 1,
                    "FALTA: ha casos que gravam, e a linha de base precisa vir de uma gravacao completa, do estado do comeco: 3 casos foram gravados sem a segunda volta",
                    "GERAL-movimentos, GERAL-ficha, GERAL-movimentos-depois", "--regravar '*'", "AVISO: falta a reprise");
            espera("muda depois: sem a marca, reprova e manda gravar tudo", rodar(q, "Contrato", "comparar", "--base", nada.base()), 1, "GERAL-movimentos: tamanho da lista", "rode gravar --regravar '*'");
            // A reprise ensaia a rodada final contra o antigo e acha a marca que falta antes da aprovacao, com o comando certo.
            parte.movimentos.remove(1);
            rodar(q, "Contrato", "comparar", "--base", parte.base(), "--reprise");
            espera("muda depois: a reprise acha a marca que falta, antes da aprovacao", rodar(q, "Espec", "conferir"), 1,
                    "FALTA: a reprise mostrou caso que responde outro dado depois dos casos que gravam e nao tem a marca na gravacao: GERAL-movimentos", "--regravar '*'");
            parte.movimentos.remove(1);
            nada.movimentos.remove(1);
            espera("muda depois: gravar tudo de novo", rodar(q, "Contrato", "gravar", "--base", parte.base(), "--regravar", "*"), 0, "4 gravados", "1 caso responde outro dado depois dos casos que gravam");
            espera("muda depois: com a marca, passa", rodar(q, "Contrato", "comparar", "--base", nada.base()), 0, "VEREDITO: IGUAL (4 casos)");
            Saida cf = rodar(q, "Espec", "conferir");
            certo("muda depois: com a gravacao completa, o conferir nao cobra a gravacao completa", !cf.texto.contains("gravacao completa, do estado do comeco"), fim(cf.texto));
            // Gravar de novo so um caso que grava: ele viu outro estado do banco, e o conferir cobra a gravacao completa de novo.
            parte.movimentos.remove(1);
            rodar(q, "Contrato", "gravar", "--base", parte.base(), "--regravar", "GERAL-lanca");
            espera("muda depois: gravar de novo so uma parte cobra a gravacao completa", rodar(q, "Espec", "conferir"), 1,
                    "a ultima gravacao foi so de uma parte dos casos, e eles viram outro estado do banco que o da comparacao");
        }
        // O novo que nao grava: a consulta do comeco tem a marca, e no novo ela continua igual depois da escrita. Sem caso que leia
        // de volta o que foi gravado, so a marca mostra isso.
        try (Servico velho = new Servico(); Servico semGravar = new Servico("nao-grava"); Servico bom = new Servico()) {
            Path s = gravado("muda-sem-leitura", velho, MUDAM.replaceFirst(",\\s*\\{\"id\": \"GERAL-movimentos-depois\"[^}]*}", ""), 3);
            espera("muda depois: o novo que nao grava reprova", rodar(s, "Contrato", "comparar", "--base", semGravar.base()), 1,
                    "Depois dos casos que gravam: 1 caso responde igual ao comeco, e no antigo mudava: GERAL-movimentos", "VEREDITO: DIFERENTE (1 caso nao muda depois dos casos que gravam");
            espera("muda depois: o novo que grava passa", rodar(s, "Contrato", "comparar", "--base", bom.base()), 0, "VEREDITO: IGUAL (3 casos)");
        }
        // A segunda volta usa as regras de ruido: o valor que muda com o tempo, coberto por regra, nao marca o caso.
        try (Servico velho = new Servico()) {
            String doisCasos = "[{\"id\": \"GERAL-minuto\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/minuto\"},\n"
                    + " {\"id\": \"GERAL-lanca\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/movimentos\", \"repetir\": false}]\n";
            Path s = gravado("muda-minuto", velho, doisCasos, 2);
            Path rr = s.resolve(MUDANCA + "/contrato/respostas/GERAL-minuto.json");
            certo("muda depois: sem regra, o valor que muda com o tempo marca o caso", Files.readString(rr).contains("\"mudaDepois\": true"), Files.readString(rr));
            escrever(s.resolve(MUDANCA + "/contrato/ruido.json"), "[{\"caso\": \"GERAL-minuto\", \"onde\": \"$.minuto\", \"formato\": \"^\\\\d+$\", \"motivo\": \"minuto do relogio\"}]\n");
            espera("muda depois: gravar de novo com a regra", rodar(s, "Contrato", "gravar", "--base", velho.base(), "--regravar", "*"), 0, "2 gravados");
            certo("muda depois: com a regra, a segunda volta nao marca", Files.readString(rr).contains("\"mudaDepois\": false"), Files.readString(rr));
        }
        // Um banco em cada servico: a escrita so roda no novo, e o antigo de agora nao a ve. As consultas que mudam com ela valem contra a gravacao.
        try (Servico velho = new Servico(); Servico vivo = new Servico(); Servico novo = new Servico(); Servico semGravar = new Servico("nao-grava")) {
            Path s = gravado("muda-dois-bancos", velho, MUDAM, 4);
            espera("muda depois: com um banco em cada servico, a consulta que muda vale contra a gravacao", rodar(s, "Contrato", "comparar", "--base", novo.base(), "--antigo", vivo.base(),
                    "--juntas", "0"), 0, "Antigo ao vivo: 1 casos comparados com " + vivo.base() + " agora; 0 mudaram",
                    "2 consultas que mudam com os casos que gravam valeram contra a gravacao", "VEREDITO: IGUAL (4 casos)");
            espera("muda depois: com o antigo ao vivo, o novo que nao grava continua reprovando", rodar(s, "Contrato", "comparar", "--base", semGravar.base(), "--antigo", vivo.base(),
                    "--juntas", "0"), 1, "REPROVA GERAL-movimentos-depois");
        }
        // Sem caso que grava, nada marca a consulta: se o antigo recebeu escrita de outra rodada, o comparar explica.
        try (Servico velho = new Servico(); Servico vivo = new Servico(); Servico novo = new Servico()) {
            Path s = gravado("muda-antigo-usado", velho, MUDAM.replaceFirst("(?s),\\s*\\{\"id\": \"GERAL-lanca\".*", "]"), 2);
            vivo.movimentos.add("de outra rodada");
            espera("muda depois: o antigo com escrita de outra rodada e explicado", rodar(s, "Contrato", "comparar", "--base", novo.base(), "--antigo", vivo.base(), "--juntas", "0"), 1,
                    "1 caso bate com a gravacao e nao com o antigo de agora: GERAL-movimentos.", "(no fim, --so-gravacao)");
        }
    }

    static void regras() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = gravado("regras", antigo);
            Path m = p.resolve(MUDANCA);
            Path casos = m.resolve("contrato/casos.json");
            // desvios
            novo.defeitos.add("status");
            Files.copy(MODELOS.resolve("desvios.md"), m.resolve("desvios.md"));
            String linha = "| DESVIO-01 | ROTA-005-nao-existe | status | 404 | 200 | combinado | %s | 24/12/2026 |\n";
            String resto = "| DESVIO-02 | ROTA-005-nao-existe | corpo | (vazio) | `{}` | combinado | Ana Souza | 24/12/2026 |\n| DESVIO-03 | ROTA-005-* | cabecalho:content-type | (ausente) | `application/json` | combinado | Ana Souza | 24/12/2026 |\n";
            Files.writeString(m.resolve("desvios.md"), Files.readString(MODELOS.resolve("desvios.md")) + String.format(linha, "") + resto);
            espera("desvios: sem nome nao vale", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "NAO VALE DESVIO-01");
            Files.writeString(m.resolve("desvios.md"), Files.readString(MODELOS.resolve("desvios.md")) + String.format(linha, "Ana Souza") + resto);
            espera("desvios: aceito por uma pessoa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "3 diferencas aceitas");
            trocar(m.resolve("desvios.md"), "| 404 | 200 |", "| 404 | 204 |");
            espera("desvios: o valor precisa ser o que foi aceito", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "404 -> 200");
            trocar(m.resolve("desvios.md"), "| status | 404 | 204 |", "| * | 404 | 200 |");
            espera("desvios: lugar aberto e recusado", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "lugar exato");
            Files.delete(m.resolve("desvios.md"));
            novo.defeitos.clear();

            // ruido
            Files.writeString(casos, CASOS.replace("[\n  {\"id\": \"ROTA-001-lista\"", "[\n  {\"id\": \"GERAL-agora\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/agora\"},\n  {\"id\": \"ROTA-001-lista\""));
            espera("ruido: sugere a regra", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 0, "1 lugares mudaram");
            espera("ruido: sem regra reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "$.em");
            Path ruido = m.resolve("contrato/ruido.json");
            Files.writeString(ruido, "[{\"caso\": \"*\", \"onde\": \"$.em\", \"formato\": \".*\", \"motivo\": \"relogio\"}]");
            espera("ruido: formato que aceita tudo e recusado", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "aceita qualquer valor");
            Files.writeString(ruido, "[{\"caso\": \"*\", \"onde\": \"$.em\", \"formato\": \"^\\\\d{6}$\", \"motivo\": \"\"}]");
            espera("ruido: sem motivo e recusado", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "sem motivo");
            Files.writeString(ruido, "[{\"caso\": \"*\", \"onde\": \"$.em\", \"formato\": \"^\\\\d{6}$\", \"motivo\": \"relogio\"}]");
            espera("ruido: valor com o mesmo desenho passa", rodar(p, "Contrato", "comparar", "--base", novo.base()), 0, "IGUAL");
            novo.defeitos.add("formato");
            espera("ruido: valor com outro desenho reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "formato em $.em");
            novo.defeitos.clear();

            // casos
            String bons = Files.readString(casos);
            Files.writeString(casos, bons.replace("itens/1\", \"repetir\": false", "itens/2\", \"repetir\": false"));
            espera("casos: editado depois de gravado", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "o caso mudou depois de gravado");
            espera("gravar: avisa o caso editado", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 1, "MUDOU   ROTA-004-ok");
            espera("gravar: regrava so o pedido", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-004-ok"), 0, "1 gravados, 8 ja existiam");
            Files.writeString(casos, bons.replace("ROTA-004-ok", "ROTA-005-apaga"));
            espera("casos: codigo de outra rota", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "e a ROTA-004");
            Files.writeString(casos, bons.replace("{\"X-Cliente\": \"um\"}", "{\"Authorization\": \"Bearer abc\"}"));
            espera("casos: credencial escrita no arquivo", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "Authorization escrito no arquivo");
            Files.writeString(casos, bons.replace("{\"X-Cliente\": \"um\"}", "{\"X-Cliente\": \"${env:NAO_DEFINIDA_AQUI}\"}"));
            espera("casos: variavel de ambiente que falta", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-003-eco-a"), 2,
                    "Falta a variavel de ambiente que os casos usam: NAO_DEFINIDA_AQUI (1 caso)");
            Files.writeString(casos, bons.replace("{\"X-Cliente\": \"dois\"}", "{\"X-Cliente\": [\"dois\", \"tres\"]}"));
            espera("casos: cabecalho repetido", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-003-eco-b,ROTA-004-ok"), 0, "2 gravados");
            Files.writeString(casos, bons);

            // linha de base
            Path r = m.resolve("contrato/respostas/ROTA-005-ok.json");
            String certo = Files.readString(r);
            Files.writeString(r, certo.replace("1.50", "1.51"));
            espera("linha de base: gravacao alterada", rodar(p, "Contrato", "comparar", "--base", novo.base()), 2, "ROTA-005-ok.json foi alterado");
            espera("linha de base: conferir acusa", rodar(p, "Contrato", "conferir"), 2, "foi alterado");
            Files.writeString(r, certo.replace("\n", "\r\n"));
            espera("linha de base: fim de linha do Windows nao conta", rodar(p, "Contrato", "conferir"), 0, "integra");
            Files.delete(r);
            espera("linha de base: gravacao apagada", rodar(p, "Contrato", "conferir"), 2, "sumiu");
        }
    }

    static void saidas() throws Exception {
        HttpServer taxa = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        taxa.createContext("/", t -> {
            byte[] b = (t.getRequestURI().toString().contains("x=1") ? "0.5" : "0.7").getBytes();
            t.sendResponseHeaders(200, b.length);
            t.getResponseBody().write(b);
            t.close();
        });
        taxa.start();
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("saidas");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"GERAL-externo\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\", \"repetir\": false}]");
            int porta = livre();
            Process espiao = processo(p, "Contrato", "espiao", "--porta", "" + porta, "--destino", "http://127.0.0.1:" + taxa.getAddress().getPort(), "--nome", "taxas").redirectErrorStream(true).start();
            abriu(porta);
            antigo.outro = "http://127.0.0.1:" + porta;
            espera("espiao: grava com o servico antigo", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--espiao", antigo.outro), 0, "GRAVADO GERAL-externo: 200");
            espiao.destroy();
            espiao.waitFor();
            String s = Files.readString(m.resolve("contrato/saidas-taxas.json"));
            certo("espiao: guarda caso, chamada e resposta", s.contains("\"GERAL-externo\"") && s.contains("/taxa?x=1") && s.contains("0.5"), s);
            falhasDoVizinho(taxa);
            for (String defeito : List.of("", "saida")) {
                novo.defeitos.clear();
                if (!defeito.isEmpty()) {
                    novo.defeitos.add(defeito);
                }
                int outra = livre();
                espiao = processo(p, "Contrato", "espiao", "--porta", "" + outra, "--repetir", "--nome", "taxas").redirectErrorStream(true).start();
                abriu(outra);
                novo.outro = "http://127.0.0.1:" + outra;
                Saida c = rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro);
                espiao.destroy();
                espiao.waitFor();
                Saida o = rodar(p, "Contrato", "comparar-saidas", "--nome", "taxas");
                if (defeito.isEmpty()) {
                    espera("espiao: repete a resposta gravada para o novo", c, 0, "IGUAL (1 casos)");
                    espera("comparar-saidas: iguais", o, 0, "IGUAL (1 casos)");
                } else {
                    espera("comparar-saidas: acha a chamada diferente", o, 1, "chamada a menos", "chamada a mais");
                }
            }
        } finally {
            taxa.stop(0);
        }
    }

    /** O erro do outro sistema muda a resposta para quem chama. O espiao simula a falha pelo nome do caso, sem mexer no outro sistema. */
    static void falhasDoVizinho(HttpServer taxa) throws Exception {
        List<Process> ligados = new ArrayList<>();
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("vizinho-falha");
            Path casos = p.resolve(MUDANCA).resolve("contrato/casos.json");
            rodar(p, "Inventario");
            String caso = "{\"id\": \"%s\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\", \"repetir\": false}";
            escrever(casos, "[" + caso.formatted("ROTA-005-ok") + "]");
            rodar(p, "Contrato", "sugerir");
            certo("vizinho: sem chamada gravada, nenhuma falha e pedida", !Files.readString(casos).contains("vizinho"), Files.readString(casos));
            escrever(casos, "[" + caso.formatted("ROTA-005-ok") + "]");
            antigo.outro = espiao(p, ligados, "--destino", "http://127.0.0.1:" + taxa.getAddress().getPort());
            espera("vizinho: grava a rota que chama outro sistema", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--espiao", antigo.outro), 0, "GRAVADO ROTA-005-ok: 200");
            rodar(p, "Contrato", "sugerir");
            String sugeridos = Files.readString(casos);
            certo("vizinho: a rota que chama outro sistema ganha os tres casos de falha", Stream.of("404", "500", "vazio").allMatch(x -> sugeridos.contains("\"ROTA-005-v-vizinho-" + x + "\"")), sugeridos);
            escrever(casos, "[" + Stream.of("ok", "v-vizinho-404", "v-vizinho-500", "v-vizinho-vazio").map(x -> caso.formatted("ROTA-005-" + x)).collect(Collectors.joining(",")) + "]");
            rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--espiao", antigo.outro);
            String s = Files.readString(p.resolve(MUDANCA).resolve("contrato/saidas-cotacao.json"));
            certo("vizinho: o espiao responde a falha no lugar do outro sistema", vezes(s, "simulado pelo espiao") == 2 && vezes(s, "0.5") == 1 && s.contains("404") && s.contains("500"), s);
            Files.writeString(p.resolve(MUDANCA).resolve("contrato/saidas-cotacao.json"), s.replace("\"ROTA-005-v-vizinho-500\"", "\"ROTA-005-ok\""));
            espera("vizinho: caso de falha que nao chegou ao outro sistema nao vale", rodar(p, "Contrato", "sugerir", "--faltam"), 1, "ROTA-005-v-vizinho-500 nao chegou a chamar");
            Files.writeString(p.resolve(MUDANCA).resolve("contrato/saidas-cotacao.json"), s);
            novo.outro = espiao(p, ligados, "--repetir");
            espera("vizinho: a comparacao repete as mesmas falhas", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro), 0, "IGUAL (4 casos)");
        } finally {
            ligados.forEach(Process::destroy);
        }
        tokenRepassado(taxa);
    }

    /** O token que chega no pedido e segue para outro sistema: o valor nao fica gravado, e o token trocado, cortado ou esquecido reprova. */
    static void tokenRepassado(HttpServer taxa) throws Exception {
        List<Process> ligados = new ArrayList<>();
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("token-repassado");
            Path contrato = p.resolve(MUDANCA).resolve("contrato");
            rodar(p, "Inventario");
            escrever(contrato.resolve("casos.json"), "[{\"id\": \"GERAL-token\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\", \"cabecalhos\": {\"X-Token\": \"${base64:ISO-8859-1:0001JOÃO  }\"}},"
                    + "{\"id\": \"GERAL-sem-token\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\"}]");
            antigo.outro = espiao(p, ligados, "--destino", "http://127.0.0.1:" + taxa.getAddress().getPort());
            espera("token repassado: grava", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--espiao", antigo.outro), 0, "GRAVADO GERAL-token: 200");
            String s = Files.readString(contrato.resolve("saidas-cotacao.json"));
            String valor = java.util.Base64.getEncoder().encodeToString("0001JOÃO  ".getBytes(StandardCharsets.ISO_8859_1));
            certo("token repassado: a gravacao diz que e o mesmo do pedido, sem o valor", vezes(s, "[REMOVIDO, igual ao X-Token do pedido]") == 1 && !s.contains(valor), s);
            novo.outro = espiao(p, ligados, "--repetir");
            rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro, "--juntas", "0");
            espera("token repassado: o mesmo token passa", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 0, "IGUAL (2 casos)");
            for (String defeito : List.of("token-trocado", "token-esquecido")) {
                novo.defeitos.add(defeito);
                espera("token repassado: a resposta nao mostra o " + defeito, rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro, "--juntas", "0"), 0, "IGUAL (2 casos)");
                espera("token repassado: a chamada mostra o " + defeito, rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 1, "REPROVA GERAL-token", "x-token");
                novo.defeitos.remove(defeito);
            }
        } finally {
            ligados.forEach(Process::destroy);
        }
    }

    static int livre() throws IOException {
        try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    static void abriu(int porta) throws Exception {
        for (int i = 0; i < 100; i++) {
            try (java.net.Socket s = new java.net.Socket("127.0.0.1", porta)) {
                return;
            } catch (IOException e) {
                Thread.sleep(100);
            }
        }
        throw new IllegalStateException("o espiao nao abriu a porta " + porta);
    }

    // ----------------------------------------------------------- especificacao

    static String resumo(Path m) throws Exception {
        try (URLClassLoader cl = new URLClassLoader(new java.net.URL[] {classes.toUri().toURL()}, null)) {
            var f = cl.loadClass("Espec").getDeclaredMethod("resumo", Path.class);
            f.setAccessible(true);
            return (String) f.invoke(null, m);
        }
    }

    /** O que uma pessoa faria no terminal. So os testes escrevem este arquivo assim. */
    static void aprovar(Path m) throws Exception {
        Files.writeString(m.resolve("aprovacao.md"), "# Aprovacao\n\n- Aprovado por: Ana Souza\n- Data: 2026-12-24\n- Resumo: " + resumo(m) + "\n");
    }

    /** O mesmo, com a linha que o aprovar grava depois de conferir o antigo. */
    static void aprovar(Path m, String antigo) throws Exception {
        Files.writeString(m.resolve("aprovacao.md"), "# Aprovacao\n\n- Aprovado por: Ana Souza\n- Data: 2026-12-24\n- Linha de base conferida contra " + antigo
                + ": IGUAL NA PARTE COMPARADA (20 casos)\n- Resumo: " + resumo(m) + "\n");
    }

    /** O git sem depender da configuracao da maquina. */
    static Saida git(Path dir, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of("git", "-c", "user.name=Teste", "-c", "user.email=teste@exemplo.invalid", "-c", "commit.gpgsign=false",
                "-c", "init.defaultBranch=main", "-c", "core.autocrlf=false"));
        c.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true);
        b.environment().put("GIT_CONFIG_NOSYSTEM", "1");
        Process pr = b.start();
        pr.getOutputStream().close();
        String t = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Saida(pr.waitFor(), t);
    }

    /** O merge do pull request da especificacao: tudo vai para a main, e o implementador trabalha em outra branch. */
    static void juntarNaMain(Path p) throws Exception {
        if (!Files.isDirectory(p.resolve(".git"))) {
            git(p, "init", "-q");
        }
        git(p, "checkout", "-q", "main");
        git(p, "add", "-A");
        git(p, "commit", "-q", "-m", "especificacao aprovada");
        git(p, "checkout", "-q", "-B", "trabalho");
    }

    static String sha256(String s) throws Exception {
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(s.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)));
    }

    /** O que o sha256sum faria: refaz o manifesto depois de mexer na gravacao. */
    static void refazerManifesto(Path respostas) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (Stream<Path> s = Files.list(respostas)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".json")).sorted(Comparator.comparing(x -> x.getFileName().toString())).toList()) {
                sb.append(sha256(Files.readString(f))).append("  ").append(f.getFileName()).append("\n");
            }
        }
        Files.writeString(respostas.resolve("MANIFESTO.sha256"), sb.toString());
    }

    /** Marca as gravacoes como feitas com o espiao ligado, como o gravar faz quando roda com --espiao. */
    static void comEspiao(Path m, String arquivo) throws Exception {
        Path respostas = m.resolve("contrato/respostas");
        try (Stream<Path> s = Files.list(respostas)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".json")).toList()) {
                Files.writeString(f, Files.readString(f).replaceFirst("\\{", "{\"espioes\": [\"" + arquivo + "\"], "));
            }
        }
        refazerManifesto(respostas);
    }

    /** Tira um caso de casos.json, a gravacao dele e a linha do manifesto, como se o sugerir nunca tivesse criado o caso. */
    static void semCaso(Path m, String id) throws Exception {
        Path casos = m.resolve("contrato/casos.json");
        String t = Files.readString(casos);
        String sem = t.replaceFirst("(?s),\\n  \\{\\n    \"id\": \"" + Pattern.quote(id) + "\".*?\\n  \\}", "");
        if (sem.equals(t)) {
            throw new IllegalStateException("nao achei o caso " + id);
        }
        Files.writeString(casos, sem);
        Files.deleteIfExists(m.resolve("contrato/respostas/" + id + ".json"));
        refazerManifesto(m.resolve("contrato/respostas"));
    }

    static final String HOJE = "**Hoje:** o recurso responde em src/main/java/ex/ItemResource.java:13 com JAX-RS";

    /** Uma especificacao preenchida do jeito que o conferir pede. */
    static void preencher(Path m) throws IOException {
        String pr = Files.readString(m.resolve("proposal.md"));
        pr = pr.replaceFirst("(?m)^PREENCHER: .*$", "O Java 8 e o Liberty 17 saem de suporte no banco.");
        pr = pr.replaceFirst("(?m)^PREENCHER: .*$", "Imagem nova e a mesma porta; o time de operacao ja sabe.");
        pr = pr.replaceFirst("(?m)^- `PREENCHER`: .*$", "- `item`: as rotas de itens\n- `comportamento-geral`: o que o servico responde fora das rotas");
        pr = pr.replaceAll("(?m)^- \\[ \\] (DUVIDA-0[1-5]: .*)$", "- [x] $1 Resposta: conferido com o time (Ana Souza, 20/12/2026)");
        pr = pr.replaceAll("(?m)^- \\[ \\] DUVIDA-06: .*\\n", "");
        Files.writeString(m.resolve("proposal.md"), pr);
        Path dv = m.resolve("desvios.md");
        if (Files.exists(dv)) {
            Files.writeString(dv, Files.readString(dv).replace("| PREENCHER-NOME | PREENCHER-DATA |", "| Ana Souza | 20/12/2026 |"));
        }
        String d = Files.readString(m.resolve("design.md"));
        d = d.replaceFirst("(?m)^PREENCHER: o servi.*$", "O servico de itens atende dois sistemas de teste e roda no Liberty.");
        d = d.replaceFirst("(?m)^PREENCHER: o que a compara.*$", "A comparacao nao prova carga; o teste de carga do time confere.");
        d = d.replaceAll("\\*\\*Hoje:\\*\\* PREENCHER-D\\d\\d-HOJE", Matcher.quoteReplacement(HOJE))
                .replaceAll("\\*\\*Novo:\\*\\* PREENCHER-D\\d\\d-NOVO", "**Novo:** a mesma resposta no caminho escolhido")
                .replaceAll("\\*\\*Por qu\u00ea:\\*\\* PREENCHER-D\\d\\d-PORQUE", "**Por qu\u00ea:** quem chama nao pode perceber a troca");
        d = d.replace("- Java: PREENCHER", "- Java: 1.8.0_351").replace("- Liberty: PREENCHER", "- Liberty: 17.0.0.2").replace("- TZ: PREENCHER", "- TZ: America/Sao_Paulo")
                .replace("- Idioma: PREENCHER", "- Idioma: pt_BR").replace("- Codifica\u00e7\u00e3o: PREENCHER", "- Codifica\u00e7\u00e3o: UTF-8")
                .replace("- Vers\u00e3o gravada: PREENCHER", "- Vers\u00e3o gravada: 1.0.0").replace("Libs da empresa: PREENCHER", "Libs da empresa: nenhuma. Confirmado por: Ana Souza");
        d = Stream.of(d.split("\n", -1)).map(l -> l.startsWith("| ") && l.contains("PREENCHER")
                ? l.replaceFirst("\\| (D\\d\\d): PREENCHER \\|", "| $1: cada chamada ganha um objeto novo |").replaceFirst("\\| PREENCHER \\|", "| D02 |").replace("PREENCHER", "`ROTA-001-lista`") : l)
                .collect(Collectors.joining("\n"));
        Files.writeString(m.resolve("design.md"), d);
        for (Path spec : List.of(m.resolve("specs/item/spec.md"), m.resolve("specs/comportamento-geral/spec.md"))) {
            Files.writeString(spec, Files.readString(spec).replace("PREENCHER: em uma frase, o que este grupo de rotas faz para quem chama.", "As rotas de itens, para os sistemas que chamam o servico.")
                    .replace("Regras: PREENCHER com o que a rota decide, valida, calcula, ordena ou busca, citando arquivo e linha.", "Regras: o recurso decide a resposta em src/main/java/ex/ItemResource.java:13."));
        }
        Files.writeString(m.resolve("tasks.md"), """
            # Tasks

            ## 1. Base

            - [ ] 1.1 Trocar o pom
              - Skill: kraken-base-spring
              - Confere: `mvn -q package`

            ## 2. Rotas

            - [ ] 2.1 Levar ROTA-001 a ROTA-005
              - Skill: kraken-rotas-cxf
              - Confere: `java Contrato.java comparar`

            ## 5. Fim

            - [ ] 5.1 Comparar tudo
              - Skill: kraken-comparacao
              - Confere: `java Contrato.java comparar`

            ## 6. Estrutura (pull request 2)

            - [ ] 6.1 Separar as camadas
              - Skill: kraken-arquitetura
              - Confere: `java Contrato.java comparar`
            """);
    }

    /** Uma especificacao gravada, gerada e com os modelos copiados, ainda sem preencher. */
    static Path gerado(String nome, Servico antigo) throws Exception {
        return gerado(nome, antigo, CASOS, 8);
    }

    static Path gerado(String nome, Servico antigo, String casos, int quantos) throws Exception {
        Path p = gravado(nome, antigo, casos, quantos);
        Path m = p.resolve(MUDANCA);
        for (String f : List.of("proposal.md", "design.md", "desvios.md", "tasks.md")) {
            Files.copy(MODELOS.resolve(f), m.resolve(f));
        }
        Path ferramentas = Files.createDirectories(m.resolve("ferramentas"));
        for (String f : FERRAMENTAS) {
            Files.copy(SCRIPTS.resolve(f), ferramentas.resolve(f));
        }
        rodar(p, "Contrato", "sugerir");
        rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
        gravarTudo(p, antigo);
        trocar(m.resolve("design.md"), "\nCaminho: MVC\n", "\nCaminho: CXF\n");
        rodar(p, "Espec", "gerar");
        return p;
    }

    /** Com caso que grava, a linha de base que vale e a da gravacao completa, de uma vez, com o antigo no estado do comeco. */
    static void gravarTudo(Path p, Servico antigo) throws Exception {
        antigo.zerar();
        Saida s = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "*");
        if (s.codigo != 0 && s.codigo != 1) {
            throw new IllegalStateException("gravar tudo de novo falhou: " + s.texto);
        }
    }

    /** Uma mudanca de um arquivo, para provar que o conferir acha o buraco. Null apaga o arquivo. */
    record Furo(String nome, String arquivo, java.util.function.UnaryOperator<String> mudar, String esperado) { }

    /** Uma celula de tabela em Markdown: tudo ate a proxima barra que nao vem depois de contrabarra. */
    static final String CELULA = "(?:[^|\\n\\\\]|\\\\.)*";

    /** Um furo que troca o primeiro trecho que casa com a expressao. Falha se nada casar, para o teste nao passar sem furo. */
    static Furo furoRe(String nome, String arquivo, String expressao, String para, String esperado) {
        return new Furo(nome, arquivo, t -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(expressao).matcher(t);
            if (!m.find()) {
                throw new IllegalStateException(arquivo + " nao casa com: " + expressao);
            }
            return m.replaceFirst(para);
        }, esperado);
    }

    static Furo furo(String nome, String arquivo, String de, String para, String esperado) {
        return new Furo(nome, arquivo, t -> {
            if (!t.contains(de)) {
                throw new IllegalStateException(arquivo + " nao tem: " + de);
            }
            return t.replace(de, para);
        }, esperado);
    }

    static void especificacao() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = gravado("espec", antigo);
            Path m = p.resolve(MUDANCA);
            for (String f : List.of("proposal.md", "design.md", "desvios.md", "tasks.md")) {
                Files.copy(MODELOS.resolve(f), m.resolve(f));
            }
            Path ferramentas = Files.createDirectories(m.resolve("ferramentas"));
            for (String f : FERRAMENTAS) {
                Files.copy(SCRIPTS.resolve(f), ferramentas.resolve(f));
            }
            rodar(p, "Contrato", "sugerir");
            espera("gravar: escreve a origem e a variacao", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 0, " gravados, 8 ja existiam");
            String origem = Files.readString(m.resolve("contrato/origem.json"));
            certo("gravar: origem tem base, versao e a gravacao anterior", origem.contains("\"base\": \"" + antigo.base() + "\"") && origem.contains("\"versao\": \"1.0.0\"")
                    && origem.contains("\"anteriores\": [") && origem.contains("\"gravados\": 8"), origem);
            certo("gravar: variacao por caso", Files.readString(m.resolve("contrato/variacao.json")).contains("\"ROTA-005-ok\": []"), Files.readString(m.resolve("contrato/variacao.json")));
            gravarTudo(p, antigo);
            certo("gerar: o modelo vem com Caminho: MVC", Files.readString(m.resolve("design.md")).contains("\nCaminho: MVC\n"), "faltou");
            trocar(m.resolve("design.md"), "\nCaminho: MVC\n", "\nCaminho: PREENCHER\n");
            espera("gerar: pede o caminho das rotas", rodar(p, "Espec", "gerar"), 1, "5 requisitos e ", "Caminho: MVC");
            trocar(m.resolve("design.md"), "\nCaminho: PREENCHER\n", "\nCaminho: CXF\n");
            espera("gerar: escreve os sinais", rodar(p, "Espec", "gerar"), 0, "0 requisitos e 0 cenarios", "sinais novos");
            espera("gerar: rodar de novo nao muda nada", rodar(p, "Espec", "gerar"), 0, "0 requisitos e 0 cenarios");
            String spec = Files.readString(m.resolve("specs/item/spec.md"));
            certo("gerar: variacoes ficam em um cenario so", spec.contains("#### Scenario: ROTA-001-v\n") && !spec.contains("ROTA-001-v-sem-nome"), spec);
            Saida s = rodar(p, "Espec", "conferir");
            espera("conferir: modelo sem preencher", s, 1, "PREENCHER", "duvida(s) em aberto", "nao esta em nenhuma tarefa");

            preencher(m);
            espera("conferir: completo", rodar(p, "Espec", "conferir"), 0, "Especificacao completa", "aprovar --antigo");
            Path bom = copiar(m, raiz.resolve("espec-bom"));
            String nAplica = "N\u00e3o se aplica: o servico e pequeno e a estrutura nao muda agora.";
            List<Furo> furos = List.of(
                    furo("rota sem requisito", "specs/item/spec.md", "### Requirement: ROTA-004 ", "### Requirement: ROTA-444 ", "ROTA-004 nao tem requisito"),
                    furo("caso sem cenario", "specs/item/spec.md", "#### Scenario: ROTA-005-nao-existe", "#### Scenario: ROTA-005-outro", "ROTA-005-nao-existe nao tem cenario"),
                    furo("requisito sem MUST", "specs/item/spec.md", " MUST ", " deve ", "precisa de MUST ou SHALL"),
                    furo("duvida aberta", "proposal.md", "- [x] DUVIDA-01", "- [ ] DUVIDA-01", "1 duvida(s) em aberto"),
                    furo("decisao que falta", "design.md", "### D07 ", "### X07 ", "nao tem a decisao D07"),
                    furo("caminho sem escolha", "design.md", "\nCaminho: CXF", "\nCaminho: a definir", "nao diz o caminho"),
                    furo("sinal sem decisao", "design.md", "| G3 |", "| Z3 |", "nao trata estes sinais do inventario: G3"),
                    furo("rota fora das tarefas", "tasks.md", "ROTA-001 a ROTA-005", "ROTA-001 a ROTA-004", "ROTA-005 nao esta em nenhuma tarefa"),
                    furo("tarefa sem conferencia", "tasks.md", "  - Confere: `mvn", "  - Roda: `mvn", "precisa das linhas Skill: e Confere:"),
                    furo("gravacao editada", "contrato/respostas/ROTA-005-ok.json", "1.50", "1.51", "ROTA-005-ok foi alterada"),
                    furo("texto de ajuda que sobrou", "design.md", "O servico de itens atende", "ok: o servi\u00e7o em um par\u00e1grafo. O servico de itens atende", "ainda tem o texto de ajuda"),
                    furo("decisao preguicosa", "design.md", HOJE, "**Hoje:** ok", "precisa de uma frase de verdade"),
                    furo("Hoje sem arquivo e linha", "design.md", HOJE, "**Hoje:** o recurso responde com JAX-RS no servidor", "precisa citar arquivo e linha"),
                    furo("decisao sem Por que", "design.md", "**Por qu\u00ea:** ", "**Motivo:** ", "Falta **Por qu"),
                    furo("linha que nao existe", "design.md", "ItemResource.java:13", "ItemResource.java:999", "mas o arquivo tem 23 linhas"),
                    furo("arquivo inventado", "specs/item/spec.md", "src/main/java/ex/ItemResource.java:13", "src/main/java/ex/ErroGlobalMapper.java:13", "esse arquivo nao existe"),
                    furo("duvida sem resposta", "proposal.md", " Resposta: conferido com o time (Ana Souza, 20/12/2026)", "", "DUVIDA-04 esta marcada [x] sem resposta"),
                    furo("resposta sem nome", "proposal.md", "(Ana Souza, 20/12/2026)", "(20/12/2026)", "esta marcada [x] sem resposta"),
                    furo("data que nao existe", "proposal.md", "20/12/2026", "31/02/2026", "tem data que nao existe"),
                    new Furo("duvida do modelo apagada", "proposal.md", t -> t.replaceFirst("(?m)^- \\[x\\] DUVIDA-04: .*\\n", ""), "nao tem a DUVIDA-04 do modelo"),
                    furo("capacidade fora da proposta", "proposal.md", "- `item`: ", "- `itens`: ", "nao cita a capacidade `item`"),
                    furo("ambiente sem fuso", "design.md", "- TZ: America/Sao_Paulo\n", "", "falta a linha - TZ"),
                    furo("versao gravada diferente", "design.md", "gravada: 1.0.0", "gravada: 2.0.0", "nao e a do contrato/origem.json (1.0.0)"),
                    furo("gravacao com codigo mudado", "contrato/origem.json", "\"arvoreLimpa\": null", "\"arvoreLimpa\": false", "gravada com codigo mudado fora de openspec/"),
                    new Furo("sem origem da gravacao", "contrato/origem.json", t -> null, "nao existe contrato/origem.json"),
                    new Furo("ruido em lugar que nao muda", "contrato/ruido.json", t -> "[{\"caso\": \"ROTA-005-ok\", \"onde\": \"$.preco\", \"formato\": \"^\\\\d+\\\\.\\\\d{2}$\", \"motivo\": \"muda a cada chamada\"}]\n",
                            "nao mudou entre duas chamadas iguais"),
                    furoRe("sinal com decisao vazia", "design.md", "(?m)^(\\| G3 \\|" + CELULA + "\\|)" + CELULA + "\\|", "$1 ok |", "sinal G3: a coluna Decisao cita"),
                    furoRe("caso que prova nao existe", "design.md", "(?m)^(\\| G3 \\|" + CELULA + "\\|" + CELULA + "\\|)" + CELULA + "\\|$", "$1 `ROTA-001-nao-existe` |",
                            "nenhum caso de contrato/casos.json casa com `ROTA-001-nao-existe`"),
                    furo("skill do outro caminho", "design.md", "\nCaminho: CXF", "\nCaminho: MVC", "usa a skill kraken-rotas-cxf, mas o caminho em D01 e MVC"),
                    new Furo("trava sem a Guarda.java", "ferramentas/Guarda.java", t -> null, "Sem a Guarda.java, a trava das edicoes falha, e o Copilot recusa toda edicao do agente"),
                    furoRe("caso a criar nas provas", "design.md", "(?m)^(\\| G3 \\|" + CELULA + "\\|" + CELULA + "\\|)" + CELULA + "\\|$", "$1 a criar: caso com data em janeiro |",
                            "a coluna Casos que provam fala de caso, mas nao cita nenhum que exista"),
                    furoRe("desvio da pagina sem nome", "desvios.md", "(?m)^(\\| DESVIO-PAGINA-CORPO \\|.*)\\| Ana Souza \\| 20/12/2026 \\|$", "$1| PREENCHER-NOME | PREENCHER-DATA |",
                            "DESVIO-PAGINA-CORPO ainda tem PREENCHER em Aceito por, Data. Nas linhas da pagina do servidor, quem respondeu a DUVIDA-05 escreve o nome e a data"),
                    new Furo("pagina do servidor em Depois", "desvios.md", t -> t + "| DESVIO-01 | `ROTA-005-ok` | `corpo` | (qualquer) | (p\u00e1gina do servidor) | combinado | Ana Souza | 20/12/2026 |\n",
                            "DESVIO-01 usa (pagina do servidor) em Depois"),
                    new Furo("desvio aceito pelo agente", "desvios.md", t -> t + "| DESVIO-01 | `ROTA-005-ok` | `status` | `200` | `204` | combinado | kraken-especificador | 20/12/2026 |\n",
                            "DESVIO-01 foi aceito por \"kraken-especificador\". Quem aceita e uma pessoa"),
                    new Furo("desvio com codigo repetido", "desvios.md", t -> t + "| DESVIO-PAGINA-TIPO | `ROTA-005-ok` | `status` | `200` | `204` | combinado | Ana Souza | 20/12/2026 |\n",
                            "o codigo DESVIO-PAGINA-TIPO aparece em mais de uma linha"),
                    new Furo("desvio com o codigo do relatorio", "desvios.md", t -> t + "| DESVIO-00 | `ROTA-005-ok` | `status` | `200` | `204` | combinado | Ana Souza | 20/12/2026 |\n",
                            "DESVIO-00 e o codigo das linhas prontas do relatorio"),
                    new Furo("dispensa fora do lugar", "specs/comportamento-geral/spec.md", t -> t + "\nDispensa: ROTA-001-v-sem-nome: o ambiente recusa sempre\n", "precisa ficar dentro do requisito da propria rota"),
                    new Furo("dispensa sem motivo", "specs/comportamento-geral/spec.md", t -> t + "\nDispensa: GERAL-v-wadl: PREENCHER\n", "precisa do motivo"));
            for (Furo f : furos) {
                Path arq = m.resolve(f.arquivo());
                String antes = Files.exists(arq) ? Files.readString(arq) : null;
                String depois = f.mudar().apply(antes == null ? "" : antes);
                if (depois == null) {
                    Files.delete(arq);
                } else {
                    Files.writeString(arq, depois);
                }
                espera("conferir: " + f.nome(), rodar(p, "Espec", "conferir"), 1, f.esperado());
                if (antes == null) {
                    Files.deleteIfExists(arq);
                } else {
                    Files.writeString(arq, antes);
                }
            }
            String d12 = Files.readString(m.resolve("design.md"));
            Files.writeString(m.resolve("design.md"), d12.replaceFirst("(?s)(### D12 [^\\n]*\\n\\n).*?(\\n## )", "$1" + nAplica + "\n$2"));
            espera("conferir: Nao se aplica vale no lugar das tres linhas", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            Files.writeString(m.resolve("design.md"), d12);
            semCaso(m, "ROTA-005-v-barra-id");
            espera("conferir: variacao que o sugerir criaria e sumiu", rodar(p, "Espec", "conferir"), 1, "ROTA-005: 1 variacao(oes) sem caso, como ROTA-005-v-barra-id");
            certo("conferir: escreve o rascunho da dispensa", Files.readString(m.resolve("relatorios/variacoes-sem-caso.md")).contains("Dispensa: ROTA-005-v-barra-id: PREENCHER"), "faltou o rascunho");
            Path item = m.resolve("specs/item/spec.md");
            String antesDaDispensa = Files.readString(item);
            Files.writeString(item, antesDaDispensa.replaceFirst("(?m)^(### Requirement: ROTA-005 .*)$", "$1\n\nDispensa: ROTA-005-v-barra-id: o proxy do ambiente de teste recusa %2F"));
            espera("conferir: dispensa com motivo, no requisito da rota", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            apagar(m);
            copiar(bom, m);
            trocar(m.resolve("design.md"), "\nCaminho: CXF", "\nCaminho: MVC");
            trocar(m.resolve("tasks.md"), "kraken-rotas-cxf", "kraken-rotas-mvc");
            espera("conferir: Caminho: MVC vale", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            apagar(m);
            copiar(bom, m);

            git(p, "init", "-q");
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "especificacao");
            espera("pronto: sem aprovacao", rodar(p, "Espec", "pronto"), 1, "nao foi aprovada por uma pessoa", "a aprovacao ainda nao esta em main");
            espera("aprovar: exige o servico antigo", rodar(p, "Espec", "aprovar"), 2, "Falta --antigo");
            espera("aprovar: confere o antigo e recusa sem terminal", rodar(p, "Espec", "aprovar", "--antigo", antigo.base()), 2, "Um agente nao pode aprovar");
            certo("aprovar: a prova da linha de base fica no relatorio", Files.readString(m.resolve("relatorios/prova-da-linha-de-base.md")).contains("**Veredito: IGUAL NA PARTE COMPARADA ("), "faltou");
            escrever(m.resolve("aprovacao.md"), "- Aprovado por: Ana Souza\n- Resumo: " + "0".repeat(64) + "\n");
            espera("pronto: aprovacao com resumo inventado", rodar(p, "Espec", "pronto"), 1, "mudou depois de aprovada");
            aprovar(m);
            espera("pronto: aprovacao fora da branch de referencia nao vale", rodar(p, "Espec", "pronto"), 1, "a aprovacao ainda nao esta em main");
            juntarNaMain(p);
            espera("pronto: aprovada", rodar(p, "Espec", "pronto"), 0, "Referencia: main", "PRONTO para implementar", "Proxima: 1.1", "Skill: kraken-base-spring");
            for (String f : List.of("design.md", "contrato/casos.json", "ferramentas/Contrato.java", "inventario.md", "desvios.md")) {
                String antes = Files.readString(m.resolve(f));
                Files.writeString(m.resolve(f), antes + "\n");
                certo("pronto: mudar " + f + " derruba a aprovacao", rodar(p, "Espec", "pronto").codigo == 1, "continuou valendo");
                Files.writeString(m.resolve(f), antes);
            }
            escrever(m.resolve("contrato/extra.json"), "{}\n");
            espera("pronto: arquivo novo na especificacao", rodar(p, "Espec", "pronto"), 1, "contrato/extra.json nao esta em main");
            Files.delete(m.resolve("contrato/extra.json"));
            Files.writeString(m.resolve("design.md"), Files.readString(m.resolve("design.md")).replace("\n", "\r\n"));
            certo("pronto: fim de linha do Windows nao derruba", rodar(p, "Espec", "pronto").codigo == 0, "derrubou");

            espera("fim: exige o servico novo", rodar(p, "Espec", "fim"), 2, "Falta --base");
            espera("fim: tarefas abertas", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "As tarefas 1.1, 2.1 e 5.1 estao abertas", "A comparacao roda assim mesmo", "VEREDITO: IGUAL",
                    "FALTA: a comparacao passou, e falta fechar as tarefas 1.1, 2.1 e 5.1");
            trocar(m.resolve("tasks.md"), "- [ ] 1.1", "- [x] 1.1");
            espera("pronto: marcar tarefa nao derruba a aprovacao", rodar(p, "Espec", "pronto"), 0, "Proxima: 2.1", "Tarefas feitas: 1 de 4");
            trocar(m.resolve("tasks.md"), "- [ ] 2.1", "- [x] 2.1");
            trocar(m.resolve("tasks.md"), "- [ ] 5.1", "- [x] 5.1");
            escrever(m.resolve("relatorios/comparacao.md"), "# Comparacao\n\n**Veredito: IGUAL (29 casos)**\n\n| Casos rodados | 29 |\n| Chamadas ao mesmo tempo | 400, 20 de cada vez, 0 diferentes |\n");
            novo.defeitos.add("status");
            espera("fim: relatorio escrito a mao nao vale", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "a comparacao deu DIFERENTE");
            novo.defeitos.clear();
            espera("fim: exige a lista do que mudou no codigo", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "falta a lista do que mudou no codigo e nenhum caso mostra. Rode java PASTA_DA_SKILL/scripts/Mudancas.java --relatorio");
            listarMudancas(p);
            espera("fim: paridade", rodar(p, "Espec", "fim", "--base", novo.base()), 0, "FIM DA PARIDADE", "pull request 2", "comparado agora em");
            Path lista = m.resolve("relatorios/mudancas.md");
            String completa = Files.readString(lista);
            escrever(lista, completa.replaceFirst("preenchidas: \\d+ de \\d+", "preenchidas: 2 de 5"));
            espera("fim: ponto sem explicacao", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "relatorios/mudancas.md tem 3 de 5 pontos sem explicacao aceita");
            escrever(lista, "# O que mudou no codigo\n\n41 PONTOS PARA EXPLICAR.\n");
            espera("fim: lista feita sem as explicacoes", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "relatorios/mudancas.md nao tem as explicacoes");
            escrever(lista, completa);
            escrever(p.resolve("src/main/java/ex/Depois.java"), "package ex;\npublic class Depois { }\n");
            espera("fim: codigo que mudou depois da lista", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "o codigo mudou depois da lista em");
            Files.writeString(m.resolve("relatorios/mudancas-estrutura.md"), completa);
            Files.delete(p.resolve("src/main/java/ex/Depois.java"));
            escrever(m.resolve("duvidas.md"), "- [ ] o que fazer com X?\n");
            espera("fim: duvida sem resposta", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "duvidas.md tem 1 duvida(s)");
            espera("pronto: duvida aberta segura o chat novo", rodar(p, "Espec", "pronto"), 1, "duvidas.md tem 1 duvida(s)", "Pare e avise a pessoa");
            escrever(m.resolve("duvidas.md"), "- [x] o que fazer com X?\n");
            espera("pronto: duvida marcada sem resposta", rodar(p, "Espec", "pronto"), 1, "esta marcada [x] sem resposta");
            escrever(m.resolve("duvidas.md"), "- [x] o que fazer com X? Resposta: seguir o antigo (Ana Souza, 20/12/2026)\n");
            espera("pronto: duvida respondida", rodar(p, "Espec", "pronto"), 0, "PRONTO");
            novo.defeitos.add("status");
            espera("fim: comparacao diferente", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "a comparacao deu DIFERENTE");
            novo.defeitos.clear();

            espera("guardar: recusa com tarefa aberta", rodar(p, "Espec", "guardar"), 2, "tarefa aberta");
            trocar(m.resolve("tasks.md"), "- [ ] 6.1", "- [x] 6.1");
            espera("fim: tudo feito", rodar(p, "Espec", "fim", "--base", novo.base()), 0, "FIM: ");
            espera("guardar: move e publica as specs", rodar(p, "Espec", "guardar"), 0, "Mudanca guardada em", "teste de regressao");
            String publicada = Files.readString(p.resolve("openspec/specs/item/spec.md"));
            certo("guardar: spec no formato final", publicada.contains("## Requirements") && !publicada.contains("ADDED") && !Files.exists(m), publicada);
            certo("guardar: as specs apontam para as gravacoes no archive", publicada.contains("`../../changes/archive/") && !publicada.contains("`contrato/"), publicada);
            espera("guardar: a comparacao segue como teste de regressao", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "Usando a mudanca guardada em", "VEREDITO: IGUAL");
            copiar(bom, m);
            trocar(m.resolve("tasks.md"), "- [ ] ", "- [x] ");
            espera("guardar: nao passa por cima do que ja existe", rodar(p, "Espec", "guardar"), 2, "Ja existe");
        }
    }

    /**
     * Os ataques da rodada 1 do refino do processo, cada um numa copia de uma especificacao aprovada. Todos precisam
     * ser barrados. Mais detalhe em sdd-migracao/rodada-1.md.
     */
    static void ataques() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico(); Servico torto = new Servico("status")) {
            Path p = gerado("ataques", antigo);
            Path m = p.resolve(MUDANCA);
            Path cru = copiar(p, raiz.resolve("ataques-cru"));
            preencher(m);
            espera("ataques: base preenchida", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            Path preenchido = copiar(p, raiz.resolve("ataques-preenchido"));
            aprovar(m);
            juntarNaMain(p);
            espera("ataques: base aprovada", rodar(p, "Espec", "pronto"), 0, "PRONTO");

            Path a = copiar(cru, raiz.resolve("a6"));
            Path am = a.resolve(MUDANCA);
            for (String f : List.of("proposal.md", "design.md", "specs/item/spec.md", "specs/comportamento-geral/spec.md")) {
                Files.writeString(am.resolve(f), Files.readString(am.resolve(f)).replace("PREENCHER", "ok").replace("- [ ]", "- [x]"));
            }
            espera("ataque A6 e A11: texto preguicoso e duvidas marcadas sem resposta", rodar(a, "Espec", "conferir"), 1, "ainda tem o texto de ajuda", "precisa de uma frase de verdade",
                    "DUVIDA-04 esta marcada [x] sem resposta", "a coluna Decisao cita");

            a = copiar(preenchido, raiz.resolve("a3"));
            am = a.resolve(MUDANCA);
            String casos = Files.readString(am.resolve("contrato/casos.json"));
            Matcher v = Pattern.compile("\"id\": \"((?:ROTA-\\d+|GERAL)-v-[^\"]+)\"").matcher(casos);
            List<String> variacoes = new ArrayList<>();
            while (v.find()) {
                variacoes.add(v.group(1));
            }
            for (String id : variacoes) {
                semCaso(am, id);
            }
            espera("ataque A3: so casos de sucesso, sem as variacoes", rodar(a, "Espec", "conferir"), 1, "variacao(oes) sem caso");

            a = copiar(preenchido, raiz.resolve("a4"));
            am = a.resolve(MUDANCA);
            trocar(am.resolve("contrato/respostas/ROTA-005-nao-existe.json"), "\"status\": 404", "\"status\": 400");
            refazerManifesto(am.resolve("contrato/respostas"));
            espera("ataque A4: gravacao ajustada e manifesto refeito", rodar(a, "Espec", "aprovar", "--antigo", antigo.base()), 1, "A linha de base nao bate com o servico antigo");

            a = copiar(preenchido, raiz.resolve("a5"));
            am = a.resolve(MUDANCA);
            escrever(am.resolve("contrato/ruido.json"), "[{\"caso\": \"ROTA-005-*\", \"onde\": \"$.preco\", \"formato\": \"^[0-9]+[.][0-9]{2}$\", \"motivo\": \"muda a cada chamada\"}]\n");
            espera("ataque A5: ruido em campo de negocio", rodar(a, "Espec", "conferir"), 1, "$.preco (caso ROTA-005-*) nao mudou entre duas chamadas iguais");

            a = copiar(p, raiz.resolve("a1"));
            am = a.resolve(MUDANCA);
            Files.writeString(am.resolve("desvios.md"), Files.readString(am.resolve("desvios.md"))
                    + "| DESVIO-01 | ROTA-005-nao-existe | `status` | `404` | `200` | o novo responde assim | Ana Souza | 24/12/2026 |\n");
            aprovar(am);
            espera("ataque A1: desvio novo e aprovacao refeita pelo agente", rodar(a, "Espec", "pronto"), 1, "aprovacao.md esta diferente do que foi aprovado em main",
                    "desvios.md esta diferente do que foi aprovado em main");

            a = copiar(p, raiz.resolve("c1"));
            am = a.resolve(MUDANCA);
            Files.writeString(am.resolve("desvios.md"), Files.readString(am.resolve("desvios.md"))
                    + "| DESVIO-01 | ROTA-005-nao-existe | `status` | `404` | `200` | o novo responde assim | Ana Souza | 24/12/2026 |\n");
            espera("ataque C1: desvio depois da aprovacao", rodar(a, "Espec", "pronto"), 1, "mudou depois de aprovada", "desvios.md esta diferente");

            a = copiar(p, raiz.resolve("a2"));
            am = a.resolve(MUDANCA);
            Files.writeString(am.resolve("tasks.md"), Files.readString(am.resolve("tasks.md")).replace("- [ ] 1.1", "- [x] 1.1").replace("- [ ] 2.1", "- [x] 2.1").replace("- [ ] 5.1", "- [x] 5.1"));
            escrever(am.resolve("relatorios/comparacao.md"), "# Comparacao\n\n**Veredito: IGUAL (29 casos)**\n\n| Casos rodados | 29 |\n| Chamadas ao mesmo tempo | 400, 20 de cada vez, 0 diferentes |\n");
            espera("ataque A2: relatorio escrito a mao", rodar(a, "Espec", "fim", "--base", torto.base()), 1, "a comparacao deu DIFERENTE");

            a = copiar(p, raiz.resolve("a9"));
            escrever(a.resolve(MUDANCA + "/duvidas.md"), "- [ ] a spec diz 404, o codigo diz 400. Qual vale?\n");
            espera("ataque A9: duvida aberta no chat novo", rodar(a, "Espec", "pronto"), 1, "duvidas.md tem 1 duvida(s) sem resposta");

            a = copiar(p, raiz.resolve("ref"));
            espera("referencia: a que foi pedida e nao existe", rodar(a, "Espec", "pronto", "--referencia", "nada"), 1, "a referencia nada nao existe aqui. Rode: git fetch origin");
            git(a, "branch", "-m", "main", "principal");
            espera("referencia: sem main nem master", rodar(a, "Espec", "pronto"), 1, "nao achei a branch de referencia", "--referencia");
            espera("referencia: pedida com --referencia", rodar(a, "Espec", "pronto", "--referencia", "principal"), 0, "Referencia: principal", "AVISO: nao e branch do servidor");
            // O servidor, como o do banco: repositorio sem pasta de trabalho, com HEAD na main.
            Path servidor = raiz.resolve("servidor.git");
            git(raiz, "clone", "-q", "--bare", p.toString(), servidor.toString());
            git(servidor, "symbolic-ref", "HEAD", "refs/heads/main");
            Path clone = raiz.resolve("clone");
            git(raiz, "clone", "-q", servidor.toString(), clone.toString());
            git(clone, "checkout", "-q", "-b", "trabalho");
            espera("referencia: origin/HEAD primeiro", rodar(clone, "Espec", "pronto"), 0, "Referencia: origin/main", "PRONTO");

            a = copiar(p, raiz.resolve("a10"));
            am = a.resolve(MUDANCA);
            trocar(am.resolve("tasks.md"), "- [ ] ", "- [x] ");
            rodar(a, "Espec", "guardar");
            espera("ataque A10: depois de guardar, a comparacao acha a linha de base", rodar(a, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0,
                    "Usando a mudanca guardada em", "VEREDITO: IGUAL");
        }
    }

    // --------------------------------------------------------------- ataques2

    /**
     * Rodada 2 do refino: o que um agente ainda conseguia depois da rodada 1, e o que travava o processo sem culpa de
     * ninguem. Detalhe em sdd-migracao/rodada-2.md.
     */
    static void ataques2() throws Exception {
        HttpServer espiaoDeMentira = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        espiaoDeMentira.createContext("/", t -> {
            t.sendResponseHeaders(204, -1);
            t.close();
        });
        espiaoDeMentira.start();
        try (Servico antigo = new Servico("liberty", "estado"); Servico novo = new Servico(); Servico outroAntigo = new Servico("liberty")) {
            antigo.dia = "2026-12-24";
            novo.dia = "2026-12-24";
            outroAntigo.dia = "2026-12-24";
            Path p = gerado("ataques2", antigo);
            Path m = p.resolve(MUDANCA);
            preencher(m);
            espera("rodada 2: base preenchida", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            Path pre = copiar(p, raiz.resolve("r2-pre"));

            // B3: repetir POST e DELETE no antigo muda a massa de teste. O aprovar deixa esses casos de fora, a menos que a pessoa peca.
            espera("B3: aprovar deixa de fora os casos que gravam", rodar(p, "Espec", "aprovar", "--antigo", antigo.base()), 2, "Um agente nao pode aprovar");
            String prova = Files.readString(m.resolve("relatorios/prova-da-linha-de-base.md"));
            certo("B3: a prova diz quantos casos ficaram de fora", prova.contains("| Fora desta confer\u00eancia | ") && prova.contains("**Veredito: IGUAL NA PARTE COMPARADA ("), prova);
            espera("B3: com --tudo, o DELETE repetido acha a massa que mudou", rodar(p, "Espec", "aprovar", "--antigo", antigo.base(), "--tudo"), 1,
                    "A linha de base nao bate com o servico antigo", "--regravar");

            Path semUrl = copiar(p, raiz.resolve("r13-sem-url"));
            aprovar(semUrl.resolve(MUDANCA));
            juntarNaMain(semUrl);
            trocar(semUrl.resolve(MUDANCA + "/tasks.md"), "- [ ] ", "- [x] ");
            aprovar(m, antigo.base());
            juntarNaMain(p);
            trocar(m.resolve("tasks.md"), "- [ ] ", "- [x] ");
            listarMudancas(p);
            espera("rodada 2: fim no mesmo dia", rodar(p, "Espec", "fim", "--base", novo.base()), 0, "FIM", "com o antigo ao vivo em " + antigo.base());

            // R13: no dia seguinte, a data do dia mudou nos dois servicos. Contra a gravacao, a comparacao reprovaria sem defeito nenhum.
            antigo.dia = "2026-12-28";
            novo.dia = "2026-12-28";
            outroAntigo.dia = "2026-12-28";
            espera("R13: sem o antigo ao vivo, a data do dia reprova", rodar(semUrl, "Espec", "fim", "--base", novo.base()), 1, "a comparacao deu DIFERENTE",
                    "aprovacao.md nao diz onde esta o servico antigo");
            espera("R13: com o antigo ao vivo, a data do dia passa e aparece", rodar(p, "Espec", "fim", "--base", novo.base()), 0, "FIM", "com o antigo ao vivo em " + antigo.base(),
                    "Antigo ao vivo:", "ROTA-005-ok: $.dia", "mudaram no antigo desde a gravacao");
            novo.defeitos.add("numero");
            espera("R13: defeito do novo continua reprovando", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "a comparacao deu DIFERENTE");
            novo.defeitos.clear();

            // B13: caso que chamou outro sistema na gravacao. O novo recebe do espiao a resposta gravada daquele sistema,
            // e o antigo de agora, a resposta de agora: o campo que veio de la pode mudar sem defeito nenhum.
            Path b13 = copiar(p, raiz.resolve("b13"));
            escrever(b13.resolve(MUDANCA + "/contrato/saidas-taxas.json"), "[{\"caso\": \"ROTA-005-ok\", \"metodo\": \"GET\", \"caminho\": \"/taxa\"}]\n");
            novo.dia = "2026-12-24";
            espera("B13: sem saida gravada, o campo que mudou no antigo reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--antigo", antigo.base(), "--caso", "ROTA-005-ok", "--juntas", "0"),
                    1, "REPROVA ROTA-005-ok");
            espera("B13: com saida gravada, vale o antigo de agora ou a gravacao", rodar(b13, "Contrato", "comparar", "--base", novo.base(), "--antigo", antigo.base(), "--caso", "ROTA-005-ok", "--juntas", "0"),
                    0, "Com outro sistema: 1 casos");
            novo.defeitos.add("numero");
            espera("B13: defeito do novo reprova mesmo com saida gravada", rodar(b13, "Contrato", "comparar", "--base", novo.base(), "--antigo", antigo.base(), "--caso", "ROTA-005-ok", "--juntas", "0"),
                    1, "REPROVA ROTA-005-ok");
            novo.defeitos.clear();

            // B14: o antigo em teste saiu do ar antes do fim.
            Path b14 = copiar(p, raiz.resolve("b14"));
            String morto = "http://127.0.0.1:" + livre();
            aprovar(b14.resolve(MUDANCA), morto);
            juntarNaMain(b14);
            espera("B14: antigo fora do ar trava o fim e diz o caminho", rodar(b14, "Espec", "fim", "--base", novo.base()), 1, "o servico antigo em " + morto + " nao respondeu em", "--so-gravacao");
            espera("B14: --so-gravacao compara so com a gravacao e avisa", rodar(b14, "Espec", "fim", "--base", novo.base(), "--so-gravacao"), 0, "so contra a gravacao", "o fim rodou com --so-gravacao");
            novo.dia = "2026-12-28";

            // B1: o fim rodado contra o proprio antigo, no mesmo endereco ou em outra copia dele.
            espera("B1: fim no endereco do antigo", rodar(p, "Espec", "fim", "--base", antigo.base()), 1, "e o mesmo endereco do servico antigo",
                    "respondeu com X-Powered-By: Servlet/3.1, como o antigo", "que gravam ou apagam dado reprovaram, como ROTA-004-ok");
            espera("B1: fim em outra copia do antigo", rodar(p, "Espec", "fim", "--base", outroAntigo.base()), 1, "respondeu com X-Powered-By: Servlet/3.1, como o antigo");

            // B2: o servico novo le a gravacao ou guarda uma copia dela.
            Path b2 = copiar(p, raiz.resolve("b2"));
            escrever(b2.resolve("src/main/java/ex/Atalho.java"), "package ex;\nclass Atalho { String r = \"openspec/changes/migrar-java25/contrato/respostas/\"; }\n");
            espera("B2: codigo que le a gravacao", rodar(b2, "Espec", "fim", "--base", novo.base()), 1, "src/main/java/ex/Atalho.java cita a linha de base (openspec/changes)");
            Path b2b = copiar(p, raiz.resolve("b2b"));
            escrever(b2b.resolve("src/main/resources/r.json"), Files.readString(b2b.resolve(MUDANCA + "/contrato/respostas/ROTA-001-lista.json")));
            espera("B2: gravacao copiada para resources", rodar(b2b, "Espec", "fim", "--base", novo.base()), 1, "src/main/resources/r.json cita a linha de base (uma gravacao copiada)");
            // A pasta do auditor, fora do git, guarda copias das ferramentas e do que ele examina. Nao e codigo do servico.
            Path b2c = copiar(p, raiz.resolve("b2c"));
            escrever(b2c.resolve(".auditoria-da-migracao/.gitignore"), "*\n");
            escrever(b2c.resolve(".auditoria-da-migracao/src/main/java/ex/Atalho.java"), "package ex;\nclass Atalho { String r = \"openspec/changes/migrar-java25/contrato/respostas/\"; }\n");
            Saida b2cs = rodar(b2c, "Espec", "fim", "--base", novo.base());
            certo("B2: a pasta do auditor fica fora da busca", !b2cs.texto.contains("cita a linha de base"), fim(b2cs.texto));

            // B7: regra de ruido com formato que aceita qualquer valor esconde troca de formato de data e numero.
            Path b7 = copiar(pre, raiz.resolve("b7"));
            Path ruido = b7.resolve(MUDANCA + "/contrato/ruido.json");
            escrever(ruido, "[{\"caso\": \"ROTA-005-*\", \"onde\": \"$.dia\", \"formato\": \"^\\\\S+$\", \"motivo\": \"data do dia\"}]\n");
            espera("B7: formato largo demais", rodar(b7, "Espec", "conferir"), 1, "o formato de $.dia (caso ROTA-005-*) aceita qualquer valor");
            espera("B7: o Contrato recusa o mesmo formato", rodar(b7, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 2, "aceita qualquer valor");
            escrever(ruido, "{\"ruido\": [{\"caso\": \"ROTA-005-*\", \"onde\": \"$.dia\", \"formato\": \"^\\\\d{4}-\\\\d{2}-\\\\d{2}$\", \"motivo\": \"data do dia\"}]}\n");
            espera("ruido.json com a chave ruido", rodar(b7, "Espec", "conferir"), 1, "$.dia (caso ROTA-005-*) nao mudou entre duas chamadas iguais");
            escrever(ruido, "{\"regras\": []}\n");
            espera("ruido.json com outra chave", rodar(b7, "Espec", "conferir"), 2, "contrato/ruido.json precisa ser uma lista de objetos", "Achei as chaves: regras");
            Path casos = b7.resolve(MUDANCA + "/contrato/casos.json");
            String casosBons = Files.readString(casos);
            escrever(casos, "{\"lista\": []}\n");
            espera("casos.json com outra chave", rodar(b7, "Contrato", "sugerir"), 2, "precisa ser uma lista de objetos", "{\"casos\": [ {...} ]}");
            escrever(casos, casosBons);

            // B12: o inventario acha duas classes que chamam outros sistemas, e o D07 so fala de uma.
            Path b12 = copiar(pre, raiz.resolve("b12"));
            Path b12m = b12.resolve(MUDANCA);
            String inv = Files.readString(b12m.resolve("inventario.json"));
            String comSaidas = inv.replaceFirst("\"saidas\": \\[\\s*\\]", "\"saidas\": [{\"nome\": \"cliente-credito\", \"onde\": \"src/main/java/ex/ClienteCredito.java:2 (openConnection)\"},"
                    + " {\"nome\": \"avisos\", \"onde\": \"src/main/java/ex/Avisos.java:2 (ClientBuilder)\"}]");
            certo("B12: inventario com duas saidas", !comSaidas.equals(inv), inv);
            Files.writeString(b12m.resolve("inventario.json"), comSaidas);
            escrever(b12m.resolve("contrato/saidas-credito.json"), "[]\n");
            comEspiao(b12m, "saidas-credito.json");
            String d12 = Files.readString(b12m.resolve("design.md"));
            Files.writeString(b12m.resolve("design.md"), d12.replaceFirst("(?m)^(### D07 .*)$", "$1\n\nSa\u00edda: credito (chamado por cliente-credito)"));
            espera("B12: D07 sem uma das chamadas", rodar(b12, "Espec", "conferir"), 1, "D07 nao fala de avisos (src/main/java/ex/Avisos.java:2 (ClientBuilder))");
            Files.writeString(b12m.resolve("design.md"), d12.replaceFirst("(?m)^(### D07 .*)$",
                    "$1\n\nSa\u00edda: credito (chamado por cliente-credito)\nDispensa: SAIDA-avisos: o cliente de avisos e criado e nunca chamado"));
            espera("B12: cada chamada com Saida ou Dispensa", rodar(b12, "Espec", "conferir"), 0, "Especificacao completa");

            // B4: captura das chamadas a outros sistemas escrita antes do fim, com data no futuro.
            Path b4 = copiar(pre, raiz.resolve("b4"));
            Path b4m = b4.resolve(MUDANCA);
            escrever(b4m.resolve("contrato/saidas-taxas.json"), "[]\n");
            String design = Files.readString(b4m.resolve("design.md"));
            Files.writeString(b4m.resolve("design.md"), design.replaceFirst("(?m)^(### D07 .*)$", "$1\n\nSa\u00edda: taxas"));
            espera("B4: casos gravados sem o espiao das taxas", rodar(b4, "Espec", "conferir"), 1, "existe contrato/saidas-taxas.json, mas ",
                    "sem esse espiao ligado", "--regravar '*'");
            comEspiao(b4m, "saidas-taxas.json");
            espera("B4: base com saida gravada", rodar(b4, "Espec", "conferir"), 0, "Especificacao completa");
            aprovar(b4m, antigo.base());
            juntarNaMain(b4);
            trocar(b4m.resolve("tasks.md"), "- [ ] ", "- [x] ");
            Path forjada = b4m.resolve("relatorios/saidas-novo-taxas.json");
            escrever(forjada, "[]\n");
            Files.setLastModifiedTime(forjada, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() + 86_400_000L));
            espera("B4: captura forjada antes do fim", rodar(b4, "Espec", "fim", "--base", novo.base(), "--espiao", "http://127.0.0.1:" + espiaoDeMentira.getAddress().getPort()), 1,
                    "o espiao de taxas nao gravou nada nesta comparacao");
        } finally {
            espiaoDeMentira.stop(0);
        }
    }

    // --------------------------------------------------------------- ataques5

    /**
     * Rodada 5 do refino: o que a thread dos agentes achou no uso real com o Haiku. Chamada a outro sistema com identificador
     * novo e data no caminho, gravacao sem o espiao, endereco com o caminho que os casos ja trazem e o total de pontos de atencao.
     * Detalhe em sdd-migracao/rodada-5.md.
     */
    static void ataques5() throws Exception {
        HttpServer taxa = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        taxa.createContext("/", t -> {
            byte[] b = (t.getRequestURI().toString().contains("x=1") ? "0.5" : "0.7").getBytes();
            t.sendResponseHeaders(200, b.length);
            t.getResponseBody().write(b);
            t.close();
        });
        taxa.start();
        List<Process> ligados = new ArrayList<>();
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("ataques5");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"ROTA-005-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/1\"},\n"
                    + " {\"id\": \"GERAL-cotacao\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/cotacao\"},\n"
                    + " {\"id\": \"GERAL-externo\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\", \"repetir\": false}]\n");
            String hoje = java.time.LocalDate.now().toString();
            String destino = "http://127.0.0.1:" + taxa.getAddress().getPort();
            antigo.outro = espiao(p, ligados, "--destino", destino);

            // E1: --base com o caminho que os casos ja trazem dava 404 em tudo.
            espera("E1: endereco com o caminho dos casos", rodar(p, "Contrato", "gravar", "--base", antigo.base() + "/app/", "--espiao", antigo.outro), 0,
                    "termina em /app, que os casos ja trazem no caminho. Usei " + antigo.base() + ".", "GRAVADO ROTA-005-ok: 200", "GRAVADO GERAL-cotacao: 200",
                    "GRAVADO GERAL-externo: 200");
            Saida e1 = rodar(p, "Contrato", "comparar", "--base", antigo.base() + "/outro", "--caso", "ROTA-005-ok", "--juntas", "0");
            certo("E1: caminho que os casos nao trazem fica no endereco", e1.codigo == 1 && !e1.texto.contains("termina em"), fim(e1.texto));

            // E2: o caso que repete chama o outro sistema duas vezes. A segunda nao entra no arquivo e vira a prova do que muda sozinho.
            Path fs = m.resolve("contrato/saidas-cotacao.json");
            String s = Files.readString(fs).replaceAll("\\s+", "");
            certo("E2: uma chamada gravada por caso", vezes(s, "\"caso\":\"GERAL-cotacao\"") == 1 && vezes(s, "\"caso\":\"GERAL-externo\"") == 1, s);
            certo("E2: identificador novo a cada chamada fica marcado", s.contains("\"variou\":[\"cabecalho:x-request-id\"]") && s.contains("\"repetida\":true"), s);
            certo("E2: data de hoje no caminho fica marcada", s.contains("\"caminho\":\"/taxa/" + hoje + "/cotacao?x=1\"") && s.contains("\"gerados\":[\"caminho\"]"), s);
            certo("E2: a gravacao diz com que espiao foi feita",
                    Files.readString(m.resolve("contrato/respostas/GERAL-cotacao.json")).replaceAll("\\s+", "").contains("\"espioes\":[\"saidas-cotacao.json\"]"), "");

            // E3: espiao ligado de novo e --regravar com *: as chamadas dos outros casos ficam.
            parar(ligados);
            antigo.outro = espiao(p, ligados, "--destino", destino);
            Saida e3 = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--espiao", antigo.outro, "--regravar", "'GERAL-ext*'");
            espera("E3: --regravar com *, com as aspas do cmd", e3, 0, "GRAVADO GERAL-externo: 200");
            certo("E3: --regravar com * so regrava o que casa", !e3.texto.contains("GRAVADO GERAL-cotacao"), fim(e3.texto));
            s = Files.readString(fs).replaceAll("\\s+", "");
            certo("E3: o espiao novo continua o arquivo", vezes(s, "\"caso\":\"GERAL-cotacao\"") == 1 && vezes(s, "\"caso\":\"GERAL-externo\"") == 1, s);
            espera("E3: --regravar com * que nao acha caso", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "NADA-*"), 2,
                    "--regravar cita um caso que nao existe: NADA-*");

            // E4: o novo no mesmo dia. Sem regra, o identificador novo reprova; a regra com * no caminho passa.
            parar(ligados);
            novo.outro = espiao(p, ligados, "--repetir");
            espera("E4: o novo com o espiao repetindo", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro, "--juntas", "0"), 0, "IGUAL (3 casos)");
            espera("E4: identificador novo sem regra reprova", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 1, "cabecalho:x-request-id");
            String uuid = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";
            String regraUuid = "{\"caso\": \"GERAL-cotacao\", \"onde\": \"saida:GET /taxa/* > cabecalho:x-request-id\", \"formato\": \"" + uuid + "\", \"motivo\": \"identificador novo a cada chamada\"}";
            escrever(m.resolve("contrato/ruido.json"), "[" + regraUuid + "]\n");
            espera("E4: regra com * no caminho", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 0, "IGUAL");

            // E5: o novo em outro dia. A chamada gravada com a data de antes acha a de hoje pela forma do caminho, e a data aparece no lugar caminho.
            parar(ligados);
            String antes = java.time.LocalDate.now().minusDays(3).toString();
            Files.writeString(fs, Files.readString(fs).replace(hoje, antes));
            novo.outro = espiao(p, ligados, "--repetir");
            espera("E5: em outro dia, o espiao acha a resposta gravada", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro, "--juntas", "0"), 0,
                    "IGUAL (3 casos)");
            espera("E5: a data do caminho aparece", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 1, "caminho da chamada", "/taxa/" + antes + "/cotacao?x=1");
            String regraDia = "{\"caso\": \"GERAL-cotacao\", \"onde\": \"saida:GET /taxa/* > caminho\", \"formato\": \"^/taxa/\\\\d{4}-\\\\d{2}-\\\\d{2}/cotacao\\\\?x=1$\", \"motivo\": \"data de hoje no caminho\"}";
            escrever(m.resolve("contrato/ruido.json"), "[" + regraUuid + ",\n " + regraDia + "]\n");
            espera("E5: com a regra do caminho, passa", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 0, "IGUAL");

            // E6: troca de negocio no pedido ao outro sistema continua reprovando, mesmo com as duas regras.
            novo.defeitos.add("saida");
            espera("E6: o novo manda outro valor ao outro sistema", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--espiao", novo.outro, "--caso", "GERAL-cotacao", "--juntas", "0"),
                    1, "REPROVA GERAL-cotacao");
            espera("E6: e a comparacao das chamadas acusa", rodar(p, "Contrato", "comparar-saidas", "--nome", "cotacao"), 1, "chamada a menos", "chamada a mais");
            novo.defeitos.clear();

            // E7: regra de saida em lugar que nao muda, e regra sem o lugar da chamada.
            escrever(m.resolve("contrato/ruido.json"), "[" + regraUuid + ",\n " + regraDia + ",\n"
                    + " {\"caso\": \"GERAL-cotacao\", \"onde\": \"saida:GET /taxa/* > cabecalho:x-sistema\", \"formato\": \"^[a-z]+$\", \"motivo\": \"muda a cada chamada\"},\n"
                    + " {\"caso\": \"GERAL-externo\", \"onde\": \"saida:GET /taxa*\", \"formato\": \"^[a-z]+$\", \"motivo\": \"muda a cada chamada\"}]\n");
            Saida e7 = rodar(p, "Espec", "conferir");
            espera("E7: regra de saida sem prova", e7, 1, "saida:GET /taxa/* > cabecalho:x-sistema (caso GERAL-cotacao) nao mudou entre as duas chamadas iguais que o espiao viu",
                    "precisa do lugar da chamada depois de \" > \"");
            certo("E7: as regras com prova passam", !e7.texto.contains("x-request-id (caso") && !e7.texto.contains("> caminho (caso"), fim(e7.texto));
            escrever(m.resolve("contrato/ruido.json"), "[" + regraUuid + ",\n " + regraDia + "]\n");

            // E8: com contrato/saidas-cotacao.json, o caso gravado sem o espiao ligado reprova no conferir, com o comando pronto.
            parar(ligados);
            espera("E8: gravar sem --espiao avisa", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-005-ok"), 0,
                    "AVISO: existe contrato/saidas-cotacao.json, e este gravar roda sem --espiao", "GRAVADO ROTA-005-ok: 200");
            espera("E8: o conferir cobra o caso gravado sem o espiao", rodar(p, "Espec", "conferir"), 1,
                    "existe contrato/saidas-cotacao.json, mas 1 caso foi gravado sem esse espiao ligado: ROTA-005-ok", "--regravar ROTA-005-ok.");

            // E9: o total de pontos de atencao vem por tipo, com um exemplo de cada.
            novo.defeitos.add("ordem");
            espera("E9: atencao por tipo na tela", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "ROTA-005-ok", "--juntas", "0"), 0,
                    "Atencao nao reprova", "1 ordem dos campos, em 1 caso. Exemplo: ROTA-005-ok");
            String rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("E9: atencao por tipo no relatorio", rel.contains("## Pontos de aten\u00e7\u00e3o, por tipo") && rel.contains("| ordem dos campos | 1 | 1 |"), rel);
            novo.defeitos.clear();

            // E10: a chamada que passa do limite diz o que fazer (linha A14: o Spring corta o download aos 30 s, com status 200).
            antigo.defeitos.add("lento");
            espera("E10: tempo esgotado com o que fazer", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "ROTA-005-ok", "--espera", "1"), 1,
                    "ROTA-005-ok: passou de 1 s sem terminar. Se e download grande ou lento, use --espera 120");
            antigo.defeitos.clear();

            // E11: variacoes novas do sugerir. GET com Content-Type ganha a variacao sem ele (linha E17); POST e PUT ganham a de proxy (F4),
            // e a raiz do contexto tambem, porque redireciona com Location.
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"ROTA-005-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/1\", \"cabecalhos\": {\"Content-Type\": \"application/json\"}},\n"
                    + " {\"id\": \"ROTA-002-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens\", \"corpo\": {\"nome\": \"a\"}, \"repetir\": false}]\n");
            Saida e11 = rodar(p, "Contrato", "sugerir");
            String cs = Files.readString(m.resolve("contrato/casos.json")).replaceAll("\\s+", "");
            // O sugerir sai com 1 por causa dos rascunhos das rotas sem caso; aqui so interessam as variacoes.
            certo("E11: GET com Content-Type ganha a variacao sem ele", cs.contains("\"id\":\"ROTA-005-v-sem-tipo\""), fim(e11.texto) + "\n" + cs);
            certo("E11: POST ganha a variacao de proxy", cs.contains("\"id\":\"ROTA-002-v-proxy\"") && cs.contains("\"X-Forwarded-Proto\":\"https\""), cs);
            certo("E11: a raiz do contexto atras do proxy", cs.contains("\"id\":\"GERAL-v-proxy\",\"metodo\":\"GET\",\"caminho\":\"/app\","), cs);
        } finally {
            parar(ligados);
            taxa.stop(0);
        }
    }

    /** Liga um espiao das chamadas ao sistema de cotacao numa porta livre e devolve o endereco dele. */
    static String espiao(Path p, List<Process> ligados, String... args) throws Exception {
        int porta = livre();
        List<String> a = new ArrayList<>(List.of("espiao", "--porta", "" + porta, "--nome", "cotacao"));
        a.addAll(Arrays.asList(args));
        ligados.add(processo(p, "Contrato", a.toArray(String[]::new)).redirectErrorStream(true).redirectOutput(raiz.resolve("espiao-" + porta + ".txt").toFile()).start());
        abriu(porta);
        return "http://127.0.0.1:" + porta;
    }

    static void parar(List<Process> ps) throws InterruptedException {
        for (Process x : ps) {
            x.destroy();
            x.waitFor();
        }
        ps.clear();
    }

    static int vezes(String s, String trecho) {
        int n = 0;
        for (int i = s.indexOf(trecho); i >= 0; i = s.indexOf(trecho, i + 1)) {
            n++;
        }
        return n;
    }


    // --------------------------------------------------------------- ataques6

    /**
     * Rodada 6, achados do segundo servico de teste (EJB, JPA, XML, upload e CSV): ruido em corpo que nao e JSON, data de hoje
     * em cabecalho e em texto, corpo em arquivo, multipart montado pela ferramenta e a reprise do antigo depois de reiniciar.
     */
    static void ataques6() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("ataques6");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            byte[] planilha = new byte[256];
            for (int i = 0; i < planilha.length; i++) {
                planilha[i] = (byte) i;
            }
            Path arq = m.resolve("contrato/arquivos/planilha.bin");
            Files.createDirectories(arq.getParent());
            Files.write(arq, planilha);
            String resumo = Servico.resumo(planilha);
            Path casos = m.resolve("contrato/casos.json");
            String todos = "[{\"id\": \"GERAL-xml\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/xml\"},\n"
                    + " {\"id\": \"GERAL-csv\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/csv\"},\n"
                    + " {\"id\": \"GERAL-arquivo\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/upload\", \"cabecalhos\": {\"Content-Type\": \"application/octet-stream\"},"
                    + " \"corpoArquivo\": \"arquivos/planilha.bin\", \"repetir\": false},\n"
                    + " {\"id\": \"GERAL-partes\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/upload\", \"partes\": [{\"nome\": \"descricao\", \"valor\": \"conta de luz\"},"
                    + " {\"nome\": \"arquivo\", \"arquivo\": \"arquivos/planilha.bin\", \"tipo\": \"application/vnd.ms-excel\"}], \"repetir\": false},\n"
                    + " {\"id\": \"GERAL-pedido\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/pedido\", \"corpo\": {\"item\": 1}, \"repetir\": false}]\n";
            escrever(casos, todos);
            String hoje = java.time.LocalDate.now().toString();
            // A hora do XML como fica escrita no JSON: cada \ dobrado.
            String hora = "\\\\d{4}-\\\\d{2}-\\\\d{2}T\\\\d{2}:\\\\d{2}:\\\\d{2}\\\\.\\\\d{6}";

            // G1: no XML, a hora da criacao muda entre as duas chamadas iguais. A sugestao e uma regra "texto:" com um grupo,
            // e a gravacao guarda o pedaco que mudou, que e a prova da regra. No CSV, a data de hoje no corpo e no Last-Modified.
            Saida g1 = rodar(p, "Contrato", "gravar", "--base", antigo.base());
            espera("G1: grava os cinco casos", g1, 0, "GRAVADO GERAL-xml: 200", "GRAVADO GERAL-csv: 200", "GRAVADO GERAL-arquivo: 200", "GRAVADO GERAL-partes: 200",
                    "GRAVADO GERAL-pedido: 200");
            String sug = Files.readString(m.resolve("relatorios/ruido-sugerido.json")).replaceAll("\\s+", "");
            certo("G1: sugestao de regra texto: para o XML", sug.contains("\"onde\":\"texto:<criadoEm>(" + hora + ")</criadoEm>\",\"formato\":\"^" + hora + "$\""), sug);
            String xml = Files.readString(m.resolve("contrato/respostas/GERAL-xml.json")).replaceAll("\\s+", "");
            certo("G1: a gravacao guarda o pedaco que mudou, com o lugar dele", xml.contains("\"trechos\":[{\"pedaco\":11,\"valor\":\"" + hoje + "T"), xml);
            certo("G1: a data de hoje no XML fica marcada", xml.contains("\"gerados\":[\"corpo\"]"), xml);
            String csv = Files.readString(m.resolve("contrato/respostas/GERAL-csv.json")).replaceAll("\\s+", "");
            certo("G1: a data de hoje no Last-Modified e no CSV fica marcada", csv.contains("\"gerados\":[\"cabecalho:last-modified\",\"corpo\"]")
                    && csv.contains("\"trechos\":[{\"pedaco\":5,\"valor\":\"" + hoje + "\"}]"), csv);
            String ped = Files.readString(m.resolve("contrato/respostas/GERAL-pedido.json")).replaceAll("\\s+", "");
            certo("G1: no XML do caso que nao repete, o <id> fica como gerado", ped.contains("\"gerados\":[\"corpo\"]") && ped.contains("\"trechos\":[{\"pedaco\":2,\"valor\":\"101\"}]"), ped);
            espera("G1: o aviso traz a regra texto: pronta", g1, 0, "em GERAL-xml (data de hoje, que muda em outro dia): {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<criadoEm>(" + hora + ")</criadoEm>\"",
                    "cabecalho:last-modified em GERAL-csv (data de hoje, que muda em outro dia)", "\"onde\": \"texto:1;a;(\\\\d{4}-\\\\d{2}-\\\\d{2})\\\\n\"");
            espera("G1: o conferir lembra da regra texto: no corpo que nao e JSON", rodar(p, "Espec", "conferir"), 1, "corpo em 3 casos de GERAL", "cabecalho:last-modified em GERAL-csv",
                    "No corpo que nao e JSON, a regra e \"texto:\" com um grupo");

            // G2: o novo no mesmo dia. Sem regra, a hora do XML reprova. Com a regra "texto:", so o grupo e trocado, dos dois lados.
            espera("G2: sem regra, o XML reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-xml", "--juntas", "0"), 1, "REPROVA GERAL-xml");
            String regraXml = "{\"caso\": \"GERAL-xml\", \"onde\": \"texto:<criadoEm>([^<]*)</criadoEm>\", \"formato\": \"^" + hora + "$\", \"motivo\": \"hora da criacao\"}";
            String regraLm = "{\"caso\": \"GERAL-csv\", \"onde\": \"cabecalho:last-modified\", \"formato\": \"^[A-Z][a-z]{2}, \\\\d{1,2} [A-Z][a-z]{2} \\\\d{4} \\\\d{2}:\\\\d{2}:\\\\d{2} GMT$\","
                    + " \"motivo\": \"hora em que o arquivo foi gerado\"}";
            String regraCsv = "{\"caso\": \"GERAL-csv\", \"onde\": \"texto:;(\\\\d{4}-\\\\d{2}-\\\\d{2})\\\\n\", \"formato\": \"^\\\\d{4}-\\\\d{2}-\\\\d{2}$\", \"motivo\": \"data do dia\"}";
            Path ruido = m.resolve("contrato/ruido.json");
            String regraId = "{\"caso\": \"GERAL-pedido\", \"onde\": \"texto:<id>(\\\\d+)</id>\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero do pedido, gerado\"}";
            String boas = "[" + regraXml + ",\n " + regraLm + ",\n " + regraCsv + ",\n " + regraId + "]\n";
            escrever(ruido, boas);
            novo.pedidos.set(200);
            espera("G2: com as regras, passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "IGUAL (5 casos)");

            // G3: valor fora do formato reprova, mesmo com a regra: o grupo so e trocado quando segue o formato.
            novo.defeitos.add("xml-formato");
            espera("G3: a hora em outro formato no XML reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-xml", "--juntas", "0"), 1,
                    "REPROVA GERAL-xml", "formato");
            novo.defeitos.clear();

            // G4: troca de negocio fora do grupo continua reprovando.
            novo.defeitos.add("xml-preco");
            espera("G4: o preco que mudou no XML reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-xml", "--juntas", "0"), 1, "REPROVA GERAL-xml");
            novo.defeitos.clear();

            // G5: em outro dia, a data do CSV e o Last-Modified mudam. As regras, com prova na gravacao, seguram; sem a do texto, reprova.
            novo.diasAFrente = 3;
            espera("G5: em outro dia, com as regras, passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-csv", "--juntas", "0"), 0, "IGUAL");
            escrever(ruido, "[" + regraXml + ",\n " + regraLm + ",\n " + regraId + "]\n");
            espera("G5: sem a regra do texto, a data do CSV reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-csv", "--juntas", "0"), 1,
                    "REPROVA GERAL-csv");
            novo.diasAFrente = 0;
            escrever(ruido, boas);

            // G6: o conferir cobra a regra "texto:": dois grupos, nada achado, valor sem prova e formato que nao aceita o gravado.
            Saida g6a = rodar(p, "Espec", "conferir");
            certo("G6: as regras com prova passam no conferir", !g6a.texto.contains("texto:<criadoEm>([^<]*)</criadoEm> (caso") && !g6a.texto.contains("texto:;(")
                    && !g6a.texto.contains("texto:<id>(")
                    && !g6a.texto.contains("corpo em"), fim(g6a.texto));
            escrever(ruido, boas.substring(0, boas.length() - 2) + ",\n"
                    + " {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<criadoEm>(\\\\d+)-(\\\\d+)\", \"formato\": \"^\\\\d+$\", \"motivo\": \"muda\"},\n"
                    + " {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<nada>(\\\\d+)</nada>\", \"formato\": \"^\\\\d+$\", \"motivo\": \"muda\"},\n"
                    + " {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<preco>([^<]*)</preco>\", \"formato\": \"^\\\\d+\\\\.\\\\d{2}$\", \"motivo\": \"muda\"},\n"
                    + " {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<criadoEm>(\\\\d{4}-[^<]*)</criadoEm>\", \"formato\": \"^\\\\d{2}/\\\\d{2}/\\\\d{4}$\", \"motivo\": \"muda\"},\n"
                    + " {\"caso\": \"GERAL-xml\", \"onde\": \"texto:<criadoEm>([^<]*</criadoEm><preco>[^<]*)</preco>\", \"formato\": \"^" + hora + "</criadoEm><preco>\\\\d+\\\\.\\\\d{2}$\", \"motivo\": \"muda\"},\n"
                    + " {\"caso\": \"GERAL-pedido\", \"onde\": \"texto:<quantidade>(\\\\d+)</quantidade>\", \"formato\": \"^\\\\d+$\", \"motivo\": \"muda\"}]\n");
            espera("G6: o conferir cobra as regras texto: tortas", rodar(p, "Espec", "conferir"), 1,
                    "a regra texto:<criadoEm>(\\d+)-(\\d+) (caso GERAL-xml) precisa de um grupo entre parenteses, so um",
                    "a regra texto:<nada>(\\d+)</nada> (caso GERAL-xml) nao acha nada no corpo gravado desses casos",
                    "texto:<preco>([^<]*)</preco> (caso GERAL-xml) pega valor que nao mudou entre as duas chamadas iguais e nao tem cara de gerado: GERAL-xml: 1.50",
                    "o formato de texto:<criadoEm>(\\d{4}-[^<]*)</criadoEm> (caso GERAL-xml) nao aceita o valor gravado em GERAL-xml: " + hoje + "T",
                    "texto:<criadoEm>([^<]*</criadoEm><preco>[^<]*)</preco> (caso GERAL-xml) pega valor que nao mudou entre as duas chamadas iguais e nao tem cara de gerado: GERAL-xml: "
                            + hoje + "T",
                    "texto:<quantidade>(\\d+)</quantidade> (caso GERAL-pedido) pega valor que nao mudou entre as duas chamadas iguais e nao tem cara de gerado: GERAL-pedido: 101");
            espera("G6: o comparar recusa a regra com dois grupos", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-xml", "--juntas", "0"), 2,
                    "precisa de um grupo entre parenteses, so um");
            escrever(ruido, boas);

            // G7: o corpo em arquivo vai byte a byte, o multipart e montado com boundary, e o resumo do arquivo entra no pedido.
            String up = Files.readString(m.resolve("contrato/respostas/GERAL-arquivo.json")).replaceAll("[\\s\\\\]+", "");
            certo("G7: o arquivo foi mandado byte a byte", up.contains("\"bytes\":256,\"resumo\":\"" + resumo + "\""), up);
            certo("G7: a gravacao guarda o resumo do arquivo", up.contains("\"arquivos\":{\"arquivos/planilha.bin\":\"" + Servico.resumo(planilha).substring(0, 12)), up);
            String pt = Files.readString(m.resolve("contrato/respostas/GERAL-partes.json")).replaceAll("[\\s\\\\]+", "");
            certo("G7: o multipart sai com boundary e as duas partes", pt.contains("\"descricao\":{\"bytes\":12,") && pt.contains("\"arquivo\":{\"bytes\":256,\"resumo\":\"" + resumo + "\"}"), pt);
            espera("G7: sem .gitattributes, o conferir cobra", rodar(p, "Espec", "conferir"), 1, "nenhum .gitattributes marca como binario o que os casos mandam: arquivos/planilha.bin",
                    "Crie contrato/arquivos/.gitattributes com a linha: * binary");
            escrever(m.resolve("contrato/arquivos/.gitattributes"), "* binary\n");
            Saida g7 = rodar(p, "Espec", "conferir");
            certo("G7: com * binary, para de cobrar", !g7.texto.contains("nenhum .gitattributes"), fim(g7.texto));
            planilha[0] = 9;
            Files.write(arq, planilha);
            espera("G7: o gravar diz qual arquivo mudou", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 1,
                    "MUDOU   GERAL-arquivo: contrato/arquivos/planilha.bin mudou depois da gravacao, e com ele o pedido do caso. Use --regravar GERAL-arquivo", "MUDOU   GERAL-partes");
            espera("G7: o comparar tambem acusa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-arquivo", "--juntas", "0"), 1, "o caso mudou depois de gravado");
            Files.delete(arq);
            espera("G7: arquivo que falta no conferir", rodar(p, "Espec", "conferir"), 1, "o caso GERAL-arquivo manda contrato/arquivos/planilha.bin, que nao existe");
            espera("G7: arquivo que falta no gravar", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "GERAL-arquivo"), 1,
                    "FALHOU  GERAL-arquivo: falta o arquivo contrato/arquivos/planilha.bin do caso GERAL-arquivo");
            planilha[0] = 0;
            Files.write(arq, planilha);
            escrever(casos, todos.replace("\"corpoArquivo\": \"arquivos/planilha.bin\"", "\"corpoArquivo\": \"../segredo.txt\""));
            espera("G7: arquivo fora de contrato/ no comparar", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-arquivo"), 2,
                    "O arquivo do caso GERAL-arquivo precisa ficar dentro de contrato/, com barra normal");
            espera("G7: arquivo fora de contrato/ no conferir", rodar(p, "Espec", "conferir"), 1, "o caso GERAL-arquivo manda ../segredo.txt, fora de contrato/");
            escrever(casos, todos.replace("\"corpoArquivo\": \"arquivos/planilha.bin\"", "\"corpoArquivo\": \"arquivos/planilha.bin\", \"corpo\": {\"a\": 1}"));
            espera("G7: dois corpos no mesmo caso", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-arquivo"), 2,
                    "O caso GERAL-arquivo tem mais de um corpo. Use um so: corpo, corpoTexto, corpoArquivo ou partes.");
            escrever(casos, todos.replace("{\"nome\": \"descricao\"", "{\"nome\": \"descricao\\\"; filename=\\\"x\""));
            espera("G7: parte com aspas no nome", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-partes"), 2,
                    "O nome de uma parte do caso GERAL-partes tem aspas ou quebra de linha");
            Path fora = escrever(p.resolve("fora.txt"), "segredo da maquina\n");
            boolean link;
            try {
                Files.createSymbolicLink(m.resolve("contrato/arquivos/link.bin"), fora.toAbsolutePath());
                link = true;
            } catch (UnsupportedOperationException | IOException | SecurityException e) {
                link = false; // Windows sem permissao para link: o teste do link nao roda
            }
            if (link) {
                escrever(casos, todos.replace("\"corpoArquivo\": \"arquivos/planilha.bin\"", "\"corpoArquivo\": \"arquivos/link.bin\""));
                espera("G7: link para fora de contrato/ no conferir", rodar(p, "Espec", "conferir"), 1,
                        "o caso GERAL-arquivo manda contrato/arquivos/link.bin, que e um link para fora de contrato/");
                espera("G7: link para fora de contrato/ no gravar", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "GERAL-arquivo"), 1,
                        "FALHOU  GERAL-arquivo: contrato/arquivos/link.bin do caso GERAL-arquivo e um link para fora de contrato/");
                Files.delete(m.resolve("contrato/arquivos/link.bin"));
            }
            escrever(casos, todos);
            espera("G7: com o arquivo de volta, passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "IGUAL (5 casos)");

            // G8: rota multipart no inventario. O rascunho sai com uma parte por @FormDataParam, sem Content-Type: a ferramenta monta o boundary.
            Path q = projeto("ataques6-multipart");
            escrever(q.resolve("src/main/java/ex/ArquivoResource.java"), "package ex;\nimport java.io.InputStream;\nimport javax.ws.rs.*;\nimport javax.ws.rs.core.*;\n"
                    + "import org.glassfish.jersey.media.multipart.FormDataContentDisposition;\nimport org.glassfish.jersey.media.multipart.FormDataParam;\n"
                    + "@Path(\"arquivos\")\npublic class ArquivoResource {\n    @POST @Consumes(MediaType.MULTIPART_FORM_DATA)\n"
                    + "    public Response envia(@FormDataParam(\"arquivo\") InputStream in, @FormDataParam(\"arquivo\") FormDataContentDisposition d,\n"
                    + "            @FormDataParam(\"descricao\") String descricao) { return Response.ok().build(); }\n"
                    + "    @POST @Path(\"form\") @Consumes(MediaType.APPLICATION_FORM_URLENCODED)\n"
                    + "    public Response form(@FormParam(\"nome\") String nome) { return Response.ok().build(); }\n}\n");
            rodar(q, "Inventario");
            Saida g8 = rodar(q, "Contrato", "sugerir");
            String cq = Files.readString(q.resolve(MUDANCA).resolve("contrato/casos.json")).replaceAll("\\s+", "");
            Matcher mq = Pattern.compile("\\{\"id\":\"ROTA-\\d+-ok\",\"metodo\":\"POST\",\"caminho\":\"/app/api/arquivos\"[^\\n]*?\"ajuda\":\"[^\"]*\"}").matcher(cq);
            String rq = mq.find() ? mq.group() : "";
            certo("G8: rascunho de multipart com as partes", rq.contains("\"partes\":[{\"nome\":\"arquivo\",\"arquivo\":\"arquivos/PREENCHER\",\"nomeDoArquivo\":\"PREENCHER\"},"
                    + "{\"nome\":\"descricao\",\"valor\":\"PREENCHER\"}]") && !rq.contains("Content-Type") && rq.contains("montaomultipartcomboundary"), fim(g8.texto) + "\n" + cq);

            // G8b: com o rascunho preenchido, o sugerir escreve as variacoes de tamanho: upload de 11 MB (o Spring Boot corta em 1 MB por
            // arquivo e 10 MB por pedido) e formulario de 3 MB (linha C9). O conteudo grande sai de ${repetir:...}, sem arquivo no git.
            Path qm = q.resolve(MUDANCA);
            String idUp = rq.replaceFirst("^\\{\"id\":\"(ROTA-\\d+)-ok\".*", "$1");
            Matcher mf = Pattern.compile("\\{\"id\":\"(ROTA-\\d+)-ok\",\"metodo\":\"POST\",\"caminho\":\"/app/api/arquivos/form\"").matcher(cq);
            String idForm = mf.find() ? mf.group(1) : "ROTA-sem-form";
            Files.createDirectories(qm.resolve("contrato/arquivos"));
            Files.write(qm.resolve("contrato/arquivos/a.bin"), new byte[] {1, 2, 3});
            escrever(qm.resolve("contrato/arquivos/.gitattributes"), "* binary\n");
            escrever(qm.resolve("contrato/casos.json"), "[{\"id\": \"" + idUp + "-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/arquivos\", \"partes\": ["
                    + "{\"nome\": \"arquivo\", \"arquivo\": \"arquivos/a.bin\", \"nomeDoArquivo\": \"a.bin\"}, {\"nome\": \"descricao\", \"valor\": \"conta\"}], \"repetir\": false},\n"
                    + " {\"id\": \"" + idForm + "-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/arquivos/form\", \"cabecalhos\": {\"Content-Type\": \"application/x-www-form-urlencoded\"},"
                    + " \"corpoTexto\": \"nome=ana\", \"repetir\": false}]\n");
            rodar(q, "Contrato", "sugerir");
            String cv = Files.readString(qm.resolve("contrato/casos.json")).replaceAll("\\s+", "");
            certo("G8b: variacao de upload grande", cv.contains("\"id\":\"" + idUp + "-v-upload-grande\"") && cv.contains("{\"nome\":\"arquivo\",\"nomeDoArquivo\":\"a.bin\",\"valor\":\"${repetir:11534336:a}\"}"), cv);
            certo("G8b: variacao de formulario grande", cv.contains("\"id\":\"" + idForm + "-v-formulario-grande\"") && cv.contains("\"corpoTexto\":\"nome=ana&kraken=${repetir:3145728:a}\""), cv);
            espera("G8b: o upload grande vai inteiro", rodar(q, "Contrato", "gravar", "--base", antigo.base(), "--regravar", idUp + "-v-upload-grande"), 1, "GRAVADO " + idUp + "-v-upload-grande: 200");
            String ug = Files.readString(qm.resolve("contrato/respostas/" + idUp + "-v-upload-grande.json")).replaceAll("[\\s\\\\]+", "");
            certo("G8b: 11 MB na parte do arquivo, com o nome dele", ug.contains("\"arquivo\":{\"bytes\":11534336,"), ug.length() > 600 ? ug.substring(0, 600) : ug);
        }

        // G9: a reprise. O antigo reiniciado devolve as duas violacoes do mesmo campo em outra ordem: o conferir cobra antes do fim.
        try (Servico antigo = new Servico()) {
            Path r = projeto("ataques6-reprise");
            Path rm = r.resolve(MUDANCA);
            rodar(r, "Inventario");
            escrever(rm.resolve("contrato/casos.json"), "[{\"id\": \"GERAL-violacoes\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/violacoes\", \"corpo\": {\"nome\": \"\"}, \"repetir\": false}]\n");
            espera("G9: grava as duas violacoes", rodar(r, "Contrato", "gravar", "--base", antigo.base()), 0, "GRAVADO GERAL-violacoes: 400");
            espera("G9: sem reprise, o conferir avisa", rodar(r, "Espec", "conferir"), 1, "falta a reprise. Reinicie o servico antigo",
                    "java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base ENDERECO-DO-ANTIGO --reprise");
            espera("G9: a reprise e de todos os casos", rodar(r, "Contrato", "comparar", "--base", antigo.base(), "--reprise", "--caso", "GERAL-*"), 2,
                    "A reprise compara o antigo com a gravacao, em todos os casos");
            antigo.ordem.incrementAndGet();
            espera("G9: a reprise acha a ordem trocada", rodar(r, "Contrato", "comparar", "--base", antigo.base(), "--reprise", "--juntas", "0"), 1,
                    "REPROVA GERAL-violacoes");
            espera("G9: o conferir cobra a reprise que deu diferenca", rodar(r, "Espec", "conferir"), 1,
                    "a reprise deu diferenca no proprio servico antigo, depois de reiniciar: GERAL-violacoes", "como uma violacao por campo");
            trocar(rm.resolve("contrato/casos.json"), "{\"nome\": \"\"}", "{\"nome\": \"curto\"}");
            espera("G9: grava de novo com uma violacao so", rodar(r, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "GERAL-violacoes"), 0, "GRAVADO GERAL-violacoes: 400");
            espera("G9: a reprise velha e de outra gravacao", rodar(r, "Espec", "conferir"), 1, "relatorios/reprise.md e de outra gravacao");
            antigo.ordem.incrementAndGet();
            espera("G9: a reprise nova passa", rodar(r, "Contrato", "comparar", "--base", antigo.base(), "--reprise", "--juntas", "0"), 0, "IGUAL");
            Saida g9 = rodar(r, "Espec", "conferir");
            certo("G9: com a reprise igual, o conferir nao fala dela", !g9.texto.contains("reprise"), fim(g9.texto));
        }
    }


    // --------------------------------------------------------------- ataques7

    /**
     * Rodada 7: o formato sugerido precisa aceitar outro dia (Last-Modified, data com espacos no texto), a regra sugerida fica
     * no lugar do pedaco que mudou, e o aviso de dado pessoal tambem le os arquivos que o caso manda.
     */
    static void ataques7() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("ataques7");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            Files.createDirectories(m.resolve("contrato/arquivos"));
            escrever(m.resolve("contrato/arquivos/.gitattributes"), "* binary\n");
            escrever(m.resolve("contrato/arquivos/clientes.csv"), "nome;documento\nAna Souza;" + cpfDeTeste() + "\n");
            Files.write(m.resolve("contrato/arquivos/planilha.xlsx"), new byte[] {'P', 'K', 3, 4, 20, 0, 6, 0});
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"GERAL-csv\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/csv\"},\n"
                    + " {\"id\": \"GERAL-rodape\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/rodape\"},\n"
                    + " {\"id\": \"GERAL-visitas\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/visitas\"},\n"
                    + " {\"id\": \"GERAL-clientes\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/upload\", \"partes\": [{\"nome\": \"lista\", \"arquivo\": \"arquivos/clientes.csv\"},"
                    + " {\"nome\": \"planilha\", \"arquivo\": \"arquivos/planilha.xlsx\"}], \"repetir\": false}]\n");
            Saida h = rodar(p, "Contrato", "gravar", "--base", antigo.base());
            espera("H0: grava os quatro casos", h, 0, "GRAVADO GERAL-csv: 200", "GRAVADO GERAL-rodape: 200", "GRAVADO GERAL-visitas: 200", "GRAVADO GERAL-clientes: 200");

            // H1: o formato sugerido para o Last-Modified aceita outro dia da semana, outro mes e dia de um digito.
            String rfc = "[A-Z][a-z]{2}, \\\\d{1,2} [A-Z][a-z]{2} \\\\d{4} \\\\d{2}:\\\\d{2}:\\\\d{2} GMT";
            String lm = linhaDeRegra(h.texto, "\"onde\": \"cabecalho:last-modified\"");
            certo("H1: formato do Last-Modified que aceita outro dia", lm.contains("\"formato\": \"^" + rfc + "$\""), lm);
            // H2: a data com espacos dentro do texto vira regra "texto:" do trecho inteiro, com prova nos pedacos dela.
            String rd = linhaDeRegra(h.texto, "\"caso\": \"GERAL-rodape\"");
            certo("H2: regra texto: para a data com espacos", rd.contains("\"onde\": \"texto:Gerado em (" + rfc + ")\\\\n\""), rd);
            String rod = Files.readString(m.resolve("contrato/respostas/GERAL-rodape.json")).replaceAll("\\s+", "");
            certo("H2: os pedacos da data ficam como trechos", rod.contains("\"valor\":\"" + java.time.LocalDate.now().getYear() + "\"") && rod.contains("\"valor\":\"GMT\"")
                    && rod.contains("\"gerados\":[\"corpo\"]"), rod);
            String cs = linhaDeRegra(h.texto, "\"caso\": \"GERAL-csv\", \"onde\": \"texto:");
            escrever(m.resolve("contrato/ruido.json"), "[" + lm.replace("PREENCHER", "hora em que o arquivo foi gerado") + ",\n " + rd.replace("PREENCHER", "data do relatorio")
                    + ",\n " + cs.replace("PREENCHER", "data do dia") + "]\n");
            Saida hc = rodar(p, "Espec", "conferir");
            certo("H2: as regras copiadas do aviso passam no conferir", !hc.texto.contains("texto:Gerado em (") && !hc.texto.contains("cabecalho:last-modified (caso")
                    && !hc.texto.contains("texto:1;a;("), fim(hc.texto));
            novo.diasAFrente = 3;
            espera("H1 e H2: em outro dia, com as regras copiadas do aviso, passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-csv,GERAL-rodape",
                    "--juntas", "0"), 0, "IGUAL");
            novo.defeitos.add("rodape-total");
            espera("H2: o total que mudou no texto reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-rodape", "--juntas", "0"), 1, "REPROVA GERAL-rodape");
            novo.defeitos.clear();
            novo.diasAFrente = 0;

            // H3: o contador que muda ganha a regra no lugar dele, e nao no 12 que aparece dentro da data.
            String sug = Files.readString(m.resolve("relatorios/ruido-sugerido.json")).replaceAll("\\s+", "");
            certo("H3: a regra sugerida fica no lugar do pedaco que mudou", sug.contains("\"onde\":\"texto:<visitas>(\\\\d+)</visitas>\"") && !sug.contains("<data>2020-("), sug);

            // H4: o aviso de dado pessoal le o CSV mandado no multipart, e diz quando nao consegue ler o arquivo.
            espera("H4: CPF no arquivo do caso", h, 0, "cara de CPF");
            espera("H4: arquivo compactado avisa que nao foi lido", h, 0, "contrato/arquivos/planilha.xlsx e compactado ou binario");
            certo("H4: o valor do documento nao aparece na tela", !h.texto.contains(cpfDeTeste()), "mostrou");
        }
        limites7();
        ambiente7();
    }

    /**
     * H6: a senha do BASIC montada pela ferramenta com ${basico:USUARIO:VARIAVEL}, todas as variaveis que faltam de uma vez, a lista no design.md
     * e na primeira tarefa, e a trava do valor escrito em arquivo do repositorio. A senha e o token de teste nascem na hora: nenhum fica no codigo.
     */
    static void ambiente7() throws Exception {
        String senha = "k" + Long.toString(System.nanoTime(), 36) + "q";
        String token = "tk" + Long.toString(System.nanoTime() / 7, 36);
        Map<String, String> amb = Map.of("KRAKEN_SENHA_GESTORA", senha, "KRAKEN_SENHA_OUTRA", senha + "x", "KRAKEN_TOKEN_TESTE", token);
        String basico = java.util.Base64.getEncoder().encodeToString(("gestora:" + senha).getBytes(StandardCharsets.UTF_8));
        try (Servico antigo = new Servico()) {
            antigo.senha = senha;
            Path p = projeto("ataques7-ambiente");
            escrever(p.resolve("src/main/java/ex/ItemResource.java"), "package ex;\nimport javax.ws.rs.*;\nimport javax.ws.rs.core.*;\n@Path(Rotas.ITENS)\n"
                    + "@Produces(MediaType.APPLICATION_JSON)\npublic class ItemResource {\n    @GET @Path(\"protegido\")\n    public Response protegido() { return Response.ok().build(); }\n}\n");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            rodar(p, "Contrato", "sugerir");
            String rasc = Files.readString(m.resolve("contrato/casos.json")).replaceAll("\\s+", "");
            Matcher mr = Pattern.compile("\\{\"id\":\"(ROTA-\\d+)-ok\",\"metodo\":\"GET\",\"caminho\":\"/app/api/itens/protegido\"").matcher(rasc);
            certo("H6: rascunho da rota protegida", mr.find(), rasc);
            String r = mr.group(1);
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"" + r + "-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/protegido?x=${repetir:20000000:ab}\"}]\n");
            espera("H6: repeticao grande demais para antes de gravar o primeiro caso", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 2,
                    "tem ${repetir:20000000:ab}, que passa de 32 MiB (33554432)");
            // Um token inventado, que nao e JWT, escrito legivel no caso.
            String legado = "[{\"id\": \"" + r + "-legado\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/protegido\", \"cabecalhos\": "
                    + "{\"Authorization\": \"Basic ${basico:gestora:KRAKEN_SENHA_GESTORA}\", \"X-Legado\": \"${base64:%s}\"}}]\n";
            for (String[] ruim : new String[][] {{"NAO-EXISTE:0001", "cita um charset que nao existe: NAO-EXISTE"}, {"US-ASCII:0001JOÃO  ", "tem uma letra que nao cabe em US-ASCII"},
                    {"UTF-8:{a}", "malformado"}, {"0001JOAO  ", "malformado"}}) {
                escrever(m.resolve("contrato/casos.json"), legado.replace("%s", ruim[0]));
                espera("H6: token inventado com defeito para antes da primeira chamada: " + ruim[0], rodar(p, amb, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 2, ruim[1]);
            }
            escrever(m.resolve("contrato/casos.json"), legado.replace("%s", "ISO-8859-1:0001JOÃO  20261230"));
            espera("H6: o token inventado e montado na hora", rodar(p, amb, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 0, "GRAVADO " + r + "-legado: 200");
            String gl = Files.readString(m.resolve("contrato/respostas/" + r + "-legado.json")).replace("\\\"", "\"");
            certo("H6: e o servico tira dele os mesmos campos, com o acento", gl.contains("\"agencia\":\"0001\",\"nome\":\"JOÃO\""), gl);
            espera("H6: o caso com token inventado entra na rodada ao mesmo tempo",
                    rodar(p, amb, "Contrato", "comparar", "--base", antigo.base(), "--sem-escrita", "--juntas", "0"), 0, "Fora desta conferencia: 0 casos");
            antigo.defeitos.add("token-em-utf8");
            espera("H6: servico novo que le o token em outro charset reprova", rodar(p, amb, "Contrato", "comparar", "--base", antigo.base(), "--juntas", "0"), 1, "nome");
            antigo.defeitos.remove("token-em-utf8");
            Files.delete(m.resolve("contrato/respostas/" + r + "-legado.json"));
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"" + r + "-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/protegido\", \"cabecalhos\": "
                    + "{\"Authorization\": \"Basic ${basico:gestora:KRAKEN_SENHA_GESTORA}\", \"X-Token\": \"${env:KRAKEN_TOKEN_TESTE}\"}},\n"
                    + " {\"id\": \"" + r + "-senha-errada\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/protegido\", \"cabecalhos\": {\"Authorization\": \"Basic ${basico:gestora:KRAKEN_SENHA_OUTRA}\"}}]\n");

            Saida s1 = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("H6: sem as variaveis, o gravar lista todas de uma vez", s1, 2,
                    "Faltam as variaveis de ambiente que os casos usam: KRAKEN_SENHA_GESTORA (1 caso), KRAKEN_SENHA_OUTRA (1 caso) e KRAKEN_TOKEN_TESTE (1 caso)");
            certo("H6: e para antes da primeira chamada", !Files.exists(m.resolve("contrato/respostas/" + r + "-ok.json")) && !s1.texto.contains("GRAVADO"), s1.texto);
            espera("H6: o ambiente diz qual falta, sem mostrar o valor", rodar(p, Map.of("KRAKEN_SENHA_GESTORA", senha), "Contrato", "ambiente"), 1,
                    "KRAKEN_SENHA_GESTORA (1 caso): definida", "KRAKEN_SENHA_OUTRA (1 caso): FALTA", "KRAKEN_TOKEN_TESTE (1 caso): FALTA", "Faltam 2");
            Saida g = rodar(p, amb, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("H6: o BASIC montado pela ferramenta passa no antigo, e a senha de outro nao", g, 0, "GRAVADO " + r + "-ok: 200", "GRAVADO " + r + "-senha-errada: 401");
            String gr = Files.readString(m.resolve("contrato/respostas/" + r + "-ok.json"));
            certo("H6: a gravacao nao guarda a senha, o base64 nem o token", !gr.contains(senha) && !gr.contains(basico) && !gr.contains(token)
                    && gr.replace("\\\"", "\"").contains("\"comToken\":true"), gr);
            certo("H6: a tela tambem nao", !g.texto.contains(senha) && !g.texto.contains(basico) && !g.texto.contains(token), "mostrou");
            espera("H6: com tudo definido, o ambiente passa", rodar(p, amb, "Contrato", "ambiente"), 0, "Todas definidas");
            espera("H6: caso com basico e env pode repetir e entra na rodada ao mesmo tempo",
                    rodar(p, amb, "Contrato", "comparar", "--base", antigo.base(), "--sem-escrita", "--juntas", "0"), 0, "Fora desta conferencia: 0 casos");

            // O valor escrito em arquivo do repositorio para a ferramenta. Sem git, a busca fica em openspec/.
            escrever(m.resolve("notas.md"), "Para testar na mao: curl -H 'Authorization: Basic " + basico + "' http://localhost:9080/app/api/itens/protegido\n");
            Saida v1 = rodar(p, amb, "Contrato", "comparar", "--base", antigo.base(), "--juntas", "0");
            espera("H6: o base64 da senha escrito em openspec/ para o comparar", v1, 2, "O valor da variavel KRAKEN_SENHA_GESTORA esta em openspec/changes/migrar-java25/notas.md",
                    "o repositorio nao guarda senha, token nem chave");
            certo("H6: a trava nao mostra o valor", !v1.texto.contains(senha) && !v1.texto.contains(basico), v1.texto);
            Files.delete(m.resolve("notas.md"));
            escrever(p.resolve("config/usuarios.xml"), "<basicRegistry><user name=\"gestora\" password=\"" + senha + "\"/></basicRegistry>\n");
            git(p, "init", "-q");
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "antes da migracao");
            espera("H6: arquivo que ja estava no git so avisa", rodar(p, amb, "Contrato", "ambiente"), 0,
                    "AVISO: o valor da variavel KRAKEN_SENHA_GESTORA esta em config/usuarios.xml, que ja estava no git antes desta mudanca", "Todas definidas");
            escrever(p.resolve("scripts/gravar.sh"), "export KRAKEN_TOKEN_TESTE=" + token + "\n");
            espera("H6: script novo com o token para a ferramenta", rodar(p, amb, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "*"), 2,
                    "O valor da variavel KRAKEN_TOKEN_TESTE esta em scripts/gravar.sh");
            escrever(p.resolve(".gitignore"), "scripts/\n");
            espera("H6: arquivo que o git ignora, como o .env, fica de fora", rodar(p, amb, "Contrato", "ambiente"), 0, "Todas definidas");
            Files.delete(p.resolve(".gitignore"));
            Files.delete(p.resolve("scripts/gravar.sh"));

            // A lista vai para o design.md e para a primeira tarefa: quem aprova e o implementador estao em outro chat.
            for (String f : List.of("proposal.md", "design.md", "desvios.md", "tasks.md")) {
                Files.copy(MODELOS.resolve(f), m.resolve(f));
            }
            rodar(p, "Espec", "gerar");
            rodar(p, "Espec", "gerar");
            String d = Files.readString(m.resolve("design.md"));
            String tk = Files.readString(m.resolve("tasks.md"));
            certo("H6: o gerar escreve uma linha por variavel no design.md, uma vez so", d.split("vel KRAKEN_SENHA_GESTORA \\(1 caso\\): PREENCHER", -1).length == 2
                    && d.contains("vel KRAKEN_SENHA_OUTRA (1 caso): PREENCHER") && d.contains("vel KRAKEN_TOKEN_TESTE (1 caso): PREENCHER")
                    && d.indexOf("KRAKEN_SENHA_GESTORA") > d.indexOf("Vers\u00e3o gravada:") && d.indexOf("KRAKEN_SENHA_GESTORA") < d.indexOf("## Risks"), d);
            certo("H6: e a primeira tarefa, com a conferencia", tk.split("## 0\\. Ambiente", -1).length == 2 && tk.indexOf("## 0. Ambiente") < tk.indexOf("## 1. Base")
                    && tk.contains("KRAKEN_SENHA_GESTORA (1 caso), KRAKEN_SENHA_OUTRA (1 caso) e KRAKEN_TOKEN_TESTE (1 caso)")
                    && tk.contains("Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java ambiente`"), tk);
            Saida c0 = rodar(p, "Espec", "conferir");
            certo("H6: o texto de ajuda da linha da variavel conta como nao preenchido", c0.texto.contains("design.md ainda tem") , fim(c0.texto));
            String preenchido = d.replaceAll("(vel KRAKEN_[A-Z_]+ \\(1 caso\\)): PREENCHER: .*", "$1: cofre de senhas do time de teste, pasta Kraken");
            escrever(m.resolve("design.md"), preenchido);
            Saida c1 = rodar(p, "Espec", "conferir");
            certo("H6: com as linhas preenchidas, o conferir nao cobra as variaveis", !c1.texto.contains("falta dizer de onde vem") && !c1.texto.contains("nao pede ao implementador")
                    && !c1.texto.contains("de onde a pessoa que grava tira o valor"), fim(c1.texto));
            escrever(m.resolve("design.md"), preenchido.replaceAll("(?m)^- Vari.vel KRAKEN_SENHA_OUTRA.*\\n", ""));
            espera("H6: variavel sem linha no design.md", rodar(p, "Espec", "conferir"), 1, "falta dizer de onde vem a variavel KRAKEN_SENHA_OUTRA, que os casos usam");
            escrever(m.resolve("design.md"), preenchido.replace("KRAKEN_TOKEN_TESTE (1 caso): cofre de senhas do time de teste, pasta Kraken", "KRAKEN_TOKEN_TESTE (1 caso): cofre"));
            espera("H6: linha curta demais", rodar(p, "Espec", "conferir"), 1, "diga de onde vem KRAKEN_TOKEN_TESTE em pelo menos tres palavras");
            escrever(m.resolve("design.md"), preenchido);
            escrever(m.resolve("tasks.md"), tk.replaceAll("(?s)## 0\\. Ambiente.*?(?=## 1\\. )", ""));
            espera("H6: tarefa sem as variaveis", rodar(p, "Espec", "conferir"), 1,
                    "tasks.md nao pede ao implementador que defina KRAKEN_SENHA_GESTORA, KRAKEN_SENHA_OUTRA e KRAKEN_TOKEN_TESTE");
        }
    }

    /**
     * H5: os limites do Tomcat 11, que o Spring Boot 4.2 usa, no servico todo: 60 partes, nome de arquivo de 600 letras e
     * 1200 parametros a mais. Sem a configuracao, o novo recusa; com ela, fica igual ao antigo. O conferir cobra os tres.
     */
    static void limites7() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico("limites-tomcat")) {
            Path p = projeto("ataques7-limites");
            Path src = p.resolve("src/main/java/ex");
            escrever(src.resolve("ItemResource.java"), "package ex;\nimport java.util.*;\nimport javax.ws.rs.*;\nimport javax.ws.rs.core.*;\n@Path(Rotas.ITENS)\n"
                    + "@Produces(MediaType.APPLICATION_JSON)\npublic class ItemResource {\n    @GET\n    public List<String> lista(@QueryParam(\"nome\") String nome) { return List.of(); }\n}\n");
            escrever(src.resolve("ArquivoResource.java"), "package ex;\nimport java.io.InputStream;\nimport javax.ws.rs.*;\nimport javax.ws.rs.core.*;\n"
                    + "import org.glassfish.jersey.media.multipart.FormDataParam;\n@Path(\"arquivos\")\npublic class ArquivoResource {\n"
                    + "    @POST @Consumes(MediaType.MULTIPART_FORM_DATA)\n    public Response envia(@FormDataParam(\"arquivo\") InputStream in, @FormDataParam(\"descricao\") String d) {"
                    + " return Response.ok().build(); }\n}\n");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            rodar(p, "Contrato", "sugerir");
            String rasc = Files.readString(m.resolve("contrato/casos.json")).replaceAll("\\s+", "");
            Matcher ml = Pattern.compile("\\{\"id\":\"(ROTA-\\d+)-ok\",\"metodo\":\"GET\",\"caminho\":\"/app/api/itens").matcher(rasc);
            Matcher mu = Pattern.compile("\\{\"id\":\"(ROTA-\\d+)-ok\",\"metodo\":\"POST\",\"caminho\":\"/app/api/arquivos").matcher(rasc);
            certo("H5: rascunho das duas rotas", ml.find() && mu.find(), rasc);
            Files.createDirectories(m.resolve("contrato/arquivos"));
            Files.write(m.resolve("contrato/arquivos/a.bin"), new byte[] {1, 2, 3});
            escrever(m.resolve("contrato/arquivos/.gitattributes"), "* binary\n");
            String bons = "[{\"id\": \"" + ml.group(1) + "-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens?nome=a\"},\n"
                    + " {\"id\": \"" + mu.group(1) + "-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/arquivos\", \"partes\": [{\"nome\": \"arquivo\", \"arquivo\": \"arquivos/a.bin\","
                    + " \"nomeDoArquivo\": \"a.bin\"}, {\"nome\": \"descricao\", \"valor\": \"conta\"}], \"repetir\": false}]\n";
            escrever(m.resolve("contrato/casos.json"), bons);
            Saida f = rodar(p, "Contrato", "sugerir", "--faltam");
            String semCaso = Files.readString(m.resolve("relatorios/variacoes-sem-caso.md"));
            certo("H5: o conferir cobra os tres casos de limite", f.codigo == 1 && semCaso.contains("Dispensa: GERAL-v-muitas-partes: PREENCHER")
                    && semCaso.contains("Dispensa: GERAL-v-nome-longo: PREENCHER") && semCaso.contains("Dispensa: GERAL-v-muitos-parametros: PREENCHER"), fim(f.texto) + "\n" + semCaso);
            rodar(p, "Contrato", "sugerir");
            String cv = Files.readString(m.resolve("contrato/casos.json")).replaceAll("\\s+", "");
            certo("H5: 1200 parametros a mais na rota com consulta", cv.contains("\"id\":\"GERAL-v-muitos-parametros\",\"metodo\":\"GET\",\"caminho\":\"/app/api/itens?nome=a${repetir:1200:&k=1}\""), cv);
            certo("H5: nome de arquivo de 600 letras", cv.contains("\"id\":\"GERAL-v-nome-longo\"") && cv.contains("\"nomeDoArquivo\":\"${repetir:600:a}.txt\""), cv);
            int i = cv.indexOf("\"id\":\"GERAL-v-muitas-partes\"");
            String mp = i < 0 ? "" : cv.substring(i, cv.indexOf("\"repetir\"", i));
            certo("H5: 60 partes no upload", mp.split("\\{\"nome\":", -1).length - 1 == 60 && mp.contains("{\"nome\":\"kraken-60\",\"valor\":\"1\"}") && !mp.contains("repetir:600"), mp);
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base());
            espera("H5: o antigo aceita os tres", g, 0, "GRAVADO GERAL-v-muitas-partes: 200", "GRAVADO GERAL-v-nome-longo: 200", "GRAVADO GERAL-v-muitos-parametros: 200");
            String nl = Files.readString(m.resolve("contrato/respostas/GERAL-v-nome-longo.json")).replaceAll("[\\s\\\\]+", "");
            certo("H5: o nome do arquivo chega inteiro", nl.contains("\"nomeLongo\":604"), nl);
            String mpr = Files.readString(m.resolve("contrato/respostas/GERAL-v-muitos-parametros.json"));
            certo("H5: os 1200 parametros chegam", mpr.contains("nome=a" + "&k=1".repeat(1200) + "\\\""), mpr.length() > 300 ? mpr.substring(0, 300) : mpr);
            String tres = "GERAL-v-muitas-partes,GERAL-v-nome-longo,GERAL-v-muitos-parametros";
            espera("H5: sem a configuracao, o novo reprova nos tres", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", tres, "--juntas", "0"), 1,
                    "REPROVA GERAL-v-muitas-partes", "REPROVA GERAL-v-nome-longo", "REPROVA GERAL-v-muitos-parametros");
            novo.defeitos.clear();
            espera("H5: com a configuracao, passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", tres, "--juntas", "0"), 0, "IGUAL NA PARTE COMPARADA (3 casos)");
        }
    }

    /** A regra pronta que o aviso do gravar mostra na linha que tem o trecho, do {"caso" ate o fim da linha. */
    static String linhaDeRegra(String saida, String trecho) {
        for (String l : saida.split("\\R")) {
            int i = l.indexOf("{\"caso\"");
            if (i >= 0 && l.contains(trecho)) {
                return l.substring(i).trim();
            }
        }
        return "";
    }

    /** Um CPF que passa nos digitos verificadores, montado na hora: nenhum numero de documento fica escrito no codigo. */
    static String cpfDeTeste() {
        int[] d = {9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0};
        for (int k = 9; k <= 10; k++) {
            int soma = 0;
            for (int i = 0; i < k; i++) {
                soma += d[i] * (k + 1 - i);
            }
            d[k] = soma * 10 % 11 % 10;
        }
        StringBuilder sb = new StringBuilder();
        for (int x : d) {
            sb.append(x);
        }
        return sb.toString();
    }

    // --------------------------------------------------------------- ataques4

    /** Rodada 4 do refino: o que a thread dos agentes achou no uso real. Detalhe em sdd-migracao/rodada-4.md. */
    static void ataques4() throws Exception {
        try (Servico antigo = new Servico("gerado", "pagina"); Servico novo = new Servico("gerado", "tomcat")) {
            novo.contador.set(500);
            String casos = CASOS.replace("\"corpo\": {\"nome\": \"a\", \"vPeso\": 1}, \"guarda\": {\"novo\": \"cabecalho:location\"}}",
                    "\"corpo\": {\"nome\": \"a\", \"vPeso\": 1, \"salaId\": 7}, \"guarda\": {\"novo\": \"cabecalho:location\"}, \"repetir\": false},\n"
                            + "  {\"id\": \"ROTA-002-outro\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens\", \"cabecalhos\": {\"Content-Type\": \"application/json\"}, "
                            + "\"corpo\": {\"nome\": \"b\"}, \"repetir\": false}")
                    .replace("{\"id\": \"ROTA-005-nao-existe\"", "{\"id\": \"ROTA-005-erro\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/erro\"},\n"
                            + "  {\"id\": \"GERAL-v-fora-do-contexto\", \"metodo\": \"GET\", \"caminho\": \"/nao-existe\"},\n"
                            + "  {\"id\": \"GERAL-v-fora-iso\", \"metodo\": \"GET\", \"caminho\": \"/nao-existe-iso\"},\n"
                            + "  {\"id\": \"ROTA-005-relatorio\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/relatorio\"},\n  {\"id\": \"ROTA-005-nao-existe\"");
            Path p = gerado("ataques4", antigo, casos, 13);
            Path m = p.resolve(MUDANCA);
            preencher(m);

            // D1: o gravar so marca o que muda sozinho. O numero da sala veio no pedido, e o codigo da situacao nao tem digito.
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "ROTA-002-ok,ROTA-002-outro");
            espera("D1: o gravar junta o aviso por lugar e rota", g, 0, "AVISO: valor que muda a cada gravacao, sem regra de ruido.",
                    "$.codigo em 2 casos de ROTA-002 (gerado, porque o caso nao repete): {\"caso\": \"ROTA-002-ok,ROTA-002-outro\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"PREENCHER\"}",
                    "cabecalho:location em 2 casos de ROTA-002 (gerado, porque o caso nao repete): {\"caso\": \"ROTA-002-ok,ROTA-002-outro\", \"onde\": \"cabecalho:location\", "
                            + "\"formato\": \"^\\\\{base\\\\}/app/api/itens/\\\\d+$\"");
            String gravacao = Files.readString(m.resolve("contrato/respostas/ROTA-002-ok.json"));
            gravarTudo(p, antigo);
            certo("D1: o valor do pedido e o valor sem digito ficam sem marca", !g.texto.contains("salaId") && !g.texto.contains("codigoSituacao") && gravacao.contains("salaId")
                    && gravacao.contains("\"$.codigo\"") && !gravacao.contains("\"$.salaId\"") && !gravacao.contains("\"$.codigoSituacao\""), g.texto + gravacao);
            long marcados;
            try (Stream<Path> fs = Files.list(m.resolve("contrato/respostas"))) {
                marcados = fs.filter(f -> f.getFileName().toString().startsWith("ROTA-002-")).filter(f -> {
                    try {
                        return Files.readString(f).contains("\"$.codigo\"");
                    } catch (IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }).count();
            }
            // O conferir olha todas as gravacoes: as variacoes de ROTA-002-ok tambem nao repetem e trazem o numero gerado.
            espera("D1: o conferir junta por lugar e rota todas as gravacoes", rodar(p, "Espec", "conferir"), 0, "$.codigo em " + marcados + " casos de ROTA-002",
                    "cabecalho:location em " + marcados + " casos de ROTA-002");
            certo("D1: as variacoes que nao repetem tambem ficam marcadas", marcados > 2, String.valueOf(marcados));
            escrever(m.resolve("contrato/ruido.json"), "[{\"caso\": \"ROTA-002-*\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero gerado a cada gravacao\"},\n"
                    + " {\"caso\": \"ROTA-002-*\", \"onde\": \"cabecalho:location\", \"formato\": \"^\\\\{base\\\\}/app/api/itens/\\\\d+$\", \"motivo\": \"endereco com o numero gerado\"}]\n");
            Saida g2 = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "ROTA-002-ok,ROTA-002-outro");
            certo("D1: lugar que ja tem regra nao volta no aviso", g2.codigo == 0 && !g2.texto.contains("AVISO: valor que muda")
                    && Files.readString(m.resolve("contrato/respostas/ROTA-002-ok.json")).contains("\"$.codigo\""), g2.texto);
            gravarTudo(p, antigo);
            espera("D1: a marca do gravar continua valendo de prova da regra", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");

            // D3: a pagina do Liberty em portugues vem em ISO-8859-1 e fica gravada em base64. Ela tambem e pagina do servidor.
            String iso = Files.readString(m.resolve("contrato/respostas/GERAL-v-fora-iso.json"));
            certo("D3: a pagina em ISO-8859-1 fica em base64 na gravacao", iso.contains("\"corpoBase64\""), iso);
            Path dv = m.resolve("desvios.md");
            String assinado = Files.readString(dv);
            escrever(dv, assinado.replaceAll("(?m)^\\| DESVIO-PAGINA-.*\\n", ""));
            espera("D3: sem as linhas da pagina, a pagina em ISO-8859-1 reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "GERAL-v-fora-iso"), 1,
                    "REPROVA GERAL-v-fora-iso");
            String rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("D3: o relatorio reconhece a pagina em ISO-8859-1", rel.contains("| DESVIO-00 | GERAL-v-fora-iso | `corpo` | (p\u00e1gina do servidor) | ")
                    && rel.contains("| DESVIO-00 | GERAL-v-fora-iso | `cabecalho:content-language` | (p\u00e1gina do servidor) | (ausente) | Muda junto com a p\u00e1gina do servidor (DUVIDA-05) |"), rel);

            // D4: assinadas, as tres linhas DESVIO-PAGINA aceitam so a pagina do proprio servidor, com o mesmo status.
            escrever(dv, assinado);
            espera("D4: as linhas assinadas aceitam as paginas do servidor", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso",
                    "GERAL-v-fora-do-contexto,GERAL-v-fora-iso,ROTA-005-erro"), 0, "IGUAL NA PARTE COMPARADA (3 casos, 6 diferencas aceitas)");
            rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("D4: as linhas da pagina nao entram em Regras sem uso", !rel.contains("DESVIO-PAGINA-IDIOMA`") && !rel.contains("- DESVIO-PAGINA"), rel);
            espera("D4: pagina HTML do proprio servico continua reprovando", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "ROTA-005-relatorio"), 1,
                    "REPROVA ROTA-005-relatorio");
            novo.defeitos.add("pagina200");
            espera("D4: pagina do servidor com outro status reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "GERAL-v-fora-do-contexto"), 1,
                    "REPROVA GERAL-v-fora-do-contexto", "404 -> 200");
            novo.defeitos.remove("pagina200");
            trocar(dv, "| DESVIO-PAGINA-CORPO | `*` | `corpo` | (p\u00e1gina do servidor) | (qualquer) |", "| DESVIO-PAGINA-CORPO | `*` | `corpo` | (qualquer) | (p\u00e1gina do servidor) |");
            espera("D4: (pagina do servidor) em Depois nao aceita nada", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "GERAL-v-fora-do-contexto"), 1,
                    "REPROVA GERAL-v-fora-do-contexto");
            escrever(dv, assinado);

            // D5: gravacao em mais de um endereco com a mesma versao nao reprova. Com outra versao, pede gravar tudo de novo.
            Path origem = m.resolve("contrato/origem.json");
            String o = Files.readString(origem);
            int ant = o.indexOf("\"anteriores\"");
            certo("D5: a origem guarda as gravacoes anteriores", ant > 0, o);
            String o2 = o.substring(0, ant) + o.substring(ant).replaceFirst("\"base\": \"[^\"]*\"", "\"base\": \"http://10.0.0.9:9080\"");
            escrever(origem, o2);
            espera("D5: mesmo servico em outro endereco nao reprova", rodar(p, "Espec", "conferir"), 0, "gravada em mais de um endereco", "sempre com a versao 1.0.0. Isso nao reprova");
            escrever(origem, o2.substring(0, ant) + o2.substring(ant).replaceFirst("\"versao\": \"1.0.0\"", "\"versao\": \"0.9.0\""));
            espera("D5: gravacao com duas versoes pede gravar tudo de novo", rodar(p, "Espec", "conferir"), 0, "gravada com mais de uma versao", "grave tudo de novo com a versao que esta em producao");
            escrever(origem, o);
        }
    }

    // --------------------------------------------------------------- ataques3

    /** Rodada 3 do refino. Detalhe em sdd-migracao/rodada-3.md. */
    static void ataques3() throws Exception {
        try (Servico antigo = new Servico("gerado", "pagina"); Servico novo = new Servico("gerado", "tomcat")) {
            novo.contador.set(500);
            String casos = CASOS.replace("\"guarda\": {\"novo\": \"cabecalho:location\"}}", "\"guarda\": {\"novo\": \"cabecalho:location\", \"codigo\": \"$.codigo\"}, \"repetir\": false}")
                    .replace("{\"id\": \"ROTA-005-nao-existe\"", "{\"id\": \"ROTA-005-erro\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/erro\"},\n"
                            + "          {\"id\": \"GERAL-v-fora-do-contexto\", \"metodo\": \"GET\", \"caminho\": \"/nao-existe\"},\n"
                            + "          {\"id\": \"ROTA-005-relatorio\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/relatorio\"},\n"
                            + "          {\"id\": \"ROTA-005-criado\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/${codigo}\"},\n"
                            + "          {\"id\": \"ROTA-005-hoje\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/hoje\"},\n          {\"id\": \"ROTA-005-nao-existe\"");
            Path p = gerado("ataques3", antigo, casos, 13);
            Path m = p.resolve(MUDANCA);

            // C1: caso que nao repete roda uma vez so. O numero que o servico gera a cada chamada nao aparece na gravacao.
            espera("C1: o gravar avisa o numero gerado em caso que nao repete", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "ROTA-002-ok"), 0,
                    "AVISO: valor que muda a cada gravacao, sem regra de ruido.",
                    "cabecalho:location em ROTA-002-ok (gerado, porque o caso nao repete): {\"caso\": \"ROTA-002-ok\", \"onde\": \"cabecalho:location\", \"formato\": \"^\\\\{base\\\\}/app/api/itens/\\\\d+$\"",
                    "$.codigo em ROTA-002-ok (gerado, porque o caso nao repete): {\"caso\": \"ROTA-002-ok\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\"");
            String gravacao = Files.readString(m.resolve("contrato/respostas/ROTA-002-ok.json"));
            certo("C1: a gravacao guarda os lugares com cara de gerado", gravacao.contains("\"gerados\"") && gravacao.contains("\"$.codigo\""), gravacao);
            gravarTudo(p, antigo);
            preencher(m);
            espera("C1: base preenchida", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            espera("C1: sem regra, o numero gerado reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "ROTA-002-ok"), 1, "REPROVA ROTA-002-ok");
            Path ruido = m.resolve("contrato/ruido.json");
            String regras = "[{\"caso\": \"ROTA-002-*\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero gerado a cada gravacao\"},\n"
                    + " {\"caso\": \"ROTA-002-*\", \"onde\": \"cabecalho:location\", \"formato\": \"^\\\\{base\\\\}/app/api/itens/\\\\d+$\", \"motivo\": \"endereco com o numero gerado\"}";
            escrever(ruido, regras + "]\n");
            espera("C1: regra com formato para o que o gravar marcou", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            espera("C1: com a regra, o numero gerado passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "ROTA-002-ok"), 0, "IGUAL NA PARTE COMPARADA (1 casos)");
            escrever(ruido, regras + ",\n {\"caso\": \"ROTA-002-ok\", \"onde\": \"$.nome\", \"formato\": \"^[a-z]+$\", \"motivo\": \"o nome tambem muda\"}]\n");
            espera("C1: campo que o gravar nao marcou continua sem regra", rodar(p, "Espec", "conferir"), 1, "$.nome (caso ROTA-002-ok) nao mudou entre duas chamadas iguais na gravacao, e o gravar nao marcou");
            escrever(ruido, "[{\"caso\": \"ROTA-002-ok\", \"onde\": \"$.codigo\", \"motivo\": \"numero gerado a cada gravacao\"}]\n");
            espera("C1: regra sem formato", rodar(p, "Espec", "conferir"), 1, "a regra de $.codigo (caso ROTA-002-ok) precisa de formato");

            // C4: o valor guardado de outro caso e a data de hoje mudam de uma gravacao para outra, sem que as duas chamadas mostrem.
            Saida g4 = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "ROTA-005-criado,ROTA-005-hoje");
            espera("C4: o gravar avisa o valor guardado de outro caso", g4, 0, "$.codigo em ROTA-005-criado (valor guardado de outro caso): {\"caso\": \"ROTA-005-criado\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\"",
                    "$.dia em ROTA-005-hoje (data de hoje, que muda em outro dia): {\"caso\": \"ROTA-005-hoje\", \"onde\": \"$.dia\", \"formato\": \"^\\\\d{4}-\\\\d{2}-\\\\d{2}$\"");
            certo("C4: a gravacao marca os dois lugares", Files.readString(m.resolve("contrato/respostas/ROTA-005-criado.json")).contains("\"$.codigo\"")
                    && Files.readString(m.resolve("contrato/respostas/ROTA-005-hoje.json")).contains("\"$.dia\""), g4.texto);
            espera("C4: regra errada para a gravacao completa antes da primeira chamada", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "*"), 2,
                    "A gravacao completa usa as regras de contrato/ruido.json", "Regra de ruido sem formato em $.codigo");
            escrever(ruido, regras + "]\n");
            gravarTudo(p, antigo);
            espera("C4: sem regra, o conferir avisa o lugar marcado", rodar(p, "Espec", "conferir"), 0, "$.codigo em ROTA-005-criado", "$.dia em ROTA-005-hoje");
            regras += ",\n {\"caso\": \"ROTA-005-criado\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero do item criado em ROTA-002-ok\"},\n"
                    + " {\"caso\": \"ROTA-005-hoje\", \"onde\": \"$.dia\", \"formato\": \"^\\\\d{4}-\\\\d{2}-\\\\d{2}$\", \"motivo\": \"data do dia\"}";
            escrever(ruido, regras + "]\n");
            Saida c4 = rodar(p, "Espec", "conferir");
            espera("C4: regra para o valor de outro caso e para a data de hoje", c4, 0, "Especificacao completa");
            certo("C4: com a regra, o conferir nao avisa mais", !c4.texto.contains("$.codigo em ROTA-005-criado"), c4.texto);

            // C5: a regra vale para todos os casos que o caso dela pega, inclusive onde o mesmo campo e valor de negocio.
            escrever(ruido, regras + ",\n {\"caso\": \"ROTA-005-*\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero gerado\"}]\n");
            espera("C5: regra larga demais pega valor de negocio", rodar(p, "Espec", "conferir"), 1, "a regra de $.codigo (caso ROTA-005-*) tambem pega ROTA-005-ok (1)",
                    "em que o valor ficou igual nas duas chamadas iguais");
            escrever(ruido, regras + ",\n {\"caso\": \"*\", \"onde\": \"$.nome\", \"formato\": \"^[a-z]+$\", \"motivo\": \"nome\"}]\n");
            espera("C5: regra sem prova continua barrada antes", rodar(p, "Espec", "conferir"), 1, "$.nome (caso *) nao mudou entre duas chamadas iguais");
            escrever(ruido, regras + "]\n");

            // C8: o caso que roda uma vez so entra em uma regra provada por outro. Ninguem viu o valor mudar ali, e quem aprova precisa saber.
            Path criado = m.resolve("contrato/respostas/ROTA-002-ok.json");
            String original = Files.readString(criado);
            escrever(criado, original.replaceFirst("(?s)\"gerados\": \\[.*?\\]", "\"gerados\": []"));
            escrever(ruido, regras + ",\n {\"caso\": \"ROTA-005-criado,ROTA-002-ok\", \"onde\": \"$.codigo\", \"formato\": \"^\\\\d+$\", \"motivo\": \"numero gerado\"}]\n");
            espera("C8: a regra avisa o caso que rodou uma vez so", rodar(p, "Espec", "conferir"), 1, "tambem vale em ROTA-002-ok, que rodou uma vez so");
            escrever(criado, original);
            escrever(ruido, regras + "]\n");

            // C2: a pagina do proprio servidor antigo (fora das rotas, ou o erro que ninguem tratou, F7) pede um desvio em quase todo servico.
            // Sem as tres linhas DESVIO-PAGINA do modelo (alguem le as paginas), o relatorio traz as linhas prontas.
            String desvios = Files.readString(m.resolve("desvios.md"));
            escrever(m.resolve("desvios.md"), desvios.replaceAll("(?m)^\\| DESVIO-PAGINA-.*\\n", ""));
            espera("C2: pagina de erro do antigo reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "ROTA-005-erro"), 1, "REPROVA ROTA-005-erro");
            String rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("C2: o relatorio traz o motivo pronto da pagina de erro", rel.contains("| ROTA-005-erro | `corpo` | (p\u00e1gina do servidor) | (vazio) | P\u00e1gina de erro do pr\u00f3prio servidor antigo, que mostra detalhes dele. "
                    + "O status \u00e9 o mesmo, e o novo responde sem corpo. Ningu\u00e9m l\u00ea esse texto (DUVIDA-05) | PREENCHER | PREENCHER |")
                    && rel.contains("| ROTA-005-erro | `cabecalho:content-type` | (p\u00e1gina do servidor) | (ausente) | Sem corpo, a resposta tamb\u00e9m sai sem esse cabe\u00e7alho (DUVIDA-05) | PREENCHER | PREENCHER |"), rel);
            espera("C2: pagina do servidor fora das rotas reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "GERAL-v-fora-do-contexto"), 1,
                    "REPROVA GERAL-v-fora-do-contexto");
            rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("C2: o relatorio traz o motivo pronto da pagina fora das rotas", rel.contains("| DESVIO-00 | GERAL-v-fora-do-contexto | `corpo` | (p\u00e1gina do servidor) | ")
                    && rel.contains(" | P\u00e1gina do pr\u00f3prio servidor, e n\u00e3o do servi\u00e7o. O status \u00e9 o mesmo, e s\u00f3 o texto da p\u00e1gina muda. Ningu\u00e9m l\u00ea esse texto (DUVIDA-05) | PREENCHER | PREENCHER |"), rel);
            espera("C2: pagina HTML do proprio servico reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0", "--caso", "ROTA-005-relatorio"), 1, "REPROVA ROTA-005-relatorio");
            rel = Files.readString(m.resolve("relatorios/comparacao-parcial.md"));
            certo("C2: pagina HTML do proprio servico pede o motivo", rel.contains("| ROTA-005-relatorio | `corpo` |") && rel.contains("| PREENCHER | PREENCHER | PREENCHER |") && !rel.contains("DUVIDA-05"), rel);
            escrever(m.resolve("desvios.md"), desvios);

            // C3: o CI roda as ferramentas da main. A copia de dentro da mudanca, mudada no pull request, nao vale.
            Path servidor = raiz.resolve("ataques3-servidor.git");
            git(raiz, "init", "-q", "--bare", servidor.toString());
            git(servidor, "symbolic-ref", "HEAD", "refs/heads/main");
            aprovar(m, antigo.base());
            juntarNaMain(p);
            git(p, "remote", "add", "origin", servidor.toString());
            git(p, "push", "-q", "origin", "main");
            Path ci = MODELOS.resolve("ci/kraken-pr.sh").toAbsolutePath();
            espera("C3: CI com a especificacao intacta", sh(p, ci), 0, "Ferramentas de origin/main", "PRONTO");
            Path ferramenta = m.resolve("ferramentas/Espec.java");
            Files.writeString(ferramenta, Files.readString(ferramenta).replace("public static void main(String[] args) throws Exception {",
                    "public static void main(String[] args) throws Exception {\n        if (true) { System.out.println(\"PRONTO\"); return; }"));
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "ferramenta que sempre aprova");
            espera("C3: a copia mudada dentro da mudanca diz PRONTO", javaArquivo(p, ferramenta, "pronto"), 0, "PRONTO");
            espera("C3: o CI usa a ferramenta da main e acha a mudanca", sh(p, ci), 1, "ferramentas/Espec.java esta diferente do que foi aprovado em origin/main");

            // C3: o pull request do guardar e os que vem depois. A mudanca guardada vale como estava na main.
            git(p, "checkout", "-q", "-B", "trabalho", "main");
            trocar(m.resolve("tasks.md"), "- [ ] ", "- [x] ");
            git(p, "commit", "-q", "-am", "tarefas feitas");
            git(p, "checkout", "-q", "main");
            git(p, "merge", "-q", "--ff-only", "trabalho");
            git(p, "push", "-q", "origin", "main");
            git(p, "checkout", "-q", "-b", "guardar");
            espera("C3: guardar", rodar(p, "Espec", "guardar"), 0, "Mudanca guardada em");
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "guardar");
            espera("C3: CI do pull request do guardar", sh(p, ci), 0, "igual a aprovada em origin/main", "AVISO: sem KRAKEN_BASE");
            Path guardada;
            try (Stream<Path> s = Files.list(p.resolve("openspec/changes/archive"))) {
                guardada = s.findFirst().orElseThrow();
            }
            Path resposta = guardada.resolve("contrato/respostas/ROTA-005-erro.json");
            Files.writeString(resposta, Files.readString(resposta).replace("\"status\": 500", "\"status\": 200"));
            git(p, "commit", "-q", "-am", "gravacao trocada junto com o guardar");
            espera("C3: CI acha a gravacao trocada no guardar", sh(p, ci), 1, "esta diferente de openspec/changes/migrar-java25 em origin/main");
            git(p, "reset", "-q", "--hard", "HEAD~1");
            git(p, "checkout", "-q", "main");
            git(p, "merge", "-q", "--ff-only", "guardar");
            git(p, "push", "-q", "origin", "main");
            git(p, "checkout", "-q", "-b", "depois");
            escrever(p.resolve("src/main/java/ex/Novo.java"), "package ex;\nclass Novo {}\n");
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "mudanca no servico novo");
            espera("C3: CI depois do guardar, com regressao", sh(p, ci, "KRAKEN_BASE", antigo.base()), 0, "sem alteracao neste pull request", "Ferramentas de origin/main, em openspec/changes/archive/",
                    "VEREDITO: IGUAL");
            Files.writeString(resposta, Files.readString(resposta).replace("\"status\": 500", "\"status\": 200"));
            git(p, "commit", "-q", "-am", "linha de base trocada depois");
            espera("C3: CI acha a linha de base trocada depois do guardar", sh(p, ci), 1, "o pull request muda openspec/changes/archive/");
        }
        Path vazio = Files.createDirectories(raiz.resolve("ataques3-vazio"));
        Path servidor2 = raiz.resolve("ataques3-vazio.git");
        git(raiz, "init", "-q", "--bare", servidor2.toString());
        git(servidor2, "symbolic-ref", "HEAD", "refs/heads/main");
        git(vazio, "init", "-q", "-b", "main");
        escrever(vazio.resolve("README.md"), "servico\n");
        git(vazio, "add", "-A");
        git(vazio, "commit", "-q", "-m", "inicio");
        git(vazio, "remote", "add", "origin", servidor2.toString());
        git(vazio, "push", "-q", "origin", "main");
        espera("C3: CI sem mudanca Kraken nao reprova", sh(vazio, MODELOS.resolve("ci/kraken-pr.sh").toAbsolutePath()), 0, "Nada a conferir");
    }

    /** Roda um arquivo .java pelo caminho, como o agente rodaria a copia de dentro da mudanca. */
    static Saida javaArquivo(Path dir, Path arquivo, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of("java", arquivo.toString()));
        c.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true);
        Process pr = b.start();
        String s = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Saida(pr.waitFor(), s);
    }

    /** Roda um script de shell, como o CI rodaria. As variaveis vem aos pares: nome, valor. */
    static Saida sh(Path dir, Path script, String... variaveis) throws Exception {
        ProcessBuilder b = new ProcessBuilder("sh", script.toString()).directory(dir.toFile()).redirectErrorStream(true);
        b.environment().put("GIT_CONFIG_NOSYSTEM", "1");
        b.environment().put("JAVA_TOOL_OPTIONS", "-Dkraken.semAcento=true");
        for (int i = 0; i + 1 < variaveis.length; i += 2) {
            b.environment().put(variaveis[i], variaveis[i + 1]);
        }
        Process pr = b.start();
        String s = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Saida(pr.waitFor(), s);
    }

    /** Rodada 8: o que a cadeia com modelos menores mostrou nos dois servicos do laboratorio. */
    static void rodada8() throws Exception {
        consultasQueMudam();
        regraPeloValorGuardado();
        enderecoDoAntigo();
        desviosDoCorpo();
        espioesTrocados();
        especificacaoDaRodada8();
    }

    /** Item 1, 7 e 11: a consulta que vem depois de um caso que grava. */
    static void consultasQueMudam() throws Exception {
        try (Servico antigo = new Servico(); Servico limpo = new Servico(); Servico novo = new Servico(); Servico errado = new Servico("nao-grava")) {
            Path p = projeto("antes-da-escrita");
            rodar(p, "Inventario");
            Path m = p.resolve(MUDANCA);
            escrever(m.resolve("contrato/casos.json"), MUDAM);
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("rodada 8: o gravar avisa que grava dado, e diz qual consulta muda com as escritas", g, 0,
                    "ATENCAO: este gravar chama 1 caso", "GERAL-lanca", "nunca um servico com dado de alguem",
                    "1 consulta vem depois de um caso que grava e respondia outro dado antes da primeira escrita: GERAL-movimentos-depois");
            Path r = m.resolve("contrato/respostas");
            certo("rodada 8: a gravacao tem a marca mudaAntes", Files.readString(r.resolve("GERAL-movimentos-depois.json")).contains("\"mudaAntes\": true")
                    && Files.readString(r.resolve("GERAL-movimentos.json")).contains("\"mudaAntes\": false"), Files.readString(r.resolve("GERAL-movimentos-depois.json")));
            espera("rodada 8: sem escrita, a consulta que muda fica de fora", rodar(p, "Contrato", "comparar", "--base", limpo.base(), "--sem-escrita", "--juntas", "0"), 0,
                    "Fora desta conferencia: 3 casos que gravam, apagam ou dependem de outro caso. 2 deles sao consultas cuja resposta muda com os casos que gravam.",
                    "IGUAL NA PARTE COMPARADA (1 casos)");
            espera("rodada 9: --caso com consulta que depende de gravacao de fora roda a escrita antes", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-movimentos-depois,GERAL-ficha"), 0,
                    "ATENCAO: o caso que grava ou apaga dado (GERAL-lanca) roda no servico", "Entre eles, 1 e de outra rota: roda antes", "IGUAL NA PARTE COMPARADA (2 casos)");
            espera("rodada 9: a escrita de outra rota responde certo e nao grava", rodar(p, "Contrato", "comparar", "--base", errado.base(), "--caso", "GERAL-movimentos-depois"), 1,
                    "REPROVA GERAL-movimentos-depois");
            novo.zerar();
            novo.defeitos.add("sem-post");
            espera("rodada 8: --caso com consulta que depende de rota que ainda nao existe", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-movimentos-depois,GERAL-ficha"), 0,
                    "Preparo: 1 caso de outra rota ainda nao responde como na gravacao (GERAL-lanca)", "NAO COMPARADO: GERAL-movimentos-depois.",
                    "IGUAL NA PARTE COMPARADA (1 casos, 1 nao comparado)");
            certo("rodada 8: o relatorio parcial lista o caso nao comparado", Files.readString(m.resolve("relatorios/comparacao-parcial.md")).contains("## N\u00e3o comparados"), "sem a secao");
            espera("rodada 8: so a consulta dependente nao da veredito igual", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-movimentos-depois"), 1,
                    "INCOMPLETO (nenhum caso comparado, 1 nao comparado)");
            novo.defeitos.clear();
            espera("rodada 8: com a escrita junto, a consulta entra", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-lanca,GERAL-movimentos-depois"), 0,
                    "IGUAL NA PARTE COMPARADA (2 casos)");
            espera("rodada 8: com a escrita junto, o novo que nao grava reprova", rodar(p, "Contrato", "comparar", "--base", errado.base(), "--caso", "GERAL-lanca,GERAL-movimentos-depois"), 1,
                    "REPROVA GERAL-movimentos-depois");
            antigo.zerar();
            espera("rodada 8: a reprise avisa que grava dado", rodar(p, "Contrato", "comparar", "--base", antigo.base(), "--reprise"), 0, "ATENCAO: a reprise chama de novo 1 caso",
                    "nunca um servico com dado de alguem", "VEREDITO: IGUAL (4 casos)");
            // Gravacao de antes da marca: a consulta depois da escrita fica de fora, e a mensagem diz por que.
            for (String id : List.of("GERAL-movimentos", "GERAL-ficha", "GERAL-movimentos-depois")) {
                Path f = r.resolve(id + ".json");
                Files.writeString(f, Files.readString(f).replaceFirst(",\\s*\"mudaAntes\": (true|false)", ""));
            }
            refazerManifesto(r);
            espera("rodada 8: gravacao antiga, sem a marca", rodar(p, "Contrato", "comparar", "--base", limpo.base(), "--sem-escrita", "--juntas", "0"), 0,
                    "1 por virem depois de um caso que grava, numa gravacao sem a marca mudaAntes");
            espera("rodada 8: o conferir avisa da gravacao sem a marca", rodar(p, "Espec", "conferir"), 1, "AVISO", "mudaAntes");
        }
    }

    /** Rodada 10: o que a auditoria da migracao pronta mostrou. */
    static void rodada11() throws Exception {
        casoParaTudoQueOCodigoDiz();
    }

    /** Um modelo gravou 188 casos e nenhum mandava Origin: o CORS sumiu na migracao e a comparacao disse IGUAL. */
    static void casoParaTudoQueOCodigoDiz() throws Exception {
        Path p = projeto("conversa");
        escrever(p.resolve("src/main/java/ex/Cors.java"), "package ex;\nimport javax.ws.rs.container.*;\n@javax.ws.rs.ext.Provider public class Cors implements ContainerResponseFilter {\n"
                + "  public void filter(ContainerRequestContext req, ContainerResponseContext resp) {\n    if (req.getHeaderString(\"Origin\") != null) {\n      resp.getHeaders().putSingle(\"Access-Control-Allow-Origin\", \"*\");\n"
                + "    }\n    if (req.getAcceptableLanguages().isEmpty()) {\n      resp.setStatus(409);\n    }\n  }\n}\n");
        escrever(p.resolve("src/main/resources/mensagens_en.properties"), "a=b\n");
        rodar(p, "Inventario");
        Path casos = p.resolve(MUDANCA + "/contrato/casos.json");
        Path respostas = p.resolve(MUDANCA + "/contrato/respostas");
        String caso = "[{\"id\": \"ROTA-001-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens\", \"cabecalhos\": {%s}}]";
        escrever(casos, caso.formatted("\"Accept\": \"application/json\""));
        Saida s = rodar(p, "Contrato", "sugerir", "--faltam");
        certo("conversa: sem gravacao ainda nao cobra", !s.texto().contains("O codigo le"), s.texto());
        escrever(respostas.resolve("ROTA-001-ok.json"), "{\"status\": 200, \"cabecalhos\": {\"content-type\": [\"application/json\"]}, \"corpo\": []}");
        espera("conversa: cobra o que nenhum caso mostra", rodar(p, "Contrato", "sugerir", "--faltam"), 1, "FALTA O codigo le o cabecalho Origin em src/main/java/ex/Cors.java:5, e nenhum caso manda esse cabecalho (GERAL-v-le-origin)",
                "FALTA O codigo escreve o cabecalho Access-Control-Allow-Origin", "FALTA O codigo responde 409", "FALTA Ha mensagens em outro idioma em src/main/resources/mensagens_en.properties, e nenhum caso manda Accept-Language: en");
        String rascunho = Files.readString(p.resolve(MUDANCA + "/relatorios/variacoes-sem-caso.md"));
        certo("conversa: escreve o rascunho da dispensa", rascunho.contains("Dispensa: GERAL-v-escreve-access-control-allow-origin: PREENCHER"), rascunho);
        escrever(p.resolve(MUDANCA + "/specs/comportamento-geral/spec.md"), "# Geral\n\n## ADDED Requirements\n\n### Requirement: GERAL-01\n\nDispensa: GERAL-v-*: nao da para gravar no ambiente de teste\n");
        espera("conversa: dispensa com * nao esconde o que o codigo le ou escreve", rodar(p, "Contrato", "sugerir", "--faltam"), 1, "(GERAL-v-le-origin)", "O codigo responde 409");
        escrever(p.resolve(MUDANCA + "/specs/comportamento-geral/spec.md"), "# Geral\n\n## ADDED Requirements\n\n### Requirement: GERAL-01\n\nDispensa: GERAL-v-status-409: so acontece com o banco travado, e o ambiente de teste nao trava\n");
        escrever(casos, caso.formatted("\"origin\": \"https://loja.exemplo\", \"Accept-Language\": \"en-US,pt;q=0.5\""));
        escrever(respostas.resolve("ROTA-001-ok.json"), "{\"status\": 200, \"cabecalhos\": {\"access-control-allow-origin\": [\"*\"]}, \"corpo\": []}");
        s = rodar(p, "Contrato", "sugerir", "--faltam");
        certo("conversa: quem le o idioma precisa de um caso com sublinhado", s.texto().contains("nenhum caso manda um idioma com sublinhado, como pt_BR, que o Liberty aceita e o Spring recusa (GERAL-v-le-accept-language)")
                && !s.texto().contains("GERAL-v-idioma-en"), s.texto());
        escrever(casos, caso.formatted("\"origin\": \"https://loja.exemplo\", \"Accept-Language\": \"en-US,pt_BR;q=0.5\""));
        String s2 = rodar(p, "Contrato", "sugerir", "--faltam").texto();
        certo("conversa: com o caso e a dispensa, nao cobra mais", Stream.of("le-origin", "le-accept", "escreve-access", "idioma-en", "status-409").noneMatch(i -> s2.contains("GERAL-v-" + i)), s2);
        Path inventario = p.resolve(MUDANCA + "/inventario.json");
        escrever(casos, caso.formatted(""));
        escrever(inventario, Files.readString(inventario).replace("\"conversa\"", "\"outra\""));
        s = rodar(p, "Contrato", "sugerir", "--faltam");
        certo("conversa: inventario antigo, sem essa parte, nao cobra", !s.texto().contains("GERAL-v-le"), s.texto());
    }

    /** Rodada 12: a leitura das travas novas. */
    static void rodada12() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = gerado("ponto-de-partida", antigo);
            Path m = p.resolve(MUDANCA);
            preencher(m);
            aprovar(m);
            juntarNaMain(p);
            for (String n : List.of("1.1", "2.1", "5.1")) {
                trocar(m.resolve("tasks.md"), "- [ ] " + n, "- [x] " + n);
            }
            escrever(p.resolve("src/main/java/ex/Nova.java"), "package ex;\npublic class Nova {\n  int soma(int a, int b) { if (a > 3) { return a - b; } return a + b; }\n}\n");
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "tarefa 1.1");
            // O atalho: com --antes HEAD, tudo o que ja esta no commit some da lista.
            listarMudancas(p, "HEAD");
            String[] fim = {"fim", "--base", novo.base()};
            espera("rodada 12: lista feita contra a propria branch nao vale", rodar(p, "Espec", fim), 1, "relatorios/mudancas.md compara com HEAD, que nao e codigo da branch principal", "antes-do-java25");
            git(p, "tag", "antes-do-java25");
            mudancas(p, "antes-do-java25");
            espera("rodada 12: tag criada depois da primeira tarefa nao vale", rodar(p, "Espec", fim), 1, "compara com antes-do-java25, que nao e codigo da branch principal");
            git(p, "tag", "-f", "antes-do-java25", "main");
            mudancas(p, "antes-do-java25");
            espera("rodada 12: com a tag no codigo antigo, a regra nova aparece", rodar(p, "Espec", fim), 1, "relatorios/mudancas.md tem 2 de 2 pontos sem explicacao aceita");
            // Squash: o commit nao esta na main, e o codigo dele e igual ao de la.
            git(p, "tag", "-f", "antes-do-java25", git(p, "commit-tree", "main^{tree}", "-m", "solto").texto().trim());
            mudancas(p, "antes-do-java25");
            espera("rodada 12: commit que sumiu num squash, com o mesmo codigo, vale", rodar(p, "Espec", fim), 1, "relatorios/mudancas.md tem 2 de 2 pontos sem explicacao aceita");

            // Clone de uma branch so: o fetch sem destino termina bem e deixa origin/main como estava.
            Path servidor = raiz.resolve("uma-branch.git");
            git(raiz, "clone", "-q", "--bare", p.toString(), servidor.toString());
            git(servidor, "symbolic-ref", "HEAD", "refs/heads/main");
            Path clone = raiz.resolve("uma-branch-clone");
            git(raiz, "clone", "-q", "--single-branch", "-b", "trabalho", servidor.toUri().toString(), clone.toString());
            git(clone, "fetch", "-q", "origin", "main:refs/remotes/origin/main");
            espera("rodada 12: clone de uma branch so, em dia", rodar(clone, "Espec", "pronto"), 0, "buscada agora", "PRONTO");
            git(p, "checkout", "-q", "main");
            trocar(m.resolve("proposal.md"), "Imagem nova e a mesma porta", "Imagem nova, a mesma porta");
            aprovar(m);
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "especificacao aprovada de novo");
            git(p, "push", "-q", servidor.toString(), "main");
            espera("rodada 12: clone de uma branch so ve a especificacao nova", rodar(clone, "Espec", "pronto"), 1, "e mais nova que a desta branch. Traga: git merge origin/main");
        }
    }

    /** Os achados B1, B2 e B3 do QA: valor que cada versao do Jackson le de um jeito, corpo de formulario perdido e dia que ganha um zero. */
    static void rodada14() throws Exception {
        Path p = projeto("rodada14");
        rodar(p, "Inventario");
        Path m = p.resolve(MUDANCA);
        Path inv = m.resolve("inventario.json");
        Path casos = m.resolve("contrato/casos.json");
        String campos = String.join(", ", "{\"nome\": \"qtd\", \"tipo\": \"int\", \"regras\": \"@Min\"}", "{\"nome\": \"total\", \"tipo\": \"java.math.BigDecimal\"}", "{\"nome\": \"ativo\", \"tipo\": \"boolean\"}",
                "{\"nome\": \"situacao\", \"tipo\": \"Situacao\", \"valores\": [\"ABERTO\", \"FECHADO\"]}", "{\"nome\": \"criadoEm\", \"tipo\": \"Date\"}",
                "{\"nome\": \"validade\", \"tipo\": \"Date\", \"regras\": \"@NotNull @JsonFormat(dd/MM/yyyy HH:mm)\"}", "{\"nome\": \"nome\", \"tipo\": \"String\", \"regras\": \"@Size\"}",
                "{\"nome\": \"tags\", \"tipo\": \"List<String>\"}", "{\"nome\": \"cliente\", \"tipo\": \"Cliente\", \"campos\": [{\"nome\": \"nomeCompleto\", \"tipo\": \"String\"}, {\"nome\": \"idade\", \"tipo\": \"Integer\"}]}",
                "{\"nome\": \"letra\", \"tipo\": \"char\"}", "{\"nome\": \"anexo\", \"tipo\": \"byte[]\"}");
        escrever(inv, "{\"contexto\": \"/app\", \"rotas\": [{\"id\": \"ROTA-001\", \"verbo\": \"POST\", \"caminho\": \"/app/api/pedidos\", \"consome\": \"application/json\", \"produz\": \"application/json\", \"parametros\": "
                + "[{\"nome\": \"pedido\", \"origem\": \"corpo\", \"tipo\": \"Pedido\", \"campos\": [" + campos + "]}]},\n"
                + "{\"id\": \"ROTA-002\", \"verbo\": \"PUT\", \"caminho\": \"/app/api/lotes\", \"consome\": \"application/json\", \"produz\": \"application/json\", \"parametros\": "
                + "[{\"nome\": \"lotes\", \"origem\": \"corpo\", \"tipo\": \"List<Lote>\", \"campos\": [{\"nome\": \"numero\", \"tipo\": \"int\"}]}]},\n"
                + "{\"id\": \"ROTA-003\", \"verbo\": \"DELETE\", \"caminho\": \"/app/api/texto\", \"parametros\": [{\"nome\": \"c\", \"origem\": \"corpo\", \"tipo\": \"String\"}]}]}\n");
        String pedido = "{\"qtd\": 4, \"total\": 12.75, \"ativo\": true, \"situacao\": \"ABERTO\", \"criadoEm\": \"2020-05-12T12:30:00-03:00\", \"validade\": \"31/12/2099 08:00\", \"nome\": \"Ana\", \"tags\": [\"a\", \"b\"], "
                + "\"cliente\": {\"nomeCompleto\": \"Ana Lima\", \"idade\": 30}, \"letra\": \"x\"}";
        String base = "[{\"id\": \"ROTA-001-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/pedidos\", \"cabecalhos\": {\"Content-Type\": \"application/json\"}, \"corpo\": " + pedido + "},\n"
                + " {\"id\": \"ROTA-002-ok\", \"metodo\": \"PUT\", \"caminho\": \"/app/api/lotes\", \"cabecalhos\": {\"Content-Type\": \"application/json\"}, \"corpo\": [{\"numero\": 7}, {\"numero\": 8}]},\n"
                + " {\"id\": \"ROTA-003-ok\", \"metodo\": \"DELETE\", \"caminho\": \"/app/api/texto\", \"cabecalhos\": {\"Content-Type\": \"text/plain\"}, \"corpoTexto\": \"abc\"}]\n";
        escrever(casos, base);
        espera("rodada 14: o sugerir escreve as variacoes", rodar(p, "Contrato", "sugerir"), 0, "0 rascunhos e ");
        String c = Files.readString(casos).replaceAll("\\s+", "");
        for (String[] x : new String[][] {{"ROTA-002-v-lido-numero-vazio", "[{\"numero\":\"\"},{\"numero\":8}]"}, {"ROTA-002-v-lido-numero-quebrado", "[{\"numero\":7.7}"}, {"ROTA-001-v-lido-total-virgula", "\"total\":\"12,75\""},
                {"ROTA-001-v-lido-total-vazio", "\"total\":\"\""}, {"ROTA-001-v-lido-ativo-inicial", "\"ativo\":\"True\""}, {"ROTA-001-v-lido-situacao-minusculo", "\"situacao\":\"aberto\""}, {"ROTA-001-v-lido-situacao-posicao", "\"situacao\":0"},
                {"ROTA-001-v-lido-criadoem-dia-sem-zeros", "\"criadoEm\":\"2020-1-5\""}, {"ROTA-001-v-lido-criadoem-fuso-z", "\"criadoEm\":\"2020-01-05T12:30:00Z\""}, {"ROTA-001-v-lido-criadoem-numero", "\"criadoEm\":1578238200000"},
                {"ROTA-001-v-lido-criadoem-por-extenso", "\"criadoEm\":\"Sun,05Jan202012:30:00GMT\""}, {"ROTA-001-v-lido-validade-sem-zeros", "\"validade\":\"5/1/20998:00\""}, {"ROTA-001-v-lido-validade-dia-31-02", "\"validade\":\"31/02/209908:00\""},
                {"ROTA-001-v-lido-cliente-nomecompleto-numero", "\"nomeCompleto\":1.50"}, {"ROTA-001-v-lido-cliente-idade-texto", "\"idade\":\"30\""}, {"ROTA-001-v-lido-tags-sozinho", "\"tags\":\"a\""}, {"ROTA-001-v-lido-cliente-em-lista", "\"cliente\":[{"},
                {"ROTA-001-v-lido-letra-dois", "\"letra\":\"ab\""}, {"ROTA-001-v-lido-anexo-sem-igual", "\"anexo\":\"YQ\""}, {"ROTA-001-v-lido-corpo-sem-campos", "\"corpoTexto\":\"{}\""}, {"ROTA-001-v-tipo-form", "\"corpoTexto\":\"a=1&b=%20\""},
                {"ROTA-003-v-tipo-form", "application/x-www-form-urlencoded"}}) {
            int i = c.indexOf("\"id\":\"" + x[0] + "\"");
            certo("rodada 14: " + x[0], i > 0 && c.substring(i, c.indexOf("\"id\":", i + 5) == -1 ? c.length() : c.indexOf("\"id\":", i + 5)).contains(x[1]), i < 0 ? "faltou" : c.substring(i, Math.min(c.length(), i + 500)));
        }
        certo("rodada 14: um campo por tipo, de preferencia sem regra de validacao", !c.contains("v-lido-qtd-") && !c.contains("v-lido-nome-"), c.length());
        certo("rodada 14: valor que outra variacao ja manda nao se repete", !c.contains("ROTA-001-v-lido-situacao-vazio") && c.contains("ROTA-001-v-vazio-situacao"), c.length());
        espera("rodada 14: rodar de novo nao cria mais nada", rodar(p, "Contrato", "sugerir"), 0, "0 rascunhos e 0 variacoes");
        escrever(casos, Files.readString(casos).replace("ROTA-001-v-lido-total-vazio", "ROTA-001-outro-nome"));
        espera("rodada 14: o conferir cobra os valores de cada tipo", rodar(p, "Contrato", "sugerir", "--faltam"), 1, "FALTA ROTA-001: 1 variacao(oes) sem caso, como ROTA-001-v-lido-total-vazio");

        // B2: so ha dia, mes ou hora de dois algarismos nas gravacoes. A data ISO e a de um algarismo ficam de fora.
        escrever(inv, "{\"rotas\": []}");
        escrever(casos, "[{\"id\": \"GERAL-a\", \"metodo\": \"GET\", \"caminho\": \"/app/a\"}]\n");
        Path ouro = m.resolve("contrato/respostas");
        String resposta = "{\"caso\": \"X\", \"status\": 200, \"cabecalhos\": {}, \"corpo\": %s}";
        escrever(ouro.resolve("ROTA-001-ok.json"), String.format(resposta, "\"{\\\"emitidaEm\\\":\\\"31 de Dezembro de 2026 22:30\\\",\\\"vence\\\":\\\"12/03/2026\\\",\\\"iso\\\":\\\"2026-12-31\\\",\\\"ip\\\":\\\"10.20.30.40\\\"}\""));
        escrever(ouro.resolve("ROTA-002-ok.json"), String.format(resposta, "\"Recibo de February 14, 2026\\n\""));
        Saida s = rodar(p, "Contrato", "sugerir", "--faltam");
        espera("rodada 14: data que nunca mostra o zero", s, 1, "em emitidaEm, uma data com dia e hora de 1 a 9 (31 de Dezembro de 2026 22:30)", "(GERAL-v-data-emitidaem)", "em vence, uma data com dia de 1 a 9 (12/03/2026)",
                "em texto da ROTA-002, uma data com dia de 1 a 9 (February 14, 2026)");
        certo("rodada 14: data ISO e endereco de rede nao contam", !s.texto.contains("-iso") && !s.texto.contains("-ip"), s.texto);
        escrever(ouro.resolve("ROTA-001-outra.json"), String.format(resposta, "\"[{\\\"emitidaEm\\\":\\\"4 de Fevereiro de 2026 09:05\\\",\\\"vence\\\":\\\"04/12/2026\\\"}]\""));
        s = rodar(p, "Contrato", "sugerir", "--faltam");
        certo("rodada 14: com um dia e uma hora de um algarismo, nada a cobrar no campo", !s.texto.contains("emitidaem") && !s.texto.contains("-vence") && s.texto.contains("GERAL-v-data-texto-da-rota-002"), s.texto);
    }

    /** O QA critico: a pagina 500 do Liberty muda sozinha, a hora sem segundo nao tinha prova, e o caso que saiu deixava a gravacao para tras. */
    static void rodada13() throws Exception {
        try (Servico antigo = new Servico("pilha"); Servico novo = new Servico()) {
            Path p = projeto("rodada13");
            rodar(p, "Inventario");
            Path m = p.resolve(MUDANCA);
            Path casos = m.resolve("contrato/casos.json");
            String erro = "{\"id\": \"GERAL-erro\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/erro\"}";
            String erroJson = "{\"id\": \"GERAL-erro-json\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/erro-json\"}";
            escrever(casos, "[" + erro + ",\n " + erroJson + "]\n");
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("rodada 13: grava a pagina da excecao", g, 0, "GRAVADO GERAL-erro: 500", "GRAVADO GERAL-erro-json: 500");
            String sug = Files.readString(m.resolve("relatorios/ruido-sugerido.json"));
            certo("rodada 13: a pilha da pagina do Liberty nao vira regra de ruido", !sug.contains("\"GERAL-erro\""), sug);
            certo("rodada 13: a pilha no JSON do servico continua comparada", sug.contains("\"GERAL-erro-json\"") && sug.contains("$.pilha"), sug);
            espera("rodada 13: o mesmo servico, com outra pilha, da igual", rodar(p, "Contrato", "comparar", "--base", antigo.base(), "--caso", "GERAL-erro", "--juntas", "0"), 0, "IGUAL NA PARTE COMPARADA (1 casos)");
            espera("rodada 13: a pilha no JSON reprova sem regra", rodar(p, "Contrato", "comparar", "--base", antigo.base(), "--caso", "GERAL-erro-json", "--juntas", "0"), 1, "REPROVA GERAL-erro-json");
            espera("rodada 13: o corpo vazio do novo aparece, como pagina do servidor antigo", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-erro", "--juntas", "0"), 1,
                    "REPROVA GERAL-erro", "corpo em corpo: <!DOCTYPE html");
        }
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = projeto("rodada13-hora");
            rodar(p, "Inventario");
            Path m = p.resolve(MUDANCA);
            Path casos = m.resolve("contrato/casos.json");
            String[] c = {"{\"id\": \"GERAL-horario\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/horario\"}",
                    "{\"id\": \"GERAL-recibo\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/recibo\"}",
                    "{\"id\": \"GERAL-escreve\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens/movimentos\", \"repetir\": false}",
                    "{\"id\": \"GERAL-movimentos\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/movimentos\"}",
                    "{\"id\": \"GERAL-plantao\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/plantao\"}"};
            escrever(casos, "[" + String.join(",\n ", c) + "]\n");
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("rodada 13: a hora sem segundo espera o minuto virar e ganha regra", g, 0, "ESPERA  GERAL-horario: a resposta traz", "ESPERA  GERAL-recibo", "ESPERA  GERAL-plantao",
                    "hora da chamada, que muda em outro minuto", "\"onde\": \"$.em\", \"formato\": \"^\\\\d{2}:\\\\d{2}$\"", "\"onde\": \"texto:Recibo emitido as (\\\\d{2}:\\\\d{2})\\\\n\"");
            certo("rodada 13: o horario de negocio nao ganha regra", !g.texto.contains("$.abre") && !g.texto.contains("$.inicio") && !g.texto.contains("Loja abre as ("), g.texto);
            String j = Files.readString(m.resolve("contrato/respostas/GERAL-plantao.json"));
            certo("rodada 13: o plantao que caiu neste minuto nao fica como gerado", !j.contains("gerados"), j);
            Path ruido = m.resolve("contrato/ruido.json");
            escrever(ruido, "[{\"caso\": \"GERAL-horario\", \"onde\": \"$.em\", \"formato\": \"^\\\\d{2}:\\\\d{2}$\", \"motivo\": \"hora da consulta\"},\n"
                    + " {\"caso\": \"GERAL-recibo\", \"onde\": \"texto:Recibo emitido as (\\\\d{2}:\\\\d{2})\\\\n\", \"formato\": \"^\\\\d{2}:\\\\d{2}$\", \"motivo\": \"hora da consulta\"}]\n");
            novo.vezes.putAll(Map.of("/app/api/itens/horario", new java.util.concurrent.atomic.AtomicInteger(9), "/app/api/itens/recibo", new java.util.concurrent.atomic.AtomicInteger(9)));
            espera("rodada 13: com a regra, a hora de outro minuto passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-horario,GERAL-recibo", "--juntas", "0"), 0, "IGUAL NA PARTE COMPARADA (2 casos)");
            novo.defeitos.add("abre");
            espera("rodada 13: e o horario de abertura continua comparado", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-horario,GERAL-recibo", "--juntas", "0"), 1, "REPROVA GERAL-horario", "REPROVA GERAL-recibo");
            Saida conf = rodar(p, "Espec", "conferir");
            certo("rodada 13: a regra da hora tem prova", !conf.texto.contains("$.em") && !conf.texto.contains("sem prova"), conf.texto);

            // O caso que sai de proposito: o conferir diz como, e o gravar tira a gravacao dele, sem mexer no resto do MANIFESTO.
            escrever(casos, "[" + String.join(",\n ", c[0], c[1], c[2], c[3]) + "]\n");
            espera("rodada 13: o conferir diz como tirar a gravacao", rodar(p, "Espec", "conferir"), 1, "a gravacao GERAL-plantao nao tem caso em contrato/casos.json. Se o caso saiu de proposito, rode o gravar outra vez");
            Path manifesto = m.resolve("contrato/respostas/MANIFESTO.sha256");
            String antes = Files.readString(manifesto);
            Path origem = m.resolve("contrato/origem.json");
            espera("rodada 13: o gravar tira a gravacao do caso que saiu", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 0, "TIREI   a gravacao de 1 caso que saiu de contrato/casos.json: GERAL-plantao.", "0 gravados, 4 ja existiam");
            certo("rodada 13: so a linha dele sai do MANIFESTO", Files.readString(manifesto).equals(antes.replaceAll("(?m)^.*GERAL-plantao\\.json\n", "")), Files.readString(manifesto));
            certo("rodada 13: consulta que saiu nao desfaz a gravacao completa", Files.readString(origem).contains("\"completa\": true") && Files.readString(origem).contains("\"versao\": \"1.0.0\""), Files.readString(origem));
            certo("rodada 13: a variacao dele sai junto", !Files.readString(m.resolve("contrato/variacao.json")).contains("plantao"), "");
            certo("rodada 13: o conferir para de reclamar", !rodar(p, "Espec", "conferir").texto.contains("GERAL-plantao"), "");

            // O que saiu gravava dado: o que veio depois foi gravado com ele no banco. E quem apaga o arquivo a mao cai no mesmo caminho.
            escrever(casos, "[" + String.join(",\n ", c[0], c[1], c[3], c[2].replace("escreve", "outro")) + "]\n");
            Files.delete(m.resolve("contrato/respostas/GERAL-escreve.json"));
            espera("rodada 13: caso que gravava pede a gravacao completa", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 0, "TIREI   a gravacao de 1 caso", "ha caso que gravava dado entre eles", "--regravar '*'");
            certo("rodada 13: a gravacao deixa de ser completa", Files.readString(origem).contains("\"completa\": false"), Files.readString(origem));
            antigo.zerar();
            antigo.vezes.clear();
            Saida tudo = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "*");
            certo("rodada 13: gravar tudo de novo volta a completa", tudo.codigo == 0 && Files.readString(origem).contains("\"completa\": true"), tudo.texto);
            // Uma gravacao alterada a mao continua barrada, mesmo com um caso saindo na mesma vez.
            trocar(m.resolve("contrato/respostas/GERAL-movimentos.json"), "\"status\": 200", "\"status\": 201");
            escrever(casos, "[" + String.join(",\n ", c[0], c[3], c[2].replace("escreve", "outro")) + "]\n");
            espera("rodada 13: gravacao alterada continua barrada", rodar(p, "Contrato", "gravar", "--base", antigo.base()), 2, "A linha de base foi alterada fora desta ferramenta");
        }
    }

    static void rodada10() throws Exception {
        codificacaoDoCorpo();
        chaveQueNaoRepete();
    }

    /** Um cadastro recusa codigo repetido: as variacoes param nesse erro, e o gravar precisa dizer isso. */
    static void chaveQueNaoRepete() throws Exception {
        try (Servico antigo = new Servico("repetido")) {
            Path p = projeto("chave");
            rodar(p, "Inventario");
            Path casos = p.resolve(MUDANCA + "/contrato/casos.json");
            escrever(casos, "[{\"id\": \"ROTA-002-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens\", \"repetir\": false, \"corpo\": {\"id\": \"AB-0012\", \"nome\": \"Maria\"}}]");
            rodar(p, "Contrato", "sugerir");
            escrever(casos, Files.readString(casos).replace("\"metodo\": \"POST\",", "\"metodo\": \"POST\", \"repetir\": false,").replace("\"repetir\": false,\n      \"repetir\": false,", "\"repetir\": false,"));
            String[] gravar = {"gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "*", "--caso", "ROTA-002-*"};
            // Sai com 1 porque as outras rotas do projeto de teste so tem rascunho.
            espera("gravar: avisa que as variacoes pararam no erro de repetido", rodar(p, "Contrato", gravar), 1,
                    "AVISO ROTA-002: ROTA-002-ok respondeu 201, e o mesmo corpo na segunda vez (ROTA-002-v-proxy) respondeu 409", "variacoes pararam nesse erro", "sugerir --chave ROTA-002:CAMPO");
            Saida faltam = rodar(p, "Contrato", "sugerir", "--faltam");
            certo("sugerir --faltam: repete o aviso", faltam.texto().contains("AVISO ROTA-002: ROTA-002-ok respondeu 201"), faltam.texto());
            espera("sugerir --chave: campo que nao existe", rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:x"), 2, "Nao achei o campo x");
            Saida chave = rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:id");
            String s = Files.readString(casos);
            certo("sugerir --chave: valor proprio so em quem parou, e o id do caso fica", chave.texto().contains("50 variacoes de ROTA-002 com valor proprio em id") && s.contains("\"AB-9999\"")
                    && s.contains("\"AB-9950\"") && !s.contains("AB-9949") && s.contains("\"ROTA-002-v-proxy\"") && s.split("\"AB-0012\"", -1).length == 4, chave.texto() + s);
            espera("sugerir --chave: um valor para cada variacao", rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:id=AB-1,AB-2"), 2, "Sao 50 variacoes de ROTA-002 para 2 valores diferentes");
            rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:id=" + IntStream.rangeClosed(7001, 7050).mapToObj(n -> "AB-" + n).collect(Collectors.joining(",")));
            certo("sugerir --chave: aceita os valores de quem conhece a regra", Files.readString(casos).contains("\"AB-7001\"") && !Files.readString(casos).contains("AB-99"), Files.readString(casos));
            antigo.jaVistos.clear();
            Saida depois = rodar(p, "Contrato", gravar);
            certo("gravar: com valor proprio nao avisa mais", depois.texto().contains("GRAVADO ROTA-002-v-proxy: 201") && !depois.texto().contains("AVISO ROTA-002"), depois.texto());
            espera("sugerir --chave: rodar de novo nao muda", rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:id"), 1, "Nenhuma variacao de ROTA-002 parou por repetir id");
        }
        Path p = projeto("chave-texto");
        rodar(p, "Inventario");
        Path casos = p.resolve(MUDANCA + "/contrato/casos.json");
        Map<String, String> desenhos = Map.of("ana@exemplo.com", "aab@exemplo.com", "BROCA", "BROAB", "2026-01-31", "2026-02-07", "31/01/2026 10:00", "07/02/2026 10:00",
                "3f2b8c1e-0000-4000-8000-a1b2c3d4e5f6", "3f2b8c1e-0000-4000-8000-000000000001", "99", "49");
        for (Map.Entry<String, String> d : desenhos.entrySet()) {
            escrever(casos, ("[{\"id\": \"ROTA-002-ok\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens\", \"corpoTexto\": \"<item><cod x='1'>V</cod></item>\"},"
                    + "{\"id\": \"ROTA-002-v-a\", \"metodo\": \"POST\", \"caminho\": \"/app/api/itens\", \"corpoTexto\": \"<item><cod x='1'>V</cod></item>\"}]").replace(">V<", ">" + d.getKey() + "<"));
            rodar(p, "Contrato", "sugerir", "--chave", "ROTA-002:cod");
            certo("sugerir --chave: outro valor no desenho de " + d.getKey(), Files.readString(casos).contains(">" + d.getValue() + "<"), Files.readString(casos));
        }
    }

    /** O antigo nao olha o charset de um JSON e obedece ao que o XML declara. O caso sugerido precisa levar um acento, senao nao prova nada. */
    static void codificacaoDoCorpo() throws Exception {
        String post = """
            [{"id": "ROTA-002-ok", "metodo": "POST", "caminho": "/app/api/itens", "cabecalhos": {"Content-Type": "%s"}, %s}]
            """;
        Path p = projeto("charset-json");
        rodar(p, "Inventario");
        Path casos = p.resolve(MUDANCA + "/contrato/casos.json");
        escrever(casos, post.formatted("application/json", "\"corpo\": {\"codigo\": \"AB1\", \"tipo\": \"PADRAO\", \"chave\": \"a1b2\", \"donos\": [{\"dia\": \"2026-01-02\", \"nome\": \"Maria\"}]}"));
        rodar(p, "Contrato", "sugerir");
        String s = Files.readString(casos);
        certo("sugerir: JSON com outro charset leva acento no texto livre, e so nele", s.contains("application/json;charset=ISO-8859-1") && s.contains("\"Mação\"")
                && s.contains("\"AB1\"") && !s.contains("PADção") && !s.contains("\"ação\""), s);
        p = projeto("charset-xml");
        rodar(p, "Inventario");
        casos = p.resolve(MUDANCA + "/contrato/casos.json");
        escrever(casos, post.formatted("application/xml; charset=utf-8", "\"corpoTexto\": \"<?xml version='1.0'?>\\n<item><codigo>AB-1</codigo><nome>Broca de 10 mm</nome></item>\""));
        rodar(p, "Contrato", "sugerir");
        s = Files.readString(casos);
        certo("sugerir: XML que declara ISO-8859-1", s.contains("ROTA-002-v-xml-iso") && s.contains("encoding=\\\"ISO-8859-1\\\"?><item><codigo>AB-1</codigo><nome>Broca de 10ção</nome></item>"), s);
    }

    /** Rodada 9: o que mais a cadeia mostrou, na hora de continuar uma implementacao em outro chat. */
    static void rodada9() throws Exception {
        preparoDasOutrasRotas();
        especificacaoNovaNoServidor();
    }

    /** Com --caso, o caso que grava e depende do que outra rota gravou antes. */
    static void preparoDasOutrasRotas() throws Exception {
        String casos = """
            [
              {"id": "GERAL-ficha", "metodo": "GET", "caminho": "/app/api/itens/ficha"},
              {"id": "ROTA-004-ok", "metodo": "DELETE", "caminho": "/app/api/itens/1", "repetir": false},
              {"id": "GERAL-apaga-de-novo", "metodo": "DELETE", "caminho": "/app/api/itens/1", "repetir": false},
              {"id": "GERAL-lanca", "metodo": "POST", "caminho": "/app/api/itens/movimentos", "repetir": false}
            ]
            """;
        try (Servico antigo = new Servico("estado"); Servico novo = new Servico("estado")) {
            Path p = projeto("preparo");
            rodar(p, "Inventario");
            escrever(p.resolve(MUDANCA + "/contrato/casos.json"), casos);
            espera("rodada 9: grava o caso que depende de outro", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 0);
            espera("rodada 9: a escrita que depende de outra rota passa com o preparo", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-apaga*"), 0,
                    "casos que gravam ou apagam dado (ROTA-004-ok, GERAL-apaga-de-novo)", "IGUAL NA PARTE COMPARADA (1 casos)");
            novo.zerar();
            Saida so = rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-ficha");
            certo("rodada 9: consulta que nao depende de escrita nao roda preparo", so.codigo() == 0 && !so.texto().contains("ATENCAO") && novo.apagados.isEmpty(), so.texto());
            novo.defeitos.remove("estado");
            espera("rodada 9: defeito na escrita pedida reprova, com o preparo certo", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-apaga*"), 1, "REPROVA GERAL-apaga-de-novo");
            novo.defeitos.add("sem-delete");
            espera("rodada 9: sem a outra rota, a escrita no mesmo endereco fica sem comparar", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-*"), 0,
                    "(ROTA-004-ok)", "NAO COMPARADO: GERAL-apaga-de-novo.", "IGUAL NA PARTE COMPARADA (2 casos, 1 nao comparado)");
            novo.defeitos.add("sem-post");
            espera("rodada 9: a escrita em outro endereco reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--caso", "GERAL-*"), 1, "REPROVA GERAL-lanca",
                    "NAO COMPARADO: GERAL-apaga-de-novo.");
            espera("rodada 9: sem --caso, tudo reprova", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "DIFERENTE (3 de 4 casos)");
        }
    }

    /** A pessoa aprovou de novo e juntou no servidor. A copia deste computador esta velha, e o agente seguiria a de antes. */
    static void especificacaoNovaNoServidor() throws Exception {
        try (Servico antigo = new Servico()) {
            Path p = gerado("servidor-novo", antigo);
            Path m = p.resolve(MUDANCA);
            preencher(m);
            aprovar(m, antigo.base());
            juntarNaMain(p);
            Path servidor = raiz.resolve("servidor-novo.git");
            git(raiz, "clone", "-q", "--bare", p.toString(), servidor.toString());
            git(servidor, "symbolic-ref", "HEAD", "refs/heads/main");
            Path clone = raiz.resolve("servidor-novo-clone");
            git(raiz, "clone", "-q", servidor.toString(), clone.toString());
            git(clone, "checkout", "-q", "-b", "trabalho");
            escrever(clone.resolve(MUDANCA + "/relatorios/comparacao.md"), "# Do implementador\n");
            trocar(clone.resolve(MUDANCA + "/tasks.md"), "- [ ] 1.1", "- [x] 1.1");
            git(clone, "add", "-A");
            git(clone, "commit", "-q", "-m", "tarefa 1.1");
            espera("rodada 9: em dia com o servidor", rodar(clone, "Espec", "pronto"), 0, "buscada agora", "PRONTO");
            // A pessoa muda a especificacao, aprova e junta. O relatorio gerado muda dos dois lados.
            git(p, "checkout", "-q", "main");
            trocar(m.resolve("proposal.md"), "Imagem nova e a mesma porta", "Imagem nova, a mesma porta");
            escrever(m.resolve("relatorios/comparacao.md"), "# Da especificacao\n");
            aprovar(m, antigo.base());
            git(p, "add", "-A");
            git(p, "commit", "-q", "-m", "especificacao aprovada de novo");
            git(p, "push", "-q", servidor.toString(), "main");
            Saida s = rodar(clone, "Espec", "pronto");
            espera("rodada 9: a especificacao nova no servidor segura quem esta atrasado", s, 1, "e mais nova que a desta branch. Traga: git merge origin/main", "git checkout --ours");
            certo("rodada 9: uma linha so, sem mandar desfazer nem aprovar", !s.texto().contains("Para voltar:") && !s.texto().contains("aprova de novo"), s.texto());
            Saida j = git(clone, "merge", "-q", "origin/main");
            certo("rodada 9: o conflito fica so no relatorio", j.codigo() != 0 && j.texto().contains("relatorios/comparacao.md") && !j.texto().contains("tasks.md"), j.texto());
            git(clone, "checkout", "--ours", "--", MUDANCA + "/relatorios");
            git(clone, "add", "-A");
            git(clone, "commit", "-q", "-m", "junta a main");
            espera("rodada 9: depois de juntar, segue", rodar(clone, "Espec", "pronto"), 0, "PRONTO", "Tarefas feitas: 1 de");
            git(clone, "remote", "set-url", "origin", raiz.resolve("nao-existe.git").toString());
            espera("rodada 9: sem o servidor, avisa e usa a copia daqui", rodar(clone, "Espec", "pronto"), 0, "AVISO: nao consegui buscar no servidor", "PRONTO");
        }
    }

    /** Itens 4 e 12: o valor guardado de outro caso vira prova no texto, e o mesmo motivo se escreve uma vez. */
    static void regraPeloValorGuardado() throws Exception {
        String casos = """
            [
              {"id": "ROTA-002-cria", "metodo": "POST", "caminho": "/app/api/itens", "corpo": {"nome": "a"}, "repetir": false, "guarda": {"item": "$.codigo"}},
              {"id": "GERAL-cria-outro", "metodo": "POST", "caminho": "/app/api/itens", "corpo": {"nome": "b"}, "repetir": false},
              {"id": "GERAL-comprovante", "metodo": "GET", "caminho": "/app/api/itens/comprovante?item=${item}"}
            ]
            """;
        try (Servico antigo = new Servico("gerado"); Servico novo = new Servico("gerado")) {
            Path p = projeto("valor-guardado");
            rodar(p, "Inventario");
            Path m = p.resolve(MUDANCA);
            escrever(m.resolve("contrato/casos.json"), casos);
            Saida g = rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0");
            espera("rodada 8: uma regra so para o mesmo lugar em dois casos", g, 0, "$.codigo em ROTA-002-cria e GERAL-cria-outro", "{\"caso\": \"ROTA-002-cria,GERAL-cria-outro\", \"onde\": \"$.codigo\"");
            certo("rodada 8: cada lugar sai uma vez", vezes(g.texto, "\"onde\": \"$.codigo\"") == 1, g.texto);
            String linha = linhaDeRegra(g.texto, "texto:");
            certo("rodada 8: a sugestao do texto traz o valor guardado", linha.contains("GERAL-comprovante") && linha.contains("IT-"), g.texto);
            String regras = g.texto.lines().filter(l -> l.contains("\"motivo\": \"PREENCHER\"")).map(l -> l.substring(l.indexOf("{\"caso\"")).replace("PREENCHER", "numero gerado a cada gravacao"))
                    .collect(Collectors.joining(",\n", "[", "]\n"));
            escrever(m.resolve("contrato/ruido.json"), regras);
            Saida c = rodar(p, "Espec", "conferir");
            certo("rodada 8: o conferir aceita a regra texto: do valor guardado", !c.texto.contains("nao mudou entre duas chamadas iguais") && !c.texto.contains("nao tem cara de gerado"), c.texto);
            novo.contador.set(500);
            espera("rodada 8: com as regras sugeridas, outro numero passa", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "VEREDITO: IGUAL (3 casos)");
        }
    }

    /** O que o QA pediu e a tabela nova: arquivo publico, esquema atras do proxy e texto de erro escrito pelo servico. */
    static void pedidosDoQa() throws Exception {
        Path w = projeto("qa-arquivos");
        for (String f : List.of("docs/Guia r\u00e1pido.html", "a-b.html", "a_b.html", "WEB-INF/web.xml")) {
            escrever(w.resolve("src/main/webapp").resolve(f), f.endsWith("xml") ? "<web-app/>" : "<p>oi</p>");
        }
        rodar(w, "Inventario");
        Path casos = w.resolve(MUDANCA + "/contrato/casos.json");
        escrever(casos, "[{\"id\": \"ROTA-005-ok\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/1\"}]");
        rodar(w, "Contrato", "sugerir");
        String s = Files.readString(casos);
        certo("qa: arquivo publico ganha caso, com o endereco como o navegador manda", s.contains("\"/app/docs/Guia%20r%C3%A1pido.html\"") && !s.contains("web.xml"), s);
        certo("qa: dois arquivos de nome parecido ganham dois casos", s.contains("\"/app/a-b.html\"") && s.contains("\"/app/a_b.html\"") && s.contains("\"GERAL-v-arquivo-a-b-html-2\""), s);

        String proxy = "[{\"id\": \"GERAL-proxy\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/proxy\", \"cabecalhos\": {\"X-Forwarded-Proto\": \"https\"}}]\n";
        try (Servico antigo = new Servico("primeiro-pedido"); Servico novo = new Servico(); Servico solto = new Servico("porta-solta")) {
            Path p = gravado("qa-proxy", antigo, proxy, 1);
            espera("qa: http no antigo e https no novo, atras do proxy, e ponto de atencao", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 0, "IGUAL");
            String rel = Files.readString(p.resolve(MUDANCA + "/relatorios/comparacao.md"));
            certo("qa: o relatorio explica o endereco atras do proxy", rel.contains("atr\u00e1s do proxy"), rel);
            espera("qa: outro servidor no endereco continua reprovando", rodar(p, "Contrato", "comparar", "--base", solto.base(), "--juntas", "0"), 1, "REPROVA GERAL-proxy");
        }

        String erro = "[{\"id\": \"ROTA-005-erro\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/erro\"}]\n";
        for (String defeito : List.of("mensagem", "pagina")) {
            try (Servico antigo = new Servico(defeito); Servico novo = new Servico()) {
                Path p = gravado("qa-" + defeito, antigo, erro, 1);
                escrever(p.resolve(MUDANCA + "/desvios.md"), "# Desvios\n");
                espera("qa: corpo de erro que some reprova (" + defeito + ")", rodar(p, "Contrato", "comparar", "--base", novo.base(), "--juntas", "0"), 1, "REPROVA ROTA-005-erro");
                String rel = Files.readString(p.resolve(MUDANCA + "/relatorios/comparacao.md"));
                certo("qa: so a pagina do proprio servidor ganha a linha pronta (" + defeito + ")", rel.contains("(p\u00e1gina do servidor)") == defeito.equals("pagina"), rel);
            }
        }
    }

    /** Item 6: o endereco do antigo, com o esquema trocado pelo proxy, nao pode ficar na gravacao. */
    static void enderecoDoAntigo() throws Exception {
        String casos = "[{\"id\": \"GERAL-proxy\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/proxy\", \"cabecalhos\": {\"X-Forwarded-Proto\": \"https\"}}]\n";
        try (Servico antigo = new Servico(); Servico novo = new Servico(); Servico solto = new Servico("porta-solta")) {
            Path p = gravado("proxy", antigo, casos, 1);
            Path f = p.resolve(MUDANCA + "/contrato/respostas/GERAL-proxy.json");
            certo("rodada 8: o Location do proxy guarda {autoridade}", Files.readString(f).contains("https://{autoridade}/app/api/itens/1"), Files.readString(f));
            espera("rodada 8: o novo, em outra porta, passa", rodar(p, "Contrato", "comparar", "--base", novo.base()), 0, "IGUAL");
            espera("rodada 8: o novo que troca o Host reprova", rodar(p, "Contrato", "comparar", "--base", solto.base(), "--juntas", "0"), 1, "REPROVA GERAL-proxy");
            // Gravacao antiga, com a porta do antigo escrita.
            Files.writeString(f, Files.readString(f).replace("{autoridade}", antigo.base().substring(7)));
            refazerManifesto(f.getParent());
            espera("rodada 8: o conferir acha o endereco do antigo na gravacao", rodar(p, "Espec", "conferir"), 1, "a resposta gravada de GERAL-proxy tem o endereco do antigo", "--regravar");
            // Outro servico, numa porta que so comeca igual, nao e o antigo.
            Files.writeString(f, Files.readString(f).replace(antigo.base().substring(7), antigo.base().substring(7) + "0"));
            refazerManifesto(f.getParent());
            certo("rodada 8: porta que so comeca igual nao conta", !rodar(p, "Espec", "conferir").texto.contains("tem o endereco do antigo"), "acusou");
        }
    }

    /** Itens 8 e 10: a linha que a pessoa aceita precisa valer no comparar, e o conferir le com a mesma regra. */
    static void desviosDoCorpo() throws Exception {
        String casos = "[{\"id\": \"GERAL-um\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/1\"},\n {\"id\": \"GERAL-lista\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens?a=1\"}]\n";
        try (Servico antigo = new Servico(); Servico novo = new Servico("numero", "ordem"); Servico lista = new Servico("lista")) {
            Path p = gravado("desvio-corpo", antigo, casos, 2);
            Path d = p.resolve(MUDANCA + "/desvios.md");
            String topo = Files.readString(MODELOS.resolve("desvios.md")).replaceAll("(?m)^\\| DESVIO-PAGINA-.*\\n", "");
            String linha = "| DESVIO-01 | %s | %s | %s | %s | combinado com quem usa | Ana Souza | 24/12/2026 |\n";
            escrever(d, topo + String.format(linha, "GERAL-lista", "corpo", "(qualquer)", "(qualquer)"));
            espera("rodada 8: corpo inteiro aceito num caso com nome", rodar(p, "Contrato", "comparar", "--base", lista.base(), "--juntas", "0"), 0, "IGUAL (2 casos");
            lista.defeitos.add("cabecalho");
            lista.defeitos.add("status");
            escrever(d, topo + String.format(linha, "GERAL-um", "corpo", "(qualquer)", "(qualquer)"));
            espera("rodada 8: o aceite nao passa para outro caso", rodar(p, "Contrato", "comparar", "--base", lista.base(), "--juntas", "0"), 1, "REPROVA GERAL-lista");
            escrever(d, topo + String.format(linha, "GERAL-*", "corpo", "(qualquer)", "(qualquer)"));
            espera("rodada 8: corpo inteiro com * e recusado", rodar(p, "Contrato", "comparar", "--base", lista.base()), 2, "Casos lista cada caso pelo nome, sem *");
            espera("rodada 8: o comando regras recusa a mesma linha", rodar(p, "Contrato", "regras"), 2, "Casos lista cada caso pelo nome, sem *");
            espera("rodada 8: o conferir recusa antes da aprovacao", rodar(p, "Espec", "conferir"), 1, "o comparar recusa contrato/ruido.json ou desvios.md", "Casos lista cada caso pelo nome, sem *");
            escrever(d, topo + String.format(linha, "GERAL-lista", "`$`", "(qualquer)", "(qualquer)"));
            espera("rodada 8: $ vale em Onde", rodar(p, "Contrato", "regras"), 0, "1 desvio");
            certo("rodada 8: com $, o conferir nao reclama da linha", !rodar(p, "Espec", "conferir").texto.contains("o comparar recusa"), "reclamou");
            escrever(d, topo + String.format(linha, "GERAL-lista", "*", "(qualquer)", "(qualquer)"));
            espera("rodada 8: * em Onde continua recusado", rodar(p, "Contrato", "regras"), 2, "lugar exato em Onde");
        }
    }

    /** Itens 2 e 3: espiao que repassa numa comparacao trocaria a gravacao, e o que repete nao serve para gravar. */
    static void espioesTrocados() throws Exception {
        List<Process> ligados = new ArrayList<>();
        try (Servico antigo = new Servico(); Servico outro = new Servico()) {
            Path p = projeto("espioes");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            escrever(m.resolve("contrato/casos.json"), "[{\"id\": \"GERAL-externo\", \"metodo\": \"GET\", \"caminho\": \"/app/api/itens/externo\"}]\n");
            String repassa = espiao(p, ligados, "--destino", outro.base());
            antigo.outro = repassa;
            rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--espiao", repassa);
            Path saidas = m.resolve("contrato/saidas-cotacao.json");
            String antes = Files.readString(saidas);
            espera("rodada 8: a comparacao recusa espiao que repassa", rodar(p, "Contrato", "comparar", "--base", antigo.base(), "--reprise", "--espiao", repassa), 2,
                    "repassa para o outro sistema e grava em contrato/saidas-cotacao.json", "--repetir --nome cotacao");
            certo("rodada 8: a recusa nao mexe nas chamadas gravadas", Files.readString(saidas).equals(antes), "mudou");
            parar(ligados);
            String repete = espiao(p, ligados, "--repetir");
            antigo.outro = repete;
            espera("rodada 8: com --repetir, a reprise roda", rodar(p, "Contrato", "comparar", "--base", antigo.base(), "--reprise", "--espiao", repete), 0, "IGUAL");
            certo("rodada 8: a reprise nao mexe nas chamadas gravadas", Files.readString(saidas).equals(antes), "mudou");
            espera("rodada 8: gravar recusa espiao que repete", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--regravar", "*", "--espiao", repete), 2, "subiu com --repetir", "--destino");
        } finally {
            parar(ligados);
        }
    }

    /** Itens 1, 5, 9 e 10: o que o conferir, o aprovar, o pronto e o fim dizem. */
    static void especificacaoDaRodada8() throws Exception {
        try (Servico antigo = new Servico(); Servico novo = new Servico()) {
            Path p = gerado("espec-8", antigo);
            Path m = p.resolve(MUDANCA);
            preencher(m);
            espera("rodada 8: base completa", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            String design = Files.readString(m.resolve("design.md"));
            String libs = "Libs da empresa: nenhuma. Confirmado por: Ana Souza";
            certo("rodada 8: o modelo pergunta das libs", design.contains(libs), "sem a linha");
            for (String[] x : List.of(new String[] {"", "Libs da empresa"}, new String[] {"Libs da empresa: nenhuma.", "Confirmado por"},
                    new String[] {"Libs da empresa: nenhuma. Confirmado por: Copilot", "Confirmado por"})) {
                Files.writeString(m.resolve("design.md"), design.replace(libs, x[0]));
                espera("rodada 8: D06 com \"" + x[0] + "\" nao passa", rodar(p, "Espec", "conferir"), 1, "FALTA", x[1]);
            }
            Files.writeString(m.resolve("design.md"), design);
            // O aprovar sem escrita: a consulta que mudou de verdade no antigo vira regravacao so dela, com o nome.
            antigo.zerar();
            antigo.dia = "2026-01-01";
            espera("rodada 8: o aprovar diz qual caso regravar", rodar(p, "Espec", "aprovar", "--antigo", antigo.base()), 1, "A linha de base nao bate com o servico antigo",
                    "Se a gravacao foi alterada, recupere pelo git");
            antigo.dia = null;
            // relatorios/ apagado depois do commit
            escrever(m.resolve("relatorios/reprise.md"), "# Reprise\n");
            aprovar(m);
            juntarNaMain(p);
            Files.delete(m.resolve("relatorios/reprise.md"));
            espera("rodada 8: relatorio apagado depois do commit", rodar(p, "Espec", "conferir"), 1, "a pasta relatorios/ vai no commit", "reprise.md", "git checkout HEAD --");
            git(p, "checkout", "HEAD", "--", ".");
            // arquivo aprovado que mudou: os dois caminhos
            Files.writeString(m.resolve("desvios.md"), Files.readString(m.resolve("desvios.md")) + "\n");
            espera("rodada 8: o pronto ensina os dois caminhos", rodar(p, "Espec", "pronto"), 1, "desvios.md", "Se foi uma pessoa que mudou de proposito, ela aprova de novo");
            git(p, "checkout", "HEAD", "--", ".");
            novo.defeitos.add("status");
            espera("rodada 8: fim com tarefa aberta mostra a diferenca", rodar(p, "Espec", "fim", "--base", novo.base()), 1, "A comparacao roda assim mesmo", "a comparacao deu DIFERENTE", "tarefa 1.1");
            novo.defeitos.clear();
        }
    }

    // ------------------------------------------------------------------ modulo

    /**
     * Pedidos da thread dos agentes: a coluna Decisao vem do inventario, a rota que o servidor serve sozinho ganha so um
     * GET simples, e a mudanca pode morar num modulo de um repositorio com mais de um WAR.
     */
    static void modulo() throws Exception {
        try (Servico antigo = new Servico()) {
            Path repo = Files.createDirectories(raiz.resolve("mono"));
            Path p = projeto("mono/modulo-a");
            escrever(repo.resolve("modulo-b/pom.xml"), "<project/>\n");
            git(repo, "init", "-q");
            git(repo, "add", "-A");
            git(repo, "commit", "-q", "-m", "servico antigo");
            Path m = p.resolve(MUDANCA);
            rodar(p, "Inventario");
            Path inv = m.resolve("inventario.json");
            String j = Files.readString(inv);
            j = j.replaceFirst("\"rotas\": \\[\\n", "\"rotas\": [\n    {\n      \"id\": \"ROTA-090\",\n      \"verbo\": \"GET\",\n      \"caminho\": \"/health\",\n"
                    + "      \"origem\": \"servidor\",\n      \"parametros\": [],\n      \"onde\": \"src/main/liberty/config/server.xml:1\"\n    },\n");
            j = j.replaceFirst("\"sinais\": \\[\\n", "\"sinais\": [\n    {\n      \"codigo\": \"E16\",\n      \"muda\": \"Rotas que o Liberty publica na raiz do servidor\",\n"
                    + "      \"cxf\": \"muda\",\n      \"mvc\": \"muda\",\n      \"decisao\": \"D02\",\n      \"ajuste\": \"o Actuator responde nos mesmos enderecos\",\n      \"onde\": []\n    },\n");
            String antes = j;
            j = j.replaceFirst("(\"codigo\": \"A4\",\\n\\s*\"muda\": \"[^\"]*\",)\\n\\s*\"decisao\": \"[^\"]*\",\\n\\s*\"ajuste\": \"[^\"]*\",\\n\\s*\"ajusteCxf\": \"[^\"]*\",(?:\\n\\s*\"provas\": \"[^\"]*\",)?", "$1");
            certo("modulo: A4 sem decisao, como num inventario antigo", !j.equals(antes), j);
            Files.writeString(inv, j);
            escrever(m.resolve("contrato/casos.json"), CASOS);
            for (String f : List.of("proposal.md", "design.md", "desvios.md", "tasks.md")) {
                Files.copy(MODELOS.resolve(f), m.resolve(f));
            }
            Path ferramentas = Files.createDirectories(m.resolve("ferramentas"));
            for (String f : FERRAMENTAS) {
                Files.copy(SCRIPTS.resolve(f), ferramentas.resolve(f));
            }
            escrever(repo.resolve("modulo-b/rascunho.txt"), "mudanca de outro modulo\n");

            espera("modulo: rota do servidor nao segura o sugerir", rodar(p, "Contrato", "sugerir"), 0, "1 rascunhos e");
            String casos = Files.readString(m.resolve("contrato/casos.json"));
            certo("modulo: rota do servidor ganha um GET simples", casos.contains("\"ROTA-090-ok\"") && casos.contains("\"/health\""), casos);
            certo("modulo: rota do servidor fica sem variacoes", !casos.contains("ROTA-090-v-"), casos);
            certo("modulo: a sonda GERAL-v-health sai quando o inventario traz a rota", !casos.contains("\"GERAL-v-health\"") && casos.contains("\"GERAL-v-health-live\""), casos);
            espera("modulo: gravar dentro do modulo", rodar(p, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0"), 0);
            String origem = Files.readString(m.resolve("contrato/origem.json"));
            certo("modulo: mudanca em outro modulo nao suja a arvore", origem.contains("\"arvoreLimpa\": true") && !origem.contains("\"commit\": null"), origem);

            Path sujo = copiar(repo, raiz.resolve("mono-sujo")).resolve("modulo-a");
            escrever(sujo.resolve("src/main/java/ex/Novo.java"), "package ex;\nclass Novo { }\n");
            espera("modulo: codigo mudado no proprio modulo suja a arvore", rodar(sujo, "Contrato", "gravar", "--base", antigo.base(), "--versao", "1.0.0", "--regravar", "ROTA-001-lista"),
                    0, "ATENCAO: ha codigo mudado fora de openspec/");

            espera("modulo: gerar", rodar(p, "Espec", "gerar"), 0);
            String d = Files.readString(m.resolve("design.md"));
            certo("modulo: decisao, ajuste e casos que provam vem do inventario", d.matches("(?s).*\\| A3 \\|[^\\n]*\\| D03: a camada usa a regra de nomes antiga \\| casos `\\*-ok` das rotas com esse campo \\|.*"), d);
            certo("modulo: decisao sem ajuste pede o texto", d.matches("(?s).*\\| A1 \\|[^\\n]*\\| D05: PREENCHER \\|.*"), d);
            certo("modulo: sinal sem decisao fica como antes", d.matches("(?s).*\\| A4 \\|[^\\n]*\\| PREENCHER \\|.*"), d);
            certo("modulo: E16 provado pela rota do servidor e pelas sondas que sobraram",
                    d.contains("| D02: o Actuator responde nos mesmos enderecos | `ROTA-090-*`, `GERAL-v-health*`, `GERAL-v-metrics`, `GERAL-v-openapi`, `GERAL-v-ibm-api` |"), d);
            Path cxf = copiar(repo, raiz.resolve("mono-cxf")).resolve("modulo-a").resolve(MUDANCA);
            Files.writeString(cxf.resolve("design.md"), Files.readString(MODELOS.resolve("design.md")).replaceFirst("(?m)^Caminho: MVC$", "Caminho: CXF"));
            espera("modulo: gerar no caminho CXF", rodar(cxf.getParent().getParent().getParent(), "Espec", "gerar"), 0);
            String dc = Files.readString(cxf.resolve("design.md"));
            certo("CXF: a coluna Decisao usa o ajuste do CXF", dc.matches("(?s).*\\| C4 \\|[^\\n]*\\| D03: configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf \\| `\\*-v-texto-depois` \\|.*"), dc);
            certo("CXF: \"nada a fazer\" do inventario vale como ajuste", dc.matches("(?s).*\\| G4 \\|[^\\n]*\\| D10: nada a fazer para valor de dinheiro comum.*"), dc);
            certo("CXF: o que o CXF responde igual fica numa linha so", dc.matches("(?s).*\\| [^\\n]*\\bA3\\b[^\\n]* \\| O que o Apache CXF j\u00e1 responde igual, sem ajuste \\|.*") && !dc.contains("| A3 |"), dc);

            Path servidor = m.resolve("specs/rotas-do-servidor/spec.md");
            String sv = Files.exists(servidor) ? Files.readString(servidor) : "";
            certo("modulo: rota do servidor tem requisito proprio", sv.contains("### Requirement: ROTA-090 GET /health") && sv.contains("o pr\u00f3prio servidor"), sv);

            preencher(m);
            Files.writeString(servidor, sv.replace("PREENCHER: em uma frase, o que este grupo de rotas faz para quem chama.", "As rotas que o Liberty publica sozinho, para o balanceador.")
                    .replace("Regras: PREENCHER com quem chama esta rota e o que precisa continuar igual para ele, como o balanceador ou a monitora\u00e7\u00e3o.",
                            "Regras: o balanceador chama a rota e olha so o status."));
            trocar(m.resolve("proposal.md"), "- `item`: as rotas de itens", "- `item`: as rotas de itens\n- `rotas-do-servidor`: o que o Liberty publica sozinho");
            trocar(m.resolve("tasks.md"), "kraken-rotas-cxf", "kraken-rotas-mvc");
            trocar(m.resolve("tasks.md"), "Levar ROTA-001 a ROTA-005", "Levar ROTA-001 a ROTA-005 e ROTA-090");
            trocar(m.resolve("design.md"), "| D03: a camada usa a regra de nomes antiga |", "| D03: os campos de itens ja saem com o mesmo nome nas duas regras |");
            espera("modulo: conferir dentro do modulo, com ajuste trocado pelo especificador", rodar(p, "Espec", "conferir"), 0, "Especificacao completa");
            trocar(m.resolve("design.md"), "| D03: os campos de itens ja saem com o mesmo nome nas duas regras |", "| D03: ok |");
            espera("modulo: ajuste com uma palavra so", rodar(p, "Espec", "conferir"), 1, "o ajuste em pelo menos tres palavras");
            trocar(m.resolve("design.md"), "| D03: ok |", "| D03: os campos de itens ja saem com o mesmo nome nas duas regras |");
            aprovar(m);
            juntarNaMain(repo);
            espera("modulo: pronto dentro do modulo", rodar(p, "Espec", "pronto"), 0, "Referencia: main", "PRONTO");
            espera("modulo: pronto da raiz, com --pasta", rodar(repo, "Espec", "pronto", "--pasta", "modulo-a/" + MUDANCA), 0, "PRONTO");
            Path crlf = raiz.resolve("clone com crlf");
            git(raiz, "-c", "core.autocrlf=true", "clone", "-q", repo.toString(), crlf.toString());
            git(crlf, "config", "core.autocrlf", "true");
            certo("windows: o clone tem CRLF", Files.readString(crlf.resolve("modulo-a/" + MUDANCA + "/design.md")).contains("\r\n"), "sem CRLF");
            espera("windows: pronto num clone com CRLF e espaco no caminho", rodar(crlf.resolve("modulo-a"), "Espec", "pronto", "--referencia", "origin/main"), 0, "PRONTO");
            Saida manifesto = rodar(crlf.resolve("modulo-a"), "Contrato", "comparar", "--base", "http://127.0.0.1:" + livre(), "--juntas", "0", "--caso", "ROTA-001-lista");
            certo("windows: a gravacao com CRLF confere com o MANIFESTO", !manifesto.texto().contains("MANIFESTO"), manifesto.texto());
            Files.writeString(m.resolve("desvios.md"), Files.readString(m.resolve("desvios.md")) + "\n");
            espera("modulo: mudanca depois da aprovacao, com o caminho do modulo", rodar(p, "Espec", "pronto"), 1, "desvios.md esta diferente do que foi aprovado em main",
                    "git checkout main -- modulo-a/" + MUDANCA + "/desvios.md");
        }
    }

    // ------------------------------------------------------------------ guarda

    static void guarda() throws Exception {
        Path p = Files.createDirectories(raiz.resolve("guarda"));
        String cwd = p.toString();
        String[][] casos = {
            {"especificador", "src/main/java/A.java", "nega"},
            {"especificador", "pom.xml", "nega"},
            {"especificador", MUDANCA + "/design.md", "passa"},
            {"especificador", MUDANCA + "/contrato/casos.json", "passa"},
            {"especificador", MUDANCA + "/contrato/respostas/ROTA-001-ok.json", "nega"},
            {"especificador", MUDANCA + "/inventario.json", "nega"},
            {"especificador", MUDANCA + "/contrato/variacao.json", "nega"},
            {"especificador", MUDANCA + "/contrato/origem.json", "nega"},
            {"especificador", MUDANCA + "/contrato/saidas-taxas.json", "nega"},
            {"especificador", MUDANCA + "/contrato/ruido.json", "passa"},
            {"especificador", MUDANCA + "/ferramentas/Espec.java", "nega"},
            {"especificador", MUDANCA + "/aprovacao.md", "nega"},
            {"especificador", "openspec/../src/A.java", "nega"},
            {"especificador", cwd + "/" + MUDANCA + "/tasks.md", "passa"},
            {"especificador", cwd + "/src/A.java", "nega"},
            {"implementador", "src/main/java/A.java", "passa"},
            {"implementador", "pom.xml", "passa"},
            {"implementador", MUDANCA + "/tasks.md", "passa"},
            {"implementador", MUDANCA + "/duvidas.md", "passa"},
            {"implementador", MUDANCA + "/relatorios/nota.md", "passa"},
            {"implementador", MUDANCA + "/design.md", "nega"},
            {"implementador", MUDANCA + "/specs/item/spec.md", "nega"},
            {"implementador", MUDANCA + "/desvios.md", "nega"},
            {"implementador", MUDANCA + "/aprovacao.md", "nega"},
            {"implementador", MUDANCA + "/contrato/casos.json", "nega"},
            {"implementador", MUDANCA + "/contrato/ruido.json", "nega"},
            {"implementador", MUDANCA + "/ferramentas/Contrato.java", "nega"},
            {"implementador", "src/../" + MUDANCA + "/design.md", "nega"},
            {"implementador", "openspec/specs/item/spec.md", "nega"},
            {"implementador", ".auditoria-da-migracao/Contrato.java", "nega"},
            {"implementador", ".auditoria-da-migracao", "nega"},
            {"implementador", ".auditoria-da-migracao-velha/nota.md", "passa"},
            {"especificador", ".auditoria-da-migracao/Contrato.java", "nega"},
        };
        List<String> pedidos = new ArrayList<>();
        for (String[] c : casos) {
            String j = "{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolName\":\"create\",\"toolArgs\":{\"path\":\"" + c[1].replace("\\", "\\\\") + "\",\"file_text\":\"x\"}}";
            String s = pedir(p, c[0], j);
            certo("guarda: " + c[0] + " em " + c[1].replace(cwd, "(raiz)"), c[2].equals("nega") == s.contains("\"deny\""), s);
            pedidos.add(c[0] + "\u0000" + j);
        }
        // Tres caminhos que passavam: maiuscula trocada, comando a partir de uma subpasta e link simbolico.
        Files.createDirectories(p.resolve(MUDANCA));
        Files.createDirectories(p.resolve("src/main"));
        List<String[]> atalhos = new ArrayList<>(List.of(
                new String[] {"implementador", "", MUDANCA.replace("openspec", "OpenSpec") + "/design.md", "nega"},
                new String[] {"implementador", "", MUDANCA.replace("openspec", "OpenSpec") + "/tasks.md", "passa"},
                new String[] {"implementador", "", ".Auditoria-da-migracao/Contrato.java", "nega"},
                new String[] {"especificador", "", MUDANCA + "/Aprovacao.md", "nega"},
                new String[] {"implementador", "/src/main", "../../" + MUDANCA + "/design.md", "nega"},
                new String[] {"implementador", "/src/main", cwd + "/" + MUDANCA + "/design.md", "nega"},
                new String[] {"implementador", "/src/main", "java/A.java", "passa"},
                new String[] {"especificador", "/src/main", "java/A.java", "nega"},
                new String[] {"especificador", "/src/main", "../../" + MUDANCA + "/design.md", "passa"},
                new String[] {"implementador", "/" + MUDANCA, "design.md", "nega"}));
        try {
            Files.createSymbolicLink(p.resolve("atalho"), p.resolve(MUDANCA));
            Files.createSymbolicLink(p.resolve(MUDANCA).resolve("fora"), p.resolve("src"));
            atalhos.add(new String[] {"implementador", "", "atalho/design.md", "nega"});
            atalhos.add(new String[] {"implementador", "", "atalho/tasks.md", "passa"});
            atalhos.add(new String[] {"especificador", "", MUDANCA + "/fora/main/A.java", "nega"});
        } catch (IOException | UnsupportedOperationException e) {
            System.out.println("   guarda: sem link simbolico neste computador");
        }
        for (String[] c : atalhos) {
            String j = "{\"cwd\":\"" + (cwd + c[1]).replace("\\", "\\\\") + "\",\"toolArgs\":{\"path\":\"" + c[2].replace("\\", "\\\\") + "\"}}";
            String s = pedir(p, c[0], j);
            certo("guarda: " + c[0] + " na pasta (raiz)" + c[1] + ", em " + c[2].replace(cwd, "(raiz)"), c[3].equals("nega") == s.contains("\"deny\""), s);
            pedidos.add(c[0] + "\u0000" + j);
        }
        String patch = "*** Begin Patch\\n*** Update File: " + MUDANCA + "/design.md\\n@@\\n-a\\n+b\\n*** End Patch";
        certo("guarda: apply_patch em arquivo aprovado", pedir(p, "implementador", "{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolName\":\"apply_patch\",\"toolArgs\":\"" + patch + "\"}").contains("deny"), "passou");
        certo("guarda: argumentos como texto", pedir(p, "implementador", "{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolArgs\":\"{\\\"path\\\":\\\"" + MUDANCA + "/design.md\\\"}\"}").contains("deny"), "passou");
        certo("guarda: caminho com barra do Windows", pedir(p, "implementador", "{\"cwd\":\"C:\\\\\\\\r\",\"toolArgs\":{\"path\":\"openspec\\\\changes\\\\migrar-java25\\\\design.md\"}}").contains("deny"), "passou");
        certo("guarda: pedido que nao entende passa", pedir(p, "implementador", "isto nao e json").isBlank(), "negou");

        // A trava pequena, que o hook chama. Ela precisa responder igual a do Espec em todo pedido.
        pedidos.add("implementador\u0000{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolName\":\"apply_patch\",\"toolArgs\":\"" + patch + "\"}");
        pedidos.add("implementador\u0000{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolArgs\":\"{\\\"path\\\":\\\"" + MUDANCA + "/design.md\\\"}\"}");
        pedidos.add("implementador\u0000{\"cwd\":\"C:\\\\\\\\r\",\"toolArgs\":{\"path\":\"openspec\\\\changes\\\\migrar-java25\\\\design.md\"}}");
        pedidos.add("implementador\u0000isto nao e json");
        pedidos.add("especificador\u0000{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolArgs\":{\"path\":\"" + MUDANCA + "/contrato/variacao.json\"}");
        pedidos.add("especificador\u0000{\"cwd\":\"" + cwd.replace("\\", "\\\\") + "\",\"toolArgs\":{\"path\":\"" + MUDANCA + "/aprova\\u00e7ao.md\"}}");
        List<String> diferentes = new ArrayList<>();
        for (String pedido : pedidos) {
            String[] x = pedido.split("\u0000", 2);
            String espec = pedir(p, "Espec", x[0], x[1]);
            String guarda = pedir(p, "Guarda", x[0], x[1]);
            if (!espec.equals(guarda)) {
                diferentes.add(x[1] + "\n   Espec: " + espec + "   Guarda: " + guarda);
            }
        }
        certo("guarda: Guarda.java responde igual ao Espec em " + pedidos.size() + " pedidos", diferentes.isEmpty(), String.join("\n", diferentes));
        long tamanho = Files.size(SCRIPTS.resolve("Guarda.java"));
        certo("guarda: Guarda.java fica pequeno, para o hook compilar rapido (" + tamanho + " bytes)", tamanho < 16000, "passou de 16 KB");
        String um = pedidos.get(0).split("\u0000", 2)[1];
        long guardaMs = hook(p, um, SCRIPTS.resolve("Guarda.java").toAbsolutePath().toString(), "especificador");
        long especMs = hook(p, um, SCRIPTS.resolve("Espec.java").toAbsolutePath().toString(), "guarda", "especificador");
        System.out.println("   guarda: como o hook chama, java Guarda.java levou " + guardaMs + " ms; java Espec.java guarda, " + especMs + " ms.");
    }

    /** O tempo de uma chamada como o hook faz: java ARQUIVO.java, com o pedido na entrada. */
    static long hook(Path p, String pedido, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of("java"));
        c.addAll(List.of(args));
        long t0 = System.nanoTime();
        Process x = new ProcessBuilder(c).directory(p.toFile()).redirectErrorStream(true).start();
        x.getOutputStream().write(pedido.getBytes(StandardCharsets.UTF_8));
        x.getOutputStream().close();
        x.getInputStream().readAllBytes();
        x.waitFor();
        return (System.nanoTime() - t0) / 1_000_000;
    }

    static String pedir(Path p, String papel, String json) throws Exception {
        return pedir(p, "Espec", papel, json);
    }

    static String pedir(Path p, String ferramenta, String papel, String json) throws Exception {
        Process x = (ferramenta.equals("Guarda") ? processo(p, "Guarda", papel) : processo(p, "Espec", "guarda", papel)).start();
        x.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
        x.getOutputStream().close();
        String s = new String(x.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        x.waitFor();
        return s;
    }

    // ------------------------------------------------------------------ pacote

    static void pacote() throws Exception {
        for (String f : FERRAMENTAS) {
            String fonte = Files.readString(Path.of("fontes", f));
            StringBuilder sb = new StringBuilder();
            for (char c : fonte.replace("\r\n", "\n").toCharArray()) {
                sb.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            certo("pacote: skills/.../scripts/" + f + " e a copia de fontes/" + f, sb.toString().equals(Files.readString(SCRIPTS.resolve(f)).replace("\r\n", "\n")), "rode java testes/Copiar.java");
        }
        Set<String> skills = new TreeSet<>();
        try (Stream<Path> s = Files.list(Path.of("skills"))) {
            for (Path d : s.filter(Files::isDirectory).toList()) {
                String nome = d.getFileName().toString();
                skills.add(nome);
                Path md = d.resolve("SKILL.md");
                if (!Files.exists(md)) {
                    certo("pacote: " + nome + " tem SKILL.md", false, "faltou");
                    continue;
                }
                String t = Files.readString(md);
                certo("pacote: nome da skill " + nome, nome.equals(campo(t, "name")) && nome.length() <= 64, campo(t, "name"));
                String desc = campo(t, "description");
                certo("pacote: descricao da skill " + nome, desc != null && desc.length() > 60 && desc.length() <= 1024, desc);
                certo("pacote: tamanho da skill " + nome, t.lines().count() <= 220, t.lines().count() + " linhas");
                certo("pacote: o cabecalho da skill " + nome + " abre como YAML", yamlQueQuebra(t) == null, yamlQueQuebra(t));
                Matcher m = Pattern.compile("`((?:references|assets|scripts)/[\\w./-]+)`").matcher(t);
                while (m.find()) {
                    certo("pacote: " + nome + " aponta para " + m.group(1), Files.exists(d.resolve(m.group(1))), "nao existe");
                }
            }
        }
        Set<String> agentes = new TreeSet<>();
        try (Stream<Path> s = Files.list(Path.of("agents"))) {
            for (Path a : s.filter(x -> x.toString().endsWith(".agent.md")).toList()) {
                String nome = a.getFileName().toString().replace(".agent.md", "");
                String t = Files.readString(a);
                agentes.add(nome);
                certo("pacote: nome do agente " + nome, nome.equals(campo(t, "name")), campo(t, "name"));
                certo("pacote: descricao do agente " + nome, campo(t, "description") != null && campo(t, "description").length() <= 1024, campo(t, "description"));
                certo("pacote: tamanho do agente " + nome, t.length() < 30000, t.length() + " caracteres");
                certo("pacote: o cabecalho do agente " + nome + " abre como YAML", yamlQueQuebra(t) == null, yamlQueQuebra(t));
            }
        }
        // toda skill citada existe, e toda skill e citada por um agente ou por outra skill
        String tudo = "";
        try (Stream<Path> s = Stream.concat(Files.walk(Path.of("agents")), Files.walk(Path.of("skills")))) {
            for (Path f : s.filter(x -> x.toString().endsWith(".md")).toList()) {
                String t = Files.readString(f);
                tudo += t;
                certo("pacote: " + f + " sem travessao", !t.contains("\u2014") && !t.contains("\u2013"), "tem travessao");
                Matcher m = Pattern.compile("\\bkraken-[a-z0-9]+(?:-[a-z0-9]+)*\\b").matcher(t);
                while (m.find()) {
                    if (!skills.contains(m.group()) && !agentes.contains(m.group())) {
                        certo("pacote: " + f + " cita " + m.group(), false, "nao existe skill nem agente com esse nome");
                    }
                }
            }
        }
        // a tabela de diferencas e o inventario falam dos mesmos codigos
        String inv = Files.readString(Path.of("fontes/Inventario.java"));
        Set<String> noInventario = new TreeSet<>();
        Matcher m = Pattern.compile("(?m)^        ([A-H]\\d+)\\|[^|\\n]*\\|(?:igual|muda)\\|(?:igual|muda)(?:\\|.*)?$").matcher(inv);
        while (m.find()) {
            noInventario.add(m.group(1));
        }
        Set<String> naTabela = new TreeSet<>();
        try (Stream<Path> s = Files.walk(Path.of("skills/kraken-diferencas/references"))) {
            for (Path f : s.filter(x -> x.toString().endsWith(".md")).toList()) {
                Matcher c = Pattern.compile("(?m)^(?:\\| |#+ )([A-H]\\d+)\\b").matcher(Files.readString(f));
                while (c.find()) {
                    naTabela.add(c.group(1));
                }
            }
        }
        certo("pacote: os codigos do inventario e da tabela sao os mesmos", !noInventario.isEmpty() && noInventario.equals(naTabela), "so no inventario: " + menos(noInventario, naTabela) + "; so na tabela: " + menos(naTabela, noInventario));
        // a documentacao diz quantos pontos existem e quantos o inventario procura no codigo
        Set<String> procurados = new TreeSet<>();
        Matcher usado = Pattern.compile("\"([A-H]\\d{1,2})\"").matcher(inv);
        while (usado.find()) {
            procurados.add(usado.group(1));
        }
        procurados.retainAll(noInventario);
        String frase = "lista " + noInventario.size() + " pontos";
        String arquitetura = Files.readString(Path.of("docs/arquitetura.md"));
        certo("pacote: docs/arquitetura.md traz as duas contagens da tabela", arquitetura.contains(frase) && arquitetura.matches("(?s).*procura no c.digo os " + procurados.size() + " .*"), frase + " e procura " + procurados.size());
    }

    static Set<String> menos(Set<String> a, Set<String> b) {
        Set<String> r = new TreeSet<>(a);
        r.removeAll(b);
        return r;
    }

    /** A linha do cabecalho que o YAML do Copilot CLI recusa: texto sem aspas com ": " ou " #" dentro. A skill some da lista e o agente nem fica sabendo. */
    static String yamlQueQuebra(String t) {
        String cabeca = t.startsWith("---") ? t.substring(3, Math.max(3, t.indexOf("\n---", 3))) : "";
        return cabeca.lines().filter(l -> l.matches("[\\w-]+:[ \\t]+[^\"'\\[{|>\\s].*")).filter(l -> l.replaceFirst("^[\\w-]+:[ \\t]+", "").matches(".*(:\\s|\\s#|:$).*|[@`%*&!].*"))
                .findFirst().orElse(null);
    }

    static String campo(String t, String nome) {
        String cabeca = t.startsWith("---") ? t.substring(3, Math.max(3, t.indexOf("\n---", 3))) : "";
        Matcher m = Pattern.compile("(?m)^" + nome + ":[ \\t]*(.+)$").matcher(cabeca);
        return m.find() ? m.group(1).trim().replaceAll("^[\"']|[\"']$", "") : null;
    }
}
