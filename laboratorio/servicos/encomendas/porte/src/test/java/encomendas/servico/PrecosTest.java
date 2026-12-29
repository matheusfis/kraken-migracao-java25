package encomendas.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;

import encomendas.modelo.Modalidade;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

public class PrecosTest {
    @Test
    public void expressaCustaMais() {
        assertEquals(new BigDecimal("67.32"), new Precos().preco(Modalidade.EXPRESSA, 1.2, 2));
        assertEquals(new BigDecimal("18.70"), new Precos().preco(Modalidade.NORMAL, 0.3, 2));
    }
}
