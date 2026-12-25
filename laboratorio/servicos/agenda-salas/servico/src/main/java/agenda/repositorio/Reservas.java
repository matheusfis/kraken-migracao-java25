package agenda.repositorio;

import agenda.modelo.Reserva;
import agenda.modelo.SituacaoReserva;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class Reservas {
    private final Map<String, Reserva> porCodigo = new ConcurrentHashMap<>();
    private final AtomicInteger proximo = new AtomicInteger(1000);

    public Reservas() throws ParseException {
        semente("RSV-1", 1, "10/03/2031 09:00", 2, "Marina Araújo", SituacaoReserva.CONFIRMADA, "240.00", 0, "Café para 8 pessoas");
        semente("RSV-2", 2, "22/11/2030 14:30", 4, "Paulo Conceição", SituacaoReserva.EM_ANALISE, "3421.80", 10, null);
        semente("RSV-3", 3, "05/01/2025 08:00", 8, "Lígia Sá", SituacaoReserva.CONFIRMADA, "2480.80", 0, null);
        semente("RSV-4", 4, "17/07/2031 16:00", 1, "João Mello", SituacaoReserva.CANCELADA, "80.00", 0, "Cancelada pelo cliente");
        semente("RSV-5", 5, "01/02/2032 10:15", 3, "Marina Araújo", SituacaoReserva.CONFIRMADA, "427.50", 5, null);
    }

    private void semente(String codigo, int sala, String inicio, int horas, String responsavel, SituacaoReserva situacao, String valor, double desconto, String obs) throws ParseException {
        Reserva r = new Reserva();
        r.setCodigo(codigo);
        r.setSalaId(sala);
        r.setInicio(new SimpleDateFormat("dd/MM/yyyy HH:mm").parse(inicio));
        r.setFim(new java.util.Date(r.getInicio().getTime() + horas * 3600000L));
        r.setResponsavel(responsavel);
        r.setSituacao(situacao);
        r.setValorTotal(new BigDecimal(valor));
        r.setPercentualDesconto(desconto);
        r.setObservacao(obs);
        porCodigo.put(codigo, r);
    }

    public Reserva buscar(String codigo) {
        return porCodigo.get(codigo);
    }

    public Reserva incluir(Reserva r) {
        r.setCodigo("RSV-" + proximo.incrementAndGet());
        porCodigo.put(r.getCodigo(), r);
        return r;
    }

    public void salvar(Reserva r) {
        porCodigo.put(r.getCodigo(), r);
    }
}
