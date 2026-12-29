package TROCAR.pelo.pacote.da.lib;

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
 * Faz o papel do ContainerResponseFilter: roda uma vez por resposta, com o status ja decidido e com os cabecalhos que a rota escreveu,
 * antes de o corpo sair. Vale tambem para 404, 405, 406 e 415, e nao roda no erro que ninguem tratou, como no JAX-RS.
 *
 * <p>setHeader troca o valor que a rota pos, como o putSingle. addHeader soma, como o add. Um filtro que escreve antes de chamar o
 * resto da corrente perde para a rota, e o postHandle de um interceptador chega quando a resposta ja saiu.
 */
public abstract class NaResposta extends OncePerRequestFilter {

    private final String chave = getClass().getName() + ".vigiada." + System.identityHashCode(this);

    protected abstract void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta);

    /** Limpa o que ficou na thread, depois de tudo. Roda sempre, tambem em erro. */
    protected void aoTerminar() {
    }

    /** No servidor antigo, o filtro so via os enderecos da aplicacao JAX-RS. Restrinja aqui se o servico tem outros. */
    protected boolean valePara(HttpServletRequest pedido) {
        return true;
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
            vigiada = new Vigiada(resposta, () -> {
                if (valePara(pedido)) {
                    aoResponder(pedido, resposta);
                }
            });
            pedido.setAttribute(chave, vigiada);
        }
        try {
            segue.doFilter(pedido, resposta == vigiada.original ? vigiada : resposta);
            if (!isAsyncStarted(pedido)) {
                vigiada.avisar();
            }
        } finally {
            aoTerminar();
        }
    }

    private static final class Vigiada extends HttpServletResponseWrapper {

        private final HttpServletResponse original;
        private Runnable aviso;

        Vigiada(HttpServletResponse original, Runnable aviso) {
            super(original);
            this.original = original;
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

        /** Depois do sendError, o Tomcat ignora cabecalho novo. */
        @Override
        public void sendError(int status) throws IOException {
            setStatus(status);
            avisar();
            super.sendError(status);
        }

        @Override
        public void sendError(int status, String mensagem) throws IOException {
            setStatus(status);
            avisar();
            super.sendError(status, mensagem);
        }

        @Override
        public void sendRedirect(String endereco) throws IOException {
            avisar();
            super.sendRedirect(endereco);
        }
    }
}
