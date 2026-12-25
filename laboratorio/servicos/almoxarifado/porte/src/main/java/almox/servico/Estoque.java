package almox.servico;

import almox.modelo.Item;
import almox.modelo.Movimento;
import almox.modelo.Periodo;
import almox.modelo.TipoDeMovimento;
import almox.modelo.Unidade;
import almox.ejb.EjbAntigo;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.logging.Logger;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

@EjbAntigo
public class Estoque {
    private static final Logger LOG = Logger.getLogger(Estoque.class.getName());

    @PersistenceContext
    private EntityManager em;
    private final Registro registro;

    public Estoque(Registro registro) {
        this.registro = registro;
    }

    public List<Item> listar(String texto, Unidade unidade, Boolean ativos, boolean abaixoDoMinimo, String ordem, int inicio, int tamanho) {
        TypedQuery<Item> q = em.createQuery("select i" + filtro(texto, unidade, ativos, abaixoDoMinimo) + " order by " + ordenacao(ordem), Item.class);
        preencher(q, texto, unidade, ativos);
        return q.setFirstResult(inicio).setMaxResults(tamanho).getResultList();
    }

    public long contar(String texto, Unidade unidade, Boolean ativos, boolean abaixoDoMinimo) {
        TypedQuery<Long> q = em.createQuery("select count(i)" + filtro(texto, unidade, ativos, abaixoDoMinimo), Long.class);
        preencher(q, texto, unidade, ativos);
        return q.getSingleResult();
    }

    private static String filtro(String texto, Unidade unidade, Boolean ativos, boolean abaixoDoMinimo) {
        return " from Item i where 1 = 1"
                + (texto == null ? "" : " and upper(i.descricao) like :texto")
                + (unidade == null ? "" : " and i.unidade = :unidade")
                + (ativos == null ? "" : " and i.ativo = :ativos")
                + (abaixoDoMinimo ? " and i.minimo is not null and i.saldo < i.minimo" : "");
    }

    private static void preencher(TypedQuery<?> q, String texto, Unidade unidade, Boolean ativos) {
        if (texto != null) {
            q.setParameter("texto", "%" + texto.toUpperCase() + "%");
        }
        if (unidade != null) {
            q.setParameter("unidade", unidade);
        }
        if (ativos != null) {
            q.setParameter("ativos", ativos);
        }
    }

    private static String ordenacao(String ordem) {
        switch (ordem) {
            case "saldo": return "i.saldo, i.codigo";
            case "-saldo": return "i.saldo desc, i.codigo";
            case "validade": return "i.validade, i.codigo";
            default: return "i.codigo";
        }
    }

    public Item buscar(String codigo) throws ItemNaoEncontrado {
        Item item = em.find(Item.class, codigo);
        if (item == null) {
            throw new ItemNaoEncontrado(codigo);
        }
        return item;
    }

    public Item criar(Item novo) {
        if (em.find(Item.class, novo.getCodigo()) != null) {
            throw new RegraVioladaException("codigo.repetido", novo.getCodigo());
        }
        novo.setSaldo(BigDecimal.ZERO.setScale(3));
        novo.setCriadoEm(new Date());
        novo.setAtivo(true);
        em.persist(novo);
        em.flush();
        return novo;
    }

    public void excluir(String codigo) throws ItemNaoEncontrado {
        Item item = buscar(codigo);
        long movimentos = em.createQuery("select count(m) from Movimento m where m.item = :item", Long.class).setParameter("item", item).getSingleResult();
        if (movimentos > 0) {
            throw new RegraVioladaException("item.comMovimento", codigo);
        }
        em.remove(item);
        registro.anotar("EXCLUSAO", codigo, item.getDescricao());
    }

    public List<Movimento> movimentos(String codigo, Periodo periodo) throws ItemNaoEncontrado {
        Item item = buscar(codigo);
        TypedQuery<Movimento> q = em.createQuery("select m from Movimento m where m.item = :item"
                + (periodo == null ? "" : " and m.quando >= :inicio and m.quando < :fim") + " order by m.quando desc, m.id desc", Movimento.class);
        q.setParameter("item", item);
        if (periodo != null) {
            q.setParameter("inicio", periodo.getInicio()).setParameter("fim", periodo.getFim());
        }
        return q.getResultList();
    }

    public Movimento movimentar(String codigo, TipoDeMovimento tipo, BigDecimal quantidade, String documento) throws ItemNaoEncontrado {
        Item item = buscar(codigo);
        Movimento movimento = new Movimento(item, tipo, quantidade, documento);
        em.persist(movimento);
        em.flush();
        if (!item.getAtivo()) {
            registro.anotar("ITEM_INATIVO", codigo, tipo + " " + quantidade);
            throw new RegraVioladaException("item.inativo", codigo);
        }
        BigDecimal antes = item.getSaldo();
        switch (tipo) {
            case ENTRADA: item.setSaldo(antes.add(quantidade)); break;
            case SAIDA: item.setSaldo(antes.subtract(quantidade)); break;
            default: item.setSaldo(quantidade);
        }
        if (item.getSaldo().signum() < 0) {
            registro.anotar("SAIDA_NEGADA", codigo, antes + " < " + quantidade);
            throw new RegraVioladaException("saldo.insuficiente", antes, quantidade);
        }
        if (item.estaAbaixoDoMinimo()) {
            LOG.warning("ESTOQUE_BAIXO item=" + codigo + " saldo=" + item.getSaldo() + " minimo=" + item.getMinimo());
        }
        return movimento;
    }
}
