package exemplo.compatibilidade;

import java.text.ParseException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import tools.jackson.databind.util.StdDateFormat;

/**
 * A data em texto, escrita e lida como no Jackson do servico antigo.
 *
 * <p>Na escrita, o fuso saia {@code +0000} ate a versao 2.10, {@code +00:00} depois, e nunca {@code Z}. Na leitura, a
 * 2.9 passou a recusar mes e dia sem o zero, a aceitar hora sem segundos, e a entender {@code .123456} como fracao de
 * segundo: antes eram 123456 milissegundos.
 */
final class DatasDeAntes extends StdDateFormat {

    private static final String SO_A_DATA = "yyyy-MM-dd";
    private static final String SEM_FUSO = "yyyy-MM-dd'T'HH:mm:ss.SSS";
    private static final String COM_LETRA_Z = SEM_FUSO + "'Z'";
    private static final String COM_FUSO = SEM_FUSO + "Z";
    private static final String DO_HTTP = "EEE, dd MMM yyyy HH:mm:ss zzz";

    private final VersaoDoJson versao;

    DatasDeAntes(VersaoDoJson versao) {
        this(versao, null, DEFAULT_LOCALE, null);
    }

    private DatasDeAntes(VersaoDoJson versao, TimeZone fuso, Locale idioma, Boolean tolerante) {
        super(fuso, idioma, tolerante, !versao.antesDe(2, 11), false);
        this.versao = versao;
    }

    @Override
    public StdDateFormat withTimeZone(TimeZone fuso) {
        return new DatasDeAntes(versao, fuso, _locale, _lenient);
    }

    @Override
    public StdDateFormat withLocale(Locale idioma) {
        return new DatasDeAntes(versao, _timezone, idioma, _lenient);
    }

    @Override
    public StdDateFormat withLenient(Boolean tolerante) {
        return new DatasDeAntes(versao, _timezone, _locale, tolerante);
    }

    @Override
    public StdDateFormat clone() {
        return new DatasDeAntes(versao, _timezone, _locale, _lenient);
    }

    @Override
    public Date parse(String texto) throws ParseException {
        if (!versao.antesDe(2, 9)) {
            return super.parse(texto);
        }
        Date data = parse(texto, new ParsePosition(0));
        if (data == null) {
            throw new ParseException("O servico antigo nao lia esta data", 0);
        }
        return data;
    }

    /** Sobra no fim do texto nunca foi erro: {@code 2026-01-05 10:00} valia como 5 de janeiro. */
    @Override
    public Date parse(String texto, ParsePosition posicao) {
        if (!versao.antesDe(2, 9)) {
            return super.parse(texto, posicao);
        }
        if (texto.matches("(?s)\\d..\\d-.*")) {
            return lerIso(texto, posicao);
        }
        if (texto.matches(versao.antesDe(2, 2) ? "\\d+" : "-?\\d+")) {
            return lerMilissegundos(texto);
        }
        Locale idioma = versao.antesDe(2, 0) ? Locale.getDefault(Locale.Category.FORMAT) : Locale.US;
        return new SimpleDateFormat(DO_HTTP, idioma).parse(texto, posicao);
    }

    private static Date lerMilissegundos(String texto) {
        try {
            return new Date(Long.parseLong(texto));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Date lerIso(String texto, ParsePosition posicao) {
        int fim = texto.length();
        char ultimo = texto.charAt(fim - 1);
        if (fim <= 10 && Character.isDigit(ultimo)) {
            return ler(SO_A_DATA, fuso(), texto, posicao);
        }
        if (ultimo == 'Z') {
            String falta = texto.charAt(fim - 4) == ':' ? ".000" : "";
            return ler(COM_LETRA_Z, fusoDaLetraZ(), inserir(falta, texto, fim - 1), posicao);
        }
        if (fim >= 6 && texto.matches("(?s).*[+-](.{5}|.{4}|..)")) {
            return lerComFuso(fusoComQuatroNumeros(texto), posicao);
        }
        String inteiro = texto + falta(tamanhoDaHora(texto, fim), false);
        return versao.antesDe(2, 8) ? ler(COM_LETRA_Z, fuso(), inteiro + "Z", posicao)
                : ler(SEM_FUSO, versao.eh(2, 8, 9) ? DEFAULT_TIMEZONE : fuso(), inteiro, posicao);
    }

    /** Fracao com mais de tres digitos e fuso: o SimpleDateFormat do Java 8 recusava, e o de hoje aceita. */
    private Date lerComFuso(String texto, ParsePosition posicao) {
        int fimDaHora = texto.length() - 5;
        int hora = tamanhoDaHora(texto, fimDaHora);
        return hora > 12 ? null : ler(COM_FUSO, fuso(), inserir(falta(hora, true), texto, fimDaHora), posicao);
    }

    /** So a partir da 2.4 o setTimeZone do ObjectMapper valia para a leitura. */
    private TimeZone fuso() {
        return _timezone == null || versao.antesDe(2, 4) ? DEFAULT_TIMEZONE : _timezone;
    }

    /** Ate a 2.8.8, a letra Z do fim era lida no fuso do ObjectMapper, e nao em UTC. */
    private TimeZone fusoDaLetraZ() {
        return versao.antesDe(2, 8, 9) ? fuso() : DEFAULT_TIMEZONE;
    }

    private static Date ler(String formato, TimeZone fuso, String texto, ParsePosition posicao) {
        SimpleDateFormat leitor = new SimpleDateFormat(formato, Locale.US);
        leitor.setTimeZone(fuso);
        return leitor.parse(texto, posicao);
    }

    /** {@code -03:00} e {@code -03} viram {@code -0300}. */
    private static String fusoComQuatroNumeros(String texto) {
        int terceiroDoFim = texto.length() - 3;
        return switch (texto.charAt(terceiroDoFim)) {
            case ':' -> texto.substring(0, terceiroDoFim) + texto.substring(terceiroDoFim + 1);
            case '+', '-' -> texto + "00";
            default -> texto;
        };
    }

    /** O pedaco da hora que o Jackson antigo completava sozinho. */
    private String falta(int hora, boolean comFuso) {
        if (versao.antesDe(2, 4)) {
            return hora > (comFuso ? 11 : 8) ? "" : ".000";
        }
        return switch (hora) {
            case 9, 10, 11 -> "0".repeat(comFuso ? 12 - hora : hora - 8);
            case 5 -> comFuso ? ":00.000" : ".000";
            default -> hora > 11 ? "" : ".000";
        };
    }

    private static int tamanhoDaHora(String texto, int fim) {
        return fim - texto.lastIndexOf('T') - 1;
    }

    private static String inserir(String pedaco, String texto, int onde) {
        return texto.substring(0, onde) + pedaco + texto.substring(onde);
    }
}
