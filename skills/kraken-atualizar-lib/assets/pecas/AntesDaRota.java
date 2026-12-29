package TROCAR.pelo.pacote.da.lib;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

/**
 * Faz o papel do ContainerRequestFilter sem @PreMatching: age so depois que uma rota do servico foi escolhida. Endereco que nao
 * existe, verbo errado, Accept e tipo de corpo recusados saem sem passar por aqui, como no JAX-RS.
 *
 * <p>Um interceptador do Spring tambem roda na busca de arquivo estatico e quando o pedido volta por /error. Sem a conferencia de
 * naRota, um 404 ou um 405 viraria a recusa da lib. O MockMvc nao faz a volta por /error: prove em porta de verdade.
 */
public abstract class AntesDaRota implements AsyncHandlerInterceptor {

    /** Devolve null para o pedido seguir, ou a resposta que sai no lugar da rota, como no abortWith. */
    protected abstract ResponseEntity<String> antes(HttpServletRequest pedido, HttpServletResponse resposta);

    /**
     * Limpa o que ficou na thread. Roda sempre que o antes rodou, tambem em erro e em recusa. Se um NaResposta da lib usa esse dado,
     * limpe no aoTerminar dele, e nao aqui: resposta sem corpo so passa por ele depois deste ponto.
     */
    protected void depois() {
    }

    /** O getHeaderString do JAX-RS: junta com virgula o cabecalho que chega em mais de uma linha. Null quando ele nao veio. */
    protected static String cabecalho(HttpServletRequest pedido, String nome) {
        List<String> linhas = Collections.list(pedido.getHeaders(nome));
        return linhas.isEmpty() ? null : String.join(",", linhas);
    }

    @Override
    public final boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) throws IOException {
        if (!naRota(pedido, rota)) {
            return true;
        }
        boolean segue = false;
        try {
            ResponseEntity<String> recusa = antes(pedido, resposta);
            segue = recusa == null;
            if (!segue) {
                escrever(recusa, resposta);
            }
        } finally {
            if (!segue) {
                depois();
            }
        }
        return segue;
    }

    @Override
    public final void afterCompletion(HttpServletRequest pedido, HttpServletResponse resposta, Object rota, Exception erro) {
        if (naRota(pedido, rota)) {
            depois();
        }
    }

    @Override
    public final void afterConcurrentHandlingStarted(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
        depois();
    }

    private static boolean naRota(HttpServletRequest pedido, Object rota) {
        return rota instanceof HandlerMethod && pedido.getDispatcherType() == DispatcherType.REQUEST;
    }

    private static void escrever(ResponseEntity<String> recusa, HttpServletResponse resposta) throws IOException {
        resposta.setStatus(recusa.getStatusCode().value());
        recusa.getHeaders().forEach((nome, valores) -> valores.forEach(v -> resposta.addHeader(nome, v)));
        if (recusa.getBody() != null) {
            resposta.getOutputStream().write(recusa.getBody().getBytes(StandardCharsets.UTF_8));
        }
    }
}
