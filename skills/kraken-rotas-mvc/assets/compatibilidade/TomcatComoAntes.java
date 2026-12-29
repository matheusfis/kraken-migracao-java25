package exemplo.compatibilidade;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.catalina.connector.Connector;
import org.apache.coyote.Adapter;
import org.apache.coyote.Processor;
import org.apache.coyote.http11.AbstractHttp11Protocol;
import org.apache.coyote.http11.Http11NioProtocol;
import org.apache.coyote.http11.Http11Processor;
import org.apache.tomcat.util.buf.EncodedSolidusHandling;
import org.apache.tomcat.util.buf.MessageBytes;
import org.apache.tomcat.util.http.parser.HttpParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Aproxima o Tomcat do que o Liberty 17 aceitava na linha do pedido. */
@Configuration(proxyBeanMethods = false)
class TomcatComoAntes {

    private static final String SEM_CODIFICAR = "\"<>[\\]^`{|}";

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> linhaDoPedidoComoAntes(
            @Value("${compatibilidade.tomcat-tolerante:false}") boolean tolerante) {
        return tomcat -> {
            if (tolerante) {
                tomcat.setProtocol(Tolerante.class.getName());
            }
            tomcat.addConnectorCustomizers(TomcatComoAntes::ajustar);
            // quem manda "/app" para "/app/" e a ServidorComoAntes, com o endereco inteiro
            tomcat.addContextCustomizers(contexto -> contexto.setMapperContextRootRedirectEnabled(false));
        };
    }

    /**
     * Acento em ISO-8859-1 (S%E3o) nao e UTF-8 valido, e o Tomcat recusaria com 400. Quem le os parametros do contrato
     * antigo e a classe Textos, sempre em UTF-8.
     */
    private static void ajustar(Connector conector) {
        conector.setProperty("relaxedQueryChars", SEM_CODIFICAR);
        conector.setProperty("relaxedPathChars", SEM_CODIFICAR);
        conector.setProperty("maxHeaderCount", "1000");
        conector.setEncodedSolidusHandling(EncodedSolidusHandling.DECODE.getValue());
        conector.setEncodedReverseSolidusHandling(EncodedSolidusHandling.DECODE.getValue());
        conector.setAllowBackslash(true);
        conector.setURIEncoding("ISO-8859-1");
        conector.setUseBodyEncodingForURI(true);
    }

    /**
     * Opcional, porque usa classes internas do Tomcat, que podem mudar de uma versao para outra. Ligue com
     * {@code compatibilidade.tomcat-tolerante=true} so se o log de acesso mostrar acento cru no endereco
     * ("filtro=S&#227;o") ou nome de servidor com sublinhado.
     */
    public static final class Tolerante extends Http11NioProtocol {

        private HttpParser leitor;

        @Override
        public HttpParser getHttpParser() {
            if (leitor == null) {
                leitor = new LeitorComAcento(getRelaxedPathChars(), getRelaxedQueryChars());
            }
            return leitor;
        }

        @Override
        protected Processor createProcessor() {
            return new HostComSublinhado(this, getAdapter());
        }
    }

    private static final class LeitorComAcento extends HttpParser {

        LeitorComAcento(String noCaminho, String naConsulta) {
            super(noCaminho, naConsulta);
        }

        private static boolean acento(int letra) {
            return letra < 0 || letra > 127;
        }

        @Override
        public boolean isQueryRelaxed(int letra) {
            return acento(letra) || super.isQueryRelaxed(letra);
        }

        @Override
        public boolean isAbsolutePathRelaxed(int letra) {
            return acento(letra) || super.isAbsolutePathRelaxed(letra);
        }

        @Override
        public boolean isNotRequestTargetRelaxed(int letra) {
            return !acento(letra) && super.isNotRequestTargetRelaxed(letra);
        }
    }

    /** Nome de servidor com sublinhado ("meu_servico"), comum em rede interna. O Tomcat recusa com 400. */
    private static final class HostComSublinhado extends Http11Processor {

        private static final Pattern NOME = Pattern.compile("([\\w.-]*_[\\w.-]*)(?::(\\d{0,5}))?");

        HostComSublinhado(AbstractHttp11Protocol<?> protocolo, Adapter adaptador) {
            super(protocolo, adaptador);
        }

        @Override
        protected void parseHost(MessageBytes host) {
            Matcher partes = NOME.matcher(host == null || host.isNull() ? "" : host.toString());
            if (!partes.matches()) {
                super.parseHost(host);
                return;
            }
            request.serverName().setString(partes.group(1));
            if (partes.group(2) != null && !partes.group(2).isEmpty()) {
                request.setServerPort(Integer.parseInt(partes.group(2)));
            }
        }
    }
}
