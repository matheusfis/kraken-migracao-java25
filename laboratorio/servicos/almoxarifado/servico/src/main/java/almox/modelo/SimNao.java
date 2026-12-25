package almox.modelo;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class SimNao implements AttributeConverter<Boolean, String> {
    @Override
    public String convertToDatabaseColumn(Boolean valor) {
        return Boolean.TRUE.equals(valor) ? "S" : "N";
    }

    @Override
    public Boolean convertToEntityAttribute(String coluna) {
        return "S".equals(coluna);
    }
}
