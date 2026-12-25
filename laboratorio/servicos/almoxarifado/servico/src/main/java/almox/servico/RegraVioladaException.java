package almox.servico;

/** Regra de negócio que o pedido não respeitou. Sai do EJB dentro de uma EJBException, e a transação volta. */
public class RegraVioladaException extends RuntimeException {
    private final String chave;
    private final Object[] valores;

    public RegraVioladaException(String chave, Object... valores) {
        super(chave);
        this.chave = chave;
        this.valores = valores;
    }

    public String getChave() { return chave; }
    public Object[] getValores() { return valores; }
}
