package encomendas.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class Encomenda {
    private long numero;
    private String destinatario;
    private String cep;
    private Modalidade modalidade;
    private double peso;
    private BigDecimal valor;
    private LocalDate previsao;
    private boolean entregue;
    private String URLRastreio;
    private Integer tentativas;
    private byte[] assinatura;
    private Map<String, String> extras = new TreeMap<>();
    private List<Evento> eventos = new ArrayList<>();

    public long getNumero() { return numero; }
    public void setNumero(long numero) { this.numero = numero; }
    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String destinatario) { this.destinatario = destinatario; }
    public String getCep() { return cep; }
    public void setCep(String cep) { this.cep = cep; }
    public Modalidade getModalidade() { return modalidade; }
    public void setModalidade(Modalidade modalidade) { this.modalidade = modalidade; }
    public double getPeso() { return peso; }
    public void setPeso(double peso) { this.peso = peso; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDate getPrevisao() { return previsao; }
    public void setPrevisao(LocalDate previsao) { this.previsao = previsao; }
    public boolean isEntregue() { return entregue; }
    public void setEntregue(boolean entregue) { this.entregue = entregue; }
    public String getURLRastreio() { return URLRastreio; }
    public void setURLRastreio(String u) { this.URLRastreio = u; }
    public Integer getTentativas() { return tentativas; }
    public void setTentativas(Integer tentativas) { this.tentativas = tentativas; }
    public byte[] getAssinatura() { return assinatura; }
    public void setAssinatura(byte[] assinatura) { this.assinatura = assinatura; }
    public Map<String, String> getExtras() { return extras; }
    public void setExtras(Map<String, String> extras) { this.extras = extras; }
    public List<Evento> getEventos() { return eventos; }
    public void setEventos(List<Evento> eventos) { this.eventos = eventos; }
}
