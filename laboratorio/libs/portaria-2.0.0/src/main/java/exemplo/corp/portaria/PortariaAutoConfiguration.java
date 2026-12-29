package exemplo.corp.portaria;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Liga as pecas da lib sozinha, como o Liberty fazia com o @Provider. O servico troca cada uma declarando a dele. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class PortariaAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    CanalInterceptor canalInterceptor(Environment ambiente) {
        return new CanalInterceptor(ambiente.getProperty("CANAIS_PERMITIDOS", "APP,WEB,AGENCIA"));
    }

    @Bean
    WebMvcConfigurer registroDaPortaria(CanalInterceptor canal) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registro) {
                registro.addInterceptor(canal).order(-1000);
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean
    SemCacheFilter semCacheFilter() {
        return new SemCacheFilter();
    }

    @Bean
    @ConditionalOnMissingBean
    @Order(-1000)
    RegraAdvice regraAdvice() {
        return new RegraAdvice();
    }
}
