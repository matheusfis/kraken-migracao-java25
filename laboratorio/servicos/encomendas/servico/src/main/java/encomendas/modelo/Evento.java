package encomendas.modelo;

import java.util.Date;

public class Evento {
    private Date quando;
    private String descricao;
    private String local;

    public Evento() { }
    public Evento(Date quando, String descricao, String local) { this.quando = quando; this.descricao = descricao; this.local = local; }

    public Date getQuando() { return quando; }
    public void setQuando(Date quando) { this.quando = quando; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getLocal() { return local; }
    public void setLocal(String local) { this.local = local; }
}
