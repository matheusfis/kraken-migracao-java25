package almox.rest;

import almox.modelo.Periodo;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import javax.ws.rs.ext.ParamConverter;
import javax.ws.rs.ext.ParamConverterProvider;
import javax.ws.rs.ext.Provider;

@Provider
public class PeriodoConverter implements ParamConverterProvider {
    @Override
    @SuppressWarnings("unchecked")
    public <T> ParamConverter<T> getConverter(Class<T> tipo, Type generico, Annotation[] anotacoes) {
        if (tipo != Periodo.class) {
            return null;
        }
        return (ParamConverter<T>) new ParamConverter<Periodo>() {
            @Override
            public Periodo fromString(String texto) {
                return texto == null || texto.isEmpty() ? null : Periodo.ler(texto);
            }

            @Override
            public String toString(Periodo periodo) {
                return String.valueOf(periodo);
            }
        };
    }
}
