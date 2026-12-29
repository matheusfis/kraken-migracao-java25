package encomendas.api;

import encomendas.compatibilidade.ClienteComoAntes;
import encomendas.compatibilidade.ConexaoComoAntes;
import org.springframework.boot.web.error.ErrorPage;
import org.springframework.boot.web.error.ErrorPageRegistrar;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class Configuracao implements WebMvcConfigurer {

    @Bean
    FilterRegistrationBean<OrigemServletFilter> origem() {
        FilterRegistrationBean<OrigemServletFilter> filtro = new FilterRegistrationBean<>(new OrigemServletFilter());
        filtro.addUrlPatterns("/api/*");
        filtro.setOrder(1);
        return filtro;
    }

    @Bean
    FilterRegistrationBean<VerboFilter> verbo() {
        FilterRegistrationBean<VerboFilter> filtro = new FilterRegistrationBean<>(new VerboFilter());
        filtro.addUrlPatterns("/api/v2/*");
        filtro.setOrder(2);
        return filtro;
    }

    @Bean
    ErrorPageRegistrar paginasDeErro() {
        return paginas -> paginas.addErrorPages(new ErrorPage(HttpStatus.NOT_FOUND, "/docs/nao-encontrado.json"));
    }

    @Bean
    RestClient clienteDeCidades() {
        return ClienteComoAntes.criar("liberty", new ConexaoComoAntes());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(new ParceiroFilter());
    }
}
