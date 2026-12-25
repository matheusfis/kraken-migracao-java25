package exemplo.seguranca;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import org.springframework.security.ldap.search.FilterBasedLdapUserSearch;
import org.springframework.security.ldap.userdetails.DefaultLdapAuthoritiesPopulator;
import org.springframework.security.ldap.userdetails.LdapUserDetailsMapper;
import org.springframework.security.ldap.userdetails.NestedLdapAuthoritiesPopulator;

/**
 * O ldapRegistry do server.xml. Cada chamada daqui recebe um atributo dele, com o mesmo valor. Medido contra o
 * Liberty 17.0.0.2 com ldapRegistry-3.0.
 */
public final class CadastroLdap {

    private static final Duration UM_MINUTO = Duration.ofMinutes(1);
    private static final Duration DEZ_MINUTOS = Duration.ofMinutes(10);

    private final DefaultSpringSecurityContextSource servidor;
    private String filtroDoUsuario = "(&(uid={0})(objectclass=inetOrgPerson))";
    private String nomeDoUsuario = "uid";
    private String filtroDoGrupo = "(member={0})";
    private String nomeDoGrupo = "cn";
    private boolean gruposDentroDeGrupos;
    private Duration limite = UM_MINUTO;
    private Duration validadeDaSenha = DEZ_MINUTOS;

    private CadastroLdap(String baseDN, List<String> enderecos) {
        this.servidor = new DefaultSpringSecurityContextSource(enderecos, baseDN);
    }

    /** @param enderecos ldap://host:porta ou ldaps://host:porta. Do segundo em diante sao os failoverServers */
    public static CadastroLdap em(String baseDN, String... enderecos) {
        return new CadastroLdap(baseDN, List.of(enderecos));
    }

    /** bindDN e bindPassword, que vem da configuracao, nunca do codigo. */
    public CadastroLdap consultandoCom(String bindDN, String bindPassword) {
        servidor.setUserDn(bindDN);
        servidor.setPassword(bindPassword);
        return this;
    }

    /**
     * @param userFilter como no server.xml, com %v, e com {@code &amp;} escrito como {@code &}
     * @param atributo o que vem depois dos dois pontos no userIdMap: uid, ou sAMAccountName no Active Directory
     */
    public CadastroLdap usuarios(String userFilter, String atributo) {
        this.filtroDoUsuario = userFilter.replace("%v", "{0}");
        this.nomeDoUsuario = atributo;
        return this;
    }

    /**
     * @param groupIdMap o atributo com o nome do grupo, quase sempre cn
     * @param membros o que vem depois dos dois pontos em cada item do groupMemberIdMap: member, uniqueMember
     */
    public CadastroLdap grupos(String groupIdMap, String... membros) {
        this.nomeDoGrupo = groupIdMap;
        this.filtroDoGrupo = Stream.of(membros).map(m -> "(" + m + "={0})").collect(Collectors.joining("", "(|", ")"));
        return this;
    }

    /** recursiveSearch="true": quem esta em um grupo que esta em outro tambem conta no de fora. */
    public CadastroLdap gruposDentroDeGrupos() {
        this.gruposDentroDeGrupos = true;
        return this;
    }

    /** connectTimeout e searchTimeout. Sem limite, um diretorio parado prende todos os pedidos. */
    public CadastroLdap limite(Duration tempo) {
        this.limite = tempo;
        return this;
    }

    /** O timeout do authCache, que era de 10 minutos quando o server.xml nao dizia. */
    public CadastroLdap senhaValePor(Duration tempo) {
        this.validadeDaSenha = tempo;
        return this;
    }

    public AuthenticationManager montar() {
        String milissegundos = Long.toString(limite.toMillis());
        servidor.setBaseEnvironmentProperties(Map.of(
                "com.sun.jndi.ldap.connect.timeout", milissegundos,
                "com.sun.jndi.ldap.read.timeout", milissegundos));
        servidor.afterPropertiesSet();
        BindAuthenticator senha = new BindAuthenticator(servidor);
        senha.setUserSearch(new FilterBasedLdapUserSearch("", filtroDoUsuario, servidor));
        LdapAuthenticationProvider ldap = new LdapAuthenticationProvider(senha, grupos());
        ldap.setUserDetailsContextMapper(new NomeDoDiretorio(nomeDoUsuario));
        return new SenhaLembrada(new ProviderManager(ldap), validadeDaSenha);
    }

    /** O padrao do Spring poria "ROLE_" e maiusculas no nome do grupo, e ninguem mais teria papel. */
    private DefaultLdapAuthoritiesPopulator grupos() {
        DefaultLdapAuthoritiesPopulator grupos = gruposDentroDeGrupos
                ? new NestedLdapAuthoritiesPopulator(servidor, "") : new DefaultLdapAuthoritiesPopulator(servidor, "");
        grupos.setGroupSearchFilter(filtroDoGrupo);
        grupos.setGroupRoleAttribute(nomeDoGrupo);
        grupos.setSearchSubtree(true);
        grupos.setRolePrefix("");
        grupos.setConvertToUpperCase(false);
        grupos.setIgnorePartialResultException(true);
        return grupos;
    }

    /** O Liberty devolvia o nome como esta no diretorio, e nao como a pessoa digitou. Ele vai para log e banco. */
    private static final class NomeDoDiretorio extends LdapUserDetailsMapper {

        private final String atributo;

        NomeDoDiretorio(String atributo) {
            this.atributo = atributo;
        }

        @Override
        public UserDetails mapUserFromContext(DirContextOperations pessoa, String digitado,
                Collection<? extends GrantedAuthority> grupos) {
            String nome = pessoa.getStringAttribute(atributo);
            return super.mapUserFromContext(pessoa, nome == null ? digitado : nome, grupos);
        }
    }
}
