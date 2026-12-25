package agenda.servico;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.annotation.Resource;
import javax.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Pergunta ao servico de feriados se a data e feriado. Se ele falhar, a reserva segue como dia comum. */
@ApplicationScoped
public class FeriadosCliente {
    private static final Logger LOG = LoggerFactory.getLogger(FeriadosCliente.class);

    @Resource(lookup = "feriados/url")
    private String url;

    public String nomeDoFeriado(Date data, String rastreio) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url + "/feriados/" + new SimpleDateFormat("yyyy-MM-dd").format(data)).openConnection();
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
