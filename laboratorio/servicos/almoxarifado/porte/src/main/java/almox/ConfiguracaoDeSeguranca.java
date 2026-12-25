package almox;

import almox.seguranca.PecasDaSeguranca;
import almox.seguranca.SegurancaDoServidor;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/** O web.xml e o application-bnd do server.xml. */
@Configuration
@Import(PecasDaSeguranca.class)
class ConfiguracaoDeSeguranca {

    @Bean
    SecurityFilterChain senhaEPapeis(HttpSecurity http, AuthenticationManager usuarios) throws Exception {
        return SegurancaDoServidor.comSenha("Almoxarifado")
                .charsetDaSenha(StandardCharsets.ISO_8859_1)
                .papelDeGrupos("gestor", "gestores")
                .proteger("/api/auditoria/*", "gestor")
                .protegerVerbos("/api/itens/*", Set.of("DELETE"), "gestor")
                .verboTrocadoPassa()
                .montar(http, usuarios);
    }

    /** O basicRegistry do server.xml. */
    @Bean
    AuthenticationManager contas(@Value("${SENHA_GESTORA}") String gestora, @Value("${SENHA_OPERADOR}") String operador) {
        return new ProviderManager(new DaoAuthenticationProvider(new InMemoryUserDetailsManager(
                User.withUsername("gestora").password("{noop}" + gestora).authorities("gestores").build(),
                User.withUsername("operador").password("{noop}" + operador).authorities("nenhum").build())));
    }
}
