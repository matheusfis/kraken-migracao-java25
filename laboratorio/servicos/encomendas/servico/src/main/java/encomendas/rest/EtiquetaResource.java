package encomendas.rest;

import encomendas.modelo.Encomenda;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.zip.GZIPOutputStream;
import javax.ws.rs.GET;
import javax.ws.rs.HeaderParam;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.StreamingOutput;

/** Etiqueta de uma encomenda. As impressoras dos galpões leem em ISO-8859-1. */
public class EtiquetaResource {
    private final Encomenda encomenda;

    public EtiquetaResource(Encomenda encomenda) { this.encomenda = encomenda; }

    @GET
    @Produces("text/plain")
    public String resumo() {
        return encomenda.getNumero() + " " + encomenda.getDestinatario() + " " + encomenda.getModalidade();
    }

    @GET
    @Path("{arquivo}.{tipo: zpl|csv}")
    @Produces("application/octet-stream")
    public Response baixar(@PathParam("arquivo") String arquivo, @PathParam("tipo") String tipo, @HeaderParam("Accept-Encoding") String aceita) {
        String data = new SimpleDateFormat("dd/MM/yyyy HH:mm z").format(encomenda.getEventos().get(0).getQuando());
        String t = tipo.equals("csv")
                ? encomenda.getNumero() + ";" + encomenda.getDestinatario() + ";" + data + "\r\n"
                : "^XA^FD" + encomenda.getDestinatario() + "^FS^FD" + data + "^FS^XZ";
        byte[] bytes = t.getBytes();
        String nome = "attachment; filename=\"" + arquivo + "-ção." + tipo + "\"";
        if (aceita != null && aceita.contains("gzip")) {
            StreamingOutput s = (OutputStream o) -> {
                GZIPOutputStream g = new GZIPOutputStream(o);
                g.write(bytes);
                g.finish();
            };
            return Response.ok(s).header("Content-Encoding", "gzip").header("Content-Disposition", nome).build();
        }
        return Response.ok(bytes).header("Content-Disposition", nome).header("Content-Length", bytes.length).build();
    }
}
