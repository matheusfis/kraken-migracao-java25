import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import javax.tools.ToolProvider;

/** Prova o Servico.java contra um serviço de mentira, que sobe, falha ou erra conforme a variável de ambiente. Uso, na raiz: java testes/TestesServico.java */
public class TestesServico {

    static final String FALSO = """
            import com.sun.net.httpserver.HttpServer;
            import java.net.InetSocketAddress;
            public class Falso {
                public static void main(String[] a) throws Exception {
                    String modo = System.getenv().getOrDefault("MODO", "ok");
                    if (modo.equals("spring")) {
                        System.out.println("\\n***************************\\nAPPLICATION FAILED TO START\\n***************************\\n\\nDescription:\\n\\nFalta a propriedade banco.url\\n\\nAction:\\n\\nDefina banco.url\\n");
                        System.exit(1);
                    }
                    if (modo.equals("pilha")) {
                        throw new IllegalStateException("fora", new java.io.IOException("driver nao encontrado"));
                    }
                    if (modo.equals("mudo")) {
                        Thread.sleep(60_000);
                    }
                    HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.getInteger("server.port")), 0);
                    s.createContext("/", t -> {
                        if (modo.equals("erra")) {
                            new java.util.NoSuchElementException("sem item").printStackTrace();
                        }
                        byte[] b = ("cor=" + System.getenv("COR") + " gestao=" + System.getProperty("management.server.port") + " x=" + System.getProperty("x")).getBytes();
                        t.sendResponseHeaders(200, b.length);
                        t.getResponseBody().write(b);
                        t.close();
                    });
                    s.start();
                    System.out.println("Started Falso in 0.1 seconds");
                }
            }
            """;
    static final String CLIENTE = """
            import java.net.URI;
            public class Cliente {
                public static void main(String[] a) throws Exception {
                    for (int i = 1; i < a.length; i++) {
                        System.out.println("resposta: " + new String(URI.create("http://127.0.0.1:" + a[i] + "/").toURL().openStream().readAllBytes()));
                    }
                    System.exit(Integer.parseInt(a[0]));
                }
            }
            """;

    static int certos;
    static int falhas;
    static Path classes;
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().startsWith("windows");

