package exemplo.corp.portaria;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** O erro padrao da empresa. O texto sai como a versao 1 escrevia, tambem quando a mensagem tem aspas. */
public final class Erros {

    private Erros() {
    }

    public static ResponseEntity<String> resposta(int status, String codigo, String mensagem) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).header(Cabecalhos.CODIGO_ERRO, codigo)
                .body("{\"codigo\":\"" + codigo + "\",\"mensagem\":\"" + mensagem + "\"}");
    }
}
