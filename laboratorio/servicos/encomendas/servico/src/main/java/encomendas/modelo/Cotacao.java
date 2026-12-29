package encomendas.modelo;

import java.math.BigDecimal;

/** Resposta da cotação. O preço vai como número e também por extenso, para o site. */
public class Cotacao {
    public String cep;
    public String cidade;
    public Modalidade modalidade;
    public BigDecimal preco;
    public String precoFormatado;
    public double pesoCubado;
    public float fator;
    public String entregaAte;
    public String calculadoEm;
}
