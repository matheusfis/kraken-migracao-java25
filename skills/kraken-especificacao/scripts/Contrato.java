import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.SSLSocketFactory;

/**
 * Grava as respostas HTTP do servico antigo e compara com as do servico novo.
 * Um arquivo so, sem dependencias. Roda no JDK 17 ou mais novo: java Contrato.java ajuda
 */
public class Contrato {

    static final String AJUDA = """
        Uso, na raiz do reposit\u00f3rio: java Contrato.java COMANDO [op\u00e7\u00f5es]

        sugerir          Escreve casos em contrato/casos.json a partir do invent\u00e1rio.
                         Rota sem caso ganha um rascunho com PREENCHER. Rota com uma chamada boa (a primeira
                         dela no arquivo) ganha as varia\u00e7\u00f5es que mais quebram numa troca de framework,
                         com c\u00f3digo ROTA-nnn-v-... ou GERAL-v-... S\u00f3 acrescenta; rode de novo quando quiser.
            [--faltam]            n\u00e3o escreve em casos.json: lista as varia\u00e7\u00f5es que faltam e n\u00e3o t\u00eam
                                  linha "Dispensa:" em specs/, e escreve o rascunho das dispensas em
                                  relatorios/variacoes-sem-caso.md. Sai com 1 se faltar alguma.
            [--chave ROTA:CAMPO]  a rota recusa valor repetido nesse campo: cada varia\u00e7\u00e3o que parou nesse erro
                                  ganha um valor pr\u00f3prio. O gravar avisa quando precisa. Se o campo tem d\u00edgito
                                  verificador, passe os valores: --chave ROTA:CAMPO=VALOR1,VALOR2

        gravar           Grava as respostas do servi\u00e7o ANTIGO (a linha de base).
            --base URL            ambiente de teste do servi\u00e7o antigo, nunca o de produ\u00e7\u00e3o
            --versao VERSAO       tag ou vers\u00e3o do WAR que est\u00e1 em produ\u00e7\u00e3o (vai para contrato/origem.json)
            [--regravar ID,ID]    regrava s\u00f3 estes casos (os demais ficam como est\u00e3o); aceita *, como ROTA-001-*
            [--espiao URL,URL]    avisa cada espi\u00e3o qual caso est\u00e1 rodando (espi\u00e3o com --destino)
            [--espera SEGUNDOS]   limite por chamada (padr\u00e3o 30)

        comparar         Chama o servi\u00e7o NOVO e compara com a linha de base.
            --base URL
            [--caso GLOB,GLOB]    compara s\u00f3 parte dos casos, por exemplo "ROTA-003-*". Os casos de outras rotas
                                  que gravam e v\u00eam antes rodam como preparo, sem entrar no veredito
            [--estrito]           ordem dos campos e detalhes de escrita tamb\u00e9m reprovam
            [--juntas N]          depois dos casos, repete-os com N chamadas ao mesmo tempo, para achar dado
                                  de uma chamada na resposta de outra (padr\u00e3o 20; 0 desliga)
            [--antigo URL]        o servi\u00e7o antigo em teste. Os casos que podem repetir (sem "repetir": false
                                  e sem depender de outro caso) s\u00e3o comparados com o antigo chamado agora, e
                                  n\u00e3o com a grava\u00e7\u00e3o: data do dia e dado do ambiente de teste mudam com o tempo.
                                  Caso que chamou outro sistema na grava\u00e7\u00e3o (est\u00e1 em contrato/saidas*.json)
                                  passa se cada campo bate com o antigo de agora ou com a grava\u00e7\u00e3o, porque o
                                  novo recebe do espi\u00e3o as respostas gravadas daquele sistema
            [--sem-escrita]       compara s\u00f3 os casos que podem repetir e cuja resposta n\u00e3o muda com os
                                  casos que gravam, para n\u00e3o gravar nem apagar dado
            [--reprise]           com --base no ANTIGO, reiniciado e com o banco de teste como na grava\u00e7\u00e3o:
                                  compara o antigo com a pr\u00f3pria grava\u00e7\u00e3o e escreve relatorios/reprise.md.
                                  O que muda no pr\u00f3prio antigo vira alarme falso no fim; o conferir cobra.
                                  Os casos que gravam rodam de novo e gravam e apagam dado no antigo
            [--espiao URL,URL]    os espi\u00f5es com --repetir; espi\u00e3o que repassa trocaria contrato/saidas*.json
            [--espera SEGUNDOS]

        cobertura        Mostra rota do invent\u00e1rio sem caso gravado.
            [--log ARQ,ARQ]       l\u00ea o log de acesso e aponta rota fora do invent\u00e1rio e status nunca gravado
                                  (mostra s\u00f3 totais; o log n\u00e3o \u00e9 copiado)

        conferir         Confere se a linha de base foi alterada depois de gravada.

        regras           L\u00ea contrato/ruido.json e desvios.md como o comparar l\u00ea. Sai com 2 e mostra a linha,
                         se o comparar recusar alguma. O conferir, o aprovar e o pronto do Espec rodam este comando.

        ambiente         Lista as vari\u00e1veis de ambiente que os casos usam e diz se cada uma est\u00e1 definida
                         neste terminal, sem mostrar o valor. Sai com 1 se faltar alguma, e com 2 se o valor
                         de uma senha, token ou chave estiver escrito em arquivo do reposit\u00f3rio.

        espiao           Fica entre o servi\u00e7o e um sistema que ele chama, e grava as chamadas.
            --porta N
            --destino URL         repassa ao sistema real e grava (use no gravar, com o servi\u00e7o antigo).
                                  Nos casos -v-vizinho-404, -v-vizinho-500 e -v-vizinho-vazio, simula a falha sozinho.
            --repetir             responde com o que foi gravado (use no comparar, na reprise e no fim)
            [--nome SISTEMA]      um nome por sistema, quando houver mais de um

        comparar-saidas  Compara as chamadas que o antigo e o novo fizeram a outros sistemas.
            [--nome SISTEMA]

        Nos casos, ${env:NOME} traz o valor da vari\u00e1vel de ambiente NOME, e ${basico:USUARIO:NOME} monta o
        Authorization: Basic de USUARIO com a senha que est\u00e1 na vari\u00e1vel NOME. O valor n\u00e3o passa por arquivo.
        ${base64:CHARSET:texto} vira o base64 do texto, para um token inventado, como ${base64:ISO-8859-1:0001JO\u00c3O}.
        O gravar e o comparar param antes da primeira chamada se faltar vari\u00e1vel, e listam todas de uma vez.

        Todos aceitam --pasta DIR (padr\u00e3o openspec/changes/migrar-java25; se ela n\u00e3o existir, a mais
        nova de openspec/changes/archive/*-migrar-java25, para a compara\u00e7\u00e3o seguir como teste de regress\u00e3o).
        Dentro dela:
          contrato/casos.json      os casos            contrato/respostas/   a linha de base
          contrato/ruido.json      campos que mudam    desvios.md            diferen\u00e7as que uma pessoa aceitou
          contrato/origem.json     de onde veio        contrato/variacao.json  o que mudou entre duas chamadas iguais
          inventario.json          as rotas            relatorios/           o que esta ferramenta escreve; vai no commit
        --casos, --ouro, --ruido, --desvios, --inventario e --relatorio trocam cada caminho.

        C\u00f3digo de sa\u00edda: 0 igual, 1 diferente ou incompleto, 2 erro de uso ou arquivo alterado.
        """;

    /** Cabecalhos que so dizem respeito ao transporte ou a identidade do servidor. Nao reprovam, mas aparecem no relatorio. */
    static final Set<String> TRANSPORTE = Set.of("date", "connection", "keep-alive", "transfer-encoding", "content-length",
            "server", "x-powered-by", "$wsep");

