package exemplo.seguranca;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * As linhas security-constraint do web.xml. Entre as que citam o verbo, vale a do endereco mais especifico: o exato,
 * depois o caminho mais longo, depois a extensao e por fim "/". Linhas com o mesmo endereco se somam.
 */
final class Regras {

    /**
     * @param verbos vazio quando a linha vale para todos
     * @param papeis vazio quando ninguem entra, nulo quando a linha libera
     */
    private record Regra(String endereco, Set<String> verbos, Set<String> papeis) {

        boolean cita(String verbo) {
            return verbos.isEmpty() || verbos.contains(verbo.toUpperCase(Locale.ROOT));
        }

        /** Quanto maior, mais especifico. Negativo quando nao serve para o caminho. */
        int peso(String caminho) {
            if (endereco.equals(caminho)) {
                return Integer.MAX_VALUE;
            }
            if (endereco.endsWith("/*")) {
                String inicio = endereco.substring(0, endereco.length() - 2);
                return caminho.equals(inicio) || caminho.startsWith(inicio + "/") ? inicio.length() + 2 : -1;
            }
            if (endereco.startsWith("*.")) {
                return caminho.endsWith(endereco.substring(1)) ? 1 : -1;
            }
            return endereco.equals("/") ? 0 : -1;
        }
    }

    private final List<Regra> regras = new ArrayList<>();

    void juntar(String endereco, Set<String> verbos, Set<String> papeis) {
        if (!endereco.startsWith("/") && !endereco.startsWith("*.")) {
            throw new IllegalArgumentException("O endereco da regra comeca com / ou com *. : " + endereco);
        }
        regras.add(new Regra(endereco, Set.copyOf(verbos), papeis));
    }

    /** Os papeis que o pedido exige: nulo quando o endereco e aberto, vazio quando ninguem entra. */
    Set<String> papeis(String caminho, String verbo) {
        List<Regra> citam = regras.stream().filter(r -> r.cita(verbo)).toList();
        int melhor = citam.stream().mapToInt(r -> r.peso(caminho)).max().orElse(-1);
        if (melhor < 0) {
            return null;
        }
        List<Regra> valem = citam.stream().filter(r -> r.peso(caminho) == melhor).toList();
        if (valem.stream().anyMatch(r -> r.papeis() != null && r.papeis().isEmpty())) {
            return Set.of();
        }
        if (valem.stream().anyMatch(r -> r.papeis() == null)) {
            return null;
        }
        Set<String> juntos = new HashSet<>();
        valem.forEach(r -> juntos.addAll(r.papeis()));
        return juntos;
    }

    boolean algumaCitaVerbo() {
        return regras.stream().anyMatch(r -> !r.verbos().isEmpty());
    }

    Set<String> papeisCitados() {
        Set<String> todos = new HashSet<>();
        regras.stream().filter(r -> r.papeis() != null).forEach(r -> todos.addAll(r.papeis()));
        return todos;
    }
}
