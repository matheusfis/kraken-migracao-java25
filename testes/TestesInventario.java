import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Testa os sinais de injecao, EJB, banco, chamadas a outros sistemas e enderecos do servidor no Inventario.java,
 * e confere que as referencias da skill kraken-diferencas estao em dia. Cada sinal tem um caso que liga e um parecido que nao pode ligar.
 * Uso, na raiz deste repositorio: java testes/TestesInventario.java [grupo...], por exemplo classesDeLib
 */
public class TestesInventario {

    static final List<String> FALHAS = new ArrayList<>();
    static int certos;
    static Path raiz;

    record Saida(int codigo, String texto) { }

    public static void main(String[] args) throws Exception {
        raiz = Files.createTempDirectory("kraken-inventario");
        try {
            if (args.length > 0) {
                for (String g : args) {
                    TestesInventario.class.getDeclaredMethod(g).invoke(null);
                }
                return;
            }
            injecaoEEjb();
            semEjb();
            banco();
            servidor();
            saidas();
            clienteDoJaxRs();
            conversa();
            respostasEErros();
            semRespostasEErros();
            servletsEJava();
            servletsEJavaQuietos();
            base64();
            dataEmTexto();
            motorDeRotas();
            outraClasse();
            nomesDoJson();
            segundoServico();
            mesmoNome();
            constantesDeLib();
            classesDeLib();
            heranca();
            aplicacoes();
            tabela();
        } finally {
            try (Stream<Path> s = Files.walk(raiz)) {
                s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
            FALHAS.forEach(f -> System.out.println("FALHOU " + f));
            System.out.println(certos + " certos, " + FALHAS.size() + " falhas.");
        }
        System.exit(FALHAS.isEmpty() ? 0 : 1);
    }

    static void certo(String nome, boolean ok, Object detalhe) {
        if (ok) {
            certos++;
        } else {
            String d = String.valueOf(detalhe);
            FALHAS.add(nome + "\n    " + (d.length() > 900 ? d.substring(0, 900) + "..." : d));
        }
    }

    static Saida rodar(Path dir, String... comando) throws Exception {
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()));
        c.addAll(List.of(comando));
        ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        b.environment().remove("_JAVA_OPTIONS");
        Process p = b.start();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        p.getInputStream().transferTo(o);
        return new Saida(p.waitFor(), o.toString(StandardCharsets.UTF_8));
    }

    static void java(Path p, String classe, String corpo) throws IOException {
        Path f = p.resolve("src/main/java/ex/" + classe + ".java");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "package ex;\n" + corpo + "\n");
    }

    static void servidorXml(Path p, String dentro) throws IOException {
        Path f = p.resolve("src/main/liberty/config/server.xml");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "<server><webApplication location=\"x.war\" contextRoot=\"/app\"/>" + dentro + "</server>");
    }

    static Path projeto(String nome) throws IOException {
        Path p = Files.createDirectories(raiz.resolve(nome));
        java(p, "App", "@javax.ws.rs.ApplicationPath(\"/api\") public class App extends javax.ws.rs.core.Application { }");
        java(p, "PontoResource", "import javax.inject.Inject; import javax.ws.rs.*;\n@Path(\"/ponto\") public class PontoResource {\n"
                + "@Inject Calculadora calculadora; @Inject Limpa limpa; @Inject javax.enterprise.inject.Instance<Tardia> tardia; @Inject Regra regra;\n"
                + "@GET @Path(\"{id}\") public String um(@PathParam(\"id\") int id) { return \"\"; } }");
        servidorXml(p, "<featureManager><feature>jaxrs-2.0</feature></featureManager>");
        return p;
    }

    /** codigo -> tudo que o inventario diz daquele sinal. */
    static Map<String, String> sinais(Path p, String... mais) throws Exception {
        List<String> c = new ArrayList<>(List.of("-Dkraken.semAcento=true", Path.of("skills/kraken-especificacao/scripts/Inventario.java").toAbsolutePath().toString()));
        c.addAll(List.of(mais));
        Saida s = rodar(p, c.toArray(String[]::new));
        certo("o inventario termina bem em " + p.getFileName(), s.codigo() == 0, s.texto());
        String j = Files.readString(p.resolve("openspec/changes/migrar-java25/inventario.json"));
        Map<String, String> m = new TreeMap<>();
        Matcher x = Pattern.compile("\\{\\s*\"codigo\": \"(\\w+)\"(.*?)\\]\\s*\\}", Pattern.DOTALL).matcher(j);
        while (x.find()) {
            m.put(x.group(1), x.group(2));
        }
        m.put("json", j);
        m.put("tela", s.texto());
        return m;
    }

    static void liga(Map<String, String> s, String codigo, String lugar) {
        certo(codigo + " aponta " + lugar, s.getOrDefault(codigo, "").contains(lugar), codigo + " = " + s.get(codigo));
    }

    static void naoLiga(Map<String, String> s, String codigo, String lugar) {
        certo(codigo + " nao aponta " + lugar, !s.getOrDefault(codigo, "").contains(lugar), s.get(codigo));
    }

    static void respostasEErros() throws Exception {
        Path p = projeto("respostas");
        java(p, "Trocas", "import javax.ws.rs.*; import javax.ws.rs.core.*;\n@Path(\"/trocas\") @Consumes(\"application/json\") public class Trocas {\n"
                + "@GET @Path(\"/{id}\") public Dados numero(@PathParam(\"id\") int id, @QueryParam(\"q\") @DefaultValue(\"x\") String q) { throw new WebApplicationException(Response.status(422).entity(\"a\").build()); }\n"
                + "@GET @Path(\"/{nome}\") public Dados texto(@PathParam(\"nome\") String nome, @QueryParam(\"b\") Boolean b) { return null; }\n"
                + "@POST @Path(\"/texto\") @Produces(\"text/plain\") public String texto(String corpo) { return corpo; }\n"
                + "@POST @Path(\"/xml\") @Consumes(\"application/xml\") @Produces(\"application/xml\") public Dados xml(Dados d) { return d; }\n"
                + "@POST @Path(\"/form\") @Consumes(\"application/x-www-form-urlencoded\") @Produces(\"application/json\") public Dados form(@FormParam(\"t\") String t, @CookieParam(\"c\") int c) { return null; }\n"
                + "@GET @Path(\"/arquivo\") @Produces(\"text/csv\") public java.io.File arquivo() { return null; }\n"
                + "@GET @Path(\"/marca\") @Produces(\"application/json\") public Response marca() { return Response.ok().tag(\"v1\").cookie(new NewCookie(\"a\", \"b\")).build(); } }");
        java(p, "Dados", "import com.fasterxml.jackson.annotation.*;\npublic class Dados { @JsonProperty(\"cod\") private String codigo; private java.util.Locale idioma;\n"
                + "@javax.validation.constraints.NotNull private String nome; public String getCodigo() { return codigo; } @javax.xml.bind.annotation.XmlTransient public String getSenha() { return null; } }");
        java(p, "Geral", "@javax.ws.rs.ext.Provider public class Geral implements javax.ws.rs.ext.ExceptionMapper<Exception> { public javax.ws.rs.core.Response toResponse(Exception e) { return null; } }");
        java(p, "Negocio", "@javax.ws.rs.ext.Provider public class Negocio implements javax.ws.rs.ext.ExceptionMapper<IllegalStateException> { public javax.ws.rs.core.Response toResponse(IllegalStateException e) { return null; } }");
        java(p, "Token", "@javax.ws.rs.ext.Provider public class Token implements javax.ws.rs.container.ContainerRequestFilter { public void filter(javax.ws.rs.container.ContainerRequestContext c) { c.setProperty(\"t\", c.getHeaderString(\"X-Token\")); } }");
        java(p, "Antes", "@javax.ws.rs.ext.Provider @javax.ws.rs.container.PreMatching public class Antes implements javax.ws.rs.container.ContainerRequestFilter { public void filter(javax.ws.rs.container.ContainerRequestContext c) { } }");
        java(p, "Correlacao", "@javax.ws.rs.ext.Provider public class Correlacao implements javax.ws.rs.container.ContainerResponseFilter { public void filter(javax.ws.rs.container.ContainerRequestContext c, javax.ws.rs.container.ContainerResponseContext r) { } }");
        Map<String, String> s = sinais(p);

        liga(s, "A10", "Dados.java");
        liga(s, "A11", "Dados.java");
        liga(s, "A12", "(t)");
        liga(s, "D12", "(t)");
        liga(s, "D13", "Token.java:2");
        naoLiga(s, "D13", "Antes");
        liga(s, "A13", "(c)");
        liga(s, "D11", "(c)");
        liga(s, "A14", "Trocas.java:9");
        liga(s, "B7", "Dados.idioma");
        liga(s, "C11", "Trocas.java:6");
        liga(s, "C12", "Trocas.java:7");
        naoLiga(s, "C1", "Trocas.java:6");
        liga(s, "D9", "(q)");
        naoLiga(s, "D9", "(b)");
        liga(s, "D10", "(b)");
        liga(s, "E17", "Trocas.java:4");
        naoLiga(s, "E17", "Trocas.java:6");
        liga(s, "E19", "(Token)");
        naoLiga(s, "E19", "Antes");
        liga(s, "E20", "Trocas.java:4");
        liga(s, "E20", "Trocas.java:5");
        naoLiga(s, "E20", "Trocas.java:9");
        liga(s, "F21", "(Geral)");
        naoLiga(s, "F21", "Negocio");
        liga(s, "F22", "Trocas.java:4");
        liga(s, "F23", "(Geral)");
        liga(s, "F25", "(Geral)");
        liga(s, "F26", "Trocas.java:10");
        liga(s, "F27", "Trocas.java:10");
        liga(s, "F28", "Trocas.java:4");
        naoLiga(s, "F28", "Trocas.java:6");
        liga(s, "F32", "(Correlacao)");
    }

    /** O mesmo assunto, sem nada que mude: o JSON e do WAR, a validacao tem tratador proprio e so ha um caminho para cada chamada. */
    static void semRespostasEErros() throws Exception {
        Path p = projeto("respostas-quietas");
        java(p, "Json", "@javax.ws.rs.ext.Provider public class Json extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider { }");
        java(p, "Trocas", "import javax.ws.rs.*;\n@Path(\"/trocas\") @Produces(\"application/json\") public class Trocas {\n"
                + "@GET @Path(\"/{id}\") public Dados um(@PathParam(\"id\") int id) { long quando = new java.io.File(\"x\").lastModified(); return null; }\n"
                + "@GET @Path(\"/{id}/partes\") public Dados partes(@PathParam(\"id\") int id, @QueryParam(\"n\") @DefaultValue(\"1\") int n) { return null; }\n"
                + "@DELETE @Path(\"/{id}\") public void apaga(@PathParam(\"id\") int id) { } }");
        java(p, "Dados", "import com.fasterxml.jackson.annotation.*;\npublic class Dados { @JsonProperty(\"cod\") private String codigo; @javax.validation.constraints.NotNull private String nome; public String getCodigo() { return codigo; } }");
        java(p, "Geral", "public class Geral implements javax.ws.rs.ext.ExceptionMapper<Throwable> { public javax.ws.rs.core.Response toResponse(Throwable e) { return null; } }");
        java(p, "Validacao", "import javax.validation.*;\npublic class Validacao implements javax.ws.rs.ext.ExceptionMapper<ConstraintViolationException> { public javax.ws.rs.core.Response toResponse(ConstraintViolationException e) { return null; } }");
        Map<String, String> s = sinais(p);
        for (String c : List.of("A11", "A12", "A13", "A14", "B7", "C11", "C12", "D9", "D10", "D11", "D12", "D13", "E17", "E19", "E20", "F22", "F25", "F26", "F27", "F32")) {
            certo(c + " fica quieto quando nada muda", !s.containsKey(c), c + " = " + s.get(c));
        }
        naoLiga(s, "F28", "Trocas.java");
    }

    static void arquivo(Path p, String nome, byte[] conteudo) throws IOException {
        Path f = p.resolve(nome);
        Files.createDirectories(f.getParent());
        Files.write(f, conteudo);
    }

    /** Linha G24: quem abre base64, de qualquer biblioteca. Quem so escreve base64 fica quieto. */
    static void base64() throws Exception {
        Path p = projeto("base64");
        java(p, "Token", """
                import java.util.Base64; import com.google.common.io.BaseEncoding;
                public class Token { Base64.Decoder leitor; private org.apache.commons.codec.binary.Base64 codec;
                    byte[] a(String s) { return Base64.getDecoder().decode(s); }
                    byte[] b(String s) { return java.util.Base64.getUrlDecoder().decode(s); }
                    byte[] c(String s) throws Exception { return new sun.misc.BASE64Decoder().decodeBuffer(s); }
                    byte[] d(String s) { return javax.xml.bind.DatatypeConverter.parseBase64Binary(s); }
                    byte[] e(String s) { return org.apache.commons.codec.binary.Base64.decodeBase64(s); }
                    byte[] f(String s) { return codec.decode(s); }
                    byte[] g(String s) { return new org.apache.commons.codec.binary.Base64().decode(s); }
                    byte[] h(String s) { return BaseEncoding.base64().decode(s); }
                    byte[] i(String s) { return org.springframework.util.Base64Utils.decodeFromString(s); }
                    byte[] j(String s) { return Base64Coder.decodeLines(s); } }""");
        Map<String, String> s = sinais(p);
        for (int linha = 4; linha <= 13; linha++) {
            liga(s, "G24", "Token.java:" + linha);
        }
        Path q = projeto("base64-quieto");
        java(q, "Escreve", """
                import java.util.Base64;
                public class Escreve { String a(byte[] b) { return Base64.getEncoder().encodeToString(b); }
                    String b(byte[] b) { return org.apache.commons.codec.binary.Base64.encodeBase64String(b); }
                    Object c(String s) throws Exception { return java.net.URLDecoder.decode(s, "UTF-8"); }
                    Object d(String s) { return Integer.decode(s); } }""");
        certo("G24 fica quieto quando so escreve base64", !sinais(q).containsKey("G24"), String.valueOf(sinais(q).get("G24")));
    }

    /** Linhas E24 a E31, F40 a F46 e G14 a G23: filtro, servlet, web.xml, arquivo publico e chamadas do Java que mudam sem erro de compilacao. */
    static void servletsEJava() throws Exception {
        Path p = projeto("servlets");
        java(p, "Porteiro", """
                import java.io.*; import javax.servlet.*; import javax.servlet.http.*;
                @javax.servlet.annotation.WebFilter("/*") public class Porteiro implements Filter {
                    public void init(FilterConfig c) { } public void destroy() { }
                    public void doFilter(ServletRequest a, ServletResponse b, FilterChain c) throws IOException, ServletException {
                        HttpServletRequest pedido = (HttpServletRequest) a; HttpServletResponse saida = (HttpServletResponse) b;
                        if (pedido.getPathInfo().startsWith("/livre")) { c.doFilter(a, b); return; }
                        for (Cookie k : pedido.getCookies()) { k.getName(); }
                        String nome = pedido.getParameter("nome");
                        if (!pedido.isSecure()) { saida.sendRedirect("/entrar"); return; }
                        saida.sendError(401, "Token inválido");
                        saida.setContentType("text/plain");
                        saida.addCookie(new Cookie("a", "b"));
                        pedido.getSession().setAttribute("x", "y");
                        pedido.getServletContext().getRealPath("/");
                    } }""");
        java(p, "Limpador", """
                import javax.servlet.http.*;
                public class Limpador extends HttpServletRequestWrapper { public Limpador(HttpServletRequest r) { super(r); }
                    public String getParameter(String n) { return super.getParameter(n).trim(); } }""");
        java(p, "Relatorio", """
                import javax.servlet.http.*;
                @javax.servlet.annotation.WebServlet("/relatorio") public class Relatorio extends HttpServlet {
                    protected void doGet(HttpServletRequest q, HttpServletResponse r) throws java.io.IOException { r.getWriter().print("a"); } }""");
        java(p, "Pedidos", """
                import javax.ws.rs.*; import javax.ws.rs.core.*; import java.util.*;
                @Path("/pedidos") @Consumes("application/json") @Produces("application/json") public class Pedidos {
                    @POST public Pedido novo(Pedido p) { return p; }
                    @POST @Path("/lote") public List<Pedido> lote(List<Pedido> p) { return p; }
                    @PUT @Path("/{id}") @Consumes("application/x-www-form-urlencoded") public Pedido troca(@FormParam("n") String n) { return null; }
                    @GET @Path("/baixa") public void baixa(@Context javax.servlet.http.HttpServletResponse r) { } }""");
        java(p, "Baixas", """
                import javax.servlet.http.*; import javax.ws.rs.*; import javax.ws.rs.core.*;
                @Path("/baixas") public class Baixas {
                    @Context HttpServletRequest pedido;
                    @POST @Consumes("application/x-www-form-urlencoded") public String nova() { return pedido.getParameter("nome"); }
                    @GET public String ver() { return new HttpServletRequestWrapper(pedido) { }.getMethod(); } }""");
        java(p, "Pedido", "import java.util.*;\npublic class Pedido { private String nome; private List<Item> itens; private Prazo prazo; public String getNome() { return nome; } }");
        java(p, "Item", "public class Item { private java.math.BigDecimal valor; public java.math.BigDecimal getValor() { return valor; } }");
        java(p, "Prazo", "public class Prazo { private java.util.Date ate; public java.util.Date getAte() { return ate; } }");
        java(p, "Contas", """
                import java.text.*; import java.util.*; import java.util.regex.*; import java.math.*; import javax.xml.transform.*;
                public class Contas {
                    static final String PALAVRA = "\\\\bação\\\\b";
                    Map<BigDecimal, String> faixas = new HashMap<>();
                    String erro(String s) { try { return s.trim(); } catch (RuntimeException e) { return "falhou: " + e.getMessage(); } }
                    String troca(String s) { return s.replaceAll(PALAVRA, "x"); }
                    @javax.validation.constraints.Pattern(regexp = "^\\\\w+\\\\b.*") String campo;
                    String media(double a, double b) { return new DecimalFormat("0.00").format(a / b); }
                    Date le(String s) throws Exception { return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX").parse(s); }
                    Object quando(String s) { return java.time.Instant.parse(s); }
                    void busca(java.net.URL u) throws Exception { u.openConnection().getInputStream(); }
                    String tipo(String n) { return java.net.URLConnection.guessContentTypeFromName(n); }
                    void xml() throws Exception { Transformer t = TransformerFactory.newInstance().newTransformer(); t.setOutputProperty(OutputKeys.INDENT, "yes"); }
                    Object chaves(Properties q) { return new ArrayList<>(q.keySet()); }
                    String texto() { return ResourceBundle.getBundle("textos.avisos").getString("a"); } }""");
        arquivo(p, "src/main/resources/textos/avisos_pt_BR.properties", "a=ação\n".getBytes(StandardCharsets.UTF_8));
        arquivo(p, "src/main/resources/ValidationMessages.properties", "b=não\n".getBytes(StandardCharsets.UTF_8));
        arquivo(p, "src/main/resources/outros.properties", "c=não\n".getBytes(StandardCharsets.UTF_8));
        arquivo(p, "src/main/webapp/contrato/api.json", "{}".getBytes(StandardCharsets.UTF_8));
        arquivo(p, "src/main/webapp/painel.jsp", "<%= 1 %>".getBytes(StandardCharsets.UTF_8));
        arquivo(p, "src/main/webapp/WEB-INF/web.xml", ("<web-app><context-param><param-name>a</param-name><param-value>b</param-value></context-param>"
                + "<session-config><session-timeout>5</session-timeout></session-config><error-page><error-code>404</error-code><location>/erro.html</location></error-page></web-app>").getBytes(StandardCharsets.UTF_8));
        java(p, "Rastreio", """
                import javax.ws.rs.container.*; import javax.ws.rs.core.*;
                @javax.ws.rs.ext.Provider public class Rastreio implements ContainerRequestFilter, ContainerResponseFilter {
                    public void filter(ContainerRequestContext p) throws java.io.IOException {
                        p.getHeaders().putSingle("X-Rastreio", "1");
                        MultivaluedMap<String, String> todos = p.getHeaders(); String canal = p.getHeaderString("X-Canal");
                        todos.remove("X-Canal");
                        p.setEntityStream(new java.io.BufferedInputStream(p.getEntityStream())); }
                    public void filter(ContainerRequestContext p, ContainerResponseContext r) {
                        r.getHeaders().putSingle("X-Rastreio", "1");
                        r.getHeaders().putSingle("Content-Type", "application/json;charset=utf-8");
                        r.setEntity("a"); } }""");
        java(p, "Embrulho", """
                import javax.ws.rs.ext.*;
                @Provider public class Embrulho implements WriterInterceptor { public void aroundWriteTo(WriterInterceptorContext c) throws java.io.IOException {
                    c.setOutputStream(new java.util.zip.GZIPOutputStream(c.getOutputStream())); c.proceed(); } }""");
        Map<String, String> s = sinais(p);
        Map.ofEntries(Map.entry("E24", "Porteiro.java:7"), Map.entry("E26", "Porteiro.java:8"), Map.entry("E30", "Porteiro.java:9"), Map.entry("E31", "Porteiro.java:10"), Map.entry("F42", "Porteiro.java:10"),
                Map.entry("F40", "Porteiro.java:11"), Map.entry("F43", "Porteiro.java:12"), Map.entry("F44", "Porteiro.java:13"), Map.entry("F46", "Porteiro.java:14"), Map.entry("E28", "Porteiro.java:15"),
                Map.entry("E29", "(Relatorio)"), Map.entry("E27", "/contrato/api.json"), Map.entry("F41", "error-page"), Map.entry("F45", "Pedidos.java:7"), Map.entry("C20", "Pedidos.java:6"),
                Map.entry("C13", "Pedidos.java:4"), Map.entry("C21", "Pedidos.java:5"), Map.entry("G14", "Contas.java:6"), Map.entry("G15", "Contas.java:7"), Map.entry("G16", "Contas.java:9"),
                Map.entry("G17", "Contas.java:10"), Map.entry("G18", "Contas.java:12"), Map.entry("G19", "Contas.java:13"), Map.entry("G20", "Contas.java:14"), Map.entry("G23", "Contas.java:14"),
                Map.entry("G21", "Contas.java:15"), Map.entry("G22", "textos/avisos_pt_BR.properties")).forEach((c, l) -> liga(s, c, l));
        liga(s, "E30", "Limpador.java:4");
        for (int linha : List.of(5, 7, 8)) {
            liga(s, "E34", "Rastreio.java:" + linha);
        }
        naoLiga(s, "E34", "Rastreio.java:6");
        liga(s, "F47", "Rastreio.java:11");
        liga(s, "F47", "Rastreio.java:12");
        naoLiga(s, "F47", "Rastreio.java:10");
        liga(s, "F47", "Embrulho.java:4");
        liga(s, "E32", "Baixas.java:5");
        naoLiga(s, "E32", "Porteiro.java");
        naoLiga(s, "E32", "Limpador.java");
        liga(s, "E30", "Baixas.java:5");
        liga(s, "E33", "Limpador.java:3");
        liga(s, "E33", "Baixas.java:6");
        naoLiga(s, "E33", "Porteiro.java");
        liga(s, "F43", "Relatorio.java:4");
        liga(s, "F46", "session-config");
        liga(s, "E28", "context-param");
        liga(s, "G15", "Contas.java:8");
        liga(s, "G17", "Contas.java:11");
        liga(s, "G21", "Contas.java:5");
        liga(s, "G22", "ValidationMessages.properties");
        naoLiga(s, "G22", "outros.properties");
        naoLiga(s, "C20", "Pedidos.java:4");
        certo("a pagina JSP tem um aviso proprio", s.get("tela").contains("1 pagina(s) JSP (src/main/webapp/painel.jsp)"), s.get("tela"));
        certo("o aviso do arquivo publico cita a linha certa", s.get("tela").contains("(E27)") || s.get("json").contains("(E27)"), s.get("tela"));
    }

    /** Parecidos que nao mudam: excecao do projeto, texto que vai para o log, expressao sem borda de palavra, Accept escrito e arquivo em ISO-8859-1. */
    static void servletsEJavaQuietos() throws Exception {
        Path p = projeto("servlets-quietos");
        java(p, "Negocio", "public class Negocio extends RuntimeException { public Negocio(String m) { super(m); } }");
        java(p, "Pedidos", """
                import javax.ws.rs.*; import javax.ws.rs.core.*;
                @Path("/pedidos") @Consumes("application/json") @Produces("application/json") public class Pedidos {
                    @POST public Nome novo(Nome n) { return n; }
                    @PUT public Nome troca(Nome n) { return n; }
                    @POST @Path("/form") @Consumes("application/x-www-form-urlencoded") public Nome form(@FormParam("n") String n) { return null; } }""");
        java(p, "Nome", "public class Nome { private String nome; private java.util.List<String> partes; public String getNome() { return nome; } }");
        java(p, "Contas", """
                import java.util.*; import java.math.*; import java.text.*;
                public class Contas { org.slf4j.Logger log; HttpHeadersFalso cabecalhos;
                    static final String PASTA = "C:\\\\backup"; static final String BARRA = "a\\\\\\\\b";
                    Map<String, BigDecimal> faixas = new HashMap<>(); Map<BigDecimal, String> emOrdem = new TreeMap<>();
                    String erro(String s) { try { return s; } catch (Negocio e) { return e.getMessage(); } }
                    void registra(String s) { try { s.trim(); } catch (RuntimeException e) { log.error("falhou " + e.getMessage(), e); } }
                    String troca(String s) { return s.replaceAll("\\\\d+", "x").replaceAll(BARRA, "y") + PASTA; }
                    String valor(BigDecimal v) { return new DecimalFormat("0.00").format(v); }
                    void busca(java.net.HttpURLConnection c, java.net.URL u) throws Exception { c = (java.net.HttpURLConnection) u.openConnection(); c.setRequestProperty("Accept", "application/json"); }
                    Object chaves(Map<String, String> q) { return q.keySet(); }
                    String texto() { return ResourceBundle.getBundle("avisos").getString("a"); } }""");
        java(p, "HttpHeadersFalso", "public class HttpHeadersFalso { public String getParameter(String n) { return n; } public void sendError(int n) { } }");
        java(p, "Token", """
                import javax.ws.rs.container.*; import javax.ws.rs.core.*;
                @javax.ws.rs.ext.Provider public class Token implements ContainerRequestFilter, ContainerResponseFilter {
                    public void filter(ContainerRequestContext p) { p.setProperty("token", p.getHeaderString("X-Token")); if (p.getHeaders().getFirst("X-Token") == null) p.abortWith(Response.status(401).build()); }
                    public void filter(ContainerRequestContext p, ContainerResponseContext r) { r.getHeaders().add("X-Rastreio", String.valueOf(r.getStatus())); if (r.hasEntity()) { r.getEntity(); } } }""");
        arquivo(p, "src/main/resources/avisos.properties", "a=ação\n".getBytes(StandardCharsets.ISO_8859_1));
        arquivo(p, "src/main/resources/ValidationMessages.properties", "b=n\\u00e3o\n".getBytes(StandardCharsets.UTF_8));
        Map<String, String> s = sinais(p);
        for (String c : List.of("C13", "C20", "C21", "E24", "E26", "E27", "E28", "E29", "E30", "E31", "E32", "E33", "E34", "F40", "F41", "F42", "F43", "F44", "F45", "F46", "F47", "G14", "G15", "G16", "G17", "G18", "G19", "G20", "G21", "G22", "G23", "B9")) {
            certo(c + " fica quieto quando nada muda", !s.containsKey(c), c + " = " + s.get(c));
        }
        Path semPost = projeto("parametro-sem-post");
        java(semPost, "Buscas", """
                import javax.servlet.http.*; import javax.ws.rs.*; import javax.ws.rs.core.*;
                @Path("/buscas") public class Buscas { @GET public String ver(@Context HttpServletRequest pedido) { return pedido.getParameter("nome"); } }""");
        certo("E32 fica quieto quando nenhuma rota le corpo", !sinais(semPost).containsKey("E32"), "");
    }

    /** Linha B9: so aparece quando o JSON e do WAR, porque o do servidor ignora o Jackson do projeto. */
    static void dataEmTexto() throws Exception {
        for (boolean doWar : new boolean[] {true, false}) {
            Path p = projeto("data-em-texto-" + doWar);
            if (doWar) {
                java(p, "Json", "@javax.ws.rs.ext.Provider public class Json extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider { }");
            }
            java(p, "Config", """
                    import com.fasterxml.jackson.databind.*;
                    public class Config { ObjectMapper m = new ObjectMapper(); { m.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false); m.configure(SerializationFeature.INDENT_OUTPUT, true); } }""");
            java(p, "Prazo", """
                    import com.fasterxml.jackson.annotation.*;
                    public class Prazo { @JsonFormat(shape = JsonFormat.Shape.STRING) java.util.Date a;
                        @JsonFormat(pattern = "dd/MM/yyyy") java.util.Date b; }""");
            Map<String, String> s = sinais(p);
            if (doWar) {
                liga(s, "B9", "Config.java:3 (configure WRITE_DATES_AS_TIMESTAMPS)");
                liga(s, "B9", "Prazo.java:3");
                naoLiga(s, "B9", "Prazo.java:4");
                naoLiga(s, "B9", "INDENT_OUTPUT");
                liga(s, "B8", "INDENT_OUTPUT");
            } else {
                certo("B9 fica quieto com o JSON do servidor", !s.containsKey("B9"), s.get("B9"));
            }
        }
    }

    /** A camada e a tabela foram medidas com o jaxrs-2.0. Com outro motor, quem especifica precisa saber. */
    static void motorDeRotas() throws Exception {
        Path p = projeto("motor-antigo");
        servidorXml(p, "<featureManager><feature>jaxrs-1.1</feature></featureManager>");
        Map<String, String> s = sinais(p);
        certo("avisa que o servidor liga outro jaxrs", s.get("tela").contains("O server.xml liga jaxrs-1.1. As diferencas"), s.get("tela"));
        certo("o inventario diz o motor", s.get("json").contains("\"motorJaxrs\": \"jaxrs-1.1\""), s.get("json"));
        servidorXml(p, "<featureManager><feature>webProfile-7.0</feature></featureManager>");
        s = sinais(p);
        certo("webProfile-7.0 traz o jaxrs-2.0", !s.get("tela").contains("foram medidas") && s.get("json").contains("\"motorJaxrs\": \"jaxrs-2.0\""), s.get("tela"));
        String dep = "<project><packaging>war</packaging><dependencies><dependency><groupId>org.glassfish.jersey.containers</groupId><artifactId>jersey-container-servlet-core</artifactId><version>2.26</version>%s</dependency></dependencies></project>";
        Files.writeString(p.resolve("pom.xml"), dep.formatted("<scope>test</scope>"));
        certo("Jersey so de teste nao conta", !sinais(p).get("tela").contains("proprio motor"), "");
        Files.writeString(p.resolve("pom.xml"), dep.formatted(""));
        certo("avisa que o WAR traz o proprio motor", sinais(p).get("tela").contains("O WAR traz o proprio motor de JAX-RS (jersey-container-servlet-core)"), sinais(p).get("tela"));

        p = projeto("nome-do-campo");
        java(p, "Troca", "import javax.ws.rs.*;\n@Path(\"/troca\") public class Troca { @POST public Dado um(Dado d) { return d; } }");
        java(p, "Dado", "public class Dado { @com.fasterxml.jackson.annotation.JsonProperty(\"cod\") private String codigo; @javax.xml.bind.annotation.XmlElement(name = \"nm\") private String nome;\n"
                + "@com.fasterxml.jackson.annotation.JsonIgnore private String senha; }");
        String j = sinais(p).get("json");
        certo("com o JSON do servidor, vale o nome do Java e o do JAXB", j.contains("\"nome\": \"codigo\"") && j.contains("\"nome\": \"nm\"") && j.contains("\"nome\": \"senha\"") && !j.contains("\"nome\": \"cod\""), j);
        java(p, "Json", "@javax.ws.rs.ext.Provider public class Json extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider { }");
        j = sinais(p).get("json");
        certo("com o Jackson do WAR, vale o nome do Jackson", j.contains("\"nome\": \"cod\"") && j.contains("\"nome\": \"nome\"") && !j.contains("\"nome\": \"senha\""), j);
    }

    /** O pedaco do inventario.json que descreve uma rota. */
    static String rota(Map<String, String> s, String verbo, String caminho) {
        Matcher m = Pattern.compile("\\{\\s*\"id\": \"ROTA-\\d+\",\\s*\"verbo\": \"" + verbo + "\",\\s*\"caminho\": \"" + Pattern.quote(caminho) + "\".*?\"onde\": \"[^\"]*\"", Pattern.DOTALL).matcher(s.get("json"));
        return m.find() ? m.group() : "";
    }

    static void outraClasse() throws Exception {
        Path p = projeto("outra-classe");
        String usa = "import javax.ws.rs.*; import javax.ws.rs.core.*;\n";
        java(p, "Clientes", usa + "@Path(\"/clientes\") public class Clientes { @HeaderParam(\"X-Canal\") String canal;\n"
                + "@GET public String todos(@BeanParam Filtro filtro) { return \"\"; }\n"
                + "@Path(\"{cliente}/contas\") public Contas contas(@PathParam(\"cliente\") long cliente) { return new Contas(); }\n"
                + "@Path(\"{cliente}/notas\") public Class<Notas> notas() { return Notas.class; }\n"
                + "@Path(\"{cliente}/avisos\") public Avisos avisos() { return null; }\n"
                + "@Path(\"{cliente}/outro\") public Object outro() { return null; } }");
        java(p, "Contas", usa + "@Produces(\"text/plain\") public class Contas { @GET @Path(\"{conta}\") public String uma(@PathParam(\"conta\") @javax.validation.constraints.Min(1) int conta) { return \"\"; }\n"
                + "@Path(\"{conta}/lancamentos\") public Lancamentos lancamentos() { return new Lancamentos(); } }");
        java(p, "Lancamentos", usa + "public class Lancamentos { @POST public void lancar(Dado d) { } @Path(\"volta\") public Contas volta() { return null; } }");
        java(p, "Notas", usa + "public class Notas { @GET public String notas() { return \"\"; } }");
        java(p, "Avisos", "public interface Avisos { String nome(); }");
        java(p, "AvisosDoCliente", usa + "public class AvisosDoCliente implements Avisos { @DELETE public void limpar() { } public String nome() { return \"\"; } }");
        java(p, "Solta", usa + "public class Solta { @GET public String ninguem() { return \"\"; } }");
        java(p, "Base", usa + "public class Base { private int pagina; @QueryParam(\"pagina\") @DefaultValue(\"1\") public void setPagina(int p) { pagina = p; } }");
        java(p, "Filtro", usa + "public class Filtro extends Base { @QueryParam(\"nome\") @Documento private String nome; @BeanParam Ordem ordem; private String interno; public Filtro(@CookieParam(\"visao\") String visao) { } }");
        java(p, "Ordem", usa + "public class Ordem { @QueryParam(\"ordem\") public Sentido ordem; public enum Sentido { ASC, DESC } }");
        java(p, "Documento", "@javax.validation.Constraint(validatedBy = {}) public @interface Documento { }");
        java(p, "Dado", "public class Dado { private String nome; public String getNome() { return nome; } }");
        java(p, "DoJar", usa + "@Path(\"/jar\") public class DoJar { @GET public String um(@BeanParam com.lib.FiltroDaLib f) { return \"\"; } }");
        Map<String, String> s = sinais(p);
        String tela = s.get("tela");
        String conta = rota(s, "GET", "/app/api/clientes/{cliente}/contas/{conta}");
        certo("rota aberta por outra classe entra com o caminho inteiro", conta.contains("\"classe\": \"Contas (aberta por Clientes.contas)\""), s.get("json"));
        certo("os parametros de quem abriu a rota vem antes dos dela", conta.indexOf("\"X-Canal\"") > 0 && conta.indexOf("\"X-Canal\"") < conta.indexOf("\"nome\": \"cliente\"")
                && conta.indexOf("\"nome\": \"cliente\"") < conta.indexOf("\"nome\": \"conta\""), conta);
        certo("o tipo de resposta e o da classe que atende", conta.contains("\"produz\": \"text/plain\""), conta);
        certo("a regra do parametro aparece", conta.contains("\"regras\": \"@Min\""), conta);
        liga(s, "F11", "Contas.java:3 (conta)");
        certo("abre a segunda classe em cadeia", rota(s, "POST", "/app/api/clientes/{cliente}/contas/{conta}/lancamentos").contains("Lancamentos (aberta por Contas.lancamentos)"), s.get("json"));
        certo("abre quando o metodo devolve Class", !rota(s, "GET", "/app/api/clientes/{cliente}/notas").isEmpty(), s.get("json"));
        certo("abre a unica classe daqui que implementa a interface devolvida", rota(s, "DELETE", "/app/api/clientes/{cliente}/avisos").contains("AvisosDoCliente"), s.get("json"));
        certo("a classe que volta para si mesma vira aviso", tela.contains("O metodo Lancamentos.volta entrega a chamada a outra classe"), tela);
        certo("quem devolve Object vira aviso", tela.contains("O metodo Clientes.outro entrega a chamada a outra classe (Object)"), tela);
        certo("a classe que ninguem abre vira aviso", tela.contains("A classe Solta tem metodo HTTP, nao tem @Path"), tela);
        certo("a classe aberta por outra nao vira aviso", !tela.contains("A classe Contas") && !tela.contains("A classe AvisosDoCliente"), tela);
        String todos = rota(s, "GET", "/app/api/clientes");
        certo("o @BeanParam vira os parametros dele: setter herdado, construtor, campo e outro @BeanParam", todos.contains("\"nome\": \"pagina\"") && todos.contains("\"padrao\": \"1\"")
                && todos.contains("\"nome\": \"visao\"") && todos.contains("\"nome\": \"ordem\"") && todos.contains("\"DESC\"") && !todos.contains("BeanParam") && !todos.contains("interno"), todos);
        certo("a regra criada pelo servico conta como regra", todos.contains("\"regras\": \"@Documento\""), todos);
        certo("diz de que classe veio cada parametro", todos.contains("\"grupo\": \"Filtro\"") && todos.contains("\"grupo\": \"Ordem\""), todos);
        liga(s, "D4", "(ordem)");
        certo("@BeanParam que vem de um jar vira aviso", tela.contains("Nao achei os parametros que o @BeanParam com.lib.FiltroDaLib junta"), tela);

        Path extra = p.resolve("openspec/changes/migrar-java25/rotas-extra.json");
        Files.writeString(extra, "[{\"verbo\": \"get\", \"caminho\": \"/app/saude\", \"onde\": \"web.xml:3\", \"motivo\": \"servlet\"},\n {\"verbo\": \"GET\", \"caminho\": \"/app/versao\"}]");
        Saida r = rodar(p, "-Dkraken.semAcento=true", Path.of("skills/kraken-especificacao/scripts/Inventario.java").toAbsolutePath().toString());
        certo("rota extra incompleta diz o que falta e mostra o formato", r.codigo() == 2 && r.texto().contains("esta sem onde, motivo: \"verbo\": \"GET\", \"caminho\": \"/app/versao\"")
                && r.texto().contains("\"motivo\": \"servlet\"}") && !r.texto().contains("Exception"), r.texto());
        Files.writeString(extra, "[{\"verbo\": \"get\", \"caminho\": \"/app/saude\", \"onde\": \"web.xml:3\", \"motivo\": \"servlet\"}]");
        certo("rota extra completa entra", !rota(sinais(p), "GET", "/app/saude").isEmpty(), "");
    }

    static void nomesDoJson() throws Exception {
        for (String[] c : new String[][] {{"PropertyNamingStrategy.SNAKE_CASE", "numero_ddd"}, {"PropertyNamingStrategy.CAMEL_CASE_TO_LOWER_CASE_WITH_UNDERSCORES", "numero_ddd"},
            {"PropertyNamingStrategies.KEBAB_CASE", "numero-ddd"}, {"new PropertyNamingStrategy.UpperCamelCaseStrategy()", "NumeroDDD"}, {"PropertyNamingStrategy.LOWER_CASE", "numeroddd"},
            {"PropertyNamingStrategies.UPPER_SNAKE_CASE", "NUMERO_DDD"}, {"new MinhaRegra()", "numeroDDD"}}) {
            Path p = projeto("nomes-" + c[1] + c[0].length());
            java(p, "Troca", "import javax.ws.rs.*;\n@Path(\"/troca\") public class Troca { @POST public void um(Dado d) { } @PUT public void dois(Outro o) { } }");
            java(p, "Dado", "import com.fasterxml.jackson.annotation.*;\npublic class Dado { private int numeroDDD; @JsonProperty(\"Fixo\") private String nomeFixo;\n"
                    + "@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = \"dd/MM/yyyy\") private java.util.Date vencimento; }");
            java(p, "Outro", "@com.fasterxml.jackson.databind.annotation.JsonNaming(PropertyNamingStrategy.KebabCaseStrategy.class) public class Outro { private int duasPalavras; }");
            java(p, "Json", "@javax.ws.rs.ext.Provider public class Json extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider {\npublic Json() { ObjectMapper m = new ObjectMapper();\n"
                    + "m.setPropertyNamingStrategy(" + c[0] + ");\nm.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);\nm.setDateFormat(null); } }");
            Map<String, String> s = sinais(p);
            String um = rota(s, "POST", "/app/api/troca");
            certo("nome do campo com " + c[0], um.contains("\"nome\": \"" + c[1] + "\"") && um.contains("\"nome\": \"Fixo\""), um);
            certo("o formato da data vai junto das regras", um.contains("@JsonFormat(dd/MM/yyyy)"), um);
            certo("@JsonNaming da classe ganha do ObjectMapper", rota(s, "PUT", "/app/api/troca").contains("\"nome\": \"duas-palavras\""), s.get("json"));
        }
    }

    static void injecaoEEjb() throws Exception {
        Path p = projeto("ejb");
        java(p, "Calculadora", "public class Calculadora { private int soma; private final int base = 1; public void mais(int x) { soma += x; } }");
        java(p, "Limpa", "public class Limpa { @javax.inject.Inject Calculadora c; public int soma(int a) { int soma = a; soma += 1; return soma; } }");
        java(p, "Tardia", "@javax.enterprise.context.Dependent public class Tardia { private String nome; public void nome(String n) { this.nome = n; } }");
        java(p, "Regra", "public interface Regra { }");
        java(p, "RegraUm", "public class RegraUm implements Regra { java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(\"dd/MM/yyyy\"); }");
        java(p, "Unica", "@javax.enterprise.context.ApplicationScoped public class Unica { private int n; public void x() { n++; }\n@javax.annotation.PostConstruct void abre() { } }");
        java(p, "Solta", "public class Solta { private int n; public void x() { n++; } }");
        java(p, "Conta", "import javax.ejb.Stateless; import javax.sql.DataSource;\n@Stateless public class Conta extends Base { private int n; @javax.annotation.Resource(lookup = \"jdbc/x\") DataSource ds;\n"
                + "@javax.annotation.Resource javax.ejb.SessionContext contexto;\npublic void grava() throws Exception { n++; try (java.sql.Connection c = ds.getConnection()) { } } }");
        java(p, "Base", "public class Base { public void herdado() { } }");
        java(p, "Manual", "import javax.ejb.*;\n@Stateless @TransactionManagement(TransactionManagementType.BEAN) public class Manual { public void x() { } }");
        java(p, "Fila", "import javax.ejb.Singleton;\n@Singleton public class Fila { private int ultimo; public int proximo() { return ++ultimo; }\n@javax.annotation.PostConstruct void le() { } }");
        java(p, "Ligada", "import javax.ejb.*;\n@Singleton @Startup public class Ligada {\n@javax.annotation.PostConstruct void le() { } }");
        java(p, "Outra", "import javax.inject.Singleton;\n@Singleton public class Outra { private int n; public void x() { n++; } }");
        java(p, "RegraException", "public class RegraException extends RuntimeException { }");
        java(p, "AvisadaException", "@javax.ejb.ApplicationException public class AvisadaException extends RuntimeException { }");
        java(p, "VerificadaException", "public class VerificadaException extends Exception { }");
        java(p, "RegraMapper", "import javax.ws.rs.ext.*;\n@Provider public class RegraMapper implements ExceptionMapper<RegraException> { public javax.ws.rs.core.Response toResponse(RegraException e) { return null; } }");
        java(p, "Chama", "public class Chama { void x() { try { } catch (AvisadaException | IllegalStateException e) { } try { } catch (VerificadaException e) { } } }");
        Map<String, String> s = sinais(p);

        liga(s, "H1", "Calculadora.soma");
        liga(s, "H1", "Tardia.nome");
        liga(s, "H1", "RegraUm.f");
        naoLiga(s, "H1", "Limpa");
        naoLiga(s, "H1", "Unica");
        naoLiga(s, "H1", "Solta");
        naoLiga(s, "H1", "Calculadora.base");
        liga(s, "H2", "Conta.n");
        naoLiga(s, "H2", "Fila");
        naoLiga(s, "A1", "Conta");
        liga(s, "H3", "Fila.ultimo");
        naoLiga(s, "H3", "Outra");
        liga(s, "H4", "(Conta)");
        liga(s, "H4", "(Fila)");
        naoLiga(s, "H4", "Manual");
        liga(s, "H5", "Base, base de Conta");
        liga(s, "H6", "Conta.java");
        liga(s, "H7", "RegraMapper.java");
        naoLiga(s, "H7", "Avisada");
        naoLiga(s, "H7", "Verificada");
        liga(s, "H11", "Conta.ds");
        naoLiga(s, "H11", "Conta.contexto");
        liga(s, "H12", "(Unica)");
        liga(s, "H12", "(Fila)");
        naoLiga(s, "H12", "Ligada");
        liga(s, "D8", "ROTA-001");
        certo("sinal com ajuste traz a decisao e quem resolve", s.get("H3").contains("\"decisao\": \"D05\"") && s.get("H3").contains("ReentrantLock"), s.get("H3"));
        certo("sinal que ninguem resolve sozinho sai com ajuste vazio", s.get("H1").contains("\"ajuste\": \"\""), s.get("H1"));
        String md = Files.readString(p.resolve("openspec/changes/migrar-java25/inventario.md"));
        certo("o relatorio marca o que precisa ser olhado", Pattern.compile("\\| H1 \\|[^\\n]*\\*\\*olhar\\*\\*").matcher(md).find(), md);
    }

    static void semEjb() throws Exception {
        Path p = projeto("sem-ejb");
        java(p, "Calculadora", "@javax.enterprise.context.RequestScoped public class Calculadora { private int soma; public void mais(int x) { soma += x; } }");
        java(p, "RegraException", "public class RegraException extends RuntimeException { }");
        java(p, "Chama", "public class Chama { void x() { try { } catch (RegraException e) { } } }");
        java(p, "Servico", "@javax.transaction.Transactional public class Servico { public void x() { } }");
        Map<String, String> s = sinais(p);
        for (String c : List.of("H1", "H2", "H3", "H4", "H5", "H6", "H7", "H9", "H10", "H11", "H12", "E16")) {
            certo("servico simples nao aciona " + c, !s.containsKey(c), s.get(c));
        }
        liga(s, "A1", "Calculadora.soma");
    }

    static void banco() throws Exception {
        Path p = projeto("banco");
        servidorXml(p, "<featureManager><feature>jaxrs-2.0</feature></featureManager>"
                + "<dataSource jndiName=\"jdbc/pedidos\"><connectionManager maxPoolSize=\"30\"/><properties.db2.jcc databaseName=\"X\" serverName=\"maquina\" password=\"segredo123\" user=\"usuario9\"/></dataSource>"
                + "<dataSource id=\"b\" jndiName=\"jdbc/ora\" connectionManagerRef=\"cm\"><properties.oracle URL=\"jdbc:oracle:thin:@maquina\"/></dataSource><connectionManager id=\"cm\" connectionTimeout=\"5s\"/>"
                + "<dataSource jndiName=\"jdbc/fixo\" isolationLevel=\"TRANSACTION_READ_COMMITTED\"><properties.oracle/></dataSource>"
                + "<jndiEntry jndiName=\"config/taxa\" value=\"1.99\"/>");
        Map<String, String> s = sinais(p);
        liga(s, "H10", "jdbc/pedidos, maxPoolSize 30");
        liga(s, "H10", "jdbc/ora, sem maxPoolSize: vale 50");
        liga(s, "H9", "jdbc/pedidos, sem isolationLevel; banco db2.jcc");
        naoLiga(s, "H9", "jdbc/ora");
        liga(s, "H9", "jdbc/fixo, isolationLevel TRANSACTION_READ_COMMITTED");
        liga(s, "H11", "jndiEntry");
        String j = s.get("json");
        certo("o inventario nao copia senha, usuario nem endereco do banco", !j.contains("segredo123") && !j.contains("usuario9") && !j.contains("maquina"), j);
        certo("o inventario guarda o tempo limite do pool", j.contains("\"connectionTimeout\": \"5s\""), j);
    }

    static void servidor() throws Exception {
        Path p = projeto("servidor");
        servidorXml(p, "<featureManager><feature>jaxrs-2.0</feature><feature>mpHealth-1.0</feature><feature>mpOpenAPI-1.0</feature><feature>adminCenter-1.0</feature></featureManager>");
        Map<String, String> s = sinais(p);
        String j = s.get("json").replaceAll("\\s+", " ");
        certo("a feature mpHealth-1.0 vira a rota /health", j.contains("\"caminho\": \"/health\", \"classe\": null, \"metodo\": null, \"origem\": \"servidor\""), j);
        certo("a 1.0 nao tem /health/live", !j.contains("/health/live"), j);
        certo("a feature mpOpenAPI vira a rota /openapi", j.contains("\"caminho\": \"/openapi\""), j);
        liga(s, "E16", "/health, src/main/liberty/config/server.xml (feature mpHealth-1.0)");
        certo("feature de administracao vira aviso", s.get("tela").contains("A feature adminCenter-1.0 publica enderecos"), s.get("tela"));
        servidorXml(p, "<featureManager><feature>microProfile-4.1</feature></featureManager>");
        j = sinais(p).get("json");
        for (String c : List.of("/health\"", "/health/live\"", "/health/ready\"", "/health/started\"", "/metrics\"", "/openapi\"")) {
            certo("microProfile-4.1 publica " + c, j.contains("\"caminho\": \"" + c), j);
        }
    }

    static void clienteDoJaxRs() throws Exception {
        Path p = projeto("cliente");
        java(p, "Cidades", """
                import javax.ws.rs.client.*; import javax.ws.rs.core.*; import java.util.*;
                public class Cidades {
                    private final Client cliente = ClientBuilder.newClient();
                    private final WebTarget alvo = cliente.target("http://x").path("cidades");
                    Cidade uma(String cep) {
                        return alvo.path(cep)
                                .request("application/json")
                                .get(Cidade.class);
                    }
                    int status(String nome) {
                        Response r = alvo.queryParam("nome", nome).request().post(Entity.json(nome));
                        return r.readEntity(Cidade.class).n;
                    }
                    Object guarda(Map<String, Object> m) { return m.get("x"); }
                }""");
        java(p, "Antiga", "public class Antiga { void x() throws Exception { new java.net.URL(\"http://x\").openConnection(); } }");
        Map<String, String> s = sinais(p);
        Map.of("H15", "Cidades:7 Cidades:12", "H16", "Cidades:4", "H17", "Cidades:7 Cidades:12", "H18", "Cidades:7 Cidades:12 Cidades:13", "H19", "Antiga:2 Cidades:4").forEach((c, onde) -> {
            String achados = Pattern.compile("(\\w+)\\.java(:\\d+)").matcher(s.getOrDefault(c, "")).results().map(r -> r.group(1) + r.group(2)).collect(Collectors.joining(" "));
            certo(c + " aponta cada chamada a outro sistema", onde.equals(achados), achados);
        });
        Path quieto = projeto("sem-cliente");
        java(quieto, "Rota", """
                import javax.ws.rs.*; import javax.ws.rs.core.*; import java.util.*;
                @Path("/a") public class Rota { @GET public Response ver(@Context UriInfo u, @QueryParam("a") String a) { new HashMap<String, String>().get(a); return Response.created(u.getAbsolutePathBuilder().path(a).build()).build(); } }""");
        Map<String, String> q = sinais(quieto);
        for (String c : List.of("H15", "H16", "H17", "H18", "H19")) {
            certo(c + " fica quieto em rota que nao chama ninguem", !q.containsKey(c), q.get(c));
        }
    }

    static void saidas() throws Exception {
        Path p = projeto("saidas");
        java(p, "ClienteCredito", "public class ClienteCredito { void x() throws Exception { new java.net.URL(\"http://x\").openConnection(); new java.net.URL(\"http://y\").openConnection(); } }");
        java(p, "Avisos", "import javax.ws.rs.client.*;\npublic class Avisos { Client c = ClientBuilder.newClient(); }");
        java(p, "Correio", "public class Correio { org.springframework.web.client.RestTemplate r = new org.springframework.web.client.RestTemplate(); }");
        java(p, "Quieta", "public class Quieta { void x() { new StringBuilder().append(1); } }");
        String j = sinais(p).get("json").replaceAll("\\s+", " ");
        certo("a chamada HTTP vira um sistema com o nome da classe", j.contains("{ \"nome\": \"cliente-credito\", \"onde\": \"src/main/java/ex/ClienteCredito.java:2 (openConnection)\" }"), j);
        certo("duas chamadas da mesma classe sao um sistema so", j.split("cliente-credito").length == 2, j);
        certo("cliente JAX-RS e RestTemplate entram", j.contains("\"nome\": \"avisos\"") && j.contains("\"nome\": \"correio\""), j);
        certo("classe que nao chama ninguem fica de fora", !j.contains("quieta"), j);
    }

    /** O que o codigo le do pedido e escreve na resposta. O que e de outra conversa, a do servico com outro sistema, fica de fora. */
    static void conversa() throws Exception {
        Path p = projeto("conversa");
        java(p, "Cors", "import javax.ws.rs.container.*;\n@javax.ws.rs.ext.Provider public class Cors implements ContainerResponseFilter {\n"
                + "public void filter(ContainerRequestContext req, ContainerResponseContext resp) {\n"
                + "if (req.getHeaderString(\"Origin\") != null) {\nresp.getHeaders().putSingle(\"Access-Control-Allow-Origin\", \"*\");\nresp.getHeaders().add(Nomes.TOTAL, 1); } } }");
        java(p, "Nomes", "public class Nomes { static final String TOTAL = \"X-Total\"; static final int REPETIDO = 409; }");
        java(p, "ItemResource", "import javax.ws.rs.*; import javax.ws.rs.core.*; import javax.servlet.http.*;\n@Path(\"/itens\") public class ItemResource {\n@Context HttpHeaders cab; @Context HttpServletRequest pedido; @Context UriInfo uri;\n"
                + "@GET public Response lista() {\nResponse.ResponseBuilder r = Response.ok(\"\");\nr.header(HttpHeaders.CONTENT_LANGUAGE, \"pt\").links((Link[]) null);\nString a = cab.getRequestHeaders().getFirst(\"X-Canal\");\nString b = pedido.getHeader(\"X-Loja\");\n"
                + "String c = pedido.getParameter(\"filtro\");\nString d = uri.getQueryParameters().getFirst(\"ordem\");\nreturn r.build(); }\n"
                + "@POST public Response cria() {\nif (true) return Response.status(Nomes.REPETIDO).build();\nif (true) return Response.status(Response.Status.GONE).build();\nif (true) throw new WebApplicationException(\"caiu\", 423);\n"
                + "if (true) throw new NotFoundException();\nreturn Response.created(null).build(); } }");
        java(p, "Falha", "public enum Falha {\nSEM_LIMITE(422, \"Sem limite\"), FORA(javax.ws.rs.core.Response.Status.SERVICE_UNAVAILABLE, \"Fora\");\nfinal int statusHttp;\nFalha(Object s, String t) { statusHttp = 0; } }");
        java(p, "Tamanho", "public enum Tamanho {\nGRANDE(414), PEQUENO(416);\nfinal int largura;\nTamanho(int l) { largura = l; } }");
        java(p, "Erros", "import java.util.Locale;\npublic class Erros { @javax.ws.rs.core.Context javax.ws.rs.core.HttpHeaders h; Locale l() { return h.getAcceptableLanguages().get(0); } }");
        java(p, "Marca", "import javax.ws.rs.core.*;\npublic class Marca {\nEntityTag marca;\nObject x(Request q) { return q.evaluatePreconditions(marca); } }");
        java(p, "ClienteCep", "import javax.ws.rs.client.*;\npublic class ClienteCep { Invocation.Builder b; java.net.HttpURLConnection c; java.util.Map<String, String> mapa;\n"
                + "void x() throws Exception { b.header(\"X-Chave\", \"1\"); c.setRequestProperty(\"X-Outra\", \"1\"); c.getHeaderField(\"X-Volta\"); mapa.put(\"X-Mapa\", \"1\"); mapa.get(\"X-Pega\"); new IllegalStateException(\"418\"); int n = 425; } }");
        Path res = Files.createDirectories(p.resolve("src/main/resources"));
        Files.writeString(res.resolve("mensagens.properties"), "a=b\n");
        Files.writeString(res.resolve("mensagens_en.properties"), "a=c\n");
        Files.writeString(res.resolve("mensagens_pt_BR.properties"), "a=d\n");
        String j = sinais(p).get("json");
        Map<String, String> m = new TreeMap<>();
        Matcher x = Pattern.compile("\"tipo\": \"(\\w+)\",\\s*\"nome\": \"([^\"]+)\",\\s*\"onde\": \\[\\s*\"([^\"]+)\"").matcher(j);
        while (x.find()) {
            m.put(x.group(1) + " " + x.group(2), x.group(3).replaceAll(".*/", ""));
        }
        Map<String, String> quer = new TreeMap<>();
        for (String s : ("status 422=Falha.java:3,status 503=Falha.java:3,le Origin=Cors.java:5,escreve Access-Control-Allow-Origin=Cors.java:6,escreve X-Total=Cors.java:7,escreve Content-Language=ItemResource.java:7,escreve Link=ItemResource.java:7,le X-Canal=ItemResource.java:8,"
                + "le X-Loja=ItemResource.java:9,parametro filtro=ItemResource.java:10,parametro ordem=ItemResource.java:11,status 409=ItemResource.java:14,status 410=ItemResource.java:15,status 423=ItemResource.java:16,"
                + "status 404=ItemResource.java:17,status 201=ItemResource.java:18,escreve Location=ItemResource.java:18,le Accept-Language=Erros.java:3,le If-Match=Marca.java:5,le If-None-Match=Marca.java:5,idioma en=mensagens_en.properties,idioma pt=mensagens_pt_BR.properties").split(",")) {
            quer.put(s.split("=")[0], s.split("=")[1]);
        }
        certo("conversa: tudo o que o codigo le e escreve, e nada da chamada a outro sistema", m.equals(quer), "saiu " + m + "\nquer " + quer);
        String t = Files.readString(p.resolve("openspec/changes/migrar-java25/inventario.md"));
        certo("conversa: a tabela no inventario.md", t.contains("| Escreve o cabeçalho | Access-Control-Allow-Origin | src/main/java/ex/Cors.java:6 |") && t.contains("| Responde o status | 409 |"), t);
        for (String[] c : new String[][] {{"new java.util.Date()", "If-Modified-Since, If-Unmodified-Since"}, {"", "If-Match, If-None-Match"}, {"quando(), marca()", "If-Match, If-Modified-Since, If-None-Match, If-Unmodified-Since"},
                {"deOutraClasse", "If-Match, If-Modified-Since, If-None-Match, If-Unmodified-Since"}}) {
            p = projeto("conversa-condicao");
            java(p, "Marca", "import javax.ws.rs.core.*;\npublic class Marca { java.util.Date quando() { return null; } EntityTag marca() { return null; }\nObject x(Request q) { return q.evaluatePreconditions(" + c[0] + "); } }");
            TreeSet<String> le = new TreeSet<>();
            x = Pattern.compile("\"tipo\": \"le\",\\s*\"nome\": \"([^\"]+)\"").matcher(sinais(p).get("json"));
            while (x.find()) {
                le.add(x.group(1));
            }
            certo("conversa: a condicao do pedido com (" + c[0] + ")", String.join(", ", le).equals(c[1]), le);
        }
        p = projeto("conversa-formato");
        java(p, "Erros", "public class Erros { @javax.ws.rs.core.Context javax.ws.rs.core.HttpHeaders h; Object l() { return h.getAcceptableMediaTypes().get(0); } }");
        liga(sinais(p), "D15", "Erros.java:2");
        java(p, "Marca", "import javax.ws.rs.core.*;\npublic class Marca { Object x(Request q, EntityTag e) { return q.evaluatePreconditions(e); } }");
        liga(sinais(p), "F39", "Marca.java:3");
        naoLiga(sinais(p), "F26", "Marca");
        p = projeto("conversa-cors-do-servidor");
        servidorXml(p, "<cors domain=\"/app\" allowedOrigins=\"*\"/>");
        Files.writeString(Files.createDirectories(p.resolve("src/main/resources")).resolve("textos_en.properties"), "a=c\n");
        j = sinais(p).get("json").replaceAll("\\s+", " ");
        certo("conversa: o cors do server.xml conta, e o idioma so conta quando o codigo olha o idioma", j.contains("\"nome\": \"Access-Control-Allow-Origin\"") && j.contains("\"nome\": \"Origin\"") && !j.contains("\"tipo\": \"idioma\""), j);
    }

    static void segundoServico() throws Exception {
        Path p = projeto("segundo");
        String jpa = "<featureManager><feature>jaxrs-2.0</feature><feature>jpa-2.1</feature></featureManager>";
        servidorXml(p, jpa);
        java(p, "ItemResource", "import javax.ws.rs.*;\nimport javax.ws.rs.core.*;\n@Path(\"itens\")\npublic class ItemResource {\n@Context UriInfo uri;\n"
                + "@POST @Consumes(\"application/json\") public Response criar(Novo n) {\nreturn Response.created(uri.getAbsolutePathBuilder().path(n.id).build())\n.cacheControl(new CacheControl()).link(\"outros\", \"next\").build(); }\n"
                + "@Path(\"{id}/notas\") public NotaResource notas(@PathParam(\"id\") String id) { return new NotaResource(); }\n"
                + "@POST @Path(\"planilha\") @Consumes(MediaType.MULTIPART_FORM_DATA) public void planilha(com.ibm.websphere.jaxrs20.multipart.IMultipartBody corpo) { }\n}");
        java(p, "Novo", "public class Novo { public String id; }");
        java(p, "NotaResource", "import javax.ws.rs.*;\npublic class NotaResource {\n@POST @Consumes(\"application/json\") public void anotar(Novo n) { }\n@GET @Produces(\"text/plain\") public String ler() { return \"\"; }\n}");
        java(p, "Dados", "import javax.persistence.*;\npublic class Dados {\n@PersistenceContext EntityManager em;\n}");
        java(p, "Falhas", "import javax.ejb.EJBException;\nimport javax.ws.rs.ext.*;\n@Provider public class Falhas implements ExceptionMapper<EJBException> {\npublic javax.ws.rs.core.Response toResponse(EJBException e) { return null; }\n}");
        java(p, "Lote", "import javax.ejb.*;\n@Stateless public class Lote {\nvoid um() {\ntry { outro.dois(); }\ncatch (EJBException e) { }\n} }");
        java(p, "Mapas", "import com.fasterxml.jackson.databind.*;\nimport javax.ws.rs.ext.*;\n@Provider public class Mapas implements ContextResolver<ObjectMapper> {\npublic ObjectMapper getContext(Class<?> c) { return new ObjectMapper()"
                + ".disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES); }\n}");
        java(p, "Json", "@javax.ws.rs.ext.Provider public class Json extends com.fasterxml.jackson.jaxrs.json.JacksonJaxbJsonProvider { }");
        Map<String, String> s = sinais(p);
        liga(s, "B8", "Mapas.java");
        liga(s, "C15", "NotaResource.java:4");
        naoLiga(s, "C15", "ItemResource");
        for (String c : List.of("C14", "C16", "C17", "C18")) {
            liga(s, c, "ItemResource.java:11");
            naoLiga(s, c, "ItemResource.java:7");
        }
        liga(s, "F36", "ItemResource.java:8");
        liga(s, "F37", "ItemResource.java:8");
        liga(s, "F37", "ItemResource.java:9");
        liga(s, "F38", "ItemResource.java:8");
        naoLiga(s, "F38", "NotaResource");
        liga(s, "H13", "Dados.java:4");
        liga(s, "H7", "Falhas.java:4");
        liga(s, "H7", "Lote.java:6");
        certo("sem regra no web.xml, o F33 nao aparece", !s.containsKey("F33"), s.get("F33"));
        certo("o inventario diz qual motor de JPA e do servidor", s.get("json").contains("\"motorJpa\": \"EclipseLink, do servidor\""), s.get("json"));
        certo("os motores aparecem no inventario.md", Files.readString(p.resolve("openspec/changes/migrar-java25/inventario.md")).contains("| Banco, com JPA | EclipseLink, do servidor |"), "inventario.md");

        Path meta = Files.createDirectories(p.resolve("src/main/resources/META-INF"));
        Files.writeString(meta.resolve("persistence.xml"), "<persistence><persistence-unit name=\"x\"><provider>org.hibernate.jpa.HibernatePersistenceProvider</provider></persistence-unit></persistence>");
        s = sinais(p);
        certo("com o Hibernate no persistence.xml, o H13 nao aparece", !s.containsKey("H13"), s.get("H13"));
        certo("com o Hibernate, o motor sai do persistence.xml e vira aviso", s.get("json").contains("\"motorJpa\": \"org.hibernate.jpa.HibernatePersistenceProvider (") && s.get("tela").contains("motor de JPA"), s.get("tela"));
        Files.delete(meta.resolve("persistence.xml"));
        servidorXml(p, jpa.replace("jpa-2.1", "jpa-2.0"));
        certo("jpa-2.0 e outro motor, e vira aviso", sinais(p).get("tela").contains("OpenJPA"), "");

        Path web = Files.createDirectories(p.resolve("src/main/webapp/WEB-INF"));
        Files.writeString(web.resolve("web.xml"), "<web-app><security-constraint><web-resource-collection><url-pattern>/api/*</url-pattern><http-method>DELETE</http-method></web-resource-collection>"
                + "<auth-constraint><role-name>gestor</role-name></auth-constraint></security-constraint></web-app>");
        s = sinais(p);
        for (String c : List.of("F33", "F34", "F35")) {
            liga(s, c, "web.xml (/api/*)");
        }
        String j = s.get("json").replaceAll("\\s+", " ");
        certo("a regra do web.xml entra com verbo e papel", j.contains("\"protegido\"") && j.contains("DELETE") && j.contains("gestor"), j);
        certo("senha BASIC nao vira aviso", !s.get("tela").contains("nao cobre"), s.get("tela"));

        Files.writeString(web.resolve("web.xml"), "<web-app><security-constraint><web-resource-collection><url-pattern>/api/*</url-pattern></web-resource-collection>"
                + "<user-data-constraint><transport-guarantee>CONFIDENTIAL</transport-guarantee></user-data-constraint></security-constraint><login-config><auth-method>FORM</auth-method></login-config></web-app>");
        servidorXml(p, jpa + "<mpJwt id=\"m\"/>");
        s = sinais(p);
        for (String c : List.of("server.xml (mpJwt)", "web.xml (auth-method FORM)", "web.xml (transport-guarantee CONFIDENTIAL)")) {
            certo("vira aviso o que a skill de seguranca nao cobre: " + c, s.get("tela").contains("nao cobre") && s.get("tela").contains(c), s.get("tela"));
        }
        liga(s, "F33", "server.xml (mpJwt)");
    }

    static void em(Path p, String pacote, String classe, String corpo) throws IOException {
        Path f = p.resolve("src/main/java/" + pacote.replace('.', '/') + "/" + classe + ".java");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "package " + pacote + ";\n" + corpo + "\n");
    }

    /** A v1 e a v2 de uma API costumam ter classes com o mesmo nome. As duas precisam aparecer, cada uma com os proprios campos. */
    static void mesmoNome() throws Exception {
        Path p = projeto("mesmo-nome");
        for (String v : List.of("v1", "v2")) {
            em(p, "ex." + v, "ItemResource", "import javax.ws.rs.*;\nimport ex.comum.*;\n@Path(ItemResource.BASE)\npublic class ItemResource {\npublic static final String BASE = Rotas.RAIZ + \"/" + v + "/itens\";\n"
                    + "private final CreditoClient credito;\npublic ItemResource() { this(new CreditoClient()); }\nItemResource(CreditoClient c) { this.credito = c; }\n"
                    + "@GET @Path(\"{id}\") public Item ler(@PathParam(\"id\") " + (v.equals("v1") ? "long" : "String") + " id) { return new Item(); }\n"
                    + "@POST public Item criar(Item i, @QueryParam(\"t\") Tipo t) { return i; }\n@Path(\"{id}/notas\") public Notas notas() { return new Notas(); }\n}");
            em(p, "ex." + v, "Notas", "import javax.ws.rs.*;\npublic class Notas { @GET public String " + v + "() { return \"\"; } }");
            em(p, "ex." + v, "CreditoClient", "public class CreditoClient { void x() throws Exception { new java.net.URL(\"http://x\").openConnection(); } }");
        }
        em(p, "ex.comum", "Rotas", "public interface Rotas { String RAIZ = \"interno\"; }");
        em(p, "ex.v1", "Item", "public class Item { public long numero; public java.util.Date criado; public java.util.List<Parte> partes; public static class Parte { public String da1; } }");
        em(p, "ex.v2", "Item", "public class Item { public String codigo; public java.util.List<Parte> partes; public static class Parte { public int da2; } }");
        em(p, "ex.v1", "Tipo", "public enum Tipo { A, B; public static Tipo fromString(String s) { return A; } }");
        em(p, "ex.v2", "Tipo", "public enum Tipo { C, D }");
        em(p, "ex.outro", "TrocaResource", "import javax.ws.rs.*;\nimport ex.v2.Item;\nimport com.lib.Notas;\n@Path(\"trocas\") public class TrocaResource {\n"
                + "@POST public ex.v1.Item troca(Item i) { return null; }\n@PUT public void parte(ex.v1.Item.Parte p) { }\n@DELETE public void daLib(Notas n) { } }");
        em(p, "ex.perdido", "PerdidoResource", "import javax.ws.rs.*;\nimport com.lib.*;\n@Path(\"perdido\") public class PerdidoResource {\n@POST public void x(Item i) { } }");
        Map<String, String> s = sinais(p);
        String j = s.get("json").replaceAll("\\s+", " ");
        for (String v : List.of("v1", "v2")) {
            for (String r : List.of("\"POST\", \"caminho\": \"/app/api/interno/" + v + "/itens\", \"classe\": \"ex." + v + ".ItemResource\"", "\"GET\", \"caminho\": \"/app/api/interno/" + v + "/itens/{id}\", \"classe\": \"ex." + v + ".ItemResource\"",
                    "\"GET\", \"caminho\": \"/app/api/interno/" + v + "/itens/{id}/notas\", \"classe\": \"ex." + v + ".Notas (aberta por ex." + v + ".ItemResource.notas)\", \"metodo\": \"" + v + "\"")) {
                certo("com nome repetido, acha " + r, j.contains(r), j);
            }
        }
        java.util.function.Function<String, String> rota = c -> {
            int i = j.indexOf(c);
            return i < 0 ? "" : j.substring(i, j.indexOf("\"onde\"", i));
        };
        String um = rota.apply("\"POST\", \"caminho\": \"/app/api/interno/v1/itens\"");
        String dois = rota.apply("\"POST\", \"caminho\": \"/app/api/interno/v2/itens\"");
        certo("cada versao tem os campos da propria classe", um.contains("criado") && um.contains("da1") && !um.contains("da2") && dois.contains("codigo") && dois.contains("da2") && !dois.contains("criado"), um + "\n" + dois);
        certo("cada versao tem o proprio enum", um.contains("\"A\"") && !um.contains("\"C\"") && dois.contains("\"C\"") && !dois.contains("\"A\""), um + "\n" + dois);
        String troca = rota.apply("\"POST\", \"caminho\": \"/app/api/trocas\"");
        certo("o import escolhe a classe, e o nome inteiro tambem", troca.contains("da2") && !troca.contains("da1") && troca.contains("\"retorno\": \"ex.v1.Item\""), troca);
        certo("classe de dentro, com o nome inteiro", rota.apply("\"PUT\", \"caminho\": \"/app/api/trocas\"").contains("da1"), rota.apply("\"PUT\", \"caminho\": \"/app/api/trocas\""));
        certo("classe importada de uma lib nao vira a do projeto", rota.apply("\"DELETE\", \"caminho\": \"/app/api/trocas\"").contains("\"tipo\": \"Notas\""), rota.apply("\"DELETE\", \"caminho\": \"/app/api/trocas\""));
        certo("quando nao da para saber qual e, avisa com o lugar", s.get("tela").contains("Ha mais de uma classe com o nome Item") && s.get("tela").contains("PerdidoResource.java:5"), s.get("tela"));
        certo("os dois clientes viram dois sistemas", j.contains("\"nome\": \"credito-client-v1\"") && j.contains("\"nome\": \"credito-client-v2\""), j.substring(Math.max(0, j.indexOf("\"saidas\"")), Math.max(0, j.indexOf("\"extensoesJaxrs\""))));
        liga(s, "B1", "v1/Item.java");
        certo("o apelido nao vaza", !s.get("json").contains("__igual") && !s.get("tela").contains("__igual") && !Files.readString(p.resolve("openspec/changes/migrar-java25/inventario.md")).contains("__igual"), "");
    }

    /** O nome do cabecalho, do parametro e da rota pode vir de uma constante de biblioteca: ou a ferramenta acha o valor, ou avisa. Nunca fica vazio. */
    /** As rotas do inventario como texto: verbo, caminho, tipo de resposta, classe. */
    static List<String> rotas(String json) {
        List<String> l = new ArrayList<>();
        Matcher m = Pattern.compile("\"verbo\": \"(\\w+)\",\\s*\"caminho\": \"([^\"]*)\",\\s*\"classe\": \"([^\"]*)\",\\s*\"metodo\": \"[^\"]*\",\\s*\"consome\": [^\\n]*,\\s*\"produz\": (null|\"[^\"]*\")").matcher(json);
        while (m.find()) {
            if (m.group(3).equals("PontoResource")) {
                continue;
            }
            l.add(m.group(1) + " " + m.group(2).replace("/app/api", "") + " " + m.group(4).replace("\"", "") + " " + m.group(3));
        }
        return l;
    }

    /** O que o Liberty 17.0.0.2 respondeu para as mesmas classes, em 25/12/2026. */
    static void heranca() throws Exception {
        String rs = "import javax.ws.rs.*;\n";
        Path p = projeto("heranca");
        java(p, "Raiz", rs + "public abstract class Raiz { @GET @Path(\"versao\") public String versao() { return \"\"; } }");
        java(p, "Base", rs + "@Path(\"base\") @Produces(\"text/x-base\") public class Base extends Raiz { @GET @Path(\"ping\") public String ping() { return \"\"; } }");
        java(p, "Filha", rs + "@Path(\"filha\") public class Filha extends Base { }");
        java(p, "Filha2", rs + "@Path(\"filha2\") @Produces(\"text/x-2\") public class Filha2 extends Base { @Override @POST public String ping() { return \"\"; } }");
        java(p, "Contas", rs + "@Path(\"contas\") public interface Contas { @GET @Path(\"{id}\") @Produces(\"text/x-i\") String ler(@PathParam(\"id\") int id); }");
        java(p, "ContasImpl", "public class ContasImpl implements Contas { public String ler(int id) { return \"\"; } }");
        java(p, "Contas2", rs + "@Path(\"contas2\") public class Contas2 implements Contas { public String ler(int id) { return \"\"; } }");
        java(p, "Contas3", rs + "@Path(\"contas3\") public class Contas3 implements Contas { public String ler(@PathParam(\"id\") int id) { return \"\"; } @GET public String oi() { return \"\"; } }");
        java(p, "Contas4", rs + "@Path(\"contas4\") public class Contas4 implements Contas { @Produces(\"text/x-4\") public String ler(int id) { return \"\"; } @GET public String oi() { return \"\"; } }");
        java(p, "Crud", rs + "public abstract class Crud<T, K> { @GET @Path(\"{id}\") public T ler(@PathParam(\"id\") K id) { return null; } @POST public void criar(java.util.List<T> t) { } }");
        java(p, "Meio", "public abstract class Meio<X> extends Crud<X, Long> { }");
        java(p, "Pedido", "public class Pedido { public Long numero; }");
        java(p, "Pedidos", rs + "@Path(\"pedidos\") public class Pedidos extends Meio<Pedido> { @Override public void criar(java.util.List<Pedido> p) { } }");
        java(p, "SuperProduz", "@javax.ws.rs.Produces(\"text/x-super\") public abstract class SuperProduz { }");
        java(p, "InterProduz", rs + "@Produces(\"text/x-inter\") public interface InterProduz { @GET @Path(\"t\") String t(); }");
        java(p, "Ordem", rs + "@Path(\"ordem\") public class Ordem extends SuperProduz implements InterProduz { public String t() { return \"\"; } }");
        java(p, "Pai", rs + "@Path(\"pai\") public class Pai { @Path(\"filho\") public Filho filho() { return null; } @Path(\"conta\") public Contas conta() { return null; } }");
        java(p, "Filho", "public class Filho extends FilhoBase { }");
        java(p, "FilhoBase", rs + "public class FilhoBase { @GET public String oi() { return \"\"; } }");
        java(p, "TrataBase", "import javax.ws.rs.ext.*; import javax.ws.rs.core.*;\npublic abstract class TrataBase<E extends Throwable> implements ExceptionMapper<E> { public Response toResponse(E e) { return null; } }");
        java(p, "TrataTudo", "@javax.ws.rs.ext.Provider public class TrataTudo extends TrataBase<Exception> { }");
        Map<String, String> s = sinais(p);
        String j = s.get("json");
        List<String> rotas = rotas(j);
        List<String> certas = List.of("GET /base/ping text/x-base Base", "GET /base/versao text/x-base Base (anotado em Raiz)", "GET /contas/{id} text/x-i Contas", "GET /contas2/{id} text/x-i Contas2 (anotado em Contas)",
                "GET /contas3 null Contas3", "GET /contas4 null Contas4", "GET /filha/ping text/x-base Filha (anotado em Base)", "GET /filha/versao text/x-base Filha (anotado em Raiz)",
                "GET /filha2/versao text/x-2 Filha2 (anotado em Raiz)", "GET /ordem/t text/x-super Ordem (anotado em InterProduz)", "GET /pai/conta/{id} text/x-i Contas (aberta por Pai.conta)",
                "GET /pai/filho null Filho (aberta por Pai.filho) (anotado em FilhoBase)", "GET /pedidos/{id} null Pedidos (anotado em Crud)", "POST /filha2 text/x-2 Filha2", "POST /pedidos null Pedidos (anotado em Crud)");
        for (String r : certas) {
            certo("rota herdada: " + r, rotas.contains(r), rotas);
        }
        certo("nenhuma rota a mais por heranca", rotas.size() == certas.size(), rotas);
        String plano = j.replaceAll("\\s+", " ");
        certo("a letra vira a classe, no retorno, no id e no corpo", plano.contains("\"retorno\": \"Pedido\"") && plano.contains("\"tipo\": \"Long\"") && plano.contains("\"tipo\": \"java.util.List<Pedido>\"") && plano.contains("\"nome\": \"numero\""), plano);
        certo("avisa da interface com @Path que o Liberty nao publica sozinho", s.get("tela").contains("Contas tem @Path e e interface ou classe abstrata"), s.get("tela"));
        certo("tratador que herda o contrato aparece, com o erro certo", plano.contains("\"classe\": \"TrataTudo\", \"contratos\": [ \"ExceptionMapper<Exception>\" ]") && !plano.contains("\"classe\": \"TrataBase\""), plano.substring(Math.max(0, plano.indexOf("extensoesJaxrs"))));
        certo("tratador geral herdado gera o F21", s.containsKey("F21"), s.keySet());
    }

    /** O Application que lista as classes: o que fica fora da lista nao responde e nao roda. Medido no Liberty 17.0.0.2. */
    /** Compila as fontes (nome completo e corpo) contra uma API de mentira e poe num jar so as que nao sao dela. */
    static Path jar(String nome, Map<String, String> outros, String... fontes) throws Exception {
        Path base = Files.createDirectories(raiz.resolve("jar-" + nome));
        List<String> todas = new ArrayList<>(List.of("javax.ws.rs.HttpMethod|@Retention(RetentionPolicy.RUNTIME) public @interface HttpMethod { String value(); }",
                "javax.ws.rs.NameBinding|@Retention(RetentionPolicy.RUNTIME) public @interface NameBinding { }", "javax.ws.rs.ext.Provider|@Retention(RetentionPolicy.RUNTIME) public @interface Provider { }",
                "javax.ws.rs.ext.ExceptionMapper|public interface ExceptionMapper<E extends Throwable> { Object toResponse(E e); }", "javax.ws.rs.ext.ContextResolver|public interface ContextResolver<T> { T getContext(Class<?> c); }",
                "javax.ws.rs.container.ContainerRequestFilter|public interface ContainerRequestFilter { }", "javax.ws.rs.container.ContainerResponseFilter|public interface ContainerResponseFilter { }",
                "com.fasterxml.jackson.databind.ObjectMapper|public class ObjectMapper { }", "javax.interceptor.Interceptor|@Retention(RetentionPolicy.RUNTIME) public @interface Interceptor { }",
                "javax.interceptor.AroundInvoke|@Retention(RetentionPolicy.RUNTIME) public @interface AroundInvoke { }"));
        for (String a : List.of("Path", "Produces", "Consumes", "QueryParam", "PathParam", "HeaderParam", "DefaultValue")) {
            todas.add("javax.ws.rs." + a + "|@Retention(RetentionPolicy.RUNTIME) public @interface " + a + " { String" + (a.endsWith("es") ? "[]" : "") + " value(); }");
        }
        todas.add("javax.ws.rs.GET|@HttpMethod(\"GET\") @Retention(RetentionPolicy.RUNTIME) public @interface GET { }");
        for (String a : List.of("WebServlet", "WebFilter")) {
            todas.add("javax.servlet.annotation." + a + "|@Retention(RetentionPolicy.RUNTIME) public @interface " + a + " { String[] value() default {}; }");
        }
        todas.addAll(List.of(fontes));
        List<String> arqs = new ArrayList<>();
        for (String f : todas) {
            String classe = f.substring(0, f.indexOf('|'));
            Path arq = base.resolve("fonte/" + classe.replace('.', '/') + ".java");
            Files.createDirectories(arq.getParent());
            Files.writeString(arq, "package " + classe.substring(0, classe.lastIndexOf('.')) + "; import java.lang.annotation.*; import java.util.*; import javax.ws.rs.*; import javax.ws.rs.ext.*; import javax.ws.rs.container.*; import javax.servlet.annotation.*;\n"
                    + f.substring(f.indexOf('|') + 1));
            arqs.add(arq.toString());
        }
        arqs.addAll(0, List.of("-nowarn", "-proc:none", "-d", Files.createDirectories(base.resolve("classes")).toString()));
        int saiu = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, arqs.toArray(new String[0]));
        certo("a lib de teste compila: " + nome, saiu == 0, saiu);
        Path pasta = Files.createDirectories(base.resolve("jars"));
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(pasta.resolve(nome + ".jar"))); Stream<Path> cs = Files.walk(base.resolve("classes"))) {
            for (Path c : cs.filter(c -> c.toString().endsWith(".class")).sorted().collect(java.util.stream.Collectors.toList())) {
                String n = base.resolve("classes").relativize(c).toString().replace('\\', '/');
                if (!n.startsWith("javax/") && !n.startsWith("com/fasterxml/")) {
                    z.putNextEntry(new java.util.zip.ZipEntry(n));
                    z.write(Files.readAllBytes(c));
                    z.closeEntry();
                }
            }
            for (Map.Entry<String, String> o : outros.entrySet()) {
                z.putNextEntry(new java.util.zip.ZipEntry(o.getKey()));
                z.write(o.getValue().getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return pasta;
    }

    /** O Liberty usa sozinho a classe anotada que mora em um jar do WAR. Medido na 17.0.0.2. */
    static void classesDeLib() throws Exception {
        Path jars = jar("empresa-comum-1.2", Map.of("META-INF/web-fragment.xml", "<web-fragment><filter><filter-name>a</filter-name><filter-class>com.lib.Auditoria</filter-class></filter></web-fragment>"),
                "com.lib.Versao|@Path(\"versao\") @Produces({\"text/plain\", \"application/json\"}) public class Versao { private java.text.SimpleDateFormat f;\n@GET public String ler() { return null; }\n"
                        + "@GET @Path(\"saude/{n}\") public Map<String, List<int[]>> saude(@PathParam(\"n\") int n, @DefaultValue(\"a\\\"b\") @QueryParam(\"modo\") String modo) { return null; } }",
                "com.lib.Carimbo|@Provider public class Carimbo implements ContainerResponseFilter { }",
                "com.lib.TrataTudo|@Provider public class TrataTudo implements ExceptionMapper<Exception> { public Object toResponse(Exception e) { return null; } }",
                "com.lib.Mapeador|@Provider public class Mapeador implements ContextResolver<com.fasterxml.jackson.databind.ObjectMapper> { public com.fasterxml.jackson.databind.ObjectMapper getContext(Class<?> c) { return null; } }",
                "com.lib.SemAnotacao|public class SemAnotacao implements ContainerRequestFilter { }",
                "com.lib.RecursoBase|public abstract class RecursoBase<T extends java.io.Serializable> { @GET @Path(\"base\") public List<T> base() { return null; } }",
                "com.lib.FiltroBase|public abstract class FiltroBase implements ContainerRequestFilter { }",
                "com.lib.ContratoApi|@Path(\"contrato\") public interface ContratoApi { @GET String contrato(); }",
                "com.lib.SoCliente|@Path(\"outro-sistema\") public interface SoCliente { @GET String ler(); }",
                "com.lib.Paginacao|public class Paginacao { @QueryParam(\"pagina\") @DefaultValue(\"1\") public int pagina; @QueryParam(\"tamanho\") public Integer tamanho; }",
                "com.lib.Serv|@WebServlet(\"/serv\") public class Serv { }", "com.lib.Web|@WebFilter(\"/*\") public class Web { }",
                "com.lib.Audita|@javax.interceptor.Interceptor public class Audita { @javax.interceptor.AroundInvoke public Object em(Object c) { return c; } }",
                "com.lib.Fora|public class Fora { @Path(\"dentro\") public static class Dentro { @GET public String ler() { return null; } } public enum Tipo { A, B { }; } }",
                "ex.Copia|@Path(\"copia\") public class Copia { @GET public String ler() { return null; } }",
                "org.glassfish.jersey.Wadl|@Path(\"application.wadl\") public class Wadl { @GET public String ler() { return null; } }");
        Path p = projeto("classes-de-lib");
        String rs = "import javax.ws.rs.*; import javax.ws.rs.core.*; import javax.ws.rs.ext.*; import com.lib.*;\n";
        java(p, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { }");
        java(p, "Conta", "public class Conta implements java.io.Serializable { public String nome; }");
        java(p, "ContaResource", rs + "@Path(\"contas\") public class ContaResource extends RecursoBase<Conta> { @GET public Conta ler(@BeanParam Paginacao p) { return new Conta(); } }");
        java(p, "ContratoImpl", rs + "public class ContratoImpl implements ContratoApi { public String contrato() { return \"\"; } }");
        java(p, "MeuFiltro", rs + "@Provider public class MeuFiltro extends FiltroBase { }");
        java(p, "Copia", rs + "@Path(\"copia\") public class Copia { @GET public String ler() { return \"\"; } }");
        Files.writeString(p.resolve("pom.xml"), "<project><packaging>war</packaging></project>");
        Map<String, String> s = sinais(p);
        certo("sem --jars, avisa que as libs nao foram lidas", s.get("tela").contains("As bibliotecas do WAR nao foram lidas") && !s.containsKey("E23"), s.get("tela"));

        s = sinais(p, "--jars", jars.toString());
        String j = s.get("json").replaceAll("\\s+", " ");
        List<String> rotas = rotas(s.get("json")).stream().map(r -> r.replaceAll("^(\\w+ \\S+) .*", "$1")).collect(java.util.stream.Collectors.toList());
        certo("a rota da lib entra na lista, e a do cliente, a do motor e a copia nao", new java.util.TreeSet<>(rotas).equals(new java.util.TreeSet<>(List.of("GET /versao", "GET /versao/saude/{n}", "GET /dentro",
                "GET /contas", "GET /contas/base", "GET /contrato", "GET /copia"))) && rotas.size() == 7, rotas);
        certo("a rota da lib diz o jar, o metodo e os parametros", j.contains("\"onde\": \"empresa-comum-1.2.jar (Versao.saude)\"") && j.contains("\"nome\": \"modo\"") && j.contains("\"padrao\": \"a\\\"b\"")
                && j.contains("\"produz\": \"text/plain, application/json\""), j);
        certo("o metodo herdado da lib vem com o tipo do servico", j.contains("\"retorno\": \"java.util.List<Conta>\"") && j.contains("ContaResource (anotado em RecursoBase)"), j);
        certo("o @BeanParam da lib abre os parametros", j.contains("\"nome\": \"pagina\"") && j.contains("\"nome\": \"tamanho\""), j);
        String e23 = s.getOrDefault("E23", "");
        for (String c : List.of("(Versao)", "(Dentro)", "(Carimbo)", "(TrataTudo)", "(Mapeador)", "(Serv)", "(Web)", "(Audita)", "(META-INF/web-fragment.xml: com.lib.Auditoria)")) {
            certo("E23 aponta " + c, e23.contains("empresa-comum-1.2.jar " + c), e23);
        }
        certo("E23 nao aponta o que ninguem usa nem a base", !e23.contains("SemAnotacao") && !e23.contains("SoCliente") && !e23.contains("Base") && !e23.contains("Wadl") && !e23.contains("Copia"), e23);
        certo("o filtro que herda da lib e reconhecido", s.getOrDefault("E19", "").contains("MeuFiltro") && s.getOrDefault("F32", "").contains("Carimbo") && s.getOrDefault("F21", "").contains("TrataTudo"), s.keySet());
        certo("H14 aponta o interceptador da lib", s.getOrDefault("H14", "").contains("empresa-comum-1.2.jar (Audita)"), s.get("H14"));
        certo("avisa do servlet da lib", s.get("tela").contains("@WebServlet em empresa-comum-1.2.jar (Serv)"), s.get("tela"));
        certo("as extensoes da lib em uso entram na tabela, e a parada nao", j.contains("\"classe\": \"Carimbo\"") && !j.contains("\"classe\": \"SemAnotacao\""), j);

        java(p, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { @Override public java.util.Set<Class<?>> getClasses() { return new java.util.HashSet<Class<?>>(java.util.Arrays.asList(ContaResource.class, Carimbo.class)); } }");
        s = sinais(p, "--jars", jars.toString());
        certo("com lista, so vale a classe da lib que esta nela", rotas(s.get("json")).size() == 2 && s.getOrDefault("E23", "").contains("(Carimbo)") && s.getOrDefault("E23", "").contains("(Web)") && !s.getOrDefault("E23", "").contains("(Versao)")
                && !s.getOrDefault("E23", "").contains("(TrataTudo)") && !s.getOrDefault("E22", "").contains("jar"), s.get("E23") + " " + s.get("E22") + rotas(s.get("json")));

        java(p, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { }");
        Files.createDirectories(p.resolve("src/main/webapp/WEB-INF/lib"));
        Files.copy(jars.resolve("empresa-comum-1.2.jar"), p.resolve("src/main/webapp/WEB-INF/lib/empresa-comum-1.2.jar"));
        s = sinais(p);
        certo("o jar guardado no projeto e lido sem --jars", s.getOrDefault("E23", "").contains("(Versao)"), s.get("tela"));
    }

    static void aplicacoes() throws Exception {
        String rs = "import java.util.*; import javax.ws.rs.*; import javax.ws.rs.core.*; import javax.ws.rs.ext.*; import javax.ws.rs.container.*;\n";
        Path p = projeto("aplicacoes");
        java(p, "App", rs + "@ApplicationPath(\"/v1\") public class App extends Application { }");
        java(p, "V2", rs + "@ApplicationPath(\"/v2\") public class V2 extends Application { @Override public Set<Class<?>> getClasses() { Set<Class<?>> s = new HashSet<Class<?>>(); juntar(s); return s; } private void juntar(Set<Class<?>> s) { s.add(ex.A.class); s.add(ContasImpl.class); } }");
        java(p, "V3", rs + "@ApplicationPath(\"/v3\") public class V3 extends Application { @Override public Set<Object> getSingletons() { return Collections.<Object>singleton(new C()); } }");
        java(p, "V5", rs + "@ApplicationPath(\"/v5\") public class V5 extends Application { @Override public Set<Class<?>> getClasses() { return Collections.<Class<?>>singleton(A.class); } }");
        java(p, "V7", rs + "public class V7 extends V5 { }");
        java(p, "V10", rs + "@ApplicationPath(\"/v10\") public class V10 extends Application { @Override public Set<Class<?>> getClasses() { return null; } }");
        java(p, "SemEndereco", rs + "public class SemEndereco extends Application { }");
        java(p, "A", rs + "@Path(\"a\") public class A { @GET public String oi() { return \"\"; } }");
        java(p, "B", rs + "@Path(\"b\") public class B { @GET public String oi() { return \"\"; } }");
        java(p, "C", rs + "@Path(\"c\") public class C { @GET public String oi() { return \"\"; } }");
        java(p, "Contas", rs + "@Path(\"contas\") public interface Contas { @GET String oi(); }");
        java(p, "ContasImpl", "public class ContasImpl implements Contas { public String oi() { return \"\"; } }");
        java(p, "TrataErro", rs + "@Provider public class TrataErro implements ExceptionMapper<IllegalStateException> { public Response toResponse(IllegalStateException e) { return null; } }");
        java(p, "SemAnotacao", rs + "public class SemAnotacao implements ContainerRequestFilter { public void filter(ContainerRequestContext q) { } }");
        java(p, "PeloFeature", rs + "public class PeloFeature implements ContainerResponseFilter { public void filter(ContainerRequestContext q, ContainerResponseContext r) { } }");
        java(p, "Ligador", rs + "@Provider public class Ligador implements Feature { public boolean configure(FeatureContext c) { c.register(PeloFeature.class); return true; } }");
        java(p, "Cliente", "import javax.ws.rs.client.*;\npublic class Cliente implements ClientRequestFilter { public void filter(ClientRequestContext c) { } }");
        Path web = Files.createDirectories(p.resolve("src/main/webapp/WEB-INF"));
        Files.writeString(web.resolve("web.xml"), "<web-app><servlet><servlet-name>ex.V5</servlet-name></servlet><servlet-mapping><servlet-name>ex.V5</servlet-name><url-pattern>/w5/*</url-pattern><url-pattern>/x5/*</url-pattern></servlet-mapping>"
                + "<servlet><servlet-name>rest</servlet-name><servlet-class>com.ibm.websphere.jaxrs.server.IBMRestServlet</servlet-class><init-param><param-name>javax.ws.rs.Application</param-name><param-value>ex.V7</param-value></init-param></servlet>"
                + "<servlet-mapping><servlet-name>rest</servlet-name><url-pattern>/w7/*</url-pattern></servlet-mapping><servlet-mapping><servlet-name>relatorio</servlet-name><url-pattern>/relatorio</url-pattern></servlet-mapping></web-app>");
        Map<String, String> s = sinais(p);
        String j = s.get("json");
        java.util.Set<String> rotas = rotas(j).stream().map(r -> r.split(" ")[1].replace("/app", "")).collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
        certo("cada Application com o seu endereco e a sua lista", rotas.equals(new java.util.TreeSet<>(List.of("/v1/a", "/v1/b", "/v1/c", "/v1/contas", "/v10/a", "/v10/b", "/v10/c", "/v10/contas", "/v2/a", "/v2/contas", "/v3/c", "/w5/a", "/w7/a"))), rotas);
        String plano = j.replaceAll("\\s+", " ");
        certo("filtro sem @Provider nao roda hoje", plano.contains("\"classe\": \"SemAnotacao\", \"contratos\": [ \"ContainerRequestFilter\" ], \"anotacoes\": [], \"arquivo\": \"src/main/java/ex/SemAnotacao.java\", \"emUso\": \"nao\"".replace("nao", "n\u00e3o")), plano.substring(Math.max(0, plano.indexOf("extensoesJaxrs"))));
        certo("tratador roda so onde a varredura vale", plano.matches(".*\"classe\": \"TrataErro\".{0,200}\"emUso\": \"s\u00f3 em App, V10\".*"), plano.substring(Math.max(0, plano.indexOf("extensoesJaxrs"))));
        certo("filtro que um Feature registra pede conferencia", plano.matches(".*\"classe\": \"PeloFeature\".{0,200}\"emUso\": \"confira quem registra\".*"), "");
        certo("filtro do cliente HTTP nao entra na conta", plano.matches(".*\"classe\": \"Cliente\".{0,200}\"emUso\": \"n\u00e3o se aplica\".*"), "");
        certo("E22 aponta o filtro que nao roda, e o E19 nao", s.getOrDefault("E22", "").contains("SemAnotacao") && !s.getOrDefault("E19", "").contains("SemAnotacao"), s);
        certo("avisa do segundo endereco no web.xml", s.get("tela").contains("mais de um endereco") && s.get("tela").contains("/w5 e /x5"), s.get("tela"));
        certo("servlet que nao e do JAX-RS continua a parte", s.get("tela").contains("/relatorio"), s.get("tela"));

        Path q = projeto("so-lista");
        java(q, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { @Override public Set<Class<?>> getClasses() { return new HashSet<Class<?>>(Arrays.asList(A.class, TrataErro.class)); } }");
        java(q, "A", rs + "@Path(\"a\") public class A { @GET @Produces(\"application/json\") public D oi() { return null; } }");
        java(q, "D", "public class D { @com.fasterxml.jackson.annotation.JsonProperty(\"outro\") public String x; }");
        java(q, "Escondida", rs + "@Path(\"escondida\") public class Escondida { @GET public String oi() { return \"\"; } }");
        java(q, "TrataErro", rs + "public class TrataErro implements ExceptionMapper<IllegalStateException> { public Response toResponse(IllegalStateException e) { return null; } }");
        java(q, "TrataFora", rs + "@Provider public class TrataFora implements ExceptionMapper<Exception> { public Response toResponse(Exception e) { return null; } }");
        java(q, "MeuJson", "@javax.ws.rs.ext.Provider public class MeuJson extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider { }");
        Files.writeString(q.resolve("pom.xml"), "<project><dependencies><dependency><groupId>com.fasterxml.jackson.jaxrs</groupId><artifactId>jackson-jaxrs-json-provider</artifactId><version>2.8.11</version></dependency></dependencies></project>");
        s = sinais(q);
        certo("classe fora da lista nao vira rota", rotas(s.get("json")).size() == 1, rotas(s.get("json")));
        certo("e o aviso diz para nao criar", s.get("tela").contains("2 classe(s) com @Path fora da lista do Application") && s.get("tela").contains("Escondida"), s.get("tela"));
        certo("E22 aponta a rota escondida e o tratador fora da lista", s.getOrDefault("E22", "").contains("Escondida") && s.getOrDefault("E22", "").contains("TrataFora") && !s.getOrDefault("E22", "").contains("TrataErro"), s.get("E22"));
        certo("tratador fora da lista nao gera o F21", !s.containsKey("F21"), s.keySet());
        certo("com o JSON do servidor, a camada le e escreve como o Liberty", s.get("json").contains("\"propriedadeDoJson\": \"compatibilidade.json=liberty\""), s.get("json"));
        certo("JSON do servidor: a lista nao cita o provider da biblioteca", s.get("json").contains("\"motorJson\": \"do servidor (o WAR traz") && s.containsKey("A11"), s.get("B5"));
        java(q, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { @Override public Set<Class<?>> getClasses() { return new HashSet<Class<?>>(Arrays.asList(A.class, com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider.class)); } }");
        s = sinais(q);
        certo("e a camada fica sabendo a versao do Jackson", s.get("json").contains("\"propriedadeDoJson\": \"compatibilidade.json=2.8.11\""), s.get("json"));
        certo("com o provider na lista, o JSON e o da biblioteca", s.get("json").contains("\"motorJson\": \"biblioteca do WAR (JacksonJsonProvider, na lista do Application)") && !s.containsKey("A11"), s.get("B5"));
        java(q, "App", rs + "@ApplicationPath(\"/api\") public class App extends Application { }");
        java(q, "MeuJson", "public class MeuJson extends com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider { }");
        s = sinais(q);
        certo("sem lista, basta o jar no WAR, e a classe sem @Provider nao conta", s.get("json").contains("\"motorJson\": \"biblioteca do WAR (com.fasterxml.jackson.jaxrs:jackson-jaxrs-json-provider:2.8.11:compile); a classe MeuJson"), s.get("B5"));
    }

    static void constantesDeLib() throws Exception {
        Path p = projeto("constantes");
        java(p, "ClienteResource", "import static javax.ws.rs.core.MediaType.APPLICATION_JSON;\nimport javax.ws.rs.*;\nimport javax.ws.rs.core.HttpHeaders;\nimport com.lib.Cabecalhos;\nimport com.lib.*;\n"
                + "@Path(ClienteResource.RAIZ) @Produces(APPLICATION_JSON) public class ClienteResource {\nstatic final String RAIZ = Rotas.BASE + \"/clientes\";\n"
                + "@GET public String ler(@HeaderParam(HttpHeaders.AUTHORIZATION) String token, @HeaderParam(HttpHeaders.IF_NONE_MATCH) String marca, @HeaderParam(Cabecalhos.RASTREIO) String rastreio,\n"
                + "@QueryParam(Cabecalhos.Nomes.CANAL) @DefaultValue(Cabecalhos.PADRAO + \"-1\") String canal) { return \"\"; }\n"
                + "@POST public void gravar(Corpo c) { } }");
        java(p, "Corpo", "import javax.xml.bind.annotation.*;\npublic class Corpo { @XmlElement(name = com.lib.Cabecalhos.CAMPO) public String x; }");
        Map<String, String> s = sinais(p);
        String j = s.get("json").replaceAll("\\s+", " ");
        certo("cabecalho do HttpHeaders tem nome", j.contains("\"nome\": \"Authorization\"") && j.contains("\"nome\": \"If-None-Match\""), j);
        certo("MediaType por import static", j.contains("\"produz\": \"application/json\""), j);
        for (String c : List.of("Cabecalhos.RASTREIO", "Nomes.CANAL", "Cabecalhos.PADRAO", "Cabecalhos.CAMPO", "ClienteResource.RAIZ")) {
            certo("avisa da constante sem valor: " + c, s.get("tela").contains("Nao sei o valor de 5 constante(s)") && s.get("tela").contains(c + " (src/main/java/ex/"), s.get("tela"));
        }
        certo("o nome que falta vira PREENCHER", j.contains("\"nome\": \"PREENCHER-Cabecalhos.RASTREIO\"") && j.contains("\"nome\": \"PREENCHER-Cabecalhos.Nomes.CANAL\""), j);

        Path fonte = Files.createDirectories(raiz.resolve("lib/fonte/com/lib"));
        Files.writeString(fonte.resolve("Cabecalhos.java"), "package com.lib; public class Cabecalhos { public static final int N = 7; public static final long L = 9L; public static final double D = 1.5;\n"
                + "public static final String RASTREIO = \"X-Rastreio-Lib\", PADRAO = \"web\", CAMPO = \"campo_lib\"; public static class Nomes { public static final String CANAL = \"canal-lib\"; } }");
        Files.writeString(fonte.resolve("Rotas.java"), "package com.lib; public interface Rotas { String BASE = \"interno/v3\"; }");
        Path classes = Files.createDirectories(raiz.resolve("lib/classes"));
        javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(), fonte.resolve("Cabecalhos.java").toString(), fonte.resolve("Rotas.java").toString());
        Path jars = Files.createDirectories(raiz.resolve("lib/jars"));
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(jars.resolve("lib.jar")))) {
            for (String c : List.of("Cabecalhos", "Cabecalhos$Nomes", "Rotas")) {
                z.putNextEntry(new java.util.zip.ZipEntry("com/lib/" + c + ".class"));
                z.write(Files.readAllBytes(classes.resolve("com/lib/" + c + ".class")));
                z.closeEntry();
            }
        }
        s = sinais(p, "--jars", jars.toString());
        j = s.get("json").replaceAll("\\s+", " ");
        certo("com o jar, os nomes saem da biblioteca", j.contains("\"nome\": \"X-Rastreio-Lib\"") && j.contains("\"nome\": \"canal-lib\"") && j.contains("\"padrao\": \"web-1\"") && j.contains("\"nome\": \"campo_lib\""), j);
        certo("com o jar, o caminho sai inteiro", j.contains("\"caminho\": \"/app/api/interno/v3/clientes\""), j);
        certo("com o jar, nenhum aviso de constante", !s.get("tela").contains("constante"), s.get("tela"));

        Files.writeString(p.resolve("openspec/changes/migrar-java25/constantes.json"), "{\"Cabecalhos.RASTREIO\": \"X-Outro\", \"Nomes.CANAL\": \"c\", \"Cabecalhos.PADRAO\": \"p\", \"Cabecalhos.CAMPO\": \"cp\", \"Rotas.BASE\": \"interno/v4\"}");
        s = sinais(p);
        j = s.get("json").replaceAll("\\s+", " ");
        certo("sem o jar, vale o constantes.json", j.contains("\"nome\": \"X-Outro\"") && j.contains("\"caminho\": \"/app/api/interno/v4/clientes\"") && !s.get("tela").contains("constante"), s.get("tela") + j);
    }

    static void tabela() throws Exception {
        Saida s = rodar(Path.of("").toAbsolutePath(), "fontes/Tabela.java", "--conferir");
        certo("referencias e bloco de sinais em dia com fontes/diferencas.md e fontes/ajustes.md", s.codigo() == 0, s.texto());
    }
}
