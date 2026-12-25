package exemplo.corp.rastreio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URI;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import org.glassfish.jersey.internal.MapPropertiesDelegate;
import org.glassfish.jersey.server.ApplicationHandler;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.ContainerResponse;
import org.glassfish.jersey.server.ResourceConfig;
import org.junit.Test;

/** O que a lib faz em um servico, em sucesso, em 404 e em erro. A versao nova repete estas verificacoes. */
public class RastreioNoServicoTest {

    @Path("/contas")
    public static class Contas {
        @GET
        public String atual() {
            return Rastreio.atual() + " " + Rastreio.paraLog();
        }

        @GET
        @Path("/erro")
        public String erro() {
            throw new IllegalStateException("falhou");
        }
    }

    public static class Erros implements ExceptionMapper<IllegalStateException> {
        @Override
        public Response toResponse(IllegalStateException e) {
            return Response.status(500).entity(e.getMessage()).build();
        }
    }

    private final ApplicationHandler servico = new ApplicationHandler(new ResourceConfig(Contas.class, Erros.class, RastreioFilter.class));

    private ContainerResponse chamar(String caminho, String rastreio) throws Exception {
        ContainerRequest pedido = new ContainerRequest(URI.create("http://x/"), URI.create("http://x/" + caminho), "GET", null, new MapPropertiesDelegate());
        if (rastreio != null) {
            pedido.header("X-Rastreio", rastreio);
        }
        return servico.apply(pedido).get();
    }

    @Test
    public void devolveOCodigoRecebido() throws Exception {
        ContainerResponse r = chamar("contas", " abcd-1234-wxyz ");
        assertEquals("abcd-1234-wxyz", r.getHeaderString("X-Rastreio"));
        assertEquals("abcd-1234-wxyz abcd...wxyz", r.getEntity());
    }

    @Test
    public void criaUmCodigoQuandoNaoVem() throws Exception {
        assertEquals(36, chamar("contas", null).getHeaderString("X-Rastreio").length());
        assertEquals(36, chamar("contas", "  ").getHeaderString("X-Rastreio").length());
    }

    @Test
    public void rotaQueNaoExisteSaiSemOCabecalho() throws Exception {
        ContainerResponse r = chamar("nada", "abcd-1234-wxyz");
        assertEquals(404, r.getStatus());
        assertNull(r.getHeaderString("X-Rastreio"));
    }

    @Test
    public void erroLevaOCabecalhoELimpaAThread() throws Exception {
        ContainerResponse r = chamar("contas/erro", "abcd-1234-wxyz");
        assertEquals(500, r.getStatus());
        assertEquals("abcd-1234-wxyz", r.getHeaderString("X-Rastreio"));
        assertTrue(Rastreio.atual() == null);
    }
}
