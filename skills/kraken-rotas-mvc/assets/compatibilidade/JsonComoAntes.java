package exemplo.compatibilidade;

import java.text.DateFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AccessorNamingStrategy;
import tools.jackson.databind.introspect.AnnotatedClass;
import tools.jackson.databind.introspect.DefaultAccessorNamingStrategy;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.util.StdDateFormat;

/**
 * Faz o Jackson 3 ler e escrever o JSON que o Jackson 1 ou 2 do servico antigo lia e escrevia. A propriedade
 * {@code compatibilidade.json} diz qual era: veja {@link VersaoDoJson}.
 *
 * <p>Se o servico antigo tinha um ObjectMapper proprio (ContextResolver), repita cada opcao dele em um
 * JsonMapperBuilderCustomizer do servico, sem {@code @Order}: ele roda depois deste e ganha. Nao tente consertar ali um
 * valor que passou a ser aceito ou recusado no corpo do pedido: isso depende da versao, e quem cuida e esta classe.
 */
@Configuration(proxyBeanMethods = false)
class JsonComoAntes {

    @Bean
    @Order(1)
    JsonMapperBuilderCustomizer mapeadorComoAntes(@Value("${compatibilidade.json:}") String motor,
            @Value("${compatibilidade.modulo-de-datas:false}") boolean comModuloDeDatas) {
        VersaoDoJson versao = VersaoDoJson.de(motor);
        return json -> json.configureForJackson2()
                .accessorNaming(new NomesAntigos())
                .addModule(comModuloDeDatas ? EscritaDeAntes.textos(versao) : EscritaDeAntes.textosEDatas(versao))
                .addModule(new SimpleModule("leitura-como-antes").setDeserializerModifier(new LeituraDeAntes(versao)))
                .defaultDateFormat(datas(versao, json.baseSettings().getDateFormat()))
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(JsonWriteFeature.COMBINE_UNICODE_SURROGATES_IN_UTF8);
    }

    /** O mesmo JSON fora das rotas, para o cliente que chama outro sistema. */
    static JsonMapper mapeador(String motor) {
        JsonMapper.Builder json = JsonMapper.builder();
        new JsonComoAntes().mapeadorComoAntes(motor, false).customize(json);
        if (motor.equals(VersaoDoJson.LIBERTY)) {
            new JsonDoLiberty().mapeadorDoLiberty().customize(json);
        }
        return json.build();
    }

    /** Um formato que o servico ja escolheu, como o de spring.jackson.date-format, continua valendo. */
    private static DateFormat datas(VersaoDoJson versao, DateFormat atual) {
        return atual instanceof StdDateFormat ? new DatasDeAntes(versao) : atual;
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
}
