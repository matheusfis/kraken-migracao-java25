package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.UriUtils;

/**
 * Entrega os arquivos publicos que o WAR antigo tinha em src/main/webapp, com o tipo, os metodos e o redirecionamento
 * do Liberty. Copie esses arquivos para src/main/resources/webapp, menos WEB-INF e META-INF, que ele nunca entregava.
 * Sem essa pasta, nada muda.
 */
final class ArquivosComoAntes implements HandlerMapping, Ordered {

    private static final String PASTA = "classpath:/webapp/";

    /** Os tipos do Liberty 17, que diferenciava maiuscula de minuscula. Extensao fora daqui saia como text/plain. */
    private static final String TIPOS = """
            text/html=htm html
            text/x-ssi-html=htmls shtml
            application/xhtml+xml=xhtml
            text/css=css s
            application/x-javascript=js
            text/xml=xml dtd
            application/xml=xsl
            application/vnd.mozilla.xul+xml=xul
            image/gif=gif
            image/jpeg=jpg jpeg jpe JPG JPEG JPE
            image/png=png
            image/svg+xml=svg
            image/bmp=bmp
            image/tiff=tif tiff
            application/pdf=pdf
            application/postscript=ps PS eps ai
            application/x-rtf=rtf
            text/richtext=rtx
            text/tab-separated-values=tsv
            multipart/x-zip=zip
            multipart/x-gzip=gz
            multipart/x-tar=tar
            application/octet-stream=bin class
            application/x-x509-ca-cert=der
            application/x-sh=sh
            audio/basic=au snd
            audio/x-wav=wav
            audio/x-aiff=aif aifc aiff
            video/mpeg=mpg mpeg mpe MPG MPEG MPE
            video/quicktime=mov qt
            video/x-msvideo=avi
            """;

    private final Map<String, Resource> arquivos = new HashMap<>();
    private final Set<String> pastas = new HashSet<>();
    private final Map<String, String> tipos = new HashMap<>();
    private final String paginaInicial;

    /**
     * @param paginaInicial o welcome-file do web.xml
     * @param doServico os mime-mapping do web.xml, no formato extensao=tipo
     */
    ArquivosComoAntes(String paginaInicial, List<String> doServico) throws IOException {
        this.paginaInicial = paginaInicial;
        TIPOS.lines().map(linha -> linha.split("=")).forEach(tipo -> {
            for (String extensao : tipo[1].split(" ")) {
                tipos.put(extensao, tipo[0]);
            }
        });
        doServico.stream().map(String::strip).filter(StringUtils::hasText).map(par -> par.split("=", 2))
                .forEach(par -> tipos.put(par[0], par[1]));
        PathMatchingResourcePatternResolver busca = new PathMatchingResourcePatternResolver();
        Resource raiz = busca.getResource(PASTA);
        if (raiz.exists()) {
            guardar(raiz.getURL().toString(), busca.getResources(PASTA + "**"));
        }
    }

    /** Pagina JSP fica de fora: ela nao roda aqui, e entregar o arquivo mostraria o codigo dela. */
    private void guardar(String raiz, Resource[] achados) throws IOException {
        for (Resource achado : achados) {
            String caminho = achado.getURL().toString().substring(raiz.length() - 1);
            String reservado = caminho.toUpperCase().replaceFirst("^/(WEB|META)-INF/.*|.*\\.JSP[XF]?$", "");
            if (achado.isReadable() && !reservado.isEmpty()) {
                String nome = UriUtils.decode(caminho, StandardCharsets.UTF_8);
                arquivos.put(nome, achado);
                for (int barra = nome.lastIndexOf('/'); barra > 0; barra = nome.lastIndexOf('/', barra - 1)) {
                    pastas.add(nome.substring(0, barra));
                }
            }
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    /** Dentro da aplicacao JAX-RS, quem respondia era so ela. */
    @Override
    public HandlerExecutionChain getHandler(HttpServletRequest pedido) {
        if (arquivos.isEmpty() || RotasComoAntes.dentroDoContrato(pedido)) {
            return null;
        }
        String cru = pedido.getRequestURI().substring(pedido.getContextPath().length());
        String caminho = UriUtils.decode(cru.replaceAll(";[^/]*", ""), StandardCharsets.UTF_8).replaceAll("//+", "/");
        if (pastas.contains(caminho)) {
            return new HandlerExecutionChain((HttpRequestHandler) ArquivosComoAntes::mandarParaAPasta);
        }
        String nome = caminho.endsWith("/") ? caminho + paginaInicial : caminho;
        HttpRequestHandler entrega = (deQuem, resposta) -> entregar(nome, deQuem, resposta);
        return arquivos.containsKey(nome) ? new HandlerExecutionChain(entrega) : null;
    }

    private static void mandarParaAPasta(HttpServletRequest pedido, HttpServletResponse resposta) throws IOException {
        String consulta = pedido.getQueryString() == null ? "" : "?" + pedido.getQueryString();
        resposta.sendRedirect(pedido.getRequestURL() + "/" + consulta);
    }

    /** Qualquer metodo recebia o arquivo, sempre inteiro. O 304 so vinha para a mesma data que ele tinha mandado. */
    private void entregar(String nome, HttpServletRequest pedido, HttpServletResponse resposta) throws IOException {
        Resource arquivo = arquivos.get(nome);
        resposta.setContentType(tipos.getOrDefault(StringUtils.getFilenameExtension(nome), "text/plain"));
        resposta.setDateHeader(HttpHeaders.LAST_MODIFIED, arquivo.lastModified());
        String data = resposta.getHeader(HttpHeaders.LAST_MODIFIED);
        if (data != null && data.equals(pedido.getHeader(HttpHeaders.IF_MODIFIED_SINCE))) {
            resposta.setStatus(304);
            resposta.flushBuffer();
            return;
        }
        resposta.setContentLengthLong(arquivo.contentLength());
        try (InputStream entrada = arquivo.getInputStream(); OutputStream saida = resposta.getOutputStream()) {
            entrada.transferTo(saida);
        }
    }
}
