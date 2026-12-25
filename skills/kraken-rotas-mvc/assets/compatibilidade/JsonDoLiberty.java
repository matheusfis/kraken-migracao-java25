package exemplo.compatibilidade;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.EOFException;
import java.lang.reflect.Type;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;

/**
 * O JSON que vinha do proprio Liberty. Ligue com {@code compatibilidade.json=liberty} so quando o WAR antigo nao
 * trazia um provedor de JSON. Nele as anotacoes do Jackson nao valiam, as do JAXB valiam, e campo nulo nao saia.
 *
 * <p>Pede a dependencia tools.jackson.module:jackson-module-jakarta-xmlbind-annotations.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "compatibilidade.json", havingValue = "liberty")
class JsonDoLiberty {

    @Bean
    @Order(2)
    JsonMapperBuilderCustomizer mapeadorDoLiberty() {
        return json -> json.annotationIntrospector(new JakartaXmlBindAnnotationIntrospector())
                .changeDefaultPropertyInclusion(regra -> regra.withValueInclusion(JsonInclude.Include.NON_NULL));
    }

    /** Corpo vazio era erro 500. O texto "null" continua valendo nulo. A condicao se repete por causa da varredura. */
    @ControllerAdvice
    @ConditionalOnProperty(name = "compatibilidade.json", havingValue = "liberty")
    static class CorpoVazio extends RequestBodyAdviceAdapter {

        @Override
        public boolean supports(MethodParameter parametro, Type tipo,
                Class<? extends HttpMessageConverter<?>> conversor) {
            return JacksonJsonHttpMessageConverter.class.isAssignableFrom(conversor)
                    && RotasComoAntes.legado(parametro.getContainingClass());
        }

        @Override
        public Object handleEmptyBody(Object corpo, HttpInputMessage pedido, MethodParameter parametro, Type tipo,
                Class<? extends HttpMessageConverter<?>> conversor) {
            EOFException motivo = new EOFException("No content to map to Object due to end of input");
            throw new HttpMessageNotReadableException("Corpo vazio", motivo, pedido);
        }
    }
}
