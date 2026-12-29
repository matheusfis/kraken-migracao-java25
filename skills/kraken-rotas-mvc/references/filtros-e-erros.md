# Filtros e tratadores de erro

Aqui ficam as classes do JAX-RS: `ContainerRequestFilter`, `ContainerResponseFilter`, `ReaderInterceptor`, `WriterInterceptor` e `ExceptionMapper`. O filtro comum, de `javax.servlet.Filter`, segue outras regras e está em [servlets.md](servlets.md).

## Filtros

O motor antigo não rodava todo filtro em todo pedido. A diferença aparece nos erros: um 404 de rota inexistente saía sem o cabeçalho que o filtro de entrada preparava. Escolha a peça pela anotação antiga:

| Filtro JAX-RS | Rodava em | No Spring, com a camada |
|---|---|---|
| `ContainerRequestFilter` | Pedido que achou uma rota. **Não** rodava em 404, 405, 406 e 415 da escolha da rota, nem no `OPTIONS` automático | `HandlerInterceptor`, no `preHandle` |
| `ContainerRequestFilter` com `@PreMatching` | Todo pedido da aplicação JAX-RS, antes da escolha da rota | `@Component` que implementa `AntesDaEscolha`, da camada |
| `ContainerResponseFilter` | Toda resposta da aplicação JAX-RS, inclusive erro. Só não rodava no 500 que nenhum tratador pegou | `@Component` que estende `FiltroDeResposta`, da camada |
| Filtro com `@NameBinding` | Só nos métodos com a anotação | A mesma peça, que olha a anotação no `HandlerMethod`: é o terceiro parâmetro do `preHandle` e, no `FiltroDeResposta`, o atributo `HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE` do pedido |

Uma classe que era filtro de entrada e de saída vira duas, que trocam dado por um atributo do pedido:

```java
class RastreioDoPedido implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object rota) {
        pedido.setAttribute("rastreio", CabecalhoDoPedido.texto(pedido, "X-Rastreio")); // era pedido.getHeaderString("X-Rastreio")
        return true;
    }
}

@Component
class RastreioDaResposta extends FiltroDeResposta {
    @Override
    protected void aoResponder(HttpServletRequest pedido, HttpServletResponse resposta) {
        if (pedido.getAttribute("rastreio") instanceof String rastreio) {
            resposta.setHeader("X-Rastreio", rastreio);
        }
    }
}
```

- **Ordem.** Registre os interceptadores em `WebMvcConfigurer.addInterceptors`, na ordem do `@Priority`: número menor entra primeiro. No `AntesDaEscolha` e no `FiltroDeResposta`, use `@Order` com o mesmo número. Na resposta a ordem sempre foi a contrária: o de número maior roda primeiro, e a camada já faz isso.
- **`postHandle` e `ResponseBodyAdvice` não servem** no lugar do `FiltroDeResposta`: chegam tarde ou não rodam em erro.
- **Rota assíncrona** passa duas vezes pelo `preHandle`, e o filtro antigo rodava uma vez só. Se ele conta, grava ou gera número, comece com `if (pedido.getDispatcherType() == DispatcherType.ASYNC) return true;`.

### O que o filtro de pedido lia e trocava (E34)

Vale para o `HandlerInterceptor` e para o `AntesDaEscolha`. O `HttpServletRequest` sozinho não troca cabeçalho nem corpo, e a rota receberia o original.

