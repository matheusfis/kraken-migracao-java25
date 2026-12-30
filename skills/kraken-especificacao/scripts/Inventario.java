import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Modifier;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Le o codigo e a configuracao de um servico JAX-RS e lista o que a migracao precisa preservar.
 * So le: nao compila, nao muda nada e nao precisa das dependencias. Roda no JDK 17 ou mais novo.
 */
public class Inventario {

    static final String AJUDA = """
        Uso, na raiz do reposit\u00f3rio: java Inventario.java [op\u00e7\u00f5es]
          --projeto DIR      o servi\u00e7o antigo (padr\u00e3o: a pasta atual)
          --contexto /raiz   raiz do contexto web, quando a ferramenta n\u00e3o achar sozinha
          --jars DIR         pasta com as depend\u00eancias copiadas: mostra o que cada lib publica sozinha e as presas ao javax
                             (mvn dependency:copy-dependencies "-DoutputDirectory=target/libs")
          --pasta DIR        pasta da mudan\u00e7a (padr\u00e3o openspec/changes/migrar-java25)
        Escreve inventario.json e inventario.md na pasta da mudan\u00e7a. Rodar de novo mant\u00e9m os c\u00f3digos ROTA-000.
        Rota que a ferramenta n\u00e3o enxerga entra pelo arquivo rotas-extra.json, na mesma pasta:
          [{"verbo": "GET", "caminho": "/raiz/saude", "onde": "web.xml:12", "motivo": "servlet"}]
        Constante de biblioteca usada em anota\u00e7\u00e3o: o --jars acha o valor. Sem o jar, escreva em constantes.json, na mesma pasta:
          {"Cabecalhos.RASTREIO": "X-Rastreio"}
        """;

    static final Map<String, String> VERBOS_PROPRIOS = new HashMap<>();
    /** As anotacoes que o CXF 3.1.11 procura em um metodo redefinido: uma so basta para ele ignorar as do metodo herdado. */
    static final Set<String> ESCONDEM = Set.of("Produces", "Consumes", "PathParam", "QueryParam", "MatrixParam", "HeaderParam", "CookieParam", "FormParam", "BeanParam");
    static final Set<String> VERBOS = Set.of("GET", "POST", "PUT", "DELETE", "HEAD", "OPTIONS", "PATCH");
    static final Set<String> PARAMS = Set.of("PathParam", "QueryParam", "HeaderParam", "FormParam", "CookieParam", "MatrixParam",
            "BeanParam", "Context", "Suspended", "FormDataParam", "Multipart");
    static final Set<String> CONTRATOS_JAXRS = Set.of("ExceptionMapper", "ContainerRequestFilter", "ContainerResponseFilter",
            "MessageBodyReader", "MessageBodyWriter", "ParamConverterProvider", "ParamConverter", "ContextResolver", "ReaderInterceptor",
            "WriterInterceptor", "DynamicFeature", "Feature", "ClientRequestFilter", "ClientResponseFilter");
    static final Set<String> ANOTACOES = Set.of("Stateless", "Stateful", "Singleton", "Startup", "Schedule", "MessageDriven", "EJB",
            "Asynchronous", "TransactionAttribute", "Transactional", "Inject", "Named", "Produces", "Qualifier", "RequestScoped", "SessionScoped",
            "ApplicationScoped", "Dependent", "Interceptor", "Interceptors", "AroundInvoke", "Decorator", "Observes", "Resource", "PersistenceContext",
            "PostConstruct", "PreDestroy", "RolesAllowed", "PermitAll", "DenyAll", "ServletSecurity", "WebServlet", "WebFilter", "WebListener", "NameBinding",
            "PreMatching", "Priority", "Entity", "JsonProperty", "JsonFormat", "JsonInclude", "JsonIgnore", "JsonIgnoreProperties",
            "JsonPropertyOrder", "JsonSerialize", "JsonDeserialize", "JsonRootName", "XmlRootElement", "XmlElement", "XmlAccessorType",
            "XmlTransient", "XmlAttribute");
    /** Anota\u00e7\u00f5es do Jackson que mudam o JSON. O JSON do servidor ignorava todas. */
    static final Set<String> DO_JACKSON = Set.of("JsonProperty", "JsonFormat", "JsonInclude", "JsonIgnore", "JsonIgnoreProperties", "JsonPropertyOrder", "JsonSerialize",
            "JsonDeserialize", "JsonRootName", "JsonValue", "JsonCreator", "JsonAlias", "JsonUnwrapped", "JsonGetter", "JsonSetter", "JsonAnyGetter", "JsonAnySetter",
            "JsonTypeInfo", "JsonNaming", "JsonView", "JsonAutoDetect", "JsonManagedReference", "JsonBackReference");
    /** Exce\u00e7\u00f5es do JAX-RS: j\u00e1 levam a resposta pronta. */
    static final Set<String> EXCECOES_JAXRS = Set.of("WebApplicationException", "BadRequestException", "NotAuthorizedException", "ForbiddenException", "NotFoundException",
            "NotAllowedException", "NotAcceptableException", "NotSupportedException", "ClientErrorException", "ServerErrorException", "InternalServerErrorException",
            "ServiceUnavailableException", "RedirectionException");
    /** Tratador para um destes tipos recebia tamb\u00e9m os erros do pr\u00f3prio motor. */
    static final Set<String> ERROS_GERAIS = Set.of("Throwable", "Exception", "RuntimeException", "WebApplicationException");

    /**
     * As diferencas medidas entre o servico antigo e o novo: codigo, o que muda, o que acontece no CXF e no Spring MVC sem ajuste,
     * a decisao do design.md que trata, quem ja resolve no MVC e no CXF (vazio: alguem precisa decidir) e os casos que provam (-: o padrao).
     * O detalhe esta na skill kraken-diferencas. Gerado por fontes/Tabela.java: nao edite aqui. O codigo de uma linha nunca muda de sentido.
     */
    static final String DIFERENCAS = """
        A1|Dado guardado em campo da classe do endpoint|muda|muda|D05|||rodada de chamadas ao mesmo tempo
        A2|Valida\u00e7\u00e3o pulada no CXF com um objeto por chamada|muda|igual|D04|nada a fazer|o validador da skill kraken-rotas-cxf funciona com um objeto por chamada|PREENCHER: caso com corpo que viola uma regra
        A3|Campo com uma letra min\u00fascula antes de mai\u00fascula|igual|muda|D03|a camada usa a regra de nomes antiga|nada a fazer|casos `*-ok` das rotas com esse campo
        A4|Getter que come\u00e7a com sigla ou letra mai\u00fascula dupla|igual|muda|D03|a camada usa a regra de nomes antiga|nada a fazer|casos `*-ok` das rotas com esse campo
        A5|V\u00edrgula dentro de um par\u00e2metro de lista|igual|muda|D02|a camada n\u00e3o separa a lista na v\u00edrgula|nada a fazer|`*-v-virgula-*`
        A6|Booleano escrito de outro jeito|igual|muda|D02|a camada s\u00f3 trata `true` como verdadeiro|nada a fazer|`*-v-um-*`
        A7|Regras `@NotEmpty`, `@NotBlank` e `@Email` do Hibernate|muda|muda|D04|trocar pelas anota\u00e7\u00f5es de `jakarta.validation.constraints` e manter o texto antigo da mensagem|trocar pelas anota\u00e7\u00f5es de `jakarta.validation.constraints` e manter o texto antigo da mensagem|PREENCHER: caso com o campo vazio e caso com o campo ausente
        A8|Valida\u00e7\u00e3o que hoje est\u00e1 desligada|muda|muda|D04|apagar as anota\u00e7\u00f5es de valida\u00e7\u00e3o que o motor antigo ignorava: a camada valida o que encontra|n\u00e3o registrar o validador no CXF|PREENCHER: caso com valor que a regra proibiria e que hoje \u00e9 aceito
        A9|Par\u00e2metro ou cabe\u00e7alho de texto repetido|igual|muda|D02|a camada usa o mesmo valor que o motor antigo quando o par\u00e2metro se repete|nada a fazer|`*-v-repetido-*`
        A10|DTO com anota\u00e7\u00f5es de XML (JAXB)|muda|muda|D03|`compatibilidade.json=liberty` se o JSON vinha do servidor; se vinha do `JacksonJaxbJsonProvider`, o ajuste do `references/jackson-3.md` da skill kraken-json|provider de JSON que l\u00ea as anota\u00e7\u00f5es de XML|casos `*-ok` das rotas com essa classe
        A11|`@JsonProperty` e `@JsonIgnore` que hoje n\u00e3o valem|muda|muda|D03|`compatibilidade.json=liberty` ignora as anota\u00e7\u00f5es do Jackson, como antes|JSON sem as anota\u00e7\u00f5es do Jackson, na configura\u00e7\u00e3o da skill kraken-rotas-cxf|casos `*-ok` das rotas com essa classe
        A12|Campo de formul\u00e1rio com o mesmo nome na URL|muda|muda|D02|`@Formulario`, da camada, no lugar do `@RequestParam`|nada a fazer|PREENCHER: caso com o campo s\u00f3 na URL e caso com o campo nos dois lugares
        A13|Cookie repetido|muda|muda|D02|a camada usa o \u00faltimo cookie repetido|nada a fazer|PREENCHER: caso com o cabe\u00e7alho `Cookie: a=1; a=2`
        A14|Download que passa de 30 segundos|muda|muda|D02|a camada n\u00e3o corta o download|nada a fazer se o download continua com `StreamingOutput`|PREENCHER: caso com o maior arquivo que o servi\u00e7o devolve
        B1|`java.util.Date`|igual|muda|D03|a camada escreve a data em milissegundos|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|casos `*-ok` das rotas com esse campo
        B2|`LocalDate` e outras datas do `java.time`|muda|muda|D03|a camada escreve a data como objeto; se o servi\u00e7o registrava o `JavaTimeModule`, `compatibilidade.modulo-de-datas=true`|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|casos `*-ok` das rotas com esse campo
        B3|Enum com `toString` pr\u00f3prio|igual|muda|D03|a camada usa o nome da constante|nada a fazer|casos `*-ok` das rotas com esse campo
        B4|Ordem dos campos|muda|muda|D03|a camada mant\u00e9m a ordem de declara\u00e7\u00e3o|nada a fazer|casos `*-ok`, com `--estrito`
        B5|Campo nulo|muda|muda|D03|`compatibilidade.json=liberty` se o JSON vinha do servidor, ou a vers\u00e3o do Jackson que vinha no WAR|nulos ligados ou desligados na configura\u00e7\u00e3o de JSON|PREENCHER: caso com um campo nulo na resposta
        B6|`Optional` e `java.sql.Date`|muda|muda|D03|`compatibilidade.json` com a vers\u00e3o que est\u00e1 em `propriedadeDoJson`, no invent\u00e1rio||PREENCHER: caso com esse campo na resposta
        B7|`Locale` em DTO|muda|muda|D03|a camada escreve `pt_BR`; com o JSON do servidor, trocar o campo por um tipo pr\u00f3prio|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|casos `*-ok` das rotas com esse campo
        B8|`ObjectMapper` configurado pelo servi\u00e7o|muda|muda|D03|cada op\u00e7\u00e3o do `ObjectMapper` antigo em um `JsonMapperBuilderCustomizer`, com a tabela do `references/jackson-3.md` da skill kraken-json|o mesmo mapper no provider de JSON do CXF, com o pacote `jakarta`|casos `*-ok` de todas as rotas com corpo
        B9|Data escrita em texto no JSON|muda|muda|D03|`compatibilidade.json` com a vers\u00e3o que est\u00e1 em `propriedadeDoJson`, no invent\u00e1rio|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|casos `*-ok` das rotas com esse campo
        B10|Emoji no JSON|muda|muda|D03|nada a fazer: a camada escreve o emoji como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso `*-ok` de uma rota que devolve texto digitado por pessoa, com emoji
        C1|Campo que a classe n\u00e3o conhece|igual|muda|D03|a camada recusa o campo desconhecido com o status antigo|nada a fazer|`*-v-campo-desconhecido`
        C2|JSON quebrado, tipo errado, enum inv\u00e1lido ou vazio|igual|muda|D04|a camada entrega o erro ao tratador do servi\u00e7o, como antes; sem tratador, sai o status antigo sem corpo|nada a fazer|`*-v-json-quebrado`, `*-v-tipo-*`
        C3|`null` em campo `int`, `boolean` ou outro primitivo|igual|muda|D03|a camada aceita nulo em primitivo|nada a fazer|`*-v-nulo-*`
        C4|Texto sobrando depois do JSON|muda|muda|D03|a camada ignora o texto depois do JSON|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|`*-v-texto-depois`
        C5|Corpo vazio|muda|muda|D02|a camada trata o corpo vazio como o motor antigo|configura\u00e7\u00e3o de JSON da skill kraken-rotas-cxf|`*-v-corpo-vazio`
        C6|Corpo com o texto `null`|igual|muda|D02|a camada entrega nulo ao m\u00e9todo|nada a fazer|`*-v-corpo-nulo`
        C7|Charset declarado em um JSON|muda|muda|D03|a camada ignora o charset declarado, como antes|nada a fazer|`*-v-outro-charset`
        C8|Tipo pr\u00f3prio com construtor de texto dentro do JSON|igual|muda|D03|a camada aceita o construtor de texto|nada a fazer|casos `*-ok` das rotas com esse campo
        C9|Formul\u00e1rio com mais de 2 MB|igual|muda|D02|`server.tomcat.max-http-form-post-size=-1`, j\u00e1 na base|`server.tomcat.max-http-form-post-size=-1`, j\u00e1 na base|`*-v-formulario-grande`
        C10|`Content-Type` malformado, como `json`|igual|muda|D02|a camada trata o tipo malformado como JSON|nada a fazer|`*-v-tipo-malformado`
        C11|Corpo vazio em par\u00e2metro `String`|muda|muda|D02|a camada entrega texto vazio|nada a fazer|`*-v-corpo-vazio`
        C12|XML ileg\u00edvel|muda|muda|D04|a camada responde 400 em texto, como antes|nada a fazer|PREENCHER: caso com XML quebrado
        C13|Campo vazio, ou n\u00famero, enum e booleano em texto|muda|muda|D03|`compatibilidade.json` com a vers\u00e3o que est\u00e1 em `propriedadeDoJson`, no invent\u00e1rio|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-lido-*`
        C14|Upload sem `boundary`|muda|muda|D02|nada a fazer: o pedido est\u00e1 fora da norma, e a mudan\u00e7a vira um desvio para a pessoa aceitar|nada a fazer|nenhum, a n\u00e3o ser que o log de acesso mostre upload sem `boundary`
        C15|JSON ileg\u00edvel em rota aberta por outra classe|muda|muda|D02|`subRecurso = true` no `@ContratoLegado` do controller da classe filha, e uma d\u00favida para a pessoa: hoje o consumidor recebe 204 sem nada ter sido feito|nada a fazer|`*-v-json-quebrado` da rota
        C16|Upload grande, com muitas partes ou com nome de arquivo longo|muda|muda|D02|limites do multipart no `application.properties`, j\u00e1 na base; se o `server.xml` ou o c\u00f3digo tinham um limite, o mesmo n\u00famero|`server.tomcat.max-part-count` e `max-part-header-size` altos, j\u00e1 na base|`*-v-upload-grande`, `GERAL-v-muitas-partes`, `GERAL-v-nome-longo`
        C17|Pedido grande recusado antes de ser lido|muda|muda|D02|`server.tomcat.max-swallow-size=-1`, j\u00e1 na base|`server.tomcat.max-swallow-size=-1`, j\u00e1 na base|n\u00e3o se prova na compara\u00e7\u00e3o
        C18|Mais de 1.000 par\u00e2metros em um pedido|muda|muda|D02|`server.tomcat.max-parameter-count=10000`, j\u00e1 na base|`server.tomcat.max-parameter-count=10000`, j\u00e1 na base|`GERAL-v-muitos-parametros`
        C19|XML que declara ISO-8859-1|muda|muda|D04|a camada obedece \u00e0 codifica\u00e7\u00e3o escrita no documento, como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-xml-iso`
        C20|Formul\u00e1rio em `PUT`, `PATCH` ou `DELETE`|muda|muda|D02|`spring.mvc.formcontent.filter.enabled=false`, j\u00e1 na base; a camada entrega o corpo inteiro|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-tipo-form`
        C21|Data em texto no corpo do pedido|muda|muda|D03|`compatibilidade.json` com a vers\u00e3o que est\u00e1 em `propriedadeDoJson`, no invent\u00e1rio|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-lido-*`
        D1|Par\u00e2metro que n\u00e3o veio|igual|muda|D02|a camada n\u00e3o obriga par\u00e2metro e aplica o padr\u00e3o antigo|nada a fazer|`*-v-sem-*`
        D2|Valor que n\u00e3o converte|igual|muda|D02|a camada devolve o status antigo para valor que n\u00e3o converte|nada a fazer|`*-v-invalido-*`
        D3|N\u00famero vazio, como `pagina=`|igual|muda|D02|a camada l\u00ea n\u00famero vazio como antes|nada a fazer|`*-v-vazio-*`
        D4|Enum vazio ou em min\u00fasculas|igual|muda|D02|a camada converte o enum como antes|nada a fazer|`*-v-caixa-*`, `*-v-invalido-*`
        D5|Tipo pr\u00f3prio com `fromString`|igual|muda|D02|a camada acha o `fromString`, o `valueOf` ou o construtor|nada a fazer|casos `*-ok` das rotas com esse par\u00e2metro
        D6|Enum com `fromString` pr\u00f3prio|igual|muda|D02|a camada tenta `fromString` antes de `valueOf`|nada a fazer|`*-v-caixa-*`, `*-v-invalido-*`
        D7|Cookie com espa\u00e7o, aspas, v\u00edrgula ou JSON|igual|muda|D02|a camada l\u00ea o cabe\u00e7alho `Cookie` como antes|nada a fazer|`*-v-aspas-*`
        D8|N\u00famero com espa\u00e7o ou em hexadecimal|igual|muda|D02|a camada recusa espa\u00e7o e hexadecimal, como antes|nada a fazer|`*-v-espaco-*`, `*-v-hexa-*`
        D9|Texto vazio com valor padr\u00e3o|muda|muda|D02|a camada mant\u00e9m o texto vazio e n\u00e3o aplica o padr\u00e3o|nada a fazer|`*-v-vazio-*`
        D10|`Boolean`, `Date` e `Character` como par\u00e2metro|muda|muda|D02|a camada converte como antes|nada a fazer|`*-v-vazio-*`, `*-v-invalido-*`
        D11|`int` em `@CookieParam`, sem o cookie|muda|muda|D02|a camada responde 500 sem corpo, como antes|nada a fazer|`*-v-sem-*`
        D12|Formul\u00e1rio com outro tipo ou outra codifica\u00e7\u00e3o|muda|muda|D02|`@Formulario`, da camada|nada a fazer|PREENCHER: caso com formul\u00e1rio em ISO-8859-1, se algu\u00e9m manda
        D13|Cabe\u00e7alho que chega em duas linhas, lido no c\u00f3digo|muda|muda|D02|trocar `getHeaderString` por `CabecalhoDoPedido.texto`, da camada|nada a fazer|`*-v-repetido-*`
        D14|Formul\u00e1rio recebido como texto|muda|muda|D02|a camada entrega o texto como veio|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com `%20` e com campo repetido no corpo
        D15|Idioma e formato pedidos, lidos no c\u00f3digo|muda|muda|D02|trocar por `CabecalhoDoPedido.idiomas`, `.formatos` ou `.idiomaDoServlet`, da camada|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com `Accept-Language: pt_BR` em um pedido que devolve mensagem
        E1|Barra no fim do endere\u00e7o|igual|muda|D02|a camada aceita a barra no fim|nada a fazer|`GERAL-v-barra-final`
        E2|Barra dupla|igual|muda|D02|a camada aceita a barra dupla|nada a fazer|`GERAL-v-barra-dupla`
        E3|`%2F` no caminho|muda|muda|D02|a camada configura o Tomcat|configura\u00e7\u00e3o do Tomcat da skill kraken-rotas-cxf|`*-v-barra-*`
        E4|Barra vertical, chaves ou aspas sem codificar|muda|muda|D02|a camada configura o Tomcat|configura\u00e7\u00e3o do Tomcat da skill kraken-rotas-cxf|`GERAL-v-caractere-cru`
        E5|Acento sem codificar na URL|muda|muda|D02|`compatibilidade.tomcat-tolerante=true`, se algu\u00e9m manda acento sem codificar|leitura tolerante do Tomcat|`GERAL-v-acento-cru`
        E6|Cabe\u00e7alhos ou URL com mais de 8 KB|muda|muda|D02|`server.max-http-request-header-size=64KB`, j\u00e1 na base|`server.max-http-request-header-size=64KB`, j\u00e1 na base|`GERAL-v-cabecalho-grande`, `GERAL-v-endereco-grande`
        E7|Sinal `%` solto na URL|muda|muda|D02|nada a fazer: a chamada falha nos dois|nada a fazer: a chamada falha nos dois|`GERAL-v-porcento-solto`
        E8|Porta e endere\u00e7o base|muda|muda|D09|`server.port` e `server.servlet.context-path` com os valores antigos|`server.port` e `server.servlet.context-path` com os valores antigos, e `cxf.path`|todos os casos
        E9|Contrabarra codificada (`%5C`) no caminho|muda|muda|D02|a camada configura o Tomcat|configura\u00e7\u00e3o do Tomcat da skill kraken-rotas-cxf|PREENCHER: caso com `%5C` no caminho, se algu\u00e9m manda
        E10|Nome do servidor com sublinhado|muda|muda|D09|`compatibilidade.tomcat-tolerante=true`, se a DUVIDA-01 confirmar|leitura tolerante do Tomcat|resposta da DUVIDA-01
        E11|Pedido HTTP fora da norma|muda|muda|D02|nada a fazer: pedido fora da norma|nada a fazer: pedido fora da norma|n\u00e3o se prova: o pedido \u00e9 inv\u00e1lido
        E12|`X-HTTP-Method-Override`|muda|muda|D02|a camada aceita o cabe\u00e7alho|propriedade da skill kraken-rotas-cxf|`GERAL-v-metodo-trocado`
        E13|Verifica\u00e7\u00e3o de sa\u00fade na raiz `/`|muda|muda|D09|`EnderecosDoServidor`, da skill kraken-operacao, se a DUVIDA-02 confirmar|`EnderecosDoServidor`, da skill kraken-operacao, se a DUVIDA-02 confirmar|`GERAL-v-raiz-do-servidor`
        E14|Descri\u00e7\u00e3o da API em `?_wadl`|muda|muda|D09|nada a fazer, ou o XML antigo guardado, conforme a DUVIDA-03|nada a fazer, ou o XML antigo guardado, conforme a DUVIDA-03|`GERAL-v-wadl`
        E15|P\u00e1ginas que n\u00e3o existiam|muda|muda|D02|a camada responde 404 sem corpo; a p\u00e1gina HTML do servidor antigo vira um desvio para a pessoa aceitar|a lista de servi\u00e7os do CXF fica desligada|`GERAL-v-error`, `GERAL-v-services`, `GERAL-v-actuator`
        E16|Endere\u00e7os que o pr\u00f3prio Liberty publica|muda|muda|D09|`EnderecosDoServidor`, da skill kraken-operacao, com o corpo da grava\u00e7\u00e3o|`EnderecosDoServidor`, da skill kraken-operacao, com o corpo da grava\u00e7\u00e3o|-
        E17|`GET` em classe com `@Consumes`|muda|muda|D02|a camada n\u00e3o olha o `Content-Type` de um `GET`|nada a fazer|`*-v-sem-tipo`, casos `*-ok` dos `GET`
        E18|Atalhos do motor antigo na URL|muda|muda|D02|a camada aceita os atalhos|PREENCHER: medir no CXF novo, se algu\u00e9m usa|PREENCHER: caso com `?_type=xml`, se o log de acesso mostrar
        E19|Filtro de pedido em rota que n\u00e3o existe|muda|muda|D08|`HandlerInterceptor`, com `spring.web.resources.add-mappings=false`, j\u00e1 na base|nada a fazer|`GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado`
        E20|Duas rotas que servem para o mesmo endere\u00e7o|muda|muda|D02|a camada escolhe a rota como antes; em empate total, `@Order` no m\u00e9todo que a grava\u00e7\u00e3o mostra|nada a fazer|casos `*-ok` das rotas parecidas
        E21|Acento codificado em ISO-8859-1 na URL|muda|muda|D02|a camada configura o Tomcat|configura\u00e7\u00e3o do Tomcat da skill kraken-rotas-cxf|PREENCHER: caso com `%E7` no endere\u00e7o, se algu\u00e9m manda
        E22|Classe que o servidor antigo n\u00e3o usa|muda|muda|D02|n\u00e3o levar a classe: o invent\u00e1rio mostra quais s\u00e3o|n\u00e3o levar a classe: o invent\u00e1rio mostra quais s\u00e3o|PREENCHER: chamada \u00e0 rota fora da lista, que hoje d\u00e1 404, e caso com o erro que o tratador fora da lista pegaria
        E23|Classe de biblioteca que o servidor usa sozinho|muda|muda|D06|||PREENCHER: chamada \u00e0 rota da biblioteca, caso com o cabe\u00e7alho que o filtro dela p\u00f5e e caso com o erro que o tratador dela pega
        E24|Caminho lido por filtro ou servlet|muda|muda|D08|a camada entrega `getServletPath` e `getPathInfo` como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com um caminho que o filtro libera e caso com um que ele barra
        E25|Come\u00e7o do endere\u00e7o escrito de outro jeito|muda|muda|D08|a camada responde 404 como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|n\u00e3o se prova na compara\u00e7\u00e3o, a n\u00e3o ser com um caso escrito \u00e0 m\u00e3o
        E26|Cookie lido por `getCookies()`|muda|muda|D08|a camada l\u00ea os cookies como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com o cookie como o consumidor manda hoje
        E27|Arquivo de `src/main/webapp`|muda|muda|D02|copiar os arquivos, menos `WEB-INF` e `META-INF`, para `src/main/resources/webapp`: a camada entrega como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`GERAL-v-arquivo-*`
        E28|Recurso pedido ao servidor|muda|muda|D09|`server.servlet.context-parameters.NOME` para o par\u00e2metro; arquivo lido do classpath|`server.servlet.context-parameters.NOME` para o par\u00e2metro; arquivo lido do classpath|casos `*-ok` das rotas que usam o valor ou o arquivo
        E29|Verbo que o servlet n\u00e3o trata|muda|muda|D02|nada a fazer: a chamada falha nos dois|nada a fazer: a chamada falha nos dois|n\u00e3o se prova, a n\u00e3o ser que algu\u00e9m chame esse verbo
        E30|Par\u00e2metro e charset lidos por filtro ou servlet|muda|muda|D08|`spring.servlet.encoding.enabled=false`, j\u00e1 na base; a camada l\u00ea os par\u00e2metros como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com acento no par\u00e2metro que o c\u00f3digo l\u00ea, e caso com o par\u00e2metro sem `=`
        E31|Cabe\u00e7alhos do proxy|muda|muda|D09|a camada obedece aos mesmos cabe\u00e7alhos, menos ao `$WSRU`|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-proxy`, `GERAL-v-proxy`
        E32|Formul\u00e1rio lido pelo `HttpServletRequest` da rota|muda|muda|D02|a camada entrega \u00e0 rota um pedido que responde como antes; pe\u00e7a o `HttpServletRequest` como par\u00e2metro do m\u00e9todo|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com o campo que a rota l\u00ea pelo `getParameter`
        E33|Filtro que embrulha o pedido|muda|muda|D08|a camada l\u00ea o pedido pelos mesmos m\u00e9todos; leve o embrulho do filtro como est\u00e1|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso com o texto ou o cabe\u00e7alho que o filtro troca
        E34|Filtro do JAX-RS que muda o pedido|muda|muda|D08|pe\u00e7as `CabecalhoDoPedido`, `CorpoDoPedido` e `AntesDaEscolha`, da camada|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso em que a resposta mostra o que o filtro p\u00f4s ou leu
        F1|M\u00e9todo que devolve nulo|igual|muda|D02|a camada responde 204|nada a fazer|PREENCHER: caso que faz o m\u00e9todo devolver nulo
        F2|M\u00e9todo `void`|igual|muda|D02|a camada responde 204|nada a fazer|casos `*-ok` da rota
        F3|Cabe\u00e7alho `Location`|igual|muda|D02|a camada completa o endere\u00e7o do `Location`|nada a fazer|casos `*-ok` da rota
        F4|`Location` atr\u00e1s de proxy|muda|muda|D09|`server.request.header.forwarded.strategy=none`, j\u00e1 na base; a camada obedece ao `X-Forwarded-Proto`|PREENCHER: a propriedade resolve o nome e a porta; o `https` precisa ser conferido com o caso|`*-v-proxy`, `GERAL-v-proxy`
        F5|Resposta em `text/plain`|igual|muda|D02|a camada n\u00e3o acrescenta charset|nada a fazer|casos `*-ok` da rota
        F6|Corpo dos erros 400, 404, 405, 406, 409 e 415|igual|muda|D04|a camada entrega o erro ao tratador do servi\u00e7o, como antes; sem tratador, responde sem corpo|nada a fazer|`GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado`, `*-v-accept-xml`, `*-v-tipo-texto`
        F7|Erro que ningu\u00e9m tratou|muda|muda|D04|status 500 sem corpo; a p\u00e1gina de erro do servidor antigo vira um desvio para a pessoa aceitar|status 500 sem corpo; a p\u00e1gina de erro do servidor antigo vira um desvio para a pessoa aceitar|PREENCHER: caso que provoca o erro
        F8|`Accept` malformado, como `json`|igual|muda|D02|a camada trata o `Accept` malformado como `*/*`|nada a fazer|`GERAL-v-accept-malformado`
        F9|Cabe\u00e7alho `Accept` nas respostas 406 e 415|igual|muda|D02|a camada n\u00e3o devolve o cabe\u00e7alho|nada a fazer|`GERAL-v-accept-xml`
        F10|Cabe\u00e7alho `Allow` em 405, `OPTIONS` e em caminho que n\u00e3o existe|igual|muda|D02|a camada monta o `Allow` como antes|nada a fazer|`GERAL-v-options`, `GERAL-v-metodo-errado`
        F11|Texto padr\u00e3o das valida\u00e7\u00f5es|muda|muda|D04|textos do motor antigo em `ValidationMessages.properties`, da skill kraken-base-spring|textos do motor antigo em `ValidationMessages.properties`, da skill kraken-base-spring|PREENCHER: caso que viola cada regra com texto padr\u00e3o
        F12|`X-Powered-By` e `Content-Language`|muda|muda|D02|`compatibilidade.idioma` devolve o `Content-Language`; o `X-Powered-By` s\u00f3 volta se algu\u00e9m depender dele|`compatibilidade.idioma` devolve o `Content-Language`; o `X-Powered-By` s\u00f3 volta se algu\u00e9m depender dele|todos os casos
        F13|Texto ao lado do status|muda|muda|D02|nada a fazer: pela norma, quem chama ignora o texto ao lado do status|nada a fazer: pela norma, quem chama ignora o texto ao lado do status|n\u00e3o se prova
        F14|Tamanho do corpo|igual|muda|D02|a camada informa o tamanho ou manda em peda\u00e7os, como o servidor antigo|nada a fazer|linha `transporte` nos pontos de aten\u00e7\u00e3o da compara\u00e7\u00e3o
        F15|Conex\u00e3o parada|muda|muda|D09|`server.tomcat.keep-alive-timeout=30s`, j\u00e1 na base|`server.tomcat.keep-alive-timeout=30s`, j\u00e1 na base|n\u00e3o se prova na compara\u00e7\u00e3o
        F16|Presen\u00e7a do Spring Security|muda|muda|D08|||PREENCHER: caso sem credencial e caso sem o papel exigido
        F17|`Content-Disposition` que ningu\u00e9m pediu|igual|muda|D02|a camada n\u00e3o deixa o cabe\u00e7alho sair|nada a fazer|`*-v-ponto-*`
        F18|`Accept` com charset ISO-8859-1|igual|muda|D02|a camada ignora o charset do `Accept`|nada a fazer|`GERAL-v-accept-charset`
        F19|Caminho do campo no erro de valida\u00e7\u00e3o|muda|muda|D04|`ErrosComoAntes.caminho(violacao)`, da camada, devolve o caminho antigo, com `arg0`|compilar sem `-parameters`|PREENCHER: caso que viola uma regra em um campo do corpo
        F20|`Accept` vazio|igual|muda|D02|a camada recusa o `Accept` vazio, como antes|nada a fazer|PREENCHER: caso com `Accept` vazio, se algu\u00e9m manda
        F21|Tratador geral que pega os erros do framework|muda|muda|D04|ler o erro com `ErrosComoAntes`, da camada|nada a fazer|`GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado`, `*-v-json-quebrado`
        F22|Erro que j\u00e1 leva a resposta pronta|muda|muda|D04|`throw new RespostaPronta(resposta)`, da camada; nas filhas, com `.daClasse(...)`|nada a fazer|PREENCHER: caso que provoca cada erro com resposta pronta
        F23|Dois tratadores que servem para o mesmo erro|muda|muda|D04|a camada escolhe o tratador do tipo mais pr\u00f3ximo|nada a fazer|PREENCHER: caso que provoca cada erro com tratador
        F24|Erro dentro de outro erro|muda|muda|D04|a camada n\u00e3o olha a causa do erro|nada a fazer|PREENCHER: caso que provoca o erro embrulhado
        F25|Erro de valida\u00e7\u00e3o com tratador geral|muda|muda|D04|a camada responde sem corpo quando n\u00e3o h\u00e1 tratador de valida\u00e7\u00e3o|nada a fazer|PREENCHER: caso que viola uma regra
        F26|`ETag` e `Last-Modified`|muda|muda|D02|a camada n\u00e3o responde 304 sozinha|nada a fazer|PREENCHER: caso com `If-None-Match` igual ao `ETag` gravado
        F27|Resposta que grava cookie|muda|muda|D02|a camada acrescenta os dois cabe\u00e7alhos; o texto do `Set-Cookie` \u00e9 escrito \u00e0 m\u00e3o|acrescentar os dois cabe\u00e7alhos em um filtro|casos `*-ok` da rota que grava cookie
        F28|M\u00e9todo sem `@Produces`|muda|muda|D02|a camada escolhe o tipo como antes|nada a fazer|casos `*-ok` da rota
        F29|Cabe\u00e7alho de resposta com dois valores|muda|muda|D02|a camada junta os valores em uma linha|nada a fazer|casos `*-ok` da rota
        F30|Erro com objeto em rota de texto|muda|muda|D04|a camada responde 500, como antes|nada a fazer|PREENCHER: caso que provoca o erro na rota de texto
        F31|Conex\u00e3o depois de um erro|muda|muda|D09|nada a fazer: manter a conex\u00e3o aberta \u00e9 o padr\u00e3o do HTTP 1.1|nada a fazer: manter a conex\u00e3o aberta \u00e9 o padr\u00e3o do HTTP 1.1|n\u00e3o se prova
        F32|Cabe\u00e7alho posto por filtro de resposta|muda|muda|D08|`FiltroDeResposta`, da camada|nada a fazer|`GERAL-v-rota-inexistente` e casos `*-ok` de todas as rotas
        F33|Senha conferida pelo servidor|muda|muda|D08|pe\u00e7as da skill kraken-seguranca, com uma linha para cada regra do `web.xml`|pe\u00e7as da skill kraken-seguranca, com uma linha para cada regra do `web.xml`|PREENCHER: em uma rota protegida, casos com usu\u00e1rio certo, sem o papel, com senha errada e sem senha
        F34|Papel e verbo trocado|muda|muda|D08|`verboTrocadoPassa()` ou `verboTrocadoConfere()`, conforme a resposta da pessoa|`verboTrocadoPassa()` ou `verboTrocadoConfere()`, conforme a resposta da pessoa|PREENCHER: caso com `X-HTTP-Method-Override` em rota com regra que cita verbo
        F35|Cookie de sess\u00e3o do servidor|muda|muda|D08|nada a fazer: o cookie n\u00e3o existe no servi\u00e7o novo, e isso \u00e9 um desvio para a pessoa aceitar depois de contar quem usa|nada a fazer: o cookie n\u00e3o existe no servi\u00e7o novo, e isso \u00e9 um desvio para a pessoa aceitar depois de contar quem usa|PREENCHER: caso com usu\u00e1rio e senha certos
        F36|Servidor que aparece no `Location`|muda|muda|D02|nada a fazer: o endere\u00e7o passa a trazer o nome que o consumidor chamou. Escrever em `duvidas.md` a pergunta: qual nome aparece no `Location` em produ\u00e7\u00e3o?|nada a fazer|casos `*-ok` das rotas com `Location` ou `Link`
        F37|Endere\u00e7o e cabe\u00e7alho montados pelas classes do JAX-RS|muda|muda|D02|`EnderecoDoPedido`, da camada, no lugar do `UriInfo`; nos outros cabe\u00e7alhos, o texto copiado da grava\u00e7\u00e3o|nada a fazer|casos `*-ok` das rotas com esses cabe\u00e7alhos
        F38|Cabe\u00e7alhos da resposta com mais de 8 KB|muda|muda|D02|`server.tomcat.max-http-response-header-size=64KB`, j\u00e1 na base|`server.tomcat.max-http-response-header-size=64KB`, j\u00e1 na base|n\u00e3o se prova na compara\u00e7\u00e3o, a n\u00e3o ser em rota que devolve a consulta no `Link`
        F39|Condi\u00e7\u00e3o do pedido conferida pelo c\u00f3digo|muda|muda|D02|trocar por `CondicaoDoPedido.conferir`, da camada|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: casos com `If-Match` e com `If-None-Match`, iguais e diferentes do valor de agora
        F40|Erro mandado com `sendError`|muda|muda|D04|a camada escreve o mesmo corpo|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso que o filtro ou o servlet barra
        F41|P\u00e1gina de erro do `web.xml`|muda|muda|D04|`ErrorPageRegistrar` com as mesmas p\u00e1ginas, que ficam em `src/main/resources/webapp`|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso que provoca cada p\u00e1gina
        F42|Redirecionamento com `sendRedirect`|muda|muda|D02|a camada completa o endere\u00e7o|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso que provoca o redirecionamento
        F43|Tipo e charset escritos fora da rota|muda|muda|D02|a camada escreve o tipo e o charset como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|casos `*-ok` do servlet e caso que o filtro responde
        F44|Cookie gravado com `addCookie`|muda|muda|D02|a camada escreve o cookie como antes|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso que grava o cookie
        F45|Rota que recebe `HttpServletResponse`|muda|muda|D02|receber `HttpServletResponse` como par\u00e2metro do m\u00e9todo; a camada segue a regra antiga|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|casos `*-ok` da rota e caso com o erro que ela trata
        F46|Sess\u00e3o HTTP|muda|muda|D09|`server.servlet.session.cookie.path=/`, `server.servlet.session.tracking-modes=cookie` e, se o `web.xml` diz o tempo, `server.servlet.session.timeout`|`server.servlet.session.cookie.path=/`, `server.servlet.session.tracking-modes=cookie` e, se o `web.xml` diz o tempo, `server.servlet.session.timeout`|PREENCHER: caso que cria a sess\u00e3o
        F47|Filtro do JAX-RS que troca corpo, tipo ou status da resposta|muda|muda|D08|`FiltroDeResposta`, da camada: `trocar` para corpo e tipo, `aoResponder` para status e cabe\u00e7alho|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|casos `*-ok` de todas as rotas, `GERAL-v-rota-inexistente` e `GERAL-v-metodo-errado`
        G1|Moeda em portugu\u00eas|muda|muda|D10|`FormatosComoAntes.moeda(idioma)`, da skill kraken-java25|`FormatosComoAntes.moeda(idioma)`, da skill kraken-java25|PREENCHER: caso com valor em reais na resposta
        G2|Data e hora em formato pronto ou com nome de m\u00eas|muda|muda|D10|`FormatosComoAntes`, da skill kraken-java25, com o m\u00e9todo que tem o nome da chamada antiga|`FormatosComoAntes`, da skill kraken-java25, com o m\u00e9todo que tem o nome da chamada antiga|PREENCHER: caso com essa data na resposta
        G3|Texto convertido sem dizer o charset|muda|muda|D10|charset escrito no c\u00f3digo, igual ao do Ambiente da grava\u00e7\u00e3o|charset escrito no c\u00f3digo, igual ao do Ambiente da grava\u00e7\u00e3o|PREENCHER: caso com acento
        G4|`double` e `float` viram texto|muda|muda|D10|nada a fazer para valor de dinheiro comum; valor acima de 10 milh\u00f5es pede um caso|nada a fazer para valor de dinheiro comum; valor acima de 10 milh\u00f5es pede um caso|PREENCHER: caso com o maior valor que o servi\u00e7o devolve
        G5|`Math.pow` em conta de parcela|muda|muda|D10|`StrictMath` no lugar de `Math`, e o mesmo arredondamento|`StrictMath` no lugar de `Math`, e o mesmo arredondamento|PREENCHER: caso com a conta e o valor gravado
        G6|`BigDecimal` dividido com `MathContext.DECIMAL64` no Java da IBM|muda|muda|D10|||PREENCHER: caso com divis\u00e3o exata e valor grande
        G7|Hor\u00e1rio de ver\u00e3o que n\u00e3o existe mais|muda|muda|D10|||PREENCHER: caso com data entre novembro e fevereiro
        G8|Partes que sa\u00edram do Java|muda|muda|D06|depend\u00eancias `jakarta` da skill kraken-base-spring|depend\u00eancias `jakarta` da skill kraken-base-spring|`mvn package` termina sem erro
        G9|Lib antiga que l\u00ea classes internas do Java|muda|muda|D06|||PREENCHER: caso que passa por essa biblioteca
        G10|TLS com `TLS_RSA_*`|muda|muda|D10|||fora do contrato: lista de su\u00edtes que o balanceador e os vizinhos aceitam
        G11|Op\u00e7\u00f5es da JVM|muda|muda|D09|`jvm.options` revisto com a skill kraken-operacao|`jvm.options` revisto com a skill kraken-operacao|o servi\u00e7o sobe com as op\u00e7\u00f5es novas
        G12|Nome do fuso em `Date.toString()`|muda|muda|D10|`FormatosComoAntes.dataComoToString()`, da skill kraken-java25|`FormatosComoAntes.dataComoToString()`, da skill kraken-java25|PREENCHER: caso com esse texto na resposta
        G13|TLS 1.0 e 1.1|muda|muda|D10|||fora do contrato: a vers\u00e3o do Java 8 em Ambiente da grava\u00e7\u00e3o e o log de TLS do balanceador
        G14|Texto da exce\u00e7\u00e3o na resposta|muda|muda|D10|op\u00e7\u00e3o `-XX:-ShowCodeDetailsInExceptionMessages`, da skill kraken-operacao; nos outros erros, o texto da grava\u00e7\u00e3o no tratador|op\u00e7\u00e3o `-XX:-ShowCodeDetailsInExceptionMessages`, da skill kraken-operacao; nos outros erros, o texto da grava\u00e7\u00e3o no tratador|PREENCHER: caso que provoca cada erro cujo texto vai na resposta
        G15|Express\u00e3o regular com borda de palavra e acento|muda|muda|D10|a troca est\u00e1 na skill kraken-java25, c\u00f3digo G15|a troca est\u00e1 na skill kraken-java25, c\u00f3digo G15|PREENCHER: caso com palavra acentuada no campo que a express\u00e3o olha
        G16|Conta que deu `NaN`|muda|muda|D10|`FormatosComoAntes.numero`, da skill kraken-java25|`FormatosComoAntes.numero`, da skill kraken-java25|PREENCHER: caso em que a conta divide por zero, se existe
        G17|Data em texto que o Java 8 recusava|muda|muda|D10|se a grava\u00e7\u00e3o mostra o erro, conferir o texto antes de ler|se a grava\u00e7\u00e3o mostra o erro, conferir o texto antes de ler|PREENCHER: caso com a data em um formato que hoje d\u00e1 erro
        G18|`Accept` das chamadas feitas pelo servi\u00e7o|muda|muda|D07|escrever o cabe\u00e7alho `Accept` antigo na chamada|escrever o cabe\u00e7alho `Accept` antigo na chamada|compara\u00e7\u00e3o com o espi\u00e3o, que mostra o pedido que sai
        G19|Tipo do arquivo pelo nome|muda|muda|D10|escrever no c\u00f3digo o tipo que a grava\u00e7\u00e3o mostra|escrever no c\u00f3digo o tipo que a grava\u00e7\u00e3o mostra|PREENCHER: caso com um arquivo de cada extens\u00e3o que a rota devolve
        G20|XML escrito com recuo|muda|muda|D10|propriedade `{http://xml.apache.org/xslt}indent-amount` com `0`; no Java da IBM, tirar tamb\u00e9m a quebra depois da declara\u00e7\u00e3o e a do fim|propriedade `{http://xml.apache.org/xslt}indent-amount` com `0`; no Java da IBM, tirar tamb\u00e9m a quebra depois da declara\u00e7\u00e3o e a do fim|PREENCHER: caso que mostra o XML, ou o pedido que sai para o outro sistema
        G21|Ordem de `Properties`, e de mapa com chave `BigDecimal` ou `BigInteger`|muda|muda|D10|lista fixa das chaves, na ordem da grava\u00e7\u00e3o|lista fixa das chaves, na ordem da grava\u00e7\u00e3o|casos `*-ok` da rota que devolve a lista
        G22|Arquivo de mensagens em UTF-8|muda|muda|D10|op\u00e7\u00e3o `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1`, se a grava\u00e7\u00e3o mostra o texto torto|op\u00e7\u00e3o `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1`, se a grava\u00e7\u00e3o mostra o texto torto|PREENCHER: caso que devolve uma mensagem com acento
        G23|XML montado com `Transformer` ou `XMLStreamWriter`, no Java da IBM|muda|muda|D10|`documento.setXmlStandalone(true)` antes do `transform`, ou `writeStartDocument("UTF-8", "1.0")`|`documento.setXmlStandalone(true)` antes do `transform`, ou `writeStartDocument("UTF-8", "1.0")`|PREENCHER: caso que mostra o XML, ou o pedido que sai para o outro sistema
        G24|Texto em base64 aberto pelo c\u00f3digo, como um token pr\u00f3prio que chega no pedido|muda|muda|D10|manter o mesmo leitor de base64; no lugar do `BASE64Decoder`, `Base64ComoAntes`, da skill kraken-java25; charset escrito no c\u00f3digo|manter o mesmo leitor de base64; no lugar do `BASE64Decoder`, `Base64ComoAntes`, da skill kraken-java25; charset escrito no c\u00f3digo|PREENCHER: casos com token inventado: um que muda cada campo, um sem cada campo que pode faltar, um com acento, um cortado e um ileg\u00edvel; se o token segue para outro sistema, a chamada no espi\u00e3o, com `-v-vizinho-401`
        H1|Classe injetada sem escopo declarado|muda|muda|D05|||rodada de chamadas ao mesmo tempo
        H2|EJB `@Stateless` com dado em campo|muda|muda|D05|||rodada de chamadas ao mesmo tempo
        H3|EJB `@Singleton` atende um por vez|muda|muda|D05|trava com `ReentrantLock` nos m\u00e9todos que mudam estado|trava com `ReentrantLock` nos m\u00e9todos que mudam estado|rodada de chamadas ao mesmo tempo; PREENCHER: caso de regra que conta ou numera
        H4|Transa\u00e7\u00e3o que o EJB abria sozinho|muda|muda|D05|`@Transactional` na classe|`@Transactional` na classe|PREENCHER: caso que grava, for\u00e7a o erro e l\u00ea de novo
        H5|M\u00e9todo herdado fora da transa\u00e7\u00e3o|muda|muda|D05|`@Transactional` tamb\u00e9m na classe base|`@Transactional` tamb\u00e9m na classe base|PREENCHER: caso que grava pelo m\u00e9todo herdado, for\u00e7a o erro e l\u00ea de novo
        H6|`getConnection()` direto no `DataSource`|muda|muda|D07|||PREENCHER: caso que grava pela conex\u00e3o direta, for\u00e7a o erro e l\u00ea de novo
        H7|Exce\u00e7\u00e3o que sai de um EJB|muda|muda|D05|`@EjbAntigo` e `EjbException`, da skill kraken-integracoes, se o c\u00f3digo trata `EJBException` ou se a grava\u00e7\u00e3o do erro mostra 500|`@EjbAntigo` e `EjbException`, da skill kraken-integracoes, se o c\u00f3digo trata `EJBException` ou se a grava\u00e7\u00e3o do erro mostra 500|PREENCHER: caso que for\u00e7a a exce\u00e7\u00e3o dentro do EJB
        H8|Exce\u00e7\u00e3o verificada n\u00e3o desfaz a grava\u00e7\u00e3o|igual|igual|D05|nada a fazer: n\u00e3o ligar `rollbackFor` nem `ALL_EXCEPTIONS`|nada a fazer: n\u00e3o ligar `rollbackFor` nem `ALL_EXCEPTIONS`|PREENCHER: caso que lan\u00e7a a exce\u00e7\u00e3o verificada e l\u00ea de novo
        H9|Isolamento da transa\u00e7\u00e3o|muda|muda|D07|||PREENCHER: como o isolamento \u00e9 conferido (application.properties e teste de integra\u00e7\u00e3o)
        H10|Quantidade de conex\u00f5es com o banco|muda|muda|D07|||rodada de chamadas ao mesmo tempo; PREENCHER: tempo com o mesmo n\u00famero de conex\u00f5es
        H11|Valor ou `DataSource` buscado por JNDI|muda|muda|D07|valor em `application.properties`, lido com `@Value` ou `@ConfigurationProperties`|valor em `application.properties`, lido com `@Value` ou `@ConfigurationProperties`|todos os casos: o servi\u00e7o sobe e responde
        H12|Objeto criado antes da hora|muda|muda|D05|`@Lazy` na classe e em quem a recebe|`@Lazy` na classe e em quem a recebe|PREENCHER: subir o servi\u00e7o novo com o sistema chamado fora do ar
        H13|Motor do JPA|muda|muda|D07|manter o EclipseLink, com a pe\u00e7a `assets/eclipselink` da skill kraken-integracoes|manter o EclipseLink, com a pe\u00e7a `assets/eclipselink` da skill kraken-integracoes|casos `*-ok` das rotas que leem do banco, e um com coluna `CHAR`
        H14|Interceptador de CDI ou EJB|muda|muda|D05|`@Aspect` com `@Around`, da skill kraken-integracoes|`@Aspect` com `@Around`, da skill kraken-integracoes|casos `*-ok` das rotas que passam pelo interceptador
        H15|Endere\u00e7o de outro sistema, montado pelo cliente do JAX-RS|muda|muda|D07|`AlvoComoAntes`, da camada, no lugar do `WebTarget`|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso gravado com o espi\u00e3o em que o valor do endere\u00e7o tem espa\u00e7o, acento e `%`
        H16|Pedido que o cliente do JAX-RS manda|muda|muda|D07|`ClienteComoAntes` e `ConexaoComoAntes`, da camada|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|PREENCHER: caso gravado com o espi\u00e3o para cada chamada a outro sistema, com e sem corpo
        H17|Erro de outro sistema que chega a quem chama|muda|muda|D07|`ClienteComoAntes`, da camada: `retrieve()` no lugar do objeto pronto e `repassar` no lugar do `Response`|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-vizinho-404` e `*-v-vizinho-500`, com o espi\u00e3o
        H18|Leitura da resposta de outro sistema|muda|muda|D07|`ClienteComoAntes`, da camada|PREENCHER: conferir com o caso, porque n\u00e3o foi medido neste caminho|`*-v-vizinho-vazio`, com o espi\u00e3o
        H19|`POST` mandado duas vezes quando a conex\u00e3o cai|muda|muda|D07|a camada desliga a repeti\u00e7\u00e3o na subida|op\u00e7\u00e3o `-Dsun.net.http.retryPost=false` na subida|fora do contrato: conferir que a op\u00e7\u00e3o aparece na subida, porque o caso gravado n\u00e3o derruba a conex\u00e3o
        """;

