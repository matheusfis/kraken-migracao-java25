package encomendas.api;

import encomendas.compatibilidade.ContratoLegado;
import encomendas.servico.EncomendaBloqueada;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(annotations = ContratoLegado.class)
public class TratadorDeErros {
    @ExceptionHandler
    ResponseEntity<String> bloqueada(EncomendaBloqueada e) {
        return ResponseEntity.status(423).contentType(MediaType.parseMediaType("text/plain;charset=ISO-8859-1")).body(e.getMessage());
    }
}
