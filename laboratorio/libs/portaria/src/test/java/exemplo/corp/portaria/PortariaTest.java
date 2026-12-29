package exemplo.corp.portaria;

import static org.junit.Assert.assertEquals;

import java.net.URI;

import javax.ws.rs.GET;
import javax.ws.rs.Path;

import org.glassfish.jersey.internal.MapPropertiesDelegate;
import org.glassfish.jersey.server.ApplicationHandler;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.ContainerResponse;
import org.glassfish.jersey.server.ResourceConfig;
import org.junit.Test;

public class PortariaTest {

    @Path("/contas")
    public static class Contas {
        @GET
        public String canal() {
            return Canal.atual();
        }

        @GET
        @Path("/saldo")
        public String saldo() {
            throw new RegraException("SALDO", "Saldo indisponível");
        }
    }

    private final ApplicationHandler servico = new ApplicationHandler(
            new ResourceConfig(Contas.class, CanalFilter.class, RespostaFilter.class, RegraMapper.class));

    private ContainerResponse chamar(String caminho, String canal) throws Exception {
        ContainerRequest pedido = new ContainerRequest(URI.create("http://x/"), URI.create("http://x/" + caminho), "GET", null, new MapPropertiesDelegate());
        if (canal != null) {
            pedido.header("X-Canal", canal);
        }
        return servico.apply(pedido).get();
    }

    @Test
    public void canalPermitidoPassa() throws Exception {
        ContainerResponse r = chamar("contas", "app");
        assertEquals(200, r.getStatus());
        assertEquals("APP", r.getEntity());
    }

    @Test
    public void canalDesconhecidoNaoPassa() throws Exception {
        assertEquals(403, chamar("contas", "FAX").getStatus());
    }

    @Test
    public void regraRecusada() throws Exception {
        assertEquals(422, chamar("contas/saldo", "WEB").getStatus());
    }
}
