package exemplo.corp.rastreio;

import exemplo.corp.mascara.Mascara;
import java.util.UUID;
import org.slf4j.MDC;

/** O codigo de rastreio da chamada em andamento. */
public final class Rastreio {

    static final String CHAVE = "rastreio";

    private Rastreio() {
    }

    /** O codigo atual, ou null fora de uma chamada. */
    public static String atual() {
        return MDC.get(CHAVE);
    }

    static String abrir(String recebido) {
        String codigo = recebido == null || recebido.trim().isEmpty() ? UUID.randomUUID().toString() : recebido.trim();
        MDC.put(CHAVE, codigo);
        return codigo;
    }

    static void fechar() {
        MDC.remove(CHAVE);
    }

    /** O codigo pronto para o log, sem o meio. */
    public static String paraLog() {
        return Mascara.meio(atual());
    }
}
