package exemplo.ejb;

import java.util.stream.Stream;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;

/**
 * Faz o que o servidor fazia na chamada a um EJB: a falha que nao e do negocio chega embrulhada a quem chamou, depois de
 * a transacao voltar. Excecao verificada passa como veio, e a gravacao fica.
 */
@Configuration(proxyBeanMethods = false)
public class FronteiraDoEjb {

    /** Fica por fora da transacao, para ela ver a excecao original e desfazer. */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor embrulhoDoEjb() {
        DefaultPointcutAdvisor embrulho = new DefaultPointcutAdvisor(
                new AnnotationMatchingPointcut(EjbAntigo.class, true), (MethodInterceptor) FronteiraDoEjb::chamar);
        embrulho.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return embrulho;
    }

    private static Object chamar(MethodInvocation chamada) throws Throwable {
        try {
            return chamada.proceed();
        } catch (RuntimeException | Error falha) {
            throw passaComoVeio(chamada, falha) ? falha : new EjbException(falha);
        }
    }

    private static boolean passaComoVeio(MethodInvocation chamada, Throwable falha) {
        if (falha instanceof EjbException) {
            return true;
        }
        EjbAntigo ejb = AnnotatedElementUtils.findMergedAnnotation(AopUtils.getTargetClass(chamada.getThis()), EjbAntigo.class);
        return ejb != null && Stream.of(ejb.deAplicacao(), ejb.deAplicacaoQueDesfaz())
                .flatMap(Stream::of)
                .anyMatch(tipo -> tipo.isInstance(falha));
    }
}
