package almox.rest;

import almox.compatibilidade.Conversor;
import almox.modelo.Periodo;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConversorDePeriodo {

    @Bean
    Conversor<Periodo> periodo() {
        return new Conversor<>(Periodo.class, texto -> texto == null || texto.isEmpty() ? null : Periodo.ler(texto));
    }
}
