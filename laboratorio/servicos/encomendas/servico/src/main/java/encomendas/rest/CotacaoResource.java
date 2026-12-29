package encomendas.rest;

import encomendas.modelo.Cotacao;
import encomendas.modelo.Modalidade;
import encomendas.servico.CidadesCliente;
import encomendas.servico.Precos;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;
import javax.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.CookieParam;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.FormParam;
import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.CacheControl;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.EntityTag;
import javax.ws.rs.core.NewCookie;
import javax.ws.rs.core.Request;
import javax.ws.rs.core.Response;

@Path("cotacoes")
@Produces("application/json")
public class CotacaoResource {
    @Inject private CidadesCliente cidades;
    @Inject private Precos precos;

    @GET
    public Response cotar(@QueryParam("cep") String cep, @QueryParam("peso") @DefaultValue("1.0") double peso,
            @QueryParam("modalidade") @DefaultValue("NORMAL") Modalidade modalidade, @QueryParam("dia") Long dia,
            @QueryParam("volumes") int volumes, @HeaderParam("X-Canal") @DefaultValue("site") String canal,
            @CookieParam("loja") String loja, @Context Request pedido) {
        if (cep == null || cep.trim().isEmpty()) return Response.status(422).entity("{\"erro\":\"informe o cep\"}").build();
        Map<String, Object> cidade = cidades.buscar(cep, canal);
        if (cidade == null) return Response.status(404).build();
        Cotacao c = montar(cep, peso, modalidade, dia, cidade);
        EntityTag etiqueta = new EntityTag(Integer.toHexString((cep + peso + modalidade + dia + canal).hashCode()), true);
        CacheControl cache = new CacheControl();
        cache.setMaxAge(60);
        cache.setPrivate(true);
        Response.ResponseBuilder igual = pedido.evaluatePreconditions(etiqueta);
        if (igual != null) return igual.cacheControl(cache).build();
        Response.ResponseBuilder r = Response.ok(c).tag(etiqueta).cacheControl(cache);
        if (loja != null) r.header("X-Loja", loja);
        else r.cookie(new NewCookie("loja", "padrao", "/encomendas", null, "loja da cotação", 3600, false));
        return r.build();
    }

    /** Formulário do site antigo. */
    @POST
    @Consumes("application/x-www-form-urlencoded")
    @Produces("text/html;charset=UTF-8")
    public String formulario(@FormParam("cep") String cep, @FormParam("peso") @DefaultValue("1") float peso, @FormParam("modalidade") Modalidade modalidade) {
        Map<String, Object> cidade = cidades.buscar(cep, "formulario");
        BigDecimal p = precos.preco(modalidade, peso, ((Number) cidade.get("zona")).intValue());
        return "<p>" + cidade.get("cidade") + ": " + String.format("%,.2f", p) + " (" + modalidade + ", " + peso + " kg)</p>";
    }

    private Cotacao montar(String cep, double peso, Modalidade m, Long dia, Map<String, Object> cidade) {
        Cotacao c = new Cotacao();
        c.cep = cep;
        c.cidade = (String) cidade.get("cidade");
        c.modalidade = m;
        c.preco = precos.preco(m, peso, ((Number) cidade.get("zona")).intValue());
        c.pesoCubado = peso * 1.1;
        c.fator = (float) (peso / 3);
        precos.preencher(c, dia == null ? new Date() : new Date(dia));
        return c;
    }
}
