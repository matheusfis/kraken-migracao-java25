package agenda.modelo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class Responsavel {
    @NotNull
    private String nome;
    @Pattern(regexp = "[A-Z]{3}[0-9]{4}", message = "matricula deve ter 3 letras e 4 números")
    private String matricula;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getMatricula() { return matricula; }
    public void setMatricula(String matricula) { this.matricula = matricula; }
}
