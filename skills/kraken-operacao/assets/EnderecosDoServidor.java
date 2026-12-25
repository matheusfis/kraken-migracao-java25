package exemplo;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Responde aos enderecos que o Liberty publicava fora do endereco base da aplicacao, como "/" e "/health".
 * Quem chama costuma ser o balanceador ou a monitoracao. Deixe aqui so os que alguem usa, com o corpo que esta na gravacao.
 */
@Configuration(proxyBeanMethods = false)
class EnderecosDoServidor {

    /** O que responder enquanto o servico esta pronto. TROCAR pelo que esta na gravacao. */
    private static final Map<String, Pagina> PAGINAS = Map.of(
            "/", new Pagina("text/html;charset=UTF-8", ""),
            "/health", new Pagina("application/json", "{\"checks\":[],\"status\":\"UP\"}"));

    private record Pagina(String tipo, String corpo) {
    }

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> enderecosForaDaAplicacao(ApplicationAvailability estado) {
        return servidor -> servidor.addEngineValves(new Porteiro(estado));
    }

    /** Fica na entrada do Tomcat, antes da escolha da aplicacao, e so trata os enderecos da lista. */
    private static final class Porteiro extends ValveBase {

        private final ApplicationAvailability estado;

        Porteiro(ApplicationAvailability estado) {
            super(true);
            this.estado = estado;
        }

        @Override
        public void invoke(Request pedido, Response resposta) throws IOException, ServletException {
            Pagina pagina = PAGINAS.get(pedido.getRequestURI());
            if (pagina == null) {
                getNext().invoke(pedido, resposta);
                return;
            }
            boolean pronto = estado.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC;
            String corpo = pronto ? pagina.corpo() : pagina.corpo().replace("UP", "DOWN");
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            resposta.setStatus(pronto ? 200 : 503);
            resposta.setContentType(pagina.tipo());
            resposta.setContentLength(bytes.length);
            resposta.getOutputStream().write(bytes);
        }
    }
}
