package encomendas.rest;

import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.container.PreMatching;
import javax.ws.rs.ext.Provider;

/** Os coletores antigos só sabem mandar GET e POST. */
@Provider
@PreMatching
public class VerboFilter implements ContainerRequestFilter {
    @Override
    public void filter(ContainerRequestContext c) {
        String v = c.getHeaderString("X-HTTP-Method-Override");
        if (v != null && "POST".equals(c.getMethod())) c.setMethod(v.toUpperCase());
    }
}