    static final Map<String, Object> INV = new LinkedHashMap<>();
    static final Map<String, String> CONSTANTES = new HashMap<>();
    /** Constante com cara de status, como REPETIDO = 409. */
    static final Map<String, String> STATUS_FIXO = new HashMap<>();
    static final Map<String, Tipo> TIPOS = new LinkedHashMap<>();
    static final Map<String, Integer> IMPORTS = new TreeMap<>();
    static final Map<String, List<String>> USOS = new TreeMap<>();
    static final Map<String, List<String>> RISCOS = new TreeMap<>();
    static final Map<String, Set<String>> SINAIS = new HashMap<>();
    /** O que o codigo le do pedido e escreve na resposta, com o lugar. A chave e "tipo nome": le, parametro, escreve, status ou idioma. */
    static final Map<String, Set<String>> CONVERSA = new TreeMap<>();
    static final List<String> AVISOS = new ArrayList<>();
    static final List<String> OUTRAS_ENTRADAS = new ArrayList<>();
    /** Regra de nomes de campo que um ObjectMapper do servico liga, com o lugar. */
    static final Map<String, String> REGRAS_DE_NOMES = new LinkedHashMap<>();
    /** Cada opcao que o servico liga em um ObjectMapper dele. */
    static final Set<String> MAPPERS = new LinkedHashSet<>();
    /** Onde um @JsonFormat manda a data sair em texto sem dizer o padrao: quem escolhe o fuso e a versao do Jackson. */
    static final Set<String> DATA_EM_TEXTO = new LinkedHashSet<>();
    /** Os arquivos de mensagem que o codigo abre com ResourceBundle. O texto vazio e "nao deu para saber qual". */
    static final Set<String> MENSAGENS = new LinkedHashSet<>();
    static final Set<String> INJETADOS = new LinkedHashSet<>();
    static final Map<String, List<String>> CAPTURADAS = new TreeMap<>();
    static final Map<String, Map<String, Object>> SAIDAS = new LinkedHashMap<>();
    static final List<Map<String, Object>> ROTAS_DO_SERVIDOR = new ArrayList<>();
    static String appPath = null;
    /** Um Application do JAX-RS: onde atende e o que publica. Sem lista, publica toda classe que tem o @Path ou o @Provider escrito nela. Medido no Liberty 17.0.0.2. */
    record App(String nome, String endereco, Set<String> lista) { }
    static final List<App> APPS = new ArrayList<>();
    static final Set<String> JARS_DO_WAR = new TreeSet<>();
    /** Os jars do --jars e os guardados no projeto, em WEB-INF/lib. */
    static final List<Path> JARS = new ArrayList<>();
    /** O endereco que o web.xml da a cada Application, que vale no lugar do @ApplicationPath. A chave vazia e a do servlet geral do JAX-RS. */
    static final Map<String, String> MAPEADOS = new LinkedHashMap<>();
    static Path projeto;

    static class Tipo {
        String nome;
        String arquivo;
        /** O jar da biblioteca de onde a classe veio. Null quando e do servico. */
        String jar;
        boolean interfaceJava;
        boolean abstrata;
        boolean aplicacao;
        String enderecoApp;
        /** O Application diz no codigo o que publica, com getClasses, getSingletons ou register. */
        boolean escolhe;
        /** As classes que esta classe cita com .class ou cria com new. */
        Set<String> cita = new LinkedHashSet<>();
        /** Metodo sem verbo e sem @Path, mas com outra anotacao do JAX-RS: as anotacoes do metodo herdado deixam de valer, e a rota some. */
        Set<String> escondem = new LinkedHashSet<>();
        List<String> genericos = new ArrayList<>();
        String path;
        String consome;
        String produz;
        Set<String> supertipos = new LinkedHashSet<>();
        List<String> assinaturas = new ArrayList<>();
        List<Map<String, Object>> metodos = new ArrayList<>();
        Set<String> anotacoes = new LinkedHashSet<>();
        String onde;
        boolean enumeracao;
        boolean fromString;
        boolean valueOf;
        boolean toStringProprio;
        boolean construtorDeTexto;
        List<Campo> campos = new ArrayList<>();
        List<String> valores = new ArrayList<>();
        Map<String, String> leitores = new LinkedHashMap<>();
        Set<String> escritos = new LinkedHashSet<>();
        String pai;
        boolean transacaoManual;
        String posConstrutor;
        int metodosPublicos;
        /** O que o JAX-RS poe em campo, setter ou construtor: vale para toda rota da classe, ou para quem a recebe como @BeanParam. */
        List<Object> parametros = new ArrayList<>();
        String regraDeNomes;

        boolean ejb() {
            return anotacoes.stream().anyMatch(EJBS::contains);
        }

        boolean dados() {
            return !enumeracao && metodos.isEmpty() && path == null && parametros.isEmpty() && (!leitores.isEmpty() || anotacoes.stream().anyMatch(LOMBOK::contains)
                    || campos.stream().anyMatch(Campo::publico));
        }
    }

    record Campo(String nome, String tipo, boolean fixo, boolean publico, boolean criado, Map<String, String> anotacoes, String onde) { }

    static final Set<String> LOMBOK = Set.of("Data", "Getter", "Setter", "Value", "Builder");
    static final Set<String> INJECAO = Set.of("Inject", "EJB", "Resource", "PersistenceContext", "PersistenceUnit", "Context", "Autowired", "Value", "ConfigProperty", "WebServiceRef");
    static final Set<String> UM_POR_CHAMADA = Set.of("RequestScoped", "SessionScoped", "ConversationScoped");
    /** SingletonEjb e o nome que o Leitor da ao javax.ejb.Singleton, para nao confundir com o javax.inject.Singleton. */
    static final Set<String> EJBS = Set.of("Stateless", "Stateful", "SingletonEjb", "MessageDriven");
    static final Set<String> COM_ESCOPO = Set.of("ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped", "Singleton", "SingletonEjb", "Stateless", "Stateful",
            "MessageDriven", "WebServlet", "WebFilter", "WebListener", "Interceptor", "Decorator", "Entity");
    /** Recursos que o proprio Spring tem com outro nome: nao sao busca de valor por JNDI. */
    static final Set<String> CONTEXTOS = Set.of("SessionContext", "EJBContext", "MessageDrivenContext", "UserTransaction", "TimerService", "WebServiceContext", "TransactionSynchronizationRegistry");
    static final Set<String> EXCECOES_DE_EXECUCAO = Set.of("RuntimeException", "IllegalArgumentException", "IllegalStateException", "UnsupportedOperationException", "NullPointerException",
            "ArithmeticException", "IndexOutOfBoundsException", "ValidationException", "WebApplicationException", "PersistenceException");
    static final Set<String> NAO_COMPARTILHA = Set.of("SimpleDateFormat", "DateFormat", "DecimalFormat", "NumberFormat", "Calendar", "GregorianCalendar", "StringBuilder",
            "StringBuffer", "MessageDigest", "Mac", "Cipher", "Matcher", "Scanner", "DocumentBuilder", "Marshaller", "Unmarshaller");
    static final Set<String> COLECOES = Set.of("List", "ArrayList", "LinkedList", "Set", "HashSet", "LinkedHashSet", "TreeSet", "Map", "HashMap", "LinkedHashMap", "TreeMap", "Collection");
    static final Set<String> NUMEROS = Set.of("int", "long", "short", "byte", "double", "float", "Integer", "Long", "Short", "Byte", "Double", "Float", "BigDecimal", "BigInteger");
    static final Set<String> PRIMITIVOS = Set.of("int", "long", "short", "byte", "double", "float", "boolean", "char");
    static final Set<String> REGRAS = Set.of("NotNull", "NotEmpty", "NotBlank", "Size", "Min", "Max", "Pattern", "Email", "Digits", "DecimalMin", "DecimalMax", "Past", "Future",
            "PastOrPresent", "FutureOrPresent", "Positive", "PositiveOrZero", "Negative", "NegativeOrZero", "AssertTrue", "AssertFalse", "Null", "Length", "Range");

    static void conversa(String tipo, String nome, String onde) {
        if (nome != null && !nome.isBlank()) {
            CONVERSA.computeIfAbsent(tipo + " " + nome.trim(), k -> new LinkedHashSet<>()).add(onde);
        }
    }

    static void sinal(String codigo, String onde) {
        SINAIS.computeIfAbsent(codigo, k -> new LinkedHashSet<>()).add(onde);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        telaSemAcento();
        Map<String, String> op = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (!args[i].startsWith("--") || i + 1 >= args.length || !Set.of("projeto", "contexto", "jars", "pasta").contains(args[i].substring(2))) {
                System.out.print(AJUDA);
                System.exit(Set.of("ajuda", "--ajuda", "--help", "-h").contains(args[i]) ? 0 : 2);
            }
            op.put(args[i].substring(2), args[i + 1]);
        }
        projeto = Path.of(op.getOrDefault("projeto", ".")).toAbsolutePath().normalize();
        Path pasta = Path.of(op.getOrDefault("pasta", "openspec/changes/migrar-java25"));
        if (!Files.isDirectory(projeto)) {
            System.out.println("ERRO: a pasta do projeto n\u00e3o existe: " + projeto);
            System.exit(2);
        }
        List<Path> arquivos = listar(projeto);
        List<Path> fontes = arquivos.stream().filter(p -> p.toString().endsWith(".java"))
                .filter(p -> !rel(p).contains("src/test/")).collect(Collectors.toList());
        acharJars(op.get("jars"), arquivos);
        lerJava(fontes, pasta.resolve("constantes.json"));
        Map<String, Object> config = lerConfiguracao(arquivos);
        String contexto = op.getOrDefault("contexto", (String) config.get("contexto"));
        if (contexto == null) {
            AVISOS.add("Raiz do contexto n\u00e3o encontrada. Rode de novo com --contexto, porque ela faz parte da URL que o consumidor chama.");
            contexto = "";
        }
        aplicacoes();
        jsonDoServidor = motorDeJson(config).startsWith("do servidor");
        motorDeRotas(config);
        motorDeJpa(arquivos, config);
        List<Map<String, Object>> rotas = rotas(contexto);
        rotas.addAll(extras(pasta.resolve("rotas-extra.json")));
        ROTAS_DO_SERVIDOR.stream().filter(n -> rotas.stream().noneMatch(r -> r.get("verbo").equals("GET") && r.get("caminho").equals(n.get("caminho")))).forEach(rotas::add);
        List<String> sumiram = numerar(rotas, pasta.resolve("inventario.json"));
        avisarSemDono(rotas);
        avisarOutrasEntradas(arquivos);
        if (op.containsKey("jars") || !JARS.isEmpty()) {
            INV.put("jars", jars());
        }
        List<Map<String, Object>> sinais = sinais(rotas, config, arquivos);

