package exemplo.compatibilidade;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca o controller que precisa responder como o recurso JAX-RS que ele substitui.
 *
 * <p>Sem a marca, o controller segue o padrao do Spring. O {@code @RequestMapping} continua com o endereco inteiro,
 * como em {@code @ContratoLegado("/api") @RequestMapping("/api/simulacoes")}.
 */
@Documented
@Inherited
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ContratoLegado {

    /** O valor do antigo @ApplicationPath, como "/api". Vazio quando a aplicacao respondia na raiz do contexto. */
    String value() default "";

    /**
     * Verdadeiro quando as rotas vinham de uma classe aberta por outra, o sub-recurso. Nela, um JSON ilegivel que
     * nenhum tratador quer responde 204 sem executar o metodo, e nao 500.
     */
    boolean subRecurso() default false;
}
