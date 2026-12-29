import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Junta fontes/diferencas.md (o que muda, medido) com fontes/ajustes.md (quem resolve) e escreve:
 * as referências da skill kraken-diferencas e o bloco DIFERENCAS do Inventario.java.
 * Uso, na raiz deste repositório: java fontes/Tabela.java [--conferir]
 */
public class Tabela {

    static final Map<String, String> GRUPOS = new TreeMap<>(Map.of(
            "A", "Erros silenciosos: status 200 com o resultado errado",
            "B", "JSON de saída",
            "C", "Corpo do pedido",
            "D", "Parâmetros da URL, do cabeçalho e do cookie",
            "E", "Endereço e pedido HTTP",
            "F", "Resposta HTTP",
            "G", "O próprio Java",
            "H", "Injeção, EJB, banco e chamadas a outros sistemas"));

    static final List<String> PROBLEMAS = new ArrayList<>();

    record Linha(String codigo, String muda, String procure, String antes, String mvc, String cxf, String ajuste, String fonte, String situacao) { }

    record Dono(String decisao, String mvc, String cxf, String provas) { }

    public static void main(String[] args) throws IOException {
        boolean soConferir = args.length > 0 && args[0].equals("--conferir");
        String texto = Files.readString(Path.of("fontes/diferencas.md"));
        Map<String, Linha> linhas = new LinkedHashMap<>();
        for (List<String> c : tabela(texto, 9)) {
            linhas.put(c.get(0), new Linha(c.get(0), c.get(1), c.get(2), c.get(3), c.get(4), c.get(5), c.get(6), c.get(7), c.get(8)));
        }
        Map<String, Dono> donos = new LinkedHashMap<>();
        for (List<String> c : tabela(Files.readString(Path.of("fontes/ajustes.md")), 5)) {
            donos.put(c.get(0), new Dono(c.get(1), c.get(2), c.get(3).equals("o mesmo") ? c.get(2) : c.get(3).replaceFirst("^o mesmo, ", c.get(2).replace("$", "\\$") + ", "), c.get(4)));
        }
        linhas.keySet().stream().filter(k -> !donos.containsKey(k)).forEach(k -> PROBLEMAS.add(k + " está em diferencas.md e não em ajustes.md"));
        donos.keySet().stream().filter(k -> !linhas.containsKey(k)).forEach(k -> PROBLEMAS.add(k + " está em ajustes.md e não em diferencas.md"));
        conferirCasos(donos);
        if (!PROBLEMAS.isEmpty()) {
            PROBLEMAS.forEach(p -> System.out.println("ERRO: " + p));
            System.exit(1);
        }

        Map<Path, String> arquivos = new LinkedHashMap<>();
        Map<String, String> links = links(texto);
        GRUPOS.forEach((letra, titulo) -> arquivos.put(Path.of("skills/kraken-diferencas/references/" + letra.toLowerCase() + ".md"), referencia(letra, titulo, linhas, donos, links)));
        Path indice = Path.of("skills/kraken-diferencas/SKILL.md");
        arquivos.put(indice, comIndice(Files.readString(indice), linhas));
        Path inv = Path.of("fontes/Inventario.java");
        arquivos.put(inv, comBloco(Files.readString(inv), linhas, donos));

        int mudou = 0;
        for (Map.Entry<Path, String> a : arquivos.entrySet()) {
            String atual = Files.exists(a.getKey()) ? Files.readString(a.getKey()) : null;
            if (a.getValue().equals(atual)) {
                continue;
            }
            mudou++;
            System.out.println((soConferir ? "DESATUALIZADO: " : "Escrito: ") + a.getKey());
            if (!soConferir) {
                Files.createDirectories(a.getKey().getParent());
                Files.writeString(a.getKey(), a.getValue());
            }
        }
        System.out.println(linhas.size() + " códigos, " + mudou + " arquivos " + (soConferir ? "desatualizados." : "escritos."));
        if (soConferir && mudou > 0) {
            System.out.println("Rode: java fontes/Tabela.java, e depois java testes/Copiar.java");
            System.exit(1);
        }
    }

    /** Linhas de tabela que começam com um código, como A1, e têm a quantidade certa de colunas. As subtabelas têm menos. */
    static List<List<String>> tabela(String texto, int colunas) {
        List<List<String>> l = new ArrayList<>();
        for (String linha : texto.split("\\R")) {
            if (!linha.matches("\\|\\s*[A-H]\\d+\\s*\\|.*")) {
                continue;
            }
            List<String> cs = new ArrayList<>();
            for (String c : linha.strip().replaceAll("^\\||\\|$", "").split("(?<!\\\\)\\|", -1)) {
                cs.add(c.strip());
            }
            if (cs.size() == colunas) {
                l.add(cs);
            }
        }
        return l;
    }

    /** As referências do fim do arquivo, no formato [nome]: https://... */
    static Map<String, String> links(String texto) {
        Map<String, String> l = new LinkedHashMap<>();
        Matcher m = Pattern.compile("(?m)^\\[([\\w-]+)]:\\s*(\\S+)").matcher(texto);
        while (m.find()) {
            l.put(m.group(1), m.group(2));
        }
        return l;
    }

