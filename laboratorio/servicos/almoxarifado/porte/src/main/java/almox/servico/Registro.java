package almox.servico;

import almox.ejb.EjbAntigo;
import almox.modelo.Auditoria;
import java.util.List;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@EjbAntigo
public class Registro {
    @PersistenceContext
    private EntityManager em;

    /** Em transação própria: o registro fica mesmo quando a operação é desfeita. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void anotar(String acao, String item, String detalhe) {
        em.persist(new Auditoria(acao, item, detalhe));
    }

    public List<Auditoria> ultimos(int limite) {
        return em.createQuery("select a from Auditoria a order by a.id desc", Auditoria.class).setMaxResults(limite).getResultList();
    }
}
