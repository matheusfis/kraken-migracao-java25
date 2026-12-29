package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Monta enderecos como o {@code UriInfo} e o {@code UriBuilder} montavam: com o servidor do pedido, a mesma codificacao
 * e a mesma ordem dos parametros.
 *
 * <pre>{@code
 * EnderecoDoPedido.semConsulta(pedido).caminho("{id}", id).montar();          // getAbsolutePathBuilder()
 * EnderecoDoPedido.comConsulta(pedido).trocar("pagina", 2).montar();          // getRequestUriBuilder()
 * EnderecoDoPedido.raiz(pedido).caminho("itens/{codigo}", codigo).montar();   // getBaseUriBuilder()
 * }</pre>
 */
public final class EnderecoDoPedido {

    private static final String LIVRES_NO_CAMINHO = "=@/:!$&'(),;~+";
    private static final String LIVRES_NA_CONSULTA = "?/,";
    private static final Pattern BARRAS = Pattern.compile("/{2,}");
    private static final Pattern VARIAVEL = Pattern.compile("\\{\\s*([\\w.-]+)\\s*(?::(?:[^{}]|\\{[^{}]*})*)?}");
    private static final Pattern JA_CODIFICADO = Pattern.compile("%[0-9a-fA-F]{2}");

    private final String servidor;
    private final Map<String, List<String>> consulta = new LinkedHashMap<>();
    private String caminho;

    private EnderecoDoPedido(HttpServletRequest pedido, String caminho) {
        String url = pedido.getRequestURL().toString();
        this.servidor = url.substring(0, url.length() - pedido.getRequestURI().length());
        this.caminho = BARRAS.matcher(caminho).replaceAll("/");
    }

    /** O endereco de outro sistema, para o {@link AlvoComoAntes}. */
    EnderecoDoPedido(URI endereco) {
        this.servidor = endereco.getScheme() + "://" + endereco.getRawAuthority();
        this.caminho = completar(BARRAS.matcher(endereco.getRawPath()).replaceAll("/"), LIVRES_NO_CAMINHO);
        lerConsulta(endereco.getRawQuery());
    }

    EnderecoDoPedido(EnderecoDoPedido outro) {
        this.servidor = outro.servidor;
        this.caminho = outro.caminho;
        outro.consulta.forEach((nome, valores) -> consulta.put(nome, new ArrayList<>(valores)));
    }

    /** O endereco do pedido, sem o que vem depois do "?". */
    public static EnderecoDoPedido semConsulta(HttpServletRequest pedido) {
        return new EnderecoDoPedido(pedido, pedido.getRequestURI());
    }

    /** O que {@code UriInfo.getRequestUri()} devolvia: o endereco inteiro, com os parametros na ordem em que vieram. */
    public static String recebido(HttpServletRequest pedido) {
        String texto = pedido.getQueryString();
        return semConsulta(pedido).montar() + (texto == null || texto.isEmpty() ? "" : "?" + texto);
    }

    /** O endereco inteiro, para trocar ou acrescentar parametro. Os de mesmo nome ficam juntos, como antes. */
    public static EnderecoDoPedido comConsulta(HttpServletRequest pedido) {
        EnderecoDoPedido endereco = semConsulta(pedido);
        endereco.lerConsulta(pedido.getQueryString());
        return endereco;
    }

    private void lerConsulta(String texto) {
        for (String par : texto == null || texto.isEmpty() ? new String[0] : texto.split("&")) {
            int igual = par.indexOf('=');
            String nome = Textos.decodificar(igual == -1 ? par : par.substring(0, igual), StandardCharsets.UTF_8, true);
            valores(nome).add(igual == -1 ? "" : par.substring(igual + 1).replace('+', ' '));
        }
    }

    /**
     * O que {@code UriInfo.getPath()} devolvia: o caminho depois do valor do {@link ContratoLegado}, ja
     * decodificado e sem a barra do comeco. Para "/servico/api/itens/a%20b", da "itens/a b".
     */
    public static String relativo(HttpServletRequest pedido) {
        String cru = pedido.getRequestURI().substring(base(pedido).length());
        int inicio = 0;
        while (inicio < cru.length() && cru.charAt(inicio) == '/') {
            inicio++;
        }
        return inicio == cru.length() ? "/" : Textos.decodificar(cru.substring(inicio), StandardCharsets.UTF_8, false);
    }

    /** O comeco dos enderecos das rotas: o servidor, o contexto e o valor do {@link ContratoLegado}. */
    public static EnderecoDoPedido raiz(HttpServletRequest pedido) {
        return new EnderecoDoPedido(pedido, base(pedido) + "/");
    }

