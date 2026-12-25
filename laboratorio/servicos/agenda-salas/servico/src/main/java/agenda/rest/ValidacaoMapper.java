package agenda.rest;

import java.util.TreeSet;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class ValidacaoMapper implements ExceptionMapper<ConstraintViolationException> {
    @Override
    public Response toResponse(ConstraintViolationException e) {
        TreeSet<String> linhas = new TreeSet<>();
        for (ConstraintViolation<?> v : e.getConstraintViolations()) {
            linhas.add(v.getPropertyPath() + ": " + v.getMessage());
        }
        Erro erro = new Erro("PEDIDO_INVALIDO", "Confira os campos");
        for (String l : linhas) {
            erro.detalhe(l);
        }
        return Response.status(422).entity(erro).type(MediaType.APPLICATION_JSON).build();
    }
}
