package encomendas.rest;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.Provider;

/** Só parceiro cadastrado grava. */
@Provider
@Parceiro
public class ParceiroFilter implements ContainerRequestFilter {
    private static final List<String> PARCEIROS = Arrays.asList("loja-azul", "loja-verde");

    @Override
    public void filter(ContainerRequestContext c) throws IOException {
        String p = c.getHeaderString("X-Parceiro");
        if (p == null) c.abortWith(Response.status(401).header("WWW-Authenticate", "Parceiro realm=\"encomendas\"").build());
        else if (!PARCEIROS.contains(p)) c.abortWith(Response.status(403).entity("parceiro não cadastrado: " + p).type("text/plain").build());
    }
}
