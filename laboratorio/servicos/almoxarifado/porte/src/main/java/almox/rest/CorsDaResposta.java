package almox.rest;

import almox.compatibilidade.CabecalhoDoPedido;
import almox.compatibilidade.FiltroDeResposta;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

@Component
class CorsDaResposta extends FiltroDeResposta {
    @Override
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        String origem = CabecalhoDoPedido.texto(pedido, "Origin");
        if (origem != null && origem.endsWith(".exemplo.local")) {
            resposta.setHeader("Access-Control-Allow-Origin", origem);
            resposta.setHeader("Access-Control-Expose-Headers", "X-Total, Link, ETag");
            resposta.addHeader("Vary", "Origin");
        }
    }
}
