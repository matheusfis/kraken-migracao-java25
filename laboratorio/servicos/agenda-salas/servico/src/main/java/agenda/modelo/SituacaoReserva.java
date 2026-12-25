package agenda.modelo;

public enum SituacaoReserva {
    CONFIRMADA("Confirmada"), CANCELADA("Cancelada"), EM_ANALISE("Em análise");

    private final String descricao;

    SituacaoReserva(String descricao) {
        this.descricao = descricao;
    }

    @Override
    public String toString() {
        return descricao;
    }
}
