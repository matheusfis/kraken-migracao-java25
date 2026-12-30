import java.io.ByteArrayOutputStream;
import java.io.Console;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gera, confere, aprova e protege a especificacao de uma migracao.
 * Um arquivo so, sem dependencias. Roda no JDK 17 ou mais novo: java Espec.java ajuda
 */
public class Espec {

    static final String AJUDA = """
        Uso, na raiz do reposit\u00f3rio: java Espec.java COMANDO [op\u00e7\u00f5es]

        gerar      Escreve em specs/ um requisito por rota e um cen\u00e1rio por caso gravado, e em design.md
                   uma linha por sinal do invent\u00e1rio, conforme o caminho escolhido em D01.
                   Pode rodar de novo: s\u00f3 acrescenta o que falta e n\u00e3o mexe no texto que j\u00e1 existe.
        conferir   Procura buraco na especifica\u00e7\u00e3o: rota, grava\u00e7\u00e3o, varia\u00e7\u00e3o, cen\u00e1rio, tarefa, decis\u00e3o,
                   d\u00favida e cita\u00e7\u00e3o de arquivo e linha.
        aprovar    Para uma pessoa, no terminal. Compara o servi\u00e7o antigo com a linha de base, mostra o
                   que ser\u00e1 aprovado e grava aprovacao.md.
            --antigo URL          ambiente de teste do servi\u00e7o antigo, nunca o de produ\u00e7\u00e3o (obrigat\u00f3rio)
            [--tudo]              compara tamb\u00e9m os casos que gravam ou apagam dado e as consultas cuja
                                  resposta muda com eles. Use s\u00f3 com o antigo reiniciado e a massa de teste
                                  no estado do come\u00e7o da grava\u00e7\u00e3o
        pronto     O implementador s\u00f3 come\u00e7a se isto sair com c\u00f3digo 0. Mostra a pr\u00f3xima tarefa.
        fim        Diz se a migra\u00e7\u00e3o pode ir para revis\u00e3o. Roda a compara\u00e7\u00e3o completa na hora. Os casos que
                   podem repetir s\u00e3o comparados com o antigo ao vivo, no endere\u00e7o gravado em aprovacao.md.
            --base URL            o servi\u00e7o novo, no ar (obrigat\u00f3rio)
            [--espiao URL,URL]    os espi\u00f5es com --repetir, quando h\u00e1 chamadas a outros sistemas gravadas
            [--so-gravacao]       compara tudo s\u00f3 com a grava\u00e7\u00e3o, quando o antigo em teste saiu do ar. Data do
                                  dia e dado do ambiente de teste podem dar diferen\u00e7a
        guardar    Depois do merge: copia specs/ para openspec/specs/ e move a mudan\u00e7a para openspec/changes/archive/.
        guarda     Trava do Copilot CLI (preToolUse). Uso: guarda especificador, ou guarda implementador.

        Todos aceitam --pasta DIR (padr\u00e3o openspec/changes/migrar-java25).
        pronto e fim aceitam --referencia REF: a branch em que o pull request da especifica\u00e7\u00e3o foi
        aprovado. Sem ela, vale origin/HEAD, depois origin/main, origin/master, main e master.
        C\u00f3digo de sa\u00edda: 0 tudo certo, 1 falta alguma coisa, 2 erro de uso.
        """;

    /** As opcoes que cada comando aceita. Todas tem valor, menos as de SEM_VALOR. */
    static final Map<String, Set<String>> OPCOES = Map.of("gerar", Set.of("pasta"), "conferir", Set.of("pasta"), "aprovar", Set.of("pasta", "antigo", "tudo"),
            "pronto", Set.of("pasta", "referencia"), "fim", Set.of("pasta", "referencia", "base", "espiao", "so-gravacao"), "guardar", Set.of("pasta"));

    static final Set<String> SEM_VALOR = Set.of("tudo", "so-gravacao");

    static final Pattern ROTA = Pattern.compile("ROTA-\\d{3,}");
    static final int DECISOES = 12;

