package exemplo.compatibilidade;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Troca o JSON de erro do Spring Boot por corpo vazio. A pagina antiga mostrava classe e linha do erro, e isso nao
 * volta de proposito.
 */
@Controller
class PaginaDeErro implements ErrorController {

    @RequestMapping("${spring.web.error.path:/error}")
    ResponseEntity<Void> responder(HttpServletRequest pedido, HttpServletResponse resposta) {
        CabecalhosDoServidor.completar(pedido, resposta);
        Object status = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        return ResponseEntity.status(status instanceof Integer numero ? numero : 404).build();
    }
}
