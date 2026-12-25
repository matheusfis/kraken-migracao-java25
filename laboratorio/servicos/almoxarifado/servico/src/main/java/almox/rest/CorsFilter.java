package almox.rest;

import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.ext.Provider;

@Provider
public class CorsFilter implements ContainerResponseFilter {
    @Override
    public void filter(ContainerRequestContext pedido, ContainerResponseContext resposta) {
        String origem = pedido.getHeaderString("Origin");
        if (origem != null && origem.endsWith(".exemplo.local")) {
            resposta.getHeaders().putSingle("Access-Control-Allow-Origin", origem);
            resposta.getHeaders().putSingle("Access-Control-Expose-Headers", "X-Total, Link, ETag");
            resposta.getHeaders().add("Vary", "Origin");
        }
    }
}
