package exemplo.compatibilidade;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/** Troca o JSON de erro do Spring Boot por uma resposta sem corpo. Quem chama /error direto recebe 404 (E15). */
@Controller
public class ErroSemCorpo implements ErrorController {

    @RequestMapping("${spring.web.error.path:/error}")
    ResponseEntity<Void> erro(HttpServletRequest pedido) {
        Object status = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        return ResponseEntity.status(status == null ? 404 : (Integer) status).build();
    }
}
