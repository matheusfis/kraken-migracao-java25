package almox;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import almox.rest.CodigoDeItemValidador;
import org.junit.jupiter.api.Test;

class CodigoDeItemTest {
    private final CodigoDeItemValidador validador = new CodigoDeItemValidador();

    @Test
    void digitoConfere() {
        assertTrue(validador.isValid("PAR-0017", null));
        assertTrue(validador.isValid("LUV-0048", null));
        assertFalse(validador.isValid("PAR-0018", null));
    }

    @Test
    void formatoErradoRecusa() {
        assertFalse(validador.isValid("par-0017", null));
        assertFalse(validador.isValid("", null));
    }

    @Test
    void nuloFicaParaONotNull() {
        assertTrue(validador.isValid(null, null));
    }
}
