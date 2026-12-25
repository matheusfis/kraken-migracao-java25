package agenda;

import java.util.Locale;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AgendaDeSalas {
    public static void main(String[] args) {
        // O jvm.options do servidor fixava o fuso e o idioma. Data e moeda da resposta dependem deles.
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
        Locale.setDefault(Locale.of("pt", "BR"));
        SpringApplication.run(AgendaDeSalas.class, args);
    }
}
