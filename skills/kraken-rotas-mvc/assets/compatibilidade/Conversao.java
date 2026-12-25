package exemplo.compatibilidade;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Function;
import org.springframework.core.ResolvableType;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ClassUtils;

/** Transforma o texto do pedido no tipo do parametro com as regras do InjectionUtils, do Liberty 17. */
final class Conversao {

    private static final Map<Class<?>, Function<String, Object>> PRIMITIVOS = Map.of(
            int.class, Integer::valueOf,
            long.class, Long::valueOf,
            short.class, Short::valueOf,
            byte.class, Byte::valueOf,
            double.class, Double::valueOf,
            float.class, Float::valueOf,
            boolean.class, Boolean::valueOf,
            char.class, texto -> texto.charAt(0));
    private static final List<String> FABRICAS = List.of("valueOf", "fromString");
    private static final List<String> FABRICAS_DE_ENUM = List.of("fromString", "fromValue", "valueOf");

    private final Map<Class<?>, Function<String, ?>> proprios = new HashMap<>();

    Conversao(List<Conversor<?>> declarados) {
        declarados.forEach(conversor -> proprios.put(conversor.tipo(), conversor.conversao()));
    }

    /** @param valores nulo quando o parametro nao veio. Parametro ausente nunca e erro. */
    Object converter(List<String> valores, String padrao, ResolvableType tipo, Origem origem) {
        Class<?> classe = tipo.toClass();
        boolean varios = Collection.class.isAssignableFrom(classe) || classe.isArray();
        List<String> lidos = valores == null && padrao != null ? List.of(padrao) : valores;
        if (varios) {
            return juntar(lidos == null ? List.of() : lidos, tipo, origem);
        }
        if (lidos == null || lidos.isEmpty()) {
            return ausente(classe, origem);
        }
        return converter(origem.valeOUltimo() ? lidos.getLast() : lidos.getFirst(), classe, origem);
    }

    /** Sem o cookie, um parametro primitivo era erro 500. Nas outras origens, ele vale zero. */
    private static Object ausente(Class<?> tipo, Origem origem) {
        if (tipo.isPrimitive() && origem == Origem.COOKIE) {
            throw new IllegalArgumentException((String) null);
        }
        return tipo.isPrimitive() ? zero(tipo) : null;
    }

    /** Cada repeticao vira um item. A virgula nao separa. */
    private Object juntar(List<String> valores, ResolvableType tipo, Origem origem) {
        Class<?> classe = tipo.toClass();
        Class<?> item = classe.isArray() ? classe.getComponentType()
                : tipo.asCollection().getGeneric(0).resolve(String.class);
        List<Object> itens = new ArrayList<>();
        valores.forEach(valor -> itens.add(converter(valor, item, origem)));
        if (classe.isArray()) {
            return array(itens, item);
        }
        itens.removeIf(Objects::isNull);
        if (SortedSet.class.isAssignableFrom(classe)) {
            return new TreeSet<>(itens);
        }
        return Set.class.isAssignableFrom(classe) ? new HashSet<>(itens) : itens;
    }

    private static Object array(List<Object> itens, Class<?> tipo) {
        Object array = Array.newInstance(tipo, itens.size());
        for (int i = 0; i < itens.size(); i++) {
            if (itens.get(i) != null) {
                Array.set(array, i, itens.get(i));
            }
        }
        return array;
    }

    private Object converter(String valor, Class<?> tipo, Origem origem) {
        if (valor.isEmpty() && tipo == Date.class) {
            return null;
        }
        Object proprio = peloConversor(valor, tipo, origem);
        if (proprio != null) {
            return proprio;
        }
        if (tipo == String.class) {
            return valor;
        }
        if (tipo.isPrimitive() || tipo == Boolean.class) {
            return primitivo(valor, tipo == Boolean.class ? boolean.class : tipo, origem);
        }
        if (valor.isEmpty() && Number.class.isAssignableFrom(tipo)) {
            return null;
        }
        Object pronto = peloConstrutor(valor, tipo, origem);
        return pronto != null ? pronto : pelaFabrica(valor, tipo, origem);
    }

    private Object peloConversor(String valor, Class<?> tipo, Origem origem) {
        Function<String, ?> conversor = proprios.get(tipo);
        if (conversor == null) {
            return null;
        }
        try {
            return conversor.apply(valor);
        } catch (IllegalArgumentException e) {
            throw origem.recusarNumero(e);
        }
    }

    /** Numero vazio vale zero. Letra vazia era erro 500, e continua sendo. */
    private static Object primitivo(String valor, Class<?> tipo, Origem origem) {
        if (valor.isEmpty() && tipo != char.class) {
            return zero(tipo);
        }
        try {
            return PRIMITIVOS.get(tipo).apply(valor);
        } catch (NumberFormatException e) {
            throw origem.recusarNumero(e);
        }
    }

    private static Object zero(Class<?> tipo) {
        return tipo == char.class ? (Object) '\0' : PRIMITIVOS.get(tipo).apply("0");
    }

    private static Object peloConstrutor(String valor, Class<?> tipo, Origem origem) {
        Constructor<?> construtor = ClassUtils.getConstructorIfAvailable(tipo, String.class);
        if (construtor == null) {
            return null;
        }
        try {
            return construtor.newInstance(valor);
        } catch (InvocationTargetException e) {
            throw recusa(e.getCause(), origem, "ClientErrorException");
        } catch (ReflectiveOperationException e) {
            throw recusa(e, origem, "ClientErrorException");
        }
    }

    /** So o fromValue de um enum pode falhar e deixar a fabrica seguinte tentar. */
    private static Object pelaFabrica(String valor, Class<?> tipo, Origem origem) {
        RuntimeException falha = null;
        for (String nome : tipo.isEnum() ? FABRICAS_DE_ENUM : FABRICAS) {
            Method fabrica = ClassUtils.getMethodIfAvailable(tipo, nome, String.class);
            if (fabrica == null || !Modifier.isStatic(fabrica.getModifiers())) {
                continue;
            }
            try {
                Object pronto = fabrica.invoke(null, valor);
                if (pronto != null) {
                    return pronto;
                }
            } catch (InvocationTargetException e) {
                falha = recusa(e.getCause(), origem, "WebApplicationException");
                if (!nome.equals("fromValue") || !tipo.isEnum()) {
                    throw falha;
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("A fabrica " + fabrica + " precisa ser publica", e);
            }
        }
        throw falha != null ? falha : semConversao(tipo);
    }

    /** O construtor ou a fabrica podia jogar a propria resposta, e ela saia como veio. */
    private static RuntimeException recusa(Throwable causa, Origem origem, String classe) {
        return causa instanceof RespostaPronta pronta ? pronta : origem.recusar(classe, causa);
    }

    /** O servico antigo respondia 500 com este texto, por exemplo em um parametro Character. */
    private static RespostaPronta semConversao(Class<?> tipo) {
        String texto = "Parameter Class " + tipo.getName() + " has no constructor with single String parameter, "
                + "static valueOf(String) or fromString(String) methods";
        return new RespostaPronta(ResponseEntity.status(500).contentType(MediaType.TEXT_PLAIN).body(texto))
                .daClasse("InternalServerErrorException");
    }
}
