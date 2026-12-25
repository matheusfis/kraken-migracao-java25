package agenda.servico;

import agenda.modelo.NegocioException;
import agenda.modelo.Reserva;
import agenda.modelo.SituacaoReserva;
import agenda.repositorio.Reservas;
import java.util.Date;
import javax.annotation.Resource;
import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;

@ApplicationScoped
public class ReservaService {
    @Inject
    private Reservas reservas;

    @Resource(lookup = "reserva/antecedenciaHoras")
    private int antecedenciaHoras;

    public Reserva buscar(String codigo) {
        Reserva r = reservas.buscar(codigo);
        if (r == null) {
            throw new NegocioException(404, "RESERVA_NAO_ENCONTRADA", "Reserva " + codigo + " não encontrada");
        }
        return r;
    }

    public void cancelar(String codigo) {
        Reserva r = buscar(codigo);
        if (r.getSituacao() == SituacaoReserva.CANCELADA) {
            return;
        }
        long horas = (r.getInicio().getTime() - new Date().getTime()) / 3600000L;
        if (horas < antecedenciaHoras) {
            throw new NegocioException(409, "FORA_DO_PRAZO", "O cancelamento exige " + antecedenciaHoras + " horas de antecedência");
        }
        r.setSituacao(SituacaoReserva.CANCELADA);
        reservas.salvar(r);
    }
}
