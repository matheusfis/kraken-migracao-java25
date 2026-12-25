package agenda.modelo;

public enum TipoSala {
    REUNIAO("R"), AUDITORIO("A"), TREINAMENTO("T");

    private final String codigo;

    TipoSala(String codigo) {
        this.codigo = codigo;
    }

    /** Aceita o nome ou o codigo de uma letra, em maiuscula ou minuscula. */
    public static TipoSala fromString(String texto) {
        for (TipoSala t : values()) {
            if (t.name().equalsIgnoreCase(texto) || t.codigo.equalsIgnoreCase(texto)) {
                return t;
            }
        }
        return null;
    }
}
