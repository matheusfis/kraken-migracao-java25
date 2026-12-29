package exemplo.compatibilidade;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.io.Writer;
import java.nio.charset.Charset;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntPredicate;
import org.springframework.http.HttpHeaders;
import org.springframework.web.util.HtmlUtils;

/** A resposta como o Liberty montava quando um filtro, um servlet ou uma rota escrevia direto nela. */
final class RespostaDoServidor extends HttpServletResponseWrapper {

    private static final String CHARSET = "charset=";
    private static final Set<String> DO_COOKIE_ANTIGO = Set.of("Domain", "Path", "Max-Age", "Secure", "HttpOnly");
    private static final DateTimeFormatter VENCE =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);

    private final PedidoDoServidor pedido;
    private final IntPredicate temPagina;
    private String tipo;
    private String charset;
    private boolean charsetDeclarado;
    private PrintWriter escritor;

    /** @param temPagina diz se o servico declarou uma pagina de erro para o status */
    RespostaDoServidor(HttpServletResponse resposta, PedidoDoServidor pedido, IntPredicate temPagina) {
        super(resposta);
        this.pedido = pedido;
        this.temPagina = temPagina;
    }

    @Override
    public void sendError(int status) throws IOException {
        if (escreveNoCorpo(status)) {
            escreverErro(status, "SRVE0295E: Error reported: " + status);
        } else {
            super.sendError(status);
        }
    }

    /** A mensagem ia no corpo, em HTML. O Tomcat manda para a {@link PaginaDeErro}, que e vazia. */
    @Override
    public void sendError(int status, String mensagem) throws IOException {
        if (escreveNoCorpo(status)) {
            escreverErro(status, mensagem == null ? "" : mensagem);
        } else {
            super.sendError(status, mensagem);
        }
    }

    /** So o erro que o servico pediu. O do Spring, o do Tomcat e o desta camada continuam com o corpo vazio. */
    private boolean escreveNoCorpo(int status) {
        return !isCommitted() && !temPagina.test(status) && chamadaDoServico("sendError");
    }

    /** Quem chamou o metodo desta classe, por fora de outras respostas embrulhadas que so passam a chamada adiante. */
    private static boolean chamadaDoServico(String metodo) {
        String quem = StackWalker.getInstance().walk(pilha -> pilha
                .filter(quadro -> !quadro.getClassName().equals(RespostaDoServidor.class.getName())
                        && !quadro.getMethodName().equals(metodo))
                .findFirst().orElseThrow().getClassName());
        return !quem.startsWith("org.springframework.") && !quem.startsWith("org.apache.")
                && !quem.startsWith(RespostaDoServidor.class.getPackageName() + ".");
    }

    private void escreverErro(int status, String mensagem) throws IOException {
        resetBuffer();
        setStatus(status);
        super.setContentType("text/html;charset=ISO-8859-1");
        String texto = "Error " + status + ": " + HtmlUtils.htmlEscape(mensagem, "UTF-8") + "\n";
        ServletOutputStream saida = super.getOutputStream();
        saida.write(texto.getBytes(Charset.forName(getCharacterEncoding())));
        saida.close();
    }

    @Override
    public void sendRedirect(String destino) throws IOException {
        super.sendRedirect(pedido.inteiro(destino));
    }

    /** O Tomcat recusa com erro 500 um valor com espaco, virgula ou JSON e um dominio que comeca com ponto. */
    @Override
    public void addCookie(Cookie cookie) {
        String valor = cookie.getValue() == null || cookie.getValue().isEmpty() ? "\"\"" : cookie.getValue();
        if (!DO_COOKIE_ANTIGO.containsAll(cookie.getAttributes().keySet()) || valor.matches("(?s).*[\r\n].*")) {
            super.addCookie(cookie);
            return;
        }
        StringBuilder texto = new StringBuilder(cookie.getName()).append('=').append(valor);
        if (cookie.getMaxAge() >= 0) {
            texto.append("; Expires=").append(cookie.getMaxAge() == 0 ? CabecalhosDoServidor.VENCIDO
                    : VENCE.format(ZonedDateTime.now(ZoneOffset.UTC).plusSeconds(cookie.getMaxAge())));
        }
        juntar(texto, "; Path=", cookie.getPath());
        juntar(texto, "; Domain=", cookie.getDomain());
        texto.append(cookie.getSecure() ? "; Secure" : "").append(cookie.isHttpOnly() ? "; HttpOnly" : "");
        addHeader(HttpHeaders.SET_COOKIE, texto.toString());
    }

    private static void juntar(StringBuilder texto, String nome, String valor) {
        if (valor != null && !valor.isEmpty()) {
            texto.append(nome).append(valor);
        }
    }

    /** O charset so entrava sozinho no cabecalho dos tipos de texto. O Tomcat poe em todos, ate em JSON. */
    @Override
    public void setContentType(String novo) {
        if (novo == null || isCommitted()) {
            return;
        }
        boolean temCharset = novo.toLowerCase(Locale.ROOT).contains(CHARSET);
        if (temCharset && escritor == null) {
            charset = semAspas(novo.substring(novo.toLowerCase(Locale.ROOT).indexOf(CHARSET) + CHARSET.length()));
            charsetDeclarado = true;
        }
        mandarTipo(escritor != null || charsetDeclarado && (temCharset || novo.startsWith("text"))
                ? comCharset(novo) : novo);
    }

    @Override
    public void setCharacterEncoding(String novo) {
        if (novo == null || escritor != null || isCommitted()) {
            return;
        }
        charset = semAspas(novo);
        charsetDeclarado = true;
        if (tipo != null) {
            mandarTipo(comCharset(tipo));
        }
    }

    @Override
    public void setCharacterEncoding(Charset novo) {
        setCharacterEncoding(novo == null ? null : novo.name());
    }

    private static String semAspas(String texto) {
        return texto.replaceAll("^[\"']|[\"']$", "");
    }

    private String comCharset(String novo) {
        int onde = novo.toLowerCase(Locale.ROOT).indexOf(CHARSET);
        return (onde == -1 ? novo + ";" : novo.substring(0, onde)) + CHARSET + charset;
    }

    /** O Tomcat guarda o charset a parte, e so um nulo tira o que ficou de uma chamada anterior. */
    private void mandarTipo(String novo) {
        tipo = novo;
        super.setCharacterEncoding((String) null);
        super.setContentType(novo);
    }

    /** O Spring apaga, com nulo, o tipo e o Content-Disposition que ja estavam na resposta quando a rota joga erro. */
    @Override
    public void setHeader(String nome, String valor) {
        if (valor == null && RotasComoAntes.dentroDoContrato(pedido) && !chamadaDoServico("setHeader")) {
            return;
        }
        if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(nome) && valor != null) {
            tipoNoCabecalho(valor);
        } else {
            super.setHeader(nome, valor);
        }
    }

    @Override
    public void addHeader(String nome, String valor) {
        if (HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(nome) && valor != null) {
            tipoNoCabecalho(valor);
        } else {
            super.addHeader(nome, valor);
        }
    }

    /** Pelo cabecalho, o tipo ia como estava escrito, mesmo com um charset ja declarado. */
    private void tipoNoCabecalho(String novo) {
        int onde = novo.toLowerCase(Locale.ROOT).indexOf(CHARSET);
        if (onde != -1 && escritor == null) {
            charset = semAspas(novo.substring(onde + CHARSET.length()));
        }
        if (!isCommitted()) {
            mandarTipo(novo);
        }
    }

    @Override
    public String getContentType() {
        return tipo == null ? super.getContentType() : tipo;
    }

    @Override
    public String getCharacterEncoding() {
        return charset == null ? super.getCharacterEncoding() : charset;
    }

    /** Escreve pela saida de bytes, porque o getWriter do Tomcat muda o Content-Type. */
    @Override
    public PrintWriter getWriter() throws IOException {
        if (escritor == null) {
            charset = getCharacterEncoding();
            String atual = getContentType();
            if (atual != null && atual.startsWith("text") && !atual.contains(CHARSET)) {
                mandarTipo(comCharset(atual));
            }
            escritor = new PrintWriter(new Escritor(super.getOutputStream(), charset));
        }
        return escritor;
    }

    /**
     * Depois que a rota escreveu, o erro com tratador nao trocava mais a resposta. O Spring limpa o corpo antes
     * dele.
     */
    @Override
    public void resetBuffer() {
        RespostaNaRota rota = RespostaNaRota.de(pedido);
        if (rota == null || !rota.respondeu() || chamadaDoServico("resetBuffer")) {
            super.resetBuffer();
        }
    }

    @Override
    public void reset() {
        super.reset();
        tipo = null;
        charset = null;
        charsetDeclarado = false;
        escritor = null;
    }

    /** Passa cada texto adiante na hora, sem guardar: assim o resetBuffer do servidor continua desfazendo tudo. */
    private static final class Escritor extends Writer {

        private final ServletOutputStream saida;
        private final OutputStreamWriter codificador;

        Escritor(ServletOutputStream saida, String charset) throws UnsupportedEncodingException {
            this.saida = saida;
            this.codificador = new OutputStreamWriter(new OutputStream() {
                @Override
                public void write(int valor) throws IOException {
                    saida.write(valor);
                }

                @Override
                public void write(byte[] bytes, int inicio, int quantos) throws IOException {
                    saida.write(bytes, inicio, quantos);
                }
            }, charset);
        }

        @Override
        public void write(char[] letras, int inicio, int quantas) throws IOException {
            codificador.write(letras, inicio, quantas);
            codificador.flush();
        }

        @Override
        public void flush() throws IOException {
            saida.flush();
        }

        @Override
        public void close() throws IOException {
            saida.close();
        }
    }
}
