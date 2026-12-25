package almox.rest;

import almox.modelo.TipoDeMovimento;
import java.math.BigDecimal;

public class MovimentoNovo {
    private TipoDeMovimento tipo;
    private BigDecimal quantidade;
    private String documento;

    public TipoDeMovimento getTipo() { return tipo; }
    public void setTipo(TipoDeMovimento tipo) { this.tipo = tipo; }
    public BigDecimal getQuantidade() { return quantidade; }
    public void setQuantidade(BigDecimal quantidade) { this.quantidade = quantidade; }
    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = documento; }
}
