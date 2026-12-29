import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Serviço de cidades de mentira: GET /cidades/CEP e POST /avisos. Mostra na saída o que recebeu. */
public class Cidades {
    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(Integer.parseInt(a[0])), 0);
        s.createContext("/", t -> {
            String corpo = new String(t.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), p = t.getRequestURI().toString();
            System.out.println(t.getRequestMethod() + " " + p + " " + new java.util.TreeMap<>(t.getRequestHeaders()) + " " + corpo);
            int st = 200; String r = "{\"cep\":\"" + p.replaceAll(".*/", "") + "\",\"cidade\":\"São João\",\"uf\":\"SP\",\"zona\":2,\"extra\":true}";
            if (p.startsWith("/cidades/00")) { st = 404; r = "{\"erro\":\"cep\"}"; }
            if (p.startsWith("/cidades/99")) { st = 503; r = "fora"; }
            if (p.startsWith("/avisos")) { st = 202; r = ""; }
            byte[] b = r.getBytes(StandardCharsets.UTF_8);
            t.getResponseHeaders().set("Content-Type", "application/json");
            t.sendResponseHeaders(st, b.length == 0 ? -1 : b.length);
            if (b.length > 0) t.getResponseBody().write(b);
            t.close();
        });
        s.start();
    }
}
