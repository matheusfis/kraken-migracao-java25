package cartao;

import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.Response;

import exemplo.corp.portaria.Canal;
import exemplo.corp.portaria.Erros;
import exemplo.corp.portaria.RegraException;

/** As rotas não citam filtro nem tratador: no Liberty, os da lib valem só por estarem no WAR. */
@Path("/contas")
public class Contas {
    @GET
    @Produces("text/plain")
    public String canal() {
        return Canal.atual();
    }

    @POST
    @Consumes("application/json")
    @Produces("application/json")
    public String nova(String corpo) {
        return "{\"canal\":\"" + Canal.atual() + "\"}";
    }

    @GET
    @Path("/saldo")
    @Produces("application/json")
    public String saldo() {
        throw new RegraException("SALDO", "Saldo indisponível para a conta");
    }

    @GET
    @Path("/limite")
    @Produces("application/json")
    public String limite() {
        throw new RegraException(409, "LIMITE", "Limite \"diário\" já usado");
    }

    @GET
    @Path("/guardado")
    @Produces("text/plain")
    public Response guardado() {
        return Response.ok("guardado").header("Cache-Control", "max-age=60").build();
    }

    @GET
    @Path("/bloqueada")
    @Produces("application/json")
    public Response bloqueada() {
        return Erros.resposta(423, "BLOQUEADA", "Conta bloqueada");
    }

    @GET
    @Path("/sumida")
    public Response sumida() {
        return Response.status(404).build();
    }

    @GET
    @Path("/falha")
    public String falha() {
        throw new IllegalStateException("quebrou");
    }

    @GET
    @Path("/lento")
    @Produces("text/plain")
    public String lento() throws InterruptedException {
        String antes = Canal.atual();
        Thread.sleep(40);
        return antes + "=" + Canal.atual();
    }
}
