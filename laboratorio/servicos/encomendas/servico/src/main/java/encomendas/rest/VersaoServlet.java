package encomendas.rest;

import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet(urlPatterns = {"/versao", "/versao/*"})
public class VersaoServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest q, HttpServletResponse r) throws IOException {
        r.setContentType("text/plain");
        r.getWriter().println("versão 5.1.2");
        if (q.getPathInfo() != null) r.getWriter().println(q.getPathInfo());
    }
}
