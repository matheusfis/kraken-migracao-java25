package agenda.rest;

import agenda.compatibilidade.FiltroDeResposta;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

/** Devolve o X-Rastreio do pedido e impede cache em toda resposta. */
@Component
class RastreioDaResposta extends FiltroDeResposta {
    @Override
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        Object rastreio = pedido.getAttribute(RastreioDoPedido.CABECALHO);
        if (rastreio != null) {
            resposta.setHeader(RastreioDoPedido.CABECALHO, rastreio.toString());
        }
        resposta.setHeader("Cache-Control", "no-store");
    }
}
