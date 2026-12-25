package exemplo.seguranca;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.www.BasicAuthenticationConverter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.context.WebApplicationContext;

/**
 * O que o web.xml e o WebSphere Liberty faziam antes de escolher a rota: pedir a senha, conferir o papel e responder
 * 401 e 403 do jeito deles. Medido contra o Liberty 17.0.0.2 com appSecurity-2.0.
 *
 * <p>Cada chamada daqui repete uma linha do web.xml ou do application-bnd do server.xml. Quem confere a senha e o
 * AuthenticationManager que o servico recebe (LDAP, por exemplo), e os papeis saem dos grupos que ele devolve.
 */
public final class SegurancaDoServidor {

    /** A camada de compatibilidade le este atributo: resposta de quem entrou com senha nao pode ficar em cache. */
    static final String ENTROU_COM_SENHA = "compatibilidade.entrou-com-senha";

    private static final String SEM_PAPEL = "AuthorizationFailed";
    private static final String NINGUEM_ENTRA = "Access is precluded because security constraints are specified, "
            + "but the required roles are empty.";

    private final String dominio;
    private final Regras regras = new Regras();
    private final Papeis papeis = new Papeis();
    private Charset charsetDaSenha = StandardCharsets.UTF_8;
    private Boolean confereVerboTrocado;

    private SegurancaDoServidor(String dominio) {
        this.dominio = dominio;
    }

    /** @param dominio o realm-name do login-config, ou o realm do registro de usuarios quando o web.xml nao diz */
    public static SegurancaDoServidor comSenha(String dominio) {
        return new SegurancaDoServidor(dominio);
    }

    /**
     * Um security-role do application-bnd com group. Quando o server.xml nao tem a linha: com basicRegistry, o Liberty
     * dava o papel ao grupo de mesmo nome; com LDAP, a ninguem. Neste caso, chame so com o papel.
     */
    public SegurancaDoServidor papelDeGrupos(String papel, String... grupos) {
        papeis.deGrupos(papel, grupos);
        return this;
    }

    /** Um security-role do application-bnd com user. */
    public SegurancaDoServidor papelDeUsuarios(String papel, String... usuarios) {
        papeis.deUsuarios(papel, usuarios);
        return this;
    }

    /** Um security-role com special-subject ALL_AUTHENTICATED_USERS: qualquer um com a senha certa tem o papel. */
    public SegurancaDoServidor papelDeQuemTemSenha(String papel) {
        papeis.deQuemTemSenha(papel);
        return this;
    }

    /** Um security-role com special-subject EVERYONE: endereco que exige o papel fica aberto, mesmo sem senha. */
    public SegurancaDoServidor papelDeTodos(String papel) {
        papeis.deTodos(papel);
        return this;
    }

    /** O file.encoding do servidor antigo, que era o charset usado para ler usuario e senha com acento. */
    public SegurancaDoServidor charsetDaSenha(Charset charset) {
        this.charsetDaSenha = charset;
        return this;
    }

    /**
     * Um security-constraint sem http-method. Sem papel nenhum e o auth-constraint vazio: ninguem entra.
     *
     * @param endereco o url-pattern como esta no web.xml, a partir do endereco base: "/api/itens/*"
     * @param papeis os role-name. "**" e qualquer um com a senha certa
     */
    public SegurancaDoServidor proteger(String endereco, String... papeis) {
        regras.juntar(endereco, Set.of(), Set.of(papeis));
        return this;
    }

    /** Um security-constraint com http-method. Os outros verbos seguem as outras linhas, ou ficam abertos. */
    public SegurancaDoServidor protegerVerbos(String endereco, Set<String> verbos, String... papeis) {
        regras.juntar(endereco, verbos, Set.of(papeis));
        return this;
    }

    /** Um security-constraint sem auth-constraint: endereco aberto no meio de um protegido. */
    public SegurancaDoServidor liberar(String endereco) {
        regras.juntar(endereco, Set.of(), null);
        return this;
    }

    /**
     * Mantem o que existe hoje: o Liberty olha so o verbo da linha do pedido, entao um POST com
     * X-HTTP-Method-Override: DELETE passa por uma regra que so cita DELETE. A escolha e de uma pessoa.
     */
    public SegurancaDoServidor verboTrocadoPassa() {
        this.confereVerboTrocado = false;
        return this;
    }

    /** Fecha essa passagem: valem a regra do verbo do pedido e a do verbo trocado. A escolha e de uma pessoa. */
    public SegurancaDoServidor verboTrocadoConfere() {
        this.confereVerboTrocado = true;
        return this;
    }

