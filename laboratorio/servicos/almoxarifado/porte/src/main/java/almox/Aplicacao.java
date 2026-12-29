package almox;

import almox.ejb.FronteiraDoEjb;
import java.util.Locale;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(FronteiraDoEjb.class)
public class Aplicacao {
    public static void main(String[] args) {
        // O jvm.options do servidor fixava o fuso e o idioma.
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
        Locale.setDefault(Locale.of("pt", "BR"));
        SpringApplication.run(Aplicacao.class, args);
    }
}
