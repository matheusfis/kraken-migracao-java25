import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Leva a camada de compatibilidade da skill para o servi\u00e7o e confere se ningu\u00e9m mexeu nela.
 *
 * <pre>
 * java Camada.java copiar   PASTA_DA_CAMADA PACOTE [PASTA_DO_CODIGO]
 * java Camada.java conferir PASTA_DA_CAMADA PACOTE [PASTA_DO_CODIGO]
 * </pre>
 *
 * PASTA_DA_CAMADA \u00e9 assets/compatibilidade, dentro da skill. PASTA_DO_CODIGO \u00e9 src/main/java, a n\u00e3o ser que o servi\u00e7o use outra.
 * Sai com c\u00f3digo 0 quando est\u00e1 tudo certo e 1 quando algum arquivo falta ou foi alterado.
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
            System.err.println("N\u00e3o achei classes em " + origem + ". A pasta \u00e9 assets/compatibilidade, na skill kraken-rotas-mvc, ou assets/seguranca, na skill kraken-seguranca.");
            System.exit(2);
        }
        Path destino = Path.of(args.length > 3 ? args[3] : "src/main/java").resolve(pacote.replace('.', '/'));
        System.exit(args[0].equals("copiar") ? copiar(origem, destino, pacote) : conferir(origem, destino, pacote));
    }

    private static int copiar(Path origem, Path destino, String pacote) throws IOException {
        Files.createDirectories(destino);
        List<Path> arquivos = arquivos(origem);
        for (Path f : arquivos) {
            Files.writeString(destino.resolve(f.getFileName()), noPacote(f, pacote));
        }
        System.out.println(arquivos.size() + " classes em " + destino.toString().replace('\\', '/') + ". N\u00e3o edite nenhuma.");
        System.out.println(Files.exists(origem.resolve("ComoAntes.java"))
                ? "A aplica\u00e7\u00e3o encontra a camada sozinha se este pacote estiver dentro do pacote do @SpringBootApplication. Se n\u00e3o estiver, use @Import(ComoAntes.class)."
                : "O jeito de ligar est\u00e1 na skill de onde vieram estas classes.");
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
        System.out.println(problemas.isEmpty() ? "CAMADA IGUAL \u00e0 da skill, em " + destino.toString().replace('\\', '/') + "."
                : "CAMADA DIFERENTE da skill em " + problemas.size() + " arquivos. As medi\u00e7\u00f5es s\u00f3 valem para a camada sem mudan\u00e7a.");
        return problemas.isEmpty() ? 0 : 1;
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
