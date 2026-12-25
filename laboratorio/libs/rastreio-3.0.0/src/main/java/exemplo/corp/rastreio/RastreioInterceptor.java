package exemplo.corp.rastreio;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Abre o rastreio quando uma rota e escolhida e devolve o codigo no cabecalho da resposta. */
public class RastreioInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
        // Em erro, o Spring passa o mesmo pedido de novo, por /error: o codigo da primeira passagem ja esta na resposta.
        // Endereco que nao existe cai na busca de arquivo estatico, que nao e um metodo de controller: sai sem o codigo, como antes.
        if (rota instanceof HandlerMethod && pedido.getDispatcherType() != DispatcherType.ERROR) {
            resposta.setHeader(Cabecalhos.RASTREIO, Rastreio.abrir(pedido.getHeader(Cabecalhos.RASTREIO)));
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest pedido, HttpServletResponse resposta, Object rota, Exception erro) {
        Rastreio.fechar();
    }
}
