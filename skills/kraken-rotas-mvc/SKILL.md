---
name: kraken-rotas-mvc
description: Reescreve rotas JAX-RS do WebSphere Liberty em controllers do Spring MVC sem mudar nada para quem chama. Traz a camada de compatibilidade do Kraken, que repete as regras do motor antigo para escolher rota, ler parâmetro, ler corpo, responder erro e escrever cabeçalho. É o caminho padrão da migração. Use ao portar classe com @Path, filtro, servlet, web.xml, ExceptionMapper, ParamConverter ou @BeanParam, ao decidir D01 e D02, ou quando a comparação mostra status, Allow, Location, Content-Type ou parâmetro diferente.
---

# Rotas no Spring MVC

O Spring escolhe a rota, lê parâmetro vazio, trata erro e escreve cabeçalho com regras próprias. Um porte direto muda quase todas as respostas fora do caminho feliz. A camada de compatibilidade põe as regras antigas no lugar, e a tradução do código fica quase mecânica.

## Passos

1. **Copie a camada**, uma vez por projeto. `BASE` é o "Base directory" que aparece quando esta skill carrega, e o pacote fica dentro do pacote da classe principal:

   ```
   java "BASE/scripts/Camada.java" copiar "BASE/assets/compatibilidade" meu.pacote.compatibilidade
   ```

   Não edite essas classes. Elas foram medidas contra um Liberty de verdade, e o auditor confere se continuam iguais. Dentro do pacote da classe principal, a camada liga sozinha. Fora dele, use `@Import(ComoAntes.class)`.

2. **Confira as opções no `application.properties`.** O modelo da skill `kraken-base-spring` já traz as que a camada precisa. Duas dependem do serviço:
   - `compatibilidade.idioma`: o valor de `Content-Language` das gravações.
   - `compatibilidade.json`: o valor de `propriedadeDoJson` no `inventario.json`, que é `liberty` ou a versão do Jackson que ia no WAR, como `2.8.11`. O serviço não sobe sem ele, porque cada versão lê campo vazio, data e número de um jeito. A skill `kraken-json` explica.

3. **Porte primeiro os filtros e os tratadores de erro**, com [references/filtros-e-erros.md](references/filtros-e-erros.md), junto com a primeira rota. Eles mudam todas as respostas. Leve só os que o inventário marca com "sim" em **Roda hoje?**. O que não tem `@Provider`, ou está fora da lista do `Application`, nunca rodou, e no Spring passaria a rodar (E22). O que tem um `.jar` no lugar do arquivo mora em uma biblioteca e deixa de rodar no Spring (E23): a D06 diz se a versão nova dela faz o mesmo ou se o serviço passa a fazer. Filtro e servlet comuns, `web.xml` e arquivos de `src/main/webapp` estão em [references/servlets.md](references/servlets.md).

4. **Porte uma classe por vez** com a tabela abaixo. O controller só traduz HTTP: chama a mesma classe de serviço que o endpoint antigo chamava.

5. **Tire o dado da chamada dos campos.** O endpoint antigo tinha um objeto por chamada. O controller é um só para todo mundo, e um campo entrega o dado de um consumidor para outro. Campo com `@HeaderParam`, `@QueryParam`, lista ou resultado parcial vira parâmetro ou variável local (A1). A classe que ele recebe e que também guarda dado segue a skill `kraken-integracoes` (H1).

6. **Compare os casos da rota**, depois os `GERAL-*`.

## Tabela de tradução

| JAX-RS | Spring MVC com a camada |
|---|---|
| `@ApplicationPath("/v1")` | `@ContratoLegado("/v1")` em cada controller, e o `/v1` no começo do caminho da classe |
| `@Path` na classe e no método | `@RequestMapping` na classe e no método, com o mesmo texto |
| `@Produces` e `@Consumes` | `produces` e `consumes`, no mesmo lugar e com o mesmo valor. Não acrescente onde não havia |
| `@GET`, `@POST`, `@PUT`, `@DELETE` | `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` |
| `@QueryParam("a")` com `@DefaultValue("1")` | `@RequestParam(name = "a", defaultValue = "1")`. **Sem** `required`: na camada, o que não veio chega nulo, zero ou lista vazia, como antes |
| `@PathParam`, `@HeaderParam`, `@CookieParam`, `@MatrixParam` | `@PathVariable`, `@RequestHeader`, `@CookieValue`, `@MatrixVariable`, sempre com o nome escrito |
| `@FormParam("a")` | `@Formulario("a")`, da camada. O `@RequestParam` mistura o formulário com o endereço |
| `@BeanParam` | `@Agrupado`, da camada, com um `record` em que cada componente leva a sua anotação |
| Corpo do pedido | `@RequestBody`. Com `@Valid` só onde já havia |
| `ParamConverter`, `ParamConverterProvider` | Um bean `Conversor`, da camada, para cada tipo |
| `Response.ok(x).header("A", b).build()` | `ResponseEntity.ok().header("A", b).body(x)` |
| `Response.created(uri).entity(x)` | `ResponseEntity.created(uri).body(x)`, com a mesma `uri` relativa. A camada completa o endereço (F3) |
| `throw new WebApplicationException(resposta)` | `throw new RespostaPronta(resposta)`, da camada |
| `throw new NotFoundException()` e outras filhas | `throw new RespostaPronta(404).daClasse("NotFoundException")` |
| Método que devolve `null` ou `void` | Igual: a camada responde 204 |
| `ExceptionMapper`, filtros e interceptadores do JAX-RS | [references/filtros-e-erros.md](references/filtros-e-erros.md) |
| `Filter`, `HttpServlet`, `web.xml`, `src/main/webapp` | [references/servlets.md](references/servlets.md) |
| Sub-recurso, assíncrono, `multipart`, `StreamingOutput`, cookie, `@Context` | [references/casos-especiais.md](references/casos-especiais.md) |