    record Saida(int codigo, String texto) { }

    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("servico-teste");
        try {
            classes = Files.createDirectories(base.resolve("classes"));
            Files.writeString(base.resolve("Falso.java"), FALSO);
            Files.writeString(base.resolve("Cliente.java"), CLIENTE);
            if (ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(), base.resolve("Falso.java").toString(), base.resolve("Cliente.java").toString()) != 0) {
                throw new IllegalStateException("não compilou");
            }
            StringBuilder ascii = new StringBuilder();
            for (char c : Files.readString(Path.of("fontes/Servico.java")).replace("\r\n", "\n").toCharArray()) {
                ascii.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            certo("a cópia da skill é igual à fonte", ascii.toString().equals(Files.readString(Path.of("skills/kraken-comparacao/scripts/Servico.java")).replace("\r\n", "\n")), "rode java testes/Copiar.java");
            List<Thread> ts = new ArrayList<>();
            for (Prova p : List.<Prova>of(TestesServico::rodar, TestesServico::naoSobe, TestesServico::subirEParar, TestesServico::usoErrado, TestesServico::montar, TestesServico::junto)) {
                Path pasta = Files.createDirectories(base.resolve("p" + ts.size()));
                Thread t = new Thread(() -> {
                    try {
                        p.roda(pasta);
                    } catch (Exception e) {
                        certo("prova sem exceção", false, String.valueOf(e));
                    }
                });
                ts.add(t);
                t.start();
            }
            for (Thread t : ts) {
                t.join();
            }
        } finally {
            try (Stream<Path> s = Files.walk(base)) {
                s.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
            }
        }
        System.out.println(certos + " certos, " + falhas + " falhas.");
        System.exit(falhas == 0 ? 0 : 1);
    }

    interface Prova {
        void roda(Path pasta) throws Exception;
    }

    static void rodar(Path d) throws Exception {
        jar(d, "novo.jar", "management.server.port=${PORTA_GESTAO:9081}\n");
        int p = livre();
        Saida s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--env", "COR=azul claro", "--jvm", "-Dx=\"1 2\"", "--", JAVA, "-cp", classes.toString(), "Cliente", "0", "" + p);
        certo("roda o comando com o serviço no ar", s.codigo == 0 && s.texto.contains("resposta: cor=azul claro"), s.texto);
        certo("tira a porta de gestão do caminho", s.texto.contains("gestao=0"), s.texto);
        certo("opção da JVM com espaço", s.texto.contains("x=1 2"), s.texto);
        certo("para no fim", !responde(p) && s.texto.contains("Serviço parado"), s.texto);
        certo("guarda o log", Files.readString(d.resolve("target/servico-" + p + ".log")).contains("Started Falso"), "");
        s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--", JAVA, "-cp", classes.toString(), "Cliente", "7", "" + p);
        certo("devolve o código do comando", s.codigo == 7, s.codigo + " " + s.texto);
        s = servico(d, Map.of("MODO", "erra"), "rodar", "--porta", "" + p, "--", JAVA, "-cp", classes.toString(), "Cliente", "1", "" + p);
        certo("mostra a exceção que ficou no log", s.codigo == 1 && s.texto.contains("java.util.NoSuchElementException: sem item"), s.texto);
        s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--", "programa-que-nao-existe");
        certo("comando que não existe para o serviço", s.codigo == 2 && s.texto.contains("não consegui rodar o comando") && !responde(p), s.texto);
        jar(d, "novo.jar", "server.port=${PORTA:8080}\n# ${VELHA}\ncidades.url=${CIDADES_URL:http://localhost:9100}\nsegredo=${CHAVE}\n");
        s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--env", "CHAVE=x", "--", JAVA, "-cp", classes.toString(), "Cliente", "0", "" + p);
        certo("avisa a variável que ninguém definiu", s.codigo == 0 && s.texto.contains("espera: CIDADES_URL. "), s.texto);
        jar(d, "novo.jar", "spring.application.name=x\n");
        s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--", JAVA, "-cp", classes.toString(), "Cliente", "0", "" + p);
        certo("sem porta de gestão no arquivo, não mexe nela", s.texto.contains("gestao=null"), s.texto);
    }

    static void naoSobe(Path d) throws Exception {
        jar(d, "novo.jar", "");
        int p = livre();
        Saida s = servico(d, Map.of("MODO", "spring"), "rodar", "--porta", "" + p, "--", "true");
        certo("diz por que o Spring não subiu", s.codigo == 2 && s.texto.contains("O serviço não subiu.") && s.texto.contains("Falta a propriedade banco.url") && s.texto.contains("Defina banco.url"), s.texto);
        s = servico(d, Map.of("MODO", "pilha"), "rodar", "--porta", "" + p, "--", "true");
        certo("sem o bloco do Spring, mostra a causa da pilha", s.codigo == 2 && s.texto.contains("Caused by: java.io.IOException: driver nao encontrado"), s.texto);
        s = servico(d, Map.of("MODO", "mudo"), "rodar", "--porta", "" + p, "--espera", "2", "--", "true");
        certo("desiste depois do tempo", s.codigo == 2 && s.texto.contains("não respondeu na porta " + p + " em 2 segundos"), s.texto);
        try (ServerSocket dono = new ServerSocket()) {
            dono.bind(new InetSocketAddress("127.0.0.1", 0));
            s = servico(d, Map.of(), "rodar", "--porta", "" + dono.getLocalPort(), "--", "true");
            certo("porta com dono não sobe nada", s.codigo == 2 && s.texto.contains("já tem um programa respondendo") && !Files.exists(d.resolve("target/servico-" + dono.getLocalPort() + ".log")), s.texto);
        }
    }

    static void subirEParar(Path d) throws Exception {
        jar(d, "novo.jar", "");
        int p = livre();
        Saida s = servico(d, Map.of(), "subir", "--porta", "" + p);
        certo("subir volta e deixa no ar", s.codigo == 0 && responde(p) && s.texto.contains("No ar em http://localhost:" + p), s.texto);
        s = servico(d, Map.of(), "subir", "--porta", "" + p);
        certo("subir de novo diz como parar", s.codigo == 2 && s.texto.contains("parar --porta " + p), s.texto);
        s = servico(d, Map.of(), "parar", "--porta", "" + p);
        certo("parar para", s.codigo == 0 && !responde(p), s.texto);
        s = servico(d, Map.of(), "parar", "--porta", "" + p);
        certo("parar duas vezes não reclama", s.codigo == 0 && s.texto.contains("não deixou nada"), s.texto);
        Files.writeString(d.resolve("target/servico-" + p + ".pid"), ProcessHandle.current().pid() + " 2001-01-01T00:00:00Z");
        s = servico(d, Map.of(), "parar", "--porta", "" + p);
        certo("não para outro programa que ficou com o mesmo número", s.codigo == 0 && s.texto.contains("já tinha parado"), s.texto);
    }

    static void usoErrado(Path d) throws Exception {
        certo("sem JAR", servico(d, Map.of(), "rodar", "--porta", "1234", "--", "true").texto.contains("não há JAR executável"), "");
        jar(d, "a.jar", "");
        jar(d, "b.jar", "");
        certo("dois JARs", servico(d, Map.of(), "rodar", "--porta", "1234", "--", "true").texto.contains("mais de um JAR"), "");
        certo("sem comando", servico(d, Map.of(), "rodar", "--porta", "1234").texto.contains("falta o comando"), "");
        certo("sem porta", servico(d, Map.of(), "subir").texto.contains("falta --porta"), "");
        certo("opção desconhecida", servico(d, Map.of(), "rodar", "--prota", "1").texto.contains("não conheço a opção --prota"), "");
        certo("sem ação", servico(d, Map.of()).texto.contains("rodar, subir ou parar"), "");
        certo("subir não recebe comando", servico(d, Map.of(), "subir", "--porta", "1234", "--", "true").texto.contains("Use rodar"), "");
    }

    static void montar(Path d) throws Exception {
        if (WINDOWS) {
            return;
        }
        int p = livre();
        jar(d, "novo.jar", "");
        Files.move(d.resolve("target/novo.jar"), d.resolve("pronto.jar"));
        Path m = d.resolve("mvnw");
        Files.writeString(m, "#!/bin/sh\necho '[ERROR] X.java:[3,5] cannot find symbol'\necho '[ERROR] '\necho '[ERROR] Re-run Maven using the -X switch'\nexit 1\n");
        m.toFile().setExecutable(true);
        Saida s = servico(d, Map.of(), "rodar", "--montar", "--porta", "" + p, "--", "true");
        certo("build que falha sem certificado não fala dele", !s.texto.contains("trustStore"), s.texto);
        certo("build que falha não sobe nada", s.codigo == 2 && s.texto.contains("cannot find symbol") && !s.texto.contains("Re-run"), s.texto);
        Files.writeString(m, "#!/bin/sh\necho '[ERROR] Could not transfer artifact: PKIX path building failed'\nexit 1\n");
        s = servico(d, Map.of(), "rodar", "--montar", "--porta", "" + p, "--", "true");
        certo("build que falha por certificado diz o que fazer", s.codigo == 2 && s.texto.contains("trustStore"), s.texto);
        Files.writeString(m, "#!/bin/sh\necho \"$@\" > argumentos.txt\ncp pronto.jar target/novo.jar\n");
        s = servico(d, Map.of(), "rodar", "--montar", "--porta", "" + p, "--", JAVA, "-cp", classes.toString(), "Cliente", "0", "" + p);
        certo("monta, sobe e roda", s.codigo == 0 && s.texto.contains("resposta: ") && Files.readString(d.resolve("argumentos.txt")).contains("-DskipTests package"), s.texto);
    }

    static void junto(Path d) throws Exception {
        jar(d, "novo.jar", "");
        int p = livre();
        int e = livre();
        String apoio = "'" + JAVA + "' -Dserver.port=" + e + " -cp '" + classes + "' Falso --porta " + e;
        Saida s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--junto", apoio, "--", JAVA, "-cp", classes.toString(), "Cliente", "0", "" + p, "" + e);
        certo("sobe o programa de apoio antes", s.codigo == 0 && s.texto.split("resposta: ", -1).length == 3, s.texto);
        certo("e para os dois no fim", !responde(p) && !responde(e), "");
        s = servico(d, Map.of(), "rodar", "--porta", "" + p, "--junto", "'" + JAVA + "' -cp nada Nada --porta " + e, "--", "true");
        certo("apoio que não sobe", s.codigo == 2 && s.texto.contains("o programa do --junto não subiu") && !responde(p), s.texto);
    }

    // ------------------------------------------------------------------ apoio

    static void jar(Path d, String nome, String propriedades) throws IOException {
        Files.createDirectories(d.resolve("target"));
        Manifest m = new Manifest();
        m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        m.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "Falso");
        try (JarOutputStream j = new JarOutputStream(Files.newOutputStream(d.resolve("target").resolve(nome)), m); Stream<Path> s = Files.list(classes)) {
            for (Path c : s.toList()) {
                j.putNextEntry(new JarEntry(c.getFileName().toString()));
                j.write(Files.readAllBytes(c));
            }
            j.putNextEntry(new JarEntry("BOOT-INF/classes/application.properties"));
            j.write(propriedades.getBytes(StandardCharsets.UTF_8));
        }
    }

    static Saida servico(Path d, Map<String, String> ambiente, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA, Path.of("fontes", "Servico.java").toAbsolutePath().toString()));
        c.addAll(List.of(args));
        Path saida = Files.createTempFile("saida", ".txt");
        ProcessBuilder b = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(saida.toFile());
        b.environment().putAll(ambiente);
        Process p = b.start();
        if (!p.waitFor(60, TimeUnit.SECONDS)) {
            p.destroyForcibly();
        }
        String t = Files.readString(saida);
        Files.delete(saida);
        return new Saida(p.waitFor(), t);
    }

    static int livre() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    static boolean responde(int porta) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", porta), 500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static synchronized void certo(String nome, boolean ok, String detalhe) {
        if (ok) {
            certos++;
        } else {
            falhas++;
            System.out.println("FALHA: " + nome + "\n    " + detalhe.replace("\n", "\n    "));
        }
    }
}
