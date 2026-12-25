package almox;

import static org.junit.Assert.assertEquals;

import almox.modelo.Periodo;
import java.text.SimpleDateFormat;
import org.junit.Test;

public class PeriodoTest {
    private static String dia(java.util.Date data) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(data);
    }

    @Test
    public void intervaloVaiAteOFimDoUltimoMes() {
        Periodo p = Periodo.ler("2026-01..2026-03");
        assertEquals("2026-01-01 00:00", dia(p.getInicio()));
        assertEquals("2026-04-01 00:00", dia(p.getFim()));
    }

    @Test
    public void mesSozinhoValeUmMes() {
        assertEquals("2027-01-01 00:00", dia(Periodo.ler("2026-12").getFim()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void outroFormatoRecusa() {
        Periodo.ler("01/2026");
    }
}
