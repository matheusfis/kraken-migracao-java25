package exemplo.compatibilidade;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quem fazia o JSON no servico antigo, como esta em {@code compatibilidade.json}: {@code liberty}, a versao do Jackson
 * que estava no WAR, como {@code 2.8.11}, ou {@code outro}, quando nao era o Jackson.
 */
record VersaoDoJson(int maior, int menor, int correcao) {

    static final String LIBERTY = "liberty";

    private static final Pattern NUMERO = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?.*");

    /** Sem essa resposta o servico nao sobe, porque a diferenca apareceria so no consumidor. */
    static VersaoDoJson de(String motor) {
        if (motor.equals(LIBERTY)) {
            return new VersaoDoJson(1, 6, 2);
        }
        if (motor.equals("outro")) {
            return new VersaoDoJson(3, 0, 0);
        }
        Matcher numero = NUMERO.matcher(motor);
        if (!numero.matches()) {
            throw new IllegalStateException("Diga em compatibilidade.json, no application.properties, quem fazia o JSON"
                    + " no servico antigo: liberty, a versao do jackson-databind que estava no WAR, como 2.8.11,"
                    + " ou outro. O inventario do Kraken mostra em motorJson. Hoje esta escrito: \"" + motor + "\"");
        }
        int correcao = numero.group(3) == null ? 99 : Integer.parseInt(numero.group(3));
        return new VersaoDoJson(Integer.parseInt(numero.group(1)), Integer.parseInt(numero.group(2)), correcao);
    }

    boolean antesDe(int maior, int menor) {
        return antesDe(maior, menor, 0);
    }

    boolean antesDe(int maior, int menor, int correcao) {
        return emOrdem() < new VersaoDoJson(maior, menor, correcao).emOrdem();
    }

    boolean eh(int maior, int menor, int correcao) {
        return equals(new VersaoDoJson(maior, menor, correcao));
    }

    private int emOrdem() {
        return maior * 1_000_000 + menor * 1_000 + correcao;
    }
}
