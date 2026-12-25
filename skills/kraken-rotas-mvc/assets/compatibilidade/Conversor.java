package exemplo.compatibilidade;

import java.util.function.Function;

/** Conversao propria de um tipo de parametro, no lugar do ParamConverter. Declare um bean para cada tipo. */
public record Conversor<T>(Class<T> tipo, Function<String, T> conversao) {
}
