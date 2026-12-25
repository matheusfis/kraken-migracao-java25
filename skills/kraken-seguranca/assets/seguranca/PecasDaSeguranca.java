package exemplo.seguranca;

import jakarta.annotation.security.DenyAll;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.annotation.Annotation;
import java.util.stream.Stream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.web.firewall.FirewalledRequest;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** O que o Spring Security precisa a mais para nao mudar respostas. Entra com {@code @Import} na configuracao do servico. */
@Configuration(proxyBeanMethods = false)
public class PecasDaSeguranca implements WebMvcConfigurer {

    /**
     * O filtro padrao recusa com 400 o pedido com ";", "//", "%2F" ou "%25" no caminho, que o servidor antigo aceitava.
     * Ele existe para ninguem escapar da regra escrevendo o endereco de outro jeito. Aqui quem cuida disso e a classe
     * Enderecos, que confere todas as leituras. Nao use esta peca sem o SegurancaDoServidor.
     */
    @Bean
    HttpFirewall pedidoComoVeio() {
        return new HttpFirewall() {

            @Override
            public FirewalledRequest getFirewalledRequest(HttpServletRequest pedido) {
                return new FirewalledRequest(pedido) {
                    @Override
                    public void reset() {
                        // nada muda no pedido, entao nada volta
                    }
                };
            }

            @Override
            public HttpServletResponse getFirewalledResponse(HttpServletResponse resposta) {
                return resposta;
            }
        };
    }

    /** O interceptador fica por fora dos outros, porque o servidor conferia o papel antes dos filtros do servico. */
    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(new PapelNaRota()).order(Integer.MIN_VALUE);
    }

    /**
     * {@code @RolesAllowed}, {@code @DenyAll} e {@code @PermitAll} na classe ou no metodo da rota: 403 sem corpo, sem
     * pedir senha e sem passar por tratador de erro.
     */
    private static final class PapelNaRota implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
            if (!(rota instanceof HandlerMethod metodo) || libera(metodo, pedido)) {
                return true;
            }
            resposta.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }

        private static boolean libera(HandlerMethod metodo, HttpServletRequest pedido) {
            Annotation regra = regra(metodo);
            if (regra instanceof RolesAllowed papeis) {
                return Stream.of(papeis.value()).anyMatch(pedido::isUserInRole);
            }
            return !(regra instanceof DenyAll);
        }

        /** A do metodo vale mais do que a da classe. */
        private static Annotation regra(HandlerMethod metodo) {
            return Stream.of(metodo.getMethod(), metodo.getBeanType())
                    .flatMap(onde -> Stream.of(DenyAll.class, RolesAllowed.class, PermitAll.class)
                            .map(tipo -> (Annotation) AnnotatedElementUtils.findMergedAnnotation(onde, tipo))
                            .filter(achada -> achada != null)
                            .limit(1))
                    .findFirst()
                    .orElse(null);
        }
    }
}
