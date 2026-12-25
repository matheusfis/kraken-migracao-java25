package almox.rest;

import almox.servico.ItemNaoEncontrado;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class ItemNaoEncontradoMapper implements ExceptionMapper<ItemNaoEncontrado> {
    @Context
    private HttpHeaders cabecalhos;

    @Override
    public Response toResponse(ItemNaoEncontrado e) {
        return Erro.resposta(404, cabecalhos, "item.naoEncontrado", e.getCodigo());
    }
}
