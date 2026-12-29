# Filtros e tratadores de erro

## Filtros

O motor antigo não rodava todo filtro em todo pedido. A diferença aparece nos erros: um 404 de rota inexistente saía sem o cabeçalho que o filtro de entrada preparava. Escolha a peça pela anotação antiga:

| Filtro JAX-RS | Rodava em | No Spring, com a camada |
|---|---|---|
| `ContainerRequestFilter` | Pedido que achou uma rota. **Não** rodava em 404, 405, 406 e 415 da escolha da rota, nem no `OPTIONS` automático | `HandlerInterceptor`, no `preHandle` |
| `ContainerRequestFilter` com `@PreMatching` | Todo pedido | `OncePerRequestFilter` (filtro de servlet), com `@Order` maior que o do filtro de resposta |
| `ContainerResponseFilter` | Toda resposta da aplicação JAX-RS, inclusive erro. Só não rodava no 500 que nenhum tratador pegou | `@Component` que estende `FiltroDeResposta`, da camada |
| Filtro com `@NameBinding` | Só nos métodos com a anotação | `HandlerInterceptor` que olha a anotação no `HandlerMethod` |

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

- Registre os interceptadores em `WebMvcConfigurer.addInterceptors`, na ordem do `@Priority`: número menor entra primeiro. Nos filtros de resposta a ordem era a contrária: o de número maior rodava primeiro.
- `abortWith(resposta)` vira `throw RespostaPronta.barrar(resposta)` no `preHandle`. Nenhum tratador de erro vê essa resposta, como antes.
- Filtro de servlet que põe cabeçalho depois do `doFilter`: no Liberty a resposta já tinha saído, e o cabeçalho nunca chegava a quem chama. Não traga essa linha.
- `postHandle` e `ResponseBodyAdvice` não servem no lugar do `FiltroDeResposta`: chegam tarde ou não rodam em erro.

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
