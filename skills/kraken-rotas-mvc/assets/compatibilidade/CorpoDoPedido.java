package exemplo.compatibilidade;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * O corpo em um filtro de pedido, no lugar de {@code getEntityStream} e {@code setEntityStream}. A rota ainda
 * recebe o corpo inteiro. O {@code getInputStream} do pedido, lido direto no filtro, deixaria a rota sem nada.
 */
public final class CorpoDoPedido {

    private static final String TROCADO = CorpoDoPedido.class.getName();

    private CorpoDoPedido() {
    }

    /**
     * Le o corpo e o deixa de novo para a rota. Em {@code multipart/form-data} devolve vazio e nao mexe em nada:
     * quem separa as partes e o Tomcat, e ele precisa ler o corpo da conexao.
     */
    public static byte[] ler(HttpServletRequest pedido) throws IOException {
        byte[] corpo = trocado(pedido);
        String tipo = String.valueOf(CabecalhoDoPedido.tipoDeclarado(pedido)).toLowerCase(Locale.ROOT);
        if (corpo != null || tipo.startsWith("multipart/")) {
            return corpo == null ? new byte[0] : corpo.clone();
        }
        trocar(pedido, pedido.getInputStream().readAllBytes());
        return ler(pedido);
    }

    /** Poe outro corpo no lugar do que veio. */
    public static void trocar(HttpServletRequest pedido, byte[] corpo) {
        pedido.setAttribute(TROCADO, corpo.clone());
    }

    /** O corpo que um filtro leu ou trocou, ou nulo quando nenhum mexeu nele. */
    static byte[] trocado(HttpServletRequest pedido) {
        return (byte[]) pedido.getAttribute(TROCADO);
    }

    static ServletInputStream entrada(byte[] corpo) {
        ByteArrayInputStream bytes = new ByteArrayInputStream(corpo);
        return new ServletInputStream() {
            @Override
            public int read() {
                return bytes.read();
            }

            @Override
            public int read(byte[] destino, int inicio, int quantos) {
                return bytes.read(destino, inicio, quantos);
            }

            @Override
            public boolean isFinished() {
                return bytes.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener ouvinte) {
                throw new IllegalStateException("O corpo ja foi lido por um filtro");
            }
        };
    }
}
