package exemplo.compatibilidade;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.filter.ServerHttpObservationFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Entrega os pedidos dos controllers {@link ContratoLegado} ao metodo que o JAX-RS escolheria. Os outros controllers
 * seguem a regra do Spring. A escolha em si esta em {@link Aplicacao}.
 */
final class RotasComoAntes extends RequestMappingHandlerMapping {

    private static final String ESCOLHA = RotasComoAntes.class.getName() + ".escolha";
    private static final String BASE = RotasComoAntes.class.getName() + ".base";
    private static final String APLICACOES = RotasComoAntes.class.getName() + ".aplicacoes";

    private final Map<String, Aplicacao> aplicacoes = new LinkedHashMap<>();
    private final Map<RequestMappingInfo, HandlerMethod> declaradas = new LinkedHashMap<>();
    private final List<AntesDaEscolha> filtros;

    /** @param filtros os antigos filtros {@code @PreMatching}, na ordem em que rodam */
    RotasComoAntes(List<AntesDaEscolha> filtros) {
        this.filtros = filtros;
    }

    static boolean legado(Class<?> controller) {
        return AnnotatedElementUtils.hasAnnotation(ClassUtils.getUserClass(controller), ContratoLegado.class);
    }

    /** O que foi escolhido para este pedido, ou nulo quando ele foi recusado antes. */
    static Escolha escolha(HttpServletRequest pedido) {
        return (Escolha) pedido.getAttribute(ESCOLHA);
    }

    /** Se o endereco e de uma aplicacao JAX-RS antiga, mesmo que nenhuma rota tenha sido escolhida. */
    static boolean dentroDoContrato(HttpServletRequest pedido) {
        return aplicacaoDo(pedido) != null;
    }

    /** O caminho da aplicacao JAX-RS antiga que atende este endereco, como "/api", ou nulo quando ele e de fora. */
    static String aplicacaoDo(HttpServletRequest pedido) {
        String endereco = pedido.getRequestURI().substring(pedido.getContextPath().length());
        Collection<?> todas = (Collection<?>) pedido.getServletContext().getAttribute(APLICACOES);
        return todas.stream().map(Aplicacao.class::cast).filter(cada -> cada.depoisDaAplicacao(endereco) != null)
                .map(Aplicacao::caminho).max(Comparator.comparingInt(String::length)).orElse(null);
    }

    @Override
    public void afterPropertiesSet() {
        super.afterPropertiesSet();
        Objects.requireNonNull(getServletContext()).setAttribute(APLICACOES, List.copyOf(aplicacoes.values()));
    }

    /** O endereco da aplicacao JAX-RS que atendia este pedido, como "/sim/api", ou nulo quando nao havia. */
    static String base(HttpServletRequest pedido) {
        return (String) pedido.getAttribute(BASE);
    }

    @Override
    protected void registerHandlerMethod(Object controller, Method metodo, RequestMappingInfo info) {
        Object bean = controller;
        Class<?> tipo = bean instanceof String nome ? obtainApplicationContext().getType(nome) : bean.getClass();
        Class<?> classe = ClassUtils.getUserClass(Objects.requireNonNull(tipo));
        if (!legado(classe)) {
            super.registerHandlerMethod(controller, metodo, info);
            return;
        }
        HandlerMethod alvo = createHandlerMethod(controller, metodo);
        declaradas.putIfAbsent(info, alvo);
        String daAplicacao = AnnotatedElementUtils.findMergedAnnotation(classe, ContratoLegado.class).value();
        String daClasse = enderecoDaClasse(classe);
        if (!daClasse.startsWith(daAplicacao)) {
            throw new IllegalStateException("O endereco de " + classe + " precisa comecar com " + daAplicacao);
        }
        Endereco base = new Endereco(daClasse.substring(daAplicacao.length()), Map.of());
        Aplicacao aplicacao = aplicacoes.computeIfAbsent(daAplicacao, Aplicacao::new);
        for (String modelo : info.getPatternValues()) {
            aplicacao.juntar(classe, base, rota(modelo, modelo.substring(daClasse.length()), info, alvo));
        }
    }

