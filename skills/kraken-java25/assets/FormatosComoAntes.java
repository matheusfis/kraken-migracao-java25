package exemplo;

import java.text.DateFormatSymbols;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Textos de moeda e de data em portugues do Brasil como o Java 8 escrevia.
 * O Java novo troca o espaco da moeda por um caractere invisivel diferente (G1) e muda os nomes de mes e de dia (G2).
 * Como em qualquer NumberFormat e SimpleDateFormat, crie um objeto por uso: eles nao aceitam chamadas ao mesmo tempo.
 */
public final class FormatosComoAntes {

    private static final Locale BRASIL = Locale.of("pt", "BR");

    private FormatosComoAntes() {
    }

    /** No lugar de NumberFormat.getCurrencyInstance em pt-BR. */
    public static NumberFormat moeda() {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(BRASIL);
        simbolos.setDecimalSeparator(',');
        simbolos.setMonetaryDecimalSeparator(',');
        simbolos.setGroupingSeparator('.');
        simbolos.setMonetaryGroupingSeparator('.');
        simbolos.setMinusSign('-');
        return new DecimalFormat("'R$' #,##0.00;-'R$' #,##0.00", simbolos);
    }

    /** No lugar de new SimpleDateFormat(padrao, pt-BR), para padroes com MMM, MMMM, EEE ou EEEE. */
    public static SimpleDateFormat data(String padrao) {
        return new SimpleDateFormat(padrao, nomesDoJava8());
    }

    /** No lugar de DateFormat.getDateInstance em pt-BR. */
    public static SimpleDateFormat dataCurta() {
        return data("dd/MM/yy");
    }

    public static SimpleDateFormat dataMedia() {
        return data("dd/MM/yyyy");
    }

    public static SimpleDateFormat dataLonga() {
        return data("d' de 'MMMM' de 'yyyy");
    }

    public static SimpleDateFormat dataCompleta() {
        return data("EEEE, d' de 'MMMM' de 'yyyy");
    }

    /** No lugar de Date.toString(), que passou a escrever GMT-03:00 onde escrevia BRT (G12). */
    public static SimpleDateFormat dataComoToString() {
        DateFormatSymbols nomes = new DateFormatSymbols(Locale.US);
        nomes.setZoneStrings(new DateFormatSymbols(BRASIL).getZoneStrings());
        return new SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy", nomes);
    }

    private static DateFormatSymbols nomesDoJava8() {
        DateFormatSymbols nomes = new DateFormatSymbols(BRASIL);
        nomes.setMonths(new String[] {"Janeiro", "Fevereiro", "Mar\u00e7o", "Abril", "Maio", "Junho", "Julho", "Agosto",
            "Setembro", "Outubro", "Novembro", "Dezembro", ""});
        nomes.setShortMonths(new String[] {"jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez", ""});
        nomes.setWeekdays(new String[] {"", "Domingo", "Segunda-feira", "Ter\u00e7a-feira", "Quarta-feira", "Quinta-feira",
            "Sexta-feira", "S\u00e1bado"});
        nomes.setShortWeekdays(new String[] {"", "Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "S\u00e1b"});
        return nomes;
    }
}