| `ContainerRequestContext` | Com a camada |
|---|---|
| `getHeaderString(nome)` | `CabecalhoDoPedido.texto(pedido, nome)` |
| `getHeaders().putSingle(nome, valor)`, `add`, `remove(nome)` | `CabecalhoDoPedido.trocar(pedido, nome, valor)`, `acrescentar(pedido, nome, valor)`, `trocar(pedido, nome)` sem valor. O `@RequestHeader` da rota recebe o novo. O `pedido.getHeader(nome)` continua com o original, como antes |
| `getEntityStream()` | `CorpoDoPedido.ler(pedido)`, que devolve os bytes e deixa o corpo para a rota. Se o filtro antigo lia e **não** devolvia com `setEntityStream`, a rota recebia corpo vazio: chame também `CorpoDoPedido.trocar(pedido, new byte[0])` |
| `setEntityStream(fluxo)` | `CorpoDoPedido.trocar(pedido, bytes)` |
| `hasEntity()`, `getLength()` | `CorpoDoPedido.ler(pedido).length > 0`, `pedido.getContentLength()`. Corpo enviado em pedaços (`Transfer-Encoding: chunked`) tem `getLength()` igual a -1 e mesmo assim existe |
| `getMediaType()`, `getAcceptableMediaTypes()`, `getAcceptableLanguages()` | `CabecalhoDoPedido.tipo(pedido)`, `.formatos(pedido)`, `.idiomas(pedido)` |
| `getUriInfo().getPath()` | `EnderecoDoPedido.relativo(pedido)` |
| `getUriInfo().getPathParameters()` | `pedido.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE)`, um `Map<String, String>`. Só existe depois da escolha da rota |
| `getCookies()`, `setProperty`, `getProperty` | `pedido.getCookies()`, `pedido.setAttribute`, `pedido.getAttribute` |
| `setSecurityContext(novo)` | Guarde o usuário em um atributo do pedido e leia dele onde a rota usava `SecurityContext`. O `pedido.getUserPrincipal()` continua com o original, como antes |
| `abortWith(resposta)` | `throw RespostaPronta.barrar(resposta)`. Nenhum tratador de erro vê essa resposta, e os filtros de resposta rodam, como antes. Sem `type`, ela sai como `application/octet-stream`, e não com o tipo da rota. A camada repete isso: não acrescente o tipo |
| `setMethod`, `setRequestUri` | Filtro de servlet com um `HttpServletRequestWrapper` que troca `getMethod`, `getRequestURI` e `getRequestURL` |

Em `multipart/form-data`, o `CorpoDoPedido` devolve vazio e não troca nada. Se o filtro antigo lia o corpo do upload, registre a dúvida.

### O que o filtro de resposta lia e trocava (F47)

| `ContainerResponseContext` | No `FiltroDeResposta` |
|---|---|
| `getStatus()`, `setStatus(n)` | No `aoResponder`: `resposta.getStatus()`, `resposta.setStatus(n)` |
| `getHeaders().putSingle(nome, valor)`, `remove(nome)` | No `aoResponder`: `resposta.setHeader(nome, valor)`, `resposta.setHeader(nome, null)` |
| `getHeaders().add(nome, valor)` | No `aoResponder`: os valores saíam em uma linha só, com vírgula e sem espaço: `setHeader(nome, atual + "," + valor)` |
| `getEntity()`, `hasEntity()`, `getMediaType()` | No `trocar`: `resposta.getBody()`, `resposta.hasBody()`, `resposta.getHeaders().getContentType()` |
| `setEntity(novo)` | No `trocar`: `return comCorpo(resposta, novo);` |
| `setEntity(novo, null, tipo)` e troca do `Content-Type` | No `trocar`, com o tipo novo, como no exemplo abaixo |
| `setEntityStream(fluxo)` | Filtro de servlet que embrulha a resposta e troca o `getOutputStream` |

```java
@Component
class ErroPadrao extends FiltroDeResposta {
    @Override
    protected ResponseEntity<?> trocar(HttpServletRequest pedido, ResponseEntity<?> resposta) {
        if (!resposta.getStatusCode().isError() || resposta.hasBody()) {
            return resposta;
        }
        return ResponseEntity.status(resposta.getStatusCode()).headers(resposta.getHeaders())
                .contentType(MediaType.APPLICATION_JSON).body(new Erro(resposta.getStatusCode().value()));
    }
}
```

