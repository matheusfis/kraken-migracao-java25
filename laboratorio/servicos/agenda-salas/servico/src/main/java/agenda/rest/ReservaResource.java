package agenda.rest;

import agenda.modelo.NegocioException;
import agenda.modelo.PedidoReserva;
import agenda.modelo.Reserva;
import agenda.modelo.Sala;
import agenda.modelo.SituacaoReserva;
import agenda.repositorio.Reservas;
import agenda.repositorio.Salas;
import agenda.servico.CalculadoraDePreco;
import agenda.servico.FeriadosCliente;
import agenda.servico.ReservaService;
import java.net.URI;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import javax.validation.Valid;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.POST;
import javax.ws.rs.PUT;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Path("/reservas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ReservaResource {
    private static final Logger LOG = LoggerFactory.getLogger(ReservaResource.class);
    private static final SimpleDateFormat DIA = new SimpleDateFormat("dd/MM/yyyy");

    @Inject
    private Reservas reservas;
    @Inject
    private Salas salas;
    @Inject
    private ReservaService service;
    @Inject
    private FeriadosCliente feriados;
    @Inject
    private CalculadoraDePreco calculadora;

    @HeaderParam("X-Canal")
    private String canal;
    @HeaderParam("X-Rastreio")
    private String rastreio;

    private List<String> avisos = new ArrayList<>();
    private String nomeFeriado;

    @POST
    public Response criar(@Valid PedidoReserva pedido) {
        LOG.info("Nova reserva canal=" + canal + " sala=" + pedido.getSalaId());
        Sala sala = salas.buscar(pedido.getSalaId());
        if (sala == null) {
            throw new NegocioException(400, "SALA_INVALIDA", "Sala " + pedido.getSalaId() + " não existe");
        }
        if (pedido.getPessoas() > sala.getQLugares()) {
            if ("BALCAO".equals(canal)) {
                avisos.add("Sala " + sala.getNome() + " tem só " + sala.getQLugares() + " lugares");
            } else {
                throw new NegocioException(409, "SALA_PEQUENA", "A sala " + sala.getNome() + " tem " + sala.getQLugares() + " lugares");
            }
        }
        nomeFeriado = feriados.nomeDoFeriado(pedido.getInicio(), rastreio);
        if (nomeFeriado != null) {
            avisos.add("Feriado: " + nomeFeriado);
        }
        for (int i = 0; i < pedido.getHoras(); i++) {
            calculadora.somarHora(sala.getValorHora(), nomeFeriado != null);
        }
        calculadora.descontoPorHoras(pedido.getHoras());

        Reserva r = new Reserva();
        r.setSalaId(sala.getId());
        r.setInicio(pedido.getInicio());
        r.setFim(new Date(pedido.getInicio().getTime() + pedido.getHoras() * 3600000L));
        r.setResponsavel(pedido.getResponsavel().getNome());
        r.setObservacao(pedido.getObservacao());
        r.setPercentualDesconto(calculadora.getDesconto());
        r.setValorTotal(calculadora.total());
        r.setSituacao(precisaDeAnalise() ? SituacaoReserva.EM_ANALISE : SituacaoReserva.CONFIRMADA);
        if (!avisos.isEmpty()) {
            r.setAvisos(avisos);
        }
        reservas.incluir(r);
        return Response.created(URI.create("reservas/" + r.getCodigo())).entity(r).build();
    }

    private boolean precisaDeAnalise() {
        return nomeFeriado != null || !"INTERNO".equals(canal) && calculadora.total().doubleValue() > 3000;
    }

    @GET
    @Path("/{codigo}")
    public Reserva consultar(@PathParam("codigo") String codigo) {
        return service.buscar(codigo);
    }

    @PUT
    @Path("/{codigo}/cancelamento")
    @Consumes(MediaType.WILDCARD)
    public void cancelar(@PathParam("codigo") String codigo) {
        service.cancelar(codigo);
    }

    @GET
    @Path("/{codigo}/comprovante")
    @Produces(MediaType.TEXT_PLAIN)
    public String comprovante(@PathParam("codigo") String codigo) {
        Reserva r = service.buscar(codigo);
        String dia;
        synchronized (DIA) {
            dia = DIA.format(r.getInicio());
        }
        StringBuffer sb = new StringBuffer();
        sb.append("Comprovante da reserva ").append(r.getCodigo()).append("\n");
        sb.append("Sala: ").append(salas.buscar(r.getSalaId()).getNome()).append("\n");
        sb.append("Data: ").append(dia).append("\n");
        sb.append("Responsável: ").append(r.getResponsavel()).append("\n");
        sb.append("Situação: ").append(r.getSituacao()).append("\n");
        sb.append("Valor: ").append(NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(r.getValorTotal())).append("\n");
        sb.append("Desconto: ").append(r.getPercentualDesconto()).append("%\n");
        return sb.toString();
    }
}
