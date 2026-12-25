package almox.rest;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.ws.rs.ApplicationPath;
import javax.ws.rs.core.Application;

@ApplicationPath("/api")
public class Aplicacao extends Application {
    @Override
    public Set<Class<?>> getClasses() {
        return new HashSet<>(Arrays.<Class<?>>asList(
                ItensResource.class, InventarioResource.class, AuditoriaResource.class,
                Json.class, PeriodoConverter.class, CorsFilter.class,
                ItemNaoEncontradoMapper.class, EjbMapper.class, ValidacaoMapper.class));
    }
}
