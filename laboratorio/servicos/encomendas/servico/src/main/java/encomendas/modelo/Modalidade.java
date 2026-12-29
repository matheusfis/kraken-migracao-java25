package encomendas.modelo;

public enum Modalidade {
    NORMAL("Normal", 5), EXPRESSA("Expressa", 2), MESMO_DIA("Mesmo dia", 0);

    private final String nome;
    private final int dias;

    Modalidade(String nome, int dias) { this.nome = nome; this.dias = dias; }

    public String getNome() { return nome; }
    public int getDias() { return dias; }

    @Override
    public String toString() { return nome; }
}
