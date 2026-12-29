package exemplo.corp.portaria;

import java.io.IOException;

import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.ext.Provider;

/** Nenhuma resposta pode ficar guardada no caminho, e quem chamou ve por qual canal foi atendido. */
@Provider
public class RespostaFilter implements ContainerResponseFilter {

    @Override
    public void filter(ContainerRequestContext pedido, ContainerResponseContext resposta) throws IOException {
        resposta.getHeaders().putSingle("Cache-Control", "no-store");
        if (Canal.atual() != null) {
            resposta.getHeaders().putSingle(Cabecalhos.CANAL_ATENDIDO, Canal.atual());
        }
        Canal.limpar();
    }
}