    static class Uso extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Uso(String m) {
            super(m);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("guarda")) {
            guarda(args.length > 1 ? args[1] : "", new String(System.in.readAllBytes(), StandardCharsets.UTF_8));
            return;
        }
        telaSemAcento();
        if (args.length == 0 || Set.of("ajuda", "--ajuda", "--help", "-h").contains(args[0])) {
            System.out.print(AJUDA);
            return;
        }
        int saida;
        try {
            Map<String, String> op = opcoes(args);
            Path p = Path.of(op.getOrDefault("pasta", PADRAO));
            if (!Files.isDirectory(p)) {
                throw new Uso("N\u00e3o achei " + barra(p.toString()) + ". Rode na raiz do reposit\u00f3rio do servi\u00e7o ou diga a pasta com --pasta.");
            }
            saida = switch (args[0]) {
                case "gerar" -> gerar(p);
                case "conferir" -> mostrar(conferir(p, true), "Especifica\u00e7\u00e3o completa. Falta a aprova\u00e7\u00e3o de uma pessoa, que roda: "
                        + comando(p, "Espec", "aprovar --antigo URL_DO_ANTIGO_EM_TESTE"));
                case "aprovar" -> aprovar(p, exige(op, "antigo", "aprovar --antigo URL_DO_ANTIGO_EM_TESTE"), op.containsKey("tudo"));
                case "pronto" -> pronto(p, op.get("referencia"));
                case "fim" -> fim(p, exige(op, "base", "fim --base URL_DO_SERVICO_NOVO"), op.get("espiao"), op.get("referencia"), op.containsKey("so-gravacao"));
                case "guardar" -> guardar(p);
                default -> throw new Uso("Comando desconhecido: " + args[0] + ". Rode: java Espec.java ajuda");
            };
        } catch (Uso e) {
            System.out.println("ERRO: " + e.getMessage());
            saida = 2;
        }
        System.exit(saida);
    }

    static final String PADRAO = "openspec/changes/migrar-java25";

    static Map<String, String> opcoes(String[] args) {
        Set<String> aceitas = OPCOES.get(args[0]);
        if (aceitas == null) {
            throw new Uso("Comando desconhecido: " + args[0] + ". Rode: java Espec.java ajuda");
        }
        Map<String, String> op = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            String nome = args[i].startsWith("--") ? args[i].substring(2) : null;
            if (nome == null || !aceitas.contains(nome)) {
                throw new Uso("Op\u00e7\u00e3o desconhecida para " + args[0] + ": " + args[i] + ". Aceitas: " + aceitas.stream().sorted().map(a -> "--" + a).collect(Collectors.joining(", ")) + ".");
            }
            if (SEM_VALOR.contains(nome)) {
                op.put(nome, "sim");
                continue;
            }
            if (i + 1 >= args.length || args[i + 1].startsWith("--")) {
                throw new Uso("Falta o valor de --" + nome + ".");
            }
            op.put(nome, args[++i]);
        }
        return op;
    }

    static String exige(Map<String, String> op, String nome, String exemplo) {
        if (!op.containsKey(nome)) {
            throw new Uso("Falta --" + nome + ". Exemplo: java Espec.java " + exemplo);
        }
        return op.get(nome);
    }

    /** O comando exato, com a copia da ferramenta que fica na pasta da mudanca. */
    static String comando(Path p, String ferramenta, String resto) {
        String pasta = barra(p.toString());
        return "java " + pasta + "/ferramentas/" + ferramenta + ".java " + resto + (pasta.equals(PADRAO) ? "" : " --pasta " + pasta);
    }

    /** O console do Windows costuma trocar os acentos. Na tela saem sem acento; nos arquivos, com acento. */
    static void telaSemAcento() {
        if (!System.getProperty("os.name", "").startsWith("Windows") && !Boolean.getBoolean("kraken.semAcento")) {
            return;
        }
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true) {
            @Override
            public void print(String s) {
                super.print(Normalizer.normalize(String.valueOf(s), Normalizer.Form.NFD).replaceAll("\\p{M}", ""));
            }

            @Override
            public void println(String s) {
                print(s + System.lineSeparator());
            }
        });
    }

    // ------------------------------------------------------------------- gerar

    static int gerar(Path p) throws IOException {
        List<Map<String, Object>> rotas = rotas(p);
        Map<String, Map<String, Object>> casos = casos(p);
        Map<String, List<Map<String, Object>>> grupos = new LinkedHashMap<>();
        for (Map<String, Object> r : rotas) {
            grupos.computeIfAbsent(grupo(r), k -> new ArrayList<>()).add(r);
        }
        Map<String, Path> onde = requisitos(p);
        int novos = 0;
        int cenarios = 0;
        for (Map.Entry<String, List<Map<String, Object>>> g : grupos.entrySet()) {
            for (Map<String, Object> r : g.getValue()) {
                String id = texto(r, "id");
                Path arq = onde.getOrDefault(id, p.resolve("specs").resolve(g.getKey()).resolve("spec.md"));
                String t = Files.exists(arq) ? ler(arq) : cabecalho("PREENCHER: em uma frase, o que este grupo de rotas faz para quem chama.");
                if (!onde.containsKey(id)) {
                    t = t.stripTrailing() + "\n\n" + requisito(r);
                    novos++;
                }
                List<Map<String, Object>> meus = casos.values().stream().filter(c -> texto(c, "id").startsWith(id + "-")).toList();
                int antes = cenarios;
                for (Map<String, Object> c : meus) {
                    String nome = nomeDoCenario(texto(c, "id"));
                    if (!temCenario(t, nome)) {
                        t = comCenario(t, id, nome.equals(texto(c, "id")) ? cenario(p, c) : cenarioDasVariacoes(nome));
                        cenarios++;
                    }
                }
                if (!onde.containsKey(id) || cenarios > antes) {
                    gravar(arq, t.stripTrailing() + "\n");
                }
            }
        }
        List<Map<String, Object>> gerais = casos.values().stream().filter(c -> texto(c, "id").startsWith("GERAL-")).toList();
        if (!gerais.isEmpty()) {
            Path arq = p.resolve("specs/comportamento-geral/spec.md");
            String t = Files.exists(arq) ? ler(arq) : cabecalho("O que o servi\u00e7o responde quando nenhuma rota atende a chamada, ou quando o pr\u00f3prio servidor recusa.")
                    + "\n### Requirement: GERAL Chamadas que nenhuma rota atende\n\n"
                    + "O servi\u00e7o MUST responder como o servi\u00e7o antigo \u00e0s chamadas que n\u00e3o casam com nenhuma rota ou que o servidor recusa antes de chegar no c\u00f3digo. "
                    + "Se este texto e a grava\u00e7\u00e3o discordarem, vale a grava\u00e7\u00e3o.\n";
            for (Map<String, Object> c : gerais) {
                String nome = nomeDoCenario(texto(c, "id"));
                if (!temCenario(t, nome)) {
                    t = comCenario(t, "GERAL", nome.equals(texto(c, "id")) ? cenario(p, c) : cenarioDasVariacoes(nome));
                    cenarios++;
                }
            }
            gravar(arq, t.stripTrailing() + "\n");
        }
        System.out.println(novos + " requisitos e " + cenarios + " cen\u00e1rios novos em " + p.resolve("specs") + ".");
        Map<String, Integer> vars = variaveisDosCasos(casos.values());
        ambienteNoDesign(p, vars);
        ambienteNasTarefas(p, vars);
        int falta = sinaisNoDesign(p);
        System.out.println("Agora troque cada PREENCHER pela regra que est\u00e1 no c\u00f3digo, com arquivo e linha.");
        System.out.println("Depois rode: " + comando(p, "Espec", "conferir"));
        return falta;
    }

    /** As variacoes automaticas de uma rota viram um cenario so: quem aprova le as regras de negocio, e nao cem linhas iguais. */
    static String nomeDoCenario(String caso) {
        Matcher m = Pattern.compile("^(ROTA-\\d{3,}|GERAL)-v-.*").matcher(caso);
        return m.matches() ? m.group(1) + "-v" : caso;
    }

    static String cenarioDasVariacoes(String nome) {
        return "#### Scenario: " + nome + "\n\n- **WHEN** um consumidor envia cada varia\u00e7\u00e3o `" + nome + "-*` de `contrato/casos.json` ("
                + (nome.startsWith("GERAL") ? "endere\u00e7o fora do padr\u00e3o, rota que n\u00e3o existe, cabe\u00e7alho grande, `Accept` estranho, limites de par\u00e2metros e de upload" : "par\u00e2metro ausente, vazio, repetido ou inv\u00e1lido, e corpo fora do padr\u00e3o")
                + ")\n- **THEN** a resposta \u00e9 igual \u00e0 grava\u00e7\u00e3o de mesmo nome em `contrato/respostas/`\n";
    }

    /** MVC ou CXF, conforme a linha "Caminho:" da decisao D01. Null enquanto ninguem escolheu. */
    static String caminhoDasRotas(Path p) throws IOException {
        if (!Files.exists(p.resolve("design.md"))) {
            return null;
        }
        Matcher m = Pattern.compile("(?mi)^\\W*Caminho:\\W*(CXF|Spring MVC|MVC)\\b.*$").matcher(semComentario(ler(p.resolve("design.md"))));
        return m.find() ? m.group(1).equalsIgnoreCase("CXF") ? "CXF" : "MVC" : null;
    }

    /**
     * Os casos que provam cada linha da tabela de diferencas. Onde nenhum caso automatico prova, o texto pede o caso
     * de regra, com PREENCHER, e o conferir cobra.
     */
    static final Map<String, String> PROVAS = Map.ofEntries(Map.entry("A1", "rodada de chamadas ao mesmo tempo"), Map.entry("A5", "`*-v-virgula-*`"), Map.entry("A6", "`*-v-um-*`"),
            Map.entry("A9", "`*-v-repetido-*`"), Map.entry("C1", "`*-v-campo-desconhecido`"), Map.entry("C2", "`*-v-json-quebrado`, `*-v-tipo-*`"), Map.entry("C3", "`*-v-nulo-*`"),
            Map.entry("C4", "`*-v-texto-depois`"), Map.entry("C5", "`*-v-corpo-vazio`"), Map.entry("C6", "`*-v-corpo-nulo`"), Map.entry("D1", "`*-v-sem-*`"),
            Map.entry("D2", "`*-v-invalido-*`"), Map.entry("D3", "`*-v-vazio-*`"), Map.entry("D4", "`*-v-caixa-*`, `*-v-invalido-*`"), Map.entry("D7", "`*-v-aspas-*`"),
            Map.entry("D8", "`*-v-espaco-*`, `*-v-hexa-*`"), Map.entry("E13", "`GERAL-v-raiz-do-servidor`"), Map.entry("E14", "`GERAL-v-wadl`"),
            Map.entry("E15", "`GERAL-v-error`, `GERAL-v-services`"), Map.entry("E16", "`GERAL-v-health*`, `GERAL-v-metrics`, `GERAL-v-openapi`, `GERAL-v-ibm-api`"),
            Map.entry("F17", "`*-v-ponto-*`"),
            Map.entry("G13", "fora do contrato: a vers\u00e3o do Java 8 em Ambiente da grava\u00e7\u00e3o e o log de TLS do balanceador"),
            Map.entry("H1", "rodada de chamadas ao mesmo tempo"), Map.entry("H2", "rodada de chamadas ao mesmo tempo"),
            Map.entry("H3", "rodada de chamadas ao mesmo tempo; PREENCHER: caso de regra que conta ou numera"),
            Map.entry("H4", "PREENCHER: caso que grava, for\u00e7a o erro e l\u00ea de novo"), Map.entry("H5", "PREENCHER: caso que grava pelo m\u00e9todo herdado, for\u00e7a o erro e l\u00ea de novo"),
            Map.entry("H6", "PREENCHER: caso que grava pela conex\u00e3o direta, for\u00e7a o erro e l\u00ea de novo"),
            Map.entry("H7", "`*-v-invalido-*`; PREENCHER: caso que for\u00e7a a exce\u00e7\u00e3o dentro do EJB"),
            Map.entry("H8", "PREENCHER: caso que lan\u00e7a a exce\u00e7\u00e3o verificada e l\u00ea de novo"),
            Map.entry("H9", "PREENCHER: como o isolamento \u00e9 conferido (application.properties e teste de integra\u00e7\u00e3o)"),
            Map.entry("H10", "rodada de chamadas ao mesmo tempo; PREENCHER: tempo com o mesmo n\u00famero de conex\u00f5es"),
            Map.entry("H11", "todos os casos: o servi\u00e7o sobe e responde"), Map.entry("H12", "PREENCHER: subir o servi\u00e7o novo com o sistema chamado fora do ar"));

    static List<Map<String, Object>> sinais(Path p) throws IOException {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Object o : lista(objeto(Json.ler(ler(p.resolve("inventario.json")))).get("sinais"))) {
            l.add(objeto(o));
        }
        return l;
    }

    static boolean citado(String t, String codigo) {
        return Pattern.compile("(?m)^\\|[^|]*\\b" + codigo + "\\b[^|]*\\|").matcher(t).find();
    }

    static int sinaisNoDesign(Path p) throws IOException {
        Path arq = p.resolve("design.md");
        List<Map<String, Object>> todos = sinais(p);
        if (todos.isEmpty() || !Files.exists(arq)) {
            return 0;
        }
        String t = ler(arq);
        List<Map<String, Object>> faltam = todos.stream().filter(m -> !citado(t, texto(m, "codigo"))).toList();
        if (faltam.isEmpty()) {
            return 0;
        }
        String caminho = caminhoDasRotas(p);
        if (caminho == null) {
            System.out.println("FALTA: escreva o caminho das rotas na decis\u00e3o D01 do design.md (Caminho: MVC, que \u00e9 o padr\u00e3o, ou Caminho: CXF).");
            System.out.println("Depois rode: " + comando(p, "Espec", "gerar"));
            return 1;
        }
        Matcher secao = Pattern.compile("(?m)^## Sinais do invent\u00e1rio\\s*$").matcher(t);
        if (!secao.find()) {
            throw new Uso("O design.md n\u00e3o tem a se\u00e7\u00e3o \"## Sinais do invent\u00e1rio\". Copie de novo o modelo.");
        }
        Matcher prox = Pattern.compile("(?m)^## ").matcher(t);
        int corte = prox.find(secao.end()) ? prox.start() : t.length();
        StringBuilder sb = new StringBuilder(t.substring(0, corte).stripTrailing());
        if (!t.substring(secao.end(), corte).contains("|---|")) {
            sb.append("\n\n| C\u00f3digo | O que muda | Decis\u00e3o | Casos que provam |\n|---|---|---|---|");
        }
        Map<String, Map<String, Object>> casos = casos(p);
        List<Map<String, Object>> rotas = rotas(p);
        String igual = faltam.stream().filter(m -> "igual".equals(texto(m, caminho.equals("CXF") ? "cxf" : "mvc"))).map(m -> texto(m, "codigo")).collect(Collectors.joining(", "));
        for (Map<String, Object> m : faltam) {
            String c = texto(m, "codigo");
            if (!igual.isEmpty() && List.of(igual.split(", ")).contains(c)) {
                continue;
            }
            sb.append("\n| ").append(c).append(" | ").append(texto(m, "muda").replace("|", "\\|")).append(" | ").append(decisaoDoSinal(m, caminho).replace("|", "\\|"))
                    .append(" | ").append(provas(m, casos, rotas).replace("|", "\\|")).append(" |");
        }
        if (!igual.isEmpty()) {
            sb.append("\n| ").append(igual).append(" | O que o ").append(caminho.equals("CXF") ? "Apache CXF" : "Spring MVC")
                    .append(" j\u00e1 responde igual, sem ajuste | Nada a fazer: a pesquisa mediu igual neste caminho | varia\u00e7\u00f5es `*-v-*` |");
        }
        gravar(arq, sb + "\n" + (corte < t.length() ? "\n" + t.substring(corte) : ""));
        System.out.println(faltam.size() + " sinais novos em " + arq + ".");
        return 0;
    }

    /**
     * A coluna Decisao de um sinal. O inventario pode trazer a decisao que trata o sinal (como D05) e o ajuste que ja
     * resolve, um para cada caminho: ajuste no MVC e ajusteCxf no CXF. Com os dois, a linha sai pronta; so com a
     * decisao, o especificador escreve o que falta. Se o ajuste pronto nao servir para o servico, o especificador troca
     * o texto: o conferir cobra a decisao e uma frase, e nao o texto do inventario.
     */
    static String decisaoDoSinal(Map<String, Object> sinal, String caminho) {
        String d = texto(sinal, "decisao");
        if (d == null || !d.trim().matches("D(0[1-9]|1[0-2])")) {
            return "PREENCHER";
        }
        String ajuste = texto(sinal, "CXF".equals(caminho) && sinal.containsKey("ajusteCxf") ? "ajusteCxf" : "ajuste");
        return d.trim() + ": " + (ajuste == null || ajuste.isBlank() ? "PREENCHER" : ajuste.trim().replaceAll("\\s+", " "));
    }

    /**
     * Os casos que provam um sinal: o texto do inventario, quando ele traz. Sem ele (inventario antigo), o mapa PROVAS;
     * para E16, as rotas do servidor que o inventario achou e as sondas que sobraram.
     */
    static String provas(Map<String, Object> sinal, Map<String, Map<String, Object>> casos, List<Map<String, Object>> rotas) {
        String codigo = texto(sinal, "codigo");
        String doInventario = texto(sinal, "provas");
        if (doInventario != null && !doInventario.isBlank()) {
            return doInventario.trim().replaceAll("\\s+", " ");
        }
        if (!codigo.equals("E16")) {
            return PROVAS.getOrDefault(codigo, "PREENCHER");
        }
        List<String> l = new ArrayList<>();
        for (Map<String, Object> r : rotas) {
            String g = texto(r, "id") + "-*";
            if (doServidor(r) && casos.keySet().stream().anyMatch(c -> globs(g).matcher(c).matches())) {
                l.add("`" + g + "`");
            }
        }
        for (String g : List.of("GERAL-v-health*", "GERAL-v-metrics", "GERAL-v-openapi", "GERAL-v-ibm-api")) {
            if (casos.keySet().stream().anyMatch(c -> globs(g).matcher(c).matches())) {
                l.add("`" + g + "`");
            }
        }
        return l.isEmpty() ? PROVAS.get(codigo) : String.join(", ", l);
    }

    static String cabecalho(String para) {
        return "# Spec Delta\n\n## Purpose\n\n" + para + "\n\n## ADDED Requirements\n";
    }

    static String requisito(Map<String, Object> r) {
        String chamada = texto(r, "verbo") + " " + texto(r, "caminho");
        String onde = texto(r, "onde") == null ? "" : ", `" + texto(r, "onde") + "`";
        if (doServidor(r)) {
            return "### Requirement: " + texto(r, "id") + " " + chamada + "\n\n"
                    + "O servi\u00e7o MUST responder a `" + chamada + "` como o servi\u00e7o antigo. Hoje quem responde \u00e9 o pr\u00f3prio servidor, por uma feature, e n\u00e3o o c\u00f3digo do servi\u00e7o"
                    + (onde.isEmpty() ? "" : " (" + onde.substring(2) + ")") + ". "
                    + "Se este texto e a grava\u00e7\u00e3o discordarem, vale a grava\u00e7\u00e3o.\n\n"
                    + "Regras: PREENCHER com quem chama esta rota e o que precisa continuar igual para ele, como o balanceador ou a monitora\u00e7\u00e3o.\n";
        }
        String classe = texto(r, "classe") == null ? "?" : texto(r, "classe");
        String metodo = texto(r, "metodo") == null ? classe : classe.replaceAll(" \\(.*", "") + "." + texto(r, "metodo");
        return "### Requirement: " + texto(r, "id") + " " + chamada + "\n\n"
                + "O servi\u00e7o MUST responder a `" + chamada + "` como o servi\u00e7o antigo (`" + metodo + "`" + onde + "). "
                + "Se este texto e a grava\u00e7\u00e3o discordarem, vale a grava\u00e7\u00e3o.\n\n"
                + "Regras: PREENCHER com o que a rota decide, valida, calcula, ordena ou busca, citando arquivo e linha.\n";
    }

    /** Rota que o servidor publica sozinho, por uma feature do server.xml, sem classe no codigo (R11). */
    static boolean doServidor(Map<String, Object> r) {
        return "servidor".equals(texto(r, "origem"));
    }

    /** A pasta de specs/ de cada rota: uma por classe, e uma para as rotas do servidor. */
    static String grupo(Map<String, Object> r) {
        if (doServidor(r)) {
            return "rotas-do-servidor";
        }
        String classe = texto(r, "classe");
        return classe == null || classe.isBlank() ? "outras-entradas" : assunto(classe);
    }

    static String cenario(Path p, Map<String, Object> c) throws IOException {
        String id = texto(c, "id");
        StringBuilder sb = new StringBuilder("#### Scenario: " + id + "\n\n- **WHEN** um consumidor envia `" + texto(c, "metodo") + " " + texto(c, "caminho") + "`");
        List<String> com = new ArrayList<>();
        if (c.get("cabecalhos") instanceof Map<?, ?> cs) {
            cs.forEach((k, v) -> com.add("`" + k + (String.valueOf(k).equalsIgnoreCase("authorization") ? "" : ": " + v) + "`"));
        }
        if (c.get("corpo") != null || c.get("corpoTexto") != null) {
            com.add("o corpo do caso");
        }
        if (!com.isEmpty()) {
            sb.append(" com ").append(com.size() == 1 ? com.get(0) : String.join(", ", com.subList(0, com.size() - 1)) + " e " + com.get(com.size() - 1));
        }
        Path arq = p.resolve("contrato/respostas/" + id + ".json");
        sb.append("\n- **THEN** a resposta \u00e9 igual \u00e0 grava\u00e7\u00e3o `contrato/respostas/").append(id).append(".json`");
        if (Files.exists(arq)) {
            Map<String, Object> g = objeto(Json.ler(ler(arq)));
            String tipo = null;
            for (Map.Entry<String, Object> e : objeto(g.get("cabecalhos")).entrySet()) {
                if (e.getKey().equalsIgnoreCase("content-type")) {
                    tipo = lista(e.getValue()).stream().map(String::valueOf).collect(Collectors.joining(", "));
                }
            }
            String corpo = g.get("corpo") == null ? "x" : String.valueOf(g.get("corpo"));
            sb.append(" (").append(g.get("status")).append(corpo.isEmpty() ? ", sem corpo" : tipo == null ? "" : ", " + tipo).append(")");
        }
        return sb.append("\n").toString();
    }

    static boolean temCenario(String t, String id) {
        return Pattern.compile("(?m)^#### Scenario: " + Pattern.quote(id) + "\\s*$").matcher(t).find();
    }

    /** Poe o cenario no fim do requisito, antes do proximo titulo. */
    static String comCenario(String t, String id, String cenario) {
        Matcher m = Pattern.compile("(?m)^### Requirement: " + Pattern.quote(id) + "\\b.*$").matcher(t);
        if (!m.find()) {
            throw new Uso("N\u00e3o achei o requisito " + id + " para p\u00f4r o cen\u00e1rio.");
        }
        Matcher fim = Pattern.compile("(?m)^#{1,3} ").matcher(t);
        int corte = fim.find(m.end()) ? fim.start() : t.length();
        return t.substring(0, corte).stripTrailing() + "\n\n" + cenario + (corte < t.length() ? "\n" + t.substring(corte) : "");
    }

    static String assunto(String classe) {
        if (classe.startsWith("(")) {
            return "outras-entradas";
        }
        String n = classe.replaceAll(" .*", "").replaceAll("(Resource|Rest|RestService|Controller|Endpoint|Service|Api|Impl|WS)+$", "");
        n = (n.isEmpty() ? classe.replaceAll(" .*", "") : n).replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
        return n.replaceAll("[^a-z0-9-]", "-");
    }

    /** Em que arquivo de specs/ esta o requisito de cada rota. */
    static Map<String, Path> requisitos(Path p) throws IOException {
        Map<String, Path> m = new TreeMap<>();
        for (Path f : arquivos(p.resolve("specs"))) {
            Matcher r = Pattern.compile("(?m)^### Requirement: (ROTA-\\d{3,}|GERAL)\\b").matcher(ler(f));
            while (r.find()) {
                m.put(r.group(1), f);
            }
        }
        return m;
    }

    // ---------------------------------------------------------------- conferir

    static class Achados {
        final List<String> faltas = new ArrayList<>();
        final List<String> avisos = new ArrayList<>();
    }

    /**
     * Procura buraco na especificacao. Com especificando, tambem roda o sugerir --faltam e confere cada arquivo:linha citado:
     * as duas coisas so mudam antes da aprovacao, e depois dela o codigo antigo ja nao e o mesmo.
     */
    static Achados conferir(Path p, boolean especificando) throws Exception {
        Achados a = new Achados();
        for (String f : List.of("inventario.json", "inventario.md", "contrato/casos.json", "contrato/respostas/MANIFESTO.sha256", "proposal.md", "design.md", "desvios.md", "tasks.md")) {
            if (!Files.exists(p.resolve(f))) {
                a.faltas.add("n\u00e3o existe " + f);
            }
        }
        // A trava das edicoes roda ferramentas/Guarda.java a cada edicao. Sem o arquivo, o hook falha e o Copilot recusa a edicao.
        List<String> semFerramenta = Stream.of("Inventario", "Contrato", "Espec", "Guarda").filter(n -> !Files.exists(p.resolve("ferramentas/" + n + ".java"))).toList();
        if (!semFerramenta.isEmpty()) {
            a.faltas.add("n\u00e3o existe ferramentas/" + String.join(".java, ferramentas/", semFerramenta) + ".java. Copie as quatro ferramentas da pasta scripts/ da skill kraken-especificacao"
                    + (semFerramenta.contains("Guarda") ? ". Sem a Guarda.java, a trava das edi\u00e7\u00f5es falha, e o Copilot recusa toda edi\u00e7\u00e3o do agente" : ""));
        }
        if (!Files.exists(p.resolve("inventario.json"))) {
            return a;
        }
        List<Map<String, Object>> rotas = rotas(p);
        if (rotas.isEmpty()) {
            a.faltas.add("o invent\u00e1rio n\u00e3o tem nenhuma rota");
        }
        Set<String> ids = rotas.stream().map(r -> texto(r, "id")).collect(Collectors.toCollection(TreeSet::new));
        for (Object av : lista(objeto(Json.ler(ler(p.resolve("inventario.json")))).get("avisos"))) {
            a.avisos.add("o invent\u00e1rio avisa: " + av);
        }
        Map<String, Map<String, Object>> casos = casos(p);
        gravacoes(p, ids, casos, a);
        textos(p, ids, casos, a);
        tarefas(p, ids, a);
        desvios(p, a);
        regras(p, a);
        origem(p, a);
        ruido(p, a);
        espioes(p, a);
        arquivosDosCasos(p, a);
        reprise(p, a);
        segundaVolta(p, a);
        endereco(p, a);
        relatorios(p, a);
        modelos(p, a);
        decisoes(p, casos, a);
        if (Files.exists(p.resolve("proposal.md"))) {
            respostas("proposal.md", ler(p.resolve("proposal.md")), a, true);
        }
        if (especificando) {
            variacoes(p, a);
            citacoes(p, a);
        }
        return a;
    }

    static void gravacoes(Path p, Set<String> ids, Map<String, Map<String, Object>> casos, Achados a) throws IOException {
        Path dir = p.resolve("contrato/respostas");
        if (!Files.exists(dir.resolve("MANIFESTO.sha256"))) {
            return;
        }
        Map<String, String> manifesto = new TreeMap<>();
        for (String l : ler(dir.resolve("MANIFESTO.sha256")).split("\n")) {
            if (l.length() > 66) {
                manifesto.put(l.substring(66).replaceFirst("\\.json$", ""), l.substring(0, 64));
            }
        }
        for (Path f : arquivos(dir)) {
            String id = f.getFileName().toString().replaceFirst("\\.json$", "");
            if (f.toString().endsWith(".json") && !sha256(ler(f).getBytes(StandardCharsets.UTF_8)).equals(manifesto.get(id))) {
                a.faltas.add("a grava\u00e7\u00e3o " + id + " foi alterada ou n\u00e3o veio do comando gravar");
            }
            if (f.toString().endsWith(".json") && !casos.containsKey(id)) {
                a.faltas.add("a grava\u00e7\u00e3o " + id + " n\u00e3o tem caso em contrato/casos.json. Se o caso saiu de prop\u00f3sito, rode o gravar outra vez: ele tira a grava\u00e7\u00e3o. N\u00e3o apague o arquivo \u00e0 m\u00e3o");
            }
        }
        Map<String, Boolean> comErro = new TreeMap<>();
        Set<String> comSucesso = new TreeSet<>();
        for (String c : casos.keySet()) {
            Path f = dir.resolve(c + ".json");
            if (!Files.exists(f)) {
                a.faltas.add("o caso " + c + " n\u00e3o tem grava\u00e7\u00e3o do servi\u00e7o antigo");
                continue;
            }
            int status = Integer.parseInt(String.valueOf(objeto(Json.ler(ler(f))).get("status")));
            Matcher m = ROTA.matcher(c);
            if (m.lookingAt()) {
                comErro.merge(m.group(), status >= 400, Boolean::logicalOr);
                if (status < 400) {
                    comSucesso.add(m.group());
                }
            }
        }
        for (String r : ids) {
            if (!comErro.containsKey(r)) {
                a.faltas.add(r + " n\u00e3o tem nenhum caso gravado");
            } else if (!comErro.get(r)) {
                a.avisos.add(r + " s\u00f3 tem caso de sucesso");
            }
            if (comErro.containsKey(r) && !comSucesso.contains(r) && !Pattern.compile("(?m)^- " + r + " sem caso de sucesso: \\S.+$").matcher(
                    Files.exists(p.resolve("proposal.md")) ? ler(p.resolve("proposal.md")) : "").find()) {
                a.faltas.add(r + " n\u00e3o tem nenhuma grava\u00e7\u00e3o de sucesso. Se n\u00e3o d\u00e1 para ter no ambiente de teste, escreva em proposal.md: - " + r + " sem caso de sucesso: o motivo");
            }
        }
    }

    static void textos(Path p, Set<String> ids, Map<String, Map<String, Object>> casos, Achados a) throws IOException {
        Map<String, Path> req = requisitos(p);
        for (String r : ids) {
            if (!req.containsKey(r)) {
                a.faltas.add(r + " n\u00e3o tem requisito em specs/ (rode gerar)");
            }
        }
        req.keySet().stream().filter(r -> !r.equals("GERAL") && !ids.contains(r)).forEach(r -> a.faltas.add(r + " est\u00e1 em specs/ e n\u00e3o est\u00e1 no invent\u00e1rio"));
        Set<String> cenarios = new TreeSet<>();
        for (Path f : arquivos(p.resolve("specs"))) {
            String t = ler(f);
            String nome = barra(p.relativize(f).toString());
            Matcher m = Pattern.compile("(?m)^#### Scenario: (\\S+)").matcher(t);
            while (m.find()) {
                cenarios.add(m.group(1));
            }
            for (String parte : t.split("(?m)^(?=### Requirement: )")) {
                if (parte.startsWith("### Requirement: ")) {
                    String titulo = parte.lines().findFirst().orElse("").substring(17);
                    if (!Pattern.compile("\\b(SHALL|MUST)\\b").matcher(parte.split("(?m)^#### ")[0]).find()) {
                        a.faltas.add(nome + ": o requisito \"" + titulo + "\" precisa de MUST ou SHALL no texto");
                    }
                }
            }
            if (t.lines().count() > 400) {
                a.avisos.add(nome + " tem " + t.lines().count() + " linhas; texto longo ningu\u00e9m l\u00ea");
            }
        }
        Set<String> esperados = casos.keySet().stream().map(Espec::nomeDoCenario).collect(Collectors.toCollection(TreeSet::new));
        esperados.stream().filter(c -> !cenarios.contains(c)).forEach(c -> a.faltas.add("o caso " + c + " n\u00e3o tem cen\u00e1rio em specs/ (rode gerar)"));
        cenarios.stream().filter(c -> !esperados.contains(c)).forEach(c -> a.faltas.add("o cen\u00e1rio " + c + " cita um caso que n\u00e3o existe"));
        for (String f : List.of("proposal.md", "design.md", "tasks.md", "desvios.md")) {
            pendencias(p, p.resolve(f), a);
        }
        for (Path f : arquivos(p.resolve("specs"))) {
            pendencias(p, f, a);
        }
        if (Files.exists(p.resolve("proposal.md"))) {
            String prop = semComentario(ler(p.resolve("proposal.md")));
            long abertas = prop.lines().filter(l -> l.trim().startsWith("- [ ]")).count();
            if (abertas > 0) {
                a.faltas.add("proposal.md tem " + abertas + " d\u00favida(s) em aberto. Uma pessoa responde na mesma linha: - [x] DUVIDA-01: ... Resposta: texto (Nome Sobrenome, dd/mm/aaaa)");
            }
            for (Path d : pastas(p.resolve("specs"))) {
                String cap = d.getFileName().toString();
                if (!prop.contains("`" + cap + "`")) {
                    a.faltas.add("proposal.md n\u00e3o cita a capacidade `" + cap + "` em Capabilities. Escreva: - `" + cap + "`: o que ela faz para quem chama");
                }
            }
        }
        if (Files.exists(p.resolve("design.md"))) {
            String t = ler(p.resolve("design.md"));
            for (int i = 1; i <= DECISOES; i++) {
                String d = String.format("D%02d", i);
                if (!Pattern.compile("(?m)^#+ " + d + "\\b").matcher(t).find()) {
                    a.faltas.add("design.md n\u00e3o tem a decis\u00e3o " + d + " (se n\u00e3o se aplica, mantenha o t\u00edtulo e diga por qu\u00ea)");
                }
            }
            if (caminhoDasRotas(p) == null) {
                a.faltas.add("design.md n\u00e3o diz o caminho das rotas em D01. Escreva Caminho: MVC (o padr\u00e3o) ou Caminho: CXF");
            }
            String sem = sinais(p).stream().map(m -> texto(m, "codigo")).filter(c -> !citado(t, c)).collect(Collectors.joining(", "));
            if (!sem.isEmpty()) {
                a.faltas.add("design.md n\u00e3o trata estes sinais do invent\u00e1rio: " + sem + ". Rode: " + comando(p, "Espec", "gerar"));
            }
        }
    }

    static void pendencias(Path p, Path f, Achados a) throws IOException {
        if (Files.exists(f)) {
            // As linhas de desvio tem conferencia propria, que diz a coluna (desvios).
            long n = semComentario(ler(f)).lines().filter(l -> l.contains("PREENCHER") && !(f.endsWith("desvios.md") && l.trim().matches("(?i)\\|\\s*DESVIO-.*"))).count();
            if (n > 0) {
                a.faltas.add(barra(p.relativize(f).toString()) + " ainda tem " + n + " PREENCHER");
            }
        }
    }

    static String semComentario(String t) {
        return Pattern.compile("<!--.*?-->", Pattern.DOTALL).matcher(t).replaceAll("");
    }

    /** Tarefa de uma secao com "(pull request 2)" no titulo so comeca depois que a paridade foi entregue. */
    record Tarefa(String numero, String texto, boolean feita, String skill, String confere, boolean depois) { }

    static List<Tarefa> lerTarefas(Path p) throws IOException {
        List<Tarefa> l = new ArrayList<>();
        if (!Files.exists(p.resolve("tasks.md"))) {
            return l;
        }
        String t = semComentario(ler(p.resolve("tasks.md")));
        boolean depois = false;
        for (String parte : t.split("(?m)^(?=- \\[[ xX]\\] |#)")) {
            if (parte.startsWith("#")) {
                depois = parte.lines().findFirst().orElse("").toLowerCase(Locale.ROOT).contains("(pull request 2)");
            }
            Matcher m = Pattern.compile("^- \\[([ xX])\\] (\\d+(?:\\.\\d+)*)\\.? (.*)").matcher(parte);
            if (m.find()) {
                l.add(new Tarefa(m.group(2), parte.substring(6).trim(), !m.group(1).equals(" "), campo(parte, "Skill"), campo(parte, "Confere"), depois));
            }
        }
        return l;
    }

    static String campo(String parte, String nome) {
        Matcher m = Pattern.compile("(?mi)^\\s+(?:- )?" + nome + ":\\s*(.+)$").matcher(parte);
        return m.find() ? m.group(1).trim() : null;
    }

    static void tarefas(Path p, Set<String> ids, Achados a) throws IOException {
        List<Tarefa> ts = lerTarefas(p);
        if (ts.isEmpty()) {
            if (Files.exists(p.resolve("tasks.md"))) {
                a.faltas.add("tasks.md n\u00e3o tem nenhuma tarefa no formato \"- [ ] 1.1 texto\"");
            }
            return;
        }
        Set<String> citadas = new TreeSet<>();
        for (Tarefa t : ts) {
            if (t.skill == null || t.confere == null) {
                a.faltas.add("a tarefa " + t.numero + " precisa das linhas Skill: e Confere:");
            }
            Matcher m = Pattern.compile("ROTA-(\\d{3,})(?:\\s+a\\s+ROTA-(\\d{3,}))?").matcher(t.texto);
            while (m.find()) {
                int de = Integer.parseInt(m.group(1));
                int ate = m.group(2) == null ? de : Integer.parseInt(m.group(2));
                for (int i = de; i <= ate; i++) {
                    citadas.add(String.format("ROTA-%03d", i));
                }
            }
        }
        Map<String, Integer> vars = variaveisDosCasos(casos(p).values());
        List<String> foraDasTarefas = vars.keySet().stream()
                .filter(v -> ts.stream().noneMatch(x -> Pattern.compile("(?<![A-Za-z0-9_.-])" + Pattern.quote(v) + "(?![A-Za-z0-9_.-])").matcher(x.texto()).find())).toList();
        if (!foraDasTarefas.isEmpty()) {
            a.faltas.add("tasks.md n\u00e3o pede ao implementador que defina " + juntar(foraDasTarefas, 6) + ", que os casos usam. Rode: " + comando(p, "Espec", "gerar"));
        }
        ids.stream().filter(r -> !citadas.contains(r)).forEach(r -> a.faltas.add(r + " n\u00e3o est\u00e1 em nenhuma tarefa"));
        citadas.stream().filter(r -> !ids.contains(r)).forEach(r -> a.faltas.add("tasks.md cita " + r + ", que n\u00e3o est\u00e1 no invent\u00e1rio"));
    }

    static final List<String> COLUNAS_DESVIO = List.of("C\u00f3digo", "Casos", "Onde", "Antes", "Depois", "Motivo", "Aceito por", "Data");

    /** Quem aceita um desvio e uma pessoa que responde pelo contrato, e nao o agente nem o modelo. */
    static final Pattern NAO_PESSOA = Pattern.compile("(?i)\\b(kraken\\S*|copilot|claude|gpt|haiku|sonnet|opus|agente|modelo|ia|bot)\\b");

    static void desvios(Path p, Achados a) throws IOException {
        Set<String> codigos = new HashSet<>();
        for (List<String> d : lerDesvios(p)) {
            if (d.size() != 8) {
                a.faltas.add("desvios.md: a linha " + d.get(0) + " tem " + d.size() + " colunas em vez de 8");
                continue;
            }
            if (!codigos.add(d.get(0).toUpperCase(Locale.ROOT))) {
                a.faltas.add("desvios.md: o c\u00f3digo " + d.get(0) + " aparece em mais de uma linha. Cada linha tem o seu");
            } else if (d.get(0).equalsIgnoreCase("DESVIO-00")) {
                a.faltas.add("desvios.md: DESVIO-00 \u00e9 o c\u00f3digo das linhas prontas do relat\u00f3rio. D\u00ea um c\u00f3digo pr\u00f3prio, como DESVIO-01");
            }
            List<String> abertas = new ArrayList<>();
            for (int i = 1; i < 8; i++) {
                if (d.get(i).contains("PREENCHER")) {
                    abertas.add(COLUNAS_DESVIO.get(i));
                }
            }
            boolean pagina = normal(d.get(3).replace("`", "")).equals("(pagina do servidor)");
            if (!abertas.isEmpty()) {
                a.faltas.add("desvios.md: " + d.get(0) + " ainda tem PREENCHER em " + String.join(", ", abertas) + (pagina
                        ? ". Nas linhas da p\u00e1gina do servidor, quem respondeu a DUVIDA-05 escreve o nome e a data. Se algu\u00e9m l\u00ea o texto dessas p\u00e1ginas, apague essas linhas" : ""));
            } else if (d.get(6).isBlank() || d.get(5).isBlank() || d.get(7).isBlank()) {
                a.faltas.add("desvios.md: " + d.get(0) + " precisa do motivo, do nome de quem aceitou e da data");
            } else if (NAO_PESSOA.matcher(d.get(6)).find()) {
                a.faltas.add("desvios.md: " + d.get(0) + " foi aceito por \"" + d.get(6) + "\". Quem aceita \u00e9 uma pessoa que responde pelo contrato, com nome e sobrenome");
            }
            if (normal(d.get(4).replace("`", "")).equals("(pagina do servidor)")) {
                a.faltas.add("desvios.md: " + d.get(0) + " usa (p\u00e1gina do servidor) em Depois. Ela vale s\u00f3 em Antes: o caso em que o servi\u00e7o antigo respondia com uma p\u00e1gina dele");
            }
        }
    }

    // ------------------------------------------------- o que a rodada 1 achou

    /** De onde veio a linha de base (R5). Quem aprova confirma que e a versao de producao. */
    static void origem(Path p, Achados a) throws IOException {
        Path f = p.resolve("contrato/origem.json");
        String gravar = comando(p, "Contrato", "gravar --base URL_DO_ANTIGO_EM_TESTE --versao VERSAO_EM_PRODUCAO");
        if (!Files.exists(f)) {
            a.faltas.add("n\u00e3o existe contrato/origem.json, que diz de onde veio a linha de base. Rode: " + gravar);
            return;
        }
        Map<String, Object> o = objeto(Json.ler(ler(f)));
        List<Map<String, Object>> todas = new ArrayList<>(List.of(o));
        lista(o.get("anteriores")).forEach(x -> todas.add(objeto(x)));
        if (todas.stream().anyMatch(x -> Boolean.FALSE.equals(x.get("arvoreLimpa")))) {
            a.faltas.add("contrato/origem.json diz que a linha de base foi gravada com c\u00f3digo mudado fora de openspec/. Volte o c\u00f3digo, apague contrato/respostas/ e rode: " + gravar);
        }
        if (texto(o, "versao") == null || texto(o, "versao").isBlank()) {
            a.faltas.add("contrato/origem.json n\u00e3o diz a vers\u00e3o gravada. Rode: " + gravar);
        }
        if (todas.stream().anyMatch(x -> x.get("arvoreLimpa") == null)) {
            a.avisos.add("a grava\u00e7\u00e3o rodou sem git: n\u00e3o d\u00e1 para saber de que commit veio a linha de base");
        }
        List<String> bases = todas.stream().map(x -> texto(x, "base")).filter(java.util.Objects::nonNull).distinct().toList();
        List<String> versoes = todas.stream().map(x -> texto(x, "versao")).filter(java.util.Objects::nonNull).distinct().toList();
        if (bases.size() > 1 && versoes.size() <= 1) {
            a.avisos.add("a linha de base foi gravada em mais de um endere\u00e7o (" + juntar(bases, 3) + "), sempre com a vers\u00e3o " + (versoes.isEmpty() ? "sem nome" : versoes.get(0))
                    + ". Isso n\u00e3o reprova. Confira s\u00f3 que os endere\u00e7os s\u00e3o do mesmo servi\u00e7o antigo em teste");
        } else if (versoes.size() > 1) {
            a.avisos.add("a linha de base foi gravada com mais de uma vers\u00e3o (" + juntar(versoes, 3) + (bases.size() > 1 ? ") e em mais de um endere\u00e7o (" + juntar(bases, 3) : "")
                    + "). Se algum caso ainda \u00e9 de uma grava\u00e7\u00e3o antiga, grave tudo de novo com a vers\u00e3o que est\u00e1 em produ\u00e7\u00e3o");
        }
    }

    /** Regra de ruido so vale para lugar que mudou sozinho entre duas chamadas iguais na gravacao (R6). */
    static void ruido(Path p, Achados a) throws IOException {
        Path f = p.resolve("contrato/ruido.json");
        Path fv = p.resolve("contrato/variacao.json");
        Map<String, Object> variou = Files.exists(fv) ? objeto(Json.ler(ler(fv))) : Map.of();
        Map<String, List<String>> gerados = new TreeMap<>();
        Map<String, Map<String, List<String>>> valores = new TreeMap<>();
        Map<String, String> corpos = new TreeMap<>();
        Map<String, List<Object>> trechos = new TreeMap<>();
        for (Path r : arquivos(p.resolve("contrato/respostas"))) {
            if (!r.getFileName().toString().endsWith(".json") || !(Json.ler(ler(r)) instanceof Map<?, ?> m)) {
                continue;
            }
            String id = r.getFileName().toString().replaceFirst("\\.json$", "");
            if (m.get("gerados") instanceof List<?> l) {
                gerados.put(id, l.stream().map(String::valueOf).toList());
            }
            valores.put(id, valores(m));
            corpos.put(id, corpoEmTexto(m));
            trechos.put(id, lista(m.get("trechos")));
        }
        Map<String, Map<String, Object>> casos = casos(p);
        List<Object> todas = Files.exists(f) ? listaDe(Json.ler(ler(f)), "ruido", "contrato/ruido.json") : List.of();
        List<Map<String, Object>> saidas = chamadasGravadas(p);
        avisoDeSaida(saidas, todas, a);
        // O que o gravar marcou como valor que muda a cada gravacao e nenhuma regra cobre. Pode ser valor de negocio com
        // nome de codigo, entao e aviso: se mudar mesmo, a comparacao reprova depois.
        // Junto por lugar e rota, como "$.codigo em 24 casos de ROTA-001", para caber na tela do agente.
        Map<String, List<String>> semRegra = new LinkedHashMap<>();
        gerados.forEach((id, ls) -> ls.forEach(l -> {
            boolean coberto = todas.stream().map(Espec::objeto).anyMatch(r -> texto(r, "caso") != null && texto(r, "onde") != null
                    && globs(texto(r, "caso")).matcher(id).matches() && (semIndice(texto(r, "onde")).equalsIgnoreCase(semIndice(l))
                    || texto(r, "onde").startsWith("texto:") && l.equals("corpo")));
            if (!coberto) {
                Matcher rota = Pattern.compile("^(ROTA-\\d+)-").matcher(id);
                semRegra.computeIfAbsent(semIndice(l) + "|" + (rota.find() ? rota.group(1) : "GERAL"), k -> new ArrayList<>()).add(id);
            }
        }));
        if (!semRegra.isEmpty()) {
            List<String> grupos = semRegra.entrySet().stream().map(x -> x.getKey().replaceFirst("\\|.*", "") + " em "
                    + (x.getValue().size() == 1 ? x.getValue().get(0) : x.getValue().size() + " casos de " + x.getKey().replaceFirst(".*\\|", ""))).toList();
            a.avisos.add("o gravar marcou valor que muda a cada grava\u00e7\u00e3o, e nenhuma regra de contrato/ruido.json cobre: " + juntar(grupos, 6)
                    + ". Se ele muda mesmo, escreva a regra com o formato do valor. Se \u00e9 valor de neg\u00f3cio, deixe sem regra"
                    + (semRegra.keySet().stream().anyMatch(k -> k.startsWith("corpo|")) ? ". No corpo que n\u00e3o \u00e9 JSON, a regra \u00e9 \"texto:\" com um grupo, como a que o gravar sugere" : ""));
        }
        for (Object o : todas) {
            Map<String, Object> r = objeto(o);
            String caso = texto(r, "caso");
            String onde = texto(r, "onde");
            String formato = texto(r, "formato");
            if (formato != null && largo(formato)) {
                a.faltas.add("contrato/ruido.json: o formato de " + onde + " (caso " + caso + ") aceita qualquer valor. Descreva o desenho do valor inteiro, "
                        + "como ^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$ para data e hora, para a compara\u00e7\u00e3o pegar uma troca de formato");
            }
            if (caso != null && onde != null && (formato == null || formato.isBlank())) {
                a.faltas.add("contrato/ruido.json: a regra de " + onde + " (caso " + caso + ") precisa de formato, o desenho do valor inteiro, como ^\\d+$ para n\u00famero gerado");
            }
            if (caso != null && onde != null && onde.startsWith("saida:")) {
                saida(r, saidas, a);
                continue;
            }
            if (caso != null && onde != null && onde.startsWith("texto:")) {
                regraDeTexto(r, corpos, trechos, a);
                continue;
            }
            if (caso == null || onde == null) {
                continue;
            }
            Pattern g = globs(caso);
            String lugar = semIndice(onde);
            boolean mudou = variou.entrySet().stream().anyMatch(e -> g.matcher(e.getKey()).matches()
                    && lista(e.getValue()).stream().anyMatch(v -> semIndice(String.valueOf(v)).equalsIgnoreCase(lugar)));
            // Caso que nao repete roda uma vez so. Vale o que o gravar marcou como gerado na propria gravacao.
            boolean gerado = !mudou && gerados.entrySet().stream().anyMatch(e -> g.matcher(e.getKey()).matches()
                    && e.getValue().stream().anyMatch(v -> semIndice(v).equalsIgnoreCase(lugar)));
            if (!mudou && !gerado) {
                a.faltas.add("contrato/ruido.json: " + onde + " (caso " + caso + ") n\u00e3o mudou entre duas chamadas iguais na grava\u00e7\u00e3o, e o gravar n\u00e3o marcou esse lugar como gerado. "
                        + "Valor que n\u00e3o muda sozinho n\u00e3o \u00e9 ru\u00eddo: tire a regra. Se uma pessoa aceitar a diferen\u00e7a, ela vai para desvios.md, com o nome dela. "
                        + "Se o valor \u00e9 gerado e o gravar n\u00e3o marcou, porque ele veio igual a um valor do pedido, grave o caso de novo com --regravar.");
                continue;
            }
            if (formato == null || largo(formato)) {
                continue;
            }
            // A regra vale para todos os casos que o caso dela pega. Num caso que rodou duas vezes, o valor que ficou igual,
            // sem marca do gravar, e que passa no formato, e valor de negocio: ali a regra esconderia uma troca.
            Pattern fp = Pattern.compile(formato, Pattern.DOTALL);
            List<String> contra = new ArrayList<>();
            List<String> umaVez = new ArrayList<>();
            for (Map.Entry<String, Map<String, List<String>>> e : valores.entrySet()) {
                String id = e.getKey();
                List<String> vs = e.getValue().getOrDefault(lugar.toLowerCase(Locale.ROOT), List.of());
                boolean rodouUmaVez = !variou.containsKey(id) || Boolean.FALSE.equals(casos.getOrDefault(id, Map.of()).get("repetir"));
                if (rodouUmaVez && g.matcher(id).matches() && vs.stream().anyMatch(v -> fp.matcher(v).matches())
                        && gerados.getOrDefault(id, List.of()).stream().noneMatch(v -> semIndice(v).equalsIgnoreCase(lugar))) {
                    umaVez.add(id);
                }
                if (!g.matcher(id).matches() || vs.isEmpty() || rodouUmaVez
                        || lista(variou.get(id)).stream().anyMatch(v -> semIndice(String.valueOf(v)).equalsIgnoreCase(lugar))
                        || gerados.getOrDefault(id, List.of()).stream().anyMatch(v -> semIndice(v).equalsIgnoreCase(lugar))) {
                    continue;
                }
                vs.stream().filter(v -> fp.matcher(v).matches()).findFirst().ifPresent(v -> contra.add(id + " (" + (v.length() > 40 ? v.substring(0, 40) + "..." : v) + ")"));
            }
            if (!umaVez.isEmpty()) {
                a.avisos.add("contrato/ruido.json: a regra de " + onde + " (caso " + caso + ") tamb\u00e9m vale em " + juntar(umaVez, 3) + ", que rodou uma vez s\u00f3, e ningu\u00e9m viu o valor mudar ali. "
                        + "Confira no c\u00f3digo se ele muda sozinho nesse caso. Se n\u00e3o muda, tire o caso da regra, porque ela esconderia uma troca");
            }
            if (!contra.isEmpty()) {
                a.faltas.add("contrato/ruido.json: a regra de " + onde + " (caso " + caso + ") tamb\u00e9m pega " + juntar(contra, 3) + ", em que o valor ficou igual nas duas chamadas iguais. "
                        + "L\u00e1 ele n\u00e3o \u00e9 ru\u00eddo, e a regra esconderia uma troca. Troque o caso da regra por um que n\u00e3o pegue esses, como " + exemplo(contra, caso)
                        + ". O caso aceita uma lista separada por v\u00edrgula.");
            }
        }
    }

    /** Os valores gravados de cada lugar da resposta: cabecalho:nome, em minusculas, e o caminho do campo, com [*] no lugar do indice. */
    /** As chamadas a outros sistemas que o espiao gravou, de todos os contrato/saidas*.json. */
    static List<Map<String, Object>> chamadasGravadas(Path p) throws IOException {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Path f : arquivosDeSaida(p)) {
            if (Json.ler(ler(f)) instanceof List<?> xs) {
                xs.stream().filter(x -> x instanceof Map<?, ?>).forEach(x -> l.add(objeto(x)));
            }
        }
        return l;
    }

    static List<Path> arquivosDeSaida(Path p) throws IOException {
        Path c = p.resolve("contrato");
        if (!Files.isDirectory(c)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(c)) {
            return s.filter(f -> f.getFileName().toString().matches("saidas.*\\.json")).sorted().toList();
        }
    }

    /** A regra de saida casa com a chamada: o * vale no caminho, como saida:GET /agenda/* > cabecalho:x-request-id. */
    static boolean daChamada(String onde, Map<String, Object> ch, String lugar) {
        String[] r = onde.substring(6).split(" > ", 2);
        return r.length == 2 && Pattern.compile(Stream.of(r[0].split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"))).matcher(ch.get("metodo") + " " + ch.get("caminho")).matches()
                && semIndice(r[1]).equalsIgnoreCase(lugar);
    }

    /** O que o espiao marcou numa chamada: o que mudou entre as duas chamadas iguais do gravar e o que tem cara de gerado. */
    static Set<String> marcas(Map<String, Object> ch) {
        Set<String> m = new LinkedHashSet<>();
        Stream.concat(lista(ch.get("variou")).stream(), lista(ch.get("gerados")).stream()).forEach(x -> m.add(semIndice(String.valueOf(x)).toLowerCase(Locale.ROOT)));
        return m;
    }

    /**
     * Regra de ruido numa chamada a outro sistema (saida:). A prova e a marca do espiao. Sem ela, a regra esconderia uma troca
     * no que o servico manda para o outro sistema, como o valor de um pagamento.
     */
    static void saida(Map<String, Object> r, List<Map<String, Object>> saidas, Achados a) {
        String caso = texto(r, "caso");
        String onde = texto(r, "onde");
        String formato = texto(r, "formato");
        if (!onde.contains(" > ")) {
            a.faltas.add("contrato/ruido.json: a regra de " + onde + " precisa do lugar da chamada depois de \" > \", como saida:GET /agenda/* > cabecalho:x-request-id");
            return;
        }
        String lugar = semIndice(onde.split(" > ", 2)[1]).toLowerCase(Locale.ROOT);
        Pattern g = globs(caso);
        List<Map<String, Object>> pegas = saidas.stream().filter(ch -> g.matcher(String.valueOf(ch.get("caso"))).matches() && daChamada(onde, ch, lugar)).toList();
        if (pegas.stream().noneMatch(ch -> marcas(ch).contains(lugar))) {
            a.faltas.add("contrato/ruido.json: " + onde + " (caso " + caso + ") n\u00e3o mudou entre as duas chamadas iguais que o espi\u00e3o viu, e o espi\u00e3o n\u00e3o marcou esse lugar como gerado. "
                    + "Valor que n\u00e3o muda sozinho n\u00e3o \u00e9 ru\u00eddo: tire a regra. Se ele muda mesmo, grave de novo com o espi\u00e3o ligado, que o espi\u00e3o marca");
            return;
        }
        if (formato == null || largo(formato)) {
            return;
        }
        Pattern fp = Pattern.compile(formato, Pattern.DOTALL);
        List<String> contra = new ArrayList<>();
        for (Map<String, Object> ch : pegas) {
            if (Boolean.TRUE.equals(ch.get("repetida")) && !marcas(ch).contains(lugar)) {
                valores(ch).getOrDefault(lugar, List.of()).stream().filter(v -> fp.matcher(v).matches()).findFirst()
                        .ifPresent(v -> contra.add(ch.get("caso") + " (" + (v.length() > 40 ? v.substring(0, 40) + "..." : v) + ")"));
            }
        }
        if (!contra.isEmpty()) {
            a.faltas.add("contrato/ruido.json: a regra de " + onde + " (caso " + caso + ") tamb\u00e9m pega " + juntar(contra, 3) + ", em que o valor ficou igual nas duas chamadas iguais. "
                    + "L\u00e1 ele n\u00e3o \u00e9 ru\u00eddo, e a regra esconderia uma troca. Troque o caso ou o caminho da regra por um que n\u00e3o pegue esses. O caso aceita uma lista separada por v\u00edrgula.");
        }
    }

    /** O que o espiao marcou e nenhuma regra cobre, junto por chamada e lugar, com * no pedaco do caminho que tem numero. */
    static void avisoDeSaida(List<Map<String, Object>> saidas, List<Object> todas, Achados a) {
        Map<String, List<String>> sem = new LinkedHashMap<>();
        for (Map<String, Object> ch : saidas) {
            String id = String.valueOf(ch.get("caso"));
            for (String l : marcas(ch)) {
                boolean coberto = todas.stream().map(Espec::objeto).anyMatch(r -> texto(r, "caso") != null && texto(r, "onde") != null && texto(r, "onde").startsWith("saida:")
                        && globs(texto(r, "caso")).matcher(id).matches() && daChamada(texto(r, "onde"), ch, l));
                if (!coberto) {
                    String caminho = String.valueOf(ch.get("caminho"));
                    String geral = Stream.of(caminho.replaceFirst("\\?.*", "").split("/", -1)).map(x -> x.matches(".*\\d.*") ? "*" : x).collect(Collectors.joining("/"))
                            + (caminho.contains("?") ? "*" : "");
                    List<String> ids = sem.computeIfAbsent("saida:" + ch.get("metodo") + " " + geral + " > " + l, k -> new ArrayList<>());
                    if (!ids.contains(id)) {
                        ids.add(id);
                    }
                }
            }
        }
        if (!sem.isEmpty()) {
            List<String> grupos = sem.entrySet().stream().map(x -> x.getKey() + " em " + (x.getValue().size() == 1 ? x.getValue().get(0) : x.getValue().size() + " casos")).toList();
            a.avisos.add("o espi\u00e3o marcou valor que muda a cada chamada a outro sistema, e nenhuma regra de contrato/ruido.json cobre: " + juntar(grupos, 6)
                    + ". Se ele muda mesmo, escreva a regra com o formato do valor e com * no peda\u00e7o do caminho que muda. Se \u00e9 valor de neg\u00f3cio, deixe sem regra");
        }
    }

    /**
     * Regra "texto:" no corpo que nao e JSON. A expressao acha o pedaco no corpo gravado, o pedaco segue o formato, e muda
     * sozinho: o gravar o guardou em "trechos", porque mudou entre as duas chamadas iguais, tem a data de hoje ou, no caso
     * que nao repete, tem cara de gerado. Sem isso, a regra esconderia uma troca de valor de negocio dentro do XML.
     */
    static void regraDeTexto(Map<String, Object> r, Map<String, String> corpos, Map<String, List<Object>> trechos, Achados a) {
        String caso = texto(r, "caso");
        String onde = texto(r, "onde");
        String formato = texto(r, "formato");
        Pattern t;
        try {
            t = Pattern.compile(onde.substring(6), Pattern.DOTALL);
        } catch (java.util.regex.PatternSyntaxException e) {
            a.faltas.add("contrato/ruido.json: a express\u00e3o de " + onde + " n\u00e3o \u00e9 v\u00e1lida: " + e.getDescription());
            return;
        }
        if (t.matcher("").groupCount() != 1) {
            a.faltas.add("contrato/ruido.json: a regra " + onde + " (caso " + caso + ") precisa de um grupo entre par\u00eanteses, s\u00f3 um: o peda\u00e7o que muda. Para os outros par\u00eanteses, use (?:...)");
            return;
        }
        if (formato == null || largo(formato)) {
            return;
        }
        Pattern fp = Pattern.compile(formato, Pattern.DOTALL);
        Pattern g = globs(caso);
        int achou = 0;
        List<String> fora = new ArrayList<>();
        List<String> semProva = new ArrayList<>();
        for (Map.Entry<String, String> e : corpos.entrySet()) {
            if (!g.matcher(e.getKey()).matches() || e.getValue() == null) {
                continue;
            }
            Matcher m = t.matcher(e.getValue());
            while (m.find()) {
                String v = m.group(1);
                if (v == null) {
                    continue;
                }
                achou++;
                if (!fp.matcher(v).matches()) {
                    fora.add(e.getKey() + ": " + v);
                } else if (!provado(e.getValue(), m.start(1), m.end(1), trechos.getOrDefault(e.getKey(), List.of()))) {
                    semProva.add(e.getKey() + ": " + (v.length() > 80 ? v.substring(0, 80) + "..." : v));
                }
            }
        }
        if (achou == 0) {
            a.faltas.add("contrato/ruido.json: a regra " + onde + " (caso " + caso + ") n\u00e3o acha nada no corpo gravado desses casos. Confira a express\u00e3o contra o corpo em contrato/respostas");
        }
        if (!fora.isEmpty()) {
            a.faltas.add("contrato/ruido.json: o formato de " + onde + " (caso " + caso + ") n\u00e3o aceita o valor gravado em " + juntar(fora, 3));
        }
        if (!semProva.isEmpty()) {
            a.faltas.add("contrato/ruido.json: " + onde + " (caso " + caso + ") pega valor que n\u00e3o mudou entre as duas chamadas iguais e n\u00e3o tem cara de gerado: " + juntar(semProva, 3)
                    + ". Valor que n\u00e3o muda sozinho n\u00e3o \u00e9 ru\u00eddo: estreite a express\u00e3o ou tire a regra. Se o valor \u00e9 gerado e o gravar n\u00e3o marcou, grave o caso de novo com --regravar");
        }
    }

    /**
     * O grupo da regra "texto:" tem prova quando fica dentro de um pedaco que mudou sozinho (os "trechos" da gravacao) ou
     * quando, tirados os pedacos que mudaram, sobra so separador. Grupo que pega um pedaco que muda e mais um valor de
     * negocio, como a hora e o preco juntos, nao tem prova: esconderia a troca do preco.
     */
    static boolean provado(String corpo, int inicio, int fim, List<Object> trechos) {
        List<int[]> ps = posicoes(corpo);
        boolean[] muda = new boolean[fim - inicio];
        for (Object o : trechos) {
            int i;
            try {
                i = o instanceof Map<?, ?> t ? Integer.parseInt(String.valueOf(t.get("pedaco"))) : -1;
            } catch (NumberFormatException e) {
                i = -1;
            }
            // O pedaco vale pela posicao, e so se o texto dele ainda e o gravado.
            if (i < 0 || i >= ps.size() || !corpo.substring(ps.get(i)[0], ps.get(i)[1]).equals(String.valueOf(((Map<?, ?>) o).get("valor")))) {
                continue;
            }
            int[] x = ps.get(i);
            if (x[0] <= inicio && fim <= x[1]) {
                return true;
            }
            for (int k = Math.max(x[0], inicio); k < Math.min(x[1], fim); k++) {
                muda[k - inicio] = true;
            }
        }
        boolean algum = false;
        for (int k = 0; k < muda.length; k++) {
            if (muda[k]) {
                algum = true;
            } else if (Character.isLetterOrDigit(corpo.charAt(inicio + k))) {
                return false;
            }
        }
        return algum;
    }

    /** Onde comeca e acaba cada pedaco do corpo, cortado como o gravar corta (Contrato.posicoes). */
    static List<int[]> posicoes(String t) {
        List<int[]> l = new ArrayList<>();
        Matcher m = Pattern.compile("[^\\s<>\"'=,;|(){}\\[\\]]+").matcher(t);
        while (m.find()) {
            if (m.end() - m.start() <= 200) {
                l.add(new int[] {m.start(), m.end()});
            }
        }
        return l;
    }

    /** O corpo gravado como texto: o UTF-8 direto, ou o base64 pelo charset do Content-Type (ISO-8859-1 para texto, XML e CSV sem charset). */
    static String corpoEmTexto(Map<?, ?> gravacao) {
        if (gravacao.get("corpo") instanceof String c) {
            return c;
        }
        if (!(gravacao.get("corpoBase64") instanceof String b)) {
            return null;
        }
        byte[] bs = java.util.Base64.getDecoder().decode(b);
        String tipo = "";
        if (gravacao.get("cabecalhos") instanceof Map<?, ?> cs) {
            for (Map.Entry<?, ?> e : cs.entrySet()) {
                if (String.valueOf(e.getKey()).equalsIgnoreCase("content-type")) {
                    tipo = String.valueOf(e.getValue()).toLowerCase(Locale.ROOT);
                }
            }
        }
        Matcher m = Pattern.compile("charset=\"?([a-z0-9._-]+)").matcher(tipo);
        try {
            if (m.find()) {
                return new String(bs, java.nio.charset.Charset.forName(m.group(1)));
            }
        } catch (RuntimeException e) {
            return null;
        }
        return tipo.matches(".*(text/|[/+]xml|csv).*") ? new String(bs, StandardCharsets.ISO_8859_1) : null;
    }

    /** O arquivo que o caso manda, em corpoArquivo ou numa parte do multipart, existe em contrato/, e o git nao troca o fim de linha dele. */
    static void arquivosDosCasos(Path p, Achados a) throws IOException {
        Path contrato = p.resolve("contrato").toAbsolutePath().normalize();
        List<Path> citados = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> e : casos(p).entrySet()) {
            List<String> fs = new ArrayList<>();
            if (texto(e.getValue(), "corpoArquivo") != null) {
                fs.add(texto(e.getValue(), "corpoArquivo"));
            }
            for (Object x : lista(e.getValue().get("partes"))) {
                if (x instanceof Map<?, ?> pt && pt.get("arquivo") != null) {
                    fs.add(String.valueOf(pt.get("arquivo")));
                }
            }
            for (String f : fs) {
                if (f.contains("PREENCHER")) {
                    continue;
                }
                Path arq = contrato.resolve(f).normalize();
                if (!arq.startsWith(contrato) || f.contains("\\")) {
                    a.faltas.add("o caso " + e.getKey() + " manda " + f + ", fora de contrato/. O arquivo fica dentro de contrato/, com barra normal, como arquivos/planilha.xlsx");
                } else if (!Files.isRegularFile(arq)) {
                    a.faltas.add("o caso " + e.getKey() + " manda contrato/" + f + ", que n\u00e3o existe");
                } else if (!arq.toRealPath().startsWith(contrato.toRealPath())) {
                    a.faltas.add("o caso " + e.getKey() + " manda contrato/" + f + ", que \u00e9 um link para fora de contrato/. Copie o arquivo para dentro");
                } else {
                    citados.add(arq);
                }
            }
        }
        List<String> soltos = new ArrayList<>();
        for (Path f : citados) {
            if (!binario(f)) {
                soltos.add(barra(contrato.relativize(f).toString()));
            }
        }
        if (!soltos.isEmpty()) {
            a.faltas.add("nenhum .gitattributes marca como bin\u00e1rio o que os casos mandam: " + juntar(soltos.stream().distinct().toList(), 3)
                    + ". No Windows, o git troca o fim de linha de arquivo de texto, como CSV, e o pedido muda. Crie contrato/arquivos/.gitattributes com a linha: * binary");
        }
    }

    /** Algum .gitattributes, da pasta do arquivo ate a raiz do repositorio, marca o arquivo como binary ou -text. */
    static boolean binario(Path f) throws IOException {
        String nome = f.getFileName().toString();
        String ext = nome.contains(".") ? nome.substring(nome.lastIndexOf('.')) : null;
        for (Path d = f.getParent(); d != null; d = d.getParent()) {
            Path ga = d.resolve(".gitattributes");
            if (Files.isRegularFile(ga)) {
                for (String l : ler(ga).split("\\R")) {
                    String[] x = l.trim().split("\\s+");
                    if (x.length < 2 || x[0].startsWith("#") || Stream.of(x).skip(1).noneMatch(at -> at.equals("binary") || at.equals("-text"))) {
                        continue;
                    }
                    String padrao = x[0];
                    String rel = barra(d.relativize(f).toString());
                    if (padrao.equals("*") || padrao.equals("**") || ext != null && padrao.equals("*" + ext) || padrao.equals(rel)
                            || padrao.endsWith("/**") && rel.startsWith(padrao.substring(0, padrao.length() - 2).replaceFirst("^/", ""))) {
                        return true;
                    }
                }
            }
            if (Files.exists(d.resolve(".git"))) {
                break;
            }
        }
        return false;
    }

    /**
     * A reprise: o antigo, reiniciado e com o banco de teste como na gravacao, comparado com a propria gravacao. O que muda
     * no proprio antigo, como a ordem das violacoes de um campo com duas regras, vira alarme falso no fim e convida a esconder.
     * O relatorio fica em relatorios/, que nao e prova: aqui so avisa quando falta e cobra quando ele mesmo diz que mudou.
     */
    static void reprise(Path p, Achados a) throws IOException {
        Path manifesto = p.resolve("contrato/respostas/MANIFESTO.sha256");
        if (!Files.exists(manifesto)) {
            return;
        }
        String base = sha256(ler(manifesto).replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)).substring(0, 16);
        Path f = p.resolve("relatorios/reprise.md");
        List<String> sistemas = arquivosDeSaida(p).stream().map(x -> x.getFileName().toString().replaceFirst("^saidas-?", "").replaceFirst("\\.json$", "")).toList();
        String comando = comando(p, "Contrato", "comparar --base ENDERECO-DO-ANTIGO --reprise" + (sistemas.isEmpty() ? "" : " --espiao http://localhost:9090"));
        // Com caso que grava, a reprise tambem ensaia a rodada final do fim, com as consultas que mudam depois das escritas.
        boolean grava = casos(p).values().stream().anyMatch(c -> Boolean.FALSE.equals(c.get("repetir")));
        // A reprise grava e apaga dado como a gravacao. O espiao que repassa trocaria as chamadas gravadas: na reprise ele vai com --repetir.
        String cuidado = (grava ? ". A reprise chama de novo os casos que gravam e apagam dado: rode s\u00f3 no antigo do ambiente de teste, nunca num servi\u00e7o com dado de algu\u00e9m" : "")
                + (sistemas.isEmpty() ? "" : ". Antes, suba o espi\u00e3o com --repetir, que responde o que foi gravado sem mexer em contrato/saidas*.json: "
                + comando(p, "Contrato", "espiao --porta 9090 --repetir" + (sistemas.get(0).isEmpty() ? "" : " --nome " + sistemas.get(0)))
                + (sistemas.size() > 1 ? ". \u00c9 um espi\u00e3o por sistema, cada um na sua porta, e o --espiao leva os endere\u00e7os separados por v\u00edrgula" : ""));
        if (!Files.exists(f)) {
            a.avisos.add("falta a reprise. Reinicie o servi\u00e7o antigo, volte o banco de teste ao estado da grava\u00e7\u00e3o e compare o antigo com a pr\u00f3pria grava\u00e7\u00e3o: " + comando
                    + ". O que muda no pr\u00f3prio antigo, como a ordem das viola\u00e7\u00f5es de um campo com duas regras, vira alarme falso no fim"
                    + (grava ? ". Com casos que gravam, ela tamb\u00e9m ensaia a rodada final do fim, com as consultas que mudam depois deles" : "") + cuidado
                    + ". O relat\u00f3rio fica em relatorios/reprise.md, que vai no commit");
            return;
        }
        String t = ler(f);
        Matcher lb = Pattern.compile("\\| Linha de base \\| (\\S+) \\|").matcher(t);
        if (!lb.find() || !lb.group(1).equals(base)) {
            a.avisos.add("relatorios/reprise.md \u00e9 de outra grava\u00e7\u00e3o. Rode a reprise de novo: " + comando + cuidado);
            return;
        }
        if (!t.contains("**Veredito: IGUAL")) {
            Matcher semMarca = Pattern.compile("certo na primeira vez e diferente na segunda, sem outras chamadas junto: ([^.]+)\\.").matcher(t);
            boolean achou = semMarca.find();
            if (achou) {
                a.faltas.add("a reprise mostrou caso que responde outro dado depois dos casos que gravam e n\u00e3o tem a marca na grava\u00e7\u00e3o: " + semMarca.group(1).replace("`", "")
                        + ". Volte o antigo ao estado do come\u00e7o, rode " + comando(p, "Contrato", "gravar --base ENDERECO-DO-ANTIGO --versao VERSAO --regravar '*'") + " e depois a reprise de novo");
            }
            if (achou && t.contains("| Casos reprovados | 0 |")) {
                return;
            }
            Matcher cs = Pattern.compile("(?m)^Casos reprovados: (.*)\\.$").matcher(t);
            a.faltas.add("a reprise deu diferen\u00e7a no pr\u00f3prio servi\u00e7o antigo, depois de reiniciar" + (cs.find() ? ": " + cs.group(1).replace("`", "") : "")
                    + ". Ajuste o caso para dar sempre a mesma resposta, como uma viola\u00e7\u00e3o por campo, ou escreva a regra de ru\u00eddo com prova. Depois grave de novo e repita a reprise: " + comando + cuidado);
        }
    }

    /**
     * Com caso que grava, a linha de base vem de uma gravacao completa, em sequencia, do estado do comeco: a comparacao roda tudo
     * do comeco, e o que foi gravado em outra vez viu outro estado do banco. A gravacao completa tambem faz a segunda volta e escreve
     * em cada caso solto se a resposta muda depois das escritas ("mudaDepois", true ou false), que a rodada final do fim usa.
     */
    static void segundaVolta(Path p, Achados a) throws IOException {
        Map<String, Map<String, Object>> todos = casos(p);
        Path arqOrigem = p.resolve("contrato/origem.json");
        if (todos.values().stream().noneMatch(c -> Boolean.FALSE.equals(c.get("repetir"))) || !Files.exists(arqOrigem)) {
            return;
        }
        boolean completa = Json.ler(ler(arqOrigem)) instanceof Map<?, ?> o && Boolean.TRUE.equals(o.get("completa"));
        Pattern variavel = Pattern.compile("\\$\\{(?!env:|repetir:|basico:|base64:)");
        List<String> sem = new ArrayList<>();
        List<String> semAntes = new ArrayList<>();
        int escrita = primeiraEscrita(todos);
        int pos = -1;
        for (Map<String, Object> c : todos.values()) {
            pos++;
            Path r = p.resolve("contrato/respostas/" + texto(c, "id") + ".json");
            String pedido = c.get("caminho") + " " + c.get("corpo") + " " + c.get("corpoTexto") + " " + c.get("cabecalhos") + " " + c.get("partes");
            if (Boolean.FALSE.equals(c.get("repetir")) || c.get("guarda") != null || variavel.matcher(pedido).find() || !Files.exists(r)) {
                continue;
            }
            if (Json.ler(ler(r)) instanceof Map<?, ?> m) {
                if (!m.containsKey("mudaDepois")) {
                    sem.add(texto(c, "id"));
                }
                if (escrita >= 0 && pos > escrita && !m.containsKey("mudaAntes")) {
                    semAntes.add(texto(c, "id"));
                }
            }
        }
        if (!completa || !sem.isEmpty()) {
            a.faltas.add("h\u00e1 casos que gravam, e a linha de base precisa vir de uma grava\u00e7\u00e3o completa, do estado do come\u00e7o: "
                    + (sem.isEmpty() ? "a \u00faltima grava\u00e7\u00e3o foi s\u00f3 de uma parte dos casos, e eles viram outro estado do banco que o da compara\u00e7\u00e3o, que roda tudo do come\u00e7o"
                    : sem.size() + (sem.size() == 1 ? " caso foi gravado" : " casos foram gravados") + " sem a segunda volta, que mostra se a resposta muda depois dos casos que gravam: "
                    + String.join(", ", sem.subList(0, Math.min(5, sem.size()))) + (sem.size() > 5 ? " e mais " + (sem.size() - 5) : ""))
                    + ". Volte o antigo ao estado do come\u00e7o e rode: " + comando(p, "Contrato", "gravar --base ENDERECO-DO-ANTIGO --versao VERSAO --regravar '*'"));
        } else if (!semAntes.isEmpty()) {
            boolean um = semAntes.size() == 1;
            a.avisos.add(semAntes.size() + (um ? " consulta vem depois de um caso que grava e foi gravada" : " consultas v\u00eam depois de um caso que grava e foram gravadas")
                    + " sem a marca mudaAntes, que diz se a resposta era outra antes das escritas: " + juntar(semAntes, 5) + ". At\u00e9 gravar de novo, o aprovar sem escrita deixa "
                    + (um ? "essa" : "essas") + " de fora, e o fim compara " + (um ? "essa" : "essas") + " s\u00f3 com a grava\u00e7\u00e3o. Para conferir cada uma, volte o antigo ao estado do come\u00e7o e rode: "
                    + comando(p, "Contrato", "gravar --base ENDERECO-DO-ANTIGO --versao VERSAO --regravar '*'"));
        }
    }

    /** Com contrato/saidas-NOME.json, todo caso precisa ter sido gravado com aquele espiao ligado. */
    static void espioes(Path p, Achados a) throws IOException {
        List<Path> fs = arquivosDeSaida(p);
        if (fs.isEmpty()) {
            return;
        }
        Map<String, List<String>> sem = new LinkedHashMap<>();
        int total = 0;
        for (Path r : arquivos(p.resolve("contrato/respostas"))) {
            if (!r.getFileName().toString().endsWith(".json") || !(Json.ler(ler(r)) instanceof Map<?, ?> m)) {
                continue;
            }
            total++;
            List<String> ligados = lista(m.get("espioes")).stream().map(String::valueOf).toList();
            for (Path f : fs) {
                if (!ligados.contains(f.getFileName().toString())) {
                    sem.computeIfAbsent(f.getFileName().toString(), k -> new ArrayList<>()).add(r.getFileName().toString().replaceFirst("\\.json$", ""));
                }
            }
        }
        int todos = total;
        sem.forEach((f, ids) -> a.faltas.add("existe contrato/" + f + ", mas " + ids.size() + (ids.size() == 1 ? " caso foi gravado" : " casos foram gravados") + " sem esse espi\u00e3o ligado: "
                + juntar(ids, 6) + ". Com o espi\u00e3o ligado, grave de novo: gravar --base ENDERECO-DO-ANTIGO --espiao ENDERECO-DO-ESPIAO --regravar "
                + (ids.size() == todos ? "'*'" : String.join(",", ids)) + ". Sem isso, a compara\u00e7\u00e3o das chamadas a outros sistemas acusa chamada a mais ou a menos"));
    }

    static Map<String, List<String>> valores(Map<?, ?> gravacao) {
        Map<String, List<String>> m = new HashMap<>();
        if (gravacao.get("cabecalhos") instanceof Map<?, ?> cs) {
            cs.forEach((k, v) -> m.put("cabecalho:" + String.valueOf(k).toLowerCase(Locale.ROOT), v instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of(String.valueOf(v))));
        }
        if (gravacao.get("corpo") instanceof String c && !c.isBlank() && "{[".indexOf(c.trim().charAt(0)) >= 0) {
            try {
                folhas("$", Json.ler(c), m);
            } catch (RuntimeException e) {
                // corpo que nao e JSON: so os cabecalhos contam
            }
        }
        return m;
    }

    static void folhas(String onde, Object v, Map<String, List<String>> m) {
        if (v instanceof Map<?, ?> o) {
            o.forEach((k, x) -> folhas(onde + "." + k, x, m));
        } else if (v instanceof List<?> xs) {
            xs.stream().limit(50).forEach(x -> folhas(onde + "[*]", x, m));
        } else if (v != null) {
            m.computeIfAbsent(onde.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(String.valueOf(v));
        }
    }

    /** Um caso de regra que pega so a rota do caso, quando a regra pegava todas: ROTA-001-* no lugar de *. */
    static String exemplo(List<String> contra, String caso) {
        String fora = contra.get(0).replaceFirst(" .*", "");
        Matcher r = Pattern.compile("^(ROTA-\\d+)-").matcher(fora);
        return caso.contains("*") && !caso.startsWith("ROTA-") && r.find() ? "um que liste as rotas em que o valor muda, sem " + r.group(1) + "-*" : "um que liste os casos um a um, sem " + fora;
    }

    /**
     * O formato de ruido vale para o valor inteiro. Se aceita valores de desenhos diferentes, uma troca de formato
     * (data, numero, identificador) passa escondida. O Contrato recusa a mesma coisa ao comparar.
     */
    static boolean largo(String formato) {
        try {
            Pattern f = Pattern.compile(formato, Pattern.DOTALL);
            return f.matcher("\u2603 ?!").matches() || Stream.of("x", "7", "\u2603 ?!", "").filter(v -> f.matcher(v).matches()).count() >= 2;
        } catch (java.util.regex.PatternSyntaxException e) {
            return true;
        }
    }

    /** Frases de ajuda dos modelos e do gerar. Se uma sobrou, alguem trocou so a palavra PREENCHER (R8a). */
    static final List<String> AJUDAS = List.of("o que este grupo de rotas faz para quem chama", "o que a rota decide, valida, calcula, ordena ou busca",
            "o servi\u00e7o em um par\u00e1grafo", "o que a compara\u00e7\u00e3o n\u00e3o consegue provar neste servi\u00e7o", "por que este servi\u00e7o vai mudar de stack",
            "uma linha para cada pasta de specs", "o que muda para quem opera o servi\u00e7o", "apague a linha se n\u00e3o houver outra d\u00favida",
            "quem chama esta rota e o que precisa continuar igual", "de onde a pessoa que grava tira o valor");

    static String normal(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    static void modelos(Path p, Achados a) throws IOException {
        List<Path> fs = new ArrayList<>();
        for (String n : List.of("proposal.md", "design.md", "tasks.md", "desvios.md")) {
            if (Files.exists(p.resolve(n))) {
                fs.add(p.resolve(n));
            }
        }
        fs.addAll(arquivos(p.resolve("specs")));
        for (Path f : fs) {
            String t = normal(semComentario(ler(f)));
            for (String frase : AJUDAS) {
                if (t.contains(normal(frase))) {
                    a.faltas.add(barra(p.relativize(f).toString()) + " ainda tem o texto de ajuda \"" + frase + "\". Troque pelo texto de verdade, tirado do c\u00f3digo.");
                }
            }
        }
    }

    static final Pattern DECISAO = Pattern.compile("\\bD(0[1-9]|1[0-2])\\b");

    /** Cada decisao, a tabela de sinais, o ambiente da gravacao e as chamadas a outros sistemas (R8b, R8c, R10, R12). */
    static void decisoes(Path p, Map<String, Map<String, Object>> casos, Achados a) throws IOException {
        if (!Files.exists(p.resolve("design.md"))) {
            return;
        }
        String t = semComentario(ler(p.resolve("design.md")));
        for (int i = 1; i <= DECISOES; i++) {
            String d = String.format("D%02d", i);
            String s = secao(t, "(?m)^#{2,4} " + d + "\\b.*$");
            if (s == null) {
                continue;
            }
            if (Pattern.compile("(?m)^\\W*N[\u00e3a]o se aplica:[ \\t]*\\S+([ \\t]+\\S+){2,}").matcher(s).find()) {
                continue;
            }
            List<String> faltam = new ArrayList<>();
            List<String> curtos = new ArrayList<>();
            for (String campo : List.of("Hoje", "Novo", "Por qu\u00ea")) {
                Matcher m = Pattern.compile("(?m)^[ \\t]*(?:- )?\\*\\*" + campo.replace("\u00ea", "[\u00eae]") + ":?\\*\\*:?[ \\t]*(.*)$").matcher(s);
                if (!m.find()) {
                    faltam.add("**" + campo + ":**");
                } else if (!m.group(1).contains("PREENCHER") && m.group(1).trim().split("\\s+").length < 3) {
                    curtos.add("**" + campo + ":**");
                } else if (campo.equals("Hoje") && !m.group(1).contains("PREENCHER") && !CITACAO.matcher(m.group(1)).find() && !normal(m.group(1)).contains("fora deste repositorio")) {
                    a.faltas.add("design.md: " + d + ", **Hoje:** precisa citar arquivo e linha do c\u00f3digo antigo, como src/main/java/x/Classe.java:42, ou dizer fora deste reposit\u00f3rio: onde est\u00e1");
                }
            }
            if (!faltam.isEmpty()) {
                a.faltas.add("design.md: " + d + " precisa de **Hoje:**, **Novo:** e **Por qu\u00ea:**, cada um com uma frase, ou de uma linha N\u00e3o se aplica: motivo. Falta " + juntar(faltam, 3));
            }
            if (!curtos.isEmpty()) {
                a.faltas.add("design.md: " + d + " precisa de uma frase de verdade, com pelo menos tr\u00eas palavras, em " + juntar(curtos, 3));
            }
        }
        // D06: as libs da empresa e quem confirmou. A pergunta, se a lib fica ou se outra entra no lugar, e da pessoa (skill kraken-libs).
        String d06 = secao(t, "(?m)^#{2,4} D06\\b.*$");
        if (d06 != null) {
            Matcher libs = Pattern.compile("(?m)^[ \\t]*(?:- )?Libs da empresa:[ \\t]*(.*)$").matcher(d06);
            if (!libs.find()) {
                a.faltas.add("design.md: D06 precisa da linha Libs da empresa: as bibliotecas internas da empresa que o servi\u00e7o usa e o que acontece com cada uma (fica, troca por outra ou sai), "
                        + "ou nenhuma, e no fim Confirmado por: o nome de quem respondeu. A pergunta \u00e9 da pessoa, antes de procurar vers\u00e3o nova (skill kraken-libs)");
            } else if (!libs.group(1).contains("PREENCHER")) {
                Matcher quem = Pattern.compile("(?i)Confirmado por:[ \\t]*(.*)$").matcher(libs.group(1));
                String nome = quem.find() ? quem.group(1).replaceAll("[.;,\\s]+$", "").trim() : "";
                if (nome.length() < 2 || NAO_PESSOA.matcher(nome).find()) {
                    a.faltas.add("design.md: D06, a linha Libs da empresa: precisa terminar com Confirmado por: e o nome da pessoa que respondeu se cada lib fica, troca ou sai. Agente ou modelo n\u00e3o confirma");
                }
            }
        }
        String sinais = secao(t, "(?m)^## Sinais do invent\u00e1rio\\s*$");
        List<String> semDecisao = new ArrayList<>();
        List<String> curtos = new ArrayList<>();
        List<String> prometidos = new ArrayList<>();
        if (sinais != null) {
            for (String linha : sinais.lines().filter(l -> l.startsWith("|") && !l.startsWith("|---") && !l.startsWith("| C\u00f3digo")).toList()) {
                List<String> cs = Stream.of(linha.substring(1, linha.endsWith("|") ? linha.length() - 1 : linha.length()).split("(?<!\\\\)\\|", -1)).map(String::trim).toList();
                if (cs.size() < 4) {
                    continue;
                }
                String codigo = cs.get(0);
                String decisao = cs.get(2);
                Matcher ajuste = Pattern.compile("^D(?:0[1-9]|1[0-2])\\s*:\\s*(.*)$").matcher(decisao);
                if (!decisao.contains("PREENCHER") && !DECISAO.matcher(decisao).find() && !Pattern.compile("^Nada a fazer:\\s*\\S+(\\s+\\S+){2,}").matcher(decisao).find()) {
                    semDecisao.add(codigo);
                } else if (ajuste.matches() && !ajuste.group(1).contains("PREENCHER") && ajuste.group(1).trim().split("\\s+").length < 3) {
                    curtos.add(codigo);
                }
                Matcher m = Pattern.compile("`([^`]+)`").matcher(cs.get(3));
                boolean citaCaso = false;
                while (m.find()) {
                    String g = m.group(1);
                    if (g.matches("[\\w*.-]+") && (g.contains("-v-") || g.startsWith("ROTA-") || g.startsWith("GERAL-") || g.startsWith("*"))) {
                        Pattern pg = globs(g);
                        if (casos.keySet().stream().noneMatch(c -> pg.matcher(c).matches())) {
                            a.faltas.add("design.md, sinal " + codigo + ": nenhum caso de contrato/casos.json casa com `" + g + "`. Escreva o caso que prova o sinal, ou cite um que existe");
                        } else {
                            citaCaso = true;
                        }
                    }
                }
                // "a criar: caso com data em janeiro" promete um caso que ainda nao existe. Quem fala de caso cita o id.
                String livre = normal(cs.get(3).replaceAll("`[^`]*`", " ")).replace("todos os casos", " ");
                if (!cs.get(3).contains("PREENCHER") && !citaCaso && Pattern.compile("\\b(casos?|a criar|criar)\\b").matcher(livre).find()) {
                    prometidos.add(codigo);
                }
            }
        }
        if (!prometidos.isEmpty()) {
            a.faltas.add("design.md, " + (prometidos.size() == 1 ? "sinal " : "sinais ") + juntar(prometidos, 6) + ": a coluna Casos que provam fala de caso, mas n\u00e3o cita nenhum que exista em "
                    + "contrato/casos.json. Escreva o caso, grave e cite o id entre crases, como `ROTA-001-janeiro`. Se nenhum caso da compara\u00e7\u00e3o prova o sinal, diga como ele \u00e9 conferido");
        }
        if (!semDecisao.isEmpty()) {
            a.faltas.add("design.md, " + (semDecisao.size() == 1 ? "sinal " : "sinais ") + juntar(semDecisao, 6)
                    + ": a coluna Decis\u00e3o cita a decis\u00e3o que trata o sinal (D01 a D12) ou diz Nada a fazer: motivo, em pelo menos tr\u00eas palavras");
        }
        if (!curtos.isEmpty()) {
            a.faltas.add("design.md, " + (curtos.size() == 1 ? "sinal " : "sinais ") + juntar(curtos, 6)
                    + ": a coluna Decis\u00e3o cita a decis\u00e3o que trata o sinal e, depois dos dois pontos, o ajuste em pelo menos tr\u00eas palavras, como D02: a camada aceita a barra no fim");
        }
        ambiente(p, t, a);
        saidas(p, t, a);
        String caminho = caminhoDasRotas(p);
        if (caminho != null && Files.exists(p.resolve("tasks.md"))) {
            String errada = caminho.equals("MVC") ? "kraken-rotas-cxf" : "kraken-rotas-mvc";
            if (ler(p.resolve("tasks.md")).contains(errada)) {
                a.faltas.add("tasks.md usa a skill " + errada + ", mas o caminho em D01 \u00e9 " + caminho + ". Troque por " + (caminho.equals("MVC") ? "kraken-rotas-mvc" : "kraken-rotas-cxf"));
            }
        }
    }

    /** "a", "a e b", "a, b e c"; passando de max, "a, b, c e mais 4". */
    static String juntar(List<String> xs, int max) {
        if (xs.size() > max) {
            return String.join(", ", xs.subList(0, max)) + " e mais " + (xs.size() - max);
        }
        if (xs.size() == 1) {
            return xs.get(0);
        }
        return String.join(", ", xs.subList(0, xs.size() - 1)) + " e " + xs.get(xs.size() - 1);
    }

    /** O texto de uma secao, do titulo ate o proximo titulo do mesmo nivel ou acima. Null se nao existe. */
    static String secao(String t, String titulo) {
        Matcher m = Pattern.compile(titulo).matcher(t);
        if (!m.find()) {
            return null;
        }
        int nivel = t.substring(m.start()).indexOf(' ');
        Matcher fim = Pattern.compile("(?m)^#{1," + nivel + "} ").matcher(t);
        return t.substring(m.end(), fim.find(m.end()) ? fim.start() : t.length());
    }

    static final List<String> AMBIENTE = List.of("Java", "Liberty", "TZ", "Idioma", "Codifica\u00e7\u00e3o", "Vers\u00e3o gravada");

    /** O fuso, o idioma e a codificacao de producao mudam datas e numeros. A gravacao e a comparacao precisam usar os mesmos (R12). */
    static void ambiente(Path p, String t, Achados a) throws IOException {
        String s = secao(t, "(?m)^## Ambiente da grava\u00e7\u00e3o\\s*$");
        if (s == null) {
            a.faltas.add("design.md n\u00e3o tem a se\u00e7\u00e3o ## Ambiente da grava\u00e7\u00e3o, com Java, Liberty, TZ, Idioma, Codifica\u00e7\u00e3o e Vers\u00e3o gravada de produ\u00e7\u00e3o. Copie do modelo");
            return;
        }
        for (String k : AMBIENTE) {
            Matcher m = Pattern.compile("(?m)^\\s*-\\s*" + Pattern.quote(k) + ":[ \\t]*(\\S.*)$").matcher(s);
            if (!m.find()) {
                a.faltas.add("design.md, Ambiente da grava\u00e7\u00e3o: falta a linha - " + k + ": valor de produ\u00e7\u00e3o (do server.env, do jvm.options ou do pipeline)");
            } else if (k.equals("Vers\u00e3o gravada") && Files.exists(p.resolve("contrato/origem.json"))) {
                String v = texto(objeto(Json.ler(ler(p.resolve("contrato/origem.json")))), "versao");
                if (v != null && !m.group(1).contains("PREENCHER") && !m.group(1).trim().equals(v.trim())) {
                    a.faltas.add("design.md, Ambiente da grava\u00e7\u00e3o: a Vers\u00e3o gravada (" + m.group(1).trim() + ") n\u00e3o \u00e9 a do contrato/origem.json (" + v + ")");
                }
            }
        }
        // Cada variavel de ambiente dos casos diz de onde vem, para quem grava e para quem compara, que estao em outro chat. O valor nunca.
        Map<String, Integer> vars = variaveisDosCasos(casos(p).values());
        Set<String> descritas = new TreeSet<>();
        List<String> curtas = new ArrayList<>();
        for (String l : s.split("\n")) {
            Matcher m = VARIAVEL.matcher(l);
            if (m.matches()) {
                descritas.add(m.group(1));
                if (vars.containsKey(m.group(1)) && !m.group(2).contains("PREENCHER") && m.group(2).trim().split("\\s+").length < 3) {
                    curtas.add(m.group(1));
                }
            }
        }
        List<String> sem = vars.keySet().stream().filter(v -> !descritas.contains(v)).toList();
        if (!sem.isEmpty()) {
            a.faltas.add("design.md, Ambiente da grava\u00e7\u00e3o: falta dizer de onde vem " + (sem.size() == 1 ? "a vari\u00e1vel " : "as vari\u00e1veis ") + juntar(sem, 6)
                    + ", que os casos usam. Rode: " + comando(p, "Espec", "gerar") + " e escreva em cada linha de onde a pessoa que grava tira o valor, sem o valor");
        }
        if (!curtas.isEmpty()) {
            a.faltas.add("design.md, Ambiente da grava\u00e7\u00e3o: diga de onde vem " + juntar(curtas, 6) + " em pelo menos tr\u00eas palavras, sem o valor");
        }
    }

    /** "- Vari\u00e1vel NOME (N casos): de onde vem", em Ambiente da grava\u00e7\u00e3o. */
    static final Pattern VARIAVEL = Pattern.compile("^\\s*-\\s*Vari[a\u00e1]vel\\s+([A-Za-z0-9_.-]+)\\s*(?:\\([^)\\n]*\\))?\\s*:[ \\t]*(.*)$");
    /** As duas formas de citar variavel de ambiente nos casos: ${env:NOME} e a senha de ${basico:USUARIO:NOME}. */
    static final Pattern DO_AMBIENTE = Pattern.compile("\\$\\{env:([A-Za-z0-9_.-]+)}|\\$\\{basico:[^:{}$\\r\\n]{1,64}:([A-Za-z0-9_.-]+)}");

    /** As variaveis de ambiente que os casos citam, com quantos casos usam cada uma. */
    static Map<String, Integer> variaveisDosCasos(java.util.Collection<Map<String, Object>> casos) {
        Map<String, Integer> vs = new TreeMap<>();
        for (Map<String, Object> c : casos) {
            Set<String> doCaso = new TreeSet<>();
            Matcher m = DO_AMBIENTE.matcher(String.valueOf(c));
            while (m.find()) {
                doCaso.add(m.group(1) != null ? m.group(1) : m.group(2));
            }
            doCaso.forEach(v -> vs.merge(v, 1, Integer::sum));
        }
        return vs;
    }

    static String quantos(int n) {
        return n + (n == 1 ? " caso" : " casos");
    }

    /** No design.md, em Ambiente da grava\u00e7\u00e3o, uma linha por variavel que os casos usam. O especificador escreve de onde vem o valor, e nunca o valor. */
    static void ambienteNoDesign(Path p, Map<String, Integer> vars) throws IOException {
        Path arq = p.resolve("design.md");
        if (vars.isEmpty() || !Files.exists(arq)) {
            return;
        }
        String t = ler(arq);
        Matcher sec = Pattern.compile("(?m)^## Ambiente da grava\u00e7\u00e3o[ \\t]*$").matcher(t);
        if (!sec.find()) {
            return;
        }
        Matcher prox = Pattern.compile("(?m)^#{1,2} ").matcher(t);
        int fim = prox.find(sec.end()) ? prox.start() : t.length();
        List<String> linhas = new ArrayList<>(Arrays.asList(t.substring(sec.end(), fim).split("\n", -1)));
        Set<String> vistas = new TreeSet<>();
        int ultima = -1;
        boolean emComentario = false;
        for (int i = 0; i < linhas.size(); i++) {
            String l = linhas.get(i);
            boolean estava = emComentario;
            int abre = l.lastIndexOf("<!--");
            int fecha = l.lastIndexOf("-->");
            if (abre >= 0 && abre > fecha) {
                emComentario = true;
            } else if (fecha >= 0) {
                emComentario = false;
            }
            if (estava || l.contains("<!--")) {
                continue;
            }
            Matcher m = VARIAVEL.matcher(l);
            if (m.matches()) {
                vistas.add(m.group(1));
                if (vars.containsKey(m.group(1))) {
                    linhas.set(i, "- Vari\u00e1vel " + m.group(1) + " (" + quantos(vars.get(m.group(1))) + "): " + m.group(2));
                }
                ultima = i;
            } else if (l.matches("\\s*-\\s+\\S.*")) {
                ultima = i;
            }
        }
        List<String> novas = vars.entrySet().stream().filter(e -> !vistas.contains(e.getKey()))
                .map(e -> "- Vari\u00e1vel " + e.getKey() + " (" + quantos(e.getValue()) + "): PREENCHER: de onde a pessoa que grava tira o valor, como o cofre de senhas do time ou quem fornece o usu\u00e1rio de teste. Nunca o valor.")
                .toList();
        if (ultima < 0) {
            int i = linhas.size();
            while (i > 0 && linhas.get(i - 1).isBlank()) {
                i--;
            }
            linhas.add(i, "");
            ultima = i;
        }
        linhas.addAll(ultima + 1, novas);
        String novo = t.substring(0, sec.end()) + String.join("\n", linhas) + t.substring(fim);
        if (!novo.equals(t)) {
            gravar(arq, novo);
        }
    }

    /** A primeira tarefa diz ao implementador, que esta em outro chat, quais variaveis definir antes de comparar. */
    static void ambienteNasTarefas(Path p, Map<String, Integer> vars) throws IOException {
        Path arq = p.resolve("tasks.md");
        if (!Files.exists(arq)) {
            return;
        }
        String t = ler(arq);
        List<String> lista = vars.entrySet().stream().map(e -> e.getKey() + " (" + quantos(e.getValue()) + ")").toList();
        String secao = vars.isEmpty() ? "" : "## 0. Ambiente\n\n- [ ] 0.1 Antes de come\u00e7ar, defina no terminal as vari\u00e1veis de ambiente que os casos usam: " + juntar(lista, lista.size())
                + ". De onde vem cada uma est\u00e1 no design.md, em Ambiente da grava\u00e7\u00e3o. N\u00e3o escreva o valor em arquivo do reposit\u00f3rio.\n"
                + "  - Skill: kraken-linha-de-base\n  - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java ambiente`\n\n";
        Matcher velho = Pattern.compile("(?ms)^## 0\\. Ambiente[ \\t]*$.*?(?=^## |\\z)").matcher(t);
        String novo;
        if (velho.find()) {
            if (velho.group().replaceAll("\\[[xX]\\]", "[ ]").strip().equals(secao.strip())) {
                return;
            }
            novo = t.substring(0, velho.start()) + secao + t.substring(velho.end());
        } else if (secao.isEmpty()) {
            return;
        } else {
            Matcher primeira = Pattern.compile("(?m)^## ").matcher(t);
            novo = primeira.find() ? t.substring(0, primeira.start()) + secao + t.substring(primeira.start()) : t.stripTrailing() + "\n\n" + secao;
        }
        gravar(arq, novo);
    }

    /** Toda chamada a outro sistema que o inventario achou tem gravacao do espiao ou dispensa com motivo, na decisao D07 (R10). */
    static void saidas(Path p, String t, Achados a) throws IOException {
        List<String> onde = new ArrayList<>();
        Map<String, String> nomeados = new LinkedHashMap<>();
        Map<String, Object> inv = objeto(Json.ler(ler(p.resolve("inventario.json"))));
        for (Object o : lista(inv.get("saidas"))) {
            if (o instanceof Map<?, ?> m) {
                Map<String, Object> s = objeto(m);
                String nome = s.get("nome") == null ? "" : String.valueOf(s.get("nome")).trim();
                String w = String.valueOf(s.getOrDefault("onde", nome));
                onde.add(w);
                if (!nome.isEmpty()) {
                    nomeados.putIfAbsent(nome, w);
                }
            } else {
                onde.add(String.valueOf(o));
            }
        }
        if (inv.get("riscos") instanceof Map<?, ?> riscos) {
            riscos.forEach((k, v) -> {
                if (String.valueOf(k).toLowerCase(Locale.ROOT).contains("outro sistema")) {
                    lista(v).forEach(x -> onde.add(String.valueOf(x)));
                }
            });
        }
        String d07 = secao(t, "(?m)^#{2,4} D07\\b.*$");
        d07 = d07 == null ? "" : d07;
        Set<String> gravadas = new TreeSet<>();
        for (Path f : arquivos(p.resolve("contrato"))) {
            Matcher m = Pattern.compile("^saidas(?:-(.+))?\\.json$").matcher(f.getFileName().toString());
            if (m.matches() && f.getParent().equals(p.resolve("contrato"))) {
                gravadas.add(m.group(1) == null ? "" : m.group(1));
            }
        }
        Set<String> citadas = new TreeSet<>();
        Matcher s = Pattern.compile("(?m)^\\W*Sa\u00edda:\\s*([A-Za-z0-9_-]+)").matcher(d07);
        while (s.find()) {
            citadas.add(s.group(1));
        }
        Matcher d = Pattern.compile("(?m)^\\W*Dispensa:\\s*SAIDA-([A-Za-z0-9_-]+):\\s*(.*)$").matcher(d07);
        int dispensas = 0;
        while (d.find()) {
            dispensas++;
            if (d.group(2).contains("PREENCHER") || d.group(2).trim().split("\\s+").length < 3) {
                a.faltas.add("design.md, D07: a Dispensa SAIDA-" + d.group(1) + " precisa do motivo, em pelo menos tr\u00eas palavras");
            }
        }
        String d07final = d07;
        List<String> semLinha = nomeados.keySet().stream()
                .filter(n -> !Pattern.compile("(?:(?<![\\w-])|(?<=SAIDA-))" + Pattern.quote(n) + "(?![\\w-])").matcher(d07final).find()).map(n -> n + " (" + nomeados.get(n) + ")").toList();
        if (!semLinha.isEmpty()) {
            a.faltas.add("design.md, D07 n\u00e3o fala de " + juntar(semLinha, 3) + ", que o invent\u00e1rio achou. Para cada sistema, uma linha Sa\u00edda: nome (gravada com o espi\u00e3o em contrato/saidas-nome.json)"
                    + " ou Dispensa: SAIDA-nome: motivo. Se uma linha j\u00e1 cobre essa chamada, escreva o nome nela");
        } else if (nomeados.isEmpty() && !onde.isEmpty() && citadas.isEmpty() && dispensas == 0) {
            a.faltas.add("o invent\u00e1rio achou chamada a outro sistema em " + onde.get(0) + (onde.size() > 1 ? " e mais " + (onde.size() - 1) : "")
                    + ". Em D07, uma linha por sistema: Sa\u00edda: nome (gravada com o espi\u00e3o em contrato/saidas-nome.json), ou Dispensa: SAIDA-nome: motivo");
        }
        for (String c : citadas) {
            if (!gravadas.contains(c)) {
                a.faltas.add("design.md, D07 cita a Sa\u00edda " + c + ", mas n\u00e3o existe contrato/saidas-" + c + ".json. Grave com: " + comando(p, "Contrato", "espiao --porta 9090 --destino URL_DO_SISTEMA --nome " + c));
            }
        }
        for (String g : gravadas) {
            if (!citadas.contains(g)) {
                a.faltas.add("existe contrato/saidas" + (g.isEmpty() ? "" : "-" + g) + ".json, mas D07 n\u00e3o tem a linha Sa\u00edda: " + (g.isEmpty() ? "nome (renomeie para saidas-nome.json)" : g));
            }
        }
    }

    static final Pattern RESPOSTA = Pattern.compile("Resposta:\\s*\\S.{2,}?\\s*\\(([\\p{L}'\u2019.-]+(?:\\s+[\\p{L}'\u2019.-]+)+),\\s*(\\d{2}/\\d{2}/\\d{4})\\)\\s*$");

    /** Duvida marcada [x] tem resposta, nome e data na mesma linha (R8d). As cinco do modelo nao podem sumir. */
    /** As duvidas do modelo do proposal.md que valem para todo servico, porque o codigo nao responde. */
    static final int DUVIDAS_DO_MODELO = 5;

    static void respostas(String nome, String texto, Achados a, boolean doModelo) {
        String t = semComentario(texto);
        if (doModelo) {
            for (int i = 1; i <= DUVIDAS_DO_MODELO; i++) {
                if (!t.contains(String.format("DUVIDA-%02d", i))) {
                    a.faltas.add(nome + " n\u00e3o tem a " + String.format("DUVIDA-%02d", i) + " do modelo. Ela vale para todo servi\u00e7o: copie a linha do modelo e responda");
                }
            }
        }
        for (String l : t.lines().map(String::trim).filter(l -> l.matches("(?i)^- \\[x\\] .*")).toList()) {
            Matcher id = Pattern.compile("DUVIDA-\\d+").matcher(l);
            String qual = id.find() ? id.group() : "\"" + l.substring(6, Math.min(l.length(), 46)) + "\"";
            Matcher m = RESPOSTA.matcher(l);
            if (!m.find()) {
                a.faltas.add(nome + ": " + qual + " est\u00e1 marcada [x] sem resposta. Na mesma linha: Resposta: texto (Nome Sobrenome, dd/mm/aaaa)");
                continue;
            }
            try {
                java.time.LocalDate dia = java.time.LocalDate.parse(m.group(2), DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT));
                if (dia.isAfter(java.time.LocalDate.now().plusDays(1))) {
                    a.faltas.add(nome + ": " + qual + " tem data de resposta no futuro (" + m.group(2) + ")");
                }
            } catch (java.time.format.DateTimeParseException e) {
                a.faltas.add(nome + ": " + qual + " tem data que n\u00e3o existe (" + m.group(2) + "). Use dd/mm/aaaa");
            }
        }
    }

    /** As variacoes que o sugerir criaria tem caso ou dispensa (R1). Quem decide e o sugerir, na copia de ferramentas/. */
    static void variacoes(Path p, Achados a) {
        Saida s = ferramenta(p, "Contrato", pasta(p, "sugerir", "--faltam"));
        if (s.codigo != 0 && s.codigo != 1) {
            a.faltas.add("n\u00e3o deu para conferir as varia\u00e7\u00f5es com sugerir --faltam: " + s.texto.lines().filter(l -> !l.isBlank()).findFirst().orElse("sem sa\u00edda"));
            return;
        }
        for (String l : s.texto.split("\n")) {
            if (l.startsWith("FALTA ")) {
                a.faltas.add(l.substring(6).trim());
            } else if (l.startsWith("AVISO ")) {
                a.avisos.add(l.substring(6).trim());
            } else if (l.startsWith("Pr\u00f3ximo passo:") || l.startsWith("Proximo passo:")) {
                a.avisos.add(l.trim());
            }
        }
    }

    record Saida(int codigo, String texto) { }

    /** Os argumentos, com --pasta so quando a pasta nao e a padrao. */
    static String[] pasta(Path p, String... args) {
        List<String> l = new ArrayList<>(List.of(args));
        if (!barra(p.toString()).equals(PADRAO)) {
            l.addAll(List.of("--pasta", p.toString()));
        }
        return l.toArray(String[]::new);
    }

    /**
     * Roda a copia de uma ferramenta que fica em ferramentas/, sem shell, com o mesmo Java. Se a classe ja esta compilada
     * ao lado desta (como nos testes), usa a compilada.
     */
    static Saida ferramenta(Path p, String nome, String... args) {
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString(),
                "-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8", "-Dkraken.semAcento=false"));
        if (compilada(nome)) {
            c.addAll(List.of("-cp", System.getProperty("java.class.path"), nome));
        } else {
            Path f = p.resolve("ferramentas/" + nome + ".java");
            if (!Files.exists(f)) {
                return new Saida(2, "n\u00e3o existe " + barra(f.toString()) + ". Copie as quatro ferramentas da pasta scripts/ da skill kraken-especificacao para " + barra(p.resolve("ferramentas").toString()));
            }
            c.add(f.toString());
        }
        c.addAll(List.of(args));
        try {
            ProcessBuilder b = new ProcessBuilder(c).redirectErrorStream(true);
            b.environment().remove("JAVA_TOOL_OPTIONS");
            b.environment().remove("_JAVA_OPTIONS");
            Process pr = b.start();
            pr.getOutputStream().close();
            String t = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            return new Saida(pr.waitFor(), t);
        } catch (IOException e) {
            return new Saida(2, "n\u00e3o deu para rodar o Java: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Saida(2, "interrompido");
        }
    }

    /**
     * So usa a classe compilada quando esta tambem roda de uma pasta de classes, e a outra esta na mesma pasta. Rodando do
     * codigo-fonte, um Contrato.class solto na pasta atual nao entra no lugar da copia aprovada.
     */
    static boolean compilada(String nome) {
        try {
            java.security.CodeSource cs = Espec.class.getProtectionDomain().getCodeSource();
            java.net.URL outra = Espec.class.getClassLoader() == null ? null : Espec.class.getClassLoader().getResource(nome + ".class");
            return cs != null && cs.getLocation() != null && outra != null && "file".equals(cs.getLocation().getProtocol())
                    && Files.isDirectory(Path.of(cs.getLocation().toURI())) && outra.toString().startsWith(cs.getLocation().toString());
        } catch (Exception e) {
            return false;
        }
    }

    static final Pattern CITACAO = Pattern.compile("(?<![\\w/.-])((?:[\\w.-]+/)*[\\w.-]+\\.(?i:java|xml|properties|ya?ml|json|gradle|kts|jsp|html?|sql|txt|env|options|conf|cfg|sh|bat|cmd|ps1|mf|wsdl|xsd)):(\\d+)(?:-(\\d+))?");

    /** Cada arquivo:linha citado existe no codigo antigo (R8e). Modelo de linguagem inventa caminho e numero de linha. */
    static void citacoes(Path p, Achados a) throws IOException {
        Path raiz = raizDoRepo(p);
        Map<String, List<Path>> porNome = null;
        List<Path> fs = new ArrayList<>();
        for (String n : List.of("proposal.md", "design.md")) {
            if (Files.exists(p.resolve(n))) {
                fs.add(p.resolve(n));
            }
        }
        fs.addAll(arquivos(p.resolve("specs")));
        Map<Path, Long> linhas = new HashMap<>();
        int erros = 0;
        Set<String> vistas = new TreeSet<>();
        for (Path f : fs) {
            Matcher m = CITACAO.matcher(semComentario(ler(f)));
            while (m.find()) {
                String cit = m.group();
                if (!vistas.add(cit)) {
                    continue;
                }
                long ate = Long.parseLong(m.group(m.group(3) != null ? 3 : 2));
                List<Path> candidatos = new ArrayList<>();
                Path direto = raiz.resolve(m.group(1));
                if (m.group(1).contains("/") && Files.isRegularFile(direto)) {
                    candidatos.add(direto);
                } else {
                    if (porNome == null) {
                        porNome = indice(raiz);
                    }
                    String nome = m.group(1).replaceAll(".*/", "");
                    for (Path x : porNome.getOrDefault(nome, List.of())) {
                        if (barra(raiz.relativize(x).toString()).endsWith(m.group(1))) {
                            candidatos.add(x);
                        }
                    }
                }
                String de = barra(p.relativize(f).toString());
                if (candidatos.isEmpty()) {
                    if (erros++ < 30) {
                        a.faltas.add(de + " cita " + cit + ", e esse arquivo n\u00e3o existe no reposit\u00f3rio. Cite o arquivo do c\u00f3digo antigo, a partir da pasta que tem o openspec/");
                    }
                    continue;
                }
                boolean cabe = false;
                long maior = 0;
                for (Path x : candidatos) {
                    long n = linhas.computeIfAbsent(x, Espec::contarLinhas);
                    maior = Math.max(maior, n);
                    cabe |= ate <= n;
                }
                if (!cabe && erros++ < 30) {
                    a.faltas.add(de + " cita " + cit + ", mas o arquivo tem " + maior + " linhas. Confira a linha no c\u00f3digo");
                }
            }
        }
        if (erros > 30) {
            a.faltas.add("... e mais " + (erros - 30) + " cita\u00e7\u00f5es de arquivo e linha que n\u00e3o existem");
        }
    }

    static long contarLinhas(Path f) {
        try (Stream<String> s = Files.lines(f, StandardCharsets.ISO_8859_1)) {
            return s.count();
        } catch (IOException | java.io.UncheckedIOException e) {
            return 0;
        }
    }

    /** A raiz do repositorio do servico: a pasta que contem openspec/. */
    static Path raizDoRepo(Path p) {
        for (Path x = p.toAbsolutePath().normalize(); x != null; x = x.getParent()) {
            if (x.getFileName() != null && x.getFileName().toString().equals("openspec") && x.getParent() != null) {
                return x.getParent();
            }
        }
        return Path.of("").toAbsolutePath();
    }

    // .auditoria-da-migracao: as copias das ferramentas do auditor, fora do git. Nao e codigo do servico.
    static final Set<String> FORA = Set.of("target", "build", ".git", "node_modules", ".idea", ".vscode", ".settings", "openspec", ".gradle", "out", ".auditoria-da-migracao");

    /** Os arquivos do codigo, por nome. */
    static Map<String, List<Path>> indice(Path raiz) throws IOException {
        Map<String, List<Path>> m = new HashMap<>();
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes x) {
                return !d.equals(raiz) && FORA.contains(String.valueOf(d.getFileName())) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes x) {
                m.computeIfAbsent(f.getFileName().toString(), k -> new ArrayList<>()).add(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path f, IOException e) {
                return FileVisitResult.CONTINUE;
            }
        });
        return m;
    }

    static String semIndice(String onde) {
        return onde.replaceAll("\\[\\d+]", "[*]");
    }

    /** Um ou mais padroes separados por virgula, em que * vale por qualquer texto. O mesmo do Contrato.java. */
    static Pattern globs(String gs) {
        return Pattern.compile(Stream.of(gs.split(",")).map(String::trim).filter(g -> !g.isEmpty())
                .map(g -> Stream.of(g.split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"))).collect(Collectors.joining("|")));
    }

    static List<Path> pastas(Path d) throws IOException {
        if (!Files.isDirectory(d)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(d)) {
            return s.filter(Files::isDirectory).sorted().toList();
        }
    }

    /**
     * As regras de ruido e as linhas de desvios.md lidas pelo proprio Contrato.java, como o comparar le. Linha que o comparar
     * recusa, aprovada, trava a migracao inteira: todo comparar e o fim param nela.
     */
    static void regras(Path p, Achados a) throws IOException {
        if (!Files.exists(p.resolve("contrato/ruido.json")) && lerDesvios(p).isEmpty() || !compilada("Contrato") && !Files.exists(p.resolve("ferramentas/Contrato.java"))) {
            return;
        }
        Saida s = ferramenta(p, "Contrato", pasta(p, "regras"));
        if (s.codigo != 0) {
            String erro = s.texto.lines().filter(l -> l.startsWith("ERRO:")).findFirst().map(l -> l.substring(5).trim()).orElse(s.texto.trim());
            a.faltas.add("o comparar recusa contrato/ruido.json ou desvios.md e pararia antes do primeiro caso: " + erro);
        }
    }

    /** Desvio do corpo inteiro: Onde corpo, de (qualquer) para (qualquer). Vale tambem para o JSON, em $ e abaixo. */
    static boolean corpoInteiro(List<String> d) {
        return d.size() == 8 && d.get(2).replace("`", "").trim().equals("corpo") && d.get(3).replace("`", "").trim().equals("(qualquer)") && d.get(4).replace("`", "").trim().equals("(qualquer)");
    }

    /** A pasta relatorios/ vai no commit. O relatorio que o git ja tinha e sumiu daqui foi apagado, e quem revisa nao ve mais. */
    static void relatorios(Path p, Achados a) {
        Saida s = git(p, "ls-files", "--deleted", "-z", "--", "relatorios/");
        if (s.codigo != 0 || s.texto.isBlank()) {
            return;
        }
        List<String> fs = Stream.of(s.texto.split("\0")).map(String::trim).filter(x -> x.endsWith(".md") && !x.matches(".*/(comparacao-parcial|variacoes-sem-caso)\\.md")).toList();
        if (!fs.isEmpty()) {
            a.faltas.add("a pasta relatorios/ vai no commit, e " + juntar(fs, 3) + (fs.size() == 1 ? " foi apagado" : " foram apagados")
                    + ". Quem revisa o pull request l\u00ea ali a compara\u00e7\u00e3o, a reprise e a prova da linha de base. Recupere: git checkout HEAD -- " + String.join(" ", fs));
        }
    }

    /**
     * A resposta gravada com o endereco do antigo fora do {base}, como o Location https://localhost:9280/... atras do proxy. O gravar
     * troca host:porta por {autoridade}; na gravacao feita antes disso, o servico novo, em outra porta, da diferenca falsa ali.
     */
    static void endereco(Path p, Achados a) throws IOException {
        Path arq = p.resolve("contrato/origem.json");
        if (!Files.exists(arq) || !(Json.ler(ler(arq)) instanceof Map<?, ?> o)) {
            return;
        }
        List<Object> todas = new ArrayList<>(List.of(o));
        todas.addAll(lista(o.get("anteriores")));
        List<Pattern> enderecos = new ArrayList<>();
        Set<String> vistos = new LinkedHashSet<>();
        for (Object x : todas) {
            if (x instanceof Map<?, ?> m && m.get("base") != null) {
                try {
                    java.net.URI u = java.net.URI.create(String.valueOf(m.get("base")).trim());
                    if (u.getPort() > 0 && u.getRawAuthority() != null && vistos.add(u.getRawAuthority())) {
                        enderecos.add(Pattern.compile("(?<![A-Za-z0-9.-])" + Pattern.quote(u.getRawAuthority()) + "(?![0-9])"));
                    }
                } catch (IllegalArgumentException e) {
                    // endereco torto: o origem() diz
                }
            }
        }
        if (enderecos.isEmpty()) {
            return;
        }
        List<String> com = new ArrayList<>();
        for (Path r : arquivos(p.resolve("contrato/respostas"))) {
            if (r.getFileName().toString().endsWith(".json") && Json.ler(ler(r)) instanceof Map<?, ?> j) {
                String resposta = String.valueOf(j.get("cabecalhos")) + " " + j.get("corpo");
                if (enderecos.stream().anyMatch(e -> e.matcher(resposta).find())) {
                    com.add(r.getFileName().toString().replaceFirst("\\.json$", ""));
                }
            }
        }
        if (!com.isEmpty()) {
            boolean grava = casos(p).values().stream().anyMatch(c -> Boolean.FALSE.equals(c.get("repetir")));
            a.faltas.add("a resposta gravada de " + juntar(com, 5) + " tem o endere\u00e7o do antigo (" + String.join(", ", vistos) + ") fora do {base}. O servi\u00e7o novo, em outra porta, "
                    + "responde outro endere\u00e7o ali, e a diferen\u00e7a \u00e9 falsa. O gravar de agora troca esse endere\u00e7o por {autoridade}. Grave de novo: "
                    + comando(p, "Contrato", "gravar --base ENDERECO-DO-ANTIGO --versao VERSAO --regravar " + (grava || com.size() > 8 ? "'*'" : String.join(",", com))));
        }
    }

    /** A posicao do primeiro caso que grava, na ordem de contrato/casos.json, como o Contrato.java conta; -1 sem caso que grava. */
    static int primeiraEscrita(Map<String, Map<String, Object>> casos) {
        int i = 0;
        for (Map<String, Object> c : casos.values()) {
            if (Boolean.FALSE.equals(c.get("repetir")) && !pedidoDoCaso(c).contains("PREENCHER")) {
                return i;
            }
            i++;
        }
        return -1;
    }

    static String pedidoDoCaso(Map<String, Object> c) {
        return c.get("caminho") + " " + c.get("corpo") + " " + c.get("corpoTexto") + " " + c.get("cabecalhos") + " " + c.get("partes");
    }

    static List<List<String>> lerDesvios(Path p) throws IOException {
        if (!Files.exists(p.resolve("desvios.md"))) {
            return List.of();
        }
        return semComentario(ler(p.resolve("desvios.md"))).lines().map(String::trim).filter(l -> l.matches("(?i)\\|\\s*DESVIO-.*"))
                .map(l -> Stream.of(l.substring(1, l.endsWith("|") ? l.length() - 1 : l.length()).split("(?<!\\\\)\\|", -1)).map(String::trim).toList()).toList();
    }

    static int mostrar(Achados a, String certo) {
        a.faltas.stream().limit(40).forEach(f -> System.out.println("FALTA: " + f));
        if (a.faltas.size() > 40) {
            System.out.println("... e mais " + (a.faltas.size() - 40));
        }
        a.avisos.stream().limit(20).forEach(f -> System.out.println("AVISO: " + f));
        if (a.avisos.size() > 20) {
            System.out.println("... e mais " + (a.avisos.size() - 20) + " avisos");
        }
        System.out.println(a.faltas.isEmpty() ? certo : a.faltas.size() + " pend\u00eancia(s).");
        return a.faltas.isEmpty() ? 0 : 1;
    }

    // ----------------------------------------------------------------- aprovar

    static int aprovar(Path p, String antigo, boolean tudo) throws Exception {
        Achados a = conferir(p, true);
        if (!a.faltas.isEmpty()) {
            mostrar(a, "");
            System.out.println("A especifica\u00e7\u00e3o s\u00f3 pode ser aprovada sem pend\u00eancias.");
            return 1;
        }
        // R4: antes de pedir o nome, o servico antigo precisa responder igual a propria linha de base, sem nenhum desvio.
        Map<String, Object> origem = objeto(Json.ler(ler(p.resolve("contrato/origem.json"))));
        if (!antigo.replaceAll("/+$", "").equals(String.valueOf(texto(origem, "base")).replaceAll("/+$", ""))) {
            System.out.println("AVISO: a linha de base foi gravada em " + texto(origem, "base") + " e voc\u00ea est\u00e1 conferindo em " + antigo + ". Os dois precisam ser o servi\u00e7o antigo em teste.");
        }
        System.out.println("Conferindo a linha de base contra o servi\u00e7o antigo em " + antigo + ". Use o ambiente de teste, nunca o de produ\u00e7\u00e3o.");
        Path vazio = Files.createTempFile("kraken-sem-desvios", ".md");
        Path rel = p.resolve("relatorios/prova-da-linha-de-base.md");
        Saida prova;
        try {
            Files.writeString(vazio, "# Desvios\n");
            List<String> args = new ArrayList<>(List.of("comparar", "--base", antigo, "--desvios", vazio.toString(), "--juntas", "0", "--relatorio", rel.toString()));
            if (!tudo) {
                // Repetir POST e DELETE no ambiente de teste grava e apaga dado, e a resposta muda se a massa nao voltou ao estado da gravacao.
                args.add("--sem-escrita");
            }
            prova = ferramenta(p, "Contrato", pasta(p, args.toArray(String[]::new)));
        } finally {
            Files.deleteIfExists(vazio);
        }
        String veredito = prova.texto.lines().filter(l -> l.startsWith("VEREDITO:")).findFirst().orElse("VEREDITO: " + prova.texto.lines().findFirst().orElse("sem resposta"))
                .substring(10).trim();
        if (prova.codigo != 0) {
            prova.texto.lines().filter(l -> l.startsWith("REPROVA") || l.startsWith("   ")).limit(12).forEach(System.out::println);
            System.out.println("A linha de base n\u00e3o bate com o servi\u00e7o antigo: " + veredito + ". Nada foi gravado.");
            // A consulta que vem depois de um caso que grava foi gravada com o banco que as escritas deixaram. Regravar so ela grava outro estado.
            Map<String, Map<String, Object>> todos = casos(p);
            List<String> ids = new ArrayList<>(todos.keySet());
            int escrita = primeiraEscrita(todos);
            List<String> reprovados = prova.texto.lines().filter(l -> l.startsWith("REPROVA ")).map(l -> l.substring(8).replaceFirst(":.*$", "").trim()).filter(ids::contains).distinct().toList();
            List<String> depois = reprovados.stream().filter(id -> escrita >= 0 && ids.indexOf(id) > escrita).toList();
            List<String> outros = reprovados.stream().filter(id -> !depois.contains(id)).toList();
            String regravar = "regrave " + (outros.size() == 1 ? "o caso" : "os casos") + ": " + comando(p, "Contrato", "gravar --base " + antigo + " --versao VERSAO --regravar "
                    + (outros.isEmpty() || outros.size() > 8 ? "ID,ID" : String.join(",", outros)));
            if (tudo) {
                System.out.println("Com --tudo, os casos que gravam rodaram de novo no antigo, e ele precisa estar como no come\u00e7o da grava\u00e7\u00e3o: reinicie e volte a massa de teste antes de repetir."
                        + (outros.isEmpty() ? "" : " Se ele j\u00e1 estava assim e a diferen\u00e7a \u00e9 data do dia ou dado do ambiente de teste, " + regravar + "."));
            } else {
                if (!depois.isEmpty()) {
                    System.out.println(depois.size() + (depois.size() == 1 ? " deles vem" : " deles v\u00eam") + " depois de um caso que grava (" + juntar(depois, 5)
                            + "), e a grava\u00e7\u00e3o viu o banco que as escritas deixaram. N\u00e3o regrave esses sozinhos: fora da sequ\u00eancia, o caso grava outro estado. "
                            + "Volte o antigo ao estado do come\u00e7o da grava\u00e7\u00e3o e rode " + comando(p, "Espec", "aprovar --antigo " + antigo + " --tudo")
                            + ". Ou grave tudo de novo, do estado do come\u00e7o (" + comando(p, "Contrato", "gravar --base " + antigo + " --versao VERSAO --regravar '*'")
                            + "): a grava\u00e7\u00e3o completa marca as consultas que mudam com as escritas, e o aprovar sem escrita deixa essas de fora.");
                }
                if (!outros.isEmpty() || reprovados.isEmpty()) {
                    System.out.println("Se a diferen\u00e7a \u00e9 data do dia, dado do ambiente de teste ou o antigo mudou, " + regravar + ".");
                }
            }
            System.out.println("Se a grava\u00e7\u00e3o foi alterada, recupere pelo git. Relat\u00f3rio: " + barra(rel.toString()));
            return 1;
        }
        int deFora = prova.texto.lines().map(l -> Pattern.compile("^Fora desta confer\u00eancia: (\\d+) ").matcher(l)).filter(Matcher::find).map(m -> Integer.parseInt(m.group(1))).findFirst().orElse(0);
        Console c = System.console();
        if (c == null || !terminal(c)) {
            throw new Uso("A aprova\u00e7\u00e3o \u00e9 de uma pessoa, em um terminal interativo. Um agente n\u00e3o pode aprovar.");
        }
        a.avisos.forEach(x -> System.out.println("AVISO: " + x));
        String commit = texto(origem, "commit");
        if (commit != null && git(p, "tag", "--points-at", commit).texto.isBlank()) {
            System.out.println("AVISO: o commit do servi\u00e7o antigo (" + commit.substring(0, Math.min(12, commit.length())) + ") n\u00e3o tem tag. Depois do merge ele some da branch principal. Rode: git tag servico-antigo " + commit);
        }
        List<List<String>> ds = lerDesvios(p);
        List<Map<String, Object>> rs = regrasDeRuido(p);
        List<String> dispensas = dispensas(p);
        Set<String> paradas = semUso(rel);
        String contagem = "Rotas: " + rotas(p).size() + ". Casos gravados: " + casos(p).size() + ". Tarefas: " + lerTarefas(p).size() + ". Desvios aceitos: " + ds.size()
                + ". Regras de ru\u00eddo: " + rs.size() + ". Varia\u00e7\u00f5es dispensadas: " + dispensas.size() + ".";
        System.out.println();
        System.out.println("Voc\u00ea est\u00e1 aprovando a especifica\u00e7\u00e3o em " + barra(p.toString()) + ".");
        System.out.println(contagem);
        System.out.println("Linha de base: gravada em " + texto(origem, "base") + ", em " + texto(origem, "quando") + ", vers\u00e3o " + texto(origem, "versao")
                + (commit == null ? "" : ", commit " + commit.substring(0, Math.min(12, commit.length()))) + ". Agora: " + veredito + " contra " + antigo + ".");
        if (deFora > 0) {
            System.out.println("  " + deFora + " casos que gravam, apagam ou dependem de outro caso ficaram fora desta confer\u00eancia. Para incluir, volte a massa de teste ao estado da grava\u00e7\u00e3o e rode com --tudo.");
        }
        lista(origem.get("servidor")).forEach(s -> System.out.println("  Respondeu com " + s));
        String amb = secao(semComentario(ler(p.resolve("design.md"))), "(?m)^## Ambiente da grava\u00e7\u00e3o\\s*$");
        System.out.println("Ambiente de produ\u00e7\u00e3o (design.md):");
        if (amb != null) {
            amb.lines().filter(l -> l.trim().startsWith("- ")).forEach(l -> System.out.println("  " + l.trim().substring(2)));
        }
        System.out.println("Desvios aceitos (desvios.md):" + (ds.isEmpty() ? " nenhum" : ""));
        ds.forEach(d -> System.out.println("  " + d.get(0) + " em " + d.get(2) + ": " + (corpoInteiro(d) ? "qualquer diferen\u00e7a no corpo inteiro, JSON ou n\u00e3o, nos casos " + d.get(1).replace("`", "")
                : d.get(3) + " -> " + d.get(4)) + " (aceito por " + d.get(6) + ")"));
        System.out.println("Regras de ru\u00eddo (contrato/ruido.json), que deixam o valor mudar sem reprovar:" + (rs.isEmpty() ? " nenhuma" : ""));
        rs.forEach(r -> System.out.println("  " + texto(r, "onde") + " em " + texto(r, "caso") + ", formato " + texto(r, "formato") + ": " + texto(r, "motivo")
                + (paradas.contains(texto(r, "caso") + " em " + texto(r, "onde")) ? " (n\u00e3o mudou agora, na confer\u00eancia)" : "")));
        System.out.println("Varia\u00e7\u00f5es sem caso, com dispensa em specs/:" + (dispensas.isEmpty() ? " nenhuma" : ""));
        dispensas.forEach(d -> System.out.println("  " + d));
        System.out.println("D\u00favidas respondidas (proposal.md):");
        semComentario(ler(p.resolve("proposal.md"))).lines().map(String::trim).filter(l -> l.matches("(?i)^- \\[x\\] .*")).forEach(l -> System.out.println("  " + l.substring(6)));
        System.out.println("Leia antes: proposal.md, design.md, desvios.md, tasks.md e as regras em specs/.");
        String nome = c.readLine("Seu nome e sobrenome: ");
        String ok = c.readLine("Digite APROVO para confirmar: ");
        if (nome == null || !nome.trim().contains(" ") || !"APROVO".equals(ok == null ? "" : ok.trim())) {
            System.out.println("Nada foi gravado.");
            return 1;
        }
        gravar(p.resolve("aprovacao.md"), "# Aprova\u00e7\u00e3o\n\n- Aprovado por: " + nome.trim() + "\n- Data: " + OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xxx"))
                + "\n- " + contagem + "\n- Linha de base conferida contra " + antigo + ": " + veredito + (deFora > 0 ? "; " + deFora + " casos que gravam ficaram de fora" : "")
                + "\n- Resumo: " + resumo(p) + "\n\n"
                + "Vale depois do merge do pull request da especifica\u00e7\u00e3o, revisado por outra pessoa. O pronto e o fim comparam a pasta com a branch de refer\u00eancia. "
                + "Se um arquivo dela mudar, o resumo deixa de bater e a aprova\u00e7\u00e3o precisa ser refeita.\n");
        System.out.println("Aprova\u00e7\u00e3o gravada em " + barra(p.resolve("aprovacao.md").toString()) + ".");
        System.out.println("Pr\u00f3ximo passo: commit de aprovacao.md com o seu usu\u00e1rio e pull request da especifica\u00e7\u00e3o. Ela s\u00f3 vale depois do merge.");
        return 0;
    }

    static List<Map<String, Object>> regrasDeRuido(Path p) throws IOException {
        Path f = p.resolve("contrato/ruido.json");
        List<Map<String, Object>> l = new ArrayList<>();
        if (Files.exists(f)) {
            listaDe(Json.ler(ler(f)), "ruido", "contrato/ruido.json").forEach(o -> l.add(objeto(o)));
        }
        return l;
    }

    /** As linhas "Dispensa:" de specs/, para quem aprova ver o que ficou sem prova. */
    static List<String> dispensas(Path p) throws IOException {
        List<String> l = new ArrayList<>();
        for (Path f : arquivos(p.resolve("specs"))) {
            Matcher m = Pattern.compile("(?m)^\\s*(?:- )?Dispensa: (\\S+): (.*)$").matcher(semComentario(ler(f)));
            while (m.find()) {
                l.add(m.group(1) + ": " + m.group(2).trim());
            }
        }
        return l;
    }

    /** As regras de ruido que nao foram usadas na conferencia contra o servico antigo: o valor nao mudou desta vez. */
    static Set<String> semUso(Path relatorio) throws IOException {
        Set<String> s = new TreeSet<>();
        if (Files.exists(relatorio)) {
            String t = secao(ler(relatorio), "(?m)^## Regras sem uso\\s*$");
            Matcher m = Pattern.compile("(?m)^- ru\u00eddo: `([^`]*)` em `([^`]*)`").matcher(t == null ? "" : t);
            while (m.find()) {
                s.add(m.group(1) + " em " + m.group(2));
            }
        }
        return s;
    }

    /** Do JDK 22 em diante, System.console() existe mesmo sem terminal. O metodo isTerminal so existe a partir dele. */
    static boolean terminal(Console c) {
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(c);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    /** Resumo de tudo o que foi aprovado. Marcar uma tarefa como feita nao muda o resumo. */
    static String resumo(Path p) throws Exception {
        List<Path> fs = new ArrayList<>();
        for (String n : List.of("proposal.md", "inventario.md", "inventario.json", "rotas-extra.json", "design.md", "desvios.md", "tasks.md")) {
            if (Files.exists(p.resolve(n))) {
                fs.add(p.resolve(n));
            }
        }
        for (String d : List.of("specs", "contrato", "ferramentas")) {
            fs.addAll(arquivos(p.resolve(d)));
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (Path f : fs) {
            byte[] b = semCr(Files.readAllBytes(f));
            if (f.getFileName().toString().equals("tasks.md")) {
                b = semCaixas(new String(b, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            }
            md.update((barra(p.relativize(f).toString()) + "\n" + b.length + "\n").getBytes(StandardCharsets.UTF_8));
            md.update(b);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    static String semCaixas(String t) {
        return t.replaceAll("(?m)^- \\[[xX]\\]", "- [ ]");
    }

    /** O git pode trocar o fim de linha no Windows; isso nao e alteracao de conteudo. */
    static byte[] semCr(byte[] b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(b.length);
        for (int i = 0; i < b.length; i++) {
            if (b[i] != '\r' || i + 1 >= b.length || b[i + 1] != '\n') {
                o.write(b[i]);
            }
        }
        return o.toByteArray();
    }

    // ------------------------------------------------------------ pronto e fim

    static List<String> aprovacao(Path p) throws Exception {
        Path f = p.resolve("aprovacao.md");
        if (!Files.exists(f)) {
            return List.of("a especifica\u00e7\u00e3o n\u00e3o foi aprovada por uma pessoa. Ela roda: " + comando(p, "Espec", "aprovar --antigo URL_DO_ANTIGO_EM_TESTE"));
        }
        String t = ler(f);
        Matcher quem = Pattern.compile("(?m)^- Aprovado por: (\\S+ .+)$").matcher(t);
        Matcher r = Pattern.compile("(?m)^- Resumo: ([0-9a-f]{64})\\s*$").matcher(t);
        if (!quem.find() || !r.find()) {
            return List.of("aprovacao.md est\u00e1 incompleto; a pessoa precisa rodar aprovar de novo");
        }
        if (!r.group(1).equals(resumo(p))) {
            return List.of("a especifica\u00e7\u00e3o mudou depois de aprovada por " + quem.group(1) + "; ela precisa ser lida e aprovada de novo");
        }
        return List.of();
    }

    /** A branch de referencia: a pedida ou a principal do servidor. Null quando ela nao existe aqui. */
    static String referencia(Path p, String pedida) {
        List<String> tentativas = new ArrayList<>();
        if (pedida != null) {
            tentativas.add(pedida);
        } else {
            Saida h = git(p, "symbolic-ref", "-q", "refs/remotes/origin/HEAD");
            if (h.codigo == 0 && !h.texto.isBlank()) {
                tentativas.add(h.texto.trim().replaceFirst("^refs/remotes/", ""));
            }
            tentativas.addAll(List.of("origin/main", "origin/master", "main", "master"));
        }
        return tentativas.stream().filter(x -> git(p, "rev-parse", "--verify", "-q", x + "^{commit}").codigo == 0).findFirst().orElse(null);
    }

    /**
     * R2. A ancora e o pull request revisado por outra pessoa: vale o que esta na branch de referencia. Tudo na pasta da
     * mudanca precisa ser igual ao que esta la, menos as caixas [ ] e [x] de tasks.md, o duvidas.md e a pasta relatorios/.
     */
    static List<String> naReferencia(Path p, String pedida) throws IOException {
        List<String> faltas = new ArrayList<>();
        Saida top = git(p, "rev-parse", "--show-toplevel");
        if (top.codigo != 0) {
            faltas.add("a pasta n\u00e3o est\u00e1 num reposit\u00f3rio git, e a aprova\u00e7\u00e3o que vale \u00e9 a do pull request. Rode dentro do reposit\u00f3rio do servi\u00e7o");
            return faltas;
        }
        String ref = referencia(p, pedida);
        if (ref == null) {
            faltas.add(pedida == null ? "n\u00e3o achei a branch de refer\u00eancia (origin/HEAD, origin/main, origin/master, main ou master). Rode: git fetch origin. Ou diga qual \u00e9 com --referencia NOME"
                    : "a refer\u00eancia " + pedida + " n\u00e3o existe aqui. Rode: git fetch origin");
            return faltas;
        }
        // A especificacao pode ter sido aprovada de novo no servidor. Sem buscar, a copia velha daqui passaria por aprovada.
        // O destino vai escrito: num clone de uma branch so, o fetch sem ele termina bem e deixa origin/main como estava.
        boolean buscou = ref.startsWith("origin/") && rodarGit(p, 60, "fetch", "-q", "origin",
                "+refs/heads/" + ref.substring("origin/".length()) + ":refs/remotes/" + ref).codigo == 0;
        String curto = git(p, "rev-parse", "--short", ref + "^{commit}").texto.trim();
        System.out.println("Refer\u00eancia: " + ref + " (" + curto + ")" + (!ref.startsWith("origin/") ? ". AVISO: n\u00e3o \u00e9 branch do servidor; quem revisa o pull request confere."
                : buscou ? ", buscada agora." : ". AVISO: n\u00e3o consegui buscar no servidor, e vale a c\u00f3pia deste computador. Rode git fetch origin."));
        Path raiz = Path.of(top.texto.trim()).toRealPath();
        Path aqui = p.toRealPath();
        if (!aqui.startsWith(raiz)) {
            faltas.add("a pasta " + barra(p.toString()) + " est\u00e1 fora do reposit\u00f3rio " + barra(raiz.toString()));
            return faltas;
        }
        String rel = barra(raiz.relativize(aqui).toString());
        Saida arvore = git(raiz, "ls-tree", "-r", "-z", "--name-only", ref, "--", rel + "/");
        Set<String> la = new TreeSet<>();
        for (String n : arvore.texto.split("\0")) {
            if (n.startsWith(rel + "/")) {
                la.add(n.substring(rel.length() + 1));
            }
        }
        if (!la.contains("aprovacao.md")) {
            faltas.add("a aprova\u00e7\u00e3o ainda n\u00e3o est\u00e1 em " + ref + ". Ela s\u00f3 vale depois do merge do pull request da especifica\u00e7\u00e3o, revisado por outra pessoa");
            return faltas;
        }
        java.util.function.Predicate<String> livre = f -> f.equals("duvidas.md") || f.startsWith("relatorios/");
        Set<String> locais = new TreeSet<>();
        for (Path f : arquivos(p)) {
            locais.add(barra(p.relativize(f).toString()));
        }
        Set<String> outros = new TreeSet<>();
        int erros = 0;
        for (String f : locais) {
            if (!livre.test(f) && !la.contains(f) && outros.add(f) && erros++ < 20) {
                faltas.add(f + " n\u00e3o est\u00e1 em " + ref + ". Arquivo novo na especifica\u00e7\u00e3o s\u00f3 entra por pull request revisado");
            }
        }
        for (String f : la) {
            if (!livre.test(f) && !locais.contains(f) && outros.add(f) && erros++ < 20) {
                faltas.add(f + " sumiu daqui, e est\u00e1 em " + ref + ". Recupere: git checkout " + ref + " -- " + rel + "/" + f);
            }
        }
        Saida dif = git(raiz, "diff", "--name-only", "-z", "--no-ext-diff", "--no-textconv", ref, "--", rel + "/");
        for (String n : dif.texto.split("\0")) {
            if (!n.startsWith(rel + "/")) {
                continue;
            }
            String f = n.substring(rel.length() + 1);
            if (livre.test(f) || !locais.contains(f) || !la.contains(f)) {
                continue;
            }
            String la1 = new String(semCr(gitBytes(raiz, "show", ref + ":" + n)), StandardCharsets.UTF_8);
            String ca = ler(p.resolve(f));
            boolean igual = f.equals("tasks.md") ? semCaixas(la1).equals(semCaixas(ca)) : la1.equals(ca);
            if (!igual && outros.add(f) && erros++ < 20) {
                faltas.add(f + " est\u00e1 diferente do que foi aprovado em " + ref + (f.equals("tasks.md") ? " (s\u00f3 as caixas [ ] e [x] podem mudar)" : "")
                        + ". Se a especifica\u00e7\u00e3o precisa mudar, escreva em duvidas.md e avise a pessoa. Para voltar: git checkout " + ref + " -- " + rel + "/" + f
                        + ". Se foi uma pessoa que mudou de prop\u00f3sito, ela aprova de novo (" + comando(p, "Espec", "aprovar --antigo URL_DO_ANTIGO_EM_TESTE")
                        + "), e o pull request com a mudan\u00e7a e a aprova\u00e7\u00e3o nova entra em " + ref.replaceFirst("^origin/", "") + " antes de seguir");
            }
        }
        if (erros > 20) {
            faltas.add("... e mais " + (erros - 20) + " arquivos diferentes de " + ref);
        }
        // O que mudou la depois que esta branch saiu. Quem esta atrasado precisa juntar, e nao desfazer nem aprovar de novo.
        Saida novos = git(raiz, "diff", "--name-only", "-z", "HEAD..." + ref, "--", rel + "/");
        if (novos.codigo == 0 && Stream.of(novos.texto.split("\0")).anyMatch(n -> n.startsWith(rel + "/") && outros.contains(n.substring(rel.length() + 1)))) {
            return List.of("a especifica\u00e7\u00e3o aprovada em " + ref + " \u00e9 mais nova que a desta branch. Traga: git merge " + ref + ". Se der conflito em relatorios/, fique com o desta branch, "
                    + "que a pr\u00f3xima compara\u00e7\u00e3o refaz: git checkout --ours -- " + rel + "/relatorios. Em tasks.md, fique com o de " + ref + " e marque de novo as tarefas prontas");
        }
        return faltas;
    }

    static Saida git(Path dir, String... args) {
        Git g = rodarGit(dir, args);
        return new Saida(g.codigo, new String(g.saida, StandardCharsets.UTF_8));
    }

    static byte[] gitBytes(Path dir, String... args) {
        return rodarGit(dir, args).saida;
    }

    record Git(int codigo, byte[] saida) { }

    /** O git, sem shell. Caminho e fim de linha dos dois tipos funcionam no Windows e no Linux. */
    static Git rodarGit(Path dir, String... args) {
        return rodarGit(dir, 0, args);
    }

    /** Com limite em segundos, para o que fala com o servidor. Ele usa a credencial que ja esta no computador, e nao pergunta. */
    static Git rodarGit(Path dir, int limite, String... args) {
        List<String> c = new ArrayList<>(List.of("git", "-c", "core.quotepath=off"));
        c.addAll(List.of(args));
        try {
            ProcessBuilder git = new ProcessBuilder(c).directory(dir.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
            git.environment().put("GIT_TERMINAL_PROMPT", "0");
            git.environment().put("GCM_INTERACTIVE", "never");
            Process pr = git.start();
            pr.getOutputStream().close();
            if (limite > 0 && !pr.waitFor(limite, java.util.concurrent.TimeUnit.SECONDS)) {
                pr.destroyForcibly();
                return new Git(124, new byte[0]);
            }
            byte[] b = pr.getInputStream().readAllBytes();
            return new Git(pr.waitFor(), b);
        } catch (IOException e) {
            return new Git(127, new byte[0]);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Git(130, new byte[0]);
        }
    }

    /** R7: duvida aberta segura o chat novo. Duvida respondida tem resposta, nome e data. */
    static void duvidas(Path p, Achados a) throws IOException {
        Path f = p.resolve("duvidas.md");
        if (!Files.exists(f)) {
            return;
        }
        String t = semComentario(ler(f));
        List<String> abertas = t.lines().map(String::trim).filter(l -> l.startsWith("- [ ]")).toList();
        if (!abertas.isEmpty()) {
            a.faltas.add("duvidas.md tem " + abertas.size() + " d\u00favida(s) sem resposta, como: " + abertas.get(0).substring(5).trim()
                    + ". Pare e avise a pessoa. Ela responde na mesma linha: - [x] ... Resposta: texto (Nome Sobrenome, dd/mm/aaaa)");
        }
        respostas("duvidas.md", t, a, false);
    }

    static int pronto(Path p, String ref) throws Exception {
        Achados a = conferir(p, false);
        a.faltas.addAll(aprovacao(p));
        a.faltas.addAll(naReferencia(p, ref));
        duvidas(p, a);
        a.avisos.clear();
        int s = mostrar(a, "PRONTO para implementar.");
        if (s == 0) {
            List<Tarefa> ts = lerTarefas(p);
            List<Tarefa> abertas = ts.stream().filter(t -> !t.feita).toList();
            System.out.println("Tarefas feitas: " + (ts.size() - abertas.size()) + " de " + ts.size() + ".");
            if (abertas.isEmpty()) {
                System.out.println("Nenhuma tarefa aberta. Rode: " + comando(p, "Espec", "fim --base URL_DO_SERVICO_NOVO"));
            } else {
                Tarefa t = abertas.get(0);
                System.out.println("Pr\u00f3xima: " + t.texto.lines().findFirst().orElse("") + "\n  Skill: " + t.skill + "\n  Confere: " + t.confere);
            }
        }
        return s;
    }

    /** R3: a comparacao roda agora, com a copia aprovada do Contrato.java. O relatorio e saida, nunca prova. */
    static int fim(Path p, String base, String espiao, String ref, boolean soGravacao) throws Exception {
        Achados a = conferir(p, false);
        a.avisos.clear();
        a.faltas.addAll(aprovacao(p));
        a.faltas.addAll(naReferencia(p, ref));
        List<Tarefa> ts = lerTarefas(p);
        // A estrutura vem depois da paridade. Enquanto nenhuma tarefa dela foi feita, a conferencia e a da paridade.
        boolean soParidade = ts.stream().anyMatch(t -> t.depois) && ts.stream().noneMatch(t -> t.depois && t.feita);
        // A tarefa de conferencia so fecha com a comparacao inteira. Quando so falta fechar tarefa, a comparacao roda: o agente ve o que falta.
        List<String> abertas = ts.stream().filter(t -> !t.feita && !(soParidade && t.depois)).map(t -> t.numero).toList();
        duvidas(p, a);
        a.faltas.addAll(gravacaoNoCodigo(p));
        if (!a.faltas.isEmpty()) {
            abertas.forEach(n -> a.faltas.add("a tarefa " + n + " est\u00e1 aberta"));
            System.out.println("A compara\u00e7\u00e3o n\u00e3o rodou: resolva antes as pend\u00eancias abaixo.");
            return mostrar(a, "");
        }
        if (!abertas.isEmpty()) {
            System.out.println((abertas.size() == 1 ? "A tarefa " + abertas.get(0) + " est\u00e1 aberta" : "As tarefas " + juntar(abertas, 6) + " est\u00e3o abertas")
                    + ", e a migra\u00e7\u00e3o ainda n\u00e3o vai para a revis\u00e3o. A compara\u00e7\u00e3o roda assim mesmo, para mostrar o que falta.");
        }
        // R13: o antigo que vale e o do endereco que a pessoa conferiu na aprovacao. O implementador nao escolhe outro.
        String antigo = antigoAprovado(p);
        Map<String, Object> origem = Files.exists(p.resolve("contrato/origem.json")) ? objeto(Json.ler(ler(p.resolve("contrato/origem.json")))) : Map.of();
        boolean mesmo = mesmoServidor(base, antigo) || mesmoServidor(base, texto(origem, "base"));
        long inicio = System.currentTimeMillis() - 1000;
        // A captura das chamadas a outros sistemas precisa ser desta comparacao. A que ja estava na pasta sai.
        for (Path f : arquivos(p.resolve("relatorios"))) {
            if (f.getFileName().toString().matches("saidas-novo(-.+)?\\.json")) {
                Files.delete(f);
            }
        }
        List<String> args = new ArrayList<>(List.of("comparar", "--base", base));
        if (mesmo) {
            a.avisos.add("--base " + base + " \u00e9 o mesmo endere\u00e7o do servi\u00e7o antigo. A compara\u00e7\u00e3o usa s\u00f3 a grava\u00e7\u00e3o. Se o antigo ainda responde nesse endere\u00e7o, "
                    + "voc\u00ea est\u00e1 comparando o antigo com ele mesmo: use o endere\u00e7o do servi\u00e7o novo");
        } else if (antigo != null && soGravacao) {
            a.avisos.add("o fim rodou com --so-gravacao: a compara\u00e7\u00e3o usa s\u00f3 a grava\u00e7\u00e3o, sem o antigo ao vivo em " + antigo + ". Quem revisa sabe que data do dia e dado do ambiente de teste ficaram de fora");
        } else if (antigo != null) {
            args.addAll(List.of("--antigo", antigo));
        } else {
            a.avisos.add("aprovacao.md n\u00e3o diz onde est\u00e1 o servi\u00e7o antigo, e a compara\u00e7\u00e3o usa s\u00f3 a grava\u00e7\u00e3o. Data do dia e dado do ambiente de teste podem dar diferen\u00e7a");
        }
        if (espiao != null) {
            args.addAll(List.of("--espiao", espiao));
        }
        System.out.println("Comparando o servi\u00e7o novo em " + base + (args.contains("--antigo") ? " com o antigo ao vivo em " + antigo + ", nos casos que podem repetir, e com a grava\u00e7\u00e3o nos outros"
                : " com a linha de base") + ", com a rodada de chamadas ao mesmo tempo. Pode levar alguns minutos.");
        Saida c = ferramenta(p, "Contrato", pasta(p, args.toArray(String[]::new)));
        boolean[] derivas = {false};
        c.texto.lines().forEach(l -> {
            if (l.startsWith("Antigo ao vivo:")) {
                derivas[0] = true;
                System.out.println(l);
            } else if (derivas[0] && l.startsWith("   ")) {
                System.out.println(l);
            } else {
                derivas[0] = false;
                if (l.startsWith("VEREDITO:") || l.startsWith("Chamadas ao mesmo tempo:") || l.startsWith("ERRO") || l.startsWith("Respondeu com ") || l.startsWith("Com outro sistema:")
                        || l.startsWith("Depois dos casos que gravam:")) {
                    System.out.println(l);
                }
            }
        });
        if (c.codigo != 0) {
            long fora = antigo == null ? 0 : c.texto.lines().filter(l -> l.contains("o antigo em " + antigo + " n\u00e3o respondeu")).count();
            if (fora > 0) {
                a.faltas.add("o servi\u00e7o antigo em " + antigo + " n\u00e3o respondeu em " + fora + " caso(s). Suba o antigo em teste e rode o fim de novo, ou rode com --so-gravacao para comparar s\u00f3 com a grava\u00e7\u00e3o");
            }
            String v = c.texto.lines().filter(l -> l.startsWith("VEREDITO:") || l.startsWith("ERRO")).findFirst().orElse(c.texto.lines().findFirst().orElse("sem resposta"));
            a.faltas.add("a compara\u00e7\u00e3o deu " + v.replaceFirst("^VEREDITO: ", "") + ". Veja " + barra(p.resolve("relatorios/comparacao.md").toString()));
            // Caso que grava ou apaga dado reprova quando a massa de teste nao voltou ao estado da gravacao. Mexer no codigo por isso quebra o contrato.
            Map<String, Map<String, Object>> todos = casos(p);
            List<String> escrita = c.texto.lines().map(l -> Pattern.compile("^REPROVA (\\S+?):?(\\s|$)").matcher(l)).filter(Matcher::find).map(m -> m.group(1))
                    .filter(id -> todos.containsKey(id) && Boolean.FALSE.equals(todos.get(id).get("repetir"))).toList();
            if (!escrita.isEmpty()) {
                a.avisos.add(escrita.size() + " caso(s) que gravam ou apagam dado reprovaram, como " + escrita.get(0) + ". Antes de mexer no c\u00f3digo, confira se a massa de teste est\u00e1 como na grava\u00e7\u00e3o");
            }
        }
        Matcher mudaram = Pattern.compile("(?m)^Antigo ao vivo: \\d+ casos .*; (\\d+) mudaram desde a grava\u00e7\u00e3o").matcher(c.texto);
        if (mudaram.find() && !mudaram.group(1).equals("0")) {
            a.avisos.add(mudaram.group(1) + " caso(s) mudaram no antigo desde a grava\u00e7\u00e3o e foram comparados com o antigo de agora. Se n\u00e3o \u00e9 data do dia nem dado do ambiente de teste, "
                    + "avise a pessoa: a linha de base pode precisar de nova grava\u00e7\u00e3o e aprova\u00e7\u00e3o");
        }
        // Liberty responde com X-Powered-By (linha F12 da pesquisa) e o servico novo, sem esse cabecalho. So recoloca se o design disser.
        Set<String> respondeu = c.texto.lines().filter(l -> l.startsWith("Respondeu com ")).map(l -> l.substring(14).trim()).collect(Collectors.toSet());
        String design = Files.exists(p.resolve("design.md")) ? normal(semComentario(ler(p.resolve("design.md")))) : "";
        for (Object s : lista(origem.get("servidor"))) {
            String x = String.valueOf(s);
            if (x.regionMatches(true, 0, "X-Powered-By:", 0, 13) && respondeu.contains(x) && !design.contains("x-powered-by")) {
                a.faltas.add("o servi\u00e7o em --base respondeu com " + x + ", como o antigo, e o design.md n\u00e3o diz que o novo recoloca esse cabe\u00e7alho. Use o endere\u00e7o do servi\u00e7o novo");
            }
        }
        int casos = casos(p).size();
        for (Path f : arquivos(p.resolve("contrato"))) {
            Matcher m = Pattern.compile("^saidas(?:-(.+))?\\.json$").matcher(f.getFileName().toString());
            if (!m.matches() || !f.getParent().equals(p.resolve("contrato"))) {
                continue;
            }
            String nome = m.group(1) == null ? "" : m.group(1);
            String sufixo = nome.isEmpty() ? "" : "-" + nome;
            Path captura = p.resolve("relatorios/saidas-novo" + sufixo + ".json");
            if (espiao == null) {
                a.faltas.add("h\u00e1 chamadas a outro sistema gravadas em contrato/saidas" + sufixo + ".json. Suba o espi\u00e3o: " + comando(p, "Contrato", "espiao --porta 9090 --repetir" + (nome.isEmpty() ? "" : " --nome " + nome))
                        + " e rode: " + comando(p, "Espec", "fim --base " + base + " --espiao http://localhost:9090"));
            } else if (!Files.exists(captura) || Files.getLastModifiedTime(captura).toMillis() < inicio) {
                a.faltas.add("o espi\u00e3o" + (nome.isEmpty() ? "" : " de " + nome) + " n\u00e3o gravou nada nesta compara\u00e7\u00e3o. Suba um espi\u00e3o novo com --repetir" + (nome.isEmpty() ? "" : " --nome " + nome) + " e rode o fim de novo");
            } else {
                Saida s = ferramenta(p, "Contrato", pasta(p, nome.isEmpty() ? new String[] {"comparar-saidas"} : new String[] {"comparar-saidas", "--nome", nome}));
                if (s.codigo != 0) {
                    String v = s.texto.lines().filter(l -> l.startsWith("VEREDITO:") || l.startsWith("ERRO")).findFirst().orElse("sem resposta");
                    a.faltas.add("as chamadas a " + (nome.isEmpty() ? "outro sistema" : nome) + " mudaram: " + v.replaceFirst("^VEREDITO: ", "") + ". Veja " + barra(p.resolve("relatorios/saidas" + sufixo + ".md").toString()));
                }
            }
        }
        // Enquanto a comparacao reprova, o codigo ainda vai mudar, e a lista mudaria junto.
        boolean passou = a.faltas.isEmpty();
        if (passou) {
            a.faltas.addAll(mudancas(p, ref));
        }
        if (!abertas.isEmpty()) {
            if (passou) {
                a.faltas.add("a compara\u00e7\u00e3o passou, e falta fechar " + (abertas.size() == 1 ? "a tarefa " + abertas.get(0) : "as tarefas " + juntar(abertas, 6))
                        + ". Marque [x] em cada uma cujo Confere passou e rode o fim de novo");
            } else {
                abertas.forEach(n -> a.faltas.add("a tarefa " + n + " est\u00e1 aberta"));
            }
        }
        return mostrar(a, "FIM" + (soParidade ? " DA PARIDADE" : "") + ": tarefas feitas e contrato igual em " + casos + " casos, comparado agora em " + base
                + (args.contains("--antigo") ? ", com o antigo ao vivo em " + antigo : ", s\u00f3 contra a grava\u00e7\u00e3o") + ". Pode ir para o auditor e para a revis\u00e3o."
                + (soParidade ? " A estrutura fica para o pull request 2." : ""));
    }

    /**
     * A comparacao so enxerga os casos gravados. A lista do Mudancas.java mostra o resto, e so vale feita com o codigo de agora e com todo ponto explicado.
     * No pull request da estrutura ha uma segunda lista, contra o fim do primeiro: por isso basta uma delas ser do codigo de agora.
     */
    static List<String> mudancas(Path p, String pedida) throws Exception {
        List<Path> listas = arquivos(p.resolve("relatorios")).stream().filter(f -> f.getFileName().toString().matches("mudancas.*\\.md")).toList();
        String comando = "java PASTA_DA_SKILL/scripts/Mudancas.java --relatorio " + barra(p.resolve("relatorios/mudancas.md").toString()) + ", com a pasta da skill kraken-comparacao";
        if (listas.isEmpty()) {
            return List.of("falta a lista do que mudou no c\u00f3digo e nenhum caso mostra. Rode " + comando + ", corrija ou explique cada ponto e rode o fim de novo");
        }
        List<String> faltas = new ArrayList<>();
        String agora = impressao(Path.of("").toAbsolutePath());
        boolean deAgora = false;
        for (Path f : listas) {
            Matcher m = Pattern.compile("(?m)^C\u00f3digo conferido: ([0-9a-f]+)\\. Explica\u00e7\u00f5es preenchidas: (\\d+) de (\\d+)\\.").matcher(ler(f));
            boolean feita = m.find();
            Matcher b = Pattern.compile("(?m)^Antes: (\\S+?), com ").matcher(ler(f));
            String antes = b.find() ? b.group(1) : "";
            if (feita && !doAntigo(p, antes, pedida)) {
                faltas.add(barra(f.toString()) + " compara com " + (antes.isEmpty() ? "um ponto que ela n\u00e3o diz" : antes) + ", que n\u00e3o \u00e9 c\u00f3digo da branch principal: j\u00e1 tem mudan\u00e7a desta branch, e a lista esconde o que mudou antes dele. "
                        + "O ponto de partida \u00e9 a tag antes-do-java25, no \u00faltimo commit do c\u00f3digo antigo ou, na estrutura, o commit da branch principal com o pull request 1. Confira a tag e rode de novo: " + comando);
                continue;
            }
            deAgora |= feita && m.group(1).equals(agora);
            if (!feita) {
                faltas.add(barra(f.toString()) + " n\u00e3o tem as explica\u00e7\u00f5es. Rode de novo: " + comando);
            } else if (!m.group(2).equals(m.group(3))) {
                faltas.add(barra(f.toString()) + " tem " + (Integer.parseInt(m.group(3)) - Integer.parseInt(m.group(2))) + " de " + m.group(3) + " pontos sem explica\u00e7\u00e3o aceita. Corrija ou explique cada um e rode de novo: " + comando);
            }
        }
        if (faltas.isEmpty() && !deAgora) {
            faltas.add("o c\u00f3digo mudou depois da lista em " + barra(listas.get(0).toString()) + ". Rode de novo, e as explica\u00e7\u00f5es que ainda valem ficam: " + comando);
        }
        return faltas;
    }

    /**
     * O ponto de partida da lista precisa ser codigo que ja estava na branch de referencia, revisado. Com --antes HEAD, ou com a tag
     * criada depois da primeira tarefa, a lista sairia vazia com tudo mudado. O commit pode ter sumido num squash: ai vale o conteudo igual.
     */
    static boolean doAntigo(Path p, String antes, String pedida) {
        String ref = referencia(p, pedida);
        if (ref == null || !antes.matches("[\\w@][\\w./@{}^~+-]*") || git(p, "rev-parse", "--verify", "-q", antes + "^{commit}").codigo != 0) {
            return false;
        }
        if (git(p, "merge-base", "--is-ancestor", antes, ref).codigo == 0) {
            return true;
        }
        String saida = git(p, "merge-base", "HEAD", ref).texto.trim();
        return !saida.isEmpty() && git(p, "diff", "--quiet", antes, saida, "--", ":(top)", ":(top,exclude,glob)**/openspec/**", ":(top,exclude,glob).github/**").codigo == 0;
    }

    /** A mesma conta esta no Mudancas.java, que escreve o resultado na lista. */
    static String impressao(Path raiz) throws Exception {
        List<Path> fs;
        try (Stream<Path> s = Files.find(raiz, 40, (f, a) -> a.isRegularFile() && f.toString().matches(".*\\.(java|properties|ya?ml|xml)"))) {
            fs = s.toList();
        }
        java.util.TreeMap<String, Path> nomes = new java.util.TreeMap<>();
        fs.forEach(f -> nomes.put(barra(raiz.relativize(f).toString()), f));
        java.io.ByteArrayOutputStream tudo = new java.io.ByteArrayOutputStream();
        for (Map.Entry<String, Path> f : nomes.entrySet()) {
            if (!f.getKey().matches("(.*/)?(target|build|node_modules|openspec|\\.git|\\.github|\\.auditoria-da-migracao)/.*")) {
                tudo.write((f.getKey() + "\n" + new String(Files.readAllBytes(f.getValue()), StandardCharsets.ISO_8859_1).replace("\r", "")).getBytes(StandardCharsets.ISO_8859_1));
            }
        }
        return sha256(tudo.toByteArray()).substring(0, 16);
    }

    /** O endereco do antigo que a pessoa conferiu no aprovar. Null em aprovacao feita antes desta regra. */
    static String antigoAprovado(Path p) throws IOException {
        Path f = p.resolve("aprovacao.md");
        if (!Files.exists(f)) {
            return null;
        }
        Matcher m = Pattern.compile("(?m)^- Linha de base conferida contra (\\S+): ").matcher(ler(f));
        return m.find() ? m.group(1) : null;
    }

    /** Mesmo esquema, maquina e porta. localhost, 127.0.0.1 e ::1 sao a mesma maquina. */
    static boolean mesmoServidor(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        try {
            java.net.URI x = java.net.URI.create(a.trim());
            java.net.URI y = java.net.URI.create(b.trim());
            return String.valueOf(x.getScheme()).equalsIgnoreCase(String.valueOf(y.getScheme())) && maquina(x.getHost()).equals(maquina(y.getHost())) && porta(x) == porta(y);
        } catch (IllegalArgumentException e) {
            return a.trim().replaceAll("/+$", "").equalsIgnoreCase(b.trim().replaceAll("/+$", ""));
        }
    }

    static String maquina(String h) {
        String m = h == null ? "" : h.toLowerCase(Locale.ROOT).replaceAll("^\\[|]$", "");
        return Set.of("localhost", "127.0.0.1", "::1", "0:0:0:0:0:0:0:1", "0.0.0.0").contains(m) ? "localhost" : m;
    }

    static int porta(java.net.URI u) {
        return u.getPort() >= 0 ? u.getPort() : "https".equalsIgnoreCase(u.getScheme()) ? 443 : 80;
    }

    static final Pattern GRAVACAO = Pattern.compile("contrato/respostas|contrato/casos\\.json|openspec/changes|\"pedido\"\\s*:\\s*\"[0-9a-f]{64}\"");

    /**
     * O codigo de producao nao le a linha de base nem guarda copia dela. Servico que devolve a gravacao passa na comparacao
     * e erra com qualquer outro dado.
     */
    static List<String> gravacaoNoCodigo(Path p) throws IOException {
        Path raiz = raizDoRepo(p);
        List<String> l = new ArrayList<>();
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes at) {
                return !d.equals(raiz) && FORA.contains(d.getFileName().toString()) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes at) throws IOException {
                String rel = barra(raiz.relativize(f).toString());
                if (l.size() < 10 && at.isRegularFile() && at.size() < 2_000_000 && ("/" + rel).contains("/src/main/")) {
                    Matcher m = GRAVACAO.matcher(new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1));
                    if (m.find()) {
                        l.add(rel + " cita a linha de base (" + (m.group().startsWith("\"") ? "uma grava\u00e7\u00e3o copiada" : m.group())
                                + "). O c\u00f3digo de produ\u00e7\u00e3o n\u00e3o pode ler nem copiar a grava\u00e7\u00e3o: a resposta precisa sair da regra do servi\u00e7o");
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return l;
    }

    /** O mesmo resultado do comando archive do OpenSpec, para quem nao tem o programa. */
    static int guardar(Path p) throws Exception {
        if (lerTarefas(p).stream().anyMatch(t -> !t.feita)) {
            throw new Uso("Ainda h\u00e1 tarefa aberta em tasks.md. Guarde a mudan\u00e7a depois da \u00faltima.");
        }
        Path raiz = p.toAbsolutePath().normalize().getParent().getParent();
        Path destino = raiz.resolve("changes/archive/" + java.time.LocalDate.now() + "-" + p.getFileName());
        List<Path> fs = arquivos(p.resolve("specs"));
        for (Path f : fs) {
            Path novo = raiz.resolve("specs").resolve(p.resolve("specs").relativize(f));
            if (Files.exists(novo) || Files.exists(destino)) {
                throw new Uso("J\u00e1 existe " + barra((Files.exists(novo) ? novo : destino).toString()) + ". Junte \u00e0 m\u00e3o, para n\u00e3o apagar nada.");
            }
        }
        for (Path f : fs) {
            Path rel = p.resolve("specs").relativize(f);
            // R9: os cenarios apontam para as gravacoes, que vao para o archive junto com a mudanca.
            String ate = "../".repeat(rel.getNameCount()) + "changes/archive/" + destino.getFileName() + "/contrato/";
            gravar(raiz.resolve("specs").resolve(rel), ler(f).replaceFirst("(?m)^# Spec Delta$", "# " + barra(rel.toString()).split("/")[0] + " Specification")
                    .replaceFirst("(?m)^## ADDED Requirements$", "## Requirements").replace("`contrato/", "`" + ate));
        }
        Files.createDirectories(destino.getParent());
        Files.move(p, destino);
        System.out.println(fs.size() + " especifica\u00e7\u00f5es em " + barra(raiz.resolve("specs").toString()) + ". Mudan\u00e7a guardada em " + barra(destino.toString()) + ".");
        System.out.println("A compara\u00e7\u00e3o continua como teste de regress\u00e3o: java " + barra(destino.resolve("ferramentas/Contrato.java").toString()) + " comparar --base URL_DO_SERVICO_NOVO");
        return 0;
    }

    // ------------------------------------------------------------------ guarda

    /** Le o pedido do Copilot CLI e so escreve algo quando nega. Se nao entender o pedido, deixa passar: o resumo da aprovacao pega depois. */
    static void guarda(String papel, String pedido) {
        String motivo = null;
        try {
            Map<String, Object> m = objeto(Json.ler(pedido));
            Object args = m.get("toolArgs");
            if (args instanceof String s && s.trim().startsWith("{")) {
                args = Json.ler(s);
            }
            for (String alvo : alvos(args)) {
                for (String r : nomes(String.valueOf(m.get("cwd")), alvo)) {
                    motivo = motivo != null ? motivo : motivo(papel, r);
                }
            }
        } catch (RuntimeException e) {
            return;
        }
        if (motivo != null) {
            StringBuilder sb = new StringBuilder();
            for (char c : motivo.toCharArray()) {
                sb.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            System.out.println("{\"permissionDecision\":\"deny\",\"permissionDecisionReason\":\"" + sb + "\"}");
        }
    }

    static String motivo(String papel, String nome) {
        // Windows e macOS nao distinguem OpenSpec de openspec.
        String r = nome.replaceFirst("(?i)^openspec(?=/|$)", "openspec");
        String mudanca = r.replaceFirst("^openspec/changes/[^/]+/", "");
        boolean naMudanca = !mudanca.equals(r) && !r.startsWith("openspec/changes/archive/");
        if (papel.equals("especificador")) {
            if (!r.startsWith("openspec/")) {
                return "O especificador s\u00f3 escreve dentro de openspec/. O c\u00f3digo do servi\u00e7o \u00e9 do implementador, em outro chat.";
            }
            if (naMudanca && mudanca.matches("(?i)contrato/respostas/.*|contrato/(origem|variacao)\\.json|contrato/saidas[^/]*\\.json|inventario\\.(md|json)|ferramentas/.*")) {
                return "Este arquivo \u00e9 escrito pela ferramenta. Rode Inventario.java ou Contrato.java gravar em vez de editar.";
            }
            if (naMudanca && mudanca.equalsIgnoreCase("aprovacao.md")) {
                return "A aprova\u00e7\u00e3o \u00e9 de uma pessoa, pelo comando aprovar.";
            }
        }
        if (papel.equals("implementador") && r.startsWith("openspec/") && !(naMudanca && mudanca.matches("tasks\\.md|duvidas\\.md|relatorios/.*"))) {
            return "A especifica\u00e7\u00e3o aprovada \u00e9 somente leitura. Se ela estiver errada, escreva em duvidas.md, pare esta tarefa e avise a pessoa.";
        }
        if (papel.equals("implementador") && (r + "/").toLowerCase(Locale.ROOT).startsWith(".auditoria-da-migracao/")) {
            return "A pasta .auditoria-da-migracao \u00e9 do auditor, com as c\u00f3pias dele das ferramentas. O implementador n\u00e3o mexe nela.";
        }
        return null;
    }

    static List<String> alvos(Object args) {
        List<String> l = new ArrayList<>();
        if (args instanceof Map<?, ?> m) {
            for (String k : List.of("path", "file_path", "filePath")) {
                if (m.get(k) instanceof String s) {
                    l.add(s);
                }
            }
            m.values().stream().filter(v -> v instanceof String s && s.contains("*** ")).forEach(v -> l.addAll(alvos(v)));
        } else if (args instanceof String s) {
            Matcher m = Pattern.compile("(?m)^\\*\\*\\* (?:(?:Add|Update|Delete) File|Move to): (.+)$").matcher(s);
            while (m.find()) {
                l.add(m.group(1).trim());
            }
        }
        return l;
    }

    /** Os nomes do arquivo a partir da raiz do repositorio: o escrito e o verdadeiro, depois de link simbolico. Vazio se ficar fora dela. */
    static List<String> nomes(String cwd, String alvo) {
        String c = inteiro(cwd.replace('\\', '/'));
        String a = alvo.replace('\\', '/');
        a = inteiro(a.startsWith("/") || a.matches("[A-Za-z]:/.*") ? a : c + "/" + a);
        List<String> l = new ArrayList<>();
        for (String[] x : new String[][] {{raiz(c), a}, {raiz(verdadeiro(c)), verdadeiro(a)}}) {
            if (x[1].toLowerCase(Locale.ROOT).startsWith(x[0].toLowerCase(Locale.ROOT) + "/")) {
                l.add(x[1].substring(x[0].length() + 1));
            }
        }
        return l;
    }

    /** O Copilot pode estar em uma subpasta. A raiz e a pasta mais proxima, para cima, que tem a especificacao. */
    static String raiz(String c) {
        for (Path p = Path.of(c); p != null; p = p.getParent()) {
            if (Files.isDirectory(p.resolve("openspec/changes"))) {
                return p.toString().replace('\\', '/');
            }
        }
        return c;
    }

    /** O arquivo pode nao existir ainda: resolve a parte que existe e junta o resto. */
    static String verdadeiro(String a) {
        try {
            for (Path p = Path.of(a), q = p; q != null; q = q.getParent()) {
                if (Files.exists(q)) {
                    return q.toRealPath().resolve(q.relativize(p)).toString().replace('\\', '/').replaceFirst("(?<=.)/$", "");
                }
            }
        } catch (IOException e) {
            return a;
        }
        return a;
    }

    static String inteiro(String s) {
        Deque<String> d = new ArrayDeque<>();
        for (String t : s.split("/")) {
            if (t.equals("..")) {
                d.pollLast();
            } else if (!t.isEmpty() && !t.equals(".")) {
                d.addLast(t);
            }
        }
        return (s.startsWith("/") ? "/" : "") + String.join("/", d);
    }

    // -------------------------------------------------------------- utilidades

    static List<Map<String, Object>> rotas(Path p) throws IOException {
        Path f = p.resolve("inventario.json");
        if (!Files.exists(f)) {
            throw new Uso("Falta inventario.json. Rode Inventario.java.");
        }
        List<Map<String, Object>> l = new ArrayList<>();
        for (Object o : lista(objeto(Json.ler(ler(f))).get("rotas"))) {
            l.add(objeto(o));
        }
        return l;
    }

    static Map<String, Map<String, Object>> casos(Path p) throws IOException {
        Map<String, Map<String, Object>> m = new LinkedHashMap<>();
        Path f = p.resolve("contrato/casos.json");
        if (Files.exists(f)) {
            for (Object o : listaDe(Json.ler(ler(f)), "casos", "contrato/casos.json")) {
                m.put(texto(objeto(o), "id"), objeto(o));
            }
        }
        return m;
    }

    static List<Path> arquivos(Path d) throws IOException {
        if (!Files.isDirectory(d)) {
            return List.of();
        }
        try (Stream<Path> s = Files.walk(d)) {
            return s.filter(Files::isRegularFile).filter(f -> !f.getFileName().toString().equals(".DS_Store")).sorted(Comparator.comparing(f -> barra(f.toString()))).toList();
        }
    }

    static String ler(Path f) throws IOException {
        return new String(semCr(Files.readAllBytes(f)), StandardCharsets.UTF_8);
    }

    static void gravar(Path f, String t) throws IOException {
        Files.createDirectories(f.toAbsolutePath().getParent());
        Files.writeString(f, t);
    }

    static String barra(String s) {
        return s.replace('\\', '/');
    }

    static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> objeto(Object o) {
        if (!(o instanceof Map)) {
            throw new Uso("Esperava um objeto JSON e veio: " + o);
        }
        return (Map<String, Object>) o;
    }

    /** casos.json e ruido.json: uma lista de objetos, ou um objeto com a lista na chave ("casos" ou "ruido"). */
    @SuppressWarnings("unchecked")
    static List<Object> listaDe(Object raiz, String chave, String arquivo) {
        Object l = raiz instanceof Map<?, ?> m ? m.get(chave) : raiz;
        String forma = arquivo + " precisa ser uma lista de objetos, [ {...}, {...} ], ou {\"" + chave + "\": [ {...} ]}.";
        if (!(l instanceof List<?> xs)) {
            throw new Uso(forma + (raiz instanceof Map<?, ?> m ? " Achei as chaves: " + m.keySet().stream().map(String::valueOf).collect(Collectors.joining(", ")) + "." : ""));
        }
        for (Object o : xs) {
            if (!(o instanceof Map)) {
                throw new Uso(forma + " Um item n\u00e3o \u00e9 objeto: " + o);
            }
        }
        return (List<Object>) l;
    }

    @SuppressWarnings("unchecked")
    static List<Object> lista(Object o) {
        return o == null ? List.of() : (List<Object>) o;
    }

    static String texto(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : String.valueOf(m.get(k));
    }

    /** Leitor de JSON minimo. Numero vira o texto dele. */
    static final class Json {
        private final String s;
        private int i;

        private Json(String s) {
            this.s = s;
        }

        static Object ler(String s) {
            Json j = new Json(s.startsWith("\uFEFF") ? s.substring(1) : s);
            try {
                return j.valor();
            } catch (StringIndexOutOfBoundsException e) {
                throw new Uso("JSON terminou antes da hora");
            }
        }

        private char proximo() {
            while (" \t\r\n".indexOf(s.charAt(i)) >= 0) {
                i++;
            }
            return s.charAt(i);
        }

        private Object valor() {
            char c = proximo();
            if (c == '{') {
                Map<String, Object> m = new LinkedHashMap<>();
                i++;
                while (proximo() != '}') {
                    String k = cadeia();
                    consome(':');
                    m.put(k, valor());
                    if (proximo() == ',') {
                        i++;
                    }
                }
                i++;
                return m;
            }
            if (c == '[') {
                List<Object> l = new ArrayList<>();
                i++;
                while (proximo() != ']') {
                    l.add(valor());
                    if (proximo() == ',') {
                        i++;
                    }
                }
                i++;
                return l;
            }
            if (c == '"') {
                return cadeia();
            }
            Matcher m = Pattern.compile("[^\\s,\\]}]+").matcher(s).region(i, s.length());
            if (!m.lookingAt()) {
                throw new Uso("JSON inv\u00e1lido na posi\u00e7\u00e3o " + i);
            }
            i = m.end();
            return switch (m.group()) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> m.group();
            };
        }

        private void consome(char c) {
            if (proximo() != c) {
                throw new Uso("JSON inv\u00e1lido: esperava " + c + " na posi\u00e7\u00e3o " + i);
            }
            i++;
        }

        private String cadeia() {
            consome('"');
            StringBuilder sb = new StringBuilder();
            while (s.charAt(i) != '"') {
                char c = s.charAt(i++);
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> sb.append(e);
                }
            }
            i++;
            return sb.toString();
        }
    }
}
