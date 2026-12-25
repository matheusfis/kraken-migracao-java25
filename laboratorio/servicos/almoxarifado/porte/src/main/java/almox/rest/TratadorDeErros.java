package almox.rest;

import almox.compatibilidade.ContratoLegado;
import almox.compatibilidade.ErrosComoAntes;
import almox.ejb.EjbException;
import almox.servico.ItemNaoEncontrado;
import almox.servico.RegraVioladaException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(annotations = ContratoLegado.class)
class TratadorDeErros {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler
    ResponseEntity<Erro> naoEncontrado(ItemNaoEncontrado e, HttpServletRequest pedido) {
        return responder(404, pedido, "item.naoEncontrado", e.getCodigo());
    }

    @ExceptionHandler
    ResponseEntity<Erro> falhaNoEjb(EjbException e, HttpServletRequest pedido) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa instanceof RegraVioladaException regra) {
                return responder(409, pedido, regra.getChave(), regra.getValores());
            }
        }
        LOG.error("falha no EJB", e);
        return responder(500, pedido, "interno");
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Map<String, String>>> validacao(ConstraintViolationException e) {
        Map<String, String> erros = new TreeMap<>();
        for (ConstraintViolation<?> v : e.getConstraintViolations()) {
            String caminho = ErrosComoAntes.caminho(v);
            erros.put(caminho.substring(caminho.lastIndexOf('.') + 1), v.getMessage());
        }
        return ResponseEntity.status(422).contentType(MediaType.APPLICATION_JSON).body(Map.of("erros", erros));
    }

    private static ResponseEntity<Erro> responder(int status, HttpServletRequest pedido, String chave, Object... valores) {
        List<Locale> idiomas = new ServletServerHttpRequest(pedido).getHeaders().getAcceptLanguageAsLocales();
        Locale idioma = idiomas.isEmpty() || "*".equals(idiomas.getFirst().getLanguage()) ? Locale.of("pt", "BR") : idiomas.getFirst();
        String mensagem = MessageFormat.format(ResourceBundle.getBundle("mensagens", idioma).getString(chave), valores);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new Erro(chave, mensagem));
    }
}