## Exemplo

```java
@Path("/itens")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ItemResource {
    @Inject private ItemService service;
    @HeaderParam("X-Canal") private String canal;

    @GET
    public List<Item> listar(@QueryParam("tipo") Tipo tipo, @QueryParam("pagina") @DefaultValue("1") int pagina) {
        return service.listar(tipo, pagina, canal);
    }
}
```

vira

```java
@RestController
@ContratoLegado("/v1")
@RequestMapping(path = "/v1/itens", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
public class ItemController {
    private final ItemService service;

    public ItemController(ItemService service) {
        this.service = service;
    }

    @GetMapping
    public List<Item> listar(@RequestParam("tipo") Tipo tipo, @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestHeader("X-Canal") String canal) {
        return service.listar(tipo, pagina, canal);
    }
}
```

## Armadilhas

- **Um controller sem `@ContratoLegado`** segue o Spring puro, e a comparação reprova quase todos os casos de borda dele. Se muitos casos da mesma rota falham juntos, confira isto primeiro.
- **Quatro trocas falham caladas**, com status 200 ou só em produção. Procure cada uma no código, mesmo com a comparação igual:
  - `@FormParam` que virou `@RequestParam` passa a aceitar o campo que veio no endereço (A12). Use `@Formulario`.
  - Filtro de resposta comum perde o cabeçalho nos erros e quando o método devolve `ResponseEntity` (F32). Use `FiltroDeResposta`.
  - Download em controller sem `@ContratoLegado` para aos 30 segundos, com status 200 e sem erro (A14).
  - `consumes` na classe sem `@ContratoLegado` faz todo `GET` responder 415 (E17).
- **O caminho da classe precisa ser igual ao `@Path` antigo**, inclusive no texto das variáveis. A escolha entre duas rotas parecidas depende dele.
- **Mais de um `Application`** no serviço: o inventário lista cada rota em cada endereço. Faça um controller por endereço, chamando a mesma classe de serviço, porque os filtros e os tratadores podem valer só em um deles.
- **Dois métodos que servem para o mesmo pedido:** o motor antigo ficava com um deles. Ponha `@Order(1)` no método que a gravação mostra.
- **Não "conserte" o que a rota fazia.** `consumes` em um `GET`, `@Valid` que faltava, parâmetro que ninguém lê: tudo fica.
- **Regra de validação que o servidor antigo não aplicava** (A8) passa a valer na camada. Apague a anotação que era ignorada.
- **Tipo do corpo de erro:** escreva `.contentType(...)` em todo `ResponseEntity` com corpo de erro. Sem isso, o tipo segue a rota.
- **Arquivo e conteúdo binário:** devolva `byte[]`, e não `Resource`. O `Resource` liga respostas parciais (206) e outros cabeçalhos que não existiam.
- **`@CrossOrigin` e `ResponseBodyAdvice`** não valem em controller com `@ContratoLegado`. Use filtro.

## O que a camada não devolve

Estas diferenças ficam, e cada uma que aparecer na comparação é uma decisão de pessoa em `desvios.md`:

- As páginas HTML que o próprio servidor montava: a de endereço fora da aplicação e a de erro que ninguém tratou. O status continua o mesmo.
- `X-Powered-By`, e o texto ao lado do status.
- `%` inválido ou `#` cru no endereço, que o servidor novo recusa com 400.
- Mensagem que o serviço copiava de uma exceção do Java ou do Jackson: o texto mudou com a versão (G14). O nulo do `NullPointerException` volta com uma opção da JVM, que está na skill `kraken-java25`.

## Pronto quando

- `Contrato.java comparar` dos casos da rota e dos `GERAL-*` sai igual, a não ser pelos desvios aceitos por uma pessoa.
- A rodada com chamadas ao mesmo tempo sai com 0 diferentes.
- Nenhum controller guarda dado da chamada em campo.
- `java "BASE/scripts/Camada.java" conferir "BASE/assets/compatibilidade" meu.pacote.compatibilidade` sai com código 0.
