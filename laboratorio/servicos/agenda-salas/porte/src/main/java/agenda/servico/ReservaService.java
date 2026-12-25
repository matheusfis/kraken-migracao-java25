package agenda.servico;

import agenda.modelo.NegocioException;
import agenda.modelo.PedidoReserva;
import agenda.modelo.Reserva;
import agenda.modelo.Sala;
import agenda.modelo.SituacaoReserva;
import agenda.repositorio.Reservas;
import agenda.repositorio.Salas;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ReservaService {
    private static final Logger LOG = LoggerFactory.getLogger(ReservaService.class);
    private static final long UMA_HORA = 3_600_000L;
    private static final double LIMITE_SEM_ANALISE = 3000;

    private final Reservas reservas;
    private final Salas salas;
    private final FeriadosCliente feriados;
    private final int antecedenciaHoras;

    public ReservaService(Reservas reservas, Salas salas, FeriadosCliente feriados, @Value("${reserva.antecedencia-horas}") int antecedenciaHoras) {
        this.reservas = reservas;
        this.salas = salas;
        this.feriados = feriados;
        this.antecedenciaHoras = antecedenciaHoras;
    }

    public Reserva criar(PedidoReserva pedido, String canal, String rastreio) {
        LOG.info("Nova reserva canal=" + canal + " sala=" + pedido.getSalaId());
        Sala sala = salas.buscar(pedido.getSalaId());
        if (sala == null) {
            throw new NegocioException(400, "SALA_INVALIDA", "Sala " + pedido.getSalaId() + " não existe");
        }
        List<String> avisos = new ArrayList<>();
        conferirLugares(pedido, sala, canal, avisos);
        String feriado = feriados.nomeDoFeriado(pedido.getInicio(), rastreio);
        if (feriado != null) {
            avisos.add("Feriado: " + feriado);
        }
        CalculadoraDePreco preco = new CalculadoraDePreco();
        for (int i = 0; i < pedido.getHoras(); i++) {
            preco.somarHora(sala.getValorHora(), feriado != null);
        }
        preco.descontoPorHoras(pedido.getHoras());

        Reserva reserva = new Reserva();
        reserva.setSalaId(sala.getId());
        reserva.setInicio(pedido.getInicio());
        reserva.setFim(new Date(pedido.getInicio().getTime() + pedido.getHoras() * UMA_HORA));
        reserva.setResponsavel(pedido.getResponsavel().getNome());
        reserva.setObservacao(pedido.getObservacao());
        reserva.setPercentualDesconto(preco.getDesconto());
        reserva.setValorTotal(preco.total());
        boolean acimaDoLimite = !"INTERNO".equals(canal) && preco.total().doubleValue() > LIMITE_SEM_ANALISE;
        reserva.setSituacao(feriado != null || acimaDoLimite ? SituacaoReserva.EM_ANALISE : SituacaoReserva.CONFIRMADA);
        if (!avisos.isEmpty()) {
            reserva.setAvisos(avisos);
        }
        return reservas.incluir(reserva);
    }

    /** O balcao pode passar da lotacao, com aviso. Os outros canais, nao. */
    private static void conferirLugares(PedidoReserva pedido, Sala sala, String canal, List<String> avisos) {
        if (pedido.getPessoas() <= sala.getQLugares()) {
            return;
        }
        if (!"BALCAO".equals(canal)) {
            throw new NegocioException(409, "SALA_PEQUENA", "A sala " + sala.getNome() + " tem " + sala.getQLugares() + " lugares");
        }
        avisos.add("Sala " + sala.getNome() + " tem só " + sala.getQLugares() + " lugares");
    }

    public Reserva buscar(String codigo) {
        Reserva reserva = reservas.buscar(codigo);
        if (reserva == null) {
            throw new NegocioException(404, "RESERVA_NAO_ENCONTRADA", "Reserva " + codigo + " não encontrada");
        }
        return reserva;
    }

    public void cancelar(String codigo) {
        Reserva reserva = buscar(codigo);
        if (reserva.getSituacao() == SituacaoReserva.CANCELADA) {
            return;
        }
        long horas = (reserva.getInicio().getTime() - new Date().getTime()) / UMA_HORA;
        if (horas < antecedenciaHoras) {
            throw new NegocioException(409, "FORA_DO_PRAZO", "O cancelamento exige " + antecedenciaHoras + " horas de antecedência");
        }
        reserva.setSituacao(SituacaoReserva.CANCELADA);
        reservas.salvar(reserva);
    }
}