    static String referencia(String letra, String titulo, Map<String, Linha> linhas, Map<String, Dono> donos, Map<String, String> links) {
        StringBuilder sb = new StringBuilder("# " + letra + ". " + titulo + "\n\nGerado por `fontes/Tabela.java`. \"Sem ajuste\" é o que acontece quando ninguém faz nada.\n");
        for (Linha l : linhas.values()) {
            if (!l.codigo().startsWith(letra)) {
                continue;
            }
            Dono d = donos.get(l.codigo());
            sb.append("\n## ").append(l.codigo()).append(" ").append(l.muda()).append("\n\n");
            item(sb, "Procure", l.procure());
            item(sb, "Serviço antigo", l.antes());
            item(sb, "Spring MVC, sem ajuste", l.mvc());
            item(sb, "Apache CXF, sem ajuste", l.cxf());
            item(sb, "Ajuste medido", l.ajuste());
            item(sb, "Quem resolve no MVC (" + d.decisao() + ")", d.mvc().isEmpty() ? "ninguém sozinho: olhe o código do serviço e escreva a decisão" : d.mvc());
            if (!d.cxf().isEmpty() && !d.cxf().equals(d.mvc())) {
                item(sb, "Quem resolve no CXF", d.cxf());
            }
            item(sb, "Situação", l.situacao() + (l.fonte().isEmpty() ? "" : ". Fonte: " + comLinks(l.fonte(), links)));
        }
        return sb.toString();
    }

    static void item(StringBuilder sb, String nome, String valor) {
        if (!valor.isEmpty()) {
            sb.append("- **").append(nome).append(":** ").append(valor.replace("\\|", "|")).append("\n");
        }
    }

    static String comLinks(String s, Map<String, String> links) {
        Matcher m = Pattern.compile("\\[([^]]+)]\\[([\\w-]+)]").matcher(s);
        return m.replaceAll(r -> Matcher.quoteReplacement(links.containsKey(r.group(2)) ? "[" + r.group(1) + "](" + links.get(r.group(2)) + ")" : r.group(1)));
    }

    static String comBloco(String fonte, Map<String, Linha> linhas, Map<String, Dono> donos) {
        String abre = "static final String DIFERENCAS = \"\"\"\n";
        int i = fonte.indexOf(abre) + abre.length();
        int f = fonte.indexOf("        \"\"\";", i);
        if (i < abre.length() || f < 0) {
            throw new IllegalStateException("Não achei o bloco DIFERENCAS no Inventario.java");
        }
        StringBuilder sb = new StringBuilder(fonte.substring(0, i));
        for (Linha l : linhas.values()) {
            Dono d = donos.get(l.codigo());
            String linha = String.join("|", l.codigo(), l.muda(), estado(l.cxf()), estado(l.mvc()), d.decisao(), d.mvc(), d.cxf(), d.provas());
            if (linha.chars().filter(c -> c == '|').count() != 7 || linha.contains("\\") || linha.contains("\"\"\"")) {
                throw new IllegalStateException("Barra ou aspas em lugar que o bloco não aceita: " + linha);
            }
            sb.append("        ").append(linha.endsWith("|") ? linha + "-" : linha).append("\n");
        }
        return sb + fonte.substring(f);
    }

    static String comIndice(String skill, Map<String, Linha> linhas) {
        String abre = "<!-- indice: gerado por fontes/Tabela.java -->\n";
        String fecha = "<!-- fim do indice -->";
        int i = skill.indexOf(abre);
        int f = skill.indexOf(fecha);
        if (i < 0 || f < i) {
            throw new IllegalStateException("Não achei as marcas do índice no SKILL.md da kraken-diferencas");
        }
        StringBuilder sb = new StringBuilder(skill.substring(0, i + abre.length()));
        GRUPOS.forEach((letra, titulo) -> {
            sb.append("\n**").append(letra).append(". ").append(titulo).append(".** ");
            sb.append(linhas.values().stream().filter(l -> l.codigo().startsWith(letra)).map(l -> l.codigo() + " " + minusculo(l.muda())).collect(Collectors.joining("; "))).append(".\n");
        });
        return sb.append("\n").append(skill.substring(f)).toString();
    }

    /** Primeira letra minúscula, menos em sigla e em nome de classe. */
    static String minusculo(String s) {
        return s.length() > 1 && Character.isUpperCase(s.charAt(0)) && Character.isLowerCase(s.charAt(1)) && !s.matches("(Accept|Location|Allow|Content|Spring|Liberty)\\b.*")
                ? Character.toLowerCase(s.charAt(0)) + s.substring(1) : s;
    }

    static String estado(String depois) {
        return depois.matches("(?i)igual\\b.*") ? "igual" : "muda";
    }

    /** Todo caso citado, como GERAL-v-wadl, precisa existir no gerador de variações. */
    static void conferirCasos(Map<String, Dono> donos) throws IOException {
        String contrato = Files.readString(Path.of("fontes/Contrato.java"));
        donos.forEach((k, d) -> {
            Matcher m = Pattern.compile("(?:GERAL|\\*)-v-([a-z-]*[a-z])").matcher(d.provas());
            while (m.find()) {
                if (!contrato.contains("\"" + m.group(1)) && !contrato.contains("-v-" + m.group(1)) && !List.of("options", "head").contains(m.group(1))) {
                    PROBLEMAS.add(k + " cita o caso " + m.group() + ", que o Contrato.java não gera");
                }
            }
        });
    }
}
