package almox.rest;

import almox.modelo.Unidade;
import org.springframework.web.bind.annotation.RequestParam;

public record FiltroDeItens(
        @RequestParam("texto") String texto,
        @RequestParam("unidade") Unidade unidade,
        @RequestParam("ativos") Boolean ativos,
        @RequestParam("abaixo_do_minimo") boolean abaixoDoMinimo,
        @RequestParam(name = "ordem", defaultValue = "codigo") String ordem,
        @RequestParam(name = "pagina", defaultValue = "1") int pagina,
        @RequestParam(name = "tamanho", defaultValue = "3") int tamanho) {
}
