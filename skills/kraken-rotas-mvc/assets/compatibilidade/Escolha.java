package exemplo.compatibilidade;

import java.util.Map;
import org.springframework.util.MultiValueMap;

/**
 * O que foi decidido para um pedido. Quem le os parametros e quem escreve a resposta consulta aqui.
 *
 * @param variaveis os valores crus das variaveis do caminho
 * @param consulta os parametros da URL, ja decodificados
 * @param enviado o Content-Type do pedido, ou nulo
 * @param resposta o tipo da resposta, que pode ter curinga quando a rota nao declara "produces"
 */
record Escolha(Rota rota, Map<String, String> variaveis, MultiValueMap<String, String> consulta, Tipo enviado,
        Tipo resposta) {
}
