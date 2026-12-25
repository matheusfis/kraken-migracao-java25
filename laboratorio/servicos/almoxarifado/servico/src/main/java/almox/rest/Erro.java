package almox.rest;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

public class Erro {
    private final String codigo;
    private final String mensagem;

    private Erro(String codigo, String mensagem) {
        this.codigo = codigo;
        this.mensagem = mensagem;
    }

    static Response resposta(int status, HttpHeaders cabecalhos, String chave, Object... valores) {
        List<Locale> idiomas = cabecalhos.getAcceptableLanguages();
        Locale idioma = idiomas.isEmpty() || "*".equals(idiomas.get(0).getLanguage()) ? new Locale("pt", "BR") : idiomas.get(0);
        String mensagem = MessageFormat.format(ResourceBundle.getBundle("mensagens", idioma).getString(chave), valores);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(new Erro(chave, mensagem)).build();
    }

    public String getCodigo() { return codigo; }
    public String getMensagem() { return mensagem; }
}
