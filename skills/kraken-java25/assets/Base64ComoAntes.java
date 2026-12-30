package exemplo;

import java.io.ByteArrayOutputStream;

/**
 * Lê base64 como o sun.misc.BASE64Decoder do Java 8, que saiu do Java. Ele aceita quase tudo: sem "=" no fim, com espaço, com letra que não é
 * base64. O java.util.Base64 recusa esses textos, e o consumidor que hoje recebe 200 passaria a receber erro.
 * Só use onde o código antigo usava o BASE64Decoder. Quem usava java.util.Base64 ou commons-codec continua com o mesmo.
 */
public final class Base64ComoAntes {
    private static final String LETRAS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    private Base64ComoAntes() {
    }

    /** O mesmo que new BASE64Decoder().decodeBuffer(texto). */
    public static byte[] ler(String texto) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        // O antigo reaproveitava este espaço: um texto cortado no meio do grupo termina com as letras do grupo anterior.
        int[] grupo = new int[4];
        int i = 0;
        while (true) {
            while (i < texto.length() && ((texto.charAt(i) & 0xff) == '\n' || (texto.charAt(i) & 0xff) == '\r')) {
                i++;
            }
            // Precisa de duas letras para formar um byte. Uma só, no fim, é ignorada.
            if (i + 1 >= texto.length()) {
                return saida.toByteArray();
            }
            for (int j = 0; j < 4 && i < texto.length(); j++) {
                grupo[j] = texto.charAt(i++) & 0xff;
            }
            int letras = grupo[2] == '=' ? 2 : grupo[3] == '=' ? 3 : 4;
            int a = valor(grupo[0]);
            int b = valor(grupo[1]);
            saida.write(a << 2 & 0xfc | b >>> 4 & 3);
            if (letras > 2) {
                int c = valor(grupo[2]);
                saida.write(b << 4 & 0xf0 | c >>> 2 & 0xf);
                if (letras > 3) {
                    saida.write(c << 6 & 0xc0 | valor(grupo[3]) & 0x3f);
                }
            }
        }
    }

    /** A posição da letra. A que não é base64 vale -1, e entra na conta assim mesmo, como antes. */
    private static int valor(int letra) {
        return LETRAS.indexOf(letra);
    }
}
