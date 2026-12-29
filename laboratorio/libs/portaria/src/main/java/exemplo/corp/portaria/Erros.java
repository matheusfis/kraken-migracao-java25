package exemplo.corp.portaria;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

/** A resposta de erro da empresa. Os servicos tambem usam direto, em return. */
public final class Erros {

    private Erros() {
    }

    public static Response resposta(int status, String codigo, String mensagem) {
        String corpo = "{\"codigo\":\"" + codigo + "\",\"mensagem\":\"" + mensagem + "\"}";
        return Response.status(status).type(MediaType.APPLICATION_JSON).header(Cabecalhos.CODIGO_ERRO, codigo).entity(corpo).build();
    }
}
