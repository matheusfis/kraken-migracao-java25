package almox.rest;

import almox.compatibilidade.Agrupado;
import almox.compatibilidade.CondicaoDoPedido;
import almox.compatibilidade.ContratoLegado;
import almox.compatibilidade.EnderecoDoPedido;
import almox.modelo.Item;
import almox.servico.Estoque;
import almox.servico.ItemNaoEncontrado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/api")
@RequestMapping(path = "/api/itens", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
public class ItensController {

    private static final String CACHE = "private,no-transform,max-age=60";

    private final Estoque estoque;
    private final int tamanhoMaximo;

    public ItensController(Estoque estoque, @Value("${almox.tamanho-maximo}") int tamanhoMaximo) {
        this.estoque = estoque;
        this.tamanhoMaximo = tamanhoMaximo;
    }

    @GetMapping
    public ResponseEntity<ListaDeItens> listar(@Agrupado FiltroDeItens filtro, HttpServletRequest pedido) {
        int tamanho = Math.min(Math.max(filtro.tamanho(), 1), tamanhoMaximo);
        int pagina = Math.max(filtro.pagina(), 1);
        long total = estoque.contar(filtro.texto(), filtro.unidade(), filtro.ativos(), filtro.abaixoDoMinimo());
        List<ItemDto> itens = estoque.listar(filtro.texto(), filtro.unidade(), filtro.ativos(), filtro.abaixoDoMinimo(),
                filtro.ordem(), (pagina - 1) * tamanho, tamanho).stream().map(ItemDto::new).toList();
        ResponseEntity.BodyBuilder resposta = ResponseEntity.ok().header("X-Total", String.valueOf(total));
        if ((long) pagina * tamanho < total) {
            resposta.header(HttpHeaders.LINK, link(pedido, pagina + 1, "next"));
        }
        if (pagina > 1) {
            resposta.header(HttpHeaders.LINK, link(pedido, pagina - 1, "prev"));
        }
        return resposta.body(new ListaDeItens(total, itens));
    }

    private static String link(HttpServletRequest pedido, int pagina, String relacao) {
        return "<" + EnderecoDoPedido.comConsulta(pedido).trocar("pagina", pagina).montar() + ">;rel=\"" + relacao + "\"";
    }

    @GetMapping("/{codigo}")
    public ResponseEntity<ItemDto> buscar(@PathVariable("codigo") String codigo, HttpServletRequest pedido) throws ItemNaoEncontrado {
        Item item = estoque.buscar(codigo);
        String etiqueta = "\"" + item.getCodigo() + "-" + item.getVersao() + "\"";
        ResponseEntity.BodyBuilder parada = CondicaoDoPedido.conferir(pedido, etiqueta);
        if (parada != null) {
            return parada.header(HttpHeaders.CACHE_CONTROL, CACHE).build();
        }
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, CACHE).eTag(etiqueta)
                .lastModified(item.getCriadoEm().getTime()).body(new ItemDto(item));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ItemDto> criar(@RequestBody @NotNull @Valid ItemNovo novo, HttpServletRequest pedido) {
        Item item = estoque.criar(novo.paraItem());
        URI novoEndereco = EnderecoDoPedido.semConsulta(pedido).caminho(item.getCodigo()).montar();
        return ResponseEntity.created(novoEndereco).body(new ItemDto(item));
    }

    @DeleteMapping("/{codigo}")
    public void excluir(@PathVariable("codigo") String codigo) throws ItemNaoEncontrado {
        estoque.excluir(codigo);
    }
}
