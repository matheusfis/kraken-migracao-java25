package encomendas.api;

import encomendas.compatibilidade.ContratoLegado;
import encomendas.modelo.Encomenda;
import encomendas.modelo.Evento;
import encomendas.servico.Encomendas;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;

@RestController
@ContratoLegado("/api/v2")
@RequestMapping("/api/v2/rastreio")
public class RastreioController {
    private final Encomendas encomendas;

    public RastreioController(Encomendas encomendas) {
        this.encomendas = encomendas;
    }

    /** Página curta do atendimento, que lembra a última consulta. */
    @GetMapping(path = "{codigo}", produces = {"text/plain;charset=UTF-8", "application/json"})
    public String situacao(@PathVariable("codigo") String codigo, HttpServletRequest pedido) {
        Encomenda e = encomendas.buscar(Long.parseLong(codigo.trim()));
        HttpSession s = pedido.getSession();
        Object antes = s.getAttribute("ultima");
        s.setAttribute("ultima", codigo);
        return "{\"situacao\":\"" + (e.isEntregue() ? "entregue" : "a caminho") + "\",\"anterior\":" + (antes == null ? null : "\"" + antes + "\"") + "}";
    }

    @GetMapping("{codigo}/mapa/{caminho: .+}")
    public ResponseEntity<Void> mapa(@PathVariable("codigo") String codigo, @PathVariable("caminho") String caminho) {
        return ResponseEntity.status(303).header("Location", URI.create("https://mapas.example.com/" + codigo + "/" + caminho.replace(" ", "+")).toString()).build();
    }

    @GetMapping(path = "{codigo}/espera", produces = "application/json")
    public DeferredResult<Evento> esperar(@PathVariable("codigo") String codigo) {
        DeferredResult<Evento> r = new DeferredResult<>(0L);
        new Thread(() -> {
            try {
                r.setResult(encomendas.buscar(Long.parseLong(codigo)).getEventos().get(0));
            } catch (RuntimeException ex) {
                r.setErrorResult(ex);
            }
        }).start();
        return r;
    }
}
