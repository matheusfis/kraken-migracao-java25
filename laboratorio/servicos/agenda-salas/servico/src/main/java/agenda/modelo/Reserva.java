package agenda.modelo;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

public class Reserva {
    private String codigo;
    private int salaId;
    private Date inicio;
    private Date fim;
    private String responsavel;
    private SituacaoReserva situacao;
    private BigDecimal valorTotal;
    private double percentualDesconto;
    private String observacao;
    private List<String> avisos;

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public int getSalaId() { return salaId; }
    public void setSalaId(int salaId) { this.salaId = salaId; }
    public Date getInicio() { return inicio; }
    public void setInicio(Date inicio) { this.inicio = inicio; }
    public Date getFim() { return fim; }
    public void setFim(Date fim) { this.fim = fim; }
    public String getResponsavel() { return responsavel; }
    public void setResponsavel(String responsavel) { this.responsavel = responsavel; }
    public SituacaoReserva getSituacao() { return situacao; }
    public void setSituacao(SituacaoReserva situacao) { this.situacao = situacao; }
    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = valorTotal; }
    public double getPercentualDesconto() { return percentualDesconto; }
    public void setPercentualDesconto(double percentualDesconto) { this.percentualDesconto = percentualDesconto; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
    public List<String> getAvisos() { return avisos; }
    public void setAvisos(List<String> avisos) { this.avisos = avisos; }
}
