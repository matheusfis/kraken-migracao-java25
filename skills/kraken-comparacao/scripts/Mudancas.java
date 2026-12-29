import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.lang.model.element.Modifier;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * Lista o que mudou no c\u00f3digo al\u00e9m da tecnologia. Compara o c\u00f3digo de antes, que vem do git, com o que est\u00e1 na pasta agora.
 *
 * <pre>
 * java Mudancas.java [--antes antes-do-java25] [--camada PASTA] [--relatorio ARQUIVO]
 * </pre>
 *
 * Roda na raiz do reposit\u00f3rio, s\u00f3 l\u00ea e n\u00e3o usa a rede. Cada ponto da lista pede uma explica\u00e7\u00e3o, e n\u00e3o \u00e9 um erro por si s\u00f3:
 * a compara\u00e7\u00e3o das respostas s\u00f3 enxerga os casos gravados, e esta lista mostra onde a regra mudou sem que um caso passe por l\u00e1.
 * Com --relatorio, cada ponto ganha uma linha de explica\u00e7\u00e3o, que fica no arquivo de uma rodada para a outra enquanto o ponto disser a mesma coisa.
 * Sai com 0 quando n\u00e3o h\u00e1 ponto sem explica\u00e7\u00e3o, 1 quando h\u00e1 e 2 quando n\u00e3o deu para rodar.
 */
public class Mudancas {

    static final int LIMITE_DA_TELA = 15_000;

    /** Um trecho do c\u00f3digo que decide alguma coisa. A chave serve para comparar, e o valor, para mostrar. A contr\u00e1ria \u00e9 a mesma condi\u00e7\u00e3o negada. */
    record Fato(String tipo, String chave, String contraria, String valor, String metodo, String onde) { }

    record Ponto(int grupo, String titulo, List<String> linhas) { }

    static class Metodo {
        String classe;
        String nome;
        int parametros;
        String onde;
        boolean daBorda;
        boolean simples;
        List<String> linhas = new ArrayList<>();
        List<String> escritas = new ArrayList<>();

        String curto() {
            return classe + "." + nome;
        }
    }

    static class Campo {
        String nome;
        String tipo;
        String inicio;
        String onde;
        boolean estatico;
        boolean fixo;
        boolean injetado;
    }

    static class Classe {
        String nome;
        String onde;
        boolean daBorda;
        Set<String> anotacoes = new LinkedHashSet<>();
        Set<String> supertipos = new LinkedHashSet<>();
        String textoDasAnotacoes = "";
        List<Metodo> metodos = new ArrayList<>();
        List<Campo> campos = new ArrayList<>();
        /** Campo trocado, ou cole\u00e7\u00e3o alterada, em m\u00e9todo comum: nome do campo e onde. */
        Map<String, String> alterados = new LinkedHashMap<>();
        Set<String> travados = new HashSet<>();
        /** Campo cujo tipo \u00e9 uma classe do projeto, com o tipo dele. */
        Map<String, String> porTipo = new HashMap<>();
        boolean transacao;
        boolean mexeEmCabecalho;
    }

    static class Teste {
        String classe;
        String nome;
        String onde;
        int verificacoes;
        boolean desligado;
        boolean junit4;
        Set<String> valores = new LinkedHashSet<>();
    }

    static class Lado {
        final Map<String, String> arquivos = new TreeMap<>();
        boolean novo;
        final List<Fato> fatos = new ArrayList<>();
        final List<Classe> classes = new ArrayList<>();
        final List<Teste> testes = new ArrayList<>();
        final List<String[]> tempos = new ArrayList<>();
        final Set<String> beans = new HashSet<>();
        final Map<String, String> formulario = new TreeMap<>();
        final Set<String> consulta = new HashSet<>();
        final Map<String, String> parametros = new TreeMap<>();
        final Map<String, String> validacao = new TreeMap<>();
        /** Classe.NOME e NOME de cada constante com valor escrito no c\u00f3digo. NOME repetido com valores diferentes fica de fora. */
        final Map<String, String> constantes = new HashMap<>();
        final Set<String> tipos = new HashSet<>();
        final Set<Integer> status = new TreeSet<>();
        final Map<String, Set<String>> ordem = new LinkedHashMap<>();
    }

    static PrintStream tela;

