package exemplo.compatibilidade;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.web.bind.annotation.ValueConstants;

/** Campo de formulario, no lugar do @FormParam. O @RequestParam do Spring misturaria o corpo com o endereco. */
@Documented
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface Formulario {

    /** O nome do campo. */
    String value();

    /** O antigo @DefaultValue. */
    String defaultValue() default ValueConstants.DEFAULT_NONE;
}
