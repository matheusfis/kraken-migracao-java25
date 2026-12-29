# Chamadas a outros sistemas, filas e tarefas agendadas

## Cliente HTTP

A regra é mandar ao outro sistema o mesmo pedido de antes, e tratar a resposta dele do mesmo jeito. O espião mostra a diferença (`espiao.md`, nas referências da skill `kraken-linha-de-base`).

| Hoje | No pull request 1 |
|---|---|
| Cliente JAX-RS (`ClientBuilder`) do servidor | `RestClient` feito pelo `ClienteComoAntes`, da camada |
| `HttpURLConnection` | Continua. A camada desliga a repetição de `POST` na subida, como o Liberty fazia (H19). Sem a camada, use `-Dsun.net.http.retryPost=false` |
| Apache HttpClient 4 | Continua. Não depende do `javax` |
| Cliente gerado de WSDL (JAX-WS) | Gere de novo com o plugin do CXF na versão `jakarta`, e compare o XML enviado |

### Do cliente JAX-RS para o RestClient

As peças ficam na camada (`assets/compatibilidade`, da skill `kraken-rotas-mvc`). Crie o cliente uma vez, em uma classe `@Configuration`:

```java
@Bean
RestClient clienteDeCidades() {
    return ClienteComoAntes.criar("liberty", new ConexaoComoAntes());
}
```

O primeiro valor diz quem fazia o JSON **deste cliente**, e não o das rotas:

| No código antigo | Valor |
|---|---|
| Nenhum `register` com Jackson | `"liberty"`, mesmo que o WAR tenha outro Jackson |
| `register(JacksonJsonProvider.class)` ou parecido | A versão desse Jackson no WAR, como `"2.8.11"` |
| `register` com um `ObjectMapper` próprio | `criar(ClienteComoAntes.mapeador("2.8.11").rebuild()` com os mesmos ajustes `.build(), conexao)` |

| Antes | Depois |
|---|---|
| `cliente.target(url).path("cidades").path(cep)` | `AlvoComoAntes.de(url).caminho("cidades").caminho(cep)` |
| `.path("{cep}").resolveTemplate("cep", cep)` | `.caminho("{cep}", cep)` |
| `.queryParam("uf", uf)` | `.acrescentar("uf", uf)` |
| `.request("application/json").get(Cidade.class)` | `cidades.get().uri(alvo.montar()).accept(APPLICATION_JSON).retrieve().body(Cidade.class)` |
| `.post(Entity.json(pedido), Recibo.class)` | `cidades.post().uri(alvo.montar()).contentType(APPLICATION_JSON).body(pedido).retrieve().body(Recibo.class)` |
| `Response r = ...get(); if (r.getStatus() == 404) ...` | `.exchange((pedido, r) -> { if (r.getStatusCode().value() == 404) ...; return r.bodyTo(Cidade.class); })` |
| A rota devolve o `Response` que veio de lá | `.exchange((pedido, r) -> ClienteComoAntes.repassar(r))` |
| `catch (NotFoundException e)` | `catch (RespostaPronta e)`, com `e.classe().equals("NotFoundException")` |
| `catch (WebApplicationException e)` | `catch (RespostaPronta e)`. O status e o corpo estão em `e.resposta()` |
| `catch (ProcessingException e)` | `catch (RestClientException e)`. A conexão recusada e o tempo esgotado caem aqui |
| `client.register(filtroDePedido)` | `cidades.mutate().requestInterceptor(...).build()` |

Entregue ao `uri(...)` sempre o `URI` pronto do `montar()`. Com um texto, o `RestClient` codifica de novo, e `%41` vira `%2541` (H15).

**O erro do outro sistema faz parte do contrato (H17).** Sem `catch`, o 404 dele chegava a quem chama como 404, com os cabeçalhos e o corpo dele. O `ClienteComoAntes` mantém isso com `retrieve()`. Não acrescente um tratamento "melhor": hoje alguém pode depender do que sai. Se vazar esse corpo é um problema, anote em `duvidas.md` para uma mudança à parte.

