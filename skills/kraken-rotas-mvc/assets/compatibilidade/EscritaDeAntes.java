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
import org.springframework.util.ReflectionUtils;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.jdk.JavaUtilDateSerializer;
import tools.jackson.databind.ser.std.StdSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

/** Os tipos do Java que o Jackson 3 escreve de outro jeito no corpo da resposta. */
final class EscritaDeAntes {

    private EscritaDeAntes() {
    }

    /** O Locale saia como "pt_BR", e hoje sairia como "pt-BR". O Month saia pelo nome, e hoje sairia como 0. */
    static SimpleModule textos(VersaoDoJson versao) {
        SimpleModule modulo = new SimpleModule("escrita-como-antes")
                .addSerializer(Locale.class, ToStringSerializer.instance)
                .addSerializer(Month.class, ToStringSerializer.instance)
                .addSerializer(new DiaDoBanco(versao));
        return versao.antesDe(2, 6) ? modulo.addKeySerializer(Enum.class, new EnumComoChave()) : modulo;
    }

    /**
     * Sem o modulo de datas, o Jackson antigo escrevia LocalDate e parecidas como um objeto comum:
     * {@code {"year":2026,"month":"DECEMBER",...}}. Se o servico antigo registrava o JavaTimeModule, ligue
     * {@code compatibilidade.modulo-de-datas=true}.
     */
    static SimpleModule textosEDatas(VersaoDoJson versao) {
        return textos(versao)
                .addSerializer(new ComoObjeto<>(LocalDate.class, "year", "month", "dayOfMonth", "dayOfWeek", "era",
                        "dayOfYear", "leapYear", "monthValue", "chronology"))
                .addSerializer(new ComoObjeto<>(LocalDateTime.class, "year", "month", "dayOfMonth", "dayOfWeek",
                        "dayOfYear", "monthValue", "hour", "minute", "second", "nano", "chronology"))
                .addSerializer(new ComoObjeto<>(LocalTime.class, "hour", "minute", "second", "nano"))
                .addSerializer(new ComoObjeto<>(YearMonth.class, "year", "month", "leapYear", "monthValue"))
                .addSerializer(new ComoObjeto<>(Instant.class, "nano", "epochSecond"))
                .addSerializer(new ComoObjeto<>(Duration.class, "seconds", "units", "zero", "negative", "nano"))
                .addSerializer(new ComoObjeto<>(IsoChronology.class, "calendarType", "id"));
    }

    /**
     * O java.sql.Date saia so com o dia, {@code "2026-01-05"}, e hoje sairia em milissegundos. Da versao 2.9 em diante,
     * isso ja dependia de a data sair em texto. Com {@code @JsonFormat} no campo, vale o formato dele.
     */
    private static final class DiaDoBanco extends StdSerializer<java.sql.Date> {

        private final VersaoDoJson versao;

        DiaDoBanco(VersaoDoJson versao) {
            super(java.sql.Date.class);
            this.versao = versao;
        }

        @Override
        public ValueSerializer<?> createContextual(SerializationContext contexto, BeanProperty campo) {
            ValueSerializer<?> comum = JavaUtilDateSerializer.instance.createContextual(contexto, campo);
            return comum == JavaUtilDateSerializer.instance ? this : comum;
        }

        @Override
        public void serialize(java.sql.Date dia, JsonGenerator json, SerializationContext contexto) {
            if (versao.antesDe(2, 9) || !contexto.isEnabled(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)) {
                json.writeString(dia.toString());
            } else {
                json.writeNumber(dia.getTime());
            }
        }
    }

    /** Ate a 2.5, o enum que era chave de um Map saia pelo toString, e nao pelo nome. */
    @SuppressWarnings("rawtypes")
    private static final class EnumComoChave extends StdSerializer<Enum> {

        EnumComoChave() {
            super(Enum.class);
        }

        @Override
        public void serialize(Enum chave, JsonGenerator json, SerializationContext contexto) {
            json.writeName(chave.toString());
        }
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
