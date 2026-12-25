package exemplo.compatibilidade;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponse;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.exc.UnexpectedEndOfInputException;
import tools.jackson.databind.DatabindException;

/**
 * O que um erro valia no servico antigo. Use nos tratadores que pegam {@code Exception} ou {@code Throwable}, para
 * responder com o mesmo status, a mesma mensagem e o mesmo nome de classe de antes.
 */
public final class ErrosComoAntes {

    private ErrosComoAntes() {
    }

    /** O status do WebApplicationException. O que o JAX-RS nao conhecia vale 500. */
    public static int status(Throwable erro) {
        if (erro instanceof RespostaPronta pronta) {
            return pronta.resposta().getStatusCode().value();
        }
        if (erro instanceof MetodoComoAntes.RetornoInvalido) {
            return 500;
        }
        if (erro instanceof ConstraintViolationException) {
            return 400;
        }
        return erro instanceof ErrorResponse resposta ? resposta.getStatusCode().value() : 500;
    }

    /** O texto que o getMessage() dava, como "HTTP 404 Not Found". */
    public static String mensagem(Throwable erro) {
        if (erro instanceof ResponseStatusException comMotivo && comMotivo.getReason() != null) {
            return comMotivo.getReason();
        }
        if (erro instanceof ErrorResponse) {
            HttpStatus conhecido = HttpStatus.resolve(status(erro));
            return "HTTP " + status(erro) + " " + (conhecido == null ? "" : conhecido.getReasonPhrase());
        }
        return erro.getMessage();
    }

    /** O nome da classe do erro, sem o pacote. O Jackson 3 trocou o nome das dele, e aqui valem os do Jackson 2. */
    public static String classe(Throwable erro) {
        if (erro instanceof RespostaPronta pronta) {
            return pronta.classe();
        }
        if (erro instanceof MetodoComoAntes.RetornoInvalido) {
            return "ResponseConstraintViolationException";
        }
        if (erro instanceof ErrorResponse) {
            return "WebApplicationException";
        }
        if (erro instanceof UnexpectedEndOfInputException) {
            return "JsonEOFException";
        }
        if (erro instanceof StreamReadException) {
            return "JsonParseException";
        }
        return erro.getClass() == DatabindException.class ? "JsonMappingException" : erro.getClass().getSimpleName();
    }

    /** O texto do getPropertyPath() antigo, como "validar.arg0.prazo". O de hoje traz o nome do parametro. */
    public static String caminho(ConstraintViolation<?> problema) {
        String texto = problema.getPropertyPath().toString();
        for (Path.Node no : problema.getPropertyPath()) {
            if (no.getKind() == ElementKind.PARAMETER) {
                int inicio = texto.indexOf('.') + 1;
                String antigo = "arg" + no.as(Path.ParameterNode.class).getParameterIndex();
                return texto.substring(0, inicio) + antigo + texto.substring(inicio + no.getName().length());
            }
        }
        return texto;
    }
}
