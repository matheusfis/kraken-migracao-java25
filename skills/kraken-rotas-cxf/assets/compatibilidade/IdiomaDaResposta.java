package exemplo.compatibilidade;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;

/** F12: o Liberty manda Content-Language em toda resposta. TROCAR "en-US" pelo valor que está nas gravações. */
@Configuration(proxyBeanMethods = false)
public class IdiomaDaResposta {

    @Bean
    FilterRegistrationBean<Filter> idioma() {
        FilterRegistrationBean<Filter> registro = new FilterRegistrationBean<>((pedido, resposta, cadeia) -> {
            ((HttpServletResponse) resposta).setHeader(HttpHeaders.CONTENT_LANGUAGE, "en-US");
            cadeia.doFilter(pedido, resposta);
        });
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }
}
