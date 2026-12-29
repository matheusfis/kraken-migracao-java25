package exemplo.corp.portaria;

/** Uma regra do servico recusou o pedido. Quem chamou recebe o status, o codigo e a mensagem. */
public class RegraException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final String codigo;

    public RegraException(String codigo, String mensagem) {
        this(422, codigo, mensagem);
    }

    public RegraException(int status, String codigo, String mensagem) {
        super(mensagem);
        this.status = status;
        this.codigo = codigo;
    }

    public int getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