### Tempos, certificado e proxy

O cliente antigo desistia em 30 segundos para conectar e 60 para receber, e não seguia redirecionamento. É o que `new ConexaoComoAntes()` faz. Procure outro valor no código (`client.property`) e no `webTarget` do `server.xml`:

| Propriedade antiga (`com.ibm.ws.jaxrs.client.`) | Agora |
|---|---|
| `connection.timeout`, `receive.timeout` | `.tempos(Duration.ofMillis(...), Duration.ofMillis(...))` |
| `ssl.config` | `.certificados(pacotes.getBundle("nome").createSslContext().getSocketFactory())`, com `SslBundles pacotes` |
| `proxy.host`, `proxy.port` | `.intermediario(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(host, porta)))` |
| `disableCNCheck` | Não há peça. Anote em `duvidas.md`: a conferência do nome no certificado volta a valer |
| `ltpa.handler`, `oauth.sendToken`, `saml.sendToken` | Não há peça. O cookie do Liberty deixou de existir (F35). Anote em `duvidas.md` |

Certificado e chave saem do `server.xml` (`keyStore`, `ssl`) e viram um `ssl bundle` do Spring Boot (`spring.ssl.bundle.*`). O arquivo e a senha continuam fora do repositório. HTTPS e proxy não foram medidos: prove com um caso.

Não acrescente nova tentativa, cache nem limite de chamadas. Se fazem falta, são outra mudança.

### O que ainda sobra

De 2.306 chamadas medidas contra o Liberty, 89 saem diferentes, quase todas quando o outro sistema responde vazio, cortado ou malformado (H18):

- `readEntity` depois de um 204 dava erro. `bodyTo` devolve nulo. Se o código não olha o status antes, lance o erro à mão.
- Uma resposta cortada no meio virava texto incompleto. Agora é `RestClientException`.
- JSON em ISO-8859-1 dava erro e agora é lido.
- Vários cookies vão em uma linha só, e não em uma linha cada.

## Filas

| Hoje | Depois |
|---|---|
| `@MessageDriven` | `@JmsListener(destination = "...")` |
| `maxConcurrency`, `maxSession` do `jmsActivationSpec` | `spring.jms.listener.min-concurrency` e `max-concurrency`. O Spring começa com 1 |
| Mensagem volta para a fila quando o método falha | `spring.jms.listener.session.transacted=true` |
| `JMSContext`, `MessageProducer` | `JmsClient` ou `JmsTemplate` |

Compare a mensagem inteira: corpo, `JMSType`, propriedades, persistência e prioridade. O `JmsTemplate` grava uma propriedade a mais (`_type`) se um conversor de tipo estiver configurado. Kafka não muda de comportamento com o servidor: suba a versão do cliente e confira o serializador.

Esta parte não foi medida em laboratório. Trate como hipótese e prove com um servidor de fila de teste.

## Tarefas agendadas

`@Schedule(hour = "*", minute = "*/5")` vira `@Scheduled(cron = "0 */5 * * * *", zone = "America/Sao_Paulo")`, com `@EnableScheduling` em uma classe de configuração.

- No EJB, o que não é escrito vale `0`: `@Schedule(hour = "2")` é às 2h00m00s.
- No EJB, o padrão é `persistent = true`: em um grupo de servidores, a tarefa rodava uma vez só. No Spring, roda em **todas** as instâncias. Se há mais de uma, é dúvida para a pessoa.
- O Spring usa um só fio para todas as tarefas (`spring.task.scheduling.pool.size=1`). Uma tarefa lenta atrasa as outras.

## Trabalho em segundo plano

`@Asynchronous` vira `@Async`, com `@EnableAsync`. O retorno `Future<T>` com `AsyncResult` vira `CompletableFuture<T>`. O Spring usa 8 fios e uma fila sem limite: se a máquina cair, o que está na fila se perde, como antes.

`ManagedExecutorService` buscado por `@Resource` vira um `TaskExecutor` declarado com `@Bean`, com o mesmo tamanho.
