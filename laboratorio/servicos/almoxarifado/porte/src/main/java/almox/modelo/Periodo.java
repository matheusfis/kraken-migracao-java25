package almox.modelo;

import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Meses inteiros, escritos como 2026-01..2026-03. Um mês só também vale: 2026-01. */
public class Periodo {
    private static final Pattern FORMATO = Pattern.compile("(\\d{4})-(\\d{2})(?:\\.\\.(\\d{4})-(\\d{2}))?");
    private final Date inicio;
    private final Date fim;

    private Periodo(Date inicio, Date fim) {
        this.inicio = inicio;
        this.fim = fim;
    }

    public static Periodo ler(String texto) {
        Matcher m = FORMATO.matcher(texto);
        if (!m.matches()) {
            throw new IllegalArgumentException("período inválido: " + texto);
        }
        boolean umMes = m.group(3) == null;
        Date fim = primeiroDia(m.group(umMes ? 1 : 3), m.group(umMes ? 2 : 4), 1);
        return new Periodo(primeiroDia(m.group(1), m.group(2), 0), fim);
    }

    private static Date primeiroDia(String ano, String mes, int somaMeses) {
        Calendar c = new GregorianCalendar(Integer.parseInt(ano), Integer.parseInt(mes) - 1, 1);
        c.add(Calendar.MONTH, somaMeses);
        return c.getTime();
    }

    public Date getInicio() { return inicio; }

    /** Primeiro instante depois do período. */
    public Date getFim() { return fim; }
}
