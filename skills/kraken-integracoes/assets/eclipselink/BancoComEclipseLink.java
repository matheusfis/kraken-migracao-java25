package exemplo.eclipselink;

import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.jpa.autoconfigure.JpaBaseConfiguration;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.vendor.AbstractJpaVendorAdapter;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.jta.JtaTransactionManager;

/**
 * Mantem no Spring Boot o motor de JPA que o Liberty usava. As entidades sao achadas pelo pacote da classe principal, e
 * o DataSource e o do application.properties.
 */
@Configuration
class BancoComEclipseLink extends JpaBaseConfiguration {

    BancoComEclipseLink(DataSource banco, JpaProperties propriedades, ObjectProvider<JtaTransactionManager> jta) {
        super(banco, propriedades, jta);
    }

    @Override
    protected AbstractJpaVendorAdapter createJpaVendorAdapter() {
        return new EclipseLinkJpaVendorAdapter();
    }

    /**
     * O Liberty alterava as entidades ao carregar as classes, e o Spring Boot nao altera. Um {@code @ManyToOne} com
     * {@code LAZY} passa a ser lido junto com o dono: a resposta e a mesma, com mais consultas ao banco.
     */
    @Override
    protected Map<String, Object> getVendorProperties(DataSource banco) {
        return Map.of("eclipselink.weaving", "false");
    }
}
