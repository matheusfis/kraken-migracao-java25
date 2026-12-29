package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionStage;
import java.util.stream.Collectors;
import org.springframework.core.GenericTypeResolver;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.WebAsyncTask;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;

/**
 * Escreve o retorno dos controllers {@link ContratoLegado}, e o dos tratadores de erro deles, com o status, os
 * cabecalhos e o Content-Type que o JAX-RS usava. Nao responde 304 nem 206 sozinha, porque ele tambem nao respondia.
 */
final class RespostaComoAntes implements HandlerMethodReturnValueHandler {

    private static final List<Class<?>> ASSINCRONOS = List.of(DeferredResult.class, CompletionStage.class,
            Callable.class, WebAsyncTask.class, ResponseBodyEmitter.class);

    private final EscritorComoAntes escritor;

    RespostaComoAntes(EscritorComoAntes escritor) {
        this.escritor = escritor;
    }

    /** O retorno assincrono comeca com o Spring e volta para ca quando fica pronto. */
    @Override
    public boolean supportsReturnType(MethodParameter retorno) {
        Class<?> classe = retorno.getContainingClass();
        boolean nosso = RotasComoAntes.legado(classe) || retorno.hasMethodAnnotation(ExceptionHandler.class);
        boolean noCorpo = HttpEntity.class.isAssignableFrom(retorno.getParameterType())
                || AnnotatedElementUtils.hasAnnotation(classe, ResponseBody.class)
                || retorno.hasMethodAnnotation(ResponseBody.class);
        return nosso && noCorpo
                && ASSINCRONOS.stream().noneMatch(tipo -> tipo.isAssignableFrom(retorno.getParameterType()));
    }

    /** Nulo em um controller vale 204. Nulo em um tratador de erro valia 500. */
    @Override
    public void handleReturnValue(Object valor, MethodParameter retorno, ModelAndViewContainer modelo,
            NativeWebRequest web) throws IOException {
        modelo.setRequestHandled(true);
        if (valor == null && retorno.hasMethodAnnotation(ExceptionHandler.class)) {
            throw new IllegalStateException("O tratador de erro " + retorno.getExecutable() + " devolveu nulo");
        }
        HttpServletRequest pedido = web.getNativeRequest(HttpServletRequest.class);
        RespostaNaRota rota = web.getNativeResponse(RespostaNaRota.class);
        if (rota == null) {
            HttpServletResponse resposta = web.getNativeResponse(HttpServletResponse.class);
            responder(inteira(valor, resposta.getStatus()), retorno, pedido, resposta, null);
        } else {
            responder(inteira(valor, rota.status(valor != null)), retorno, pedido, rota.original(), rota.tipo());
        }
    }

    private static HttpEntity<?> inteira(Object valor, int status) {
        return valor instanceof HttpEntity<?> pronta ? pronta : ResponseEntity.status(status).body(valor);
    }

