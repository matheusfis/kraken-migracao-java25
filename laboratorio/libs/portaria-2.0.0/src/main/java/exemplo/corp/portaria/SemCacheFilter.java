package exemplo.corp.portaria;

import java.io.IOException;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

/** Toda resposta sai com Cache-Control: no-store, tambem 404 e 405, e o valor que a rota escrever nao vale: era o putSingle da versao 1. */
public class SemCacheFilter extends OncePerRequestFilter {

    private static final String CACHE = "Cache-Control";

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain resto) throws ServletException, IOException {
        resposta.setHeader(CACHE, "no-store");
        resto.doFilter(pedido, new HttpServletResponseWrapper(resposta) {
            @Override
            public void setHeader(String nome, String valor) {
                if (!CACHE.equalsIgnoreCase(nome)) {
                    super.setHeader(nome, valor);
                }
            }

            @Override
            public void addHeader(String nome, String valor) {
                if (!CACHE.equalsIgnoreCase(nome)) {
                    super.addHeader(nome, valor);
                }
            }
        });
    }
}
