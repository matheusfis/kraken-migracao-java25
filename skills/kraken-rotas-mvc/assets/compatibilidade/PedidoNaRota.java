package exemplo.compatibilidade;

import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * O {@code HttpServletRequest} que a rota recebe. O motor antigo abria o corpo antes de chamar a rota, e por isso
 * {@code getParameter} so achava ali o que vinha no endereco. O campo de formulario saia do que o motor leu, em
 * UTF-8, e so no POST com o tipo escrito sem charset. No filtro e no servlet, quem le o formulario e
 * {@link ParametrosDoServidor}.
 */
final class PedidoNaRota extends HttpServletRequestWrapper {

    private static final String NO_PEDIDO = PedidoNaRota.class.getName();
    private static final String FORMULARIO = "application/x-www-form-urlencoded";
    private ServletInputStream corpo;

    private PedidoNaRota(HttpServletRequest pedido) {
        super(pedido);
    }

    /** Um pedido assincrono passa por aqui duas vezes e continua com o mesmo. */
    static PedidoNaRota comecar(HttpServletRequest pedido) {
        PedidoNaRota atual = (PedidoNaRota) pedido.getAttribute(NO_PEDIDO);
        if (atual == null) {
            atual = new PedidoNaRota(pedido);
            pedido.setAttribute(NO_PEDIDO, atual);
        }
        return atual;
    }

    /** O pedido que chegou dos filtros, sem os campos que o motor antigo juntava. */
    static HttpServletRequest original(HttpServletRequest pedido) {
        return pedido instanceof PedidoNaRota daRota ? (HttpServletRequest) daRota.getRequest() : pedido;
    }

    /** O corpo e um so: o que a camada ja leu nao volta, mesmo que um filtro tenha guardado uma copia dele. */
    @Override
    public ServletInputStream getInputStream() throws IOException {
        if (corpo == null) {
            byte[] doFiltro = CorpoDoPedido.trocado(this);
            corpo = doFiltro == null ? super.getInputStream() : CorpoDoPedido.entrada(doFiltro);
        }
        return corpo;
    }

    @Override
    public String getParameter(String nome) {
        String[] valores = getParameterValues(nome);
        return valores == null ? null : valores[0];
    }

    /** Com o mesmo nome no endereco e no corpo, so os do endereco. */
    @Override
    public String[] getParameterValues(String nome) {
        MultiValueMap<String, String> campos = campos();
        String[] valores = super.getParameterValues(nome);
        List<String> campo = valores == null ? campos.get(nome) : null;
        return campo == null ? valores : campo.toArray(String[]::new);
    }

    /** Com o mesmo nome no endereco e no corpo, so os do corpo. */
    @Override
    public Map<String, String[]> getParameterMap() {
        MultiValueMap<String, String> campos = campos();
        if (campos.isEmpty()) {
            return super.getParameterMap();
        }
        Map<String, String[]> todos = new LinkedHashMap<>(super.getParameterMap());
        campos.forEach((nome, valores) -> todos.put(nome, valores.toArray(String[]::new)));
        return todos;
    }

    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.enumeration(getParameterMap().keySet());
    }

    private MultiValueMap<String, String> campos() {
        String tipo = String.valueOf(CabecalhoDoPedido.tipoDeclarado(this));
        if (!getMethod().equals("POST") || tipo.startsWith("multipart/")) {
            return new LinkedMultiValueMap<>();
        }
        try {
            getInputStream();
            return tipo.equals(FORMULARIO) ? FormularioDoPedido.lerSoDoCorpo(this) : new LinkedMultiValueMap<>();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
