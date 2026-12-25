import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/**
 * Repositorio Maven de mentira, so para leitura e com senha, no lugar do Artifactory.
 * Uso: java Repositorio.java PORTA PASTA USUARIO SENHA. Com a senha errada responde 401.
 */
public class Repositorio {
    public static void main(String[] a) throws Exception {
        Path raiz = Path.of(a[1]).toAbsolutePath().normalize();
        String certo = "Basic " + Base64.getEncoder().encodeToString((a[2] + ":" + a[3]).getBytes(StandardCharsets.UTF_8));
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[0])), 0);
        s.createContext("/", t -> {
            try (t) {
                Path p = raiz.resolve(t.getRequestURI().getPath().substring(1)).normalize();
                if (!certo.equals(t.getRequestHeaders().getFirst("Authorization"))) {
                    t.getResponseHeaders().add("WWW-Authenticate", "Basic realm=\"teste\"");
                    t.sendResponseHeaders(401, -1);
                } else if (!p.startsWith(raiz) || !Files.isRegularFile(p)) {
                    t.sendResponseHeaders(404, -1);
                } else {
                    byte[] b = Files.readAllBytes(p);
                    t.sendResponseHeaders(200, t.getRequestMethod().equals("HEAD") ? -1 : b.length);
                    if (!t.getRequestMethod().equals("HEAD")) {
                        t.getResponseBody().write(b);
                    }
                }
            }
        });
        s.start();
        System.out.println("no ar em http://127.0.0.1:" + a[0]);
    }
}
