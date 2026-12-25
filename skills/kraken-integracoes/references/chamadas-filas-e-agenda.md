# Chamadas a outros sistemas, filas e tarefas agendadas

## Cliente HTTP

A regra é mandar ao vizinho o mesmo pedido de antes. O espião mostra a diferença (`kraken-linha-de-base`, `references/espiao.md`).

| Hoje | No pull request 1 |
|---|---|
| `HttpURLConnection` | Continua. Funciona no Java 25 |
| Apache HttpClient 4 | Continua. Não depende do `javax` |
| Cliente JAX-RS (`ClientBuilder`) do servidor | `RestClient` do Spring, com tudo configurado à mão |
| Cliente gerado de WSDL (JAX-WS) | Gere de novo com o plugin do CXF na versão `jakarta`, e compare o XML enviado |

O que o cliente JAX-RS do Liberty fazia sozinho e o `RestClient` não faz:

- **Tempo limite:** 30 segundos para conectar e 60 para receber (padrão do motor antigo). No Spring, declare:

  ```
  spring.http.clients.connect-timeout=30s
  spring.http.clients.read-timeout=60s
  ```

  Se o código antigo definia outro valor, use o valor dele.
- **Cabeçalhos:** `User-Agent`, `Accept`, `Cache-Control` e `Pragma` mudam. Mande os que o vizinho usa.
- **Redirecionamento:** o cliente antigo não seguia. Declare `spring.http.clients.redirects=dont-follow`.
- **Erro 4xx e 5xx:** o `RestClient` lança exceção em `retrieve()`. O cliente antigo só lançava quando o código pedia o corpo já convertido (`get(Classe.class)`), e não quando pedia o `Response`. Use `exchange()` para manter os dois casos.
- **JSON:** dê ao cliente o mesmo `ObjectMapper` que ele tinha. O da API pode omitir campo que o vizinho espera.

Não acrescente nova tentativa, cache nem limite de chamadas. Se fazem falta, são outra mudança.

Certificado e chave de cliente saem do `server.xml` (`keyStore`, `ssl`) e viram um `ssl bundle` do Spring Boot (`spring.ssl.bundle.*`). O arquivo e a senha continuam fora do repositório.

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
