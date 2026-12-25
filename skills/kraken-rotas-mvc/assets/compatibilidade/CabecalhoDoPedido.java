package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;

/**
 * O que {@code getHeaderString} devolvia no filtro, na rota e no tratador. O {@code getHeader} do servlet traz so a
 * primeira linha do cabecalho, e o consumidor ou o gateway pode mandar o mesmo cabecalho em duas.
 */
public final class CabecalhoDoPedido {

    private CabecalhoDoPedido() {
    }

    /** As linhas juntas por virgula, sem espaco, ou nulo se o cabecalho nao veio. A linha vazia so entra na conta das virgulas. */
    public static String texto(HttpServletRequest pedido, String nome) {
        List<String> linhas = Collections.list(pedido.getHeaders(nome));
        if (linhas.isEmpty()) {
            return null;
        }
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < linhas.size(); i++) {
            if (!linhas.get(i).isEmpty()) {
                texto.append(linhas.get(i)).append(i + 1 < linhas.size() ? "," : "");
            }
        }
        return texto.toString();
    }
}
