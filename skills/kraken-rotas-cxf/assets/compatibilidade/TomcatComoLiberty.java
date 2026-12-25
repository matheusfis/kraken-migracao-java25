package exemplo.compatibilidade;

import org.apache.tomcat.util.buf.EncodedSolidusHandling;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Aceita os endereços que o Liberty aceitava e o Tomcat recusa com 400. */
@Configuration(proxyBeanMethods = false)
public class TomcatComoLiberty {
    private static final String SEM_CODIFICAR = "\"<>[\\]^`{|}";

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> enderecosComoAntes() {
        return fabrica -> fabrica.addConnectorCustomizers(conector -> {
            conector.setProperty("relaxedQueryChars", SEM_CODIFICAR);                                  // E4
            conector.setProperty("relaxedPathChars", SEM_CODIFICAR);                                   // E4
            conector.setEncodedSolidusHandling(EncodedSolidusHandling.DECODE.getValue());              // E3
            conector.setEncodedReverseSolidusHandling(EncodedSolidusHandling.DECODE.getValue());       // E9
            conector.setAllowBackslash(true);                                                          // E9
            conector.setProperty("maxHeaderCount", "1000");                                            // E11
        });
    }
}
