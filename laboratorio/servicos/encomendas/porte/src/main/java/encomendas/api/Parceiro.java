package encomendas.api;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Só parceiro cadastrado chama a rota. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Parceiro {
}
