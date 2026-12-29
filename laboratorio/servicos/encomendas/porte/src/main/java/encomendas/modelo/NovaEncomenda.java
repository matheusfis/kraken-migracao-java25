package encomendas.modelo;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class NovaEncomenda {
    @NotNull @Size(min = 3, max = 60)
    private String destinatario;
    @NotNull @Pattern(regexp = "\\d{8}")
    private String cep;
    private Modalidade modalidade = Modalidade.NORMAL;
    @DecimalMin("0.1")
    private double peso;
    private BigDecimal valor;
    private int volumes = 1;
    private boolean seguro;
    private Date coleta;
    private Map<String, String> extras;

    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String destinatario) { this.destinatario = destinatario; }
    public String getCep() { return cep; }
    public void setCep(String cep) { this.cep = cep; }
    public Modalidade getModalidade() { return modalidade; }
    public void setModalidade(Modalidade modalidade) { this.modalidade = modalidade; }
    public double getPeso() { return peso; }
    public void setPeso(double peso) { this.peso = peso; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public int getVolumes() { return volumes; }
    public void setVolumes(int volumes) { this.volumes = volumes; }
    public boolean isSeguro() { return seguro; }
    public void setSeguro(boolean seguro) { this.seguro = seguro; }
    public Date getColeta() { return coleta; }
    public void setColeta(Date coleta) { this.coleta = coleta; }
    public Map<String, String> getExtras() { return extras; }
    public void setExtras(Map<String, String> extras) { this.extras = extras; }
}
