package exemplo.corp.rastreio;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** As verificacoes da versao 1.3.0, em uma aplicacao Spring Boot 4 que so declara a lib. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = RastreioNoServicoTest.Servico.class)
class RastreioNoServicoTest {

    @Configuration
    @EnableAutoConfiguration
    @Import(Contas.class)
    static class Servico {
    }

    @RestController
    static class Contas {
        @GetMapping("/contas")
        String atual() {
            return Rastreio.atual() + " " + Rastreio.paraLog();
        }

        @GetMapping("/contas/erro")
        String erro() {
            throw new IllegalStateException("falhou");
        }

        @GetMapping("/contas/erro-sem-tratador")
        String erroSemTratador() {
            throw new UnsupportedOperationException("falhou");
        }

        @ExceptionHandler
        ResponseEntity<String> tratar(IllegalStateException e) {
            return ResponseEntity.status(500).body(e.getMessage());
        }
    }

    @Value("${local.server.port}")
    int porta;

    private HttpResponse<String> chamar(String caminho, String rastreio) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/" + caminho));
        if (rastreio != null) {
            b.header("X-Rastreio", rastreio);
        }
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void devolveOCodigoRecebido() throws Exception {
        HttpResponse<String> r = chamar("contas", "abcd-1234-wxyz");
        assertThat(r.headers().allValues("X-Rastreio")).containsExactly("abcd-1234-wxyz");
        assertThat(r.body()).isEqualTo("abcd-1234-wxyz abcd...wxyz");
    }

    @Test
    void criaUmCodigoQuandoNaoVem() throws Exception {
        assertThat(chamar("contas", null).headers().firstValue("X-Rastreio").orElseThrow()).hasSize(36);
        assertThat(chamar("contas", "").headers().firstValue("X-Rastreio").orElseThrow()).hasSize(36);
    }

    @Test
    void rotaQueNaoExisteSaiSemOCabecalho() throws Exception {
        HttpResponse<String> r = chamar("nada", "abcd-1234-wxyz");
        assertThat(r.statusCode()).isEqualTo(404);
        assertThat(r.headers().firstValue("X-Rastreio")).isEmpty();
    }

    @Test
    void erroLevaOMesmoCodigo() throws Exception {
        for (String caminho : new String[] {"contas/erro", "contas/erro-sem-tratador"}) {
            HttpResponse<String> r = chamar(caminho, "abcd-1234-wxyz");
            assertThat(r.statusCode()).isEqualTo(500);
            assertThat(r.headers().allValues("X-Rastreio")).containsExactly("abcd-1234-wxyz");
        }
    }

    @Test
    void oServicoPodeTrocarOuDesligar() {
        WebApplicationContextRunner servico = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(RastreioAutoConfiguration.class));
        RastreioInterceptor outro = new RastreioInterceptor();
        servico.run(c -> assertThat(c).hasSingleBean(RastreioInterceptor.class));
        servico.withBean(RastreioInterceptor.class, () -> outro).run(c -> assertThat(c.getBean(RastreioInterceptor.class)).isSameAs(outro));
        servico.withPropertyValues("corp.rastreio.enabled=false").run(c -> assertThat(c).doesNotHaveBean(RastreioInterceptor.class));
    }
}
