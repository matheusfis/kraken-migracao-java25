package almox.modelo;

import java.util.Date;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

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
