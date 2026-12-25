package agenda.servico;

import agenda.modelo.Reserva;
import agenda.repositorio.Salas;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** O texto do comprovante da reserva. */
@Component
public class Comprovante {
    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Com espaco comum depois do R$, como no Java 8. O getCurrencyInstance do Java 25 poe um espaco que nao quebra a linha. */
    private static final String REAIS = "'R$ '#,##0.00";

    private final Salas salas;

    public Comprovante(Salas salas) {
        this.salas = salas;
    }

    public String escrever(Reserva reserva) {
        return "Comprovante da reserva " + reserva.getCodigo() + "\n"
                + "Sala: " + salas.buscar(reserva.getSalaId()).getNome() + "\n"
                + "Data: " + DIA.format(reserva.getInicio().toInstant().atZone(ZoneId.systemDefault())) + "\n"
                + "Responsável: " + reserva.getResponsavel() + "\n"
                + "Situação: " + reserva.getSituacao() + "\n"
                + "Valor: " + new DecimalFormat(REAIS, DecimalFormatSymbols.getInstance(BRASIL)).format(reserva.getValorTotal()) + "\n"
                + "Desconto: " + reserva.getPercentualDesconto() + "%\n";
    }
}
