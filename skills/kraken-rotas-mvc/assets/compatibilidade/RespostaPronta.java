package exemplo.compatibilidade;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Erro que ja sabe a resposta, no lugar do WebApplicationException e das excecoes que herdam dele.
 *
 * <p>Um tratador do servico para {@code Exception} recebe este erro, como o antigo ExceptionMapper recebia. Sem
 * tratador, sai a resposta que ele carrega. Resposta com corpo, sem {@link #daClasse} e sem causa, nunca passa pelo
 * tratador: o servidor antigo tambem fazia assim.
 */
public class RespostaPronta extends RuntimeException {

    private static final String PURA = "WebApplicationException";

    private final transient ResponseEntity<?> resposta;
    private final boolean direta;
    private String classe = PURA;

    /** O mesmo que {@code new WebApplicationException(status)}. */
    public RespostaPronta(int status) {
        this(status, null);
    }

    /** O mesmo que {@code new WebApplicationException(mensagem, status)}. A mensagem nao vai para o corpo. */
    public RespostaPronta(int status, String mensagem) {
        this(ResponseEntity.status(status).build(), mensagem, null, false);
    }

    /** O mesmo que {@code new WebApplicationException(resposta)}. */
    public RespostaPronta(ResponseEntity<?> resposta) {
        this(resposta, null, null, false);
    }

    /** O mesmo que {@code new WebApplicationException(causa, resposta)}. */
    public RespostaPronta(ResponseEntity<?> resposta, Throwable causa) {
        this(resposta, null, causa, false);
    }

    private RespostaPronta(ResponseEntity<?> resposta, String mensagem, Throwable causa, boolean direta) {
        super(mensagem == null ? mensagemPadrao(resposta.getStatusCode().value()) : mensagem, causa);
        this.resposta = resposta;
        this.direta = direta;
    }

    /** O mesmo que {@code abortWith(resposta)} em um filtro de pedido: nenhum tratador de erro ve esta resposta. */
    public static RespostaPronta barrar(ResponseEntity<?> resposta) {
        return new RespostaPronta(resposta, null, null, true);
    }

    static RespostaPronta recusa(int status, String classe, String permitidos, Throwable causa) {
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(status);
        if (permitidos != null) {
            resposta.header(HttpHeaders.ALLOW, permitidos);
        }
        return new RespostaPronta(resposta.build(), causa).daClasse(classe);
    }

    /** O nome da excecao antiga, como "NotFoundException", para o tratador que escrevia esse nome na resposta. */
    public RespostaPronta daClasse(String nome) {
        this.classe = nome;
        return this;
    }

    public ResponseEntity<?> resposta() {
        return resposta;
    }

    public String classe() {
        return classe;
    }

    /** Um WebApplicationException puro, com corpo e sem causa, saia direto, sem passar por nenhum ExceptionMapper. */
    boolean semTratador() {
        boolean pura = classe.equals(PURA) && getCause() == null;
        return direta || pura && resposta.hasBody();
    }

    /** O JAX-RS 2.0 nao conhecia o 418 em diante nem o 506 em diante, e a mensagem terminava no numero. */
    private static String mensagemPadrao(int status) {
        HttpStatus conhecido = status <= 417 || status >= 500 && status <= 505 ? HttpStatus.resolve(status) : null;
        return "HTTP " + status + " " + (conhecido == null ? "" : conhecido.getReasonPhrase());
    }
}
