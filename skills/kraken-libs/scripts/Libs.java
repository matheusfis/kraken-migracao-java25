import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Kraken: as libs da empresa em uma migracao para Java 25 e Spring Boot 4.
 *
 * Lista as que o projeto usa, escreve uma pergunta por lib e so depois da resposta procura no repositorio Maven da empresa
 * (JFrog Artifactory ou outro) uma versao que sirva. Quem fala com o repositorio e o Maven, com o endereco e a credencial
 * do settings.xml da pessoa: esta ferramenta nao le, nao pede e nao escreve credencial. Roda no JDK 17 ou mais novo.
 */
public class Libs {

    static final String AJUDA = """
        Uso, na raiz do projeto: java Libs.java COMANDO [op\u00e7\u00f5es]
          listar                     mostra os groupId do projeto, para a pessoa dizer quais s\u00e3o da empresa
          listar --empresa G[,G2]    lista as libs da empresa: as declaradas, as que v\u00eam de carona, o parent, os BOMs e os plugins
              --jars DIR             pasta com as depend\u00eancias copiadas, para dizer onde cada lib \u00e9 usada (padr\u00e3o: target/libs)
              --gravar               escreve uma d\u00favida por lib no proposal.md
          consultar                  para cada d\u00favida de lib j\u00e1 respondida, procura a vers\u00e3o que serve e escreve relatorios/libs.md
          consultar --artefato G:A   procura uma lib s\u00f3, sem ler o proposal.md
          olhar ARQUIVO.jar          diz se um jar serve, sem falar com o reposit\u00f3rio
          conferir --empresa G       confere se toda lib tem resposta, consulta e uma linha na decis\u00e3o D06
          pronta --empresa G         o mesmo, e mais: na especifica\u00e7\u00e3o de uma lib, nada por preencher nem d\u00favida em aberto
        Op\u00e7\u00f5es de todos:
          --projeto DIR   o projeto (padr\u00e3o: a pasta atual)
          --pasta DIR     pasta da mudan\u00e7a (padr\u00e3o: openspec/changes/migrar-java25, ou a \u00fanica que existe em openspec/changes)
          --boot VERSAO   Spring Boot do projeto novo (padr\u00e3o: 4.2.1)
          --versoes N     quantas vers\u00f5es olhar, da mais nova para a mais antiga (padr\u00e3o: 6)
          --settings ARQ  outro settings.xml para o Maven
        C\u00f3digo de sa\u00edda: 0 deu certo, 1 falta algo, 2 uso errado ou \u00e9 preciso perguntar \u00e0 pessoa.
        """;

    static final Map<String, String> OP = new LinkedHashMap<>();
    static Path projeto;
    static Path pasta;
    static String boot;
    static PrintStream tela;

    public static void main(String[] args) throws Exception {
        tela = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        System.exit(executar(args));
    }

