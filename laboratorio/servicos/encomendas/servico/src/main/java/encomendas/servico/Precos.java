package encomendas.servico;

import encomendas.modelo.Cotacao;
import encomendas.modelo.Modalidade;
import java.math.BigDecimal;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import javax.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class Precos {
    private static final Locale BR = new Locale("pt", "BR");

    public BigDecimal preco(Modalidade m, double peso, int zona) {
        BigDecimal base = new BigDecimal("12.50").add(new BigDecimal(zona).multiply(new BigDecimal("3.10")));
        BigDecimal p = base.multiply(BigDecimal.valueOf(Math.max(1, Math.ceil(peso))));
        if (m == Modalidade.EXPRESSA) p = p.multiply(new BigDecimal("1.8"));
        if (m == Modalidade.MESMO_DIA) p = p.multiply(new BigDecimal("3"));
        return p.setScale(2, BigDecimal.ROUND_HALF_EVEN);
    }

    public void preencher(Cotacao c, Date dia) {
        c.precoFormatado = NumberFormat.getCurrencyInstance(BR).format(c.preco);
        Calendar q = Calendar.getInstance();
        q.setTime(dia);
        q.add(Calendar.DAY_OF_MONTH, c.modalidade.getDias());
        c.entregaAte = new SimpleDateFormat("EEE, dd/MMM/yyyy", BR).format(q.getTime());
        c.calculadoEm = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, BR).format(dia);
    }
}
