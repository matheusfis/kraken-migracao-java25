package encomendas.api;

import encomendas.compatibilidade.ContratoLegado;
import encomendas.compatibilidade.EnderecoDoPedido;
import encomendas.compatibilidade.RespostaPronta;
import encomendas.modelo.Encomenda;
import encomendas.modelo.Evento;
import encomendas.modelo.Modalidade;
import encomendas.modelo.NovaEncomenda;
import encomendas.servico.CidadesCliente;
import encomendas.servico.Encomendas;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import java.net.URI;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.MatrixVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/api/v2")
@RequestMapping(path = "/api/v2/encomendas", produces = "application/json", consumes = "application/json")
public class EncomendasController {
    private final Encomendas encomendas;
    private final CidadesCliente cidades;

    public EncomendasController(Encomendas encomendas, CidadesCliente cidades) {
        this.encomendas = encomendas;
        this.cidades = cidades;
    }

    @GetMapping
    public ResponseEntity<List<Encomenda>> listar(@RequestParam("desde") Date desde, @RequestParam("modalidade") List<Modalidade> modalidades,
            @RequestParam("nome") String nome, @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "tamanho", defaultValue = "2") @Max(50) int tamanho, HttpServletRequest pedido) {
        List<Encomenda> l = encomendas.listar(desde, modalidades, nome);
        int de = Math.min((pagina - 1) * tamanho, l.size());
        int ate = Math.min(de + tamanho, l.size());
        List<Encomenda> parte = l.subList(de, ate);
        ResponseEntity.BodyBuilder r = ResponseEntity.ok().header("X-Total", "" + l.size());
        if (ate < l.size()) {
            r.header("Link", link(pedido, pagina + 1, "next"));
        }
        if (pagina > 1) {
            r.header("Link", link(pedido, pagina - 1, "prev"));
        }
        return r.body(parte);
    }

    private static String link(HttpServletRequest pedido, int pagina, String nome) {
        return "<" + EnderecoDoPedido.comConsulta(pedido).trocar("pagina", pagina).montar() + ">;rel=\"" + nome + "\"";
    }

    @GetMapping("{numero}")
    public ResponseEntity<?> buscar(@PathVariable("numero") long numero, @MatrixVariable("campos") String campos) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) {
            throw new RespostaPronta(404, "Encomenda " + numero + " não encontrada").daClasse("NotFoundException");
        }
        List<Evento> eventos = e.getEventos();
        long ultima = eventos.get(eventos.size() - 1).getQuando().getTime();
        return ResponseEntity.ok().lastModified(ultima).body("eventos".equals(campos) ? eventos : e);
    }

    @PostMapping
    @Parceiro
    public ResponseEntity<?> postar(@Valid @RequestBody NovaEncomenda n) {
        Encomenda e = new Encomenda();
        e.setDestinatario(n.getDestinatario());
        e.setCep(n.getCep());
        e.setModalidade(n.getModalidade());
        e.setPeso(n.getPeso());
        e.setValor(n.getValor());
        e.setExtras(n.getExtras());
        e.setTentativas(n.getVolumes());
        e.setPrevisao(LocalDate.of(2026, 1, 1).plusDays(n.getModalidade().getDias()));
        e.getEventos().add(new Evento(n.getColeta() == null ? new Date(0) : n.getColeta(), n.isSeguro() ? "Postada com seguro" : "Postada", null));
        encomendas.gravar(e);
        cidades.avisar(e.getNumero(), e.getDestinatario());
        return ResponseEntity.created(URI.create("encomendas/" + e.getNumero())).body(Collections.singletonMap("numero", e.getNumero()));
    }

    @PutMapping(path = "{numero: \\d+}/entrega", consumes = "*/*")
    public Encomenda entregar(@PathVariable("numero") long numero, @RequestBody byte[] assinatura) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) {
            throw new RespostaPronta(410, "sem encomenda");
        }
        e.setEntregue(true);
        e.setAssinatura(assinatura);
        return e;
    }

    @PatchMapping("{numero}")
    public Encomenda ajustar(@PathVariable("numero") long numero, @RequestBody Map<String, Object> campos) {
        Encomenda e = encomendas.buscar(numero);
        if (campos.containsKey("peso")) {
            e.setPeso(((Number) campos.get("peso")).doubleValue());
        }
        if (campos.containsKey("destinatario")) {
            e.setDestinatario((String) campos.get("destinatario"));
        }
        return e;
    }

    @DeleteMapping("{numero}")
    public void excluir(@PathVariable("numero") long numero) {
        encomendas.excluir(numero);
    }
}
