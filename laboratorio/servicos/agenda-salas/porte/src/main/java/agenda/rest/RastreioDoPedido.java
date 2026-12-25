package agenda.rest;

import agenda.compatibilidade.CabecalhoDoPedido;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.web.servlet.HandlerInterceptor;

/** Guarda o X-Rastreio do pedido, ou cria um. Como o filtro antigo, nao roda quando nenhuma rota e escolhida. */
class RastreioDoPedido implements HandlerInterceptor {
    static final String CABECALHO = "X-Rastreio";

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
        String rastreio = CabecalhoDoPedido.texto(pedido, CABECALHO);
        if (rastreio == null || rastreio.isEmpty()) {
            rastreio = UUID.randomUUID().toString();
        }
        pedido.setAttribute(CABECALHO, rastreio);
        return true;
    }
}
