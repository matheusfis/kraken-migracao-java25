package exemplo.compatibilidade;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Calendar;
import java.util.Date;
import java.util.Set;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.ValueDeserializerModifier;
import tools.jackson.databind.deser.std.DelegatingDeserializer;

/**
 * Recusa, no corpo do pedido, o texto que o Jackson do servico antigo recusava e o Jackson 3 aceita, como "null" em um
 * numero ou "TRUE" em um boolean. Quem manda errado continua recebendo o mesmo erro, e nao um 200 com valor trocado.
 *
 * <p>As versoes vieram de rodar os mesmos valores em 25 versoes do Jackson, da 1.6 a 2.20.
 */
final class LeituraDeAntes extends ValueDeserializerModifier {

    private static final Set<Class<?>> PRIMITIVOS_GRANDES = Set.of(int.class, long.class, float.class, double.class);
    private static final Set<Class<?>> OUTROS_NUMEROS =
            Set.of(byte.class, Byte.class, short.class, Short.class, Integer.class, Long.class, Float.class,
                    Double.class);
    private static final Set<Class<?>> DECIMAIS = Set.of(BigDecimal.class, BigInteger.class);
    private static final Set<Class<?>> LOGICOS = Set.of(boolean.class, Boolean.class);
    private static final Set<Class<?>> LETRAS = Set.of(char.class, Character.class);

    private final VersaoDoJson versao;

    LeituraDeAntes(VersaoDoJson versao) {
        this.versao = versao;
    }

    @Override
    public ValueDeserializer<?> modifyDeserializer(DeserializationConfig opcoes, BeanDescription.Supplier classe,
            ValueDeserializer<?> leitor) {
        Class<?> tipo = classe.getBeanClass();
        boolean conferido = PRIMITIVOS_GRANDES.contains(tipo) || OUTROS_NUMEROS.contains(tipo)
                || DECIMAIS.contains(tipo) || LOGICOS.contains(tipo) || LETRAS.contains(tipo)
                || Date.class.isAssignableFrom(tipo) || Calendar.class.isAssignableFrom(tipo);
        return conferido ? new Conferido(tipo, leitor) : leitor;
    }

    @Override
    public ValueDeserializer<?> modifyEnumDeserializer(DeserializationConfig opcoes, JavaType tipo,
            BeanDescription.Supplier classe, ValueDeserializer<?> leitor) {
        return new Conferido(tipo.getRawClass(), leitor);
    }

    private boolean recusava(Class<?> tipo, String escrito) {
        String texto = escrito.trim();
        if (tipo.isEnum()) {
            return texto.matches("\\d+") ? versao.antesDe(2, 4) : versao.antesDe(2, 12) && !texto.equals(escrito);
        }
        if (texto.equals("null")) {
            return recusavaNull(tipo);
        }
        if (LOGICOS.contains(tipo)) {
            return recusavaLogico(texto);
        }
        if (LETRAS.contains(tipo)) {
            return escrito.isEmpty() && versao.antesDe(1, 9);
        }
        return texto.isEmpty() && (PRIMITIVOS_GRANDES.contains(tipo) && versao.antesDe(1, 9)
                || tipo == Timestamp.class && versao.antesDe(2, 7));
    }

    private boolean recusavaNull(Class<?> tipo) {
        if (LETRAS.contains(tipo)) {
            return versao.antesDe(2, 12);
        }
        if (DECIMAIS.contains(tipo)) {
            return versao.antesDe(2, 9);
        }
        return tipo == Timestamp.class ? versao.antesDe(2, 7) : versao.antesDe(2, 3);
    }

    private boolean recusavaLogico(String texto) {
        return switch (texto) {
            case "" -> versao.antesDe(1, 7);
            case "True", "False" -> versao.antesDe(2, 3);
            case "TRUE", "FALSE" -> versao.antesDe(2, 12);
            default -> false;
        };
    }

    private final class Conferido extends DelegatingDeserializer {

        private final Class<?> tipo;

        Conferido(Class<?> tipo, ValueDeserializer<?> leitor) {
            super(leitor);
            this.tipo = tipo;
        }

        @Override
        protected ValueDeserializer<?> newDelegatingInstance(ValueDeserializer<?> leitor) {
            return new Conferido(tipo, leitor);
        }

        @Override
        public Object deserialize(JsonParser json, DeserializationContext contexto) {
            if (!json.hasToken(JsonToken.VALUE_STRING)) {
                return super.deserialize(json, contexto);
            }
            String texto = json.getString();
            if (tipo == Timestamp.class && versao.antesDe(1, 7)) {
                return carimboDoLiberty(texto, contexto);
            }
            if (recusava(tipo, texto)) {
                return contexto.handleWeirdStringValue(tipo, texto, "o servico antigo recusava este texto");
            }
            return super.deserialize(json, contexto);
        }

        /** No JSON do Liberty, o Timestamp em texto so valia como {@code 2026-01-05 10:00:00}, no fuso do servidor. */
        private Object carimboDoLiberty(String texto, DeserializationContext contexto) {
            try {
                return Timestamp.valueOf(texto.trim());
            } catch (IllegalArgumentException e) {
                return contexto.handleWeirdStringValue(tipo, texto, "o servico antigo recusava este texto");
            }
        }
    }
}
