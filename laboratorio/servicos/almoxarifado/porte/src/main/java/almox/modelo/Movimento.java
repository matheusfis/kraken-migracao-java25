package almox.modelo;

import java.math.BigDecimal;
import java.util.Date;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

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
