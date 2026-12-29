package exemplo.corp.portaria;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.annotation.Priority;
import javax.ws.rs.Priorities;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.ext.Provider;

/** So deixa passar os canais permitidos. A lista vem da variavel de ambiente CANAIS_PERMITIDOS. */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class CanalFilter implements ContainerRequestFilter {

    private final Set<String> permitidos;

    public CanalFilter() {
        String lista = System.getenv("CANAIS_PERMITIDOS");
        permitidos = new HashSet<String>(Arrays.asList((lista == null ? "APP,WEB,AGENCIA" : lista).split(",")));
    }

    @Override
    public void filter(ContainerRequestContext pedido) throws IOException {
        String canal = pedido.getHeaderString(Cabecalhos.CANAL);
        if (canal == null) {
            pedido.abortWith(Erros.resposta(400, "CANAL_AUSENTE", "Informe o cabeçalho X-Canal"));
        } else if (!permitidos.contains(canal.trim().toUpperCase())) {
            pedido.abortWith(Erros.resposta(403, "CANAL_NEGADO", "Canal " + canal + " sem permissão"));
        } else {
            Canal.definir(canal.trim().toUpperCase());
        }
    }
}
