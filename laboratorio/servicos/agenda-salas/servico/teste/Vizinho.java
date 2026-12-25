import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.Map;

/** Servico de feriados de mentira, para testes na maquina. Uso: java teste/Vizinho.java 9100 */
public class Vizinho {
    static final Map<String, String> FERIADOS = Map.of("2031-04-21", "Tiradentes", "2031-09-07", "Independ\u00eancia do Brasil", "2030-12-25", "Natal");

    public static void main(String[] args) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0])), 0);
        s.createContext("/feriados/", x -> {
            String nome = FERIADOS.get(x.getRequestURI().getPath().replace("/feriados/", ""));
            byte[] corpo = (nome == null ? "" : nome + "\n").getBytes("ISO-8859-1");
            x.getResponseHeaders().set("Content-Type", "text/plain; charset=ISO-8859-1");
            x.sendResponseHeaders(nome == null ? 404 : 200, nome == null ? -1 : corpo.length);
            if (nome != null) {
                x.getResponseBody().write(corpo);
            }
            x.close();
        });
        s.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(16));
        s.start();
    }
}
