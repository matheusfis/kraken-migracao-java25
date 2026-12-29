package encomendas.api;

import encomendas.compatibilidade.ContratoLegado;
import encomendas.compatibilidade.FormatosComoAntes;
import encomendas.compatibilidade.RespostaPronta;
import encomendas.modelo.Encomenda;
import encomendas.servico.Encomendas;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Etiqueta de uma encomenda. As impressoras dos galpões leem em ISO-8859-1. */
@RestController
@ContratoLegado(value = "/api/v2", subRecurso = true)
@RequestMapping("/api/v2/encomendas/{numero: \\d+}/etiqueta")
public class EtiquetaController {
    private final Encomendas encomendas;

    public EtiquetaController(Encomendas encomendas) {
        this.encomendas = encomendas;
    }

    @GetMapping(produces = "text/plain")
    public String resumo(@PathVariable("numero") long numero) {
        Encomenda encomenda = achar(numero);
        return encomenda.getNumero() + " " + encomenda.getDestinatario() + " " + encomenda.getModalidade();
    }

    @GetMapping(path = "{arquivo}.{tipo: zpl|csv}", produces = "application/octet-stream")
    public ResponseEntity<?> baixar(@PathVariable("numero") long numero, @PathVariable("arquivo") String arquivo, @PathVariable("tipo") String tipo,
            @RequestHeader("Accept-Encoding") String aceita) {
        Encomenda encomenda = achar(numero);
        String data = FormatosComoAntes.data("dd/MM/yyyy HH:mm z", Locale.getDefault()).format(encomenda.getEventos().get(0).getQuando());
        String t = tipo.equals("csv")
                ? encomenda.getNumero() + ";" + encomenda.getDestinatario() + ";" + data + "\r\n"
                : "^XA^FD" + encomenda.getDestinatario() + "^FS^FD" + data + "^FS^XZ";
        byte[] bytes = t.getBytes(StandardCharsets.ISO_8859_1);
        String nome = "attachment; filename=\"" + arquivo + "-ção." + tipo + "\"";
        if (aceita != null && aceita.contains("gzip")) {
            StreamingResponseBody s = o -> {
                GZIPOutputStream g = new GZIPOutputStream(o);
                g.write(bytes);
                g.finish();
            };
            return ResponseEntity.ok().header("Content-Encoding", "gzip").header("Content-Disposition", nome).body(s);
        }
        return ResponseEntity.ok().header("Content-Disposition", nome).body(bytes);
    }

    private Encomenda achar(long numero) {
        Encomenda e = encomendas.buscar(numero);
        if (e == null) {
            throw new RespostaPronta(404).daClasse("NotFoundException");
        }
        return e;
    }
}
