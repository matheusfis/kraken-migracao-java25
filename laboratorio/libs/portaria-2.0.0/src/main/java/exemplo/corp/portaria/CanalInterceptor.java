package exemplo.corp.portaria;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.ResponseEntity;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Confere o canal antes da rota. Como o filtro da versao 1, nao age em endereco que nao existe nem em verbo errado. */
public class CanalInterceptor implements HandlerInterceptor {

    private final Set<String> permitidos;

    public CanalInterceptor(String lista) {
        // Sem trim: na versao 1, um espaco na lista fazia o canal ser recusado.
        permitidos = new HashSet<>(Arrays.asList(lista.split(",")));
    }

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) throws IOException {
        if (!(rota instanceof HandlerMethod) || pedido.getDispatcherType() == DispatcherType.ERROR) {
            return true;
        }
        List<String> linhas = Collections.list(pedido.getHeaders(Cabecalhos.CANAL));
        if (linhas.isEmpty()) {
            return recusar(resposta, Erros.resposta(400, "CANAL_AUSENTE", "Informe o cabeçalho X-Canal"));
        }
        String canal = String.join(",", linhas);    // o JAX-RS juntava as linhas repetidas
        if (!permitidos.contains(canal.trim().toUpperCase())) {
            return recusar(resposta, Erros.resposta(403, "CANAL_NEGADO", "Canal " + canal + " sem permissão"));
        }
        Canal.definir(canal.trim().toUpperCase());
        resposta.setHeader(Cabecalhos.CANAL_ATENDIDO, Canal.atual());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest pedido, HttpServletResponse resposta, Object rota, Exception erro) {
        Canal.limpar();
    }

    private static boolean recusar(HttpServletResponse resposta, ResponseEntity<String> erro) throws IOException {
        resposta.setStatus(erro.getStatusCode().value());
        erro.getHeaders().forEach((nome, valores) -> valores.forEach(v -> resposta.setHeader(nome, v)));
        resposta.getOutputStream().write(erro.getBody().getBytes(StandardCharsets.UTF_8));
        return false;
    }
}
