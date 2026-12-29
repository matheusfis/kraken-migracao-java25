package exemplo.compatibilidade;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tipo de conteudo (Content-Type e Accept) lido e comparado com as regras do Apache CXF 3.1.11, o motor de JAX-RS do
 * Liberty 17. Elas aceitam mais textos que as do Spring.
 */
public record Tipo(String tipo, String subtipo, Map<String, String> parametros) {

    static final Tipo QUALQUER = new Tipo("*", "*", Map.of());
    static final Tipo BINARIO = new Tipo("application", "octet-stream", Map.of());
    static final Tipo TEXTO = new Tipo("text", "plain", Map.of());
    static final Tipo XML = new Tipo("application", "xml", Map.of());
    static final Tipo FORMULARIO = new Tipo("application", "x-www-form-urlencoded", Map.of());
    static final Tipo MULTIPARTE = new Tipo("multipart", "form-data", Map.of());

    static final Comparator<Tipo> ESPECIFICO_PRIMEIRO =
            Comparator.<Tipo, Boolean>comparing(t -> t.tipo.equals("*")).thenComparing(t -> t.subtipo.contains("*"));

    private static final String CURINGA = "*";
    private static final String CHARSET = "charset";
    private static final String DISTANCIA = "d";
    private static final Pattern PROIBIDO = Pattern.compile("[(),/:;<=>?@\\[\\\\\\]]");
    private static final Pattern COM_ASPAS = Pattern.compile("([\\w-]+=\"[^\"]*\")|([\\w-]+=[\\w/+-]+)");

    /** @throws IllegalArgumentException quando nem o servico antigo entendia o texto */
    public static Tipo de(String texto) {
        int barra = texto.indexOf('/');
        if (barra == -1) {
            return semBarra(texto.trim());
        }
        int parametros = texto.indexOf(';', barra);
        int fim = parametros == -1 ? texto.length() : parametros;
        String tipo = texto.substring(0, barra);
        String subtipo = texto.substring(barra + 1, fim);
        if (tipo.isEmpty() || subtipo.isEmpty() || PROIBIDO.matcher(tipo + subtipo).find()) {
            throw new IllegalArgumentException("Tipo de conteudo invalido: " + texto);
        }
        return new Tipo(limpo(tipo), limpo(subtipo), lerParametros(texto.substring(fim)));
    }

    /** O texto sem barra vira um tipo conhecido. "json" vira qualquer tipo, e o pedido passa. */
    private static Tipo semBarra(String texto) {
        String depois = texto.startsWith(CURINGA) ? texto.substring(1).trim() : null;
        if (depois != null && (depois.isEmpty() || depois.startsWith(";"))) {
            return new Tipo(CURINGA, CURINGA, lerParametros(depois));
        }
        return switch (texto) {
            case "text" -> TEXTO;
            case "xml" -> XML;
            default -> QUALQUER;
        };
    }

    private static Map<String, String> lerParametros(String texto) {
        Map<String, String> lidos = new LinkedHashMap<>();
        if (texto.contains("\"")) {
            Matcher achado = COM_ASPAS.matcher(texto);
            while (achado.find()) {
                guardar(lidos, achado.group());
            }
            return lidos;
        }
        StringTokenizer pedacos = new StringTokenizer(texto, ";");
        while (pedacos.hasMoreTokens()) {
            guardar(lidos, pedacos.nextToken());
        }
        return lidos;
    }

    private static void guardar(Map<String, String> lidos, String parametro) {
        int igual = parametro.indexOf('=');
        if (igual == -1) {
            throw new IllegalArgumentException("Parametro sem valor: " + parametro);
        }
        lidos.put(limpo(parametro.substring(0, igual)), parametro.substring(igual + 1).trim());
    }

    private static String limpo(String texto) {
        return texto.trim().toLowerCase(Locale.ROOT);
    }