    public static void main(String[] args) throws Exception {
        tela = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        Map<String, String> op = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            if (!Set.of("--antes", "--camada", "--relatorio").contains(args[i]) || i + 1 == args.length) {
                parar("Uso: java Mudancas.java [--antes antes-do-java25] [--camada PASTA] [--relatorio ARQUIVO]");
            }
            op.put(args[i], args[++i]);
        }
        if (ToolProvider.getSystemJavaCompiler() == null) {
            parar("Este Java \u00e9 um JRE. Use um JDK.");
        }
        String tag = op.getOrDefault("--antes", "antes-do-java25");
        Path raiz = Path.of("").toAbsolutePath();
        Lado antes = new Lado();
        Lado agora = new Lado();
        doGit(tag, antes);
        daPasta(raiz, agora);
        Path original = op.containsKey("--camada") ? Path.of(op.get("--camada")) : camadaAoLado();
        List<Ponto> pontos = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        agora.novo = true;
        agora.arquivos.values().forEach(Mudancas::anotacoesProprias);
        int daCamada = camada(agora, original, pontos, avisos);
        int pecas = pecas(agora, original.resolve("../../..").normalize(), pontos);
        ler(antes);
        ler(agora);
        if (antes.classes.isEmpty() || agora.classes.isEmpty()) {
            parar("N\u00e3o achei c\u00f3digo Java em " + (antes.classes.isEmpty() ? "'" + tag + "'" : raiz.toString()) + ". Rode na raiz do reposit\u00f3rio.");
        }
        int[] iguais = {0, 0, 0};
        Set<String> explicados = metodos(antes, agora, pontos, iguais);
        caladas(antes, agora, daCamada > 0, pontos);
        fatos(antes, agora, explicados, pontos);
        tempos(antes, agora, pontos);
        travas(antes, agora, pontos);
        testes(antes, agora, pontos);
        configuracao(antes, agora, pontos);
        doServidor(antes, agora, pontos);
        doWebXml(antes, agora, pontos);
        json(antes, agora, daCamada > 0 ? versaoDoInventario(raiz) : null, pontos);
        if (daCamada > 0) {
            doModelo(agora, original.resolve("../../../kraken-base-spring/assets/application.properties").normalize(), pontos);
        }
        int faltam = mostrar(antes, agora, tag, daCamada, pecas, iguais, pontos, avisos, op.get("--relatorio"));
        System.exit(faltam == 0 ? 0 : 1);
    }

    static void parar(String motivo) {
        tela.println(motivo);
        System.exit(2);
    }

    // ------------------------------------------------------------- os dois lados

    static boolean interessa(String nome) {
        return nome.endsWith(".java") && !nome.endsWith("package-info.java") && !nome.endsWith("module-info.java")
                || nome.endsWith("server.xml") || nome.endsWith("WEB-INF/web.xml") || nome.contains("configDropins/") && nome.endsWith(".xml") || nome.endsWith("pom.xml")
                || nome.matches("(.*/)?(jvm\\.options|server\\.env|bootstrap\\.properties|[^/]*Dockerfile[^/]*)") || nome.matches("(?!.*src/test/).*\\.(properties|ya?ml|env|sh|conf)");
    }

    /** A .auditoria-da-migracao \u00e9 a pasta de trabalho do auditor, com c\u00f3pias das ferramentas. */
    static boolean fora(String nome) {
        return nome.matches("(.*/)?(target|build|node_modules|openspec|\\.git|\\.github|\\.auditoria-da-migracao)/.*");
    }

    static void doGit(String tag, Lado l) throws Exception {
        Process p = new ProcessBuilder("git", "archive", "--format=zip", tag).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        p.getOutputStream().close();
        try (InputStream saida = p.getInputStream()) {
            ZipInputStream z = new ZipInputStream(saida);
            for (ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                if (!e.isDirectory() && interessa(e.getName()) && !fora(e.getName())) {
                    l.arquivos.put(e.getName(), texto(z.readAllBytes()));
                }
            }
            // O indice do zip vem depois do ultimo arquivo. Fechar antes dele derruba o git no meio da escrita, e pareceria que a tag nao existe.
            saida.transferTo(OutputStream.nullOutputStream());
        }
        if (p.waitFor() != 0) {
            parar("O git n\u00e3o achou '" + tag + "'. O c\u00f3digo antigo precisa estar em uma tag ou em um commit: use --antes COMMIT.");
        }
    }

    static void daPasta(Path raiz, Lado l) throws IOException {
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                return !d.equals(raiz) && fora(nome(d) + "/") ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (interessa(nome(f)) && !fora(nome(f))) {
                    l.arquivos.put(nome(f), texto(Files.readAllBytes(f)));
                }
                return FileVisitResult.CONTINUE;
            }

            private String nome(Path p) {
                return raiz.relativize(p).toString().replace('\\', '/');
            }
        });
    }

    /** Projeto antigo costuma ter fonte em ISO-8859-1. Trocar o acento por outra letra faria todo texto parecer mudado. */
    static String texto(byte[] b) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            return new String(b, Charset.forName("windows-1252"));
        }
    }

    static Path camadaAoLado() {
        try {
            Path eu = Path.of(Mudancas.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return eu.resolveSibling("../../kraken-rotas-mvc/assets/compatibilidade").normalize();
        } catch (Exception e) {
            return Path.of("sem-camada");
        }
    }

    /** Confere a camada de compatibilidade com a original e a tira da compara\u00e7\u00e3o. Devolve quantas classes ela tem. */
    static int camada(Lado agora, Path original, List<Ponto> pontos, List<String> avisos) throws IOException {
        String raiz = agora.arquivos.keySet().stream().filter(n -> n.endsWith("/ComoAntes.java")).findFirst().map(n -> n.substring(0, n.lastIndexOf('/') + 1)).orElse(null);
        if (raiz == null) {
            return 0;
        }
        if (!Files.exists(original.resolve("ComoAntes.java"))) {
            avisos.add("N\u00e3o achei a camada original em " + original + ". Rode a ferramenta pela pasta da skill, ou passe --camada.");
            int n = 0;
            for (String f : List.copyOf(agora.arquivos.keySet())) {
                if (f.startsWith(raiz)) {
                    agora.arquivos.remove(f);
                    n++;
                }
            }
            return n;
        }
        int n = 0;
        try (Stream<Path> s = Files.list(original)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                n++;
                String copia = agora.arquivos.remove(raiz + f.getFileName());
                if (copia == null) {
                    pontos.add(new Ponto(1, "CAMADA DE COMPATIBILIDADE: falta " + f.getFileName(), List.of("Copie de novo" + deNovo(original, raiz, agora.arquivos.values()) + ".")));
                    continue;
                }
                List<String> a = semPacote(texto(Files.readAllBytes(f)));
                List<String> b = semPacote(copia);
                if (!a.equals(b)) {
                    List<String> d = daSkill(a, b);
                    d.add("Ela foi medida contra o servidor antigo como est\u00e1 na skill. Qualquer troca muda resposta sem erro. Se foi a skill que mudou depois da c\u00f3pia, copie de novo e compare tudo outra vez" + deNovo(original, raiz, List.of(copia)) + ".");
                    pontos.add(new Ponto(1, "CAMADA DE COMPATIBILIDADE ALTERADA: " + raiz + f.getFileName(), d));
                }
            }
        }
        return n;
    }

    /**
     * As outras pe\u00e7as que as skills mandam copiar, como a seguran\u00e7a e a fronteira do EJB. A c\u00f3pia igual sai da compara\u00e7\u00e3o: ela foi
     * medida contra o servidor antigo, e listar cada linha dela esconderia o que importa. A alterada vira ponto, como na camada.
     */
    static int pecas(Lado agora, Path skills, List<Ponto> pontos) throws IOException {
        if (!Files.isDirectory(skills.resolve("kraken-rotas-mvc"))) {
            return 0;
        }
        List<Path> originais;
        try (Stream<Path> s = Files.walk(skills, 4)) {
            originais = s.filter(f -> f.toString().replace('\\', '/').matches(".*/kraken-[a-z0-9-]+/assets/(.*/)?\\w+\\.java") && !f.startsWith(skills.resolve("kraken-rotas-mvc"))).sorted().toList();
        }
        int n = 0;
        for (Path f : originais) {
            String texto = texto(Files.readAllBytes(f));
            List<String> a = semPacote(texto);
            // Pe\u00e7a com pacote pr\u00f3prio, como exemplo.seguranca, n\u00e3o se edita. As soltas, em "exemplo", s\u00e3o ponto de partida.
            boolean fechada = texto.lines().anyMatch(s -> s.matches("package exemplo\\.\\w+;"));
            for (String nome : List.copyOf(agora.arquivos.keySet())) {
                if (!nome.endsWith("/" + f.getFileName())) {
                    continue;
                }
                List<String> b = semPacote(agora.arquivos.get(nome));
                Set<String> linhas = new HashSet<>(b);
                if (!a.equals(b) && (!fechada || a.stream().filter(linhas::contains).count() * 2 < a.size())) {
                    continue;
                }
                agora.arquivos.remove(nome);
                n++;
                if (!a.equals(b)) {
                    List<String> d = daSkill(a, b);
                    d.add("Ela foi medida contra o servidor antigo como est\u00e1 em " + skills.relativize(f).toString().replace('\\', '/') + ".");
                    pontos.add(new Ponto(1, "PE\u00c7A DA SKILL ALTERADA: " + nome, d));
                }
            }
        }
        return n;
    }

    /** O comando que copia a camada outra vez, pronto para rodar. O pacote e a pasta saem da c\u00f3pia que o servi\u00e7o tem. */
    static String deNovo(Path original, String raiz, Collection<String> copias) {
        Path script = original.resolve("../../scripts/Camada.java").normalize();
        for (String copia : copias) {
            Matcher m = Pattern.compile("(?m)^package\\s+([\\w.]+)\\s*;").matcher(copia);
            String pasta = m.find() ? m.group(1).replace('.', '/') + "/" : null;
            if (pasta != null && raiz.endsWith("/" + pasta) && Files.exists(script)) {
                return ": java \"" + script + "\" copiar \"" + original + "\" " + m.group(1) + " " + raiz.substring(0, raiz.length() - pasta.length() - 1);
            }
        }
        return " com o Camada.java da skill kraken-rotas-mvc";
    }

    /** A diferen\u00e7a entre a pe\u00e7a da skill e a c\u00f3pia: antes e agora n\u00e3o diriam qual lado \u00e9 qual. */
    static List<String> daSkill(List<String> daSkill, List<String> copia) {
        return diferenca(daSkill, copia).stream().map(x -> x.replaceFirst("^antes: ", "na skill: ").replaceFirst("^agora: ", "neste servi\u00e7o: ")).collect(Collectors.toCollection(ArrayList::new));
    }

    static List<String> semPacote(String s) {
        return s.replace("\r\n", "\n").lines().map(String::strip).filter(x -> !x.isEmpty() && !x.startsWith("package ")).collect(Collectors.toList());
    }

    // --------------------------------------------------------------------- leitura

    static SourcePositions pos;

    static void ler(Lado l) throws IOException {
        List<JavaFileObject> fontes = new ArrayList<>();
        Map<URI, String> nomes = new HashMap<>();
        l.arquivos.forEach((nome, texto) -> {
            if (nome.endsWith(".java")) {
                URI u = URI.create("memoria:///" + fontes.size() + "/A.java");
                nomes.put(u, nome);
                fontes.add(new SimpleJavaFileObject(u, JavaFileObject.Kind.SOURCE) {
                    @Override
                    public CharSequence getCharContent(boolean ignora) {
                        return texto;
                    }
                });
            }
        });
        if (fontes.isEmpty()) {
            return;
        }
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        JavacTask t = (JavacTask) jc.getTask(null, null, d -> { }, List.of("-proc:none"), null, fontes);
        pos = Trees.instance(t).getSourcePositions();
        List<CompilationUnitTree> unidades = new ArrayList<>();
        t.parse().forEach(unidades::add);
        Set<String> repetidas = new HashSet<>();
        for (CompilationUnitTree u : unidades) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree c, Void x) {
                    if (!c.getSimpleName().isEmpty()) {
                        l.tipos.add(c.getSimpleName().toString());
                    }
                    for (Tree m : c.getMembers()) {
                        if (m instanceof VariableTree v && v.getInitializer() != null && (c.getKind() == Tree.Kind.INTERFACE || v.getModifiers().getFlags().contains(Modifier.FINAL))
                                && v.getInitializer().toString().matches("\"[^\"]*\"|-?[\\w.]*\\d[\\w.]*( \\* \\d[\\w.]*)*")) {
                            String n = v.getName().toString();
                            String valor = v.getInitializer().toString();
                            // Duas classes com o mesmo nome e valores diferentes: valem os dois, em ordem. Se um muda, quem usa a constante aparece.
                            l.constantes.merge(c.getSimpleName() + "." + n, valor, (x1, x2) -> Stream.concat(Stream.of(x1.split(" ou ")), Stream.of(x2)).distinct().sorted().collect(Collectors.joining(" ou ")));
                            if (!valor.equals(l.constantes.getOrDefault(n, valor))) {
                                repetidas.add(n);
                            }
                            l.constantes.put(n, valor);
                        }
                    }
                    return super.visitClass(c, x);
                }
            }.scan(u, null);
        }
        repetidas.forEach(l.constantes::remove);
        for (CompilationUnitTree u : unidades) {
            String nome = nomes.get(u.getSourceFile().toUri());
            if (nome.matches("(.*/)?src/(test|it|integration-?[tT]est)/.*")) {
                new DeTeste(l, u, nome).scan(u, null);
            } else {
                new Leitor(l, u, nome).scan(u, null);
            }
        }
    }

    static final Set<String> DA_BORDA = Set.of("Application", "ResourceConfig", "ExceptionMapper", "ContainerRequestFilter", "ContainerResponseFilter", "MessageBodyReader",
            "MessageBodyWriter", "ParamConverter", "ParamConverterProvider", "ReaderInterceptor", "WriterInterceptor", "Feature", "DynamicFeature", "ContextResolver", "HttpServlet",
            "Filter", "OncePerRequestFilter", "HandlerInterceptor", "WebMvcConfigurer", "FiltroDeResposta", "Conversor", "SpringBootServletInitializer", "JacksonJsonProvider");
    static final Set<String> ROTAS = Set.of("GET", "POST", "PUT", "DELETE", "HEAD", "OPTIONS", "PATCH", "Path", "GetMapping", "PostMapping", "PutMapping", "DeleteMapping",
            "PatchMapping", "RequestMapping", "ExceptionHandler", "Bean");
    /** O texto destas anota\u00e7\u00f5es \u00e9 da tecnologia, e a compara\u00e7\u00e3o das respostas j\u00e1 cobre. */
    static final Set<String> DA_TECNOLOGIA = Set.of("Path", "ApplicationPath", "Produces", "Consumes", "GetMapping", "PostMapping", "PutMapping", "DeleteMapping", "PatchMapping",
            "RequestMapping", "Named", "Qualifier", "SuppressWarnings", "Resource", "WebServlet", "WebFilter", "WebListener", "ComponentScan", "SpringBootApplication", "Value",
            "ConfigurationProperties", "EJB", "Generated", "Bean", "Service", "Component", "Repository", "Scope", "Order", "Deprecated", "ContratoLegado", "Conditional",
            "ConditionalOnProperty", "PersistenceContext", "PersistenceUnit", "ResponseStatus", "ExceptionHandler", "RestControllerAdvice", "ControllerAdvice", "EnableScheduling",
            "SafeVarargs", "FunctionalInterface", "Priority", "PreMatching", "NameBinding", "Tag", "Operation", "ApiOperation", "ApiResponse", "Schema", "RestController", "Controller");
    static final Set<String> PARAMETROS = Set.of("QueryParam", "PathParam", "HeaderParam", "CookieParam", "MatrixParam", "FormParam", "RequestParam", "PathVariable",
            "RequestHeader", "CookieValue", "MatrixVariable");
    static final Set<String> VALIDACAO = Set.of("NotNull", "NotEmpty", "NotBlank", "Size", "Min", "Max", "DecimalMin", "DecimalMax", "Digits", "Pattern", "Past", "Future",
            "PastOrPresent", "FutureOrPresent", "Positive", "PositiveOrZero", "Negative", "NegativeOrZero", "Email", "AssertTrue", "AssertFalse", "Null", "Length", "Range", "Valid");
    static final Set<String> COMPORTAMENTO = Set.of("RolesAllowed", "PermitAll", "DenyAll", "RunAs", "Secured", "PreAuthorize", "PostAuthorize", "Asynchronous", "Async", "Schedule",
            "Schedules", "Scheduled", "Lock", "AccessTimeout", "Cacheable", "CacheEvict", "CachePut", "CacheResult", "Retry", "Retryable", "CircuitBreaker", "Timeout");
    static final Set<String> ABRE_TRANSACAO = new HashSet<>(Set.of("Stateless", "Stateful", "MessageDriven", "Transactional"));

    /** Uma anota\u00e7\u00e3o do projeto que leva @Transactional tamb\u00e9m abre transa\u00e7\u00e3o. */
    static void anotacoesProprias(String texto) {
        Matcher m = Pattern.compile("(?s)@Transactional\\b[^;{]*?@interface\\s+(\\w+)").matcher(texto);
        while (m.find()) {
            ABRE_TRANSACAO.add(m.group(1));
        }
    }

    static final Set<String> NAO_SE_DIVIDE = Set.of("SimpleDateFormat", "DateFormat", "DecimalFormat", "NumberFormat", "MessageFormat", "Calendar", "GregorianCalendar", "MessageDigest",
            "Cipher", "Mac", "Signature", "KeyGenerator", "Matcher", "Transformer", "DocumentBuilder", "SAXParser", "XPath", "XMLReader", "Marshaller", "Unmarshaller", "Collator",
            "StringBuilder", "StringBuffer", "Scanner", "Connection", "Statement", "PreparedStatement", "ResultSet");
    static final Set<String> COLECOES = Set.of("ArrayList", "LinkedList", "HashMap", "LinkedHashMap", "TreeMap", "HashSet", "LinkedHashSet", "TreeSet", "ArrayDeque", "PriorityQueue", "WeakHashMap");
    static final Set<String> CLASSE_UNICA = Set.of("RestController", "Controller", "Service", "Component", "Repository", "Configuration", "RestControllerAdvice", "ControllerAdvice");
    static final Set<String> CONTA_DECIMAL = Set.of("divide", "setScale", "round", "pow", "multiply", "remainder", "movePointLeft", "movePointRight", "divideToIntegralValue");
    /** O sinal e o contr\u00e1rio dele. */
    static final Map<Tree.Kind, String[]> LOGICAS = Map.of(Tree.Kind.CONDITIONAL_AND, new String[] {" && ", " || "}, Tree.Kind.CONDITIONAL_OR, new String[] {" || ", " && "},
            Tree.Kind.EQUAL_TO, new String[] {" == ", " != "}, Tree.Kind.NOT_EQUAL_TO, new String[] {" != ", " == "}, Tree.Kind.LESS_THAN, new String[] {" < ", " >= "},
            Tree.Kind.LESS_THAN_EQUAL, new String[] {" <= ", " > "}, Tree.Kind.GREATER_THAN, new String[] {" > ", " <= "}, Tree.Kind.GREATER_THAN_EQUAL, new String[] {" >= ", " < "});
    static final Map<String, Integer> STATUS_DA_EXCECAO = Map.of("BadRequestException", 400, "NotAuthorizedException", 401, "ForbiddenException", 403, "NotFoundException", 404,
            "NotAllowedException", 405, "NotAcceptableException", 406, "NotSupportedException", 415, "InternalServerErrorException", 500, "ServiceUnavailableException", 503);
    static final Map<String, Integer> STATUS = Map.ofEntries(Map.entry("OK", 200), Map.entry("CREATED", 201), Map.entry("ACCEPTED", 202), Map.entry("NO_CONTENT", 204), Map.entry("PARTIAL_CONTENT", 206),
            Map.entry("MOVED_PERMANENTLY", 301), Map.entry("FOUND", 302), Map.entry("SEE_OTHER", 303), Map.entry("NOT_MODIFIED", 304), Map.entry("TEMPORARY_REDIRECT", 307), Map.entry("BAD_REQUEST", 400),
            Map.entry("UNAUTHORIZED", 401), Map.entry("PAYMENT_REQUIRED", 402), Map.entry("FORBIDDEN", 403), Map.entry("NOT_FOUND", 404), Map.entry("METHOD_NOT_ALLOWED", 405), Map.entry("NOT_ACCEPTABLE", 406),
            Map.entry("REQUEST_TIMEOUT", 408), Map.entry("CONFLICT", 409), Map.entry("GONE", 410), Map.entry("PRECONDITION_FAILED", 412), Map.entry("REQUEST_ENTITY_TOO_LARGE", 413), Map.entry("CONTENT_TOO_LARGE", 413),
            Map.entry("UNSUPPORTED_MEDIA_TYPE", 415), Map.entry("UNPROCESSABLE_ENTITY", 422), Map.entry("UNPROCESSABLE_CONTENT", 422), Map.entry("TOO_MANY_REQUESTS", 429), Map.entry("INTERNAL_SERVER_ERROR", 500),
            Map.entry("NOT_IMPLEMENTED", 501), Map.entry("BAD_GATEWAY", 502), Map.entry("SERVICE_UNAVAILABLE", 503), Map.entry("GATEWAY_TIMEOUT", 504));
    static final Set<Tree.Kind> CONTAS = Set.of(Tree.Kind.PLUS, Tree.Kind.MINUS, Tree.Kind.MULTIPLY, Tree.Kind.DIVIDE, Tree.Kind.REMAINDER);

    static String curto(String s) {
        s = s.replaceAll("<.*", "").trim();
        return s.substring(s.lastIndexOf('.') + 1);
    }

    /** Tira o que muda s\u00f3 por causa da tecnologia: pacote, this, forma do getter e construtor antigo de Integer. */
    static String chave(String s) {
        s = mostrar(s).replaceAll("\\bjavax\\.", "jakarta.").replaceAll("\\bthis\\.", "").replaceAll("\\b(Response\\.)?(HttpStatus|Status)\\.", "Status.")
                .replaceAll("\\bBigDecimal\\.ROUND_", "RoundingMode.").replaceAll("\\bnew (Integer|Long|Double|Float|Short|Byte|Boolean|Character)\\(", "$1.valueOf(");
        Matcher m = Pattern.compile("\\.(get|is)([A-Z])(\\w*)\\(\\)").matcher(s);
        s = m.replaceAll(r -> "." + r.group(2).toLowerCase() + r.group(3) + "()");
        s = s.replaceAll("\\bEjbException\\b", "EJBException").replaceAll("\\.first\\(\\)", ".get(0)").replaceAll("\\binstanceof ([\\w.]+) [a-z]\\w*\\b(?!\\s*[.(])", "instanceof $1")
                // O Jackson 3 mudou estas op\u00e7\u00f5es de classe. O nome e o efeito s\u00e3o os mesmos.
                .replaceAll("\\b(SerializationFeature|DeserializationFeature|DateTimeFeature|EnumFeature)\\.(?=[A-Z_]*(DATE|DURATION|TIMESTAMP|TIME_ZONE|ENUM))", "OpcaoDoJackson.")
                .replaceAll("\\bPropertyNamingStrategy\\.", "PropertyNamingStrategies.").replaceAll("\\bCAMEL_CASE_TO_LOWER_CASE_WITH_UNDERSCORES\\b", "SNAKE_CASE")
                .replaceAll("\\bPASCAL_CASE_TO_CAMEL_CASE\\b", "UPPER_CAMEL_CASE");
        while (s.startsWith("(") && fechaNoFim(s)) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    static final Pattern PEDACOS = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"|'(?:[^'\\\\]|\\\\.)*'|\\.?[A-Za-z_]\\w*|(?s).");

    /** Troca nomes soltos. N\u00e3o mexe em texto entre aspas nem em nome que vem depois de um ponto. */
    static String trocarNomes(String s, java.util.function.UnaryOperator<String> novo) {
        StringBuilder r = new StringBuilder();
        PEDACOS.matcher(s).results().map(java.util.regex.MatchResult::group).forEach(g -> r.append(g.matches("[A-Za-z_]\\w*") ? novo.apply(g) : g));
        return r.toString();
    }

    static boolean fechaNoFim(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            n += s.charAt(i) == '(' ? 1 : s.charAt(i) == ')' ? -1 : 0;
            if (n == 0) {
                return i == s.length() - 1;
            }
        }
        return false;
    }

    /** O compilador escreve acento como c\u00f3digo. Aqui ele volta a ser letra. */
    static String mostrar(String s) {
        Matcher m = Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(s);
        return m.replaceAll(r -> Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(r.group(1), 16)))).replaceAll("\\s+", " ").trim();
    }

    static String aspas(String s) {
        s = s.replace("`", "'");
        return "`" + (s.length() > 170 ? s.substring(0, 167) + "..." : s) + "`";
    }

    static class DoLado extends TreePathScanner<Void, Void> {
        final Lado l;
        final CompilationUnitTree u;
        final String arquivo;
        final java.util.ArrayDeque<Classe> classes = new java.util.ArrayDeque<>();

        DoLado(Lado l, CompilationUnitTree u, String arquivo) {
            this.l = l;
            this.u = u;
            this.arquivo = arquivo;
        }

        String onde(Tree t) {
            long p = pos.getStartPosition(u, t);
            return arquivo + ":" + (p < 0 ? "?" : u.getLineMap().getLineNumber(p));
        }

        static String nome(MethodInvocationTree i) {
            ExpressionTree e = i.getMethodSelect();
            return e instanceof MemberSelectTree m ? m.getIdentifier().toString() : e.toString();
        }

        static String atributo(AnnotationTree a, String nome) {
            for (ExpressionTree e : a.getArguments()) {
                if (e instanceof AssignmentTree x) {
                    if (x.getVariable().toString().equals(nome)) {
                        return x.getExpression() instanceof LiteralTree t ? String.valueOf(t.getValue()) : x.getExpression().toString();
                    }
                } else if (nome.equals("value")) {
                    return e instanceof LiteralTree t ? String.valueOf(t.getValue()) : e.toString();
                }
            }
            return null;
        }
    }

    static class Leitor extends DoLado {
        /** Vari\u00e1vel do m\u00e9todo cujo tipo \u00e9 uma classe do projeto. Assim, trocar o nome de r para reserva n\u00e3o conta como mudan\u00e7a. */
        final java.util.ArrayDeque<Map<String, String>> locais = new java.util.ArrayDeque<>(List.of(Map.of()));
        final java.util.ArrayDeque<String> metodo = new java.util.ArrayDeque<>(List.of("campo"));

        Leitor(Lado l, CompilationUnitTree u, String arquivo) {
            super(l, u, arquivo);
        }

        void fato(String tipo, String chave, String valor, Tree t) {
            fato(tipo, chave, null, valor, t);
        }

        void fato(String tipo, String chave, String contraria, String valor, Tree t) {
            l.fatos.add(new Fato(tipo, chave, contraria, mostrar(valor), (classes.isEmpty() ? "" : classes.peek().nome + ".") + metodo.peek(), onde(t)));
        }

        /** A forma que se compara: sem o que \u00e9 da tecnologia, com o valor no lugar da constante e o tipo no lugar da vari\u00e1vel. */
        String forma(String texto) {
            String s = chave(texto);
            Map<String, String> vs = locais.peek();
            Map<String, Set<String>> usados = new HashMap<>();
            trocarNomes(s, n -> {
                if (vs.containsKey(n)) {
                    usados.computeIfAbsent(vs.get(n), k -> new HashSet<>()).add(n);
                }
                return n;
            });
            s = Pattern.compile("\\b([A-Z]\\w*\\.[A-Z][A-Z0-9_]+)\\b").matcher(s).replaceAll(r -> Matcher.quoteReplacement(l.constantes.getOrDefault(r.group(1), r.group(1))));
            String classe = classes.isEmpty() ? "" : classes.peek().nome + ".";
            return trocarNomes(s, n -> vs.containsKey(n) ? usados.get(vs.get(n)).size() == 1 ? vs.get(n) : n
                    : l.constantes.getOrDefault(classe + n, l.constantes.getOrDefault(n, n)));
        }

        /** A condi\u00e7\u00e3o escrita de um jeito s\u00f3. Com negar, sai a contr\u00e1ria dela, para achar o if e o else que trocaram de lugar. */
        String canonica(ExpressionTree e, boolean negar) {
            if (e instanceof ParenthesizedTree p) {
                return canonica(p.getExpression(), negar);
            }
            if (e instanceof UnaryTree n && n.getKind() == Tree.Kind.LOGICAL_COMPLEMENT) {
                return canonica(n.getExpression(), !negar);
            }
            if (e instanceof BinaryTree b && LOGICAS.containsKey(b.getKind())) {
                boolean liga = b.getKind() == Tree.Kind.CONDITIONAL_AND || b.getKind() == Tree.Kind.CONDITIONAL_OR;
                String[] op = LOGICAS.get(b.getKind());
                return liga ? "(" + canonica(b.getLeftOperand(), negar) + op[negar ? 1 : 0] + canonica(b.getRightOperand(), negar) + ")"
                        : forma(b.getLeftOperand().toString()) + op[negar ? 1 : 0] + forma(b.getRightOperand().toString());
            }
            return (negar ? "!" : "") + forma(e.toString());
        }

        @Override
        public Void visitClass(ClassTree c, Void x) {
            Classe k = new Classe();
            k.nome = c.getSimpleName().toString();
            k.onde = onde(c);
            List<Tree> sup = new ArrayList<>(c.getImplementsClause());
            if (c.getExtendsClause() != null) {
                sup.add(c.getExtendsClause());
            }
            sup.forEach(s -> k.supertipos.add(curto(s.toString())));
            for (AnnotationTree a : c.getModifiers().getAnnotations()) {
                k.anotacoes.add(curto(a.getAnnotationType().toString()));
                k.textoDasAnotacoes += a;
            }
            k.transacao = k.anotacoes.stream().anyMatch(ABRE_TRANSACAO::contains)
                    || k.anotacoes.contains("Singleton") && u.getImports().stream().anyMatch(i -> i.getQualifiedIdentifier().toString().matches("(javax|jakarta)\\.ejb\\.(Singleton|\\*)"));
            k.daBorda = k.anotacoes.stream().anyMatch(Set.of("Path", "Provider", "ApplicationPath", "WebServlet", "WebFilter", "RestController", "Controller", "RestControllerAdvice",
                    "ControllerAdvice", "Configuration")::contains) || k.supertipos.stream().anyMatch(DA_BORDA::contains);
            for (Tree m : c.getMembers()) {
                if (m instanceof VariableTree v && v.getType() != null && l.tipos.contains(curto(v.getType().toString())) && !v.getModifiers().getFlags().contains(Modifier.STATIC)) {
                    k.porTipo.put(v.getName().toString(), curto(v.getType().toString()) + "#");
                }
            }
            l.classes.add(k);
            classes.push(k);
            super.visitClass(c, x);
            classes.pop();
            return null;
        }

        @Override
        public Void visitMethod(MethodTree m, Void x) {
            Classe k = classes.peek();
            Set<String> as = new LinkedHashSet<>();
            m.getModifiers().getAnnotations().forEach(a -> as.add(curto(a.getAnnotationType().toString())));
            if (as.contains("Bean") && m.getReturnType() != null) {
                l.beans.add(curto(m.getReturnType().toString()));
            }
            k.transacao |= as.contains("Transactional") || as.contains("TransactionAttribute");
            if (m.getModifiers().getFlags().contains(Modifier.SYNCHRONIZED)) {
                k.travados.add("*");
                fato("trava", "synchronized " + k.nome + "." + m.getName(), "m\u00e9todo synchronized " + m.getName(), m);
            }
            Map<String, String> vs = new HashMap<>(k.porTipo);
            Map<String, String> doMetodo = new HashMap<>();
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitVariable(VariableTree v, Void x) {
                    String n = v.getName().toString();
                    // Par\u00e2metro de lambda e var n\u00e3o dizem o tipo. O nome igual ao da classe basta.
                    String tipo = v.getType() == null || v.getType().toString().equals("var") ? l.tipos.stream().filter(n::equalsIgnoreCase).findFirst().orElse("") : curto(v.getType().toString());
                    vs.put(n, !(l.tipos.contains(tipo) || tipo.endsWith("Exception") || tipo.equals("Throwable")) || doMetodo.containsKey(n) && !doMetodo.get(n).equals(tipo) ? "" : tipo + "#");
                    doMetodo.put(n, tipo);
                    return super.visitVariable(v, x);
                }
            }.scan(getCurrentPath(), null);
            vs.values().removeIf(String::isEmpty);
            locais.push(vs);
            metodo.push(m.getReturnType() == null ? "construtor" : m.getName().toString());
            if (m.getBody() != null) {
                Metodo d = new Metodo();
                d.classe = k.nome;
                d.nome = m.getReturnType() == null ? "construtor" : m.getName().toString();
                d.parametros = m.getParameters().size();
                d.onde = onde(m);
                d.daBorda = k.daBorda || as.stream().anyMatch(ROTAS::contains);
                for (String s : m.getBody().toString().split("\n")) {
                    if (!s.isBlank()) {
                        d.linhas.add(forma(s));
                        d.escritas.add(mostrar(s));
                    }
                }
                d.simples = d.linhas.size() <= 3 && !m.getBody().toString().contains("\"") && !m.getBody().toString().matches("(?s).*(\\?|&&|\\|\\|| [-+*/<>] |==|!=).*");
                k.metodos.add(d);
            }
            super.visitMethod(m, x);
            locais.pop();
            metodo.pop();
            return null;
        }

        /** O m\u00e9todo que est\u00e1 em volta, ou nulo quando \u00e9 campo, construtor ou prepara\u00e7\u00e3o. */
        MethodTree metodoComum() {
            for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
                if (p.getLeaf() instanceof MethodTree m) {
                    boolean prepara = m.getReturnType() == null || m.getModifiers().getAnnotations().stream()
                            .anyMatch(a -> Set.of("PostConstruct", "Autowired", "Inject", "PreDestroy", "Bean").contains(curto(a.getAnnotationType().toString())));
                    return prepara ? null : m;
                }
                if (p.getLeaf() instanceof ClassTree) {
                    return null;
                }
            }
            return null;
        }

        void altera(Tree alvo) {
            String s = alvo.toString().replaceFirst("^this\\.", "");
            if (metodoComum() == null || classes.isEmpty() || !s.matches("\\w+")) {
                return;
            }
            for (TreePath p = getCurrentPath(); p != null && !(p.getLeaf() instanceof ClassTree); p = p.getParentPath()) {
                if (!alvo.toString().startsWith("this.") && declara(p.getLeaf(), s)) {
                    return;
                }
                if (p.getLeaf() instanceof SynchronizedTree) {
                    return;
                }
            }
            classes.peek().alterados.putIfAbsent(s, onde(alvo));
        }

        /** Vari\u00e1vel do m\u00e9todo com o mesmo nome do campo. */
        static boolean declara(Tree t, String nome) {
            List<? extends Tree> dentro = t instanceof MethodTree m ? m.getParameters() : t instanceof BlockTree b ? b.getStatements() : t instanceof LambdaExpressionTree f ? f.getParameters()
                    : t instanceof ForLoopTree g ? g.getInitializer() : t instanceof EnhancedForLoopTree e ? List.of(e.getVariable()) : List.of();
            return dentro.stream().anyMatch(d -> d instanceof VariableTree v && v.getName().contentEquals(nome));
        }

        @Override
        public Void visitAssignment(AssignmentTree a, Void x) {
            if (!(getCurrentPath().getParentPath().getLeaf() instanceof AnnotationTree)) {
                altera(a.getVariable());
            }
            return super.visitAssignment(a, x);
        }

        @Override
        public Void visitCompoundAssignment(CompoundAssignmentTree a, Void x) {
            altera(a.getVariable());
            return super.visitCompoundAssignment(a, x);
        }

        @Override
        public Void visitUnary(UnaryTree t, Void x) {
            if (t.getKind().name().contains("CREMENT")) {
                altera(t.getExpression());
            }
            return super.visitUnary(t, x);
        }

        @Override
        public Void visitVariable(VariableTree v, Void x) {
            Tree pai = getCurrentPath().getParentPath().getLeaf();
            for (AnnotationTree a : v.getModifiers().getAnnotations()) {
                String n = curto(a.getAnnotationType().toString());
                if (PARAMETROS.contains(n)) {
                    String p = atributo(a, "value") != null ? atributo(a, "value") : atributo(a, "name") != null ? atributo(a, "name") : v.getName().toString();
                    l.parametros.putIfAbsent(p.toLowerCase(), "`" + p + "` em " + onde(v));
                    if (n.equals("FormParam")) {
                        l.formulario.putIfAbsent(p, onde(v));
                    } else if (n.equals("QueryParam") || n.equals("RequestParam")) {
                        l.consulta.add(p);
                    }
                }
                if (VALIDACAO.contains(n) && !classes.isEmpty()) {
                    l.validacao.put((pai instanceof MethodTree ? "par\u00e2metro " : classes.peek().nome + ".") + v.getName() + " @" + n + (a.getArguments().isEmpty() ? "" : "(" + chave(a.getArguments().stream().map(Object::toString).sorted().collect(Collectors.joining(", "))) + ")"), onde(v));
                }
            }
            if (pai instanceof ClassTree && !classes.isEmpty()) {
                Set<Modifier> fs = v.getModifiers().getFlags();
                Campo c = new Campo();
                c.nome = v.getName().toString();
                c.tipo = v.getType() == null ? "" : curto(v.getType().toString());
                c.inicio = v.getInitializer() == null ? "" : v.getInitializer().toString();
                c.onde = onde(v);
                c.estatico = fs.contains(Modifier.STATIC);
                c.fixo = fs.contains(Modifier.FINAL);
                c.injetado = v.getModifiers().getAnnotations().stream().anyMatch(a -> Set.of("Autowired", "Inject", "Value", "Resource", "PersistenceContext", "EJB", "Context")
                        .contains(curto(a.getAnnotationType().toString())));
                classes.peek().campos.add(c);
                if (fs.contains(Modifier.VOLATILE)) {
                    fato("trava", "volatile " + c.nome, "campo volatile " + c.nome, v);
                }
            }
            return super.visitVariable(v, x);
        }

        @Override
        public Void visitSynchronized(SynchronizedTree s, Void x) {
            String alvo = s.getExpression().toString().replaceAll("[()]|this\\.", "");
            if (!classes.isEmpty()) {
                classes.peek().travados.add(alvo);
            }
            fato("trava", "synchronized (" + alvo + ")", "synchronized (" + alvo + ")", s);
            return super.visitSynchronized(s, x);
        }

        @Override
        public Void visitAnnotation(AnnotationTree a, Void x) {
            String n = curto(a.getAnnotationType().toString());
            if (n.equals("TransactionAttribute") || n.equals("Transactional")) {
                String jeito = Stream.of("propagation", "value").map(x2 -> atributo(a, x2)).filter(v -> v != null).findFirst().orElse("REQUIRED");
                jeito = curto(jeito);
                if (jeito.matches("REQUIRES_NEW|NOT_SUPPORTED|MANDATORY|NEVER|SUPPORTS")) {
                    fato("anota\u00e7\u00e3o", "transa\u00e7\u00e3o " + jeito + " em " + (classes.isEmpty() ? "" : classes.peek().nome + ".") + metodo.peek(), "@" + n + " com " + jeito, a);
                }
                return super.visitAnnotation(a, x);
            }
            if (COMPORTAMENTO.contains(n)) {
                fato("anota\u00e7\u00e3o", chave(a.toString().replaceAll("@[\\w.]*\\.", "@")), a.toString().replaceAll("@[\\w.]*\\.", "@"), a);
            }
            return DA_TECNOLOGIA.contains(n) || PARAMETROS.contains(n) && atributo(a, "defaultValue") == null || VALIDACAO.contains(n) ? null : super.visitAnnotation(a, x);
        }

        @Override
        public Void visitLiteral(LiteralTree t, Void x) {
            if (t.getValue() instanceof String s && !s.isBlank()) {
                boolean log = false;
                for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
                    log |= p.getLeaf() instanceof MethodInvocationTree i && i.getMethodSelect() instanceof MemberSelectTree m && m.getExpression().toString().matches("(?i)(.*\\.)?_?log(ger)?")
                            && m.getIdentifier().toString().matches("trace|debug|info|warn|warning|error|severe|fine|finer|finest|config|log");
                }
                fato(log ? "log" : "texto", s, '"' + s.replace("\n", "\\n") + '"', t);
            } else if (t.getValue() instanceof Number n) {
                String v = new BigDecimal(n.toString().replaceAll("(?i)nan|infinity", "0")).stripTrailingZeros().toPlainString();
                boolean pedaco = getCurrentPath().getParentPath().getLeaf() instanceof NewArrayTree a && a.getType() != null && a.getType().toString().matches("byte|char");
                if (!v.equals("0") && !v.equals("1") && !pedaco) {
                    fato("n\u00famero", v, v, t);
                }
            }
            return super.visitLiteral(t, x);
        }

        void condicao(ExpressionTree e, Tree onde) {
            if (e != null) {
                fato("condi\u00e7\u00e3o", canonica(e, false), canonica(e, true), chaveCrua(e.toString()), onde);
            }
        }

        static String chaveCrua(String s) {
            s = mostrar(s);
            while (s.startsWith("(") && fechaNoFim(s)) {
                s = s.substring(1, s.length() - 1).trim();
            }
            return s;
        }

        @Override
        public Void visitIf(IfTree i, Void x) {
            condicao(i.getCondition(), i);
            return super.visitIf(i, x);
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree w, Void x) {
            condicao(w.getCondition(), w);
            return super.visitWhileLoop(w, x);
        }

        @Override
        public Void visitForLoop(ForLoopTree f, Void x) {
            condicao(f.getCondition(), f);
            return super.visitForLoop(f, x);
        }

        @Override
        public Void visitConditionalExpression(ConditionalExpressionTree c, Void x) {
            condicao(c.getCondition(), c);
            return super.visitConditionalExpression(c, x);
        }

        @Override
        public Void visitCase(CaseTree c, Void x) {
            c.getExpressions().forEach(e -> fato("condi\u00e7\u00e3o", "case " + forma(e.toString()), "case " + mostrar(e.toString()), c));
            return super.visitCase(c, x);
        }

        @Override
        public Void visitBinary(BinaryTree b, Void x) {
            if (LOGICAS.containsKey(b.getKind()) || CONTAS.contains(b.getKind())) {
                Set<Tree.Kind> familia = LOGICAS.containsKey(b.getKind()) ? LOGICAS.keySet() : CONTAS;
                TreePath p = getCurrentPath().getParentPath();
                boolean topo = true;
                Tree alto = b;
                while (p.getLeaf() instanceof ParenthesizedTree || p.getLeaf().getKind() == Tree.Kind.LOGICAL_COMPLEMENT || familia.contains(p.getLeaf().getKind())) {
                    topo &= !familia.contains(p.getLeaf().getKind());
                    alto = p.getLeaf();
                    p = p.getParentPath();
                }
                Tree dono = p.getLeaf();
                if (familia != CONTAS) {
                    boolean jaContada = dono instanceof IfTree || dono instanceof WhileLoopTree || dono instanceof ForLoopTree || dono instanceof ConditionalExpressionTree c && c.getCondition() == alto;
                    if (topo && !jaContada && alto instanceof ExpressionTree e) {
                        condicao(e, b);
                    }
                } else if (topo && !b.toString().contains("\"")) {
                    fato("conta", forma(b.toString()), chaveCrua(b.toString()), b);
                }
            }
            return super.visitBinary(b, x);
        }

        @Override
        public Void visitThrow(ThrowTree t, Void x) {
            if (t.getExpression() instanceof NewClassTree n) {
                String tipo = curto(n.getIdentifier().toString());
                List<String> fixos = n.getArguments().stream().map(a -> a instanceof LiteralTree || a.toString().matches("(\\w+\\.)?[A-Z][A-Z0-9_]+") ? forma(a.toString()) : "...").toList();
                String s = tipo + "(" + String.join(", ", fixos) + ")";
                if (STATUS_DA_EXCECAO.containsKey(tipo)) {
                    l.status.add(STATUS_DA_EXCECAO.get(tipo));
                } else if (!tipo.equals("RespostaPronta") && !tipo.equals("WebApplicationException")) {
                    fato("exce\u00e7\u00e3o", s, "throw new " + s, t);
                    l.ordem.computeIfAbsent(classes.peek().nome + "." + metodo.peek(), k -> new LinkedHashSet<>()).add(s);
                }
            }
            return super.visitThrow(t, x);
        }

        @Override
        public Void visitCatch(CatchTree c, Void x) {
            String tipos = Stream.of(c.getParameter().getType().toString().split("\\|")).map(s -> chave(curto(s.trim()))).sorted().collect(Collectors.joining(" | "));
            fato("captura", tipos, "catch (" + tipos + ")", c);
            return super.visitCatch(c, x);
        }

        static final Map<String, String> CABECALHO_PRONTO = Map.of("cacheControl", "Cache-Control", "contentType", "Content-Type", "eTag", "ETag", "location", "Location", "created", "Location",
                "lastModified", "Last-Modified", "varyBy", "Vary", "setCacheControl", "Cache-Control", "setContentDisposition", "Content-Disposition", "setContentType", "Content-Type");

        /** No c\u00f3digo novo, HttpHeaders.CACHE_CONTROL e .cacheControl(...) valem como o texto "Cache-Control" do antigo. */
        void cabecalho(String nome, Tree t) {
            if (l.novo && nome != null) {
                fato("texto", nome, '"' + nome + '"', t);
            }
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree m, Void x) {
            String n = m.getIdentifier().toString();
            String dono = curto(m.getExpression().toString());
            if (dono.equals("HttpHeaders") && n.matches("[A-Z][A-Z0-9_]+")) {
                cabecalho(n.equals("ETAG") ? "ETag" : Stream.of(n.toLowerCase().split("_")).map(s -> s.substring(0, 1).toUpperCase() + s.substring(1)).collect(Collectors.joining("-")), m);
            }
            if (n.matches("[A-Z][A-Z0-9_]{2,}") && dono.matches("[A-Z]\\w*") && !Set.of("MediaType", "HttpHeaders", "Priorities", "Ordered", "HttpMethod", "ScopedProxyMode", "RequestMethod",
                    "WebApplicationContext", "ConfigurableBeanFactory", "PersistenceContextType", "ElementType", "RetentionPolicy", "Tipo", "TransactionAttributeType", "Propagation", "TxType").contains(dono)) {
                String s = chave(dono.equals("BigDecimal") && n.startsWith("ROUND_") ? "RoundingMode." + n.substring(6) : dono + "." + n);
                if (s.startsWith("Status.")) {
                    l.status.add(STATUS.getOrDefault(n, 0));
                } else if (!s.matches("BigDecimal\\.(ZERO|ONE|TEN)") && !l.constantes.containsKey(dono + "." + n)) {
                    fato("constante", s, dono + "." + n, m);
                }
            }
            return super.visitMemberSelect(m, x);
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree i, Void x) {
            String n = nome(i);
            cabecalho(CABECALHO_PRONTO.get(n), i);
            if (CONTA_DECIMAL.contains(n) && !i.getArguments().isEmpty()) {
                String s = n + i.getArguments().stream().map(Object::toString).collect(Collectors.joining(", ", "(", ")"));
                fato("conta", forma(s), s, i);
            }
            if (n.toLowerCase().contains("timeout") && !i.getArguments().isEmpty() && !n.startsWith("get")) {
                l.tempos.add(new String[] {milissegundos(i.getArguments(), l.constantes), mostrar(n + i.getArguments().toString().replaceAll("^", "(").replaceAll("$", ")")), onde(i)});
            }
            if (n.matches("setHeader|addHeader|setIntHeader|setDateHeader") && !classes.isEmpty()) {
                classes.peek().mexeEmCabecalho = true;
            }
            if (i.getMethodSelect() instanceof MemberSelectTree m && n.matches("add|addAll|addFirst|addLast|put|putAll|putIfAbsent|merge|compute\\w*|remove\\w*|clear|set|push|pop|poll\\w*|offer\\w*|append|insert|setLength")) {
                altera(m.getExpression());
            }
            return super.visitMethodInvocation(i, x);
        }
    }

    /** Transforma o argumento de um tempo limite em milissegundos. Devolve o pr\u00f3prio texto quando n\u00e3o d\u00e1 para calcular. */
    static String milissegundos(List<? extends ExpressionTree> args, Map<String, String> constantes) {
        String s = args.stream().map(Object::toString).collect(Collectors.joining(", "));
        for (int volta = 0; volta < 3; volta++) {
            Matcher m = Pattern.compile("\\b[A-Za-z_]\\w*\\b").matcher(s);
            s = m.replaceAll(r -> Matcher.quoteReplacement(constantes.getOrDefault(r.group(), r.group())));
        }
        String t = s.replaceAll("[\\s_]|java\\.time\\.|java\\.util\\.concurrent\\.|TimeUnit\\.", "").replaceAll("(\\d)[lL]\\b", "$1");
        Matcher d = Pattern.compile("Duration\\.of(Millis|Seconds|Minutes)\\(([\\d*]+)\\)").matcher(t);
        Matcher u = Pattern.compile("([\\d*]+),(MILLISECONDS|SECONDS|MINUTES)").matcher(t);
        long vezes = 1;
        if (d.matches()) {
            vezes = d.group(1).equals("Millis") ? 1 : d.group(1).equals("Seconds") ? 1000 : 60_000;
            t = d.group(2);
        } else if (u.matches()) {
            vezes = u.group(2).equals("MILLISECONDS") ? 1 : u.group(2).equals("SECONDS") ? 1000 : 60_000;
            t = u.group(1);
        }
        if (!t.matches("\\d+(\\*\\d+)*")) {
            return mostrar(s);
        }
        for (String f : t.split("\\*")) {
            vezes *= Long.parseLong(f);
        }
        return vezes + " ms";
    }

    static class DeTeste extends DoLado {
        Teste atual;
        final boolean junit4;

        DeTeste(Lado l, CompilationUnitTree u, String arquivo) {
            super(l, u, arquivo);
            junit4 = u.getImports().stream().anyMatch(i -> i.getQualifiedIdentifier().toString().matches("org\\.junit\\.(Test|\\*)"));
        }

        @Override
        public Void visitClass(ClassTree c, Void x) {
            Classe k = new Classe();
            k.nome = c.getSimpleName().toString();
            c.getModifiers().getAnnotations().forEach(a -> k.anotacoes.add(curto(a.getAnnotationType().toString())));
            classes.push(k);
            super.visitClass(c, x);
            classes.pop();
            return null;
        }

        @Override
        public Void visitMethod(MethodTree m, Void x) {
            Map<String, AnnotationTree> as = new HashMap<>();
            m.getModifiers().getAnnotations().forEach(a -> as.put(curto(a.getAnnotationType().toString()), a));
            if (as.keySet().stream().noneMatch(Set.of("Test", "ParameterizedTest", "RepeatedTest", "Theory", "TestFactory")::contains)) {
                return super.visitMethod(m, x);
            }
            Teste t = new Teste();
            t.classe = classes.peek().nome;
            t.nome = m.getName().toString();
            t.onde = onde(m);
            t.desligado = Stream.concat(as.keySet().stream(), classes.peek().anotacoes.stream()).anyMatch(a -> a.equals("Ignore") || a.startsWith("Disabled"));
            t.junit4 = junit4 && as.containsKey("Test") || as.values().stream().anyMatch(a -> a.getAnnotationType().toString().equals("org.junit.Test"));
            l.testes.add(t);
            atual = t;
            AnnotationTree teste = as.get("Test");
            if (teste != null && atributo(teste, "expected") != null) {
                t.verificacoes++;
                t.valores.add(curto(atributo(teste, "expected").replace(".class", "")));
            }
            super.visitMethod(m, x);
            atual = null;
            return null;
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree i, Void x) {
            if (atual != null) {
                String n = nome(i);
                if (n.matches("assert\\w+|verify\\w*|fail|expect|expectMessage|is[A-Z]\\w*|has[A-Z]\\w*|contains\\w*|statusCode|body|jsonPath")) {
                    atual.verificacoes++;
                }
            }
            return super.visitMethodInvocation(i, x);
        }

        @Override
        public Void visitLiteral(LiteralTree t, Void x) {
            if (atual != null && t.getValue() != null) {
                atual.valores.add(t.getValue() instanceof Number n ? new BigDecimal(n.toString()).stripTrailingZeros().toPlainString() : String.valueOf(t.getValue()));
            }
            return super.visitLiteral(t, x);
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree m, Void x) {
            if (atual != null && m.getIdentifier().contentEquals("class")) {
                atual.valores.add(curto(m.getExpression().toString()));
            } else if (atual != null && m.getIdentifier().toString().matches("[A-Z][A-Z0-9_]{2,}")) {
                atual.valores.add(m.getIdentifier().toString());
            }
            return super.visitMemberSelect(m, x);
        }
    }

    // ------------------------------------------------------------------ compara\u00e7\u00e3o

    /** M\u00e9todos fora da borda HTTP deviam ser os mesmos. Devolve as linhas que j\u00e1 aparecem na lista, para n\u00e3o repetir. */
    static Set<String> metodos(Lado antes, Lado agora, List<Ponto> pontos, int[] quantos) {
        Map<String, List<Metodo>> novos = agora.classes.stream().flatMap(c -> c.metodos.stream()).collect(Collectors.groupingBy(m -> m.nome + "/" + m.parametros));
        Set<String> mostradas = new HashSet<>();
        List<Ponto> soLog = new ArrayList<>();
        for (Classe c : antes.classes) {
            for (Metodo m : c.metodos) {
                if (m.simples) {
                    continue;
                }
                List<Metodo> pares = daMesmaPasta(m, novos.getOrDefault(m.nome + "/" + m.parametros, List.of()).stream().filter(n -> !m.nome.equals("construtor") || n.classe.equals(m.classe)).toList());
                if (pares.stream().anyMatch(n -> n.linhas.equals(m.linhas))) {
                    quantos[0]++;
                    continue;
                }
                if (m.daBorda) {
                    continue;
                }
                Metodo par = pares.stream().filter(n -> n.classe.equals(m.classe)).findFirst()
                        .orElseGet(() -> pares.stream().max((a, b) -> Double.compare(parecenca(a.linhas, m.linhas), parecenca(b.linhas, m.linhas))).filter(n -> parecenca(n.linhas, m.linhas) > 0.3).orElse(null));
                if (par == null) {
                    quantos[2]++;
                    continue;
                }
                quantos[1]++;
                List<String> d = diferenca(m.linhas, par.linhas, m.escritas, par.escritas);
                mostradas.addAll(m.linhas.stream().filter(s -> !par.linhas.contains(s)).toList());
                boolean log = !d.isEmpty() && d.stream().allMatch(s -> s.matches("(?i)(antes|agora): `(\\w+\\.)?_?log(ger)?\\..*"));
                if (d.isEmpty()) {
                    d.add("As linhas s\u00e3o as mesmas, e a ordem ou o que fica dentro de cada bloco mudou.");
                }
                (log ? soLog : pontos).add(new Ponto(log ? 5 : 2, (log ? "LOG MUDOU: " : "M\u00c9TODO MUDOU: ") + m.curto() + ", antes em " + m.onde + ", agora em " + par.onde, d));
            }
        }
        pontos.addAll(soLog);
        return mostradas;
    }

    /** Com duas classes de mesmo nome, como v1.Regra e v2.Regra, o par \u00e9 a que tem mais pastas em comum com a antiga. */
    static List<Metodo> daMesmaPasta(Metodo m, List<Metodo> pares) {
        List<Metodo> iguais = pares.stream().filter(n -> n.classe.equals(m.classe)).toList();
        if (iguais.stream().map(n -> n.onde.replaceFirst(":\\d+$", "")).distinct().count() < 2) {
            return pares;
        }
        int maior = iguais.stream().mapToInt(n -> pastasEmComum(m, n)).max().orElse(0);
        return pares.stream().filter(n -> !n.classe.equals(m.classe) || pastasEmComum(m, n) == maior).toList();
    }

    static int pastasEmComum(Metodo a, Metodo b) {
        Set<String> s = new HashSet<>(List.of(a.onde.replaceFirst(":\\d+$", "").split("/")));
        s.retainAll(Set.copyOf(List.of(b.onde.replaceFirst(":\\d+$", "").split("/"))));
        return s.size();
    }

    static double parecenca(Collection<String> a, Collection<String> b) {
        Set<String> comum = new HashSet<>(a);
        comum.retainAll(new HashSet<>(b));
        return a.isEmpty() || b.isEmpty() ? 0 : 2.0 * comum.size() / (new HashSet<>(a).size() + new HashSet<>(b).size());
    }

    static List<String> diferenca(List<String> a, List<String> b) {
        return diferenca(a, b, a, b);
    }

    /** As linhas que sa\u00edram e as que entraram, na ordem, sem as chaves soltas. Compara a e b, e mostra como est\u00e3o escritas. */
    static List<String> diferenca(List<String> a, List<String> b, List<String> escritaA, List<String> escritaB) {
        int[][] t = new int[a.size() + 1][b.size() + 1];
        for (int i = a.size() - 1; i >= 0; i--) {
            for (int j = b.size() - 1; j >= 0; j--) {
                t[i][j] = a.get(i).equals(b.get(j)) ? t[i + 1][j + 1] + 1 : Math.max(t[i + 1][j], t[i][j + 1]);
            }
        }
        List<String> d = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < a.size() || j < b.size()) {
            if (i < a.size() && j < b.size() && a.get(i).equals(b.get(j))) {
                i++;
                j++;
            } else if (j < b.size() && (i == a.size() || t[i][j + 1] > t[i + 1][j])) {
                d.add("agora: " + comValores(escritaB.get(j), escritaA, b.get(j++)));
            } else {
                d.add("antes: " + comValores(escritaA.get(i), escritaB, a.get(i++)));
            }
        }
        d.removeIf(s -> s.matches("(antes|agora): `[{}\\s]*`"));
        if (d.size() > 12) {
            int resto = d.size() - 12;
            d = new ArrayList<>(d.subList(0, 12));
            d.add("e mais " + resto + " linhas");
        }
        return d;
    }

    /** A linha est\u00e1 escrita igual dos dois lados, e o que mudou foi o valor de uma constante: sem o valor, o ponto n\u00e3o diz nada. */
    static String comValores(String escrita, List<String> outroLado, String comOsValores) {
        return aspas(escrita) + (outroLado.contains(escrita) && !escrita.equals(comOsValores) ? ", que com os valores \u00e9 " + aspas(comOsValores) : "");
    }

    /** O que falha calado: compila, sobe, responde 200 e s\u00f3 aparece com chamadas ao mesmo tempo ou em um caso raro. */
    static void caladas(Lado antes, Lado agora, boolean temCamada, List<Ponto> pontos) {
        Map<String, Campo> antigos = new HashMap<>();
        antes.classes.forEach(c -> c.campos.forEach(f -> antigos.put(f.tipo + " " + f.nome, c.travados.contains(f.nome) || c.travados.contains("*") ? null : f)));
        Set<String> jaDivididos = new HashSet<>();
        antes.classes.forEach(c -> c.campos.forEach(f -> {
            if ((f.estatico || c.anotacoes.stream().anyMatch(Set.of("ApplicationScoped", "Singleton", "WebServlet", "WebFilter", "Provider")::contains)) && !c.travados.contains(f.nome) && !c.travados.contains("*")) {
                jaDivididos.add(c.nome + "." + f.nome);
            }
        }));
        for (Classe c : agora.classes) {
            boolean unica = (c.anotacoes.stream().anyMatch(CLASSE_UNICA::contains) || agora.beans.contains(c.nome))
                    && !c.textoDasAnotacoes.matches("(?s).*(RequestScope|SessionScope|Scope\\([^)]*(request|session|prototype|SCOPE_REQUEST|SCOPE_PROTOTYPE|SCOPE_SESSION)).*")
                    && !c.anotacoes.contains("ConfigurationProperties");
            for (Campo f : c.campos) {
                boolean dividido = f.estatico || unica;
                String tipo = f.inicio.startsWith("new ") ? curto(f.inicio.substring(4).replaceAll("[(<].*", "")) : f.tipo;
                boolean travado = c.travados.contains(f.nome) || c.travados.contains("*");
                if (dividido && !travado && !f.injetado && (NAO_SE_DIVIDE.contains(f.tipo) || NAO_SE_DIVIDE.contains(tipo))) {
                    boolean jaEra = antigos.containsKey(f.tipo + " " + f.nome) && antigos.get(f.tipo + " " + f.nome) != null && antigos.get(f.tipo + " " + f.nome).estatico;
                    pontos.add(new Ponto(1, "OBJETO QUE N\u00c3O SE DIVIDE entre chamadas: " + f.tipo + " " + f.nome + ", em " + f.onde, List.of(jaEra
                            ? "O antigo j\u00e1 era assim, sem trava. Com chamadas ao mesmo tempo o valor pode sair trocado: registre em duvidas.md."
                            : "Com chamadas ao mesmo tempo, o valor sai trocado ou a chamada falha. Crie o objeto dentro do m\u00e9todo, ou use a classe de java.time.")));
                } else if (jaDivididos.contains(c.nome + "." + f.nome)) {
                    continue;
                } else if (dividido && !travado && !f.fixo && !f.injetado && c.alterados.containsKey(f.nome)) {
                    pontos.add(new Ponto(1, "CAMPO DIVIDIDO entre chamadas: " + c.nome + "." + f.nome + ", trocado em " + c.alterados.get(f.nome),
                            List.of("A classe \u00e9 uma s\u00f3 para todas as chamadas. O valor de um consumidor aparece na resposta de outro. Passe o valor por vari\u00e1vel ou par\u00e2metro.")));
                } else if (dividido && !travado && COLECOES.contains(tipo) && c.alterados.containsKey(f.nome)) {
                    pontos.add(new Ponto(1, "COLE\u00c7\u00c3O DIVIDIDA entre chamadas: " + tipo + " " + f.nome + " de " + c.nome + ", alterada em " + c.alterados.get(f.nome),
                            List.of("Duas chamadas ao mesmo tempo podem perder dado. Compare com o que o antigo usava.")));
                }
            }
            if (!temCamada) {
                continue;
            }
            if ((c.anotacoes.contains("RestController") || c.anotacoes.contains("Controller")) && !c.anotacoes.contains("ContratoLegado")) {
                pontos.add(new Ponto(1, "CONTROLLER SEM @ContratoLegado: " + c.nome + ", em " + c.onde, List.of("Sem ela, a camada n\u00e3o atende essas rotas. Erros, par\u00e2metros, download e negocia\u00e7\u00e3o saem do jeito do Spring.")));
            }
            if (c.mexeEmCabecalho && !c.supertipos.contains("FiltroDeResposta") && c.supertipos.stream().anyMatch(Set.of("Filter", "OncePerRequestFilter", "HandlerInterceptor", "ResponseBodyAdvice")::contains)
                    && antes.classes.stream().anyMatch(a -> a.supertipos.contains("ContainerResponseFilter"))) {
                pontos.add(new Ponto(1, "FILTRO DE RESPOSTA FORA DA CAMADA: " + c.nome + ", em " + c.onde, List.of("O antigo n\u00e3o punha o cabe\u00e7alho em toda resposta. Estenda FiltroDeResposta, ou prove com um caso de rota que n\u00e3o existe e outro de erro 500 (F32).")));
            }
        }
        if (temCamada) {
            antes.formulario.forEach((p, onde) -> {
                if (agora.consulta.contains(p) && !antes.consulta.contains(p)) {
                    pontos.add(new Ponto(1, "CAMPO DE FORMUL\u00c1RIO LIDO COM @RequestParam: `" + p + "`, antes em " + onde, List.of("O @RequestParam tamb\u00e9m aceita o valor na URL e troca o erro de campo inv\u00e1lido. Use @Formulario (A12).")));
                }
            });
        }
        antes.parametros.forEach((p, onde) -> {
            if (!agora.parametros.containsKey(p) && agora.arquivos.values().stream().noneMatch(t -> t.toLowerCase().contains('"' + p + '"'))) {
                pontos.add(new Ponto(1, "PAR\u00c2METRO QUE SUMIU: " + onde, List.of("Nenhum par\u00e2metro de agora tem esse nome. Quem manda o valor passa a ser ignorado, sem erro.")));
            }
        });
        for (Classe c : antes.classes) {
            if (c.transacao && agora.classes.stream().anyMatch(n -> !n.transacao && (n.nome.equals(c.nome) || n.metodos.stream().anyMatch(m -> c.metodos.stream().anyMatch(o -> !o.simples && o.nome.equals(m.nome) && !o.nome.equals("construtor")))))
                    && agora.classes.stream().noneMatch(n -> n.transacao && (n.nome.equals(c.nome) || n.metodos.stream().anyMatch(m -> c.metodos.stream().anyMatch(o -> !o.simples && o.nome.equals(m.nome)))))) {
                pontos.add(new Ponto(1, "TRANSA\u00c7\u00c3O QUE SUMIU: " + c.nome + ", em " + c.onde, List.of("O servidor abria a transa\u00e7\u00e3o sozinho. Sem @Transactional, o que foi gravado antes de um erro fica no banco.")));
            }
        }
    }

    /** T\u00edtulo com um item, t\u00edtulo com v\u00e1rios e grupo. */
    static final Map<String, String[]> TITULOS = new LinkedHashMap<>();

    static {
        TITULOS.put("condi\u00e7\u00e3o", new String[] {"CONDI\u00c7\u00c3O QUE SUMIU", "CONDI\u00c7\u00d5ES QUE SUMIRAM"});
        TITULOS.put("conta", new String[] {"CONTA QUE SUMIU", "CONTAS QUE SUMIRAM"});
        TITULOS.put("exce\u00e7\u00e3o", new String[] {"ERRO QUE SUMIU", "ERROS QUE SUMIRAM"});
        TITULOS.put("n\u00famero", new String[] {"N\u00daMERO QUE SUMIU", "N\u00daMEROS QUE SUMIRAM"});
        TITULOS.put("texto", new String[] {"TEXTO QUE SUMIU", "TEXTOS QUE SUMIRAM"});
        TITULOS.put("constante", new String[] {"CONSTANTE QUE SUMIU", "CONSTANTES QUE SUMIRAM"});
        TITULOS.put("captura", new String[] {"TRATAMENTO DE ERRO QUE SUMIU", "TRATAMENTOS DE ERRO QUE SUMIRAM"});
        TITULOS.put("anota\u00e7\u00e3o", new String[] {"ANOTA\u00c7\u00c3O QUE SUMIU", "ANOTA\u00c7\u00d5ES QUE SUMIRAM"});
        TITULOS.put("log", new String[] {"TEXTO DE LOG QUE SUMIU", "TEXTOS DE LOG QUE SUMIRAM"});
    }

    /** Condi\u00e7\u00e3o, erro e anota\u00e7\u00e3o valem um ponto cada. Texto, n\u00famero, conta e constante ficam juntos por m\u00e9todo, porque costumam mudar juntos. */
    static final Set<String> UM_POR_UM = Set.of("condi\u00e7\u00e3o", "exce\u00e7\u00e3o", "captura", "anota\u00e7\u00e3o");

    /** O que muda para quem chama quando o m\u00e9todo perde o jeito pr\u00f3prio de lidar com a transa\u00e7\u00e3o. */
    static final Map<String, String> TRANSACAO_PROPRIA = Map.of(
            "REQUIRES_NEW", "O que este m\u00e9todo gravava ficava no banco mesmo quando a chamada terminava em erro. Agora some junto com o erro. Prove com uma chamada que grava e depois falha.",
            "NOT_SUPPORTED", "Este m\u00e9todo rodava fora da transa\u00e7\u00e3o, e cada grava\u00e7\u00e3o dele ficava no banco. Agora um erro desfaz todas, ou derruba a chamada. Prove com uma chamada em que s\u00f3 uma parte falha.");

    static void fatos(Lado antes, Lado agora, Set<String> mostradas, List<Ponto> pontos) {
        List<String> jaMostradas = new ArrayList<>(mostradas);
        List<String> invertidas = new ArrayList<>();
        Set<String> usadas = new HashSet<>();
        for (String tipo : TITULOS.keySet()) {
            Map<String, Fato> a = primeiros(antes, tipo);
            Map<String, Fato> b = primeiros(agora, tipo);
            List<Fato> soAgora = new ArrayList<>(b.values().stream().filter(f -> !a.containsKey(f.chave)).toList());
            Map<String, List<Fato>> sumiram = new LinkedHashMap<>();
            for (Fato f : a.values()) {
                if (b.containsKey(f.chave)) {
                    continue;
                }
                if (f.contraria != null && b.containsKey(f.contraria)) {
                    Fato n = b.get(f.contraria);
                    invertidas.add("antes " + aspas(f.valor) + " em " + f.onde + ", agora " + aspas(n.valor) + " em " + n.onde);
                    soAgora.remove(n);
                    jaMostradas.add(f.chave);
                    continue;
                }
                String trecho = tipo.equals("texto") || tipo.equals("log") ? f.valor : tipo.equals("exce\u00e7\u00e3o") ? f.chave.replaceFirst("\\.\\.\\..*", "") : f.chave;
                if (jaMostradas.stream().anyMatch(s -> s.contains(trecho)) || tipo.equals("captura") && DO_JAXRS.contains(f.chave)
                        || tipo.equals("texto") && f.valor.startsWith("\"java:") || tipo.equals("n\u00famero") && daFaixa(f.chave) && agora.status.contains(Integer.parseInt(f.chave))) {
                    continue;
                }
                sumiram.computeIfAbsent(UM_POR_UM.contains(tipo) ? f.chave : f.metodo, k -> new ArrayList<>()).add(f);
                if (tipo.equals("condi\u00e7\u00e3o") || tipo.equals("conta") || tipo.equals("exce\u00e7\u00e3o")) {
                    jaMostradas.add(f.chave);
                }
            }
            for (List<Fato> fs : sumiram.values()) {
                List<String> d = new ArrayList<>();
                for (Fato f : fs) {
                    String par = soAgora.stream().max((x, y) -> Double.compare(semelhanca(f.chave, x.chave), semelhanca(f.chave, y.chave))).filter(x -> semelhanca(f.chave, x.chave) >= 0.4)
                            .map(x -> {
                                usadas.add(x.chave);
                                return "parecido agora: " + aspas(x.valor) + " em " + x.onde;
                            }).orElse(null);
                    if (fs.size() > 1) {
                        d.add(aspas(f.valor) + " em " + f.onde.replaceFirst(".*:", "linha ") + (par == null ? "" : ", " + par));
                    } else if (par != null) {
                        d.add(par);
                    }
                }
                Fato f = fs.get(0);
                if (tipo.equals("anota\u00e7\u00e3o")) {
                    TRANSACAO_PROPRIA.forEach((jeito, efeito) -> {
                        if (f.valor.endsWith(" com " + jeito)) {
                            d.add(efeito);
                        }
                    });
                }
                pontos.add(new Ponto(tipo.equals("log") ? 5 : 2, fs.size() == 1 ? TITULOS.get(tipo)[0] + ": " + aspas(f.valor) + ", antes em " + f.onde
                        : TITULOS.get(tipo)[1] + " de " + f.metodo + ", antes em " + f.onde.replaceFirst(":.*", ""), d));
            }
            if (tipo.equals("condi\u00e7\u00e3o") || tipo.equals("exce\u00e7\u00e3o") || tipo.equals("n\u00famero")) {
                String nome = tipo.equals("condi\u00e7\u00e3o") ? "CONDI\u00c7\u00c3O NOVA" : tipo.equals("exce\u00e7\u00e3o") ? "ERRO NOVO" : "N\u00daMERO NOVO";
                for (Fato f : soAgora) {
                    if (!usadas.contains(f.chave) && pontos.stream().noneMatch(p -> p.linhas.stream().anyMatch(s -> s.contains(f.valor))) && !(tipo.equals("n\u00famero") && daFaixa(f.chave) && antes.status.contains(Integer.parseInt(f.chave)))) {
                        pontos.add(new Ponto(3, nome + ": " + aspas(f.valor) + " em " + f.onde, List.of()));
                    }
                }
            }
        }
        if (!invertidas.isEmpty()) {
            invertidas.add(0, "S\u00e3o as mesmas condi\u00e7\u00f5es, negadas. Confira s\u00f3 se o que fica dentro do if e do else trocou junto.");
            pontos.add(new Ponto(3, "CONDI\u00c7\u00d5ES ESCRITAS AO CONTR\u00c1RIO: " + (invertidas.size() - 1), invertidas));
        }
        Set<Integer> status = new TreeSet<>(antes.status);
        status.removeAll(agora.status);
        status.removeIf(s -> s == 0 || primeiros(agora, "n\u00famero").containsKey(String.valueOf(s)));
        if (!status.isEmpty()) {
            pontos.add(new Ponto(2, "STATUS QUE O C\u00d3DIGO N\u00c3O DEVOLVE MAIS: " + status, List.of("Procure no antigo de onde ele sa\u00eda. Se a camada de compatibilidade responde por ele, diga em qual caso isso foi conferido.")));
        }
        ordem(antes, agora, pontos);
        antes.validacao.forEach((v, onde) -> {
            if (!agora.validacao.containsKey(v)) {
                pontos.add(new Ponto(2, "VALIDA\u00c7\u00c3O QUE SUMIU: " + aspas(v) + ", antes em " + onde, List.of()));
            }
        });
        agora.validacao.forEach((v, onde) -> {
            if (!antes.validacao.containsKey(v)) {
                pontos.add(new Ponto(2, "VALIDA\u00c7\u00c3O NOVA: " + aspas(v) + " em " + onde, List.of("Pedido que o antigo aceitava passa a ser recusado.")));
            }
        });
    }

    static final Set<String> DO_JAXRS = Set.of("WebApplicationException", "ProcessingException", "NamingException", "ClientErrorException", "ServerErrorException");

    /** N\u00famero que pode ser status HTTP. */
    static boolean daFaixa(String s) {
        return s.matches("[2-5]\\d\\d");
    }

    /** Quando dois erros valem ao mesmo tempo, quem chama recebe o primeiro. Trocar a ordem troca a resposta. */
    static void ordem(Lado antes, Lado agora, List<Ponto> pontos) {
        antes.ordem.forEach((metodo, erros) -> agora.ordem.forEach((novo, deAgora) -> {
            List<String> a = erros.stream().filter(deAgora::contains).toList();
            List<String> b = deAgora.stream().filter(erros::contains).toList();
            if (a.size() > 1 && !a.equals(b)) {
                pontos.add(new Ponto(2, "ORDEM DOS ERROS MUDOU: " + metodo + " e " + novo, List.of("antes: " + a.stream().map(Mudancas::aspas).collect(Collectors.joining(", ")),
                        "agora: " + b.stream().map(Mudancas::aspas).collect(Collectors.joining(", ")))));
            }
        }));
    }

    static Map<String, Fato> primeiros(Lado l, String tipo) {
        Map<String, Fato> m = new LinkedHashMap<>();
        l.fatos.stream().filter(f -> f.tipo.equals(tipo)).forEach(f -> m.putIfAbsent(f.chave, f));
        return m;
    }

    static double semelhanca(String a, String b) {
        return parecenca(palavras(a), palavras(b));
    }

    static List<String> palavras(String s) {
        return Pattern.compile("[\\p{L}\\p{N}_]+").matcher(s).results().map(r -> r.group().toLowerCase()).collect(Collectors.toList());
    }

    static void tempos(Lado antes, Lado agora, List<Ponto> pontos) {
        for (Lado l : List.of(antes, agora)) {
            l.arquivos.forEach((nome, t) -> {
                if (nome.endsWith(".properties")) {
                    t.lines().filter(s -> s.matches("(?i)\\s*[\\w.\\-]*time-?out[\\w.\\-]*\\s*[=:].*") && !s.contains("shutdown")).forEach(s -> l.tempos.add(new String[] {s.replaceFirst(".*?[=:]", "").trim(), s.trim(), nome}));
                } else if (nome.endsWith(".xml") && !nome.endsWith("pom.xml")) {
                    Matcher m = Pattern.compile("(?i)\\b(\\w*timeout)\\s*=\\s*\"([^\"]*)\"").matcher(t);
                    while (m.find()) {
                        l.tempos.add(new String[] {m.group(2), m.group(), nome});
                    }
                }
            });
        }
        // O que o servidor aceita de quem chama n\u00e3o tem par no c\u00f3digo antigo: era o padr\u00e3o dele.
        // O arquivo do servidor antigo, se continua na pasta, n\u00e3o vale como prova do novo.
        List<String[]> a = new ArrayList<>(antes.tempos.stream().filter(t -> !t[1].startsWith("server.")).toList());
        List<String[]> b = new ArrayList<>(agora.tempos.stream().filter(t -> !t[1].startsWith("server.") && !t[2].endsWith(".xml")).toList());
        // Quem tem par com o mesmo valor sai da lista, para n\u00e3o esconder quem n\u00e3o tem.
        a.removeIf(t -> {
            String[] par = b.stream().filter(x -> emMilissegundos(x[0], x[2]).equals(emMilissegundos(t[0], t[2]))).findFirst().orElse(null);
            return par != null && b.remove(par);
        });
        if (!a.isEmpty() || !b.isEmpty()) {
            List<String> d = new ArrayList<>();
            a.forEach(t -> d.add("antes: " + aspas(t[1]) + " = " + t[0] + ", em " + t[2]));
            b.forEach(t -> d.add("agora: " + aspas(t[1]) + " = " + t[0] + ", em " + t[2]));
            d.add("Tempo limite maior segura quem chama. Menor corta uma chamada que hoje d\u00e1 certo.");
            pontos.add(new Ponto(4, "TEMPO LIMITE DIFERENTE", d));
        }
    }

    /** "5s", "1m30s" e "500ms" viram milissegundos. N\u00famero sem unidade vale segundo no server.xml e milissegundo no resto. */
    static String emMilissegundos(String valor, String arquivo) {
        String v = valor.replace(" ", "").toLowerCase();
        if (v.matches("\\d+")) {
            return arquivo.endsWith(".xml") ? v + "000" : v;
        }
        if (!v.matches("(\\d+(ms|s|m|h))+")) {
            return valor;
        }
        long total = 0;
        Matcher m = Pattern.compile("(\\d+)(ms|s|m|h)").matcher(v);
        while (m.find()) {
            total += Long.parseLong(m.group(1)) * switch (m.group(2)) {
                case "ms" -> 1;
                case "s" -> 1000;
                case "m" -> 60_000;
                default -> 3_600_000;
            };
        }
        return String.valueOf(total);
    }

    static void travas(Lado antes, Lado agora, List<Ponto> pontos) {
        Set<String> b = primeiros(agora, "trava").keySet();
        for (Fato f : primeiros(antes, "trava").values()) {
            if (!b.contains(f.chave)) {
                pontos.add(new Ponto(4, "TRAVA QUE SUMIU: " + aspas(f.valor) + ", antes em " + f.onde, List.of("Ela protegia algo de chamadas ao mesmo tempo. Diga o que protege agora, ou por que n\u00e3o precisa mais.")));
            }
        }
    }

    static void testes(Lado antes, Lado agora, List<Ponto> pontos) {
        Map<String, Teste> novos = new HashMap<>();
        agora.testes.forEach(t -> novos.putIfAbsent(t.nome, t));
        agora.testes.forEach(t -> novos.put(t.classe + "." + t.nome, t));
        for (Teste t : antes.testes) {
            Teste n = novos.getOrDefault(t.classe + "." + t.nome, novos.get(t.nome));
            if (n == null) {
                pontos.add(new Ponto(4, "TESTE QUE SUMIU: " + t.classe + "." + t.nome + ", antes em " + t.onde, List.of()));
                continue;
            }
            if (n.desligado && !t.desligado) {
                pontos.add(new Ponto(4, "TESTE DESLIGADO: " + n.classe + "." + n.nome + ", em " + n.onde, List.of()));
            }
            List<String> faltam = t.valores.stream().filter(v -> !n.valores.contains(v) && !v.isBlank()).toList();
            if (n.verificacoes < t.verificacoes || !faltam.isEmpty()) {
                List<String> d = new ArrayList<>();
                if (n.verificacoes < t.verificacoes) {
                    d.add("antes, " + t.verificacoes + " verifica\u00e7\u00f5es; agora, " + n.verificacoes);
                }
                if (!faltam.isEmpty()) {
                    d.add("valores que o teste conferia ou usava e n\u00e3o aparecem mais: " + faltam.stream().map(Mudancas::aspas).limit(6).collect(Collectors.joining(", ")));
                }
                pontos.add(new Ponto(4, "TESTE ENFRAQUECIDO: " + n.classe + "." + n.nome + ", em " + n.onde, d));
            }
        }
        List<Teste> parados = agora.testes.stream().filter(t -> t.junit4).toList();
        if (!parados.isEmpty() && agora.arquivos.values().stream().noneMatch(t -> t.contains("junit-vintage-engine"))) {
            pontos.add(new Ponto(4, "TESTE QUE N\u00c3O RODA: " + parados.size() + (parados.size() == 1 ? " teste" : " testes") + " do JUnit 4, como " + parados.get(0).classe + "." + parados.get(0).nome + ", em " + parados.get(0).onde,
                    List.of("O JUnit do Spring Boot 4 n\u00e3o procura por ele, e o build passa sem dizer nada. Use org.junit.jupiter.api.Test")));
        }
        Pattern pula = Pattern.compile("<(skipTests|skip|maven\\.test\\.skip|testFailureIgnore|maven\\.test\\.failure\\.ignore)>\\s*true");
        agora.arquivos.forEach((nome, t) -> {
            Matcher m = pula.matcher(t);
            if (nome.endsWith("pom.xml") && m.find() && !pula.matcher(antes.arquivos.getOrDefault(nome, "")).find()) {
                pontos.add(new Ponto(4, "BUILD QUE PULA TESTE: " + m.group(1) + ", em " + nome, List.of()));
            }
        });
    }

    /** O tamanho do pool e o isolamento ficavam no servidor. No Spring eles t\u00eam outro nome e outro padr\u00e3o. */
    static void configuracao(Lado antes, Lado agora, List<Ponto> pontos) {
        Set<String> a = new TreeSet<>();
        antes.arquivos.forEach((nome, t) -> {
            if (nome.endsWith(".xml") && !nome.endsWith("pom.xml")) {
                Matcher m = Pattern.compile("\\b(maxPoolSize|minPoolSize|maxIdleTime|agedTimeout|reapTime|isolationLevel|statementCacheSize|maxConnections|maxThreads|coreThreads|maxKeepAliveRequests)\\s*=\\s*\"([^\"]*)\"").matcher(t);
                while (m.find()) {
                    a.add(m.group(1) + "=" + m.group(2));
                }
            }
        });
        if (a.isEmpty()) {
            return;
        }
        List<String> d = new ArrayList<>();
        agora.arquivos.forEach((nome, t) -> {
            if (nome.matches(".*\\.(properties|ya?ml)")) {
                t.lines().filter(s -> s.matches("(?i).*(maximum-pool-size|minimum-idle|idle-timeout|max-lifetime|transaction-isolation|threads\\.max|max-connections|max-keep-alive|threads:).*")).forEach(s -> d.add("agora: " + aspas(s.trim()) + " em " + nome));
            }
        });
        String juntas = String.join(" ", d);
        Map<String, String> pares = Map.of("maxPoolSize", "maximum-pool-size", "minPoolSize", "minimum-idle", "isolationLevel", "transaction-isolation");
        if (a.stream().allMatch(s -> pares.containsKey(s.replaceFirst("=.*", "")) && Pattern.compile("\\b" + pares.get(s.replaceFirst("=.*", "")) + "\\s*[=:]\\s*" + Pattern.quote(s.replaceFirst(".*?=", "")) + "\\b").matcher(juntas).find())) {
            return;
        }
        if (d.isEmpty()) {
            d.add("agora: nenhuma chave de pool, isolamento ou threads nos arquivos do Spring. Vale o padr\u00e3o dele, que \u00e9 outro.");
        }
        d.add(0, "antes: " + aspas(String.join(", ", a)));
        pontos.add(new Ponto(4, "CONFIGURA\u00c7\u00c3O DO SERVIDOR QUE PRECISA DE PAR", d));
    }

    /** Op\u00e7\u00e3o da JVM e vari\u00e1vel de ambiente que o servidor lia. No teste elas v\u00eam na linha de comando, e a falta s\u00f3 aparece em produ\u00e7\u00e3o. */
    static void doServidor(Lado antes, Lado agora, List<Ponto> pontos) {
        // O arquivo do servidor antigo pode continuar na pasta. Ele n\u00e3o vale como prova de que o novo tem a op\u00e7\u00e3o.
        String tudo = agora.arquivos.entrySet().stream().filter(e -> !e.getKey().matches("(.*/)?(jvm\\.options|server\\.env|bootstrap\\.properties|server\\.xml)")
                && !(e.getKey().contains("Dockerfile") && e.getValue().equals(antes.arquivos.get(e.getKey())))).map(Map.Entry::getValue).collect(Collectors.joining("\n"));
        antes.arquivos.forEach((nome, t) -> {
            if (nome.endsWith("jvm.options") || nome.contains("Dockerfile") || nome.endsWith("server.env")) {
                Matcher m = Pattern.compile("(?m)(?<!#.{0,80})(-D([\\w.\\-]+)=(\"[^\"]*\"|\\S+)|\\bTZ[= ]\\s*([\\w/]+))").matcher(t);
                while (m.find()) {
                    String chave = m.group(2) == null ? "user.timezone" : m.group(2);
                    String valor = m.group(2) == null ? m.group(4) : m.group(3).replace("\"", "");
                    boolean tem = chave.equals("user.timezone") ? tudo.contains(valor)
                            : chave.matches("user\\.(language|country|region)") ? tudo.contains(chave + "=" + valor) || tudo.contains("Locale.setDefault(")
                            : chave.equals("file.encoding") ? valor.equalsIgnoreCase("UTF-8") || tudo.contains(valor) : tudo.contains(chave);
                    if (!tem && !chave.matches("(com\\.ibm|was|wlp|org\\.osgi)\\..*")) {
                        pontos.add(new Ponto(4, "OP\u00c7\u00c3O DA JVM QUE SUMIU: " + aspas(m.group(1)) + ", antes em " + nome, List.of(chave.startsWith("user.")
                                ? "Fuso e idioma mudam data, n\u00famero e moeda na resposta. No teste a op\u00e7\u00e3o vem na linha de comando, e a compara\u00e7\u00e3o passa. Fixe no main ou no ENTRYPOINT."
                                : "Nada na pasta tem essa op\u00e7\u00e3o. Diga onde ela ficou, ou por que n\u00e3o precisa mais.")));
                    }
                }
            }
            if (nome.endsWith(".xml") && !nome.endsWith("pom.xml")) {
                Set<String> faltam = new TreeSet<>();
                Matcher m = Pattern.compile("\\$\\{env\\.(\\w+)}").matcher(t);
                while (m.find()) {
                    if (!Pattern.compile("\\b" + m.group(1) + "\\b").matcher(tudo).find()) {
                        faltam.add(m.group(1));
                    }
                }
                if (!faltam.isEmpty()) {
                    pontos.add(new Ponto(4, "VARI\u00c1VEL DE AMBIENTE QUE SUMIU: " + aspas(String.join(", ", faltam)) + ", antes em " + nome, List.of("Quem opera o servi\u00e7o preenche esse nome hoje. Mantenha o mesmo nome no Spring.")));
                }
            }
        });
    }

    /** As propriedades do modelo que seguram um comportamento do servidor antigo. */
    static void doModelo(Lado agora, Path modelo, List<Ponto> pontos) throws IOException {
        if (!Files.exists(modelo)) {
            return;
        }
        Map<String, String> chaves = propriedades(agora);
        List<String> faltam = new ArrayList<>();
        List<String> trocadas = new ArrayList<>();
        String motivo = "";
        for (String s : texto(Files.readAllBytes(modelo)).lines().toList()) {
            if (s.startsWith("# ")) {
                motivo = s.substring(2);
            } else if (s.contains("=") && !s.startsWith("#") && !s.startsWith("management.")) {
                String daqui = chaves.get(s.replaceFirst("=.*", ""));
                if (daqui == null) {
                    faltam.add(aspas(s) + ": " + motivo);
                } else if (!s.endsWith("=TROCAR") && !daqui.equals(s.replaceFirst(".*?=", "")) && !daqui.contains("${")) {
                    trocadas.add("na skill: " + aspas(s) + ", agora: " + aspas(daqui) + ". " + motivo);
                }
            }
        }
        if (!trocadas.isEmpty()) {
            pontos.add(new Ponto(1, "PROPRIEDADES DO MODELO COM OUTRO VALOR no application.properties: " + trocadas.size(), trocadas));
        }
        if (!faltam.isEmpty()) {
            pontos.add(new Ponto(1, "PROPRIEDADES DO MODELO QUE FALTAM no application.properties: " + faltam.size(), faltam));
        }
    }

    /** As propriedades do Spring no codigo de agora: chave e valor de cada application.properties e application.yml. */
    static Map<String, String> propriedades(Lado l) {
        Map<String, String> r = new TreeMap<>();
        l.arquivos.forEach((nome, t) -> {
            if (nome.matches(".*src/main/resources/(config/)?application[^/]*\\.(properties|ya?ml)")) {
                if (nome.endsWith("properties")) {
                    t.lines().map(String::trim).filter(s -> s.matches("[^#!].*[=:].*")).forEach(s -> r.put(s.replaceFirst("\\s*[=:].*", ""), s.replaceFirst(".*?[=:]\\s*", "")));
                } else {
                    r.putAll(doYaml(t));
                }
            }
        });
        return r;
    }

    /** O que o web.xml dizia e o Spring Boot nao le: nada disso da erro, e so aparece em quem dependia. */
    static void doWebXml(Lado antes, Lado agora, List<Ponto> pontos) {
        Map<String, String> chaves = propriedades(agora);
        String tudo = agora.arquivos.entrySet().stream().filter(e -> !e.getKey().endsWith(".xml")).map(Map.Entry::getValue).collect(Collectors.joining("\n"));
        antes.arquivos.forEach((nome, t) -> {
            if (!nome.endsWith("WEB-INF/web.xml")) {
                return;
            }
            String x = t.replaceAll("(?s)<!--.*?-->", "");
            Matcher sessao = Pattern.compile("<session-timeout>\\s*(-?\\d+)\\s*</session-timeout>").matcher(x);
            if (sessao.find()) {
                String chave = "server.servlet.session.timeout";
                String hoje = chaves.getOrDefault(chave, "30m");
                long novo = Long.parseLong(emMilissegundos(hoje.matches("-?\\d+") ? Math.max(0, Long.parseLong(hoje)) + "s" : hoje.replaceFirst("^-.*", "0"), ""));
                long velho = Math.max(0, Long.parseLong(sessao.group(1))) * 60_000;
                if (novo != velho) {
                    pontos.add(new Ponto(4, "TEMPO DA SESS\u00c3O DIFERENTE: " + sessao.group(1) + " minutos em " + nome, List.of("agora: " + (chaves.containsKey(chave) ? aspas(chave + "=" + hoje) : "sem " + chave + ", e o padr\u00e3o \u00e9 30 minutos"),
                            "Quem volta depois desse tempo recebe outra resposta. Ponha " + chave + "=" + (velho == 0 ? "-1" : sessao.group(1) + "m") + ".")));
                }
            }
            Matcher p = Pattern.compile("<param-name>\\s*([^<]+?)\\s*</param-name>\\s*<param-value>\\s*([^<]*?)\\s*</param-value>").matcher(x);
            while (p.find()) {
                boolean daBiblioteca = p.group(1).matches("(javax|jakarta|com\\.(ibm|sun)|org\\.(glassfish|apache|jboss|springframework|codehaus)|jersey|resteasy|jaxrs|jsf)[.-].*|applicationPath|contextConfigLocation|jaxrs\\..*");
                if (!daBiblioteca && !tudo.contains(p.group(1)) && (p.group(2).length() < 3 || !tudo.contains(p.group(2)))) {
                    pontos.add(new Ponto(4, "PAR\u00c2METRO DO web.xml QUE SUMIU: " + aspas(p.group(1) + " = " + p.group(2)) + ", antes em " + nome,
                            List.of("No Spring Boot, getInitParameter responde nulo sem server.servlet.context-parameters." + p.group(1) + ". Diga quem lia esse valor e de onde ele vem agora.")));
                }
            }
            Matcher m = Pattern.compile("(?s)<mime-mapping>.*?<extension>\\s*([^<]+?)\\s*</extension>\\s*<mime-type>\\s*([^<]+?)\\s*</mime-type>").matcher(x);
            while (m.find()) {
                if (!chaves.getOrDefault("compatibilidade.tipos-de-arquivo", "").replace(" ", "").contains(m.group(1) + "=" + m.group(2))) {
                    pontos.add(new Ponto(1, "TIPO DE ARQUIVO DO web.xml QUE SUMIU: " + aspas(m.group(1) + " = " + m.group(2)) + ", antes em " + nome,
                            List.of("O arquivo com essa extens\u00e3o sai com outro Content-Type. Ponha em compatibilidade.tipos-de-arquivo=" + m.group(1) + "=" + m.group(2) + ".")));
                }
            }
            Matcher w = Pattern.compile("<welcome-file>\\s*([^<]+?)\\s*</welcome-file>").matcher(x);
            if (w.find() && !w.group(1).equals(chaves.getOrDefault("compatibilidade.pagina-inicial", "index.html"))) {
                pontos.add(new Ponto(1, "P\u00c1GINA INICIAL DO web.xml QUE SUMIU: " + aspas(w.group(1)) + ", antes em " + nome, List.of("Quem abre a raiz recebe outra p\u00e1gina, ou 404. Ponha compatibilidade.pagina-inicial=" + w.group(1) + ".")));
            }
            Matcher e = Pattern.compile("(?s)<error-page>(.*?)<location>\\s*([^<]+?)\\s*</location>").matcher(x);
            while (e.find()) {
                String de = e.group(1).replaceAll("<[^>]*>", " ").trim();
                if (!tudo.contains("new ErrorPage(") || !tudo.contains(e.group(2).replaceFirst("^/", ""))) {
                    pontos.add(new Ponto(1, "P\u00c1GINA DE ERRO DO web.xml QUE SUMIU: " + aspas((de.isEmpty() ? "todos" : de) + " -> " + e.group(2)) + ", antes em " + nome,
                            List.of("O erro que o servidor ou um filtro devolvia com essa p\u00e1gina sai com outro corpo. Registre a p\u00e1gina com um ErrorPageRegistrar.")));
                }
            }
            if (x.contains("<cookie-config>") && chaves.keySet().stream().noneMatch(k -> k.startsWith("server.servlet.session.cookie."))) {
                pontos.add(new Ponto(1, "COOKIE DA SESS\u00c3O DO web.xml QUE SUMIU, antes em " + nome, List.of("antes: " + aspas(x.replaceAll("(?s).*<cookie-config>(.*?)</cookie-config>.*", "$1").replaceAll("\\s+", "")),
                        "Ponha cada op\u00e7\u00e3o em server.servlet.session.cookie.*.")));
            }
        });
    }

    static final Pattern JSON_PROPRIO = Pattern.compile("JsonMapperBuilderCustomizer|Jackson2ObjectMapperBuilderCustomizer|\\bcoercionConfig\\w*|CoercionAction|new SimpleModule\\b|JsonMapper\\s*\\.\\s*builder\\s*\\(|new (Object|Json|Xml)Mapper\\s*\\("
            + "|extends (Std|StdScalar|StdNode|Value|Json|Delegating|FromStringDeserializer)\\w*|\\b(Object|Json|Xml)Mapper\\s+\\w+\\s*\\([^)]*\\)\\s*(throws[^{]*)?\\{");

    /**
     * Leitor, modulo e opcao do Jackson que so existem no codigo novo. Um texto vazio recusado em todo campo por causa de uma linha da
     * tabela derruba com 500 o cadastro que mandava texto vazio em outro tipo de campo.
     */
    static void json(Lado antes, Lado agora, String doInventario, List<Ponto> pontos) {
        List<String> conselho = List.of("Isto vale para todos os campos do servi\u00e7o, e n\u00e3o s\u00f3 para o que pediu a mudan\u00e7a. A camada j\u00e1 l\u00ea e escreve como a vers\u00e3o que est\u00e1 em compatibilidade.json: se ela basta, apague.",
                "Se precisa ficar, diga na explica\u00e7\u00e3o quais casos -v-lido- passam por aqui e deram IGUAL.");
        agora.arquivos.forEach((nome, t) -> {
            if (!nome.endsWith(".java") || nome.matches("(.*/)?src/(test|it|integration-?[tT]est)/.*") || antes.tipos.contains(nome.replaceAll(".*/|\\.java$", ""))) {
                return;
            }
            Set<String> achados = new TreeSet<>();
            Matcher m = JSON_PROPRIO.matcher(t.replaceAll("(?s)/\\*.*?\\*/|(?m)//.*$|^import .*$", ""));
            while (m.find()) {
                achados.add(m.group().replaceAll("\\s+", " ").replaceAll("\\s*[({].*", "").trim());
            }
            if (!achados.isEmpty()) {
                pontos.add(new Ponto(1, "JSON CONFIGURADO PELO SERVI\u00c7O: " + aspas(String.join(", ", achados)) + " em " + nome, conselho));
            }
        });
        Map<String, String> chaves = propriedades(agora);
        List<String> opcoes = chaves.entrySet().stream().filter(e -> e.getKey().startsWith("spring.jackson.") && !e.getKey().equals("spring.jackson.find-and-add-modules")).map(e -> e.getKey() + "=" + e.getValue()).toList();
        if (!opcoes.isEmpty()) {
            pontos.add(new Ponto(1, "JSON CONFIGURADO PELO SERVI\u00c7O: " + aspas(String.join(", ", opcoes)) + " no application.properties", conselho));
        }
        String versao = chaves.get("compatibilidade.json");
        if (doInventario != null && versao != null && !doInventario.equals(versao)) {
            pontos.add(new Ponto(1, "VERS\u00c3O DO JSON DIFERENTE DA DO INVENT\u00c1RIO: " + aspas("compatibilidade.json=" + versao), List.of("O invent\u00e1rio do servi\u00e7o antigo diz " + aspas(doInventario) + ". A vers\u00e3o decide que valor de campo \u00e9 aceito e como a data sai.")));
        }
    }

    /** O valor de compatibilidade.json que o inventario do servico antigo achou, ou nulo se nao ha inventario ou se ele pede para preencher. */
    static String versaoDoInventario(Path raiz) throws IOException {
        Path mudancas = raiz.resolve("openspec/changes");
        if (!Files.isDirectory(mudancas)) {
            return null;
        }
        try (Stream<Path> s = Files.list(mudancas)) {
            for (Path f : s.map(p -> p.resolve("inventario.json")).filter(Files::exists).sorted().toList()) {
                Matcher m = Pattern.compile("\"propriedadeDoJson\"\\s*:\\s*\"compatibilidade\\.json=([^\"]+)\"").matcher(texto(Files.readAllBytes(f)));
                if (m.find() && !m.group(1).startsWith("PREENCHER")) {
                    return m.group(1);
                }
            }
        }
        return null;
    }

    /** As chaves de um yaml simples, com ponto, e o valor de cada uma. */
    static Map<String, String> doYaml(String t) {
        Map<String, String> chaves = new LinkedHashMap<>();
        TreeMap<Integer, String> pais = new TreeMap<>();
        for (String s : t.lines().toList()) {
            Matcher m = Pattern.compile("^(\\s*)([\\w.\\-\\[\\]\"']+):(\\s.*)?$").matcher(s);
            if (m.matches()) {
                pais.tailMap(m.group(1).length(), true).clear();
                pais.put(m.group(1).length(), m.group(2).replaceAll("[\"'\\[\\]]", ""));
                chaves.put(String.join(".", pais.values()), m.group(3) == null ? "" : m.group(3).trim().replaceAll("^[\"']|[\"']$", ""));
            }
        }
        return chaves;
    }

    // -------------------------------------------------------------------- resposta

    static final Map<Integer, String> GRUPOS = new TreeMap<>(Map.of(
            1, "Muda a resposta sem dar erro",
            2, "Regra que mudou ou sumiu",
            3, "Regra que n\u00e3o existia",
            4, "Tempo limite, trava, configura\u00e7\u00e3o e testes",
            5, "Log que algu\u00e9m pode monitorar"));

    /**
     * Um ponto do relatorio, com a explicacao que alguem escreveu nele. A explicacao vale enquanto o ponto disser a mesma coisa:
     * o numero do ponto e o da linha mudam a cada rodada, e nao contam.
     */
    record Explicado(String numero, String titulo, String linhas, String explicacao) { }

    static final String PREENCHER = "PREENCHER";
    static final Pattern EXPLICACAO = Pattern.compile("^\\s*(?:[-*]\\s*)?\\**Explica\u00e7\u00e3o(?: M\\d+)?:?\\**:?\\s*(.*)$");

    static String semLinha(String s) {
        return s.replaceAll("(\\.\\w+):\\d+", "$1");
    }

    static List<Explicado> explicados(Path f) throws IOException {
        List<Explicado> r = new ArrayList<>();
        if (!Files.exists(f)) {
            return r;
        }
        String[] p = null;
        for (String l : (texto(Files.readAllBytes(f)) + "\n\n## fim").split("\r?\n")) {
            Matcher t = Pattern.compile("^- (M\\d+) (.*)$").matcher(l);
            Matcher e = EXPLICACAO.matcher(l);
            if (t.matches() || l.startsWith("## ")) {
                if (p != null) {
                    r.add(new Explicado(p[0], semLinha(p[1]), semLinha(p[2]), p[3] == null ? "" : p[3].trim()));
                }
                p = t.matches() ? new String[] {t.group(1), t.group(2), "", null} : null;
            } else if (p != null && p[3] == null && e.matches()) {
                p[3] = e.group(1);
            } else if (p != null && p[3] != null) {
                p[3] += " " + l.trim();
            } else if (p != null) {
                p[2] += l.trim() + "\n";
            }
        }
        return r;
    }

    /** O que falta na explicacao para alguem conferir, ou null. Ela precisa dizer de onde vem: "e so tecnologia" vale para qualquer erro. */
    static String falta(String explicacao, String numero, Set<String> numeros, Lado antes, Lado agora) {
        if (explicacao.isBlank() || explicacao.contains(PREENCHER)) {
            return "sem explica\u00e7\u00e3o";
        }
        Matcher onde = Pattern.compile("([\\w.-]+\\.(?:java|properties|xml|ya?ml|env|options)):(\\d+)").matcher(explicacao);
        boolean prova = Pattern.compile("\\b(?:[A-H]\\d{1,2}|ROTA-\\d+|GERAL-[\\w-]+|DUVIDA-\\d+)\\b").matcher(explicacao).find();
        while (onde.find()) {
            long linha = Long.parseLong(onde.group(2));
            String nome = onde.group(1);
            if (Stream.of(antes, agora).flatMap(l -> l.arquivos.entrySet().stream()).noneMatch(a -> (a.getKey().equals(nome) || a.getKey().endsWith("/" + nome)) && linha >= 1 && linha <= a.getValue().lines().count())) {
                return "cita " + onde.group() + ", que n\u00e3o existe";
            }
            prova = true;
        }
        Matcher outro = Pattern.compile("\\bM\\d+\\b").matcher(explicacao);
        while (outro.find()) {
            if (outro.group().equals(numero) || !numeros.contains(outro.group())) {
                return "cita " + outro.group() + ", que " + (outro.group().equals(numero) ? "\u00e9 o pr\u00f3prio ponto" : "n\u00e3o est\u00e1 na lista");
            }
            prova = true;
        }
        return prova ? null : "n\u00e3o diz de onde vem";
    }

    /** A mesma conta esta no Espec.java: o fim so aceita a lista feita com o codigo de agora. */
    static String impressao(Path raiz) throws Exception {
        java.security.MessageDigest d = java.security.MessageDigest.getInstance("SHA-256");
        List<Path> fs;
        try (Stream<Path> s = Files.find(raiz, 40, (f, a) -> a.isRegularFile() && f.toString().matches(".*\\.(java|properties|ya?ml|xml)"))) {
            fs = s.toList();
        }
        TreeMap<String, Path> nomes = new TreeMap<>();
        fs.forEach(f -> nomes.put(raiz.relativize(f).toString().replace('\\', '/'), f));
        for (Map.Entry<String, Path> f : nomes.entrySet()) {
            if (!f.getKey().matches("(.*/)?(target|build|node_modules|openspec|\\.git|\\.github|\\.auditoria-da-migracao)/.*")) {
                d.update((f.getKey() + "\n" + new String(Files.readAllBytes(f.getValue()), StandardCharsets.ISO_8859_1).replace("\r", "")).getBytes(StandardCharsets.ISO_8859_1));
            }
        }
        return HexFormat.of().formatHex(d.digest()).substring(0, 16);
    }

    /** Escreve a lista e devolve quantos pontos ainda pedem explicacao. */
    static int mostrar(Lado antes, Lado agora, String tag, int daCamada, int pecas, int[] m, List<Ponto> pontos, List<String> avisos, String relatorio) throws Exception {
        List<Ponto> naOrdem = pontos.stream().sorted(java.util.Comparator.comparingInt(p -> p.grupo)).toList();
        List<String> explicacoes = new ArrayList<>();
        Map<String, List<String>> faltas = new LinkedHashMap<>();
        if (relatorio != null) {
            List<Explicado> velhos = explicados(Path.of(relatorio));
            Map<String, String> novoNumero = new HashMap<>();
            for (int i = 0; i < naOrdem.size(); i++) {
                String titulo = semLinha(naOrdem.get(i).titulo);
                String linhas = naOrdem.get(i).linhas.stream().map(x -> semLinha("- " + x).trim() + "\n").collect(Collectors.joining());
                Explicado mesmo = velhos.stream().filter(v -> v.titulo.equals(titulo) && v.linhas.equals(linhas)).findFirst().orElse(null);
                Explicado parecido = mesmo != null ? null : velhos.stream().filter(v -> v.titulo.equals(titulo) && !v.explicacao.isBlank() && !v.explicacao.contains(PREENCHER)).findFirst().orElse(null);
                explicacoes.add(mesmo != null && !mesmo.explicacao.isBlank() ? mesmo.explicacao : parecido != null ? PREENCHER + ". O ponto mudou desde a explica\u00e7\u00e3o anterior: " + parecido.explicacao : PREENCHER);
                if (mesmo != null || parecido != null) {
                    novoNumero.putIfAbsent((mesmo != null ? mesmo : parecido).numero, String.format("M%02d", i + 1));
                }
            }
            Set<String> numeros = IntStream.rangeClosed(1, naOrdem.size()).mapToObj(i -> String.format("M%02d", i)).collect(Collectors.toSet());
            for (int i = 0; i < explicacoes.size(); i++) {
                // Quem escreveu "mesma razao de M03" falava do M03 daquela lista.
                String e = Pattern.compile("\\bM\\d+\\b").matcher(explicacoes.get(i)).replaceAll(x -> Matcher.quoteReplacement(novoNumero.getOrDefault(x.group(),
                        velhos.stream().filter(v -> v.numero.equals(x.group()) && !v.explicacao.contains(x.group())).map(v -> "um ponto que saiu da lista (" + v.explicacao + ")").findFirst().orElse(x.group()))));
                explicacoes.set(i, e);
                String falta = falta(e, String.format("M%02d", i + 1), numeros, antes, agora);
                if (falta != null) {
                    faltas.computeIfAbsent(falta, k -> new ArrayList<>()).add(String.format("M%02d", i + 1));
                }
            }
        }
        StringBuilder s = new StringBuilder("# O que mudou no c\u00f3digo al\u00e9m da tecnologia\n\n");
        s.append("Antes: ").append(tag).append(", com ").append(antes.classes.size()).append(" classes e ").append(antes.testes.size()).append(" testes. Agora: a pasta de trabalho, com ")
                .append(agora.classes.size()).append(" classes").append(daCamada > 0 ? ", fora a camada de compatibilidade" : "").append(pecas > 0 ? (daCamada > 0 ? " e " : ", fora ") + pecas + " copiadas de outras skills" : "").append(daCamada + pecas > 0 ? "," : "").append(" e ").append(agora.testes.size()).append(" testes.\n")
                .append("M\u00e9todos com regra: ").append(m[0]).append(" iguais, ").append(m[1]).append(" mudaram, ").append(m[2]).append(" sem par com o mesmo nome.\n");
        avisos.forEach(a -> s.append("AVISO: ").append(a).append('\n'));
        if (relatorio != null) {
            s.append("C\u00f3digo conferido: ").append(impressao(Path.of("").toAbsolutePath())).append(". Explica\u00e7\u00f5es preenchidas: ").append(pontos.size() - faltas.values().stream().mapToInt(List::size).sum()).append(" de ").append(pontos.size()).append(".\n");
        }
        s.append('\n').append(pontos.isEmpty() ? "NENHUM PONTO PARA EXPLICAR.\n" : pontos.size() + (pontos.size() == 1 ? " PONTO" : " PONTOS") + " PARA EXPLICAR. Para cada um, diga qual linha do antigo ou qual decis\u00e3o do design.md pede a mudan\u00e7a, "
                + "ou corrija. Sem explica\u00e7\u00e3o, \u00e9 risco para quem chama.\n");
        int faltam = relatorio == null ? pontos.size() : faltas.values().stream().mapToInt(List::size).sum();
        String cabeca = s.toString();
        String tudo = cabeca + lista(naOrdem, explicacoes, n -> true);
        if (relatorio != null) {
            Path f = Path.of(relatorio);
            Files.createDirectories(f.toAbsolutePath().getParent());
            Files.writeString(f, tudo);
            // Na tela, so o que ainda falta: a lista inteira ja esta no arquivo.
            Set<String> abertos = faltas.values().stream().flatMap(List::stream).collect(Collectors.toSet());
            tudo = cabeca + lista(naOrdem, null, n -> abertos.contains(String.format("M%02d", n)));
        }
        int aMostrar = relatorio == null ? pontos.size() : faltam;
        if (tudo.length() > LIMITE_DA_TELA) {
            String parte = tudo.substring(0, tudo.lastIndexOf("\n- M", LIMITE_DA_TELA) + 1);
            int mostrados = (int) Pattern.compile("(?m)^- M\\d+").matcher(parte).results().count();
            tudo = parte + "\nMostrei " + mostrados + " de " + aMostrar + " pontos. " + (relatorio == null ? "Rode com --relatorio ARQUIVO para ter a lista inteira.\n" : "A lista inteira est\u00e1 em " + relatorio + ".\n");
        }
        tela.print(tudo);
        if (relatorio != null && !pontos.isEmpty()) {
            tela.println();
            if (faltam == 0) {
                tela.println("Os " + pontos.size() + " pontos est\u00e3o explicados em " + relatorio + ". Quem revisa confere cada explica\u00e7\u00e3o no c\u00f3digo.");
            } else {
                faltas.forEach((porque, quais) -> tela.println("FALTA " + faixas(quais) + ": " + porque + "."));
                tela.println("Primeiro corrija no c\u00f3digo o que n\u00e3o devia ter mudado. Depois escreva o resto na linha Explica\u00e7\u00e3o de cada ponto, que tem o n\u00famero dele, em " + relatorio + ", e rode de novo. "
                        + "Diga por que quem chama n\u00e3o percebe e de onde isso vem: decis\u00e3o do design.md (D05), c\u00f3digo da tabela (F4), arquivo e linha (Estoque.java:59), caso gravado (ROTA-003-v-vazio) ou outro ponto igual (mesma raz\u00e3o de M03).");
            }
        }
        tela.flush();
        return faltam;
    }

    /** M01, M02, M03 e M07 viram "M01 a M03, M07". */
    static String faixas(List<String> numeros) {
        List<String> r = new ArrayList<>();
        for (int i = 0, fim; i < numeros.size(); i = fim + 1) {
            fim = i;
            while (fim + 1 < numeros.size() && Integer.parseInt(numeros.get(fim + 1).substring(1)) == Integer.parseInt(numeros.get(fim).substring(1)) + 1) {
                fim++;
            }
            r.add(fim - i < 2 ? String.join(", ", numeros.subList(i, fim + 1)) : numeros.get(i) + " a " + numeros.get(fim));
        }
        return String.join(", ", r);
    }

    static String lista(List<Ponto> naOrdem, List<String> explicacoes, java.util.function.IntPredicate quais) {
        StringBuilder s = new StringBuilder();
        int grupo = 0;
        for (int i = 0; i < naOrdem.size(); i++) {
            Ponto p = naOrdem.get(i);
            if (!quais.test(i + 1)) {
                continue;
            }
            if (p.grupo != grupo) {
                grupo = p.grupo;
                s.append("\n## ").append(GRUPOS.get(grupo)).append("\n\n");
            }
            s.append(String.format("- M%02d ", i + 1)).append(p.titulo).append('\n');
            p.linhas.forEach(x -> s.append("    - ").append(x).append('\n'));
            if (explicacoes != null && !explicacoes.isEmpty()) {
                s.append(String.format("    - Explica\u00e7\u00e3o M%02d: ", i + 1)).append(explicacoes.get(i)).append('\n');
            }
        }
        return s.toString();
    }
}
