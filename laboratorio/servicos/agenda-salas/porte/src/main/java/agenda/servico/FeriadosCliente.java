package agenda.servico;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Pergunta ao servico de feriados se a data e feriado. Se ele falhar, a reserva segue como dia comum. */
@Component
public class FeriadosCliente {
    private static final Logger LOG = LoggerFactory.getLogger(FeriadosCliente.class);

    private final String url;

    public FeriadosCliente(@Value("${feriados.url}") String url) {
        this.url = url;
    }

    public String nomeDoFeriado(Date data, String rastreio) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) URI.create(url + "/feriados/" + new SimpleDateFormat("yyyy-MM-dd").format(data)).toURL().openConnection();
            c.setConnectTimeout(2000);
            c.setReadTimeout(5000);
            c.setRequestProperty("Accept", "text/plain");
            c.setRequestProperty("X-Rastreio", rastreio);
            if (c.getResponseCode() != 200) {
                return null;
            }
            BufferedReader leitor = new BufferedReader(new InputStreamReader(c.getInputStream(), "ISO-8859-1"));
            String nome = leitor.readLine();
            return nome == null || nome.trim().isEmpty() ? null : nome.trim();
        } catch (Exception e) {
            LOG.warn("Servico de feriados fora do ar: " + e.getMessage());
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }
}
