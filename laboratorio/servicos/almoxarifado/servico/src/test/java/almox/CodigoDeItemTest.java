package almox;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import almox.rest.CodigoDeItemValidador;
import org.junit.Test;

public class CodigoDeItemTest {
    private final CodigoDeItemValidador validador = new CodigoDeItemValidador();

    @Test
    public void digitoConfere() {
        assertTrue(validador.isValid("PAR-0017", null));
        assertTrue(validador.isValid("LUV-0048", null));
        assertFalse(validador.isValid("PAR-0018", null));
    }

    @Test
    public void formatoErradoRecusa() {
        assertFalse(validador.isValid("par-0017", null));
        assertFalse(validador.isValid("", null));
    }

    @Test
    public void nuloFicaParaONotNull() {
        assertTrue(validador.isValid(null, null));
    }
}
