package exemplo.compatibilidade;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.PrintWriter;
import org.springframework.http.HttpHeaders;

/**
 * A HttpServletResponse que a rota recebe como parametro. O JAX-RS tambem entregava uma dele, para saber o que a rota
 * ja tinha feito: quando ela escrevia o corpo por conta propria, o que o metodo devolvia nao valia mais nada.
 */
final class RespostaNaRota extends HttpServletResponseWrapper {

    private static final String NO_PEDIDO = RespostaNaRota.class.getName();

    private Integer status;
    private String tipo;
    private boolean respondeu;
    private ServletOutputStream saida;

    private RespostaNaRota(HttpServletResponse resposta) {
        super(resposta);
    }

    /** A do pedido em curso, ou nulo quando nenhuma rota do contrato comecou. */
    static RespostaNaRota de(HttpServletRequest pedido) {
        return (RespostaNaRota) pedido.getAttribute(NO_PEDIDO);
    }

    /** Um pedido assincrono passa por aqui duas vezes e continua com a mesma. */
    static RespostaNaRota comecar(HttpServletRequest pedido, HttpServletResponse resposta) {
        RespostaNaRota atual = de(pedido);
        if (atual == null) {
            atual = new RespostaNaRota(resposta);
            pedido.setAttribute(NO_PEDIDO, atual);
        }
        return atual;
    }

    /** A resposta do servidor, para a camada escrever sem passar por esta conta. */
    HttpServletResponse original() {
        return (HttpServletResponse) getResponse();
    }

    /** Se a rota escreveu o corpo ou redirecionou. O filtro de resposta antigo nao rodava nesses casos. */
    boolean respondeu() {
        return respondeu;
    }

    /** O status que a rota pediu ou, sem ele, o que o JAX-RS usava: 204 sem corpo e 200 com corpo. */
    int status(boolean comCorpo) {
        return status != null ? status : comCorpo ? 200 : 204;
    }

    /** O tipo que a rota pos na resposta, ou nulo. Ele valia mais do que o declarado no metodo. */
    String tipo() {
        return tipo;
    }

    /**
     * O status era sempre 200, mesmo que a rota tivesse pedido outro. O charset posto a parte so ia nos tipos
     * text/.
     */
    void terminar(String tipoDaRota, boolean soCabecalhos) throws IOException {
        if (saida == null) {
            return;
        }
        super.setStatus(200);
        if (tipo == null || !tipo.startsWith("text")) {
            super.setHeader(HttpHeaders.CONTENT_TYPE, tipo == null ? tipoDaRota : tipo);
        }
        if (soCabecalhos) {
            super.flushBuffer();
        } else {
            saida.close();
        }
    }

    @Override
    public void setStatus(int novo) {
        status = novo;
        super.setStatus(novo);
    }

    @Override
    public void setContentType(String novo) {
        if (novo != null) {
            tipo = novo;
            super.setContentType(novo);
        }
    }

    /** Com setHeader, o tipo nao contava, e a resposta saia com o declarado no metodo. */
    @Override
    public void addHeader(String nome, String valor) {
        tipo = HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(nome) ? valor : tipo;
        super.addHeader(nome, valor);
    }

    @Override
    public void sendRedirect(String destino) throws IOException {
        respondeu = true;
        super.sendRedirect(destino);
    }

    @Override
    public PrintWriter getWriter() throws IOException {
        respondeu = true;
        return super.getWriter();
    }

    @Override
    public ServletOutputStream getOutputStream() {
        return new Saida();
    }

    private ServletOutputStream saida() throws IOException {
        if (saida == null) {
            respondeu = true;
            saida = super.getOutputStream();
        }
        return saida;
    }

    /** Pega a saida do servidor so no primeiro byte. O flush e o close da rota ficam para o fim do metodo. */
    private final class Saida extends ServletOutputStream {

        @Override
        public void write(int valor) throws IOException {
            saida().write(valor);
        }

        @Override
        public void write(byte[] bytes, int inicio, int quantos) throws IOException {
            saida().write(bytes, inicio, quantos);
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setWriteListener(WriteListener ouvinte) {
            throw new IllegalStateException("A rota do contrato antigo escreve sem ouvinte");
        }
    }
}
