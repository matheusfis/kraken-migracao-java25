package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.util.MultiValueMap;

/**
 * O que a escolha da rota precisa saber do pedido. O motor antigo aceitava atalhos que ninguem costuma lembrar:
 * {@code ?_method=}, {@code ?_type=}, {@code ?_ctype=} e o cabecalho X-HTTP-Method-Override.
 */
final class Pedido {

    private final HttpServletRequest original;
    private final MultiValueMap<String, String> consulta;

    Pedido(HttpServletRequest original) {
        this.original = original;
        this.consulta = Textos.pares(original.getQueryString(), StandardCharsets.UTF_8);
    }

    MultiValueMap<String, String> consulta() {
        return consulta;
    }

    String metodo() {
        String trocado = consulta.getFirst("_method");
        if (trocado != null) {
            return trocado;
        }
        List<String> cabecalho = Collections.list(original.getHeaders("X-HTTP-Method-Override"));
        return cabecalho.size() == 1 ? cabecalho.get(0) : original.getMethod();
    }

    /** So o primeiro cabecalho Accept vale. Texto que nao da para ler e recusado com 406. */
    List<Tipo> aceitos() {
        String atalho = consulta.getFirst("_type");
        String cabecalho = original.getHeader(HttpHeaders.ACCEPT);
        String texto = atalho != null ? porExtenso(atalho) : cabecalho;
        return texto == null ? List.of(Tipo.QUALQUER) : lerOuRecusar(406, () -> Tipo.lista(texto));
    }

    /** O tipo do corpo, ou nulo. Texto que nao da para ler e recusado com 415. */
    Tipo enviado() {
        String atalho = consulta.getFirst("_ctype");
        String cabecalho = original.getHeader(HttpHeaders.CONTENT_TYPE);
        String texto = cabecalho == null && atalho != null ? porExtenso(atalho) : cabecalho;
        return texto == null ? null : lerOuRecusar(415, () -> Tipo.de(texto));
    }

    private static String porExtenso(String atalho) {
        return switch (atalho) {
            case "json" -> "application/json";
            case "text" -> "text/*";
            case "xml" -> "application/xml";
            case "atom" -> "application/atom+xml";
            case "html" -> "text/html";
            case "wadl" -> "application/vnd.sun.wadl+xml";
            default -> atalho;
        };
    }

    private static <T> T lerOuRecusar(int status, Supplier<T> leitura) {
        try {
            return leitura.get();
        } catch (IllegalArgumentException e) {
            throw RespostaPronta.recusa(status, "ClientErrorException", null, e);
        }
    }
}
