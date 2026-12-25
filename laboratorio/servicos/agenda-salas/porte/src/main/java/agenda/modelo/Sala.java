package agenda.modelo;

import java.math.BigDecimal;
import java.util.List;

public class Sala {
    private int id;
    private String nome;
    private TipoSala tipo;
    private int qLugares;
    private BigDecimal valorHora;
    private List<String> recursos;
    private String andar;

    public Sala() {
    }

    public Sala(int id, String nome, TipoSala tipo, int qLugares, String valorHora, List<String> recursos, String andar) {
        this.id = id;
        this.nome = nome;
        this.tipo = tipo;
        this.qLugares = qLugares;
        this.valorHora = new BigDecimal(valorHora);
        this.recursos = recursos;
        this.andar = andar;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public TipoSala getTipo() { return tipo; }
    public void setTipo(TipoSala tipo) { this.tipo = tipo; }
    public int getQLugares() { return qLugares; }
    public void setQLugares(int qLugares) { this.qLugares = qLugares; }
    public BigDecimal getValorHora() { return valorHora; }
    public void setValorHora(BigDecimal valorHora) { this.valorHora = valorHora; }
    public List<String> getRecursos() { return recursos; }
    public void setRecursos(List<String> recursos) { this.recursos = recursos; }
    public String getAndar() { return andar; }
    public void setAndar(String andar) { this.andar = andar; }
}
