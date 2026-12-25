package almox.rest;

import almox.compatibilidade.ContratoLegado;
import almox.compatibilidade.RespostaPronta;
import almox.modelo.Item;
import almox.servico.Estoque;
import almox.servico.Importacao;
import almox.servico.ResumoDaImportacao;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@ContratoLegado("/api")
@RequestMapping("/api/inventario")
public class InventarioController {

    /** O file.encoding do servidor antigo. */
    private static final Charset DO_SERVIDOR = StandardCharsets.ISO_8859_1;
    private static final Locale BRASIL = Locale.of("pt", "BR");

    private final Estoque estoque;
    private final Importacao importacao;

    public InventarioController(Estoque estoque, Importacao importacao) {
        this.estoque = estoque;
        this.importacao = importacao;
    }

    @PostMapping(path = "/importacao", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResumoDaImportacao importar(@RequestParam("arquivo") MultipartFile arquivo) throws IOException {
        if (arquivo == null) {
            throw new RespostaPronta(400).daClasse("BadRequestException");
        }
        return importacao.importar(new String(arquivo.getBytes(), DO_SERVIDOR));
    }

    @GetMapping(path = "/exportacao", produces = "text/csv; charset=ISO-8859-1")
    public ResponseEntity<StreamingResponseBody> exportar() {
        List<Item> itens = estoque.listar(null, null, null, false, "codigo", 0, Integer.MAX_VALUE);
        StreamingResponseBody saida = o -> {
            DecimalFormat formato = new DecimalFormat("#,##0.000", new DecimalFormatSymbols(BRASIL));
            o.write("codigo;descricao;saldo;preco\r\n".getBytes(DO_SERVIDOR));
            for (Item i : itens) {
                o.write((i.getCodigo() + ";" + i.getDescricao() + ";" + formato.format(i.getSaldo()) + ";" + valor(i.getPreco()) + "\r\n").getBytes(DO_SERVIDOR));
            }
        };
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inventario.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(saida);
    }

    private static String valor(BigDecimal preco) {
        return preco == null ? "" : new DecimalFormat("#,##0.00", new DecimalFormatSymbols(BRASIL)).format(preco);
    }
}
