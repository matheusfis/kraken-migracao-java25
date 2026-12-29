package encomendas.servico;

public class EncomendaBloqueada extends RuntimeException {
    public EncomendaBloqueada(String m) { super(m); }
}
