package almox.rest;

import almox.compatibilidade.ContratoLegado;
import almox.modelo.Auditoria;
import almox.servico.Registro;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ContratoLegado("/api")
@RequestMapping("/api/auditoria")
public class AuditoriaController {

    private final Registro registro;

    public AuditoriaController(Registro registro) {
        this.registro = registro;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public List<Map<String, Object>> ultimos(@RequestParam(name = "limite", defaultValue = "10") int limite) {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Auditoria a : registro.ultimos(limite)) {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("id", a.getId());
            linha.put("quando", a.getQuando());
            linha.put("acao", a.getAcao());
            linha.put("item", a.getItemCodigo());
            linha.put("detalhe", a.getDetalhe());
            lista.add(linha);
        }
        return lista;
    }
}
