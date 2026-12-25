package exemplo.compatibilidade;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Os controllers {@link ContratoLegado} de uma mesma aplicacao JAX-RS, e a escolha do metodo como o Liberty 17 fazia
 * (JAXRSUtils, do Apache CXF 3.1.11).
 *
 * <p>Primeiro vem a classe e depois o metodo. A recusa sai nesta ordem: 404, 405, 415 e 406. O cabecalho Allow junta
 * os metodos da aplicacao inteira, e nao so os do endereco pedido.
 */
final class Aplicacao {

    private final String caminho;
    private final Map<Class<?>, Recurso> recursos = new LinkedHashMap<>();

    /** Um controller: a parte do endereco que e da classe e os metodos dele. */
    record Recurso(Endereco base, List<Rota> rotas) {
    }

    /** Um controller que serve para o caminho pedido, com os valores das variaveis da classe. */
    record Candidato(Recurso recurso, Map<String, String> valores) {
    }

    Aplicacao(String caminho) {
        this.caminho = caminho;
    }

    String caminho() {
        return caminho;
    }

    void juntar(Class<?> controller, Endereco base, Rota rota) {
        recursos.computeIfAbsent(controller, c -> new Recurso(base, new ArrayList<>())).rotas().add(rota);
    }

    /** O caminho depois da aplicacao, ou nulo quando o pedido nao e dela. Uma barra a mais logo no comeco passa. */
    String depoisDaAplicacao(String endereco) {
        if (endereco.equals(caminho)) {
            return "/";
        }
        if (!endereco.startsWith(caminho + "/")) {
            return null;
        }
        String resto = endereco.substring(caminho.length() + 1);
        return resto.startsWith("/") ? resto : "/" + resto;
    }

    List<Candidato> candidatos(String depois) {
        List<Candidato> servem = new ArrayList<>();
        for (Recurso recurso : recursos.values()) {
            Map<String, String> valores = recurso.base().casar(depois);
            if (valores != null) {
                servem.add(new Candidato(recurso, valores));
            }
        }
        servem.sort(Comparator.comparing(candidato -> candidato.recurso().base()));
        servem.removeIf(candidato -> !candidato.recurso().base().equals(servem.get(0).recurso().base()));
        return servem;
    }

    /** @throws RespostaPronta quando nenhum metodo serve */
    Escolha escolher(List<Candidato> candidatos, String metodo, List<Tipo> aceitos, Pedido pedido) {
        Tipo enviado = pedido.enviado();
        Tipo consumido = enviado == null ? Tipo.QUALQUER : enviado;
        Map<Rota, Map<String, String>> pelaRota = peloCaminho(candidatos);
        List<Rota> peloMetodo = pelaRota.keySet().stream().filter(rota -> rota.atende(metodo)).toList();
        List<Rota> peloCorpo = peloMetodo.stream().filter(rota -> le(rota, metodo, consumido)).toList();
        List<Rota> servem = peloCorpo.stream().filter(rota -> escreve(rota, aceitos)).toList();
        if (servem.isEmpty()) {
            int status = !peloCorpo.isEmpty() ? 406 : !peloMetodo.isEmpty() ? 415 : !pelaRota.isEmpty() ? 405 : 404;
            throw recusa(status);
        }
        Rota melhor = servem.stream().min(ordem(metodo, consumido, aceitos)).orElseThrow();
        Tipo resposta = Tipo.daResposta(aceitos, melhor.produz());
        return new Escolha(melhor, pelaRota.get(melhor), pedido.consulta(), enviado, resposta);
    }

    private static Map<Rota, Map<String, String>> peloCaminho(List<Candidato> candidatos) {
        Map<Rota, Map<String, String>> servem = new LinkedHashMap<>();
        for (Candidato candidato : candidatos) {
            for (Rota rota : candidato.recurso().rotas()) {
                Map<String, String> doMetodo = rota.endereco().casar(candidato.valores().get(Endereco.RESTO));
                if (doMetodo != null && doMetodo.get(Endereco.RESTO).equals("/")) {
                    Map<String, String> valores = new HashMap<>(candidato.valores());
                    valores.putAll(doMetodo);
                    servem.put(rota, valores);
                }
            }
        }
        return servem;
    }

    /** O Content-Type de um GET nunca foi olhado. */
    private static boolean le(Rota rota, String metodo, Tipo enviado) {
        return "GET".equals(metodo) || !Tipo.cruzar(rota.consome(), enviado).isEmpty();
    }

    private static boolean escreve(Rota rota, List<Tipo> aceitos) {
        return aceitos.stream().anyMatch(aceito -> !Tipo.cruzar(rota.produz(), aceito).isEmpty());
    }

    private static Comparator<Rota> ordem(String metodo, Tipo enviado, List<Tipo> aceitos) {
        Comparator<Rota> ordem = Comparator.comparing(
                rota -> "HEAD".equals(metodo) && !rota.metodos().contains("HEAD"));
        ordem = ordem.thenComparing(Rota::endereco);
        if (!"GET".equals(metodo)) {
            ordem = ordem.thenComparing((a, b) -> Tipo.compararConsumo(a.consome(), b.consome(), enviado));
        }
        return ordem.thenComparing((a, b) -> Tipo.compararProducao(a.produz(), b.produz(), aceitos))
                .thenComparingInt(Rota::ordem);
    }

    private RespostaPronta recusa(int status) {
        boolean comPermitidos = status == 404 || status == 405;
        return RespostaPronta.recusa(status, "ClientErrorException", comPermitidos ? permitidos() : null, null);
    }

    /** A ordem dos nomes sai do HashSet, como antes. */
    String permitidos() {
        Collection<Set<String>> porClasse = recursos.values().stream().map(Aplicacao::metodos).toList();
        Set<String> todos = new HashSet<>();
        porClasse.forEach(todos::addAll);
        List<String> nomes = new ArrayList<>(todos);
        if (!todos.contains("OPTIONS")) {
            nomes.add("OPTIONS");
        }
        if (!todos.contains("HEAD") && todos.contains("GET")) {
            nomes.add("HEAD");
        }
        return String.join(",", nomes);
    }

    private static Set<String> metodos(Recurso recurso) {
        Set<String> metodos = new HashSet<>();
        recurso.rotas().forEach(rota -> metodos.addAll(rota.metodos()));
        return metodos;
    }
}
