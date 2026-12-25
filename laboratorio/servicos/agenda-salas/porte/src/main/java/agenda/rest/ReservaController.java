package agenda.rest;

import agenda.compatibilidade.ContratoLegado;
import agenda.modelo.PedidoReserva;
import agenda.modelo.Reserva;
import agenda.servico.Comprovante;
import agenda.servico.ReservaService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/v1")
@RequestMapping(path = "/v1/reservas", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
class ReservaController {
    private final ReservaService service;
    private final Comprovante comprovante;

    ReservaController(ReservaService service, Comprovante comprovante) {
        this.service = service;
        this.comprovante = comprovante;
    }

    @PostMapping
    ResponseEntity<Reserva> criar(@Valid @RequestBody PedidoReserva pedido, @RequestHeader("X-Canal") String canal,
            @RequestAttribute(RastreioDoPedido.CABECALHO) String rastreio) {
        Reserva reserva = service.criar(pedido, canal, rastreio);
        return ResponseEntity.created(URI.create("reservas/" + reserva.getCodigo())).body(reserva);
    }

    @GetMapping("/{codigo}")
    Reserva consultar(@PathVariable("codigo") String codigo) {
        return service.buscar(codigo);
    }

    @PutMapping(path = "/{codigo}/cancelamento", consumes = MediaType.ALL_VALUE)
    void cancelar(@PathVariable("codigo") String codigo) {
        service.cancelar(codigo);
    }

    @GetMapping(path = "/{codigo}/comprovante", produces = MediaType.TEXT_PLAIN_VALUE)
    String comprovante(@PathVariable("codigo") String codigo) {
        return comprovante.escrever(service.buscar(codigo));
    }
}
