package almox.rest;

import almox.compatibilidade.ContratoLegado;
import almox.compatibilidade.EnderecoDoPedido;
import almox.modelo.Movimento;
import almox.modelo.Periodo;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Movimentos de um item. */
@RestController
@ContratoLegado(value = "/api", subRecurso = true)
@RequestMapping(path = "/api/itens/{codigo}/movimentos", produces = MediaType.APPLICATION_JSON_VALUE)
public class MovimentosController {

    private final Estoque estoque;

    public MovimentosController(Estoque estoque) {
        this.estoque = estoque;
    }

    @GetMapping
    public List<MovimentoDto> listar(@PathVariable("codigo") String codigo, @RequestParam("periodo") Periodo periodo)
            throws ItemNaoEncontrado {
        return estoque.movimentos(codigo, periodo).stream().map(MovimentoDto::new).toList();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimentoDto> lancar(@PathVariable("codigo") String codigo, @RequestBody MovimentoNovo novo,
            HttpServletRequest pedido) throws ItemNaoEncontrado {
        Movimento m = estoque.movimentar(codigo, novo.getTipo(), novo.getQuantidade(), novo.getDocumento());
        return ResponseEntity.created(EnderecoDoPedido.semConsulta(pedido).caminho("{id}", m.getId()).montar())
                .body(new MovimentoDto(m));
    }
}
