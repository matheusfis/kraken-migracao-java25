package exemplo.corp.portaria;

/** O canal da chamada em andamento, como APP ou WEB. */
public final class Canal {

    private static final ThreadLocal<String> ATUAL = new ThreadLocal<String>();

    private Canal() {
    }

    /** O canal atual, ou null fora de uma chamada. */
    public static String atual() {
        return ATUAL.get();
    }

    static void definir(String canal) {
        ATUAL.set(canal);
    }

    static void limpar() {
        ATUAL.remove();
    }
}
