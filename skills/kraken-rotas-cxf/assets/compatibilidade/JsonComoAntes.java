package exemplo.compatibilidade;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.jakarta.rs.cfg.JakartaRSFeature;
import com.fasterxml.jackson.jakarta.rs.json.JacksonJsonProvider;

/**
 * Escreve e lê JSON como o Jackson que vinha com o Liberty. Se o JSON saía de uma biblioteca do WAR, apague a linha do NON_NULL (B5)
 * e repita aqui as opções do ObjectMapper antigo.
 */
final class JsonComoAntes {

    private JsonComoAntes() {
    }

    static JacksonJsonProvider provedor() {
        ObjectMapper json = new ObjectMapper();
        // B5: campo nulo de classe some, mas nulo dentro de Map aparece.
        json.setDefaultPropertyInclusion(JsonInclude.Value.construct(JsonInclude.Include.NON_NULL, JsonInclude.Include.ALWAYS));
        JacksonJsonProvider provedor = new JacksonJsonProvider(json);
        // C4: texto que sobra depois do JSON é ignorado.
        provedor.configure(JakartaRSFeature.READ_FULL_STREAM, false);
        return provedor;
    }
}
