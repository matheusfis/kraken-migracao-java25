package agenda.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CalculadoraDePrecoTest {
    private CalculadoraDePreco c;

    @BeforeEach
    public void preparar() {
        c = new CalculadoraDePreco();
    }

    private void horas(int n, String valor, boolean feriado) {
        for (int i = 0; i < n; i++) {
            c.somarHora(new BigDecimal(valor), feriado);
        }
        c.descontoPorHoras(n);
    }

    @Test
    public void duasHorasSemDesconto() {
        horas(2, "120.00", false);
        assertEquals(new BigDecimal("240.00"), c.total());
        assertEquals(0, c.getDesconto(), 0);
    }

    @Test
    public void quatroHorasTemCincoPorCento() {
        horas(4, "120.00", false);
        assertEquals(new BigDecimal("456.00"), c.total());
        assertEquals(5, c.getDesconto(), 0);
    }

    @Test
    public void oitoHorasTemDezPorCento() {
        horas(8, "310.10", false);
        assertEquals(new BigDecimal("2232.72"), c.total());
    }

    @Test
    public void feriadoCustaCinquentaPorCentoAMais() {
        horas(1, "80.00", true);
        assertEquals(new BigDecimal("120.00"), c.total());
    }
}