    /**
     * Senha errada em endereco aberto e ignorada, como antes. O filtro padrao do httpBasic() responderia 401.
     * Sem sessao, sem protecao de formulario e sem os cabecalhos que o Spring Security acrescenta: nada disso existia.
     *
     * <p>So vale na porta do servico. Sem isso, uma regra em "/*" pediria senha tambem na porta de gestao, a verificacao
     * de saude falharia e a plataforma ficaria reiniciando o servico.
     */
    public SecurityFilterChain montar(HttpSecurity http, AuthenticationManager usuarios) throws Exception {
        if (confereVerboTrocado == null && regras.algumaCitaVerbo()) {
            throw new IllegalStateException("Ha regra de seguranca que cita verbo. Escolha verboTrocadoPassa(), que "
                    + "mantem a passagem de hoje, ou verboTrocadoConfere(), que fecha. A resposta esta na especificacao.");
        }
        Set<String> semLinha = papeis.semLinha(regras.papeisCitados());
        if (!semLinha.isEmpty()) {
            throw new IllegalStateException("Falta dizer quem tem os papeis " + semLinha + ". Veja o application-bnd do "
                    + "server.xml e chame papelDeGrupos, papelDeUsuarios, papelDeQuemTemSenha ou papelDeTodos.");
        }
        AuthenticationManager comPapeis = pedido -> papeis.dar(usuarios.authenticate(pedido));
        ServletContext doServico = ((WebApplicationContext) http.getSharedObject(ApplicationContext.class)).getServletContext();
        return http
                .securityMatcher(pedido -> pedido.getServletContext() == doServico)
                .csrf(AbstractHttpConfigurer::disable)
                .headers(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterAt(new Entrada(comPapeis, leitorDaSenha()), BasicAuthenticationFilter.class)
                .authorizeHttpRequests(pedidos -> pedidos.anyRequest()
                        .access((quem, contexto) -> decidir(quem, contexto.getRequest())))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint((pedido, resposta, erro) -> semSenha(pedido, resposta))
                        .accessDeniedHandler((pedido, resposta, erro) -> proibir(resposta, fechadoParaTodos(pedido) ? NINGUEM_ENTRA : SEM_PAPEL)))
                .build();
    }

    /** O Liberty nem lia a senha em endereco fechado para todos, e so entendia "Basic" com um espaco e a credencial. */
    private AuthenticationConverter leitorDaSenha() {
        BasicAuthenticationConverter leitor = new BasicAuthenticationConverter();
        leitor.setCredentialsCharset(charsetDaSenha);
        return pedido -> {
            String credencial = pedido.getHeader(HttpHeaders.AUTHORIZATION);
            boolean comoAntes = credencial != null && credencial.matches("Basic \\S*");
            return comoAntes && !fechadoParaTodos(pedido) ? leitor.convert(pedido) : null;
        };
    }

    private AuthorizationDecision decidir(Supplier<? extends Authentication> quem, HttpServletRequest pedido) {
        if (pedido.getDispatcherType() != DispatcherType.REQUEST) {
            return new AuthorizationDecision(true);
        }
        return new AuthorizationDecision(exigencias(pedido).stream().allMatch(exigidos -> Papeis.atende(quem.get(), exigidos)));
    }

    /** Os papeis que cada regra do pedido exige. O pedido passa quando atende todas. */
    private List<Set<String>> exigencias(HttpServletRequest pedido) {
        Set<String> verbos = new HashSet<>(Set.of(pedido.getMethod()));
        if (Boolean.TRUE.equals(confereVerboTrocado)) {
            verbos.addAll(Enderecos.verbosTrocados(pedido));
        }
        return Enderecos.leituras(pedido).stream()
                .flatMap(endereco -> verbos.stream().map(verbo -> regras.papeis(endereco, verbo)))
                .filter(exigidos -> exigidos != null && !papeis.algumEDeTodos(exigidos))
                .distinct()
                .toList();
    }

    private boolean fechadoParaTodos(HttpServletRequest pedido) {
        return exigencias(pedido).stream().anyMatch(Set::isEmpty);
    }

    private void semSenha(HttpServletRequest pedido, HttpServletResponse resposta) throws IOException {
        if (fechadoParaTodos(pedido)) {
            proibir(resposta, NINGUEM_ENTRA);
            return;
        }
        resposta.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + dominio + "\"");
    }

    private static void proibir(HttpServletResponse resposta, String motivo) throws IOException {
        resposta.setStatus(HttpServletResponse.SC_FORBIDDEN);
        resposta.setContentType(MediaType.TEXT_HTML_VALUE + ";charset=ISO-8859-1");
        resposta.getOutputStream().write(("Error 403: " + motivo + "\n").getBytes(StandardCharsets.ISO_8859_1));
    }

    /** Le a senha do pedido. Quem entra marca o pedido, para a camada por os cabecalhos que o Liberty punha. */
    private static final class Entrada extends BasicAuthenticationFilter {

        Entrada(AuthenticationManager usuarios, AuthenticationConverter leitor) {
            super(usuarios);
            setAuthenticationConverter(leitor);
        }

        @Override
        protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain resto)
                throws IOException, ServletException {
            super.doFilterInternal(new ComTipoDeLogin(pedido), resposta, resto);
        }

        @Override
        protected void onSuccessfulAuthentication(HttpServletRequest pedido, HttpServletResponse resposta,
                Authentication entrou) {
            pedido.setAttribute(ENTROU_COM_SENHA, Boolean.TRUE);
        }

        /** Registro de usuarios fora do ar tambem responde 401. Sem este aviso, pareceria senha errada. */
        @Override
        protected void onUnsuccessfulAuthentication(HttpServletRequest pedido, HttpServletResponse resposta,
                AuthenticationException erro) {
            if (erro instanceof AuthenticationServiceException) {
                logger.error("O registro de usuarios nao respondeu", erro);
            }
        }
    }

    /** O getAuthType do pedido, que o Spring Security deixa nulo. */
    private static final class ComTipoDeLogin extends HttpServletRequestWrapper {

        ComTipoDeLogin(HttpServletRequest pedido) {
            super(pedido);
        }

        @Override
        public String getAuthType() {
            return getAttribute(ENTROU_COM_SENHA) == null ? super.getAuthType() : BASIC_AUTH;
        }
    }
}
