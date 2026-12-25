package exemplo.compatibilidade;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/** Le os pedacos do endereco, do formulario e dos cookies como o servico antigo, mais tolerante que o Tomcat. */
final class Textos {

    private Textos() {
    }

    /**
     * Troca os %XX. Byte que nao forma um caractere vira o caractere de troca, sem erro.
     *
     * @throws IllegalArgumentException com um % solto, como em "100%", que no servico antigo era erro 500
     */
    static String decodificar(String texto, Charset charset, boolean maisEhEspaco) {
        if (texto.indexOf('%') == -1 && !(maisEhEspaco && texto.indexOf('+') != -1)) {
            return texto;
        }
        byte[] bytes = texto.getBytes(charset);
        ByteArrayOutputStream saida = new ByteArrayOutputStream(bytes.length);
        for (int i = 0; i < bytes.length; i++) {
            if (bytes[i] == '%') {
                saida.write((digito(bytes, i + 1) << 4) + digito(bytes, i + 2));
                i += 2;
            } else {
                saida.write(maisEhEspaco && bytes[i] == '+' ? ' ' : bytes[i]);
            }
        }
        return saida.toString(charset);
    }

    private static int digito(byte[] bytes, int posicao) {
        int digito = posicao < bytes.length ? Character.digit((char) bytes[posicao], 16) : -1;
        if (digito == -1) {
            throw new IllegalArgumentException("Depois do % vem um numero hexadecimal de dois digitos");
        }
        return digito;
    }

    /** O valor de uma variavel do caminho: sem o que vem depois do ponto e virgula e sem uma barra na frente. */
    static String doCaminho(String cru) {
        String valor = semMatriz(cru);
        return decodificar(valor.startsWith("/") ? valor.substring(1) : valor, StandardCharsets.UTF_8, false);
    }

    /** "itens;cor=azul" vira "itens". */
    static String semMatriz(String pedaco) {
        int fim = pedaco.indexOf(';');
        return fim == -1 ? pedaco : pedaco.substring(0, fim);
    }

    /** Le "a=1&b=2". A ordem, as repeticoes e os pedacos vazios ficam. */
    static MultiValueMap<String, String> pares(String texto, Charset charset) {
        MultiValueMap<String, String> lidos = new LinkedMultiValueMap<>();
        if (texto != null && !texto.isEmpty()) {
            juntarPares(lidos, texto.split("&"), charset, true);
        }
        return lidos;
    }

    /** Le os parametros de matriz, como em "/itens;cor=azul/12;tamanho=m", de todos os pedacos do endereco. */
    static MultiValueMap<String, String> matriz(String endereco) {
        MultiValueMap<String, String> lidos = new LinkedMultiValueMap<>();
        for (String pedaco : endereco.split("/")) {
            int inicio = pedaco.indexOf(';');
            if (inicio != -1) {
                juntarPares(lidos, pedaco.substring(inicio + 1).split(";"), StandardCharsets.UTF_8, false);
            }
        }
        return lidos;
    }

    private static void juntarPares(MultiValueMap<String, String> lidos, String[] pares, Charset charset,
            boolean maisEhEspaco) {
        for (String par : pares) {
            int igual = par.indexOf('=');
            String nome = igual == -1 ? par : par.substring(0, igual);
            String valor = igual == -1 ? "" : par.substring(igual + 1);
            lidos.add(decodificar(nome, charset, maisEhEspaco), decodificar(valor, charset, maisEhEspaco));
        }
    }

    /**
     * O valor cru do cookie, ou nulo. O ultimo repetido vale. O Tomcat descarta cookie com espaco, virgula ou JSON, e o
     * servico antigo nao descartava.
     *
     * @throws IllegalArgumentException com um pedaco sem "=", que no servico antigo era erro 500
     */
    static String cookie(Enumeration<String> cabecalhos, String nome) {
        String achado = null;
        while (cabecalhos.hasMoreElements()) {
            String cabecalho = cabecalhos.nextElement();
            boolean antigo = cabecalho.contains("$Version") || cabecalho.contains("$Path")
                    || cabecalho.contains("$Domain");
            for (String cookie : cabecalho.split(antigo ? "," : ";")) {
                String par = antigo ? ultimoPar(cookie) : cookie.trim();
                int igual = par.indexOf('=');
                if (igual == -1) {
                    throw new IllegalArgumentException("Cookie sem valor");
                }
                if (par.substring(0, igual).equals(nome)) {
                    achado = semAspas(par.substring(igual + 1));
                }
            }
        }
        return achado;
    }

    /** No formato antigo, "$Version=1; c=a; $Path=/", os pedacos que comecam com cifrao nao sao o cookie. */
    private static String ultimoPar(String cookie) {
        String ultimo = "";
        for (String pedaco : cookie.split(";")) {
            String par = pedaco.trim();
            if (par.contains("=") && !par.startsWith("$Version") && !par.startsWith("$Path")
                    && !par.startsWith("$Domain")) {
                ultimo = par;
            }
        }
        return ultimo;
    }

    private static String semAspas(String valor) {
        boolean comAspas = valor.length() > 1 && valor.startsWith("\"") && valor.endsWith("\"");
        return comAspas ? valor.substring(1, valor.length() - 1) : valor;
    }
}
