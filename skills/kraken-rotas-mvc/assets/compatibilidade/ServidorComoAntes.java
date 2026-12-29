package exemplo.compatibilidade;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.web.error.ErrorPage;
import org.springframework.boot.web.error.ErrorPageRegistrar;

/**
 * O que era do servidor, e nao do JAX-RS: o que um filtro, um servlet ou uma rota le direto do pedido e escreve direto
 * na resposta. Fica antes dos filtros do servico, que recebem o pedido e a resposta ja com as regras do Liberty.
 */
final class ServidorComoAntes implements Filter {

    private final List<ErrorPage> paginas = new ArrayList<>();
    private final String paginaDaCamada;

    /**
     * @param declaradas as paginas de erro do servico, que antes ficavam no web.xml
     * @param paginaDaCamada o endereco da {@link PaginaDeErro}, que nao conta como pagina do servico
     */
    ServidorComoAntes(Iterable<ErrorPageRegistrar> declaradas, String paginaDaCamada) {
        declaradas.forEach(cada -> cada.registerErrorPages(novas -> paginas.addAll(List.of(novas))));
        this.paginaDaCamada = paginaDaCamada;
    }

    @Override
    public void doFilter(ServletRequest pedido, ServletResponse resposta, FilterChain segue)
            throws IOException, ServletException {
        PedidoDoServidor visto = new PedidoDoServidor((HttpServletRequest) pedido);
        HttpServletResponse saida = new RespostaDoServidor((HttpServletResponse) resposta, visto, this::temPagina);
        if (!visto.getContextPath().isEmpty() && visto.getRequestURI().equals(visto.getContextPath())) {
            // "/app" sem a barra: o servidor respondia sozinho, antes de qualquer filtro do servico
            String consulta = visto.getQueryString() == null ? "" : "?" + visto.getQueryString();
            saida.sendRedirect(visto.getRequestURI() + "/" + consulta);
            return;
        }
        segue.doFilter(visto, saida);
    }

    private boolean temPagina(int status) {
        return paginas.stream().anyMatch(pagina -> pagina.isGlobal() ? !paginaDaCamada.equals(pagina.getPath())
                : pagina.getStatusCode() == status);
    }
}
