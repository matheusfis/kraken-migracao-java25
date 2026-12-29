import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Leva as ferramentas de fontes/ para a pasta scripts/ da skill de cada uma, trocando cada letra acentuada pelo codigo dela.
 * Assim as ferramentas compilam em qualquer maquina, mesmo com outro charset. Uso, na raiz: java testes/Copiar.java
 */
public class Copiar {
    public static void main(String[] args) throws Exception {
        for (String f : List.of("Inventario.java", "Contrato.java", "Espec.java", "Guarda.java", "Camada.java", "Mudancas.java", "Servico.java", "Libs.java")) {
            StringBuilder s = new StringBuilder();
            for (char c : Files.readString(Path.of("fontes", f)).replace("\r\n", "\n").toCharArray()) {
                s.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            Path scripts = Path.of("skills", f.equals("Camada.java") ? "kraken-rotas-mvc" : f.equals("Mudancas.java") || f.equals("Servico.java") ? "kraken-comparacao" : f.equals("Libs.java") ? "kraken-libs" : "kraken-especificacao", "scripts");
            Files.createDirectories(scripts);
            Files.writeString(scripts.resolve(f), s.toString());
            System.out.println("Copiado: " + f);
        }
    }
}
