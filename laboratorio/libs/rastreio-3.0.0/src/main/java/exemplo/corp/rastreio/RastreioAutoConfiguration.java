package exemplo.corp.rastreio;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Liga o rastreio em todo servico que declara a lib. Para desligar: corp.rastreio.enabled=false. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(name = "corp.rastreio.enabled", matchIfMissing = true)
public class RastreioAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    RastreioInterceptor rastreioInterceptor() {
        return new RastreioInterceptor();
    }

    @Bean
    WebMvcConfigurer registroDoRastreio(RastreioInterceptor rastreio) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registro) {
                registro.addInterceptor(rastreio);
            }
        };
    }
}
