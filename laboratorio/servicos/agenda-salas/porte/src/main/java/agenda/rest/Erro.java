package agenda.rest;

import java.util.ArrayList;
import java.util.List;

public class Erro {
    private String codigo;
    private String mensagem;
    private List<String> detalhes;

    public Erro() {
    }

    public Erro(String codigo, String mensagem) {
        this.codigo = codigo;
        this.mensagem = mensagem;
    }

    public void detalhe(String d) {
        if (detalhes == null) {
            detalhes = new ArrayList<>();
        }
        detalhes.add(d);
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getMensagem() { return mensagem; }
    public void setMensagem(String mensagem) { this.mensagem = mensagem; }
    public List<String> getDetalhes() { return detalhes; }
    public void setDetalhes(List<String> detalhes) { this.detalhes = detalhes; }
}
