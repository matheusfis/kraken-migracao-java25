package cartao;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import exemplo.corp.portaria.Canal;
import exemplo.corp.portaria.Erros;
import exemplo.corp.portaria.RegraException;

@RestController
@RequestMapping("/v1/contas")
public class Contas {
    @GetMapping(produces = "text/plain")
    public String canal() {
        return Canal.atual();
    }

    @PostMapping(consumes = "application/json", produces = "application/json")
    public String nova(@RequestBody String corpo) {
        return "{\"canal\":\"" + Canal.atual() + "\"}";
    }

    @GetMapping(path = "/saldo", produces = "application/json")
    public String saldo() {
        throw new RegraException("SALDO", "Saldo indisponível para a conta");
    }

    @GetMapping(path = "/limite", produces = "application/json")
    public String limite() {
        throw new RegraException(409, "LIMITE", "Limite \"diário\" já usado");
    }

    @GetMapping(path = "/guardado", produces = "text/plain")
    public ResponseEntity<String> guardado() {
        return ResponseEntity.ok().header("Cache-Control", "max-age=60").body("guardado");
    }

    @GetMapping(path = "/bloqueada", produces = "application/json")
    public Object bloqueada() {
        return Erros.resposta(423, "BLOQUEADA", "Conta bloqueada");
    }

    @GetMapping("/sumida")
    public ResponseEntity<Void> sumida() {
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/falha")
    public String falha() {
        throw new IllegalStateException("quebrou");
    }

    @GetMapping(path = "/lento", produces = "text/plain")
    public String lento() throws InterruptedException {
        String antes = Canal.atual();
        Thread.sleep(40);
        return antes + "=" + Canal.atual();
    }
}
