package agenda.rest;

import agenda.compatibilidade.ContratoLegado;
import agenda.modelo.Sala;
import agenda.modelo.TipoSala;
import agenda.repositorio.Salas;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/v1")
@RequestMapping(path = "/v1/salas", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
class SalaController {
    private final Salas salas;

    SalaController(Salas salas) {
        this.salas = salas;
    }

    @GetMapping
    ResponseEntity<List<Sala>> listar(@RequestParam("tipo") TipoSala tipo, @RequestParam("lugares") int lugares, @RequestParam("recurso") List<String> recursos,
            @RequestParam(name = "pagina", defaultValue = "1") int pagina, @RequestParam(name = "tamanho", defaultValue = "3") Integer tamanho) {
        List<Sala> achadas = salas.todas().stream()
                .filter(sala -> tipo == null || sala.getTipo() == tipo)
                .filter(sala -> sala.getQLugares() >= lugares)
                .filter(sala -> sala.getRecursos().containsAll(recursos))
                .toList();
        int porPagina = tamanho == null ? achadas.size() : tamanho;
        int de = Math.min(Math.max(pagina - 1, 0) * porPagina, achadas.size());
        int ate = Math.min(de + porPagina, achadas.size());
        return ResponseEntity.ok().header("X-Total", String.valueOf(achadas.size())).body(achadas.subList(de, ate));
    }

    @GetMapping("/{id}")
    Sala consultar(@PathVariable("id") int id) {
        return salas.buscar(id);
    }
}
