package encomendas.servico;

import encomendas.compatibilidade.AlvoComoAntes;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Fala com o serviço de cidades. Se ele falhar, a cotação segue com a zona mais cara. */
@Component
public class CidadesCliente {
    private final AlvoComoAntes alvo;
    private final RestClient cidades;

    public CidadesCliente(@Value("${cidades.url}") String url, RestClient clienteDeCidades) {
        this.alvo = AlvoComoAntes.de(url);
        this.cidades = clienteDeCidades;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> buscar(String cep, String canal) {
        return cidades.get().uri(alvo.caminho("cidades").caminho(cep).montar()).accept(MediaType.APPLICATION_JSON).header("X-Canal", canal).exchange((pedido, r) -> {
            int status = r.getStatusCode().value();
            if (status == 404) {
                return null;
            }
            if (status >= 500) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cidade", "INDEFINIDA");
                m.put("zona", 9);
                return m;
            }
            return r.bodyTo(Map.class);
        });
    }

    public void avisar(long numero, String destinatario) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("numero", numero);
        m.put("destinatario", destinatario);
        m.put("observacao", null);
        cidades.post().uri(alvo.caminho("avisos").montar()).contentType(MediaType.APPLICATION_JSON).body(m).exchange((pedido, r) -> null);
    }
}
