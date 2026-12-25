package almox.rest;

import almox.modelo.Unidade;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.QueryParam;

public class FiltroDeItens {
    @QueryParam("texto")
    String texto;
    @QueryParam("unidade")
    Unidade unidade;
    @QueryParam("ativos")
    Boolean ativos;
    @QueryParam("abaixo_do_minimo")
    boolean abaixoDoMinimo;
    @QueryParam("ordem") @DefaultValue("codigo")
    String ordem;
    @QueryParam("pagina") @DefaultValue("1")
    int pagina;
    @QueryParam("tamanho") @DefaultValue("3")
    int tamanho;
}
