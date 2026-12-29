import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Leva a camada de compatibilidade da skill para o serviço e confere se ninguém mexeu nela.
 *
 * <pre>
 * java Camada.java copiar   PASTA_DA_CAMADA PACOTE [PASTA_DO_CODIGO]
 * java Camada.java conferir PASTA_DA_CAMADA PACOTE [PASTA_DO_CODIGO]
 * </pre>
 *
 * PASTA_DA_CAMADA é assets/compatibilidade, dentro da skill. PASTA_DO_CODIGO é src/main/java, a não ser que o serviço use outra.
 * Sai com código 0 quando está tudo certo e 1 quando algum arquivo falta ou foi alterado, ou quando o log do serviço está em DEBUG para o pacote da camada.
 */
public class Camada {
    private static final String PACOTE_ORIGINAL = "(?m)^package exemplo\\.\\w+;";

    public static void main(String[] args) throws IOException {
        if (args.length < 3 || !List.of("copiar", "conferir").contains(args[0])) {
            System.err.println("Uso: java Camada.java copiar|conferir PASTA_DA_CAMADA PACOTE [src/main/java]");
            System.exit(2);
        }
        Path origem = Path.of(args[1]);
        String pacote = args[2];
        if (!pacote.matches("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*")) {
            System.err.println("O pacote precisa ser um nome Java, como br.com.empresa.servico.compatibilidade. Veio: " + pacote);
            System.exit(2);
        }
        if (!Files.isDirectory(origem) || arquivos(origem).isEmpty()) {
            System.err.println("Não achei classes em " + origem + ". A pasta é assets/compatibilidade, na skill kraken-rotas-mvc, ou assets/seguranca, na skill kraken-seguranca.");
            System.exit(2);
        }
        Path fonte = Path.of(args.length > 3 ? args[3] : "src/main/java");
        Path destino = fonte.resolve(pacote.replace('.', '/'));
        int codigo = args[0].equals("copiar") ? copiar(origem, destino, pacote) : conferir(origem, destino, pacote);
        String log = logAlto(fonte.resolveSibling("resources"), pacote);
        if (!log.isEmpty()) {
            System.out.println("LOG: " + log);
        }
        System.exit(args[0].equals("conferir") && !log.isEmpty() ? 1 : codigo);
    }

    private static int copiar(Path origem, Path destino, String pacote) throws IOException {
        Files.createDirectories(destino);
        List<Path> arquivos = arquivos(origem);
        for (Path f : arquivos) {
            Files.writeString(destino.resolve(f.getFileName()), noPacote(f, pacote));
        }
        System.out.println(arquivos.size() + " classes em " + destino.toString().replace('\\', '/') + ". Não edite nenhuma.");
        System.out.println(Files.exists(origem.resolve("ComoAntes.java"))
                ? "A aplicação encontra a camada sozinha se este pacote estiver dentro do pacote do @SpringBootApplication. Se não estiver, use @Import(ComoAntes.class)."
                : "O jeito de ligar está na skill de onde vieram estas classes.");
        return 0;
    }

    private static int conferir(Path origem, Path destino, String pacote) throws IOException {
        List<String> problemas = new ArrayList<>();
        for (Path f : arquivos(origem)) {
            Path copia = destino.resolve(f.getFileName());
            if (!Files.exists(copia)) {
                problemas.add("falta " + f.getFileName());
            } else if (!Files.readString(copia).replace("\r\n", "\n").equals(noPacote(f, pacote))) {
                problemas.add("alterado " + f.getFileName());
            }
        }
        problemas.forEach(p -> System.out.println("CAMADA: " + p));
        System.out.println(problemas.isEmpty() ? "CAMADA IGUAL à da skill, em " + destino.toString().replace('\\', '/') + "."
                : "CAMADA DIFERENTE da skill em " + problemas.size() + " arquivos. As medições só valem para a camada sem mudança.");
        return problemas.isEmpty() ? 0 : 1;
    }

    /**
     * As classes copiadas moram dentro do pacote do serviço. Se o log dele está em DEBUG, o que o Spring escreve por elas entra junto:
     * uma linha ou mais por chamada, que o serviço antigo não tinha.
     */
    private static String logAlto(Path recursos, String pacote) throws IOException {
        String dono = "", nivel = "", arquivo = "";
        for (String nome : List.of("logback.xml", "logback-spring.xml", "application.properties")) {
            Path f = recursos.resolve(nome);
            if (!Files.exists(f)) {
                continue;
            }
            boolean xml = nome.endsWith(".xml");
            String texto = new String(Files.readAllBytes(f), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
            Matcher m = Pattern.compile(xml ? "<logger\\b[^>]*>" : "(?m)^\\s*logging\\.level\\.([\\w.$-]+)\\s*[=:]\\s*(\\w+)").matcher(texto);
            while (m.find()) {
                String quem = xml ? atributo(m.group(), "name") : m.group(1), qual = xml ? atributo(m.group(), "level") : m.group(2);
                if (!quem.isEmpty() && !qual.isEmpty() && (pacote + ".").startsWith(quem + ".") && quem.length() >= dono.length()) {
                    dono = quem;
                    nivel = qual.toUpperCase();
                    arquivo = nome;
                }
            }
        }
        return !nivel.matches("DEBUG|TRACE|ALL") ? "" : arquivo + " dá nível " + nivel + " a " + dono + ", e as classes copiadas estão dentro dele. O log ganha linhas a cada chamada, que o serviço antigo não tinha. Acrescente "
                + (arquivo.endsWith(".xml") ? "<logger name=\"" + pacote + "\" level=\"INFO\"/>." : "logging.level." + pacote + "=INFO.");
    }

    private static String atributo(String marca, String nome) {
        Matcher m = Pattern.compile("\\b" + nome + "\\s*=\\s*[\"']([^\"']*)[\"']").matcher(marca);
        return m.find() ? m.group(1).trim() : "";
    }

    private static List<Path> arquivos(Path origem) throws IOException {
        try (Stream<Path> s = Files.list(origem)) {
            return s.filter(f -> f.toString().endsWith(".java")).sorted().toList();
        }
    }

    private static String noPacote(Path arquivo, String pacote) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8).replace("\r\n", "\n").replaceFirst(PACOTE_ORIGINAL, "package " + pacote + ";");
    }
}
