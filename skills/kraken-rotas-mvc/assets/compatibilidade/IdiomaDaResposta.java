package exemplo.compatibilidade;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

/** O Liberty mandava Content-Language em toda resposta, com o idioma da maquina. O servico ainda pode trocar. */
@Order(Ordered.HIGHEST_PRECEDENCE)
final class IdiomaDaResposta extends OncePerRequestFilter {

    private final String idioma;

    IdiomaDaResposta(String idioma) {
        this.idioma = idioma;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain segue)
            throws ServletException, IOException {
        resposta.setHeader(HttpHeaders.CONTENT_LANGUAGE, idioma);
        segue.doFilter(pedido, resposta);
    }
}
