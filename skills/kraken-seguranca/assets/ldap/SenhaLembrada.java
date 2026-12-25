package exemplo.seguranca;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;

/**
 * O authCache do Liberty: quem acertou a senha nao e conferido de novo no diretorio por um tempo. Sem isto, cada pedido
 * vira uma ida ao LDAP, e o LDAP fora do ar derruba na hora quem ja estava usando o servico.
 *
 * <p>Senha errada nao e lembrada. A senha tambem nao fica guardada: a chave e um resumo dela, feito com um segredo que
 * nasce e morre com o processo.
 */
final class SenhaLembrada implements AuthenticationManager {

    private static final int MAXIMO = 25_000;
    private static final String RESUMO = "HmacSHA256";

    private record Lembrada(Authentication quem, long ate) {
    }

    private final AuthenticationManager cadastro;
    private final long validade;
    private final SecretKeySpec segredo;
    private final Map<String, Lembrada> lembradas = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Lembrada> maisAntiga) {
            return size() > MAXIMO;
        }
    };

    SenhaLembrada(AuthenticationManager cadastro, Duration validade) {
        this.cadastro = cadastro;
        this.validade = validade.toNanos();
        byte[] sorteado = new byte[32];
        new SecureRandom().nextBytes(sorteado);
        this.segredo = new SecretKeySpec(sorteado, RESUMO);
    }

    @Override
    public Authentication authenticate(Authentication pedido) {
        String chave = resumo(pedido.getName() + '\0' + pedido.getCredentials());
        Lembrada lembrada = buscar(chave);
        if (lembrada != null) {
            return lembrada.quem();
        }
        Authentication quem = cadastro.authenticate(pedido);
        guardar(chave, new Lembrada(quem, System.nanoTime() + validade));
        return quem;
    }

    private Lembrada buscar(String chave) {
        synchronized (lembradas) {
            Lembrada achada = lembradas.get(chave);
            if (achada != null && System.nanoTime() - achada.ate() >= 0) {
                lembradas.remove(chave);
                return null;
            }
            return achada;
        }
    }

    private void guardar(String chave, Lembrada nova) {
        synchronized (lembradas) {
            lembradas.put(chave, nova);
        }
    }

    private String resumo(String texto) {
        try {
            Mac mac = Mac.getInstance(RESUMO);
            mac.init(segredo);
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("O Java deste servidor nao tem " + RESUMO, e);
        }
    }
}
