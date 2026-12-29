import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Sobe o serviço novo, espera ele responder, roda um comando e para o serviço. Tudo em um comando, em qualquer sistema.
 *
 * <pre>
 * java Servico.java rodar --porta 8080 [opções] -- COMANDO   sobe, roda o comando, para e sai com o código dele
 * java Servico.java subir --porta 8080 [opções]              sobe e deixa no ar
 * java Servico.java parar --porta 8080                       para o que o "subir" deixou no ar
 *
 * --montar            antes, compila com o Maven, sem rodar os testes
 * --jar ARQUIVO       o padrão é o único JAR executável de target/
 * --jvm "-Da=b -Dc"   opções da JVM
 * --env NOME=VALOR    variável de ambiente do serviço. Pode repetir
 * --junto "COMANDO"   programa de apoio, como o espião, que sobe antes e para no fim. Pode repetir. Só no rodar
 * --java PASTA        o JDK do serviço. O padrão é o mesmo que roda esta ferramenta
 * --espera 120        segundos até desistir
 * </pre>
 *
 * Roda na raiz do projeto. O log fica em target/servico-PORTA.log. Se a porta já tem dono, não sobe nada: comparar com um
 * serviço esquecido no ar é o jeito mais fácil de se enganar. Sai com 2 quando não deu para rodar.
 */
public class Servico {

    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    static PrintStream tela;

    static class Uso extends RuntimeException {
        Uso(String m) {
            super(m);
        }
    }

    public static void main(String[] args) throws Exception {
        tela = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        try {
            System.exit(executar(args));
        } catch (Uso e) {
            tela.println("ERRO: " + e.getMessage());
            System.exit(2);
        }
    }

