package exemplo.compatibilidade;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.web.util.UriUtils;

/**
 * Modelo de endereco, como "/{id}/itens", comparado com o texto cru do pedido.
 *
 * <p>E a mesma regra do URITemplate do Liberty 17: "%73imulacoes" nao vale por "simulacoes", e uma variavel int ou
 * long so aceita digitos, sem que ninguem declare isso na rota.
 */
final class Endereco implements Comparable<Endereco> {

    /** Chave do pedaco do caminho que sobrou depois do modelo. */
    static final String RESTO = "";

    private static final String INTEIRO = "\\-?[0-9]+";
    private static final String DECIMAL = "[-+]?[0-9]*\\.?[0-9]+([eE][-+]?[0-9]+)?";
    private static final Map<Class<?>, String> REGRA_DO_TIPO = Map.of(
            int.class, INTEIRO,
            short.class, INTEIRO,
            long.class, INTEIRO,
            float.class, DECIMAL,
            double.class, DECIMAL);
    private static final Pattern VARIAVEL = Pattern.compile("(\\w[-\\w\\.]*[ ]*)(\\:(.+))?");
    private static final Pattern ESPECIAL = Pattern.compile("[.*+$()]");

    private final String modelo;
    private final List<String> variaveis = new ArrayList<>();
    private final Pattern regex;
    private int letrasFixas;
    private int comRegra;

    /** @param tipos o tipo Java de cada variavel do metodo */
    Endereco(String modelo, Map<String, Class<?>> tipos) {
        this.modelo = modelo.startsWith("/") ? modelo : "/" + modelo;
        StringBuilder corpo = new StringBuilder();
        int inicio = 0;
        while (inicio < this.modelo.length()) {
            boolean chave = this.modelo.charAt(inicio) == '{';
            int fim = chave ? depoisDaChave(inicio) : antesDaChave(inicio);
            String pedaco = this.modelo.substring(inicio, fim);
            corpo.append(chave ? variavel(pedaco, tipos) : fixo(pedaco));
            inicio = fim;
        }
        if (corpo.charAt(corpo.length() - 1) == '/') {
            corpo.deleteCharAt(corpo.length() - 1);
        }
        this.regex = Pattern.compile(corpo + "(/.*)?");
    }

    private int antesDaChave(int inicio) {
        int chave = modelo.indexOf('{', inicio);
        return chave == -1 ? modelo.length() : chave;
    }

    private int depoisDaChave(int inicio) {
        int nivel = 0;
        for (int i = inicio; i < modelo.length(); i++) {
            if (modelo.charAt(i) == '{') {
                nivel++;
            } else if (modelo.charAt(i) == '}' && --nivel == 0) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException("Falta fechar a chave em " + modelo);
    }

    private String variavel(String pedaco, Map<String, Class<?>> tipos) {
        Matcher partes = VARIAVEL.matcher(pedaco.substring(1, pedaco.length() - 1).trim());
        if (!partes.matches()) {
            throw new IllegalArgumentException("Variavel invalida em " + modelo);
        }
        String nome = partes.group(1).trim();
        String regra = partes.group(3) == null ? regraDoTipo(tipos.get(nome)) : partes.group(3).trim();
        variaveis.add(nome);
        if (regra == null) {
            return "([^/]+?)";
        }
        comRegra++;
        return "(" + regra + ")";
    }

    private static String regraDoTipo(Class<?> tipo) {
        return tipo == null ? null : REGRA_DO_TIPO.get(tipo);
    }

    private String fixo(String pedaco) {
        String cru = UriUtils.encodePath(pedaco, StandardCharsets.UTF_8).replaceAll("%25([0-9a-fA-F]{2})", "%$1");
        String protegido = ESPECIAL.matcher(cru).replaceAll("\\\\$0");
        letrasFixas += protegido.length();
        return protegido;
    }

    /** Os valores crus das variaveis e o {@link #RESTO}, ou nulo quando o caminho nao casa. */
    Map<String, String> casar(String caminho) {
        Matcher achado = regex.matcher(caminho);
        boolean soMatriz = modelo.equals("/") && caminho.startsWith("/;");
        if (achado.matches() && !soMatriz) {
            return valores(achado);
        }
        if (!caminho.contains(";")) {
            return null;
        }
        Matcher semMatriz = regex.matcher(semMatrizNosPedacosFixos(caminho));
        return semMatriz.matches() ? valores(semMatriz) : null;
    }

    /** "/itens;cor=azul/12" casa com "/itens/{id}": o pedaco fixo perde a matriz, e o da variavel fica como veio. */
    private String semMatrizNosPedacosFixos(String caminho) {
        List<String> doModelo = pedacos(modelo);
        StringBuilder limpo = new StringBuilder();
        List<String> doPedido = pedacos(caminho);
        for (int i = 0; i < doPedido.size(); i++) {
            boolean fixo = i < doModelo.size() && !Textos.semMatriz(doModelo.get(i)).contains("{");
            String pedaco = fixo ? Textos.semMatriz(doPedido.get(i)) : doPedido.get(i);
            if (!pedaco.isEmpty()) {
                limpo.append('/').append(pedaco);
            }
        }
        return limpo.isEmpty() ? "/" : limpo.toString();
    }

    private static List<String> pedacos(String caminho) {
        return Stream.of(caminho.split("/")).filter(pedaco -> !pedaco.isEmpty()).toList();
    }

    /** Um grupo dentro da regra da variavel desloca os seguintes, como acontecia no servico antigo. */
    private Map<String, String> valores(Matcher achado) {
        Map<String, String> valores = new HashMap<>();
        int grupos = achado.groupCount();
        int grupo = 1;
        for (String nome : variaveis) {
            String valor = achado.group(grupo++);
            while (pulaGrupo(valor, grupo - 1, grupos) && grupo <= grupos) {
                valor = achado.group(grupo++);
            }
            valores.put(nome, valor);
        }
        String resto = grupo > grupos ? "/" : achado.group(grupos);
        valores.put(RESTO, resto == null || resto.startsWith("/;") ? "/" : resto);
        return valores;
    }

    private boolean pulaGrupo(String valor, int grupo, int grupos) {
        boolean vazio = valor == null || valor.isEmpty() && grupo + 1 < grupos;
        return vazio && variaveis.size() + 1 < grupos;
    }

    /** Primeiro o modelo com mais letras fixas, depois o que tem mais variaveis, depois o com mais regras. */
    @Override
    public int compareTo(Endereco outro) {
        int resultado = Integer.compare(outro.letrasFixas, letrasFixas);
        if (resultado == 0) {
            resultado = Integer.compare(outro.variaveis.size(), variaveis.size());
        }
        if (resultado == 0) {
            resultado = Integer.compare(outro.comRegra, comRegra);
        }
        return resultado != 0 ? resultado : regex.pattern().compareTo(outro.regex.pattern());
    }

    @Override
    public boolean equals(Object outro) {
        return outro instanceof Endereco e && compareTo(e) == 0;
    }

    @Override
    public int hashCode() {
        return regex.pattern().hashCode();
    }
}
