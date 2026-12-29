package exemplo.compatibilidade;

import com.fasterxml.jackson.annotation.JsonView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.GenericHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.SmartHttpMessageConverter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Decide como o corpo da resposta vira bytes e com que Content-Type, na ordem dos escritores do Liberty 17: numero em
 * texto, objeto em XML, texto e binario em qualquer tipo, e por fim o JSON e os conversores do proprio servico.
 */
final class EscritorComoAntes {

    private static final List<Tipo> TEXTOS = List.of(Tipo.TEXTO);
    private static final List<Tipo> XMLS =
            List.of(Tipo.XML, new Tipo("text", "xml", Map.of()), new Tipo("application", "*+xml", Map.of()));

    private final List<HttpMessageConverter<?>> conversores;
    private final boolean jsonDoLiberty;

    EscritorComoAntes(List<HttpMessageConverter<?>> conversores, boolean jsonDoLiberty) {
        this.conversores = List.copyOf(conversores);
        this.jsonDoLiberty = jsonDoLiberty;
    }

    /**
     * O corpo pronto para sair. So o que ja e um fluxo de bytes fica para ser lido na hora de gravar.
     *
     * @param emPedacos verdadeiro quando o servico antigo mandava este corpo sem dizer o tamanho, por menor que fosse
     */
    record Escrita(Tipo tipo, Gravacao gravacao, boolean emPedacos) {

        Escrita(Tipo tipo, Gravacao gravacao) {
            this(tipo, gravacao, false);
        }
    }

    interface Gravacao {

        void em(OutputStream saida) throws IOException;
    }

    /**
     * @param pedido o tipo escolhido para a resposta, que ainda pode ter curinga
     * @param livre verdadeiro quando a rota nao declara "produces", e quem escreve escolhe o tipo
     * @return nulo quando ninguem sabe escrever este corpo neste tipo
     */
    Escrita preparar(Object corpo, ResolvableType tipoJava, MethodParameter retorno, Tipo pedido, boolean livre)
            throws IOException {
        Gravacao direta = direta(corpo);
        if (direta != null) {
            return new Escrita(fechar(pedido), direta);
        }
        if (corpo instanceof Number || corpo instanceof Boolean || corpo instanceof Character) {
            List<Tipo> emTexto = Tipo.cruzar(TEXTOS, pedido);
            if (!emTexto.isEmpty()) {
                Tipo tipo = fechar(livre ? emTexto.get(0) : pedido);
                return new Escrita(tipo, saida -> saida.write(corpo.toString().getBytes(charset(tipo))));
            }
        } else if (corpo instanceof String texto) {
            Tipo tipo = fechar(pedido);
            return new Escrita(tipo, saida -> saida.write(texto.getBytes(charset(tipo))));
        }
        return peloConversor(corpo, tipoJava, retorno, pedido, livre);
    }

    private static Gravacao direta(Object corpo) {
        return switch (corpo) {
            case byte[] bytes -> saida -> saida.write(bytes);
            case StreamingResponseBody fluxo -> saida -> fluxo.writeTo(new SemDescarga(saida));
            case Resource recurso -> saida -> copiar(recurso.getInputStream(), saida);
            case InputStream entrada -> saida -> copiar(entrada, saida);
            case File arquivo -> saida -> Files.copy(arquivo.toPath(), saida);
            default -> null;
        };
    }

    private static void copiar(InputStream entrada, OutputStream saida) throws IOException {
        try (entrada) {
            entrada.transferTo(saida);
        }
    }

