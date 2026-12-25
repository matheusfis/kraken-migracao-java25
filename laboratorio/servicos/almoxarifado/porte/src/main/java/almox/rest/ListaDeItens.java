package almox.rest;

import java.util.List;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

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
