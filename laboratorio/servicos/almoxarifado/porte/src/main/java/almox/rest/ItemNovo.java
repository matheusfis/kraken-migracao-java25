package almox.rest;

import almox.modelo.Item;
import almox.modelo.Unidade;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.Date;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ItemNovo {
    @NotNull
    @CodigoDeItem
    private String codigo;
    @NotNull
    @Size(min = 3, max = 80)
    private String descricao;
    @NotNull
    private Unidade unidade;
    @DecimalMin("0")
    @Digits(integer = 9, fraction = 3)
    private BigDecimal minimo;
    @DecimalMin(value = "0", inclusive = false, message = "precisa ser maior que zero")
    private BigDecimal precoMedio;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd/MM/yyyy", timezone = "America/Sao_Paulo")
    private Date validade;

    Item paraItem() {
        Item item = new Item();
        item.setCodigo(codigo);
        item.setDescricao(descricao.trim());
        item.setUnidade(unidade);
        item.setMinimo(minimo);
        item.setPreco(precoMedio);
        item.setValidade(validade);
        return item;
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public Unidade getUnidade() { return unidade; }
    public void setUnidade(Unidade unidade) { this.unidade = unidade; }
    public BigDecimal getMinimo() { return minimo; }
    public void setMinimo(BigDecimal minimo) { this.minimo = minimo; }
    public BigDecimal getPrecoMedio() { return precoMedio; }
    public void setPrecoMedio(BigDecimal precoMedio) { this.precoMedio = precoMedio; }
    public Date getValidade() { return validade; }
    public void setValidade(Date validade) { this.validade = validade; }
}
