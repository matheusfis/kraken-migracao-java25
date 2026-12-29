package encomendas.servico;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import javax.enterprise.context.ApplicationScoped;
import javax.ws.rs.client.Client;
import javax.ws.rs.client.ClientBuilder;
import javax.ws.rs.client.Entity;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

/** Fala com o serviço de cidades. Se ele falhar, a cotação segue com a zona mais cara. */
@ApplicationScoped
public class CidadesCliente {
    @Resource(lookup = "cidades/url")
    private String url;
    private Client cliente;

    @PostConstruct
    void iniciar() { cliente = ClientBuilder.newClient(); }

    @SuppressWarnings("unchecked")
    public Map<String, Object> buscar(String cep, String canal) {
        Response r = cliente.target(url).path("cidades").path(cep).request(MediaType.APPLICATION_JSON_TYPE).header("X-Canal", canal).get();
        try {
            if (r.getStatus() == 404) return null;
            if (r.getStatus() >= 500) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cidade", "INDEFINIDA");
                m.put("zona", 9);
                return m;
            }
            return r.readEntity(Map.class);
        } finally {
            r.close();
        }
    }

    public void avisar(long numero, String destinatario) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("numero", numero);
        m.put("destinatario", destinatario);
        m.put("observacao", null);
        cliente.target(url).path("avisos").request().post(Entity.json(m)).close();
    }
}
