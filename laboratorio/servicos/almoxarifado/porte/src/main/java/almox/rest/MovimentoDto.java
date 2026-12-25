package almox.rest;

import almox.modelo.Movimento;
import java.math.BigDecimal;
import java.util.Date;

public class MovimentoDto {
    private final Movimento movimento;

    MovimentoDto(Movimento movimento) {
        this.movimento = movimento;
    }

    public Integer getId() { return movimento.getId(); }
    public String getTipo() { return movimento.getTipo().name(); }
    public BigDecimal getQuantidade() { return movimento.getQuantidade(); }
    public String getDocumento() { return movimento.getDocumento(); }
    public Date getQuando() { return movimento.getQuando(); }
}