    /** Le uma lista separada por virgula e ordena do mais especifico para o menos, e depois pelo peso (q). */
    static List<Tipo> lista(String texto) {
        List<Tipo> lidos = separar(texto);
        lidos.sort(ESPECIFICO_PRIMEIRO.thenComparing(maiorPeso("q")));
        return lidos;
    }

    /** Le todas as linhas do cabecalho e ordena so pelo peso (q). Com o mesmo peso, fica a ordem do pedido. */
    static List<Tipo> lista(List<String> linhas) {
        List<Tipo> lidos = new ArrayList<>();
        linhas.forEach(linha -> lidos.addAll(separar(linha)));
        lidos.sort(maiorPeso("q"));
        return lidos;
    }

    private static List<Tipo> separar(String texto) {
        List<Tipo> lidos = new ArrayList<>();
        int inicio = 0;
        int virgula = texto.indexOf(',');
        while (virgula > 0) {
            lidos.add(de(texto.substring(inicio, virgula).trim()));
            inicio = virgula + 1;
            virgula = texto.indexOf(',', inicio);
        }
        if (!texto.substring(inicio).isBlank()) {
            lidos.add(de(texto.substring(inicio).trim()));
        }
        return lidos;
    }

    /** Se um aceita o outro, com o * valendo por qualquer um. Os parametros nao contam. */
    public boolean combina(Tipo outro) {
        if (tipo.equals(CURINGA) || outro.tipo.equals(CURINGA)) {
            return true;
        }
        return tipo.equals(outro.tipo) && (subtipo.equals(CURINGA) || outro.subtipo.equals(CURINGA)
                || subtipo.equals(outro.subtipo) || combinaPeloSufixo(outro));
    }

    /** Caso de application/*+json. */
    private boolean combinaPeloSufixo(Tipo outro) {
        int meu = subtipo.indexOf('+');
        int dele = outro.subtipo.indexOf('+');
        if (meu < 0 || dele < 0) {
            return false;
        }
        boolean depois = subtipo.substring(meu).equals(outro.subtipo.substring(dele))
                && (subtipo.startsWith(CURINGA) || outro.subtipo.startsWith(CURINGA));
        boolean antes = subtipo.substring(0, meu).equals(outro.subtipo.substring(0, dele))
                && (subtipo.endsWith(CURINGA) || outro.subtipo.endsWith(CURINGA));
        return depois || antes;
    }

    static List<Tipo> cruzar(List<Tipo> declarados, Tipo pedido) {
        return cruzar(declarados, List.of(pedido), false, false);
    }

    /** Cruza duas listas. O resultado leva os parametros da segunda e, se pedido, os que so a primeira tem. */
    private static List<Tipo> cruzar(List<Tipo> primeira, List<Tipo> segunda, boolean juntar, boolean medir) {
        Set<Tipo> comuns = new LinkedHashSet<>();
        for (Tipo a : primeira) {
            for (Tipo b : segunda) {
                if (a.combina(b) && a.aceitaParametros(b)) {
                    comuns.add(a.cruzado(b, juntar, medir));
                }
            }
        }
        return new ArrayList<>(comuns);
    }

    private Tipo cruzado(Tipo outro, boolean juntar, boolean medir) {
        boolean tipoLivre = tipo.equals(CURINGA);
        boolean subtipoLivre = subtipo.contains(CURINGA);
        Map<String, String> juntos = new LinkedHashMap<>(outro.parametros);
        if (juntar) {
            parametros.forEach(juntos::putIfAbsent);
        }
        if (medir) {
            juntos.put(DISTANCIA, String.valueOf((tipoLivre ? 1 : 0) + (subtipoLivre ? 1 : 0)));
        }
        return new Tipo(tipoLivre ? outro.tipo : tipo, subtipoLivre ? outro.subtipo : subtipo, juntos);
    }

    private boolean aceitaParametros(Tipo outro) {
        return outro.parametros.entrySet().stream().allMatch(parametro -> {
            String meu = parametros.get(parametro.getKey());
            return meu == null || meu.equals(parametro.getValue())
                    || parametro.getKey().equals(CHARSET) && meu.equalsIgnoreCase(parametro.getValue());
        });
    }

