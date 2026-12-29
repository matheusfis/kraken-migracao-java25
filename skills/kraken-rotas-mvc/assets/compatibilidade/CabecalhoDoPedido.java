package exemplo.compatibilidade;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * O que {@code getHeaderString} devolvia no filtro, na rota e no tratador. O {@code getHeader} do servlet traz so a
 * primeira linha do cabecalho, e o consumidor ou o gateway pode mandar o mesmo cabecalho em duas.
 */
public final class CabecalhoDoPedido {

    private CabecalhoDoPedido() {
    }

    /** As linhas juntas por virgula, sem espaco, ou nulo se o cabecalho nao veio. A linha vazia so entra na conta das virgulas. */
    public static String texto(HttpServletRequest pedido, String nome) {
        List<String> linhas = Collections.list(pedido.getHeaders(nome));
        if (linhas.isEmpty()) {
            return null;
        }
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < linhas.size(); i++) {
            if (!linhas.get(i).isEmpty()) {
                texto.append(linhas.get(i)).append(i + 1 < linhas.size() ? "," : "");
            }
        }
        return texto.toString();
    }

    /**
     * O que {@code HttpHeaders.getAcceptableLanguages()} devolvia: o idioma preferido primeiro e, sem o cabecalho, so o "*".
     * As classes do Spring e do Java recusam valor que o motor antigo aceitava, como {@code pt_BR}, e a chamada vira erro 500.
     */
    public static List<Locale> idiomas(HttpServletRequest pedido) {
        List<Locale> idiomas = new ArrayList<>();
        Map<Locale, Float> peso = new HashMap<>();
        for (String linha : Collections.list(pedido.getHeaders("Accept-Language"))) {
            for (String parte : linha.split(",")) {
                Locale idioma = idioma(parte.split(";")[0].trim());
                idiomas.add(idioma);
                peso.put(idioma, peso(parte));
            }
        }
        idiomas.sort(Comparator.comparing(peso::get, Comparator.reverseOrder()));
        return idiomas.isEmpty() ? List.of(Locale.of("*")) : idiomas;
    }

    /**
     * O que {@code HttpServletRequest.getLocale()} devolvia: sem idioma no pedido, ou com valor que nao e idioma, como {@code pt_BR},
     * vale o do servidor. O Tomcat devolve um idioma vazio, e a mensagem sai de outro arquivo.
     */
    public static Locale idiomaDoServlet(HttpServletRequest pedido) {
        String linha = pedido.getHeader("Accept-Language");
        Locale melhor = Locale.getDefault();
        float maior = 0;
        for (String parte : linha == null ? new String[0] : linha.split(",")) {
            String nome = parte.split(";", 2)[0].stripLeading();
            float peso = peso(parte);
            if (peso > maior && !nome.isEmpty() && !nome.equals("*")) {
                String[] n = nome.split("-", 3);
                melhor = !nome.matches("[A-Za-z0-9-]+") ? Locale.getDefault() : Locale.of(n[0], n.length > 1 ? n[1] : "", n.length > 2 ? n[2] : "");
                maior = peso;
            }
        }
        return melhor;
    }

    /** O que {@code HttpHeaders.getAcceptableMediaTypes()} devolvia: o formato preferido primeiro e, sem o Accept, so o tipo com curinga. */
    public static List<Tipo> formatos(HttpServletRequest pedido) {
        List<String> linhas = Collections.list(pedido.getHeaders("Accept"));
        return linhas.isEmpty() ? List.of(Tipo.QUALQUER) : Tipo.lista(linhas);
    }

    /** O peso que vem depois do primeiro ponto e virgula. O que nao e numero vale 1. */
    private static float peso(String parte) {
        String[] pedacos = parte.split(";");
        String[] q = pedacos.length > 1 ? pedacos[1].split("=") : new String[0];
        try {
            return q.length > 1 ? Float.parseFloat(q[1].trim()) : 1;
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static Locale idioma(String valor) {
        int traco = valor.indexOf('-');
        if (traco == 0 || traco == valor.length() - 1) {
            throw new IllegalArgumentException("Illegal locale value : " + valor);
        }
        return traco < 0 ? Locale.of(valor) : Locale.of(valor.substring(0, traco), valor.substring(traco + 1));
    }
}
