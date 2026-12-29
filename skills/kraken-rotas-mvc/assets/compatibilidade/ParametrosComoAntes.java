package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.SynthesizingMethodParameter;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.MatrixVariable;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ValueConstants;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Le os parametros dos controllers {@link ContratoLegado} com as regras do JAX-RS. Valem as anotacoes do Spring
 * (@RequestParam, @PathVariable, @MatrixVariable, @RequestHeader e @CookieValue), {@link Formulario} e
 * {@link Agrupado}. O "required" delas nao e usado: parametro ausente chega nulo, zero ou vazio.
 */
final class ParametrosComoAntes implements HandlerMethodArgumentResolver {

    private final Conversao conversao;

    ParametrosComoAntes(Conversao conversao) {
        this.conversao = conversao;
    }

    /** Um parametro ja identificado: de onde vem, com que nome e com que valor padrao. */
    private record Lido(Origem origem, String nome, String padrao) {
    }

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        if (!RotasComoAntes.legado(parametro.getContainingClass())) {
            return false;
        }
        if (parametro.hasParameterAnnotation(Agrupado.class) || consultaInteira(parametro)) {
            return true;
        }
        Class<?> tipo = parametro.getParameterType();
        boolean doSpring = Map.class.isAssignableFrom(tipo) || tipo.getName().startsWith("org.springframework.")
                || tipo.getName().startsWith("jakarta.servlet.");
        return !doSpring && identificar(parametro) != null;
    }

    private static boolean consultaInteira(MethodParameter parametro) {
        return parametro.hasParameterAnnotation(RequestParam.class)
                && MultiValueMap.class.isAssignableFrom(parametro.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo, NativeWebRequest web,
            WebDataBinderFactory fabrica) throws Exception {
        HttpServletRequest pedido = web.getNativeRequest(HttpServletRequest.class);
        return consultaInteira(parametro) ? RotasComoAntes.escolha(pedido).consulta() : ler(parametro, pedido);
    }

    private Object ler(MethodParameter parametro, HttpServletRequest pedido) throws Exception {
        if (parametro.hasParameterAnnotation(Agrupado.class)) {
            return agrupar(parametro.getParameterType(), pedido);
        }
        Lido lido = identificar(parametro);
        if (lido == null) {
            throw new IllegalStateException("Falta dizer de onde vem um parametro de " + parametro.getExecutable());
        }
        List<String> valores = valores(lido, pedido);
        return conversao.converter(valores, lido.padrao(), ResolvableType.forMethodParameter(parametro), lido.origem());
    }

    private Object agrupar(Class<?> tipo, HttpServletRequest pedido) throws Exception {
        Constructor<?> construtor = tipo.getDeclaredConstructors()[0];
        Object[] valores = new Object[construtor.getParameterCount()];
        for (int i = 0; i < valores.length; i++) {
            valores[i] = ler(SynthesizingMethodParameter.forExecutable(construtor, i), pedido);
        }
        construtor.setAccessible(true);
        return construtor.newInstance(valores);
    }

    private static Lido identificar(MethodParameter p) {
        if (p.getParameterAnnotation(RequestParam.class) instanceof RequestParam a) {
            return new Lido(Origem.CONSULTA, nome(a.name(), p), padrao(a.defaultValue()));
        }
        if (p.getParameterAnnotation(PathVariable.class) instanceof PathVariable a) {
            return new Lido(Origem.CAMINHO, nome(a.name(), p), null);
        }
        if (p.getParameterAnnotation(MatrixVariable.class) instanceof MatrixVariable a) {
            return new Lido(Origem.MATRIZ, nome(a.name(), p), padrao(a.defaultValue()));
        }
        if (p.getParameterAnnotation(RequestHeader.class) instanceof RequestHeader a) {
            return new Lido(Origem.CABECALHO, nome(a.name(), p), padrao(a.defaultValue()));
        }
        if (p.getParameterAnnotation(CookieValue.class) instanceof CookieValue a) {
            return new Lido(Origem.COOKIE, nome(a.name(), p), padrao(a.defaultValue()));
        }
        if (p.getParameterAnnotation(Formulario.class) instanceof Formulario a) {
            return new Lido(Origem.FORMULARIO, a.value(), padrao(a.defaultValue()));
        }
        return null;
    }

    static String nome(String declarado, MethodParameter parametro) {
        if (!declarado.isEmpty()) {
            return declarado;
        }
        parametro.initParameterNameDiscovery(new DefaultParameterNameDiscoverer());
        return Objects.requireNonNull(parametro.getParameterName(), "Informe o nome do parametro na anotacao");
    }

    private static String padrao(String declarado) {
        return ValueConstants.DEFAULT_NONE.equals(declarado) ? null : declarado;
    }

    private static List<String> valores(Lido lido, HttpServletRequest pedido) throws IOException {
        String nome = lido.nome();
        return switch (lido.origem()) {
            case CONSULTA -> RotasComoAntes.escolha(pedido).consulta().get(nome);
            case CAMINHO -> doCaminho(pedido, nome);
            case MATRIZ -> Textos.matriz(pedido.getRequestURI()).get(nome);
            case CABECALHO -> cabecalho(pedido, nome);
            case COOKIE -> cookie(pedido, nome);
            case FORMULARIO -> FormularioDoPedido.ler(pedido).get(nome);
        };
    }

    private static List<String> cabecalho(HttpServletRequest pedido, String nome) {
        List<String> linhas = CabecalhoDoPedido.linhas(pedido, nome);
        return linhas.isEmpty() ? null : linhas;
    }

    private static List<String> doCaminho(HttpServletRequest pedido, String nome) {
        String cru = RotasComoAntes.escolha(pedido).variaveis().get(nome);
        return cru == null ? null : List.of(Textos.doCaminho(cru));
    }

    private static List<String> cookie(HttpServletRequest pedido, String nome) {
        String valor = Textos.cookie(CabecalhoDoPedido.linhas(pedido, "Cookie"), nome);
        return valor == null ? null : List.of(valor);
    }
}
