package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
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
 * Le o @RequestBody dos controllers {@link ContratoLegado}. A conversao do JSON e do XML continua com o Spring, e aqui
 * ficam o tipo de conteudo e o corpo vazio, que o JAX-RS tratava de outro jeito.
 */
final class CorpoComoAntes implements HandlerMethodArgumentResolver {

    private final RequestResponseBodyMethodProcessor doSpring;

    CorpoComoAntes(RequestResponseBodyMethodProcessor doSpring) {
        this.doSpring = doSpring;
    }

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return parametro.hasParameterAnnotation(RequestBody.class)
                && RotasComoAntes.legado(parametro.getContainingClass());
    }

    /** A validacao fica para {@link MetodoComoAntes}, depois de todos os parametros lidos. */
    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo, NativeWebRequest web,
            WebDataBinderFactory fabrica) throws Exception {
        HttpServletRequest pedido = web.getNativeRequest(HttpServletRequest.class);
        if (MultiValueMap.class.isAssignableFrom(parametro.getParameterType())) {
            return FormularioDoPedido.ler(pedido);
        }
        Tipo tipo = tipoDeLeitura(RotasComoAntes.escolha(pedido));
        HttpServletRequest comTipo = new ComTipo(pedido, tipo.toString());
        ServletWebRequest leitura = new ServletWebRequest(comTipo, web.getNativeResponse(HttpServletResponse.class));
        Object corpo = doSpring.resolveArgument(new Opcional(parametro), modelo, leitura, null);
        boolean textoVazio = corpo == null && parametro.getParameterType() == String.class;
        return textoVazio ? "" : corpo;
    }

    /**
     * O tipo que a rota declara manda. O charset do pedido nao muda a leitura do JSON, que descobre sozinha a
     * codificacao.
     */
    private static Tipo tipoDeLeitura(Escolha escolha) {
        Tipo enviado = escolha.enviado() == null ? Tipo.BINARIO : escolha.enviado();
        List<Tipo> comuns = Tipo.cruzar(escolha.rota().consome(), enviado);
        if (comuns.isEmpty()) {
            throw RespostaPronta.recusa(415, "WebApplicationException", null, null);
        }
        return comuns.get(0).json() ? comuns.get(0).semParametros() : comuns.get(0).semCharsetDesconhecido();
    }

    /** Corpo ausente chega nulo, sem o erro 400 do Spring. */
    private static final class Opcional extends MethodParameter {

        Opcional(MethodParameter original) {
            super(original);
        }

        @Override
        public boolean isOptional() {
            return true;
        }
    }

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