    static int executar(String[] args) throws Exception {
        OP.clear();
        List<String> soltos = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--gravar")) {
                OP.put("gravar", "sim");
            } else if (args[i].matches("--(empresa|jars|artefato|projeto|pasta|boot|versoes|settings)") && i + 1 < args.length) {
                OP.put(args[i].substring(2), args[++i]);
            } else if (args[i].startsWith("--")) {
                tela.println("Op\u00e7\u00e3o que n\u00e3o conhe\u00e7o ou sem valor: " + args[i] + "\n\n" + AJUDA);
                return 2;
            } else {
                soltos.add(args[i]);
            }
        }
        projeto = Path.of(OP.getOrDefault("projeto", "")).toAbsolutePath().normalize();
        pasta = projeto.resolve(OP.getOrDefault("pasta", pastaPadrao()));
        boot = OP.getOrDefault("boot", "4.2.1");
        String comando = soltos.isEmpty() ? "" : soltos.get(0);
        if (!OP.getOrDefault("versoes", "6").matches("[1-9]\\d?") || !boot.matches("[\\w.-]+") || !OP.getOrDefault("artefato", "a:a").matches(COORDENADA)) {
            tela.println("Valor inv\u00e1lido em --versoes, --boot ou --artefato.\n\n" + AJUDA);
            return 2;
        }
        return switch (comando) {
            case "listar" -> listar();
            case "consultar" -> consultar();
            case "conferir" -> conferir(false);
            case "pronta" -> conferir(true);
            case "olhar" -> soltos.size() == 2 ? olhar(Path.of(soltos.get(1))) : uso();
            default -> uso();
        };
    }

    static int uso() {
        tela.println(AJUDA);
        return 2;
    }

    // ------------------------------------------------------------------ listar

    static final String COORDENADA = "[A-Za-z_][\\w.-]*:[A-Za-z_][\\w.-]*";

    /** Uma lib do projeto. O papel diz de onde ela vem: declarada, de carona, parent, BOM ou plugin. */
    record Lib(String grupo, String nome, String versao, String papel, String quemTraz) {
        String ga() {
            return grupo + ":" + nome;
        }
    }

    static int listar() throws Exception {
        List<Lib> todas = libsDoProjeto();
        if (todas == null) {
            return 1;
        }
        if (!OP.containsKey("empresa")) {
            String meu = raizDoGrupo(grupoDoProjeto());
            Map<String, Integer> grupos = new TreeMap<>();
            todas.forEach(l -> grupos.merge(l.grupo, 1, Integer::sum));
            tela.println("groupId deste projeto: " + grupoDoProjeto() + "\n\ngroupId das depend\u00eancias:");
            grupos.forEach((g, n) -> tela.println("  " + g + " (" + n + ")" + (!meu.isEmpty() && dentro(g, meu) ? "   <- come\u00e7a como o do projeto: deve ser da empresa" : "")));
            tela.println("\nPergunte \u00e0 pessoa quais destes s\u00e3o da empresa e rode de novo: listar --empresa " + (meu.isEmpty() ? "GRUPO" : meu) + (grupos.isEmpty() ? "" : "[,OUTRO]")
                    + "\nUma lib da empresa pode ter um groupId que n\u00e3o parece da empresa. Por isso a pergunta.");
            return 2;
        }
        List<Lib> libs = daEmpresa(todas);
        if (libs.isEmpty()) {
            tela.println("Nenhuma lib com groupId " + OP.get("empresa") + ". Confirme o groupId com a pessoa antes de escrever que o servi\u00e7o n\u00e3o usa lib da empresa.");
            return 0;
        }
        List<String> linhas = new ArrayList<>();
        Path proposta = pasta.resolve("proposal.md");
        String texto = Files.exists(proposta) ? ler(proposta) : "";
        int numero = maiorDuvida(texto);
        tela.println("Libs da empresa: " + libs.size() + "\n");
        for (Lib l : libs) {
            String uso = uso(l);
            tela.println("- " + l.ga() + " " + l.versao + ": " + l.papel + (l.quemTraz == null ? "" : ", trazida por " + l.quemTraz) + ". " + uso);
            if (soDeCarona(l, uso)) {
                continue;
            }
            if (duvidaDe(texto, l.ga()) != null) {
                tela.println("    j\u00e1 tem d\u00favida no proposal.md");
                continue;
            }
            linhas.add(String.format("- [ ] DUVIDA-%02d: ", ++numero) + MARCA + l.ga() + "` " + l.versao + ", " + l.papel + ". " + uso
                    + " No projeto novo, o que fazer: `manter`, `trocar por groupId:artifactId` ou `sem lib`, dizendo o que a arquitetura recomenda no lugar?");
        }
        avisoDoServidor();
        if (libs.stream().anyMatch(l -> l.papel.equals("de carona"))) {
            tela.println("\nA que vem de carona e o c\u00f3digo n\u00e3o usa direto n\u00e3o ganha d\u00favida: a decis\u00e3o \u00e9 sobre quem a traz. A consulta olha se a vers\u00e3o nova ainda traz alguma presa ao javax.");
        }
        if (linhas.isEmpty()) {
            return 0;
        }
        if (OP.containsKey("gravar")) {
            if (texto.isEmpty()) {
                tela.println("\nN\u00e3o achei " + proposta + ". Prepare a pasta da mudan\u00e7a antes de usar --gravar.");
                return 1;
            }
            Files.writeString(proposta, comDuvidas(texto, linhas));
            tela.println("\nEscrevi " + linhas.size() + " d\u00favida(s) no proposal.md. Fa\u00e7a essas perguntas \u00e0 pessoa agora, antes de consultar o reposit\u00f3rio.");
        } else {
            tela.println("\nD\u00favidas para o proposal.md (com --gravar, eu mesmo escrevo):\n");
            linhas.forEach(tela::println);
        }
        return 0;
    }

    static final String MARCA = "Lib da empresa `";

    /** Poe as linhas no lugar da duvida que o modelo deixou por preencher ou, sem ela, depois da ultima duvida. */
    static String comDuvidas(String texto, List<String> linhas) {
        List<String> t = new ArrayList<>(List.of(texto.replace("\r\n", "\n").split("\n", -1)));
        t.removeIf(l -> l.matches("- \\[ \\] DUVIDA-\\d+: PREENCHER.*"));
        int onde = -1;
        for (int i = 0; i < t.size(); i++) {
            if (t.get(i).matches("\\s*- \\[[ xX]\\] .*DUVIDA-\\d+.*")) {
                onde = i;
            }
        }
        if (onde < 0) {
            while (!t.isEmpty() && t.get(t.size() - 1).isBlank()) {
                t.remove(t.size() - 1);
            }
            if (t.stream().noneMatch(l -> l.startsWith("## D\u00favidas"))) {
                t.addAll(List.of("", "## D\u00favidas"));
            }
            t.add("");
            onde = t.size() - 1;
        }
        t.addAll(onde + 1, linhas);
        String r = String.join("\n", t);
        return r.endsWith("\n") ? r : r + "\n";
    }

    static int maiorDuvida(String texto) {
        int n = 0;
        for (String l : texto.split("\n")) {
            Matcher m = Pattern.compile("DUVIDA-(\\d+)").matcher(l);
            if (m.find() && !l.contains("PREENCHER")) {
                n = Math.max(n, Integer.parseInt(m.group(1)));
            }
        }
        return n;
    }

    static List<Lib> daEmpresa(List<Lib> todas) {
        List<String> donos = Stream.of(OP.getOrDefault("empresa", "").split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        Map<String, Lib> r = new LinkedHashMap<>();
        for (Lib l : todas) {
            if (donos.stream().anyMatch(d -> dentro(l.grupo, d))) {
                Lib antes = r.get(l.ga());
                if (antes == null || antes.papel.equals("de carona")) {
                    r.put(l.ga(), l);
                }
            }
        }
        return new ArrayList<>(r.values());
    }

    static boolean dentro(String grupo, String dono) {
        return grupo.equals(dono) || grupo.startsWith(dono + ".");
    }

    /** br.com.empresa.time vira br.com.empresa; com.empresa.time vira com.empresa. */
    static String raizDoGrupo(String g) {
        String[] p = g.split("\\.");
        int n = p.length > 2 && p[0].length() == 2 && Set.of("com", "org", "net", "gov", "co").contains(p[1]) ? 3 : 2;
        return Stream.of(p).limit(n).collect(Collectors.joining("."));
    }

    static String grupoDoProjeto() throws Exception {
        Element pom = pom(projeto.resolve("pom.xml"));
        String g = filho(pom, "groupId");
        Element pai = elemento(pom, "parent");
        return g != null ? g : pai == null ? "" : String.valueOf(filho(pai, "groupId"));
    }

    /** Tudo o que o projeto usa, dito pelo Maven, mais parent, BOMs e plugins, lidos nos pom.xml. Null se nao ha pom.xml. */
    static List<Lib> libsDoProjeto() throws Exception {
        if (!Files.exists(projeto.resolve("pom.xml"))) {
            tela.println("N\u00e3o achei pom.xml em " + projeto + ". Esta ferramenta l\u00ea projetos Maven. Em Gradle, liste as libs da empresa \u00e0 m\u00e3o, uma d\u00favida para cada.");
            return null;
        }
        List<Path> poms = new ArrayList<>();
        modulos(projeto.resolve("pom.xml"), poms);
        Set<String> meus = new LinkedHashSet<>();
        for (Path p : poms) {
            Element e = pom(p);
            Element pai = elemento(e, "parent");
            meus.add((filho(e, "groupId") != null ? filho(e, "groupId") : pai == null ? "" : filho(pai, "groupId")) + ":" + filho(e, "artifactId"));
        }
        List<Lib> r = new ArrayList<>();
        for (Path p : poms) {
            Element e = pom(p);
            Element pai = elemento(e, "parent");
            if (pai != null) {
                r.add(new Lib(filho(pai, "groupId"), filho(pai, "artifactId"), valor(e, filho(pai, "version")), "parent do pom.xml", null));
            }
            NodeList ds = e.getElementsByTagName("dependency");
            for (int i = 0; i < ds.getLength(); i++) {
                Element d = (Element) ds.item(i);
                if ("import".equals(filho(d, "scope"))) {
                    r.add(new Lib(valor(e, filho(d, "groupId")), filho(d, "artifactId"), valor(e, filho(d, "version")), "BOM importado", null));
                }
            }
            NodeList ps = e.getElementsByTagName("plugin");
            for (int i = 0; i < ps.getLength(); i++) {
                Element d = (Element) ps.item(i);
                if (filho(d, "groupId") != null) {
                    r.add(new Lib(valor(e, filho(d, "groupId")), filho(d, "artifactId"), valor(e, filho(d, "version")), "plugin do build", null));
                }
            }
        }
        Path arvore = Files.createTempFile("kraken-arvore", ".txt");
        try {
            Files.delete(arvore);
            Saida s = maven(projeto, List.of("dependency:tree", "-DoutputFile=" + arvore, "-DappendOutput=true", "-DoutputType=text"));
            if (s.codigo == 0 && Files.exists(arvore)) {
                r.addAll(arvore(ler(arvore)));
            } else {
                tela.println("AVISO: o Maven n\u00e3o montou a \u00e1rvore de depend\u00eancias (" + motivo(s.texto) + "). Li s\u00f3 o que est\u00e1 escrito no pom.xml: faltam as libs que v\u00eam de carona ou do parent.\n");
                for (Path p : poms) {
                    Element e = pom(p);
                    Element deps = elemento(e, "dependencies");
                    for (Element d : deps == null ? List.<Element>of() : filhos(deps, "dependency")) {
                        r.add(new Lib(valor(e, filho(d, "groupId")), filho(d, "artifactId"), valor(e, filho(d, "version")), "declarada", null));
                    }
                }
            }
        } finally {
            Files.deleteIfExists(arvore);
        }
        r.removeIf(l -> l.grupo == null || l.nome == null || meus.contains(l.ga()));
        return r;
    }

    static void modulos(Path pom, List<Path> r) throws Exception {
        if (!Files.exists(pom) || r.contains(pom)) {
            return;
        }
        r.add(pom);
        Element m = elemento(pom(pom), "modules");
        for (Element x : m == null ? List.<Element>of() : filhos(m, "module")) {
            Path p = pom.getParent().resolve(x.getTextContent().trim()).normalize();
            modulos(p.toString().endsWith(".xml") ? p : p.resolve("pom.xml"), r);
        }
    }

    /** Le a saida em texto do dependency:tree. O recuo diz quem trouxe cada lib. */
    static List<Lib> arvore(String texto) {
        List<Lib> r = new ArrayList<>();
        List<String> caminho = new ArrayList<>();
        for (String l : texto.split("\r?\n")) {
            Matcher m = Pattern.compile("^((?:[| ]  )*)(?:[+\\\\]- )?([\\w.-]+(?::[\\w.${}-]+){3,5})(?: .*)?$").matcher(l);
            if (!m.find()) {
                continue;
            }
            String[] c = m.group(2).split(":");
            boolean raiz = !l.contains("- ") || l.indexOf("- ") > m.end(1) + 1;
            int nivel = raiz ? 0 : m.group(1).length() / 3 + 1;
            while (caminho.size() > nivel) {
                caminho.remove(caminho.size() - 1);
            }
            caminho.add(c[0] + ":" + c[1]);
            if (nivel > 0 && c.length >= 5) {
                r.add(new Lib(c[0], c[1], c[c.length - 2], nivel == 1 ? "declarada" : "de carona", nivel == 1 ? null : caminho.get(1)));
            }
        }
        return r;
    }

    /** Onde o codigo usa a lib, pelas classes que estao no jar dela. */
    static String uso(Lib l) throws IOException {
        if (l.papel.equals("parent do pom.xml") || l.papel.equals("BOM importado") || l.papel.equals("plugin do build")) {
            return "Ela age no build, e n\u00e3o no c\u00f3digo.";
        }
        Path jar = null;
        Path dir = projeto.resolve(OP.getOrDefault("jars", "target/libs"));
        if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.walk(dir)) {
                jar = s.filter(p -> p.getFileName().toString().equals(l.nome + "-" + l.versao + ".jar")).findFirst().orElse(null);
            }
        }
        if (jar == null) {
            return "Sem o jar em " + OP.getOrDefault("jars", "target/libs") + ", n\u00e3o sei onde o c\u00f3digo usa.";
        }
        Jar j = lerJar(jar);
        Set<String> classes = j.classes.stream().map(c -> c.replace('/', '.').replace('$', '.')).collect(Collectors.toSet());
        Set<String> pacotes = classes.stream().filter(c -> c.contains(".")).map(c -> c.substring(0, c.lastIndexOf('.'))).collect(Collectors.toSet());
        List<String> onde = new ArrayList<>();
        try (Stream<Path> s = Files.walk(projeto)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".java") && barra(projeto.relativize(p)).matches("(?:.*/)?src/main/.*")).sorted().toList()) {
                String[] t = ler(f).split("\n");
                for (int i = 0; i < t.length; i++) {
                    Matcher m = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([\\w.]+?)(\\.\\*)?\\s*;").matcher(t[i]);
                    if (m.find() && (m.group(2) != null && pacotes.contains(m.group(1)) || classes.contains(m.group(1)) || classes.contains(m.group(1).replaceFirst("\\.\\w+$", "")))) {
                        onde.add(barra(projeto.relativize(f)) + ":" + (i + 1));
                        break;
                    }
                }
            }
        }
        Set<String> pecas = new TreeSet<>(j.agemSozinhas);
        Path inventario = pasta.resolve("inventario.json");
        if (Files.exists(inventario)) {
            // O inventario (E23) diz que rota, filtro ou tratador de erro o servidor achava dentro do jar.
            Matcher m = Pattern.compile(Pattern.quote(jar.getFileName().toString()) + " \\(([^)\"]+)\\)").matcher(ler(inventario));
            while (m.find()) {
                pecas.add(m.group(1));
            }
        }
        String sozinha = pecas.isEmpty() ? "" : " Hoje age sozinha, sem o c\u00f3digo chamar: " + poucos(pecas, 5) + ". Trocar ou tirar muda a API.";
        return (onde.isEmpty() ? "Nenhum import direto no c\u00f3digo." : "Usada em " + onde.size() + " arquivo(s): " + poucos(onde, 3) + ".") + sozinha;
    }

    /** A que vem de carona so interessa por si quando o codigo importa classe dela: sem quem a traz, o servico nao compila. */
    static boolean soDeCarona(Lib l, String uso) {
        return l.papel.equals("de carona") && !uso.startsWith("Usada");
    }

    /** O Liberty tambem carrega jar de fora do WAR. O pom.xml nao mostra esses. */
    static void avisoDoServidor() throws IOException {
        try (Stream<Path> s = Files.walk(projeto)) {
            for (Path f : s.filter(p -> p.getFileName().toString().equals("server.xml") && !barra(p).contains("/target/")).toList()) {
                if (Pattern.compile("<(?:library|fileset|folder|file)\\b[^>]*(?:\\.jar|\\bdir=|<fileset)|LibraryRef=").matcher(ler(f)).find()) {
                    tela.println("AVISO: " + barra(projeto.relativize(f)) + " carrega libs do servidor, que n\u00e3o aparecem no pom.xml. Abra o arquivo e veja se alguma \u00e9 da empresa.");
                }
            }
        }
    }

    // --------------------------------------------------------------- respostas

    /** A linha da duvida desta lib, ou null. */
    static String duvidaDe(String texto, String ga) {
        return texto.lines().filter(l -> l.contains(MARCA + ga + "`")).findFirst().orElse(null);
    }

    /** O que a pessoa respondeu. O tipo e manter, trocar, sem lib ou aberta. */
    record Resposta(String tipo, List<String> alvos, String texto) { }

    static Resposta resposta(String linha, String ga) {
        Matcher m = Pattern.compile("(?i)^\\s*- \\[x\\] .*?Resposta:\\s*(.+?)\\s*(\\([^()]*\\d{2}/\\d{2}/\\d{4}\\))?\\s*$").matcher(linha);
        if (!m.find()) {
            return new Resposta("aberta", List.of(), "");
        }
        String r = m.group(1).replaceAll("^[`\"'*]+", "").trim();
        String inicio = r.toLowerCase(Locale.ROOT);
        if (inicio.matches("(?s)(manter|mant[e\u00e9]m|mantenha|mantemos|a mesma|mesma|continua)\\b.*")) {
            return new Resposta("manter", List.of(ga), r);
        }
        if (inicio.matches("(?s)(trocar|troca|troque|trocamos|substituir)\\b.*")) {
            List<String> alvos = new ArrayList<>();
            Matcher c = Pattern.compile("(?<![\\w.:/-])" + COORDENADA + "(?![\\w/])").matcher(r);
            while (c.find()) {
                String a = c.group().replaceAll("[.]+$", "");
                if (!a.equals(ga) && !alvos.contains(a)) {
                    alvos.add(a);
                }
            }
            return new Resposta("trocar", alvos, r);
        }
        return new Resposta(inicio.matches("(?s)sem (a )?lib\\b.*") ? "sem lib" : "outra", List.of(), r);
    }

    static List<String> perguntadas(String texto) {
        List<String> r = new ArrayList<>();
        Matcher m = Pattern.compile(Pattern.quote(MARCA) + "(" + COORDENADA + ")`").matcher(texto);
        while (m.find()) {
            r.add(m.group(1));
        }
        return r;
    }

    // --------------------------------------------------------------- consultar

    static int consultar() throws Exception {
        if (OP.containsKey("artefato")) {
            Busca b = buscar(OP.get("artefato"));
            tela.println(relato(b));
            return b.erro != null ? 1 : 0;
        }
        Path proposta = pasta.resolve("proposal.md");
        String texto = Files.exists(proposta) ? ler(proposta) : "";
        List<String> libs = perguntadas(texto);
        if (libs.isEmpty()) {
            tela.println("O proposal.md n\u00e3o tem d\u00favida de lib da empresa. Rode antes: listar --empresa GRUPO --gravar");
            return 2;
        }
        StringBuilder sb = new StringBuilder("# Libs da empresa no reposit\u00f3rio Maven\n\nGerado por `Libs.java consultar` em " + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + ", para Spring Boot " + boot + " e Java 25. N\u00e3o edite \u00e0 m\u00e3o: rode de novo.\n\n" + LIMITE + "\n");
        int abertas = 0;
        int erros = 0;
        for (String ga : libs) {
            Resposta r = resposta(duvidaDe(texto, ga), ga);
            sb.append("\n## ").append(ga).append("\n\n");
            if (r.tipo.equals("aberta")) {
                abertas++;
                sb.append("Ainda sem resposta. N\u00e3o consultei: primeiro a pessoa diz o que fazer com ela.\n");
                continue;
            }
            sb.append("Resposta da pessoa: ").append(r.texto).append("\n\n");
            if (r.tipo.equals("trocar") && r.alvos.isEmpty()) {
                erros++;
                sb.append("FALTA: a resposta manda trocar e n\u00e3o diz por qual lib. Pe\u00e7a o groupId:artifactId.\n");
            } else if (r.alvos.isEmpty()) {
                sb.append("Nada a consultar: a lib sai. Escreva na D06 o que entra no lugar.\n");
            }
            for (String alvo : r.alvos) {
                Busca b = buscar(alvo);
                erros += b.erro != null ? 1 : 0;
                sb.append(relato(b)).append("\n");
                if (b.erro != null && r.tipo.equals("manter")) {
                    sb.append("O projeto j\u00e1 usa essa lib. Se o build dele passa nesta m\u00e1quina, ela vem de um reposit\u00f3rio que a consulta n\u00e3o viu.\n");
                }
            }
        }
        Path rel = pasta.resolve("relatorios/libs.md");
        Files.createDirectories(rel.getParent());
        Files.writeString(rel, sb.toString());
        tela.println(sb);
        tela.println("Escrevi " + barra(projeto.relativize(rel)) + ".");
        if (abertas > 0) {
            tela.println("FALTA: " + abertas + " lib(s) sem resposta. Pergunte \u00e0 pessoa e rode de novo.");
        }
        return abertas + erros > 0 ? 1 : 0;
    }

    static final String LIMITE = "`SERVE` quer dizer que nada no jar impede o uso. N\u00e3o prova que a lib faz o mesmo que a vers\u00e3o antiga: isso quem prova \u00e9 o build e a compara\u00e7\u00e3o com as grava\u00e7\u00f5es.";

    /** O que se sabe de uma versao publicada. */
    static class Versao {
        String versao;
        String veredito = "SERVE";
        final List<String> motivos = new ArrayList<>();

        void pior(String v, String motivo) {
            if (v.equals("N\u00c3O SERVE") || veredito.equals("SERVE")) {
                veredito = v;
            }
            motivos.add(motivo);
        }
    }

    static class Busca {
        String ga;
        String erro;
        final Set<String> repositorios = new TreeSet<>();
        List<String> estaveis = List.of();
        List<String> deTeste = List.of();
        final List<Versao> vistas = new ArrayList<>();
    }

    static String relato(Busca b) {
        StringBuilder sb = new StringBuilder();
        if (b.erro != null) {
            return "**N\u00e3o sei se existe vers\u00e3o de `" + b.ga + "`.** " + b.erro + "\n";
        }
        Versao boa = b.vistas.stream().filter(v -> v.veredito.equals("SERVE")).findFirst().orElse(null);
        Versao talvez = b.vistas.stream().filter(v -> v.veredito.equals("OLHAR")).findFirst().orElse(null);
        if (boa != null) {
            sb.append("**`").append(b.ga).append(":").append(boa.versao).append("` SERVE.** ");
        } else if (talvez != null) {
            sb.append("**Nenhuma vers\u00e3o serve com certeza. A mais pr\u00f3xima \u00e9 `").append(b.ga).append(":").append(talvez.versao).append("`: OLHAR.** ");
        } else {
            sb.append("**Nenhuma vers\u00e3o vista de `").append(b.ga).append("` serve.** ");
        }
        sb.append("Publicadas: ").append(b.estaveis.size()).append(b.estaveis.isEmpty() ? "" : ", a mais nova \u00e9 a " + b.estaveis.get(0)).append(". Reposit\u00f3rio consultado, pelo id do Maven: ").append(String.join(", ", b.repositorios)).append(".\n");
        if (!b.deTeste.isEmpty()) {
            sb.append("\nH\u00e1 vers\u00f5es de teste que n\u00e3o olhei: ").append(poucos(b.deTeste, 5)).append(". Podem ser a vers\u00e3o nova em preparo: pergunte ao dono da lib.\n");
        }
        if (!b.vistas.isEmpty()) {
            sb.append("\n| Vers\u00e3o | Resultado | O que vi |\n|---|---|---|\n");
            b.vistas.forEach(v -> sb.append("| ").append(v.versao).append(" | ").append(v.veredito).append(" | ").append(String.join("; ", v.motivos).replace("|", "\\|")).append(" |\n"));
        }
        if (boa == null && b.estaveis.size() > b.vistas.size()) {
            sb.append("\nParei na ").append(b.vistas.size()).append("\u00aa de ").append(b.estaveis.size()).append(" vers\u00f5es. Para olhar mais, use --versoes.\n");
        }
        if (boa == null) {
            sb.append("\nPr\u00f3ximo passo: abra uma d\u00favida com as sa\u00eddas poss\u00edveis. Esperar o dono da lib, atualizar a lib com a skill `kraken-atualizar-lib`, trocar por outra ou tirar.\n");
        }
        return sb.toString();
    }

    static Busca buscar(String ga) throws Exception {
        tela.println("Consultando " + ga + "...");
        Busca b = new Busca();
        b.ga = ga;
        Path dir = Files.createTempDirectory("kraken-libs");
        try {
            prepararPasta(dir);
            Files.writeString(dir.resolve("pom.xml"), pomDeConsulta("", ""));
            // O -X so serve para saber onde fica o repositorio local. A saida fica na memoria: ela pode trazer endereco.
            long inicio = System.currentTimeMillis();
            Saida s = maven(dir, List.of("-X", "-U", "dependency:get", "-Dartifact=" + ga + ":LATEST:pom", "-Dtransitive=false"));
            String caminho = ga.split(":")[0].replace('.', '/') + "/" + ga.split(":")[1] + "/";
            Path guardado = repositorioLocal(s.texto).resolve(caminho);
            Set<String> semEla = new TreeSet<>();
            consultados(guardado, inicio, b.repositorios, semEla);
            Matcher m = Pattern.compile("Downloaded from ([^\\s:]+): \\S*/" + Pattern.quote(caminho) + "maven-metadata\\.xml").matcher(s.texto);
            while (m.find()) {
                b.repositorios.add(m.group(1));
            }
            // Falha ao baixar a lista nao derruba o Maven: ele segue com a copia antiga da maquina. Por isso so vale o que foi baixado agora.
            Matcher falha = Pattern.compile("Could not transfer metadata " + Pattern.quote(ga) + "[^\\n]*").matcher(s.texto);
            boolean falhou = falha.find();
            if (falhou && b.repositorios.isEmpty()) {
                b.erro = motivo(falha.group()) + " Isso n\u00e3o quer dizer que ela n\u00e3o existe.";
                return b;
            }
            if (b.repositorios.isEmpty()) {
                b.erro = semEla.isEmpty() ? motivo(s.texto) : "Nenhum reposit\u00f3rio consultado tem uma lib com esse nome. Consultados, pelo id do Maven: " + String.join(", ", semEla)
                        + ". Se o reposit\u00f3rio da empresa n\u00e3o est\u00e1 nessa lista, o Maven desta m\u00e1quina n\u00e3o sabe dele, e a lib pode existir: confira o settings.xml com a pessoa. Se est\u00e1, confira o groupId e o artifactId: a lib pode ter mudado de nome.";
                return b;
            }
            Set<String> versoes = new LinkedHashSet<>();
            for (String id : b.repositorios) {
                Path f = guardado.resolve("maven-metadata-" + id + ".xml");
                if (Files.exists(f)) {
                    NodeList l = pom(f).getElementsByTagName("version");
                    for (int i = 0; i < l.getLength(); i++) {
                        versoes.add(l.item(i).getTextContent().trim());
                    }
                }
            }
            if (versoes.isEmpty()) {
                b.erro = "O reposit\u00f3rio respondeu, e a lista de vers\u00f5es veio vazia.";
                return b;
            }
            if (falhou) {
                tela.println("AVISO: um dos reposit\u00f3rios n\u00e3o respondeu (" + motivo(falha.group()) + "). Pode haver vers\u00e3o que n\u00e3o vi.");
            }
            List<String> ordem = versoes.stream().sorted(Comparator.comparing((String v) -> v, Libs::comparar).reversed()).toList();
            b.deTeste = ordem.stream().filter(Libs::deTeste).toList();
            b.estaveis = ordem.stream().filter(v -> !deTeste(v)).toList();
            for (String v : b.estaveis.stream().limit(Integer.parseInt(OP.getOrDefault("versoes", "6"))).toList()) {
                Versao x = examinar(ga, v);
                b.vistas.add(x);
                if (x.veredito.equals("SERVE")) {
                    break;
                }
            }
        } finally {
            apagar(dir);
        }
        return b;
    }

    /**
     * O que cada repositorio respondeu agora, pelo arquivo que o Maven guarda ao lado da lista de versoes. A tela nao serve para isso:
     * com -ntp no .mvn/maven.config ou no MAVEN_ARGS, comum em empresa, a linha "Downloaded from" some e a lib pareceria nao existir.
     */
    static void consultados(Path guardado, long inicio, Set<String> tem, Set<String> naoTem) throws IOException {
        Path f = guardado.resolve("resolver-status.properties");
        if (!Files.exists(f)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        }
        for (String nome : p.stringPropertyNames()) {
            Matcher m = Pattern.compile("maven-metadata-(.+)\\.xml\\.lastUpdated").matcher(nome);
            if (!m.matches() || !p.getProperty(nome).matches("\\d{1,18}") || Long.parseLong(p.getProperty(nome)) < inicio) {
                continue;
            }
            String erro = p.getProperty("maven-metadata-" + m.group(1) + ".xml.error");
            if (erro == null) {
                tem.add(m.group(1));
            } else if (erro.isEmpty()) {
                naoTem.add(m.group(1));
            }
        }
    }

    /** Baixa uma versao, olha o jar e, se nada a derruba, monta com ela um projeto Spring Boot 4 de mentira e procura o que falta. */
    static Versao examinar(String ga, String v) throws Exception {
        Versao x = new Versao();
        x.versao = v;
        Path dir = Files.createTempDirectory("kraken-lib");
        try {
            prepararPasta(dir);
            Files.writeString(dir.resolve("pom.xml"), pomDeConsulta("", ""));
            Saida s = maven(dir, List.of("dependency:copy", "-Dartifact=" + ga + ":" + v + ":pom", "-DoutputDirectory=" + dir.resolve("pom")));
            Path pom = arquivo(dir.resolve("pom"), ".pom");
            if (s.codigo != 0 || pom == null) {
                x.pior("OLHAR", "n\u00e3o consegui baixar o pom: " + motivo(s.texto));
                return x;
            }
            Element e = pom(pom);
            if ("pom".equals(filho(e, "packaging"))) {
                x.pior("OLHAR", "\u00e9 um pom, sem classes. " + fatosDoPom(e));
                return x;
            }
            s = maven(dir, List.of("dependency:copy", "-Dartifact=" + ga + ":" + v + ":jar", "-DoutputDirectory=" + dir.resolve("lib")));
            Path jar = arquivo(dir.resolve("lib"), ".jar");
            if (s.codigo != 0 || jar == null) {
                x.pior("OLHAR", "n\u00e3o consegui baixar o jar: " + motivo(s.texto));
                return x;
            }
            Jar j = lerJar(jar);
            julgar(x, j);
            if (!j.agemSozinhas.isEmpty()) {
                x.motivos.add("liga sozinha: " + poucos(j.agemSozinhas, 5));
            }
            if (x.veredito.equals("N\u00c3O SERVE")) {
                return x;
            }
            String dep = "<dependency><groupId>" + ga.split(":")[0] + "</groupId><artifactId>" + ga.split(":")[1] + "</artifactId><version>" + v + "</version></dependency>";
            // 1. Sozinha: o que ela pede de verdade.
            Files.writeString(dir.resolve("pom.xml"), pomDeConsulta("", dep));
            s = maven(dir, List.of("dependency:tree", "-DoutputFile=" + dir.resolve("arvore.txt"), "-DoutputType=text", "dependency:copy-dependencies", "-DoutputDirectory=" + dir.resolve("pede"), "-DincludeScope=runtime"));
            if (s.codigo != 0) {
                x.pior("OLHAR", "o que ela pede n\u00e3o baixa: " + motivo(s.texto));
                return x;
            }
            for (Lib l : arvore(ler(dir.resolve("arvore.txt")))) {
                if (l.ga().equals("org.springframework.boot:spring-boot") || l.ga().equals("org.springframework:spring-core")) {
                    boolean doBoot = l.grupo.endsWith(".boot");
                    int novo = doBoot ? 4 : 7;
                    String nome = doBoot ? "Spring Boot " : "Spring Framework ";
                    if (numero(l.versao) != novo) {
                        x.pior("OLHAR", "foi feita para " + nome + l.versao + ", e n\u00e3o para o " + novo);
                    } else {
                        x.motivos.add("pede " + nome + l.versao);
                    }
                }
            }
            for (Path p : jars(dir.resolve("pede"))) {
                if (!p.getFileName().equals(jar.getFileName())) {
                    Jar t = lerJar(p);
                    // As que o Spring Boot 4 ja traz citam javax por conta de partes opcionais, e nao contam.
                    if (!t.velhos.isEmpty() && !doBoot().contains(semVersao(p)) && t.citadas.stream().noneMatch(c -> c.startsWith("jakarta/")) && t.classes.stream().noneMatch(c -> c.startsWith("javax/"))) {
                        x.pior("OLHAR", "traz junto " + p.getFileName() + ", que usa " + poucos(t.velhos, 3));
                    }
                }
            }
            // 2. Dentro de um projeto Spring Boot 4: as classes que ela cita existem?
            if (j.citadas.stream().anyMatch(c -> !j.classes.contains(c))) {
                Files.writeString(dir.resolve("pom.xml"), pomDeConsulta(BOM.formatted(boot), STARTERS + dep));
                s = maven(dir, List.of("dependency:copy-dependencies", "-DoutputDirectory=" + dir.resolve("junto"), "-DincludeScope=runtime"));
                if (s.codigo != 0) {
                    x.pior("OLHAR", "n\u00e3o montei um projeto com ela e o Spring Boot " + boot + ": " + motivo(s.texto));
                    return x;
                }
                ligar(x, j, jars(dir.resolve("junto")));
            }
        } finally {
            apagar(dir);
        }
        return x;
    }

    static Set<String> doBoot;

    /** Os jars que um servico Spring Boot 4 ja tem, sem a versao. Baixa uma vez so. */
    static Set<String> doBoot() throws Exception {
        if (doBoot == null) {
            Path dir = Files.createTempDirectory("kraken-boot");
            try {
                prepararPasta(dir);
                Files.writeString(dir.resolve("pom.xml"), pomDeConsulta(BOM.formatted(boot), STARTERS));
                maven(dir, List.of("dependency:copy-dependencies", "-DoutputDirectory=" + dir.resolve("boot"), "-DincludeScope=runtime"));
                doBoot = jars(dir.resolve("boot")).stream().map(Libs::semVersao).collect(Collectors.toSet());
            } finally {
                apagar(dir);
            }
        }
        return doBoot;
    }

    static String semVersao(Path jar) {
        return jar.getFileName().toString().replaceAll("-\\d.*$", "");
    }

    static final String BOM = "<dependencyManagement><dependencies><dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-dependencies</artifactId><version>%s</version>"
            + "<type>pom</type><scope>import</scope></dependency></dependencies></dependencyManagement>";
    static final String STARTERS = Stream.of("webmvc", "validation").map(n -> "<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-" + n + "</artifactId></dependency>").collect(Collectors.joining());

    /** O que da para dizer so com o jar. */
    static void julgar(Versao x, Jar j) {
        if (j.java > 25) {
            x.pior("N\u00c3O SERVE", "compilada para Java " + j.java + ", mais novo que o 25");
        } else {
            x.motivos.add(j.java == 0 ? "sem classes" : "compilada para Java " + j.java + (j.java < 25 ? ", que roda no 25" : ""));
        }
        if (!j.velhos.isEmpty()) {
            boolean dois = j.citadas.stream().anyMatch(c -> c.startsWith("jakarta/"));
            x.pior(dois ? "OLHAR" : "N\u00c3O SERVE", (dois ? "usa jakarta e ainda cita " : "usa ") + poucos(j.velhos, 4) + (dois ? ", que o Spring Boot 4 ignora sem avisar" : ", e o Spring Boot 4 s\u00f3 tem jakarta"));
        }
        if (!j.servidor.isEmpty()) {
            x.pior("N\u00c3O SERVE", "usa classes do WebSphere: " + poucos(j.servidor, 3));
        }
        if (!j.saiuDoJava.isEmpty()) {
            x.pior("N\u00c3O SERVE", "usa classes que sa\u00edram do Java: " + poucos(j.saiuDoJava, 3));
        }
        if (j.autoAntiga) {
            x.pior("N\u00c3O SERVE", "a configura\u00e7\u00e3o autom\u00e1tica est\u00e1 s\u00f3 no spring.factories, que o Spring Boot 4 n\u00e3o l\u00ea para isso: a lib entra e n\u00e3o faz nada");
        }
        if (j.citadas.stream().anyMatch(c -> c.startsWith("jakarta/ws/rs/"))) {
            x.pior("OLHAR", "\u00e9 de JAX-RS (jakarta.ws.rs): n\u00e3o age em rota do Spring MVC, s\u00f3 com a D01 em CXF");
        }
        if (j.citadas.stream().anyMatch(c -> c.startsWith("com/fasterxml/jackson/databind/"))) {
            x.pior("OLHAR", "usa o Jackson 2, e o Spring Boot 4 usa o 3: o que ela configura no JSON n\u00e3o vale para as respostas do servi\u00e7o");
        }
    }

    /** Classes do Spring, do Jakarta e do Jackson que a lib cita e que nao existem ao lado do Spring Boot escolhido. */
    static void ligar(Versao x, Jar j, List<Path> junto) throws IOException {
        Set<String> tem = new TreeSet<>(j.classes);
        for (Path p : junto) {
            tem.addAll(lerJar(p).classes);
        }
        Set<String> faltam = j.citadas.stream().filter(c -> !tem.contains(c) && !c.startsWith("jakarta/ws/rs/")).map(c -> c.replace('/', '.')).collect(Collectors.toCollection(TreeSet::new));
        if (!faltam.isEmpty()) {
            x.pior("OLHAR", "cita " + faltam.size() + " classe(s) que n\u00e3o existem ao lado do Spring Boot " + boot + ": " + poucos(faltam, 4) + ". Ou mudaram de lugar, ou s\u00e3o de uma parte opcional");
        } else {
            x.motivos.add("todas as classes do Spring e do Jakarta que ela cita existem no Spring Boot " + boot);
        }
    }

    static String fatosDoPom(Element e) {
        List<String> r = new ArrayList<>();
        Element pai = elemento(e, "parent");
        if (pai != null) {
            r.add("parent " + filho(pai, "groupId") + ":" + filho(pai, "artifactId") + ":" + filho(pai, "version"));
        }
        for (String p : List.of("java.version", "maven.compiler.release", "maven.compiler.source", "spring-boot.version")) {
            Element ps = elemento(e, "properties");
            if (ps != null && filho(ps, p) != null) {
                r.add(p + "=" + filho(ps, p));
            }
        }
        NodeList ds = e.getElementsByTagName("dependency");
        for (int i = 0; i < ds.getLength(); i++) {
            Element d = (Element) ds.item(i);
            if ("org.springframework.boot".equals(filho(d, "groupId")) && "import".equals(filho(d, "scope"))) {
                r.add("importa o Spring Boot " + valor(e, filho(d, "version")));
            }
        }
        return r.isEmpty() ? "Ele n\u00e3o diz a vers\u00e3o do Java nem do Spring" : "Ele diz: " + String.join(", ", r);
    }

    // ------------------------------------------------------------------- olhar

    static int olhar(Path jar) throws IOException {
        if (!Files.isRegularFile(jar)) {
            tela.println("N\u00e3o achei " + jar);
            return 2;
        }
        Versao x = new Versao();
        Jar j = lerJar(jar);
        julgar(x, j);
        if (OP.containsKey("jars")) {
            ligar(x, j, jars(Path.of(OP.get("jars"))));
        }
        tela.println(x.veredito + ": " + jar.getFileName() + "\n" + x.motivos.stream().map(m -> "- " + m).collect(Collectors.joining("\n")));
        if (!j.agemSozinhas.isEmpty()) {
            tela.println("- age sem ningu\u00e9m chamar: " + poucos(j.agemSozinhas, 10));
        }
        if (!OP.containsKey("jars")) {
            tela.println("Sem --jars DIR, com as depend\u00eancias do projeto novo, n\u00e3o confiro se as classes do Spring que ela cita existem.");
        }
        return x.veredito.equals("SERVE") ? 0 : 1;
    }

    // ---------------------------------------------------------------- conferir

    /** No reposit\u00f3rio de uma lib, a mudan\u00e7a tem outro nome. Se s\u00f3 existe uma, \u00e9 dela que se fala. */
    static String pastaPadrao() throws IOException {
        String padrao = "openspec/changes/migrar-java25";
        Path mudancas = projeto.resolve("openspec/changes");
        if (Files.exists(projeto.resolve(padrao)) || !Files.isDirectory(mudancas)) {
            return padrao;
        }
        try (Stream<Path> s = Files.list(mudancas)) {
            List<Path> l = s.filter(Files::isDirectory).filter(p -> !p.endsWith("archive")).toList();
            return l.size() == 1 ? projeto.relativize(l.get(0)).toString() : padrao;
        }
    }

    static int conferir(boolean tudo) throws Exception {
        if (!OP.containsKey("empresa")) {
            tela.println("Diga o groupId da empresa: --empresa GRUPO");
            return 2;
        }
        List<Lib> todas = libsDoProjeto();
        if (todas == null) {
            return 1;
        }
        String proposta = Files.exists(pasta.resolve("proposal.md")) ? ler(pasta.resolve("proposal.md")) : "";
        String design = Files.exists(pasta.resolve("design.md")) ? ler(pasta.resolve("design.md")) : "";
        String relatorio = Files.exists(pasta.resolve("relatorios/libs.md")) ? ler(pasta.resolve("relatorios/libs.md")) : "";
        Matcher m = Pattern.compile("(?ms)^### D06\\b.*?(?=^##|\\z)").matcher(design);
        String d06 = m.find() ? m.group().replaceAll("(?s)<!--.*?-->", "") : "";
        List<String> faltas = new ArrayList<>();
        for (String f : tudo ? List.of("proposal.md", "design.md", "tasks.md") : List.<String>of()) {
            String t = Files.exists(pasta.resolve(f)) ? ler(pasta.resolve(f)).replaceAll("(?s)<!--.*?-->", "") : null;
            if (t == null) {
                faltas.add("n\u00e3o existe " + f + " na pasta da mudan\u00e7a");
                continue;
            }
            if (f.equals("tasks.md") && !t.contains("kraken-atualizar-lib")) {
                faltas.add("tasks.md n\u00e3o manda abrir a skill kraken-atualizar-lib. Quem implementa em outro chat s\u00f3 l\u00ea a especifica\u00e7\u00e3o: copie o come\u00e7o do modelo");
            }
            long n = t.lines().filter(l -> l.contains("PREENCHER")).count();
            if (n > 0) {
                faltas.add(f + " tem " + n + " linha(s) com PREENCHER");
            }
            t.lines().filter(l -> l.matches("\\s*- \\[ ] DUVIDA-.*") && !l.contains(MARCA)).forEach(l -> faltas.add(l.trim().substring(6, Math.min(l.trim().length(), 90)) + "... espera a resposta de uma pessoa"));
        }
        for (Lib l : daEmpresa(todas)) {
            if (soDeCarona(l, uso(l))) {
                continue;
            }
            String d = duvidaDe(proposta, l.ga());
            if (d == null) {
                faltas.add(l.ga() + " n\u00e3o tem d\u00favida no proposal.md. Rode listar --empresa " + OP.get("empresa") + " --gravar");
                continue;
            }
            Resposta r = resposta(d, l.ga());
            if (r.tipo.equals("aberta")) {
                faltas.add(l.ga() + " espera a resposta da pessoa no proposal.md");
                continue;
            }
            for (String alvo : r.alvos) {
                if (!Pattern.compile("(?m)^\\*\\*.*`" + Pattern.quote(alvo) + "[:`]").matcher(relatorio).find()) {
                    faltas.add(alvo + " ainda n\u00e3o foi consultada. Rode consultar");
                } else if (relatorio.contains("**N\u00e3o sei se existe vers\u00e3o de `" + alvo + "`")) {
                    faltas.add(alvo + ": a consulta falhou. Resolva o acesso com a pessoa, sem supor que a vers\u00e3o existe");
                }
            }
            if (r.tipo.equals("trocar") && r.alvos.isEmpty()) {
                faltas.add(l.ga() + ": a resposta manda trocar e n\u00e3o diz por qual lib");
            }
            for (String nome : r.alvos.isEmpty() ? List.of(l.ga()) : r.alvos) {
                if (!d06.contains(nome)) {
                    faltas.add("a decis\u00e3o D06 do design.md n\u00e3o fala de " + nome);
                }
            }
        }
        faltas.forEach(f -> tela.println("FALTA: " + f));
        tela.println(faltas.isEmpty() ? (tudo ? "Especifica\u00e7\u00e3o completa. " : "") + "Libs da empresa: tudo respondido, consultado e escrito na D06." : faltas.size() + " pend\u00eancia(s).");
        return faltas.isEmpty() ? 0 : 1;
    }

    // --------------------------------------------------------------------- jar

    static class Jar {
        int java;
        boolean autoAntiga;
        final Set<String> classes = new TreeSet<>();
        /** Classes do Spring, do Jakarta e do Jackson que o jar cita. */
        final Set<String> citadas = new TreeSet<>();
        final Set<String> velhos = new TreeSet<>();
        final Set<String> servidor = new TreeSet<>();
        final Set<String> saiuDoJava = new TreeSet<>();
        /** As que o AutoConfiguration.imports do jar manda o Spring Boot ligar. */
        final Set<String> agemSozinhas = new TreeSet<>();
    }

    /** Pacotes do Java EE que viraram jakarta. Do javax.annotation, so o que era do Java EE: Nonnull e parecidos sao de outra lib. */
    static final Pattern VELHO = Pattern.compile("javax/(?:ws/rs|servlet|validation|inject|enterprise|ejb|persistence|transaction(?!/xa/)|jms|xml/bind|xml/ws|xml/soap|jws|json|mail|interceptor|activation|faces|el|websocket|decorator|batch|resource"
            + "|annotation/(?:security|sql|PostConstruct|PreDestroy|Resource|Resources|Priority|ManagedBean)(?=[/;<]|$))(?=[/;<]|$)");
    static final Pattern DO_SERVIDOR = Pattern.compile("com/ibm/(?:websphere|ws|wsspi)/");
    static final Pattern FORA_DO_JAVA = Pattern.compile("sun/misc/BASE64(?:En|De)coder|com/sun/image/codec/|com/sun/org/apache/xml/internal/security/|jdk/nashorn/|java/applet/|org/omg/CORBA/|java/rmi/activation/");
    static final Pattern CITADA = Pattern.compile("(?:^|L)((?:org/springframework|jakarta|tools/jackson|com/fasterxml/jackson)/[\\w/$]+)(?=[;<]|$)");

    static Jar lerJar(Path p) throws IOException {
        Jar j = new Jar();
        boolean fabrica = false;
        boolean imports = false;
        List<List<String>> lidas = new ArrayList<>();
        try (ZipInputStream z = new ZipInputStream(Files.newInputStream(p))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String n = e.getName();
                if (n.equals("META-INF/spring.factories")) {
                    fabrica = new String(z.readAllBytes(), StandardCharsets.UTF_8).contains("org.springframework.boot.autoconfigure.EnableAutoConfiguration");
                } else if (n.equals("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports")) {
                    imports = true;
                    new String(z.readAllBytes(), StandardCharsets.UTF_8).lines().map(l -> l.replaceAll("#.*", "").trim()).filter(l -> !l.isEmpty()).forEach(l -> j.agemSozinhas.add(l.substring(l.lastIndexOf('.') + 1)));
                } else if (n.endsWith(".class") && !n.startsWith("META-INF/") && !n.endsWith("module-info.class")) {
                    byte[] b = z.readAllBytes();
                    j.classes.add(n.substring(0, n.length() - 6));
                    j.java = Math.max(j.java, ((b[6] & 0xff) << 8 | b[7] & 0xff) - 44);
                    lidas.add(textos(b));
                }
            }
        }
        j.autoAntiga = fabrica && !imports;
        for (List<String> ts : lidas) {
            for (String s : ts) {
                achar(VELHO, s, j, j.velhos);
                achar(DO_SERVIDOR, s, j, j.servidor);
                achar(FORA_DO_JAVA, s, j, j.saiuDoJava);
                Matcher m = CITADA.matcher(s);
                while (m.find()) {
                    j.citadas.add(m.group(1));
                }
            }
        }
        // Nome de pacote ou de classe aninhada escrito como texto nao e classe citada.
        j.citadas.removeIf(x -> !Character.isUpperCase(x.charAt(x.lastIndexOf('/') + 1)));
        return j;
    }

    static void achar(Pattern p, String s, Jar j, Set<String> onde) {
        if (s.indexOf('/') < 0) {
            return;
        }
        Matcher m = p.matcher(s);
        while (m.find()) {
            if ((m.start() == 0 || "L(".indexOf(s.charAt(m.start() - 1)) >= 0) && j.classes.stream().noneMatch(c -> c.startsWith(m.group()))) {
                onde.add(m.group().replaceAll("/$", "").replace('/', '.'));
            }
        }
    }

    /** Nomes de classe e descritores da classe compilada. O texto que o codigo so imprime fica de fora. */
    static List<String> textos(byte[] b) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        in.skipBytes(8);
        int n = in.readUnsignedShort();
        String[] t = new String[n];
        Set<Integer> soTexto = new TreeSet<>();
        Set<Integer> nomes = new TreeSet<>();
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> t[i] = in.readUTF();
                case 8 -> soTexto.add(in.readUnsignedShort());
                case 7 -> nomes.add(in.readUnsignedShort());
                case 16, 19, 20 -> in.skipBytes(2);
                case 15 -> in.skipBytes(3);
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                case 5, 6 -> {
                    in.skipBytes(8);
                    i++;
                }
                default -> throw new IOException("classe que n\u00e3o sei ler");
            }
        }
        List<String> r = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            if (t[i] != null && (nomes.contains(i) || !soTexto.contains(i) && t[i].indexOf(';') > 0)) {
                r.add(t[i]);
            }
        }
        return r;
    }

    // ------------------------------------------------------------------- maven

    record Saida(int codigo, String texto) { }

    static Saida maven(Path dir, List<String> args) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        List<String> c = new ArrayList<>(windows ? List.of("cmd", "/c", "mvn") : List.of("mvn"));
        Path wrapper = projeto.resolve(windows ? "mvnw.cmd" : "mvnw");
        if (Files.isRegularFile(wrapper)) {
            c = new ArrayList<>(windows ? List.of("cmd", "/c", wrapper.toString()) : List.of("sh", wrapper.toString()));
        }
        c.addAll(List.of("-B", "-Dstyle.color=never"));
        if (OP.containsKey("settings")) {
            c.addAll(List.of("-s", Path.of(OP.get("settings")).toAbsolutePath().toString()));
        }
        c.addAll(args);
        Path log = Files.createTempFile("kraken-mvn", ".log");
        try {
            Process p = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            p.getOutputStream().close();
            if (!p.waitFor(10, TimeUnit.MINUTES)) {
                p.descendants().forEach(ProcessHandle::destroy);
                p.destroy();
                return new Saida(1, "timed out");
            }
            return new Saida(p.exitValue(), new String(Files.readAllBytes(log), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new Saida(127, "mvn n\u00e3o encontrado");
        } finally {
            Files.deleteIfExists(log);
        }
    }

    /** O motivo da falha em uma frase nossa. A mensagem do Maven traz o endereco do repositorio, que nao pode ir para arquivo. */
    static String motivo(String t) {
        if (t.contains("mvn n\u00e3o encontrado")) {
            return "N\u00e3o achei o Maven no PATH.";
        }
        if (Pattern.compile("\\b401\\b|Unauthorized|Not authorized|Authentication failed").matcher(t).find()) {
            return "O reposit\u00f3rio recusou a credencial (401). A pessoa precisa conferir o usu\u00e1rio e o token do settings.xml dela.";
        }
        if (Pattern.compile("\\b403\\b|Forbidden").matcher(t).find()) {
            return "A credencial n\u00e3o tem permiss\u00e3o de leitura nesse reposit\u00f3rio (403).";
        }
        if (Pattern.compile("\\b407\\b|Proxy Authentication").matcher(t).find()) {
            return "O proxy da rede pediu credencial (407).";
        }
        if (Pattern.compile("PKIX|SSLHandshake|certificate").matcher(t).find()) {
            return "O Java n\u00e3o confia no certificado do reposit\u00f3rio.";
        }
        if (Pattern.compile("Unknown host|UnknownHost|Name or service not known|Connection refused|Connect to|Connection timed out|connect timed out|timed out|No route to host|Network is unreachable|Connection reset").matcher(t).find()) {
            return "N\u00e3o consegui falar com o reposit\u00f3rio. Pode faltar a VPN ou a rede da empresa.";
        }
        if (Pattern.compile("offline mode|is offline").matcher(t).find()) {
            return "O Maven est\u00e1 em modo offline.";
        }
        if (Pattern.compile("Could not find artifact|was not found in|Could not find metadata|\\b404\\b|Could not resolve|Could not transfer|Non-resolvable").matcher(t).find()) {
            return "O reposit\u00f3rio n\u00e3o entregou um dos arquivos pedidos.";
        }
        return "O Maven falhou por outro motivo. Rode mvn -U dependency:tree no terminal para ver a mensagem.";
    }

    static Path repositorioLocal(String saida) {
        Matcher m = Pattern.compile("Using local repository at ([^\\r\\n]+)").matcher(saida);
        return m.find() ? Path.of(m.group(1).trim()) : Path.of(System.getProperty("user.home"), ".m2", "repository");
    }

    /** O projeto pode ter .mvn/maven.config com o settings.xml da equipe. */
    static void prepararPasta(Path dir) throws IOException {
        Path de = projeto.resolve(".mvn");
        if (Files.isDirectory(de)) {
            try (Stream<Path> s = Files.walk(de)) {
                for (Path p : s.toList()) {
                    Path para = dir.resolve(".mvn").resolve(de.relativize(p).toString());
                    if (Files.isDirectory(p)) {
                        Files.createDirectories(para);
                    } else {
                        Files.copy(p, para);
                    }
                }
            }
        }
    }

    /** Um pom vazio, com os repositorios que o projeto declara. Os do settings.xml o Maven acrescenta sozinho. */
    static String pomDeConsulta(String gestao, String dependencias) throws Exception {
        StringBuilder repos = new StringBuilder();
        Path meu = projeto.resolve("pom.xml");
        Element lista = Files.exists(meu) ? elemento(pom(meu), "repositories") : null;
        for (Element r : lista == null ? List.<Element>of() : filhos(lista, "repository")) {
            if (filho(r, "id") != null && filho(r, "url") != null) {
                repos.append("<repository><id>").append(xml(filho(r, "id"))).append("</id><url>").append(xml(valor(pom(meu), filho(r, "url")))).append("</url></repository>");
            }
        }
        return "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><modelVersion>4.0.0</modelVersion><groupId>kraken.consulta</groupId><artifactId>consulta</artifactId><version>1</version>"
                + (repos.isEmpty() ? "" : "<repositories>" + repos + "</repositories>") + gestao + (dependencias.isEmpty() ? "" : "<dependencies>" + dependencias + "</dependencies>") + "</project>";
    }

    static String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    // ------------------------------------------------------------------ versao

    static boolean deTeste(String v) {
        return Pattern.compile("(?i)snapshot|(?:^|[.-])(?:alpha|beta|rc|cr|m)[.-]?\\d*(?:$|[.-])|-pre\\b|-dev\\b").matcher(v).find();
    }

    static int numero(String v) {
        Matcher m = Pattern.compile("^\\d+").matcher(v);
        return m.find() && m.group().length() < 9 ? Integer.parseInt(m.group()) : -1;
    }

    /** Compara versoes parte por parte: 1.0-RC1 vem antes de 1.0, que vem antes de 1.0-jakarta, que vem antes de 1.0.1. */
    static int comparar(String a, String b) {
        String[] x = a.split("[.\\-_+]");
        String[] y = b.split("[.\\-_+]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            String p = i < x.length ? x[i] : "0";
            String q = i < y.length ? y[i] : "0";
            int c = Integer.compare(peso(p), peso(q));
            c = c != 0 || peso(p) == 1 ? c : peso(p) == 3 ? new BigInteger(p).compareTo(new BigInteger(q)) : p.compareToIgnoreCase(q);
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    static int peso(String parte) {
        return parte.matches("(?i)(alpha|beta|rc|cr|m|snapshot|pre|dev)\\d*") ? 0 : parte.matches("(?i)0*|release|final|ga") ? 1 : parte.matches("\\d+") ? 3 : 2;
    }

    // --------------------------------------------------------------------- xml

    static Element pom(Path p) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        try (InputStream in = Files.newInputStream(p)) {
            Document d = f.newDocumentBuilder().parse(in);
            return d.getDocumentElement();
        }
    }

    static List<Element> filhos(Element e, String nome) {
        List<Element> r = new ArrayList<>();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element x && x.getTagName().equals(nome)) {
                r.add(x);
            }
        }
        return r;
    }

    static Element elemento(Element e, String nome) {
        List<Element> l = filhos(e, nome);
        return l.isEmpty() ? null : l.get(0);
    }

    static String filho(Element e, String nome) {
        Element x = elemento(e, nome);
        return x == null ? null : x.getTextContent().trim();
    }

    /** Troca ${nome} pelo valor escrito nas properties do mesmo pom. */
    static String valor(Element pom, String s) {
        if (s == null) {
            return "(vers\u00e3o vem do parent)";
        }
        Element ps = elemento(pom, "properties");
        Matcher m = Pattern.compile("\\$\\{([^}]+)}").matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = ps == null ? null : filho(ps, m.group(1));
            v = v == null && m.group(1).matches("(project\\.)?version") ? filho(pom, "version") : v;
            m.appendReplacement(sb, Matcher.quoteReplacement(v == null ? m.group() : v));
        }
        return m.appendTail(sb).toString();
    }

    // ----------------------------------------------------------------- pequenos

    static List<Path> jars(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".jar")).sorted().toList();
        }
    }

    static Path arquivo(Path dir, String fim) throws IOException {
        if (!Files.isDirectory(dir)) {
            return null;
        }
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(fim)).findFirst().orElse(null);
        }
    }

    static void apagar(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    static String ler(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    static String barra(Path p) {
        return p.toString().replace('\\', '/');
    }

    static String poucos(Collection<String> v, int n) {
        return v.stream().limit(n).collect(Collectors.joining(", ")) + (v.size() > n ? " e mais " + (v.size() - n) : "");
    }
}
