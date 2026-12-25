package almox.rest;

import java.util.List;
import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;

@XmlRootElement(name = "itens")
@XmlAccessorType(XmlAccessType.FIELD)
public class ListaDeItens {
    @XmlAttribute
    private long total;
    @XmlElement(name = "item")
    private List<ItemDto> itens;

    protected ListaDeItens() {
    }

    public ListaDeItens(long total, List<ItemDto> itens) {
        this.total = total;
        this.itens = itens;
    }

    public long getTotal() { return total; }
    public List<ItemDto> getItens() { return itens; }
}
