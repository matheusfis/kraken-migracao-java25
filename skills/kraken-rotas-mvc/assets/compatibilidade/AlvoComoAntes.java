package exemplo.compatibilidade;

import java.net.URI;

/**
 * O endereco de outro sistema, montado como o {@code WebTarget} montava. Entregue o resultado de {@link #montar()} ao
 * {@code uri(...)} do RestClient, que nao mexe mais nele.
 *
 * <p>Cada metodo devolve um endereco novo, como no WebTarget: um alvo guardado em um campo pode ser completado em cada
 * chamada.
 */
public final class AlvoComoAntes {

    private final EnderecoDoPedido endereco;

    private AlvoComoAntes(EnderecoDoPedido endereco) {
        this.endereco = endereco;
    }

    /**
     * O mesmo que {@code cliente.target(endereco)}.
     *
     * @throws IllegalArgumentException com uma letra que nao cabe em um endereco, como espaco ou chave
     */
    public static AlvoComoAntes de(String endereco) {
        return new AlvoComoAntes(new EnderecoDoPedido(URI.create(endereco)));
    }

    /**
     * O mesmo que {@code path(modelo)}, seguido de {@code resolveTemplate} para cada variavel. O valor colado no
     * modelo guarda o %XX que ja tem. O valor de uma variavel e codificado por inteiro.
     */
    public AlvoComoAntes caminho(String modelo, Object... valores) {
        return new AlvoComoAntes(new EnderecoDoPedido(endereco).caminho(modelo, valores).semBarraRepetida());
    }

    /** O mesmo que {@code queryParam}. Um valor nulo sozinho tira o parametro. */
    public AlvoComoAntes acrescentar(String nome, Object... valores) {
        EnderecoDoPedido novo = new EnderecoDoPedido(endereco);
        return new AlvoComoAntes(valores.length == 1 && valores[0] == null ? novo.trocar(nome)
                : novo.acrescentar(nome, valores));
    }

    /** @throws IllegalArgumentException com um texto que nao cabe em um endereco, como "{a}" em um parametro */
    public URI montar() {
        return endereco.montar();
    }
}
