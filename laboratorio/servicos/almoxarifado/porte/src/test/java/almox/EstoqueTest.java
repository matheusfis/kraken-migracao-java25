package almox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import almox.modelo.Item;
import almox.modelo.Movimento;
import almox.modelo.TipoDeMovimento;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import almox.servico.RegraVioladaException;
import almox.servico.Registro;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EstoqueTest {
    @Mock
    private EntityManager em;
    @Mock
    private Registro registro;
    private Estoque estoque;
    private final Item item = new Item();

    @BeforeEach
    void prepara() {
        estoque = new Estoque(registro);
        ReflectionTestUtils.setField(estoque, "em", em);
        item.setCodigo("PAR-0017");
        item.setSaldo(new BigDecimal("10.000"));
        item.setAtivo(true);
        when(em.find(Item.class, "PAR-0017")).thenReturn(item);
    }

    @Test
    void saidaBaixaOSaldo() throws Exception {
        estoque.movimentar("PAR-0017", TipoDeMovimento.SAIDA, new BigDecimal("2.5"), null);
        assertEquals(new BigDecimal("7.500"), item.getSaldo());
        verify(em).persist(any(Movimento.class));
    }

    @Test
    void saidaMaiorQueOSaldoERecusadaEAnotada() {
        RegraVioladaException e = assertThrows(RegraVioladaException.class,
                () -> estoque.movimentar("PAR-0017", TipoDeMovimento.SAIDA, new BigDecimal("10.001"), null));
        assertEquals("saldo.insuficiente", e.getChave());
        verify(registro).anotar(eq("SAIDA_NEGADA"), eq("PAR-0017"), anyString());
    }

    @Test
    void itemQueNaoExiste() {
        assertThrows(ItemNaoEncontrado.class, () -> estoque.buscar("XXX-0000"));
    }
}
