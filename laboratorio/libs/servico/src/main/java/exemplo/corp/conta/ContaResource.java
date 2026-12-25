package exemplo.corp.conta;

import exemplo.corp.rastreio.Cabecalhos;
import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.Path;

@Path("/contas")
public class ContaResource {

    @GET
    public String listar(@HeaderParam(Cabecalhos.CANAL) String canal) {
        return "[]";
    }
}
