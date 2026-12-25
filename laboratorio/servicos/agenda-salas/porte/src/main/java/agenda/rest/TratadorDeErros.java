package agenda.rest;

import agenda.compatibilidade.ContratoLegado;
import agenda.compatibilidade.ErrosComoAntes;
import agenda.compatibilidade.RespostaPronta;
import agenda.modelo.NegocioException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Vale so para o contrato antigo: fora de /v1, quem respondia era o servidor. */
@RestControllerAdvice(annotations = ContratoLegado.class)
class TratadorDeErros {
    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler
    ResponseEntity<Erro> regraDeNegocio(NegocioException e) {
        return responder(e.getStatus(), new Erro(e.getCodigo(), e.getMessage()));
    }

    @ExceptionHandler
    ResponseEntity<Erro> pedidoInvalido(ConstraintViolationException e) {
        TreeSet<String> linhas = new TreeSet<>();
        for (ConstraintViolation<?> violacao : e.getConstraintViolations()) {
            linhas.add(ErrosComoAntes.caminho(violacao) + ": " + violacao.getMessage());
        }
        Erro erro = new Erro("PEDIDO_INVALIDO", "Confira os campos");
        linhas.forEach(erro::detalhe);
        return responder(422, erro);
    }

    /** Recebe tambem os erros do framework, como rota que nao existe e verbo errado. */
    @ExceptionHandler
    ResponseEntity<Erro> qualquerOutro(Exception e) {
        if (e instanceof RespostaPronta || e instanceof ErrorResponse) {
            int status = ErrosComoAntes.status(e);
            return responder(status, new Erro("HTTP_" + status, ErrosComoAntes.mensagem(e)));
        }
        LOG.error("Erro inesperado", e);
        return responder(500, new Erro("ERRO_INTERNO", "Tente de novo mais tarde"));
    }

    private static ResponseEntity<Erro> responder(int status, Erro erro) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(erro);
    }
}
