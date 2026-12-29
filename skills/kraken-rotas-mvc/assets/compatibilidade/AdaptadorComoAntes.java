package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;
import org.springframework.web.servlet.mvc.method.annotation.ServletInvocableHandlerMethod;

/** O adaptador do Spring, com as pecas de compatibilidade na frente das dele. */
final class AdaptadorComoAntes extends RequestMappingHandlerAdapter {

    private final ParametrosComoAntes parametros;
    private final Validator validador;
    private final boolean jsonDoLiberty;

    AdaptadorComoAntes(ParametrosComoAntes parametros, Validator validador, boolean jsonDoLiberty) {
        this.parametros = parametros;
        this.validador = validador;
        this.jsonDoLiberty = jsonDoLiberty;
    }

    @Override
    public void afterPropertiesSet() {
        super.afterPropertiesSet();
        List<HandlerMethodArgumentResolver> entrada = new ArrayList<>(getArgumentResolvers());
        List<HandlerMethodReturnValueHandler> saida = new ArrayList<>(getReturnValueHandlers());
        RequestResponseBodyMethodProcessor doCorpo = saida.stream()
                .filter(RequestResponseBodyMethodProcessor.class::isInstance)
                .map(RequestResponseBodyMethodProcessor.class::cast)
                .findFirst()
                .orElseThrow();
        entrada.add(0, new CorpoComoAntes(doCorpo));
        entrada.add(0, parametros);
        saida.add(0, new RespostaComoAntes(new EscritorComoAntes(getMessageConverters(), jsonDoLiberty)));
        setArgumentResolvers(entrada);
        setReturnValueHandlers(saida);
    }

    @Override
    protected ModelAndView handleInternal(HttpServletRequest pedido, HttpServletResponse resposta, HandlerMethod alvo)
            throws Exception {
        if (!RotasComoAntes.legado(alvo.getBeanType())) {
            return super.handleInternal(pedido, resposta, alvo);
        }
        return super.handleInternal(PedidoNaRota.comecar(pedido), RespostaNaRota.comecar(pedido, resposta), alvo);
    }

    @Override
    protected ServletInvocableHandlerMethod createInvocableHandlerMethod(HandlerMethod alvo) {
        boolean legado = RotasComoAntes.legado(alvo.getBeanType());
        return legado ? new MetodoComoAntes(alvo, validador) : super.createInvocableHandlerMethod(alvo);
    }
}