    /** O Content-Type da resposta: o melhor cruzamento entre o Accept e o que o metodo produz. */
    static Tipo daResposta(List<Tipo> aceitos, List<Tipo> produz) {
        List<Tipo> comuns = cruzar(aceitos, produz, true, false);
        comuns.sort(ESPECIFICO_PRIMEIRO.thenComparing(maiorPeso("q")).thenComparing(maiorPeso("qs")));
        return comuns.get(0);
    }

    private static Comparator<Tipo> maiorPeso(String parametro) {
        return Comparator.<Tipo>comparingDouble(t -> t.peso(parametro)).reversed();
    }

    private double peso(String parametro) {
        try {
            return Float.parseFloat(parametros.getOrDefault(parametro, "1"));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /** Compara dois metodos pelo que produzem para este Accept. */
    static int compararProducao(List<Tipo> produzA, List<Tipo> produzB, List<Tipo> aceitos) {
        Comparator<Tipo> ordem = ESPECIFICO_PRIMEIRO.thenComparing(maiorPeso("q")).thenComparing(maiorPeso("qs"))
                .thenComparing(t -> Integer.valueOf(t.parametros.get(DISTANCIA)));
        List<Tipo> a = cruzar(produzA, aceitos, true, true);
        List<Tipo> b = cruzar(produzB, aceitos, true, true);
        a.sort(ordem);
        b.sort(ordem);
        return comparar(a, b, ordem);
    }

    /** Compara dois metodos pelo que recebem para este Content-Type. */
    static int compararConsumo(List<Tipo> consomeA, List<Tipo> consomeB, Tipo enviado) {
        return comparar(uteis(consomeA, enviado), uteis(consomeB, enviado), ESPECIFICO_PRIMEIRO);
    }

    private static List<Tipo> uteis(List<Tipo> tipos, Tipo enviado) {
        return tipos.size() == 1 ? tipos : tipos.stream().filter(t -> t.combina(enviado)).toList();
    }

    private static int comparar(List<Tipo> a, List<Tipo> b, Comparator<Tipo> ordem) {
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            int resultado = ordem.compare(a.get(i), b.get(i));
            if (resultado != 0) {
                return resultado;
            }
        }
        return Integer.compare(a.size(), b.size());
    }

    boolean concreto() {
        return !tipo.equals(CURINGA) && !subtipo.contains(CURINGA);
    }

    boolean json() {
        return subtipo.endsWith("json");
    }

    boolean xml() {
        return subtipo.endsWith("xml");
    }

    Tipo semCharset() {
        Map<String, String> outros = new LinkedHashMap<>(parametros);
        outros.remove(CHARSET);
        return new Tipo(tipo, subtipo, outros);
    }

    /** O charset de um corpo lido como texto: UTF-8 sem nenhum declarado, e erro com um nome que o Java nao conhece. */
    Charset charsetDeLeitura() {
        String nome = parametros.get(CHARSET);
        return nome == null ? StandardCharsets.UTF_8 : Charset.forName(nome);
    }

    /** O charset declarado, ou nulo quando nao ha nenhum ou quando o Java nao conhece o nome. */
    Charset charset() {
        String nome = parametros.getOrDefault(CHARSET, "").replace("\"", "");
        try {
            return nome.isEmpty() ? null : Charset.forName(nome);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** O Spring e o Tomcat nao aceitam escrever com um charset que o Java nao conhece. */
    Tipo semCharsetDesconhecido() {
        return !parametros.containsKey(CHARSET) || charset() != null ? this : semCharset();
    }

    /** Sem os pesos q e qs, que so servem para escolher. */
    @Override
    public String toString() {
        StringBuilder texto = new StringBuilder(tipo).append('/').append(subtipo);
        parametros.forEach((nome, valor) -> {
            if (!nome.equals("q") && !nome.equals("qs")) {
                texto.append(';').append(nome).append('=').append(valor);
            }
        });
        return texto.toString();
    }
}
