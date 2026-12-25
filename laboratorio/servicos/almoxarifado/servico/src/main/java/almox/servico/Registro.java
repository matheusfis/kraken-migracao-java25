package almox.servico;

import almox.modelo.Auditoria;
import java.util.List;
import javax.ejb.Stateless;
import javax.ejb.TransactionAttribute;
import javax.ejb.TransactionAttributeType;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;

@Stateless
public class Registro {
    @PersistenceContext(unitName = "almox")
    private EntityManager em;

    /** Em transação própria: o registro fica mesmo quando a operação é desfeita. */
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void anotar(String acao, String item, String detalhe) {
        em.persist(new Auditoria(acao, item, detalhe));
    }

    public List<Auditoria> ultimos(int limite) {
        return em.createQuery("select a from Auditoria a order by a.id desc", Auditoria.class).setMaxResults(limite).getResultList();
    }
}