- **Corpo em resposta que não tinha nenhum**, como 204 e 404, saía como `application/octet-stream` quando o filtro não dizia o tipo. Texto e bytes saem assim; objeto vira erro 500. A camada repete os dois. Não "corrija" pondo o tipo.
- **Filtro que falha** dá 500, mesmo que exista um tratador para a exceção.
- **Interceptadores.** O que o `WriterInterceptor` fazia **antes** do `proceed()` segue a tabela, só quando `resposta.hasBody()`: `setEntity` no `trocar`, cabeçalho no `aoResponder`, `setOutputStream` no filtro que embrulha a resposta. Cabeçalho posto **depois** do `proceed()` nunca chegava a quem chama: não traga. O `ReaderInterceptor` que trocava o `InputStream` vira `CorpoDoPedido.trocar` no `preHandle`, só nas rotas que recebem o corpo como objeto: em rota com `@FormParam` ele não rodava. O que ele fazia com o objeto lido vai para o começo da rota.

## Tratadores de erro

Cada `ExceptionMapper` vira um método em um `@RestControllerAdvice` do serviço, limitado ao contrato antigo. Vale o do tipo mais próximo do erro, como antes.

```java
@RestControllerAdvice(annotations = ContratoLegado.class)
class TratadorDeErros {
    @ExceptionHandler
    ResponseEntity<Erro> negocio(NegocioException e) {
        return responder(422, new Erro(e.getCodigo(), e.getMessage()));
    }

    /** O antigo ExceptionMapper<Exception>. Recebe também os erros do motor: rota que não existe, verbo errado. */
    @ExceptionHandler
    ResponseEntity<Erro> qualquerOutro(Exception e) {
        return responder(ErrosComoAntes.status(e), new Erro("ERRO", ErrosComoAntes.mensagem(e)));
    }

    private static ResponseEntity<Erro> responder(int status, Erro erro) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(erro);
    }
}
```

- **`annotations = ContratoLegado.class`** é o que mantém o tratador longe dos endereços de fora da aplicação antiga. Sem isso, `/` e `/health` passam a responder com o corpo de erro do serviço.
- **Tratador de `Exception` ou `Throwable`:** só existe se o serviço antigo tinha um. Leia o erro com `ErrosComoAntes`: `status`, `mensagem` (`HTTP 404 Not Found`) e `classe` (`NotFoundException`). Onde o código antigo perguntava `e instanceof WebApplicationException`, pergunte `e instanceof RespostaPronta || e instanceof ErrorResponse`. JSON quebrado e campo desconhecido chegam como erro comum, fora desses dois.
- **Tratador de uma filha**, como `ExceptionMapper<NotFoundException>`, vira um método para `RespostaPronta` que olha `ErrosComoAntes.classe(e)` e, nos outros casos, devolve `e.resposta()`.
- **Tratador que devolvia o próprio `getResponse()`** devolve `e.resposta()`, com status e cabeçalhos. Se montava uma resposta nova, os cabeçalhos do erro (como `Allow`) se perdiam. Mantenha assim.
- **Validação** chega como `ConstraintViolationException`, igual a antes. O caminho do campo (`criar.arg0.prazo`) sai de `ErrosComoAntes.caminho(violacao)` (F19). O texto da regra vem do `ValidationMessages.properties` da skill `kraken-base-spring` (F11).
- **Sem tratador**, a camada responde o status antigo sem corpo. Não crie tratador para "melhorar" isso.
- **`WebApplicationException` pura, com corpo e sem causa**, saía direto, sem passar por nenhum tratador. A `RespostaPronta` repete isso. Por isso a exceção filha precisa do `.daClasse(...)`.
- **Parâmetros do método:** a exceção, `HttpServletRequest` e `HandlerMethod`. `@RequestHeader`, `@PathVariable` e `@RequestParam` não funcionam em um `@ExceptionHandler`: o próprio tratador falha, e todo erro do serviço vira 500. Leia do `HttpServletRequest`. Idioma e formato pedidos saem de `CabecalhoDoPedido.idiomas(pedido)` e `.formatos(pedido)`, da camada, porque os métodos do Spring dão erro 500 para valores que o motor antigo aceitava, como `pt_BR` (D15).
