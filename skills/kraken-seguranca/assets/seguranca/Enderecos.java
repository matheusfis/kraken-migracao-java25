package exemplo.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriUtils;

/**
 * As formas de ler o endereco e o verbo de um pedido. A rota e escolhida pelo texto cru, e o servidor confere a regra
 * no texto ja limpo. Quem escreve "//", "%61" ou ";x=1" no meio do caminho nao pode chegar na rota sem passar pela
 * regra: por isso as leituras valem todas, e o pedido precisa atender a regra de cada uma.
 */
final class Enderecos {

    private Enderecos() {
    }

    static Set<String> leituras(HttpServletRequest pedido) {
        String doServidor = pedido.getServletPath() + (pedido.getPathInfo() == null ? "" : pedido.getPathInfo());
        String cru = pedido.getRequestURI();
        if (cru.startsWith(pedido.getContextPath())) {
            cru = cru.substring(pedido.getContextPath().length());
        }
        Set<String> leituras = new LinkedHashSet<>();
        leituras.add(limpo(doServidor));
        leituras.add(limpo(decodificado(cru.replaceFirst(";.*", ""))));
        leituras.add(limpo(semMatriz(cru)));
        leituras.add(limpo(decodificado(semMatriz(cru))));
        leituras.add(limpo(StringUtils.cleanPath(decodificado(semMatriz(cru)))));
        return leituras;
    }

    /** O verbo que o motor de rotas usa no lugar do verdadeiro, quando o pedido manda um. */
    static Set<String> verbosTrocados(HttpServletRequest pedido) {
        Set<String> verbos = new LinkedHashSet<>(Collections.list(pedido.getHeaders("X-HTTP-Method-Override")));
        if (pedido.getQueryString() != null) {
            for (String par : pedido.getQueryString().split("&")) {
                if (par.startsWith("_method=")) {
                    verbos.add(decodificado(par.substring("_method=".length())));
                }
            }
        }
        return verbos;
    }

    private static String semMatriz(String caminho) {
        return caminho.replaceAll(";[^/]*", "");
    }

    private static String limpo(String caminho) {
        return ("/" + caminho).replaceAll("/{2,}", "/");
    }

    private static String decodificado(String texto) {
        try {
            return UriUtils.decode(texto, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return texto;
        }
    }
}
