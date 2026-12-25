package almox.rest;

import almox.modelo.Item;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Date;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

@XmlRootElement(name = "item")
@XmlAccessorType(XmlAccessType.FIELD)
public class ItemDto {
    @XmlAttribute
    private String codigo;
    private String descricao;
    private String unidade;
    private BigDecimal saldo;
    private BigDecimal minimo;
    @JsonProperty("preco_medio")
    @XmlElement(name = "preco-medio")
    private BigDecimal preco;
    private Date validade;
    private Date criadoEm;
    private Boolean ativo;
    private boolean abaixoDoMinimo;
    private int versao;

    protected ItemDto() {
    }

    public ItemDto(Item item) {
        codigo = item.getCodigo();
        descricao = item.getDescricao();
        unidade = item.getUnidade().name();
        saldo = item.getSaldo();
        minimo = item.getMinimo();
        preco = item.getPreco();
        validade = item.getValidade();
        criadoEm = item.getCriadoEm();
        ativo = item.getAtivo();
        abaixoDoMinimo = item.estaAbaixoDoMinimo();
        versao = item.getVersao();
    }

    public String getCodigo() { return codigo; }
    public String getDescricao() { return descricao; }
    public String getUnidade() { return unidade; }
    public BigDecimal getSaldo() { return saldo; }
    public BigDecimal getMinimo() { return minimo; }
    public BigDecimal getPreco() { return preco; }
    public Date getValidade() { return validade; }
    public Date getCriadoEm() { return criadoEm; }
    public Boolean getAtivo() { return ativo; }
    public boolean isAbaixoDoMinimo() { return abaixoDoMinimo; }
    public int getVersao() { return versao; }
}
