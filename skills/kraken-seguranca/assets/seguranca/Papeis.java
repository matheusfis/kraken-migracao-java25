package exemplo.seguranca;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * As linhas security-role do application-bnd. Nome de grupo e de usuario nao diferencia maiuscula, como no LDAP do
 * Liberty. Papel sem linha nenhuma nao e de ninguem.
 */
final class Papeis {

    private static final String PREFIXO = "ROLE_";
    private static final String QUALQUER_UM_COM_SENHA = "**";

    private final Map<String, Set<String>> grupos = new HashMap<>();
    private final Map<String, Set<String>> usuarios = new HashMap<>();
    private final Set<String> deQuemTemSenha = new HashSet<>();
    private final Set<String> deTodos = new HashSet<>();

    void deGrupos(String papel, String... nomes) {
        juntar(grupos, papel, nomes);
    }

    void deUsuarios(String papel, String... nomes) {
        juntar(usuarios, papel, nomes);
    }

    void deQuemTemSenha(String papel) {
        deQuemTemSenha.add(papel);
    }

    void deTodos(String papel) {
        deTodos.add(papel);
    }

    /** Os papeis que aparecem nas regras e em nenhuma linha. */
    Set<String> semLinha(Set<String> citados) {
        Set<String> faltam = new TreeSet<>(citados);
        faltam.removeAll(comLinha());
        faltam.remove(QUALQUER_UM_COM_SENHA);
        return faltam;
    }

    boolean algumEDeTodos(Set<String> papeis) {
        return papeis.stream().anyMatch(deTodos::contains);
    }

    /** Troca os grupos pelos papeis, para o isUserInRole e o @RolesAllowed do servico continuarem valendo. */
    Authentication dar(Authentication entrou) {
        String nome = comparavel(entrou.getName());
        Set<String> gruposDele = entrou.getAuthorities().stream()
                .map(grupo -> comparavel(grupo.getAuthority()))
                .collect(Collectors.toSet());
        List<SimpleGrantedAuthority> concedidos = comLinha().stream()
                .filter(papel -> tem(papel, nome, gruposDele))
                .map(papel -> new SimpleGrantedAuthority(PREFIXO + papel))
                .toList();
        return UsernamePasswordAuthenticationToken.authenticated(entrou.getPrincipal(), null, concedidos);
    }

    static boolean atende(Authentication quem, Set<String> exigidos) {
        if (exigidos.isEmpty() || quem == null || !quem.isAuthenticated() || quem instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return exigidos.contains(QUALQUER_UM_COM_SENHA)
                || exigidos.stream().anyMatch(papel -> temConcedido(quem, papel));
    }

    private boolean tem(String papel, String usuario, Set<String> gruposDele) {
        return deTodos.contains(papel) || deQuemTemSenha.contains(papel)
                || usuarios.getOrDefault(papel, Set.of()).contains(usuario)
                || grupos.getOrDefault(papel, Set.of()).stream().anyMatch(gruposDele::contains);
    }

    private Set<String> comLinha() {
        Set<String> todos = new HashSet<>(grupos.keySet());
        todos.addAll(usuarios.keySet());
        todos.addAll(deQuemTemSenha);
        todos.addAll(deTodos);
        return todos;
    }

    private static boolean temConcedido(Authentication quem, String papel) {
        return quem.getAuthorities().stream().anyMatch(dele -> (PREFIXO + papel).equals(dele.getAuthority()));
    }

    private static void juntar(Map<String, Set<String>> onde, String papel, String... nomes) {
        Set<String> dele = onde.computeIfAbsent(papel, p -> new HashSet<>());
        List.of(nomes).forEach(nome -> dele.add(comparavel(nome)));
    }

    private static String comparavel(String nome) {
        return nome.toLowerCase(Locale.ROOT);
    }
}
