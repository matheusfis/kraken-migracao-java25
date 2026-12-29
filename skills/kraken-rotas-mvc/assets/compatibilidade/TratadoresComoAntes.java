package exemplo.compatibilidade;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import java.io.IOException;
import java.util.Map;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.ControllerAdviceBean;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.ExceptionHandlerMappingInfo;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;
import org.springframework.web.method.support.HandlerMethodReturnValueHandlerComposite;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ExceptionHandlerExceptionResolver;
import org.springframework.web.servlet.mvc.method.annotation.ServletInvocableHandlerMethod;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Escolhe o tratador de erro como o JAX-RS escolhia o ExceptionMapper: vale o do tipo mais proximo, em qualquer
 * {@code @RestControllerAdvice}, e a causa do erro nunca conta. Erro sem tratador vira 500 sem corpo.
 */
final class TratadoresComoAntes extends ExceptionHandlerExceptionResolver {

    private static final int SEM_TRATADOR = Integer.MAX_VALUE;
    private static final ResponseEntity<?> ERRO_500 = ResponseEntity.internalServerError().build();

    private final HandlerMethodReturnValueHandlerComposite saidas = new HandlerMethodReturnValueHandlerComposite();
    private final boolean jsonDoLiberty;
    private RespostaComoAntes resposta;

    TratadoresComoAntes(boolean jsonDoLiberty) {
        this.jsonDoLiberty = jsonDoLiberty;
    }

    /** Um tratador do servico e a distancia entre o tipo que ele declara e o do erro. */
    private record Tratador(ControllerAdviceBean dono, ExceptionHandlerMappingInfo alvo, int distancia) {
    }

    @Override
    public void afterPropertiesSet() {
        super.afterPropertiesSet();
        resposta = new RespostaComoAntes(new EscritorComoAntes(getMessageConverters(), jsonDoLiberty));
        saidas.addHandler(resposta);
        saidas.addHandlers(getReturnValueHandlers().getHandlers());
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest pedido, HttpServletResponse saida, Object alvo,
            Exception erro) {
        if (RotasComoAntes.base(pedido) == null) {
            return super.resolveException(pedido, saida, alvo, erro);
        }
        Throwable antigo = comoAntes(erro, pedido);
        boolean naLeitura = erro instanceof HttpMessageNotReadableException;
        try {
            if (!saida.isCommitted()) {
                saida.resetBuffer();
                HandlerMethod metodo = alvo instanceof HandlerMethod escolhido ? escolhido : null;
                responder(antigo, naLeitura, metodo, pedido, saida);
            }
        } catch (Exception falha) {
            if (falha != antigo) {
                falha.addSuppressed(antigo);
                comTipoDaRota(pedido, saida);
            }
            falhar(falha, saida);
        }
        return new ModelAndView();
    }

    /** Quando o proprio tratador falhava, o 500 vazio saia com o Content-Type da rota. */
    private static void comTipoDaRota(HttpServletRequest pedido, HttpServletResponse saida) {
        Escolha escolha = RotasComoAntes.escolha(pedido);
        if (escolha != null && !saida.isCommitted()) {
            saida.setHeader(HttpHeaders.CONTENT_TYPE, escolha.resposta().toString());
        }
    }

    /** O sendError leva para a {@link PaginaDeErro}, e os filtros de resposta nao rodam, como antes. */
    private void falhar(Throwable erro, HttpServletResponse saida) {
        logger.error("Erro sem tratador em um controller @ContratoLegado", erro);
        try {
            if (!saida.isCommitted()) {
                saida.sendError(500);
            }
        } catch (IOException e) {
            logger.debug("O consumidor fechou a conexao", e);
        }
    }

    /** Troca as excecoes do Spring pela que o JAX-RS jogaria no mesmo caso. */
    private static Throwable comoAntes(Exception erro, HttpServletRequest pedido) {
        return switch (erro) {
            case NoResourceFoundException e -> RespostaPronta.recusa(404, "NotFoundException", null, null);
            case NoHandlerFoundException e -> RespostaPronta.recusa(404, "NotFoundException", null, null);
            case HttpMediaTypeNotSupportedException e ->
                RespostaPronta.recusa(415, "WebApplicationException", null, null);
            case AsyncRequestTimeoutException e ->
                RespostaPronta.recusa(503, "ServiceUnavailableException", null, null);
            case HttpMessageConversionException e when e.getCause() != null -> daConversao(e.getCause(), pedido);
            case ServletException e when e.getCause() instanceof Error grave -> grave;
            default -> erro;
        };
    }

