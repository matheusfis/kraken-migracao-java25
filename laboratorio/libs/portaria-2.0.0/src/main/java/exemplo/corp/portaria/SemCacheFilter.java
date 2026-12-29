package exemplo.corp.portaria;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Toda resposta sai com Cache-Control: no-store, tambem 404 e 405, e o valor que a rota escrever nao vale: era o putSingle da versao 1. */
public class SemCacheFilter extends NaResposta {

    @Override
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        if (Canal.atual() != null) {
            resposta.setHeader(Cabecalhos.CANAL_ATENDIDO, Canal.atual());
        }
    }

    /** A versao 1 limpava aqui tambem, e esquecia do erro que ninguem tratou: a thread voltava com o canal de outra chamada. */
    @Override
    protected void aoTerminar() {
        Canal.limpar();
    }
}
