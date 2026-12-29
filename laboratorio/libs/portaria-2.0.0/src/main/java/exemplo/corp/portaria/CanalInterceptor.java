package exemplo.corp.portaria;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.springframework.http.ResponseEntity;

/** Confere o canal antes da rota. Como o filtro da versao 1, nao age em endereco que nao existe nem em verbo errado. */
public class CanalInterceptor extends AntesDaRota {

    private final Set<String> permitidos;

    public CanalInterceptor(String lista) {
        // Sem trim: na versao 1, um espaco na lista fazia o canal ser recusado.
        permitidos = new HashSet<>(Arrays.asList(lista.split(",")));
    }

    @Override
    protected ResponseEntity<String> antes(HttpServletRequest pedido, HttpServletResponse resposta) {
        String canal = cabecalho(pedido, Cabecalhos.CANAL);
        if (canal == null) {
            return Erros.resposta(400, "CANAL_AUSENTE", "Informe o cabeçalho X-Canal");
        }
        if (!permitidos.contains(canal.trim().toUpperCase())) {
            return Erros.resposta(403, "CANAL_NEGADO", "Canal " + canal + " sem permissão");
        }
        Canal.definir(canal.trim().toUpperCase());
        return null;
    }
}
