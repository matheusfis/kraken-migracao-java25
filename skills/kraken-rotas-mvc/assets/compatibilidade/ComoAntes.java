package exemplo.compatibilidade;

import jakarta.servlet.Filter;
import jakarta.validation.Validator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.webmvc.autoconfigure.WebMvcRegistrations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.mvc.method.annotation.ExceptionHandlerExceptionResolver;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Liga a compatibilidade com o JAX-RS do Liberty 17. Basta este pacote estar dentro do pacote do
 * {@code @SpringBootApplication}. Fora dele, use {@code @Import(ComoAntes.class)}.
 *
 * <p>So os controllers com {@link ContratoLegado} mudam. As opcoes estao em {@code compatibilidade.*}, no
 * application.properties.
 */
@Configuration(proxyBeanMethods = false)
@Import({JsonComoAntes.class, JsonDoLiberty.class, TomcatComoAntes.class, PaginaDeErro.class})
public class ComoAntes {

    /** Com 32 KB guardados, o Liberty ja mandava a resposta em pedacos. Abaixo disso, ela saia com Content-Length. */
    private static final int GUARDA = 32 * 1024 - 1;

    @Bean
    static WebMvcRegistrations pecasDoSpring(ObjectProvider<Conversor<?>> conversores,
            ObjectProvider<Validator> validador, @Value("${compatibilidade.json:}") String json) {
        boolean jsonDoLiberty = json.equals("liberty");
        return new WebMvcRegistrations() {

            @Override
            public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
                return new RotasComoAntes();
            }

            @Override
            public RequestMappingHandlerAdapter getRequestMappingHandlerAdapter() {
                Conversao conversao = new Conversao(conversores.stream().toList());
                return new AdaptadorComoAntes(new ParametrosComoAntes(conversao), validador.getObject(),
                        jsonDoLiberty);
            }

            @Override
            public ExceptionHandlerExceptionResolver getExceptionHandlerExceptionResolver() {
                return new TratadoresComoAntes(jsonDoLiberty);
            }
        };
    }

    /** O Tomcat guarda so 8 KB. Vem antes de todos, porque depois do primeiro byte escrito nao da mais para mudar. */
    @Bean
    FilterRegistrationBean<Filter> guardaDaResposta() {
        FilterRegistrationBean<Filter> filtro = new FilterRegistrationBean<>((pedido, resposta, segue) -> {
            resposta.setBufferSize(GUARDA);
            segue.doFilter(pedido, resposta);
        });
        filtro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return filtro;
    }

    @Bean
    CabecalhosDoServidor cabecalhosDoServidor() {
        return new CabecalhosDoServidor();
    }

    @Bean
    @ConditionalOnProperty("compatibilidade.idioma")
    IdiomaDaResposta idiomaDaResposta(@Value("${compatibilidade.idioma}") String idioma) {
        return new IdiomaDaResposta(idioma);
    }
}
