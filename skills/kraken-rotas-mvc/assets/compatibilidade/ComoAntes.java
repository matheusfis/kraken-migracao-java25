package exemplo.compatibilidade;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.validation.Validator;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.error.ErrorPageRegistrar;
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

    private static final String REPETIR_POST = "sun.net.http.retryPost";

    /* O Liberty ja subia assim. Sem isto, o Java manda o mesmo POST duas vezes quando a conexao cai sem resposta. */
    static {
        if (System.getProperty(REPETIR_POST) == null) {
            System.setProperty(REPETIR_POST, "false");
        }
    }

    /** Com 32 KB guardados, o Liberty ja mandava a resposta em pedacos. Abaixo disso, ela saia com Content-Length. */
    private static final int GUARDA = 32 * 1024 - 1;

    @Bean
    static WebMvcRegistrations pecasDoSpring(ObjectProvider<Conversor<?>> conversores,
            ObjectProvider<AntesDaEscolha> filtros, ObjectProvider<Validator> validador,
            @Value("${compatibilidade.json:}") String json) {
        boolean jsonDoLiberty = json.equals("liberty");
        return new WebMvcRegistrations() {

            @Override
            public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
                return new RotasComoAntes(filtros.orderedStream().toList());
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

    /**
     * Logo depois dos tres primeiros desta camada e antes de qualquer filtro do servico, inclusive na pagina de
     * erro.
     */
    @Bean
    FilterRegistrationBean<ServidorComoAntes> servidorComoAntes(ObjectProvider<ErrorPageRegistrar> paginas,
            @Value("${spring.web.error.path:/error}") String paginaDaCamada) {
        FilterRegistrationBean<ServidorComoAntes> filtro =
                new FilterRegistrationBean<>(new ServidorComoAntes(paginas, paginaDaCamada));
        filtro.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        filtro.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        return filtro;
    }

    /** So trabalha quando existe a pasta src/main/resources/webapp. */
    @Bean
    ArquivosComoAntes arquivosComoAntes(@Value("${compatibilidade.pagina-inicial:index.html}") String paginaInicial,
            @Value("${compatibilidade.tipos-de-arquivo:}") List<String> tipos) throws IOException {
        return new ArquivosComoAntes(paginaInicial, tipos);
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
