package agenda.rest;

import agenda.modelo.NegocioException;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Provider
public class ErroGeralMapper implements ExceptionMapper<Exception> {
    private static final Logger LOG = LoggerFactory.getLogger(ErroGeralMapper.class);

    @Override
    public Response toResponse(Exception e) {
        if (e instanceof NegocioException) {
            NegocioException n = (NegocioException) e;
            return Response.status(n.getStatus()).entity(new Erro(n.getCodigo(), n.getMessage())).type(MediaType.APPLICATION_JSON).build();
        }
        if (e instanceof WebApplicationException) {
            int status = ((WebApplicationException) e).getResponse().getStatus();
            return Response.status(status).entity(new Erro("HTTP_" + status, e.getMessage())).type(MediaType.APPLICATION_JSON).build();
        }
        LOG.error("Erro inesperado", e);
        return Response.status(500).entity(new Erro("ERRO_INTERNO", "Tente de novo mais tarde")).type(MediaType.APPLICATION_JSON).build();
    }
}
