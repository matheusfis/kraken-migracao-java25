package almox.rest;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Três letras, hífen, três números e um dígito que confere: pesos 1, 2 e 3, complemento de 10. */
public class CodigoDeItemValidador implements ConstraintValidator<CodigoDeItem, String> {
    @Override
    public void initialize(CodigoDeItem anotacao) {
    }

    @Override
    public boolean isValid(String codigo, ConstraintValidatorContext contexto) {
        if (codigo == null) {
            return true;
        }
        if (!codigo.matches("[A-Z]{3}-\\d{4}")) {
            return false;
        }
        int soma = 0;
        for (int i = 0; i < 3; i++) {
            soma += (codigo.charAt(4 + i) - '0') * (i + 1);
        }
        return (10 - soma % 10) % 10 == codigo.charAt(7) - '0';
    }
}
