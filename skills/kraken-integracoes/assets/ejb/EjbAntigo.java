package exemplo.ejb;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.core.annotation.AliasFor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Marca a classe que era um EJB e cuja falha alguem trata como EJBException, em um ExceptionMapper ou em um catch. Ela
 * continua abrindo transacao em todo metodo e embrulhando em {@link EjbException} o que o servidor embrulhava.
 *
 * <p>Se nenhum tratador do servico pega EJBException nem a excecao que o servidor embrulhava, bastam {@code @Service} e
 * {@code @Transactional}. A transacao propria de um metodo fica no metodo, com
 * {@code @Transactional(propagation = Propagation.REQUIRES_NEW)}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Service
@Transactional
public @interface EjbAntigo {

    /** As excecoes com {@code @ApplicationException}: saem sem embrulho e nao desfazem a gravacao. */
    @AliasFor(annotation = Transactional.class, attribute = "noRollbackFor")
    Class<? extends Throwable>[] deAplicacao() default {};

    /** As excecoes com {@code @ApplicationException(rollback = true)}: saem sem embrulho e desfazem. */
    Class<? extends Throwable>[] deAplicacaoQueDesfaz() default {};
}
