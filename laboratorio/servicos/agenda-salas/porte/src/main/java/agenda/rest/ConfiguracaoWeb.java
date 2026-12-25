package agenda.rest;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class ConfiguracaoWeb implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(new RastreioDoPedido());
    }
}
