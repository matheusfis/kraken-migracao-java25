package agenda.repositorio;

import agenda.modelo.Sala;
import agenda.modelo.TipoSala;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.enterprise.context.ApplicationScoped;

/** Cadastro de salas. Fica em memoria, carregado na subida. */
@ApplicationScoped
public class Salas {
    private final Map<Integer, Sala> porId = new LinkedHashMap<>();

    public Salas() {
        incluir(new Sala(1, "Ipê", TipoSala.REUNIAO, 8, "120.00", Arrays.asList("tv", "quadro"), "2º andar"));
        incluir(new Sala(2, "Jacarandá", TipoSala.AUDITORIO, 120, "950.50", Arrays.asList("projetor", "som, palco"), null));
        incluir(new Sala(3, "Pau-brasil", TipoSala.TREINAMENTO, 30, "310.10", Arrays.asList("projetor", "quadro"), "1º andar"));
        incluir(new Sala(4, "Aroeira", TipoSala.REUNIAO, 4, "80.00", new ArrayList<String>(), "2º andar"));
        incluir(new Sala(5, "Cedro", TipoSala.REUNIAO, 12, "150.00", Arrays.asList("tv"), "3º andar"));
    }

    private void incluir(Sala s) {
        porId.put(s.getId(), s);
    }

    public Sala buscar(int id) {
        return porId.get(id);
    }

    public List<Sala> todas() {
        return new ArrayList<>(porId.values());
    }
}
