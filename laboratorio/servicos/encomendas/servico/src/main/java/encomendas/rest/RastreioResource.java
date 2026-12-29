package encomendas.rest;

import encomendas.modelo.Encomenda;
import encomendas.servico.Encomendas;
import java.net.URI;
import javax.inject.Inject;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.container.AsyncResponse;
import javax.ws.rs.container.Suspended;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.Response;

@Path("rastreio")
public class RastreioResource {
    @Inject private Encomendas encomendas;

    /** Página curta do atendimento, que lembra a última consulta. */
    @GET
    @Path("{codigo}")
    @Produces({"text/plain;charset=UTF-8", "application/json"})
    public String situacao(@PathParam("codigo") String codigo, @Context HttpServletRequest pedido) {
        Encomenda e = encomendas.buscar(Long.parseLong(codigo.trim()));
        HttpSession s = pedido.getSession();
        Object antes = s.getAttribute("ultima");
        s.setAttribute("ultima", codigo);
        return "{\"situacao\":\"" + (e.isEntregue() ? "entregue" : "a caminho") + "\",\"anterior\":" + (antes == null ? null : "\"" + antes + "\"") + "}";
    }

    @GET
    @Path("{codigo}/mapa/{caminho: .+}")
    public Response mapa(@PathParam("codigo") String codigo, @PathParam("caminho") String caminho) {
        return Response.seeOther(URI.create("https://mapas.example.com/" + codigo + "/" + caminho.replace(" ", "+"))).build();
    }

    @GET
    @Path("{codigo}/espera")
    @Produces("application/json")
    public void esperar(@PathParam("codigo") final String codigo, @Suspended final AsyncResponse r) {
        new Thread(() -> {
            try {
                r.resume(encomendas.buscar(Long.parseLong(codigo)).getEventos().get(0));
            } catch (RuntimeException ex) {
                r.resume(ex);
            }
        }).start();
    }
}
