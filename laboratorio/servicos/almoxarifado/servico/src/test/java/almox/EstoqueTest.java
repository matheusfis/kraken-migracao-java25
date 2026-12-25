package almox;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyString;
import static org.mockito.Matchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import almox.modelo.Item;
import almox.modelo.Movimento;
import almox.modelo.TipoDeMovimento;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import almox.servico.Registro;
import almox.servico.RegraVioladaException;
import java.math.BigDecimal;
import javax.persistence.EntityManager;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.runners.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.class)
public class EstoqueTest {
    @Mock
    private EntityManager em;
    @Mock
    private Registro registro;
    @InjectMocks
    private Estoque estoque;
    private final Item item = new Item();

    @Before
    public void prepara() {
        item.setCodigo("PAR-0017");
        item.setSaldo(new BigDecimal("10.000"));
        item.setAtivo(true);
        when(em.find(Item.class, "PAR-0017")).thenReturn(item);
    }

    @Test
    public void saidaBaixaOSaldo() throws Exception {
        estoque.movimentar("PAR-0017", TipoDeMovimento.SAIDA, new BigDecimal("2.5"), null);
        assertEquals(new BigDecimal("7.500"), item.getSaldo());
        verify(em).persist(any(Movimento.class));
    }

    @Test
    public void saidaMaiorQueOSaldoERecusadaEAnotada() throws Exception {
        try {
            estoque.movimentar("PAR-0017", TipoDeMovimento.SAIDA, new BigDecimal("10.001"), null);
            fail("devia recusar");
        } catch (RegraVioladaException e) {
            assertEquals("saldo.insuficiente", e.getChave());
        }
        verify(registro).anotar(eq("SAIDA_NEGADA"), eq("PAR-0017"), anyString());
    }

    @Test(expected = ItemNaoEncontrado.class)
    public void itemQueNaoExiste() throws Exception {
        estoque.buscar("XXX-0000");
    }
}
