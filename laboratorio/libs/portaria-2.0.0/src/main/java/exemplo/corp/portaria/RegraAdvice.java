package exemplo.corp.portaria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import exemplo.corp.mascara.Mascara;

/** O RegraMapper da versao 1. */
@RestControllerAdvice
public class RegraAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(RegraAdvice.class);

    @ExceptionHandler
    public ResponseEntity<String> regra(RegraException e) {
        LOG.warn("regra {} recusou: {}", e.getCodigo(), Mascara.meio(e.getMessage()));
        return Erros.resposta(e.getStatus(), e.getCodigo(), e.getMessage());
    }
}
