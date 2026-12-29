package exemplo.compatibilidade;

import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.MappingMatch;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;

/** O pedido como o Liberty mostrava para filtros e servlets. O caminho das rotas nao muda: ele sai do texto cru. */
final class PedidoDoServidor extends HttpServletRequestWrapper {

    private static final String FORMULARIO = "application/x-www-form-urlencoded";

    private Map<String, String[]> parametros;
    private boolean corpoAberto;
    private boolean corpoNosParametros;

    PedidoDoServidor(HttpServletRequest pedido) {
        super(pedido);
    }

    /**
     * A aplicacao JAX-RS, como "/api". O Spring atende tudo por um servlet so, em "/", e responde aqui com o caminho
     * inteiro.
     */
    @Override
    public String getServletPath() {
        if (!peloSpring()) {
            return comAcento(super.getServletPath());
        }
        String aplicacao = RotasComoAntes.aplicacaoDo(this);
        return aplicacao == null ? "" : aplicacao;
    }

    /** O caminho depois da aplicacao, sem limpar "//", ".." nem ";x=1". O Spring responde nulo. */
    @Override
    public String getPathInfo() {
        if (!peloSpring()) {
            return super.getPathInfo() == null ? null : doServlet();
        }
        String resto = getRequestURI().substring(getContextPath().length() + getServletPath().length());
        return resto.isEmpty() ? null : Textos.decodificar(resto, StandardCharsets.UTF_8, false);
    }

    private String doServlet() {
        String inteiro = Textos.decodificar(getRequestURI().substring(getContextPath().length()),
                StandardCharsets.UTF_8, false);
        String servlet = getServletPath();
        return inteiro.startsWith(servlet + "/") ? inteiro.substring(servlet.length()) : comAcento(super.getPathInfo());
    }

    /** O Tomcat le o endereco em ISO-8859-1, como pede a {@link TomcatComoAntes}. O acento volta a ser UTF-8 aqui. */
    private static String comAcento(String lido) {
        return new String(lido.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    }

    private boolean peloSpring() {
        return getHttpServletMapping().getMappingMatch() == MappingMatch.DEFAULT;
    }

    /** O Liberty acreditava no X-Forwarded-Proto e nos cabecalhos $WS, que o servidor web da IBM manda. */
    @Override
    public String getScheme() {
        String padrao = "true".equals(getHeader("$WSIS")) ? "https" : ou("X-Forwarded-Proto", super.getScheme());
        return ou("$WSSC", padrao);
    }

    @Override
    public boolean isSecure() {
        return super.isSecure() || "true".equals(getHeader("$WSIS"))
                || "https".equalsIgnoreCase(getHeader("X-Forwarded-Proto"));
    }

    @Override
    public String getServerName() {
        return ou("$WSSN", super.getServerName());
    }

    @Override
    public int getServerPort() {
        return Integer.parseInt(ou("$WSSP", String.valueOf(super.getServerPort())));
    }

    @Override
    public String getRemoteAddr() {
        return ou("$WSRA", super.getRemoteAddr());
    }

    @Override
    public String getRemoteHost() {
        return ou("$WSRH", super.getRemoteHost());
    }

    private String ou(String cabecalho, String padrao) {
        String valor = getHeader(cabecalho);
        return valor == null ? padrao : valor;
    }

    @Override
    public StringBuffer getRequestURL() {
        return new StringBuffer(servidor()).append(getRequestURI());
    }

    private String servidor() {
        String esquema = getScheme();
        int porta = getServerPort();
        boolean aparece = esquema.equals("http") && porta != 80 || esquema.equals("https") && porta != 443;
        return esquema + "://" + getServerName() + (aparece ? ":" + porta : "");
    }

    /** O destino de um sendRedirect. O Liberty mandava sempre o endereco inteiro, contado a partir do pedido. */
    String inteiro(String destino) {
        String limpo = destino.trim();
        if (limpo.split("\\?", 2)[0].contains("://")) {
            return limpo;
        }
        if (limpo.startsWith("//")) {
            return getScheme() + ":" + limpo;
        }
        String pasta = getRequestURI().substring(0, getRequestURI().lastIndexOf('/') + 1);
        String caminho = limpo.startsWith("/") ? limpo : pasta + (limpo.startsWith("./") ? limpo.substring(2) : limpo);
        int consulta = caminho.indexOf('?');
        String depois = consulta == -1 ? "" : caminho.substring(consulta);
        caminho = consulta == -1 ? caminho : caminho.substring(0, consulta);
        for (int volta = caminho.indexOf("/../"); volta != -1; volta = caminho.indexOf("/../")) {
            if (volta == 0) {
                return destino;
            }
            caminho = caminho.substring(0, caminho.lastIndexOf('/', volta - 1)) + caminho.substring(volta + 3);
        }
        return servidor() + caminho + depois;
    }

    /** So o POST de formulario entra nos parametros, e so se ninguem abriu o corpo antes. */
    @Override
    public Map<String, String[]> getParameterMap() {
        if (parametros == null) {
            String tipo = getContentType() == null ? "" : getContentType();
            if (tipo.startsWith("multipart/") && !peloSpring()) {
                return super.getParameterMap();
            }
            corpoNosParametros = getMethod().equals("POST") && tipo.startsWith(FORMULARIO) && !corpoAberto;
            try {
                parametros = ParametrosDoServidor.ler(this, corpoNosParametros);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return parametros;
    }

    @Override
    public String getParameter(String nome) {
        String[] valores = getParameterValues(nome);
        return valores == null ? null : valores[0];
    }

    @Override
    public String[] getParameterValues(String nome) {
        return getParameterMap().get(nome);
    }

    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.enumeration(getParameterMap().keySet());
    }

    @Override
    public ServletInputStream getInputStream() throws IOException {
        corpoAberto = true;
        return super.getInputStream();
    }

    @Override
    public BufferedReader getReader() throws IOException {
        corpoAberto = true;
        return corpoNosParametros ? new BufferedReader(Reader.nullReader()) : super.getReader();
    }

    /** O Tomcat joga fora o cookie com espaco, virgula, barra invertida ou JSON, e deixa as aspas no valor. */
    @Override
    public Cookie[] getCookies() {
        List<Cookie> lidos = new ArrayList<>();
        for (String cabecalho : Collections.list(getHeaders("Cookie"))) {
            for (String pedaco : cabecalho.split("[;,]")) {
                int igual = pedaco.indexOf('=');
                String nome = (igual == -1 ? pedaco : pedaco.substring(0, igual)).trim();
                if (!nome.matches("\\$(?i:Version|Path|Domain|Port)")) {
                    ler(nome, igual == -1 ? "" : pedaco.substring(igual + 1).trim(), lidos);
                }
            }
        }
        return lidos.isEmpty() ? null : lidos.toArray(Cookie[]::new);
    }

    /** Nome fora da norma, como "a b" ou "a:b", o Liberty tambem pulava. */
    private static void ler(String nome, String valor, List<Cookie> lidos) {
        try {
            lidos.add(new Cookie(nome.startsWith("$") ? nome.substring(1) : nome, Textos.semAspas(valor)));
        } catch (IllegalArgumentException e) {
            return;
        }
    }
}