    /** XML ilegivel era 400 com o motivo em texto. JSON ilegivel era a excecao do Jackson. */
    private static Throwable daConversao(Throwable causa, HttpServletRequest pedido) {
        Escolha escolha = RotasComoAntes.escolha(pedido);
        if (escolha == null || escolha.enviado() == null || !escolha.enviado().subtipo().endsWith("xml")) {
            return causa;
        }
        Throwable motivo = causa.getMessage() == null && causa.getCause() != null ? causa.getCause() : causa;
        String texto = "JAXBException occurred : " + motivo.getMessage();
        return new RespostaPronta(ResponseEntity.status(400).contentType(MediaType.TEXT_PLAIN).body(texto), causa)
                .daClasse("BadRequestException");
    }

    /** @param naLeitura corpo ilegivel sem tratador era 500, mas passava pelos filtros de resposta */
    private void responder(Throwable erro, boolean naLeitura, HandlerMethod alvo, HttpServletRequest pedido,
            HttpServletResponse saida) throws Exception {
        Tratador tratador = erro instanceof RespostaPronta pronta && pronta.semTratador() ? null : achar(erro, alvo);
        if (tratador != null && tratador.distancia() <= distanciaDoPadrao(erro)) {
            chamar(tratador, erro, alvo, new ServletWebRequest(pedido, saida));
        } else {
            boolean ilegivel = naLeitura && !(erro instanceof RespostaPronta);
            resposta.responder(ilegivel ? semLerOCorpo(alvo) : padrao(erro), null, pedido, saida, null);
        }
    }

    private static ResponseEntity<?> semLerOCorpo(HandlerMethod alvo) {
        ContratoLegado marca = AnnotatedElementUtils.findMergedAnnotation(alvo.getBeanType(), ContratoLegado.class);
        return marca != null && marca.subRecurso() ? ResponseEntity.noContent().build() : ERRO_500;
    }

    /** Sem rota escolhida, vale o que se aplica a um controller do contrato: a marca pode limitar os tratadores. */
    private Tratador achar(Throwable erro, HandlerMethod alvo) {
        Class<?> controller = alvo == null ? RotasComoAntes.Opcoes.class : alvo.getBeanType();
        Tratador melhor = null;
        for (Map.Entry<ControllerAdviceBean, ExceptionHandlerMethodResolver> peca
                : getExceptionHandlerAdviceCache().entrySet()) {
            ExceptionHandlerMappingInfo achado = peca.getKey().isApplicableToBeanType(controller)
                    ? peca.getValue().resolveExceptionMappingByExceptionType(erro.getClass(), MediaType.ALL) : null;
            if (achado != null) {
                int distancia = achado.getExceptionTypes().stream()
                        .mapToInt(tipo -> distancia(erro.getClass(), tipo)).min().orElse(SEM_TRATADOR);
                if (melhor == null || distancia < melhor.distancia()) {
                    melhor = new Tratador(peca.getKey(), achado, distancia);
                }
            }
        }
        return melhor;
    }

    private static int distancia(Class<?> erro, Class<?> declarado) {
        int distancia = 0;
        for (Class<?> tipo = erro; tipo != null; tipo = tipo.getSuperclass()) {
            if (tipo == declarado) {
                return distancia;
            }
            distancia++;
        }
        return SEM_TRATADOR;
    }

    /** O tratador padrao de validacao concorria com os do servico. O de WebApplicationException perdia para todos. */
    private static int distanciaDoPadrao(Throwable erro) {
        return erro instanceof ValidationException ? distancia(erro.getClass(), ValidationException.class)
                : SEM_TRATADOR;
    }

    private void chamar(Tratador tratador, Throwable erro, HandlerMethod alvo, ServletWebRequest web)
            throws Exception {
        ServletInvocableHandlerMethod metodo = new ServletInvocableHandlerMethod(
                tratador.dono().resolveBean(), tratador.alvo().getHandlerMethod(), getApplicationContext());
        metodo.setHandlerMethodArgumentResolvers(getArgumentResolvers());
        metodo.setHandlerMethodReturnValueHandlers(saidas);
        metodo.invokeAndHandle(web, new ModelAndViewContainer(), erro, alvo);
    }

    /** A resposta de um erro que nenhum tratador do servico quis. */
    private static HttpEntity<?> padrao(Throwable erro) throws Exception {
        return switch (erro) {
            case RespostaPronta pronta -> pronta.resposta();
            case MetodoComoAntes.RetornoInvalido e -> ERRO_500;
            case ConstraintViolationException e -> ResponseEntity.badRequest().build();
            case ValidationException e -> ERRO_500;
            case ErrorResponse e -> ResponseEntity.status(e.getStatusCode()).headers(e.getHeaders()).build();
            case Exception e -> throw e;
            default -> throw new ServletException(erro);
        };
    }
}
