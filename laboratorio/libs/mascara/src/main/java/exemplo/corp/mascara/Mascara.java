package exemplo.corp.mascara;

/** Esconde o meio de um texto. */
public final class Mascara {

    private Mascara() {
    }

    public static String meio(String s) {
        return s == null || s.length() < 9 ? s : s.substring(0, 4) + "..." + s.substring(s.length() - 4);
    }
}