    private Escrita peloConversor(Object corpo, ResolvableType tipoJava, MethodParameter retorno, Tipo pedido,
            boolean livre) throws IOException {
        List<Tipo> emXml = Tipo.cruzar(XMLS, pedido);
        if (!emXml.isEmpty()) {
            Tipo xml = emXml.get(0).semCharsetDesconhecido();
            byte[] bytes = converter(corpo, tipoJava, retorno, MediaType.parseMediaType(xml.toString()));
            if (bytes != null) {
                return new Escrita(livre ? xml : fechar(pedido), saida -> saida.write(bytes));
            }
        }
        if (!pedido.concreto()) {
            return null;
        }
        Tipo fim = pedido.semCharsetDesconhecido();
        // O JSON sempre saiu em UTF-8, mesmo quando o Content-Type declarava outro charset.
        MediaType lido = fim.json() ? MediaType.APPLICATION_JSON : MediaType.parseMediaType(fim.toString());
        byte[] bytes = converter(corpo, tipoJava, retorno, lido);
        // O Jackson que vinha no WAR mandava o corpo assim que terminava, e ele saia em pedacos. O do Liberty, nao.
        return bytes == null ? null : new Escrita(fim, saida -> saida.write(bytes), fim.json() && !jsonDoLiberty);
    }

    /** Converte antes de qualquer cabecalho sair, para um erro aqui ainda virar resposta de erro. */
    private byte[] converter(Object corpo, ResolvableType tipoJava, MethodParameter retorno, MediaType tipo)
            throws IOException {
        Memoria memoria = new Memoria();
        for (HttpMessageConverter<?> conversor : conversores) {
            if (gravou(conversor, corpo, tipoJava, retorno, tipo, memoria)) {
                return memoria.getBody().toByteArray();
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static boolean gravou(HttpMessageConverter<?> conversor, Object corpo, ResolvableType tipoJava,
            MethodParameter retorno, MediaType tipo, HttpOutputMessage saida) throws IOException {
        Class<?> classe = corpo.getClass();
        switch (conversor) {
            case SmartHttpMessageConverter<?> smart when smart.canWrite(tipoJava, classe, tipo) ->
                ((SmartHttpMessageConverter<Object>) smart).write(corpo, tipoJava, tipo, saida, visao(retorno));
            case GenericHttpMessageConverter<?> generico when generico.canWrite(tipoJava.getType(), classe, tipo) ->
                ((GenericHttpMessageConverter<Object>) generico).write(corpo, tipoJava.getType(), tipo, saida);
            case HttpMessageConverter<?> simples when simples.canWrite(classe, tipo) ->
                ((HttpMessageConverter<Object>) simples).write(corpo, tipo, saida);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** O @JsonView do metodo continua valendo. */
    private static Map<String, Object> visao(MethodParameter retorno) {
        JsonView visao = retorno == null ? null : retorno.getMethodAnnotation(JsonView.class);
        return visao == null ? Map.of() : Map.of(JsonView.class.getName(), visao.value()[0]);
    }

    private static Charset charset(Tipo tipo) {
        Charset declarado = tipo.charset();
        return declarado == null ? StandardCharsets.UTF_8 : declarado;
    }

    /** Curinga que sobrou vira octet-stream. Em "text/*", o servico antigo recusava a resposta com 406. */
    private static Tipo fechar(Tipo tipo) {
        if (tipo.concreto()) {
            return tipo.semCharsetDesconhecido();
        }
        if (tipo.tipo().equals("*") || tipo.tipo().equals("application")) {
            return Tipo.BINARIO;
        }
        throw RespostaPronta.recusa(406, "NotAcceptableException", null, null);
    }

    /** No Liberty, o flush de quem escrevia o corpo aos poucos nao mandava nada: quem decidia era o servidor. */
    private static final class SemDescarga extends FilterOutputStream {

        SemDescarga(OutputStream saida) {
            super(saida);
        }

        @Override
        public void write(byte[] bytes, int inicio, int tamanho) throws IOException {
            out.write(bytes, inicio, tamanho);
        }

        @Override
        public void flush() {
            // de proposito
        }
    }

    private static final class Memoria implements HttpOutputMessage {

        private final HttpHeaders cabecalhos = new HttpHeaders();
        private final ByteArrayOutputStream corpo = new ByteArrayOutputStream();

        @Override
        public ByteArrayOutputStream getBody() {
            return corpo;
        }

        @Override
        public HttpHeaders getHeaders() {
            return cabecalhos;
        }
    }
}
