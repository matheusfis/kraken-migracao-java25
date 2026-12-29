package encomendas.api;

import java.io.IOException;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class OrigemServletFilter implements Filter {
    @Override public void init(FilterConfig c) { }
    @Override public void destroy() { }

    @Override
    public void doFilter(ServletRequest q, ServletResponse r, FilterChain cadeia) throws IOException, ServletException {
        HttpServletRequest pedido = (HttpServletRequest) q;
        HttpServletResponse resposta = (HttpServletResponse) r;
        resposta.addHeader("Vary", "Origin");
        resposta.setHeader("X-Frame-Options", "DENY");
        if ("bloqueado".equals(pedido.getHeader("X-Canal"))) {
            resposta.sendError(HttpServletResponse.SC_FORBIDDEN, "Canal bloqueado");
            return;
        }
        cadeia.doFilter(q, r);
    }
}
