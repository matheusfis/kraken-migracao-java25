package exemplo.compatibilidade;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.PrintWriter;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Faz o papel do ContainerResponseFilter: roda uma vez por resposta, com o status ja decidido e antes de o corpo
 * sair. Nao roda quando ninguem tratou o erro, como no servico antigo.
 *
 * <p>Um HandlerInterceptor nao serve: no postHandle a resposta ja saiu, e ele nao roda em rota que nao existe.
 */
public abstract class FiltroDeResposta extends OncePerRequestFilter {

    private final String chave = getClass().getName() + ".vigiada." + System.identityHashCode(this);

    protected abstract void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta);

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

        void avisar() {
            Runnable pendente = aviso;
            aviso = null;
            if (pendente != null && !isCommitted()) {
                pendente.run();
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
