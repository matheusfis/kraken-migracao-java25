package almox.modelo;

import java.util.Date;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

@Entity
public class Auditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Temporal(TemporalType.TIMESTAMP)
    private Date quando;
    private String acao;
    @Column(name = "ITEM_CODIGO")
    private String itemCodigo;
    private String detalhe;

    protected Auditoria() {
    }

    public Auditoria(String acao, String itemCodigo, String detalhe) {
        this.quando = new Date();
        this.acao = acao;
        this.itemCodigo = itemCodigo;
        this.detalhe = detalhe;
    }

    public Integer getId() { return id; }
    public Date getQuando() { return quando; }
    public String getAcao() { return acao; }
    public String getItemCodigo() { return itemCodigo; }
    public String getDetalhe() { return detalhe; }
}
