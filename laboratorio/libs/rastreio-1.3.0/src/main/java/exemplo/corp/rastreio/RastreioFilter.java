package exemplo.corp.rastreio;

import java.io.IOException;
import javax.annotation.Priority;
import javax.ws.rs.Priorities;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.ext.Provider;

/** Abre o rastreio na entrada e devolve o codigo no cabecalho da resposta. */
@Provider
@Priority(Priorities.USER - 1000)
public class RastreioFilter implements ContainerRequestFilter, ContainerResponseFilter {

    @Override
    public void filter(ContainerRequestContext pedido) throws IOException {
        Rastreio.abrir(pedido.getHeaderString(Cabecalhos.RASTREIO));
    }

    @Override
    public void filter(ContainerRequestContext pedido, ContainerResponseContext resposta) throws IOException {
        String codigo = Rastreio.atual();
        if (codigo != null) {
            resposta.getHeaders().putSingle(Cabecalhos.RASTREIO, codigo);
        }
        Rastreio.fechar();
    }
}
