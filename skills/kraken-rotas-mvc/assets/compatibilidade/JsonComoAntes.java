package exemplo.compatibilidade;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.chrono.IsoChronology;
import java.time.temporal.TemporalUnit;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.util.ReflectionUtils;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AccessorNamingStrategy;
import tools.jackson.databind.introspect.AnnotatedClass;
import tools.jackson.databind.introspect.DefaultAccessorNamingStrategy;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * Faz o Jackson 3 ler e escrever o JSON que o Jackson 1 ou 2 do servico antigo lia e escrevia.
 *
 * <p>Se o servico antigo tinha um ObjectMapper proprio (ContextResolver), repita cada opcao dele em um
 * JsonMapperBuilderCustomizer do servico, sem {@code @Order}: ele roda depois deste e ganha.
 */
@Configuration(proxyBeanMethods = false)
class JsonComoAntes {

    @Bean
    @Order(1)
    JsonMapperBuilderCustomizer mapeadorComoAntes(
            @Value("${compatibilidade.modulo-de-datas:false}") boolean comModuloDeDatas) {
        return json -> json.configureForJackson2()
                .accessorNaming(new NomesAntigos())
                .addModule(comModuloDeDatas ? soTextosDeAntes() : textosEDatasDeAntes())
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /** Nomes do Jackson 1 e 2: getCPF vira cpf e getVParcela vira vparcela. O Jackson 3 escreveria CPF e VParcela. */
    private static final class NomesAntigos extends DefaultAccessorNamingStrategy.Provider {

        @Override
        public AccessorNamingStrategy forPOJO(MapperConfig<?> configuracao, AnnotatedClass classe) {
            return new DefaultAccessorNamingStrategy(configuracao, classe, "set", "get", "is", null) {
                @Override
                protected String stdManglePropertyName(String metodo, int inicio) {
                    return minusculasNoComeco(metodo.substring(inicio));
                }
            };
        }

        private static String minusculasNoComeco(String nome) {
            StringBuilder antigo = new StringBuilder(nome);
            for (int i = 0; i < nome.length() && Character.isUpperCase(nome.charAt(i)); i++) {
                antigo.setCharAt(i, Character.toLowerCase(nome.charAt(i)));
            }
            return antigo.isEmpty() ? null : antigo.toString();
        }
    }

    /** O Locale saia como "pt_BR", e hoje sairia como "pt-BR". */
    private static SimpleModule soTextosDeAntes() {
        return new SimpleModule("textos-como-antes").addSerializer(Locale.class, ToStringSerializer.instance);
    }

    /**
     * Sem o modulo de datas, o Jackson antigo escrevia LocalDate e parecidas como um objeto comum:
     * {@code {"year":2026,"month":"DECEMBER",...}}. Se o servico antigo registrava o JavaTimeModule, ligue
     * {@code compatibilidade.modulo-de-datas=true}.
     */
    private static SimpleModule textosEDatasDeAntes() {
        return soTextosDeAntes()
                .addSerializer(new ComoObjeto<>(LocalDate.class, "year", "month", "dayOfMonth", "dayOfWeek", "era",
                        "dayOfYear", "leapYear", "monthValue", "chronology"))
                .addSerializer(new ComoObjeto<>(LocalDateTime.class, "year", "month", "dayOfMonth", "dayOfWeek",
                        "dayOfYear", "monthValue", "hour", "minute", "second", "nano", "chronology"))
                .addSerializer(new ComoObjeto<>(LocalTime.class, "hour", "minute", "second", "nano"))
                .addSerializer(new ComoObjeto<>(YearMonth.class, "year", "month", "leapYear", "monthValue"))
                .addSerializer(Month.class, ToStringSerializer.instance)
                .addSerializer(new ComoObjeto<>(Instant.class, "nano", "epochSecond"))
                .addSerializer(new ComoObjeto<>(Duration.class, "seconds", "units", "zero", "negative", "nano"))
                .addSerializer(new ComoObjeto<>(IsoChronology.class, "calendarType", "id"));
    }

    private static final class ComoObjeto<T> extends StdSerializer<T> {

        private final List<String> campos;

        ComoObjeto(Class<T> tipo, String... campos) {
            super(tipo);
            this.campos = List.of(campos);
        }

        @Override
        public void serialize(T valor, JsonGenerator json, SerializationContext contexto) {
            json.writeStartObject();
            for (String campo : campos) {
                Method leitura = BeanUtils.getPropertyDescriptor(handledType(), campo).getReadMethod();
                json.writePOJOProperty(campo, simples(ReflectionUtils.invokeMethod(leitura, valor)));
            }
            json.writeEndObject();
        }

        private static Object simples(Object lido) {
            return lido instanceof Collection<?> unidades
                    ? unidades.stream().map(unidade -> ((Enum<?>) (TemporalUnit) unidade).name()).toList() : lido;
        }
    }
}
