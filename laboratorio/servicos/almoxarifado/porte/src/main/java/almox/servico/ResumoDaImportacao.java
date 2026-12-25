package almox.servico;

import java.util.ArrayList;
import java.util.List;

public class ResumoDaImportacao {
    private int lidas;
    private final List<Rejeitada> rejeitadas = new ArrayList<>();

    void leu() { lidas++; }
    void rejeitou(int linha, String motivo) { rejeitadas.add(new Rejeitada(linha, motivo)); }

    public int getLidas() { return lidas; }
    public int getAplicadas() { return lidas - rejeitadas.size(); }
    public List<Rejeitada> getRejeitadas() { return rejeitadas; }

    public static class Rejeitada {
        private final int linha;
        private final String motivo;

        Rejeitada(int linha, String motivo) {
            this.linha = linha;
            this.motivo = motivo;
        }

        public int getLinha() { return linha; }
        public String getMotivo() { return motivo; }
    }
}
