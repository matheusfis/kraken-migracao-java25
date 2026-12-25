package almox.rest;

import almox.modelo.Auditoria;
import almox.servico.Registro;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.ejb.EJB;
import javax.enterprise.context.RequestScoped;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;

@Path("/auditoria")
@RequestScoped
public class AuditoriaResource {
    @EJB
    private Registro registro;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Map<String, Object>> ultimos(@QueryParam("limite") @DefaultValue("10") int limite) {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Auditoria a : registro.ultimos(limite)) {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("id", a.getId());
            linha.put("quando", a.getQuando());
            linha.put("acao", a.getAcao());
            linha.put("item", a.getItemCodigo());
            linha.put("detalhe", a.getDetalhe());
            lista.add(linha);
        }
        return lista;
    }
}
