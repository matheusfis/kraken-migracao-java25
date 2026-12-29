package exemplo.compatibilidade;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Um RestClient com os habitos do cliente do JAX-RS que vinha no Liberty: os mesmos cabecalhos, o mesmo JSON, os
 * mesmos tempos e o mesmo destino para o erro do outro sistema.
 *
 * <pre>{@code
 * RestClient cidades = ClienteComoAntes.criar("liberty", new ConexaoComoAntes());
 * cidades.get().uri(AlvoComoAntes.de(url).caminho("cidades").caminho(cep).montar())
 *         .accept(MediaType.APPLICATION_JSON).retrieve().body(Cidade.class);
 * }</pre>
 *
 * <p>Com {@code retrieve()}, status de 300 para cima vira {@link RespostaPronta}, no lugar do NotFoundException e das
 * outras. Se ninguem trata, quem chamou este servico recebe o status, os cabecalhos e o corpo do outro sistema, como
 * antes. Falha de conexao, tempo esgotado e corpo que nao da para ler sao RestClientException, no lugar do
 * ProcessingException.
 */
public final class ClienteComoAntes {

    private static final List<String> DA_CONEXAO = List.of(HttpHeaders.CONNECTION, HttpHeaders.TRANSFER_ENCODING,
            "Keep-Alive");

    private static final Map<Integer, String> CLASSES = Map.of(400, "BadRequestException",
            401, "NotAuthorizedException", 403, "ForbiddenException", 404, "NotFoundException",
            405, "NotAllowedException", 406, "NotAcceptableException", 415, "NotSupportedException",
            500, "InternalServerErrorException", 503, "ServiceUnavailableException");

    private ClienteComoAntes() {
    }

    /**
     * @param json quem fazia o JSON deste cliente, com os valores de {@code compatibilidade.json}: "liberty" quando o
     *     codigo antigo nao registrava nada no cliente, ou a versao do Jackson registrado nele, como "2.8.11"
     */
    public static RestClient criar(String json, ConexaoComoAntes conexao) {
        return criar(mapeador(json), conexao);
    }

    /** Para o cliente que registrava o proprio ObjectMapper. Parta do {@link #mapeador} e repita os ajustes dele. */
    public static RestClient criar(JsonMapper json, ConexaoComoAntes conexao) {
        return RestClient.builder()
                .requestFactory(conexao)
                .defaultStatusHandler(status -> status.value() >= 300, (pedido, resposta) -> {
                    throw erro(resposta);
                })
                .configureMessageConverters(conversores -> conversores.registerDefaults()
                        .withStringConverter(new StringHttpMessageConverter(StandardCharsets.UTF_8))
                        .withJsonConverter(new JacksonJsonHttpMessageConverter(json)))
                .build();
    }

    /** O JSON da versao antiga, para ajustar com {@code mapeador("2.8.11").rebuild()}. */
    public static JsonMapper mapeador(String json) {
        return JsonComoAntes.mapeador(json);
    }

    /**
     * O mesmo que a rota devolver o {@code Response} que veio do outro sistema. Quando ele nao diz o Content-Type, a
     * resposta sai com o da rota, mesmo vazia. So o 202 vazio sai sem nenhum.
     */
    public static ResponseEntity<byte[]> repassar(ClientHttpResponse resposta) throws IOException {
        byte[] corpo = resposta.getBody().readAllBytes();
        return montar(resposta, corpo.length == 0 && resposta.getStatusCode().value() == 202 ? null : corpo);
    }

    private static ResponseEntity<byte[]> montar(ClientHttpResponse resposta, byte[] corpo) throws IOException {
        HttpHeaders cabecalhos = new HttpHeaders();
        resposta.getHeaders().forEach((nome, valores) -> cabecalhos.put(nome, valores));
        DA_CONEXAO.forEach(cabecalhos::remove);
        if (corpo == null || cabecalhos.getContentLength() != corpo.length) {
            cabecalhos.remove(HttpHeaders.CONTENT_LENGTH);
        }
        return ResponseEntity.status(resposta.getStatusCode()).headers(cabecalhos).body(corpo);
    }

    private static RespostaPronta erro(ClientHttpResponse resposta) throws IOException {
        int status = resposta.getStatusCode().value();
        String geral = status < 400 ? "RedirectionException" : status < 500 ? "ClientErrorException"
                : "ServerErrorException";
        ResponseEntity<byte[]> recebida = status < 400 ? montar(resposta, null) : repassar(resposta);
        return new RespostaPronta(recebida).daClasse(CLASSES.getOrDefault(status, geral));
    }
}
