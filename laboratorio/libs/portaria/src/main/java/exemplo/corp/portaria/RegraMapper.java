package exemplo.corp.portaria;

import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import exemplo.corp.mascara.Mascara;

/** Leva a RegraException para a resposta. */
@Provider
public class RegraMapper implements ExceptionMapper<RegraException> {

    private static final Logger LOG = LoggerFactory.getLogger(RegraMapper.class);

    @Override
    public Response toResponse(RegraException e) {
        LOG.warn("regra {} recusou: {}", e.getCodigo(), Mascara.meio(e.getMessage()));
        return Erros.resposta(e.getStatus(), e.getCodigo(), e.getMessage());
    }
}
