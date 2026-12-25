package exemplo.compatibilidade;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/** Os campos do formulario, lidos do corpo uma vez por pedido e sem o limite de tamanho do servidor. */
final class FormularioDoPedido {

    private static final String LIDO = FormularioDoPedido.class.getName();

    private FormularioDoPedido() {
    }

    @SuppressWarnings("unchecked")
    static MultiValueMap<String, String> ler(HttpServletRequest pedido) throws IOException {
        if (pedido.getAttribute(LIDO) == null) {
            pedido.setAttribute(LIDO, abrir(pedido, RotasComoAntes.escolha(pedido).enviado()));
        }
        return (MultiValueMap<String, String>) pedido.getAttribute(LIDO);
    }

    private static MultiValueMap<String, String> abrir(HttpServletRequest pedido, Tipo tipo) throws IOException {
        if (tipo == null || tipo.combina(Tipo.FORMULARIO)) {
            Charset declarado = tipo == null ? null : tipo.charset();
            return doTexto(pedido, declarado == null ? StandardCharsets.UTF_8 : declarado);
        }
        if (tipo.combina(Tipo.MULTIPARTE)) {
            return dasPartes(pedido);
        }
        throw RespostaPronta.recusa(415, "NotSupportedException", null, null);
    }

    /** Com o corpo vazio, ou ja lido por um filtro, valem os parametros que o servidor guardou. */
    private static MultiValueMap<String, String> doTexto(HttpServletRequest pedido, Charset charset)
            throws IOException {
        String corpo = new String(pedido.getInputStream().readAllBytes(), charset);
        if (!corpo.isEmpty()) {
            return Textos.pares(corpo, charset);
        }
        MultiValueMap<String, String> lido = new LinkedMultiValueMap<>();
        pedido.getParameterMap().forEach((nome, valores) -> lido.addAll(nome, List.of(valores)));
        return lido;
    }

    private static MultiValueMap<String, String> dasPartes(HttpServletRequest pedido) throws IOException {
        MultiValueMap<String, String> lido = new LinkedMultiValueMap<>();
        try {
            for (Part parte : pedido.getParts()) {
                lido.add(parte.getName(), new String(parte.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (ServletException e) {
            throw new IllegalStateException("Nao foi possivel ler as partes do formulario", e);
        }
        return lido;
    }
}