    /** O mesmo, para as chamadas que o servico faz a outros sistemas. */
    static final Set<String> TRANSPORTE_SAIDA = Set.of("host", "connection", "keep-alive", "transfer-encoding", "content-length",
            "user-agent", "accept-encoding", "upgrade", "http2-settings", "cache-control", "pragma");

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || args[0].equals("ajuda") || args[0].equals("--help")) {
            System.out.print(AJUDA);
            return;
        }
        System.setProperty("jdk.httpclient.allowRestrictedHeaders", "host,connection,expect,upgrade,content-length");
        telaSemAcento();
        Map<String, String> op = opcoes(args);
        int saida;
        try {
            saida = switch (args[0]) {
                case "sugerir" -> sugerir(op);
                case "gravar" -> gravar(op);
                case "comparar" -> comparar(op);
                case "cobertura" -> cobertura(op);
                case "conferir" -> conferir(op);
                case "regras" -> regras(op);
                case "ambiente" -> ambiente(op);
                case "espiao" -> espiao(op);
                case "comparar-saidas" -> compararSaidas(op);
                default -> throw new Uso("Comando desconhecido: " + args[0] + ". Rode: java Contrato.java ajuda");
            };
        } catch (Uso e) {
            System.out.println("ERRO: " + e.getMessage());
            saida = 2;
        }
        if (saida >= 0) {
            System.exit(saida);
        }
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

    static class Uso extends RuntimeException {
        Uso(String m) { super(m); }
    }

    /** O caso usa um valor que outro caso devia ter guardado. Reprova este caso, mas nao para os outros. */
    static class SemValor extends Uso {
        SemValor(String m) { super(m); }
    }

    static Map<String, String> opcoes(String[] args) {
        Map<String, String> op = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            if (!args[i].startsWith("--")) {
                throw new Uso("Argumento fora de lugar: " + args[i]);
            }
            String nome = args[i].substring(2);
            boolean temValor = i + 1 < args.length && !args[i + 1].startsWith("--");
            op.put(nome, temValor ? args[++i] : "sim");
        }
        return op;
    }

    /** Caminho de um arquivo do processo: o que veio na opcao ou o lugar padrao dentro da pasta da mudanca. */
    static Path lugar(Map<String, String> op, String nome, String padrao) {
        String v = op.get(nome);
        return v != null && !v.equals("sim") ? Path.of(v) : (op.containsKey("pasta") ? Path.of(op.get("pasta")) : pastaPadrao()).resolve(padrao);
    }

    static Path pastaPadrao;

    /** Depois do guardar, a mudanca vai para o archive. A comparacao continua valendo como teste de regressao do servico novo. */
    static synchronized Path pastaPadrao() {
        if (pastaPadrao != null) {
            return pastaPadrao;
        }
        pastaPadrao = Path.of("openspec/changes/migrar-java25");
        Path archive = Path.of("openspec/changes/archive");
        if (!Files.isDirectory(pastaPadrao) && Files.isDirectory(archive)) {
            try (Stream<Path> s = Files.list(archive)) {
                s.filter(Files::isDirectory).filter(d -> d.getFileName().toString().matches("\\d{4}-\\d{2}-\\d{2}-migrar-java25"))
                        .max(Comparator.comparing(d -> d.getFileName().toString())).ifPresent(d -> {
                            pastaPadrao = d;
                            System.out.println("Usando a mudan\u00e7a guardada em " + d.toString().replace('\\', '/') + ".");
                        });
            } catch (IOException e) {
                // fica o padrao; o erro aparece ao abrir o arquivo
            }
        }
        return pastaPadrao;
    }

    static String exige(Map<String, String> op, String nome) {
        String v = op.get(nome);
        if (v == null || v.equals("sim")) {
            throw new Uso("Falta a op\u00e7\u00e3o --" + nome);
        }
        return v;
    }

    // ----------------------------------------------------------------- sugerir

    static int sugerir(Map<String, String> op) throws IOException {
        Path arqInv = lugar(op, "inventario", "inventario.json");
        if (!Files.exists(arqInv)) {
            throw new Uso("Falta " + arqInv + ". Rode antes o Inventario.java.");
        }
        Map<String, Object> inv = objeto(Json.ler(Files.readString(arqInv)));
        List<Object> rotas = lista(inv.get("rotas"));
        Path arq = lugar(op, "casos", "contrato/casos.json");
        Object raiz = Files.exists(arq) ? Json.ler(Files.readString(arq)) : new ArrayList<Object>();
        List<Object> casos = listaDe(raiz, "casos", arq);
        Set<String> ids = casos.stream().map(c -> texto(objeto(c), "id")).collect(Collectors.toCollection(LinkedHashSet::new));
        List<Map<String, Object>> semBase = new ArrayList<>();
        List<String> comPreencher = new ArrayList<>();
        int novos = 0;
        List<Map<String, Object>> variacoes = new ArrayList<>();
        Map<String, Object> leitura = null;
        boolean leituraJson = false;
        Map<String, Object> consulta = null;
        Map<String, Object> formulario = null;
        Map<String, Object> upload = null;
        List<Lugar> campos = new ArrayList<>();
        Set<String> comSaida = casosComSaida(arq.toAbsolutePath().getParent());
        for (Object o : rotas) {
            Map<String, Object> rota = objeto(o);
            String id = texto(rota, "id");
            Map<String, Object> base = casos.stream().map(Contrato::objeto)
                    .filter(c -> texto(c, "id").startsWith(id + "-") && !texto(c, "id").startsWith(id + "-v-")).findFirst().orElse(null);
            if (base == null) {
                semBase.add(rota);
                continue;
            }
            if (Json.compacto(base).contains("PREENCHER")) {
                comPreencher.add(id);
                continue;
            }
            if (doServidor(rota)) {
                continue;
            }
            variacoes.addAll(variacoesDaRota(rota, base));
            casos.stream().map(Contrato::objeto).filter(c -> texto(c, "id").startsWith(id + "-") && !texto(c, "id").startsWith(id + VIZINHO) && comSaida.contains(texto(c, "id")))
                    .findFirst().ifPresent(c -> List.of("404", "500", "vazio").forEach(r -> variacoes.add(copia(c, id + VIZINHO + r))));
            lugares(texto(rota, "id"), base, camposDoCorpo(rota), base.get("corpo"), List.of(), campos);
            if (consulta == null && lista(rota.get("parametros")).stream().anyMatch(x -> "QueryParam".equals(texto(objeto(x), "origem")))) {
                consulta = base;
            }
            if (formulario == null && base.get("corpoTexto") != null && tipoDoPedido(base).startsWith("application/x-www-form-urlencoded")) {
                formulario = base;
            }
            if (upload == null && lista(base.get("partes")).stream().anyMatch(x -> objeto(x).get("arquivo") != null || objeto(x).get("nomeDoArquivo") != null)) {
                upload = base;
            }
            boolean json = String.valueOf(texto(rota, "produz")).contains("json");
            if (texto(rota, "verbo").equals("GET") && !texto(base, "caminho").contains("${") && (leitura == null || json && !leituraJson)) {
                leitura = base;
                leituraJson = json;
            }
        }
        if (leitura != null) {
            variacoes.addAll(variacoesGerais(inv, rotas, leitura));
        }
        variacoes.addAll(variacoesDeLimite(consulta, formulario, upload));
        variacoes.addAll(variacoesDeTipo(campos, variacoes));
        if (op.containsKey("faltam")) {
            Map<String, Map<String, Object>> novas = new LinkedHashMap<>();
            variacoes.stream().filter(v -> !ids.contains(texto(v, "id"))).forEach(v -> novas.putIfAbsent(texto(v, "id"), v));
            return faltam(op, semBase, comPreencher, new ArrayList<>(novas.keySet()), leitura == null && !rotas.isEmpty());
        }
        semBase.forEach(r -> casos.add(rascunho(r)));
        int rascunhos = semBase.size();
        int pendentes = comPreencher.size() + (int) semBase.stream().filter(r -> !doServidor(r)).count();
        for (Map<String, Object> v : variacoes) {
            if (ids.add(texto(v, "id"))) {
                casos.add(v);
                novos++;
            }
        }
        if (arq.toAbsolutePath().getParent() != null) {
            Files.createDirectories(arq.toAbsolutePath().getParent());
        }
        Object escrito = Json.ler(Json.escrever(raiz instanceof Map ? raiz : casos));
        String comValor = op.containsKey("chave") ? chavePorCaso(op, listaDe(escrito, "casos", arq)) : null;
        Files.writeString(arq, Json.escrever(escrito) + "\n");
        System.out.println(rascunhos + " rascunhos e " + novos + " varia\u00e7\u00f5es novas em " + arq + ".");
        int publicos = lista(inv.get("arquivosPublicos")).size();
        if (publicos > 60) {
            System.out.println("AVISO: h\u00e1 " + publicos + " arquivos p\u00fablicos em src/main/webapp, e s\u00f3 os 60 primeiros ganham caso. Escreva \u00e0 m\u00e3o um caso para cada tipo de arquivo que ficou de fora.");
        }
        if (comValor != null) {
            System.out.println(comValor);
            return pendentes > 0 ? 1 : 0;
        }
        if (pendentes > 0) {
            System.out.println(pendentes + " rota(s) com rascunho: troque cada PREENCHER por um valor de teste que d\u00ea sucesso e rode sugerir de novo.");
            return 1;
        }
        if (leitura == null) {
            System.out.println("Nenhuma rota GET com chamada boa: as varia\u00e7\u00f5es GERAL-v-... n\u00e3o foram escritas.");
        }
        System.out.println("Agora escreva os casos das regras de neg\u00f3cio, que s\u00f3 a leitura do c\u00f3digo mostra, e rode gravar.");
        return 0;
    }

    /** Rota que o servidor publica sozinho, por uma feature do server.xml. Basta um GET simples, sem variacoes (R11). */
    static boolean doServidor(Map<String, Object> rota) {
        return "servidor".equals(texto(rota, "origem"));
    }

    /** O comando exato, com a copia da ferramenta que fica na pasta da mudanca. */
    static String comando(Map<String, String> op, String resto) {
        String pasta = (op.containsKey("pasta") ? Path.of(op.get("pasta")) : pastaPadrao()).toString().replace('\\', '/');
        return "java " + pasta + "/ferramentas/Contrato.java " + resto + (op.containsKey("pasta") ? " --pasta " + pasta : "");
    }

    /**
     * Para o conferir da especificacao: o que o sugerir escreveria e ainda nao esta em casos.json, tirando o que
     * uma pessoa dispensou em specs/. A regra das variacoes fica aqui, num lugar so.
     */
    static int faltam(Map<String, String> op, List<Map<String, Object>> semBase, List<String> comPreencher, List<String> novas, boolean semLeitura)
            throws IOException {
        List<Dispensa> ds = dispensas(lugar(op, "specs", "specs"));
        List<String> faltas = new ArrayList<>();
        semBase.forEach(r -> faltas.add(texto(r, "id") + " n\u00e3o tem caso de sucesso em contrato/casos.json. Rode: " + comando(op, "sugerir")));
        comPreencher.forEach(r -> faltas.add(r + " ainda tem PREENCHER no caso de sucesso. Troque por um valor de teste e rode: " + comando(op, "sugerir")));
        ds.stream().filter(d -> d.erro != null).forEach(d -> faltas.add(d.erro));
        Map<String, List<String>> porRota = new TreeMap<>();
        for (String id : novas) {
            Dispensa d = ds.stream().filter(x -> x.erro == null && x.cobre(id)).findFirst().orElse(null);
            if (d != null) {
                d.usos++;
            } else {
                porRota.computeIfAbsent(id.replaceFirst("-v-.*", ""), k -> new ArrayList<>()).add(id);
            }
        }
        Map<String, String> mudos = new LinkedHashMap<>();
        naoMostrados(op).forEach((id, texto) -> {
            // Aqui a dispensa vale so pelo nome inteiro: GERAL-v-* esconderia o CORS e o idioma sem ninguem ler o que ficou sem prova.
            Dispensa d = ds.stream().filter(x -> x.erro == null && x.padrao.equals(id)).findFirst().orElse(null);
            if (d != null) {
                d.usos++;
            } else {
                mudos.put(id, texto);
            }
        });
        mudos.forEach((id, texto) -> faltas.add(texto + " (" + id + ")"));
        porRota.forEach((r, l) -> faltas.add(r + ": " + l.size() + " varia\u00e7\u00e3o(\u00f5es) sem caso, como " + String.join(", ", l.subList(0, Math.min(3, l.size())))
                + (l.size() > 3 ? " e mais " + (l.size() - 3) : "")));
        Path rascunho = lugar(op, "rascunho", "relatorios/variacoes-sem-caso.md");
        if (!porRota.isEmpty() || !mudos.isEmpty()) {
            StringBuilder sb = new StringBuilder("# Varia\u00e7\u00f5es sem caso\n\n"
                    + "O caminho normal \u00e9 criar e gravar os casos: `" + comando(op, "sugerir") + "` e depois `" + comando(op, "gravar --base URL --versao VERSAO") + "`.\n\n"
                    + "Se uma varia\u00e7\u00e3o n\u00e3o pode ser gravada no ambiente de teste, cole a linha dela no requisito da rota, em specs/, e troque PREENCHER pelo motivo. "
                    + "Um padr\u00e3o com * cobre v\u00e1rias varia\u00e7\u00f5es da mesma rota. Quem aprova v\u00ea cada dispensa.\n");
            porRota.forEach((r, l) -> {
                sb.append("\n## ").append(r.equals("GERAL") ? "GERAL (specs/comportamento-geral/spec.md)" : r).append("\n\n");
                l.forEach(id -> sb.append("Dispensa: ").append(id).append(": PREENCHER\n"));
            });
            if (!mudos.isEmpty()) {
                sb.append("\n## O que o c\u00f3digo l\u00ea ou escreve e nenhum caso mostra (specs/comportamento-geral/spec.md)\n\n"
                        + "Escreva \u00e0 m\u00e3o um caso em que cada item aparece, porque uma regra que nenhum caso mostra pode sumir na migra\u00e7\u00e3o sem ningu\u00e9m ver. "
                        + "A Dispensa \u00e9 para o que o ambiente de teste n\u00e3o consegue produzir, e aqui ela leva o nome inteiro, sem *.\n\n");
                mudos.forEach((id, texto) -> sb.append("<!-- ").append(texto).append(" -->\nDispensa: ").append(id).append(": PREENCHER\n"));
            }
            if (rascunho.toAbsolutePath().getParent() != null) {
                Files.createDirectories(rascunho.toAbsolutePath().getParent());
            }
            Files.writeString(rascunho, sb.toString());
        }
        faltas.forEach(f -> System.out.println("FALTA " + f));
        ds.stream().filter(d -> d.erro == null && d.usos == 0).forEach(d -> System.out.println("AVISO " + d.onde + ": a Dispensa " + d.padrao + " n\u00e3o cobre nenhuma varia\u00e7\u00e3o que falta. Apague a linha."));
        if (semLeitura) {
            System.out.println("AVISO nenhuma rota GET tem chamada boa, ent\u00e3o as varia\u00e7\u00f5es GERAL-v-... n\u00e3o existem. Escreva casos GERAL- \u00e0 m\u00e3o para endere\u00e7o errado e Accept estranho.");
        }
        avisarRepetidos(op, lugar(op, "ouro", "contrato/respostas"));
        long dispensadas = ds.stream().filter(d -> d.erro == null).mapToInt(d -> d.usos).sum();
        if (faltas.isEmpty()) {
            System.out.println("Nenhuma varia\u00e7\u00e3o falta" + (dispensadas > 0 ? " (" + dispensadas + " dispensadas em specs/)" : "") + ".");
            return 0;
        }
        if (!mudos.isEmpty()) {
            System.out.println("Pr\u00f3ximo passo: escreva \u00e0 m\u00e3o um caso para cada item que o c\u00f3digo l\u00ea ou escreve, e grave. O nome entre par\u00eanteses s\u00f3 serve para a Dispensa, em specs/comportamento-geral/spec.md.");
        }
        if (!porRota.isEmpty()) {
            System.out.println("Pr\u00f3ximo passo: " + comando(op, "sugerir") + " e depois gravar. Se n\u00e3o der para gravar, as linhas de Dispensa est\u00e3o em " + rascunho.toString().replace('\\', '/'));
        }
        return 1;
    }

    /**
     * O que o codigo le do pedido ou escreve na resposta, e que nenhum caso gravado mostra. A comparacao so prova o que aparece em algum caso:
     * sem esta conferencia, a regra do CORS ou a mensagem em outro idioma some na migracao, e o veredito sai IGUAL.
     */
    static Map<String, String> naoMostrados(Map<String, String> op) throws IOException {
        Map<String, String> faltam = new LinkedHashMap<>();
        Path inventario = lugar(op, "inventario", "inventario.json");
        Path ouro = lugar(op, "ouro", "contrato/respostas");
        List<Object> conversa = lista(objeto(Json.ler(Files.readString(inventario))).get("conversa"));
        if (!Files.isDirectory(ouro)) {
            return faltam;
        }
        datasSemZero(ouro, faltam);
        Set<String> comSaida = casosComSaida(ouro.toAbsolutePath().getParent());
        for (Caso c : lerCasos(op)) {
            // Um 409 por dado repetido sai antes da chamada: o caso parece provar a falha do outro sistema, e nao prova nada.
            if (c.id.contains(VIZINHO) && Files.exists(ouro.resolve(c.id + ".json")) && !comSaida.contains(c.id)) {
                faltam.put(c.id, "O caso " + c.id + " n\u00e3o chegou a chamar o outro sistema na grava\u00e7\u00e3o. Troque os dados dele por outros que cheguem, ou passe o espi\u00e3o no gravar, e grave de novo");
            }
        }
        if (conversa.isEmpty()) {
            return faltam;
        }
        Set<String> enviados = new HashSet<>();
        Set<String> idiomas = new HashSet<>();
        boolean sublinhado = false;
        StringBuilder pedidos = new StringBuilder();
        for (Caso c : lerCasos(op)) {
            for (Map.Entry<String, ?> x : c.cabecalhos.entrySet()) {
                enviados.add(x.getKey().toLowerCase(Locale.ROOT));
                if (x.getKey().equalsIgnoreCase("Accept-Language")) {
                    Stream.of(String.valueOf(x.getValue()).toLowerCase(Locale.ROOT).split("[^a-z]+")).forEach(idiomas::add);
                    sublinhado |= String.valueOf(x.getValue()).contains("_");
                }
            }
            pedidos.append(c.caminho).append(" ").append(c.corpo).append('\n');
        }
        Set<String> devolvidos = new HashSet<>();
        Set<String> status = new HashSet<>();
        try (Stream<Path> s = Files.list(ouro)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".json")).toList()) {
                Map<String, Object> r = objeto(Json.ler(Files.readString(f)));
                status.add(String.valueOf(r.get("status")));
                objeto(r.get("cabecalhos")).keySet().forEach(h -> devolvidos.add(h.toLowerCase(Locale.ROOT)));
            }
        }
        if (status.isEmpty()) {
            return faltam;
        }
        for (Object o : conversa) {
            Map<String, Object> m = objeto(o);
            String nome = texto(m, "nome");
            String minusculo = nome.toLowerCase(Locale.ROOT);
            List<Object> lugares = lista(m.get("onde"));
            String onde = lugares.get(0) + (lugares.size() > 1 ? " e mais " + (lugares.size() - 1) : "");
            String id = "GERAL-v-" + texto(m, "tipo") + "-" + minusculo.replaceAll("[^a-z0-9]+", "-");
            boolean lingua = texto(m, "tipo").equals("le") && minusculo.equals("accept-language");
            boolean falta = lingua ? !sublinhado : switch (texto(m, "tipo")) {
                case "le" -> Stream.of(minusculo.split("\\|")).noneMatch(enviados::contains);
                case "escreve" -> !devolvidos.contains(minusculo);
                case "status" -> !status.contains(nome);
                case "idioma" -> !idiomas.contains(minusculo);
                case "parametro" -> !Pattern.compile("[?& \\n]" + Pattern.quote(nome) + "=").matcher(pedidos).find();
                default -> false;
            };
            if (falta) {
                faltam.put(id, switch (texto(m, "tipo")) {
                    case "le" -> "O c\u00f3digo l\u00ea o cabe\u00e7alho " + nome.replace("|", " ou ") + " em " + onde + (lingua
                            ? ", e nenhum caso manda um idioma com sublinhado, como pt_BR, que o Liberty aceita e o Spring recusa" : ", e nenhum caso manda esse cabe\u00e7alho");
                    case "escreve" -> "O c\u00f3digo escreve o cabe\u00e7alho " + nome + " em " + onde + ", e nenhuma resposta gravada tem esse cabe\u00e7alho";
                    case "status" -> "O c\u00f3digo responde " + nome + " em " + onde + ", e nenhuma resposta gravada tem esse status";
                    case "idioma" -> "H\u00e1 mensagens em outro idioma em " + onde + ", e nenhum caso manda Accept-Language: " + nome;
                    default -> "O c\u00f3digo l\u00ea o par\u00e2metro " + nome + " em " + onde + ", e nenhum caso manda esse par\u00e2metro";
                });
            }
        }
        return faltam;
    }

    static final String MES = "(?:jan|fev|feb|mar|abr|apr|mai|may|jun|jul|ago|aug|set|sep|out|oct|nov|dez|dec)\\p{L}*";
    static final Pattern DATA_ESCRITA = Pattern.compile("(?<![\\d/.:-])(?:(?<a>\\d{1,2})(?:(?: de | |-|\\.)(?<b>" + MES + "|\\d{1,2})(?: de |[. ,-]+)\\d{4}|/(?<c>" + MES + "|\\d{1,2})/(?:\\d{4}|\\d\\d))"
            + "|(?<d>" + MES + ") (?<e>\\d{1,2}),? \\d{4})(?![./-]?\\d)(?:\\D{1,5}(?<h>\\d{1,2}):\\d\\d)?", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /**
     * Linha G2: um campo com a data escrita, como "14 de Fevereiro de 2026" ou "14/02/2026 10:30", so mostra se o dia, o mes e a hora ganham
     * um zero quando algum deles e menor que 10. A data ISO fica de fora, porque nela o zero e fixo.
     */
    static void datasSemZero(Path ouro, Map<String, String> faltam) throws IOException {
        Map<String, List<Matcher>> escritas = new TreeMap<>();
        try (Stream<Path> s = Files.list(ouro)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".json")).sorted().toList()) {
                Map<String, Object> r = objeto(Json.ler(Files.readString(f)));
                Object corpo = r.get("corpo");
                if (corpo instanceof String t && !t.startsWith("<!DOCTYPE") && !t.startsWith("<html")) {
                    try {
                        corpo = t.startsWith("{") || t.startsWith("[") ? Json.ler(t) : corpo;
                    } catch (RuntimeException e) {
                        corpo = t;
                    }
                    juntarDatas(corpo, "texto da " + f.getFileName().toString().replaceAll("^((?:ROTA-)?[^-.]+).*", "$1"), escritas);
                }
            }
        }
        escritas.forEach((campo, datas) -> {
            List<String> falta = new ArrayList<>();
            for (String[] parte : new String[][] {{"dia", "a", "e"}, {"m\u00eas", "b", "c"}, {"hora", "h", "h"}}) {
                List<String> vistos = datas.stream().flatMap(m -> Stream.of(m.group(parte[1]), m.group(parte[2]))).filter(x -> x != null && x.matches("\\d+")).toList();
                if (!vistos.isEmpty() && vistos.stream().allMatch(x -> Integer.parseInt(x) > 9)) {
                    falta.add(parte[0]);
                }
            }
            if (!falta.isEmpty()) {
                faltam.put("GERAL-v-data-" + Normalizer.normalize(campo, Normalizer.Form.NFD).toLowerCase(Locale.ROOT).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", "-"),
                        "Nenhuma resposta gravada tem, em " + campo + ", uma data com " + String.join(" e ", falta) + " de 1 a 9 (" + datas.get(0).group().trim()
                                + "). Sem isso, ningu\u00e9m v\u00ea se o servi\u00e7o novo p\u00f5e um zero na frente. Grave um caso com uma data assim");
            }
        });
    }

    static void juntarDatas(Object no, String campo, Map<String, List<Matcher>> escritas) {
        if (no instanceof Map<?, ?>) {
            objeto(no).forEach((k, v) -> juntarDatas(v, k, escritas));
        } else if (no instanceof List<?> itens) {
            itens.forEach(x -> juntarDatas(x, campo, escritas));
        } else if (no instanceof String s) {
            for (Matcher m = DATA_ESCRITA.matcher(s); m.find(); m = DATA_ESCRITA.matcher(s).region(m.end(), s.length())) {
                escritas.computeIfAbsent(campo, x -> new ArrayList<>()).add(m);
            }
        }
    }

    /**
     * A variacao -v-proxy manda o mesmo corpo do caso de sucesso. Se ela e recusada, algum campo nao pode repetir, e as variacoes da
     * rota param nesse erro antes de provar o que o nome diz: um campo nulo tratado de outro jeito passaria sem ninguem ver.
     */
    static void avisarRepetidos(Map<String, String> op, Path ouro) throws IOException {
        Path arq = lugar(op, "casos", "contrato/casos.json");
        if (!Files.exists(arq)) {
            return;
        }
        List<String> ids = listaDe(Json.ler(Files.readString(arq)), "casos", arq).stream().map(c -> texto(objeto(c), "id")).toList();
        for (String proxy : ids) {
            if (!proxy.endsWith("-v-proxy")) {
                continue;
            }
            String rota = proxy.replace("-v-proxy", "");
            String base = ids.stream().filter(i -> i.startsWith(rota + "-") && !i.startsWith(rota + "-v-")).findFirst().orElse(null);
            int certo = base == null ? 0 : statusGravado(ouro, base);
            int repetido = statusGravado(ouro, proxy);
            if (certo / 100 != 2 || repetido < 400) {
                continue;
            }
            int presas = 0;
            for (String i : ids) {
                presas += i.startsWith(rota + "-v-") && statusGravado(ouro, i) == repetido ? 1 : 0;
            }
            System.out.println("AVISO " + rota + ": " + base + " respondeu " + certo + ", e o mesmo corpo na segunda vez (" + proxy + ") respondeu " + repetido + ". Algum campo n\u00e3o pode repetir, e "
                    + presas + (presas == 1 ? " varia\u00e7\u00e3o parou" : " varia\u00e7\u00f5es pararam") + " nesse erro sem provar o que o nome diz. Ache o campo no c\u00f3digo e rode: " + comando(op, "sugerir --chave " + rota + ":CAMPO"));
        }
    }

    static int statusGravado(Path ouro, String id) throws IOException {
        Path f = ouro.resolve(id + ".json");
        return Files.exists(f) && objeto(Json.ler(Files.readString(f))).get("status") instanceof Json.Num n ? n.valor().intValue() : 0;
    }

    /**
     * Da um valor proprio no campo a cada variacao que parou no mesmo erro da -v-proxy, ou a todas, se ainda nao ha gravacao.
     * Quando a -v-proxy ja tem valor proprio, so as variacoes novas, ainda sem gravacao, ganham o seu. A que testa o proprio campo, com ele nulo ou vazio, fica como esta.
     */
    static String chavePorCaso(Map<String, String> op, List<Object> casos) throws IOException {
        Matcher m = Pattern.compile("([^:=]+):([^:=]+)(?:=(.+))?").matcher(op.get("chave"));
        if (!m.matches()) {
            throw new Uso("Use --chave ROTA-nnn:campo, com o nome do campo como ele vai no pedido, ou --chave ROTA-nnn:campo=VALOR1,VALOR2.");
        }
        String rota = m.group(1);
        String campo = m.group(2);
        Map<String, Object> base = casos.stream().map(Contrato::objeto).filter(c -> texto(c, "id").startsWith(rota + "-") && !texto(c, "id").startsWith(rota + "-v-"))
                .findFirst().orElseThrow(() -> new Uso("N\u00e3o achei o caso de sucesso de " + rota + " em contrato/casos.json."));
        String valor = valorDoCampo(doPedido(base), campo);
        if (valor == null) {
            throw new Uso("N\u00e3o achei o campo " + campo + " com um valor simples no pedido de " + texto(base, "id") + ".");
        }
        Path ouro = lugar(op, "ouro", "contrato/respostas");
        // Com valores de quem conhece a regra, e a -v-proxy ainda com erro na grava\u00e7\u00e3o, o valor pr\u00f3prio de antes foi recusado: troca todas de novo.
        boolean recusado = m.group(3) != null && statusGravado(ouro, rota + "-v-proxy") >= 400;
        boolean soNovas = !recusado && casos.stream().map(Contrato::objeto).filter(c -> texto(c, "id").equals(rota + "-v-proxy"))
                .anyMatch(c -> !valor.equals(valorDoCampo(doPedido(c), campo)));
        int repetido = soNovas ? 0 : statusGravado(ouro, rota + "-v-proxy");
        List<Map<String, Object>> presas = new ArrayList<>();
        for (Object o : casos) {
            Map<String, Object> c = objeto(o);
            String daqui = texto(c, "id").startsWith(rota + "-v-") ? valorDoCampo(doPedido(c), campo) : null;
            int status = statusGravado(ouro, texto(c, "id"));
            if (daqui != null && (repetido == 0 ? daqui.equals(valor) && (!soNovas || status == 0) : repetido >= 400 && (status == 0 || status == repetido) && formatoDoValor(daqui).equals(formatoDoValor(valor)))) {
                presas.add(c);
            }
        }
        if (presas.isEmpty()) {
            return "Nenhuma varia\u00e7\u00e3o de " + rota + " parou por repetir " + campo + ".";
        }
        List<String> valores = m.group(3) == null ? List.of() : Stream.of(m.group(3).split(",")).map(String::trim).distinct().toList();
        if (m.group(3) != null && valores.size() < presas.size()) {
            throw new Uso("S\u00e3o " + presas.size() + " varia\u00e7\u00f5es de " + rota + " para " + valores.size() + (valores.size() == 1 ? " valor" : " valores diferentes") + ". Passe um valor para cada uma.");
        }
        int n = 0;
        for (Map<String, Object> c : presas) {
            Map<String, Object> pedido = doPedido(c);
            String daqui = valorDoCampo(pedido, campo);
            trocarCampo(pedido, campo, daqui, valores.isEmpty() ? outroValor(valor, n + 1) : valores.get(n));
            c.putAll(pedido);
            n++;
        }
        return n + (n == 1 ? " varia\u00e7\u00e3o" : " varia\u00e7\u00f5es") + " de " + rota + " com valor pr\u00f3prio em " + campo + ". Volte o antigo ao estado do come\u00e7o e grave tudo de novo, com --regravar '*'."
                + (valores.isEmpty() ? " Se o antigo recusar os valores, porque o campo tem d\u00edgito verificador ou outra regra, passe " + n + " valores certos: --chave " + rota + ":" + campo + "=VALOR1,VALOR2" : "");
    }

    static String formatoDoValor(String v) {
        return v.replaceAll("[0-9]", "9").replaceAll("[a-z]", "a").replaceAll("[A-Z]", "A");
    }

    /** So o que vai no pedido, porque o proprio caso tambem tem um campo chamado id. */
    static Map<String, Object> doPedido(Map<String, Object> caso) {
        Map<String, Object> m = new LinkedHashMap<>(caso);
        m.keySet().retainAll(Set.of("cabecalhos", "corpo", "corpoTexto", "partes"));
        return m;
    }

    static Pattern noTexto(String campo, String valor) {
        String c = Pattern.quote(campo);
        return Pattern.compile("((?:\"" + c + "\"\\s*:\\s*\"?)|(?:<" + c + "(?:\\s[^>]*)?>)|(?:(?:^|&)" + c + "=))(" + valor + ")(?=[\"\\s,}&<]|$)");
    }

    static String valorDoCampo(Object no, String campo) {
        if (no instanceof Map<?, ?>) {
            for (Map.Entry<String, Object> e : objeto(no).entrySet()) {
                Object v = e.getValue();
                boolean achou = e.getKey().equals(campo) && (v instanceof String || v instanceof Json.Num);
                String daqui = achou ? v instanceof Json.Num x ? x.texto() : (String) v : null;
                if (daqui == null && e.getKey().equals("corpoTexto")) {
                    Matcher m = noTexto(campo, "[^\"<&,}]+").matcher(String.valueOf(v));
                    daqui = m.find() ? m.group(2) : null;
                }
                daqui = daqui == null ? valorDoCampo(v, campo) : daqui;
                if (daqui != null) {
                    return daqui;
                }
            }
            return campo.equals(objeto(no).get("nome")) && objeto(no).get("valor") instanceof String s ? s : null;
        }
        return no instanceof List<?> ? lista(no).stream().map(x -> valorDoCampo(x, campo)).filter(Objects::nonNull).findFirst().orElse(null) : null;
    }

    static boolean trocarCampo(Object no, String campo, String antigo, String novo) {
        boolean trocou = false;
        if (no instanceof List<?>) {
            for (Object x : lista(no)) {
                trocou |= trocarCampo(x, campo, antigo, novo);
            }
        }
        if (!(no instanceof Map<?, ?>)) {
            return trocou;
        }
        Map<String, Object> m = objeto(no);
        for (Map.Entry<String, Object> e : m.entrySet()) {
            Object v = e.getValue();
            Object trocado = v;
            if (e.getKey().equals(campo) || e.getKey().equals("valor") && campo.equals(m.get("nome"))) {
                trocado = antigo.equals(v) ? novo : v instanceof Json.Num x && x.texto().equals(antigo) ? new Json.Num(novo) : v;
            } else if (e.getKey().equals("corpoTexto")) {
                trocado = noTexto(campo, Pattern.quote(antigo)).matcher(String.valueOf(v)).replaceFirst(r -> Matcher.quoteReplacement(r.group(1) + novo));
            }
            trocou |= !trocado.equals(v) || trocarCampo(v, campo, antigo, novo);
            e.setValue(trocado);
        }
        return trocou;
    }

    /** Outro valor no mesmo desenho: em uma data, outra semana; no resto, outro numero no fim, contado do maior para baixo, ou outras letras. */
    static String outroValor(String v, int n) {
        java.time.format.DateTimeFormatter daqui = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu");
        try {
            if (v.matches("(?s)\\d{4}-\\d{2}-\\d{2}(\\D.*)?")) {
                return java.time.LocalDate.parse(v.substring(0, 10)).plusWeeks(n) + v.substring(10);
            }
            if (v.matches("(?s)\\d{2}/\\d{2}/\\d{4}(\\D.*)?")) {
                return java.time.LocalDate.parse(v.substring(0, 10), daqui).plusWeeks(n).format(daqui) + v.substring(10);
            }
        } catch (java.time.DateTimeException e) {
            // Nao e uma data de verdade: vale a regra do numero.
        }
        if (v.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) {
            return v.substring(0, 24) + String.format("%012x", n);
        }
        Matcher m = Pattern.compile("(?s)(.*?)(\\d{2,18})(\\D*)").matcher(v);
        if (m.matches()) {
            long maior = (long) Math.pow(10, m.group(2).length());
            long outro = maior - n == Long.parseLong(m.group(2)) ? maior / 2 - n : maior - n;
            return outro < maior / 10 ? v + n : m.group(1) + outro + m.group(3);
        }
        int fim = v.contains("@") ? v.indexOf('@') : v.length();
        if (fim < 3 || !v.substring(fim - 2, fim).matches("[a-zA-Z]{2}")) {
            return v.substring(0, fim) + n + v.substring(fim);
        }
        char a = Character.isUpperCase(v.charAt(fim - 1)) ? 'A' : 'a';
        return v.substring(0, fim - 2) + (char) (a + n / 26 % 26) + (char) (a + n % 26) + v.substring(fim);
    }

    static final Pattern DISPENSA = Pattern.compile("^(?:- )?Dispensa: (\\S+): (.*)$");

    /** Uma linha "Dispensa: codigo ou padrao: motivo" dentro do requisito da rota, em specs/. */
    static class Dispensa {
        String padrao;
        String motivo;
        String onde;
        String erro;
        int usos;

        boolean cobre(String id) {
            return globs(padrao).matcher(id).matches();
        }
    }

    static List<Dispensa> dispensas(Path specs) throws IOException {
        List<Dispensa> l = new ArrayList<>();
        if (!Files.isDirectory(specs)) {
            return l;
        }
        List<Path> fs;
        try (Stream<Path> s = Files.walk(specs)) {
            fs = s.filter(x -> x.toString().endsWith(".md")).sorted().collect(Collectors.toList());
        }
        Pattern req = Pattern.compile("^### Requirement: (ROTA-\\d{3,}|GERAL)\\b");
        for (Path f : fs) {
            // Comentario vira linha vazia, para o numero da linha continuar certo.
            String t = Pattern.compile("<!--.*?-->", Pattern.DOTALL).matcher(Files.readString(f).replace("\r\n", "\n"))
                    .replaceAll(m -> m.group().replaceAll("[^\n]", ""));
            String atual = null;
            String[] linhas = t.split("\n", -1);
            for (int i = 0; i < linhas.length; i++) {
                Matcher r = req.matcher(linhas[i]);
                if (r.find()) {
                    atual = r.group(1);
                    continue;
                }
                if (linhas[i].startsWith("## ") || linhas[i].startsWith("# ")) {
                    atual = null;
                }
                Matcher m = DISPENSA.matcher(linhas[i].trim());
                if (!m.matches()) {
                    continue;
                }
                Dispensa d = new Dispensa();
                d.padrao = m.group(1);
                d.motivo = m.group(2).trim();
                d.onde = specs.relativize(f).toString().replace('\\', '/') + ":" + (i + 1);
                d.onde = "specs/" + d.onde;
                if (atual == null || !d.padrao.startsWith(atual + "-v-")) {
                    d.erro = d.onde + ": a Dispensa " + d.padrao + " precisa ficar dentro do requisito da pr\u00f3pria rota e come\u00e7ar com o c\u00f3digo dela seguido de -v-"
                            + (atual == null ? "" : " (aqui: " + atual + "-v-)");
                } else if (d.motivo.contains("PREENCHER") || d.motivo.split("\\s+").length < 3) {
                    d.erro = d.onde + ": a Dispensa " + d.padrao + " precisa do motivo, em pelo menos tr\u00eas palavras";
                }
                l.add(d);
            }
        }
        return l;
    }

    static Map<String, Object> caso(String id, String metodo, String caminho) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("metodo", metodo);
        m.put("caminho", caminho);
        return m;
    }

    static Map<String, Object> copia(Map<String, Object> base, String id) {
        Map<String, Object> m = new LinkedHashMap<>(base);
        m.put("id", id);
        m.remove("guarda");
        m.remove("ajuda");
        if (base.get("cabecalhos") != null) {
            m.put("cabecalhos", new LinkedHashMap<>(objeto(base.get("cabecalhos"))));
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    static void comCabecalho(Map<String, Object> caso, String nome, Object valor) {
        Map<String, Object> cs = (Map<String, Object>) caso.computeIfAbsent("cabecalhos", k -> new LinkedHashMap<String, Object>());
        cs.keySet().removeIf(k -> k.equalsIgnoreCase(nome));
        if (valor != null) {
            cs.put(nome, valor);
        }
        if (cs.isEmpty()) {
            caso.remove("cabecalhos");
        }
    }

    static Map<String, Object> rascunho(Map<String, Object> rota) {
        String verbo = texto(rota, "verbo");
        String caminho = texto(rota, "caminho").replaceAll("\\{\\s*([^:}\\s]+)[^/]*}", "PREENCHER-$1");
        Map<String, Object> m = caso(texto(rota, "id") + "-ok", verbo, caminho);
        List<String> consulta = new ArrayList<>();
        List<String> formulario = new ArrayList<>();
        List<String> ajuda = new ArrayList<>();
        for (Object o : lista(rota.get("parametros"))) {
            Map<String, Object> p = objeto(o);
            String origem = texto(p, "origem");
            String nome = texto(p, "nome");
            Object valor = exemplo(p);
            switch (origem) {
                case "QueryParam" -> consulta.add(nome + "=" + valor);
                case "FormParam" -> formulario.add(nome + "=" + valor);
                case "HeaderParam" -> comCabecalho(m, nome, nome.equalsIgnoreCase("authorization") ? "Bearer ${env:TOKEN_DE_TESTE}" : valor);
                case "CookieParam" -> comCabecalho(m, "Cookie", nome + "=" + valor);
                case "corpo" -> {
                    if (p.get("campos") != null) {
                        Object corpo = exemploDeObjeto(lista(p.get("campos")));
                        m.put("corpo", texto(p, "tipo").matches("(List|Set|Collection)<.*|.*\\[\\]") ? new ArrayList<>(List.of(corpo)) : corpo);
                    } else {
                        m.put("corpoTexto", "PREENCHER (" + texto(p, "tipo") + ")");
                    }
                }
                default -> { }
            }
            if (!origem.equals("Context") && !origem.equals("corpo")) {
                ajuda.add(nome + ": " + texto(p, "tipo") + (p.get("valores") != null ? " " + Json.compacto(p.get("valores")) : ""));
            }
        }
        if (!consulta.isEmpty()) {
            m.put("caminho", caminho + "?" + String.join("&", consulta));
        }
        if (!formulario.isEmpty()) {
            comCabecalho(m, "Content-Type", "application/x-www-form-urlencoded");
            m.put("corpoTexto", String.join("&", formulario));
        } else if (m.containsKey("corpo") || m.containsKey("corpoTexto")) {
            String tipo = texto(rota, "consome");
            comCabecalho(m, "Content-Type", tipo == null || tipo.contains("json") || tipo.contains("*") ? "application/json" : tipo.split(",")[0]);
        }
        if (String.valueOf(texto(rota, "consome")).contains("multipart/")) {
            // Multipart: a ferramenta monta o corpo, com boundary. Uma parte por @FormDataParam ou @Multipart; sem eles, uma de arquivo.
            Map<String, Map<String, Object>> partes = new LinkedHashMap<>();
            for (Object o : lista(rota.get("parametros"))) {
                Map<String, Object> p = objeto(o);
                if (Set.of("FormDataParam", "Multipart").contains(texto(p, "origem"))) {
                    Map<String, Object> pt = parte(texto(p, "nome"), texto(p, "tipo"));
                    // O Jersey le o arquivo e o nome dele em dois parametros com o mesmo nome de parte: fica uma parte, de arquivo.
                    partes.merge(String.valueOf(pt.get("nome")), pt, (velha, nova) -> velha.containsKey("arquivo") ? velha : nova);
                }
            }
            if (partes.isEmpty()) {
                partes.put("PREENCHER", parte("PREENCHER", "InputStream"));
            }
            m.remove("corpo");
            m.remove("corpoTexto");
            comCabecalho(m, "Content-Type", null);
            m.put("partes", new ArrayList<>(partes.values()));
            ajuda.add("partes: troque os PREENCHER; o arquivo fica em contrato/arquivos/, e a ferramenta monta o multipart com boundary");
        }
        if (!Set.of("GET", "HEAD", "OPTIONS").contains(verbo)) {
            m.put("repetir", Boolean.FALSE);
        }
        if (!ajuda.isEmpty()) {
            m.put("ajuda", String.join("; ", ajuda));
        }
        return m;
    }

    /** Uma parte do multipart de rascunho: de arquivo, se o tipo do parametro e de arquivo, ou de valor. */
    static Map<String, Object> parte(String nome, String tipo) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("nome", nome == null ? "PREENCHER" : nome);
        if (String.valueOf(tipo).matches(".*(InputStream|File|byte\\[]|Attachment|DataHandler|DataSource|Part|ContentDisposition|MultipartBody).*")) {
            p.put("arquivo", "arquivos/PREENCHER");
            p.put("nomeDoArquivo", "PREENCHER");
        } else {
            p.put("valor", "PREENCHER");
        }
        return p;
    }

    static Object exemplo(Map<String, Object> p) {
        String tipo = texto(p, "tipo").replaceAll("<.*", "");
        if (p.get("valores") != null && !lista(p.get("valores")).isEmpty()) {
            return lista(p.get("valores")).get(0);
        }
        return tipo.equalsIgnoreCase("boolean") ? "true" : "PREENCHER";
    }

    static Object exemploDeObjeto(List<Object> campos) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Object o : campos) {
            Map<String, Object> c = objeto(o);
            String tipo = texto(c, "tipo");
            Object v = c.get("campos") != null ? exemploDeObjeto(lista(c.get("campos")))
                    : c.get("valores") != null && !lista(c.get("valores")).isEmpty() ? lista(c.get("valores")).get(0)
                    : tipo.equalsIgnoreCase("boolean") ? Boolean.TRUE
                    : "PREENCHER (" + tipo + (c.get("regras") != null ? " " + texto(c, "regras") : "") + ")";
            m.put(texto(c, "nome"), tipo.matches("(List|Set|Collection)<.*|.*\\[\\]") ? new ArrayList<>(List.of(v)) : v);
        }
        return m;
    }

    static final Set<String> NUMERICOS = Set.of("int", "long", "short", "byte", "double", "float", "Integer", "Long", "Short", "Byte", "Double", "Float", "BigDecimal", "BigInteger");

    /** O que consumidor antigo manda e que cada framework trata de um jeito. O numero ao lado e a linha da tabela de diferencas. */
    static List<Map<String, Object>> variacoesDaRota(Map<String, Object> rota, Map<String, Object> base) {
        List<Map<String, Object>> l = new ArrayList<>();
        String pre = texto(rota, "id") + "-v-";
        String caminho = texto(base, "caminho");
        String antesDaConsulta = caminho.split("[?]", 2)[0];
        List<String[]> consulta = pares(caminho.contains("?") ? caminho.split("[?]", 2)[1] : "");
        String[] molde = texto(rota, "caminho").split("/", -1);
        String[] partes = antesDaConsulta.split("/", -1);
        for (Object o : lista(rota.get("parametros"))) {
            Map<String, Object> p = objeto(o);
            String origem = texto(p, "origem");
            String nome = texto(p, "nome");
            String tipo = String.valueOf(texto(p, "tipo")).replaceAll("<.*", "").replaceAll(".*\\.", "");
            List<Object> valores = lista(p.get("valores"));
            if (nome == null) {
                continue;
            }
            String rotulo = nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
            boolean numero = NUMERICOS.contains(tipo);
            switch (origem) {
                case "QueryParam" -> {
                    String atual = consulta.stream().filter(x -> x[0].equals(nome)).map(x -> x[1]).findFirst().orElse(null);
                    String bom = atual != null ? atual : !valores.isEmpty() ? String.valueOf(valores.get(0)) : numero ? "1" : tipo.equalsIgnoreCase("boolean") ? "true" : "a";
                    Map<String, String> vs = new LinkedHashMap<>();
                    if (atual != null) {
                        vs.put("sem-" + rotulo, null);
                    } else {
                        vs.put("com-" + rotulo, nome + "=" + bom);
                    }
                    vs.put("vazio-" + rotulo, nome + "=");
                    if (tipo.matches("List|Set|SortedSet|Collection")) {
                        vs.put("virgula-" + rotulo, nome + "=" + bom + "," + bom);
                        vs.put("repetido-" + rotulo, nome + "=" + bom + "&" + nome + "=" + bom + "2");
                    } else if (!valores.isEmpty()) {
                        vs.put("caixa-" + rotulo, nome + "=" + (bom.equals(bom.toUpperCase(Locale.ROOT)) ? bom.toLowerCase(Locale.ROOT) : bom.toUpperCase(Locale.ROOT)));
                        vs.put("invalido-" + rotulo, nome + "=NAO_EXISTE");
                    } else if (tipo.equalsIgnoreCase("boolean")) {
                        vs.put("um-" + rotulo, nome + "=1");
                        vs.put("caixa-" + rotulo, nome + "=TRUE");
                        vs.put("invalido-" + rotulo, nome + "=talvez");
                    } else if (numero) {
                        vs.put("invalido-" + rotulo, nome + "=abc");
                        vs.put("negativo-" + rotulo, nome + "=-1");
                        vs.put("repetido-" + rotulo, nome + "=" + bom + "&" + nome + "=2");
                        // Linha D8 da tabela de diferencas: o antigo recusa, o novo aceita.
                        vs.put("espaco-" + rotulo, nome + "=%20" + bom);
                        vs.put("hexa-" + rotulo, nome + "=0x10");
                    } else {
                        vs.put("repetido-" + rotulo, nome + "=" + bom + "&" + nome + "=b");
                        vs.put("acento-" + rotulo, nome + "=a%C3%A7%C3%A3o+b%2Bc%20d");
                    }
                    vs.forEach((k, v) -> {
                        Map<String, Object> c = copia(base, pre + k);
                        String resto = consulta.stream().filter(x -> !x[0].equals(nome)).map(x -> x[2]).collect(Collectors.joining("&"));
                        String nova = Stream.of(resto, v == null ? "" : v).filter(x -> !x.isEmpty()).collect(Collectors.joining("&"));
                        c.put("caminho", antesDaConsulta + (nova.isEmpty() ? "" : "?" + nova));
                        l.add(c);
                    });
                }
                case "PathParam" -> {
                    for (int i = 0; i < Math.min(molde.length, partes.length); i++) {
                        if (!molde[i].matches("\\{\\s*" + Pattern.quote(nome) + "\\b.*}")) {
                            continue;
                        }
                        Map<String, String> vs = new LinkedHashMap<>();
                        if (numero) {
                            vs.put("invalido-" + rotulo, "abc");
                            vs.put("inexistente-" + rotulo, "999999999");
                        } else if (!valores.isEmpty()) {
                            vs.put("invalido-" + rotulo, "NAO_EXISTE");
                        } else {
                            vs.put("inexistente-" + rotulo, "nao-existe-999");
                            vs.put("ponto-" + rotulo, partes[i] + ".pdf");
                            vs.put("espaco-" + rotulo, partes[i] + "%20");
                        }
                        vs.put("barra-" + rotulo, partes[i] + "%2Fx");
                        for (Map.Entry<String, String> e : vs.entrySet()) {
                            String[] novas = partes.clone();
                            novas[i] = e.getValue();
                            Map<String, Object> c = copia(base, pre + e.getKey());
                            c.put("caminho", String.join("/", novas) + (caminho.contains("?") ? "?" + caminho.split("[?]", 2)[1] : ""));
                            l.add(c);
                        }
                    }
                }
                case "HeaderParam" -> {
                    Object atual = base.get("cabecalhos") == null ? null : objeto(base.get("cabecalhos")).entrySet().stream()
                            .filter(e -> e.getKey().equalsIgnoreCase(nome)).map(Map.Entry::getValue).findFirst().orElse(null);
                    boolean credencial = nome.equalsIgnoreCase("authorization");
                    if (atual != null) {
                        l.add(comUmCabecalho(base, pre + "sem-" + rotulo, nome, null));
                    } else if (!credencial) {
                        l.add(comUmCabecalho(base, pre + "com-" + rotulo, nome, valores.isEmpty() ? numero ? "1" : "teste" : valores.get(0)));
                    }
                    if (!credencial) {
                        l.add(comUmCabecalho(base, pre + "vazio-" + rotulo, nome, ""));
                        l.add(comUmCabecalho(base, pre + "repetido-" + rotulo, nome, new ArrayList<Object>(List.of(atual == null ? "1" : atual, "2"))));
                        if (numero || !valores.isEmpty()) {
                            l.add(comUmCabecalho(base, pre + "invalido-" + rotulo, nome, "abc"));
                        }
                    }
                }
                case "CookieParam" -> {
                    l.add(comUmCabecalho(base, pre + "sem-" + rotulo, "Cookie", null));
                    l.add(comUmCabecalho(base, pre + "aspas-" + rotulo, "Cookie", nome + "=\"a b,c\"; outro=1"));
                }
                case "FormParam" -> {
                    List<String[]> form = pares(base.get("corpoTexto") == null ? "" : texto(base, "corpoTexto"));
                    String resto = form.stream().filter(x -> !x[0].equals(nome)).map(x -> x[2]).collect(Collectors.joining("&"));
                    Map<String, String> vs = new LinkedHashMap<>();
                    vs.put("sem-" + rotulo, "");
                    vs.put("vazio-" + rotulo, nome + "=");
                    vs.put("repetido-" + rotulo, nome + "=1&" + nome + "=2");
                    if (numero) {
                        vs.put("invalido-" + rotulo, nome + "=abc");
                    } else {
                        vs.put("acento-" + rotulo, nome + "=a%C3%A7%C3%A3o+b%2Bc");
                    }
                    vs.forEach((k, v) -> {
                        Map<String, Object> c = copia(base, pre + k);
                        c.put("corpoTexto", Stream.of(resto, v).filter(x -> !x.isEmpty()).collect(Collectors.joining("&")));
                        l.add(c);
                    });
                }
                default -> { }
            }
        }
        Map<String, Object> cabs = base.get("cabecalhos") instanceof Map<?, ?> ? objeto(base.get("cabecalhos")) : Map.of();
        if (Stream.of("corpo", "corpoTexto", "corpoArquivo", "partes").allMatch(k -> base.get(k) == null) && cabs.keySet().stream().anyMatch(k -> k.equalsIgnoreCase("Content-Type"))) {
            // Linha E17: pedido sem corpo e sem Content-Type. Com consumes na classe, o Spring responde 415; o JAX-RS nem olha.
            l.add(comUmCabecalho(base, pre + "sem-tipo", "Content-Type", null));
        }
        if (Set.of("POST", "PUT").contains(String.valueOf(texto(base, "metodo")))) {
            l.add(atrasDoProxy(copia(base, pre + "proxy")));
        }
        variacoesDoCorpo(rota, base, pre, l);
        variacoesDeTamanho(base, pre, l);
        return l;
    }

    /**
     * Limites de tamanho que o Spring Boot traz sem configuracao: formulario de mais de 2 MB (linha C9, no Tomcat) e upload de
     * mais de 1 MB por arquivo e de 10 MB por pedido (spring.servlet.multipart.max-file-size e max-request-size). O limite do
     * Liberty fica no server.xml de cada servico: a gravacao mostra o que o antigo faz, e o novo precisa fazer igual.
     * O conteudo sai de ${repetir:...}, na hora: nenhum arquivo grande vai para o git.
     */
    static void variacoesDeTamanho(Map<String, Object> base, String pre, List<Map<String, Object>> l) {
        if (base.get("corpoTexto") != null && tipoDoPedido(base).startsWith("application/x-www-form-urlencoded")) {
            Map<String, Object> c = copia(base, pre + "formulario-grande");
            c.put("corpoTexto", texto(base, "corpoTexto") + "&kraken=${repetir:3145728:a}");
            l.add(c);
        }
        List<Map<String, Object>> partes = lista(base.get("partes")).stream().map(x -> (Map<String, Object>) new LinkedHashMap<>(objeto(x))).collect(Collectors.toList());
        for (int i = 0; i < partes.size(); i++) {
            Map<String, Object> pt = partes.get(i);
            if (pt.get("arquivo") != null || pt.get("nomeDoArquivo") != null) {
                pt.remove("arquivo");
                pt.put("valor", "${repetir:11534336:a}");
                pt.putIfAbsent("nomeDoArquivo", "grande.bin");
                Map<String, Object> c = copia(base, pre + "upload-grande");
                c.put("partes", partes);
                l.add(c);
                break;
            }
        }
    }

    /** O Content-Type que o caso manda, em minusculas, ou vazio. */
    static String tipoDoPedido(Map<String, Object> caso) {
        Map<String, Object> cabs = caso.get("cabecalhos") instanceof Map<?, ?> ? objeto(caso.get("cabecalhos")) : Map.of();
        return cabs.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase("Content-Type")).map(e -> String.valueOf(e.getValue()).toLowerCase(Locale.ROOT))
                .findFirst().orElse("");
    }

    /**
     * Limites do Tomcat 11, que o Spring Boot 4.2 usa, e que valem para o servidor inteiro: o pedido com mais de 50 partes, com mais
     * de 512 bytes no cabecalho de uma parte (o nome do arquivo fica nele) ou com mais de 1000 parametros, somando consulta,
     * formulario e arquivos, e recusado (maxPartCount, maxPartHeaderSize e maxParameterCount). Um caso de cada basta, numa rota que
     * le as partes ou os parametros. A gravacao mostra o que o antigo faz, e o novo precisa fazer igual.
     */
    static List<Map<String, Object>> variacoesDeLimite(Map<String, Object> consulta, Map<String, Object> formulario, Map<String, Object> upload) {
        List<Map<String, Object>> l = new ArrayList<>();
        if (upload != null) {
            List<Map<String, Object>> partes = lista(upload.get("partes")).stream().map(x -> (Map<String, Object>) new LinkedHashMap<>(objeto(x))).collect(Collectors.toList());
            // Copia de cada parte: o nome longo, posto adiante, e de outro caso, e aqui misturaria dois limites.
            List<Map<String, Object>> muitas = new ArrayList<>();
            partes.forEach(pt -> muitas.add(new LinkedHashMap<>(pt)));
            for (int i = muitas.size() + 1; i <= 60; i++) {
                Map<String, Object> pt = new LinkedHashMap<>();
                pt.put("nome", "kraken-" + i);
                pt.put("valor", "1");
                muitas.add(pt);
            }
            Map<String, Object> c = copia(upload, "GERAL-v-muitas-partes");
            c.put("partes", muitas);
            l.add(c);
            partes.stream().filter(pt -> pt.get("arquivo") != null || pt.get("nomeDoArquivo") != null).findFirst()
                    .ifPresent(pt -> pt.put("nomeDoArquivo", "${repetir:600:a}.txt"));
            Map<String, Object> n = copia(upload, "GERAL-v-nome-longo");
            n.put("partes", partes);
            l.add(n);
        }
        if (consulta != null) {
            String caminho = texto(consulta, "caminho");
            Map<String, Object> c = copia(consulta, "GERAL-v-muitos-parametros");
            c.put("caminho", caminho + (caminho.contains("?") ? "" : "?k=0") + "${repetir:1200:&k=1}");
            l.add(c);
        } else if (formulario != null) {
            Map<String, Object> c = copia(formulario, "GERAL-v-muitos-parametros");
            c.put("corpoTexto", texto(formulario, "corpoTexto") + "${repetir:1200:&k=1}");
            l.add(c);
        }
        return l;
    }

    /**
     * Linha F4: em Kubernetes ou OpenShift, o Spring Boot passa a ler X-Forwarded-* e troca o endereco do Location. O Liberty obedece so ao
     * X-Forwarded-Proto: o nome e a porta continuam os do Host.
     * Na maquina de teste so aparece com o servico novo rodando como em producao (spring.main.cloud-platform=kubernetes).
     */
    static Map<String, Object> atrasDoProxy(Map<String, Object> c) {
        comCabecalho(c, "X-Forwarded-Proto", "https");
        comCabecalho(c, "X-Forwarded-Host", "kraken.exemplo");
        comCabecalho(c, "X-Forwarded-Port", "443");
        comCabecalho(c, "Forwarded", "proto=https;host=kraken.exemplo");
        return c;
    }

    static Map<String, Object> comUmCabecalho(Map<String, Object> base, String id, String nome, Object valor) {
        Map<String, Object> c = copia(base, id);
        comCabecalho(c, nome, valor);
        return c;
    }

    /** nome, valor e o texto inteiro de cada parte de uma consulta ou formulario. */
    static List<String[]> pares(String s) {
        return Stream.of(s.split("&")).filter(x -> !x.isEmpty())
                .map(x -> new String[] {x.split("=", 2)[0], x.contains("=") ? x.split("=", 2)[1] : "", x}).collect(Collectors.toList());
    }

    static void variacoesDoCorpo(Map<String, Object> rota, Map<String, Object> base, String pre, List<Map<String, Object>> l) {
        if (base.get("corpoTexto") != null && tipoDoPedido(base).contains("xml")) {
            // Linha C19: a codificacao vem escrita no documento. O texto vai em UTF-8, e quem obedece a declaracao le o acento trocado.
            String semDeclaracao = texto(base, "corpoTexto").replaceFirst("^\\s*<\\?xml[^>]*\\?>\\s*", "");
            Matcher m = Pattern.compile("(?<=>)[^<>]+(?=<)").matcher(semDeclaracao);
            while (m.find()) {
                if (comAcento(m.group()) instanceof String s) {
                    Map<String, Object> c = copia(base, pre + "xml-iso");
                    c.put("corpoTexto", "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>" + semDeclaracao.substring(0, m.start()) + s + semDeclaracao.substring(m.end()));
                    l.add(c);
                    break;
                }
            }
        }
        if ((base.get("corpo") != null || base.get("corpoTexto") != null) && !tipoDoPedido(base).startsWith("application/x-www-form-urlencoded")) {
            // Linha C20: em PUT, PATCH e DELETE, o Spring Boot le o corpo de formulario antes da rota, que recebe vazio e responde 200.
            Map<String, Object> c = comUmCabecalho(base, pre + "tipo-form", "Content-Type", "application/x-www-form-urlencoded");
            c.remove("corpo");
            c.put("corpoTexto", "a=1&b=%20");
            l.add(c);
        }
        if (base.get("corpo") == null) {
            return;
        }
        String certo = Json.compacto(base.get("corpo"));
        Map<String, String> textos = new LinkedHashMap<>();
        textos.put("json-quebrado", certo.substring(0, certo.length() - 1));
        textos.put("corpo-vazio", "");
        textos.put("corpo-nulo", "null");
        textos.put("texto-depois", certo + " x");
        textos.forEach((k, v) -> {
            Map<String, Object> c = copia(base, pre + k);
            c.remove("corpo");
            c.put("corpoTexto", v);
            l.add(c);
        });
        l.add(comUmCabecalho(base, pre + "tipo-texto", "Content-Type", "text/plain"));
        l.add(comUmCabecalho(base, pre + "tipo-malformado", "Content-Type", "json"));
        l.add(comUmCabecalho(base, pre + "sem-tipo", "Content-Type", null));
        l.add(comUmCabecalho(base, pre + "accept-xml", "Accept", "application/xml"));
        Object acentuado = comAcento(base.get("corpo"));
        if (acentuado != null && tipoDoPedido(base).startsWith("application/json")) {
            // Linha C7: o antigo nao olha o charset de um JSON. Quem olha grava o acento trocado, com o mesmo status.
            Map<String, Object> c = comUmCabecalho(base, pre + "outro-charset", "Content-Type", "application/json;charset=ISO-8859-1");
            c.put("corpo", acentuado);
            l.add(c);
        }
        if (!(base.get("corpo") instanceof Map)) {
            return;
        }
        Map<String, Object> corpo = objeto(base.get("corpo"));
        Map<String, Object> amais = new LinkedHashMap<>(corpo);
        amais.put("campoQueNaoExiste", new Json.Num("1"));
        l.add(comCorpo(base, pre + "campo-desconhecido", amais));
        Map<String, Map<String, Object>> tipos = new LinkedHashMap<>();
        camposDoCorpo(rota).forEach(x -> tipos.put(texto(objeto(x), "nome"), objeto(x)));
        corpo.keySet().stream().limit(20).forEach(k -> {
            String rotulo = k.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
            Map<String, Object> sem = new LinkedHashMap<>(corpo);
            sem.remove(k);
            l.add(comCorpo(base, pre + "sem-" + rotulo, sem));
            Map<String, Object> nulo = new LinkedHashMap<>(corpo);
            nulo.put(k, Json.NULO);
            l.add(comCorpo(base, pre + "nulo-" + rotulo, nulo));
            Map<String, Object> t = tipos.getOrDefault(k, Map.of());
            Object v = corpo.get(k);
            Object trocado = v instanceof Json.Num ? "abc" : v instanceof Boolean ? "talvez" : v instanceof String ? "" : new Json.Num("1");
            Map<String, Object> outro = new LinkedHashMap<>(corpo);
            outro.put(k, trocado);
            l.add(comCorpo(base, pre + (v instanceof String ? "vazio-" : "tipo-") + rotulo, outro));
            if (!lista(t.get("valores")).isEmpty()) {
                Map<String, Object> ruim = new LinkedHashMap<>(corpo);
                ruim.put(k, "NAO_EXISTE");
                l.add(comCorpo(base, pre + "invalido-" + rotulo, ruim));
            }
        });
    }

    static List<Object> camposDoCorpo(Map<String, Object> rota) {
        return lista(rota.get("parametros")).stream().map(Contrato::objeto).filter(p -> "corpo".equals(p.get("origem")))
                .flatMap(p -> lista(p.get("campos")).stream()).collect(Collectors.toList());
    }

    /** Um campo do corpo de uma rota: o caminho ate ele no JSON e o valor no caso bom, ou nulo se o caso bom nao tem o campo. */
    record Lugar(String rota, Map<String, Object> base, List<Object> caminho, Map<String, Object> campo, Object valor) {
        boolean livre() {
            return campo.get("regras") == null;
        }

        String rotulo() {
            return caminho.stream().filter(String.class::isInstance).map(x -> x.toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")).collect(Collectors.joining("-"));
        }

        /** O corpo bom, com outro valor so neste campo. */
        Object com(Object novo) {
            Object corpo = Json.ler(Json.compacto(base.get("corpo")));
            Object dentro = corpo;
            for (Object passo : caminho.subList(0, caminho.size() - 1)) {
                dentro = passo instanceof Integer i ? lista(dentro).get(i) : objeto(dentro).get(passo);
            }
            objeto(dentro).put(caminho.get(caminho.size() - 1).toString(), novo);
            return corpo;
        }
    }

    /** Os campos que cabem no corpo do caso bom, por dentro de objetos e do primeiro item de cada lista. */
    static void lugares(String rota, Map<String, Object> base, List<Object> campos, Object corpo, List<Object> ate, List<Lugar> l) {
        if (corpo instanceof List<?> itens && !itens.isEmpty()) {
            lugares(rota, base, campos, itens.get(0), mais(ate, 0), l);
        } else if (corpo instanceof Map<?, ?> m) {
            for (Object o : campos) {
                String nome = texto(objeto(o), "nome");
                Object valor = m.get(nome) == Json.NULO ? null : m.get(nome);
                l.add(new Lugar(rota, base, mais(ate, nome), objeto(o), valor));
                lugares(rota, base, lista(objeto(o).get("campos")), valor, mais(ate, nome), l);
            }
        }
    }

    static List<Object> mais(List<Object> ate, Object passo) {
        List<Object> l = new ArrayList<>(ate);
        l.add(passo);
        return l;
    }

    static final Set<String> DATAS = Set.of("Date", "Calendar", "GregorianCalendar", "Timestamp", "XMLGregorianCalendar", "LocalDate", "LocalDateTime", "LocalTime",
            "OffsetDateTime", "OffsetTime", "ZonedDateTime", "Instant", "Year", "YearMonth", "MonthDay", "DateTime");

    /** Os campos que a biblioteca de JSON le do mesmo jeito. Cada enum e cada formato de data sao uma familia, porque podem ter leitor proprio. */
    static String familia(Map<String, Object> campo) {
        String tipo = String.valueOf(texto(campo, "tipo")).replaceAll("\\s+", "");
        String curto = tipo.replaceAll("<.*", "").replaceAll(".*\\.", "");
        if (tipo.equals("byte[]")) {
            return "bytes";
        }
        if (tipo.endsWith("[]") || curto.matches("(Array|Linked)?List|(Hash|LinkedHash|Tree|Sorted)?Set|Collection|Iterable")) {
            return "lista";
        }
        if (!lista(campo.get("valores")).isEmpty()) {
            return "enum " + curto;
        }
        if (!lista(campo.get("campos")).isEmpty() || curto.endsWith("Map")) {
            return "objeto";
        }
        String regras = String.valueOf(texto(campo, "regras"));
        return DATAS.contains(curto) ? "data " + tipo + (regras.contains("@JsonFormat(") ? " " + regras.substring(regras.indexOf("@JsonFormat(")) : "") : curto;
    }

    /**
     * Linhas A10, B5, C13 e C21: cada versao do Jackson aceita e recusa valores diferentes para o mesmo tipo de campo, e quem chama ve um 200
     * virar 400 ou 500. Um campo de cada tipo, em todo o servico, recebe todos esses valores: de preferencia, um que o caso bom ja manda e sem
     * regra de validacao, porque a resposta mostra o que foi lido.
     */
    static List<Map<String, Object>> variacoesDeTipo(List<Lugar> campos, List<Map<String, Object>> outras) {
        Map<String, Lugar> escolhidos = new LinkedHashMap<>();
        for (Lugar x : campos) {
            escolhidos.merge(familia(x.campo()), x, (a, b) -> (b.valor() != null ? 2 : 0) + (b.livre() ? 1 : 0) > (a.valor() != null ? 2 : 0) + (a.livre() ? 1 : 0) ? b : a);
        }
        Set<String> ja = outras.stream().filter(v -> v.get("corpo") != null).map(v -> texto(v, "id").replaceAll("-v-.*", "") + Json.compacto(v.get("corpo"))).collect(Collectors.toSet());
        List<Map<String, Object>> l = new ArrayList<>();
        escolhidos.forEach((familia, x) -> valoresDoTipo(familia, x).forEach((k, v) -> {
            Map<String, Object> c = copia(x.base(), x.rota() + "-v-lido-" + x.rotulo() + "-" + k);
            c.put("corpo", x.com(Json.ler(v)));
            if (ja.add(x.rota() + Json.compacto(c.get("corpo")))) {
                l.add(c);
            }
        }));
        campos.stream().findFirst().ifPresent(x -> {
            String certo = Json.compacto(x.base().get("corpo"));
            boolean lista = certo.startsWith("[");
            Map<String, String> inteiros = new LinkedHashMap<>();
            inteiros.put("texto", "\"\"");
            inteiros.put("lista-vazia", "[]");
            inteiros.put(lista ? "sozinho" : "em-lista", lista ? Json.compacto(lista(x.base().get("corpo")).get(0)) : "[" + certo + "]");
            inteiros.put(lista ? "com-nulo" : "sem-campos", lista ? "[null]" : "{}");
            inteiros.forEach((k, v) -> {
                Map<String, Object> c = copia(x.base(), x.rota() + "-v-lido-corpo-" + k);
                c.remove("corpo");
                c.put("corpoTexto", v);
                l.add(c);
            });
        });
        return l;
    }

    /** O nome e o JSON de cada valor, feitos a partir do valor bom para passar pelas outras regras do servico. */
    static Map<String, String> valoresDoTipo(String familia, Lugar x) {
        Map<String, String> v = new LinkedHashMap<>();
        String bom = x.valor() == null ? null : Json.compacto(x.valor());
        String numero = x.valor() instanceof Json.Num n ? n.texto() : "1";
        String tipo = familia.split(" ")[0];
        switch (tipo) {
            case "String" -> {
                v.put("numero", "1.50");
                v.put("verdadeiro", "true");
                v.put("lista", "[\"x\"]");
                v.put("objeto", "{}");
                return v;
            }
            case "lista" -> {
                if (x.valor() instanceof List<?> itens && !itens.isEmpty()) {
                    v.put("sozinho", Json.compacto(itens.get(0)));
                }
                v.put("vazia", "[]");
                v.put("com-nulo", "[null]");
                v.put("texto", "\"\"");
                v.put("objeto", "{}");
                return v;
            }
            case "objeto" -> {
                v.put("texto", "\"\"");
                v.put("vazio", "{}");
                v.put("lista-vazia", "[]");
                if (bom != null) {
                    v.put("em-lista", "[" + bom + "]");
                }
                return v;
            }
            case "bytes" -> {
                v.put("vazio", "\"\"");
                v.put("sem-igual", "\"YQ\"");
                v.put("invalido", "\"@@\"");
                v.put("lista", "[97]");
                return v;
            }
            case "enum" -> {
                String nome = x.valor() instanceof String s ? s : String.valueOf(lista(x.campo().get("valores")).get(0));
                v.put("minusculo", Json.compacto(nome.equals(nome.toLowerCase(Locale.ROOT)) ? nome.toUpperCase(Locale.ROOT) : nome.toLowerCase(Locale.ROOT)));
                v.put("com-espaco", Json.compacto(" " + nome + " "));
                v.put("posicao", "0");
                v.put("texto-posicao", "\"0\"");
            }
            case "int", "long", "short", "byte", "Integer", "Long", "Short", "Byte", "BigInteger" -> {
                v.put("texto", "\"" + numero + "\"");
                v.put("quebrado", numero.replaceAll("[.].*", "") + ".7");
                v.put("texto-quebrado", "\"" + numero.replaceAll("[.].*", "") + ".7\"");
                v.put("verdadeiro", "true");
            }
            case "double", "float", "Double", "Float", "BigDecimal", "Number" -> {
                v.put("texto", "\"" + numero + "\"");
                v.put("virgula", "\"" + (numero.contains(".") ? numero.replace('.', ',') : numero + ",5") + "\"");
                v.put("verdadeiro", "true");
            }
            case "boolean", "Boolean" -> {
                v.put("texto", "\"true\"");
                v.put("inicial", "\"True\"");
                v.put("maiusculo", "\"TRUE\"");
                v.put("um", "1");
                v.put("zero", "0");
                v.put("texto-um", "\"1\"");
            }
            case "char", "Character" -> {
                v.put("dois", "\"ab\"");
                v.put("numero", "65");
            }
            case "data" -> v.putAll(datasDoTipo(familia, x.valor() instanceof String s ? s
                    : x.valor() instanceof Json.Num n && n.texto().matches("\\d{12,14}") ? Instant.ofEpochMilli(Long.parseLong(n.texto())).toString() : ""));
            case "UUID", "URI", "URL", "Locale", "TimeZone", "Currency", "Duration", "Period", "Time" -> { }
            default -> {
                return v;
            }
        }
        v.put("vazio", "\"\"");
        v.put("espaco", "\" \"");
        v.put("texto-nulo", "\"null\"");
        return v;
    }

    /** Cinco de janeiro, em varias escritas: dia e mes de um algarismo mostram o zero que falta ou sobra, e 5 trocado por 1 mostra a ordem. */
    static Map<String, String> datasDoTipo(String familia, String bom) {
        LocalDate hoje = LocalDate.now();
        Matcher m = Pattern.compile("(?<!\\d)(\\d{4})(?!\\d)").matcher(bom);
        int ano = m.find() ? Integer.parseInt(m.group(1)) : hoje.getYear();
        if (ano == hoje.getYear()) {
            // Regra de data no futuro, ou no passado, continua valendo para a data nova.
            Matcher iso = Pattern.compile("\\d{4}-(\\d\\d)-(\\d\\d)").matcher(bom);
            Matcher br = Pattern.compile("(\\d\\d)/(\\d\\d)/\\d{4}").matcher(bom);
            int dia = iso.find() ? Integer.parseInt(iso.group(1) + iso.group(2)) : br.find() ? Integer.parseInt(br.group(2) + br.group(1)) : 0;
            ano += dia > hoje.getMonthValue() * 100 + hoje.getDayOfMonth() ? 1 : dia < 105 ? -1 : 0;
        }
        Matcher h = Pattern.compile("[T ](\\d\\d:\\d\\d)").matcher(bom);
        String hora = h.find() ? h.group(1) : "10:00";
        LocalDateTime data = LocalDate.of(ano, 1, 5).atTime(LocalTime.parse(hora));
        Map<String, String> t = new LinkedHashMap<>();
        Matcher f = Pattern.compile("@JsonFormat\\(([^()]*[dMyHhms][^()]*)\\)").matcher(familia);
        if (f.find()) {
            String molde = f.group(1);
            try {
                t.put("com-zeros", data.format(DateTimeFormatter.ofPattern(molde, Locale.ENGLISH)));
                t.put("sem-zeros", data.format(DateTimeFormatter.ofPattern(molde.replace("dd", "d").replaceAll("(?<!M)MM(?!M)", "M").replace("HH", "H"), Locale.ENGLISH)));
                t.put("ano-curto", data.format(DateTimeFormatter.ofPattern(molde.replace("yyyy", "yy"), Locale.ENGLISH)));
                t.put("dia-31-02", data.plusMonths(1).format(DateTimeFormatter.ofPattern(molde.replaceAll("dd?", "'31'"), Locale.ENGLISH)));
                t.put("texto-depois", data.format(DateTimeFormatter.ofPattern(molde, Locale.ENGLISH)) + "x");
            } catch (IllegalArgumentException | DateTimeException e) {
                // Molde que so o SimpleDateFormat entende: ficam os valores gerais.
                t.clear();
            }
        }
        String dia = ano + "-01-05";
        t.put("dia", dia);
        t.put("dia-e-hora", dia + "T" + hora + ":00-03:00");
        if (t.size() == 2) {
            t.put("dia-sem-zeros", ano + "-1-5");
            t.put("sem-segundos", dia + "T" + hora);
            t.put("sem-fuso", dia + "T" + hora + ":00");
            t.put("fuso-z", dia + "T" + hora + ":00Z");
            t.put("fuso-sem-dois-pontos", dia + "T" + hora + ":00-0300");
            t.put("milesimos", dia + "T" + hora + ":00.123Z");
            t.put("seis-casas", dia + "T" + hora + ":00.123456");
            t.put("sete-casas-e-fuso", dia + "T" + hora + ":00.1234567-03:00");
            t.put("com-espaco", dia + " " + hora + ":00");
            t.put("dia-31-02", ano + "-02-31");
            t.put("com-barras", "05/01/" + ano);
            t.put("por-extenso", data.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME).replace(", 5 ", ", 05 "));
        }
        Map<String, String> v = new LinkedHashMap<>();
        t.forEach((k, x) -> v.put(k, Json.compacto(x)));
        String numero = String.valueOf(data.toEpochSecond(ZoneOffset.ofHours(-3)) * 1000);
        v.put("numero", numero);
        v.put("texto-numero", "\"" + numero + "\"");
        return v;
    }

    /**
     * O mesmo valor, com o fim do primeiro texto livre trocado por letras com acento, ou null se nao ha texto livre. Texto livre tem
     * alguma letra minuscula e, com algarismo, tambem um espaco: codigo, data e enum ficam de fora. Com tres letras ou mais, o tamanho nao muda.
     */
    static Object comAcento(Object valor) {
        if (valor instanceof String s) {
            return s.matches("(?=.*\\p{Ll})([\\p{L} .,'-]+|(?=.* )[\\p{L}\\d .,'-]+)") ? s.substring(0, Math.max(0, s.length() - 3)) + "\u00e7\u00e3o" : null;
        }
        if (valor instanceof Map<?, ?>) {
            Map<String, Object> copia = new LinkedHashMap<>(objeto(valor));
            for (Map.Entry<String, Object> e : copia.entrySet()) {
                Object novo = comAcento(e.getValue());
                if (novo != null) {
                    e.setValue(novo);
                    return copia;
                }
            }
        }
        if (valor instanceof List<?>) {
            List<Object> copia = new ArrayList<>(lista(valor));
            for (int i = 0; i < copia.size(); i++) {
                Object novo = comAcento(copia.get(i));
                if (novo != null) {
                    copia.set(i, novo);
                    return copia;
                }
            }
        }
        return null;
    }

    static Map<String, Object> comCorpo(Map<String, Object> base, String id, Map<String, Object> corpo) {
        Map<String, Object> c = copia(base, id);
        c.put("corpo", corpo);
        return c;
    }

    /** Espaco e acento de um nome de arquivo, do jeito que o navegador manda. */
    static String comoEndereco(String caminho) {
        try {
            return new URI(null, null, caminho, null).toASCIIString();
        } catch (java.net.URISyntaxException e) {
            return caminho;
        }
    }

    /** O que nao depende de uma rota: endereco, cabecalhos e paginas do proprio servidor. */
    static List<Map<String, Object>> variacoesGerais(Map<String, Object> inv, List<Object> rotas, Map<String, Object> base) {
        List<Map<String, Object>> l = new ArrayList<>();
        String caminho = texto(base, "caminho");
        String so = caminho.split("[?]", 2)[0];
        String com = caminho + (caminho.contains("?") ? "&" : "?");
        String contexto = String.valueOf(texto(inv, "contexto")).replaceAll("^(null|/)$", "");
        String app = contexto + "/" + String.valueOf(texto(inv, "applicationPath")).replaceAll("^(null|/)$", "").replaceAll("^/|/$", "");
        app = app.replaceAll("/$", "");
        Map<String, String> enderecos = new LinkedHashMap<>();
        enderecos.put("barra-final", so + "/" + caminho.substring(so.length()));
        enderecos.put("barra-dupla", so.replaceFirst("/([^/]*)$", "//$1") + caminho.substring(so.length()));
        enderecos.put("ponto-e-virgula", so + ";v=2" + caminho.substring(so.length()));
        enderecos.put("caractere-cru", com + "x={a|b}");
        enderecos.put("acento-cru", com + "x=S\u00e3o");
        enderecos.put("porcento-solto", com + "x=100%");
        enderecos.put("endereco-grande", com + "x=${repetir:10000:a}");
        enderecos.put("rota-inexistente", app + "/nao-existe");
        enderecos.put("raiz-das-rotas", app.isEmpty() ? "/" : app);
        if (!contexto.isEmpty()) {
            enderecos.put("raiz-do-contexto", contexto + "/");
            enderecos.put("fora-do-contexto", "/nao-existe");
            enderecos.put("raiz-do-servidor", "/");
        }
        enderecos.put("error", contexto + "/error");
        enderecos.put("services", contexto + "/services");
        enderecos.put("actuator", contexto + "/actuator/health");
        enderecos.put("wadl", so + "?_wadl");
        // Enderecos que o proprio Liberty publica na raiz do servidor, conforme as features (linha E16).
        // O balanceador e a monitoracao costumam chamar estes; no Spring Boot viram 404.
        enderecos.put("health", "/health");
        enderecos.put("health-live", "/health/live");
        enderecos.put("health-ready", "/health/ready");
        enderecos.put("metrics", "/metrics");
        // Arquivo que o servidor entrega sem passar por rota nenhuma. O jar do Spring Boot nao leva o src/main/webapp, e o arquivo vira 404.
        lista(inv.get("arquivosPublicos")).stream().map(String::valueOf).limit(60).forEach(a -> {
            String nome = "arquivo" + a.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
            String livre = nome;
            // a-b.html e a_b.html dariam o mesmo nome, e um dos dois ficaria sem caso.
            for (int n = 2; enderecos.containsKey(livre); n++) {
                livre = nome + "-" + n;
            }
            enderecos.put(livre, contexto + comoEndereco(a));
        });
        enderecos.put("openapi", "/openapi");
        enderecos.put("ibm-api", "/ibm/api");
        Set<String> doServidor = rotas.stream().map(Contrato::objeto).filter(Contrato::doServidor).map(r -> texto(r, "caminho")).collect(Collectors.toSet());
        enderecos.values().removeIf(doServidor::contains);
        enderecos.forEach((k, v) -> {
            Map<String, Object> c = copia(base, "GERAL-v-" + k);
            c.put("caminho", v);
            l.add(c);
        });
        if (!contexto.isEmpty()) {
            // A raiz do contexto sem a barra redireciona com Location: atras do proxy, e onde a linha F4 aparece sem rota de POST.
            Map<String, Object> proxy = atrasDoProxy(copia(base, "GERAL-v-proxy"));
            proxy.put("caminho", contexto);
            l.add(proxy);
        }
        l.add(comUmCabecalho(base, "GERAL-v-accept-malformado", "Accept", "json"));
        l.add(comUmCabecalho(base, "GERAL-v-accept-xml", "Accept", "application/xml"));
        l.add(comUmCabecalho(base, "GERAL-v-accept-charset", "Accept", "application/json;charset=ISO-8859-1"));
        l.add(comUmCabecalho(base, "GERAL-v-cabecalho-grande", "X-Grande", "${repetir:12000:a}"));
        Stream.of("PUT", "PATCH", "DELETE", "POST").filter(v -> melhorRota(v, caminho, rotas) == null).findFirst().ifPresent(v -> {
            Map<String, Object> c = copia(base, "GERAL-v-metodo-errado");
            c.put("metodo", v);
            c.put("repetir", Boolean.FALSE);
            l.add(c);
        });
        for (String v : List.of("OPTIONS", "HEAD")) {
            if (melhorRota(v, caminho, rotas) == null) {
                Map<String, Object> c = copia(base, "GERAL-v-" + v.toLowerCase(Locale.ROOT));
                c.put("metodo", v);
                l.add(c);
            }
        }
        if (melhorRota("POST", caminho, rotas) == null) {
            Map<String, Object> troca = comUmCabecalho(base, "GERAL-v-metodo-trocado", "X-HTTP-Method-Override", "GET");
            troca.put("metodo", "POST");
            troca.put("repetir", Boolean.FALSE);
            l.add(troca);
        }
        return l;
    }

    // ------------------------------------------------------------------ gravar

    static int gravar(Map<String, String> op) throws Exception {
        List<Caso> casos = lerCasos(op);
        String base = semCaminhoRepetido(exige(op, "base"), casos);
        Path ouro = lugar(op, "ouro", "contrato/respostas");
        // O --regravar aceita * no nome, como ROTA-001-* ou *, para gravar de novo um grupo de casos de uma vez.
        Set<String> regravar = new LinkedHashSet<>();
        for (String g : op.getOrDefault("regravar", "").split(",")) {
            if (g.isBlank()) {
                continue;
            }
            // As aspas que o cmd do Windows deixa passar ('*') nao fazem parte do nome.
            String nome = g.trim().replaceAll("^['\"]|['\"]$", "");
            List<String> achou = casos.stream().map(c -> c.id).filter(id -> globs(nome).matcher(id).matches()).toList();
            if (achou.isEmpty()) {
                throw new Uso("--regravar cita um caso que n\u00e3o existe: " + nome);
            }
            regravar.addAll(achou);
        }
        Files.createDirectories(ouro);
        tirarSemCaso(op, ouro, casos, regravar);
        if (Files.exists(ouro.resolve(MANIFESTO))) {
            List<String> problemas = problemasNoManifesto(ouro);
            if (!problemas.isEmpty()) {
                throw new Uso("A linha de base foi alterada fora desta ferramenta: " + String.join("; ", problemas));
            }
        }
        boolean haNovos = casos.stream().anyMatch(c -> regravar.contains(c.id) || !Files.exists(ouro.resolve(c.id + ".json")));
        String versao = op.get("versao");
        if ("sim".equals(versao)) {
            throw new Uso("Falta o valor de --versao: a tag ou a vers\u00e3o do WAR que est\u00e1 em produ\u00e7\u00e3o.");
        }
        // A gravacao completa com caso que grava usa as regras de ruido na segunda volta. Regra errada para antes da primeira chamada, e nao no meio.
        boolean completa = casos.stream().noneMatch(c -> !c.rascunho() && !regravar.contains(c.id) && Files.exists(ouro.resolve(c.id + ".json")));
        Regras daSegundaVolta = null;
        if (completa && casos.stream().anyMatch(c -> !c.repetir)) {
            try {
                daSegundaVolta = Regras.ler(op, false);
            } catch (Uso e) {
                throw new Uso("A grava\u00e7\u00e3o completa usa as regras de contrato/ruido.json para ver o que muda depois dos casos que gravam, e uma delas est\u00e1 errada. "
                        + "Acerte a regra e grave de novo: " + e.getMessage());
            }
        }
        exigirAmbiente(casos.stream().filter(c -> !c.rascunho() && (regravar.contains(c.id) || !Files.exists(ouro.resolve(c.id + ".json")) || (haNovos && c.usadoPorOutros))).toList());
        semSegredoEmArquivo(op, casos);
        Executor ex = new Executor(base, op);
        for (String[] e : ex.modos()) {
            if (e[1].equals("repete")) {
                throw new Uso("O espi\u00e3o em " + e[0] + " responde o que j\u00e1 foi gravado (subiu com --repetir), e a grava\u00e7\u00e3o precisa das respostas do outro sistema de verdade. "
                        + "Pare esse espi\u00e3o e suba com --destino: " + comando(op, "espiao --porta " + porta(e[0]) + " --destino URL_DO_OUTRO_SISTEMA_EM_TESTE" + nomeDoEspiao(e[2])) + ".");
            }
        }
        List<String> grava = casos.stream().filter(c -> !c.repetir && !c.rascunho() && (regravar.contains(c.id) || !Files.exists(ouro.resolve(c.id + ".json")))).map(c -> c.id).toList();
        if (!grava.isEmpty()) {
            System.out.println("ATEN\u00c7\u00c3O: este gravar chama " + grava.size() + (grava.size() == 1 ? " caso que grava ou apaga" : " casos que gravam ou apagam") + " dado no servi\u00e7o em " + base
                    + " (" + alguns(grava, 3) + "). Use s\u00f3 o antigo do ambiente de teste, com a massa como no come\u00e7o da grava\u00e7\u00e3o, nunca um servi\u00e7o com dado de algu\u00e9m.");
        }
        List<String> semEspiao = ex.espioes.isEmpty() ? arquivosDeSaida(ouro.getParent()) : List.of();
        if (!semEspiao.isEmpty()) {
            System.out.println("AVISO: existe contrato/" + String.join(" e contrato/", semEspiao) + ", e este gravar roda sem --espiao. O conferir vai pedir para gravar de novo com o espi\u00e3o ligado.");
        }
        // A consulta que vem depois de um caso que grava e gravada com o banco que as escritas deixaram. Chamada tambem antes da
        // primeira escrita, ela diz se depende delas (mudaAntes): o --sem-escrita deixa de fora, e o antigo ao vivo nao vale para ela.
        int escrita = primeiraEscrita(casos);
        Map<String, Resposta> antesDaEscrita = new HashMap<>();
        Set<String> semRespostaAntes = new LinkedHashSet<>();
        List<String> mudamAntes = new ArrayList<>();
        if (daSegundaVolta != null && escrita >= 0) {
            for (Caso c : casos.subList(escrita + 1, casos.size())) {
                if (c.solto() && !c.rascunho()) {
                    try {
                        antesDaEscrita.put(c.id, ex.executar(c, "busca"));
                    } catch (SemValor | IOException e) {
                        semRespostaAntes.add(c.id);
                    }
                }
            }
        }
        List<Object> sugestoes = new ArrayList<>();
        Map<String, List<String>> variou = new TreeMap<>();
        Set<String> servidor = new TreeSet<>();
        // Os avisos de valor que muda a cada gravacao saem juntos no fim, por lugar e rota, para caber na tela do agente.
        Map<String, List<String>> semRegra = new LinkedHashMap<>();
        Map<String, String> exemplo = new HashMap<>();
        Map<String, String> porque = new HashMap<>();
        // Rota e lugar da resposta que trouxe a hora da chamada, sem segundo: o minuto seguinte ja disse se ela muda.
        Map<String, Boolean> relogio = new HashMap<>();
        List<String[]> cobertos = regrasDeRuido(op);
        Set<String> fechadosAvisados = new LinkedHashSet<>();
        Map<Caso, Resposta> primeiras = new LinkedHashMap<>();
        int gravados = 0;
        int mantidos = 0;
        int problemas = 0;
        for (Caso c : casos) {
            Path arq = ouro.resolve(c.id + ".json");
            boolean existe = Files.exists(arq);
            if (c.rascunho()) {
                System.out.println("RASCUNHO " + c.id + ": troque os PREENCHER por valores de teste antes de gravar.");
                problemas++;
                continue;
            }
            if (existe && !regravar.contains(c.id)) {
                Map<String, Object> salvo = objeto(Json.ler(Files.readString(arq)));
                if (!c.impressao().equals(salvo.get("pedido"))) {
                    System.out.println("MUDOU   " + c.id + ": " + c.porQueMudou(salvo) + ". Use --regravar " + c.id);
                    problemas++;
                }
                mantidos++;
                if (haNovos && c.usadoPorOutros) {
                    // A gravacao fica como esta. A chamada so busca de novo o valor que os proximos casos usam.
                    try {
                        ex.executar(c, "busca");
                    } catch (SemValor | IOException e) {
                        System.out.println("FALHOU  " + c.id + " ao buscar o valor que outro caso usa: " + causa(e));
                        problemas++;
                    }
                }
                continue;
            }
            Resposta r1;
            Resposta r2 = null;
            List<String> espioes;
            String pedido = c.caminho + " " + c.corpo + " " + c.cabecalhos;
            // A hora sem segundo que outro caso da rota ja mostrou que muda, ou que veio em caso que nao repete.
            Map<String, String> daHora = new LinkedHashMap<>();
            Set<Integer> pedacosDaHora = new TreeSet<>();
            try {
                r1 = ex.executar(c, c.repetir ? "" : "unica");
                espioes = List.copyOf(ex.ouviram);
                if (c.repetir) {
                    r2 = ex.executar(c, "repete");
                    r2 = verAHora(ex, c, pedido, r1, r2, relogio);
                    List<Dif> ds = diferencas(c.id, r1, r2);
                    if (ds.stream().anyMatch(d -> d.onde.equals("status"))) {
                        System.out.println("INSTAVEL " + c.id + ": duas chamadas iguais deram status " + r1.status + " e " + r2.status
                                + ". Se a segunda chamada muda o resultado de prop\u00f3sito, use \"repetir\": false no caso.");
                        problemas++;
                        continue;
                    }
                    for (Dif d : ds) {
                        if (d.atencao) {
                            continue;
                        }
                        if (d.onde.equals("corpo")) {
                            // Corpo que nao e JSON: uma regra "texto:" para cada pedaco que mudou entre as duas chamadas, montada no lugar
                            // dele. O mesmo valor pode aparecer antes num lugar que nao mudou, e la a regra ficaria sem prova no conferir.
                            String t1 = textoDoCorpo(r1);
                            List<int[]> pos = posicoes(t1);
                            Set<String> feitas = new LinkedHashSet<>();
                            for (int i : mudaram(r1, r2)) {
                                String x = t1.substring(pos.get(i)[0], pos.get(i)[1]);
                                String regra = regraDeTexto(t1, pos.get(i)[0], x);
                                if (!feitas.add(regra)) {
                                    continue;
                                }
                                Map<String, Object> m = new LinkedHashMap<>();
                                m.put("caso", c.id);
                                m.put("onde", regra);
                                m.put("formato", desenho(x));
                                m.put("motivo", "PREENCHER");
                                sugestoes.add(m);
                            }
                        } else {
                            sugestoes.add(sugestao(c.id, d));
                        }
                    }
                    variou.put(c.id, ds.stream().map(d -> semIndice(d.onde)).distinct().sorted().collect(Collectors.toList()));
                } else {
                    // O caso deixou de repetir: a variacao de uma gravacao antiga nao vale mais para ele.
                    variou.put(c.id, List.of());
                }
                identidade(servidor, r1);
            } catch (SemValor | IOException e) {
                if (e instanceof ConnectException && gravados == 0 && mantidos == 0) {
                    throw new Uso("Ningu\u00e9m atende em " + base + ". Suba o servi\u00e7o antigo, espere ele responder e rode o gravar de novo. Nada foi gravado.");
                }
                System.out.println("FALHOU  " + c.id + ": " + causa(e));
                problemas++;
                continue;
            }
            Map<String, Object> j = new LinkedHashMap<>();
            j.put("caso", c.id);
            j.put("pedido", c.impressao());
            j.put("chamada", c.metodo + " " + c.caminho);
            if (!c.arquivos().isEmpty()) {
                j.put("arquivos", c.resumos());
            }
            j.putAll(r1.paraJson());
            if (!espioes.isEmpty()) {
                // Com que espioes ligados o caso foi gravado: o conferir cobra o caso gravado sem o espiao de um saidas-NOME.json.
                j.put("espioes", espioes);
            }
            // O que muda de uma gravacao para outra sem que as duas chamadas iguais mostrem: o numero gerado em caso que nao
            // repete, o valor guardado de outro caso, a data de hoje e a hora sem segundo. A regra de ruido desses lugares vale com esta prova.
            for (Hora h : horasDaChamada(r1, pedido)) {
                if (!c.repetir || relogio.getOrDefault(rotaDoCaso(c.id) + "|" + h.lugar(), false)) {
                    daHora.putIfAbsent(h.pedaco() < 0 ? h.lugar() : "corpo", h.valor());
                    if (h.pedaco() >= 0) {
                        pedacosDaHora.add(h.pedaco());
                    }
                }
            }
            Map<String, Map<String, String>> marcas = new LinkedHashMap<>();
            marcas.put("gerado, porque o caso n\u00e3o repete", c.repetir ? Map.of() : gerados(r1, pedido));
            Set<String> guardados = guardados(c, ex);
            marcas.put("valor guardado de outro caso", guardados.isEmpty() ? Map.of() : lugares(r1, x -> temGuardado(x, guardados)));
            marcas.put("data de hoje, que muda em outro dia", deHoje(r1, pedido));
            marcas.put("hora da chamada, que muda em outro minuto", daHora);
            List<String> todos = marcas.values().stream().flatMap(m -> m.keySet().stream()).distinct().limit(10).collect(Collectors.toList());
            if (!todos.isEmpty()) {
                j.put("gerados", todos);
            }
            Set<Integer> provados = comProva(r1, r2, !c.repetir, pedido, guardados);
            provados.addAll(pedacosDaHora);
            List<Object> trechos = trechos(r1, provados);
            if (!trechos.isEmpty()) {
                // No corpo que nao e JSON, os pedacos que mudam sozinhos: a prova da regra "texto:".
                j.put("trechos", trechos);
            }
            if (daSegundaVolta != null && c.solto()) {
                // A consulta antes da primeira escrita viu o banco do comeco. A que vem depois diz se la a resposta era outra.
                boolean muda = semRespostaAntes.contains(c.id);
                if (antesDaEscrita.containsKey(c.id)) {
                    Set<String> sozinhos = new TreeSet<>(variou.getOrDefault(c.id, List.of()));
                    sozinhos.addAll(todos);
                    muda = daSegundaVolta.aplicar(diferencas(c.id, antesDaEscrita.get(c.id), r1)).stream().anyMatch(d -> d.reprova(false) && !sozinhos.contains(semIndice(d.onde)));
                }
                j.put(MUDA_ANTES, muda);
                if (muda) {
                    mudamAntes.add(c.id);
                }
            }
            Files.writeString(arq, Json.escrever(j) + "\n");
            System.out.println("GRAVADO " + c.id + ": " + r1.status);
            if (c.solto()) {
                primeiras.put(c, r1);
            }
            String textoDoR1 = textoDoCorpo(r1);
            marcas.forEach((tipo, m) -> m.forEach((lugar, valor) -> {
                if (todos.contains(lugar) && cobertos.stream().noneMatch(r -> globs(r[0]).matcher(c.id).matches()
                        && (semIndice(r[1]).equalsIgnoreCase(lugar) || r[1].startsWith("texto:") && lugar.equals("corpo")))) {
                    // No corpo que nao e JSON, a sugestao ja e a regra "texto:" do pedaco.
                    String chave = (lugar.equals("corpo") ? regraDeTexto(textoDoR1, valor, provados) : lugar) + "|" + rotaDoCaso(c.id);
                    if (!semRegra.computeIfAbsent(chave, k -> new ArrayList<>()).contains(c.id)) {
                        semRegra.get(chave).add(c.id);
                    }
                    exemplo.putIfAbsent(chave, valor);
                    porque.putIfAbsent(chave, tipo);
                }
            }));
            String pessoais = dadosPessoais(c.caminho + " " + c.corpo + " " + r1.texto() + " " + c.textoDosArquivos());
            if (!pessoais.isEmpty()) {
                System.out.println("   ATEN\u00c7\u00c3O: h\u00e1 valor com cara de " + pessoais + ". Confirme que \u00e9 dado de teste antes de guardar no git.");
            }
            for (String a : c.fechados()) {
                if (fechadosAvisados.add(a)) {
                    System.out.println("   ATEN\u00c7\u00c3O: contrato/" + a + " \u00e9 compactado ou bin\u00e1rio, e a ferramenta n\u00e3o procura CPF, CNPJ nem cart\u00e3o dentro dele. "
                            + "Confirme que \u00e9 dado de teste antes de guardar no git.");
                }
            }
            gravados++;
        }
        if (mantidos == 0 && daSegundaVolta != null) {
            marcarOsQueMudam(ex, ouro, primeiras, variou, daSegundaVolta);
            if (!mudamAntes.isEmpty()) {
                System.out.println();
                System.out.println(mudamAntes.size() + (mudamAntes.size() == 1 ? " consulta vem depois de um caso que grava e respondia" : " consultas v\u00eam depois de um caso que grava e respondiam")
                        + " outro dado antes da primeira escrita: " + alguns(mudamAntes, 5) + ". Isso ficou na grava\u00e7\u00e3o (mudaAntes): o --sem-escrita deixa "
                        + (mudamAntes.size() == 1 ? "essa" : "essas") + " de fora, e no fim " + (mudamAntes.size() == 1 ? "ela vale" : "elas valem") + " contra a grava\u00e7\u00e3o, e n\u00e3o contra o antigo ao vivo.");
            }
        } else if (gravados > 0 && casos.stream().anyMatch(c -> !c.repetir) && casos.stream().anyMatch(Caso::solto)) {
            // Na gravacao parcial, o fim da sequencia nao e o da sequencia inteira: a segunda volta nao roda, e o caso novo fica sem a marca.
            System.out.println();
            System.out.println("AVISO: grava\u00e7\u00e3o parcial. S\u00f3 a grava\u00e7\u00e3o completa v\u00ea quais casos respondem outro dado depois dos casos que gravam, e a rodada de chamadas"
                    + " ao mesmo tempo do fim depende disso. Volte o antigo ao estado do come\u00e7o e rode: "
                    + comando(op, "gravar --base " + base + (versao != null ? " --versao " + versao : "") + " --regravar '*'")
                    + ". Depois, a reprise, que grava e apaga dado de novo: s\u00f3 no antigo do ambiente de teste, com os espi\u00f5es em --repetir.");
        }
        ex.desligar();
        gravarManifesto(ouro);
        if (gravados > 0 || versao != null) {
            gravarOrigem(op, base, versao, servidor, gravados, mantidos == 0);
            gravarVariacao(op, casos, variou);
        }
        System.out.println();
        System.out.println(gravados + " gravados, " + mantidos + " j\u00e1 existiam, " + problemas + " com problema.");
        avisarRepetidos(op, ouro);
        if (!semRegra.isEmpty()) {
            System.out.println();
            System.out.println("AVISO: valor que muda a cada grava\u00e7\u00e3o, sem regra de ru\u00eddo. O servi\u00e7o novo vai responder outro valor nesses lugares:");
            // Uma regra por lugar e formato, com os casos juntos: o mesmo motivo se escreve uma vez so.
            Map<String, List<String>> juntos = new LinkedHashMap<>();
            Map<String, List<String>> quais = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> e : semRegra.entrySet()) {
                int corte = e.getKey().lastIndexOf('|');
                String rota = e.getKey().substring(corte + 1);
                List<String> cs = e.getValue();
                String formato = desenho(exemplo.get(e.getKey()));
                String chave = Json.compacto(e.getKey().substring(0, corte)) + ", \"formato\": " + Json.compacto(formato) + "|" + porque.get(e.getKey());
                juntos.computeIfAbsent(chave, k -> new ArrayList<>()).addAll(cs);
                quais.computeIfAbsent(chave, k -> new ArrayList<>()).add(cs.size() == 1 ? cs.get(0) : cs.size() + " casos de " + rota);
            }
            int n = 0;
            for (Map.Entry<String, List<String>> e : juntos.entrySet()) {
                if (n++ == 15) {
                    System.out.println("   ... e mais " + (juntos.size() - 15) + " lugares. Rode o conferir do Espec para ver todos.");
                    break;
                }
                int corte = e.getKey().lastIndexOf('|');
                String regra = e.getKey().substring(0, corte);
                String lugar = String.valueOf(Json.ler(regra.substring(0, regra.lastIndexOf(", \"formato\": "))));
                System.out.println("   " + lugar + " em " + enumerar(quais.get(e.getKey())) + " (" + e.getKey().substring(corte + 1) + "): {\"caso\": \"" + dosCasos(e.getValue(), casos)
                        + "\", \"onde\": " + regra + ", \"motivo\": \"PREENCHER\"}");
            }
            System.out.println("Para cada linha que muda mesmo, escreva a regra em contrato/ruido.json, com o motivo de verdade. Valor de neg\u00f3cio n\u00e3o ganha regra. "
                    + "Se o conferir disser que a regra pega um caso em que o valor ficou igual, troque o caso da regra pela lista dos casos.");
        }
        if (versao == null) {
            System.out.println("FALTA a vers\u00e3o gravada. Rode de novo com --versao e a tag ou vers\u00e3o do WAR que est\u00e1 em produ\u00e7\u00e3o: " + comando(op, "gravar --base " + base + " --versao VERSAO"));
        }
        sugestoes = agrupar(sugestoes, casos);
        if (!sugestoes.isEmpty()) {
            Path arq = lugar(op, "sugestoes", "relatorios/ruido-sugerido.json");
            if (arq.toAbsolutePath().getParent() != null) {
                Files.createDirectories(arq.toAbsolutePath().getParent());
            }
            Files.writeString(arq, Json.escrever(sugestoes) + "\n");
            System.out.println(sugestoes.size() + " lugares mudaram entre duas chamadas iguais. Regras sugeridas em " + arq);
            System.out.println("Revise, troque PREENCHER pelo motivo e copie para " + lugar(op, "ruido", "contrato/ruido.json") + ".");
        }
        return problemas == 0 ? 0 : 1;
    }

    /**
     * Depois dos casos que gravam, a mesma consulta pode trazer outro dado: a lista cresceu, o saldo mudou. A gravacao diz
     * quais, e a rodada ao mesmo tempo, que vem no fim da comparacao, nao confunde isso com mistura entre consumidores.
     */
    static void marcarOsQueMudam(Executor ex, Path ouro, Map<Caso, Resposta> primeiras, Map<String, List<String>> variou, Regras regras) throws Exception {
        int mudam = 0;
        for (Map.Entry<Caso, Resposta> e : primeiras.entrySet()) {
            Caso c = e.getKey();
            Path arq = ouro.resolve(c.id + ".json");
            Map<String, Object> j = objeto(Json.ler(Files.readString(arq)));
            Set<String> sozinhos = new TreeSet<>(variou.getOrDefault(c.id, List.of()));
            lista(j.get("gerados")).forEach(g -> sozinhos.add(String.valueOf(g)));
            try {
                Resposta agora = ex.executar(c, "repete");
                // Com as regras de ruido, como na comparacao: a hora que muda de um minuto para outro nao marca o caso.
                // A marca fica em todo caso solto, true ou false: o conferir sabe assim que o caso passou pela segunda volta.
                boolean muda = regras.aplicar(diferencas(c.id, e.getValue(), agora)).stream().anyMatch(d -> d.reprova(false) && !sozinhos.contains(semIndice(d.onde)));
                j.put(MUDA_DEPOIS, muda);
                Files.writeString(arq, Json.escrever(j) + "\n");
                if (muda) {
                    mudam++;
                }
            } catch (IOException x) {
                System.out.println("FALHOU  " + c.id + " na segunda volta: " + causa(x));
            }
        }
        if (mudam > 0) {
            System.out.println();
            System.out.println(mudam + (mudam == 1 ? " caso responde" : " casos respondem") + " outro dado depois dos casos que gravam. Isso ficou na grava\u00e7\u00e3o, para a rodada de chamadas ao mesmo tempo.");
        }
    }

    /**
     * De onde veio a linha de base: endereco, hora, versao, commit e se o codigo fora de openspec/ estava sem mudanca.
     * A gravacao anterior fica em "anteriores", porque o --regravar muda so parte dos casos.
     */
    static void gravarOrigem(Map<String, String> op, String base, String versao, Set<String> servidor, int gravados, boolean completa) throws IOException {
        Path arq = lugar(op, "origem", "contrato/origem.json");
        List<Object> anteriores = new ArrayList<>();
        if (Files.exists(arq)) {
            Map<String, Object> velho = objeto(Json.ler(Files.readString(arq)));
            anteriores.addAll(lista(velho.remove("anteriores")));
            anteriores.add(0, velho);
        }
        Path modulo = modulo(op);
        String commit = git(modulo, "rev-parse", "HEAD");
        String status = git(modulo, "status", "--porcelain", "--untracked-files=normal", "--", ".", ":(exclude)openspec");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("base", base);
        m.put("quando", java.time.OffsetDateTime.now().withNano(0).toString());
        m.put("versao", versao == null ? Json.NULO : versao);
        m.put("commit", commit == null ? Json.NULO : commit.trim());
        m.put("arvoreLimpa", status == null ? Json.NULO : (Object) status.isBlank());
        m.put("servidor", new ArrayList<Object>(servidor));
        m.put("gravados", gravados);
        // Completa: todos os casos gravados nesta vez, em sequencia. Com caso que grava, so ela tem o estado do banco da comparacao.
        m.put("completa", completa);
        m.put("anteriores", new ArrayList<>(anteriores.subList(0, Math.min(20, anteriores.size()))));
        Files.createDirectories(arq.toAbsolutePath().getParent());
        Files.writeString(arq, Json.escrever(m) + "\n");
        if (status != null && !status.isBlank()) {
            System.out.println("ATEN\u00c7\u00c3O: h\u00e1 c\u00f3digo mudado fora de openspec/. A linha de base precisa vir do servi\u00e7o antigo sem mudan\u00e7a: volte o c\u00f3digo e regrave.");
        }
    }

    /** Os lugares que mudaram entre duas chamadas iguais, por caso. So eles podem ter regra de ruido. */
    static void gravarVariacao(Map<String, String> op, List<Caso> casos, Map<String, List<String>> variou) throws IOException {
        Path arq = lugar(op, "variacao", "contrato/variacao.json");
        Map<String, Object> m = new TreeMap<>();
        if (Files.exists(arq)) {
            m.putAll(objeto(Json.ler(Files.readString(arq))));
        }
        Set<String> ids = casos.stream().map(c -> c.id).collect(Collectors.toSet());
        m.keySet().retainAll(ids);
        variou.forEach((k, v) -> m.put(k, new ArrayList<Object>(v)));
        Files.createDirectories(arq.toAbsolutePath().getParent());
        Files.writeString(arq, Json.escrever(m) + "\n");
    }

    /**
     * A pasta que tem o openspec/ da mudanca: a raiz do repositorio, ou a pasta de um modulo quando o repositorio tem
     * mais de um WAR. Sem openspec/ no caminho, a pasta atual.
     */
    static Path modulo(Map<String, String> op) {
        Path pasta = (op.containsKey("pasta") ? Path.of(op.get("pasta")) : pastaPadrao()).toAbsolutePath().normalize();
        for (Path x = pasta; x != null && x.getParent() != null; x = x.getParent()) {
            if (x.getFileName().toString().equals("openspec")) {
                return x.getParent();
            }
        }
        return Path.of("").toAbsolutePath();
    }

    /** O git, sem shell, na pasta dada. Null se nao houver git ou repositorio. */
    static String git(Path dir, String... args) {
        List<String> c = new ArrayList<>(List.of("git", "-c", "core.quotepath=off"));
        c.addAll(List.of(args));
        try {
            Process p = new ProcessBuilder(c).directory(dir.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            p.getOutputStream().close();
            String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return p.waitFor() == 0 ? s : null;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** Diz que tipo de dado pessoal parece haver no texto, sem mostrar o valor. */
    static String dadosPessoais(String t) {
        Set<String> achados = new LinkedHashSet<>();
        Matcher m = Pattern.compile("(?<![\\dA-Z])(\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2})(?!\\d)").matcher(t);
        while (m.find()) {
            if (digitosConferem(m.group(1), 11)) {
                achados.add("CPF");
            }
        }
        m = Pattern.compile("(?<![\\dA-Z])([\\dA-Z]{2}\\.?[\\dA-Z]{3}\\.?[\\dA-Z]{3}/?[\\dA-Z]{4}-?\\d{2})(?!\\d)").matcher(t);
        while (m.find()) {
            if (digitosConferem(m.group(1), 14)) {
                achados.add("CNPJ");
            }
        }
        m = Pattern.compile("(?<!\\d)([3-6]\\d{3}[ -]?\\d{4}[ -]?\\d{4}[ -]?\\d{4})(?!\\d)").matcher(t);
        while (m.find()) {
            String d = m.group(1).replaceAll("\\D", "");
            int soma = 0;
            for (int i = 0; i < 16; i++) {
                int n = d.charAt(15 - i) - '0';
                soma += i % 2 == 0 ? n : n * 2 > 9 ? n * 2 - 9 : n * 2;
            }
            if (soma % 10 == 0) {
                achados.add("cart\u00e3o");
            }
        }
        m = Pattern.compile("[\\w.+-]+@([\\w-]+\\.)+[a-z]{2,}").matcher(t);
        while (m.find()) {
            if (!m.group().matches(".*@(.*\\.)?(exemplo|example|teste?)\\..*")) {
                achados.add("e-mail");
            }
        }
        return String.join(", ", achados);
    }

    /** Digitos verificadores do CPF (11) e do CNPJ (14, com letras desde 2026). */
    static boolean digitosConferem(String v, int tamanho) {
        String s = v.replaceAll("[^0-9A-Z]", "");
        if (s.length() != tamanho || s.chars().distinct().count() == 1) {
            return false;
        }
        for (int dv = tamanho - 2; dv < tamanho; dv++) {
            int soma = 0;
            for (int i = 0; i < dv; i++) {
                int peso = tamanho == 11 ? dv + 1 - i : (dv - 1 - i) % 8 + 2;
                soma += (s.charAt(i) - '0') * peso;
            }
            int resto = soma % 11;
            if (s.charAt(dv) - '0' != (resto < 2 ? 0 : 11 - resto)) {
                return false;
            }
        }
        return true;
    }

    /** O mesmo lugar com o mesmo formato em varios casos vira uma regra so, com um motivo so. */
    static List<Object> agrupar(List<Object> sugestoes, List<Caso> casos) {
        Map<String, Map<String, Object>> m = new LinkedHashMap<>();
        Map<String, List<String>> ids = new HashMap<>();
        for (Object o : sugestoes) {
            Map<String, Object> r = objeto(o);
            if (!texto(r, "onde").startsWith("texto:")) {
                r.put("onde", semIndice(texto(r, "onde")));
            }
            String chave = (texto(r, "onde").startsWith("texto:") ? texto(r, "onde") : texto(r, "onde").toLowerCase(Locale.ROOT)) + "|" + texto(r, "formato");
            m.putIfAbsent(chave, r);
            List<String> l = ids.computeIfAbsent(chave, k -> new ArrayList<>());
            if (!l.contains(texto(r, "caso"))) {
                l.add(texto(r, "caso"));
            }
        }
        m.forEach((k, r) -> r.put("caso", dosCasos(ids.get(k), casos)));
        return new ArrayList<>(m.values());
    }

    /**
     * O campo caso de uma regra que vale para estes casos, e so para eles: a rota inteira com * so quando todos os casos dela
     * estao na lista, porque o conferir barra a regra que pega caso em que o valor ficou igual.
     */
    static String dosCasos(List<String> ids, List<Caso> casos) {
        List<Caso> valem = casos.stream().filter(c -> !c.rascunho()).toList();
        if (ids.size() > 1 && valem.stream().allMatch(c -> ids.contains(c.id))) {
            return "*";
        }
        Set<String> s = new LinkedHashSet<>();
        for (String id : ids) {
            String rota = rotaDoCaso(id);
            List<Caso> daRota = valem.stream().filter(c -> rotaDoCaso(c.id).equals(rota)).toList();
            s.add(!rota.equals("GERAL") && daRota.size() > 1 && daRota.stream().allMatch(c -> ids.contains(c.id)) ? rota + "-*" : id);
        }
        return String.join(",", s);
    }

    static String enumerar(List<String> l) {
        return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    static Map<String, Object> sugestao(String caso, Dif d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("caso", caso);
        m.put("onde", d.onde);
        m.put("formato", formatoDe(d.antes));
        m.put("motivo", "PREENCHER");
        return m;
    }

    /** Transforma um valor de exemplo em uma expressao que aceita outros valores com o mesmo desenho. */
    static String formatoDe(String v) {
        if (v == null) {
            return "^PREENCHER$";
        }
        String s = v.startsWith("\"") && v.endsWith("\"") && v.length() > 1 ? v.substring(1, v.length() - 1) : v;
        if (s.matches(RFC_1123)) {
            return "^" + RFC_1123 + "$";
        }
        if (s.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) {
            return "^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$";
        }
        if (s.matches("-?\\d+")) {
            return s.length() >= 10 ? "^\\d{" + s.length() + "}$" : "^-?\\d+$";
        }
        StringBuilder sb = new StringBuilder("^");
        int i = 0;
        while (i < s.length()) {
            char ch = s.charAt(i);
            String classe = Character.isDigit(ch) ? "\\d" : Character.isLetter(ch) ? "\\p{L}" : null;
            if (classe == null) {
                sb.append("\\.[]{}()*+-?^$|/".indexOf(ch) >= 0 && ch != '-' && ch != '/' ? "\\" + ch : String.valueOf(ch));
                i++;
                continue;
            }
            int n = 0;
            while (i < s.length() && (classe.equals("\\d") ? Character.isDigit(s.charAt(i)) : Character.isLetter(s.charAt(i)))) {
                n++;
                i++;
            }
            sb.append(classe).append(n > 1 ? "{" + n + "}" : "");
        }
        return sb.append("$").toString();
    }

    // ---------------------------------------------------------------- comparar

    static int comparar(Map<String, String> op) throws Exception {
        String base = semCaminhoRepetido(exige(op, "base"), lerCasos(op));
        if (op.containsKey("reprise") && Stream.of("caso", "sem-escrita", "antigo").anyMatch(op::containsKey)) {
            throw new Uso("A reprise compara o antigo com a grava\u00e7\u00e3o, em todos os casos: tire --caso, --sem-escrita e --antigo.");
        }
        Path ouro = lugar(op, "ouro", "contrato/respostas");
        List<String> alterados = problemasNoManifesto(ouro);
        if (!alterados.isEmpty()) {
            throw new Uso("A linha de base n\u00e3o confere com o MANIFESTO: " + String.join("; ", alterados)
                    + ". Recupere os arquivos pelo git. A linha de base s\u00f3 muda com o comando gravar contra o servi\u00e7o antigo.");
        }
        List<Caso> casos = lerCasos(op);
        Regras regras = Regras.ler(op, false);
        boolean estrito = op.containsKey("estrito");
        Pattern filtro = globs(op.getOrDefault("caso", "*"));
        Executor ex = new Executor(base, op);
        boolean semEscrita = op.containsKey("sem-escrita");
        exigirAmbiente(casos.stream().filter(c -> !(semEscrita && !c.solto()) && (filtro.matcher(c.id).matches() || c.usadoPorOutros)).toList());
        semSegredoEmArquivo(op, casos);
        Set<String> preparo = semEscrita || !op.containsKey("caso") ? Set.of() : preparo(casos, filtro, ouro);
        for (String[] e : ex.modos()) {
            if (e[1].equals("repassa")) {
                throw new Uso("O espi\u00e3o em " + e[0] + " repassa para o outro sistema e grava em contrato/" + e[2] + " (subiu com --destino). Numa compara\u00e7\u00e3o ou na reprise, ele trocaria "
                        + "as chamadas gravadas de cada caso pelas de agora. Pare esse espi\u00e3o e suba com --repetir, que responde o que foi gravado: "
                        + comando(op, "espiao --porta " + porta(e[0]) + " --repetir" + nomeDoEspiao(e[2])) + ". Se ele j\u00e1 rodou numa compara\u00e7\u00e3o, confira contrato/" + e[2]
                        + " com git diff e recupere pelo git o que mudou.");
            }
        }
        List<String> grava = semEscrita ? List.of() : casos.stream().filter(c -> !c.repetir && !c.rascunho() && (preparo.contains(c.id) || filtro.matcher(c.id).matches())).map(c -> c.id).toList();
        if (!grava.isEmpty() && op.containsKey("reprise")) {
            System.out.println("ATEN\u00c7\u00c3O: a reprise chama de novo " + grava.size() + (grava.size() == 1 ? " caso que grava ou apaga" : " casos que gravam ou apagam") + " dado (" + alguns(grava, 3)
                    + ") no servi\u00e7o em " + base + ". Ele precisa ser o antigo do ambiente de teste, reiniciado e com a massa como no come\u00e7o da grava\u00e7\u00e3o, nunca um servi\u00e7o com dado de algu\u00e9m.");
        } else if (!grava.isEmpty()) {
            System.out.println("ATEN\u00c7\u00c3O: " + (grava.size() == 1 ? "o caso que grava ou apaga" : "os " + grava.size() + " casos que gravam ou apagam") + " dado (" + alguns(grava, 3) + ") "
                    + (grava.size() == 1 ? "roda" : "rodam") + " no servi\u00e7o em " + base + ": use s\u00f3 o ambiente de teste."
                    + (preparo.isEmpty() ? "" : " Entre eles, " + preparo.size() + (preparo.size() == 1 ? " \u00e9 de outra rota: roda" : " s\u00e3o de outras rotas: rodam")
                            + " antes, para o dado chegar como na grava\u00e7\u00e3o, e n\u00e3o " + (preparo.size() == 1 ? "entra" : "entram") + " no veredito."));
        }
        String antigo = op.get("antigo");
        Executor exAntigo = null;
        Regras daDeriva = null;
        if (antigo != null) {
            Map<String, String> semEspiao = new HashMap<>(op);
            semEspiao.remove("espiao");
            exAntigo = new Executor(semCaminhoRepetido(antigo, casos), semEspiao);
            daDeriva = Regras.ler(op, false);
            daDeriva.aceites.clear();
        }
        Map<String, Resposta> esperado = new HashMap<>();
        List<String> derivas = new ArrayList<>();
        List<String> soOAntigo = new ArrayList<>();
        Set<String> comSaida = antigo != null ? casosComSaida(ouro.getParent()) : Set.of();
        int misto = 0;
        int aoVivo = 0;
        int deFora = 0;
        Set<String> servidor = new TreeSet<>();

        List<Resultado> resultados = new ArrayList<>();
        int escrita = primeiraEscrita(casos);
        int mudamComEscrita = 0;
        int semMarcaAntes = 0;
        int peloGravado = 0;
        List<String> dependem = new ArrayList<>();
        List<Caso> semPreparo = new ArrayList<>();
        for (int i = 0; i < casos.size(); i++) {
            Caso c = casos.get(i);
            if (semEscrita && !c.solto()) {
                deFora++;
                continue;
            }
            boolean pedido = filtro.matcher(c.id).matches();
            boolean soPreparo = !pedido && !c.usadoPorOutros;
            if (soPreparo && !preparo.contains(c.id)) {
                continue;
            }
            Path arq = ouro.resolve(c.id + ".json");
            if (soPreparo && !(Files.exists(arq) && c.impressao().equals(objeto(Json.ler(Files.readString(arq))).get("pedido")))) {
                semPreparo.add(c);
                continue;
            }
            if (!Files.exists(arq)) {
                resultados.add(new Resultado(c, "sem linha de base", List.of()));
                continue;
            }
            Map<String, Object> salvo = objeto(Json.ler(Files.readString(arq)));
            if (!c.impressao().equals(salvo.get("pedido"))) {
                resultados.add(new Resultado(c, "o caso mudou depois de gravado", List.of()));
                continue;
            }
            // A consulta que muda com os casos que gravam: sem as escritas, ou no antigo que nao as recebeu, a resposta e outra.
            boolean daEscrita = c.solto() && dasEscritas(salvo, escrita >= 0 && i > escrita);
            if (semEscrita && daEscrita) {
                deFora++;
                mudamComEscrita++;
                semMarcaAntes += salvo.containsKey(MUDA_ANTES) || Boolean.TRUE.equals(salvo.get(MUDA_DEPOIS)) ? 0 : 1;
                continue;
            }
            if (exAntigo != null && pedido && daEscrita) {
                peloGravado++;
            }
            Resposta antes = Resposta.deJson(salvo);
            try {
                if (exAntigo != null && pedido && c.solto() && !daEscrita) {
                    // R13: quem vale e o antigo chamado agora. A gravacao mostra so o que mudou nele desde que foi gravado.
                    Resposta vivo;
                    try {
                        vivo = exAntigo.executar(c);
                    } catch (IOException e) {
                        resultados.add(new Resultado(c, "o antigo em " + antigo + " n\u00e3o respondeu: " + causa(e), List.of()));
                        continue;
                    }
                    List<String> mudou = daDeriva.aplicar(diferencas(c.id, antes, vivo)).stream().filter(d -> d.reprova(false)).map(d -> semIndice(d.onde)).distinct().toList();
                    if (!mudou.isEmpty()) {
                        derivas.add(c.id + ": " + String.join(", ", mudou.subList(0, Math.min(4, mudou.size()))) + (mudou.size() > 4 ? " e mais " + (mudou.size() - 4) : ""));
                    }
                    Resposta depois = ex.executar(c);
                    identidade(servidor, depois);
                    List<Dif> contraVivo = regras.aplicar(diferencas(c, vivo, depois));
                    if (!mudou.isEmpty() && contraVivo.stream().anyMatch(d -> d.reprova(estrito))
                            && regras.aplicar(diferencas(c, antes, depois)).stream().noneMatch(d -> d.reprova(estrito))) {
                        soOAntigo.add(c.id);
                    }
                    if (comSaida.contains(c.id)) {
                        // O novo recebe do espiao as respostas gravadas do outro sistema; o antigo de agora, as de agora.
                        // Cada campo vale se bate com um dos dois. Na rodada ao mesmo tempo, vale a resposta do proprio novo.
                        Set<String> contraGravacao = regras.aplicar(diferencas(c, antes, depois)).stream().filter(d -> d.reprova(estrito)).map(d -> d.onde).collect(Collectors.toSet());
                        contraVivo = contraVivo.stream().filter(d -> !d.reprova(estrito) || contraGravacao.contains(d.onde)).collect(Collectors.toList());
                        esperado.put(c.id, depois);
                        misto++;
                    } else {
                        esperado.put(c.id, vivo);
                    }
                    aoVivo++;
                    resultados.add(new Resultado(c, null, contraVivo));
                    continue;
                }
                Resposta depois = ex.executar(c);
                identidade(servidor, depois);
                Resultado r = new Resultado(c, null, regras.aplicar(diferencas(c, antes, depois)));
                if (!pedido) {
                    if (r.reprova(estrito)) {
                        semPreparo.add(c);
                    }
                } else if (r.reprova(estrito) && faltouPreparo(c, salvo, semPreparo)) {
                    dependem.add(c.id);
                } else {
                    resultados.add(r);
                }
            } catch (SemValor e) {
                if (soPreparo) {
                    semPreparo.add(c);
                } else if (pedido && !semPreparo.isEmpty()) {
                    dependem.add(c.id);
                } else {
                    resultados.add(new Resultado(c, e.getMessage(), List.of()));
                }
            } catch (IOException e) {
                resultados.add(new Resultado(c, "sem resposta: " + causa(e), List.of()));
            }
        }
        Juntas juntas = null;
        int porVez = Integer.parseInt(op.getOrDefault("juntas", op.containsKey("caso") ? "0" : "20"));
        if (porVez > 1) {
            Set<String> bons = resultados.stream().filter(r -> !r.reprova(false)).map(r -> r.caso.id).collect(Collectors.toSet());
            boolean houveEscrita = !semEscrita && casos.stream().anyMatch(c -> !c.repetir);
            juntas = aoMesmoTempo(ex, casos.stream().filter(c -> bons.contains(c.id) && c.solto()).toList(), ouro, regras, porVez, esperado, houveEscrita);
        }
        ex.desligar();
        servidor.forEach(s -> System.out.println("Respondeu com " + s));
        if (semEscrita) {
            System.out.println("Fora desta confer\u00eancia: " + deFora + " casos que gravam, apagam ou dependem de outro caso."
                    + (mudamComEscrita == 0 ? "" : " " + mudamComEscrita + (mudamComEscrita == 1 ? " deles \u00e9 consulta cuja resposta muda" : " deles s\u00e3o consultas cuja resposta muda")
                    + " com os casos que gravam" + (semMarcaAntes == 0 ? "" : " (" + semMarcaAntes + " por virem depois de um caso que grava, numa grava\u00e7\u00e3o sem a marca mudaAntes."
                    + " A grava\u00e7\u00e3o completa de novo diz quais podem entrar)") + "."));
        }
        if (!semPreparo.isEmpty()) {
            System.out.println("Preparo: " + semPreparo.size() + (semPreparo.size() == 1 ? " caso de outra rota ainda n\u00e3o responde" : " casos de outras rotas ainda n\u00e3o respondem")
                    + " como na grava\u00e7\u00e3o (" + alguns(semPreparo.stream().map(c -> c.id).toList(), 5) + ").");
        }
        if (!dependem.isEmpty()) {
            System.out.println("N\u00c3O COMPARADO: " + alguns(dependem, 5) + ". " + (dependem.size() == 1 ? "A resposta desse caso depende" : "A resposta desses casos depende")
                    + " do dado que a outra rota grava, e ela ainda n\u00e3o responde como na grava\u00e7\u00e3o. A diferen\u00e7a pode ser s\u00f3 essa. "
                    + (dependem.size() == 1 ? "Ele entra" : "Eles entram") + " na compara\u00e7\u00e3o quando a outra rota estiver pronta.");
        }
        if (antigo != null) {
            System.out.println("Antigo ao vivo: " + aoVivo + " casos comparados com " + antigo + " agora; " + derivas.size() + " mudaram desde a grava\u00e7\u00e3o."
                    + (peloGravado == 0 ? "" : " " + peloGravado + (peloGravado == 1 ? " consulta que muda com os casos que gravam valeu" : " consultas que mudam com os casos que gravam valeram")
                    + " contra a grava\u00e7\u00e3o, porque o antigo de agora n\u00e3o recebeu as escritas desta rodada."));
            derivas.stream().limit(5).forEach(d -> System.out.println("   " + d));
            if (!soOAntigo.isEmpty()) {
                System.out.println("   " + soOAntigo.size() + (soOAntigo.size() == 1 ? " caso bate" : " casos batem") + " com a grava\u00e7\u00e3o e n\u00e3o com o antigo de agora: "
                        + String.join(", ", soOAntigo.subList(0, Math.min(5, soOAntigo.size()))) + (soOAntigo.size() > 5 ? " e mais " + (soOAntigo.size() - 5) : "") + ".");
                System.out.println("   " + DOIS_BANCOS);
            }
            if (misto > 0) {
                System.out.println("Com outro sistema: " + misto + " casos valem campo a campo contra o antigo de agora ou contra a grava\u00e7\u00e3o, porque o novo recebe do espi\u00e3o as respostas gravadas.");
            }
        }
        // Gravacao que nenhum caso usa: alguem tirou o caso da lista, e a comparacao ficaria menor sem ninguem ver.
        Set<String> ids = casos.stream().map(c -> c.id).collect(Collectors.toSet());
        if (!op.containsKey("caso")) {
            for (String n : arquivos(ouro).keySet()) {
                String id = n.replaceFirst("\\.json$", "");
                if (!ids.contains(id)) {
                    Caso c = new Caso();
                    c.id = id;
                    resultados.add(new Resultado(c, "tem grava\u00e7\u00e3o, mas saiu do arquivo de casos", List.of()));
                }
            }
        }
        boolean parcial = op.containsKey("caso") || semEscrita;
        Path relatorio = op.containsKey("reprise") ? lugar(op, "reprise", "relatorios/reprise.md")
                : lugar(op, "relatorio", parcial ? "relatorios/comparacao-parcial.md" : "relatorios/comparacao.md");
        return fechar(op.containsKey("reprise") ? "Reprise: o antigo comparado com a pr\u00f3pria grava\u00e7\u00e3o" : "Compara\u00e7\u00e3o de contrato", base, resultados, regras, relatorio,
                estrito, !parcial, impressaoDaBase(ouro), juntas,
                new Extra(antigo, aoVivo, misto, derivas, semEscrita ? deFora : -1, soOAntigo, dependem));
    }

    record Juntas(int chamadas, int porVez, int diferentes, List<String> exemplos, int mudaram, List<String> naoMudaram) {
        String resumo() {
            return chamadas == 0 ? "nenhum caso pode se repetir" : chamadas + ", " + porVez + " de cada vez, " + diferentes + " diferentes"
                    + (mudaram == 0 ? "" : ". " + mudaram + (mudaram == 1 ? " caso traz" : " casos trazem") + " outro dado depois dos casos que gravam, como no antigo, e " + (mudaram == 1 ? "valeu" : "valeram") + " contra a resposta de agora");
        }
    }

    /**
     * Repete os casos que passaram, muitos ao mesmo tempo. Em sequencia, um dado guardado em campo de uma classe unica nao aparece;
     * com chamadas juntas, a resposta de um consumidor sai com o dado de outro.
     */
    static Juntas aoMesmoTempo(Executor ex, List<Caso> todos, Path ouro, Regras regras, int porVez, Map<String, Resposta> esperado, boolean houveEscrita) throws Exception {
        List<Caso> casos = todos.stream().filter(c -> !c.id.contains(VIZINHO)).toList();
        if (casos.isEmpty()) {
            return new Juntas(0, porVez, 0, List.of(), 0, List.of());
        }
        ex.avisar("__juntas");
        int total = Math.min(3000, Math.max(400, casos.size() * 5));
        Map<String, Resposta> antes = new HashMap<>();
        int mudaram = 0;
        List<String> semMarca = new ArrayList<>();
        List<String> naoMudaram = new ArrayList<>();
        for (Caso c : casos) {
            Map<String, Object> salvo = objeto(Json.ler(Files.readString(ouro.resolve(c.id + ".json"))));
            Resposta vale = esperado.containsKey(c.id) ? esperado.get(c.id) : Resposta.deJson(salvo);
            if (houveEscrita) {
                // Uma chamada sozinha, depois dos casos que gravam. Se ela mudou e o antigo tambem mudava, ela diz o que esperar.
                try {
                    Resposta agora = ex.chamar(c);
                    if (regras.aplicar(diferencas(c, vale, agora)).stream().anyMatch(d -> d.reprova(false))) {
                        if (Boolean.TRUE.equals(salvo.get(MUDA_DEPOIS))) {
                            vale = agora;
                            mudaram++;
                        } else {
                            semMarca.add(c.id);
                        }
                    } else if (Boolean.TRUE.equals(salvo.get(MUDA_DEPOIS))) {
                        // No antigo, a resposta mudava depois dos casos que gravam. No novo continua a do comeco: a escrita nao ficou.
                        naoMudaram.add(c.id);
                    }
                } catch (IOException e) {
                    semMarca.add(c.id);
                }
            }
            antes.put(c.id, vale);
        }
        List<Caso> fila = new ArrayList<>();
        java.util.Random sorte = new java.util.Random(25);
        while (fila.size() < total) {
            List<Caso> volta = new ArrayList<>(casos);
            Collections.shuffle(volta, sorte);
            fila.addAll(volta);
        }
        List<String> exemplos = Collections.synchronizedList(new ArrayList<>());
        java.util.concurrent.atomic.AtomicInteger diferentes = new java.util.concurrent.atomic.AtomicInteger();
        var pool = Executors.newFixedThreadPool(porVez);
        for (Caso c : fila.subList(0, total)) {
            pool.submit(() -> {
                String erro = null;
                try {
                    List<Dif> ds;
                    Resposta r = ex.chamar(c);
                    synchronized (regras) {
                        ds = regras.aplicar(diferencas(c, antes.get(c.id), r));
                    }
                    erro = ds.stream().filter(d -> d.reprova(false)).findFirst().map(Dif::linha).orElse(null);
                } catch (Exception e) {
                    erro = "sem resposta: " + e;
                }
                if (erro != null) {
                    diferentes.incrementAndGet();
                    exemplos.add(c.id + ": " + erro);
                }
            });
        }
        pool.shutdown();
        if (!pool.awaitTermination(15, java.util.concurrent.TimeUnit.MINUTES)) {
            pool.shutdownNow();
            exemplos.add("a rodada passou de 15 minutos e foi interrompida");
            diferentes.incrementAndGet();
        }
        List<String> mostra = new ArrayList<>(exemplos.stream().sorted().limit(5).toList());
        if (!semMarca.isEmpty()) {
            mostra.add("ATEN\u00c7\u00c3O: " + semMarca.size() + (semMarca.size() == 1 ? " caso respondeu" : " casos responderam") + " certo na primeira vez e diferente na segunda, sem outras chamadas junto: "
                    + String.join(", ", semMarca.subList(0, Math.min(5, semMarca.size()))) + (semMarca.size() > 5 ? " e mais " + (semMarca.size() - 5) : "")
                    + ". Pode ser dado que sobra de uma chamada para outra. Se o antigo tamb\u00e9m muda depois dos casos que gravam, a grava\u00e7\u00e3o ainda n\u00e3o sabe: suba o antigo de novo e rode gravar --regravar '*'.");
        }
        return new Juntas(total, porVez, diferentes.get(), mostra, mudaram, naoMudaram);
    }

    /** Os cabecalhos que dizem qual servidor respondeu. O fim usa para saber se --base e mesmo o servico novo. */
    static void identidade(Set<String> s, Resposta r) {
        for (String n : List.of("Server", "X-Powered-By")) {
            if (r.cabecalhos.get(n) != null) {
                s.add(n + ": " + juntar(r.cabecalhos.get(n)));
            }
        }
    }

    /** Um resumo curto da linha de base, para saber contra qual gravacao um relatorio foi feito. */
    static String impressaoDaBase(Path ouro) throws IOException {
        return sha256(Files.readString(ouro.resolve(MANIFESTO)).replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)).substring(0, 16);
    }

    /** O que so a comparacao de contrato tem: o antigo ao vivo e os casos deixados de fora pelo --sem-escrita (-1 sem ele). */
    record Extra(String antigo, int aoVivo, int misto, List<String> derivas, int deFora, List<String> soOAntigo, List<String> dependem) {
        static final Extra NADA = new Extra(null, 0, 0, List.of(), -1, List.of(), List.of());
    }

    /** Quando o novo bate com a gravacao e o antigo de agora nao: o antigo mudou depois da gravacao, e as duas causas comuns. */
    static final String DOIS_BANCOS = "Se o antigo recebeu escrita de outra rodada, reinicie e volte o banco ao estado da grava\u00e7\u00e3o. Se cada servi\u00e7o tem o pr\u00f3prio banco, "
            + "os casos que gravam rodam s\u00f3 no novo, e o antigo n\u00e3o v\u00ea a escrita: compare s\u00f3 com a grava\u00e7\u00e3o (no fim, --so-gravacao).";

    /** O outro sistema falha so nos casos com este nome: ROTA-001-v-vizinho-404, -500 (ou outro status) e -vazio. */
    static final String VIZINHO = "-v-vizinho-";

    /** A falha que o nome do caso pede, ou null quando a chamada segue para o outro sistema. */
    static Resposta falhaDoVizinho(String caso) {
        Matcher m = Pattern.compile(Pattern.quote(VIZINHO) + "([45]\\d\\d|vazio)$").matcher(caso);
        if (!m.find()) {
            return null;
        }
        Resposta r = new Resposta();
        r.status = m.group(1).equals("vazio") ? 200 : Integer.parseInt(m.group(1));
        r.cabecalhos.put("Content-Type", List.of("application/json"));
        r.cabecalhos.put("X-Do-Espiao", List.of("sim"));
        r.corpo = r.status == 200 ? new byte[0] : "{\"erro\":\"simulado pelo espiao\"}".getBytes(StandardCharsets.UTF_8);
        return r;
    }

    /** Os casos que chamaram outro sistema na gravacao, pelas capturas do espiao em contrato/saidas*.json. */
    static Set<String> casosComSaida(Path contrato) throws IOException {
        Set<String> s = new TreeSet<>();
        if (contrato == null || !Files.isDirectory(contrato)) {
            return s;
        }
        try (java.nio.file.DirectoryStream<Path> ds = Files.newDirectoryStream(contrato, "saidas*.json")) {
            for (Path f : ds) {
                if (Json.ler(Files.readString(f)) instanceof List<?> l) {
                    for (Object o : l) {
                        if (o instanceof Map<?, ?> m && m.get("caso") != null) {
                            s.add(String.valueOf(m.get("caso")));
                        }
                    }
                }
            }
        }
        return s;
    }

    record Resultado(Caso caso, String erro, List<Dif> difs) {
        boolean reprova(boolean estrito) {
            return erro != null || difs.stream().anyMatch(d -> d.reprova(estrito));
        }
    }

    static int fechar(String titulo, String alvo, List<Resultado> rs, Regras regras, Path relatorio, boolean estrito, boolean completo,
                      String linhaDeBase, Juntas juntas, Extra extra) throws IOException {
        boolean misturou = juntas != null && juntas.diferentes > 0;
        boolean naoMudou = juntas != null && !juntas.naoMudaram.isEmpty();
        String naoGravou = !naoMudou ? "" : juntas.naoMudaram.size() + (juntas.naoMudaram.size() == 1 ? " caso n\u00e3o muda" : " casos n\u00e3o mudam") + " depois dos casos que gravam, e no antigo mudava";
        long reprovados = rs.stream().filter(r -> r.reprova(estrito)).count();
        long aceitos = rs.stream().flatMap(r -> r.difs.stream()).filter(d -> d.aceite != null).count();
        long atencao = rs.stream().flatMap(r -> r.difs.stream()).filter(d -> d.atencao && d.aceite == null).count();
        boolean vazio = rs.isEmpty();
        String fora = extra.dependem().isEmpty() ? "" : ", " + extra.dependem().size() + (extra.dependem().size() == 1 ? " n\u00e3o comparado" : " n\u00e3o comparados");
        String veredito = vazio ? "INCOMPLETO (nenhum caso " + (fora.isEmpty() ? "rodou" : "comparado") + fora + ")"
                : reprovados > 0 ? "DIFERENTE (" + reprovados + " de " + rs.size() + " casos" + (misturou ? ", e " + juntas.diferentes + " de " + juntas.chamadas + " chamadas ao mesmo tempo" : "")
                        + (naoMudou ? ", e " + naoGravou : "") + ")"
                : misturou ? "DIFERENTE (" + juntas.diferentes + " de " + juntas.chamadas + " chamadas ao mesmo tempo" + (naoMudou ? ", e " + naoGravou : "") + ")"
                : naoMudou ? "DIFERENTE (" + naoGravou + ")"
                : (completo ? "IGUAL (" : "IGUAL NA PARTE COMPARADA (") + rs.size() + " casos" + (aceitos > 0 ? ", " + aceitos + " diferen\u00e7as aceitas" : "") + fora + ")";

        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(titulo).append("\n\n");
        // O agente que nao sabe disso apaga a pasta antes do commit, como se fosse arquivo de trabalho.
        sb.append("Este relat\u00f3rio vai no commit, com a pasta relatorios/: quem revisa o pull request confere aqui o que a ferramenta comparou.\n\n");
        sb.append("**Veredito: ").append(veredito).append("**\n\n");
        sb.append("| Item | Valor |\n|---|---|\n");
        sb.append("| Alvo | ").append(alvo).append(" |\n");
        sb.append("| Rodado em | ").append(java.time.OffsetDateTime.now().withNano(0)).append(" |\n");
        sb.append("| Linha de base | ").append(linhaDeBase).append(" |\n");
        sb.append("| Casos rodados | ").append(rs.size()).append(" |\n");
        sb.append("| Casos reprovados | ").append(reprovados).append(" |\n");
        sb.append("| Diferen\u00e7as aceitas por uma pessoa | ").append(aceitos).append(" |\n");
        sb.append("| Pontos de aten\u00e7\u00e3o (n\u00e3o reprovam) | ").append(atencao).append(" |\n");
        sb.append("| Modo estrito | ").append(estrito ? "sim" : "n\u00e3o").append(" |\n");
        if (juntas != null) {
            sb.append("| Chamadas ao mesmo tempo | ").append(juntas.resumo()).append(" |\n");
        }
        if (extra.antigo() != null) {
            sb.append("| Antigo ao vivo | ").append(extra.aoVivo()).append(" casos comparados com ").append(extra.antigo()).append(" agora |\n");
            if (extra.misto() > 0) {
                sb.append("| Com outro sistema | ").append(extra.misto()).append(" casos valem campo a campo contra o antigo de agora ou contra a grava\u00e7\u00e3o |\n");
            }
        }
        if (extra.deFora() >= 0) {
            sb.append("| Fora desta confer\u00eancia | ").append(extra.deFora()).append(" casos que gravam, apagam ou dependem de outro caso |\n");
        }
        sb.append("\n");
        if (!extra.derivas().isEmpty()) {
            sb.append("## O que mudou no antigo desde a grava\u00e7\u00e3o\n\nEstes casos foram comparados com o antigo chamado agora. A diferen\u00e7a para a grava\u00e7\u00e3o "
                    + "costuma ser data do dia ou dado do ambiente de teste. Se n\u00e3o for, o antigo mudou: avise a pessoa, porque a linha de base pode precisar de nova grava\u00e7\u00e3o e aprova\u00e7\u00e3o.\n\n");
            extra.derivas().forEach(d -> sb.append("- ").append(celula(d)).append("\n"));
            sb.append("\n");
        }
        if (!extra.soOAntigo().isEmpty()) {
            sb.append("## Batem com a grava\u00e7\u00e3o e n\u00e3o com o antigo de agora\n\n").append(DOIS_BANCOS).append("\n\n");
            extra.soOAntigo().forEach(id -> sb.append("- `").append(id).append("`\n"));
            sb.append("\n");
        }
        if (!extra.dependem().isEmpty()) {
            sb.append("## N\u00e3o comparados: dependem de outra rota\n\nA resposta destes casos depende do dado que outra rota grava, e ela ainda n\u00e3o responde como na grava\u00e7\u00e3o. "
                    + "Eles ficam fora do veredito desta rodada, e a compara\u00e7\u00e3o sem --caso confere cada um.\n\n");
            extra.dependem().forEach(id -> sb.append("- `").append(id).append("`\n"));
            sb.append("\n");
        }
        if (misturou) {
            sb.append("## Chamadas ao mesmo tempo\n\nOs mesmos casos passam um de cada vez e falham juntos. A causa mais comum \u00e9 dado da chamada guardado em campo de uma classe que atende todo mundo (linha A1 da tabela de diferen\u00e7as).\n\n");
            juntas.exemplos.forEach(e -> sb.append("- ").append(celula(e)).append("\n"));
            sb.append("\n");
        }
        if (naoMudou) {
            sb.append("## Depois dos casos que gravam\n\nNo antigo, a resposta destes casos muda depois dos casos que gravam: a grava\u00e7\u00e3o tem a marca mudaDepois. "
                    + "No novo, ela continua igual \u00e0 do come\u00e7o. Confira se o novo grava mesmo o que os casos mandam, e no mesmo lugar.\n\n");
            juntas.naoMudaram.forEach(id -> sb.append("- `").append(id).append("`\n"));
            sb.append("\n");
        }

        List<Resultado> comErro = rs.stream().filter(r -> r.erro != null).collect(Collectors.toList());
        if (!comErro.isEmpty()) {
            sb.append("## Casos que n\u00e3o puderam ser comparados\n\n");
            comErro.forEach(r -> sb.append("- `").append(r.caso.id).append("`: ").append(r.erro).append("\n"));
            sb.append("\n");
        }
        if (reprovados > 0) {
            // As tabelas abaixo agrupam por causa e cortam a lista de casos. Aqui ela sai inteira.
            sb.append("Casos reprovados: ").append(rs.stream().filter(r -> r.reprova(estrito))
                    .map(r -> "`" + r.caso.id + "`").collect(Collectors.joining(", "))).append(".\n\n");
        }
        secao(sb, "Diferen\u00e7as que reprovam", rs, d -> d.reprova(estrito));
        String porTipo = atencaoPorTipo(rs, estrito, false);
        if (!porTipo.isEmpty()) {
            sb.append("## Pontos de aten\u00e7\u00e3o, por tipo\n\nN\u00e3o reprovam: o valor \u00e9 o mesmo para quem l\u00ea o JSON ou o HTTP. Com --estrito, reprovam, menos os de transporte.\n\n")
                    .append(porTipo).append("\n");
            if (rs.stream().flatMap(r -> r.difs.stream()).anyMatch(d -> d.tipo.equals(ATRAS_DO_PROXY))) {
                sb.append("O **").append(ATRAS_DO_PROXY).append("** muda mesmo: o servi\u00e7o antigo repetia o esquema do primeiro pedido depois de subir, e o novo usa o do "
                        + "pedido de cada um. Com todo o tr\u00e1fego vindo pelo proxy, os dois d\u00e3o `https`. Confira o `Location` de uma resposta de produ\u00e7\u00e3o (linha F36).\n\n");
            }
        }
        secao(sb, "Pontos de aten\u00e7\u00e3o", rs, d -> d.atencao && !estrito && d.aceite == null);
        secao(sb, "Diferen\u00e7as aceitas", rs, d -> d.aceite != null);

        linhasDeDesvio(sb, rs, regras, estrito);
        // No --sem-escrita, so contam as regras de casos que rodaram: as dos outros ficaram sem uso porque o caso ficou de fora.
        // As linhas da pagina do servidor (Antes: (pagina do servidor)) ficam, mesmo sem uso: so valem onde o antigo respondia com a pagina dele.
        List<Regra> semUso = regras.todas().stream().filter(r -> r.usos == 0).filter(r -> r.antes == null || !Regra.pagina(r.antes))
                .filter(r -> extra.deFora() < 0 || rs.stream().anyMatch(x -> globs(r.caso).matcher(x.caso.id).matches())).collect(Collectors.toList());
        if ((completo || extra.deFora() >= 0) && !semUso.isEmpty()) {
            sb.append("## Regras sem uso\n\nApague, porque uma regra solta pode esconder uma diferen\u00e7a futura.\n\n");
            semUso.forEach(r -> sb.append("- ").append(r.codigo == null ? "ru\u00eddo" : r.codigo).append(": `").append(r.caso).append("` em `").append(r.onde).append("`\n"));
            sb.append("\n");
        }
        if (relatorio.toAbsolutePath().getParent() != null) {
            Files.createDirectories(relatorio.toAbsolutePath().getParent());
        }
        Files.writeString(relatorio, sb.toString());

        // A tela mostra s\u00f3 o come\u00e7o, e diz o que ficou de fora. O relat\u00f3rio tem tudo.
        rs.stream().filter(r -> r.reprova(estrito)).limit(25).forEach(r -> {
            System.out.println("REPROVA " + r.caso.id + (r.erro != null ? ": " + r.erro : ""));
            List<Dif> doCaso = r.difs.stream().filter(d -> d.reprova(estrito)).toList();
            doCaso.stream().limit(8).forEach(d -> System.out.println("   " + d.linha()));
            if (doCaso.size() > 8) {
                System.out.println("   ... e mais " + (doCaso.size() - 8) + " neste caso, no relat\u00f3rio");
            }
        });
        if (reprovados > 25) {
            System.out.println("... e mais " + (reprovados - 25) + " casos, no relat\u00f3rio");
        }
        System.out.println();
        if (juntas != null) {
            System.out.println("Chamadas ao mesmo tempo: " + juntas.resumo() + ".");
            juntas.exemplos.forEach(e -> System.out.println("   " + e));
            if (!juntas.naoMudaram.isEmpty()) {
                System.out.println("Depois dos casos que gravam: " + juntas.naoMudaram.size() + (juntas.naoMudaram.size() == 1 ? " caso responde" : " casos respondem")
                        + " igual ao come\u00e7o, e no antigo mudava: " + String.join(", ", juntas.naoMudaram.subList(0, Math.min(5, juntas.naoMudaram.size())))
                        + (juntas.naoMudaram.size() > 5 ? " e mais " + (juntas.naoMudaram.size() - 5) : "") + ". Confira se o novo grava mesmo o que os casos mandam.");
            }
        }
        System.out.println("VEREDITO: " + veredito);
        System.out.println("Aceitas: " + aceitos + ". Aten\u00e7\u00e3o: " + atencao + ". Relat\u00f3rio: " + relatorio);
        if (aceitos > 0) {
            // Sem esta linha, o agente abre o relatorio a cada tarefa so para ver quem aceitou.
            Map<String, Long> aceites = rs.stream().flatMap(r -> r.difs.stream()).filter(d -> d.aceite != null)
                    .collect(Collectors.groupingBy(d -> d.aceite.codigo + ", por " + d.aceite.aprovadoPor, LinkedHashMap::new, Collectors.counting()));
            System.out.println("Quem aceitou, em desvios.md: " + aceites.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining("; ")) + ".");
        }
        if (atencao > 0 && !estrito) {
            System.out.println("Aten\u00e7\u00e3o n\u00e3o reprova: o valor \u00e9 o mesmo para quem l\u00ea o JSON ou o HTTP. Por tipo:");
            System.out.print(atencaoPorTipo(rs, estrito, true));
        }
        regras.semNome.forEach(c -> System.out.println("N\u00c3O VALE " + c + ": o desvio est\u00e1 sem o nome de quem aceitou."));
        return reprovados > 0 || vazio || misturou || naoMudou ? 1 : 0;
    }

    /** Uma linha por diferenca, no formato do desvios.md. So uma pessoa pode preencher o motivo e o nome. */
    static void linhasDeDesvio(StringBuilder sb, List<Resultado> rs, Regras regras, boolean estrito) {
        // A pagina do proprio servidor antigo (fora das rotas, ou o erro que ninguem tratou, F7) com o mesmo status: o novo
        // nao copia a pagina, que mostra detalhes do servidor. O motivo sai pronto, ligado a DUVIDA-05 do proposal.md.
        Set<String> comStatus = rs.stream().flatMap(r -> r.difs.stream()).filter(d -> d.onde.equals("status") && d.reprova(estrito)).map(d -> d.caso).collect(Collectors.toSet());
        Map<String, Boolean> pagina = new HashMap<>();
        rs.stream().flatMap(r -> r.difs.stream()).filter(d -> d.onde.equals("corpo") && paginaDoServidor(d.antes) && !comStatus.contains(d.caso))
                .forEach(d -> pagina.put(d.caso, d.depois == null || d.depois.isEmpty()));
        java.util.function.Predicate<Dif> daPagina = d -> pagina.containsKey(d.caso) && (d.onde.equals("corpo") || d.onde.toLowerCase(Locale.ROOT).startsWith("cabecalho:content-"));
        Map<String, List<Dif>> grupos = new LinkedHashMap<>();
        rs.forEach(r -> r.difs.stream().filter(d -> d.reprova(estrito)).forEach(d ->
                grupos.computeIfAbsent(semIndice(d.onde) + "|" + (daPagina.test(d) ? "(p\u00e1gina do servidor)" : regras.escrito(d, d.antes))
                        + "|" + regras.escrito(d, d.depois), k -> new ArrayList<>()).add(d)));
        if (grupos.isEmpty()) {
            return;
        }
        sb.append("## Se uma pessoa decidir aceitar\n\nO caminho normal \u00e9 corrigir o servi\u00e7o novo. Se quem responde pelo contrato aceitar a diferen\u00e7a, "
                + "ele copia a linha para o `desvios.md` e preenche o motivo, o nome e a data. Para aceitar o corpo inteiro de um caso, JSON ou n\u00e3o, "
                + "a linha leva Onde `corpo`, de `(qualquer)` para `(qualquer)`, com o caso pelo nome.\n\n"
                + "| C\u00f3digo | Casos | Onde | Antes | Depois | Motivo | Aceito por | Data |\n|---|---|---|---|---|---|---|---|\n");
        grupos.values().forEach(g -> {
            Dif d = g.get(0);
            boolean pag = g.stream().allMatch(daPagina);
            boolean semCorpo = pag && g.stream().allMatch(x -> pagina.get(x.caso));
            String motivo = !pag ? "PREENCHER"
                    : d.onde.equals("corpo") ? (semCorpo ? "P\u00e1gina de erro do pr\u00f3prio servidor antigo, que mostra detalhes dele. O status \u00e9 o mesmo, e o novo responde sem corpo"
                            : "P\u00e1gina do pr\u00f3prio servidor, e n\u00e3o do servi\u00e7o. O status \u00e9 o mesmo, e s\u00f3 o texto da p\u00e1gina muda") + ". Ningu\u00e9m l\u00ea esse texto (DUVIDA-05)"
                    : semCorpo ? "Sem corpo, a resposta tamb\u00e9m sai sem esse cabe\u00e7alho (DUVIDA-05)" : "Muda junto com a p\u00e1gina do servidor (DUVIDA-05)";
            String antes = pag ? "(p\u00e1gina do servidor)" : celulaExata(regras.escrito(d, d.antes));
            sb.append("| DESVIO-00 | ").append(g.stream().map(x -> x.caso).distinct().collect(Collectors.joining(", "))).append(" | `").append(semIndice(d.onde)).append("` | ")
                    .append(antes).append(" | ").append(celulaExata(regras.escrito(d, d.depois))).append(" | ").append(motivo).append(" | PREENCHER | PREENCHER |\n");
        });
        sb.append("\n");
    }

    /** Nome de campo que costuma guardar valor gerado: identificador, codigo, numero, protocolo, data e hora. */
    static final Pattern NOME_GERADO = Pattern.compile("(?i)(id|uuid|guid|nsu|protocolo|codigo|numero|timestamp)|(?:(?i)id|cod|codigo|num|numero|protocolo|data|dt|hora)[A-Z_].*"
            + "|.*(?:Id|_id|ID|Codigo|Numero|Protocolo|Data|Hora|Timestamp|Uuid)");

    /** A data como o HTTP escreve no Last-Modified e no Expires: Fri, 25 Dec 2026 15:30:00 GMT. */
    static final String RFC_1123 = "[A-Z][a-z]{2}, \\d{1,2} [A-Z][a-z]{2} \\d{4} \\d{2}:\\d{2}:\\d{2} GMT";

    /** Mes e dia da semana abreviados, em ingles e em portugues: mudam com a data, e o formato sugerido nao pode fixar. */
    static final Pattern NOME_DE_DATA = Pattern.compile("(?i)jan|feb|fev|mar|apr|abr|may|mai|jun|jul|aug|ago|sep|set|oct|out|nov|dec|dez"
            + "|mon|tue|wed|thu|fri|sat|sun|seg|ter|qua|qui|sex|sab|dom");

    /** Valor que costuma ser gerado, qualquer que seja o nome: UUID e data com hora. */
    static final Pattern VALOR_GERADO = Pattern.compile("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}.*");

    /**
     * Os lugares da resposta com cara de valor gerado, com um valor de exemplo: o cabecalho Location e os campos de
     * NOME_GERADO e VALOR_GERADO. Fica de fora o valor sem digito, como ERRO_INTERNO, e o que veio no proprio pedido,
     * como o salaId que o caso mandou: esses nao mudam sozinhos.
     */
    static Map<String, String> gerados(Resposta r, String pedido) {
        Map<String, String> l = new LinkedHashMap<>();
        r.cabecalhos.forEach((k, v) -> {
            String x = juntar(v);
            if (x != null && (k.equalsIgnoreCase("location") || !k.equalsIgnoreCase("date") && VALOR_GERADO.matcher(x).matches()) && x.matches(".*\\d.*") && !doPedido(x, pedido)) {
                l.putIfAbsent("cabecalho:" + k.toLowerCase(Locale.ROOT), x);
            }
        });
        Object j = r.json();
        if (j != null) {
            gerados("$", j, l, pedido);
        } else if (textoDoCorpo(r) != null) {
            String t = textoDoCorpo(r);
            geradosNoTexto(t, pedido).stream().findFirst().ifPresent(i -> l.putIfAbsent("corpo", pedacos(t).get(i)));
        }
        return l;
    }

    static void gerados(String onde, Object v, Map<String, String> l, String pedido) {
        if (v instanceof Map<?, ?> m) {
            m.forEach((k, x) -> {
                String o = onde + "." + k;
                String s = String.valueOf(x);
                if (x instanceof Map || x instanceof List) {
                    gerados(o, x, l, pedido);
                } else if (x != null && (NOME_GERADO.matcher(String.valueOf(k)).matches() && s.matches("[\\w.:+-]{1,64}") || VALOR_GERADO.matcher(s).matches())
                        && s.matches(".*\\d.*") && !doPedido(s, pedido)) {
                    l.putIfAbsent(semIndice(o), s);
                }
            });
        } else if (v instanceof List<?> xs) {
            for (int i = 0; i < xs.size() && i < 50; i++) {
                gerados(onde + "[" + i + "]", xs.get(i), l, pedido);
            }
        }
    }

    /** O valor aparece inteiro no pedido do caso, como esta escrito no casos.json. */
    static boolean doPedido(String valor, String pedido) {
        return !valor.isEmpty() && Pattern.compile("(?<![\\w.-])" + Pattern.quote(valor.replace("{base}", "")) + "(?![\\w.-])").matcher(pedido).find();
    }

    /** Um formato de exemplo para a regra de ruido, tirado do valor: os digitos viram \\d, o resto fica como esta. */
    static String desenho(String v) {
        if (v.matches(RFC_1123)) {
            // A data do Last-Modified e do Expires: o dia da semana, o dia do mes (5 ou 25) e o mes mudam.
            return "^" + RFC_1123 + "$";
        }
        if (v.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            return "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";
        }
        if (v.matches("[0-9a-f]{8,}") && v.matches(".*[a-f].*") || v.matches("[0-9A-F]{8,}") && v.matches(".*[A-F].*")) {
            return "^[0-9" + (v.matches(".*[a-f].*") ? "a-f" : "A-F") + "]{" + v.length() + "}$";
        }
        boolean data = v.matches("\\d{4}-\\d{2}-\\d{2}.*|\\d{2}/\\d{2}/\\d{4}.*|\\d{2}[:h]\\d{2}(\\D.*)?");
        StringBuilder sb = new StringBuilder("^");
        Matcher m = Pattern.compile("\\d+|[A-Za-z]+|.", Pattern.DOTALL).matcher(v);
        while (m.find()) {
            String t = m.group();
            sb.append(Character.isDigit(t.charAt(0)) ? (data ? "\\d{" + t.length() + "}" : "\\d+")
                    : Character.isLetter(t.charAt(0)) ? (NOME_DE_DATA.matcher(t).matches() ? "[A-Za-z]{3}" : t)
                    : "\\.[]{}()*+?^$|".indexOf(t.charAt(0)) >= 0 ? "\\" + t : t);
        }
        return sb.append("$").toString();
    }

    /** Caso e lugar de cada regra de contrato/ruido.json, sem conferir o resto: so para nao avisar o que ja tem regra. */
    static List<String[]> regrasDeRuido(Map<String, String> op) {
        List<String[]> l = new ArrayList<>();
        try {
            Path arq = lugar(op, "ruido", "contrato/ruido.json");
            if (Files.exists(arq)) {
                for (Object o : listaDe(Json.ler(Files.readString(arq)), "ruido", arq)) {
                    Map<String, Object> m = objeto(o);
                    if (texto(m, "caso") != null && texto(m, "onde") != null) {
                        l.add(new String[] {texto(m, "caso"), texto(m, "onde")});
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // regra torta: o conferir e o comparar dizem o que esta errado
        }
        return l;
    }

    /** A rota do caso, para juntar os avisos: ROTA-001 para ROTA-001-ok, GERAL para o resto. */
    static String rotaDoCaso(String id) {
        Matcher m = Pattern.compile("^(ROTA-\\d+)-").matcher(id);
        return m.find() ? m.group(1) : "GERAL";
    }

    /** Os valores guardados de outro caso que este caso usa no pedido. Eles foram gerados la, e mudam a cada gravacao. */
    static Set<String> guardados(Caso c, Executor ex) {
        Matcher m = Pattern.compile("\\$\\{([A-Za-z0-9_.-]+)}").matcher(c.caminho + " " + c.corpo + " " + c.cabecalhos);
        Set<String> vs = new LinkedHashSet<>();
        while (m.find()) {
            String v = ex.variaveis.get(m.group(1));
            if (v != null && !v.isBlank()) {
                vs.add(ex.semEndereco(v));
            }
        }
        return vs;
    }

    /**
     * O valor da resposta traz um valor guardado: igual a ele, com ele dentro (4 letras ou mais) ou, com 3 letras, com ele
     * separado do resto, como o 101 de IT-101. Mais curto que isso, dentro de outro valor, casaria com qualquer coisa.
     */
    static boolean temGuardado(String x, Set<String> vs) {
        return vs.stream().anyMatch(v -> x.equals(v) || v.length() >= 4 && x.contains(v)
                || v.length() == 3 && Pattern.compile("(?<![\\p{L}\\d])" + Pattern.quote(v) + "(?![\\p{L}\\d])").matcher(x).find());
    }

    /** Lugares da resposta com a data de hoje, ou um instante perto de agora. Comparados outro dia com a gravacao, eles mudam. */
    static Map<String, String> deHoje(Resposta r, String pedido) {
        List<String> dias = diasDeHoje();
        long agora = System.currentTimeMillis();
        Map<String, String> l = lugares(r, x -> !doPedido(x, pedido) && (dias.stream().anyMatch(x::contains)
                || x.matches("\\d{10}|\\d{13}") && Math.abs(Long.parseLong(x) * (x.length() == 10 ? 1000 : 1) - agora) < 2L * 24 * 3600 * 1000));
        String t = r.json() == null ? textoDoCorpo(r) : null;
        if (t != null && !l.containsKey("corpo")) {
            // A data com espacos, como no Last-Modified, nao cabe num pedaco so: vale o trecho inteiro.
            datasDeHoje(t).stream().map(x -> t.substring(x[0], x[1])).filter(x -> !doPedido(x, pedido)).findFirst().ifPresent(x -> l.put("corpo", x));
        }
        return l;
    }

    /** Onde o texto tem a data de hoje escrita com espacos (25 Dec 2026), com o dia da semana e a hora quando vem no jeito do HTTP. */
    static List<int[]> datasDeHoje(String t) {
        List<int[]> l = new ArrayList<>();
        Matcher m = Pattern.compile("(?:[A-Z][a-z]{2}, )?(\\d{1,2} [A-Z][a-z]{2} \\d{4})(?: \\d{2}:\\d{2}:\\d{2} GMT)?").matcher(t);
        List<String> dias = diasDeHoje();
        while (m.find()) {
            if (dias.contains(m.group(1))) {
                l.add(new int[] {m.start(), m.end()});
            }
        }
        return l;
    }

    /** Os cabecalhos e os campos da resposta cujo valor passa no teste. O cabecalho Date fica de fora: a comparacao ja nao olha para ele. */
    static Map<String, String> lugares(Resposta r, java.util.function.Predicate<String> teste) {
        Map<String, String> l = new LinkedHashMap<>();
        r.cabecalhos.forEach((k, v) -> v.stream().filter(teste).findFirst().filter(x -> !k.equalsIgnoreCase("date"))
                .ifPresent(x -> l.putIfAbsent("cabecalho:" + k.toLowerCase(Locale.ROOT), x)));
        Object j = r.json();
        if (j != null) {
            folhas("$", j, (onde, valor) -> {
                if (teste.test(valor)) {
                    l.putIfAbsent(semIndice(onde), valor);
                }
            });
        } else {
            // Corpo que nao e JSON (XML, texto, CSV): o lugar e o corpo, e o exemplo, o primeiro pedaco que passou no teste.
            String t = textoDoCorpo(r);
            if (t != null) {
                pedacos(t).stream().filter(teste).findFirst().ifPresent(x -> l.putIfAbsent("corpo", x));
            }
        }
        return l;
    }

    static void folhas(String onde, Object v, java.util.function.BiConsumer<String, String> f) {
        if (v instanceof Map<?, ?> m) {
            m.forEach((k, x) -> folhas(onde + "." + k, x, f));
        } else if (v instanceof List<?> xs) {
            for (int i = 0; i < xs.size() && i < 50; i++) {
                folhas(onde + "[" + i + "]", xs.get(i), f);
            }
        } else if (v != null) {
            f.accept(onde, String.valueOf(v));
        }
    }

    /** Pagina que o proprio Liberty escreve: a de erro em texto, a da excecao sem tratador, a que cita uma mensagem dele, ou HTML com o nome do servidor. */
    static boolean paginaDoServidor(String corpo) {
        String s = daPagina(corpo);
        // "Error 409: texto" sem codigo do servidor nem excecao e o texto que o proprio servico passou ao sendError: alguem pode ler.
        return s != null && (s.matches("(?s)\\s*Error \\d{3}: *(\\w+(\\.\\w+)+(Exception|Error)\\b.*|AuthorizationFailed\\b.*|)") || s.matches("(?s).*\\b(SRVE|CWWK)\\d{4}[A-Z]\\b.*") || paginaDeExcecao(corpo)
                || HTML.matcher(s).matches() && (s.contains("WebSphere") || s.contains("Liberty")));
    }

    static final Pattern HTML = Pattern.compile("(?is)\\s*<(!doctype html|html)\\b.*");

    /**
     * A pagina do Liberty para a excecao que ninguem tratou (F7), com a pilha dentro de um div. A pilha muda sozinha: o Java troca a
     * classe que chama o metodo depois de umas 15 chamadas (NativeMethodAccessorImpl, depois GeneratedMethodAccessor43), e o numero
     * depende da subida. Por isso o texto de duas paginas dessas nao e comparado: vale o status e os cabecalhos.
     */
    static boolean paginaDeExcecao(String corpo) {
        String s = daPagina(corpo);
        return s != null && HTML.matcher(s).matches() && s.contains("<div id=\"stack\">") && (s.contains("[internal classes]") || s.contains("com.ibm.ws"));
    }

    /** O texto da pagina. A do Liberty em portugues vem em ISO-8859-1, e a gravacao guarda o que nao e UTF-8 em base64. */
    static String daPagina(String s) {
        if (s == null || !s.startsWith("base64:")) {
            return s;
        }
        try {
            return new String(Base64.getDecoder().decode(s.substring(7)), StandardCharsets.ISO_8859_1);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String celulaExata(String v) {
        boolean simples = v.startsWith("(") && v.endsWith(")");
        if (!simples && (v.length() > 200 || v.contains("\n") || v.contains("\r") || v.contains("`"))) {
            return "(qualquer)";
        }
        return simples ? v : "`" + v.replace("|", "\\|") + "`";
    }

    /** Os pontos de atencao contados por tipo, com um exemplo de cada: "400 ordem dos campos", e nao so o total. */
    static String atencaoPorTipo(List<Resultado> rs, boolean estrito, boolean tela) {
        Map<String, List<Dif>> tipos = new LinkedHashMap<>();
        rs.forEach(r -> r.difs.stream().filter(d -> d.atencao && !estrito && d.aceite == null).forEach(d -> tipos.computeIfAbsent(d.tipo, k -> new ArrayList<>()).add(d)));
        StringBuilder sb = new StringBuilder(tela || tipos.isEmpty() ? "" : "| Tipo | Quantos | Casos | Exemplo |\n|---|---|---|---|\n");
        tipos.entrySet().stream().sorted(Comparator.comparingInt((Map.Entry<String, List<Dif>> e) -> -e.getValue().size())).forEach(e -> {
            Dif d = e.getValue().get(0);
            long casos = e.getValue().stream().map(x -> x.caso).distinct().count();
            String ex = d.caso + ", " + semIndice(d.onde) + ": " + (d.antes == null ? "(ausente)" : d.antes.length() > 40 ? d.antes.substring(0, 40) + "..." : d.antes)
                    + " -> " + (d.depois == null ? "(ausente)" : d.depois.length() > 40 ? d.depois.substring(0, 40) + "..." : d.depois);
            sb.append(tela ? "   " + e.getValue().size() + " " + e.getKey() + ", em " + casos + (casos == 1 ? " caso" : " casos") + ". Exemplo: " + ex.replace("\n", " ") + "\n"
                    : "| " + e.getKey() + " | " + e.getValue().size() + " | " + casos + " | `" + celula(ex) + "` |\n");
        });
        return sb.toString();
    }

    static void secao(StringBuilder sb, String titulo, List<Resultado> rs, java.util.function.Predicate<Dif> quais) {
        Map<String, List<Dif>> grupos = new LinkedHashMap<>();
        rs.forEach(r -> r.difs.stream().filter(quais).forEach(d ->
                grupos.computeIfAbsent(d.tipo + "|" + semIndice(d.onde), k -> new ArrayList<>()).add(d)));
        if (grupos.isEmpty()) {
            return;
        }
        sb.append("## ").append(titulo).append("\n\n| O que mudou | Onde | Antigo | Novo | Casos |\n|---|---|---|---|---|\n");
        grupos.values().stream().sorted(Comparator.comparingInt((List<Dif> g) -> -g.size())).forEach(g -> {
            Dif d = g.get(0);
            Set<String> ids = g.stream().map(x -> x.caso).collect(Collectors.toCollection(LinkedHashSet::new));
            String lista = ids.stream().limit(5).collect(Collectors.joining(", ")) + (ids.size() > 5 ? " e mais " + (ids.size() - 5) : "");
            sb.append("| ").append(d.tipo).append(d.aceite != null ? " (aceito por " + celula(d.aceite.aprovadoPor) + ": " + celula(d.aceite.motivo) + ")" : "")
                    .append(" | `").append(celula(semIndice(d.onde))).append("` | ").append(valor(d.antes))
                    .append(" | ").append(valor(d.depois)).append(" | ").append(ids.size()).append(": ").append(celula(lista)).append(" |\n");
        });
        sb.append("\n");
    }

    static String valor(String v) {
        if (v == null) {
            return "(ausente)";
        }
        String s = v.length() > 160 ? v.substring(0, 160) + "..." : v;
        return s.isEmpty() ? "(vazio)" : "`" + celula(s) + "`";
    }

    static String celula(String s) {
        return s == null ? "" : s.replace("|", "\\|").replace("`", "'").replace("\r", " ").replace("\n", " ");
    }

    // ------------------------------------------------------------- comparacao

    static class Dif {
        final String caso;
        final String onde;
        final String tipo;
        final String antes;
        final String depois;
        final boolean atencao;
        Regra aceite;
        /** O corpo antigo do caso era uma pagina do proprio servidor. Vale para o Antes (p\u00e1gina do servidor) do desvios.md. */
        boolean paginaAntes;
        /** O corpo que nao e JSON, em texto pelo charset do Content-Type, para as regras "texto:". */
        String textoAntes;
        String textoDepois;

        Dif(String caso, String onde, String tipo, String antes, String depois, boolean atencao) {
            this.caso = caso;
            this.onde = onde;
            this.tipo = tipo;
            this.antes = antes;
            this.depois = depois;
            this.atencao = atencao;
        }

        boolean reprova(boolean estrito) {
            return aceite == null && (!atencao || estrito && !tipo.startsWith("transporte"));
        }

        String linha() {
            return tipo + " em " + onde + ": " + curto(antes) + " -> " + curto(depois);
        }

        static String curto(String v) {
            return v == null ? "(ausente)" : v.isEmpty() ? "(vazio)" : v.length() > 90 ? v.substring(0, 90) + "..." : v;
        }
    }

    static final String ATRAS_DO_PROXY = "endere\u00e7o atr\u00e1s do proxy";

    /**
     * Linha F36: no Liberty, o endereco que o JAX-RS monta repete o esquema do primeiro pedido depois que o servico sobe. Na gravacao, esse
     * pedido veio sem proxy, e o Location saiu com http mesmo com X-Forwarded-Proto: https. Em producao, todo pedido vem pelo proxy, e ele
     * sai com https, como o do servico novo. A diferenca vira ponto de atencao, para uma pessoa conferir em producao.
     */
    static List<Dif> diferencas(Caso c, Resposta a, Resposta b) {
        List<Dif> ds = diferencas(c.id, a, b);
        boolean peloProxy = c.cabecalhos.entrySet().stream()
                .anyMatch(e -> e.getKey().equalsIgnoreCase("X-Forwarded-Proto") && "https".equals(e.getValue()));
        return !peloProxy ? ds : ds.stream().flatMap(d -> semOEsquema(d).stream()).collect(Collectors.toList());
    }

    /** O esquema vira ponto de atencao. O resto do endereco, como o codigo gerado no fim, continua comparado e sujeito as regras de ruido. */
    static List<Dif> semOEsquema(Dif d) {
        String comProxy = "https://{autoridade}";
        if (d.textoAntes != null || d.antes == null || d.depois == null || !d.antes.contains("{base}") || !d.depois.contains(comProxy)) {
            return List.of(d);
        }
        Dif esquema = new Dif(d.caso, d.onde, ATRAS_DO_PROXY, d.antes, d.depois, true);
        String resto = d.depois.replace(comProxy, "{base}");
        return resto.equals(d.antes) ? List.of(esquema) : List.of(esquema, new Dif(d.caso, d.onde, d.tipo, d.antes, resto, d.atencao));
    }

    static List<Dif> diferencas(String caso, Resposta a, Resposta b) {
        return diferencas(caso, a, b, TRANSPORTE);
    }

    static List<Dif> diferencas(String caso, Resposta a, Resposta b, Set<String> deTransporte) {
        List<Dif> ds = new ArrayList<>();
        if (a.status != b.status) {
            ds.add(new Dif(caso, "status", "status", "" + a.status, "" + b.status, false));
        }
        compararCabecalhos(caso, a.cabecalhos, b.cabecalhos, deTransporte, ds);
        compararCorpo(caso, a, b, ds);
        if (!ds.isEmpty() && paginaDoServidor(a.texto())) {
            ds.forEach(d -> d.paginaAntes = true);
        }
        return ds;
    }

    static void compararCabecalhos(String caso, Map<String, List<String>> a, Map<String, List<String>> b,
                                   Set<String> deTransporte, List<Dif> ds) {
        Set<String> nomes = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        nomes.addAll(a.keySet());
        nomes.addAll(b.keySet());
        for (String n : nomes) {
            String va = juntar(a.get(n));
            String vb = juntar(b.get(n));
            if (Objects.equals(va, vb)) {
                continue;
            }
            // Em minusculas, como o HttpClient entrega: o espiao recebe X-request-id, e a regra fala de cabecalho:x-request-id.
            String onde = "cabecalho:" + n.toLowerCase(Locale.ROOT);
            boolean transporte = deTransporte.contains(n.toLowerCase(Locale.ROOT));
            if (transporte) {
                if (va == null || vb == null) {
                    ds.add(new Dif(caso, onde, "transporte", va, vb, true));
                }
            } else if (va == null) {
                ds.add(new Dif(caso, onde, "cabe\u00e7alho a mais", null, vb, false));
            } else if (vb == null) {
                ds.add(new Dif(caso, onde, "cabe\u00e7alho a menos", va, null, false));
            } else if (n.equalsIgnoreCase("content-type") && tipoNormal(va).equals(tipoNormal(vb))) {
                ds.add(new Dif(caso, onde, "escrita do cabe\u00e7alho", va, vb, true));
            } else if (n.equalsIgnoreCase("allow") && listaNormal(va).equals(listaNormal(vb))) {
                ds.add(new Dif(caso, onde, "ordem da lista", va, vb, true));
            } else {
                ds.add(new Dif(caso, onde, "valor do cabe\u00e7alho", va, vb, false));
            }
        }
    }

    static String juntar(List<String> v) {
        return v == null ? null : String.join(", ", v);
    }

    static String tipoNormal(String v) {
        return v.toLowerCase(Locale.ROOT).replace(" ", "").replace("\"", "");
    }

    static Set<String> listaNormal(String v) {
        return Stream.of(v.split(",")).map(String::trim).collect(Collectors.toCollection(TreeSet::new));
    }

    static void compararCorpo(String caso, Resposta a, Resposta b, List<Dif> ds) {
        if (Arrays.equals(a.corpo, b.corpo) || paginaDeExcecao(a.texto()) && paginaDeExcecao(b.texto())) {
            return;
        }
        Object ja = a.json();
        Object jb = b.json();
        if (ja != null && jb != null) {
            int antes = ds.size();
            compararJson(caso, "$", ja, jb, ds);
            if (ds.size() == antes) {
                ds.add(new Dif(caso, "corpo", "espa\u00e7os ou escapes do JSON", a.texto(), b.texto(), true));
            }
            return;
        }
        Dif d = new Dif(caso, "corpo", "corpo", a.texto(), b.texto(), false);
        d.textoAntes = textoDoCorpo(a);
        d.textoDepois = textoDoCorpo(b);
        ds.add(d);
    }

    /** O corpo como texto, pelo charset do Content-Type, ou ISO-8859-1 para texto, XML e CSV sem charset que nao sao UTF-8. Binario fica null. */
    static String textoDoCorpo(Resposta r) {
        String t = utf8(r.corpo);
        if (t != null) {
            return t;
        }
        String tipo = String.valueOf(juntar(r.cabecalhos.get("content-type"))).toLowerCase(Locale.ROOT);
        Matcher m = Pattern.compile("charset=\"?([a-z0-9._-]+)").matcher(tipo);
        if (m.find()) {
            try {
                return new String(r.corpo, java.nio.charset.Charset.forName(m.group(1)));
            } catch (RuntimeException e) {
                return null;
            }
        }
        return tipo.matches("text/.*|.*[/+]xml.*|.*csv.*") ? new String(r.corpo, StandardCharsets.ISO_8859_1) : null;
    }

    /** Os pedacos de um texto que nao e JSON, separados por espaco, sinal de XML e separador de CSV. */
    static List<String> pedacos(String t) {
        return posicoes(t).stream().map(x -> t.substring(x[0], x[1])).toList();
    }

    /** Onde comeca e acaba cada pedaco. O Espec corta igual, para achar o pedaco gravado pela posicao. */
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

    /** O numero de cada pedaco do primeiro corpo que mudou no segundo, quando os dois tem o mesmo numero de pedacos. */
    static List<Integer> mudaram(Resposta r1, Resposta r2) {
        String t1 = textoDoCorpo(r1);
        String t2 = textoDoCorpo(r2);
        if (t1 == null || t2 == null || r1.json() != null) {
            return List.of();
        }
        List<String> p1 = pedacos(t1);
        List<String> p2 = pedacos(t2);
        List<Integer> l = new ArrayList<>();
        for (int i = 0; p1.size() == p2.size() && i < p1.size(); i++) {
            if (!p1.get(i).equals(p2.get(i))) {
                l.add(i);
            }
        }
        return l;
    }

    /** No corpo que nao e JSON, o numero de cada pedaco com cara de gerado: UUID, data com hora e o conteudo de elemento como <id>. */
    static List<Integer> geradosNoTexto(String t, String pedido) {
        List<int[]> ps = posicoes(t);
        Set<Integer> l = new TreeSet<>();
        for (int i = 0; i < ps.size(); i++) {
            String x = t.substring(ps.get(i)[0], ps.get(i)[1]);
            if (VALOR_GERADO.matcher(x).matches() && !doPedido(x, pedido)) {
                l.add(i);
            }
        }
        Matcher m = Pattern.compile("<(?:[\\w.-]+:)?([A-Za-z_][\\w.-]*)(?:\\s[^<>]*)?>([\\w.:+-]{1,64})</").matcher(t);
        while (m.find()) {
            if (NOME_GERADO.matcher(m.group(1)).matches() && m.group(2).matches(".*\\d.*") && !doPedido(m.group(2), pedido)) {
                for (int i = 0; i < ps.size(); i++) {
                    if (ps.get(i)[0] == m.start(2) && ps.get(i)[1] == m.end(2)) {
                        l.add(i);
                    }
                }
            }
        }
        return new ArrayList<>(l);
    }

    /**
     * No corpo que nao e JSON, o numero dos pedacos que mudam sozinhos: os que mudaram entre as duas chamadas iguais, os que tem
     * a data de hoje, os que trazem um valor guardado de outro caso e, no caso que nao repete, UUID e data com hora.
     */
    static Set<Integer> comProva(Resposta r1, Resposta r2, boolean unica, String pedido, Set<String> guardados) {
        String t1 = textoDoCorpo(r1);
        if (t1 == null || t1.isEmpty() || r1.json() != null) {
            return new TreeSet<>();
        }
        Set<Integer> l = new TreeSet<>(r2 == null ? List.of() : mudaram(r1, r2));
        List<String> dias = diasDeHoje();
        List<String> ps = pedacos(t1);
        for (int i = 0; i < ps.size(); i++) {
            String x = ps.get(i);
            if (!doPedido(x, pedido) && x.matches(".*\\d.*") && dias.stream().anyMatch(x::contains)) {
                l.add(i);
            }
        }
        List<int[]> pos = posicoes(t1);
        for (int[] d : datasDeHoje(t1)) {
            if (doPedido(t1.substring(d[0], d[1]), pedido)) {
                continue;
            }
            for (int i = 0; i < pos.size(); i++) {
                if (pos.get(i)[0] < d[1] && pos.get(i)[1] > d[0]) {
                    l.add(i);
                }
            }
        }
        if (unica) {
            l.addAll(geradosNoTexto(t1, pedido));
        }
        // O valor que veio de outro caso, como o codigo que o POST gerou: no JSON ele ja vale como gerado.
        for (int i = 0; i < ps.size() && !guardados.isEmpty(); i++) {
            if (temGuardado(ps.get(i), guardados)) {
                l.add(i);
            }
        }
        return l;
    }

    /** Os pedacos com prova, como ficam na gravacao: a prova da regra "texto:" no conferir. */
    static List<Object> trechos(Resposta r1, Set<Integer> l) {
        String t1 = textoDoCorpo(r1);
        if (l.isEmpty() || t1 == null) {
            return List.of();
        }
        List<String> ps = pedacos(t1);
        // O numero do pedaco vai junto: a prova e aquele lugar do corpo, e nao o mesmo valor em outro lugar.
        return l.stream().limit(200).map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("pedaco", new Json.Num(String.valueOf(i)));
            m.put("valor", ps.get(i));
            return (Object) m;
        }).collect(Collectors.toList());
    }

    static final Pattern HORA_E_MINUTO = Pattern.compile("(?<![\\d:.,+-])([01]\\d|2[0-3])[:h]([0-5]\\d)(?!\\d)");

    /** Um valor da resposta com a hora da chamada: o lugar, como a regra de ruido escreve, e o numero do pedaco no corpo que nao e JSON (-1 nos outros). */
    record Hora(String lugar, String valor, int pedaco) { }

    static List<Hora> horasDaChamada(Resposta r, String pedido) {
        java.util.function.Predicate<String> hora = x -> !doPedido(x, pedido) && temHoraDaChamada(x, r);
        List<Hora> l = new ArrayList<>();
        String t = r.json() == null ? textoDoCorpo(r) : null;
        lugares(r, hora).forEach((onde, x) -> {
            if (t == null || !onde.equals("corpo")) {
                l.add(new Hora(onde, x, -1));
            }
        });
        List<int[]> ps = t == null || paginaDeExcecao(r.texto()) ? List.of() : posicoes(t);
        for (int i = 0; i < ps.size(); i++) {
            String x = t.substring(ps.get(i)[0], ps.get(i)[1]);
            if (hora.test(x)) {
                l.add(new Hora(regraDeTexto(t, ps.get(i)[0], x), x, i));
            }
        }
        return l;
    }

    /**
     * Duas chamadas seguidas caem no mesmo minuto, e a hora sem segundo sai igual nas duas: a regra de ruido ficaria sem prova. Por isso, na
     * primeira vez que um lugar da rota traz a hora da chamada, o gravar espera o minuto virar e chama de novo. Se o valor muda, e o relogio;
     * se fica, e um horario de negocio que caiu naquele minuto, e nao ganha regra. O que se descobre vale para os outros casos da rota.
     */
    static Resposta verAHora(Executor ex, Caso c, String pedido, Resposta r1, Resposta r2, Map<String, Boolean> relogio) throws Exception {
        String rota = rotaDoCaso(c.id) + "|";
        List<Hora> novas = horasDaChamada(r1, pedido).stream().filter(h -> !relogio.containsKey(rota + h.lugar())).toList();
        if (novas.isEmpty()) {
            return r2;
        }
        Resposta outra = r2;
        if (!mudou(novas, r2, pedido)) {
            long agora = System.currentTimeMillis();
            long espera = Long.getLong("kraken.virada", 61_000 - agora % 60_000);
            System.out.println("ESPERA  " + c.id + ": a resposta traz " + novas.get(0).valor() + ", a hora desta chamada. Chamo de novo em " + espera / 1000 + " s, no outro minuto, para ver se ela muda.");
            Thread.sleep(espera);
            outra = ex.executar(c, "repete");
        }
        for (Hora h : novas) {
            relogio.put(rota + h.lugar(), mudou(List.of(h), outra, pedido));
        }
        return outra;
    }

    /** Todos os lugares trazem a hora na outra resposta, e com outro valor. */
    static boolean mudou(List<Hora> horas, Resposta outra, String pedido) {
        List<Hora> la = horasDaChamada(outra, pedido);
        return horas.stream().allMatch(h -> la.stream().anyMatch(x -> x.lugar().equals(h.lugar()) && !x.valor().equals(h.valor())));
    }

    /**
     * O texto traz a hora em que a chamada foi feita, como 14:32. O relogio e o do servico, no cabecalho Date, ou o desta maquina, com um
     * minuto de folga, em Brasilia, no fuso daqui ou em UTC. O Java 8 antigo ainda soma o horario de verao, e por isso vale tambem uma hora a mais.
     */
    static boolean temHoraDaChamada(String x, Resposta r) {
        List<java.time.Instant> agora = new ArrayList<>(List.of(java.time.Instant.now()));
        String date = juntar(r.cabecalhos.get("date"));
        if (date != null) {
            try {
                agora.add(java.time.ZonedDateTime.parse(date, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
            } catch (java.time.DateTimeException e) {
                // Sem data legivel, vale o relogio daqui.
            }
        }
        Matcher m = HORA_E_MINUTO.matcher(x);
        while (m.find()) {
            String hora = m.group(1) + ":" + m.group(2);
            for (java.time.Instant i : agora) {
                for (java.time.ZoneId z : List.of(java.time.ZoneId.systemDefault(), java.time.ZoneId.of("America/Sao_Paulo"), java.time.ZoneOffset.ofHours(-2), java.time.ZoneOffset.UTC)) {
                    for (int minuto = -1; minuto <= 1; minuto++) {
                        if (i.plusSeconds(60L * minuto).atZone(z).toLocalTime().toString().startsWith(hora)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** A data de hoje como os servidores escrevem: 2026-12-25, 25/12/2026 e, no Last-Modified e no Expires, 25 Dec 2026. */
    static List<String> diasDeHoje() {
        java.time.LocalDate hoje = java.time.LocalDate.now();
        return List.of(hoje.toString(), hoje.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")),
                hoje.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH)),
                hoje.format(java.time.format.DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH)));
    }

    /**
     * A regra "texto:" para um pedaco do corpo: o que vem antes dele na linha (desde a ultima tag), o que fecha depois dele
     * (a tag ou o separador) e o desenho do pedaco no grupo. E sugestao: a pessoa ajusta, e o conferir confere.
     */
    static String regraDeTexto(String t, String pedaco, Set<Integer> provados) {
        // O pedaco inteiro, e nao o mesmo texto dentro de outro pedaco (o 12 de um contador dentro de 2026-12-25). Com o mesmo
        // valor em dois lugares, vale o que tem prova: o outro nao mudou, e la a regra esconderia um valor de negocio.
        int i = -1;
        if (t != null) {
            List<int[]> ps = posicoes(t);
            for (int k = 0; k < ps.size(); k++) {
                if (t.substring(ps.get(k)[0], ps.get(k)[1]).equals(pedaco) && (i < 0 || provados.contains(k))) {
                    i = ps.get(k)[0];
                    if (provados.contains(k)) {
                        break;
                    }
                }
            }
            i = i < 0 ? t.indexOf(pedaco) : i;
        }
        return regraDeTexto(t, i, pedaco);
    }

    /** A regra para o pedaco que comeca na posicao i do texto. */
    static String regraDeTexto(String t, int i, String pedaco) {
        String d = desenho(pedaco);
        String grupo = "(" + d.substring(1, d.length() - 1) + ")";
        if (t == null || i < 0) {
            return "texto:" + grupo;
        }
        String antes = t.substring(Math.max(0, i - 24), i);
        antes = antes.substring(Math.max(antes.lastIndexOf('<'), Math.max(antes.lastIndexOf('\n') + 1, 0)));
        String depois = t.substring(i + pedaco.length(), Math.min(t.length(), i + pedaco.length() + 24));
        depois = depois.startsWith("<") && depois.contains(">") ? depois.substring(0, depois.indexOf('>') + 1)
                : !depois.isEmpty() && ",;|\"'\r\n\t ".indexOf(depois.charAt(0)) >= 0 ? depois.substring(0, 1) : "";
        return "texto:" + escapar(antes) + grupo + escapar(depois);
    }

    static String escapar(String s) {
        return s.replaceAll("[\\\\.\\[\\]{}()*+?^$|]", "\\\\$0").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }

    static void compararJson(String caso, String onde, Object a, Object b, List<Dif> ds) {
        if (a instanceof Map && b instanceof Map) {
            Map<String, Object> ma = objeto(a);
            Map<String, Object> mb = objeto(b);
            for (String k : ma.keySet()) {
                if (!mb.containsKey(k)) {
                    ds.add(new Dif(caso, onde + "." + k, "campo a menos", Json.compacto(ma.get(k)), null, false));
                } else {
                    compararJson(caso, onde + "." + k, ma.get(k), mb.get(k), ds);
                }
            }
            for (String k : mb.keySet()) {
                if (!ma.containsKey(k)) {
                    ds.add(new Dif(caso, onde + "." + k, "campo a mais", null, Json.compacto(mb.get(k)), false));
                }
            }
            List<String> oa = ma.keySet().stream().filter(mb::containsKey).collect(Collectors.toList());
            List<String> ob = mb.keySet().stream().filter(ma::containsKey).collect(Collectors.toList());
            if (!oa.equals(ob)) {
                ds.add(new Dif(caso, onde, "ordem dos campos", String.join(", ", oa), String.join(", ", ob), true));
            }
        } else if (a instanceof List && b instanceof List) {
            List<?> la = (List<?>) a;
            List<?> lb = (List<?>) b;
            if (la.size() != lb.size()) {
                ds.add(new Dif(caso, onde, "tamanho da lista", "" + la.size(), "" + lb.size(), false));
            }
            for (int i = 0; i < Math.min(la.size(), lb.size()); i++) {
                compararJson(caso, onde + "[" + i + "]", la.get(i), lb.get(i), ds);
            }
        } else if (!a.equals(b)) {
            String va = Json.compacto(a);
            String vb = Json.compacto(b);
            String tipo = "valor";
            if (a instanceof Json.Num && b instanceof Json.Num) {
                tipo = ((Json.Num) a).valor().compareTo(((Json.Num) b).valor()) == 0 ? "escrita do n\u00famero" : "valor";
            } else if (a.getClass() != b.getClass()) {
                tipo = "tipo do campo";
            }
            ds.add(new Dif(caso, onde, tipo, va, vb, false));
        }
    }

    // ------------------------------------------------------------------ regras

    static class Regra {
        String codigo;
        String caso;
        String onde;
        String formato;
        String motivo;
        String aprovadoPor;
        String antes;
        String depois;
        int usos;
        /** Desvio com Onde corpo, de (qualquer) para (qualquer): vale para o corpo que nao e JSON e para o JSON, em $ e abaixo. */
        boolean corpoInteiro;

        boolean casa(Dif d) {
            return globs(caso).matcher(d.caso).matches() && (corpoInteiro ? doCorpo(d.onde) : mesmoLugar(onde, d.onde));
        }

        static boolean doCorpo(String lugar) {
            return lugar.equals("corpo") || lugar.equals("$") || lugar.startsWith("$.") || lugar.startsWith("$[");
        }

        /** Na regra de saida, o * vale no caminho da chamada, como saida:GET /agenda/* > cabecalho:x-request-id. */
        static boolean mesmoLugar(String regra, String lugar) {
            if (regra.startsWith("texto:")) {
                // A regra de texto vale para o corpo que nao e JSON: troca so o grupo dela, dos dois lados.
                return lugar.equals("corpo");
            }
            if (regra.startsWith("saida:") && regra.contains("*") && regra.contains(" > ") && lugar.contains(" > ")) {
                String[] r = regra.split(" > ", 2);
                String[] l = lugar.split(" > ", 2);
                return Pattern.compile(Stream.of(r[0].split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"))).matcher(l[0]).matches()
                        && semIndice(r[1]).equalsIgnoreCase(semIndice(l[1]));
            }
            return semIndice(regra).equalsIgnoreCase(semIndice(lugar));
        }

        /** O aceite vale para os valores escritos na linha, e nao para qualquer mudanca no mesmo lugar. */
        boolean aceita(Dif d) {
            return casa(d) && (pagina(antes) ? d.paginaAntes : bate(antes, d, d.antes)) && !pagina(depois) && bate(depois, d, d.depois);
        }

        /** Antes (p\u00e1gina do servidor): vale so para o caso cujo corpo antigo era uma pagina do proprio servidor. */
        static boolean pagina(String escrito) {
            return escrito.equals("(p\u00e1gina do servidor)") || escrito.equals("(pagina do servidor)");
        }

        static boolean bate(String escrito, Dif d, String valor) {
            return escrito.equals("(qualquer)") || escrito.equals(escrito(d, valor));
        }

        static String escrito(Dif d, String v) {
            return v == null ? "(ausente)" : v.isEmpty() || v.equals("\"\"") ? "(vazio)" : d.tipo.equals("tipo do campo") ? v : semAspas(v);
        }
    }

    static class Regras {
        final List<Regra> ruido = new ArrayList<>();
        final List<Regra> aceites = new ArrayList<>();
        final List<String> semNome = new ArrayList<>();

        List<Regra> todas() {
            List<Regra> t = new ArrayList<>(ruido);
            t.addAll(aceites);
            return t;
        }

        /** O valor para a tabela de desvios. Onde ha regra de ruido, o valor muda a cada chamada e nao serve de exemplo. */
        String escrito(Dif d, String v) {
            boolean muda = v != null && !v.isEmpty() && ruido.stream().anyMatch(r -> !r.onde.startsWith("texto:") && r.casa(d));
            return muda ? "(qualquer)" : Regra.escrito(d, v);
        }

        static Regras ler(Map<String, String> op, boolean deSaida) throws IOException {
            Regras rs = new Regras();
            Path arqRuido = lugar(op, "ruido", "contrato/ruido.json");
            if (Files.exists(arqRuido)) {
                for (Object o : listaDe(Json.ler(Files.readString(arqRuido)), "ruido", arqRuido)) {
                    Regra r = deRuido(objeto(o));
                    if (r.onde.startsWith("saida:") == deSaida) {
                        rs.ruido.add(r);
                    }
                }
            }
            Path arqDesvios = lugar(op, "desvios", "desvios.md");
            if (Files.exists(arqDesvios)) {
                for (Regra r : desvios(Files.readString(arqDesvios))) {
                    if (r.onde.startsWith("saida:") != deSaida) {
                        continue;
                    }
                    if (vazio(r.aprovadoPor) || vazio(r.motivo)) {
                        rs.semNome.add(r.codigo);
                    } else {
                        rs.aceites.add(r);
                    }
                }
            }
            return rs;
        }

        static Regra deRuido(Map<String, Object> m) {
            Regra r = new Regra();
            r.caso = texto(m, "caso");
            r.onde = texto(m, "onde");
            r.formato = texto(m, "formato");
            r.motivo = texto(m, "motivo");
            if (vazio(r.caso) || vazio(r.onde) || Set.of("*", "$", "corpo", "status").contains(r.onde)) {
                throw new Uso("Regra de ru\u00eddo precisa de caso e do lugar exato em onde (um campo ou um cabe\u00e7alho): " + Json.compacto(m));
            }
            if (vazio(r.motivo)) {
                throw new Uso("Regra de ru\u00eddo sem motivo em " + r.onde);
            }
            if (vazio(r.formato)) {
                throw new Uso("Regra de ru\u00eddo sem formato em " + r.onde + ". O formato prova que o valor novo tem o mesmo desenho do antigo.");
            }
            Pattern f;
            try {
                f = Pattern.compile(r.formato, Pattern.DOTALL);
            } catch (java.util.regex.PatternSyntaxException e) {
                throw new Uso("O formato da regra de ru\u00eddo em " + r.onde + " n\u00e3o \u00e9 uma express\u00e3o regular v\u00e1lida: " + e.getDescription());
            }
            if (r.onde.startsWith("texto:")) {
                Pattern t;
                try {
                    t = Pattern.compile(r.onde.substring(6), Pattern.DOTALL);
                } catch (java.util.regex.PatternSyntaxException e) {
                    throw new Uso("A express\u00e3o da regra " + r.onde + " n\u00e3o \u00e9 v\u00e1lida: " + e.getDescription());
                }
                if (t.matcher("").groupCount() != 1) {
                    throw new Uso("A regra " + r.onde + " precisa de um grupo entre par\u00eanteses, s\u00f3 um: o peda\u00e7o que muda. Para os outros par\u00eanteses, use (?:...).");
                }
            }
            // O formato descreve o valor inteiro. Se aceita valores de desenhos diferentes, uma troca de formato (data, numero) passa escondida.
            long largos = Stream.of("x", "7", "\u2603 ?!", "").filter(v -> f.matcher(v).matches()).count();
            if (largos >= 2 || f.matcher("\u2603 ?!").matches()) {
                throw new Uso("O formato da regra de ru\u00eddo em " + r.onde + " aceita qualquer valor. Descreva o desenho do valor inteiro, "
                        + "como ^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$ para data e hora, para a compara\u00e7\u00e3o pegar uma troca de formato.");
            }
            return r;
        }

        /** Le a tabela do desvios.md: Codigo, Casos, Onde, Antes, Depois, Motivo, Aceito por, Data. */
        static List<Regra> desvios(String md) {
            List<Regra> l = new ArrayList<>();
            boolean comentario = false;
            for (String linha : md.split("\\R")) {
                if (linha.contains("<!--")) {
                    comentario = true;
                }
                if (comentario) {
                    comentario = !linha.contains("-->");
                    continue;
                }
                if (!linha.trim().matches("(?i)\\|\\s*DESVIO-.*")) {
                    continue;
                }
                List<String> cs = celulas(linha);
                if (cs.size() != 8) {
                    throw new Uso("Linha do desvios.md com " + cs.size() + " colunas em vez de 8: " + cs.get(0) + ". Barra dentro do valor precisa de \\\\ antes.");
                }
                Regra r = new Regra();
                r.codigo = cs.get(0);
                r.caso = cs.get(1).replace("`", "");
                r.onde = cs.get(2);
                r.antes = cs.get(3);
                r.depois = cs.get(4);
                r.motivo = cs.get(5);
                r.aprovadoPor = cs.get(6);
                if (vazio(r.caso) || vazio(r.onde) || r.onde.equals("*")) {
                    throw new Uso(r.codigo + " precisa de casos e do lugar exato em Onde, como $.campo, cabecalho:nome ou corpo.");
                }
                if (vazio(r.antes) || vazio(r.depois)) {
                    throw new Uso(r.codigo + " precisa de Antes e Depois. Use o valor exato, (vazio), (ausente) ou (qualquer).");
                }
                // O corpo inteiro, JSON ou nao, de (qualquer) para (qualquer): so nos casos escritos pelo nome. Com *, pegaria caso novo sem ninguem ver.
                r.corpoInteiro = r.onde.equals("corpo") && r.antes.equals("(qualquer)") && r.depois.equals("(qualquer)");
                if (r.corpoInteiro && r.caso.contains("*")) {
                    throw new Uso(r.codigo + " aceita o corpo inteiro (corpo, de (qualquer) para (qualquer)), e para isso Casos lista cada caso pelo nome, sem *. Assim o aceite n\u00e3o pega caso novo sem ningu\u00e9m ver.");
                }
                l.add(r);
            }
            return l;
        }

        static List<String> celulas(String linha) {
            String t = linha.trim();
            t = t.substring(1, t.endsWith("|") && !t.endsWith("\\|") ? t.length() - 1 : t.length());
            return Stream.of(t.split("(?<!\\\\)\\|", -1)).map(String::trim).map(c -> c.replace("\\|", "|"))
                    .map(c -> c.length() > 1 && c.startsWith("`") && c.endsWith("`") ? c.substring(1, c.length() - 1) : c).collect(Collectors.toList());
        }

        static boolean vazio(String s) {
            return s == null || s.isBlank() || s.contains("PREENCHER");
        }

        List<Dif> aplicar(List<Dif> ds) {
            List<Dif> restam = new ArrayList<>();
            for (Dif d : ds) {
                if (d.tipo.equals(ATRAS_DO_PROXY)) {
                    restam.add(d);
                    continue;
                }
                if (d.onde.equals("corpo") && d.tipo.equals("corpo") && d.textoAntes != null && d.textoDepois != null) {
                    // Corpo que nao e JSON: as regras "texto:" do caso trocam o grupo delas por {ruido} dos dois lados. Se o resto
                    // ficou igual, so o ruido mudou. Valor fora do formato reprova; o resto diferente segue como diferenca do corpo.
                    // Corpo binario nao tem texto: a regra nao vale para ele, nem para o resumo que a diferenca mostra.
                    List<Regra> ts = ruido.stream().filter(r -> r.onde.startsWith("texto:") && r.casa(d)).toList();
                    String a = d.textoAntes;
                    String b = d.textoDepois;
                    boolean fora = false;
                    for (Regra r : ts) {
                        String a2 = semRuido(r, a);
                        String b2 = semRuido(r, b);
                        if (a2 == null || b2 == null) {
                            fora = true;
                            break;
                        }
                        if (!a2.equals(a) || !b2.equals(b)) {
                            r.usos++;
                        }
                        a = a2;
                        b = b2;
                    }
                    if (fora) {
                        restam.add(new Dif(d.caso, d.onde, "formato", d.antes, d.depois, false));
                        continue;
                    }
                    if (!ts.isEmpty() && a != null && a.equals(b)) {
                        continue;
                    }
                }
                Regra ru = ruido.stream().filter(r -> !r.onde.startsWith("texto:") && r.casa(d)).findFirst().orElse(null);
                if (ru != null) {
                    ru.usos++;
                }
                if (ru != null && d.antes != null && d.depois != null && !d.tipo.equals("tipo do campo")) {
                    Pattern p = Pattern.compile(ru.formato, Pattern.DOTALL);
                    if (p.matcher(semAspas(d.antes)).matches() && p.matcher(semAspas(d.depois)).matches()) {
                        continue;
                    }
                    restam.add(new Dif(d.caso, d.onde, "formato", d.antes, d.depois, false));
                    continue;
                }
                d.aceite = aceites.stream().filter(r -> r.aceita(d)).findFirst().orElse(null);
                if (d.aceite != null) {
                    d.aceite.usos++;
                }
                restam.add(d);
            }
            return restam;
        }
    }

    /** Troca o grupo da regra "texto:" por {ruido} onde ela acha. Null quando algum valor achado nao segue o formato. */
    static String semRuido(Regra r, String texto) {
        if (texto == null) {
            return "";
        }
        Matcher m = Pattern.compile(r.onde.substring(6), Pattern.DOTALL).matcher(texto);
        Pattern f = Pattern.compile(r.formato, Pattern.DOTALL);
        StringBuilder sb = new StringBuilder();
        int fim = 0;
        while (m.find()) {
            if (m.group(1) == null || m.start(1) < fim) {
                continue;
            }
            if (!f.matcher(m.group(1)).matches()) {
                return null;
            }
            sb.append(texto, fim, m.start(1)).append("{ruido}");
            fim = m.end(1);
        }
        return sb.append(texto.substring(fim)).toString();
    }

    static String semAspas(String v) {
        if (v == null) {
            return "";
        }
        return v.length() > 1 && v.startsWith("\"") && v.endsWith("\"") ? v.substring(1, v.length() - 1) : v;
    }

    static String semIndice(String onde) {
        return onde.replaceAll("\\[\\d+]", "[*]");
    }

    /** Um ou mais padroes separados por virgula, em que * vale por qualquer texto. */
    static Pattern globs(String gs) {
        return Pattern.compile(Stream.of(gs.split(",")).map(String::trim).filter(g -> !g.isEmpty())
                .map(g -> Stream.of(g.split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"))).collect(Collectors.joining("|")));
    }

    // ------------------------------------------------------------------- casos

    static class Caso {
        String id;
        String metodo;
        String caminho;
        Map<String, Object> cabecalhos = Map.of();
        String corpo;
        boolean repetir = true;
        boolean usadoPorOutros;
        Map<String, Object> guarda = Map.of();
        Map<String, Object> original;
        /** corpoArquivo: o corpo inteiro vem deste arquivo, relativo a contrato/, byte a byte. */
        String arquivo;
        /** partes: o corpo multipart que a ferramenta monta, com valor ou arquivo em cada parte. */
        List<Map<String, Object>> partes;
        /** A pasta contrato/, de onde saem os arquivos do caso. */
        Path pasta;

        String impressao() {
            String t = Json.compacto(original);
            // O conteudo dos arquivos entra na impressao: trocar o arquivo e mudar o pedido.
            for (Map.Entry<String, String> e : resumos().entrySet()) {
                t += "\n" + e.getKey() + " " + e.getValue();
            }
            return sha256(t.getBytes(StandardCharsets.UTF_8));
        }

        /** O sha256 de cada arquivo que o caso manda. Fica na gravacao, para dizer depois qual arquivo mudou. */
        Map<String, String> resumos() {
            Map<String, String> m = new LinkedHashMap<>();
            for (String a : arquivos()) {
                Path f = pasta == null ? null : pasta.resolve(a).normalize();
                try {
                    m.put(a, f != null && Files.isRegularFile(f) ? sha256(Files.readAllBytes(f)) : "ausente");
                } catch (IOException e) {
                    m.put(a, "ilegivel");
                }
            }
            return m;
        }

        /** Por que o pedido mudou desde a gravacao: o arquivo que mudou, ou o proprio caso. */
        String porQueMudou(Map<String, Object> salvo) {
            Object gravados = salvo.get("arquivos");
            String arquivo = gravados instanceof Map<?, ?> g ? resumos().entrySet().stream().filter(e -> g.containsKey(e.getKey()) && !e.getValue().equals(g.get(e.getKey())))
                    .map(e -> "contrato/" + e.getKey()).findFirst().orElse(null) : null;
            return arquivo != null ? arquivo + " mudou depois da grava\u00e7\u00e3o, e com ele o pedido do caso" : "o caso foi editado depois de gravado";
        }

        /** O texto dos arquivos e das partes, para o aviso de dado pessoal. Arquivo grande entra so no comeco. */
        String textoDosArquivos() {
            StringBuilder sb = new StringBuilder();
            if (partes != null) {
                partes.stream().filter(x -> x.get("valor") != null).forEach(x -> sb.append(texto(x, "valor")).append(' '));
            }
            for (String a : arquivos()) {
                try {
                    byte[] b = lerComeco(pasta.resolve(a).normalize());
                    String u = utf8(b);
                    sb.append(u != null ? u : new String(b, StandardCharsets.ISO_8859_1)).append(' ');
                } catch (IOException e) {
                    // o arquivo que falta ja aparece como falha do caso
                }
            }
            return sb.toString();
        }

        /** Os arquivos do caso que a busca de dado pessoal nao le: compactados (xlsx, docx, zip, gz) ou binarios. */
        List<String> fechados() {
            List<String> l = new ArrayList<>();
            for (String a : arquivos()) {
                try {
                    byte[] b = lerComeco(pasta.resolve(a).normalize());
                    boolean zip = b.length > 3 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
                    boolean gz = b.length > 1 && (b[0] & 0xff) == 0x1f && (b[1] & 0xff) == 0x8b;
                    int nulos = 0;
                    for (int i = 0; i < Math.min(b.length, 4096); i++) {
                        nulos += b[i] == 0 ? 1 : 0;
                    }
                    if (zip || gz || nulos > 0) {
                        l.add(a);
                    }
                } catch (IOException e) {
                    // idem
                }
            }
            return l;
        }

        static byte[] lerComeco(Path f) throws IOException {
            try (InputStream in = Files.newInputStream(f)) {
                return in.readNBytes(5 * 1024 * 1024);
            }
        }

        /** Os arquivos que o caso cita, em corpoArquivo e nas partes. */
        List<String> arquivos() {
            List<String> l = new ArrayList<>();
            if (arquivo != null) {
                l.add(arquivo);
            }
            if (partes != null) {
                partes.stream().filter(x -> x.get("arquivo") != null).forEach(x -> l.add(texto(x, "arquivo")));
            }
            return l;
        }

        String textoDoPedido() {
            return caminho + corpo + cabecalhos + (arquivo == null ? "" : arquivo) + (partes == null ? "" : Json.compacto(partes));
        }

        boolean rascunho() {
            return textoDoPedido().contains("PREENCHER");
        }

        /** So entra na rodada de chamadas ao mesmo tempo o caso que pode repetir e nao depende de outro. */
        boolean solto() {
            return repetir && !usadoPorOutros && !Pattern.compile("\\$\\{(?!env:|repetir:|basico:|base64:)").matcher(textoDoPedido()).find();
        }

        /** O corpo em bytes: o texto do caso com os ${...} trocados, o arquivo byte a byte, ou o multipart montado das partes. */
        byte[] bytes(java.util.function.UnaryOperator<String> trocar) throws IOException {
            if (arquivo != null) {
                return Files.readAllBytes(dentro(arquivo));
            }
            if (partes == null) {
                return corpo == null ? null : trocar.apply(corpo).getBytes(StandardCharsets.UTF_8);
            }
            String limite = limite();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            for (Map<String, Object> x : partes) {
                boolean deArquivo = x.get("arquivo") != null || x.get("nomeDoArquivo") != null;
                StringBuilder h = new StringBuilder("--" + limite + "\r\nContent-Disposition: form-data; name=\"" + texto(x, "nome") + "\"");
                if (deArquivo) {
                    String nome = x.get("nomeDoArquivo") != null ? trocar.apply(texto(x, "nomeDoArquivo")) : Path.of(texto(x, "arquivo")).getFileName().toString();
                    if (nome.matches("(?s).*[\"\r\n].*")) {
                        throw new IOException("o nomeDoArquivo de uma parte do caso " + id + " ficou com aspas ou quebra de linha depois de trocar os valores, e isso desmonta o multipart");
                    }
                    h.append("; filename=\"").append(nome).append("\"");
                }
                h.append("\r\n");
                if (x.get("tipo") != null || deArquivo) {
                    h.append("Content-Type: ").append(x.get("tipo") != null ? texto(x, "tipo") : "application/octet-stream").append("\r\n");
                }
                o.write(h.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));
                o.write(x.get("arquivo") != null ? Files.readAllBytes(dentro(texto(x, "arquivo"))) : trocar.apply(texto(x, "valor")).getBytes(StandardCharsets.UTF_8));
                o.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            o.write(("--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return o.toByteArray();
        }

        /** O boundary do Content-Type do caso, se ele trouxer um; senao, o da ferramenta. */
        String limite() {
            Matcher m = Pattern.compile("(?i)boundary=\"?([^\";]+)").matcher(String.valueOf(cabecalhos.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase("content-type")).map(e -> String.valueOf(e.getValue())).findFirst().orElse("")));
            return m.find() ? m.group(1).trim() : LIMITE;
        }

        Path dentro(String rel) throws IOException {
            Path f = pasta.resolve(rel).normalize();
            if (!Files.isRegularFile(f)) {
                throw new IOException("falta o arquivo contrato/" + rel + " do caso " + id);
            }
            if (!f.toRealPath().startsWith(pasta.toRealPath())) {
                // Link para fora de contrato/: o pedido levaria um arquivo da maquina, que nao esta no git nem na aprovacao.
                throw new IOException("contrato/" + rel + " do caso " + id + " \u00e9 um link para fora de contrato/. Copie o arquivo para dentro");
            }
            return f;
        }
    }

    /** O boundary do multipart que a ferramenta monta. Fixo, para o pedido ser o mesmo no antigo e no novo. */
    static final String LIMITE = "kraken-limite-7d1f";

    /** Le os casos e confere se o codigo de cada um aponta para a rota certa do inventario. */
    /** ${base64:CHARSET:texto}: um token inventado, legivel no caso. O texto nao leva chave, cifrao, aspas nem barra invertida. */
    static final Pattern EM_BASE64 = Pattern.compile("\\$\\{base64:([A-Za-z0-9_.-]{1,40}):([^{}$\"\\\\\\r\\n]{0,4000})}");
    /** ${basico:USUARIO:VARIAVEL}: o usuario fica no caso, e a senha vem da variavel de ambiente, sem passar por arquivo. */
    static final Pattern BASICO = Pattern.compile("\\$\\{basico:([^:{}$\\r\\n]{1,64}):([A-Za-z0-9_.-]+)}");
    /** As duas formas de citar variavel de ambiente: ${env:NOME} e a senha de ${basico:USUARIO:NOME}. */
    static final Pattern DO_AMBIENTE = Pattern.compile("\\$\\{env:([A-Za-z0-9_.-]+)}|\\$\\{basico:[^:{}$\\r\\n]{1,64}:([A-Za-z0-9_.-]+)}");
    /** Nome de variavel ou de cabecalho com cara de credencial. */
    static final Pattern CREDENCIAL = Pattern.compile("(?i)senha|pass|token|key|chave|secret|segredo|credencia|auth|cookie|sess");

    /** As variaveis de ambiente que os casos citam, com quantos casos usam cada uma. */
    static Map<String, Integer> variaveisDosCasos(List<Caso> casos) {
        Map<String, Integer> vs = new TreeMap<>();
        for (Caso c : casos) {
            Set<String> doCaso = new TreeSet<>();
            Matcher m = DO_AMBIENTE.matcher(Json.compacto(c.original));
            while (m.find()) {
                doCaso.add(m.group(1) != null ? m.group(1) : m.group(2));
            }
            doCaso.forEach(v -> vs.merge(v, 1, Integer::sum));
        }
        return vs;
    }

    /** "A (1 caso), B (31 casos) e C (4 casos)". */
    static String comCasos(Map<String, Integer> vs) {
        List<String> l = vs.entrySet().stream().map(e -> e.getKey() + " (" + e.getValue() + (e.getValue() == 1 ? " caso)" : " casos)")).toList();
        return l.size() == 1 ? l.get(0) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    /** Todas as variaveis que faltam saem de uma vez, antes da primeira chamada: a gravacao nao para no meio, uma variavel por rodada. */
    static void exigirAmbiente(List<Caso> casos) {
        Map<String, Integer> faltam = new TreeMap<>(variaveisDosCasos(casos));
        faltam.keySet().removeIf(v -> System.getenv(v) != null);
        if (!faltam.isEmpty()) {
            throw new Uso("Falta" + (faltam.size() == 1 ? " a vari\u00e1vel" : "m as vari\u00e1veis") + " de ambiente que os casos usam: " + comCasos(faltam)
                    + ". Defina no terminal antes de rodar, sem escrever o valor em arquivo do reposit\u00f3rio. De onde vem cada uma est\u00e1 no design.md, em Ambiente da grava\u00e7\u00e3o.");
        }
    }

    /** As variaveis de ambiente que os casos usam e se cada uma esta definida neste terminal. O valor nao aparece. */
    static int ambiente(Map<String, String> op) throws IOException {
        List<Caso> casos = lerCasos(op);
        Map<String, Integer> vs = variaveisDosCasos(casos);
        if (vs.isEmpty()) {
            System.out.println("Nenhum caso usa vari\u00e1vel de ambiente.");
            return 0;
        }
        System.out.println("Vari\u00e1veis de ambiente que os casos usam:");
        vs.forEach((v, n) -> System.out.println("  " + v + " (" + n + (n == 1 ? " caso): " : " casos): ") + (System.getenv(v) != null ? "definida" : "FALTA")));
        semSegredoEmArquivo(op, casos);
        long faltam = vs.keySet().stream().filter(v -> System.getenv(v) == null).count();
        if (faltam > 0) {
            System.out.println("Falta" + (faltam == 1 ? " 1" : "m " + faltam) + ". Defina no terminal, sem escrever o valor em arquivo do reposit\u00f3rio. De onde vem cada uma est\u00e1 no design.md, em Ambiente da grava\u00e7\u00e3o.");
            return 1;
        }
        System.out.println("Todas definidas.");
        return 0;
    }

    /**
     * O valor de senha, token ou chave que os casos usam nao pode estar em arquivo do repositorio. Arquivo de openspec/, ou novo ou mudado desde a
     * gravacao, para a ferramenta. Arquivo que ja estava no git ganha aviso, porque nao foi esta mudanca que escreveu. Arquivo que o git ignora, como o .env, fica de fora.
     */
    static void semSegredoEmArquivo(Map<String, String> op, List<Caso> casos) throws IOException {
        Map<String, String> procurar = new LinkedHashMap<>();
        for (Caso c : casos) {
            Matcher m = DO_AMBIENTE.matcher(Json.compacto(c.original));
            while (m.find()) {
                String nome = m.group(1) != null ? m.group(1) : m.group(2);
                String v = System.getenv(nome);
                String citacao = m.group();
                boolean credencial = m.group(2) != null || CREDENCIAL.matcher(nome).find()
                        || c.cabecalhos.entrySet().stream().anyMatch(e -> CREDENCIAL.matcher(e.getKey()).find() && String.valueOf(e.getValue()).contains(citacao));
                if (v == null || v.strip().length() < 6 || !credencial) {
                    continue;
                }
                procurar.putIfAbsent(v, nome);
                Matcher b = BASICO.matcher(citacao);
                if (b.matches()) {
                    procurar.putIfAbsent(Base64.getEncoder().encodeToString((b.group(1) + ":" + v).getBytes(StandardCharsets.UTF_8)), nome);
                }
            }
        }
        if (procurar.isEmpty()) {
            return;
        }
        Path modulo = modulo(op);
        List<String> candidatos = new ArrayList<>();
        Set<String> mudados = null;
        String noGit = git(modulo, "ls-files", "-z", "--cached", "--others", "--exclude-standard");
        if (noGit != null) {
            candidatos.addAll(List.of(noGit.split("\0")));
            Path arqOrigem = lugar(op, "origem", "contrato/origem.json");
            String desde = Files.exists(arqOrigem) ? texto(objeto(Json.ler(Files.readString(arqOrigem))), "commit") : null;
            String dif = desde == null ? null : git(modulo, "diff", "--name-only", "-z", "--relative", desde);
            if (dif == null) {
                dif = git(modulo, "diff", "--name-only", "-z", "--relative", "HEAD");
            }
            String soltos = git(modulo, "ls-files", "-z", "--others", "--exclude-standard");
            if (dif != null && soltos != null) {
                mudados = new TreeSet<>(List.of(dif.split("\0")));
                mudados.addAll(List.of(soltos.split("\0")));
            }
        } else if (Files.isDirectory(modulo.resolve("openspec"))) {
            // Sem git nao da para saber o que fica fora do repositorio, como o .env: a busca fica em openspec/.
            try (Stream<Path> fs = Files.walk(modulo.resolve("openspec"))) {
                fs.filter(Files::isRegularFile).forEach(f -> candidatos.add(modulo.relativize(f).toString().replace('\\', '/')));
            }
        }
        Map<String, Set<String>> trava = new TreeMap<>();
        Map<String, Set<String>> aviso = new TreeMap<>();
        for (String rel : candidatos) {
            Path f = rel.isEmpty() ? null : modulo.resolve(rel);
            if (f == null || !Files.isRegularFile(f) || Files.size(f) > 4L * 1024 * 1024) {
                continue;
            }
            byte[] b = Files.readAllBytes(f);
            boolean binario = false;
            for (int i = 0; i < Math.min(b.length, 8000) && !binario; i++) {
                binario = b[i] == 0;
            }
            if (binario) {
                continue;
            }
            String t = new String(b, StandardCharsets.UTF_8);
            boolean daMudanca = mudados == null || rel.startsWith("openspec/") || mudados.contains(rel);
            procurar.forEach((v, nome) -> {
                if (t.contains(v)) {
                    (daMudanca ? trava : aviso).computeIfAbsent(nome, k -> new TreeSet<>()).add(rel);
                }
            });
        }
        aviso.forEach((nome, fs) -> System.out.println("AVISO: o valor da vari\u00e1vel " + nome + " est\u00e1 em " + emArquivos(fs)
                + ", que j\u00e1 estava no git antes desta mudan\u00e7a. Avise quem cuida do reposit\u00f3rio: o valor precisa ser trocado e sair do arquivo."));
        if (!trava.isEmpty()) {
            throw new Uso(trava.entrySet().stream().map(e -> "O valor da vari\u00e1vel " + e.getKey() + " est\u00e1 em " + emArquivos(e.getValue())).collect(Collectors.joining(". "))
                    + ". Tire o valor do arquivo e cite a vari\u00e1vel, com ${env:NOME} ou ${basico:USUARIO:NOME}: o reposit\u00f3rio n\u00e3o guarda senha, token nem chave."
                    + " Se o arquivo j\u00e1 foi para o git, avise quem cuida do reposit\u00f3rio, porque o valor precisa ser trocado.");
        }
    }

    static String emArquivos(Set<String> fs) {
        List<String> l = new ArrayList<>(fs);
        return String.join(", ", l.subList(0, Math.min(5, l.size()))) + (l.size() > 5 ? " e mais " + (l.size() - 5) : "");
    }

    static List<Caso> lerCasos(Map<String, String> op) throws IOException {
        List<Caso> casos = lerCasos(lugar(op, "casos", "contrato/casos.json"));
        Path arqInv = lugar(op, "inventario", "inventario.json");
        if (!Files.exists(arqInv)) {
            return casos;
        }
        List<Object> rotas = lista(objeto(Json.ler(Files.readString(arqInv))).get("rotas"));
        List<String> erros = new ArrayList<>();
        for (Caso c : casos) {
            Map<String, Object> rota = melhorRota(c.metodo, c.caminho, rotas);
            String certa = rota == null ? "GERAL" : texto(rota, "id");
            Matcher m = Pattern.compile("^(ROTA-\\d+|GERAL)-.+").matcher(c.id);
            if (!m.matches()) {
                erros.add(c.id + " precisa come\u00e7ar com " + certa + "-");
            } else if (!m.group(1).equals(certa) && !m.group(1).equals("GERAL")) {
                erros.add(c.id + " chama " + c.metodo + " " + c.caminho + ", que " + (rota == null ? "n\u00e3o \u00e9 rota do invent\u00e1rio (use GERAL-)" : "\u00e9 a " + certa));
            }
        }
        if (!erros.isEmpty()) {
            throw new Uso("C\u00f3digo de caso errado: " + String.join("; ", erros));
        }
        return casos;
    }

    static List<Caso> lerCasos(Path arq) throws IOException {
        if (!Files.exists(arq)) {
            throw new Uso("Arquivo de casos n\u00e3o existe: " + arq);
        }
        Object raiz = Json.ler(Files.readString(arq));
        List<Object> brutos = listaDe(raiz, "casos", arq);
        List<Caso> casos = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (Object o : brutos) {
            Map<String, Object> m = objeto(o);
            Caso c = new Caso();
            c.original = m;
            c.id = texto(m, "id");
            c.metodo = texto(m, "metodo");
            c.caminho = texto(m, "caminho");
            if (c.id == null || c.metodo == null || c.caminho == null || !c.id.matches("[A-Za-z0-9._-]+")) {
                throw new Uso("Caso precisa de id (letras, n\u00fameros, ponto, h\u00edfen), metodo e caminho: " + Json.compacto(m));
            }
            if (!ids.add(c.id)) {
                throw new Uso("Id de caso repetido: " + c.id);
            }
            // O ${repetir:...} grande demais para aqui, e nao no meio da gravacao, com parte dos casos ja gravada.
            Matcher rep = Pattern.compile("\\$\\{repetir:(\\d{1,8}):([^{}$\\r\\n]{1,16})}").matcher(Json.compacto(m));
            while (rep.find()) {
                if (Long.parseLong(rep.group(1)) * rep.group(2).length() > 32 * 1024 * 1024) {
                    throw new Uso("O caso " + c.id + " tem " + rep.group() + ", que passa de 32 MiB (33554432).");
                }
            }
            if (m.get("cabecalhos") != null) {
                c.cabecalhos = objeto(m.get("cabecalhos"));
                for (Map.Entry<String, Object> e : c.cabecalhos.entrySet()) {
                    if (e.getKey().equalsIgnoreCase("authorization") && !String.valueOf(e.getValue()).contains("${env:") && !BASICO.matcher(String.valueOf(e.getValue())).find()) {
                        throw new Uso("O caso " + c.id + " tem Authorization escrito no arquivo. Use ${env:NOME_DA_VARIAVEL} ou, no BASIC, Basic ${basico:USUARIO:VARIAVEL_DA_SENHA}.");
                    }
                }
            }
            if (m.get("corpoTexto") != null) {
                c.corpo = texto(m, "corpoTexto");
            } else if (m.get("corpo") != null) {
                c.corpo = Json.compacto(m.get("corpo"));
            }
            if (m.get("guarda") != null) {
                c.guarda = objeto(m.get("guarda"));
                c.usadoPorOutros = true;
            }
            c.repetir = !Boolean.FALSE.equals(m.get("repetir"));
            c.pasta = arq.toAbsolutePath().getParent().normalize();
            if (m.get("corpoArquivo") != null) {
                c.arquivo = dentroDoContrato(c, texto(m, "corpoArquivo"));
            }
            if (m.get("partes") != null) {
                c.partes = new ArrayList<>();
                for (Object x : lista(m.get("partes"))) {
                    Map<String, Object> pt = objeto(x);
                    if (texto(pt, "nome") == null || (pt.get("valor") == null) == (pt.get("arquivo") == null)) {
                        throw new Uso("Cada parte do caso " + c.id + " precisa de nome e de valor ou arquivo (um dos dois): " + Json.compacto(pt));
                    }
                    if (pt.get("arquivo") != null) {
                        dentroDoContrato(c, texto(pt, "arquivo"));
                    }
                    for (String k : List.of("nome", "nomeDoArquivo", "tipo")) {
                        if (pt.get(k) != null && texto(pt, k).matches("(?s).*[\"\r\n].*")) {
                            throw new Uso("O " + k + " de uma parte do caso " + c.id + " tem aspas ou quebra de linha, que desmontam o multipart: " + Json.compacto(pt.get(k)));
                        }
                    }
                    c.partes.add(pt);
                }
            }
            if ((c.arquivo != null || c.partes != null) && (m.get("corpo") != null || m.get("corpoTexto") != null || c.arquivo != null && c.partes != null)) {
                throw new Uso("O caso " + c.id + " tem mais de um corpo. Use um s\u00f3: corpo, corpoTexto, corpoArquivo ou partes.");
            }
            // O token inventado que a ferramenta nao sabe montar para aqui: se seguisse, o texto ${base64:...} iria no pedido como esta.
            String pedido = c.textoDoPedido();
            EM_BASE64.matcher(pedido).results().forEach(g -> emBase64(g.group(1), g.group(2), "O caso " + c.id + ": " + g.group()));
            if (EM_BASE64.matcher(pedido).replaceAll("").contains("${base64:")) {
                throw new Uso("O caso " + c.id + " tem um ${base64:CHARSET:texto} malformado. O texto n\u00e3o pode ter chave, cifr\u00e3o, aspas, barra invertida nem quebra de linha: "
                        + "nesses casos, escreva o base64 pronto, de um token inventado.");
            }
            casos.add(c);
        }
        return casos;
    }

    /** O arquivo do caso fica dentro de contrato/, para entrar na aprovacao e no git junto com a gravacao. */
    static String dentroDoContrato(Caso c, String rel) {
        if (rel == null || rel.isBlank() || Path.of(rel).isAbsolute() || !c.pasta.resolve(rel).normalize().startsWith(c.pasta) || rel.contains("\\")) {
            throw new Uso("O arquivo do caso " + c.id + " precisa ficar dentro de contrato/, com barra normal: " + rel + ". Exemplo: arquivos/planilha.xlsx");
        }
        return rel;
    }

    static class Resposta {
        int status;
        Map<String, List<String>> cabecalhos = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        byte[] corpo = new byte[0];

        Object json() {
            String t = utf8(corpo);
            if (t == null || t.isBlank() || "{[\"-0123456789tfn".indexOf(t.trim().charAt(0)) < 0) {
                return null;
            }
            try {
                // Com campo repetido, dois textos diferentes viram o mesmo objeto. Ai a comparacao e pelo texto.
                return Json.lerSemRepetido(t);
            } catch (RuntimeException e) {
                return null;
            }
        }

        String texto() {
            String t = utf8(corpo);
            return t != null ? t : "base64:" + Base64.getEncoder().encodeToString(corpo);
        }

        Map<String, Object> paraJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", new Json.Num("" + status));
            Map<String, Object> cs = new LinkedHashMap<>();
            cabecalhos.forEach((k, v) -> cs.put(k, new ArrayList<Object>(v)));
            m.put("cabecalhos", cs);
            String t = utf8(corpo);
            m.put(t != null ? "corpo" : "corpoBase64", t != null ? t : Base64.getEncoder().encodeToString(corpo));
            return m;
        }

        static Resposta deJson(Map<String, Object> m) {
            Resposta r = new Resposta();
            r.status = ((Json.Num) m.get("status")).valor().intValue();
            objeto(m.get("cabecalhos")).forEach((k, v) ->
                    r.cabecalhos.put(k, lista(v).stream().map(String::valueOf).collect(Collectors.toList())));
            r.corpo = m.get("corpoBase64") != null ? Base64.getDecoder().decode(Contrato.texto(m, "corpoBase64"))
                    : String.valueOf(m.get("corpo")).getBytes(StandardCharsets.UTF_8);
            return r;
        }
    }

    /** O HttpClient nao diz nada quando ninguem atende na porta: a mensagem dele vem vazia. */
    static String causa(Exception e) {
        if (e instanceof ConnectException) {
            return "ningu\u00e9m atende nesse endere\u00e7o. O servi\u00e7o est\u00e1 no ar?";
        }
        // A frase da pr\u00f3pria ferramenta sai sem o nome da classe, que n\u00e3o ajuda quem l\u00ea.
        if (e.getMessage() != null && (e instanceof Uso || e.getClass() == IOException.class)) {
            return e.getMessage();
        }
        return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
    }

    static class Executor {
        final String base;
        final List<String> espioes;
        final Duration espera;
        final Map<String, String> variaveis = new HashMap<>();
        final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();

        /** host:porta do servico, quando a porta esta escrita no --base. */
        final String autoridade;

        Executor(String base, Map<String, String> op) {
            this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
            String a = null;
            try {
                URI u = URI.create(this.base);
                a = u.getPort() > 0 ? u.getRawAuthority() : null;
            } catch (IllegalArgumentException e) {
                // endereco torto: a primeira chamada diz o que esta errado
            }
            this.autoridade = a;
            this.espioes = Stream.of(op.getOrDefault("espiao", "").split(",")).map(String::trim).filter(e -> !e.isEmpty()).toList();
            this.espera = Duration.ofSeconds(Long.parseLong(op.getOrDefault("espera", "30")));
        }

        /**
         * O endereco do servico muda entre o antigo e o novo; o que interessa e o resto do valor. Atras do proxy, o Liberty escreve
         * o Location com o esquema do X-Forwarded-Proto e o Host do pedido (https://localhost:9280/...): a porta da copia sai como {autoridade}.
         */
        String semEndereco(String x) {
            String y = x.replace(base, "{base}");
            return autoridade == null ? y : Pattern.compile("(?<![A-Za-z0-9.-])" + Pattern.quote(autoridade) + "(?![0-9])").matcher(y).replaceAll("{autoridade}");
        }

        /**
         * Para cada espiao: o endereco, o modo e o arquivo que ele grava. Repassa grava as chamadas de verdade (--destino);
         * repete responde o que foi gravado (--repetir). O aviso vai com busca, que nao troca nada no arquivo.
         */
        List<String[]> modos() throws InterruptedException {
            List<String[]> l = new ArrayList<>();
            for (String e : espioes) {
                try {
                    HttpResponse<Void> h = http.send(HttpRequest.newBuilder(URI.create(e + "/__caso/__confere?busca")).timeout(espera).build(), HttpResponse.BodyHandlers.discarding());
                    String arq = h.headers().firstValue("X-Kraken-Espiao").orElse("");
                    String modo = h.headers().firstValue("X-Kraken-Modo").orElse(arq.startsWith("saidas-novo") ? "repete" : arq.startsWith("saidas") ? "repassa" : "");
                    l.add(new String[] {e, modo, arq});
                } catch (IOException | IllegalArgumentException x) {
                    // espiao fora do ar: o primeiro caso diz
                }
            }
            return l;
        }

        /** No fim, o espiao para de gravar: chamada que chega depois, de outra rodada ou de uma pessoa, nao entra no caso que rodou por ultimo. */
        void desligar() throws InterruptedException {
            try {
                avisar("__fim", "busca");
            } catch (IOException e) {
                // espiao fora do ar
            }
        }

        /** Os espioes que responderam ao ultimo aviso, pelo nome do arquivo que cada um grava. */
        final List<String> ouviram = new ArrayList<>();

        void avisar(String caso) throws IOException, InterruptedException {
            avisar(caso, "");
        }

        /**
         * Diz aos espioes qual caso vem agora. O modo diz o que fazer com as chamadas dele: "" troca as gravadas do caso,
         * "unica" tambem marca o que tem cara de gerado, "repete" so confere o que mudou da primeira chamada, "busca" nao grava.
         */
        void avisar(String caso, String modo) throws IOException, InterruptedException {
            avisar(caso, modo, "");
        }

        void avisar(String caso, String modo, String doPedido) throws IOException, InterruptedException {
            ouviram.clear();
            for (String e : espioes) {
                HttpResponse<Void> h = http.send(HttpRequest.newBuilder(URI.create(e + "/__caso/" + caso + (modo.isEmpty() ? "" : "?" + modo))).timeout(espera)
                        .header("X-Kraken-Pedido", doPedido).build(), HttpResponse.BodyHandlers.discarding());
                ouviram.add(h.headers().firstValue("X-Kraken-Espiao").orElse(e));
            }
        }

        Resposta executar(Caso c) throws IOException, InterruptedException {
            return executar(c, "");
        }

        Resposta executar(Caso c, String modo) throws IOException, InterruptedException {
            avisar(c.id, modo, espioes.isEmpty() ? "" : resumosDoPedido(c));
            return chamar(c);
        }

        /**
         * O nome e o sha256 de cada cabecalho, cookie e parametro que o caso manda. Com eles, o espiao diz se o token que saiu para o outro
         * sistema e o mesmo que chegou, sem guardar o valor.
         */
        String resumosDoPedido(Caso c) {
            Map<String, String> l = new LinkedHashMap<>();
            try {
                c.cabecalhos.forEach((k, v) -> {
                    String x = (v instanceof List<?> vs ? vs : List.of(v)).stream().map(y -> trocar(String.valueOf(y))).collect(Collectors.joining(", "));
                    l.put(k, x);
                    if (k.equalsIgnoreCase("authorization")) {
                        l.put(k, x.substring(x.indexOf(' ') + 1));
                    } else if (k.equalsIgnoreCase("cookie")) {
                        Matcher m = Pattern.compile("([^=;\\s]+)=([^;]*)").matcher(x);
                        while (m.find()) {
                            l.putIfAbsent(m.group(1), m.group(2).strip());
                        }
                    }
                });
                Matcher m = Pattern.compile("[?&]([^=&]+)=([^&]*)").matcher(trocar(c.caminho));
                while (m.find()) {
                    l.putIfAbsent(m.group(1), java.net.URLDecoder.decode(m.group(2), StandardCharsets.UTF_8));
                }
            } catch (RuntimeException e) {
                // valor que falta ou endereco torto: a chamada do caso, logo depois, diz o que e
            }
            return l.entrySet().stream().filter(e -> !e.getValue().isBlank() && e.getKey().matches("[\\w.-]{1,64}"))
                    .map(e -> e.getKey() + "=" + sha256(e.getValue().getBytes(StandardCharsets.UTF_8))).collect(Collectors.joining(","));
        }

        Resposta chamar(Caso c) throws IOException, InterruptedException {
            String caminho = trocar(c.caminho);
            byte[] corpo = c.bytes(this::trocar);
            Map<String, List<String>> cabecalhos = new LinkedHashMap<>();
            c.cabecalhos.forEach((k, v) -> cabecalhos.put(k, (v instanceof List<?> l ? l : List.of(v)).stream().map(x -> trocar(String.valueOf(x))).toList()));
            if (c.partes != null && cabecalhos.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("content-type"))) {
                cabecalhos.put("Content-Type", List.of("multipart/form-data; boundary=" + LIMITE));
            }
            Resposta r;
            try {
                try {
                    URI uri = URI.create(base + caminho);
                    HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(espera).method(c.metodo,
                            corpo == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(corpo));
                    cabecalhos.forEach((k, vs) -> vs.forEach(v -> b.header(k, v)));
                    HttpResponse<byte[]> h = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
                    r = new Resposta();
                    r.status = h.statusCode();
                    h.headers().map().forEach(r.cabecalhos::put);
                    r.corpo = h.body();
                } catch (IllegalArgumentException e) {
                    // Endereco com caractere cru, como espaco, chave ou acento. O consumidor pode mandar assim, entao vai pelo soquete.
                    r = cru(c.metodo, caminho, cabecalhos, corpo);
                }
            } catch (java.net.http.HttpTimeoutException | java.net.SocketTimeoutException e) {
                // Linha A14: o download que passa de 30 s e justamente o que o Spring corta, com status 200. O caso precisa ir ate o fim.
                throw new IOException("passou de " + espera.toSeconds() + " s sem terminar. Se \u00e9 download grande ou lento, use --espera 120"
                        + " no gravar e no comparar (linha A14 da tabela de diferen\u00e7as)", e);
            }
            if ("gzip".equalsIgnoreCase(juntar(r.cabecalhos.get("content-encoding"))) && r.corpo.length > 0) {
                r.corpo = new GZIPInputStream(new ByteArrayInputStream(r.corpo)).readAllBytes();
            }
            r.cabecalhos.replaceAll((k, v) -> v.stream().map(this::semEndereco).collect(Collectors.toList()));
            String t = utf8(r.corpo);
            if (t != null && (t.contains(base) || autoridade != null && t.contains(autoridade))) {
                r.corpo = semEndereco(t).getBytes(StandardCharsets.UTF_8);
            }
            guardar(c, r);
            // Na resposta fica so o "igual ao do pedido": o token que o servico cria muda a cada chamada, e a marca dele reprovaria sempre.
            String doPedido = resumosDoPedido(c);
            r.cabecalhos.replaceAll((k, v) -> v.stream().map(x -> semSegredoComMarca(k, x, doPedido).replaceFirst(", marca \\w{4}]$", "]")).collect(Collectors.toList()));
            return r;
        }

        /** Uma chamada HTTP/1.1 escrita a mao, para mandar o endereco exatamente como esta no caso. */
        Resposta cru(String metodo, String caminho, Map<String, List<String>> cabecalhos, byte[] corpo) throws IOException {
            URI u = URI.create(base);
            boolean tls = "https".equals(u.getScheme());
            int porta = u.getPort() > 0 ? u.getPort() : tls ? 443 : 80;
            try (Socket s = tls ? SSLSocketFactory.getDefault().createSocket(u.getHost(), porta) : new Socket(u.getHost(), porta)) {
                s.setSoTimeout((int) espera.toMillis());
                StringBuilder p = new StringBuilder(metodo + " " + (u.getRawPath() == null ? "" : u.getRawPath()) + caminho + " HTTP/1.1\r\n");
                p.append("Host: ").append(u.getHost()).append(u.getPort() > 0 ? ":" + porta : "").append("\r\nConnection: close\r\n");
                cabecalhos.forEach((k, vs) -> vs.forEach(v -> p.append(k).append(": ").append(v).append("\r\n")));
                if (corpo != null) {
                    p.append("Content-Length: ").append(corpo.length).append("\r\n");
                }
                s.getOutputStream().write(p.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));
                if (corpo != null) {
                    s.getOutputStream().write(corpo);
                }
                s.getOutputStream().flush();
                InputStream in = s.getInputStream();
                String inicio = linha(in);
                if (!inicio.matches("HTTP/1\\.\\d \\d{3}.*")) {
                    throw new IOException("resposta que n\u00e3o \u00e9 HTTP/1.1");
                }
                Resposta r = new Resposta();
                r.status = Integer.parseInt(inicio.substring(9, 12));
                for (String l = linha(in); !l.isEmpty(); l = linha(in)) {
                    int i = l.indexOf(':');
                    r.cabecalhos.computeIfAbsent(l.substring(0, i).trim(), k -> new ArrayList<>()).add(l.substring(i + 1).trim());
                }
                if (metodo.equals("HEAD") || r.status == 204 || r.status == 304) {
                    return r;
                }
                String tamanho = juntar(r.cabecalhos.get("content-length"));
                if ("chunked".equalsIgnoreCase(juntar(r.cabecalhos.get("transfer-encoding")))) {
                    ByteArrayOutputStream o = new ByteArrayOutputStream();
                    for (int n = pedaco(in); n > 0; n = pedaco(in)) {
                        o.write(in.readNBytes(n));
                        linha(in);
                    }
                    r.corpo = o.toByteArray();
                } else {
                    r.corpo = tamanho != null ? in.readNBytes(Integer.parseInt(tamanho)) : in.readAllBytes();
                }
                return r;
            }
        }

        static int pedaco(InputStream in) throws IOException {
            return Integer.parseInt(linha(in).split(";")[0].trim(), 16);
        }

        static String linha(InputStream in) throws IOException {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            for (int b = in.read(); b != '\n'; b = in.read()) {
                if (b < 0) {
                    throw new IOException("a conex\u00e3o fechou antes do fim da resposta");
                }
                o.write(b);
            }
            return o.toString(StandardCharsets.ISO_8859_1).replace("\r", "");
        }

        void guardar(Caso c, Resposta r) {
            c.guarda.forEach((nome, onde) -> {
                String v = null;
                String o = String.valueOf(onde);
                if (o.startsWith("cabecalho:")) {
                    v = juntar(r.cabecalhos.get(o.substring(10)));
                } else if (r.json() != null) {
                    v = semAspas(buscar(r.json(), o));
                }
                if (v != null) {
                    variaveis.put(nome, v.replace("{base}", base).replace("{autoridade}", autoridade == null ? "{autoridade}" : autoridade));
                }
            });
        }

        String trocar(String s) {
            // ${repetir:N:texto} repete um texto de 1 a 16 caracteres, como "a" ou "&k=1", N vezes.
            Matcher grande = Pattern.compile("\\$\\{repetir:(\\d{1,8}):([^{}$\\r\\n]{1,16})}").matcher(s);
            s = grande.replaceAll(g -> {
                long n = Long.parseLong(g.group(1)) * g.group(2).length();
                if (n > 32 * 1024 * 1024) {
                    throw new Uso(g.group() + " passa de 32 MiB (33554432).");
                }
                return Matcher.quoteReplacement(g.group(2).repeat(Integer.parseInt(g.group(1))));
            });
            s = EM_BASE64.matcher(s).replaceAll(g -> Matcher.quoteReplacement(emBase64(g.group(1), g.group(2), g.group())));
            // ${basico:USUARIO:VARIAVEL} vira o base64 de USUARIO:senha, como pede o Authorization: Basic. A senha vem do terminal.
            Matcher bas = BASICO.matcher(s);
            StringBuilder sbb = new StringBuilder();
            while (bas.find()) {
                String senha = System.getenv(bas.group(2));
                if (senha == null) {
                    throw new Uso("Sem valor para " + bas.group() + ". Defina a vari\u00e1vel de ambiente " + bas.group(2) + ".");
                }
                bas.appendReplacement(sbb, Matcher.quoteReplacement(Base64.getEncoder().encodeToString((bas.group(1) + ":" + senha).getBytes(StandardCharsets.UTF_8))));
            }
            s = bas.appendTail(sbb).toString();
            Matcher m = Pattern.compile("\\$\\{(env:)?([A-Za-z0-9_.-]+)}").matcher(s);
            StringBuilder sb = new StringBuilder();
            while (m.find()) {
                String v = m.group(1) != null ? System.getenv(m.group(2)) : variaveis.get(m.group(2));
                if (v == null) {
                    if (m.group(1) == null) {
                        throw new SemValor("sem valor para " + m.group() + ", porque o caso que guarda este valor falhou ou n\u00e3o rodou");
                    }
                    throw new Uso("Sem valor para " + m.group() + ". Defina a vari\u00e1vel de ambiente.");
                }
                m.appendReplacement(sb, Matcher.quoteReplacement(v));
            }
            return m.appendTail(sb).toString();
        }
    }

    static String emBase64(String charset, String texto, String citacao) {
        if (!Charset.isSupported(charset)) {
            throw new Uso(citacao + " cita um charset que n\u00e3o existe: " + charset + ". Use, por exemplo, UTF-8, ISO-8859-1 ou IBM1047.");
        }
        Charset c = Charset.forName(charset);
        if (!c.newEncoder().canEncode(texto)) {
            throw new Uso(citacao + " tem uma letra que n\u00e3o cabe em " + charset + ".");
        }
        return Base64.getEncoder().encodeToString(texto.getBytes(c));
    }

    static String buscar(Object j, String caminho) {
        Object atual = j;
        Matcher m = Pattern.compile("\\.([^.\\[]+)|\\[(\\d+)]").matcher(caminho);
        while (m.find()) {
            if (m.group(1) != null && atual instanceof Map) {
                atual = objeto(atual).get(m.group(1));
            } else if (m.group(2) != null && atual instanceof List && Integer.parseInt(m.group(2)) < ((List<?>) atual).size()) {
                atual = ((List<?>) atual).get(Integer.parseInt(m.group(2)));
            } else {
                return null;
            }
        }
        return atual == null ? null : Json.compacto(atual);
    }

    /**
     * O segredo que sai para outro sistema, sem o valor e com o que basta para comparar: "igual ao X-Token do pedido", ou 4 letras do sha256.
     * Sem isso, o token repassado diferente passaria como igual. Quatro letras mostram a diferenca e nao servem para achar o valor. A senha do Basic fica sem marca.
     */
    static String semSegredoComMarca(String nome, String v, String doPedido) {
        String s = semSegredo(nome, v);
        if (!s.endsWith("[REMOVIDO]") || v.isBlank()) {
            return v.isBlank() ? v : s;
        }
        String antes = s.substring(0, s.length() - "[REMOVIDO]".length());
        String resumo = sha256(v.substring(antes.length()).getBytes(StandardCharsets.UTF_8));
        List<String> iguais = Stream.of(doPedido.split(",")).filter(x -> x.endsWith("=" + resumo)).map(x -> x.substring(0, x.length() - resumo.length() - 1)).toList();
        if (!iguais.isEmpty()) {
            return antes + "[REMOVIDO, igual ao " + iguais.stream().filter(nome::equalsIgnoreCase).findFirst().orElse(iguais.get(0)) + " do pedido]";
        }
        return antes.equalsIgnoreCase("Basic ") ? s : antes + "[REMOVIDO, marca " + resumo.substring(0, 4) + "]";
    }

    static String semSegredo(String nome, String v) {
        String n = nome.toLowerCase(Locale.ROOT);
        if (n.equals("set-cookie")) {
            return v.replaceFirst("=[^;]*", "=[VALOR]");
        }
        if (n.contains("authorization") || n.contains("token") || n.contains("api-key") || n.equals("cookie")) {
            int e = v.indexOf(' ');
            return (e > 0 && n.contains("authorization") ? v.substring(0, e + 1) : "") + "[REMOVIDO]";
        }
        return v;
    }

    // --------------------------------------------------------------- manifesto

    /** Na gravacao: a resposta deste caso muda depois dos casos que gravam. */
    static final String MUDA_DEPOIS = "mudaDepois";

    /** Na consulta que vem depois de um caso que grava: antes da primeira escrita, no estado do comeco, a resposta era outra. */
    static final String MUDA_ANTES = "mudaAntes";

    /**
     * Com --caso, os casos de outras rotas que gravam e rodam antes, sem entrar no veredito. Vao ate o ultimo caso pedido que
     * depende do dado: o que grava, o que usa valor de outro e a consulta que respondia outra coisa antes da primeira escrita.
     */
    static Set<String> preparo(List<Caso> casos, Pattern filtro, Path ouro) throws IOException {
        int ultimo = -1;
        int escrita = primeiraEscrita(casos);
        for (int i = 0; i < casos.size(); i++) {
            Caso c = casos.get(i);
            Path arq = ouro.resolve(c.id + ".json");
            if (!filtro.matcher(c.id).matches() || c.rascunho() || !Files.exists(arq)) {
                continue;
            }
            Map<String, Object> salvo = objeto(Json.ler(Files.readString(arq)));
            if (!c.solto() || Boolean.TRUE.equals(salvo.get(MUDA_ANTES)) || escrita >= 0 && i > escrita && !salvo.containsKey(MUDA_ANTES)) {
                ultimo = i;
            }
        }
        return casos.subList(0, Math.max(0, ultimo)).stream().filter(c -> !c.repetir && !c.rascunho() && !filtro.matcher(c.id).matches())
                .map(c -> c.id).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** O caso reprovou, e pode ser so porque outra rota ainda nao grava o dado: a consulta marcada, ou quem mexe no mesmo endereco. */
    static boolean faltouPreparo(Caso c, Map<String, Object> salvo, List<Caso> semPreparo) {
        return c.solto() ? !semPreparo.isEmpty() && Boolean.TRUE.equals(salvo.get(MUDA_ANTES)) : semPreparo.stream().anyMatch(x -> mesmoLugar(x.caminho, c.caminho));
    }

    /** O mesmo endereco, ou um dentro do outro: quem grava em /itens/7 mexe no que /itens/7/movimentos responde. */
    static boolean mesmoLugar(String a, String b) {
        String x = a.replaceFirst("[?].*", "").replaceFirst("/+$", "") + "/";
        String y = b.replaceFirst("[?].*", "").replaceFirst("/+$", "") + "/";
        return x.startsWith(y) || y.startsWith(x);
    }

    /** A posicao do primeiro caso que grava, na ordem do arquivo de casos, ou -1 quando nenhum grava. */
    static int primeiraEscrita(List<Caso> casos) {
        for (int i = 0; i < casos.size(); i++) {
            if (!casos.get(i).repetir && !casos.get(i).rascunho()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * A consulta solta cuja resposta depende do que os casos que gravam deixaram no banco: era outra antes da primeira escrita
     * (mudaAntes) ou ficou outra depois de todas (mudaDepois). Na gravacao sem a marca mudaAntes, vale a posicao: depois de um caso que grava.
     */
    static boolean dasEscritas(Map<String, Object> salvo, boolean depoisDeEscrita) {
        return Boolean.TRUE.equals(salvo.get(MUDA_ANTES)) || Boolean.TRUE.equals(salvo.get(MUDA_DEPOIS)) || depoisDeEscrita && !salvo.containsKey(MUDA_ANTES);
    }

    /**
     * Tira a gravacao do caso que saiu do contrato/casos.json: ela nao prova nada, e o conferir a recusa. Apagar o arquivo a mao quebra o
     * MANIFESTO. Se um deles gravava dado, as consultas seguintes foram gravadas com esse dado no banco, e a gravacao deixa de ser completa.
     */
    static void tirarSemCaso(Map<String, String> op, Path ouro, List<Caso> casos, Set<String> regravar) throws IOException {
        Path arq = ouro.resolve(MANIFESTO);
        if (!Files.exists(arq)) {
            return;
        }
        Set<String> ids = casos.stream().map(c -> c.id + ".json").collect(Collectors.toSet());
        List<String> linhas = Files.readAllLines(arq).stream().filter(l -> l.length() > 66).toList();
        List<String> sobram = linhas.stream().map(l -> l.substring(66)).filter(f -> !ids.contains(f)).toList();
        if (sobram.isEmpty()) {
            return;
        }
        // Do arquivo que ja foi apagado a mao nao da para saber: vale como caso que gravava.
        boolean escrita = false;
        for (String f : sobram) {
            Path g = ouro.resolve(f);
            escrita |= !Files.exists(g) || !String.valueOf(texto(objeto(Json.ler(Files.readString(g))), "chamada")).matches("(GET|HEAD|OPTIONS) .*");
            Files.deleteIfExists(g);
        }
        Files.writeString(arq, linhas.stream().filter(l -> ids.contains(l.substring(66))).map(l -> l + "\n").collect(Collectors.joining()));
        List<String> nomes = sobram.stream().map(f -> f.replaceFirst("\\.json$", "")).toList();
        System.out.println("TIREI   a grava\u00e7\u00e3o de " + nomes.size() + (nomes.size() == 1 ? " caso que saiu" : " casos que sa\u00edram") + " de contrato/casos.json: " + alguns(nomes, 5) + ".");
        gravarVariacao(op, casos, Map.of());
        Path origem = lugar(op, "origem", "contrato/origem.json");
        if (escrita && Files.exists(origem)) {
            Map<String, Object> o = objeto(Json.ler(Files.readString(origem)));
            o.put("completa", false);
            Files.writeString(origem, Json.escrever(o) + "\n");
        }
        if (escrita && casos.stream().anyMatch(c -> !c.rascunho() && !regravar.contains(c.id) && Files.exists(ouro.resolve(c.id + ".json")))) {
            System.out.println("   ATEN\u00c7\u00c3O: h\u00e1 caso que gravava dado entre eles, e o que veio depois foi gravado com esse dado no banco. Volte o antigo ao come\u00e7o e grave tudo de novo, com --regravar '*'.");
        }
    }

    static String alguns(List<String> l, int n) {
        return String.join(", ", l.subList(0, Math.min(n, l.size()))) + (l.size() > n ? " e mais " + (l.size() - n) : "");
    }
    static final String MANIFESTO = "MANIFESTO.sha256";

    static void gravarManifesto(Path dir) throws IOException {
        Files.writeString(dir.resolve(MANIFESTO), arquivos(dir).entrySet().stream()
                .map(e -> e.getValue() + "  " + e.getKey() + "\n").collect(Collectors.joining()));
    }

    static Map<String, String> arquivos(Path dir) throws IOException {
        Map<String, String> m = new TreeMap<>();
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".json")).collect(Collectors.toList())) {
                // O git pode trocar o fim de linha no Windows; isso nao e alteracao de conteudo.
                m.put(p.getFileName().toString(), sha256(Files.readString(p).replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)));
            }
        }
        return m;
    }

    static List<String> problemasNoManifesto(Path dir) throws IOException {
        Path arq = dir.resolve(MANIFESTO);
        if (!Files.exists(arq)) {
            throw new Uso("N\u00e3o h\u00e1 linha de base em " + dir + ". Rode o comando gravar contra o servi\u00e7o antigo.");
        }
        Map<String, String> esperado = new TreeMap<>();
        for (String l : Files.readAllLines(arq)) {
            if (!l.isBlank()) {
                esperado.put(l.substring(66), l.substring(0, 64));
            }
        }
        Map<String, String> atual = arquivos(dir);
        List<String> ps = new ArrayList<>();
        esperado.forEach((k, v) -> {
            if (!atual.containsKey(k)) {
                ps.add(k + " sumiu");
            } else if (!atual.get(k).equals(v)) {
                ps.add(k + " foi alterado");
            }
        });
        atual.keySet().stream().filter(k -> !esperado.containsKey(k)).forEach(k -> ps.add(k + " n\u00e3o veio do comando gravar"));
        return ps;
    }

    static int conferir(Map<String, String> op) throws IOException {
        List<String> ps = problemasNoManifesto(lugar(op, "ouro", "contrato/respostas"));
        if (ps.isEmpty()) {
            System.out.println("Linha de base \u00edntegra.");
            return 0;
        }
        ps.forEach(System.out::println);
        return 2;
    }

    /** As regras como o comparar le. O Espec roda isto antes de aprovar: linha que o comparar recusa trava a migracao depois. */
    static int regras(Map<String, String> op) throws IOException {
        Regras rs = Regras.ler(op, false);
        Regras saida = Regras.ler(op, true);
        int semNome = rs.semNome.size() + saida.semNome.size();
        System.out.println("Como o comparar l\u00ea: " + (rs.ruido.size() + saida.ruido.size()) + " regras de ru\u00eddo e " + (rs.aceites.size() + saida.aceites.size()) + " desvios aceitos"
                + (semNome == 0 ? "." : ", e " + semNome + " desvios sem o motivo ou o nome de quem aceitou, que n\u00e3o valem at\u00e9 ter os dois."));
        return 0;
    }

    // --------------------------------------------------------------- cobertura

    static int cobertura(Map<String, String> op) throws IOException {
        List<Object> rotas = lista(objeto(Json.ler(Files.readString(lugar(op, "inventario", "inventario.json")))).get("rotas"));
        List<Caso> casos = lerCasos(op);
        Path ouro = lugar(op, "ouro", "contrato/respostas");
        Log log = op.containsKey("log") ? Log.ler(op.get("log"), rotas) : null;
        int faltam = 0;
        int soSucesso = 0;
        int naoGravados = 0;
        System.out.println("| Rota | Casos | Status gravados |" + (log == null ? "" : " Status no log (vezes) |"));
        System.out.println("|---|---|---|" + (log == null ? "" : "---|"));
        for (Object o : rotas) {
            Map<String, Object> rota = objeto(o);
            String id = texto(rota, "id");
            List<Caso> meus = casos.stream().filter(c -> c.id.startsWith(id + "-")).collect(Collectors.toList());
            Set<String> status = new TreeSet<>();
            for (Caso c : meus) {
                Path arq = ouro.resolve(c.id + ".json");
                if (Files.exists(arq)) {
                    status.add("" + ((Json.Num) objeto(Json.ler(Files.readString(arq))).get("status")).texto());
                }
            }
            String obs = "";
            if (meus.isEmpty()) {
                faltam++;
                obs = "SEM CASO";
            } else if (status.isEmpty()) {
                obs = "SEM GRAVA\u00c7\u00c3O";
            } else if (status.stream().noneMatch(s -> s.startsWith("4") || s.startsWith("5"))) {
                soSucesso++;
                obs = " (sem caso de erro)";
            }
            String doLog = "";
            if (log != null) {
                Map<String, Integer> vistos = log.porRota.getOrDefault(id, Map.of());
                List<String> partes = new ArrayList<>();
                for (Map.Entry<String, Integer> e : vistos.entrySet()) {
                    boolean gravado = status.contains(e.getKey());
                    naoGravados += gravado ? 0 : 1;
                    partes.add(e.getKey() + " (" + e.getValue() + ")" + (gravado ? "" : " NUNCA GRAVADO"));
                }
                doLog = " " + (partes.isEmpty() ? "n\u00e3o apareceu" : String.join(", ", partes)) + " |";
            }
            System.out.println("| " + id + " " + texto(rota, "verbo") + " " + texto(rota, "caminho") + " | " + meus.size() + " | " + String.join(", ", status) + obs + " |" + doLog);
        }
        System.out.println();
        System.out.println("Rotas sem caso: " + faltam + ". Rotas s\u00f3 com sucesso: " + soSucesso + ".");
        if (log == null) {
            return faltam > 0 ? 1 : 0;
        }
        System.out.println("Chamadas lidas no log: " + log.total + ". Status vistos no log e nunca gravados: " + naoGravados + ".");
        if (log.total == 0) {
            System.out.println("Nenhuma linha do log tem o formato VERBO /caminho ... STATUS. Confira se \u00e9 um log de acesso.");
            return 1;
        }
        if (log.fora.isEmpty()) {
            System.out.println("Nenhuma chamada fora do invent\u00e1rio.");
        } else {
            System.out.println("FORA DO INVENT\u00c1RIO (os trechos vari\u00e1veis viram {}):");
            log.fora.entrySet().stream().sorted((a, b) -> b.getValue().values().stream().mapToInt(x -> x).sum() - a.getValue().values().stream().mapToInt(x -> x).sum())
                    .limit(30).forEach(e -> System.out.println("- " + e.getKey() + ": " + e.getValue().entrySet().stream().map(x -> x.getKey() + " (" + x.getValue() + ")").collect(Collectors.joining(", "))));
            if (log.fora.size() > 30) {
                System.out.println("... e mais " + (log.fora.size() - 30));
            }
        }
        boolean respondidas = log.fora.values().stream().anyMatch(m -> m.keySet().stream().anyMatch(st -> !st.equals("404") && !st.equals("405")));
        return faltam > 0 || naoGravados > 0 || respondidas ? 1 : 0;
    }

    /** O que o log de acesso mostra, so em totais. Os trechos variaveis do caminho podem ter dado de cliente e nunca saem daqui. */
    static class Log {
        final Map<String, Map<String, Integer>> porRota = new HashMap<>();
        final Map<String, Map<String, Integer>> fora = new TreeMap<>();
        int total;

        static Log ler(String arquivos, List<Object> rotas) throws IOException {
            Log g = new Log();
            Pattern p = Pattern.compile("\\b(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS) (?:https?://[^/\\s]+)?(/\\S*)(?: HTTP/[\\d.]+)?\"?\\s+\"?(\\d{3})\\b");
            for (String a : arquivos.split(",")) {
                try (var r = Files.newBufferedReader(Path.of(a.trim()), StandardCharsets.ISO_8859_1)) {
                    for (String l = r.readLine(); l != null; l = r.readLine()) {
                        Matcher m = p.matcher(l);
                        if (!m.find()) {
                            continue;
                        }
                        g.total++;
                        Map<String, Object> rota = melhorRota(m.group(1), m.group(2).replaceAll("[\"]$", ""), rotas);
                        (rota != null ? g.porRota.computeIfAbsent(texto(rota, "id"), k -> new TreeMap<>())
                                : g.fora.computeIfAbsent(m.group(1) + " " + semValores(m.group(2), rotas), k -> new TreeMap<>())).merge(m.group(3), 1, Integer::sum);
                    }
                }
            }
            return g;
        }

        /** Mostra so os trechos que existem no inventario ou que sao palavras curtas; o resto vira {}. */
        static String semValores(String caminho, List<Object> rotas) {
            Set<String> fixos = new LinkedHashSet<>();
            rotas.forEach(o -> fixos.addAll(Arrays.asList(texto(objeto(o), "caminho").split("/"))));
            return Stream.of(caminho.split("[?;]")[0].split("/", -1))
                    .map(t -> t.isEmpty() || fixos.contains(t) || t.matches("[A-Za-z_-]{1,24}(\\.[a-z]{2,5})?") ? t : "{}").collect(Collectors.joining("/"));
        }
    }

    /** Entre as rotas que casam com a chamada, a mais especifica (menos variaveis, mais texto fixo). Null se nenhuma casar. */
    static Map<String, Object> melhorRota(String metodo, String caminho, List<Object> rotas) {
        String alvo = caminho.split("[?]")[0].replaceAll(";[^/]*", "").replaceAll("\\$\\{[^}]*}", "0");
        Map<String, Object> achada = null;
        int nota = Integer.MIN_VALUE;
        for (Object o : rotas) {
            Map<String, Object> rota = objeto(o);
            String cam = texto(rota, "caminho");
            if (!metodo.equalsIgnoreCase(texto(rota, "verbo")) || !expressao(cam).matcher(alvo).matches()) {
                continue;
            }
            int n = cam.replaceAll("\\{[^}]*}", "").length() * 10 - (cam.length() - cam.replace("{", "").length());
            if (n > nota) {
                nota = n;
                achada = rota;
            }
        }
        return achada;
    }

    static Pattern expressao(String caminho) {
        StringBuilder sb = new StringBuilder();
        Matcher m = Pattern.compile("\\{\\s*[^:}]+(?::((?:[^{}]|\\{[^}]*})+))?}").matcher(caminho);
        int fim = 0;
        while (m.find()) {
            sb.append(Pattern.quote(caminho.substring(fim, m.start())));
            sb.append(m.group(1) != null ? "(?:" + m.group(1).trim() + "|[^/]+)" : "[^/]+");
            fim = m.end();
        }
        return Pattern.compile(sb.append(Pattern.quote(caminho.substring(fim))).append("/?").toString());
    }

    // ------------------------------------------------------------------ espiao

    static int espiao(Map<String, String> op) throws Exception {
        int porta = Integer.parseInt(exige(op, "porta"));
        String destino = op.get("destino");
        if ((destino == null) == !op.containsKey("repetir")) {
            throw new Uso("Use --destino URL ou --repetir, um dos dois.");
        }
        Path doAntigo = lugar(op, "antigo", "contrato/saidas" + nomeDoSistema(op) + ".json");
        Path arq = destino != null ? doAntigo : lugar(op, "novo", "relatorios/saidas-novo" + nomeDoSistema(op) + ".json");
        if (destino == null && !Files.exists(doAntigo)) {
            throw new Uso("N\u00e3o h\u00e1 chamadas gravadas em " + doAntigo + ". Rode antes com --destino, contra o servi\u00e7o antigo.");
        }
        List<Object> gravadas = destino == null ? lista(Json.ler(Files.readString(doAntigo))) : null;
        Files.createDirectories(arq.toAbsolutePath().getParent());
        Set<Integer> usadas = Collections.synchronizedSet(new LinkedHashSet<>());
        // Gravando, o espiao continua o arquivo que ja existe: o caso anunciado de novo troca as chamadas dele, e as dos outros ficam.
        List<Object> chamadas = Collections.synchronizedList(new ArrayList<>(destino != null && Files.exists(doAntigo) ? lista(Json.ler(Files.readString(doAntigo))) : List.of()));
        List<Map<String, Object>> primeira = new ArrayList<>();
        Set<Map<String, Object>> conferidas = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        String[] caso = {"-"};
        String[] modo = {""};
        String[] pedido = {""};
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.NEVER).build();
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", porta), 0);
        srv.setExecutor(Executors.newCachedThreadPool());
        srv.createContext("/", t -> {
            try {
                String cam = t.getRequestURI().toString();
                if (cam.startsWith("/__caso/")) {
                    String resto = cam.substring(8);
                    synchronized (chamadas) {
                        caso[0] = resto.replaceFirst("\\?.*", "");
                        modo[0] = resto.contains("?") ? resto.substring(resto.indexOf('?') + 1) : "";
                        pedido[0] = Objects.toString(t.getRequestHeaders().getFirst("X-Kraken-Pedido"), "");
                        if (!modo[0].equals("repete") && !modo[0].equals("busca")) {
                            String id = caso[0];
                            chamadas.removeIf(o -> o instanceof Map<?, ?> mm && id.equals(String.valueOf(mm.get("caso"))));
                            primeira.clear();
                        }
                        conferidas.clear();
                    }
                    t.getResponseHeaders().add("X-Kraken-Espiao", arq.getFileName().toString());
                    t.getResponseHeaders().add("X-Kraken-Modo", destino != null ? "repassa" : "repete");
                    t.sendResponseHeaders(204, -1);
                    return;
                }
                String md;
                String veio;
                synchronized (chamadas) {
                    md = modo[0];
                    veio = pedido[0];
                }
                byte[] corpo = t.getRequestBody().readAllBytes();
                Map<String, Object> ch = new LinkedHashMap<>();
                ch.put("caso", caso[0]);
                ch.put("metodo", t.getRequestMethod());
                ch.put("caminho", cam);
                ch.put("dia", java.time.LocalDate.now().toString());
                Map<String, Object> cs = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                t.getRequestHeaders().forEach((k, v) -> cs.put(k, semSegredoComMarca(k, String.join(", ", v), veio)));
                ch.put("cabecalhos", cs);
                ch.put("corpo", utf8(corpo) != null ? utf8(corpo) : "base64:" + Base64.getEncoder().encodeToString(corpo));
                Resposta falha = destino == null ? null : falhaDoVizinho(caso[0]);
                Resposta r = destino == null ? achar(gravadas, usadas, ch) : falha != null ? falha : repassar(http, destino, t, corpo);
                ch.put("resposta", r.paraJson());
                if (!caso[0].equals("__juntas")) {
                    synchronized (chamadas) {
                        if (md.equals("repete")) {
                            // A segunda chamada igual do gravar nao entra no arquivo: o que mudou da primeira muda sozinho, e vira a prova da regra de ruido.
                            Map<String, Object> p1 = primeira.stream().filter(x -> !conferidas.contains(x) && x.get("metodo").equals(ch.get("metodo"))
                                    && x.get("caminho").equals(ch.get("caminho"))).findFirst().orElse(null);
                            if (p1 != null) {
                                conferidas.add(p1);
                                Set<String> v = new LinkedHashSet<>(lista(p1.get("variou")).stream().map(String::valueOf).toList());
                                v.addAll(variacaoDaSaida(p1, ch));
                                if (!v.isEmpty()) {
                                    p1.put("variou", new ArrayList<>(v));
                                }
                                p1.put("repetida", true);
                            }
                        } else if (!md.equals("busca")) {
                            List<String> marcas = geradosDaSaida(ch, md.equals("unica"));
                            if (!marcas.isEmpty()) {
                                ch.put("gerados", marcas);
                            }
                            chamadas.add(ch);
                            primeira.add(ch);
                        }
                        Files.writeString(arq, Json.escrever(new ArrayList<>(chamadas)) + "\n");
                    }
                }
                r.cabecalhos.forEach((k, v) -> {
                    if (!Set.of("content-length", "transfer-encoding", "connection", "date").contains(k.toLowerCase(Locale.ROOT))) {
                        t.getResponseHeaders().put(k, v);
                    }
                });
                boolean semCorpo = r.corpo.length == 0 || t.getRequestMethod().equals("HEAD");
                t.sendResponseHeaders(r.status, semCorpo ? -1 : r.corpo.length);
                if (!semCorpo) {
                    t.getResponseBody().write(r.corpo);
                }
            } catch (Exception e) {
                System.out.println("Espi\u00e3o falhou: " + e);
                t.sendResponseHeaders(599, -1);
            } finally {
                t.close();
            }
        });
        srv.start();
        System.out.println("Espi\u00e3o na porta " + porta + (destino != null ? ", repassando para " + destino : ", repetindo respostas gravadas")
                + ". Gravando em " + arq + ". Pare com Ctrl+C.");
        return -1;
    }

    /** O --nome do espiao, tirado do arquivo que ele grava: saidas-NOME.json ou saidas-novo-NOME.json. */
    static String nomeDoEspiao(String arquivo) {
        Matcher m = Pattern.compile("^saidas(?:-novo)?-(.+)\\.json$").matcher(arquivo);
        return m.find() ? " --nome " + m.group(1) : "";
    }

    static String porta(String url) {
        try {
            int n = URI.create(url).getPort();
            return n > 0 ? String.valueOf(n) : "PORTA";
        } catch (IllegalArgumentException e) {
            return "PORTA";
        }
    }

    static String nomeDoSistema(Map<String, String> op) {
        return op.containsKey("nome") ? "-" + op.get("nome").replaceAll("[^A-Za-z0-9_-]", "_") : "";
    }

    static Resposta repassar(HttpClient http, String destino, HttpExchange t, byte[] corpo) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(destino.replaceAll("/$", "") + t.getRequestURI()))
                .timeout(Duration.ofSeconds(60))
                .method(t.getRequestMethod(), corpo.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(corpo));
        t.getRequestHeaders().forEach((k, v) -> {
            if (!Set.of("host", "connection", "content-length", "transfer-encoding", "upgrade", "http2-settings").contains(k.toLowerCase(Locale.ROOT))) {
                v.forEach(x -> b.header(k, x));
            }
        });
        HttpResponse<byte[]> h = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        Resposta r = new Resposta();
        r.status = h.statusCode();
        h.headers().map().forEach((k, v) -> r.cabecalhos.put(k, v));
        r.corpo = h.body();
        return r;
    }

    /** A resposta gravada mais parecida: mesmo metodo e caminho; depois mesmo caso, mesmo corpo e ainda nao usada. */
    static synchronized Resposta achar(List<Object> gravadas, Set<Integer> usadas, Map<String, Object> ch) {
        int melhor = -1;
        int nota = -1;
        for (int i = 0; i < gravadas.size(); i++) {
            Map<String, Object> g = objeto(gravadas.get(i));
            boolean igual = g.get("metodo").equals(ch.get("metodo")) && g.get("caminho").equals(ch.get("caminho"));
            // Com muitas chamadas juntas nao da para saber de que caso e cada uma. A falha simulada so vale para o caso dela.
            boolean falhaDeOutro = String.valueOf(g.get("caso")).contains(VIZINHO) && !g.get("caso").equals(ch.get("caso"));
            if (!igual && !mesmaForma(g, ch) || falhaDeOutro) {
                continue;
            }
            int n = (igual ? 8 : 0) + (g.get("caso").equals(ch.get("caso")) ? 4 : 0) + (Objects.equals(g.get("corpo"), ch.get("corpo")) ? 2 : 0) + (usadas.contains(i) ? 0 : 1);
            if (n > nota) {
                nota = n;
                melhor = i;
            }
        }
        if (melhor >= 0) {
            if (!"__juntas".equals(ch.get("caso"))) {
                usadas.add(melhor);
            }
            return Resposta.deJson(objeto(objeto(gravadas.get(melhor)).get("resposta")));
        }
        System.out.println("SEM RESPOSTA GRAVADA para " + ch.get("metodo") + " " + ch.get("caminho") + " no caso " + ch.get("caso"));
        Resposta r = new Resposta();
        r.status = 599;
        return r;
    }

    /** O que mudou entre duas chamadas iguais a outro sistema, nos mesmos lugares que o comparar-saidas olha. */
    static List<String> variacaoDaSaida(Map<String, Object> a, Map<String, Object> b) {
        return diferencas(String.valueOf(a.get("caso")), comoResposta(a), comoResposta(b), TRANSPORTE_SAIDA).stream().map(d -> semIndice(d.onde)).distinct().sorted().toList();
    }

    /** Lugares da chamada a outro sistema que mudam de uma gravacao para outra: a data de hoje e, no caso que nao repete, UUID e data com hora. */
    static List<String> geradosDaSaida(Map<String, Object> ch, boolean unica) {
        java.time.LocalDate hoje = java.time.LocalDate.now();
        List<String> dias = List.of(hoje.toString(), hoje.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")));
        List<String> l = new ArrayList<>(lugares(comoResposta(ch), x -> dias.stream().anyMatch(x::contains) || unica && VALOR_GERADO.matcher(x).matches()).keySet().stream()
                .filter(k -> !TRANSPORTE_SAIDA.contains(k.replaceFirst("^cabecalho:", ""))).toList());
        String cam = String.valueOf(ch.get("caminho"));
        if (!formaDoCaminho(cam, hoje.toString()).equals(cam)) {
            l.add(0, "caminho");
        }
        return l;
    }

    /**
     * O caminho com a data do dia trocada por {data}. O cliente que poe a data de hoje no caminho chama outro caminho em outro dia:
     * com a forma, a chamada gravada num dia acha a do dia da comparacao, e a diferenca aparece no lugar "caminho".
     */
    static String formaDoCaminho(String cam, Object dia) {
        java.time.LocalDate d;
        try {
            d = java.time.LocalDate.parse(String.valueOf(dia));
        } catch (RuntimeException e) {
            return cam;
        }
        String br = d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        String f = cam;
        for (String x : List.of(d.toString(), br, br.replace("/", "%2F"), br.replace("/", "%2f"), d.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE))) {
            f = f.replace(x, "{data}");
        }
        return f;
    }

    /** A chamada de outro dia com o mesmo metodo e o mesmo caminho, tirando a data do dia em que cada uma foi feita. */
    static boolean mesmaForma(Map<?, ?> a, Map<?, ?> b) {
        return a.get("dia") != null && b.get("dia") != null && a.get("metodo").equals(b.get("metodo"))
                && formaDoCaminho(String.valueOf(a.get("caminho")), a.get("dia")).equals(formaDoCaminho(String.valueOf(b.get("caminho")), b.get("dia")));
    }

    /** Os arquivos contrato/saidas*.json, pelo nome. */
    static List<String> arquivosDeSaida(Path contrato) throws IOException {
        List<String> l = new ArrayList<>();
        if (contrato != null && Files.isDirectory(contrato)) {
            try (java.nio.file.DirectoryStream<Path> ds = Files.newDirectoryStream(contrato, "saidas*.json")) {
                ds.forEach(f -> l.add(f.getFileName().toString()));
            }
        }
        Collections.sort(l);
        return l;
    }

    /** O endereco --base com o caminho que os casos ja trazem, como http://host:9481/agenda/v1 para o caso /agenda/v1/salas: assim, tudo da 404. */
    static String semCaminhoRepetido(String base, List<Caso> casos) {
        String b = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        String cam;
        try {
            cam = URI.create(b).getRawPath();
        } catch (IllegalArgumentException e) {
            return b;
        }
        if (cam == null || cam.isEmpty() || cam.equals("/") || casos.stream().filter(c -> c.id.startsWith("ROTA-") && c.caminho != null)
                .noneMatch(c -> c.caminho.equals(cam) || c.caminho.startsWith(cam + "/") || c.caminho.startsWith(cam + "?"))) {
            return b;
        }
        String sem = b.substring(0, b.length() - cam.length());
        System.out.println("AVISO: o endere\u00e7o " + b + " termina em " + cam + ", que os casos j\u00e1 trazem no caminho. Usei " + sem + ".");
        return sem;
    }

    static int compararSaidas(Map<String, String> op) throws IOException {
        Regras regras = Regras.ler(op, true);
        Path antigo = lugar(op, "antigo", "contrato/saidas" + nomeDoSistema(op) + ".json");
        Path novo = lugar(op, "novo", "relatorios/saidas-novo" + nomeDoSistema(op) + ".json");
        for (Path p : List.of(antigo, novo)) {
            if (!Files.exists(p)) {
                throw new Uso("Falta " + p + ". Rode o comando espiao com o servi\u00e7o antigo e com o novo.");
            }
        }
        Map<String, List<Map<String, Object>>> a = porCaso(antigo);
        Map<String, List<Map<String, Object>>> b = porCaso(novo);
        List<Resultado> rs = new ArrayList<>();
        Set<String> casos = new LinkedHashSet<>(a.keySet());
        casos.addAll(b.keySet());
        for (String id : casos) {
            Caso c = new Caso();
            c.id = id;
            List<Map<String, Object>> la = a.getOrDefault(id, List.of());
            List<Map<String, Object>> lb = new ArrayList<>(b.getOrDefault(id, List.of()));
            List<Dif> ds = new ArrayList<>();
            for (Map<String, Object> x : la) {
                String chave = x.get("metodo") + " " + x.get("caminho");
                Map<String, Object> y = lb.stream().filter(z -> (z.get("metodo") + " " + z.get("caminho")).equals(chave)).findFirst()
                        .orElseGet(() -> lb.stream().filter(z -> mesmaForma(x, z)).findFirst().orElse(null));
                if (y == null) {
                    ds.add(new Dif(id, "saida:" + chave, "chamada a menos", chave, null, false));
                    continue;
                }
                lb.remove(y);
                if (!x.get("caminho").equals(y.get("caminho"))) {
                    ds.add(new Dif(id, "saida:" + chave + " > caminho", "caminho da chamada", String.valueOf(x.get("caminho")), String.valueOf(y.get("caminho")), false));
                }
                for (Dif d : diferencas(id, comoResposta(x), comoResposta(y), TRANSPORTE_SAIDA)) {
                    ds.add(new Dif(id, "saida:" + chave + " > " + d.onde, d.tipo, d.antes, d.depois, d.atencao));
                }
            }
            lb.forEach(y -> ds.add(new Dif(id, "saida:" + y.get("metodo") + " " + y.get("caminho"), "chamada a mais", null, y.get("metodo") + " " + y.get("caminho"), false)));
            rs.add(new Resultado(c, null, regras.aplicar(ds)));
        }
        return fechar("Compara\u00e7\u00e3o das chamadas a outros sistemas", novo.toString(), rs, regras, lugar(op, "relatorio", "relatorios/saidas" + nomeDoSistema(op) + ".md"),
                op.containsKey("estrito"), true, sha256(Files.readString(antigo).replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)).substring(0, 16), null, Extra.NADA);
    }

    static Map<String, List<Map<String, Object>>> porCaso(Path arq) throws IOException {
        Map<String, List<Map<String, Object>>> m = new LinkedHashMap<>();
        for (Object o : lista(Json.ler(Files.readString(arq)))) {
            Map<String, Object> ch = objeto(o);
            m.computeIfAbsent(String.valueOf(ch.get("caso")), k -> new ArrayList<>()).add(ch);
        }
        return m;
    }

    static Resposta comoResposta(Map<String, Object> ch) {
        Resposta r = new Resposta();
        objeto(ch.get("cabecalhos")).forEach((k, v) -> r.cabecalhos.put(k, List.of(String.valueOf(v))));
        r.corpo = String.valueOf(ch.get("corpo")).getBytes(StandardCharsets.UTF_8);
        return r;
    }

    // -------------------------------------------------------------- utilidades

    static String utf8(byte[] b) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            return null;
        }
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
            throw new Uso("Esperava um objeto JSON e veio: " + (o == null ? "nada" : Json.compacto(o)));
        }
        return (Map<String, Object>) o;
    }

    /**
     * casos.json e ruido.json: uma lista de objetos, ou um objeto com a lista na chave ("casos" ou "ruido").
     * Qualquer outra forma para com uma mensagem que diz o que escrever.
     */
    @SuppressWarnings("unchecked")
    static List<Object> listaDe(Object raiz, String chave, Path arq) {
        Object l = raiz instanceof Map<?, ?> m ? m.get(chave) : raiz;
        String forma = " precisa ser uma lista de objetos, [ {...}, {...} ], ou {\"" + chave + "\": [ {...} ]}.";
        if (!(l instanceof List<?> lista)) {
            throw new Uso(arq.toString().replace('\\', '/') + forma + (raiz instanceof Map<?, ?> m ? " Achei as chaves: " + String.join(", ", m.keySet().stream().map(String::valueOf).toList()) + "." : ""));
        }
        for (Object o : lista) {
            if (!(o instanceof Map)) {
                throw new Uso(arq.toString().replace('\\', '/') + forma + " Este item n\u00e3o \u00e9 objeto: " + Json.compacto(o));
            }
        }
        return (List<Object>) l;
    }

    @SuppressWarnings("unchecked")
    static List<Object> lista(Object o) {
        return o == null ? List.of() : (List<Object>) o;
    }

    static String texto(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null || v == Json.NULO ? null : String.valueOf(v);
    }

    /** JSON minimo que preserva a ordem dos campos e a escrita original dos numeros (1.0 e 1.00 sao diferentes aqui). */
    static final class Json {
        static final Object NULO = new Object() {
            @Override
            public String toString() {
                return "null";
            }
        };

        record Num(String texto) {
            BigDecimal valor() {
                return new BigDecimal(texto);
            }

            @Override
            public String toString() {
                return texto;
            }
        }

        private final String s;
        private boolean recusaRepetido;
        private int i;

        private Json(String s) {
            this.s = s;
        }

        static Object lerSemRepetido(String s) {
            return ler(s, true);
        }

        static Object ler(String s) {
            return ler(s, false);
        }

        private static Object ler(String s, boolean recusaRepetido) {
            Json j = new Json(s.startsWith("\uFEFF") ? s.substring(1) : s);
            j.recusaRepetido = recusaRepetido;
            Object v = j.valor();
            j.espacos();
            if (j.i < j.s.length()) {
                throw new Uso("JSON com texto sobrando na posi\u00e7\u00e3o " + j.i);
            }
            return v;
        }

        private void espacos() {
            while (i < s.length() && " \t\r\n".indexOf(s.charAt(i)) >= 0) {
                i++;
            }
        }

        private Object valor() {
            espacos();
            if (i >= s.length()) {
                throw new Uso("JSON terminou antes da hora");
            }
            char c = s.charAt(i);
            if (c == '{') {
                i++;
                Map<String, Object> m = new LinkedHashMap<>();
                espacos();
                if (s.charAt(i) == '}') {
                    i++;
                    return m;
                }
                while (true) {
                    espacos();
                    String k = cadeia();
                    espacos();
                    consome(':');
                    if (m.put(k, valor()) != null && recusaRepetido) {
                        throw new Uso("Campo repetido no JSON: " + k);
                    }
                    espacos();
                    if (s.charAt(i) == ',') {
                        i++;
                        continue;
                    }
                    consome('}');
                    return m;
                }
            }
            if (c == '[') {
                i++;
                List<Object> l = new ArrayList<>();
                espacos();
                if (s.charAt(i) == ']') {
                    i++;
                    return l;
                }
                while (true) {
                    l.add(valor());
                    espacos();
                    if (s.charAt(i) == ',') {
                        i++;
                        continue;
                    }
                    consome(']');
                    return l;
                }
            }
            if (c == '"') {
                return cadeia();
            }
            Matcher m = Pattern.compile("true|false|null|-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?").matcher(s).region(i, s.length());
            if (!m.lookingAt()) {
                throw new Uso("JSON inv\u00e1lido na posi\u00e7\u00e3o " + i);
            }
            i = m.end();
            return switch (m.group()) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> NULO;
                default -> new Num(m.group());
            };
        }

        private void consome(char c) {
            if (i >= s.length() || s.charAt(i) != c) {
                throw new Uso("JSON inv\u00e1lido: esperava " + c + " na posi\u00e7\u00e3o " + i);
            }
            i++;
        }

        private String cadeia() {
            consome('"');
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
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
                } else {
                    sb.append(c);
                }
            }
            throw new Uso("JSON com texto sem fim");
        }

        static String compacto(Object o) {
            StringBuilder sb = new StringBuilder();
            escrever(o, sb, -1);
            return sb.toString();
        }

        static String escrever(Object o) {
            StringBuilder sb = new StringBuilder();
            escrever(o, sb, 0);
            return sb.toString();
        }

        private static void escrever(Object o, StringBuilder sb, int nivel) {
            String quebra = nivel < 0 ? "" : "\n" + "  ".repeat(nivel + 1);
            String fim = nivel < 0 ? "" : "\n" + "  ".repeat(nivel);
            int prox = nivel < 0 ? -1 : nivel + 1;
            if (o instanceof Map<?, ?> m) {
                if (m.isEmpty()) {
                    sb.append("{}");
                    return;
                }
                sb.append('{');
                String sep = "";
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    sb.append(sep).append(quebra);
                    aspas(String.valueOf(e.getKey()), sb);
                    sb.append(nivel < 0 ? ":" : ": ");
                    escrever(e.getValue(), sb, prox);
                    sep = ",";
                }
                sb.append(fim).append('}');
            } else if (o instanceof List<?> l) {
                if (l.isEmpty()) {
                    sb.append("[]");
                    return;
                }
                sb.append('[');
                String sep = "";
                for (Object x : l) {
                    sb.append(sep).append(quebra);
                    escrever(x, sb, prox);
                    sep = ",";
                }
                sb.append(fim).append(']');
            } else if (o instanceof String t) {
                aspas(t, sb);
            } else {
                sb.append(o == null ? "null" : o.toString());
            }
        }

        private static void aspas(String t, StringBuilder sb) {
            sb.append('"');
            for (char c : t.toCharArray()) {
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            sb.append('"');
        }
    }
}
