package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;

/**
 * O que o {@code Request.evaluatePreconditions} decidia, com as regras do Apache CXF 3.1.11. Cada linha do
 * cabecalho vale como uma etiqueta so, mesmo com virgula dentro, e etiqueta sem aspas tambem vale. O Spring separa
 * a lista e da erro 500 sem as aspas.
 */
public final class CondicaoDoPedido {

    private record Etiqueta(String valor, boolean fraca) {

        static Etiqueta de(String texto) {
            int fraca = texto.indexOf("W/");
            String valor = fraca < 0 ? texto : texto.substring(fraca + 2);
            boolean abre = valor.startsWith("\"");
            boolean fecha = valor.endsWith("\"");
            if (valor.isEmpty() || !abre && !fecha) {
                return new Etiqueta(valor, fraca >= 0);
            }
            if (valor.length() < 2 || !abre || !fecha) {
                return null;
            }
            return new Etiqueta(valor.substring(1, valor.length() - 1), fraca >= 0);
        }

        boolean forteEIgual(Etiqueta outra) {
            return !fraca && equals(outra);
        }
    }

    private CondicaoDoPedido() {
    }

    /** @param etiqueta como vai no cabecalho ETag, com as aspas */
    public static BodyBuilder conferir(HttpServletRequest pedido, String etiqueta) {
        return conferir(pedido, etiqueta, null);
    }

    /**
     * @param etiqueta como vai no cabecalho ETag, com as aspas, ou nulo se o servico antigo so olhava a data
     * @param alterado a data que ia para o evaluatePreconditions, com os milissegundos que ela tiver, ou nulo
     * @return a resposta com que o servico antigo parava, 304 ou 412, ou nulo quando o pedido segue
     */
    public static BodyBuilder conferir(HttpServletRequest pedido, String etiqueta, Date alterado) {
        Etiqueta atual = etiqueta == null ? null : Etiqueta.de(etiqueta);
        List<String> exigidas = linhas(pedido, HttpHeaders.IF_MATCH, atual);
        if (!exigidas.isEmpty() && !algumaServe(exigidas, atual, true)) {
            return ResponseEntity.status(412).header(HttpHeaders.ETAG, etiqueta);
        }
        String semMudarDesde = CabecalhoDoPedido.primeira(pedido, HttpHeaders.IF_UNMODIFIED_SINCE);
        if (exigidas.isEmpty() && alterado != null && semMudarDesde != null && !igualDesde(semMudarDesde, alterado)) {
            return ResponseEntity.status(412);
        }
        boolean consulta = "GET".equals(pedido.getMethod()) || "HEAD".equals(pedido.getMethod());
        List<String> conhecidas = linhas(pedido, HttpHeaders.IF_NONE_MATCH, atual);
        if (!conhecidas.isEmpty()) {
            return algumaServe(conhecidas, atual, !consulta)
                    ? ResponseEntity.status(consulta ? 304 : 412).header(HttpHeaders.ETAG, etiqueta) : null;
        }
        String mudouDesde = CabecalhoDoPedido.primeira(pedido, HttpHeaders.IF_MODIFIED_SINCE);
        if (alterado == null || mudouDesde == null) {
            return null;
        }
        if (data(mudouDesde) == null) {
            return ResponseEntity.status(412);
        }
        return igualDesde(mudouDesde, alterado) ? ResponseEntity.status(304) : null;
    }

    private static List<String> linhas(HttpServletRequest pedido, String cabecalho, Etiqueta atual) {
        return atual == null ? List.of() : CabecalhoDoPedido.linhas(pedido, cabecalho);
    }

    /** A primeira etiqueta que nao da para ler encerra a procura. */
    private static boolean algumaServe(List<String> linhas, Etiqueta atual, boolean forte) {
        for (String linha : linhas) {
            Etiqueta pedida = Etiqueta.de(linha);
            if (linha.equals("*") || pedida != null && (forte ? pedida.forteEIgual(atual) : pedida.equals(atual))) {
                return true;
            }
            if (pedida == null) {
                return false;
            }
        }
        return false;
    }

    private static boolean igualDesde(String cabecalho, Date alterado) {
        Date data = data(cabecalho);
        return data != null && !data.before(alterado);
    }

    private static Date data(String texto) {
        SimpleDateFormat formato = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
        formato.setTimeZone(TimeZone.getTimeZone("GMT"));
        formato.setLenient(false);
        try {
            return formato.parse(texto);
        } catch (ParseException e) {
            return null;
        }
    }
}
