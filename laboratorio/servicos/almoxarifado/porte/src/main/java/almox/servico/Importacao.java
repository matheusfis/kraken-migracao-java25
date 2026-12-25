package almox.servico;

import almox.ejb.EjbAntigo;
import almox.ejb.EjbException;
import almox.modelo.TipoDeMovimento;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.util.Locale;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Contagem do inventário: uma linha por item, como PAR-0017;1.250,5. Cada linha vale por si, e a errada não desfaz as outras. */
@EjbAntigo
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class Importacao {
    private final Estoque estoque;

    public Importacao(Estoque estoque) {
        this.estoque = estoque;
    }

    public ResumoDaImportacao importar(String texto) {
        ResumoDaImportacao resumo = new ResumoDaImportacao();
        String[] linhas = texto.split("\r?\n");
        for (int i = 0; i < linhas.length; i++) {
            if (linhas[i].trim().isEmpty() || linhas[i].startsWith("codigo;")) {
                continue;
            }
            resumo.leu();
            String motivo = aplicar(linhas[i].split(";"));
            if (motivo != null) {
                resumo.rejeitou(i + 1, motivo);
            }
        }
        return resumo;
    }

    private String aplicar(String[] campos) {
        if (campos.length != 2) {
            return "FORMATO";
        }
        try {
            DecimalFormat formato = new DecimalFormat("#,##0.###", new DecimalFormatSymbols(new Locale("pt", "BR")));
            formato.setParseBigDecimal(true);
            BigDecimal quantidade = (BigDecimal) formato.parse(campos[1].trim());
            estoque.movimentar(campos[0].trim(), TipoDeMovimento.AJUSTE, quantidade, "IMPORTACAO");
            return null;
        } catch (ParseException e) {
            return "QUANTIDADE";
        } catch (ItemNaoEncontrado e) {
            return "ITEM_NAO_ENCONTRADO";
        } catch (EjbException e) {
            return "RECUSADO";
        }
    }
}
