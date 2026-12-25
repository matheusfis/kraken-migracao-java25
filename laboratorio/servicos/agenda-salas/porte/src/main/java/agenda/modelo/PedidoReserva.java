package agenda.modelo;

import java.util.Date;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class PedidoReserva {
    @NotNull
    private Integer salaId;
    @NotNull
    private Date inicio;
    @Min(1)
    @Max(12)
    private int horas;
    @Min(1)
    private int pessoas;
    @Valid
    @NotNull
    private Responsavel responsavel;
    @Size(max = 60)
    private String observacao;

    public Integer getSalaId() { return salaId; }
    public void setSalaId(Integer salaId) { this.salaId = salaId; }
    public Date getInicio() { return inicio; }
    public void setInicio(Date inicio) { this.inicio = inicio; }
    public int getHoras() { return horas; }
    public void setHoras(int horas) { this.horas = horas; }
    public int getPessoas() { return pessoas; }
    public void setPessoas(int pessoas) { this.pessoas = pessoas; }
    public Responsavel getResponsavel() { return responsavel; }
    public void setResponsavel(Responsavel responsavel) { this.responsavel = responsavel; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
}
