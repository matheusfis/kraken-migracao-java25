# Casos especiais das rotas

| JAX-RS | No Spring MVC, com a camada |
|---|---|
| Sub-recurso (`@Path` em método que devolve outra classe) | Um controller para a filha. Veja a seção abaixo |
| `@Suspended AsyncResponse` | `DeferredResult`, com o mesmo tempo limite e a mesma resposta quando ele estoura |
| `StreamingOutput` | `StreamingResponseBody` |
| `UriInfo`, `UriBuilder` | `EnderecoDoPedido`, da camada. Veja a seção abaixo |
| `@Context HttpHeaders` | O `HttpServletRequest`, com os métodos de `CabecalhoDoPedido` que estão nas linhas abaixo |
| `@Context HttpServletRequest`, em campo ou parâmetro | `HttpServletRequest` como parâmetro do método. A camada entrega um pedido que responde como o do Liberty, inclusive no `getParameter` de formulário (E32). Se uma classe de apoio lia o campo, passe o pedido para ela |
| `@Context HttpServletResponse` | `HttpServletResponse` como parâmetro do método. Quando a rota escreve no `getOutputStream()`, a resposta é o que ela escreveu, com status 200, e o valor devolvido se perde, como antes (F45) |
| `getHeaderString(nome)` | `CabecalhoDoPedido.texto(pedido, nome)`, da camada. Se o cabeçalho chega em duas linhas, ele junta as duas com vírgula, como antes. `pedido.getHeader(nome)` e `getFirst(nome)` devolvem só a primeira |
| `getRequestHeader(nome)` | `CabecalhoDoPedido.linhas(pedido, nome)`: um item por linha recebida. Sem o cabeçalho, a lista antiga vinha nula, e esta vem vazia |
| `getAcceptableLanguages()` | `CabecalhoDoPedido.idiomas(pedido)`, da camada: a mesma lista, na mesma ordem. O `getAcceptLanguageAsLocales()` do Spring dá erro 500 para `pt_BR`, com sublinhado, e para peso inválido (D15) |
| `getAcceptableMediaTypes()`, `getMediaType()` | `CabecalhoDoPedido.formatos(pedido)` e `CabecalhoDoPedido.tipo(pedido)`, da camada. `contains(MediaType.APPLICATION_XML_TYPE)` vira `contains(Tipo.de("application/xml"))`, e `isCompatible` vira `combina`. O `getAccept()` do Spring dá erro 500 para `xml` e para `q=2` |
| `getLocale()` do `HttpServletRequest` | `CabecalhoDoPedido.idiomaDoServlet(pedido)`, da camada. Com `pt_BR` ou `*`, o Liberty devolvia o idioma do servidor, e o Tomcat devolve um idioma vazio |
| `@Context SecurityContext` | `HttpServletRequest`: tem `getUserPrincipal()` e `isUserInRole()` |
| `@Encoded` | O valor cru de `HttpServletRequest.getRequestURI()` ou `getQueryString()` |
| `multipart/form-data` | `@RequestParam` com `MultipartFile`. Veja a seção abaixo |
| `NewCookie`, `CacheControl`, `Link`, `.language()` | O texto do cabeçalho escrito à mão. Veja a seção abaixo |
| `EntityTag` | `.header("ETag", "\"valor\"")`, com as aspas |
| `Request.evaluatePreconditions` | `CondicaoDoPedido.conferir(pedido, etiqueta, data)`, da camada, só na rota que já fazia isso. Devolve a resposta pronta, com 304 ou 412, ou nulo quando o pedido segue, como antes. A etiqueta vai com as aspas, e a data ou a etiqueta que o antigo não usava vai nula. O `checkNotModified` e o `getIfNoneMatch` do Spring respondem diferente (F39). A versão sem argumento, para recurso que não existe, não tem peça: `If-Match` diferente de `*` responde 412 |
| `GenericEntity<List<X>>` | A lista, sem embrulho |
| Campo de `Locale` ou `TimeZone` em classe do JSON | Com o JSON do servidor, saía um objeto com vários campos. Troque o campo por um tipo próprio com os campos da gravação |
| `MessageBodyWriter` próprio | `HttpMessageConverter` com o mesmo tipo |
| `ReaderInterceptor`, `WriterInterceptor` | Veja [filtros-e-erros.md](filtros-e-erros.md), no fim da seção do filtro de resposta |
| SSE (`SseEventSink`) | Não foi medido, e o Liberty 17 não tinha. Grave a resposta antes de portar. Se não fechar, registre a dúvida |

Recurso com estado que não dá para tirar dos campos: `@Scope("prototype")` no controller cria um objeto por chamada, como o motor antigo. É a saída para quando mudar a classe é mais arriscado do que manter.

## Endereço montado pelo serviço

`Location`, link de página e link de item saíam do `UriInfo`. As classes do Spring codificam duas vezes (`%20` vira `%2520`) ou mudam a ordem dos parâmetros. Use `EnderecoDoPedido`, que saiu igual ao motor antigo em 1.500 pedidos sorteados:

