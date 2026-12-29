package exemplo.compatibilidade;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.http.ResponseEntity;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Faz o papel do ContainerResponseFilter: roda uma vez por resposta, com o status ja decidido e antes de o corpo
 * sair. Nao roda quando ninguem tratou o erro, como no servico antigo.
 *
 * <p>Um HandlerInterceptor nao serve: no postHandle a resposta ja saiu, e ele nao roda em rota que nao existe.
 */
public abstract class FiltroDeResposta extends OncePerRequestFilter {

    private static final String DO_PEDIDO = FiltroDeResposta.class.getName();

    private final String chave = getClass().getName() + ".vigiada." + System.identityHashCode(this);

    /** Le e muda o status e os cabecalhos. Quando roda, o corpo ja esta escolhido e ainda nao saiu. */
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        // quem so troca o corpo nao precisa deste
    }

    /**
     * No lugar de {@code getEntity}, {@code setEntity} e da troca do Content-Type. Recebe a resposta inteira antes de
     * o corpo virar bytes e devolve a que deve sair. Roda antes do {@link #aoResponder} de todos os filtros.
     *
     * <p>O tipo da rota ja vem nos cabecalhos quando ha corpo. Corpo posto em resposta que nao tinha nenhum sai como
     * {@code application/octet-stream} se o filtro nao disser o tipo, e nesse tipo um objeto e erro 500, como antes.
     */
    protected ResponseEntity<?> trocar(HttpServletRequest pedido, ResponseEntity<?> resposta) {
        return resposta;
    }

    /** O mesmo que {@code setEntity(corpo)}: o status, os cabecalhos e o tipo ficam. */
    protected static ResponseEntity<?> comCorpo(ResponseEntity<?> resposta, Object corpo) {
        return ResponseEntity.status(resposta.getStatusCode()).headers(resposta.getHeaders()).body(corpo);
    }

    /** O ultimo filtro a receber o pedido e o primeiro a ver a resposta, como antes com o {@code @Priority}. */
    static ResponseEntity<?> trocada(HttpServletRequest pedido, ResponseEntity<?> resposta) {
        ResponseEntity<?> atual = resposta;
        for (FiltroDeResposta filtro : doPedido(pedido).reversed()) {
            atual = filtro.valePara(pedido) ? filtro.trocar(pedido, atual) : atual;
        }
        return atual;
    }

    @SuppressWarnings("unchecked")
    private static List<FiltroDeResposta> doPedido(HttpServletRequest pedido) {
        Object filtros = pedido.getAttribute(DO_PEDIDO);
        return filtros == null ? List.of() : (List<FiltroDeResposta>) filtros;
    }

    /** A resposta que sai mais tarde (DeferredResult) volta por aqui para ser avisada. */
    @Override
    protected final boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected final void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain segue)
            throws ServletException, IOException {
        Vigiada vigiada = (Vigiada) pedido.getAttribute(chave);
        if (vigiada == null) {
            vigiada = new Vigiada(resposta, () -> avisarSeCabe(pedido, resposta));
            pedido.setAttribute(chave, vigiada);
            pedido.setAttribute(DO_PEDIDO, Stream.concat(doPedido(pedido).stream(), Stream.of(this)).toList());
            segue.doFilter(pedido, vigiada);
        } else {
            segue.doFilter(pedido, resposta);
        }
        if (!isAsyncStarted(pedido)) {
            vigiada.avisar();
        }
    }

    private void avisarSeCabe(HttpServletRequest pedido, HttpServletResponse resposta) {
        if (valePara(pedido)) {
            aoResponder(pedido, resposta);
        }
    }

    /**
     * O ContainerResponseFilter so via os enderecos da aplicacao JAX-RS. Fora dela, quem respondia era o servidor. Ele
     * tambem nao rodava quando a rota escrevia direto na resposta ou redirecionava.
     */
    boolean valePara(HttpServletRequest pedido) {
        RespostaNaRota rota = RespostaNaRota.de(pedido);
        return RotasComoAntes.dentroDoContrato(pedido) && (rota == null || !rota.respondeu());
    }

    private static final class Vigiada extends HttpServletResponseWrapper {

        private Runnable aviso;

        Vigiada(HttpServletResponse original, Runnable aviso) {
            super(original);
            this.aviso = aviso;
        }

        /** Se o filtro falha, ele roda de novo na resposta do erro, e o segundo erro vira 500, como antes. */
        void avisar() {
            Runnable pendente = aviso;
            aviso = null;
            if (pendente != null && !isCommitted()) {
                boolean rodou = false;
                try {
                    pendente.run();
                    rodou = true;
                } finally {
                    aviso = rodou ? null : pendente;
                }
            }
        }

        @Override
        public ServletOutputStream getOutputStream() throws IOException {
            avisar();
            return super.getOutputStream();
        }

        @Override
        public PrintWriter getWriter() throws IOException {
            avisar();
            return super.getWriter();
        }

        @Override
        public void flushBuffer() throws IOException {
            avisar();
            super.flushBuffer();
        }

        @Override
        public void sendRedirect(String endereco) throws IOException {
            avisar();
            super.sendRedirect(endereco);
        }
    }
}
