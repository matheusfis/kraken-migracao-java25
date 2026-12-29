package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Map;
import java.util.stream.Stream;

/**
 * O que um filtro ou um servlet recebe de getParameter. Sem charset no pedido, o Liberty lia o endereco e o formulario
 * em ISO-8859-1, e o Spring Boot le em UTF-8: "%C3%A7" chegava como dois caracteres, e nao como um.
 */
final class ParametrosDoServidor {

    private ParametrosDoServidor() {
    }

    /**
     * No mesmo nome, primeiro o valor do endereco, depois o do corpo. Quem ler o corpo depois disso encontra ele
     * vazio. Quem percorre getParameterNames ou getParameterMap recebe os nomes na ordem do Liberty: a de uma
     * Hashtable com os do corpo, que recebia depois os do endereco.
     */
    static Map<String, String[]> ler(HttpServletRequest pedido, boolean comCorpo) throws IOException {
        String declarado = pedido.getCharacterEncoding() == null ? "" : pedido.getCharacterEncoding();
        boolean vale = !declarado.isEmpty() && Charset.isSupported(declarado);
        Charset charset = vale ? Charset.forName(declarado) : StandardCharsets.ISO_8859_1;
        Map<String, String[]> doEndereco = separar(pedido.getQueryString(), charset);
        Map<String, String[]> lidos = doEndereco;
        if (comCorpo) {
            Charset doCorpo = declarado.isEmpty() ? charset : Charset.forName(declarado);
            lidos = separar(new String(pedido.getInputStream().readAllBytes(), doCorpo), doCorpo);
            for (Map.Entry<String, String[]> campo : doEndereco.entrySet()) {
                lidos.merge(campo.getKey(), campo.getValue(), (corpo, endereco) -> juntos(endereco, corpo));
            }
        }
        return Collections.unmodifiableMap(lidos);
    }

    /** Nome sem "=", como em "?teste", nao contava: getParameter dava nulo, e o Tomcat da um texto vazio. */
    private static Map<String, String[]> separar(String texto, Charset charset) {
        Map<String, String[]> lidos = new Hashtable<>();
        for (String par : texto == null ? new String[0] : texto.split("&")) {
            int igual = par.indexOf('=');
            if (igual > 0) {
                String[] valor = {abrir(par.substring(igual + 1), charset)};
                lidos.merge(abrir(par.substring(0, igual), charset), valor, ParametrosDoServidor::juntos);
            }
        }
        return lidos;
    }

    private static String[] juntos(String[] antes, String[] depois) {
        return Stream.of(antes, depois).flatMap(Stream::of).toArray(String[]::new);
    }

    /** Um "%" sem os dois digitos no fim do texto ficava como veio. No meio, com letra errada, dava erro 500. */
    private static String abrir(String texto, Charset charset) {
        int solto = texto.indexOf('%', Math.max(0, texto.length() - 2));
        if (solto == -1) {
            return Textos.decodificar(texto, charset, true);
        }
        return Textos.decodificar(texto.substring(0, solto), charset, true) + texto.substring(solto);
    }
}
