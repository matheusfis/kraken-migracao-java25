package almox.modelo;

import java.math.BigDecimal;
import java.util.Date;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Version;

@Entity
public class Item {
    @Id
    private String codigo;
    private String descricao;
    @Enumerated(EnumType.STRING)
    private Unidade unidade;
    private BigDecimal saldo;
    private BigDecimal minimo;
    private BigDecimal preco;
    @Temporal(TemporalType.DATE)
    private Date validade;
    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "CRIADO_EM")
    private Date criadoEm;
    @Convert(converter = SimNao.class)
    private Boolean ativo;
    @Version
    private int versao;

    public boolean estaAbaixoDoMinimo() {
        return minimo != null && saldo.compareTo(minimo) < 0;
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public Unidade getUnidade() { return unidade; }
    public void setUnidade(Unidade unidade) { this.unidade = unidade; }
    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal saldo) { this.saldo = saldo; }
    public BigDecimal getMinimo() { return minimo; }
    public void setMinimo(BigDecimal minimo) { this.minimo = minimo; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
    public Date getValidade() { return validade; }
    public void setValidade(Date validade) { this.validade = validade; }
    public Date getCriadoEm() { return criadoEm; }
    public void setCriadoEm(Date criadoEm) { this.criadoEm = criadoEm; }
    public Boolean getAtivo() { return ativo; }
    public void setAtivo(Boolean ativo) { this.ativo = ativo; }
    public int getVersao() { return versao; }
}
