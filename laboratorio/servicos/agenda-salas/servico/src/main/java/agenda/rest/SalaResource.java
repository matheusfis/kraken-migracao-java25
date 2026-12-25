package agenda.rest;

import agenda.modelo.Sala;
import agenda.modelo.TipoSala;
import agenda.repositorio.Salas;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

@Path("/salas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SalaResource {
    @Inject
    private Salas salas;

    @GET
    public Response listar(@QueryParam("tipo") TipoSala tipo, @QueryParam("lugares") int lugares, @QueryParam("recurso") List<String> recursos,
            @QueryParam("pagina") @DefaultValue("1") int pagina, @QueryParam("tamanho") @DefaultValue("3") Integer tamanho) {
        List<Sala> achadas = new ArrayList<>();
        for (Sala s : salas.todas()) {
            if (tipo != null && s.getTipo() != tipo) {
                continue;
            }
            if (s.getQLugares() < lugares) {
                continue;
            }
            if (!s.getRecursos().containsAll(recursos)) {
                continue;
            }
            achadas.add(s);
        }
        int porPagina = tamanho == null ? achadas.size() : tamanho;
        int de = Math.min(Math.max(pagina - 1, 0) * porPagina, achadas.size());
        int ate = Math.min(de + porPagina, achadas.size());
        return Response.ok(achadas.subList(de, ate)).header("X-Total", achadas.size()).build();
    }

    @GET
    @Path("/{id}")
    public Sala consultar(@PathParam("id") int id) {
        return salas.buscar(id);
    }
}
