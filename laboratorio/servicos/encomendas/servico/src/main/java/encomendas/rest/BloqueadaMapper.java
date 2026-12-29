package encomendas.rest;

import encomendas.servico.EncomendaBloqueada;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class BloqueadaMapper implements ExceptionMapper<EncomendaBloqueada> {
    /** O atendimento mostra o texto da linha de status. */
    private static final Response.StatusType BLOQUEADA = new Response.StatusType() {
        @Override public int getStatusCode() { return 423; }
        @Override public Response.Status.Family getFamily() { return Response.Status.Family.CLIENT_ERROR; }
        @Override public String getReasonPhrase() { return "Encomenda bloqueada"; }
    };

    @Override
    public Response toResponse(EncomendaBloqueada e) {
        return Response.status(BLOQUEADA).entity(e.getMessage()).type("text/plain;charset=ISO-8859-1").build();
    }
}
