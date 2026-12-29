package encomendas.api;

import encomendas.compatibilidade.CondicaoDoPedido;
import encomendas.compatibilidade.ContratoLegado;
import encomendas.compatibilidade.Formulario;
import encomendas.modelo.Cotacao;
import encomendas.modelo.Modalidade;
import encomendas.servico.CidadesCliente;
import encomendas.servico.Precos;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/api/v2")
@RequestMapping(path = "/api/v2/cotacoes", produces = "application/json")
public class CotacaoController {
    private static final String CACHE = "private,no-transform,max-age=60";

    private final CidadesCliente cidades;
    private final Precos precos;

    public CotacaoController(CidadesCliente cidades, Precos precos) {
        this.cidades = cidades;
        this.precos = precos;
    }

    @GetMapping
    public ResponseEntity<?> cotar(@RequestParam("cep") String cep, @RequestParam(name = "peso", defaultValue = "1.0") double peso,
            @RequestParam(name = "modalidade", defaultValue = "NORMAL") Modalidade modalidade, @RequestParam("dia") Long dia,
            @RequestParam("volumes") int volumes, @RequestHeader(name = "X-Canal", defaultValue = "site") String canal,
            @CookieValue("loja") String loja, HttpServletRequest pedido) {
        if (cep == null || cep.trim().isEmpty()) {
            return ResponseEntity.status(422).contentType(MediaType.APPLICATION_JSON).body("{\"erro\":\"informe o cep\"}");
        }
        Map<String, Object> cidade = cidades.buscar(cep, canal);
        if (cidade == null) {
            return ResponseEntity.status(404).build();
        }
        Cotacao c = montar(cep, peso, modalidade, dia, cidade);
        String etiqueta = "W/\"" + Integer.toHexString((cep + peso + modalidade + dia + canal).hashCode()) + "\"";
        ResponseEntity.BodyBuilder igual = CondicaoDoPedido.conferir(pedido, etiqueta);
        if (igual != null) {
            return igual.header("Cache-Control", CACHE).build();
        }
        ResponseEntity.BodyBuilder r = ResponseEntity.ok().header("ETag", etiqueta).header("Cache-Control", CACHE);
        if (loja != null) {
            r.header("X-Loja", loja);
        } else {
            r.header("Set-Cookie", "loja=padrao;Comment=\"loja da cotação\";Max-Age=3600;Path=/encomendas;Version=1");
        }
        return r.body(c);
    }

    /** Formulário do site antigo. */
    @PostMapping(consumes = "application/x-www-form-urlencoded", produces = "text/html;charset=UTF-8")
    public String formulario(@Formulario("cep") String cep, @Formulario(value = "peso", defaultValue = "1") float peso, @Formulario("modalidade") Modalidade modalidade) {
        Map<String, Object> cidade = cidades.buscar(cep, "formulario");
        BigDecimal p = precos.preco(modalidade, peso, ((Number) cidade.get("zona")).intValue());
        return "<p>" + cidade.get("cidade") + ": " + String.format("%,.2f", p) + " (" + modalidade + ", " + peso + " kg)</p>";
    }

    private Cotacao montar(String cep, double peso, Modalidade m, Long dia, Map<String, Object> cidade) {
        Cotacao c = new Cotacao();
        c.cep = cep;
        c.cidade = (String) cidade.get("cidade");
        c.modalidade = m;
        c.preco = precos.preco(m, peso, ((Number) cidade.get("zona")).intValue());
        c.pesoCubado = peso * 1.1;
        c.fator = (float) (peso / 3);
        precos.preencher(c, dia == null ? new Date() : new Date(dia));
        return c;
    }
}