        INV.put("projeto", projeto.getFileName().toString());
        INV.put("contexto", contexto);
        INV.put("applicationPath", appPath == null ? "" : appPath);
        if (APPS.size() > 1 || APPS.get(0).lista() != null) {
            INV.put("aplicacoes", APPS.stream().map(a -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("classe", a.nome());
                m.put("endereco", a.endereco());
                m.put("publica", a.lista() == null ? "toda classe com @Path ou @Provider" : a.lista().stream().filter(Inventario::doJaxrs).collect(Collectors.toList()));
                return m;
            }).collect(Collectors.toList()));
        }
        INV.put("rotas", rotas);
        INV.put("sinais", sinais);
        idiomas(arquivos);
        INV.put("conversa", CONVERSA.entrySet().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tipo", e.getKey().split(" ", 2)[0]);
            m.put("nome", e.getKey().split(" ", 2)[1]);
            m.put("onde", new ArrayList<>(e.getValue()));
            return m;
        }).collect(Collectors.toList()));
        INV.put("saidas", new ArrayList<>(SAIDAS.values()));
        INV.put("extensoesJaxrs", extensoes());
        INV.put("configuracao", config);
        INV.put("imports", new LinkedHashMap<>(IMPORTS));
        INV.put("anotacoes", USOS);
        INV.put("riscos", RISCOS);
        INV.put("avisos", AVISOS);
        if (!APELIDOS.isEmpty()) {
            INV.replaceAll((k, v) -> semApelidos(v));
            AVISOS.replaceAll(a -> (String) semApelidos(a));
        }
        gravar(pasta.resolve("inventario.json"), json(INV, 0) + "\n");
        gravar(pasta.resolve("inventario.md"), relatorio((List<Map<String, Object>>) INV.get("rotas")));
        System.out.println("Rotas: " + rotas.size() + ". Arquivos Java: " + fontes.size() + ". Avisos: " + AVISOS.size() + ". Sinais: "
                + sinais.stream().map(x -> String.valueOf(x.get("codigo"))).collect(Collectors.joining(", ")) + ".");
        AVISOS.forEach(a -> System.out.println("AVISO: " + a));
        sumiram.forEach(r -> System.out.println("SUMIU: " + r + " estava no invent\u00e1rio anterior. Se foi engano da leitura, declare em rotas-extra.json."));
        System.out.println("Invent\u00e1rio em " + pasta.resolve("inventario.md") + " e " + pasta.resolve("inventario.json"));
    }

    /** O console do Windows costuma trocar os acentos. Na tela saem sem acento; nos arquivos, com acento. */
    static void telaSemAcento() {
        if (!System.getProperty("os.name", "").startsWith("Windows") && !Boolean.getBoolean("kraken.semAcento")) {
            return;
        }
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true) {
            @Override
            public void print(String s) {
                super.print(Normalizer.normalize(String.valueOf(s), Normalizer.Form.NFD).replaceAll("\\p{M}", ""));
            }

            @Override
            public void println(String s) {
                print(s + System.lineSeparator());
            }
        });
    }

    /** Rotas escritas a mao, para o que a leitura do codigo nao ve: servlet, sub-recurso, registro por codigo, rota de biblioteca. */
    static List<Map<String, Object>> extras(Path arq) throws IOException {
        List<Map<String, Object>> l = new ArrayList<>();
        if (!Files.exists(arq)) {
            return l;
        }
        for (String item : Files.readString(arq).split("\\}")) {
            Map<String, Object> r = new LinkedHashMap<>();
            Matcher m = Pattern.compile("\"(\\w+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(item);
            Map<String, String> v = new HashMap<>();
            while (m.find()) {
                v.put(m.group(1), m.group(2).replace("\\/", "/").replace("\\\"", "\""));
            }
            if (v.isEmpty()) {
                continue;
            }
            List<String> faltam = Stream.of("verbo", "caminho", "onde", "motivo").filter(k -> !v.containsKey(k)).collect(Collectors.toList());
            if (!faltam.isEmpty()) {
                System.out.println("ERRO: uma rota de " + arq + " est\u00e1 sem " + String.join(", ", faltam) + ": " + item.replaceAll("\\s+", " ").replaceFirst("^[\\[, {]+", "")
                        + "\nCada rota precisa das quatro chaves, assim: {\"verbo\": \"GET\", \"caminho\": \"/raiz/saude\", \"onde\": \"web.xml:12\", \"motivo\": \"servlet\"}");
                System.exit(2);
            }
            r.put("verbo", v.get("verbo").toUpperCase());
            r.put("caminho", juntar(v.get("caminho")));
            r.put("classe", "(declarada \u00e0 m\u00e3o: " + v.get("motivo") + ")");
            r.put("metodo", null);
            r.put("consome", null);
            r.put("produz", null);
            r.put("retorno", "");
            r.put("parametros", new ArrayList<>());
            r.put("onde", v.get("onde"));
            l.add(r);
        }
        return l;
    }

    /** Da a cada rota um codigo ROTA-000 que nao muda quando a ferramenta roda de novo. Devolve as que sumiram. */
    static List<String> numerar(List<Map<String, Object>> rotas, Path anterior) throws IOException {
        Map<String, String> codigos = new LinkedHashMap<>();
        if (Files.exists(anterior)) {
            Matcher m = Pattern.compile("\"id\": \"(ROTA-\\d+)\",\\s*\"verbo\": \"(\\w+)\",\\s*\"caminho\": \"((?:[^\"\\\\]|\\\\.)*)\"").matcher(Files.readString(anterior));
            while (m.find()) {
                codigos.put(m.group(2) + " " + m.group(3).replace("\\\\", "\\").replace("\\\"", "\""), m.group(1));
            }
        }
        int ultimo = codigos.values().stream().mapToInt(c -> Integer.parseInt(c.substring(5))).max().orElse(0);
        Set<String> vistas = new LinkedHashSet<>();
        for (Map<String, Object> r : rotas) {
            String chave = r.get("verbo") + " " + r.get("caminho");
            if (!vistas.add(chave)) {
                AVISOS.add("A rota " + chave + " aparece mais de uma vez (" + r.get("onde") + "). O JAX-RS escolhe pelo tipo de m\u00eddia: grave um caso para cada m\u00e9todo.");
            }
            String c = codigos.get(chave);
            if (c == null || rotas.stream().anyMatch(o -> c.equals(o.get("id")))) {
                r.put("id", String.format("ROTA-%03d", ++ultimo));
            } else {
                r.put("id", c);
            }
        }
        rotas.replaceAll(r -> {
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("id", r.get("id"));
            n.putAll(r);
            return n;
        });
        rotas.sort((a, b) -> String.valueOf(a.get("id")).compareTo(String.valueOf(b.get("id"))));
        return codigos.entrySet().stream().filter(e -> !vistas.contains(e.getKey())).map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.toList());
    }

    /** O que responde HTTP sem ser metodo JAX-RS: a ferramenta nao sabe se alguem chama, entao pergunta. */
    static void avisarOutrasEntradas(List<Path> arquivos) {
        List<String> servlets = new ArrayList<>(OUTRAS_ENTRADAS);
        USOS.getOrDefault("WebServlet", List.of()).forEach(o -> servlets.add("@WebServlet em " + o));
        if (!servlets.isEmpty()) {
            AVISOS.add("H\u00e1 entrada HTTP fora do JAX-RS: " + String.join("; ", servlets) + ". Se algu\u00e9m chama, declare em rotas-extra.json.");
        }
        List<String> estaticos = arquivos.stream().map(Inventario::rel).filter(r -> r.contains("src/main/webapp/") && !r.contains("/WEB-INF/") && !r.contains("/META-INF/")).collect(Collectors.toList());
        if (!estaticos.isEmpty()) {
            AVISOS.add("H\u00e1 " + estaticos.size() + " arquivo(s) que o servidor entrega direto de src/main/webapp (" + poucos(estaticos) + "). O jar do Spring Boot n\u00e3o leva essa pasta: copie tudo, menos WEB-INF e META-INF, para src/main/resources/webapp. O sugerir cria um caso para cada um (E27).");
            INV.put("arquivosPublicos", estaticos.stream().map(r -> r.substring(r.indexOf("src/main/webapp/") + 15)).sorted().limit(200).collect(Collectors.toList()));
            List<String> jsps = estaticos.stream().filter(r -> r.matches("(?i).*\\.jsp[xf]?")).collect(Collectors.toList());
            if (!jsps.isEmpty()) {
                AVISOS.add("H\u00e1 " + jsps.size() + " p\u00e1gina(s) JSP (" + poucos(jsps) + "). JSP n\u00e3o roda no jar do Spring Boot, e a camada responde 404 no lugar, para o c\u00f3digo da p\u00e1gina n\u00e3o sair na resposta. "
                        + "A que algu\u00e9m chama vira uma rota que devolve o mesmo HTML. Pergunte \u00e0 pessoa quais s\u00e3o.");
            }
        }
    }

    static void gravar(Path p, String s) throws IOException {
        if (p.toAbsolutePath().getParent() != null) {
            Files.createDirectories(p.toAbsolutePath().getParent());
        }
        Files.writeString(p, s);
    }

    static List<Path> listar(Path raiz) throws IOException {
        List<Path> achados = new ArrayList<>();
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                String n = d.getFileName() == null ? "" : d.getFileName().toString();
                return Set.of("target", "build", ".git", "node_modules", ".idea", "openspec", ".github").contains(n) && !d.equals(raiz)
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                achados.add(f);
                return FileVisitResult.CONTINUE;
            }
        });
        achados.sort(null);
        return achados;
    }

    static String rel(Path p) {
        return projeto.relativize(p.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }

    // -------------------------------------------------------------------- Java

    static void lerJava(List<Path> fontes, Path declaradas) throws IOException {
        if (fontes.isEmpty()) {
            AVISOS.add("Nenhum arquivo Java encontrado fora de src/test.");
            return;
        }
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        if (jc == null) {
            throw new IllegalStateException("Este Java \u00e9 um JRE. Use um JDK.");
        }
        try (StandardJavaFileManager fm = jc.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            JavacTask t = (JavacTask) jc.getTask(null, fm, d -> { }, List.of("-proc:none"), null, fm.getJavaFileObjectsFromPaths(fontes));
            List<CompilationUnitTree> unidades = new ArrayList<>();
            t.parse().forEach(unidades::add);
            unidades.addAll(dasBibliotecas(jc, fm, unidades));
            separarIguais(jc, fm, unidades);
            for (int volta = 0; volta < 3; volta++) {
                unidades.forEach(u -> new Constantes().scan(u, null));
                if (volta == 0) {
                    constantesDeFora(unidades, declaradas);
                }
            }
            avisarSemValor(unidades);
            unidades.forEach(u -> new Leitor(u).scan(u, null));
        }
    }

    // ------------------------------------------- classes com o mesmo nome

    /** Uma classe do projeto: o pacote, o nome com as classes de fora (Pedido.Item) e o apelido que ela ganha se houver outra com o mesmo nome. */
    record Declarada(String pacote, String cadeia, String arquivo, String apelido) {
        String completo() {
            return pacote.isEmpty() ? cadeia : pacote + "." + cadeia;
        }
    }

    /** Apelido e nome completo de cada classe que divide o nome com outra, como v1.ItemResource e v2.ItemResource. */
    static final Map<String, String> APELIDOS = new LinkedHashMap<>();
    static final Map<String, Set<String>> SEM_DONO = new LinkedHashMap<>();
    static final Pattern APELIDO = Pattern.compile("(?:\\w+\\.)*(\\w+__igual\\d+)");

    /**
     * O resto da ferramenta acha uma classe pelo nome simples. Duas classes com o mesmo nome se apagariam, e as rotas de uma delas sumiriam sem aviso.
     * Por isso, quando ha nome repetido, cada uma ganha um apelido no texto lido, e gravar() devolve o nome completo.
     */
    static void separarIguais(JavaCompiler jc, StandardJavaFileManager fm, List<CompilationUnitTree> unidades) throws IOException {
        Map<String, List<Declarada>> todas = new LinkedHashMap<>();
        Map<String, Set<String>> pais = new HashMap<>();
        for (CompilationUnitTree u : unidades) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree c, Void x) {
                    String n = c.getSimpleName().toString();
                    Stream.concat(Stream.ofNullable(c.getExtendsClause()), c.getImplementsClause().stream()).forEach(s -> pais.computeIfAbsent(n, k -> new LinkedHashSet<>()).add(curto(s.toString())));
                    if (!n.isEmpty()) {
                        List<Declarada> l = todas.computeIfAbsent(n, k -> new ArrayList<>());
                        l.add(new Declarada(pacote(u), cadeia(getCurrentPath()), arquivo(u), n + "__igual" + (l.size() + 1)));
                    }
                    return super.visitClass(c, x);
                }
            }.scan(u, null);
        }
        todas.values().removeIf(l -> l.size() < 2);
        if (todas.isEmpty()) {
            return;
        }
        todas.values().forEach(l -> l.forEach(d -> APELIDOS.put(d.apelido, l.stream().filter(o -> o.completo().equals(d.completo())).count() > 1 ? d.completo() + " (" + d.arquivo + ")" : d.completo())));
        List<JavaFileObject> novos = new ArrayList<>();
        List<Integer> lugares = new ArrayList<>();
        for (int i = 0; i < unidades.size(); i++) {
            CompilationUnitTree u = unidades.get(i);
            Apelidador a = new Apelidador(u, todas, pais);
            a.scan(u, null);
            if (!a.trocas.isEmpty()) {
                StringBuilder sb = new StringBuilder(a.texto);
                a.trocas.descendingMap().forEach((pos, t) -> sb.replace(pos, pos + t[0].length(), t[1]));
                novos.add(emMemoria(u.getSourceFile().toUri(), sb));
                lugares.add(i);
            }
        }
        if (!novos.isEmpty()) {
            int k = 0;
            for (CompilationUnitTree u : ((JavacTask) jc.getTask(null, fm, d -> { }, List.of("-proc:none"), null, novos)).parse()) {
                unidades.set(lugares.get(k++), u);
            }
        }
    }

    /** O nome repetido que ninguem resolveu so importa quando aparece em uma rota: nos campos do corpo, em um parametro ou no retorno. */
    static void avisarSemDono(List<Map<String, Object>> rotas) {
        String j = json(rotas, 0);
        SEM_DONO.entrySet().stream().filter(e -> Pattern.compile("(?<![\\w.])" + e.getKey() + "\\b(?!\")|\"" + e.getKey() + "\"").matcher(j).find()).forEach(e ->
                AVISOS.add("H\u00e1 mais de uma classe com o nome " + e.getKey() + ", e n\u00e3o sei qual delas \u00e9 a usada em " + poucos(new ArrayList<>(e.getValue())) + ". Confira \u00e0 m\u00e3o os campos das rotas que passam por ela."));
    }

    /** De onde veio o codigo lido: o caminho no projeto, ou o nome do jar. */
    static String arquivo(CompilationUnitTree u) {
        return jar(u) != null ? jar(u) : rel(Path.of(u.getSourceFile().toUri()));
    }

    /** O jar de onde a classe veio. Null quando e codigo do servico. */
    static String jar(CompilationUnitTree u) {
        URI i = u.getSourceFile().toUri();
        return "lib".equals(i.getScheme()) ? i.getPath().replaceFirst("^/", "").replaceFirst("!/.*", "") : null;
    }

    static JavaFileObject emMemoria(URI onde, CharSequence texto) {
        return new SimpleJavaFileObject(onde, JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignora) {
                return texto;
            }
        };
    }

    static String pacote(CompilationUnitTree u) {
        return u.getPackageName() == null ? "" : u.getPackageName().toString();
    }

    /** O nome da classe do lugar, com as classes de fora na frente. Vazio fora de classe. */
    static String cadeia(TreePath p) {
        String s = "";
        for (TreePath c = p; c != null; c = c.getParentPath()) {
            if (c.getLeaf() instanceof ClassTree k && !k.getSimpleName().toString().isEmpty()) {
                s = s.isEmpty() ? k.getSimpleName().toString() : k.getSimpleName() + "." + s;
            }
        }
        return s;
    }

    /** Acha, em um arquivo, cada lugar em que aparece uma classe de nome repetido, e decide qual delas e, com as regras do Java. */
    static class Apelidador extends TreePathScanner<Void, Void> {
        final CompilationUnitTree u;
        final String texto;
        final String arquivo;
        final Map<String, List<Declarada>> todas;
        final Map<String, Set<String>> pais;
        final TreeMap<Integer, String[]> trocas = new TreeMap<>();
        final Map<String, String> importadas = new HashMap<>();
        final List<String> curingas = new ArrayList<>();

        Apelidador(CompilationUnitTree u, Map<String, List<Declarada>> todas, Map<String, Set<String>> pais) throws IOException {
            this.u = u;
            this.texto = u.getSourceFile().getCharContent(true).toString();
            this.arquivo = arquivo(u);
            this.todas = todas;
            this.pais = pais;
            for (ImportTree i : u.getImports()) {
                String n = i.getQualifiedIdentifier().toString();
                String s = n.substring(n.lastIndexOf('.') + 1);
                if (s.equals("*")) {
                    curingas.add(n.substring(0, n.length() - 2));
                } else if (!i.isStatic()) {
                    importadas.put(s, n);
                }
            }
        }

        /** A classe que o nome aponta naquele lugar, ou null se for de fora do projeto ou se nao der para saber. */
        Declarada dona(String nome, String antes, boolean avisa, Tree onde) {
            List<Declarada> l = todas.get(nome);
            if (!antes.isEmpty()) {
                String inteiro = antes + "." + nome;
                Declarada d = maisPerto(l.stream().filter(o -> o.completo().equals(inteiro)).collect(Collectors.toList()));
                if (d == null) {
                    // Pedido.Item: a classe de fora pode vir de import, do mesmo pacote ou do mesmo arquivo.
                    String fora = antes.contains(".") ? antes.substring(0, antes.indexOf('.')) : antes;
                    String resto = inteiro.substring(fora.length());
                    d = maisPerto(l.stream().filter(o -> o.completo().equals(importadas.getOrDefault(fora, juntaNome(pacote(u), fora)) + resto)).collect(Collectors.toList()));
                    d = d != null ? d : unica(l.stream().filter(o -> ("." + o.completo()).endsWith("." + inteiro)).collect(Collectors.toList()));
                }
                return d;
            }
            for (TreePath c = getCurrentPath(); c != null; c = c.getParentPath()) {
                if (c.getLeaf() instanceof ClassTree) {
                    String aqui = cadeia(c);
                    Declarada d = l.stream().filter(o -> o.arquivo.equals(arquivo) && (o.cadeia.equals(aqui) || o.cadeia.equals(juntaNome(aqui, nome)))).findFirst().orElse(null);
                    d = d != null ? d : herdada(l, nome, List.of(((ClassTree) c.getLeaf()).getSimpleName().toString()), 0);
                    if (d != null) {
                        return d;
                    }
                }
            }
            if (importadas.containsKey(nome)) {
                return maisPerto(l.stream().filter(o -> o.completo().equals(importadas.get(nome))).collect(Collectors.toList()));
            }
            Declarada d = maisPerto(l.stream().filter(o -> o.pacote.equals(pacote(u)) && o.cadeia.equals(nome)).collect(Collectors.toList()));
            d = d != null ? d : maisPerto(l.stream().filter(o -> curingas.contains(o.completo().substring(0, Math.max(0, o.completo().length() - nome.length() - 1)))).collect(Collectors.toList()));
            if (d == null && avisa) {
                SEM_DONO.computeIfAbsent(nome, k -> new LinkedHashSet<>()).add(arquivo + ":" + u.getLineMap().getLineNumber(POS.getStartPosition(u, onde)));
            }
            return d;
        }

        /** A classe declarada dentro de uma superclasse ou de uma interface de quem usa. */
        Declarada herdada(List<Declarada> l, String nome, Collection<String> classes, int nivel) {
            List<String> acima = classes.stream().flatMap(k -> pais.getOrDefault(k, Set.of()).stream()).collect(Collectors.toList());
            Declarada d = acima.stream().flatMap(k -> l.stream().filter(o -> ("." + o.cadeia).endsWith("." + k + "." + nome))).findFirst().orElse(null);
            return d != null || acima.isEmpty() || nivel > 5 ? d : herdada(l, nome, acima, nivel + 1);
        }

        static String juntaNome(String a, String b) {
            return a.isEmpty() ? b : a + "." + b;
        }

        static Declarada unica(List<Declarada> l) {
            return l.size() == 1 ? l.get(0) : null;
        }

        /** O mesmo nome completo em dois modulos: vale o do modulo de quem usa. */
        Declarada maisPerto(List<Declarada> l) {
            return l.stream().max(java.util.Comparator.comparingInt(o -> {
                int i = 0;
                while (i < Math.min(o.arquivo.length(), arquivo.length()) && o.arquivo.charAt(i) == arquivo.charAt(i)) {
                    i++;
                }
                return i;
            })).orElse(null);
        }

        void troca(long pos, String nome, Declarada d) {
            int p = (int) pos;
            boolean inteiro = p >= 0 && texto.startsWith(nome, p) && (p + nome.length() == texto.length() || !Character.isJavaIdentifierPart(texto.charAt(p + nome.length())));
            if (d != null && inteiro) {
                trocas.put(p, new String[] {nome, d.apelido});
            }
        }

        void trocaDepoisDe(Tree modificadores, Tree dono, String expressao, String nome, Declarada d) {
            long ini = Math.max(POS.getEndPosition(u, modificadores), POS.getStartPosition(u, dono));
            Matcher m = Pattern.compile(expressao).matcher(texto);
            if (ini >= 0 && m.find((int) ini)) {
                troca(m.start(1), nome, d);
            }
        }

        @Override
        public Void visitClass(ClassTree c, Void x) {
            String n = c.getSimpleName().toString();
            if (todas.containsKey(n)) {
                String aqui = cadeia(getCurrentPath());
                Declarada d = todas.get(n).stream().filter(o -> o.arquivo.equals(arquivo) && o.cadeia.equals(aqui)).findFirst().orElse(null);
                trocaDepoisDe(c.getModifiers(), c, "\\b(?:class|interface|enum|record)\\s+(" + n + ")\\b", n, d);
            }
            return super.visitClass(c, x);
        }

        @Override
        public Void visitMethod(MethodTree m, Void x) {
            if (m.getName().contentEquals("<init>") && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree c && todas.containsKey(c.getSimpleName().toString())) {
                String n = c.getSimpleName().toString();
                String aqui = cadeia(getCurrentPath());
                trocaDepoisDe(m.getModifiers(), m, "\\b(" + n + ")\\s*[({]", n, todas.get(n).stream().filter(o -> o.arquivo.equals(arquivo) && o.cadeia.equals(aqui)).findFirst().orElse(null));
            }
            return super.visitMethod(m, x);
        }

        @Override
        public Void visitIdentifier(IdentifierTree i, Void x) {
            String n = i.getName().toString();
            if (todas.containsKey(n)) {
                troca(POS.getStartPosition(u, i), n, dona(n, "", true, i));
            }
            return super.visitIdentifier(i, x);
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree m, Void x) {
            String n = m.getIdentifier().toString();
            String antes = m.getExpression().toString();
            if (todas.containsKey(n) && antes.matches("[\\w.]+")) {
                troca(POS.getEndPosition(u, m) - n.length(), n, dona(n, antes, false, m));
            }
            return super.visitMemberSelect(m, x);
        }
    }

    /** Troca cada apelido pelo nome completo da classe em tudo o que vai para arquivo ou para a tela. */
    static Object semApelidos(Object o) {
        if (o instanceof String s) {
            return APELIDO.matcher(s).replaceAll(m -> Matcher.quoteReplacement(APELIDOS.getOrDefault(m.group(1), m.group())));
        }
        if (o instanceof Map<?, ?> m) {
            Map<Object, Object> n = new LinkedHashMap<>();
            m.forEach((k, v) -> n.put(semApelidos(k), semApelidos(v)));
            return n;
        }
        return o instanceof Collection<?> c ? c.stream().map(Inventario::semApelidos).collect(Collectors.toCollection(ArrayList::new)) : o;
    }

    // ------------------------------------------------- constantes de fora

    static final Set<String> COM_VALOR = Set.of("Path", "ApplicationPath", "PathParam", "QueryParam", "HeaderParam", "FormParam", "CookieParam", "MatrixParam", "DefaultValue", "Consumes", "Produces",
            "JsonProperty", "XmlElement", "XmlAttribute", "XmlRootElement", "SerializedName");

    /**
     * A anotacao pode citar uma constante que nao esta no projeto, como HttpHeaders.AUTHORIZATION ou a de uma biblioteca da empresa.
     * Sem o valor, a rota, o parametro ou o campo ficaria sem nome. O valor vem do JAX-RS, dos jars ou do constantes.json; se nao vier, vira aviso.
     */
    static void constantesDeFora(List<CompilationUnitTree> unidades, Path declaradas) throws IOException {
        if (Files.exists(declaradas)) {
            Matcher m = Pattern.compile("\"([\\w.]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(Files.readString(declaradas));
            while (m.find()) {
                CONSTANTES.put(m.group(1), m.group(2).replace("\\/", "/").replace("\\\"", "\""));
            }
        }
        List<ZipFile> abertos = abrirJars();
        Set<String> doProjeto = declaradasEm(unidades);
        Map<String, Map<String, String>> lidas = new HashMap<>();
        for (CompilationUnitTree u : unidades) {
            new Citadas(u) {
                @Override
                void citada(ExpressionTree e, String chave, List<String> donas, String nome, boolean emAnotacao) {
                    String dona = donas.stream().filter(d -> doProjeto.contains(d) || deBiblioteca(d, nome, abertos, lidas) != null).findFirst().orElse(null);
                    String tinha = CONSTANTES.get(chave);
                    if (dona != null && !doProjeto.contains(dona)) {
                        String valor = deBiblioteca(dona, nome, abertos, lidas);
                        if (tinha != null && !tinha.equals(valor)) {
                            AVISOS.add("H\u00e1 duas constantes " + chave + ", com os valores " + tinha + " e " + valor + ". A usada em " + lugar(e) + " vale " + valor + ": confira o nome no invent\u00e1rio.");
                        }
                        CONSTANTES.put(chave, valor);
                    } else if (dona != null && tinha == null && CONSTANTES.containsKey(curto(dona) + "." + nome)) {
                        CONSTANTES.put(chave, CONSTANTES.get(curto(dona) + "." + nome));
                    }
                }
            }.scan(u, null);
        }
        for (ZipFile z : abertos) {
            z.close();
        }
    }

    /** Depois de tudo lido: a constante de anotacao que continua sem valor. */
    static void avisarSemValor(List<CompilationUnitTree> unidades) {
        Map<String, Set<String>> faltam = new LinkedHashMap<>();
        for (CompilationUnitTree u : unidades) {
            new Citadas(u) {
                @Override
                void citada(ExpressionTree e, String chave, List<String> donas, String nome, boolean emAnotacao) {
                    if (emAnotacao && texto(e, chave.substring(0, chave.lastIndexOf('.'))) == null) {
                        faltam.computeIfAbsent(chave, k -> new LinkedHashSet<>()).add(lugar(e));
                    }
                }
            }.scan(u, null);
        }
        if (!faltam.isEmpty()) {
            AVISOS.add("N\u00e3o sei o valor de " + faltam.size() + " constante(s) que d\u00e3o nome a rota, par\u00e2metro, cabe\u00e7alho ou campo: "
                    + faltam.entrySet().stream().map(e -> e.getKey() + " (" + e.getValue().iterator().next() + (e.getValue().size() > 1 ? " e mais " + (e.getValue().size() - 1) : "") + ")").collect(Collectors.joining(", "))
                    + ". Copie as depend\u00eancias e rode de novo com --jars, ou escreva os valores em constantes.json, na pasta da mudan\u00e7a: {\"" + faltam.keySet().iterator().next() + "\": \"...\"}.");
        }
    }

    /** Percorre as constantes citadas em anotacao que da nome a algo, e as que formam outra constante de texto. */
    abstract static class Citadas extends TreePathScanner<Void, Void> {
        final CompilationUnitTree u;

        Citadas(CompilationUnitTree u) {
            this.u = u;
        }

        /** A chave e Classe.NOME, como em CONSTANTES. As donas sao as classes que podem ter a constante, da mais provavel para a menos. */
        abstract void citada(ExpressionTree e, String chave, List<String> donas, String nome, boolean emAnotacao);

        String lugar(Tree t) {
            return arquivo(u) + ":" + u.getLineMap().getLineNumber(POS.getStartPosition(u, t));
        }

        @Override
        public Void visitAnnotation(AnnotationTree a, Void x) {
            if (COM_VALOR.contains(curto(a.getAnnotationType().toString()))) {
                a.getArguments().forEach(e -> folhas(e, true));
            }
            return null;
        }

        @Override
        public Void visitVariable(VariableTree v, Void x) {
            if (v.getInitializer() != null && v.getType() != null && v.getType().toString().endsWith("String") && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree) {
                folhas(v.getInitializer(), false);
            }
            return super.visitVariable(v, x);
        }

        void folhas(ExpressionTree e, boolean emAnotacao) {
            if (e instanceof AssignmentTree as) {
                folhas(as.getExpression(), emAnotacao);
            } else if (e instanceof BinaryTree b) {
                folhas(b.getLeftOperand(), emAnotacao);
                folhas(b.getRightOperand(), emAnotacao);
            } else if (e instanceof ParenthesizedTree p) {
                folhas(p.getExpression(), emAnotacao);
            } else if (e instanceof NewArrayTree n && n.getInitializers() != null) {
                n.getInitializers().forEach(i -> folhas(i, emAnotacao));
            } else if (e instanceof MemberSelectTree m && m.toString().matches("([\\w.]+\\.)?[A-Z]\\w*\\.(?!class$)\\w+")) {
                String s = m.toString();
                citada(e, s.substring(s.lastIndexOf('.', s.lastIndexOf('.') - 1) + 1), donas(u, s.substring(0, s.lastIndexOf('.'))), m.getIdentifier().toString(), emAnotacao);
            } else if (e instanceof IdentifierTree i) {
                String n = i.getName().toString();
                List<String> donas = new ArrayList<>();
                List<String> comAsterisco = new ArrayList<>();
                for (ImportTree t : u.getImports()) {
                    String s = t.getQualifiedIdentifier().toString();
                    if (t.isStatic() && (s.endsWith("." + n) || s.endsWith(".*"))) {
                        (s.endsWith(".*") ? comAsterisco : donas).add(s.substring(0, s.lastIndexOf('.')));
                    }
                }
                String daqui = "";
                for (TreePath c = getCurrentPath(); c != null; c = c.getParentPath()) {
                    if (c.getLeaf() instanceof ClassTree k && !k.getSimpleName().toString().isEmpty()) {
                        daqui = daqui.isEmpty() ? k.getSimpleName().toString() : daqui;
                        Stream.concat(Stream.ofNullable(k.getExtendsClause()), k.getImplementsClause().stream()).forEach(s -> donas.addAll(donas(u, s.toString().replaceAll("<.*", ""))));
                    }
                }
                donas.addAll(comAsterisco);
                if (!CONSTANTES.containsKey(daqui + "." + n)) {
                    citada(e, daqui + "." + n, donas, n, emAnotacao);
                }
            }
        }
    }

    /** Os nomes completos que uma classe citada pode ter: o do import, o do mesmo pacote e o dos imports com asterisco. */
    static List<String> donas(CompilationUnitTree u, String classe) {
        if (Character.isLowerCase(classe.charAt(0))) {
            return List.of(classe);
        }
        String fora = classe.contains(".") ? classe.substring(0, classe.indexOf('.')) : classe;
        String resto = classe.substring(fora.length());
        List<String> l = new ArrayList<>();
        List<String> curingas = new ArrayList<>();
        for (ImportTree i : u.getImports()) {
            String n = i.getQualifiedIdentifier().toString();
            if (n.endsWith("." + fora) && !i.isStatic()) {
                return List.of(n + resto);
            }
            if (n.endsWith(".*") && !i.isStatic()) {
                curingas.add(n.substring(0, n.length() - 1) + fora + resto);
            }
        }
        l.add(pacote(u).isEmpty() ? classe : pacote(u) + "." + classe);
        l.addAll(curingas);
        return l;
    }

    /** O valor de uma constante de fora do projeto: as do JAX-RS sao conhecidas, e as outras estao na classe compilada, dentro do jar. */
    static String deBiblioteca(String classe, String nome, List<ZipFile> jars, Map<String, Map<String, String>> lidas) {
        String simples = classe.substring(classe.lastIndexOf('.') + 1);
        String conhecida = MIDIAS.get(simples + "." + nome);
        if (conhecida == null && simples.equals("HttpHeaders") && nome.matches("[A-Z]+(_[A-Z]+)*")) {
            // A do JAX-RS, a do Apache e a do Guava seguem a mesma regra: IF_NONE_MATCH e If-None-Match.
            conhecida = CABECALHOS.getOrDefault(nome, Stream.of(nome.split("_")).map(p -> p.charAt(0) + p.substring(1).toLowerCase(Locale.ROOT)).collect(Collectors.joining("-")));
        }
        String valor = lidas.computeIfAbsent(classe, k -> {
            for (ZipFile z : jars) {
                ZipEntry e = z.getEntry(arquivoDaClasse(k));
                if (e != null) {
                    try (InputStream in = z.getInputStream(e)) {
                        return constantesDaClasse(in.readAllBytes());
                    } catch (IOException | RuntimeException x) {
                        return Map.of();
                    }
                }
            }
            return Map.of();
        }).get(nome);
        return valor != null ? valor : conhecida;
    }

    static final Map<String, String> CABECALHOS = Map.of("ETAG", "ETag", "WWW_AUTHENTICATE", "WWW-Authenticate", "CONTENT_ID", "Content-ID", "LAST_EVENT_ID_HEADER", "Last-Event-ID");

    /** A tabela de constantes da classe compilada. A de texto e a de classe guardam o numero de outra; a de classe leva um 7 junto. */
    static Object[] constantes(DataInputStream in) throws IOException {
        Object[] cp = new Object[in.readUnsignedShort()];
        for (int i = 1; i < cp.length; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> cp[i] = in.readUTF();
                case 3 -> cp[i] = in.readInt();
                case 4 -> cp[i] = in.readFloat();
                case 5 -> cp[i++] = in.readLong();
                case 6 -> cp[i++] = in.readDouble();
                case 7 -> cp[i] = new int[] {in.readUnsignedShort(), 7};
                case 8 -> cp[i] = new int[] {in.readUnsignedShort()};
                case 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                case 16, 19, 20 -> in.skipBytes(2);
                case 15 -> in.skipBytes(3);
                default -> throw new IOException("constante desconhecida " + tag);
            }
        }
        return cp;
    }

    /** Os valores que o compilador guarda na classe para cada constante. */
    static Map<String, String> constantesDaClasse(byte[] b) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        in.skipBytes(8);
        Object[] cp = constantes(in);
        in.skipBytes(6);
        in.skipBytes(2 * in.readUnsignedShort());
        Map<String, String> m = new HashMap<>();
        for (int campos = in.readUnsignedShort(); campos > 0; campos--) {
            in.skipBytes(2);
            String nome = (String) cp[in.readUnsignedShort()];
            in.skipBytes(2);
            for (int as = in.readUnsignedShort(); as > 0; as--) {
                String atributo = (String) cp[in.readUnsignedShort()];
                int tamanho = in.readInt();
                if (atributo.equals("ConstantValue")) {
                    Object v = cp[in.readUnsignedShort()];
                    m.put(nome, String.valueOf(v instanceof int[] i ? cp[i[0]] : v));
                } else {
                    in.skipBytes(tamanho);
                }
            }
        }
        return m;
    }

    static class Constantes extends TreePathScanner<Void, Void> {
        @Override
        public Void visitClass(ClassTree c, Void x) {
            if (c.getKind() == Tree.Kind.ANNOTATION_TYPE) {
                for (AnnotationTree a : c.getModifiers().getAnnotations()) {
                    if (curto(a.getAnnotationType().toString()).equals("HttpMethod") && !a.getArguments().isEmpty()) {
                        ExpressionTree e = a.getArguments().get(0);
                        String v = texto(e instanceof AssignmentTree as ? as.getExpression() : e, c.getSimpleName().toString());
                        VERBOS_PROPRIOS.put(c.getSimpleName().toString(), v == null ? c.getSimpleName().toString() : v);
                    }
                }
            }
            return super.visitClass(c, x);
        }

        @Override
        public Void visitVariable(VariableTree v, Void x) {
            if (v.getInitializer() != null && v.getType() != null && v.getType().toString().endsWith("String")
                    && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree c) {
                boolean fixo = c.getKind() == Tree.Kind.INTERFACE || v.getModifiers().getFlags().containsAll(Set.of(Modifier.STATIC, Modifier.FINAL));
                String val = fixo ? texto(v.getInitializer(), c.getSimpleName().toString()) : null;
                if (val != null) {
                    CONSTANTES.put(c.getSimpleName() + "." + v.getName(), val);
                }
            } else if (v.getInitializer() != null && v.getInitializer().toString().matches("[1-5]\\d\\d") && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree c) {
                STATUS_FIXO.put(c.getSimpleName() + "." + v.getName(), v.getInitializer().toString());
            }
            return super.visitVariable(v, x);
        }
    }

    /** Valor de uma expressao de texto: literal, soma de literais ou constante conhecida. Null se nao der para saber. */
    static String texto(Tree e, String classe) {
        if (e instanceof LiteralTree l) {
            return l.getValue() == null ? null : String.valueOf(l.getValue());
        }
        if (e instanceof ParenthesizedTree p) {
            return texto(p.getExpression(), classe);
        }
        if (e instanceof BinaryTree b && b.getKind() == Tree.Kind.PLUS) {
            String a = texto(b.getLeftOperand(), classe);
            String c = texto(b.getRightOperand(), classe);
            return a == null || c == null ? null : a + c;
        }
        if (e instanceof IdentifierTree id) {
            String v = CONSTANTES.get(classe + "." + id.getName());
            if (v != null) {
                return v;
            }
            List<String> iguais = CONSTANTES.entrySet().stream().filter(x -> x.getKey().endsWith("." + id.getName())).map(Map.Entry::getValue).distinct().collect(Collectors.toList());
            return iguais.size() == 1 ? iguais.get(0) : null;
        }
        if (e instanceof MemberSelectTree m) {
            String s = m.toString();
            String curto = s.contains(".") ? s.substring(s.lastIndexOf('.', s.lastIndexOf('.') - 1) + 1) : s;
            String v = CONSTANTES.get(curto);
            return v != null ? v : MIDIAS.get(curto);
        }
        if (e instanceof NewArrayTree n) {
            List<String> vs = new ArrayList<>();
            for (ExpressionTree i : n.getInitializers()) {
                String v = texto(i, classe);
                vs.add(v == null ? i.toString() : v);
            }
            return String.join(", ", vs);
        }
        return null;
    }

    static final Map<String, String> MIDIAS = Stream.of("APPLICATION_JSON application/json", "APPLICATION_XML application/xml", "TEXT_PLAIN text/plain", "TEXT_XML text/xml", "TEXT_HTML text/html",
            "APPLICATION_FORM_URLENCODED application/x-www-form-urlencoded", "MULTIPART_FORM_DATA multipart/form-data", "APPLICATION_OCTET_STREAM application/octet-stream", "WILDCARD */*",
            "APPLICATION_ATOM_XML application/atom+xml", "APPLICATION_XHTML_XML application/xhtml+xml", "APPLICATION_SVG_XML application/svg+xml", "APPLICATION_JSON_PATCH_JSON application/json-patch+json",
            "SERVER_SENT_EVENTS text/event-stream", "CHARSET_PARAMETER charset", "MEDIA_TYPE_WILDCARD *").map(s -> s.split(" ")).collect(Collectors.toMap(p -> "MediaType." + p[0], p -> p[1]));

    /** Os idiomas em que ha mensagem, se o codigo olha o idioma de quem chama: mensagens_en.properties so vale para quem manda Accept-Language. */
    static void idiomas(List<Path> arquivos) {
        if (!CONVERSA.containsKey("le Accept-Language")) {
            return;
        }
        for (Path p : arquivos) {
            Matcher m = Pattern.compile(".+?_([a-z]{2})(_[A-Z]{2})?\\.properties").matcher(p.getFileName().toString());
            if (m.matches() && !rel(p).contains("src/test/")) {
                conversa("idioma", m.group(1), rel(p));
            }
        }
    }

    /** O tipo declarado de cada variavel e de cada metodo do arquivo, para separar a resposta do servico da chamada a outro sistema. */
    static class Declarados extends com.sun.source.util.TreeScanner<Void, Void> {
        final Map<String, Set<String>> tipos = new HashMap<>();

        @Override
        public Void visitVariable(VariableTree v, Void x) {
            if (v.getType() != null) {
                tipos.computeIfAbsent(v.getName().toString(), k -> new HashSet<>()).add(curto(v.getType().toString()));
            }
            return super.visitVariable(v, x);
        }

        @Override
        public Void visitMethod(MethodTree m, Void x) {
            if (m.getReturnType() != null) {
                tipos.computeIfAbsent(m.getName().toString(), k -> new HashSet<>()).add(curto(m.getReturnType().toString()));
            }
            return super.visitMethod(m, x);
        }
    }

    static final Pattern DA_RESPOSTA = Pattern.compile("ResponseBuilder|HttpServletResponse(Wrapper)?|ServletResponse|ContainerResponseContext|ContainerResponse");
    static final Pattern LE_BASE64 = Pattern.compile("(?i)\\w*base64\\w*");
    static final Pattern DO_PEDIDO = Pattern.compile("HttpHeaders|ContainerRequestContext|ContainerRequest|HttpServletRequest(Wrapper)?|ServletRequest|UriInfo|Request");
    /** O pedido e a resposta do proprio servidor, que filtro, servlet, rota e classe de apoio leem sem passar pelo JAX-RS. */
    static final Pattern PEDIDO_DO_SERVLET = Pattern.compile("(Http)?ServletRequest(Wrapper)?");
    static final Pattern RESPOSTA_DO_SERVLET = Pattern.compile("(Http)?ServletResponse(Wrapper)?");
    static final Pattern FILTRO_DO_PEDIDO = Pattern.compile("ContainerRequestContext|ReaderInterceptorContext");
    static final Pattern CLIENTE = Pattern.compile("(.*\\.)?(Client(Builder)?|WebTarget|Invocation|(Invocation\\.)?Builder|(Sync|Async)Invoker)");
    static final Pattern FILTRO_DA_RESPOSTA = Pattern.compile("ContainerResponseContext|WriterInterceptorContext");
    static final Map<String, String> NO_PEDIDO = Map.of("get(ServletPath|PathInfo|PathTranslated)", "E24", "getCookies", "E26", "getParameter\\w*|getReader|[gs]etCharacterEncoding", "E30",
            "isSecure|getScheme|getServer(Name|Port)|getRemote(Addr|Host)|getRequestURL", "E31", "getSession", "F46");
    static final Map<String, String> NA_RESPOSTA = Map.of("sendError", "F40", "sendRedirect", "F42", "setContentType|setCharacterEncoding|getWriter|getOutputStream", "F43", "addCookie", "F44");
    /** Excecao que o Java lanca com texto dele. A do projeto traz o texto do projeto, que nao muda. */
    static final Pattern ERRO_DO_JAVA = Pattern.compile("(.*\\W)?(Throwable|Exception|RuntimeException|NullPointerException|(Array|String)?IndexOutOfBoundsException|NumberFormatException|ClassCastException|IllegalArgumentException"
            + "|IllegalStateException|ArithmeticException|NegativeArraySizeException|NoSuchElementException|DateTimeException|DateTimeParseException|ParseException|SAXException|SAXParseException)(\\W.*)?");
    /** O Java 19 deixou de contar letra com acento na borda de palavra: a barra e o b (ou B) fora de uma barra dobrada. */
    static final Pattern BORDA_DE_PALAVRA = Pattern.compile("(?s)(?:[^\\\\]|\\\\[^bB])*\\\\[bB].*");
    static final Map<String, Set<String>> CONEXOES = new LinkedHashMap<>();
    static final Map<String, Set<String>> LE_PARAMETRO = new LinkedHashMap<>();
    static final Set<String> COM_ACCEPT = new HashSet<>();
    static final Map<String, String> CABECALHO_DO_METODO = Map.ofEntries(Map.entry("links", "Link"), Map.entry("tag", "ETag"), Map.entry("lastModified", "Last-Modified"), Map.entry("location", "Location"),
            Map.entry("created", "Location"), Map.entry("seeOther", "Location"), Map.entry("temporaryRedirect", "Location"), Map.entry("cookie", "Set-Cookie"), Map.entry("addCookie", "Set-Cookie"),
            Map.entry("expires", "Expires"), Map.entry("cacheControl", "Cache-Control"), Map.entry("contentLocation", "Content-Location"), Map.entry("encoding", "Content-Encoding"));
    static final Map<String, Integer> STATUS = new HashMap<>();
    static {
        for (String s : ("OK 200,CREATED 201,ACCEPTED 202,NO_CONTENT 204,RESET_CONTENT 205,PARTIAL_CONTENT 206,MOVED_PERMANENTLY 301,FOUND 302,MOVED_TEMPORARILY 302,SEE_OTHER 303,NOT_MODIFIED 304,TEMPORARY_REDIRECT 307,"
                + "BAD_REQUEST 400,UNAUTHORIZED 401,PAYMENT_REQUIRED 402,FORBIDDEN 403,NOT_FOUND 404,METHOD_NOT_ALLOWED 405,NOT_ACCEPTABLE 406,REQUEST_TIMEOUT 408,CONFLICT 409,GONE 410,LENGTH_REQUIRED 411,"
                + "PRECONDITION_FAILED 412,REQUEST_ENTITY_TOO_LARGE 413,REQUEST_URI_TOO_LONG 414,UNSUPPORTED_MEDIA_TYPE 415,REQUESTED_RANGE_NOT_SATISFIABLE 416,EXPECTATION_FAILED 417,UNPROCESSABLE_ENTITY 422,"
                + "LOCKED 423,TOO_MANY_REQUESTS 429,INTERNAL_SERVER_ERROR 500,NOT_IMPLEMENTED 501,BAD_GATEWAY 502,SERVICE_UNAVAILABLE 503,GATEWAY_TIMEOUT 504,"
                + "BadRequestException 400,NotAuthorizedException 401,ForbiddenException 403,NotFoundException 404,NotAllowedException 405,NotAcceptableException 406,NotSupportedException 415,"
                + "InternalServerErrorException 500,ServiceUnavailableException 503,notModified 304,accepted 202,created 201,seeOther 303,temporaryRedirect 307,serverError 500,notAcceptable 406,noContent 204").split(",")) {
            STATUS.put(s.split(" ")[0], Integer.valueOf(s.split(" ")[1]));
        }
    }

    static class Leitor extends TreePathScanner<Void, Void> {
        final CompilationUnitTree u;
        final Declarados declarados = new Declarados();
        final String arquivo;
        final String jar;
        final boolean importaEjb;
        final boolean importaApplication;
        final boolean importaCliente;

        Leitor(CompilationUnitTree u) {
            this.u = u;
            this.arquivo = arquivo(u);
            this.jar = jar(u);
            declarados.scan(u, null);
            this.importaEjb = u.getImports().stream().map(i -> i.getQualifiedIdentifier().toString()).anyMatch(n -> n.equals("javax.ejb.Singleton") || n.equals("javax.ejb.*"));
            this.importaApplication = u.getImports().stream().map(i -> i.getQualifiedIdentifier().toString()).anyMatch(n -> n.endsWith(".ws.rs.core.Application") || n.endsWith(".ws.rs.core.*"));
            this.importaCliente = u.getImports().stream().anyMatch(i -> i.getQualifiedIdentifier().toString().startsWith("javax.ws.rs.client."));
        }

        String onde(Tree t) {
            if (jar != null) {
                return t instanceof MethodTree m ? jar + " (" + classeAtual() + "." + m.getName() + ")" : t instanceof AnnotationTree ? jar + " (" + classeAtual() + ")" : jar;
            }
            long pos = POS.getStartPosition(u, t);
            return arquivo + ":" + (pos < 0 ? "?" : u.getLineMap().getLineNumber(pos));
        }

        @Override
        public Void visitImport(ImportTree i, Void x) {
            String n = i.getQualifiedIdentifier().toString();
            if (n.matches("org\\.hibernate\\.validator\\.constraints\\.(NotEmpty|NotBlank|Email|\\*)")) {
                sinal("A7", onde(i));
            } else if (n.matches("(javax\\.(xml\\.bind|annotation|xml\\.ws|activation|jws|transaction)\\..*|sun\\.misc\\.BASE64.*|org\\.omg\\..*|jdk\\.nashorn\\..*)")) {
                sinal("G8", onde(i));
            } else if (n.equals("javax.ws.rs.core.StreamingOutput")) {
                sinal("A14", onde(i));
            } else if (n.matches("com\\.ibm\\.(websphere|ws|wsspi)\\..*")) {
                risco("Classe do WebSphere (n\u00e3o existe fora do Liberty)", i);
            }
            for (String p : List.of("javax.ws.rs", "javax.servlet", "javax.validation", "javax.inject", "javax.enterprise", "javax.annotation",
                    "javax.ejb", "javax.persistence", "javax.transaction", "javax.jms", "javax.xml.bind", "javax.xml.ws", "javax.jws", "javax.json",
                    "javax.mail", "javax.interceptor", "javax.faces", "javax.resource", "javax.batch", "javax.websocket", "javax.activation", "javax.sql", "java.sql",
                    "com.ibm", "org.codehaus.jackson", "com.fasterxml.jackson", "com.google.gson", "org.json", "org.glassfish.jersey",
                    "org.apache.cxf", "org.apache.wink", "org.jboss.resteasy", "sun.", "com.sun.", "org.apache.log4j", "org.joda.time")) {
                if (n.startsWith(p)) {
                    IMPORTS.merge(p.replaceAll("\\.$", ""), 1, Integer::sum);
                    break;
                }
            }
            return super.visitImport(i, x);
        }

        @Override
        public Void visitClass(ClassTree c, Void x) {
            Tipo t = new Tipo();
            t.nome = c.getSimpleName().toString();
            t.arquivo = arquivo;
            t.jar = jar;
            t.onde = onde(c);
            t.enumeracao = c.getKind() == Tree.Kind.ENUM;
            t.interfaceJava = c.getKind() == Tree.Kind.INTERFACE;
            t.abstrata = t.interfaceJava || c.getModifiers().getFlags().contains(Modifier.ABSTRACT);
            c.getTypeParameters().forEach(g -> t.genericos.add(g.getName().toString()));
            List<Tree> sup = new ArrayList<>();
            if (c.getExtendsClause() != null) {
                sup.add(c.getExtendsClause());
                t.pai = curto(c.getExtendsClause().toString());
            }
            sup.addAll(c.getImplementsClause());
            boolean doJersey = t.pai != null && t.pai.matches("(Default|Packages)?ResourceConfig");
            t.aplicacao = doJersey || "Application".equals(t.pai) && (importaApplication || c.getExtendsClause().toString().contains("ws.rs"));
            citadas(t, c, doJersey);
            for (Tree s : sup) {
                t.assinaturas.add(s.toString());
                t.supertipos.add(curto(s.toString()));
            }
            for (AnnotationTree a : c.getModifiers().getAnnotations()) {
                String tipo = a.getAnnotationType().toString();
                String n = curto(tipo);
                n = n.equals("Singleton") && (importaEjb || tipo.startsWith("javax.ejb.")) ? "SingletonEjb" : n;
                t.anotacoes.add(n);
                t.transacaoManual |= n.equals("TransactionManagement") && a.toString().contains("BEAN");
                String v = atributo(a, "value", t.nome);
                switch (n) {
                    case "Path" -> t.path = v == null ? "?" : v;
                    case "Consumes" -> t.consome = v;
                    case "Produces" -> t.produz = v;
                    case "ApplicationPath" -> t.enderecoApp = v;
                    case "JsonNaming" -> t.regraDeNomes = a.getArguments().toString();
                    default -> { }
                }
            }
            for (Tree m : c.getMembers()) {
                if (m instanceof MethodTree mt) {
                    metodo(t, mt);
                    outroMetodo(t, mt);
                } else if (m instanceof VariableTree v && v.getType() != null) {
                    Set<Modifier> fs = v.getModifiers().getFlags();
                    if (t.enumeracao && v.getType().toString().equals(t.nome) && v.getInitializer() instanceof NewClassTree) {
                        t.valores.add(v.getName().toString());
                    } else if (!fs.contains(Modifier.STATIC)) {
                        Map<String, String> as = new LinkedHashMap<>();
                        for (AnnotationTree a : v.getModifiers().getAnnotations()) {
                            String valor = atributo(a, "value", t.nome);
                            String nome = atributo(a, "name", t.nome);
                            String formato = atributo(a, "pattern", t.nome);
                            as.put(curto(a.getAnnotationType().toString()), nome != null ? nome : valor != null ? valor : formato == null ? "" : formato);
                        }
                        doPedido(t, v.getModifiers().getAnnotations(), v.getType());
                        t.campos.add(new Campo(v.getName().toString(), v.getType().toString(), fs.contains(Modifier.FINAL), fs.contains(Modifier.PUBLIC),
                                v.getInitializer() instanceof NewClassTree, as, onde(v)));
                        if (as.containsKey("Inject") || as.containsKey("EJB")) {
                            injeta(v.getType().toString());
                        }
                        if (as.containsKey("Resource") && !CONTEXTOS.contains(curto(v.getType().toString()))) {
                            sinal("H11", onde(v) + " (" + t.nome + "." + v.getName() + ")");
                        }
                        if (as.containsKey("WebServiceRef")) {
                            saida(t.nome, v, "cliente SOAP");
                        }
                    }
                }
            }
            if (!t.nome.isEmpty()) {
                TIPOS.put(t.nome, t);
            }
            return super.visitClass(c, x);
        }

        void citadas(Tipo t, ClassTree c, boolean doJersey) {
            boolean[] varre = {false};
            new com.sun.source.util.TreeScanner<Void, Void>() {
                @Override
                public Void visitMemberSelect(MemberSelectTree m, Void x) {
                    if (m.getIdentifier().contentEquals("class")) {
                        t.cita.add(curto(m.getExpression().toString()));
                    }
                    return super.visitMemberSelect(m, x);
                }

                @Override
                public Void visitNewClass(NewClassTree n, Void x) {
                    t.cita.add(curto(n.getIdentifier().toString()));
                    return super.visitNewClass(n, x);
                }

                @Override
                public Void visitMethodInvocation(MethodInvocationTree m, Void x) {
                    varre[0] |= curto(m.getMethodSelect().toString()).equals("packages");
                    return super.visitMethodInvocation(m, x);
                }
            }.scan(c.getMembers(), null);
            t.escolhe = !varre[0] && (doJersey || c.getMembers().stream().anyMatch(m -> m instanceof MethodTree mt && mt.getParameters().isEmpty()
                    && (mt.getName().contentEquals("getClasses") || mt.getName().contentEquals("getSingletons"))));
        }

        void metodo(Tipo t, MethodTree m) {
            String verbo = null;
            String path = null;
            String consome = null;
            String produz = null;
            for (AnnotationTree a : m.getModifiers().getAnnotations()) {
                String n = curto(a.getAnnotationType().toString());
                String v = atributo(a, "value", t.nome);
                if (VERBOS_PROPRIOS.containsKey(n)) {
                    verbo = VERBOS_PROPRIOS.get(n);
                } else if (VERBOS.contains(n)) {
                    verbo = n;
                } else if (n.equals("Path")) {
                    path = v == null ? "?" : v;
                } else if (n.equals("Consumes")) {
                    consome = v;
                } else if (n.equals("Produces")) {
                    produz = v;
                }
            }
            if (verbo == null && path == null) {
                Stream<? extends AnnotationTree> todas = Stream.concat(m.getModifiers().getAnnotations().stream(), m.getParameters().stream().flatMap(p -> p.getModifiers().getAnnotations().stream()));
                if (todas.anyMatch(a -> ESCONDEM.contains(curto(a.getAnnotationType().toString())))) {
                    t.escondem.add(m.getName() + "/" + m.getParameters().size());
                }
                return;
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("verbo", verbo);
            r.put("path", path == null ? "" : path);
            r.put("metodo", m.getName().toString());
            r.put("retorno", m.getReturnType() == null ? "" : m.getReturnType().toString());
            r.put("consome", consome);
            r.put("produz", produz);
            List<Object> ps = new ArrayList<>();
            for (VariableTree v : m.getParameters()) {
                ps.add(parametro(t, v.getModifiers().getAnnotations(), v.getType()));
            }
            r.put("parametros", ps);
            r.put("onde", onde(m));
            boolean[] nulo = {false};
            if (m.getBody() != null) {
                new com.sun.source.util.TreeScanner<Void, Void>() {
                    @Override
                    public Void visitReturn(ReturnTree rt, Void x) {
                        nulo[0] |= rt.getExpression() != null && rt.getExpression().getKind() == Tree.Kind.NULL_LITERAL;
                        return super.visitReturn(rt, x);
                    }

                    @Override
                    public Void visitClass(ClassTree interna, Void x) {
                        return null;
                    }

                    @Override
                    public Void visitLambdaExpression(LambdaExpressionTree l, Void x) {
                        return null;
                    }
                }.scan(m.getBody(), null);
            }
            if (nulo[0]) {
                sinal("F1", onde(m));
            }
            t.metodos.add(r);
        }

        /** O que as anotacoes dizem de um parametro do pedido: de metodo, campo, setter ou construtor. */
        Map<String, Object> parametro(Tipo t, List<? extends AnnotationTree> anotacoes, Tree tipo) {
            Map<String, Object> p = new LinkedHashMap<>();
            String origem = "corpo";
            List<Object> outras = new ArrayList<>();
            for (AnnotationTree a : anotacoes) {
                String n = curto(a.getAnnotationType().toString());
                if (PARAMS.contains(n)) {
                    origem = n;
                    p.put("nome", valorOuFalta(a, t.nome));
                } else if (n.equals("DefaultValue")) {
                    p.put("padrao", valorOuFalta(a, t.nome));
                } else if (n.equals("Valid")) {
                    p.put("valida", true);
                } else {
                    outras.add(n);
                }
            }
            p.put("origem", origem);
            p.put("tipo", tipo == null ? "" : tipo.toString());
            p.put("anotacoes", outras);
            return p;
        }

        /** Guarda na classe o parametro que o JAX-RS poe em campo, setter ou construtor. */
        void doPedido(Tipo t, List<? extends AnnotationTree> anotacoes, Tree tipo) {
            if (anotacoes.stream().map(a -> curto(a.getAnnotationType().toString())).anyMatch(a -> PARAMS.contains(a) && !a.equals("Context") && !a.equals("Suspended"))) {
                t.parametros.add(parametro(t, anotacoes, tipo));
            }
        }

        /** Quem recebe por injecao, tirando o Instance que o CDI poe em volta. */
        void injeta(String tipo) {
            Matcher m = Pattern.compile("(?:.*\\.)?(?:Instance|Provider)<(.+)>").matcher(tipo);
            INJETADOS.add(curto(m.matches() ? m.group(1) : tipo));
        }

        /** Uma chamada para fora: vira um sistema com o nome da classe que chama. */
        void saida(String classe, Tree onde, String como) {
            // Duas classes com o mesmo nome viram dois sistemas: o pacote, ou a classe de fora, entra no fim do nome.
            String[] inteiro = APELIDOS.getOrDefault(classe, "").replaceFirst(" .*", "").split("\\.");
            String base = inteiro.length < 2 ? classe : inteiro[inteiro.length - 1] + "-" + inteiro[inteiro.length - 2];
            String nome = classe.isEmpty() ? "sem-nome" : base.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(java.util.Locale.ROOT);
            SAIDAS.computeIfAbsent(nome, k -> {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("nome", nome);
                s.put("onde", onde(onde) + " (" + como + ")");
                return s;
            });
        }

        String classeAtual() {
            for (TreePath c = getCurrentPath(); c != null; c = c.getParentPath()) {
                if (c.getLeaf() instanceof ClassTree k && !k.getSimpleName().toString().isEmpty()) {
                    return k.getSimpleName().toString();
                }
            }
            return "";
        }

        @Override
        public Void visitCatch(CatchTree c, Void x) {
            for (String e : c.getParameter().getType().toString().split("\\|")) {
                CAPTURADAS.computeIfAbsent(curto(e), k -> new ArrayList<>()).add(onde(c));
            }
            return super.visitCatch(c, x);
        }

        /** O que interessa de um metodo que nao e rota: getters, conversores e quais campos ele escreve. */
        void outroMetodo(Tipo t, MethodTree m) {
            String n = m.getName().toString();
            for (AnnotationTree a : m.getModifiers().getAnnotations()) {
                String an = curto(a.getAnnotationType().toString());
                if (an.equals("Inject")) {
                    m.getParameters().forEach(q -> injeta(q.getType().toString()));
                } else if (an.equals("PostConstruct")) {
                    t.posConstrutor = onde(m);
                }
            }
            if (m.getModifiers().getFlags().contains(Modifier.PUBLIC) && !m.getModifiers().getFlags().contains(Modifier.STATIC) && !n.equals("<init>")) {
                t.metodosPublicos++;
            }
            int ps = m.getParameters().size();
            if (n.equals("<init>")) {
                m.getParameters().forEach(q -> doPedido(t, q.getModifiers().getAnnotations(), q.getType()));
            } else if (ps == 1 && n.startsWith("set")) {
                doPedido(t, m.getModifiers().getAnnotations(), m.getParameters().get(0).getType());
            }
            boolean fixo = m.getModifiers().getFlags().contains(Modifier.STATIC);
            boolean umTexto = ps == 1 && m.getParameters().get(0).getType() != null && curto(m.getParameters().get(0).getType().toString()).equals("String");
            t.fromString |= fixo && umTexto && n.equals("fromString");
            t.valueOf |= fixo && umTexto && n.equals("valueOf");
            t.toStringProprio |= ps == 0 && n.equals("toString");
            t.construtorDeTexto |= umTexto && n.equals("<init>");
            if (!fixo && ps == 0 && n.matches("(get|is).+") && !n.equals("getClass") && m.getReturnType() != null && !m.getReturnType().toString().equals("void")) {
                t.leitores.put(n, jar != null ? jar : onde(m));
            }
            boolean nasce = n.equals("<init>") || m.getModifiers().getAnnotations().stream().anyMatch(a -> curto(a.getAnnotationType().toString()).equals("PostConstruct"));
            if (!nasce && m.getBody() != null) {
                new Escritas(t).scan(m.getBody(), null);
            }
        }

        /** O valor da anotacao. Se ela cita uma constante sem valor conhecido, o PREENCHER aparece no caso gerado, e o conferir nao deixa passar. */
        String valorOuFalta(AnnotationTree a, String classe) {
            String v = atributo(a, "value", classe);
            return v != null || a.getArguments().isEmpty() ? v : "PREENCHER-" + a.getArguments().get(0).toString().replaceFirst("^value\\s*=\\s*", "").replaceAll("[^\\w.]", "");
        }

        String atributo(AnnotationTree a, String nome, String classe) {
            for (ExpressionTree e : a.getArguments()) {
                if (e instanceof AssignmentTree as) {
                    if (as.getVariable().toString().equals(nome)) {
                        return texto(as.getExpression(), classe);
                    }
                } else if (nome.equals("value")) {
                    return texto(e, classe);
                }
            }
            return null;
        }

        @Override
        public Void visitAnnotation(AnnotationTree a, Void x) {
            String n = curto(a.getAnnotationType().toString());
            if (ANOTACOES.contains(n) || DO_JACKSON.contains(n)) {
                USOS.computeIfAbsent(n, k -> new ArrayList<>()).add(onde(a));
            }
            if (n.equals("JsonFormat") && !a.toString().contains("pattern")) {
                DATA_EM_TEXTO.add(onde(a));
            } else if (n.equals("Pattern") && a.getArguments().stream().anyMatch(e -> e instanceof AssignmentTree i && i.getVariable().toString().equals("regexp") && borda(i.getExpression()))) {
                sinal("G15", onde(a));
            }
            return super.visitAnnotation(a, x);
        }

        /** De onde vem quem recebe a chamada: a primeira variavel ou metodo da corrente, como r em r.header("A", b).header("C", d). */
        boolean recebe(ExpressionTree e, Pattern tipos) {
            while (true) {
                if (e instanceof MethodInvocationTree i) {
                    e = i.getMethodSelect();
                } else if (e instanceof MemberSelectTree s && !s.getExpression().toString().equals("this")) {
                    e = s.getExpression();
                } else if (e instanceof MemberSelectTree s) {
                    return declarados.tipos.getOrDefault(s.getIdentifier().toString(), Set.of()).stream().anyMatch(t -> tipos.matcher(t).matches());
                } else if (e instanceof ParenthesizedTree p) {
                    e = p.getExpression();
                } else if (e instanceof TypeCastTree c) {
                    return tipos.matcher(curto(c.getType().toString())).matches();
                } else {
                    return e instanceof IdentifierTree i && declarados.tipos.getOrDefault(i.getName().toString(), Set.of()).stream().anyMatch(t -> tipos.matcher(t).matches());
                }
            }
        }

        /** Se o argumento e deste tipo: um new, uma variavel ou o retorno de um metodo do projeto. */
        boolean doTipo(ExpressionTree e, String tipo) {
            return e instanceof NewClassTree n ? curto(n.getIdentifier().toString()).equals(tipo) : recebe(e, Pattern.compile(tipo));
        }

        String cabecalho(ExpressionTree e) {
            String v = texto(e, classeAtual());
            if (v == null && e.toString().matches("(\\w+\\.)*HttpHeaders\\.[A-Z][A-Z_0-9]*")) {
                v = Stream.of(curto(e.toString()).split("_")).map(p -> p.charAt(0) + p.substring(1).toLowerCase(Locale.ROOT)).collect(Collectors.joining("-"));
            }
            return v != null && v.matches("[\\w-]+") ? v : null;
        }

        /** O status que o codigo escreve, se da para saber: 409, Status.CONFLICT ou uma constante do projeto. Status 200 e 204 saem em qualquer rota. */
        void status(ExpressionTree e, Tree onde) {
            String s = e.toString();
            String v = s.matches("\\d{3}") ? s : STATUS_FIXO.get(s.contains(".") ? s.replaceFirst(".*?(\\w+\\.\\w+)$", "$1") : classeAtual() + "." + s);
            if (v == null && s.matches("\\w+")) {
                Set<String> iguais = STATUS_FIXO.entrySet().stream().filter(x -> x.getKey().endsWith("." + s)).map(Map.Entry::getValue).collect(Collectors.toSet());
                v = iguais.size() == 1 ? iguais.iterator().next() : null;
            }
            Integer n = v != null ? Integer.valueOf(v) : STATUS.get(curto(s).replaceFirst("^SC_", ""));
            if (n != null && n != 200 && n != 204) {
                conversa("status", String.valueOf(n), onde(onde));
            }
        }

        /** Lista de erros em enum, como SEM_LIMITE(422, "..."): cada numero e um status que o servico responde. */
        @Override
        public Void visitVariable(VariableTree v, Void x) {
            if (jar == null && v.getInitializer() instanceof NewClassTree n && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree e && e.getKind() == Tree.Kind.ENUM
                    && e.getMembers().stream().anyMatch(m -> m instanceof VariableTree f && !(f.getInitializer() instanceof NewClassTree) && f.getName().toString().matches("(?i).*(status|http).*"))) {
                n.getArguments().forEach(a -> status(a, v));
            }
            if (v.getType() != null && v.getType().toString().matches("(\\w+\\.)*(Hash)?(Map|Set)<(\\w+\\.)*Big(Decimal|Integer)\\b.*") && !String.valueOf(v.getInitializer()).matches("(?s).*new (\\w+\\.)*(Tree|Linked).*")) {
                sinal("G21", onde(v));
            }
            return super.visitVariable(v, x);
        }

        void conversar(MethodInvocationTree m, String s, String nome, int args) {
            boolean daClasse = s.matches("(\\w+\\.)*Response\\.\\w+");
            boolean resposta = daClasse || s.matches("(?s)(\\w+\\.)*Response\\.\\w+\\(.*") || recebe(m.getMethodSelect(), DA_RESPOSTA);
            boolean mapa = s.matches("(?s).*\\.(getHeaders|getStringHeaders|getMetadata|getRequestHeaders)\\(\\)\\.\\w+");
            List<? extends ExpressionTree> a = m.getArguments();
            if (resposta && args >= 2 && (nome.matches("header|(add|set)(Int|Date)?Header") || mapa && nome.matches("add|putSingle|put|addFirst|addAll|putIfAbsent"))) {
                conversa("escreve", cabecalho(a.get(0)), onde(m));
            } else if (resposta && args >= 1 && nome.equals("link") && args == 2) {
                conversa("escreve", "Link", onde(m));
            } else if (resposta && args >= 1 && CABECALHO_DO_METODO.containsKey(nome)) {
                conversa("escreve", CABECALHO_DO_METODO.get(nome), onde(m));
            }
            if (daClasse && STATUS.containsKey(nome) && !nome.equals("noContent")) {
                conversa("status", String.valueOf(STATUS.get(nome)), onde(m));
            } else if (resposta && args >= 1 && nome.matches("status|setStatus|sendError|setStatusInfo")) {
                status(a.get(0), m);
            }
            if (nome.matches("getAcceptable(Languages|MediaTypes)|getLocales?") && args == 0 && recebe(m.getMethodSelect(), DO_PEDIDO)) {
                sinal("D15", onde(m));
                conversa("le", nome.equals("getAcceptableMediaTypes") ? "Accept" : "Accept-Language", onde(m));
            } else if (nome.equals("evaluatePreconditions")) {
                boolean marca = a.stream().anyMatch(x -> doTipo(x, "EntityTag"));
                boolean data = a.stream().anyMatch(x -> doTipo(x, "Date"));
                Stream.of(marca || !data ? "If-Match,If-None-Match" : "", data || !marca && args > 0 ? "If-Modified-Since,If-Unmodified-Since" : "")
                        .flatMap(x -> Stream.of(x.split(","))).filter(x -> !x.isEmpty()).forEach(x -> conversa("le", x, onde(m)));
            } else if (args == 1 && recebe(m.getMethodSelect(), DO_PEDIDO)) {
                if (nome.matches("getHeaderString|getRequestHeader|get(Int|Date)?Headers?") || mapa && nome.matches("getFirst|get|containsKey")) {
                    conversa("le", cabecalho(a.get(0)), onde(m));
                } else if (nome.matches("getParameter(Values)?") || s.matches("(?s).*\\.getQueryParameters\\(\\w*\\)\\.(getFirst|get|containsKey)")) {
                    conversa("parametro", texto(a.get(0), classeAtual()), onde(m));
                }
            }
        }

        boolean borda(ExpressionTree e) {
            String r = texto(e, classeAtual());
            return r != null && BORDA_DE_PALAVRA.matcher(r).matches();
        }

        /** Linhas E24 a E31 e F40 a F46: o que o codigo le e escreve direto no pedido e na resposta do servidor. */
        void doServidor(MethodInvocationTree m, String s, String nome) {
            ExpressionTree quem = m.getMethodSelect();
            boolean envelope = s.startsWith("super.") && getCurrentPath() != null && classeAtual() != null;
            Tipo t = envelope ? TIPOS.get(classeAtual()) : null;
            if (recebe(quem, PEDIDO_DO_SERVLET) || t != null && t.supertipos.stream().anyMatch(p -> PEDIDO_DO_SERVLET.matcher(p).matches())) {
                NO_PEDIDO.forEach((k, c) -> {
                    if (nome.matches(k)) {
                        sinal(c, onde(m));
                    }
                });
                if (nome.startsWith("getParameter")) {
                    LE_PARAMETRO.computeIfAbsent(classeAtual(), k -> new LinkedHashSet<>()).add(onde(m));
                }
            }
            if (recebe(quem, RESPOSTA_DO_SERVLET) || t != null && t.supertipos.stream().anyMatch(p -> RESPOSTA_DO_SERVLET.matcher(p).matches())) {
                NA_RESPOSTA.forEach((k, c) -> {
                    if (nome.matches(k)) {
                        sinal(c, onde(m));
                    }
                });
            }
            if (nome.matches("getInitParameter|getResource(AsStream|Paths)?|getRealPath|getMimeType") && (s.contains("getServletContext().") || recebe(quem, Pattern.compile("ServletContext")))) {
                sinal("E28", onde(m));
            }
        }

        /** Linhas E34 e F47: o filtro do JAX-RS que muda o pedido antes da rota, ou o corpo e o status depois dela. */
        void doFiltro(MethodInvocationTree m, String s, String nome) {
            ExpressionTree quem = m.getMethodSelect();
            boolean mapa = nome.matches("put(Single|All|IfAbsent)?|add(First|All)?|remove|replace|clear|computeIfAbsent");
            boolean emVariavel = mapa && classeAtual() != null && TIPOS.get(classeAtual()) != null && recebe(quem, Pattern.compile("MultivaluedMap"))
                    && TIPOS.get(classeAtual()).supertipos.contains("ContainerRequestFilter");
            if (emVariavel || recebe(quem, FILTRO_DO_PEDIDO)
                    && (nome.matches("[gs]et(Entity|Input)Stream|setSecurityContext|setMethod|setRequestUri") || mapa && s.matches("(?s).*\\.getHeaders\\(\\)\\.\\w+"))) {
                sinal("E34", onde(m));
            } else if (recebe(quem, FILTRO_DA_RESPOSTA) && (nome.matches("setEntity|setStatus(Info)?|setMediaType|[gs]et(Entity|Output)Stream")
                    || mapa && !m.getArguments().isEmpty() && "Content-Type".equalsIgnoreCase(cabecalho(m.getArguments().get(0))))) {
                sinal("F47", onde(m));
            }
        }

        /** Linhas H15 a H19: a chamada que o servico faz a outro sistema. */
        void doCliente(MethodInvocationTree m, String s, String nome) {
            if (nome.equals("openConnection")) {
                sinal("H19", onde(m));
            } else if (s.matches("(.*\\.)?ClientBuilder\\.new(Client|Builder)")) {
                sinal("H16", onde(m));
                sinal("H19", onde(m));
            } else if (importaCliente && nome.equals("readEntity")) {
                sinal("H18", onde(m));
            } else if (importaCliente && (recebe(m.getMethodSelect(), CLIENTE) || s.matches("(?s).*(\\bClientBuilder\\.|\\b(target|request)\\().*"))) {
                if (nome.matches("path|queryParam|matrixParam|resolveTemplates?\\w*") && m.getArguments().stream().anyMatch(a -> !(a instanceof LiteralTree))) {
                    sinal("H15", onde(m));
                } else if (nome.matches("get|post|put|delete|method|invoke|submit")) {
                    sinal("H17", onde(m));
                    sinal("H18", onde(m));
                }
            }
        }

        /** Linhas G14 a G23: o que o Java 25 faz diferente do 8 sem reclamar na compilacao. */
        void doJava(MethodInvocationTree m, String s, String nome, int args) {
            ExpressionTree quem = m.getMethodSelect();
            ExpressionTree primeiro = args > 0 ? m.getArguments().get(0) : null;
            if (args == 0 && nome.matches("get(Localized)?Message|toString") && s.contains(".") && erroDoJava(quem) && !paraOLog()) {
                sinal("G14", onde(m));
            } else if (args > 0 && nome.matches("matches|replaceAll|replaceFirst|split|compile") && borda(primeiro)) {
                sinal("G15", onde(m));
            } else if (s.matches("(.*\\.)?NumberFormat\\.get\\w*Instance") && declarados.tipos.values().stream().flatMap(Set::stream).anyMatch(d -> d.matches("[dD]ouble|[fF]loat"))) {
                sinal("G16", onde(m));
            } else if (args == 1 && s.matches("(.*\\.)?(Instant|OffsetDateTime)\\.parse")) {
                sinal("G17", onde(m));
            } else if (nome.equals("openConnection")) {
                CONEXOES.computeIfAbsent(classeAtual(), k -> new LinkedHashSet<>()).add(onde(m));
            } else if (args == 2 && nome.matches("(set|add)RequestProperty") && "Accept".equalsIgnoreCase(texto(primeiro, classeAtual()))) {
                COM_ACCEPT.add(classeAtual());
            } else if (nome.matches("guessContentTypeFromName|getContentTypeFor|probeContentType")) {
                sinal("G19", onde(m));
            } else if (args == 2 && nome.equals("setParameter") && "format-pretty-print".equals(texto(primeiro, classeAtual()))) {
                sinal("G20", onde(m));
            } else if (s.matches("(.*\\.)?(TransformerFactory|SAXTransformerFactory|XMLOutputFactory)\\.new(Instance|Factory|DefaultFactory)")) {
                sinal("G23", onde(m));
            } else if (nome.equals("stringPropertyNames") || nome.matches("keySet|entrySet|values|forEach|elements|keys|getKeys") && recebe(quem, Pattern.compile("Properties|(Property)?ResourceBundle"))) {
                sinal("G21", onde(m));
            } else if (s.matches("(.*\\.)?ResourceBundle\\.getBundle") && args > 0) {
                String base = texto(primeiro, classeAtual());
                MENSAGENS.add(base == null ? "" : base.replace('.', '/'));
            }
        }

        /** Quem le base64: java.util, sun.misc, JAXB, commons-codec, Spring, Guava e os de nome parecido. Escrever base64 fica de fora. */
        boolean abreBase64(MethodInvocationTree m, String s, String nome) {
            return nome.matches("decodeBase64|parseBase64Binary|base64Decode|decodeBuffer(ToByteBuffer)?") || nome.matches("get(Url|Mime)?Decoder") && s.contains("Base64")
                    || nome.matches("decode\\w*") && !s.contains("ecoder()") && (s.matches("(?is)(.*\\W)?(new )?(\\w+\\.)*\\w*base64\\w*\\W.*") || recebe(m.getMethodSelect(), LE_BASE64));
        }

        /** O mesmo nome, como e, serve a varios catch do arquivo: vale o tipo do catch ou do parametro mais perto. */
        boolean erroDoJava(ExpressionTree quem) {
            String variavel = quem.toString().replaceFirst("(?s)[^\\w].*", "");
            for (TreePath c = getCurrentPath().getParentPath(); c != null; c = c.getParentPath()) {
                VariableTree v = c.getLeaf() instanceof CatchTree t ? t.getParameter()
                        : c.getLeaf() instanceof MethodTree m ? m.getParameters().stream().filter(p -> p.getName().contentEquals(variavel)).findFirst().orElse(null) : null;
                if (v != null && v.getName().contentEquals(variavel)) {
                    return ERRO_DO_JAVA.matcher(v.getType().toString()).matches();
                }
            }
            return recebe(quem, ERRO_DO_JAVA);
        }

        /** Se a chamada esta dentro de uma linha de log, que ninguem de fora le. */
        boolean paraOLog() {
            for (TreePath c = getCurrentPath().getParentPath(); c != null && !(c.getLeaf() instanceof StatementTree); c = c.getParentPath()) {
                if (c.getLeaf() instanceof MethodInvocationTree i && i.getMethodSelect().toString().matches("(?is)(.*\\.)?(\\w*log(ger)?\\w*(\\(\\))?\\.\\w+|trace|debug|info|warn|warning|severe|fine|printStackTrace)")) {
                    return true;
                }
            }
            return false;
        }

        void risco(String nome, Tree t) {
            RISCOS.computeIfAbsent(nome, k -> new ArrayList<>()).add(onde(t));
        }

        @Override
        public Void visitNewClass(NewClassTree n, Void x) {
            String c = curto(n.getIdentifier().toString());
            int args = n.getArguments().size();
            if (c.equals("HttpServletRequestWrapper") && n.getClassBody() != null) {
                sinal("E33", onde(n));
            }
            if (c.equals("SimpleDateFormat") || c.equals("DecimalFormat")) {
                String formato = args > 0 ? texto(n.getArguments().get(0), "") : null;
                if (c.equals("SimpleDateFormat") && formato != null && formato.matches(".*SSS'?[ZX].*")) {
                    sinal("G17", onde(n));
                } else if (c.equals("DecimalFormat") && declarados.tipos.values().stream().flatMap(Set::stream).anyMatch(d -> d.matches("[dD]ouble|[fF]loat"))) {
                    sinal("G16", onde(n));
                }
                if (c.equals("SimpleDateFormat") && (formato == null || formato.matches(".*(MMM|E|z).*"))) {
                    sinal("G2", onde(n));
                } else if (c.equals("DecimalFormat") && args == 1) {
                    risco("DecimalFormat sem s\u00edmbolos definidos (v\u00edrgula e ponto dependem do idioma da m\u00e1quina)", n);
                }
            } else if (c.equals("MathContext")) {
                sinal("G6", onde(n));
            } else if (c.equals("MimetypesFileTypeMap")) {
                sinal("G19", onde(n));
            } else if (c.equals("String") && args == 1 && !(n.getArguments().get(0) instanceof LiteralTree)
                    || Set.of("InputStreamReader", "OutputStreamWriter", "FileReader", "FileWriter", "PrintWriter", "Scanner").contains(c) && args == 1) {
                sinal("G3", onde(n));
            } else if (c.equals("InitialContext")) {
                sinal("H11", onde(n));
            } else if (c.matches("DefaultHttpClient|HttpGet|HttpPost|HttpPut|HttpDelete|RestTemplate|KafkaProducer")) {
                saida(classeAtual(), n, "new " + c);
            } else if (c.equals("Thread") || c.equals("Timer")) {
                risco("Thread ou timer criado \u00e0 m\u00e3o", n);
            } else if (EXCECOES_JAXRS.contains(c)) {
                sinal("F22", onde(n));
                if (jar == null && STATUS.containsKey(c)) {
                    conversa("status", String.valueOf(STATUS.get(c)), onde(n));
                } else if (jar == null && args > 0) {
                    n.getArguments().stream().filter(e -> !(e instanceof LiteralTree l && l.getValue() instanceof String)).forEach(e -> status(e, n));
                }
            } else if (c.matches("NewCookie|CacheControl")) {
                sinal("F37", onde(n));
                if (c.equals("NewCookie")) {
                    sinal("F27", onde(n));
                }
            }
            return super.visitNewClass(n, x);
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree m, Void x) {
            String s = m.getMethodSelect().toString();
            String nome = s.substring(s.lastIndexOf('.') + 1);
            int args = m.getArguments().size();
            if (jar == null) {
                conversar(m, s, nome, args);
                doServidor(m, s, nome);
                doFiltro(m, s, nome);
                doCliente(m, s, nome);
                doJava(m, s, nome, args);
            }
            boolean doUriInfo = nome.matches("get(AbsolutePath|RequestUri|BaseUri)(Builder)?") && args == 0;
            boolean paraOutroLugar = s.matches("(.*\\.)?(Response\\.)?(created|seeOther|temporaryRedirect)") && args == 1 || nome.equals("location") && args == 1;
            if (doUriInfo || paraOutroLugar) {
                sinal("F36", onde(m));
            }
            if (doUriInfo && nome.endsWith("Builder") || s.matches("(.*\\.)?UriBuilder\\.from\\w+") || nome.equals("link") && args == 2 || nome.matches("links|language|cacheControl|cookie") && s.contains("Response.")) {
                sinal("F37", onde(m));
            }
            if (nome.equals("link") && args == 2 || nome.matches("links|cookie") && s.contains("Response.")) {
                sinal("F38", onde(m));
            }
            if (nome.equals("getHeaderString") && args == 1) {
                sinal("D13", onde(m));
            }
            if (abreBase64(m, s, nome)) {
                sinal("G24", onde(m));
            }
            if (nome.equals("getBytes") && args == 0) {
                sinal("G3", onde(m));
            } else if (s.endsWith("NumberFormat.getCurrencyInstance")) {
                sinal("G1", onde(m));
            } else if (s.matches(".*DateFormat\\.get.*Instance") || s.matches(".*DateTimeFormatter\\.ofLocalized.*") || s.endsWith("DateTimeFormatter.ofPattern") && args > 0
                    && (texto(m.getArguments().get(0), "") == null || texto(m.getArguments().get(0), "").matches(".*(MMM|E|z).*"))) {
                sinal("G2", onde(m));
            } else if (s.matches(".*NumberFormat\\.get.*Instance")) {
                risco("NumberFormat sem idioma definido (v\u00edrgula e ponto dependem da m\u00e1quina)", m);
            } else if (s.matches("(.*\\.)?Math\\.(pow|exp|log|log10)") && !s.contains("StrictMath")) {
                sinal("G5", onde(m));
            } else if (nome.equals("setAccessible")) {
                sinal("G9", onde(m) + " (setAccessible)");
            } else if (nome.equals("getPropertyPath")) {
                sinal("F19", onde(m));
            } else if (paraOutroLugar) {
                sinal("F3", onde(m));
            } else if (s.endsWith("SSLContext.getInstance") || nome.matches("setEnabled(Protocols|CipherSuites)")) {
                sinal("G10", onde(m));
            } else if (nome.equals("getSecurityManager") || nome.equals("setSecurityManager") || s.endsWith("AccessController.doPrivileged")) {
                risco("SecurityManager (desligado de vez no Java 24)", m);
            } else if (nome.equals("getEngineByName")) {
                risco("Motor de script (o Nashorn saiu do JDK no Java 15)", m);
            } else if (s.matches("(Double|Float)\\.toString") || s.matches("String\\.valueOf") && args == 1) {
                if (!s.startsWith("String")) {
                    sinal("G4", onde(m));
                }
            } else if (nome.equals("lookup") && args == 1) {
                sinal("H11", onde(m));
            } else if (nome.equals("getConnection") && args == 0) {
                sinal("H6", onde(m));
            } else if (s.endsWith("TimeZone.getDefault") || s.endsWith("ZoneId.systemDefault") || s.endsWith("TimeZone.getTimeZone") || s.endsWith("ZoneId.of")) {
                sinal("G7", onde(m));
            } else if (s.endsWith("Locale.getDefault")) {
                risco("Depende do idioma da m\u00e1quina", m);
            } else if (s.matches("(.*\\.)?(ClientBuilder\\.new(Client|Builder)|HttpClient\\.newHttpClient|HttpClient\\.newBuilder|HttpClients\\.\\w+|HttpClientBuilder\\.create)") || nome.equals("openConnection")
                    || nome.equals("createProducer") || s.endsWith("Transport.send") || s.endsWith("JAXRSClientFactory.create")) {
                saida(classeAtual(), m, s.contains("(") ? nome : s);
            } else if (nome.equals("evaluatePreconditions")) {
                sinal("F39", onde(m));
            } else if (args == 1 && nome.matches("tag|lastModified")) {
                sinal("F26", onde(m));
            } else if (nome.matches("(setP|p)ropertyNamingStrategy") && args == 1) {
                REGRAS_DE_NOMES.put(m.getArguments().get(0).toString(), onde(m));
                MAPPERS.add(onde(m) + " (" + nome + ")");
            } else if (nome.matches("setSerializationInclusion|setDefaultPropertyInclusion|setDateFormat|setAnnotationIntrospectors?|setVisibility|setVisibilityChecker|setSerializerFactory|registerModules?"
                    + "|findAndRegisterModules|addMixIn\\w*|setMixIns|enableDefaultTyping\\w*|activateDefaultTyping\\w*") || nome.matches("configure|enable|disable") && args > 0
                    && m.getArguments().get(0).toString().matches("(.*\\.)?(SerializationFeature|DeserializationFeature|MapperFeature|SerializationConfig\\.Feature|DeserializationConfig\\.Feature|JsonParser\\.Feature|JsonGenerator\\.Feature)\\.\\w+")) {
                MAPPERS.add(onde(m) + " (" + nome + (nome.matches("configure|enable|disable") ? " " + curto(m.getArguments().get(0).toString()) : "") + ")");
            }
            return super.visitMethodInvocation(m, x);
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree m, Void x) {
            if (m.toString().matches("(.*\\.)?MathContext\\.DECIMAL\\d+")) {
                sinal("G6", onde(m));
            } else if (m.toString().matches("(.*\\.)?OutputKeys\\.INDENT")) {
                sinal("G20", onde(m));
            }
            return super.visitMemberSelect(m, x);
        }

        @Override
        public Void visitMethod(MethodTree m, Void x) {
            if (m.getName().contentEquals("finalize") && m.getParameters().isEmpty()) {
                risco("M\u00e9todo finalize (o Java vai remover)", m);
            }
            return super.visitMethod(m, x);
        }
    }

    /** Os campos que um metodo altera: atribuicao, soma, ++ e --. */
    static class Escritas extends com.sun.source.util.TreeScanner<Void, Void> {
        final Tipo t;

        Escritas(Tipo t) {
            this.t = t;
        }

        void escreve(Tree alvo) {
            String s = alvo.toString().replaceFirst("^this\\.", "");
            if (s.matches("\\w+")) {
                t.escritos.add(s);
            }
        }

        @Override
        public Void visitAssignment(AssignmentTree a, Void x) {
            escreve(a.getVariable());
            return super.visitAssignment(a, x);
        }

        @Override
        public Void visitCompoundAssignment(CompoundAssignmentTree a, Void x) {
            escreve(a.getVariable());
            return super.visitCompoundAssignment(a, x);
        }

        @Override
        public Void visitUnary(UnaryTree u, Void x) {
            if (Set.of(Tree.Kind.POSTFIX_INCREMENT, Tree.Kind.PREFIX_INCREMENT, Tree.Kind.POSTFIX_DECREMENT, Tree.Kind.PREFIX_DECREMENT).contains(u.getKind())) {
                escreve(u.getExpression());
            }
            return super.visitUnary(u, x);
        }
    }

    static final com.sun.source.util.SourcePositions POS = com.sun.source.util.Trees.instance(tarefaVazia()).getSourcePositions();

    static JavacTask tarefaVazia() {
        return (JavacTask) ToolProvider.getSystemJavaCompiler().getTask(null, null, d -> { }, null, List.of("java.lang.Object"), null);
    }

    static String curto(String s) {
        s = s.replaceAll("<.*", "").trim();
        return s.substring(s.lastIndexOf('.') + 1);
    }

    // ------------------------------------------------------------------- rotas

    static List<Map<String, Object>> rotas(String contexto) {
        List<Map<String, Object>> rs = new ArrayList<>();
        Set<Tipo> usadas = new LinkedHashSet<>();
        Set<Tipo> publicadas = new LinkedHashSet<>();
        for (App app : APPS) {
            for (Tipo dono : TIPOS.values()) {
                String caminho = app.lista() == null ? dono.path : app.lista().contains(dono.nome) ? caminhoDaClasse(dono) : null;
                if (caminho == null || dono.jar != null && dono.abstrata && semFilhaConcreta(dono)) {
                    continue;
                }
                if (dono.jar != null && !dono.abstrata) {
                    sinal("E23", dono.onde + " (" + dono.nome + ")");
                }
                heranca(dono).forEach(l -> publicadas.add(l.get(l.size() - 1)));
                if (heranca(dono).stream().allMatch(l -> l.get(l.size() - 1).metodos.isEmpty())) {
                    avisar("A classe " + dono.nome + " tem @Path e nenhum m\u00e9todo HTTP aqui (" + dono.arquivo + "). Os m\u00e9todos podem vir de uma interface ou superclasse em um jar: liste em rotas-extra.json.");
                } else if (app.lista() != null || atende(dono)) {
                    if (dono.abstrata) {
                        avisar(dono.nome + " tem @Path e \u00e9 interface ou classe abstrata (" + dono.arquivo + "). O Liberty s\u00f3 publica sozinho a classe com o @Path escrito nela. Confira na grava\u00e7\u00e3o: se a rota responder 404 hoje, ela n\u00e3o existe, e o servi\u00e7o novo n\u00e3o pode criar.");
                    }
                    rotasDaClasse(rs, dono, juntar(contexto, app.endereco(), caminho), List.of(), "", List.of(dono), usadas);
                }
            }
        }
        List<Tipo> escondidas = TIPOS.values().stream().filter(t -> t.path != null && t.jar == null && !t.abstrata && !publicadas.contains(t) && !usadas.contains(t)).collect(Collectors.toList());
        if (!escondidas.isEmpty()) {
            avisar(escondidas.size() + " classe(s) com @Path fora da lista do Application, que o servidor antigo n\u00e3o publica: " + poucos(escondidas.stream().map(t -> t.nome + " (" + t.arquivo + ")").collect(Collectors.toList()))
                    + ". N\u00e3o crie rota para elas no servi\u00e7o novo. Se o log de acesso mostrar chamada que deu certo, declare as rotas em rotas-extra.json.");
            escondidas.forEach(t -> sinal("E22", t.onde + " (" + t.nome + ")"));
        }
        // Metodo herdado conta como usado quando alguma classe que o herda atende uma rota.
        TIPOS.values().stream().filter(t -> !t.metodos.isEmpty() && t.jar == null && t.path == null && !usadas.contains(t)).forEach(t -> AVISOS.add("A classe " + t.nome
                + " tem m\u00e9todo HTTP, n\u00e3o tem @Path, e nenhum m\u00e9todo com @Path a devolve (" + t.arquivo + "). Se algum consumidor chega nela, declare as rotas, com o caminho inteiro, em rotas-extra.json."));
        if (appPath == null) {
            AVISOS.add("Nenhum @ApplicationPath e nenhum mapeamento no web.xml. Confira a URL real antes de confiar nos caminhos.");
        }
        rs.sort((a, b) -> (a.get("caminho") + "\u0001" + a.get("verbo")).compareTo(b.get("caminho") + "\u0001" + b.get("verbo")));
        return rs;
    }

    static void avisar(String aviso) {
        if (!AVISOS.contains(aviso)) {
            AVISOS.add(aviso);
        }
    }

    /** O @Path da classe ou, se ela nao tem, o da superclasse ou interface mais proxima. */
    static String caminhoDaClasse(Tipo t) {
        return heranca(t).stream().map(l -> l.get(l.size() - 1).path).filter(p -> p != null).findFirst().orElse(null);
    }

    /** Quem e o Application, onde atende e o que publica. O endereco do web.xml vale no lugar do @ApplicationPath. Medido no Liberty 17.0.0.2. */
    static void aplicacoes() {
        for (Tipo t : TIPOS.values()) {
            List<Tipo> linha = heranca(t).stream().map(l -> l.get(l.size() - 1)).collect(Collectors.toList());
            String endereco = MAPEADOS.getOrDefault(t.nome, t.enderecoApp != null ? t.enderecoApp : MAPEADOS.get(""));
            if (t.abstrata || linha.stream().noneMatch(a -> a.aplicacao)) {
                continue;
            }
            Set<String> lista = null;
            if (linha.stream().anyMatch(a -> a.escolhe)) {
                lista = linha.stream().flatMap(a -> a.cita.stream()).collect(Collectors.toCollection(LinkedHashSet::new));
                if (lista.stream().map(TIPOS::get).noneMatch(c -> c != null && caminhoDaClasse(c) != null)) {
                    if (!lista.stream().allMatch(c -> c.matches("(Linked)?Hash(Set|Map)"))) {
                        AVISOS.add("O Application " + t.nome + " escolhe as classes que publica, e n\u00e3o achei nelas nenhuma com @Path (" + t.arquivo + "). Listei todas as rotas do c\u00f3digo: confira na grava\u00e7\u00e3o quais respondem hoje.");
                    }
                    lista = null;
                } else {
                    lista.removeIf(c -> c.matches("(Linked)?Hash(Set|Map)"));
                }
            }
            APPS.add(new App(t.nome, endereco, lista));
        }
        if (APPS.stream().anyMatch(a -> a.endereco() != null)) {
            APPS.removeIf(a -> a.endereco() == null);
        } else if (APPS.isEmpty()) {
            APPS.add(new App("", MAPEADOS.get(""), null));
        }
        appPath = APPS.get(0).endereco();
    }

    /**
     * Se o servidor antigo usa este filtro ou tratador. So vale o que esta na lista do Application ou, sem lista, o que tem @Provider.
     * Outra classe pode registrar: um Feature, ou o cliente HTTP.
     */
    static String emUso(Tipo t, List<String> contratos) {
        if (contratos.stream().map(Inventario::curto).allMatch(c -> c.startsWith("Client") || c.equals("ParamConverter"))) {
            return "n\u00e3o se aplica";
        }
        List<String> quem = APPS.stream().filter(a -> a.lista() == null ? t.anotacoes.contains("Provider") : a.lista().contains(t.nome)).map(App::nome).distinct().collect(Collectors.toList());
        if (quem.size() == APPS.stream().map(App::nome).distinct().count()) {
            return "sim";
        }
        return !quem.isEmpty() ? "s\u00f3 em " + String.join(", ", quem)
                : TIPOS.values().stream().anyMatch(o -> o != t && !o.aplicacao && o.cita.contains(t.nome)) ? "confira quem registra" : "n\u00e3o";
    }

    /** Das classes que o Application cita, as que ele pode publicar. A de biblioteca vale pelo nome. */
    static boolean doJaxrs(String classe) {
        Tipo t = TIPOS.get(classe);
        return t == null ? classe.matches("\\w+(Provider|Feature|Filter|Mapper|Resource|Resolver|Interceptor|Reader|Writer|Service)") : caminhoDaClasse(t) != null || !contratos(t).isEmpty() || escreveJson(t);
    }

    /** Os contratos do JAX-RS que a classe cumpre, tambem por heranca, com o tipo no lugar da letra: ExceptionMapper<RegraException>. */
    static List<String> contratos(Tipo t) {
        Set<String> cs = new LinkedHashSet<>();
        for (List<Tipo> linha : heranca(t)) {
            linha.get(linha.size() - 1).assinaturas.stream().filter(a -> CONTRATOS_JAXRS.contains(curto(a))).forEach(a -> cs.add(comGenericos(a, genericos(linha))));
        }
        return new ArrayList<>(cs);
    }

    /** Interface e classe abstrata com @Path so atendem por meio de quem as implementa sem um @Path proprio. */
    static boolean semFilhaConcreta(Tipo t) {
        return TIPOS.values().stream().noneMatch(f -> f != t && !f.abstrata && heranca(f).stream().anyMatch(l -> l.get(l.size() - 1) == t));
    }

    static boolean atende(Tipo t) {
        List<Tipo> filhas = TIPOS.values().stream().filter(f -> f != t && heranca(f).stream().anyMatch(l -> l.get(l.size() - 1) == t)).collect(Collectors.toList());
        return !t.abstrata || filhas.stream().noneMatch(f -> f.path != null) || filhas.stream().anyMatch(f -> f.path == null && !f.abstrata);
    }

    /**
     * O caminho da classe ate ela mesma e ate cada classe ou interface do projeto de que ela herda, em qualquer nivel.
     * A ordem e a do CXF: a superclasse, com tudo o que ela herda, antes das interfaces da propria classe. Medido no Liberty 17.0.0.2 com o @Produces da classe.
     */
    static List<List<Tipo>> heranca(Tipo t) {
        List<List<Tipo>> l = new ArrayList<>();
        subir(l, List.of(t));
        return l;
    }

    static void subir(List<List<Tipo>> l, List<Tipo> linha) {
        l.add(linha);
        for (String s : linha.get(linha.size() - 1).supertipos) {
            Tipo pai = TIPOS.get(s);
            if (pai != null && l.stream().noneMatch(o -> o.get(o.size() - 1) == pai)) {
                List<Tipo> mais = new ArrayList<>(linha);
                mais.add(pai);
                subir(l, mais);
            }
        }
    }

    /** O que cada letra da classe generica vale em quem herda: em PedidoResource extends Crud<Pedido, Long>, o T do Crud vale Pedido. */
    static Map<String, String> genericos(List<Tipo> linha) {
        Tipo pai = linha.get(linha.size() - 1);
        Map<String, String> vale = new LinkedHashMap<>();
        pai.genericos.forEach(g -> vale.put(g, g));
        for (int i = linha.size() - 2; i >= 0 && !vale.isEmpty(); i--) {
            Tipo filha = linha.get(i);
            Tipo acima = linha.get(i + 1);
            List<String> valores = filha.assinaturas.stream().filter(a -> curto(a).equals(acima.nome) && a.contains("<")).findFirst()
                    .map(a -> separar(a.substring(a.indexOf('<') + 1, a.lastIndexOf('>')))).orElse(List.of());
            Map<String, String> passo = new LinkedHashMap<>();
            for (int g = 0; g < acima.genericos.size() && valores.size() == acima.genericos.size(); g++) {
                passo.put(acima.genericos.get(g), valores.get(g));
            }
            vale.replaceAll((k, v) -> comGenericos(v, passo));
        }
        return vale;
    }

    /** Separa por virgula, sem cortar o que esta dentro de outro par de sinais: Map<String, Long>, Pedido. */
    static List<String> separar(String s) {
        List<String> l = new ArrayList<>();
        int nivel = 0;
        int ini = 0;
        for (int i = 0; i <= s.length(); i++) {
            char c = i == s.length() ? ',' : s.charAt(i);
            nivel += c == '<' ? 1 : c == '>' ? -1 : 0;
            if (c == ',' && (nivel == 0 || i == s.length())) {
                l.add(s.substring(ini, i).trim());
                ini = i + 1;
            }
        }
        return l;
    }

    static String comGenericos(String tipo, Map<String, String> vale) {
        return vale.isEmpty() ? tipo : Pattern.compile("(?<![\\w.])\\w+(?!\\w)").matcher(tipo).replaceAll(m -> Matcher.quoteReplacement(vale.getOrDefault(m.group(), m.group())));
    }

    /**
     * As rotas que uma classe atende no endereco dado: os metodos dela e os que ela herda. O metodo com @Path e sem verbo entrega a chamada a outra classe, e as rotas dela entram com o caminho inteiro.
     * Um metodo redefinido com anotacao propria esconde o de cima, como no JAX-RS. Se a anotacao propria nao for verbo nem @Path, a rota deixa de existir (medido no Liberty: 404).
     */
    static void rotasDaClasse(List<Map<String, Object>> rs, Tipo dono, String base, List<Object> antes, String abertaPor, List<Tipo> trilha, Set<Tipo> usadas) {
        List<List<Tipo>> linhas = heranca(dono);
        List<Object> deTodas = new ArrayList<>(antes);
        linhas.forEach(l -> deTodas.addAll(detalhados(l.get(l.size() - 1).parametros, 0)));
        Set<String> jaVistos = new LinkedHashSet<>();
        for (List<Tipo> linha : linhas) {
            Tipo t = linha.get(linha.size() - 1);
            Map<String, String> vale = genericos(linha);
            Set<String> daqui = new LinkedHashSet<>();
            if (!t.metodos.isEmpty()) {
                usadas.add(t);
            }
            String classe = dono.nome + abertaPor + (dono == t ? "" : " (anotado em " + t.nome + ")");
            for (Map<String, Object> m : t.metodos) {
                String assinatura = m.get("metodo") + "/" + ((List<?>) m.get("parametros")).size();
                daqui.add(assinatura);
                if (jaVistos.contains(assinatura)) {
                    continue;
                }
                String caminho = juntar(base, (String) m.get("path"));
                String retorno = comGenericos(String.valueOf(m.get("retorno")), vale);
                List<Object> ps = new ArrayList<>(deTodas);
                ps.addAll(detalhados(comTipos((List<?>) m.get("parametros"), vale), 0));
                if (m.get("verbo") == null) {
                    Tipo sub = subRecurso(retorno);
                    if (sub == null || trilha.contains(sub)) {
                        AVISOS.add("O m\u00e9todo " + t.nome + "." + m.get("metodo") + " entrega a chamada a outra classe (" + retorno + "), e n\u00e3o achei os m\u00e9todos dela ou ela volta para si mesma. "
                                + "Declare as rotas dele, com o caminho inteiro, em rotas-extra.json.");
                        continue;
                    }
                    List<Tipo> adiante = new ArrayList<>(trilha);
                    adiante.add(sub);
                    rotasDaClasse(rs, sub, caminho, ps, " (aberta por " + t.nome + "." + m.get("metodo") + ")", adiante, usadas);
                    continue;
                }
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("verbo", m.get("verbo"));
                r.put("caminho", caminho);
                r.put("classe", classe);
                r.put("metodo", m.get("metodo"));
                r.put("consome", m.get("consome") != null ? m.get("consome") : linhas.stream().map(l -> l.get(l.size() - 1).consome).filter(c -> c != null).findFirst().orElse(null));
                r.put("produz", m.get("produz") != null ? m.get("produz") : linhas.stream().map(l -> l.get(l.size() - 1).produz).filter(c -> c != null).findFirst().orElse(null));
                r.put("retorno", retorno);
                r.put("parametros", ps);
                r.put("onde", m.get("onde"));
                if (caminho.contains("?")) {
                    AVISOS.add("Caminho com constante que n\u00e3o consegui resolver em " + m.get("onde") + ".");
                }
                rs.add(r);
            }
            jaVistos.addAll(daqui);
            jaVistos.addAll(t.escondem);
        }
    }

    @SuppressWarnings("unchecked")
    static List<Object> comTipos(List<?> parametros, Map<String, String> vale) {
        List<Object> l = new ArrayList<>();
        for (Object o : parametros) {
            Map<String, Object> p = new LinkedHashMap<>((Map<String, Object>) o);
            p.computeIfPresent("tipo", (k, v) -> comGenericos(String.valueOf(v), vale));
            l.add(p);
        }
        return l;
    }

    /** A classe que um localizador devolve: ela mesma, a que esta dentro de Class, ou a unica daqui que implementa a interface devolvida. */
    static Tipo subRecurso(String retorno) {
        Matcher m = Pattern.compile("(?:java\\.lang\\.)?Class<(?:\\?\\s*extends\\s+)?(.+)>").matcher(retorno);
        String nome = curto(m.matches() ? m.group(1) : retorno);
        Tipo t = TIPOS.get(nome);
        if (t != null && heranca(t).stream().anyMatch(l -> !l.get(l.size() - 1).metodos.isEmpty())) {
            return t;
        }
        List<Tipo> filhos = TIPOS.values().stream().filter(f -> f.supertipos.contains(nome) && !f.metodos.isEmpty()).collect(Collectors.toList());
        return filhos.size() == 1 ? filhos.get(0) : null;
    }

    // ------------------------------------------------------------------ sinais

    /** As linhas da tabela de diferencas que este servico tem chance de acionar, com o lugar de cada uma. */
    static List<Map<String, Object>> sinais(List<Map<String, Object>> rotas, Map<String, Object> config, List<Path> arquivos) throws IOException {
        for (Tipo t : TIPOS.values()) {
            boolean rota = t.path != null || !t.metodos.isEmpty();
            String comEstado = codigoDoEstado(t, rota);
            for (Campo c : t.campos) {
                String tipo = curto(c.tipo);
                boolean injetado = c.anotacoes.keySet().stream().anyMatch(INJECAO::contains);
                boolean daChamada = c.anotacoes.keySet().stream().anyMatch(a -> PARAMS.contains(a) && !a.equals("Context"));
                if (comEstado != null && (daChamada || !injetado && (t.escritos.contains(c.nome) || NAO_COMPARTILHA.contains(tipo) || COLECOES.contains(tipo) && c.criado))) {
                    sinal(comEstado, c.onde + " (" + t.nome + "." + c.nome + ")");
                }
                if (t.dados()) {
                    campoDeDados(t, c, tipo);
                }
                if (!regras(c.anotacoes.keySet()).isEmpty()) {
                    sinal("F11", c.onde);
                }
            }
            if (t.dados()) {
                t.leitores.forEach((g, onde) -> {
                    String nome = g.replaceFirst("^(get|is)", "");
                    if (nome.matches("[A-Z]{2}.*")) {
                        sinal("A4", onde + " (" + t.nome + "." + g + ")");
                    } else if (nome.matches("[a-z][A-Z].*")) {
                        sinal("A3", onde + " (" + t.nome + "." + g + ")");
                    }
                });
            }
            if (t.enumeracao && t.toStringProprio) {
                sinal("B3", t.onde + " (" + t.nome + ")");
            }
        }
        Map<String, List<String>> mesmoEndereco = new LinkedHashMap<>();
        for (Map<String, Object> r : rotas) {
            sinaisDaRota(r);
            String modelo = r.get("verbo") + " " + String.valueOf(r.get("caminho")).replaceAll("\\{[^/]*\\}", "{}");
            mesmoEndereco.computeIfAbsent(modelo, k -> new ArrayList<>()).add(r.get("id") + " " + r.get("onde"));
        }
        mesmoEndereco.values().stream().filter(l -> l.size() > 1).forEach(l -> l.forEach(o -> sinal("E20", o)));
        doServidorEDoJava(rotas, config, arquivos);
        tratadoresEFiltros(rotas);
        ROTAS_DO_SERVIDOR.forEach(r -> sinal("E16", r.get("caminho") + ", " + r.get("onde")));
        transacoes();
        Stream.of("AroundInvoke", "Interceptors").flatMap(x -> USOS.getOrDefault(x, List.of()).stream()).forEach(o -> sinal("H14", o));
        String motor = motorDeJson(config);
        INV.put("motorJson", motor);
        INV.put("propriedadeDoJson", propriedadeDoJson(motor, config));
        sinal("B5", motor);
        if (motor.startsWith("do servidor")) {
            Stream.of("XmlElement", "XmlTransient", "XmlAttribute").flatMap(a -> USOS.getOrDefault(a, List.of()).stream()).forEach(o -> sinal("A10", o));
            DO_JACKSON.stream().sorted().flatMap(a -> USOS.getOrDefault(a, List.of()).stream()).forEach(o -> sinal("A11", o));
        } else {
            MAPPERS.forEach(o -> sinal(o.contains("WRITE_DATES_AS_TIMESTAMPS") ? "B9" : "B8", o));
            DATA_EM_TEXTO.forEach(o -> sinal("B9", o));
            if (REGRAS_DE_NOMES.size() > 1) {
                AVISOS.add("O servi\u00e7o tem ObjectMapper com regras de nome diferentes: " + REGRAS_DE_NOMES + ". Os nomes de campo do invent\u00e1rio seguem a primeira. Confira com uma resposta gravada.");
            }
        }
        validacaoLigada(config);
        String tudo = String.valueOf(config);
        if (tudo.matches("(?s).*(-Xgcpolicy|-Xshareclasses|-Xscmx|-Xquickstart|MaxPermSize|UseConcMarkSweepGC|UseParNewGC|-Xdisableexplicitgc|-Xverbosegclog).*")) {
            config.forEach((k, v) -> {
                if (k.endsWith("jvm.options") || k.endsWith("server.env")) {
                    sinal("G11", k);
                }
            });
        }
        if (tudo.matches("(?s).*(keyStore|sslDefault|ssl=|httpsPort).*")) {
            sinal("G10", "configura\u00e7\u00e3o do servidor");
            sinal("G13", "configura\u00e7\u00e3o do servidor");
        }
        if (tudo.matches("(?s).*(appSecurity|security-constraint=).*") || USOS.containsKey("RolesAllowed")) {
            sinal("F16", "o servi\u00e7o antigo tem seguran\u00e7a declarada; confira filtros e pap\u00e9is");
        }
        Stream.of("RolesAllowed", "DenyAll", "ServletSecurity").flatMap(a -> USOS.getOrDefault(a, List.of()).stream()).forEach(o -> Stream.of("F33", "F34", "F35").forEach(f -> sinal(f, o)));
        for (Path p : arquivos) {
            String n = p.getFileName().toString();
            if (n.matches("(server\\.xml|jvm\\.options|server\\.env|Dockerfile.*|Containerfile|.*\\.sh)") && Files.readString(p, StandardCharsets.ISO_8859_1).matches("(?s).*(user\\.timezone|America/|\\bTZ\\b).*")) {
                sinal("G7", rel(p));
            }
        }
        List<Map<String, Object>> l = new ArrayList<>();
        for (String linha : DIFERENCAS.strip().split("\n")) {
            String[] c = linha.split("\\|");
            if (SINAIS.containsKey(c[0])) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("codigo", c[0]);
                m.put("muda", c[1]);
                m.put("decisao", c[4]);
                m.put("ajuste", c[5]);
                m.put("ajusteCxf", c[6]);
                if (!c[7].equals("-")) {
                    m.put("provas", c[7]);
                }
                m.put("cxf", c[2]);
                m.put("mvc", c[3]);
                m.put("onde", new ArrayList<>(SINAIS.get(c[0])));
                l.add(m);
            }
        }
        return l;
    }

    /** O que se ve no web.xml, na pasta publica, nos servlets e nos arquivos de mensagem, e nao em uma linha de codigo. */
    @SuppressWarnings("unchecked")
    static void doServidorEDoJava(List<Map<String, Object>> rotas, Map<String, Object> config, List<Path> arquivos) throws IOException {
        config.forEach((arquivo, v) -> {
            if (arquivo.endsWith("web.xml") && v instanceof Map<?, ?> w) {
                Map.of("error-page", "F41", "session-config", "F46", "context-param", "E28").forEach((tag, codigo) -> {
                    if (w.containsKey(tag)) {
                        sinal(codigo, arquivo + " (" + tag + ")");
                    }
                });
            }
        });
        if (INV.get("arquivosPublicos") instanceof Collection<?> publicos) {
            sinal("E27", "src/main/webapp (" + publicos.size() + " arquivo(s): " + poucos(publicos.stream().map(String::valueOf).collect(Collectors.toList())) + ")");
        }
        for (Tipo t : TIPOS.values()) {
            if (t.jar == null && !t.abstrata && t.supertipos.stream().anyMatch(p -> p.matches("(Http|Generic)Servlet"))) {
                sinal("E29", t.onde + " (" + t.nome + ")");
            }
            if (t.jar == null && t.supertipos.contains("HttpServletRequestWrapper")) {
                sinal("E33", t.onde + " (" + t.nome + ")");
            }
            t.campos.stream().filter(c -> t.jar == null && curto(c.tipo).equals("HttpServletResponse")).forEach(c -> sinal("F45", c.onde + " (" + t.nome + "." + c.nome + ")"));
        }
        boolean comPost = rotas.stream().anyMatch(r -> "POST".equals(r.get("verbo")));
        LE_PARAMETRO.forEach((classe, linhas) -> {
            Tipo t = TIPOS.get(classe);
            boolean antesDaRota = t != null && t.supertipos.stream().anyMatch(p -> p.matches("Filter|(Http|Generic)Servlet|HttpServletRequestWrapper"));
            if (comPost && !antesDaRota) {
                linhas.forEach(o -> sinal("E32", o));
            }
        });
        CONEXOES.forEach((classe, linhas) -> {
            if (!COM_ACCEPT.contains(classe)) {
                linhas.forEach(o -> sinal("G18", o));
            }
        });
        // O Hibernate Validator abre o ValidationMessages do mesmo jeito, sem ninguem pedir no codigo.
        for (Path p : arquivos) {
            String r = rel(p);
            if (!r.endsWith(".properties") || r.contains("src/test/")) {
                continue;
            }
            String nome = r.replaceFirst(".*?src/main/resources/", "").replaceFirst("(_[a-zA-Z]{2,3}){0,3}\\.properties$", "");
            if ((nome.equals("ValidationMessages") || MENSAGENS.contains("") || MENSAGENS.contains(nome)) && acentoEmUtf8(Files.readAllBytes(p))) {
                sinal("G22", r);
            }
        }
    }

    /** Se ha letra acentuada escrita em UTF-8. Em ISO-8859-1, o Java novo percebe o erro e le como o antigo. */
    static boolean acentoEmUtf8(byte[] b) {
        boolean tem = false;
        for (byte x : b) {
            tem |= x < 0;
        }
        try {
            StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b));
            return tem;
        } catch (java.nio.charset.CharacterCodingException e) {
            return false;
        }
    }

    /** Os tipos dos campos que o corpo do pedido preenche, com os das classes de dentro. */
    static Set<String> tiposDoCorpo(Tipo t, Set<String> vistos) {
        Set<String> r = new LinkedHashSet<>();
        if (t == null || !vistos.add(t.nome)) {
            return r;
        }
        for (Campo c : t.campos) {
            for (String p : c.tipo.split("[<>,\\s\\[\\]?]+")) {
                r.add(p.equals("java.sql.Date") ? p : curto(p));
                r.addAll(tiposDoCorpo(TIPOS.get(curto(p)), vistos));
            }
        }
        r.addAll(tiposDoCorpo(t.pai == null ? null : TIPOS.get(t.pai), vistos));
        return r;
    }

    /** Quem trata erro e quem mexe em toda chamada. No Spring, a pe\u00e7a parecida roda em outra hora ou recebe outro erro. */
    @SuppressWarnings("unchecked")
    static void tratadoresEFiltros(List<Map<String, Object>> rotas) {
        List<String> gerais = new ArrayList<>();
        int tratadores = 0;
        boolean trataValidacao = false;
        for (Tipo t : TIPOS.values()) {
            String quem = t.onde + " (" + t.nome + ")";
            List<String> cs = contratos(t);
            if (t.jar != null && t.anotacoes.stream().anyMatch(Set.of("WebServlet", "WebFilter", "WebListener", "Interceptor")::contains)) {
                sinal("E23", quem);
            }
            if (t.abstrata || cs.isEmpty()) {
                continue;
            }
            if (emUso(t, cs).equals("n\u00e3o")) {
                if (t.jar == null) {
                    sinal("E22", quem);
                }
                continue;
            }
            if (t.jar != null && !emUso(t, cs).startsWith("n\u00e3o")) {
                sinal("E23", quem);
                if (cs.stream().anyMatch(a -> a.matches(".*ContextResolver<(.*\\.)?ObjectMapper>")) && !jsonDoServidor) {
                    sinal("B8", quem);
                }
            }
            for (String a : cs) {
                Matcher m = Pattern.compile("(?:.*\\.)?ExceptionMapper<(?:.*\\.)?(\\w+)>").matcher(a);
                if (m.matches()) {
                    tratadores++;
                    trataValidacao |= m.group(1).matches("ConstraintViolationException|ValidationException");
                    if (ERROS_GERAIS.contains(m.group(1))) {
                        gerais.add(quem);
                    }
                }
            }
            if (cs.stream().anyMatch(a -> curto(a).equals("ContainerRequestFilter")) && !t.anotacoes.contains("PreMatching")) {
                sinal("E19", quem);
            }
            if (cs.stream().anyMatch(a -> curto(a).equals("ContainerResponseFilter"))) {
                sinal("F32", quem);
            }
        }
        boolean valida = SINAIS.containsKey("F11") || rotas.stream().flatMap(r -> ((List<Object>) r.get("parametros")).stream())
                .anyMatch(o -> ((Map<String, Object>) o).containsKey("valida"));
        for (String quem : gerais) {
            sinal("F21", quem);
            if (tratadores > 1) {
                sinal("F23", quem);
            }
            if (valida && !trataValidacao) {
                sinal("F25", quem);
            }
        }
    }

    /** Que linha da tabela trata o campo alterado desta classe. Null quando o objeto ja era um so para todos, ou quando ninguem o injeta. */
    static String codigoDoEstado(Tipo t, boolean rota) {
        if (rota || t.anotacoes.stream().anyMatch(UM_POR_CHAMADA::contains)) {
            return "A1";
        }
        if (t.anotacoes.contains("Stateless") || t.anotacoes.contains("Stateful") || t.anotacoes.contains("MessageDriven")) {
            return "H2";
        }
        if (t.anotacoes.contains("SingletonEjb")) {
            return "H3";
        }
        boolean injetada = INJETADOS.contains(t.nome) || t.supertipos.stream().anyMatch(INJETADOS::contains);
        return injetada && !t.enumeracao && !t.interfaceJava && t.anotacoes.stream().noneMatch(COM_ESCOPO::contains) ? "H1" : null;
    }

    /** O que o servidor fazia em volta dos EJBs: transacao, excecao embrulhada e a hora em que o objeto nasce. */
    static void transacoes() {
        boolean grava = Stream.of("javax.persistence", "java.sql", "javax.sql", "javax.jms").anyMatch(IMPORTS::containsKey);
        boolean temEjb = TIPOS.values().stream().anyMatch(Tipo::ejb);
        for (String embrulho : List.of("EJBException", "EJBTransactionRolledbackException")) {
            CAPTURADAS.getOrDefault(embrulho, List.of()).forEach(o -> sinal("H7", o + " (" + embrulho + ")"));
            TIPOS.values().stream().filter(o -> !o.abstrata && contratos(o).stream().anyMatch(a -> a.matches(".*ExceptionMapper<(.*\\.)?" + embrulho + ">"))).forEach(o -> sinal("H7", o.onde + " (" + embrulho + ")"));
        }
        for (Tipo t : TIPOS.values()) {
            String quem = t.onde + " (" + t.nome + ")";
            boolean emTransacao = t.ejb() && !t.transacaoManual || t.anotacoes.contains("Transactional");
            if (grava && t.ejb() && !t.transacaoManual) {
                sinal("H4", quem);
            }
            Tipo pai = t.pai == null ? null : TIPOS.get(t.pai);
            if (grava && emTransacao && pai != null && pai.metodosPublicos > 0 && !pai.ejb() && !pai.anotacoes.contains("Transactional")) {
                sinal("H5", pai.onde + " (" + pai.nome + ", base de " + t.nome + ")");
            }
            if (temEjb && deExecucao(t, 0) && !t.anotacoes.contains("ApplicationException")) {
                List<String> trata = new ArrayList<>(CAPTURADAS.getOrDefault(t.nome, List.of()));
                TIPOS.values().stream().filter(o -> !o.abstrata && contratos(o).stream().anyMatch(a -> a.matches(".*ExceptionMapper<(.*\\.)?" + t.nome + ">"))).forEach(o -> trata.add(o.onde));
                trata.forEach(o -> sinal("H7", o + " (" + t.nome + ")"));
            }
            boolean nasceDepois = t.anotacoes.contains("ApplicationScoped") || t.anotacoes.contains("Singleton") || t.anotacoes.contains("SingletonEjb") && !t.anotacoes.contains("Startup");
            if (nasceDepois && t.posConstrutor != null) {
                sinal("H12", t.posConstrutor + " (" + t.nome + ")");
            }
        }
    }

    static boolean deExecucao(Tipo t, int nivel) {
        return t.pai != null && nivel < 6 && (EXCECOES_DE_EXECUCAO.contains(t.pai) || TIPOS.containsKey(t.pai) && deExecucao(TIPOS.get(t.pai), nivel + 1));
    }

    static void campoDeDados(Tipo t, Campo c, String tipo) {
        String onde = c.onde + " (" + t.nome + "." + c.nome + ")";
        if (c.nome.matches("[a-z][A-Z].*") && (c.publico || t.anotacoes.stream().anyMatch(LOMBOK::contains))) {
            sinal("A3", onde);
            sinal("A4", onde);
        }
        if (c.tipo.equals("java.sql.Date") || tipo.equals("Optional")) {
            sinal("B6", onde);
        } else if (Set.of("Date", "Calendar", "Timestamp", "XMLGregorianCalendar").contains(tipo)) {
            sinal("B1", onde);
        } else if (Set.of("LocalDate", "LocalDateTime", "LocalTime", "OffsetDateTime", "ZonedDateTime", "Instant", "YearMonth", "Year", "Duration", "Period").contains(tipo)) {
            sinal("B2", onde);
        } else if (Set.of("double", "Double", "float", "Float").contains(tipo)) {
            sinal("G4", onde);
        } else if (Set.of("Locale", "TimeZone").contains(tipo)) {
            sinal("B7", onde);
        } else if (TIPOS.containsKey(tipo) && !TIPOS.get(tipo).enumeracao && TIPOS.get(tipo).construtorDeTexto) {
            sinal("C8", onde);
        }
    }

    @SuppressWarnings("unchecked")
    static void sinaisDaRota(Map<String, Object> r) {
        String onde = r.get("id") + " " + r.get("onde");
        String retorno = String.valueOf(r.get("retorno"));
        if (retorno.equals("void")) {
            sinal("F2", onde);
        }
        if (String.valueOf(r.get("produz")).contains("text/plain")) {
            sinal("F5", onde);
        }
        if (r.get("produz") == null && !retorno.equals("void")) {
            sinal("F28", onde);
        }
        if (r.get("consome") != null && "GET".equals(r.get("verbo"))) {
            sinal("E17", onde);
        }
        if (String.valueOf(r.get("consome")).contains("multipart")) {
            Stream.of("C14", "C16", "C17", "C18").forEach(c -> sinal(c, onde));
        }
        if (Set.of("File", "InputStream").contains(curto(retorno))) {
            sinal("A14", onde);
        }
        for (Object o : (List<Object>) r.get("parametros")) {
            Map<String, Object> p = (Map<String, Object>) o;
            String origem = String.valueOf(p.get("origem"));
            String tipo = curto(String.valueOf(p.get("tipo")));
            String quem = onde + " (" + p.getOrDefault("nome", "corpo") + ")";
            Tipo t = TIPOS.get(tipo);
            if (p.containsKey("regras")) {
                sinal("F11", quem);
            }
            if (tipo.equals("HttpServletResponse")) {
                sinal("F45", onde);
            }
            if (origem.equals("FormParam") && !"POST".equals(r.get("verbo"))) {
                sinal("C20", onde);
            }
            if (origem.equals("corpo")) {
                String consome = String.valueOf(r.get("consome"));
                boolean qualquerCorpo = r.get("consome") == null && tipo.matches("String|byte\\[\\]|InputStream|Reader|File|MultivaluedMap.*");
                if (!"POST".equals(r.get("verbo")) && (qualquerCorpo || consome.contains("form-urlencoded") || consome.contains("*/*"))) {
                    sinal("C20", onde);
                }
                if (tipo.equals("String")) {
                    sinal("C11", onde);
                    if (consome.contains("form-urlencoded")) {
                        sinal("D14", onde);
                    }
                    continue;
                }
                if (consome.contains("xml")) {
                    sinal("C12", onde);
                    sinal("C19", onde);
                } else if (String.valueOf(r.get("classe")).contains("(aberta por ")) {
                    sinal("C15", onde);
                }
                if (!Set.of("UriInfo", "HttpHeaders", "Request", "SecurityContext", "AsyncResponse", "HttpServletRequest", "HttpServletResponse").contains(tipo)
                        && !consome.matches(".*(form|text/|octet).*")) {
                    Stream.of("C1", "C2", "C4", "C5", "C6", "C7").forEach(c -> sinal(c, onde));
                    if (t != null && t.campos.stream().anyMatch(c -> PRIMITIVOS.contains(c.tipo))) {
                        sinal("C3", onde + " (" + tipo + ")");
                    }
                    Set<String> campos = new LinkedHashSet<>();
                    Stream.of(String.valueOf(p.get("tipo")).split("[<>,\\s\\[\\]?]+")).forEach(c -> campos.addAll(tiposDoCorpo(TIPOS.get(curto(c)), new HashSet<>())));
                    if (campos.stream().anyMatch(c -> NUMEROS.contains(c) || PRIMITIVOS.contains(c) || c.matches("Boolean|Character") || TIPOS.containsKey(c) && TIPOS.get(c).enumeracao)) {
                        sinal("C13", onde + " (" + tipo + ")");
                    }
                    if (campos.stream().anyMatch(c -> c.matches("Date|java\\.sql\\.Date|Calendar|GregorianCalendar|Timestamp|Time"))) {
                        sinal("C21", onde + " (" + tipo + ")");
                    }
                }
                continue;
            }
            if (origem.equals("FormParam")) {
                Stream.of("C9", "C18", "A12", "D12").forEach(c -> sinal(c, quem));
            }
            if (origem.equals("CookieParam")) {
                sinal("D7", quem);
                sinal("A13", quem);
                if (PRIMITIVOS.contains(tipo) && p.get("padrao") == null) {
                    sinal("D11", quem);
                }
            }
            if (!Set.of("PathParam", "QueryParam", "HeaderParam", "FormParam", "CookieParam", "MatrixParam").contains(origem)) {
                continue;
            }
            boolean caminho = origem.equals("PathParam");
            if (!caminho && p.get("padrao") == null) {
                sinal("D1", quem);
            } else if (!caminho && !PRIMITIVOS.contains(tipo)) {
                sinal("D9", quem);
            }
            if (Set.of("Boolean", "Date", "Character", "char").contains(tipo)) {
                sinal("D10", quem);
            }
            if (COLECOES.contains(tipo) || tipo.equals("SortedSet")) {
                sinal("A5", quem);
            } else if (tipo.equals("String")) {
                if (!caminho) {
                    sinal("A9", quem);
                } else if (String.valueOf(r.get("caminho")).endsWith("}")) {
                    sinal("F17", quem);
                }
            } else {
                sinal("D2", quem);
                if (NUMEROS.contains(tipo)) {
                    sinal("D8", quem);
                }
                if (!caminho && NUMEROS.contains(tipo)) {
                    sinal("D3", quem);
                } else if (tipo.equalsIgnoreCase("boolean")) {
                    sinal("A6", quem);
                } else if (t != null && t.enumeracao) {
                    sinal(t.fromString ? "D6" : "D4", quem);
                } else if (t != null) {
                    sinal("D5", quem);
                }
            }
        }
    }

    /** O JSON do servidor ignora as anotacoes do Jackson, tambem para o nome do campo. */
    static boolean jsonDoServidor;

    /** Que motor de JAX-RS atende hoje. As diferencas e a camada de compatibilidade foram medidas com um so: o jaxrs-2.0 do Liberty. */
    static void motorDeRotas(Map<String, Object> config) {
        Set<String> motores = new TreeSet<>();
        for (Object o : config.values()) {
            if (o instanceof Map<?, ?> m && m.get("features") instanceof List<?> fs) {
                for (Object f : fs) {
                    String n = String.valueOf(f).toLowerCase(Locale.ROOT);
                    if (n.startsWith("jaxrs-") || n.startsWith("restfulws-")) {
                        motores.add(n);
                    } else if (n.matches("(webprofile|javaee)-7.*")) {
                        motores.add("jaxrs-2.0");
                    } else if (n.matches("(webprofile|javaee|jakartaee)-(8|9|1\\d).*")) {
                        motores.add(n);
                    }
                }
            }
        }
        Matcher m = Pattern.compile("[\\w.-]+:(jersey-container-servlet(-core)?|jersey-servlet|jersey-bundle|resteasy-jaxrs|resteasy-servlet-initializer|cxf-rt-frontend-jaxrs|wink-server):[^,\\]]*:(compile|runtime)")
                .matcher(String.valueOf(config));
        String depois = " As diferen\u00e7as e a camada de compatibilidade foram medidas com o jaxrs-2.0 do Liberty. A grava\u00e7\u00e3o continua valendo como contrato, mas espere mais diferen\u00e7as na compara\u00e7\u00e3o e escreva isso na decis\u00e3o D01.";
        if (m.find()) {
            motores.add(m.group(1) + ", no WAR");
            AVISOS.add("O WAR traz o pr\u00f3prio motor de JAX-RS (" + m.group(1) + "). Confira no server.xml qual dos dois atende." + depois);
        } else if (!motores.isEmpty() && !motores.contains("jaxrs-2.0")) {
            AVISOS.add("O server.xml liga " + String.join(", ", motores) + "." + depois);
        }
        INV.put("motorJaxrs", motores.isEmpty() ? "n\u00e3o achei: confira a feature do server.xml" : String.join(", ", motores));
    }

    /** Quem le e grava os objetos do banco. O Spring Boot troca o motor do Liberty por outro se ninguem escolher. */
    static void motorDeJpa(List<Path> arquivos, Map<String, Object> config) throws IOException {
        List<String> usos = Stream.of("PersistenceContext", "PersistenceUnit").flatMap(a -> USOS.getOrDefault(a, List.of()).stream()).collect(Collectors.toList());
        if (usos.isEmpty() && !IMPORTS.containsKey("javax.persistence")) {
            return;
        }
        String provedor = null;
        for (Path p : arquivos) {
            if (p.getFileName().toString().equals("persistence.xml")) {
                Matcher m = Pattern.compile("<(?:\\w+:)?provider>\\s*([\\w.$]+)").matcher(Files.readString(p, StandardCharsets.UTF_8));
                provedor = m.find() ? m.group(1) + " (" + rel(p) + ")" : provedor;
            }
        }
        String tudo = String.valueOf(config).toLowerCase(Locale.ROOT);
        Matcher doWar = Pattern.compile("[\\w.-]+:(hibernate-(?:core|entitymanager)|openjpa(?:-all)?|eclipselink|org\\.eclipse\\.persistence\\.jpa):[^,\\]]*:(?:compile|runtime)").matcher(tudo);
        String motor = provedor != null ? provedor : doWar.find() ? doWar.group(1) + ", no WAR"
                : tudo.matches("(?s).*\\bjpa(container)?-2\\.0\\b.*") ? "OpenJPA, do servidor (jpa-2.0)"
                : tudo.matches("(?s).*(\\bjpa-2\\.[12]\\b|\\b(javaee|webprofile)-[78]).*") ? "EclipseLink, do servidor" : "n\u00e3o achei: confira a feature do server.xml";
        INV.put("motorJpa", motor);
        if (motor.startsWith("EclipseLink") || motor.contains("eclipse.persistence") || motor.startsWith("eclipselink")) {
            (usos.isEmpty() ? List.of(motor) : usos).forEach(o -> sinal("H13", o));
        } else {
            AVISOS.add("O motor de JPA \u00e9: " + motor + ". S\u00f3 a troca de EclipseLink foi medida. Leia o references/jpa.md da skill kraken-integracoes e grave mais casos de leitura do banco.");
        }
    }

    /**
     * Quem escreve o JSON hoje: uma biblioteca do WAR ou a do servidor. Muda o que acontece com nulo, data e anotacao de XML.
     * Medido no Liberty 17.0.0.2 com o jackson-jaxrs-json-provider: sem lista no Application, basta o jar estar no WAR; com lista, so vale o que ela cita.
     */
    static String motorDeJson(Map<String, Object> config) {
        String libs = "(jackson-jaxrs-json-provider|jackson-jaxrs|jersey-media-json-jackson|resteasy-jackson2?-provider)";
        List<Tipo> doProjeto = TIPOS.values().stream().filter(Inventario::escreveJson).collect(Collectors.toList());
        List<Tipo> fora = doProjeto.stream().filter(t -> emUso(t, List.of("MessageBodyWriter")).equals("n\u00e3o")).collect(Collectors.toList());
        for (Tipo t : doProjeto) {
            if (!fora.contains(t)) {
                return "biblioteca do WAR (" + t.nome + " em " + t.arquivo + ")";
            }
        }
        String naoUsada = fora.isEmpty() ? "" : "; a classe " + fora.get(0).nome + " n\u00e3o est\u00e1 em uso, porque n\u00e3o tem @Provider ou est\u00e1 fora da lista do Application";
        Matcher m = Pattern.compile("[\\w.-]+:" + libs + ":[^,\\]]*:(compile|runtime)").matcher(String.valueOf(config));
        String lib = m.find() ? m.group() : JARS_DO_WAR.stream().filter(j -> j.matches(libs + "-\\d.*")).findFirst().orElse(null);
        String listada = APPS.stream().filter(a -> a.lista() != null).flatMap(a -> a.lista().stream()).filter(n -> n.matches("\\w*(Jackson|Gson|Json|Johnzon|Moxy)\\w*(Provider|Feature)\\w*") && !TIPOS.containsKey(n)).findFirst().orElse(null);
        if (listada != null) {
            return "biblioteca do WAR (" + listada + ", na lista do Application)" + naoUsada;
        }
        if (lib != null && lib.contains("jackson-jaxrs") && APPS.stream().allMatch(a -> a.lista() != null)) {
            return "do servidor (o WAR traz " + lib + ", e a lista do Application n\u00e3o registra o provider dela)" + naoUsada;
        }
        return lib != null ? "biblioteca do WAR (" + lib + ")" + naoUsada : "do servidor (nenhum provider de JSON no c\u00f3digo nem no pom)" + naoUsada;
    }

    /** O valor de compatibilidade.json: cada vers\u00e3o do Jackson l\u00ea e escreve de um jeito, e a camada precisa saber qual era. */
    static String propriedadeDoJson(String motor, Map<String, Object> config) {
        if (motor.startsWith("do servidor")) {
            return "compatibilidade.json=liberty";
        }
        String libs = config + " " + String.join(" ", JARS_DO_WAR);
        for (String lib : List.of("jackson-databind", "jackson-mapper-asl", "jackson-jaxrs-json-provider", "jackson-jaxrs")) {
            Matcher m = Pattern.compile("(?<![\\w-])" + lib + "[:-](\\d+\\.\\d+[\\w.-]*?)(:(compile|runtime)|\\.jar)").matcher(libs);
            if (m.find()) {
                return "compatibilidade.json=" + m.group(1);
            }
        }
        return libs.contains("jackson") || motor.contains("Jackson")
                ? "compatibilidade.json=PREENCHER: a vers\u00e3o do jackson-databind que o mvn dependency:tree mostra no projeto antigo"
                : "compatibilidade.json=outro";
    }

    static boolean escreveJson(Tipo t) {
        return !t.abstrata && heranca(t).stream().map(l -> l.get(l.size() - 1)).anyMatch(o -> o.supertipos.stream().anyMatch(x -> x.matches("Jackson(Jaxb)?JsonProvider|JacksonJaxbJsonProvider"))
                || o.supertipos.contains("MessageBodyWriter") && String.valueOf(t.produz).contains("json"));
    }

    static void validacaoLigada(Map<String, Object> config) {
        boolean usa = SINAIS.containsKey("F11") || USOS.containsKey("Valid") || IMPORTS.containsKey("javax.validation");
        if (!usa) {
            return;
        }
        List<String> servidores = config.keySet().stream().filter(k -> k.endsWith("server.xml") || k.contains("configDropins/")).collect(Collectors.toList());
        if (servidores.isEmpty()) {
            sinal("A8", "n\u00e3o achei server.xml: confirme no servidor se a feature beanValidation est\u00e1 ligada");
        } else if (servidores.stream().noneMatch(k -> String.valueOf(config.get(k)).matches("(?s).*(beanValidation|webProfile|javaee|jakartaee)-.*"))) {
            sinal("A8", servidores.get(0) + ": o c\u00f3digo tem @Valid ou regras, e o servidor n\u00e3o liga beanValidation");
        }
    }

    /** Os parametros com regras, valores e campos. O @BeanParam vira os parametros que a classe dele junta. */
    @SuppressWarnings("unchecked")
    static List<Object> detalhados(List<?> parametros, int nivel) {
        List<Object> l = new ArrayList<>();
        for (Object o : parametros) {
            Map<String, Object> p = new LinkedHashMap<>((Map<String, Object>) o);
            String tipo = String.valueOf(p.get("tipo"));
            if (p.get("origem").equals("BeanParam")) {
                List<Object> dentro = nivel > 3 ? List.of() : detalhados(doPedido(TIPOS.get(curto(tipo)), 0), nivel + 1);
                if (!dentro.isEmpty()) {
                    dentro.forEach(d -> ((Map<String, Object>) d).putIfAbsent("grupo", curto(tipo)));
                    l.addAll(dentro);
                    continue;
                }
                String aviso = "N\u00e3o achei os par\u00e2metros que o @BeanParam " + tipo + " junta. Se a classe vem de um jar, escreva os casos das rotas dela \u00e0 m\u00e3o.";
                if (!AVISOS.contains(aviso)) {
                    AVISOS.add(aviso);
                }
            }
            String regras = regras(((List<Object>) p.remove("anotacoes")).stream().map(String::valueOf).collect(Collectors.toList()));
            if (!regras.isEmpty()) {
                p.put("regras", regras);
            }
            if (!p.get("origem").equals("Context")) {
                detalhar(p, tipo, 0);
            }
            l.add(p);
        }
        return l;
    }

    /** Os parametros que uma classe recebe em campo, setter ou construtor, com os das classes de que ela herda. */
    static List<Object> doPedido(Tipo t, int nivel) {
        List<Object> l = new ArrayList<>();
        if (t != null && nivel < 6) {
            t.supertipos.forEach(pai -> l.addAll(doPedido(TIPOS.get(pai), nivel + 1)));
            l.addAll(t.parametros);
        }
        return l;
    }

    /** As anotacoes que validam: as do Bean Validation e as que o servico criou com @Constraint. */
    static String regras(Collection<String> anotacoes) {
        return anotacoes.stream().filter(a -> REGRAS.contains(a) || TIPOS.containsKey(a) && TIPOS.get(a).anotacoes.contains("Constraint")).map(a -> "@" + a).collect(Collectors.joining(" "));
    }

    /** O nome do campo no JSON quando o ObjectMapper ou o @JsonNaming troca o nome do Java. */
    static String comRegraDeNomes(String nome, String regra) {
        String r = regra.toUpperCase(Locale.ROOT).replace("_", "");
        if (r.contains("SNAKE") || r.contains("WITHUNDERSCORES")) {
            return r.contains("UPPERSNAKE") ? separado(nome, "_").toUpperCase(Locale.ROOT) : separado(nome, "_");
        } else if (r.contains("KEBAB")) {
            return separado(nome, "-");
        } else if (r.contains("LOWERDOT")) {
            return separado(nome, ".");
        } else if (r.contains("UPPERCAMEL") || r.contains("PASCAL")) {
            return nome.substring(0, 1).toUpperCase(Locale.ROOT) + nome.substring(1);
        }
        return r.contains("LOWERCASE") ? nome.toLowerCase(Locale.ROOT) : nome;
    }

    /** A conta do Jackson: letras maiusculas seguidas contam como uma palavra so (numeroDDD vira numero_ddd). */
    static String separado(String nome, String com) {
        return nome.replaceAll("(?<=[^A-Z_])(?=[A-Z])", com).toLowerCase(Locale.ROOT);
    }

    static List<Object> camposDe(String tipo, int nivel) {
        Tipo t = TIPOS.get(curto(tipo));
        List<Object> l = new ArrayList<>();
        if (t == null || t.enumeracao || nivel > 2) {
            return l;
        }
        for (String pai : t.supertipos) {
            l.addAll(camposDe(pai, nivel + 1));
        }
        for (Campo c : t.campos) {
            if (c.anotacoes.containsKey(jsonDoServidor ? "XmlTransient" : "JsonIgnore")) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            String nome = c.anotacoes.getOrDefault(jsonDoServidor ? "XmlElement" : "JsonProperty", "");
            String regra = jsonDoServidor ? null : t.regraDeNomes != null ? t.regraDeNomes : REGRAS_DE_NOMES.isEmpty() ? null : REGRAS_DE_NOMES.keySet().iterator().next();
            m.put("nome", !nome.isEmpty() ? nome : regra == null ? c.nome : comRegraDeNomes(c.nome, regra));
            m.put("tipo", c.tipo);
            String formato = jsonDoServidor ? "" : c.anotacoes.getOrDefault("JsonFormat", "");
            String regras = (regras(c.anotacoes.keySet()) + (formato.isEmpty() ? "" : " @JsonFormat(" + formato + ")")).trim();
            if (!regras.isEmpty()) {
                m.put("regras", regras);
            }
            detalhar(m, c.tipo, nivel);
            l.add(m);
        }
        return l;
    }

    /** Acrescenta os valores do enum ou os campos do objeto, para quem vai escrever uma chamada de exemplo. */
    static void detalhar(Map<String, Object> m, String tipo, int nivel) {
        Matcher g = Pattern.compile("(?:List|Set|Collection|ArrayList|SortedSet)<(.+)>").matcher(tipo);
        String dentro = g.find() ? g.group(1) : tipo.endsWith("[]") ? tipo.substring(0, tipo.length() - 2) : tipo;
        Tipo t = TIPOS.get(curto(dentro));
        if (t != null && t.enumeracao) {
            m.put("valores", new ArrayList<>(t.valores));
        } else if (t != null) {
            List<Object> cs = camposDe(dentro, nivel + 1);
            if (!cs.isEmpty()) {
                m.put("campos", cs);
            }
        }
    }

    static String juntar(String... partes) {
        String s = Arrays.stream(partes).filter(p -> p != null && !p.isEmpty()).collect(Collectors.joining("/")).replaceAll("/+", "/");
        s = s.startsWith("/") ? s : "/" + s;
        return s.length() > 1 && s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    static List<Object> extensoes() {
        List<Object> l = new ArrayList<>();
        for (Tipo t : TIPOS.values()) {
            List<String> cs = contratos(t);
            boolean temFilha = t.abstrata && TIPOS.values().stream().anyMatch(f -> !f.abstrata && heranca(f).stream().anyMatch(o -> o.get(o.size() - 1) == t));
            if (!cs.isEmpty() && !temFilha && (t.jar == null || !t.abstrata && !emUso(t, cs).startsWith("n\u00e3o"))) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("classe", t.nome);
                m.put("contratos", cs);
                m.put("anotacoes", new ArrayList<>(t.anotacoes));
                m.put("arquivo", t.arquivo);
                m.put("emUso", emUso(t, cs));
                l.add(m);
            }
        }
        return l;
    }

    // ------------------------------------------------------------ configuracao

    static Map<String, Object> lerConfiguracao(List<Path> arquivos) throws Exception {
        Map<String, Object> c = new LinkedHashMap<>();
        Map<String, Object> outros = new LinkedHashMap<>();
        for (Path p : arquivos) {
            String n = p.getFileName().toString();
            String r = rel(p);
            if (r.contains("src/test/")) {
                continue;
            }
            if (n.equals("server.xml") || r.contains("configDropins/") && n.endsWith(".xml")) {
                Document d = xml(p);
                if (d == null) {
                    continue;
                }
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("features", textos(d, "feature"));
                Map<String, Integer> els = new TreeMap<>();
                NodeList fs = d.getDocumentElement().getChildNodes();
                for (int i = 0; i < fs.getLength(); i++) {
                    if (fs.item(i) instanceof Element e) {
                        els.merge(e.getTagName(), 1, Integer::sum);
                        if (Set.of("webApplication", "application", "enterpriseApplication").contains(e.getTagName())) {
                            String cr = e.hasAttribute("contextRoot") ? e.getAttribute("contextRoot") : e.getAttribute("context-root");
                            if (!cr.isEmpty()) {
                                c.put("contexto", juntar(cr));
                            } else if (!c.containsKey("contexto") && !e.getAttribute("name").isEmpty()) {
                                AVISOS.add("O server.xml n\u00e3o diz contextRoot. O Liberty pode usar o nome da aplica\u00e7\u00e3o (" + e.getAttribute("name") + "). Confirme a URL.");
                            }
                        }
                    }
                }
                s.put("elementos", els);
                if (els.containsKey("cors")) {
                    conversa("le", "Origin", r + " (cors)");
                    conversa("escreve", "Access-Control-Allow-Origin", r + " (cors)");
                }
                els.keySet().stream().filter(e -> e.matches("(?i)openidConnectClient|mpJwt|samlWebSso20|oauthProvider|spnego|trustAssociation|safRegistry|socialLogin|authFilter")).forEach(e -> naoCoberta(r + " (" + e + ")"));
                s.put("parentLast", Files.readString(p).contains("parentLast"));
                List<Object> bancos = bancos(d, r);
                if (!bancos.isEmpty()) {
                    s.put("bancos", bancos);
                }
                if (d.getElementsByTagName("jndiEntry").getLength() > 0) {
                    sinal("H11", r + " (jndiEntry)");
                }
                textos(d, "feature").forEach(f -> rotasDoServidor(f, r));
                c.put(r, s);
            } else if (n.equals("ibm-web-ext.xml")) {
                Document d = xml(p);
                NodeList l = d == null ? null : d.getElementsByTagName("context-root");
                if (l != null && l.getLength() > 0) {
                    c.putIfAbsent("contexto", juntar(((Element) l.item(0)).getAttribute("uri")));
                }
                outros.put(r, "extens\u00e3o web da IBM");
            } else if (n.equals("web.xml")) {
                Document d = xml(p);
                if (d != null) {
                    NodeList ms = d.getElementsByTagName("servlet-mapping");
                    for (int i = 0; i < ms.getLength(); i++) {
                        Element e = (Element) ms.item(i);
                        String txt = e.getTextContent().trim().replaceAll("\\s+", " ").toLowerCase();
                        String app = aplicacaoDo(d, textos(e, "servlet-name").stream().map(String::trim).findFirst().orElse(""));
                        boolean geral = txt.contains("ws.rs") || txt.contains("rest") || txt.contains("jersey") || txt.contains("application");
                        for (String padrao : textos(e, "url-pattern")) {
                            if (app != null || geral && TIPOS.values().stream().noneMatch(t -> t.enderecoApp != null)) {
                                String endereco = padrao.trim().replaceAll("/?\\*$", "");
                                String tinha = MAPEADOS.putIfAbsent(app == null ? "" : app, endereco);
                                if (tinha != null && !tinha.equals(endereco)) {
                                    AVISOS.add("O " + r + " d\u00e1 mais de um endere\u00e7o \u00e0s mesmas rotas: " + tinha + " e " + endereco + ". No Liberty 17.0.0.2, s\u00f3 o primeiro respondeu. Chame os dois no servi\u00e7o antigo e, se " + endereco + " responder, declare as rotas dele em rotas-extra.json.");
                                }
                            } else {
                                OUTRAS_ENTRADAS.add("servlet do " + r + " em " + padrao.trim());
                            }
                        }
                    }
                    Map<String, Object> w = new LinkedHashMap<>();
                    for (String tag : List.of("servlet-mapping", "filter-mapping", "listener", "error-page", "security-constraint", "session-config", "welcome-file", "resource-ref", "context-param")) {
                        int q = d.getElementsByTagName(tag).getLength();
                        if (q > 0) {
                            w.put(tag, q);
                        }
                    }
                    List<Object> protegido = protegido(d, r);
                    if (!protegido.isEmpty()) {
                        w.put("protegido", protegido);
                    }
                    if (d.getElementsByTagName("auth-method").getLength() > 0) {
                        w.put("auth-method", textos(d, "auth-method").get(0));
                    }
                    c.put(r, w);
                }
            } else if (n.equals("pom.xml")) {
                c.put(r, pom(p));
            } else if (n.startsWith("Dockerfile") || n.equals("Containerfile")) {
                c.put(r, Files.readAllLines(p).stream().filter(l -> l.trim().toUpperCase().startsWith("FROM ")).map(String::trim).collect(Collectors.toList()));
            } else if (n.equals("jvm.options") || n.equals("server.env") || n.equals("bootstrap.properties")) {
                c.put(r, Files.readAllLines(p).stream().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#"))
                        .map(l -> l.matches("(?i).*(pass|senha|secret|token|key).*=.*") ? l.replaceFirst("=.*", "=[REMOVIDO]") : l).collect(Collectors.toList()));
            } else if (n.matches("(logback.*|log4j.*|beans|persistence|ejb-jar|ibm-.*)\\.(xml|properties|xmi)") || n.matches("application.*\\.(properties|ya?ml)")
                    || n.matches(".*(openapi|swagger).*\\.(ya?ml|json)")) {
                outros.put(r, "presente");
            }
        }
        c.put("outrosArquivos", outros);
        return c;
    }

    /** O Application do projeto que um servlet do web.xml atende: pelo nome do servlet, que pode ser o da classe, ou pelo init-param. */
    static String aplicacaoDo(Document d, String servlet) {
        List<String> nomes = new ArrayList<>(List.of(servlet));
        NodeList ss = d.getElementsByTagName("servlet");
        for (int i = 0; i < ss.getLength(); i++) {
            Element s = (Element) ss.item(i);
            NodeList ps = s.getElementsByTagName("init-param");
            for (int k = 0; k < ps.getLength() && textos(s, "servlet-name").stream().anyMatch(n -> n.trim().equals(servlet)); k++) {
                Element p = (Element) ps.item(k);
                if (textos(p, "param-name").stream().anyMatch(n -> n.trim().endsWith("ws.rs.Application"))) {
                    textos(p, "param-value").forEach(v -> nomes.add(v.trim()));
                }
            }
        }
        return nomes.stream().map(Inventario::curto).filter(n -> TIPOS.containsKey(n) && heranca(TIPOS.get(n)).stream().anyMatch(l -> l.get(l.size() - 1).aplicacao)).findFirst().orElse(null);
    }

    /** O servidor confere quem chama por um caminho que ninguem mediu: a pessoa decide antes da especificacao. */
    static void naoCoberta(String onde) {
        AVISOS.add("O servidor confere quem chama de um jeito que a skill kraken-seguranca n\u00e3o cobre: " + onde + ". Registre a d\u00favida: sem a resposta de uma pessoa, as rotas protegidas n\u00e3o podem ser migradas.");
        Stream.of("F33", "F35").forEach(f -> sinal(f, onde));
    }

    /** Cada endereco que o servidor so libera com senha ou papel: ele responde antes de escolher a rota (F33 e F34). */
    static List<Object> protegido(Document d, String arquivo) {
        List<Object> l = new ArrayList<>();
        textos(d, "auth-method").stream().map(String::trim).filter(a -> !a.equalsIgnoreCase("BASIC")).forEach(a -> naoCoberta(arquivo + " (auth-method " + a + ")"));
        if (textos(d, "transport-guarantee").stream().anyMatch(t -> !t.trim().equalsIgnoreCase("NONE"))) {
            naoCoberta(arquivo + " (transport-guarantee " + String.join(" ", new TreeSet<>(textos(d, "transport-guarantee"))) + ")");
        }
        NodeList cs = d.getElementsByTagName("security-constraint");
        for (int i = 0; i < cs.getLength(); i++) {
            Element c = (Element) cs.item(i);
            boolean exige = c.getElementsByTagName("auth-constraint").getLength() > 0;
            List<String> papeis = textos(c, "role-name");
            for (int k = 0; k < c.getElementsByTagName("web-resource-collection").getLength(); k++) {
                Element w = (Element) c.getElementsByTagName("web-resource-collection").item(k);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("enderecos", textos(w, "url-pattern"));
                m.put("verbos", textos(w, "http-method").isEmpty() ? "todos" : textos(w, "http-method"));
                if (!textos(w, "http-method-omission").isEmpty()) {
                    m.put("menos", textos(w, "http-method-omission"));
                }
                m.put("papeis", exige ? papeis.isEmpty() ? "ningu\u00e9m entra" : papeis : "n\u00e3o exige");
                if (c.getElementsByTagName("transport-guarantee").getLength() > 0) {
                    m.put("transporte", textos(c, "transport-guarantee").get(0));
                }
                l.add(m);
                if (exige) {
                    String onde = arquivo + " (" + String.join(" ", textos(w, "url-pattern")) + ")";
                    Stream.of("F33", "F34", "F35").forEach(f -> sinal(f, onde));
                }
            }
        }
        return l;
    }

    /** Pool e isolamento de cada dataSource. Nunca copia endereco, usuario nem senha. */
    static List<Object> bancos(Document d, String arquivo) {
        List<Object> l = new ArrayList<>();
        NodeList ds = d.getElementsByTagName("dataSource");
        for (int i = 0; i < ds.getLength(); i++) {
            Element e = (Element) ds.item(i);
            Map<String, Object> b = new LinkedHashMap<>();
            String nome = e.hasAttribute("jndiName") ? e.getAttribute("jndiName") : e.getAttribute("id");
            b.put("nome", nome);
            Element cm = null;
            String banco = "";
            for (int k = 0; k < e.getChildNodes().getLength(); k++) {
                if (e.getChildNodes().item(k) instanceof Element f) {
                    if (f.getTagName().equals("connectionManager")) {
                        cm = f;
                    } else if (f.getTagName().startsWith("properties")) {
                        banco = f.getTagName().replaceFirst("^properties\\.?", "");
                    }
                }
            }
            for (int k = 0; cm == null && k < d.getElementsByTagName("connectionManager").getLength(); k++) {
                Element f = (Element) d.getElementsByTagName("connectionManager").item(k);
                cm = !f.getAttribute("id").isEmpty() && f.getAttribute("id").equals(e.getAttribute("connectionManagerRef")) ? f : null;
            }
            String max = cm == null || !cm.hasAttribute("maxPoolSize") ? null : cm.getAttribute("maxPoolSize");
            String isolamento = e.hasAttribute("isolationLevel") ? e.getAttribute("isolationLevel") : null;
            b.put("banco", banco.isEmpty() ? null : banco);
            b.put("maxPoolSize", max == null ? "50 (padr\u00e3o do Liberty)" : max);
            b.put("connectionTimeout", cm == null || !cm.hasAttribute("connectionTimeout") ? "30s (padr\u00e3o do Liberty)" : cm.getAttribute("connectionTimeout"));
            b.put("isolationLevel", isolamento);
            l.add(b);
            sinal("H10", arquivo + " (" + nome + ", " + (max == null ? "sem maxPoolSize: vale 50" : "maxPoolSize " + max) + ")");
            if (isolamento != null) {
                sinal("H9", arquivo + " (" + nome + ", isolationLevel " + isolamento + ")");
            } else if (!banco.startsWith("oracle")) {
                sinal("H9", arquivo + " (" + nome + ", sem isolationLevel; banco " + (banco.isEmpty() ? "n\u00e3o identificado" : banco) + ")");
            }
        }
        return l;
    }

    /** Enderecos que o proprio servidor publica por causa de uma feature, fora do endereco base da aplicacao (E16). */
    static void rotasDoServidor(String feature, String arquivo) {
        Matcher m = Pattern.compile("(?i)([a-z]+)-(\\d+)\\.(\\d+)").matcher(feature.replaceFirst(".*:", ""));
        if (!m.matches()) {
            return;
        }
        String f = m.group(1).toLowerCase();
        double v = Double.parseDouble(m.group(2) + "." + m.group(3));
        List<String> l = new ArrayList<>();
        if (f.equals("mphealth") || f.equals("microprofile") && v >= 1.2) {
            l.add("/health");
            if (f.equals("mphealth") && v >= 2 || f.equals("microprofile") && v >= 3) {
                l.addAll(List.of("/health/live", "/health/ready"));
            }
            if (f.equals("mphealth") && v >= 3.1 || f.equals("microprofile") && v >= 4.1) {
                l.add("/health/started");
            }
        }
        if (f.equals("mpmetrics") || f.equals("microprofile") && v >= 1.2 && v < 7) {
            l.add("/metrics");
        }
        if (f.equals("mpopenapi") || f.equals("openapi") || f.equals("microprofile") && v >= 1.3) {
            l.add("/openapi");
        }
        for (String caminho : l) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("verbo", "GET");
            r.put("caminho", caminho);
            r.put("classe", null);
            r.put("metodo", null);
            r.put("origem", "servidor");
            r.put("consome", null);
            r.put("produz", null);
            r.put("retorno", "");
            r.put("parametros", new ArrayList<>());
            r.put("onde", arquivo + " (feature " + feature + ")");
            if (ROTAS_DO_SERVIDOR.stream().noneMatch(o -> o.get("caminho").equals(caminho))) {
                ROTAS_DO_SERVIDOR.add(r);
            }
        }
        if (f.matches("restconnector|collectivemember|admincenter|batchmanagement|oauth|openidconnectserver|openidconnectclient|sociallogin|samlweb|mpjwt|jwt|acmeca")) {
            AVISOS.add("A feature " + feature + " publica endere\u00e7os pr\u00f3prios do servidor (" + arquivo + "). Confira no messages.log, nas linhas CWWKT0016I, e pergunte se algu\u00e9m usa.");
        }
    }

    static Map<String, Object> pom(Path p) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        Document d = xml(p);
        if (d == null) {
            return m;
        }
        Element raiz = d.getDocumentElement();
        m.put("empacotamento", filho(raiz, "packaging") == null ? "jar" : filho(raiz, "packaging"));
        for (String tag : List.of("maven.compiler.source", "maven.compiler.target", "maven.compiler.release", "java.version")) {
            NodeList l = d.getElementsByTagName(tag);
            if (l.getLength() > 0) {
                m.put(tag, l.item(0).getTextContent().trim());
            }
        }
        List<String> deps = new ArrayList<>();
        NodeList l = d.getElementsByTagName("dependency");
        for (int i = 0; i < l.getLength(); i++) {
            Element e = (Element) l.item(i);
            deps.add(filho(e, "groupId") + ":" + filho(e, "artifactId") + ":" + filho(e, "version") + ":" + (filho(e, "scope") == null ? "compile" : filho(e, "scope")));
        }
        m.put("dependencias", deps);
        return m;
    }

    static String filho(Element e, String tag) {
        for (int i = 0; i < e.getChildNodes().getLength(); i++) {
            if (e.getChildNodes().item(i) instanceof Element f && f.getTagName().equals(tag)) {
                return f.getTextContent().trim();
            }
        }
        return null;
    }

    static List<String> textos(Document d, String tag) {
        return textos(d.getDocumentElement(), tag);
    }

    static List<String> textos(Element e, String tag) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < e.getElementsByTagName(tag).getLength(); i++) {
            l.add(e.getElementsByTagName(tag).item(i).getTextContent().trim());
        }
        return l;
    }

    static Document xml(Path p) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            var b = f.newDocumentBuilder();
            b.setErrorHandler(null);
            return b.parse(new ByteArrayInputStream(Files.readAllBytes(p)));
        } catch (Exception e) {
            AVISOS.add("N\u00e3o consegui ler o XML " + rel(p) + ": " + e.getMessage());
            return null;
        }
    }

    // -------------------------------------------------------------------- jars

    static void acharJars(String pasta, List<Path> arquivos) throws IOException {
        if (pasta != null && !Files.isDirectory(Path.of(pasta))) {
            AVISOS.add("Pasta de jars n\u00e3o existe: " + pasta);
        } else if (pasta != null) {
            try (Stream<Path> s = Files.walk(Path.of(pasta))) {
                s.filter(p -> p.toString().endsWith(".jar")).sorted().forEach(JARS::add);
            }
        }
        arquivos.stream().filter(p -> rel(p).matches("(.*/)?WEB-INF/lib/[^/]+\\.jar")).filter(p -> JARS.stream().noneMatch(j -> j.getFileName().equals(p.getFileName()))).forEach(JARS::add);
        JARS.forEach(j -> JARS_DO_WAR.add(j.getFileName().toString()));
        if (pasta == null && arquivos.stream().anyMatch(p -> p.getFileName().toString().matches("pom\\.xml|build\\.gradle(\\.kts)?"))) {
            AVISOS.add("As bibliotecas do WAR n\u00e3o foram lidas. No Liberty, uma delas pode publicar rota, filtro ou tratador de erro sozinha, e isso some no Spring. Copie as depend\u00eancias e rode de novo com --jars.");
        }
    }

    static List<ZipFile> abrirJars() {
        List<ZipFile> l = new ArrayList<>();
        for (Path p : JARS) {
            try {
                l.add(new ZipFile(p.toFile()));
            } catch (IOException e) {
                avisar("N\u00e3o consegui abrir o jar " + p.getFileName() + ".");
            }
        }
        return l;
    }

    /** O nome completo de cada classe destas unidades. */
    static Set<String> declaradasEm(List<CompilationUnitTree> unidades) {
        Set<String> nomes = new HashSet<>();
        for (CompilationUnitTree u : unidades) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree c, Void x) {
                    nomes.add((pacote(u).isEmpty() ? "" : pacote(u) + ".") + cadeia(getCurrentPath()));
                    return super.visitClass(c, x);
                }
            }.scan(u, null);
        }
        return nomes;
    }

    /** O motor de rotas, o de JSON e as APIs: o inventario trata cada um em outro lugar. */
    static final Pattern DO_MOTOR = Pattern.compile("(javax?|jakarta|sun|com/sun|com/ibm|org/(glassfish|jboss|springframework|codehaus/jackson|apache/(cxf|wink|tomcat|catalina|logging)|eclipse/persistence)|com/fasterxml/jackson)/.*");

    /**
     * As classes das bibliotecas que entram no contrato, escritas de volta como codigo, para passar pela mesma leitura das classes do servico:
     * as que tem anotacao do JAX-RS, de servlet ou de interceptador, e aquelas de que uma classe lida herda.
     * Medido no Liberty 17.0.0.2: a classe anotada dentro de um jar do WAR funciona sem nada no codigo do servico.
     */
    static List<CompilationUnitTree> dasBibliotecas(JavaCompiler jc, StandardJavaFileManager fm, List<CompilationUnitTree> unidades) throws IOException {
        List<JavaFileObject> cascas = new ArrayList<>();
        Set<String> jaLidas = declaradasEm(unidades);
        Deque<String> herdadas = new ArrayDeque<>();
        for (CompilationUnitTree u : unidades) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree c, Void x) {
                    Stream.concat(Stream.ofNullable(c.getExtendsClause()), c.getImplementsClause().stream()).forEach(s -> herdadas.addAll(donas(u, s.toString().replaceAll("<.*", ""))));
                    return super.visitClass(c, x);
                }
            }.scan(u, null);
        }
        List<ZipFile> abertos = abrirJars();
        for (ZipFile z : abertos) {
            String jar = Path.of(z.getName()).getFileName().toString();
            for (ZipEntry e : z.stream().collect(Collectors.toList())) {
                String n = e.getName();
                if (n.equals("META-INF/web-fragment.xml") || n.equals("META-INF/services/javax.servlet.ServletContainerInitializer")) {
                    peloServidor(jar, n, new String(ler(z, e), StandardCharsets.UTF_8));
                }
                if (!n.endsWith(".class") || n.startsWith("META-INF/") || DO_MOTOR.matcher(n).matches()) {
                    continue;
                }
                byte[] b = ler(z, e);
                String bruto = new String(b, StandardCharsets.ISO_8859_1);
                if (bruto.contains("javax/ws/rs/") || bruto.contains("javax/servlet/annotation/") || bruto.contains("javax/interceptor/Interceptor")) {
                    incluir(cascas, jar, b, jaLidas, herdadas, true);
                }
            }
        }
        while (!herdadas.isEmpty()) {
            String n = herdadas.poll();
            for (ZipFile z : abertos) {
                ZipEntry e = jaLidas.contains(n) || DO_MOTOR.matcher(n.replace('.', '/')).matches() ? null : z.getEntry(arquivoDaClasse(n));
                if (e != null) {
                    incluir(cascas, Path.of(z.getName()).getFileName().toString(), ler(z, e), jaLidas, herdadas, false);
                }
            }
        }
        for (ZipFile z : abertos) {
            z.close();
        }
        List<CompilationUnitTree> l = new ArrayList<>();
        if (!cascas.isEmpty()) {
            ((JavacTask) jc.getTask(null, fm, d -> { }, List.of("-proc:none"), null, cascas)).parse().forEach(l::add);
        }
        return l;
    }

    static byte[] ler(ZipFile z, ZipEntry e) throws IOException {
        try (InputStream in = z.getInputStream(e)) {
            return in.readAllBytes();
        }
    }

    static void incluir(List<JavaFileObject> cascas, String jar, byte[] b, Set<String> jaLidas, Deque<String> herdadas, boolean soAnotada) {
        try {
            Compilada c = new Compilada(b);
            String nome = c.nome.replace('/', '.').replace('$', '.');
            if ((c.anotada || !soAnotada) && SourceVersion.isName(nome) && jaLidas.add(nome)) {
                herdadas.addAll(c.supertipos);
                cascas.add(emMemoria(new URI("lib", null, "/" + jar + "!/" + c.nome.replace('$', '.') + ".java", null), c.casca));
            }
        } catch (IOException | RuntimeException | java.net.URISyntaxException e) {
            avisar("N\u00e3o consegui ler uma classe do jar " + jar + " que tem anota\u00e7\u00e3o do servidor. Abra o jar e confira se ele publica rota ou filtro.");
        }
    }

    /** O servlet, o filtro ou a classe de inicio que o jar declara em arquivo, e nao em anotacao. */
    static void peloServidor(String jar, String arquivo, String texto) {
        List<String> nomes = new ArrayList<>();
        Matcher m = Pattern.compile("<(?:servlet|filter|listener)-class>\\s*([\\w.$]+)").matcher(texto);
        while (m.find()) {
            nomes.add(m.group(1));
        }
        if (!arquivo.endsWith(".xml")) {
            texto.lines().map(l -> l.replaceAll("#.*", "").trim()).filter(l -> !l.isEmpty()).forEach(nomes::add);
        }
        nomes.removeIf(n -> DO_MOTOR.matcher(n.replace('.', '/')).matches());
        if (!nomes.isEmpty()) {
            sinal("E23", jar + " (" + arquivo + ": " + poucos(nomes) + ")");
        }
    }

    /** O caminho da classe no jar: a.b.Fora.Dentro vira a/b/Fora$Dentro.class. */
    static String arquivoDaClasse(String nome) {
        StringBuilder sb = new StringBuilder();
        boolean dentro = false;
        for (String p : nome.split("\\.")) {
            sb.append(sb.length() == 0 ? "" : dentro ? "$" : "/").append(p);
            dentro |= !p.isEmpty() && Character.isUpperCase(p.charAt(0));
        }
        return sb + ".class";
    }

    /** Uma classe compilada, escrita como codigo Java sem os corpos: heranca, anotacoes, campos e metodos. */
    static class Compilada {
        final DataInputStream in;
        final Object[] cp;
        final String nome;
        final String casca;
        final List<String> supertipos = new ArrayList<>();
        /** Tem anotacao que o servidor procura sozinho, ou estende o Application. */
        boolean anotada;

        /** O que o arquivo guarda junto da classe, do campo e do metodo. */
        static class Junto {
            String assinatura;
            final List<String> anotacoes = new ArrayList<>();
            final List<List<String>> dosParametros = new ArrayList<>();
        }

        Compilada(byte[] b) throws IOException {
            in = new DataInputStream(new ByteArrayInputStream(b));
            in.skipBytes(8);
            cp = constantes(in);
            int marcas = in.readUnsignedShort();
            nome = classe(in.readUnsignedShort());
            int pai = in.readUnsignedShort();
            List<String> tipos = new ArrayList<>(List.of(pai == 0 ? "java.lang.Object" : comPontos(classe(pai))));
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                tipos.add(comPontos(classe(in.readUnsignedShort())));
            }
            supertipos.addAll(tipos);
            boolean interfaceJava = (marcas & 0x0200) != 0;
            boolean enumeracao = (marcas & 0x4000) != 0;
            String simples = nome.substring(Math.max(nome.lastIndexOf('/'), nome.lastIndexOf('$')) + 1);
            List<String> valores = new ArrayList<>();
            StringBuilder membros = new StringBuilder();
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                int m = in.readUnsignedShort();
                String campo = texto(in.readUnsignedShort());
                String tipo = texto(in.readUnsignedShort());
                Junto j = junto();
                if ((m & 0x4000) != 0) {
                    valores.add(campo);
                } else if ((m & 0x1008) == 0 && SourceVersion.isIdentifier(campo)) {
                    membros.append(linha(j.anotacoes)).append(modificadores(m)).append(new Assinatura(j.assinatura == null ? tipo : j.assinatura).tipo()).append(' ').append(campo).append(";\n");
                }
            }
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                int m = in.readUnsignedShort();
                String metodo = texto(in.readUnsignedShort());
                String tipo = texto(in.readUnsignedShort());
                Junto j = junto();
                boolean nasce = metodo.equals("<init>");
                if ((m & 0x1040) == 0 && (nasce ? !interfaceJava && !enumeracao : SourceVersion.isIdentifier(metodo) && !(enumeracao && metodo.matches("values|valueOf")))) {
                    membros.append(linha(j.anotacoes)).append(modificadores(m)).append(metodo(j, tipo, nasce ? simples : metodo, nasce)).append(nasce ? " { }\n" : ";\n");
                }
            }
            Junto j = junto();
            String genericos = "";
            if (j.assinatura != null) {
                Assinatura a = new Assinatura(j.assinatura);
                genericos = a.declarados();
                tipos.clear();
                while (a.i < j.assinatura.length()) {
                    tipos.add(a.tipo());
                }
            }
            anotada |= tipos.get(0).equals("javax.ws.rs.core.Application") || j.anotacoes.stream().anyMatch(a -> a.matches("@javax\\.(servlet\\.annotation\\.Web|interceptor\\.Interceptor).*"));
            String estende = tipos.remove(0);
            StringBuilder sb = new StringBuilder(nome.contains("/") ? "package " + comPontos(nome.substring(0, nome.lastIndexOf('/'))) + ";\n" : "").append(linha(j.anotacoes)).append("public ");
            if ((marcas & 0x2000) != 0) {
                sb.append("@interface ").append(simples);
            } else {
                sb.append(interfaceJava ? "interface " : enumeracao ? "enum " : (marcas & 0x0400) != 0 ? "abstract class " : "class ").append(simples).append(genericos);
                sb.append(interfaceJava || enumeracao || estende.matches("java\\.lang\\.(Object|Record)") ? "" : " extends " + estende);
                sb.append(tipos.isEmpty() ? "" : (interfaceJava ? " extends " : " implements ") + String.join(", ", tipos));
            }
            sb.append(" {\n").append(enumeracao ? String.join(", ", valores) + ";\n" : "").append(membros);
            if (!interfaceJava) {
                // As classes citadas dizem o que um Application ou um Feature registra.
                sb.append("{ Object cita = new Class<?>[] {").append(Stream.of(cp).filter(c -> c instanceof int[] i && i.length == 2).map(c -> texto(((int[]) c)[0]))
                        .filter(c -> !c.startsWith("[") && !c.startsWith("java/") && !c.equals(nome) && SourceVersion.isName(comPontos(c))).map(c -> comPontos(c) + ".class").collect(Collectors.joining(", "))).append("}; }\n");
            }
            casca = sb.append("}\n").toString();
        }

        String texto(int i) {
            return (String) cp[i];
        }

        String classe(int i) {
            return texto(((int[]) cp[i])[0]);
        }

        static String comPontos(String s) {
            return s.replace('/', '.').replace('$', '.');
        }

        static String linha(List<String> anotacoes) {
            return anotacoes.isEmpty() ? "" : String.join(" ", anotacoes) + " ";
        }

        static String modificadores(int m) {
            return ((m & 1) != 0 ? "public " : (m & 2) != 0 ? "private " : (m & 4) != 0 ? "protected " : "") + ((m & 8) != 0 ? "static " : "") + ((m & 0x10) != 0 ? "final " : "") + ((m & 0x0400) != 0 ? "abstract " : "");
        }

        static String metodo(Junto j, String tipo, String nome, boolean nasce) {
            Assinatura a = new Assinatura(tipo);
            List<String> ps = a.parametros();
            if (j.assinatura != null) {
                // Em construtor de classe interna, a assinatura com genericos nao conta os parametros que o compilador acrescenta.
                Assinatura g = new Assinatura(j.assinatura);
                g.declarados();
                List<String> comGenericos = g.parametros();
                if (comGenericos.size() == ps.size()) {
                    ps = comGenericos;
                    a = g;
                }
            }
            String volta = a.tipo();
            int pulados = ps.size() - j.dosParametros.size();
            StringBuilder sb = new StringBuilder(nasce ? "" : volta + " ").append(nome).append('(');
            for (int i = 0; i < ps.size(); i++) {
                sb.append(i == 0 ? "" : ", ").append(!j.dosParametros.isEmpty() && i >= pulados ? linha(j.dosParametros.get(i - pulados)) : "").append(ps.get(i)).append(" p").append(i);
            }
            return sb.append(')').toString();
        }

        Junto junto() throws IOException {
            Junto j = new Junto();
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                String qual = texto(in.readUnsignedShort());
                int tamanho = in.readInt();
                if (qual.equals("Signature")) {
                    j.assinatura = texto(in.readUnsignedShort());
                } else if (qual.equals("RuntimeVisibleAnnotations")) {
                    j.anotacoes.addAll(anotacoes());
                } else if (qual.equals("RuntimeVisibleParameterAnnotations")) {
                    for (int p = in.readUnsignedByte(); p > 0; p--) {
                        j.dosParametros.add(anotacoes());
                    }
                } else {
                    in.skipBytes(tamanho);
                }
            }
            return j;
        }

        List<String> anotacoes() throws IOException {
            List<String> l = new ArrayList<>();
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                l.add(anotacao());
            }
            return l;
        }

        String anotacao() throws IOException {
            String tipo = new Assinatura(texto(in.readUnsignedShort())).tipo();
            anotada |= tipo.startsWith("javax.ws.rs.");
            List<String> l = new ArrayList<>();
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                l.add(texto(in.readUnsignedShort()) + " = " + valor());
            }
            return "@" + tipo + (l.isEmpty() ? "" : "(" + String.join(", ", l) + ")");
        }

        String valor() throws IOException {
            char tipo = (char) in.readUnsignedByte();
            switch (tipo) {
                case '@':
                    return anotacao();
                case '[':
                    List<String> l = new ArrayList<>();
                    for (int n = in.readUnsignedShort(); n > 0; n--) {
                        l.add(valor());
                    }
                    return "{" + String.join(", ", l) + "}";
                case 'e':
                    return new Assinatura(texto(in.readUnsignedShort())).tipo() + "." + texto(in.readUnsignedShort());
                case 'c':
                    return new Assinatura(texto(in.readUnsignedShort())).tipo() + ".class";
                default:
                    Object v = cp[in.readUnsignedShort()];
                    return tipo == 's' ? "\"" + ((String) v).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"" : tipo == 'Z' ? String.valueOf(v.equals(1)) : v + (tipo == 'J' ? "L" : tipo == 'F' ? "f" : "");
            }
        }
    }

    /** Le Ljava/util/List&lt;Lcom/x/Y;&gt;; como java.util.List&lt;com.x.Y&gt;. */
    static class Assinatura {
        static final Map<Character, String> SIMPLES = Map.of('B', "byte", 'C', "char", 'D', "double", 'F', "float", 'I', "int", 'J', "long", 'S', "short", 'Z', "boolean", 'V', "void");
        final String s;
        int i;

        Assinatura(String s) {
            this.s = s;
        }

        String tipo() {
            char c = s.charAt(i++);
            if (c == '[') {
                return tipo() + "[]";
            }
            if (c == 'T') {
                return ate(';');
            }
            if (c != 'L') {
                return SIMPLES.get(c);
            }
            StringBuilder sb = new StringBuilder();
            for (char d = s.charAt(i++); d != ';'; d = s.charAt(i++)) {
                if (d != '<') {
                    sb.append(d == '/' || d == '$' ? '.' : d);
                    continue;
                }
                List<String> dentro = new ArrayList<>();
                while (s.charAt(i) != '>') {
                    char e = s.charAt(i);
                    i += e == '*' || e == '+' || e == '-' ? 1 : 0;
                    dentro.add(e == '*' ? "?" : (e == '+' ? "? extends " : e == '-' ? "? super " : "") + tipo());
                }
                i++;
                sb.append('<').append(String.join(", ", dentro)).append('>');
            }
            return sb.toString();
        }

        String ate(char fim) {
            int f = s.indexOf(fim, i);
            String t = s.substring(i, f);
            i = f + 1;
            return t;
        }

        /** Os genericos que a classe ou o metodo declara: &lt;T:Ljava/lang/Object;R::Lx/Y;&gt; vira &lt;T, R extends x.Y&gt;. */
        String declarados() {
            if (s.charAt(i) != '<') {
                return "";
            }
            i++;
            List<String> l = new ArrayList<>();
            while (s.charAt(i) != '>') {
                String n = ate(':');
                List<String> limites = new ArrayList<>();
                if (s.charAt(i) != ':') {
                    limites.add(tipo());
                }
                while (s.charAt(i) == ':') {
                    i++;
                    limites.add(tipo());
                }
                limites.remove("java.lang.Object");
                l.add(n + (limites.isEmpty() ? "" : " extends " + String.join(" & ", limites)));
            }
            i++;
            return "<" + String.join(", ", l) + ">";
        }

        List<String> parametros() {
            List<String> l = new ArrayList<>();
            i++;
            while (s.charAt(i) != ')') {
                l.add(tipo());
            }
            i++;
            return l;
        }
    }

    /** Pacotes que somem ou mudam de nome no caminho para o Java 25 e o Jakarta EE 11. */
    static final String[] PRESOS = {"javax/ws/rs/", "javax/servlet/", "javax/validation/", "javax/inject/", "javax/enterprise/", "javax/ejb/",
        "javax/persistence/", "javax/transaction/", "javax/jms/", "javax/xml/bind/", "javax/xml/ws/", "javax/jws/", "javax/json/", "javax/mail/",
        "javax/interceptor/", "javax/annotation/", "javax/activation/", "sun/misc/", "sun/reflect/", "com/ibm/websphere/", "com/ibm/ws/",
        "org/hibernate/validator/constraints/NotEmpty", "org/hibernate/validator/constraints/NotBlank", "org/hibernate/validator/constraints/Email"};

    static List<Object> jars() throws IOException {
        List<Object> l = new ArrayList<>();
        for (Path p : JARS) {
            Set<String> usa = new TreeSet<>();
            int maior = 0;
            boolean propria = false;
            boolean ilegivel = false;
            try (ZipInputStream z = new ZipInputStream(Files.newInputStream(p))) {
                ZipEntry e;
                while ((e = z.getNextEntry()) != null) {
                    String n = e.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/versions/")) {
                        continue;
                    }
                    if (n.startsWith("javax/")) {
                        propria = true;
                    }
                    byte[] b = z.readAllBytes();
                    maior = Math.max(maior, ((b[6] & 0xff) << 8 | b[7] & 0xff) - 44);
                    usa.addAll(referencias(b));
                }
            } catch (IOException | RuntimeException e) {
                ilegivel = true;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("jar", p.getFileName().toString());
            m.put("java", maior);
            m.put("usa", new ArrayList<>(usa));
            if (propria) {
                m.put("obs", "traz as pr\u00f3prias classes javax (\u00e9 uma API)");
            }
            if (ilegivel) {
                m.put("obs", "n\u00e3o consegui ler o jar inteiro");
            }
            if (usa.stream().anyMatch(x -> x.startsWith("org.hibernate")) && !p.getFileName().toString().startsWith("hibernate-validator")) {
                sinal("A7", "dentro de " + p.getFileName());
            }
            if (!usa.isEmpty() || ilegivel) {
                l.add(m);
            }
        }
        return l;
    }

    static Set<String> referencias(byte[] b) throws IOException {
        Set<String> r = new TreeSet<>();
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        in.skipBytes(8);
        int n = in.readUnsignedShort();
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> {
                    String s = in.readUTF();
                    for (String pre : PRESOS) {
                        if (s.startsWith(pre) || s.contains("L" + pre)) {
                            // javax.annotation.processing continua no JDK; javax.transaction.xa tambem.
                            if (!s.contains("javax/annotation/processing/") && !s.contains("javax/transaction/xa/")) {
                                r.add(pre.replaceAll("/$", "").replace('/', '.'));
                            }
                        }
                    }
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                case 5, 6 -> {
                    in.skipBytes(8);
                    i++;
                }
                case 7, 8, 16, 19, 20 -> in.skipBytes(2);
                case 15 -> in.skipBytes(3);
                default -> throw new IOException("constante desconhecida " + tag);
            }
        }
        return r;
    }

    // --------------------------------------------------------------- relatorio

    @SuppressWarnings("unchecked")
    static String relatorio(List<Map<String, Object>> rotas) {
        StringBuilder sb = new StringBuilder("# Invent\u00e1rio de " + INV.get("projeto") + "\n\nGerado por `Inventario.java`, s\u00f3 com leitura do c\u00f3digo. N\u00e3o edite \u00e0 m\u00e3o: rode de novo, ou declare em `rotas-extra.json` o que ele n\u00e3o enxerga.\n\n");
        if (!AVISOS.isEmpty()) {
            sb.append("## Avisos\n\n");
            AVISOS.forEach(a -> sb.append("- ").append(a).append("\n"));
            sb.append("\n");
        }
        sb.append("## Rotas (").append(rotas.size()).append(")\n\n| C\u00f3digo | Verbo | Caminho | Recebe | Devolve | Par\u00e2metros | Onde |\n|---|---|---|---|---|---|---|\n");
        for (Map<String, Object> r : rotas) {
            String ps = ((List<Object>) r.get("parametros")).stream().map(o -> (Map<String, Object>) o)
                    .map(p -> p.get("origem") + (p.get("nome") == null ? "" : " " + p.get("nome")) + ": " + p.get("tipo")
                            + (p.get("padrao") == null ? "" : " (padr\u00e3o " + p.get("padrao") + ")") + (p.get("valida") == null ? "" : " (@Valid)") + (p.get("grupo") == null ? "" : " (em " + p.get("grupo") + ")"))
                    .collect(Collectors.joining("; "));
            sb.append("| ").append(r.get("id")).append(" | ").append(r.get("verbo")).append(" | `").append(r.get("caminho")).append("` | ").append(traco(r.get("consome"))).append(" | ")
                    .append(traco(r.get("produz"))).append(", ").append(barra(String.valueOf(r.get("retorno")))).append(" | ").append(barra(ps)).append(" | ").append(r.get("onde")).append(" |\n");
        }
        sb.append("\n## O que o servi\u00e7o usa hoje\n\n| Parte | Quem faz |\n|---|---|\n| Rotas | ").append(barra(String.valueOf(INV.get("motorJaxrs")))).append(" |\n| JSON | ").append(barra(INV.get("motorJson") + "; na camada, `" + INV.get("propriedadeDoJson") + "`")).append(" |\n");
        for (Object o : (List<Object>) INV.getOrDefault("aplicacoes", List.of())) {
            Map<String, Object> m = (Map<String, Object>) o;
            sb.append("| `Application` ").append(m.get("classe")).append(", em `").append(m.get("endereco")).append("` | publica ").append(m.get("publica") instanceof List<?> l ? "s\u00f3 " + String.join(", ", (List<String>) l) : m.get("publica")).append(" |\n");
        }
        if (INV.containsKey("motorJpa")) {
            sb.append("| Banco, com JPA | ").append(barra(String.valueOf(INV.get("motorJpa")))).append(" |\n");
        }
        sb.append("\n## Sinais\n\nO que este servi\u00e7o usa e que costuma mudar para quem chama. O c\u00f3digo aponta para a skill `kraken-diferencas`. "
                + "Os marcados com **olhar** ningu\u00e9m resolve sozinho: abra o c\u00f3digo citado e escreva a decis\u00e3o no `design.md`.\n\n| C\u00f3digo | O que muda | Quem resolve no Spring MVC | Onde |\n|---|---|---|---|\n");
        for (Map<String, Object> m : (List<Map<String, Object>>) INV.get("sinais")) {
            String quem = m.get("mvc").equals("igual") ? "igual, sem ajuste" : String.valueOf(m.get("ajuste")).isEmpty() ? "**olhar**" : String.valueOf(m.get("ajuste"));
            if (SINAIS.containsKey("B8") && Set.of("B1", "B2", "B4", "B5", "C1", "C3", "C4").contains(m.get("codigo"))) {
                quem += ". **Confira com o B8**: o `ObjectMapper` do servi\u00e7o pode mandar diferente";
            }
            sb.append("| ").append(m.get("codigo")).append(" | ").append(barra(String.valueOf(m.get("muda")))).append(" | ").append(m.get("decisao")).append(": ").append(barra(quem))
                    .append(" | ").append(barra(poucos((List<String>) m.get("onde")))).append(" |\n");
        }
        sb.append("\n## Chamadas a outros sistemas\n\n").append(((List<Object>) INV.get("saidas")).isEmpty() ? "Nenhuma encontrada.\n" : "Cada uma precisa de grava\u00e7\u00e3o com o espi\u00e3o ou de dispensa na decis\u00e3o D07.\n\n");
        for (Object o : (List<Object>) INV.get("saidas")) {
            Map<String, Object> m = (Map<String, Object>) o;
            sb.append("- **").append(m.get("nome")).append("**: ").append(m.get("onde")).append("\n");
        }
        sb.append("\n## Extens\u00f5es JAX-RS\n\nCada uma muda respostas. A ordem e o alcance precisam ser iguais no servi\u00e7o novo. "
                + "A que hoje n\u00e3o roda, porque n\u00e3o tem `@Provider` ou est\u00e1 fora da lista do `Application`, n\u00e3o vai para o servi\u00e7o novo: no Spring ela passaria a rodar.\n\n| Classe | Contratos | Anota\u00e7\u00f5es | Roda hoje? | Arquivo |\n|---|---|---|---|---|\n");
        for (Object o : (List<Object>) INV.get("extensoesJaxrs")) {
            Map<String, Object> m = (Map<String, Object>) o;
            sb.append("| ").append(m.get("classe")).append(" | ").append(barra(String.join(", ", (List<String>) m.get("contratos")))).append(" | ")
                    .append(String.join(", ", (List<String>) m.get("anotacoes"))).append(" | ").append(m.get("emUso")).append(" | ").append(m.get("arquivo")).append(" |\n");
        }
        if (!CONVERSA.isEmpty()) {
            sb.append("\n## O que o c\u00f3digo l\u00ea do pedido e escreve na resposta\n\nCada linha precisa aparecer em pelo menos um caso gravado, sen\u00e3o pode sumir na migra\u00e7\u00e3o sem ningu\u00e9m ver. O comando `sugerir --faltam` cobra. "
                    + "Status 200 e 204 ficam de fora, porque saem em qualquer rota.\n\n| O qu\u00ea | Nome | Onde |\n|---|---|---|\n");
            Map<String, String> partes = Map.of("le", "L\u00ea o cabe\u00e7alho", "escreve", "Escreve o cabe\u00e7alho", "status", "Responde o status", "idioma", "Tem mensagem no idioma", "parametro", "L\u00ea o par\u00e2metro");
            CONVERSA.forEach((chave, onde) -> sb.append("| ").append(partes.get(chave.split(" ", 2)[0])).append(" | ").append(barra(chave.split(" ", 2)[1].replace("|", " ou "))).append(" | ")
                    .append(onde.stream().limit(5).collect(Collectors.joining("<br>"))).append(onde.size() > 5 ? "<br>e mais " + (onde.size() - 5) : "").append(" |\n"));
        }
        sb.append("\n## Outros pontos de risco no c\u00f3digo\n\n").append(RISCOS.isEmpty() ? "Nenhum encontrado.\n" : "");
        RISCOS.forEach((k, v) -> sb.append("- **").append(k).append("**: ").append(v.size()).append(". ").append(poucos(v)).append("\n"));
        sb.append("\n## Anota\u00e7\u00f5es em uso\n\n").append(USOS.isEmpty() ? "Nenhuma encontrada.\n" : "");
        USOS.forEach((k, v) -> sb.append("- `@").append(k).append("`: ").append(v.size()).append(". ").append(poucos(v)).append("\n"));
        sb.append("\n## Imports que mudam\n\n");
        IMPORTS.forEach((k, v) -> sb.append("- `").append(k).append("`: ").append(v).append("\n"));
        sb.append("\n## Configura\u00e7\u00e3o\n\n```json\n").append(json(INV.get("configuracao"), 0)).append("\n```\n");
        if (INV.containsKey("jars")) {
            sb.append("\n## Bibliotecas presas a pacotes antigos\n\nS\u00f3 aparecem aqui os jars que usam javax do Java EE, classes internas do JDK ou classes do WebSphere.\n\n| Jar | Compilado para Java | Usa | Observa\u00e7\u00e3o |\n|---|---|---|---|\n");
            for (Object o : (List<Object>) INV.get("jars")) {
                Map<String, Object> m = (Map<String, Object>) o;
                sb.append("| ").append(m.get("jar")).append(" | ").append(m.get("java")).append(" | ").append(String.join(", ", (List<String>) m.get("usa")))
                        .append(" | ").append(traco(m.get("obs"))).append(" |\n");
            }
        }
        return sb.toString();
    }

    static String poucos(List<String> v) {
        return v.stream().limit(6).collect(Collectors.joining(", ")) + (v.size() > 6 ? " e mais " + (v.size() - 6) : "");
    }

    static String traco(Object o) {
        return o == null ? "(n\u00e3o diz)" : barra(String.valueOf(o));
    }

    static String barra(String s) {
        return s.replace("|", "\\|").replace("<", "&lt;").replace("\n", " ");
    }

    static String json(Object o, int nivel) {
        String q = "\n" + "  ".repeat(nivel + 1);
        String f = "\n" + "  ".repeat(nivel);
        if (o instanceof Map<?, ?> m) {
            return m.isEmpty() ? "{}" : m.entrySet().stream().map(e -> q + aspas(String.valueOf(e.getKey())) + ": " + json(e.getValue(), nivel + 1)).collect(Collectors.joining(",", "{", f + "}"));
        }
        if (o instanceof List<?> l) {
            return l.isEmpty() ? "[]" : l.stream().map(x -> q + json(x, nivel + 1)).collect(Collectors.joining(",", "[", f + "]"));
        }
        return o == null ? "null" : o instanceof Number || o instanceof Boolean ? o.toString() : aspas(o.toString());
    }

    static String aspas(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            sb.append(c == '"' ? "\\\"" : c == '\\' ? "\\\\" : c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c));
        }
        return sb.append('"').toString();
    }
}
