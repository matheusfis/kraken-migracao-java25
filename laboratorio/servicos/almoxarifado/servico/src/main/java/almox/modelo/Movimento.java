package almox.modelo;

import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

@Entity
public class Movimento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ITEM_CODIGO")
    private Item item;
    @Enumerated(EnumType.STRING)
    private TipoDeMovimento tipo;
    private BigDecimal quantidade;
    private String documento;
    @Temporal(TemporalType.TIMESTAMP)
    private Date quando;

    protected Movimento() {
    }

    public Movimento(Item item, TipoDeMovimento tipo, BigDecimal quantidade, String documento) {
        this.item = item;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.documento = documento;
        this.quando = new Date();
    }

    public Integer getId() { return id; }
    public Item getItem() { return item; }
    public TipoDeMovimento getTipo() { return tipo; }
    public BigDecimal getQuantidade() { return quantidade; }
    public String getDocumento() { return documento; }
    public Date getQuando() { return quando; }
}
