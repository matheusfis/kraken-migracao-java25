package encomendas.rest;

import encomendas.modelo.Encomenda;
import encomendas.modelo.Evento;
import encomendas.modelo.Modalidade;
import encomendas.modelo.NovaEncomenda;
import encomendas.servico.CidadesCliente;
import encomendas.servico.Encomendas;
import java.net.URI;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.MatrixParam;
import javax.ws.rs.NotFoundException;
import javax.ws.rs.POST;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.GenericEntity;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;

@Path("/encomendas")
@Produces("application/json")
@Consumes("application/json")
public class EncomendasResource {
    @Inject private Encomendas encomendas;
    @Inject private CidadesCliente cidades;
    @Context private UriInfo uri;

    @GET
    public Response listar(@QueryParam("desde") Date desde, @QueryParam("modalidade") List<Modalidade> modalidades,
            @QueryParam("nome") String nome, @QueryParam("pagina") @DefaultValue("1") int pagina, @QueryParam("tamanho") @DefaultValue("2") @Max(50) int tamanho) {
        List<Encomenda> l = encomendas.listar(desde, modalidades, nome);
        int de = Math.min((pagina - 1) * tamanho, l.size()), ate = Math.min(de + tamanho, l.size());
        Response.ResponseBuilder r = Response.ok(new GenericEntity<List<Encomenda>>(l.subList(de, ate)) { }).header("X-Total", l.size());
        if (ate < l.size()) r.link(uri.getRequestUriBuilder().replaceQueryParam("pagina", pagina + 1).build(), "next");
        if (pagina > 1) r.link(uri.getRequestUriBuilder().replaceQueryParam("pagina", pagina - 1).build(), "prev");
        return r.build();
    }

    @GET
    @Path("{numero}")
    public Response buscar(@PathParam("numero") long numero, @MatrixParam("campos") String campos) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) throw new NotFoundException("Encomenda " + numero + " não encontrada");
        Date ultima = e.getEventos().get(e.getEventos().size() - 1).getQuando();
        if ("eventos".equals(campos)) return Response.ok(new GenericEntity<List<Evento>>(e.getEventos()) { }).lastModified(ultima).build();
        return Response.ok(e).lastModified(ultima).build();
    }

    @POST
    @Parceiro
    public Response postar(@Valid NovaEncomenda n) {
        Encomenda e = new Encomenda();
        e.setDestinatario(n.getDestinatario());
        e.setCep(n.getCep());
        e.setModalidade(n.getModalidade());
        e.setPeso(n.getPeso());
        e.setValor(n.getValor());
        e.setExtras(n.getExtras());
        e.setTentativas(n.getVolumes());
        e.setPrevisao(LocalDate.of(2026, 1, 1).plusDays(n.getModalidade().getDias()));
        e.getEventos().add(new Evento(n.getColeta() == null ? new Date(0) : n.getColeta(), n.isSeguro() ? "Postada com seguro" : "Postada", null));
        encomendas.gravar(e);
        cidades.avisar(e.getNumero(), e.getDestinatario());
        return Response.created(URI.create("encomendas/" + e.getNumero())).entity(Collections.singletonMap("numero", e.getNumero())).build();
    }

    @PUT
    @Path("{numero: \\d+}/entrega")
    @Consumes("*/*")
    public Encomenda entregar(@PathParam("numero") long numero, byte[] assinatura) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) throw new WebApplicationException("sem encomenda", 410);
        e.setEntregue(true);
        e.setAssinatura(assinatura);
        return e;
    }

    @PATCH
    @Path("{numero}")
    public Encomenda ajustar(@PathParam("numero") long numero, Map<String, Object> campos) {
        Encomenda e = encomendas.buscar(numero);
        if (campos.containsKey("peso")) e.setPeso(((Number) campos.get("peso")).doubleValue());
        if (campos.containsKey("destinatario")) e.setDestinatario((String) campos.get("destinatario"));
        return e;
    }

    @DELETE
    @Path("{numero}")
    public void excluir(@PathParam("numero") long numero) {
        encomendas.excluir(numero);
    }

    @Path("{numero: \\d+}/etiqueta")
    public EtiquetaResource etiqueta(@PathParam("numero") long numero) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) throw new NotFoundException();
        return new EtiquetaResource(e);
    }
}
