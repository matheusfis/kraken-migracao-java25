package encomendas.servico;

import encomendas.modelo.Encomenda;
import encomendas.modelo.Evento;
import encomendas.modelo.Modalidade;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class Encomendas {
    private final Map<Long, Encomenda> todas = new ConcurrentSkipListMap<>();
    private final AtomicLong sequencia = new AtomicLong(9007199254740995L);

    @PostConstruct
    void carregar() {
        incluir(1001, "Conceição d'Ávila", "01310100", Modalidade.NORMAL, 2.0, "150.00", LocalDate.of(2026, 3, 9), false);
        incluir(1002, "Loja <Bom & Barato>", "20040002", Modalidade.EXPRESSA, 0.002, "1E+3", LocalDate.of(2026, 2, 28), true);
        incluir(1003, "José Müller €", "30130010", Modalidade.MESMO_DIA, 2.0E10, null, null, false);
        incluir(1004, "Bloqueada", "40020000", Modalidade.NORMAL, 2.0E-3, "0.10", LocalDate.of(2026, 12, 31), false);
        todas.get(1002L).setAssinatura(new byte[] {1, 2, (byte) 250, 63, 62, 0});
        todas.get(1002L).getExtras().put("Nota Fiscal", "NF/99");
        todas.get(1002L).getExtras().put("aviso", null);
    }

    private void incluir(long n, String d, String cep, Modalidade m, double peso, String valor, LocalDate prev, boolean ent) {
        Encomenda e = new Encomenda();
        e.setNumero(n); e.setDestinatario(d); e.setCep(cep); e.setModalidade(m); e.setPeso(peso);
        e.setValor(valor == null ? null : new BigDecimal(valor)); e.setPrevisao(prev); e.setEntregue(ent);
        e.setURLRastreio("/rastreio/" + n);
        Date base = new Date(1772150400000L + n * 1000);
        e.getEventos().add(new Evento(base, "Postada", "São Paulo"));
        if (ent) e.getEventos().add(new Evento(new Date(base.getTime() + 86400000L), "Entregue", null));
        todas.put(n, e);
    }

    public Encomenda buscar(long numero) { return todas.get(numero); }

    public Encomenda gravar(Encomenda e) {
        e.setNumero(sequencia.incrementAndGet());
        e.setURLRastreio("/rastreio/" + e.getNumero());
        todas.put(e.getNumero(), e);
        return e;
    }

    public List<Encomenda> listar(Date desde, List<Modalidade> modalidades, String nome) {
        List<Encomenda> r = new ArrayList<>();
        for (Encomenda e : todas.values()) {
            if (desde != null && e.getEventos().get(0).getQuando().before(desde)) continue;
            if (modalidades != null && !modalidades.isEmpty() && !modalidades.contains(e.getModalidade())) continue;
            if (nome != null && !e.getDestinatario().toLowerCase().contains(nome.toLowerCase())) continue;
            r.add(e);
        }
        return r;
    }

    public void excluir(long numero) {
        Encomenda e = todas.get(numero);
        if (e != null && e.getDestinatario().equals("Bloqueada")) throw new EncomendaBloqueada("Encomenda " + numero + " está bloqueada pela fiscalização");
        todas.remove(numero);
    }
}
