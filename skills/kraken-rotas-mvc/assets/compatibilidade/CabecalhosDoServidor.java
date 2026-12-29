package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

/**
 * Regra que o proprio Liberty aplicava, e nao o JAX-RS: resposta com cookie nao podia ficar em cache. Quem entrava com
 * senha recebia um cookie do servidor, entao a regra valia para toda resposta dele, mesmo com o cookie desligado aqui.
 *
 * <p>Fica por fora de todos os filtros do servico, para ver os cookies que eles poem.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
final class CabecalhosDoServidor extends FiltroDeResposta {

    static final String VENCIDO = "Thu, 01 Dec 1994 16:00:00 GMT";

    /** Quem poe e a skill kraken-seguranca, quando a senha do pedido esta certa. */
    private static final String ENTROU_COM_SENHA = "compatibilidade.entrou-com-senha";

    @Override
    boolean valePara(HttpServletRequest pedido) {
        return true;
    }

    @Override
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        completar(pedido, resposta);
    }

    /** A {@link PaginaDeErro} tambem chama: o filtro nao roda quando ninguem tratou o erro. */
    static void completar(HttpServletRequest pedido, HttpServletResponse resposta) {
        if (!resposta.containsHeader(HttpHeaders.SET_COOKIE) && pedido.getAttribute(ENTROU_COM_SENHA) == null) {
            return;
        }
        if (!resposta.containsHeader(HttpHeaders.EXPIRES)) {
            resposta.setHeader(HttpHeaders.EXPIRES, VENCIDO);
        }
        Collection<String> cache = resposta.getHeaders(HttpHeaders.CACHE_CONTROL);
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, semCache(String.join(",", cache)));
    }

    private static String semCache(String declarado) {
        if (declarado.isEmpty()) {
            return "no-cache=\"set-cookie, set-cookie2\"";
        }
        if (declarado.toLowerCase(Locale.ROOT).contains("no-cache")) {
            return declarado;
        }
        List<String> regras = List.of(StringUtils.tokenizeToStringArray(declarado, ","));
        return String.join(", ", regras) + ", no-cache=set-cookie";
    }
}
