package almox.rest;

import almox.servico.RegraVioladaException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.ejb.EJBException;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class EjbMapper implements ExceptionMapper<EJBException> {
    private static final Logger LOG = Logger.getLogger(EjbMapper.class.getName());
    @Context
    private HttpHeaders cabecalhos;

    @Override
    public Response toResponse(EJBException e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa instanceof RegraVioladaException) {
                RegraVioladaException regra = (RegraVioladaException) causa;
                return Erro.resposta(409, cabecalhos, regra.getChave(), regra.getValores());
            }
        }
        LOG.log(Level.SEVERE, "falha no EJB", e);
        return Erro.resposta(500, cabecalhos, "interno");
    }
}