    /** Um filtro de servlet roda antes da escolha da rota, e ali so da para saber qual e a aplicacao. */
    private static String base(HttpServletRequest pedido) {
        String daRota = RotasComoAntes.base(pedido);
        return daRota != null ? daRota
                : pedido.getContextPath() + Objects.toString(RotasComoAntes.aplicacaoDo(pedido), "");
    }

    /**
     * O mesmo que {@code .path(modelo)} seguido de {@code .build(valores)}.
     *
     * @param modelo o que entra depois do caminho atual, como "{id}/itens" ou um texto pronto
     * @param valores o valor de cada variavel do modelo, na ordem em que ela aparece. Uma barra dentro deles vira %2F
     * @throws IllegalArgumentException quando falta o valor de uma variavel
     */
    public EnderecoDoPedido caminho(String modelo, Object... valores) {
        String junto = modelo.isEmpty() ? caminho : BARRAS.matcher(caminho + "/" + modelo).replaceAll("/");
        Map<String, String> lidos = new HashMap<>();
        StringBuilder pronto = new StringBuilder();
        Matcher variavel = VARIAVEL.matcher(junto);
        int inicio = 0;
        while (variavel.find()) {
            if (!lidos.containsKey(variavel.group(1))) {
                if (lidos.size() == valores.length) {
                    throw new IllegalArgumentException("Falta o valor de " + variavel.group());
                }
                lidos.put(variavel.group(1), codificar(valores[lidos.size()].toString(), LIVRES_NO_CAMINHO)
                        .replace("/", "%2F"));
            }
            pronto.append(completar(junto.substring(inicio, variavel.start()), LIVRES_NO_CAMINHO));
            pronto.append(lidos.get(variavel.group(1)));
            inicio = variavel.end();
        }
        caminho = pronto.append(completar(junto.substring(inicio), LIVRES_NO_CAMINHO)).toString();
        return this;
    }

    EnderecoDoPedido semBarraRepetida() {
        caminho = BARRAS.matcher(caminho).replaceAll("/");
        return this;
    }

    /** O mesmo que {@code replaceQueryParam}: o parametro fica no lugar em que estava. Sem valores, ele sai. */
    public EnderecoDoPedido trocar(String nome, Object... valores) {
        if (valores == null || valores.length == 0) {
            consulta.remove(nome);
            return this;
        }
        valores(nome).clear();
        return acrescentar(nome, valores);
    }

    /** O mesmo que {@code queryParam}: o valor entra depois dos que ja existiam com o mesmo nome. */
    public EnderecoDoPedido acrescentar(String nome, Object... valores) {
        Stream.of(valores).forEach(valor -> valores(nome).add(valor.toString()));
        return this;
    }

    /** @throws IllegalArgumentException com um texto que nao cabe em um endereco, como "{a}" em um parametro */
    public URI montar() {
        StringJoiner pares = new StringJoiner("&", "?", "").setEmptyValue("");
        consulta.forEach((nome, valores) -> valores.forEach(valor -> {
            if (VARIAVEL.matcher(valor).find()) {
                throw new IllegalArgumentException("Falta o valor de " + valor);
            }
            String texto = nome.replace(" ", "%20");
            pares.add(valor.isEmpty() ? texto : texto + "=" + completar(valor, LIVRES_NA_CONSULTA));
        }));
        return URI.create(servidor + caminho + pares);
    }

    private List<String> valores(String nome) {
        return consulta.computeIfAbsent(nome, novo -> new ArrayList<>());
    }

    /** Codifica o que falta e deixa como esta o que ja veio com %XX. */
    private static String completar(String texto, String livres) {
        StringBuilder pronto = new StringBuilder();
        Matcher codificado = JA_CODIFICADO.matcher(texto);
        int inicio = 0;
        while (codificado.find()) {
            pronto.append(codificar(texto.substring(inicio, codificado.start()), livres)).append(codificado.group());
            inicio = codificado.end();
        }
        return pronto.append(codificar(texto.substring(inicio), livres)).toString();
    }

    private static String codificar(String texto, String livres) {
        StringBuilder pronto = new StringBuilder();
        boolean noCaminho = livres.equals(LIVRES_NO_CAMINHO);
        texto.codePoints().mapToObj(Character::toString).forEach(letra -> {
            if (livres.contains(letra)) {
                pronto.append(letra);
            } else {
                pronto.append(noCaminho && letra.equals(" ") ? "%20"
                        : URLEncoder.encode(letra, StandardCharsets.UTF_8));
            }
        });
        return pronto.toString();
    }
}
