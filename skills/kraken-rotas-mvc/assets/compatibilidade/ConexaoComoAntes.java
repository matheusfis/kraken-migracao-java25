package exemplo.compatibilidade;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.time.Duration;
import java.util.stream.Collectors;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.AbstractClientHttpRequest;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;

/**
 * A conexao do cliente JAX-RS do Liberty, que usava o HttpURLConnection: 30 segundos para conectar, 60 para receber,
 * sem seguir redirecionamento e com os mesmos cabecalhos.
 */
public class ConexaoComoAntes implements ClientHttpRequestFactory {

    /** A partir daqui o corpo saia em pedacos, sem Content-Length. */
    private static final int EM_PEDACOS = 4096;

    private Duration conectar = Duration.ofSeconds(30);
    private Duration receber = Duration.ofSeconds(60);
    private SSLSocketFactory certificados;
    private Proxy intermediario;

    /**
     * O mesmo que as propriedades {@code com.ibm.ws.jaxrs.client.connection.timeout} e {@code receive.timeout}, ou
     * que o {@code webTarget} do server.xml.
     */
    public ConexaoComoAntes tempos(Duration conectar, Duration receber) {
        this.conectar = conectar;
        this.receber = receber;
        return this;
    }

    /** O mesmo que {@code ssl.config}: {@code pacotes.getBundle("nome").createSslContext().getSocketFactory()}. */
    public ConexaoComoAntes certificados(SSLSocketFactory certificados) {
        this.certificados = certificados;
        return this;
    }

    /** O mesmo que {@code proxy.host} e {@code proxy.port}. */
    public ConexaoComoAntes intermediario(Proxy intermediario) {
        this.intermediario = intermediario;
        return this;
    }

    @Override
    public ClientHttpRequest createRequest(URI endereco, HttpMethod verbo) throws IOException {
        HttpURLConnection conexao = (HttpURLConnection) (intermediario == null ? endereco.toURL().openConnection()
                : endereco.toURL().openConnection(intermediario));
        conexao.setRequestMethod(verbo.name());
        conexao.setConnectTimeout((int) conectar.toMillis());
        conexao.setReadTimeout((int) receber.toMillis());
        conexao.setInstanceFollowRedirects(false);
        if (certificados != null && conexao instanceof HttpsURLConnection segura) {
            segura.setSSLSocketFactory(certificados);
        }
        return new Ida(conexao, endereco, verbo);
    }

    private static final class Ida extends AbstractClientHttpRequest {

        private final HttpURLConnection conexao;
        private final URI endereco;
        private final HttpMethod verbo;
        private final ByteArrayOutputStream corpo = new ByteArrayOutputStream();

        Ida(HttpURLConnection conexao, URI endereco, HttpMethod verbo) {
            this.conexao = conexao;
            this.endereco = endereco;
            this.verbo = verbo;
        }

        @Override
        public HttpMethod getMethod() {
            return verbo;
        }

        @Override
        public URI getURI() {
            return endereco;
        }

        @Override
        protected OutputStream getBodyInternal(HttpHeaders cabecalhos) {
            return corpo;
        }

        @Override
        protected ClientHttpResponse executeInternal(HttpHeaders cabecalhos) throws IOException {
            prepararCabecalhos(cabecalhos);
            cabecalhos.forEach((nome, valores) -> conexao.setRequestProperty(nome,
                    valores.stream().map(String::valueOf).collect(Collectors.joining(","))));
            if (corpo.size() > 0 || verbo.equals(HttpMethod.POST) || verbo.equals(HttpMethod.PUT)) {
                conexao.setDoOutput(true);
                if (corpo.size() >= EM_PEDACOS) {
                    conexao.setChunkedStreamingMode(EM_PEDACOS);
                }
                try (OutputStream saida = conexao.getOutputStream()) {
                    corpo.writeTo(saida);
                }
            }
            conexao.getResponseCode();
            return new Volta(conexao);
        }

        private void prepararCabecalhos(HttpHeaders cabecalhos) {
            String aceitos = cabecalhos.getFirst(HttpHeaders.ACCEPT);
            cabecalhos.set(HttpHeaders.ACCEPT, aceitos == null ? "*/*" : aceitos.replace(", ", ","));
            if (!cabecalhos.containsHeader(HttpHeaders.USER_AGENT)) {
                cabecalhos.set(HttpHeaders.USER_AGENT, "Apache-CXF/3.1.11");
            }
            if (!verbo.equals(HttpMethod.GET) && !cabecalhos.containsHeader(HttpHeaders.CONTENT_TYPE)) {
                cabecalhos.set(HttpHeaders.CONTENT_TYPE, "*/*");
            }
            cabecalhos.set(HttpHeaders.CACHE_CONTROL, "no-cache");
            cabecalhos.set(HttpHeaders.PRAGMA, "no-cache");
            cabecalhos.remove(HttpHeaders.CONTENT_LENGTH);
        }
    }

    private static final class Volta implements ClientHttpResponse {

        private final HttpURLConnection conexao;
        private final HttpHeaders cabecalhos = new HttpHeaders();
        private final InputStream corpo;

        Volta(HttpURLConnection conexao) throws IOException {
            this.conexao = conexao;
            conexao.getHeaderFields().forEach((nome, valores) -> {
                if (nome != null) {
                    cabecalhos.put(nome, valores.reversed());
                }
            });
            InputStream recebido = conexao.getResponseCode() < 400 ? conexao.getInputStream()
                    : conexao.getErrorStream();
            this.corpo = recebido == null ? new CorpoVazio() : olhar(new BufferedInputStream(recebido));
            if (corpo instanceof CorpoVazio) {
                cabecalhos.remove(HttpHeaders.CONTENT_LENGTH);
            }
        }

        private static InputStream olhar(InputStream recebido) throws IOException {
            recebido.mark(1);
            if (recebido.read() == -1) {
                recebido.close();
                return new CorpoVazio();
            }
            recebido.reset();
            return recebido;
        }

        @Override
        public HttpStatusCode getStatusCode() throws IOException {
            return HttpStatusCode.valueOf(conexao.getResponseCode());
        }

        @Override
        public String getStatusText() throws IOException {
            String texto = conexao.getResponseMessage();
            return texto == null ? "" : texto;
        }

        @Override
        public HttpHeaders getHeaders() {
            return cabecalhos;
        }

        @Override
        public InputStream getBody() {
            return corpo;
        }

        /** Le ate o fim, porque so assim a conexao volta a ser usada no proximo pedido. */
        @Override
        public void close() {
            try (corpo) {
                corpo.transferTo(OutputStream.nullOutputStream());
            } catch (IOException ignorada) {
                conexao.disconnect();
            }
        }
    }

    /**
     * O RestClient olha o primeiro byte e, se nao vem nada, devolve null. O cliente antigo lia mesmo assim: o texto
     * saia vazio e o JSON dava erro. Por isso, so para quem olha, este corpo finge que tem um byte.
     */
    private static final class CorpoVazio extends InputStream {

        private boolean olhando;

        @Override
        public boolean markSupported() {
            return true;
        }

        @Override
        public void mark(int limite) {
            olhando = true;
        }

        @Override
        public void reset() {
            olhando = false;
        }

        @Override
        public int read() {
            return olhando ? 0 : -1;
        }
    }
}
