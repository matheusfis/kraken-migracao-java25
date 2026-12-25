package agenda.modelo;

public class NegocioException extends RuntimeException {
    private final String codigo;
    private final int status;

    public NegocioException(int status, String codigo, String mensagem) {
        super(mensagem);
        this.status = status;
        this.codigo = codigo;
    }

    public String getCodigo() { return codigo; }
    public int getStatus() { return status; }
}
