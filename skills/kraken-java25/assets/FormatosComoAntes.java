package exemplo;

import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoField;
import java.util.Currency;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Textos de data, de hora, de moeda e de numero como o Java 8 escrevia (G1, G2, G12 e G16).
 * Vale para portugues e para ingles, com ou sem pais, e para Locale.ROOT. Nos outros idiomas sai o texto do Java novo.
 * Passe o mesmo idioma do codigo antigo; se ele nao dizia o idioma, passe Locale.getDefault().
 * Crie um objeto por uso: DateFormat e NumberFormat nao aceitam chamadas ao mesmo tempo.
 */
public final class FormatosComoAntes {

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final Pattern NOMES = Pattern.compile("'(?:[^']|'')*'|M+|L+|E+|[^'MLE]+");

    /** Na ordem de DateFormat e de FormatStyle: FULL, LONG, MEDIUM e SHORT. Primeiro as quatro datas, depois as quatro horas. */
    private static final String[] DO_BRASIL = {"EEEE, d' de 'MMMM' de 'yyyy", "d' de 'MMMM' de 'yyyy", "dd/MM/yyyy", "dd/MM/yy",
        "HH'h'mm'min'ss's' z", "H'h'm'min's's' z", "HH:mm:ss", "HH:mm"};
    private static final String[] DO_PORTUGUES = {"EEEE, d' de 'MMMM' de 'yyyy", "d' de 'MMMM' de 'yyyy", "d/MMM/yyyy", "dd-MM-yyyy",
        "HH'H'mm'm' z", "H:mm:ss z", "H:mm:ss", "H:mm"};
    private static final String[] DO_INGLES = {"EEEE, MMMM d, yyyy", "MMMM d, yyyy", "MMM d, yyyy", "M/d/yy",
        "h:mm:ss a z", "h:mm:ss a z", "h:mm:ss a", "h:mm a"};

    private FormatosComoAntes() {
    }

    /** No lugar de new SimpleDateFormat(padrao, idioma). */
    public static SimpleDateFormat data(String padrao, Locale idioma) {
        if (!conhecido(idioma)) {
            return new SimpleDateFormat(padrao, idioma);
        }
        // LLLL e o mes solto no texto. O Java 8 escrevia o mesmo nome de MMMM.
        String comMes = NOMES.matcher(padrao).replaceAll(p -> Matcher.quoteReplacement(p.group().startsWith("L") ? p.group().replace('L', 'M') : p.group()));
        SimpleDateFormat formato = new SimpleDateFormat(comMes, idioma);
        formato.setDateFormatSymbols(nomes(idioma));
        return formato;
    }

    /** No lugar de DateFormat.getDateInstance(estilo, idioma). Sem estilo no codigo antigo, e DateFormat.DEFAULT. */
    public static DateFormat data(int estilo, Locale idioma) {
        return conhecido(idioma) ? data(estilos(idioma)[estilo], idioma) : DateFormat.getDateInstance(estilo, idioma);
    }

    /** No lugar de DateFormat.getTimeInstance(estilo, idioma). */
    public static DateFormat hora(int estilo, Locale idioma) {
        return conhecido(idioma) ? data(estilos(idioma)[4 + estilo], idioma) : DateFormat.getTimeInstance(estilo, idioma);
    }

    /** No lugar de DateFormat.getDateTimeInstance(estiloDaData, estiloDaHora, idioma). new SimpleDateFormat() e SHORT com SHORT. */
    public static DateFormat dataHora(int estiloDaData, int estiloDaHora, Locale idioma) {
        return conhecido(idioma) ? data(estilos(idioma)[estiloDaData] + " " + estilos(idioma)[4 + estiloDaHora], idioma)
                : DateFormat.getDateTimeInstance(estiloDaData, estiloDaHora, idioma);
    }

    /** No lugar de Date.toString(), que passou a escrever GMT-03:00 onde escrevia BRT (G12). */
    public static SimpleDateFormat dataComoToString() {
        return data("EEE MMM dd HH:mm:ss zzz yyyy", Locale.US);
    }

    /** No lugar de DateTimeFormatter.ofPattern(padrao, idioma). */
    public static DateTimeFormatter tempo(String padrao, Locale idioma) {
        if (!conhecido(idioma)) {
            return DateTimeFormatter.ofPattern(padrao, idioma);
        }
        DateFormatSymbols nomes = nomes(idioma);
        DateTimeFormatterBuilder formato = new DateTimeFormatterBuilder();
        Matcher partes = NOMES.matcher(padrao);
        boolean fuso = false;
        while (partes.find()) {
            String parte = partes.group();
            switch (parte) {
                case "MMM" -> formato.appendText(ChronoField.MONTH_OF_YEAR, porNumero(nomes.getShortMonths(), 0));
                case "MMMM" -> formato.appendText(ChronoField.MONTH_OF_YEAR, porNumero(nomes.getMonths(), 0));
                // O Java 8 escrevia o numero do mes para LLL e LLLL.
                case "LLL", "LLLL" -> formato.appendValue(ChronoField.MONTH_OF_YEAR);
                case "E", "EE", "EEE" -> formato.appendText(ChronoField.DAY_OF_WEEK, porNumero(nomes.getShortWeekdays(), 1));
                case "EEEE" -> formato.appendText(ChronoField.DAY_OF_WEEK, porNumero(nomes.getWeekdays(), 1));
                default -> {
                    formato.appendPattern(parte);
                    fuso |= !parte.startsWith("'") && parte.contains("z");
                }
            }
        }
        // So o portugues do Brasil ainda escreve BRT no Java novo.
        return formato.toFormatter(fuso ? BRASIL : idioma);
    }

