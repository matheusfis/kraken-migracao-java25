package almox.servico;

public class ItemNaoEncontrado extends Exception {
    private final String codigo;

    public ItemNaoEncontrado(String codigo) {
        super(codigo);
        this.codigo = codigo;
    }

    public String getCodigo() { return codigo; }
}
