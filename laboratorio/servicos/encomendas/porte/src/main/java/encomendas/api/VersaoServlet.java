package encomendas.api;

import java.io.IOException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet(urlPatterns = {"/versao", "/versao/*"})
public class VersaoServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest q, HttpServletResponse r) throws IOException {
        r.setContentType("text/plain");
        r.getWriter().println("versão 5.1.2");
        if (q.getPathInfo() != null) r.getWriter().println(q.getPathInfo());
    }
}