    /**
     * A resposta sai antes de voltar para os filtros, como no Liberty: cabecalho posto depois do doFilter se perdia.
     *
     * @param retorno o retorno do metodo, ou nulo quando a resposta nao veio de um
     * @param jaPosto o tipo que a rota pos direto na resposta, ou nulo. So o tipo escrito no retorno vale mais do
     *     que ele
     */
    void responder(HttpEntity<?> valor, MethodParameter retorno, HttpServletRequest pedido,
            HttpServletResponse resposta, String jaPosto) throws IOException {
        Escolha escolha = RotasComoAntes.escolha(pedido);
        RespostaNaRota rota = RespostaNaRota.de(pedido);
        if (rota != null && rota.respondeu()) {
            rota.terminar(escolha == null ? null : escolha.resposta().toString(), "HEAD".equals(pedido.getMethod()));
            return;
        }
        int status = valor instanceof ResponseEntity<?> comStatus ? comStatus.getStatusCode().value() : 200;
        boolean soCabecalhos = status == 200 && escolha != null && escolha.rota().metodos().equals(Set.of("HEAD"));
        Tipo daRota = escolha == null ? Tipo.QUALQUER : rota == null ? Tipo.BINARIO : escolha.resposta();
        ResponseEntity<?> pronta = comTipo(status, valor.getHeaders(), soCabecalhos ? null : valor.getBody(),
                jaPosto != null ? jaPosto : daRota.toString(), soCabecalhos);
        ResponseEntity<?> trocada = FiltroDeResposta.trocada(pedido, pronta);
        String declarado = declarado(valor, pronta, trocada);
        Object corpo = trocada.getBody();
        if (corpo == null) {
            comecar(trocada, trocada.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE), pedido, resposta);
            if (!resposta.isCommitted()) {
                resposta.setContentLength(0);
            }
            resposta.flushBuffer();
            return;
        }
        Tipo tipo = declarado == null ? daRota : Tipo.de(declarado);
        boolean livre = escolha == null || escolha.rota().semProduces();
        EscritorComoAntes.Escrita escrita =
                escritor.preparar(corpo, tipoJava(corpo, valor, retorno), retorno, tipo, livre);
        if (escrita == null) {
            comecar(trocada, tipo.toString(), pedido, resposta);
            semEscritor(corpo, tipo, resposta);
            return;
        }
        comecar(trocada, declarado == null && jaPosto != null ? jaPosto : escrita.tipo().toString(), pedido, resposta);
        OutputStream saida = resposta.getOutputStream();
        escrita.gravacao().em(saida);
        if (escrita.emPedacos() || "HEAD".equals(pedido.getMethod())) {
            saida.flush(); // o tamanho nao vai na resposta
        }
        saida.close(); // sem o flush, e com o corpo todo ainda guardado, o Content-Length vai
    }

    /** A resposta como os filtros viam: com corpo, o tipo da rota ja aparecia nos cabecalhos. */
    private static ResponseEntity<?> comTipo(int status, HttpHeaders cabecalhos, Object corpo, String daRota,
            boolean soCabecalhos) {
        HttpHeaders todos = new HttpHeaders();
        todos.addAll(cabecalhos);
        if (!todos.containsHeader(HttpHeaders.CONTENT_TYPE) && (corpo != null || soCabecalhos)) {
            todos.set(HttpHeaders.CONTENT_TYPE, daRota);
        }
        return ResponseEntity.status(status).headers(todos).body(corpo);
    }

    /** O tipo que a rota ou um filtro escreveu, ou nulo quando vale o da rota. */
    private static String declarado(HttpEntity<?> valor, ResponseEntity<?> pronta, ResponseEntity<?> trocada) {
        String visto = pronta.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
        String fim = trocada.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
        if (Objects.equals(visto, fim) && fim != null) {
            return valor.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
        }
        return fim == null ? Tipo.BINARIO.toString() : fim;
    }

    /** O tipo generico do metodo so valia para retorno direto. Dentro de um Response, valia a classe do objeto. */
    private static ResolvableType tipoJava(Object corpo, HttpEntity<?> valor, MethodParameter retorno) {
        boolean trocado = corpo != valor.getBody();
        if (trocado || retorno == null || HttpEntity.class.isAssignableFrom(retorno.getParameterType())) {
            return ResolvableType.forClass(corpo.getClass());
        }
        ResolvableType declarado = ResolvableType.forType(
                GenericTypeResolver.resolveType(retorno.getGenericParameterType(), retorno.getContainingClass()));
        return declarado.toClass().isInstance(corpo) ? declarado : ResolvableType.forClass(corpo.getClass());
    }

    /** O servico antigo juntava com virgula os valores de um mesmo cabecalho, sem repetir, menos nestes dois. */
    private static void comecar(ResponseEntity<?> pronta, String tipo, HttpServletRequest pedido,
            HttpServletResponse resposta) {
        resposta.setStatus(pronta.getStatusCode().value());
        pronta.getHeaders().forEach((nome, valores) -> {
            if (nome.equalsIgnoreCase(HttpHeaders.SET_COOKIE) || nome.equalsIgnoreCase(HttpHeaders.LINK)) {
                valores.stream().distinct().forEach(valor -> resposta.addHeader(nome, valor));
            } else if (nome.equalsIgnoreCase(HttpHeaders.LOCATION)) {
                resposta.setHeader(nome, enderecoInteiro(valores.get(0), pedido));
            } else if (!nome.equalsIgnoreCase(HttpHeaders.CONTENT_TYPE)) {
                resposta.setHeader(nome, valores.stream().distinct().collect(Collectors.joining(",")));
            }
        });
        if (tipo != null) {
            resposta.setHeader(HttpHeaders.CONTENT_TYPE, tipo); // sem juntar o charset que um filtro ja tenha declarado
        }
    }

    /** Um Location relativo contava a partir da aplicacao JAX-RS, e nao a partir do endereco pedido. */
    private static String enderecoInteiro(String location, HttpServletRequest pedido) {
        String base = RotasComoAntes.base(pedido);
        if (base == null || URI.create(location).isAbsolute()) {
            return location;
        }
        String url = pedido.getRequestURL().toString();
        String servidor = url.substring(0, url.length() - pedido.getRequestURI().length());
        return servidor + base + (location.startsWith("/") ? "" : "/") + location;
    }

    /** Os filtros de resposta viam o status original, e so depois ele virava 500. */
    private static void semEscritor(Object corpo, Tipo tipo, HttpServletResponse resposta) throws IOException {
        OutputStream saida = resposta.getOutputStream();
        resposta.setStatus(500);
        String texto = "No message body writer has been found for class " + corpo.getClass().getName()
                + ", ContentType: " + tipo;
        saida.write(texto.getBytes(StandardCharsets.UTF_8));
    }
}
