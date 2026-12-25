package almox.rest;

import almox.modelo.Item;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Resource;
import javax.ejb.EJB;
import javax.enterprise.context.RequestScoped;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import javax.ws.rs.BeanParam;
import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;

@Path("/itens")
@RequestScoped
@Produces({MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML})
public class ItensResource {
    @EJB
    private Estoque estoque;
    @Resource(lookup = "almox/tamanhoMaximo")
    private Integer tamanhoMaximo;
    @Context
    private UriInfo uri;

    @GET
    public Response listar(@BeanParam FiltroDeItens filtro) {
        int tamanho = Math.min(Math.max(filtro.tamanho, 1), tamanhoMaximo);
        int pagina = Math.max(filtro.pagina, 1);
        long total = estoque.contar(filtro.texto, filtro.unidade, filtro.ativos, filtro.abaixoDoMinimo);
        List<ItemDto> itens = new ArrayList<>();
        for (Item i : estoque.listar(filtro.texto, filtro.unidade, filtro.ativos, filtro.abaixoDoMinimo, filtro.ordem, (pagina - 1) * tamanho, tamanho)) {
            itens.add(new ItemDto(i));
        }
        Response.ResponseBuilder r = Response.ok(new ListaDeItens(total, itens)).header("X-Total", total);
        if ((long) pagina * tamanho < total) {
            r.link(uri.getRequestUriBuilder().replaceQueryParam("pagina", pagina + 1).build(), "next");
        }
        if (pagina > 1) {
            r.link(uri.getRequestUriBuilder().replaceQueryParam("pagina", pagina - 1).build(), "prev");
        }
        return r.build();
    }

    @GET
    @Path("/{codigo}")
    public Response buscar(@PathParam("codigo") String codigo, @Context Request pedido) throws ItemNaoEncontrado {
        Item item = estoque.buscar(codigo);
        EntityTag etiqueta = new EntityTag(item.getCodigo() + "-" + item.getVersao());
        CacheControl cache = new CacheControl();
        cache.setMaxAge(60);
        cache.setPrivate(true);
        Response.ResponseBuilder r = pedido.evaluatePreconditions(etiqueta);
        if (r == null) {
            r = Response.ok(new ItemDto(item)).tag(etiqueta).lastModified(item.getCriadoEm());
        }
        return r.cacheControl(cache).build();
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response criar(@NotNull @Valid ItemNovo novo) {
        Item item = estoque.criar(novo.paraItem());
        return Response.created(uri.getAbsolutePathBuilder().path(item.getCodigo()).build()).entity(new ItemDto(item)).build();
    }

    @DELETE
    @Path("/{codigo}")
    public void excluir(@PathParam("codigo") String codigo) throws ItemNaoEncontrado {
        estoque.excluir(codigo);
    }

    @Path("/{codigo}/movimentos")
    public MovimentosResource movimentos(@PathParam("codigo") String codigo) {
        return new MovimentosResource(estoque, codigo, uri);
    }
}
