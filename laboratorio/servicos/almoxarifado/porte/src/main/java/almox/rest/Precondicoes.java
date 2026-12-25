package almox.rest;

import java.util.List;
import org.springframework.http.HttpHeaders;

/** O Request.evaluatePreconditions do JAX-RS, só com a etiqueta. */
final class Precondicoes {

    private Precondicoes() {
    }

    static int status(HttpHeaders pedido, String etiqueta) {
        List<String> exigidas = pedido.getIfMatch();
        if (!exigidas.isEmpty() && !exigidas.contains("*") && !exigidas.contains(etiqueta)) {
            return 412;
        }
        List<String> conhecidas = pedido.getIfNoneMatch();
        return conhecidas.contains("*") || conhecidas.contains(etiqueta) ? 304 : 200;
    }
}
