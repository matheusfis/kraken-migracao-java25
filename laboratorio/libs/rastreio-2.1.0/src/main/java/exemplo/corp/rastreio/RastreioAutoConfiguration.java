package exemplo.corp.rastreio;

import jakarta.servlet.Filter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;

/** A versao para Spring Boot 3. No 4, a WebMvcAutoConfiguration mudou de pacote. */
@AutoConfiguration(before = WebMvcAutoConfiguration.class)
public class RastreioAutoConfiguration {

    @Bean
    Filter rastreio() {
        return (pedido, resposta, cadeia) -> cadeia.doFilter(pedido, resposta);
    }
}