    static int executar(String[] args) throws Exception {
        String acao = args.length == 0 ? "" : args[0];
        if (!List.of("rodar", "subir", "parar").contains(acao)) {
            throw new Uso("diga o que fazer: rodar, subir ou parar. Exemplo: java Servico.java rodar --montar --porta 8080 -- COMANDO");
        }
        Map<String, List<String>> o = new LinkedHashMap<>();
        List<String> comando = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--")) {
                comando.addAll(List.of(args).subList(i + 1, args.length));
                break;
            }
            if (args[i].equals("--montar")) {
                o.put("--montar", List.of("sim"));
            } else if (List.of("--porta", "--jar", "--jvm", "--env", "--junto", "--java", "--espera").contains(args[i]) && i + 1 < args.length) {
                o.computeIfAbsent(args[i], k -> new ArrayList<>()).add(args[++i]);
            } else {
                throw new Uso("não conheço a opção " + args[i] + ". O comando que roda contra o serviço vem depois de --");
            }
        }
        int porta = numero(o, "--porta", 0);
        if (porta < 1 || porta > 65535) {
            throw new Uso("falta --porta, com a porta do serviço novo");
        }
        if (acao.equals("parar")) {
            return parar(porta);
        }
        if (acao.equals("rodar") && comando.isEmpty()) {
            throw new Uso("falta o comando, depois de --. Para só deixar o serviço no ar, use subir");
        }
        if (acao.equals("subir") && (!comando.isEmpty() || o.containsKey("--junto"))) {
            throw new Uso("o subir deixa o serviço no ar e volta: ele não recebe comando nem --junto. Use rodar");
        }
        if (responde(porta)) {
            throw new Uso("a porta " + porta + " já tem um programa respondendo. Se foi o subir desta ferramenta, rode parar --porta " + porta
                    + ". Senão, escolha outra porta. Não subi nada, para você não comparar com o programa errado.");
        }
        if (o.containsKey("--montar") && !montar()) {
            return 2;
        }
        Path jar = jar(o);
        List<Process> meus = new ArrayList<>();
        Thread fim = new Thread(() -> meus.forEach(Servico::derrubar));
        Runtime.getRuntime().addShutdownHook(fim);
        for (String c : o.getOrDefault("--junto", List.of())) {
            Process p = junto(c, meus.size() + 1);
            meus.add(p);
        }
        Path log = Path.of("target", "servico-" + porta + ".log");
        Files.createDirectories(log.getParent());
        ProcessBuilder b = new ProcessBuilder(linha(o, jar, porta)).redirectErrorStream(true).redirectOutput(log.toFile());
        for (String e : o.getOrDefault("--env", List.of())) {
            if (e.indexOf('=') < 1) {
                throw new Uso("--env pede NOME=VALOR");
            }
            b.environment().put(e.substring(0, e.indexOf('=')), e.substring(e.indexOf('=') + 1));
        }
        Set<String> padrao = semValor(jar, b.environment());
        if (!padrao.isEmpty()) {
            tela.println("AVISO: variável sem valor, que o application.properties espera: " + String.join(", ", padrao)
                    + ". O serviço usa o valor padrão ou não sobe. Se é o endereço de outro sistema, passe --env NOME=VALOR.");
        }
        Process p = b.start();
        p.getOutputStream().close();
        meus.add(p);
        if (!esperar(p, porta, numero(o, "--espera", 120), log)) {
            return 2;
        }
        if (acao.equals("subir")) {
            Files.writeString(registro(porta), p.pid() + " " + inicio(p.toHandle()));
            Runtime.getRuntime().removeShutdownHook(fim);
            tela.println("No ar em http://localhost:" + porta + ", processo " + p.pid() + ". Log em " + log + ". Para parar: parar --porta " + porta);
            return 0;
        }
        int codigo;
        try {
            codigo = new ProcessBuilder(comando).inheritIO().start().waitFor();
        } catch (IOException e) {
            throw new Uso("não consegui rodar o comando: " + e.getMessage());
        } finally {
            for (int i = meus.size() - 1; i >= 0; i--) {
                derrubar(meus.get(i));
            }
        }
        List<String> erros = codigo == 0 ? List.of() : excecoes(log);
        if (!erros.isEmpty()) {
            tela.println("No log do serviço (" + log + "), " + erros.size() + " exceção(ões) diferente(s):");
            erros.stream().limit(3).forEach(x -> tela.println("  " + cortar(x, 260)));
        }
        tela.println("Serviço parado. O comando terminou com código " + codigo + ".");
        return codigo;
    }

    // ------------------------------------------------------------------ subir

    static boolean montar() throws Exception {
        List<String> c = new ArrayList<>(WINDOWS ? List.of("cmd", "/c", Files.exists(Path.of("mvnw.cmd")) ? "mvnw.cmd" : "mvn") : List.of(Files.exists(Path.of("mvnw")) ? "./mvnw" : "mvn"));
        c.addAll(List.of("-B", "-q", "-DskipTests", "package"));
        Path saida = Files.createTempFile("montar", ".log");
        try {
            int codigo = new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(saida.toFile()).start().waitFor();
            if (codigo != 0) {
                tela.println("O build falhou, e não subi nada:");
                List<String> l = ler(saida).lines().filter(x -> x.startsWith("[ERROR]") && !x.matches(".*(Help 1|Re-run Maven|full stack trace|For more information).*|\\[ERROR\\]\\s*")).distinct().toList();
                (l.isEmpty() ? ler(saida).lines().toList() : l).stream().limit(20).forEach(x -> tela.println("  " + cortar(x, 300)));
                if (ler(saida).matches("(?s).*(PKIX|SSLHandshake|unable to find valid certification).*")) {
                    tela.println("O Java que roda o Maven não confia no certificado da rede. Peça à pessoa o truststore da empresa e ponha no MAVEN_OPTS, no terminal: "
                            + "-Djavax.net.ssl.trustStore=ARQUIVO. Não desligue a conferência do certificado, e não troque versão no pom.xml por causa deste erro.");
                }
            }
            return codigo == 0;
        } catch (IOException e) {
            throw new Uso("não consegui rodar o Maven: " + e.getMessage());
        } finally {
            Files.deleteIfExists(saida);
        }
    }

    static Path jar(Map<String, List<String>> o) throws IOException {
        if (o.containsKey("--jar")) {
            Path j = Path.of(o.get("--jar").get(0));
            if (!Files.isRegularFile(j)) {
                throw new Uso("não achei o JAR " + j);
            }
            return j;
        }
        List<Path> l = new ArrayList<>();
        if (Files.isDirectory(Path.of("target"))) {
            try (Stream<Path> s = Files.list(Path.of("target"))) {
                for (Path j : s.filter(x -> x.toString().endsWith(".jar")).sorted().toList()) {
                    try (JarFile f = new JarFile(j.toFile())) {
                        if (f.getManifest() != null && f.getManifest().getMainAttributes().getValue("Main-Class") != null) {
                            l.add(j);
                        }
                    } catch (IOException e) {
                        // jar pela metade: o build ainda nao acabou ou falhou
                    }
                }
            }
        }
        if (l.size() != 1) {
            throw new Uso(l.isEmpty() ? "não há JAR executável em target/. Use --montar, ou --jar ARQUIVO" : "há mais de um JAR executável em target/: " + l + ". Diga qual com --jar");
        }
        return l.get(0);
    }

    /** As variaveis de ambiente, como ${CIDADES_URL:http://...}, que a configuracao do JAR espera e ninguem definiu. */
    static Set<String> semValor(Path jar, Map<String, String> ambiente) throws IOException {
        Set<String> l = new TreeSet<>();
        try (JarFile f = new JarFile(jar.toFile())) {
            for (JarEntry e : f.stream().filter(x -> x.getName().matches("BOOT-INF/classes/(config/)?application\\.(properties|ya?ml)")).toList()) {
                String t = new String(f.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#.*", "");
                Matcher m = Pattern.compile("\\$\\{([A-Z][A-Z0-9_]*)[:}]").matcher(t);
                while (m.find()) {
                    if (!ambiente.containsKey(m.group(1)) && !m.group(1).matches("PORT.*|SERVER_PORT|MANAGEMENT_PORT")) {
                        l.add(m.group(1));
                    }
                }
            }
        }
        return l;
    }

    static List<String> linha(Map<String, List<String>> o, Path jar, int porta) throws IOException {
        Path java = Path.of(o.containsKey("--java") ? o.get("--java").get(0) : System.getProperty("java.home"), "bin", WINDOWS ? "java.exe" : "java");
        if (!Files.exists(java)) {
            throw new Uso("não achei o java em " + java);
        }
        List<String> c = new ArrayList<>(List.of(java.toString()));
        o.getOrDefault("--jvm", List.of()).forEach(x -> c.addAll(palavras(x)));
        // Propriedade do sistema vale mais que o application.properties, e funciona mesmo quando o main nao repassa os argumentos.
        c.add("-Dserver.port=" + porta);
        try (JarFile f = new JarFile(jar.toFile())) {
            // A porta de gestao e fixa no arquivo: sem isto, dois servicos no ar ao mesmo tempo brigariam por ela.
            boolean gestao = f.stream().filter(e -> e.getName().matches("(BOOT-INF/classes/)?(config/)?application[^/]*\\.(properties|ya?ml)")).anyMatch(e -> {
                try {
                    String t = new String(f.getInputStream(e).readAllBytes(), StandardCharsets.ISO_8859_1);
                    return Pattern.compile("(?m)^\\s*management\\.server\\.port\\s*[=:]|^management:(?s:.{0,400}?)\\bserver:\\s*\\R\\s+port:").matcher(t).find();
                } catch (IOException x) {
                    return false;
                }
            });
            if (gestao) {
                c.add("-Dmanagement.server.port=0");
            }
        }
        c.addAll(List.of("-jar", jar.toString()));
        return c;
    }

    static Process junto(String comando, int n) throws Exception {
        Path log = Path.of("target", "junto-" + n + ".log");
        Files.createDirectories(log.getParent());
        Matcher m = Pattern.compile("--porta[ =](\\d+)").matcher(comando);
        int porta = m.find() ? Integer.parseInt(m.group(1)) : 0;
        if (porta > 0 && responde(porta)) {
            throw new Uso("a porta " + porta + ", do --junto, já tem um programa respondendo. Escolha outra");
        }
        Process p;
        try {
            p = new ProcessBuilder(palavras(comando)).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        } catch (IOException e) {
            throw new Uso("não consegui rodar o --junto: " + e.getMessage());
        }
        Instant limite = Instant.now().plusSeconds(60);
        while (porta > 0 && !responde(porta)) {
            if (!p.isAlive() || Instant.now().isAfter(limite)) {
                derrubar(p);
                throw new Uso("o programa do --junto não subiu: " + cortar(ler(log).strip(), 600));
            }
            Thread.sleep(200);
        }
        return p;
    }

    static boolean esperar(Process p, int porta, int segundos, Path log) throws Exception {
        Instant limite = Instant.now().plusSeconds(segundos);
        while (!responde(porta)) {
            if (!p.isAlive() || Instant.now().isAfter(limite)) {
                tela.println(p.isAlive() ? "O serviço não respondeu na porta " + porta + " em " + segundos + " segundos, e parei ele." : "O serviço não subiu.");
                derrubar(p);
                porQueNaoSubiu(log).forEach(x -> tela.println("  " + cortar(x, 300)));
                tela.println("Log inteiro em " + log + ".");
                return false;
            }
            Thread.sleep(200);
        }
        // A porta abre antes de rodarem os CommandLineRunner, que podem carregar dado. A linha "Started" vem depois deles.
        for (int i = 0; i < 25 && !ler(log).contains("Started "); i++) {
            Thread.sleep(200);
        }
        return true;
    }

    /** O bloco que o Spring Boot escreve quando nao sobe. Sem ele, as causas da pilha. Sem elas, o fim do log. */
    static List<String> porQueNaoSubiu(Path log) throws IOException {
        List<String> l = ler(log).lines().toList();
        int i = 0;
        while (i < l.size() && !l.get(i).contains("APPLICATION FAILED TO START")) {
            i++;
        }
        if (i < l.size()) {
            return l.subList(i + 1, l.size()).stream().filter(x -> !x.isBlank() && !x.startsWith("****")).limit(14).toList();
        }
        List<String> causas = l.stream().filter(x -> x.startsWith("Caused by: ")).distinct().toList();
        return !causas.isEmpty() ? causas.subList(Math.max(0, causas.size() - 4), causas.size()) : l.subList(Math.max(0, l.size() - 12), l.size());
    }

    static List<String> excecoes(Path log) throws IOException {
        Set<String> s = new LinkedHashSet<>();
        Pattern p = Pattern.compile("^(?:Caused by: )?((?:[a-z][\\w$]*\\.)+[\\w$]*(?:Exception|Error)\\b.*)");
        for (String x : ler(log).lines().toList()) {
            Matcher m = p.matcher(x);
            if (m.find()) {
                s.add(m.group(1));
            }
        }
        return List.copyOf(s);
    }

    // ------------------------------------------------------------------ parar

    static Path registro(int porta) {
        return Path.of("target", "servico-" + porta + ".pid");
    }

    static int parar(int porta) throws IOException {
        Path r = registro(porta);
        if (!Files.exists(r)) {
            tela.println("O subir desta ferramenta não deixou nada na porta " + porta + (responde(porta) ? ", mas há um programa respondendo nela. Quem subiu para." : "."));
            return responde(porta) ? 2 : 0;
        }
        String[] d = ler(r).trim().split(" ", 2);
        ProcessHandle h = ProcessHandle.of(Long.parseLong(d[0])).orElse(null);
        Files.delete(r);
        // O numero de um processo que acabou pode voltar em outro programa. A hora do comeco diz se ainda e o mesmo.
        if (h == null || !h.isAlive() || !inicio(h).equals(d[1])) {
            tela.println("O serviço da porta " + porta + " já tinha parado.");
            return 0;
        }
        derrubar(h);
        tela.println("Serviço da porta " + porta + " parado.");
        return 0;
    }

    static String inicio(ProcessHandle h) {
        return h.info().startInstant().map(Instant::toString).orElse("?");
    }

    static void derrubar(Process p) {
        derrubar(p.toHandle());
    }

    static void derrubar(ProcessHandle h) {
        List<ProcessHandle> todos = new ArrayList<>(h.descendants().toList());
        todos.add(h);
        todos.forEach(ProcessHandle::destroy);
        try {
            for (int i = 0; i < 100 && todos.stream().anyMatch(ProcessHandle::isAlive); i++) {
                Thread.sleep(200);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        todos.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
    }

    // ------------------------------------------------------------------ apoio

    static boolean responde(int porta) {
        for (String host : List.of("127.0.0.1", "::1")) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, porta), 500);
                return true;
            } catch (IOException e) {
                // ninguem neste endereco
            }
        }
        return false;
    }

    static int numero(Map<String, List<String>> o, String nome, int padrao) {
        String v = o.containsKey(nome) ? o.get(nome).get(0) : String.valueOf(padrao);
        if (!v.matches("\\d{1,6}")) {
            throw new Uso(nome + " pede um número");
        }
        return Integer.parseInt(v);
    }

    /** Separa por espaco. Entre aspas, o espaco faz parte da palavra. */
    static List<String> palavras(String t) {
        List<String> l = new ArrayList<>();
        Matcher m = Pattern.compile("(?:\"[^\"]*\"|'[^']*'|[^\\s\"'])+").matcher(t);
        while (m.find()) {
            l.add(m.group().replaceAll("[\"']", ""));
        }
        return l;
    }

    static String ler(Path f) throws IOException {
        return Files.exists(f) ? new String(Files.readAllBytes(f), StandardCharsets.UTF_8) : "";
    }

    static String cortar(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n) + "...";
    }
}
