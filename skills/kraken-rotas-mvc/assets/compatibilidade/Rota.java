package exemplo.compatibilidade;

import java.util.List;
import java.util.Set;
import org.springframework.web.method.HandlerMethod;

/**
 * Um metodo de controller, com o que ele declara.
 *
 * @param endereco so a parte do metodo, sem a parte da classe
 * @param modelo o endereco inteiro, como o Spring escreve
 * @param produz qualquer tipo quando nao ha "produces", e nesse caso {@code semProduces} e verdadeiro
 * @param ordem o valor do @Order, que desempata dois metodos iguais em todo o resto
 */
record Rota(Endereco endereco, String modelo, Set<String> metodos, List<Tipo> consome, List<Tipo> produz,
        boolean semProduces, int ordem, HandlerMethod alvo) {

    boolean atende(String metodo) {
        return metodos.stream().anyMatch(meu -> meu.equalsIgnoreCase(metodo))
                || "HEAD".equalsIgnoreCase(metodo) && metodos.contains("GET");
    }
}