    /** No lugar de DateTimeFormatter.ofLocalizedDate, ofLocalizedTime e ofLocalizedDateTime. O estilo que nao existia vai como null. */
    public static DateTimeFormatter tempo(FormatStyle data, FormatStyle hora, Locale idioma) {
        if (!conhecido(idioma)) {
            return new DateTimeFormatterBuilder().appendLocalized(data, hora).toFormatter(idioma);
        }
        String daData = data == null ? "" : estilos(idioma)[data.ordinal()];
        String daHora = hora == null ? "" : estilos(idioma)[4 + hora.ordinal()];
        return tempo((daData + " " + daHora).trim(), idioma);
    }

    /** No lugar de NumberFormat.getCurrencyInstance(idioma): espaco comum, e nao o invisivel U+00A0 (G1). */
    public static NumberFormat moeda(Locale idioma) {
        if (Locale.US.equals(idioma)) {
            return numero("\u00a4#,##0.00;(\u00a4#,##0.00)", idioma);
        }
        NumberFormat novo = NumberFormat.getCurrencyInstance(idioma);
        if (!conhecido(idioma) || !(novo instanceof DecimalFormat formato)) {
            return novo;
        }
        return comMoeda(numero(formato.toPattern().replace('\u00a0', ' '), idioma), formato.getCurrency());
    }

    /** No lugar de new DecimalFormat(padrao) e de NumberFormat.getInstance: conta que deu NaN sai como U+FFFD, e nao "NaN" (G16). */
    public static DecimalFormat numero(String padrao, Locale idioma) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(idioma);
        simbolos.setNaN("\ufffd");
        return new DecimalFormat(padrao, simbolos);
    }

    private static NumberFormat comMoeda(DecimalFormat formato, Currency moeda) {
        if (moeda != null) {
            formato.setCurrency(moeda);
        }
        return formato;
    }

    private static boolean conhecido(Locale idioma) {
        return portugues(idioma) || ingles(idioma);
    }

    private static boolean portugues(Locale idioma) {
        return idioma.getLanguage().equals("pt") && (idioma.getCountry().isEmpty() || idioma.getCountry().equals("BR"));
    }

    private static boolean ingles(Locale idioma) {
        return idioma.equals(Locale.ROOT) || idioma.equals(Locale.ENGLISH) || idioma.equals(Locale.US);
    }

    private static String[] estilos(Locale idioma) {
        return ingles(idioma) ? DO_INGLES : idioma.getCountry().isEmpty() ? DO_PORTUGUES : DO_BRASIL;
    }

    /** O Java novo mudou os nomes em portugues e em Locale.ROOT, e o nome curto do fuso em ingles. */
    private static DateFormatSymbols nomes(Locale idioma) {
        DateFormatSymbols nomes = new DateFormatSymbols(ingles(idioma) ? Locale.US : BRASIL);
        if (ingles(idioma)) {
            nomes.setZoneStrings(fusos(nomes.getZoneStrings()));
            return nomes;
        }
        nomes.setMonths(new String[] {"Janeiro", "Fevereiro", "Mar\u00e7o", "Abril", "Maio", "Junho", "Julho", "Agosto",
            "Setembro", "Outubro", "Novembro", "Dezembro", ""});
        nomes.setShortMonths(new String[] {"jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez", ""});
        nomes.setWeekdays(new String[] {"", "Domingo", "Segunda-feira", "Ter\u00e7a-feira", "Quarta-feira", "Quinta-feira",
            "Sexta-feira", "S\u00e1bado"});
        nomes.setShortWeekdays(new String[] {"", "Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "S\u00e1b"});
        return nomes;
    }

    /** Cada linha traz: codigo, nome longo, nome curto, nome longo de verao, nome curto de verao. */
    private static String[][] fusos(String[][] linhas) {
        Map<String, String[]> brasil = new HashMap<>();
        for (String[] linha : new DateFormatSymbols(BRASIL).getZoneStrings()) {
            brasil.put(linha[0], linha);
        }
        for (String[] linha : linhas) {
            String[] curta = brasil.getOrDefault(linha[0], linha);
            linha[2] = curta[2];
            linha[4] = curta[4];
        }
        return linhas;
    }

    /** Mes e dia da semana de java.time: 1 e janeiro e 1 e segunda. Na lista de DateFormatSymbols, a semana comeca no domingo, em 1. */
    private static Map<Long, String> porNumero(String[] nomes, int semana) {
        int quantos = semana == 1 ? 7 : 12;
        return IntStream.rangeClosed(1, quantos).boxed()
                .collect(Collectors.toMap(Long::valueOf, i -> nomes[semana == 1 ? i % 7 + 1 : i - 1]));
    }
}
