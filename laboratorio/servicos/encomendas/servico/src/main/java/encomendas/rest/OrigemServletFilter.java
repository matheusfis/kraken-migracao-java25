package encomendas.rest;

import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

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