    private String enderecoDaClasse(Class<?> classe) {
        RequestMapping mapeamento = AnnotatedElementUtils.findMergedAnnotation(classe, RequestMapping.class);
        if (mapeamento == null || mapeamento.path().length == 0) {
            return "";
        }
        String declarado = resolveEmbeddedValuesInPatterns(mapeamento.path())[0];
        String semBarras = StringUtils.trimTrailingCharacter(StringUtils.trimLeadingCharacter(declarado, '/'), '/');
        return semBarras.isEmpty() ? "" : "/" + semBarras;
    }

    private static Rota rota(String modelo, String doMetodo, RequestMappingInfo info, HandlerMethod alvo) {
        Set<String> metodos = Set.copyOf(info.getMethodsCondition().getMethods().stream().map(Enum::name).toList());
        List<Tipo> consome = tipos(info.getConsumesCondition().getConsumableMediaTypes());
        Set<MediaType> produz = info.getProducesCondition().getProducibleMediaTypes();
        Endereco endereco = new Endereco(doMetodo, tiposDasVariaveis(alvo));
        Order ordem = alvo.getMethodAnnotation(Order.class);
        int posicao = ordem == null ? Ordered.LOWEST_PRECEDENCE : ordem.value();
        return new Rota(endereco, modelo, metodos, consome, tipos(produz), produz.isEmpty(), posicao, alvo);
    }

    private static List<Tipo> tipos(Collection<MediaType> declarados) {
        return declarados.isEmpty() ? List.of(Tipo.QUALQUER)
                : declarados.stream().map(tipo -> Tipo.de(tipo.toString())).toList();
    }

    private static Map<String, Class<?>> tiposDasVariaveis(HandlerMethod alvo) {
        Map<String, Class<?>> tipos = new HashMap<>();
        for (MethodParameter parametro : alvo.getMethodParameters()) {
            PathVariable variavel = parametro.getParameterAnnotation(PathVariable.class);
            if (variavel != null) {
                tipos.put(ParametrosComoAntes.nome(variavel.name(), parametro), parametro.getParameterType());
            }
        }
        return tipos;
    }

    /** Para o Swagger e o /actuator/mappings continuarem listando todas as rotas. */
    @Override
    public Map<RequestMappingInfo, HandlerMethod> getHandlerMethods() {
        Map<RequestMappingInfo, HandlerMethod> todas = new LinkedHashMap<>(super.getHandlerMethods());
        todas.putAll(declaradas);
        return Collections.unmodifiableMap(todas);
    }

    @Override
    protected HandlerMethod lookupHandlerMethod(String caminhoDoSpring, HttpServletRequest pedido) throws Exception {
        String endereco = pedido.getRequestURI().substring(pedido.getContextPath().length());
        Aplicacao aplicacao = aplicacao(endereco);
        if (aplicacao == null || pedido.getDispatcherType() == DispatcherType.ERROR) {
            return super.lookupHandlerMethod(caminhoDoSpring, pedido);
        }
        List<Aplicacao.Candidato> candidatos = aplicacao.candidatos(aplicacao.depoisDaAplicacao(endereco));
        HandlerMethod doSpring = candidatos.isEmpty() ? super.lookupHandlerMethod(caminhoDoSpring, pedido) : null;
        if (doSpring != null) {
            return doSpring; // um controller novo, sem o ContratoLegado, pode morar na mesma aplicacao
        }
        boolean primeiraVez = pedido.getAttribute(BASE) == null;
        pedido.setAttribute(BASE, pedido.getContextPath() + aplicacao.caminho());
        if (primeiraVez) {
            for (AntesDaEscolha filtro : filtros) {
                filtro.aoReceber(pedido);
            }
        }
        return candidatos.isEmpty() ? naoAchou(aplicacao, pedido) : escolher(aplicacao, candidatos, pedido);
    }