| JAX-RS | Com a camada |
|---|---|
| `uriInfo.getAbsolutePathBuilder().path(codigo).build()` | `EnderecoDoPedido.semConsulta(pedido).caminho(codigo).montar()` |
| `uriInfo.getAbsolutePathBuilder().path("{id}").build(id)` | `EnderecoDoPedido.semConsulta(pedido).caminho("{id}", id).montar()` |
| `uriInfo.getRequestUriBuilder().replaceQueryParam("pagina", 2).build()` | `EnderecoDoPedido.comConsulta(pedido).trocar("pagina", 2).montar()` |
| `uriInfo.getRequestUriBuilder().queryParam("a", 1).build()` | `EnderecoDoPedido.comConsulta(pedido).acrescentar("a", 1).montar()` |
| `uriInfo.getBaseUriBuilder().path(ItemResource.class).path("{id}").build(id)` | `EnderecoDoPedido.raiz(pedido).caminho("itens/{id}", id).montar()` |
| `UriBuilder.fromPath("itens/{id}").build(id)` em `Response.created` | O mesmo da linha de cima |
| `uriInfo.getAbsolutePath()` | `EnderecoDoPedido.semConsulta(pedido).montar()` |
| `uriInfo.getRequestUri()` | `EnderecoDoPedido.recebido(pedido)`: os parâmetros na ordem em que vieram. O `comConsulta` junta os de mesmo nome, porque o `getRequestUriBuilder()` fazia isso |
| `uriInfo.getPath()` | `EnderecoDoPedido.relativo(pedido)`: decodificado, sem o contexto e sem o valor do `@ApplicationPath` |
| `uriInfo.getQueryParameters()` | `@RequestParam MultiValueMap<String, String>` |

`.path(valor)` e `.path("{id}").build(valor)` tratam diferente um valor com barra ou com `%`. Copie a forma que o código antigo usava.

**O servidor que aparece no endereço muda (F36).** O serviço antigo guardava o nome e a porta do primeiro pedido que recebia depois de subir, e usava esses dois em toda resposta, para todo consumidor, até reiniciar. O novo usa o nome que cada consumidor chamou. Na máquina de teste os dois são iguais, e a diferença só aparece em produção. Ela precisa estar no `design.md`.

## Sub-recurso

A classe filha vira um controller com o caminho inteiro e com `subRecurso = true`:

```java
@RestController
@ContratoLegado(value = "/api", subRecurso = true)
@RequestMapping(path = "/api/itens/{codigo}/movimentos", produces = MediaType.APPLICATION_JSON_VALUE)
public class MovimentosController {
```

- **O `subRecurso = true` guarda um defeito antigo (C15).** Nessas rotas, um JSON que não dá para ler respondia 204, sem executar o método e sem passar por erro nenhum. Nas outras rotas é 500. O consumidor acha que gravou. Avise a pessoa no `duvidas.md`.
- Se o serviço tem um tratador para o erro de JSON, ou para `Exception`, ele responde nos dois lados e o `subRecurso` não muda nada.
- A verificação que o pai fazia antes de devolver a filha (o item existe? o usuário pode?) continua acontecendo **antes** da leitura do corpo. Ponha em um `HandlerInterceptor`, ou compare um pedido com pai inexistente e corpo inválido.
- O `Allow` do `OPTIONS` passa a listar a aplicação toda (F10).
- Filha escolhida em tempo de execução (o tipo de retorno é `Object` ou uma interface): registre a dúvida. Pode ser caso para o caminho `CXF`.

## Upload

```java
@PostMapping(path = "/importacao", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
public Resumo importar(@RequestParam("arquivo") MultipartFile arquivo) throws IOException {
    if (arquivo == null) {
        throw new RespostaPronta(400).daClasse("BadRequestException");   // o que o código antigo fazia sem a parte
    }
```

- A parte ausente chega nula: repita o que o código antigo fazia nesse caso.
- `IAttachment`, `IMultipartBody` e `@FormDataParam` saem. A classe lia o texto do arquivo com `new String(bytes)`? Então valia o `file.encoding` do servidor antigo (G3).
- Os limites estão no `application.properties` da base (C16): tamanho sem limite, até 1000 partes e até 16 KB no cabeçalho de cada parte. Sem essas linhas, o servidor novo recusa arquivo de mais de 1 MB, mais de 50 partes e nome de arquivo longo. Se o `server.xml` ou a classe tinham um limite, copie.
- **Pedido sem `boundary` no `Content-Type`** está fora da norma. O motor antigo adivinhava e respondia 200; o novo recusa (C14). Nenhuma biblioteca comum manda assim. Se o caso aparecer na comparação, quem aceita é uma pessoa.

## Cabeçalhos que o JAX-RS escrevia

Copie o texto da gravação. As classes do Spring escrevem em outra ordem.

| No código antigo | O que saía |
|---|---|
| `new NewCookie("a", "1")` | `Set-Cookie: a=1;Version=1`, e na mesma resposta `Expires` de 1994 e `Cache-Control: no-cache="set-cookie, set-cookie2"`. Esses dois a camada põe sozinha |
| `CacheControl` com `setPrivate(true)` e `setMaxAge(60)` | `Cache-Control: private,no-transform,max-age=60`, sem espaço e com `no-transform` |
| `.link(uri, "next")` | `Link: <http://...>;rel="next"`, uma linha para cada chamada |
| `.header("X-Nome", "1").header("X-Nome", "2")` | Uma linha: `X-Nome: 1,2`. A camada junta sozinha |
| `.language("pt-BR")` | `Content-Language: pt-BR` e também `Content-Language-Cxf: pt-BR`. O segundo não existe em norma nenhuma: se ninguém lê, é um desvio para a pessoa aceitar |
