package almox.rest;

import almox.modelo.Movimento;
import almox.modelo.Periodo;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import java.util.ArrayList;
import java.util.List;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;

/** Movimentos de um item. Quem entrega é o ItensResource, já com o código. */
@Produces(MediaType.APPLICATION_JSON)
public class MovimentosResource {
    private final Estoque estoque;
    private final String codigo;
    private final UriInfo uri;

    MovimentosResource(Estoque estoque, String codigo, UriInfo uri) {
        this.estoque = estoque;
        this.codigo = codigo;
        this.uri = uri;
    }

    @GET
    public List<MovimentoDto> listar(@QueryParam("periodo") Periodo periodo) throws ItemNaoEncontrado {
        List<MovimentoDto> lista = new ArrayList<>();
        for (Movimento m : estoque.movimentos(codigo, periodo)) {
            lista.add(new MovimentoDto(m));
        }
        return lista;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response lancar(MovimentoNovo novo) throws ItemNaoEncontrado {
        Movimento m = estoque.movimentar(codigo, novo.getTipo(), novo.getQuantidade(), novo.getDocumento());
        return Response.created(uri.getAbsolutePathBuilder().path(String.valueOf(m.getId())).build()).entity(new MovimentoDto(m)).build();
    }
}