    private Aplicacao aplicacao(String endereco) {
        Aplicacao achada = null;
        for (Aplicacao aplicacao : aplicacoes.values()) {
            boolean maisLonga = achada == null || aplicacao.caminho().length() > achada.caminho().length();
            if (maisLonga && aplicacao.depoisDaAplicacao(endereco) != null) {
                achada = aplicacao;
            }
        }
        return achada;
    }

    /** 404 sem Allow. Um Accept que nao da para ler era recusado antes, com 406. */
    private static HandlerMethod naoAchou(Aplicacao aplicacao, HttpServletRequest pedido) {
        new Pedido(pedido).aceitos();
        if (aplicacao.caminho().isEmpty()) {
            return null;
        }
        throw RespostaPronta.recusa(404, "NotFoundException", null, null);
    }

    private static HandlerMethod escolher(Aplicacao aplicacao, List<Aplicacao.Candidato> candidatos,
            HttpServletRequest pedido) throws NoSuchMethodException {
        Pedido lido = new Pedido(pedido);
        List<Tipo> aceitos = lido.aceitos();
        String metodo = lido.metodo();
        try {
            Escolha escolha = aplicacao.escolher(candidatos, metodo, aceitos, lido);
            anotar(pedido, escolha);
            return escolha.rota().alvo();
        } catch (RespostaPronta recusa) {
            if (ErrosComoAntes.status(recusa) == 405 && "OPTIONS".equalsIgnoreCase(metodo)) {
                return new HandlerMethod(new Opcoes(aplicacao.permitidos()), "responder");
            }
            throw recusa;
        }
    }

    /** Os atributos que o Spring deixa no pedido, para interceptors, metricas e logs continuarem funcionando. */
    private static void anotar(HttpServletRequest pedido, Escolha escolha) {
        String modelo = escolha.rota().modelo();
        Map<String, String> variaveis = new LinkedHashMap<>(escolha.variaveis());
        variaveis.remove(Endereco.RESTO);
        variaveis.replaceAll((nome, cru) -> Textos.doCaminho(cru));
        pedido.setAttribute(ESCOLHA, escolha);
        pedido.setAttribute(BEST_MATCHING_HANDLER_ATTRIBUTE, escolha.rota().alvo());
        pedido.setAttribute(BEST_MATCHING_PATTERN_ATTRIBUTE, modelo);
        pedido.setAttribute(URI_TEMPLATE_VARIABLES_ATTRIBUTE, variaveis);
        ServerHttpObservationFilter.findObservationContext(pedido).ifPresent(medida -> medida.setPathPattern(modelo));
    }

    /**
     * Os interceptadores do servico, que eram filtros de pedido, so rodam em rota do servico. O OPTIONS que ninguem
     * declarou era respondido pelo proprio JAX-RS, e a pagina de erro, pelo servidor.
     */
    @Override
    protected HandlerExecutionChain getHandlerExecutionChain(Object alvo, HttpServletRequest pedido) {
        boolean daCamada = alvo instanceof HandlerMethod metodo
                && (metodo.getBean() instanceof Opcoes || metodo.getBeanType() == PaginaDeErro.class);
        return daCamada ? new HandlerExecutionChain(alvo) : super.getHandlerExecutionChain(alvo, pedido);
    }

    /** Sem CORS configurado, a consulta previa do navegador recebe a mesma resposta de qualquer OPTIONS. */
    @Override
    protected HandlerExecutionChain getCorsHandlerExecutionChain(HttpServletRequest pedido,
            HandlerExecutionChain cadeia, CorsConfiguration cors) {
        return cors == null ? cadeia : super.getCorsHandlerExecutionChain(pedido, cadeia, cors);
    }

    @ContratoLegado
    static final class Opcoes {

        private final String permitidos;

        Opcoes(String permitidos) {
            this.permitidos = permitidos;
        }

        public ResponseEntity<Void> responder() {
            return ResponseEntity.ok().header(HttpHeaders.ALLOW, permitidos).build();
        }
    }
}
