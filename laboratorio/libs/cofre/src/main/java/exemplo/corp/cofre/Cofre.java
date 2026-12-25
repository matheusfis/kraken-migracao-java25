package exemplo.corp.cofre;

import javax.annotation.PostConstruct;
import javax.ejb.Singleton;

/** Le segredos do ambiente. */
@Singleton
public class Cofre {

    private String prefixo;

    @PostConstruct
    void iniciar() {
        prefixo = "COFRE_";
    }

    public String ler(String nome) {
        return System.getenv(prefixo + nome);
    }
}
