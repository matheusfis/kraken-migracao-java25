package almox.rest;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

/** Responde {"erros": {"campo": "mensagem"}}, em ordem alfabética de campo. */
@Provider
public class ValidacaoMapper implements ExceptionMapper<ConstraintViolationException> {
    @Override
    public Response toResponse(ConstraintViolationException e) {
        Map<String, String> erros = new TreeMap<>();
        for (ConstraintViolation<?> v : e.getConstraintViolations()) {
            String caminho = v.getPropertyPath().toString();
            erros.put(caminho.substring(caminho.lastIndexOf('.') + 1), v.getMessage());
        }
        return Response.status(422).type(MediaType.APPLICATION_JSON).entity(Collections.singletonMap("erros", erros)).build();
    }
}
