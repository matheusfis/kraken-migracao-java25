# O que cada peça vira

Ache o tipo pelo que a lib usa hoje. Uma lib pode ter mais de um.

| Hoje | No Spring Boot 4 | O que muda sem avisar |
|---|---|---|
| Só Java, sem `javax` | Quase nada: subir o Java e as dependências | Formato de data e de número por idioma mudou desde o Java 9. Codificação padrão virou UTF-8 no 18 |
| Constantes e classes de dados | Trocar só as anotações `javax` | Constante usada em anotação é copiada para dentro do serviço ao compilar: mudar o valor exige recompilar quem usa |
| `ContainerRequestFilter` | `HandlerInterceptor`, registrado por um `WebMvcConfigurer`. Estenda a peça pronta [AntesDaRota](../assets/pecas/AntesDaRota.java) | Só rodava quando uma rota era escolhida: 404, 405, 406 e 415 saíam sem passar por ele. Um filtro de servlet rodaria em todos. `getHeaderString` juntava com vírgula o cabeçalho que chega em duas linhas, e `getHeader` devolve só a primeira |
| `ContainerRequestFilter` com `@PreMatching` | `OncePerRequestFilter` | A ordem em relação aos filtros do serviço |
| `ContainerResponseFilter` | Filtro de servlet, que age antes do envio e troca o que a rota escreveu. Estenda a peça pronta [NaResposta](../assets/pecas/NaResposta.java) | Rodava também em 404, 405, 406 e 415, em que o filtro de pedido não rodava; só ficava de fora o 500 que ninguém tratou. `putSingle` troca o valor que a rota pôs, e `add` soma. `postHandle` chega tarde para mudar cabeçalho, e não roda em erro |
| Filtro que troca cabeçalho do pedido, ou que lê ou troca o corpo | Filtro de servlet que passa adiante um `HttpServletRequestWrapper`. Para o cabeçalho, ele responde em `getHeader`, `getHeaders` e `getHeaderNames`. Para o corpo, em `getInputStream` e `getReader`, com os bytes guardados | Em um `HandlerInterceptor`, a rota não vê a troca. Se ele lê o corpo, não sobra nada para a rota, e ela responde 400. Upload (`multipart/form-data`) passa sem ser lido |
| `ExceptionMapper` | `@RestControllerAdvice`, com `@Order` | Um tratador para `Exception` passa a receber os erros do próprio Spring, com outro texto |
| `MessageBodyReader`, `MessageBodyWriter`, `ContextResolver<ObjectMapper>` | Peça que ajusta o `JsonMapper` (`JsonMapperBuilderCustomizer`) | Vale para o JSON do serviço inteiro. Definir um `ObjectMapper` não troca mais o do Spring |
| CDI: `@Inject`, `@ApplicationScoped`, `@Produces` | `@AutoConfiguration` com um `@Bean` para cada peça | `@Dependent` cria uma por uso, e o `@Bean` cria uma só. Dado em campo vaza entre chamadas |
| Interceptador CDI ou EJB (`@AroundInvoke`) | Aspecto, com `spring-boot-starter-aspectj` | Chamada de um método a outro da mesma classe não passa por ele |
| EJB: `@Stateless`, `@Singleton`, `@Schedule` | `@Bean` com `@Transactional`; trava à mão no lugar do `@Singleton`; `@Scheduled` | O EJB abria transação e trava sozinho. Agendamento roda em cada instância |
| Cliente HTTP (JAX-RS Client, HttpClient 3 ou 4) | `RestClient`, com o endereço e os tempos em propriedade da lib. No lugar do cliente do JAX-RS, leve junto as peças `ClienteComoAntes`, `ConexaoComoAntes` e `AlvoComoAntes`, da camada do Kraken | Um `RestClient` comum muda endereço, cabeçalho e JSON, e o erro do outro sistema vira 500 (H15 a H19). Escreva os tempos antigos |
| Cliente SOAP | JAX-WS com `jakarta`, com as classes geradas de novo | O Java não traz mais o JAX-WS nem o JAXB |
| Configuração lida de JNDI ou `System.getenv` | `@ConfigurationProperties` com prefixo da empresa | Mantenha a variável antiga funcionando, ou diga na especificação que mudou. Em uma lista, o Spring tira os espaços em volta de cada item, e o `split(",")` não tirava |
| Log com Log4j 1 ou padrão próprio | SLF4J na lib, sem trazer implementação | O formato da linha é do serviço, e alguém pode ler esse log |
| Starter de Spring Boot 1, 2 ou 3 | Starter novo, com `AutoConfiguration.imports` | Ver [spring-boot-4.md](spring-boot-4.md) |
| Parent da empresa | Prefira um BOM e as configurações de plugin. Se o parent fica, uma versão maior nova | Ele prende versões que o Spring Boot cuidaria |
| BOM da empresa | BOM novo, só com as libs da empresa que já servem | Item antigo no BOM novo traz `javax` de volta |
| Plugin do Maven | Suba o Java e as dependências do plugin | Ele roda com o Java do build de cada time |

## Dado da chamada que ia de uma peça a outra

- `ContainerRequestContext.setProperty` vira atributo do pedido (`HttpServletRequest.setAttribute`).
- `ThreadLocal` e `MDC` precisam ser limpos no fim, também em erro: o servidor reaproveita a thread. Se a resposta ainda usa o dado, limpe no `aoTerminar` da `NaResposta`. Senão, no `depois` da `AntesDaRota`.

## Por que as duas peças prontas

As duas ficam em [assets/pecas](../assets/pecas). Copie, troque a linha do pacote e estenda. Foram medidas contra o Liberty na lib de exemplo, no Spring Boot 4.2.1, em 27 chamadas. Escritas à mão, elas erram nestes pontos, e nenhum aparece no `MockMvc`:

- **Interceptador roda também em `/error`.** Verbo errado, `Accept` e tipo de corpo recusados viram `sendError`, e o pedido passa de novo pela aplicação. A lib que exige um cabeçalho troca o 405 pela recusa dela.
- **Interceptador roda na busca de arquivo estático**, que é onde cai o endereço que não existe. O 404 vira a recusa da lib.
- **Filtro que escreve o cabeçalho antes de chamar o resto perde para a rota.** O `putSingle` valia mais do que a rota.
- **Depois do `sendError`, o Tomcat ignora cabeçalho novo.** Filtro que escreve no fim some do 404 e do 405.

## Ordem entre várias libs

Comece pela que não depende de nenhuma outra da empresa. `Libs.java listar --empresa GRUPO`, em cada lib, mostra quem depende de quem. BOM e parent saem por último.
