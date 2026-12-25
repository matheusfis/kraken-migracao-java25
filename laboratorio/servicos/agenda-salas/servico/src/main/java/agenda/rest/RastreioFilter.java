package agenda.rest;

import java.util.UUID;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.ext.Provider;

@Provider
public class RastreioFilter implements ContainerRequestFilter, ContainerResponseFilter {
    static final String CABECALHO = "X-Rastreio";

    @Override
    public void filter(ContainerRequestContext pedido) {
        String rastreio = pedido.getHeaderString(CABECALHO);
        if (rastreio == null || rastreio.isEmpty()) {
            rastreio = UUID.randomUUID().toString();
        }
        pedido.setProperty(CABECALHO, rastreio);
        pedido.getHeaders().putSingle(CABECALHO, rastreio);
    }

    @Override
    public void filter(ContainerRequestContext pedido, ContainerResponseContext resposta) {
        Object rastreio = pedido.getProperty(CABECALHO);
        if (rastreio != null) {
            resposta.getHeaders().putSingle(CABECALHO, rastreio);
        }
        resposta.getHeaders().putSingle("Cache-Control", "no-store");
    }
}
