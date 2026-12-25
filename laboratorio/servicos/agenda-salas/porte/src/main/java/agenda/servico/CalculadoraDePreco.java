package agenda.servico;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Soma as horas da reserva e aplica o desconto. Um objeto por reserva. */
public class CalculadoraDePreco {
    private BigDecimal total = BigDecimal.ZERO;
    private double desconto;

    public void somarHora(BigDecimal valorHora, boolean feriado) {
        BigDecimal hora = feriado ? valorHora.multiply(new BigDecimal("1.5")) : valorHora;
        total = total.add(hora);
    }

    public void descontoPorHoras(int horas) {
        if (horas >= 8) {
            desconto = 10;
        } else if (horas >= 4) {
            desconto = 5;
        }
    }

    public double getDesconto() {
        return desconto;
    }

    public BigDecimal total() {
        BigDecimal fator = new BigDecimal(1 - desconto / 100);
        return total.multiply(fator).setScale(2, RoundingMode.HALF_EVEN);
    }
}
