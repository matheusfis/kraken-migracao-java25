package exemplo.compatibilidade;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.util.Set;
import org.springframework.http.HttpEntity;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.ServletInvocableHandlerMethod;

/**
 * Chama o metodo do controller com a validacao no momento em que o JAX-RS validava: todos os parametros de uma vez,
 * depois de lidos, e o retorno logo em seguida.
 */
final class MetodoComoAntes extends ServletInvocableHandlerMethod {

    private final ExecutableValidator validador;

    MetodoComoAntes(HandlerMethod alvo, Validator validador) {
        super(alvo);
        this.validador = validador.forExecutables();
    }

    /**
     * Para o Spring, o metodo que recebe a HttpServletResponse e devolve nulo ja respondeu. Aqui, ele ainda vale
     * 204.
     */
    @Override
    public Object invokeForRequest(NativeWebRequest pedido, ModelAndViewContainer modelo, Object... prontos)
            throws Exception {
        Object retorno = super.invokeForRequest(pedido, modelo, prontos);
        if (modelo != null) {
            modelo.setRequestHandled(false);
        }
        return retorno;
    }

    @Override
    protected Object doInvoke(Object... argumentos) throws Exception {
        Method metodo = getBridgedMethod();
        Set<ConstraintViolation<Object>> naEntrada = validador.validateParameters(getBean(), metodo, argumentos);
        if (!naEntrada.isEmpty()) {
            throw new ConstraintViolationException(naEntrada);
        }
        Object retorno = super.doInvoke(argumentos);
        Object corpo = retorno instanceof HttpEntity<?> resposta ? resposta.getBody() : retorno;
        Set<ConstraintViolation<Object>> naSaida = validador.validateReturnValue(getBean(), metodo, corpo);
        if (!naSaida.isEmpty()) {
            throw new RetornoInvalido(naSaida);
        }
        return retorno;
    }

    /** O antigo ResponseConstraintViolationException: a culpa e do servico, e o status e 500. */
    static final class RetornoInvalido extends ConstraintViolationException {

        RetornoInvalido(Set<? extends ConstraintViolation<?>> problemas) {
            super(problemas);
        }
    }
}
