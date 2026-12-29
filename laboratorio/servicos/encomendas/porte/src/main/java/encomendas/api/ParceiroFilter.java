package encomendas.api;

import encomendas.compatibilidade.CabecalhoDoPedido;
import encomendas.compatibilidade.RespostaPronta;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Só parceiro cadastrado grava. */
public class ParceiroFilter implements HandlerInterceptor {
    private static final List<String> PARCEIROS = List.of("loja-azul", "loja-verde");

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
        if (!(rota instanceof HandlerMethod m) || !m.hasMethodAnnotation(Parceiro.class)) {
            return true;
        }
        String p = CabecalhoDoPedido.texto(pedido, "X-Parceiro");
        if (p == null) {
            throw RespostaPronta.barrar(ResponseEntity.status(401).header("WWW-Authenticate", "Parceiro realm=\"encomendas\"").build());
        }
        if (!PARCEIROS.contains(p)) {
            throw RespostaPronta.barrar(ResponseEntity.status(403).contentType(MediaType.TEXT_PLAIN).body("parceiro não cadastrado: " + p));
        }
        return true;
    }
}
