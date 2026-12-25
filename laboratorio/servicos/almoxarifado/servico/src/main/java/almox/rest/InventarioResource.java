package almox.rest;

import almox.modelo.Item;
import almox.servico.Estoque;
import almox.servico.Importacao;
import almox.servico.ResumoDaImportacao;
import com.ibm.websphere.jaxrs20.multipart.IAttachment;
import com.ibm.websphere.jaxrs20.multipart.IMultipartBody;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import javax.ejb.EJB;
import javax.enterprise.context.RequestScoped;
import javax.ws.rs.BadRequestException;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.StreamingOutput;

@Path("/inventario")
@RequestScoped
public class InventarioResource {
    @EJB
    private Estoque estoque;
    @EJB
    private Importacao importacao;

    @POST
    @Path("/importacao")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    public ResumoDaImportacao importar(IMultipartBody corpo) throws IOException {
        for (IAttachment parte : corpo.getAllAttachments()) {
            String disposicao = parte.getHeader("Content-Disposition");
            if (disposicao != null && disposicao.contains("name=\"arquivo\"")) {
                return importacao.importar(new String(ler(parte.getDataHandler().getInputStream())));
            }
        }
        throw new BadRequestException("falta a parte arquivo");
    }

    @GET
    @Path("/exportacao")
    @Produces("text/csv; charset=ISO-8859-1")
    public Response exportar() {
        final List<Item> itens = estoque.listar(null, null, null, false, "codigo", 0, Integer.MAX_VALUE);
        StreamingOutput saida = new StreamingOutput() {
            @Override
            public void write(OutputStream o) throws IOException {
                DecimalFormat formato = new DecimalFormat("#,##0.000", new DecimalFormatSymbols(new Locale("pt", "BR")));
                o.write("codigo;descricao;saldo;preco\r\n".getBytes());
                for (Item i : itens) {
                    o.write((i.getCodigo() + ";" + i.getDescricao() + ";" + formato.format(i.getSaldo()) + ";" + valor(i.getPreco()) + "\r\n").getBytes());
                }
            }
        };
        return Response.ok(saida).header("Content-Disposition", "attachment; filename=\"inventario.csv\"").header("Cache-Control", "no-store").build();
    }

    private static String valor(BigDecimal preco) {
        return preco == null ? "" : new DecimalFormat("#,##0.00", new DecimalFormatSymbols(new Locale("pt", "BR"))).format(preco);
    }

    private static byte[] ler(InputStream entrada) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] parte = new byte[4096];
        for (int n = entrada.read(parte); n > 0; n = entrada.read(parte)) {
            saida.write(parte, 0, n);
        }
        return saida.toByteArray();
    }
}
