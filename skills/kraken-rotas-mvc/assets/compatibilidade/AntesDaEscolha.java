package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Faz o papel do ContainerRequestFilter com {@code @PreMatching}: roda em todo pedido da aplicacao JAX-RS antiga,
 * antes da escolha da rota, e tambem quando ela nao existe. Declare um bean para cada filtro, com {@code @Order} no
 * lugar do {@code @Priority}. O {@code abortWith(resposta)} vira {@code throw RespostaPronta.barrar(resposta)}.
 */
@FunctionalInterface
public interface AntesDaEscolha {

    void aoReceber(HttpServletRequest pedido) throws Exception;
}
