package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;

/**
 * Le o corpo que os controllers {@link ContratoLegado} recebem em @RequestBody ou em um Reader. A conversao do JSON e
 * do XML continua com o Spring, e aqui ficam o tipo de conteudo, a codificacao e o corpo vazio, que o JAX-RS tratava de
 * outro jeito.
 */
final class CorpoComoAntes implements HandlerMethodArgumentResolver {

    private final RequestResponseBodyMethodProcessor doSpring;

    CorpoComoAntes(RequestResponseBodyMethodProcessor doSpring) {
        this.doSpring = doSpring;
    }

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        boolean doCorpo = parametro.hasParameterAnnotation(RequestBody.class)
                || parametro.getParameterType() == Reader.class;
        return doCorpo && RotasComoAntes.legado(parametro.getContainingClass());
    }

    /** A validacao fica para {@link MetodoComoAntes}, depois de todos os parametros lidos. */
    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo, NativeWebRequest web,
            WebDataBinderFactory fabrica) throws Exception {
        HttpServletRequest pedido = web.getNativeRequest(HttpServletRequest.class);
        Class<?> destino = parametro.getParameterType();
        Tipo tipo = tipoDeLeitura(RotasComoAntes.escolha(pedido));
        if (MultiValueMap.class.isAssignableFrom(destino)) {
            return formulario(pedido, tipo);
        }
        if (destino == String.class) {
            return new String(pedido.getInputStream().readAllBytes(), tipo.charsetDeLeitura());
        }
        if (destino == Reader.class) {
            return new InputStreamReader(pedido.getInputStream(), tipo.charsetDeLeitura());
        }
        if (destino == byte[].class) {
            return pedido.getInputStream().readAllBytes();
        }
        HttpServletRequest semCharset = new ComTipo(pedido, tipo.semCharset().toString());
        ServletWebRequest leitura = new ServletWebRequest(semCharset, web.getNativeResponse(HttpServletResponse.class));
        Object objeto = doSpring.resolveArgument(new Opcional(parametro), modelo, leitura, null);
        if (objeto == null && tipo.xml()) {
            throw RespostaPronta.recusa(400, "BadRequestException", null, null);
        }
        return objeto;
    }

    /** O mapa de campos so vinha de formulario. Um "%zz" no corpo dava 400; no campo anotado da 500, como antes. */
    private static Object formulario(HttpServletRequest pedido, Tipo tipo) throws IOException {
        if (!tipo.combina(Tipo.FORMULARIO) && !tipo.combina(Tipo.MULTIPARTE)) {
            throw RespostaPronta.recusa(415, "WebApplicationException", null, null);
        }
        try {
            return FormularioDoPedido.ler(pedido);
        } catch (IllegalArgumentException e) {
            throw RespostaPronta.recusa(400, "BadRequestException", null, e);
        }
    }

    /** O tipo que a rota declara manda. */
    private static Tipo tipoDeLeitura(Escolha escolha) {
        Tipo enviado = escolha.enviado() == null ? Tipo.BINARIO : escolha.enviado();
        List<Tipo> comuns = Tipo.cruzar(escolha.rota().consome(), enviado);
        if (comuns.isEmpty()) {
            throw RespostaPronta.recusa(415, "WebApplicationException", null, null);
        }
        return comuns.get(0);
    }

    /** Corpo ausente em JSON chega nulo, sem o erro 400 do Spring. */
    private static final class Opcional extends MethodParameter {

        Opcional(MethodParameter original) {
            super(original);
        }

        @Override
        public boolean isOptional() {
            return true;
        }
    }

    /**
     * O charset do pedido so valia para corpo lido como texto. O JSON descobre a codificacao pelos primeiros bytes, e o
     * XML, pela declaracao no comeco do documento. O Spring tambem pega o charset em getCharacterEncoding.
     */
    private static final class ComTipo extends HttpServletRequestWrapper {

        private final String tipo;

        ComTipo(HttpServletRequest pedido, String tipo) {
            super(pedido);
            this.tipo = tipo;
        }

        @Override
        public String getContentType() {
            return tipo;
        }

        @Override
        public String getCharacterEncoding() {
            return null;
        }

        @Override
        public String getHeader(String nome) {
            return HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(nome) ? tipo : super.getHeader(nome);
        }

        @Override
        public Enumeration<String> getHeaders(String nome) {
            boolean doTipo = HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(nome);
            return doTipo ? Collections.enumeration(List.of(tipo)) : super.getHeaders(nome);
        }
    }
}
