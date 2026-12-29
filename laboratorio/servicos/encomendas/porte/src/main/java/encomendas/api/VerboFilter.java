package encomendas.api;

import encomendas.compatibilidade.CabecalhoDoPedido;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Os coletores antigos só sabem mandar GET e POST. */
public class VerboFilter extends HttpFilter {
    @Override
    protected void doFilter(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia) throws IOException, ServletException {
        String verbo = CabecalhoDoPedido.texto(pedido, "X-HTTP-Method-Override");
        if (verbo == null || !"POST".equals(pedido.getMethod())) {
            cadeia.doFilter(pedido, resposta);
            return;
        }
        String novo = verbo.toUpperCase();
        cadeia.doFilter(new HttpServletRequestWrapper(pedido) {
            @Override
            public String getMethod() {
                return novo;
            }
        }, resposta);
    }
}
