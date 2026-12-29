# Diferenças que quem chama a API pode perceber

Versão 5, de 29/12/2026. Assunto: levar um serviço REST de Java 8, JAX-RS e WebSphere Liberty direto para Java 25 e Spring Boot 4.2.1, sem mudar nada para quem chama.

São 145 linhas. Em 142, os dois lados foram executados e comparados. Em 3, só uma parte foi executada. Nenhum código do banco foi visto: tudo aqui saiu de serviços de exemplo.

**O caminho escolhido é o Spring MVC**, com a camada de compatibilidade da pasta `camada-mvc/`. Sem ajuste, ele muda 143 das 145 linhas. Com a camada e as peças das outras skills, sobram 14, explicadas no fim.

O que mudou da versão 4 para a 5: entraram C19, D14, D15 e F39, e a C7 foi refeita. A auditoria de uma migração de exemplo mostrou que a camada ainda obedecia ao charset de um JSON. Foram 540 chamadas de cada lado, com 13 jeitos de ler o corpo e 12 de declarar o charset. A D15 saiu de outra migração de exemplo, que dava erro 500 para `Accept-Language: pt_BR`: foram 461 valores de idioma e 440 de formato, de cada lado. Na F39 foram 1.538 combinações dos quatro cabeçalhos de condição: com a peça da camada, 20 ficaram diferentes, todas com a sigla `BRT` no lugar de `GMT` na data. Com o `checkNotModified` do Spring, 881.

O que mudou da versão 3 para a 4: entraram B8, C14 a C18, D13, E22, F33 a F38 e H13, medidas em um segundo serviço de exemplo, com banco, senha, XML e upload, e em serviços pequenos feitos para uma dúvida só.

O que mudou da versão 2 para a 3:

- Entraram 30 linhas: A11 a A14, B7, C11 a C13, D9 a D12, E16 a E21 e F21 a F32.
- A coluna "Como preservar" agora cita só peças da camada final e propriedades do Spring.
- C7, D4, D8, E5, E10, F10, F14 e F20 ganharam ajuste no Spring MVC.

## Como ler

- **Onde procurar**: o que buscar no código, na configuração ou em quem chama. Se o serviço não tem aquilo, a linha não se aplica.
- **Antes**: Liberty 17.0.0.2 com `jaxrs-2.0` (o motor é o Apache CXF) em Java 8.
- **Spring MVC sem ajuste**: a anotação do JAX-RS trocada pela equivalente do Spring, sem nenhum cuidado extra. MVC é o módulo web padrão do Spring.
- **CXF sem ajuste**: o mesmo código JAX-RS, só com `javax` trocado por `jakarta`, rodando no Apache CXF 4.2.5 dentro do Spring Boot.
- **Testado**: os dois lados foram executados. **Testado em parte**: um pedaço foi executado e o resto foi lido.
- **Como preservar**: o ajuste foi executado, menos onde está escrito "não testado" ou "sem ajuste". "A camada" é o código da pasta `camada-mvc/`, e `@ContratoLegado` é a marca que liga as regras antigas em um controller.
- "Não medido" na coluna do CXF: as linhas da versão 3 foram medidas só no caminho escolhido.
- "Medição própria" quer dizer que não achei uma página oficial que diga aquilo. O que vale é a resposta gravada.

O grupo H foi medido em outro serviço de exemplo, com CDI (a injeção do Java EE), EJB (os componentes de negócio do Java EE) e banco Derby em memória. Nele, a coluna do CXF repete a do MVC, porque a injeção é do Spring nos dois.

Os códigos das linhas (A1, B2...) não mudam. Linha nova entra no fim do grupo.

## O placar

Conta como diferença qualquer mudança de status, de cabeçalho com efeito ou de corpo. A ordem dos campos não conta.

Chamadas diferentes em cada conjunto. Os dois primeiros são os das versões anteriores. A lista 3 foi feita a partir das regras do código do Liberty, e as sondas são da thread que cria os agentes.

| Versão nova | Comuns (70) | Difíceis (117) | Lista 3 (435) | Sondas (418) |
|---|---|---|---|---|
| **Spring MVC com a camada final** | **2** | **8** | **4** | **12** |
| Apache CXF dentro do Spring Boot, com os ajustes | 3 | 9 | não medido | não medido |
| Spring MVC com os ajustes da versão 2 | 8 | 18 | não medido | não medido |
| Apache CXF dentro do Spring Boot, sem ajuste | 10 | 13 | não medido | não medido |
| Jersey dentro do Spring Boot, sem ajuste | 37 | 57 | não medido | não medido |
| Spring MVC sem ajuste | 59 | 83 | não medido | 259 |

A comparação é contra o WAR que leva o próprio Jackson 2.9. Contra o WAR que usa o JSON do Liberty, a camada final fica em 2, 9, 4 e 13.

Nas duas últimas colunas entram respostas em que só sumiu a página HTML de erro do servidor: nas sondas, 8 das 12. Na lista 3, elas foram contadas à parte: 8. O número do Spring sem ajuste nas sondas já desconta o `Content-Language` e usa parâmetros opcionais. Em 141 delas, mudou o status.

Das 10 que sobram nas 187, 8 são de pedido HTTP fora da norma (E11), 1 é o `%` solto (E7) e 1 é a página de erro (F7).

## As diferenças

### A. Erros silenciosos: a chamada responde 200 e o resultado está errado

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| A1 | Dado guardado em campo da classe do endpoint | Classe com `@Path` que tem campo alterado dentro de um método, por exemplo `private String cliente;` ou um `SimpleDateFormat`. | O JAX-RS cria um objeto novo a cada chamada. Em 400 chamadas, 20 ao mesmo tempo, nenhuma recebeu dado de outra. | Um objeto só atende todo mundo. 399 de 400 chamadas responderam com o dado de outra chamada. | Depende do registro. Com `setServiceBean`, 399 de 400. Com `setResourceClasses`, nenhuma. | Trocar o campo por variável local ou parâmetro. Até trocar: `@Scope("prototype")` no controller, ou `setResourceClasses` no CXF (ver A2). Se a classe recebe dependência no construtor, o `SpringResourceFactory` do CXF não sobe, e é preciso escrever uma fábrica própria: 0 de 400. | [JAX-RS, 3.1.1][jaxrs]; [Spring, escopos][escopo]; [CXF, ciclo de vida][cxfcfg] | Testado |
| A2 | Validação pulada no CXF com um objeto por chamada | Só quando a migração usa CXF com `setResourceClasses`. | Corpo inválido responde 400. | Igual: 400. | Com o `JAXRSBeanValidationInInterceptor`, corpo inválido responde 200. O único sinal é um aviso no log. | Usar `setInvoker(new JAXRSBeanValidationInvoker())` no lugar do interceptor. | [CXF, validação][cxfval] | Testado |
| A3 | Campo com uma letra minúscula antes de maiúscula | DTO com campos como `vParcela`, `cPF`, `nConta`, `dVencto` e getter gerado pela IDE (`getvParcela`). | Os campos saem e entram normalmente no JSON. | Na resposta, os campos somem com status 200 (4 de 6 sumiram). No pedido, o valor enviado é ignorado com status 200 e vale o padrão da classe. | Igual, porque o CXF usa Jackson 2. | `JsonComoAntes`, na camada, devolve os nomes antigos em todos os DTOs. Sem a camada: `@JsonProperty("vParcela")` em cada campo. Ligar só `configureForJackson2()` não resolve. | [Jackson 3, item 2882][jdb] | Testado |
| A4 | Getter que começa com sigla ou letra maiúscula dupla | `getIOF`, `getCPF`, `getURLBase`; com Lombok, `getVParcela`. | Nomes em minúsculas: `iof`, `cpf`, `urlbase`, `vparcela`. | `IOF`, `CPF`, `URLBase`. Com Lombok, `vParcela`, ou `VParcela` com `configureForJackson2()`. | Igual. | O mesmo de A3. | [Jackson 3, item 2882][jdb] | Testado |
| A5 | Vírgula dentro de um parâmetro de lista | `@QueryParam` do tipo `List` ou `Set`. | `status=A,B` vira um item: `["A,B"]`. | Vira dois itens: `["A","B"]`. | Igual. | `@ContratoLegado` já trata. Sem a camada: trocar o conversor de texto para coleção por um que não separa na vírgula. | [Spring, conversão][conv] | Testado |
| A6 | Booleano escrito de outro jeito | `@QueryParam` do tipo `boolean`. | Só `true` vale. `1` e `yes` viram falso, e `talvez` também. | `1` e `yes` viram verdadeiro. `talvez` responde 400. | Igual. | `@ContratoLegado` já trata. Sem a camada: conversor com `Boolean.parseBoolean`. | [Spring, conversão][conv] | Testado |
| A7 | Regras `@NotEmpty`, `@NotBlank` e `@Email` do Hibernate | Import de `org.hibernate.validator.constraints.NotEmpty`, `NotBlank` ou `Email`, no código e dentro das libs já compiladas. | A regra vale. | Essas classes saíram do Hibernate Validator 9. No código próprio dá erro de compilação. Em lib já compilada, a regra some sem aviso. | O mesmo. | Trocar por `jakarta.validation.constraints`. Procurar o nome antigo também dentro dos jars. | Jars 5.1.1, 6.2.6 e 9.1.6, abertos e comparados | Testado |
| A8 | Validação que hoje está desligada | `server.xml` sem `beanValidation-1.1`, `webProfile-7.0` ou `javaee-7.0`, em serviço que usa `@Valid`. | Sem a feature, `@Valid` não faz nada: corpo inválido responde 200. | As regras passam a valer, e quem era aceito recebe 400. | O mesmo, se a validação for ligada. | Conferir a feature antes de migrar. Se estava desligada, migrar desligada e tratar a ativação como mudança combinada. | Medição própria | Testado |
| A9 | Parâmetro ou cabeçalho de texto repetido | `@QueryParam` ou `@HeaderParam` do tipo `String`. | `filtro=a&filtro=b` vale o primeiro: `a`. | Junta os dois: `a,b`. | Igual. | `@ContratoLegado` já trata. Sem a camada: conversor de `String[]` para `String` que pega o primeiro. | Medição própria | Testado |
| A10 | DTO com anotações de XML (JAXB) | `@XmlElement(name = ...)` ou `@XmlTransient` em classe que sai como JSON, em WAR sem Jackson próprio. | O JSON do Liberty usa o nome do `@XmlElement` e esconde o `@XmlTransient`. Com o `JacksonJsonProvider` no WAR, ignora os dois. | Ignora os dois: o nome muda e o campo escondido aparece na resposta. | Ignora os dois. | MVC: `compatibilidade.json=liberty`, com a dependência `jackson-module-jakarta-xmlbind-annotations`. CXF: `JacksonXmlBindJsonProvider`. Só quando o WAR antigo não leva Jackson próprio. | Medição própria | Testado |
| A11 | `@JsonProperty` e `@JsonIgnore` que hoje não valem | DTO com anotação do Jackson (`com.fasterxml`) em WAR que não registra `JacksonJsonProvider`. | O JSON do Liberty ignora essas anotações: saem `um` e `tres`. | Passam a valer: `um` vira `um_dois`, e `tres`, com `@JsonIgnore`, some. Status 200. | Não medido. | `compatibilidade.json=liberty`. Antes, comparar uma resposta gravada com a classe. | Medição própria | Testado |
| A12 | Campo de formulário com o mesmo nome na URL | `@FormParam` em rota chamada também com `?campo=`. | Lê só o corpo. Com `t=url` só na URL, o campo chega nulo. | `@RequestParam` mistura os dois: chega `url`. | Não medido. | `@Formulario("t")`, da camada, no lugar do `@RequestParam`. | [Spring, `@RequestParam`][reqparam] | Testado |
| A13 | Cookie repetido | `@CookieParam`, com o mesmo cookie gravado em dois caminhos ou domínios. | `a=1; a=2` vale o último: `2`. | Vale o primeiro: `1`. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| A14 | Download que passa de 30 segundos | `StreamingOutput`, ou método que devolve arquivo grande ou lento. | Vai até o fim: 38 de 38 linhas em 38 s. | Com `StreamingResponseBody`, para aos 30 s com status 200: 30 de 38 linhas, sem erro para quem chamou. | Não medido. | `@ContratoLegado` já trata. Sem a camada: `spring.mvc.async.request-timeout` maior que o download mais lento: com 60 s, vieram as 38 linhas. | Medição própria | Testado |

### B. JSON de saída

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| B1 | `java.util.Date` | Campo `Date` em DTO de resposta. | Número: `1798132306000`. | Texto: `"2026-12-24T17:11:46.000Z"`. | Igual. | `JsonComoAntes` já trata. Por baixo, liga `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS`. | [JSTEP-2][jstep] | Testado |
| B2 | `LocalDate` e outras datas do `java.time` | Campo `java.time` sem módulo de datas registrado no Jackson. | Objeto: `{"year":2026,"month":"DECEMBER",...}`. | `"2026-12-24"`, ou `[2026,12,24]` com `configureForJackson2()`. | Status 200 com o JSON cortado no meio e um XML de erro colado no fim. | `JsonComoAntes` escreve `LocalDate`, `LocalDateTime`, `LocalTime`, `YearMonth`, `Month`, `Instant` e `Duration` como antes. Se o serviço já registra o módulo de datas, apagar essa parte e repetir a mesma configuração. | [JSTEP-2][jstep] | Testado |
| B3 | Enum com `toString` próprio | Enum que sobrescreve `toString()`. | Sai e entra pelo nome: `ATIVA`. | Sai `Simulação ativa`, e um pedido correto com `ATIVA` responde 400. | Igual. | `JsonComoAntes` já trata, com `configureForJackson2()`. | [JSTEP-2][jstep] | Testado |
| B4 | Ordem dos campos | Consumidor que compara o texto, calcula assinatura do corpo ou lê por posição. | Com o Jackson do WAR, a ordem de declaração na classe. Com o JSON do Liberty, a ordem mudou entre reinícios do mesmo servidor: 2 ordens em 4 inícios. | Ordem alfabética. | Ordem de declaração na classe. | `JsonComoAntes` volta à ordem de declaração, com `configureForJackson2()`. | [JSTEP-2][jstep] | Testado |
| B5 | Campo nulo | Ver se o WAR registra um `JacksonJsonProvider`. Sem ele, vale o Jackson do próprio Liberty. | Com o Jackson do Liberty, campo nulo não aparece, mas nulo dentro de `Map` aparece. Com o Jackson do WAR, os dois aparecem. | Os dois aparecem. | Os dois aparecem. | Com o JSON do Liberty: `compatibilidade.json=liberty`. Sem a camada, omitir nulo só em campo de classe: `changeDefaultPropertyInclusion(i -> i.withValueInclusion(NON_NULL))`. | Medição própria | Testado |
| B6 | `Optional` e `java.sql.Date` | Campos desses tipos no DTO. | `Optional`: `{"present":true}`. `java.sql.Date`: número com Jackson 2, `"2026-12-24"` com Jackson 1. | `Optional`: o valor de dentro. `java.sql.Date`: `"2026-12-24T17:11:46.000Z"`. | Não medido. | Para a data, B1. Para `Optional`, serializador próprio (não testado). | [JSTEP-2][jstep] | Testado em parte |
| B7 | `Locale` em DTO | Campo `Locale`. | Com o Jackson do WAR, `"pt_BR"`. Com o JSON do Liberty, um objeto com vários campos. | `"pt-BR"`. | Não medido. | `JsonComoAntes` devolve `"pt_BR"`. O objeto do JSON do Liberty não foi copiado, e o de `TimeZone` também não: trocar o campo por um tipo próprio. | Medição própria | Testado |
| B8 | `ObjectMapper` configurado pelo serviço | `ContextResolver<ObjectMapper>`, ou um `JacksonJsonProvider` criado com opções. | Nome de campo, data, nulo e campo desconhecido seguem o que o serviço ligou. | O código não compila com o Jackson 3, e quem apaga a classe volta ao padrão: com nomes `snake_case` e data em texto, 83 de 222 respostas a mais mudaram. | Não medido. | Levar cada opção para um `JsonMapperBuilderCustomizer`. Com isso, as 83 voltaram. | Medição própria | Testado |

### C. JSON de entrada

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| C1 | Campo que a classe não conhece | Endpoint que recebe JSON. | 500 sem corpo. | 201: o campo é ignorado. | Igual. | A camada liga `FAIL_ON_UNKNOWN_PROPERTIES` e devolve 500 sem corpo. | [JSTEP-2][jstep] | Testado |
| C2 | JSON quebrado, tipo errado, enum inválido ou vazio | Endpoint que recebe JSON. | 500 sem corpo. | 400 com o JSON de erro do Spring Boot. | Igual. | `@ContratoLegado` já trata. Sem a camada: tratar `HttpMessageNotReadableException` e devolver 500 sem corpo, ou o que o tratador atual devolve. | Medição própria | Testado |
| C3 | `null` em campo `int`, `boolean` ou outro primitivo | DTO de entrada com primitivos. | 201: vale o padrão do tipo. | 400. | Igual. | `JsonComoAntes` já trata, com `configureForJackson2()`. | [JSTEP-2][jstep] | Testado |
| C4 | Texto sobrando depois do JSON | Consumidor que envia algo após a última chave. | 201: a sobra é ignorada. | 400. | 500. | MVC: `JsonComoAntes` já trata. CXF: `READ_FULL_STREAM` desligado. | [JSTEP-2][jstep] | Testado |
| C5 | Corpo vazio | `POST` ou `PUT` com corpo opcional. | Com Jackson no WAR, 201 e objeto nulo. Com o Jackson do Liberty, 500. | 400. | 201. | `@ContratoLegado` já trata. O 500 do JSON do Liberty volta com `compatibilidade.json=liberty`. | [Spring, `@RequestParam` e corpo][reqparam] | Testado |
| C6 | Corpo com o texto `null` | O mesmo de C5. | 201 e objeto nulo. | 400. | Igual. | `@ContratoLegado` já trata. Sem a camada: `@RequestBody(required = false)`. | Medição própria | Testado |
| C7 | Charset declarado em um JSON | Consumidor que manda `Content-Type: application/json; charset=ISO-8859-1`. | O charset não conta: a codificação sai dos primeiros bytes. Corpo em UTF-8 dá 201 com o acento certo. Corpo em ISO-8859-1 dá 500 sem corpo. | Obedece ao charset, com o mesmo status: corpo em UTF-8 é gravado com o acento trocado (`JoÃ£o`). Corpo em ISO-8859-1 passa a ser aceito. | Corpo em ISO-8859-1: igual. O resto não foi medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| C8 | Tipo próprio com construtor de texto dentro do JSON | Classe com `public Documento(String numero)` usada como campo de DTO. | `{"documento":"123"}` funciona. | 400. | Igual. | `JsonComoAntes` já trata, com `configureForJackson2()`. Outra saída: `@JsonCreator(mode = DELEGATING)` no construtor. | Medição própria | Testado |
| C9 | Formulário com mais de 2 MB | `@FormParam` com texto ou arquivo grande. | 200 com 3 MB. | 413. | Igual. | Tomcat: `server.tomcat.max-http-form-post-size=-1`. No Jetty, o `-1` é ignorado e o limite fica em 200 mil bytes: usar um número alto em `server.jetty.max-http-form-post-size`. | [Boot, propriedades][props] | Testado |
| C10 | `Content-Type` malformado, como `json` | Consumidor antigo com cabeçalho errado. | 201. | 415. | Igual. | `@ContratoLegado` já trata. | Medição própria | Testado |
| C11 | Corpo vazio em parâmetro `String` | Método que recebe o corpo como `String`. | Chega `""`, com status 200. | 400. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| C12 | XML ilegível | Endpoint com `@Consumes("application/xml")`. | 400 em `text/plain`, com o texto `JAXBException occurred : ...`. | 400 com o JSON do Spring Boot. | Não medido. | `@ContratoLegado` já trata. O final do texto vem da lib de XML e muda um pouco. | Medição própria | Testado |
| C13 | Número vazio no corpo, como `"prazo":""` | DTO com número, em WAR sem Jackson próprio. | 500 sem corpo com o JSON do Liberty. 400 com o Jackson do WAR, quando a validação recusa. | 400. | Não medido. | Sem ajuste. Nos dois casos a chamada falha. | Medição própria | Testado |
| C14 | Upload sem `boundary` | Consumidor que manda `Content-Type: multipart/form-data`, sem dizer o separador das partes. Está fora da norma. | 200: o motor adivinha o separador. | 500. | Não medido. | Sem ajuste: é um desvio para uma pessoa aceitar. | Medição própria | Testado |
| C15 | JSON ilegível em rota aberta por outra classe | Sub-recurso: `@Path` em método sem verbo, que devolve outra classe. | 204, sem executar o método e sem erro nenhum. O consumidor acha que deu certo. Se um tratador do serviço pega o erro, vale a resposta dele. | 400. | Não medido. | `@ContratoLegado(value = "/api", subRecurso = true)`. | Medição própria | Testado |
| C16 | Upload grande, com muitas partes ou com nome de arquivo longo | Endpoint com `@Consumes("multipart/form-data")`. | 200 com arquivo de 11 MB, com 60 partes e com nome de arquivo de 700 letras. | Conexão cortada com o arquivo de 11 MB. 413 com 60 partes e com o nome longo. | Não medido. | `spring.servlet.multipart.max-file-size=-1` e `max-request-size=-1`, `server.tomcat.max-part-count=1000` e `server.tomcat.max-part-header-size=16KB`. O limite de partes do Tomcat existe por segurança: use um número alto, e não `-1`. | [Boot, propriedades][props]; [Tomcat 11][tomcat] | Testado |
| C17 | Pedido grande recusado antes de ser lido | Upload ou JSON com mais de 2 MB que recebe 404, 405, 415 ou erro de senha. | O consumidor recebe o status, e a conexão continua aberta. Medido com 30 MB. | A conexão é cortada no meio do envio, e o consumidor vê um erro de rede no lugar do status. | Não medido. | `server.tomcat.max-swallow-size=-1`. | [Tomcat 11][tomcat] | Testado |
| C18 | Mais de 1.000 parâmetros em um pedido | `@FormParam`, `MultivaluedMap` ou upload com muitos campos, e consulta com centenas de valores repetidos. | 200 com 1.200 campos na consulta, no formulário e no upload, e com 12.000 no formulário. | 400 no formulário e 413 no upload, acima de 1.000. | Não medido. | `server.tomcat.max-parameter-count=10000`. A camada lê a consulta e o formulário por conta própria, sem esse limite, mas o upload depende dele. | [Tomcat 11][tomcat] | Testado |
| C19 | XML que declara ISO-8859-1 | Rota com `@Consumes` de XML, e consumidor que manda `<?xml version="1.0" encoding="ISO-8859-1"?>` sem charset no `Content-Type`. | Vale a codificação escrita no documento: 200, com o acento certo. | 400, porque o Spring Boot impõe UTF-8 ao pedido. Sem acento no corpo, passa. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |

### D. Parâmetros da URL e do cabeçalho

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| D1 | Parâmetro que não veio | Todo `@QueryParam` e `@HeaderParam`. | Vale nulo, 0, falso ou lista vazia. | 400: o parâmetro é obrigatório por padrão. | Igual. | `@ContratoLegado` já trata. Sem a camada: `required = false` em todos, com o padrão aplicado no código. Com tipo primitivo e `required = false`, a falta vira 500. | [Spring, `@RequestParam`][reqparam] | Testado |
| D2 | Valor que não converte | `@PathParam` e `@QueryParam` que não são texto. | 404 sem corpo. Em cabeçalho, 400. | 400 com o JSON do Spring Boot. | Igual. | `@ContratoLegado` já trata. Sem a camada: tratar `MethodArgumentTypeMismatchException` e devolver 404, ou 400 quando é cabeçalho. | [JAX-RS, 3.2][jaxrs] | Testado |
| D3 | Número vazio, como `pagina=` | `@QueryParam` numérico. | Vale 0, mesmo com `@DefaultValue("10")`. | 400. Com `defaultValue = "10"`, vale 10, sem aviso. | Igual. | `@ContratoLegado` já trata. O `defaultValue` pode ficar na anotação. Tipo com classe (`Integer`) vazio vale nulo. | [Spring, conversão][conv] | Testado |
| D4 | Enum vazio ou em minúsculas | `@QueryParam` do tipo enum. | 404 sem corpo. | 400. | Igual. | `@ContratoLegado` já trata. Vazio e minúsculas voltam a dar 404. | [Spring, conversão][conv] | Testado |
| D5 | Tipo próprio com `fromString` | Classe própria usada direto no parâmetro. | Funciona. | 500, por falta de conversor. Com `valueOf` ou construtor de texto, funciona igual. | Igual. | `@ContratoLegado` já trata. Para `ParamConverter` próprio, declarar um bean `Conversor<T>`. | [Spring, conversão][conv] | Testado |
| D6 | Enum com `fromString` próprio | Enum usado em parâmetro que tem `public static ... fromString(String)`. | Usa o `fromString`: `pf` vira `PF`. | 400. | Igual. | `@ContratoLegado` já trata. Procura `fromString`, `fromValue` e `valueOf`, nessa ordem. Um conversor só com `Enum.valueOf` erra aqui. | [JAX-RS, 3.2][jaxrs] | Testado |
| D7 | Cookie com espaço, aspas, vírgula ou JSON | `@CookieParam`. | Lê o valor. | Chega nulo, com status 200. | Igual. | `@ContratoLegado` já trata. | Medição própria | Testado |
| D8 | Número com espaço ou em hexadecimal | `@QueryParam` numérico, chamado com `%201` ou `0x10`. | 404 sem corpo. | 200: `%201` vale 1 e `0x10` vale 16, mesmo com os outros ajustes. | Igual. | `@ContratoLegado` já trata. Recusa como antes. A exceção é espaço nas pontas do valor de um cabeçalho, que o Tomcat tira antes: ` 7 ` passa de 400 para 200. | Medição própria | Testado |
| D9 | Texto vazio com valor padrão | `@DefaultValue` em texto, cookie ou `Integer`, chamado com `b=` ou só `b`. | Vale o que veio: texto vazio, ou nulo em `Integer`. | Vale o padrão: `b=` vira `padrao`, com status 200. | Não medido. | `@ContratoLegado` já trata. | [Spring, `@RequestParam`][reqparam] | Testado |
| D10 | `Boolean`, `Date` e `Character` como parâmetro | `@QueryParam` com esses tipos. | `Boolean` vazio ou com texto qualquer vale falso. `Date` vazio vale nulo. `Character` sempre dá 500. | `Boolean` vazio vale nulo, e com texto qualquer dá 400. `Date` vazio dá 400. | Não medido. | `@ContratoLegado` já trata. | [Spring, conversão][conv] | Testado |
| D11 | `int` em `@CookieParam`, sem o cookie | `@CookieParam` com tipo primitivo e sem `@DefaultValue`. | 500. | 500 com o JSON do Spring Boot, quando `required = false`. | Não medido. | `@ContratoLegado` já trata. Sai 500 sem corpo. | Medição própria | Testado |
| D12 | Formulário com outro tipo ou outra codificação | `@FormParam` em rota sem `@Consumes`, ou consumidor que manda `charset=ISO-8859-1`. | Corpo em JSON dá 415. `t=%E7` com ISO-8859-1 chega `ç`. | Corpo em JSON dá 200 com o campo nulo. `t=%E7` com ISO-8859-1 dá 400. | Não medido. | `@Formulario`, da camada. | Medição própria | Testado |
| D13 | Cabeçalho que chega em duas linhas, lido no código | `getHeaderString` em filtro, rota ou tratador de erro. | Junta as linhas com vírgula, sem espaço: `X-Canal: 1` e `X-Canal: 2` viram `1,2`. | O `getHeader` do servlet e o `getFirst` do Spring devolvem só a primeira linha: `1`. | Não medido. | `CabecalhoDoPedido.texto(pedido, nome)`, da camada. | [JAX-RS, HttpHeaders][cabjax] | Testado |
| D14 | Formulário recebido como texto | Parâmetro `String` sem anotação em rota com `@Consumes` de formulário, como em um aviso assinado por outro sistema. | O texto como veio: `a=x%20y&b`. | O Spring monta o texto de novo a partir dos campos: `a=x+y&b=`. Troca a escrita e a ordem de campos repetidos, e uma assinatura calculada sobre o texto deixa de bater. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| D15 | Idioma e formato pedidos, lidos no código | `getAcceptableLanguages`, `getAcceptableMediaTypes` ou `getLocale` em rota, filtro ou tratador de erro, para escolher a mensagem ou o formato da resposta. | Aceita quase tudo: idioma com sublinhado, como `pt_BR`, tipo sem barra, como `xml`, e peso inválido, como `q=2`. | O `getAcceptLanguageAsLocales` e o `getAccept` do Spring dão erro 500 para esses valores. O `getLocale` do Tomcat devolve um idioma vazio, e a mensagem sai de outro arquivo. | Não medido. | `CabecalhoDoPedido.idiomas`, `.formatos` e `.idiomaDoServlet`, da camada. | Medição própria | Testado |

### E. Endereço e pedido HTTP

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| E1 | Barra no fim do endereço | Consumidor que chama `/simulacoes/1/`. | 200. | 404. | Igual. | `@ContratoLegado` já trata. Sem a camada: `UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest()`. Com `"/api/**"` não funcionou, por causa do endereço base da aplicação. | [Spring 7.0][sf70]; [filtro][filtro] | Testado |
| E2 | Barra dupla | Consumidor que monta a URL juntando pedaços. | 200. | 404. | Igual. | `@ContratoLegado` já trata. Só a barra repetida logo depois do endereço da aplicação era aceita, e a camada repete isso. | Medição própria | Testado |
| E3 | `%2F` no caminho | `@PathParam` que pode ter barra. | 200, com a barra já convertida. | 400. | 400. | `TomcatComoAntes`, na camada, já liga `encodedSolidusHandling=decode`. | [Tomcat 11][tomcat] | Testado |
| E4 | Barra vertical, chaves ou aspas sem codificar | Consumidor que não codifica a URL. | 200. | 400. | 400. | `TomcatComoAntes`, na camada, já liga `relaxedQueryChars` e `relaxedPathChars`. | [Tomcat 11][tomcat] | Testado |
| E5 | Acento sem codificar na URL | Consumidor que manda `São` direto na URL. | 200, com o texto trocado (`SÃ£o`). | 400. | 400. | MVC: `compatibilidade.tomcat-tolerante=true`: volta a 200, com o texto trocado de antes. Usa classes internas do Tomcat, então ligue só se o log de acesso mostrar o caso. No CXF não foi testado. | Medição própria | Testado |
| E6 | Cabeçalhos ou URL com mais de 8 KB | Token grande no `Authorization`, muitos cookies ou consulta longa. | 200 com cabeçalho de 12 KB e de 40 KB e com URL de 10 KB. | 400, ou 414 quando é a URL. | 400, ou 414 quando é a URL. | `server.max-http-request-header-size=64KB`. | [Tomcat 11][tomcat]; [Boot, propriedades][props] | Testado |
| E7 | Sinal `%` solto na URL | Consumidor que não codifica a URL. | 500 com uma página do Liberty. | 400 com uma página do Tomcat. | 400 com uma página do Tomcat. | Sem ajuste testado. Nos dois casos a chamada falha. | Medição própria | Testado |
| E8 | Porta e endereço base | `httpEndpoint` e `contextRoot` no `server.xml`, `@ApplicationPath` no código. | Porta 9080 e o endereço base do WAR. | Porta 8080 e endereço base vazio. | O mesmo, com `/services` antes dos endpoints. | `server.port`, `server.servlet.context-path` e, no CXF, `cxf.path`. | [Boot, propriedades][props]; [CXF no Boot][cxfsb] | Testado em parte |
| E9 | Contrabarra codificada (`%5C`) no caminho | `@PathParam` com usuário no formato `DOMINIO\usuario`. | 200. | 400. | 400. | `TomcatComoAntes`, na camada, já liga `encodedReverseSolidusHandling=decode` e `allowBackslash`. | [Tomcat 11][tomcat] | Testado |
| E10 | Nome do servidor com sublinhado | Endereço que os consumidores usam, como `http://srv_simulacao:9080`. | 200. | 400 em toda chamada, com qualquer sublinhado no nome. | 400 em toda chamada, com qualquer sublinhado no nome. | MVC: `compatibilidade.tomcat-tolerante=true`: volta a 200. Usa classes internas do Tomcat. Conferir os nomes em uso antes de migrar. Com Jetty no lugar do Tomcat também responde 200. | Medição própria | Testado |
| E11 | Pedido HTTP fora da norma | Cliente feito à mão, robô de monitoração ou balanceador: sem `Host`, com dois `Host`, com `Content-Length` repetido, com espaço ou `@` no nome do cabeçalho, com mais de 100 cabeçalhos, com `#` cru no endereço. | 200. | 400. | 400. | Só o limite de cabeçalhos tem ajuste (`maxHeaderCount`), e a camada já liga. O resto se corrige em quem chama. | [Tomcat 11][tomcat] | Testado |
| E12 | `X-HTTP-Method-Override` | Consumidor que manda `POST` com esse cabeçalho para executar `DELETE` ou `PUT`. | Executa o método do cabeçalho. | 405. | 405. | MVC: `@ContratoLegado` já trata. CXF: propriedade `org.apache.cxf.jaxrs.allow.http.method.override`. | Classe `RequestPreprocessor` do CXF 4.2.5 | Testado |
| E13 | Verificação de saúde na raiz `/` | Balanceador ou monitoração que chama `/` na porta do serviço. | 200, com a página de boas-vindas do Liberty. | 404. | 404. | Apontar a verificação para um endereço do serviço, antes da troca. | Medição própria | Testado |
| E14 | Descrição da API em `?_wadl` | Ferramenta que gera cliente a partir do WADL (arquivo XML que descreve a API). | 200, com o XML. | 404 ou 400. | Ignora o `?_wadl`. | Guardar o XML antes da troca. Conferir no log de acesso se alguém usa. | Medição própria | Testado |
| E15 | Páginas que não existiam | Nada a procurar: vale para todos. | 404 em `/services` e em `/error`. | `/error` responde 500 com um JSON do Spring Boot. | `/services` lista os endpoints publicados. `/error`, igual ao Spring MVC. | MVC: `PaginaDeErro`, na camada, devolve 404 sem corpo. CXF: `cxf.servlet.init.hide-service-list-page=true`. | [CXF no Boot][cxfsb] | Testado |
| E16 | Endereços que o próprio Liberty publica | `mpHealth`, `mpMetrics`, `mpOpenAPI`, `openapi-3.1`, `restConnector` ou `adminCenter` no `server.xml`. O mais seguro é `grep CWWKT0016I messages.log`. | `/health`, `/metrics`, `/openapi`, `/api/docs` e outros respondem na raiz do servidor, na porta da aplicação. Lista completa em `enderecos-do-liberty.md`. | 404 em todos. | 404 em todos. | Ver no log de acesso quem chama cada um. O que tiver uso precisa de um endpoint no mesmo endereço, com a mesma resposta. O Actuator do Spring Boot publica em outro caminho e com outro formato. | Medição própria; [Liberty, saúde][olsaude]; [métricas][olmet]; [OpenAPI][olapi] | Testado em parte |
| E17 | `GET` em classe com `@Consumes` | `@Consumes` na classe do endpoint, e não em cada método. | O `Content-Type` de um `GET` nunca é olhado: 200. | Com `consumes` na classe, todo `GET` sem `Content-Type` dá 415. | Não medido. | `@ContratoLegado` já trata. Sem a camada: pôr `consumes` só nos métodos que leem corpo. | Medição própria | Testado |
| E18 | Atalhos do motor antigo na URL | Log de acesso com `?_method=`, `?_type=` ou `?_ctype=`. | `?_method=DELETE` executa o `DELETE`. `?_type=xml` vale como `Accept`. | Ignora os três: 405 no primeiro, JSON no segundo. | Não medido. | `@ContratoLegado` já trata. | [CXF 3.1.11, `RequestPreprocessor`][cxfsrc] | Testado |
| E19 | Filtro de pedido em rota que não existe | `ContainerRequestFilter` sem `@PreMatching`, como o que confere o token. | Não roda em 404, 405, 406 nem 415. O consumidor recebe o erro da rota. | Como `HandlerInterceptor`, roda no 404: a resposta passou de 404 para 403. | Não medido. | Com `spring.web.resources.add-mappings=false` e `@ContratoLegado`, volta a não rodar. Para barrar: `throw RespostaPronta.barrar(...)`. Filtro com `@PreMatching` vira `OncePerRequestFilter`. | [JAX-RS, 6.2][jaxrs] | Testado |
| E20 | Duas rotas que servem para o mesmo endereço | `/{id}` com número e `/{nome}` com texto na mesma classe, ou dois métodos que só mudam no `@Produces`. | Escolhe uma: `12` vai para a de número e `abc` para a de texto. Letra em rota só de número dá 404 com `Allow`. | 500 na chamada, com `Ambiguous handler methods`. O serviço sobe sem aviso. Letra em rota só de número dá 400. | Não medido. | `@ContratoLegado` já trata. Em empate total, `@Order` no método fixa a escolha que a gravação mostrar. | [Código do Liberty, `JAXRSUtils`][olsrc] | Testado |
| E21 | Acento codificado em ISO-8859-1 na URL | Consumidor antigo que manda `%E7` no lugar de `%C3%A7`. | 200, com o caractere trocado. | 400. | Não medido. | `TomcatComoAntes`, na camada, já trata. | Medição própria | Testado |
| E22 | Classe que o servidor antigo não usa | `Application` que lista as classes em `getClasses()` ou `getSingletons()`; filtro ou tratador de erro sem `@Provider`. | Só vale o que está na lista: a rota fora dela responde 404, e o tratador ou o filtro fora dela não roda. Sem lista, o filtro sem `@Provider` também não roda. | O Spring publica toda classe anotada: a rota escondida passa a responder 200, e o tratador muda a resposta de erro, de 500 para o status dele. | Não medido. | Não levar essas classes para o serviço novo. O inventário mostra quais são. | [JAX-RS, 2.3.2][jaxrs] | Testado |
| E23 | Classe de biblioteca que o servidor usa sozinho | Biblioteca dentro do WAR com `@Path`, `@Provider`, `@WebFilter`, `@WebServlet`, `@Interceptor`, `web-fragment.xml` ou `ServletContainerInitializer`. | A rota da biblioteca responde, o filtro põe o cabeçalho, o tratador muda o erro e o interceptador muda o corpo, sem nada escrito no código do serviço. Com lista no `Application`, as do JAX-RS só valem se estiverem nela; as de servlet valem sempre. | Nada disso roda, nem com a biblioteca já em `jakarta`: a rota responde 404, o cabeçalho some e o erro volta a ser 500. O serviço sobe sem aviso. | Não medido. | Decidir com o dono da biblioteca. Se não houver versão para o Spring, levar a classe para o serviço. | [JAX-RS, 2.3.2][jaxrs] | Testado |

### F. Resposta HTTP

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| F1 | Método que devolve nulo | `return null` em endpoint. | 204 sem corpo. | 200 sem corpo. | Igual. | `@ContratoLegado` já trata. Sem a camada: `ResponseEntity.noContent()`. | [JAX-RS, 3.3.3][jaxrs] | Testado |
| F2 | Método `void` | Endpoint sem retorno. | 204. | 200. | Igual. | `@ContratoLegado` já trata. Sem a camada: `@ResponseStatus(HttpStatus.NO_CONTENT)`. | [JAX-RS, 3.3.3][jaxrs] | Testado |
| F3 | Cabeçalho `Location` | `Response.created(URI)` com endereço relativo. | Endereço completo. | Sai relativo, como foi escrito. | Igual. | `@ContratoLegado` já trata. Deixar o endereço relativo no código. | Medição própria | Testado |
| F4 | `Location` atrás de proxy | Serviço que roda em Kubernetes ou OpenShift, atrás de um proxy que manda `X-Forwarded-Proto`. | Ignora o proxy: `http://servidor:porta/...`. | O Spring Boot percebe a plataforma e passa a usar `https` e o nome externo. Só aparece no ambiente, nunca na máquina do desenvolvedor. | O mesmo. | `server.request.header.forwarded.strategy=none`. O nome mudou no Boot 4.2: antes era `server.forward-headers-strategy`. | [Boot, proxy][proxy] | Testado |
| F5 | Resposta em `text/plain` | `@Produces(TEXT_PLAIN)`. | `text/plain`. | `text/plain;charset=UTF-8`. | Igual. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F6 | Corpo dos erros 400, 404, 405, 406, 409 e 415 | Serviço sem tratador para esses erros. | Sem corpo. | JSON do Spring Boot com `timestamp`, `status`, `error` e `path`. | Igual: sem corpo. | `@ContratoLegado` já trata. Fora dela, `PaginaDeErro` tira o corpo do erro. | [Boot, erros][web] | Testado |
| F7 | Erro que ninguém tratou | Exceção sem `ExceptionMapper`. | 500 com uma página HTML do Liberty. | 500 com o JSON do Spring Boot. | 500 com o JSON do Spring Boot. | Sem ajuste, de propósito: a página antiga mostrava classe e linha do código. Com a camada, sai 500 sem corpo. | Medição própria | Testado |
| F8 | `Accept` malformado, como `json` | Consumidor antigo com cabeçalho errado. | 200. | 406. | Igual. | `@ContratoLegado` já trata. | [Spring 7.1][sf71] | Testado |
| F9 | Cabeçalho `Accept` nas respostas 406 e 415 | Nada a procurar: vale para todos. | Não existe. | Aparece. | Igual: não existe. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F10 | Cabeçalho `Allow` em 405, `OPTIONS` e em caminho que não existe | Consumidor ou ferramenta que lê `Allow`. | Lista todos os métodos da classe. | Lista só os métodos daquele caminho. `OPTIONS` ganha dois cabeçalhos vazios. | Igual. | `@ContratoLegado` já trata. Em sub-recurso, lista os métodos da aplicação toda, e não só os do sub-recurso. | Medição própria | Testado |
| F11 | Texto padrão das validações | Regra sem `message` próprio, em serviço que devolve o texto na resposta. | `may not be null`, sempre em inglês. | `must not be null`. Com `Accept-Language: pt-BR`, passa a `não deve ser nulo`. | `must not be null`, sem tradução. | `ValidationMessages.properties` com os textos antigos. No MVC, também `spring.web.locale` com `spring.web.locale-resolver=fixed`. | Medição própria; [Boot, propriedades][props] | Testado |
| F12 | `X-Powered-By` e `Content-Language` | Nada a procurar: vale para todos. | `Servlet/3.1` e `en-US`. | Somem. | Somem. | `compatibilidade.idioma=en-US` devolve o `Content-Language`. O valor vem de uma resposta gravada. O `X-Powered-By` fica de fora: só revelava o servidor. | Medição própria | Testado |
| F13 | Texto ao lado do status | Consumidor que compara a linha `HTTP/1.1 200 OK` inteira. | `200 OK`. | `200`, sem o texto. | `200`, sem o texto. | Sem ajuste no Tomcat. O Jetty escreve `200 OK`, como o Liberty. Pela norma, quem chama deve ignorar esse texto. | [RFC 9112, seção 4][rfc] | Testado |
| F14 | Tamanho do corpo | Consumidor que lê o `Content-Length`, ou que não entende envio em pedaços. | Até 32 KB, `Content-Length`. Daí em diante, em pedaços (`Transfer-Encoding: chunked`). O JSON escrito pelo Jackson do próprio WAR sai sempre em pedaços. | Depende do retorno do método: texto sempre com `Content-Length`; download escrito aos poucos e JSON dentro de `ResponseEntity`, sempre em pedaços. | Igual no JSON do Jackson. O resto não foi medido. | `@ContratoLegado` já trata. Só não volta o `Content-Length: 0` do 204 e do 304, que o Tomcat não manda. | Medição própria | Testado |
| F15 | Conexão parada | Consumidor ou balanceador que reaproveita conexões. | Fecha em 30 s. | Fecha em 60 s. | Fecha em 60 s. | `server.tomcat.keep-alive-timeout=30s`: voltou a fechar em 30 s. O Jetty já fecha em 30 s sem ajuste. | [Liberty, `httpEndpoint`][olhttp]; [Tomcat 11][tomcat] | Testado |
| F16 | Presença do Spring Security | Migração que inclui o `spring-boot-starter-security`. | Não se aplica. | Mesmo liberando tudo, `;` e `%2F` no caminho viram 400, e 66 das 70 respostas ganham 6 cabeçalhos, entre eles `Cache-Control: no-store`. | Não medido. | Incluir só se o serviço precisar, e ajustar o `StrictHttpFirewall` e os cabeçalhos. | [Firewall][fw]; [cabeçalhos][sechead] | Testado |
| F17 | `Content-Disposition` que ninguém pediu | `@PathParam` no fim do caminho com ponto, como `contrato.2026` ou `contrato.pdf`. | Não existe. | Aparece `inline;filename=f.txt`, uma proteção do Spring. | Igual: não existe. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F18 | `Accept` com charset ISO-8859-1 | Consumidor antigo que pede `application/json;charset=ISO-8859-1`. | 200. | 500. | Igual. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F19 | Caminho do campo no erro de validação | Tratador que devolve `getPropertyPath()` na resposta. | `criar.arg0.prazo`. | Só o nome do campo: `prazo`. | `criar.p.prazo`: o `arg0` vira o nome do parâmetro no código. | MVC: `ErrosComoAntes.caminho(violacao)`, no tratador. CXF: compilar sem a opção `-parameters`, que o Spring Boot liga. | Medição própria | Testado |
| F20 | `Accept` vazio | Consumidor que manda o cabeçalho sem valor. | 406. | 200: passa a aceitar. | Igual. | `@ContratoLegado` já trata. Volta a responder 406. | Medição própria | Testado |
| F21 | Tratador geral que pega os erros do framework | `ExceptionMapper<Exception>` ou `<Throwable>`, comum em lib corporativa de erro. | Recebe também 404, 405, 406 e 415, com a mensagem `HTTP 404 Not Found`. | Recebe outras classes e outros textos, como `No static resource nada`. Parâmetro inválido passa de 404 para 500. | Não medido. | No tratador, ler o erro com `ErrosComoAntes.status`, `mensagem` e `classe`. | Medição própria | Testado |
| F22 | Erro que já leva a resposta pronta | `throw new WebApplicationException(Response...entity(...).build())`, com um tratador geral no serviço. | Com corpo e sem causa, sai a resposta pronta, e o tratador não roda. As filhas, como `BadRequestException`, passam pelo tratador. | O tratador geral pega tudo: de 422 com o corpo do serviço para 500. | Não medido. | `throw new RespostaPronta(resposta)`. Para as filhas, acrescentar `.daClasse("BadRequestException")`. | [CXF 3.1.11, `ExceptionUtils`][cxfsrc] | Testado |
| F23 | Dois tratadores que servem para o mesmo erro | Mais de um `ExceptionMapper`, um geral e um específico. | Vale o do tipo mais próximo: 422. | Em classes separadas, vale a primeira classe, mesmo que seja a geral: 500. | Não medido. | `@ContratoLegado` já trata. Sem a camada: `@Order` nas classes, com a geral por último (não testado). | [JAX-RS, 4.4][jaxrs] | Testado |
| F24 | Erro dentro de outro erro | `throw new IllegalStateException(erroDeNegocio)`, com tratador só para o erro de negócio. | O tratador não roda: 500. | O Spring olha a causa, e o tratador roda: 422. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F25 | Erro de validação com tratador geral | `@Valid`, `@NotNull` ou `@Min`, com `ExceptionMapper<Exception>` no serviço. | 400 sem corpo na entrada e 500 sem corpo no retorno: o tratador geral não roda. | O tratador geral roda, e a resposta ganha corpo. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F26 | `ETag` e `Last-Modified` | Resposta com `.tag()` ou `.lastModified()`. | Sempre 200 com o corpo, mesmo com `If-None-Match` igual. | 304 sem corpo. | Não medido. | `@ContratoLegado` já trata. Quem usava `evaluatePreconditions` está na F39. | Medição própria | Testado |
| F27 | Resposta que grava cookie | `Response.cookie(...)`. | O servidor acrescenta `Cache-Control: no-cache="set-cookie, set-cookie2"` e `Expires` de 1994. O cookie leva `Version=1`. | Só o cookie. Sem os dois, um intermediário pode guardar a resposta. | Não medido. | `@ContratoLegado` já trata. O texto do `Set-Cookie` é escrito à mão, igual ao gravado. | [Código do Liberty, transporte HTTP][olhttpsrc] | Testado |
| F28 | Método sem `@Produces` | Nem a classe nem o método declaram o tipo. | Texto e bytes: `application/octet-stream`. Número: `text/plain`. Classe com `@XmlRootElement`: XML. `Map`: 500. | Texto: `text/plain;charset=UTF-8`. Número, classe e `Map`: JSON. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F29 | Cabeçalho de resposta com dois valores | `.header("X-Dois", "1").header("X-Dois", "2")`. | Uma linha: `X-Dois: 1,2`. | Duas linhas. | Não medido. | `@ContratoLegado` já trata. | Medição própria | Testado |
| F30 | Erro com objeto em rota de texto | Tratador que devolve um objeto sem dizer o tipo, em rota com `@Produces(TEXT_PLAIN)`. | 500 com o texto `No message body writer has been found...`. | 422 com o objeto em JSON. | Não medido. | `@ContratoLegado` já trata. Se o tratador diz o tipo, sai 422 nos dois lados. | Medição própria | Testado |
| F31 | Conexão depois de um erro | Consumidor que reaproveita conexões. | Fecha a conexão em todo status 400 ou maior (`Connection: Close`). | Mantém aberta em 404 e 405, e fecha em 500. | Não medido. | Sem ajuste. Manter aberta é o padrão do HTTP 1.1. | Medição própria | Testado |
| F32 | Cabeçalho posto por filtro de resposta | `ContainerResponseFilter` que acrescenta cabeçalho, como um número de correlação. | Sai em toda resposta, também nas de erro. | Como filtro comum, que mexe na resposta depois do método, o cabeçalho some nos erros e quando o método devolve `ResponseEntity` com corpo. | Não medido. | Estender `FiltroDeResposta`, da camada. Ele não roda quando ninguém tratou o erro, como antes. | [JAX-RS, 6.2][jaxrs] | Testado |
| F33 | Senha conferida pelo servidor | `security-constraint` no `web.xml`, `application-bnd` no `server.xml`, `@RolesAllowed`. | O servidor barra antes da rota: 401 com `WWW-Authenticate: Basic`. | Sem as regras, a API fica aberta. Com o Spring Security como ele vem, 23 de 115 respostas trocam de status, e as 115 ganham cabeçalhos. | O mesmo. | As peças da skill `kraken-seguranca`: o status ficou igual em 114 de 115. | Medição própria | Testado |
| F34 | Papel e verbo trocado | Regra do `web.xml` que cita verbo, como `DELETE`. | A regra olha só o verbo da linha do pedido. Um `POST` com `X-HTTP-Method-Override: DELETE` passa e exclui. | O cabeçalho não existe no Spring, e o `POST` cai em outra rota ou em 405. | O verbo trocado continua valendo. | Uma pessoa escolhe: `verboTrocadoPassa()` mantém e `verboTrocadoConfere()` fecha. A peça não sobe sem a escolha. | Medição própria | Testado |
| F35 | Cookie de sessão do servidor | Serviço com senha conferida pelo servidor, e consumidor que guarda cookies. | Quem entra com senha recebe o cookie `LtpaToken2`, e depois entra só com ele. | O cookie não existe: quem deixa de mandar a senha recebe 401. | O mesmo. | Sem ajuste. Contar os pedidos com o cookie e sem `Authorization` antes da troca. | Medição própria | Testado |
| F36 | Servidor que aparece no `Location` | `Response.created`, `UriInfo` e `Link` em qualquer rota. | O nome e a porta do **primeiro** pedido depois que o serviço subiu, para todo consumidor, até reiniciar. | O nome que cada consumidor chamou. | Não medido. | Sem ajuste. Na máquina de teste os dois são iguais: ver em produção qual nome aparece hoje e quem o usa. | Medição própria | Testado |
| F37 | Endereço e cabeçalho montados pelas classes do JAX-RS | `UriInfo`, `UriBuilder`, `Link`, `CacheControl`, `NewCookie`, `.language()`. | Texto próprio: `private,no-transform,max-age=60`, `a=1;Version=1`, um `Link` por linha e o parâmetro trocado no mesmo lugar. | As classes do Spring escrevem outra ordem, e um endereço que já tinha `%20` sai com `%2520`. | Não medido. | `EnderecoDoPedido`, da camada, igual ao antigo em 1.500 pedidos sorteados. Nos outros cabeçalhos, o texto copiado da gravação. | Medição própria | Testado |
| F38 | Cabeçalhos da resposta com mais de 8 KB | `Link` com a consulta inteira, cookies grandes ou um token no cabeçalho da resposta. | 200 com 64 KB de cabeçalhos. | 500 sem corpo. O método roda até o fim, e a falha acontece na hora de responder: o log mostra `HeadersTooLargeException`. | Não medido. | `server.tomcat.max-http-response-header-size=64KB`. | [Tomcat 11][tomcat] | Testado |
| F39 | Condição do pedido conferida pelo código | `Request.evaluatePreconditions`, com etiqueta, com data ou com as duas. | Confere o `If-Match` primeiro e responde 412. Cada linha do cabeçalho vale como uma etiqueta só, mesmo com vírgula, e etiqueta sem aspas também vale. | O `checkNotModified` não olha o `If-Match`, separa a lista e ignora etiqueta sem aspas. O `getIfNoneMatch` dá erro 500 sem as aspas. | Não medido. | `CondicaoDoPedido.conferir`, da camada. | Medição própria | Testado |

### G. Mudanças do próprio Java, em qualquer framework

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| G1 | Moeda em português | `NumberFormat.getCurrencyInstance`. | `R$ 1.234,50` com espaço comum. | O espaço vira um caractere diferente (U+00A0). Ler `R$ 1.234,50` com espaço comum dá erro. | O mesmo. | `DecimalFormat` com símbolos definidos no código. A opção `-Djava.locale.providers=COMPAT` é ignorada no Java 25. | [JEP 252][j252]; [Oracle, remoções][orac] | Testado |
| G2 | Datas em formato pronto ou com nome de mês | `DateFormat.SHORT`, `MEDIUM`, `FormatStyle`, e padrões com `MMM`, `MMMM` ou `EEE`. | `24/12/26`, `24/12/2026`, `24/dez/2026 Qui`, `24 de Dezembro`. | `24/12/2026`, `24 de dez. de 2026`, `24/dez./2026 qui.`, `24 de dezembro`. | O mesmo. | Padrão explícito, como `dd/MM/yyyy`, que não mudou. Para nomes de mês, uma tabela no código. | [JEP 252][j252] | Testado |
| G3 | Texto convertido sem dizer o charset | `getBytes()`, `new String(bytes)`, `FileReader`, `InputStreamReader` sem charset. | Depende do servidor. Sem `LANG`, é US-ASCII. | Sempre UTF-8. | O mesmo. | Informar o charset no código. Paliativo: `-Dfile.encoding=COMPAT`. | [JEP 400][j400] | Testado |
| G4 | `double` e `float` viram texto | `double` ou `float` em DTO ou concatenado em texto. | `1.9999999999999998E23`, `1.10000005E10`. | `2.0E23`, `1.1E10`. Em 2 milhões de valores com centavos, nenhum mudou. | O mesmo. | Nada a fazer para dinheiro em faixa normal. O certo é usar `BigDecimal`. | [Java 19][dbl] | Testado |
| G5 | `Math.pow` em conta de parcela | `Math.pow`, `Math.exp` ou `Math.log` em cálculo. | Referência. | O último dígito do `double` muda em 1,30% das parcelas contra o Java 8 da IBM e em 0,007% contra o OpenJDK 8. Depois de arredondar para 2 casas, nenhuma de 1 milhão mudou. | O mesmo. | `StrictMath.pow` dá o mesmo resultado do Java 8 da IBM. Sempre arredondar antes de responder. | Medição própria | Testado |
| G6 | `BigDecimal` dividido com `MathContext.DECIMAL64` no Java da IBM | `divide(x, MathContext.DECIMAL64)` ou precisão 15 ou 16 sem `setScale` depois. | `100.00 / 2.00` escreve `50.00000000000000`. | Escreve `50`. `5000000.00 / 0.0200` escreve `2.500000E+8`. O valor é o mesmo, o texto do JSON muda. | O mesmo. | `setScale` no resultado antes de responder. No OpenJDK 8 a diferença não existe. | Medição própria no Java 8 da IBM (8.0.8.76) | Testado |
| G7 | Horário de verão que não existe mais | Servidor com fuso `America/Sao_Paulo` e Java 8 anterior a julho de 2019. | Java 8 de 2017: em dezembro, São Paulo fica uma hora adiantado (15:00 UTC vira 13:00). | Hora certa: 12:00. | O mesmo. | É uma correção, e muda o que o consumidor vê de novembro a fevereiro. Conferir `java -version` e o fuso do servidor e combinar antes. | [IANA, versão 2019b][tz] | Testado |
| G8 | Partes que saíram do Java | `javax.xml.bind`, `javax.annotation`, `javax.xml.ws`, `javax.activation`, `sun.misc.BASE64Encoder`, CORBA e o motor de JavaScript (Nashorn). | Vêm com o Java. | Código próprio não compila. Lib já compilada dá erro só quando é usada. | O mesmo. | Incluir as dependências `jakarta` correspondentes. | [Oracle, remoções][orac] | Testado |
| G9 | Lib antiga que lê classes internas do Java | Jackson 2.9 ou anterior, libs que usam reflexão no `java.*`. | Funciona. | Erro. O mesmo WAR com Jackson 2.9 no Java 25 passou de 200 para 500 ao receber um `LocalDate`. | O mesmo. | Atualizar a lib. Último recurso: `--add-opens`. | [JEP 403][j403] | Testado |
| G10 | TLS com `TLS_RSA_*` | HTTPS que termina no próprio Java, ou chamada a servidor antigo. | Aceita: 6 das 33 combinações ligadas no Java 8 atual são desse tipo. | Recusa desde o Java 24: nenhuma das 31. | O mesmo. | Combinar outra suíte com o outro lado. Reativar só como exceção. | [Java 24][j24] | Testado |
| G11 | Opções da JVM | `jvm.options`, `Dockerfile` e script de início. | `-Xgcpolicy`, `-Xshareclasses`, `-Xscmx`, `-Xquickstart`, `-XX:MaxPermSize`, `-XX:+UseConcMarkSweepGC`. | O Java 25 (HotSpot) não sobe com nenhuma delas. | O mesmo. | Retirar e definir a memória de novo. | Medição própria; [JEP 486][j486] | Testado |
| G12 | Nome do fuso em `Date.toString()` | Data concatenada em texto ou em log lido por outro sistema. | `Thu Dec 24 14:11:46 BRT 2026`. | `Thu Dec 24 14:11:46 GMT-03:00 2026`. | O mesmo. | `SimpleDateFormat` com padrão explícito. Com `z` e idioma português, continua `BRT`. | [JEP 252][j252] | Testado |
| G13 | TLS 1.0 e 1.1 | HTTPS que termina no próprio Java, ou chamada a servidor antigo, em Java 8 anterior a abril de 2021 (8u291). | O Java 8 de 2017 aceita TLS 1.0, 1.1 e 1.2. | Só TLS 1.2 e 1.3. | O mesmo. | Conferir a versão do Java 8 em uso e o log do balanceador. Quem ainda usa TLS 1.0 ou 1.1 precisa mudar antes da troca. | [Java 8u291][j8291] | Testado |

### H. Injeção, EJB e banco, quando o serviço usa

| Id | O que muda | Onde procurar | Antes | Spring MVC sem ajuste | CXF sem ajuste | Como preservar | Fonte | Situação |
|---|---|---|---|---|---|---|---|---|
| H1 | Classe injetada sem escopo declarado | Classe que entra por `@Inject` sem `@ApplicationScoped` nem `@RequestScoped`, ou com `@Dependent`. | O CDI cria um objeto para cada lugar que recebe. Em 200 chamadas, nenhuma recebeu dado de outra. | Com `@Component`, um objeto só: 199 de 200 chamadas responderam com o dado de outra. | O mesmo. | Tirar o dado da chamada do campo. Até tirar: `@Scope("prototype")`, com o endpoint criado a cada chamada (A1): 0 de 200. | [CDI, 2.4.4][cdi]; [Spring e JSR-330][jsr330] | Testado |
| H2 | EJB `@Stateless` com dado em campo | `@Stateless` que altera um campo dentro do método. | O servidor nunca põe duas chamadas no mesmo objeto ao mesmo tempo: 0 de 200 trocadas. | Com `@Service`, 199 de 200 trocadas. | O mesmo. | Tirar o dado do campo, ou `@Scope(value = "prototype", proxyMode = TARGET_CLASS)`: 0 de 200. | [EJB, 4.10.13][ejb] | Testado |
| H3 | EJB `@Singleton` atende um por vez | `javax.ejb.Singleton` com contador, cache ou número sequencial. | 20 somas ao mesmo tempo resultam em 20. | Com `@Service`, todas entram juntas e o resultado foi 1: 19 somas se perderam. | O mesmo. | Trava no código (`ReentrantLock`) nos métodos que mudam estado: voltou a 20, no mesmo tempo do antigo. | [EJB, 4.8.5][ejb] | Testado |
| H4 | Transação que o EJB abria sozinho | `@Stateless` ou `@Singleton` que grava no banco, sem nada escrito sobre transação. | Todo método público roda em transação. Um erro de execução desfaz o que foi gravado. | Sem transação: a linha gravada antes do erro fica no banco. | O mesmo. | `@Transactional` na classe: a linha foi desfeita. `jakarta.transaction.Transactional` também funcionou. | [EJB, 8.3.7][ejb]; [Spring, `@Transactional`][tx] | Testado |
| H5 | Método herdado fora da transação | Classe com `@Transactional` que herda de uma classe base um método que grava. | O método herdado também roda em transação. | O `@Transactional` da filha não cobre o método da classe base: a linha fica no banco. | O mesmo. | Anotar também a classe base, ou redeclarar o método na filha. | [Spring, `@Transactional`][tx] | Testado |
| H6 | `getConnection()` direto no `DataSource` | `dataSource.getConnection()` dentro de código que deveria estar em transação. | A conexão entra na transação do servidor. | Abre outra conexão, fora da transação do Spring: a linha fica no banco mesmo com `@Transactional`. | O mesmo. | `JdbcTemplate`, ou `TransactionAwareDataSourceProxy` em volta do `DataSource`. Com os dois a linha foi desfeita. | [Spring, conexões][conn] | Testado |
| H7 | Exceção que sai de um EJB | `catch` ou `ExceptionMapper` de `EJBException`, ou de uma `RuntimeException` lançada dentro de um EJB, sem `@ApplicationException`. | O servidor embrulha em `EJBException`: o `catch` e o tratador não rodam, e a resposta é 500. | A exceção chega inteira: o `catch` e o tratador passam a rodar, e a resposta vira 200 ou 422. | O mesmo. | `@EjbAntigo` e `EjbException`, da skill `kraken-integracoes`: a exceção chega embrulhada como antes. Conferido no segundo serviço de exemplo, com as regras que respondem 409 e 500. | [EJB, 9][ejb] | Testado |
| H8 | Exceção verificada não desfaz a gravação | Método transacional que lança uma `Exception` que não é `RuntimeException`. | A linha fica no banco. | Igual, enquanto ninguém ligar `rollbackFor` ou `ALL_EXCEPTIONS`. | Igual. | Nada a fazer. A documentação do Spring sugere `ALL_EXCEPTIONS`, menos para quem depende da regra do EJB, que é o caso aqui. | [Spring, `@Transactional`][tx] | Testado |
| H9 | Isolamento da transação | `dataSource` do `server.xml` sem `isolationLevel`, com DB2, Derby, Informix, SQL Server ou Sybase. | `REPEATABLE_READ`. Nos outros bancos, Oracle entre eles, `READ_COMMITTED`. | O padrão do driver. Com Derby, foi `READ_COMMITTED`. | O mesmo. | `spring.datasource.hikari.transaction-isolation`. Funcionou. | [Liberty, `dataSource`][olds]; [HikariCP][hikari] | Testado |
| H10 | Quantidade de conexões com o banco | `connectionManager` do `server.xml`, ou a falta dele. | 50 conexões. Com threads de sobra no servidor, 40 chamadas segurando a conexão por 0,3 s terminaram em 0,35 s. | 10 conexões. As mesmas 40 chamadas levaram 1,2 s. | O mesmo. | `spring.datasource.hikari.maximum-pool-size=50`: 0,34 s. A espera máxima é de 30 s nos dois. | [Liberty, `connectionManager`][olcm]; [HikariCP][hikari] | Testado |
| H11 | Valor ou `DataSource` buscado por JNDI | `@Resource(lookup = ...)`, `new InitialContext()`, `jndiEntry` no `server.xml`. | Funciona. | Com `@Resource`, o serviço não sobe. Com `InitialContext`, o erro só aparece na chamada: `NoInitialContextException`. | O mesmo. | Passar o valor para `application.properties` ou variável de ambiente e ler com `@Value` ou `@ConfigurationProperties`. | Medição própria | Testado |
| H12 | Objeto criado antes da hora | `@ApplicationScoped` com `@PostConstruct` que chama banco, arquivo ou outro serviço. | Criado no primeiro uso. | Criado quando o serviço sobe. Se o outro lado estiver fora do ar, o serviço não sobe. | O mesmo. | `@Lazy` na classe e em quem a recebe. | [Spring, `@Lazy`][lazy] | Testado |
| H13 | Motor do JPA | `EntityManager` com `jpa-2.1` ou `jpa-2.2` no `server.xml` e sem `<provider>` no `persistence.xml`. | EclipseLink: corta os espaços do fim de coluna `CHAR`, começa `@Version` em 1 e trata `setMaxResults(0)` como sem limite. | Hibernate: `CHAR(80)` volta com 80 letras, `@Version` começa em 0, `setMaxResults(0)` não traz nada e `2.5` vira `2.500`. Tudo com status 200. | O mesmo. | Manter o EclipseLink, com a peça da skill `kraken-integracoes`: as 222 respostas ficaram iguais nesses pontos. | Medição própria | Testado |
| H14 | Interceptador de CDI ou EJB | `@Interceptor` com `@AroundInvoke`, ou `@Interceptors` na classe ou no método. | Roda em volta do método: pode trocar a resposta, a exceção ou barrar a chamada. Medido com CDI. | Não roda, e nada avisa: com as anotações em `jakarta`, o código compila e o serviço sobe. | O mesmo. | `@Aspect` com `@Around`, da skill kraken-integracoes. | Medição própria | Testado |

## O que continua diferente com a camada

| Linha | O que sobra | Quem é afetado |
|---|---|---|
| E13, E14, E16 | Página na raiz, `?_wadl` e os endereços do próprio Liberty deixam de existir | Balanceador, monitoração e quem gera cliente a partir da descrição da API. **Conferir no log de acesso antes da troca** |
| E11 | Pedido HTTP fora da norma passa a dar 400 | Robôs e clientes feitos à mão |
| E7 | `%` solto na URL passa de 500 para 400 | Ninguém que hoje recebe resposta boa |
| C13 | Número vazio no corpo passa de 500 para 400, só com o JSON do Liberty | Ninguém que hoje recebe resposta boa |
| F7 | O 500 sem tratamento perde a página HTML | Quem lê a página de erro. O status é o mesmo |
| C14 | Upload sem `boundary` passa de 200 para 500 | Cliente feito à mão, fora da norma |
| F35 | O cookie `LtpaToken2` não existe mais | Quem guarda o cookie e deixa de mandar a senha. **Contar no log de acesso antes da troca** |
| F36 | O `Location` traz o nome que o consumidor chamou, e não o do primeiro pedido | Quem depende do nome que aparece hoje. **Conferir uma resposta de produção** |
| F37 | Sem `Content-Language-Cxf` ao lado do `Content-Language` | Quase ninguém: o cabeçalho não existe em norma nenhuma |
| F12, F13, F31 | Somem `X-Powered-By` e o texto `OK` ao lado do 200. A conexão continua aberta depois de 404 e 405 | Quase ninguém. Conferir em cliente feito à mão |

Dentro de linhas que já têm ajuste, sobram detalhes: espaço nas pontas de um cabeçalho numérico passa a ser aceito (D8), o espaço no fim do valor de um cabeçalho some, porque o Tomcat corta (D13), o `Allow` de sub-recurso lista a aplicação toda (F10), `Locale` e `TimeZone` como objeto no JSON do Liberty (B7), e o texto interno das libs de JSON e XML quando o tratador copia `getMessage()` (C12, F21).

## Qual decisão do Kraken trata cada linha

Está em `ajustes.md`, linha por linha, com quem resolve e os casos que provam. O inventário copia essa decisão ao lado de cada sinal.

## Tomcat ou Jetty

O Spring Boot traz o Tomcat e aceita o Jetty no lugar. Rodei as mesmas chamadas nos dois.

| Ponto | Tomcat com ajustes | Jetty com ajustes | Liberty 17 |
|---|---|---|---|
| Nome do servidor com sublinhado (E10) | 200, com `compatibilidade.tomcat-tolerante` | 200 | 200 |
| Acento sem codificar na URL (E5) | 200, com o texto trocado, com `compatibilidade.tomcat-tolerante` | 200, com o texto certo | 200, com o texto trocado |
| Texto ao lado do status (F13) | `200` | `200 OK` | `200 OK` |
| Conexão parada (F15) | 60 s, ajustável | 30 s | 30 s |
| `Content-Length` repetido (E11) | 400 | aceita | aceita |
| `Host` vazio | aceita | 400 | aceita |
| `TRACE` no Spring MVC | 405 | 200, devolve o pedido inteiro | 405 |
| `charset` na resposta | como foi pedido | em minúsculas | como foi pedido |

Fique no Tomcat, que é o padrão do Spring Boot. Com a camada, ele cobre os dois casos em que o Jetty era melhor (E5 e E10). Aceitar endereço fora do padrão aumenta a superfície de ataque: ligue `compatibilidade.tomcat-tolerante` só se o log de acesso mostrar que alguém usa.

## Ajustes que enganam

Cada item parece resolver e não resolve. Todos apareceram nos testes.

1. `configureForJackson2()` devolve quase todo o JSON antigo, mas não os nomes `vParcela` e `cPF` (A3), nem o `LocalDate` como objeto (B2).
2. Omitir nulo no `ObjectMapper` inteiro também apaga o nulo dentro de `Map`, que o Liberty mostra (B5).
3. No CXF, `setServiceBean` faz um objeto só atender todo mundo (A1). Trocar por `setResourceClasses` resolve, mas o interceptor de validação para de validar (A2).
4. `required = false` em parâmetro `int` ou `boolean` troca o 400 por 500 (D1).
5. Conversor de enum feito com `Enum.valueOf` ignora o `fromString` do enum (D6).
6. `UrlHandlerFilter` com `"/api/**"` não pega a barra final quando existe endereço base. Com `"/**"`, pega (E1).
7. `server.forward-headers-strategy` ainda é aceita, mas está marcada para sair desde o Boot 4.2.0 (F4).
8. Desligar `REQUIRE_HANDLERS_FOR_JAVA8_TIMES`, no Jackson 2, para voltar a escrever `LocalDate` como objeto quebrou a leitura e acrescentou o campo `isoBased` (B2).
9. `-Djava.locale.providers=COMPAT` é ignorada no Java 25, com um aviso no log (G1, G2).
10. Converter um jar antigo de `javax` para `jakarta` com o Eclipse Transformer funciona, mas a regra `@NotEmpty` do Hibernate some sem erro (A7).
11. O OpenRewrite (ferramenta que reescreve código) não converte `@Path`, `@GET` nem `@QueryParam` para Spring MVC. Essa parte é escrita à mão.
12. Teste de unidade não acha A1, A2, A8, A14, F4 nem as linhas do grupo E. É preciso subir o servidor e comparar a resposta inteira.
13. No CXF, o `SpringResourceFactory` recusa a classe que recebe dependência pelo construtor, e o serviço não sobe. É preciso uma fábrica própria (A1).
14. A dependência `jackson-module-jakarta-xmlbind-annotations` muda os nomes do JSON só por estar presente, porque o Spring Boot liga sozinho os módulos que encontra. Se ela vier junto de outra lib, desligue com `spring.jackson.find-and-add-modules=false` (A10).
15. `@Transactional` na classe filha não cobre método herdado, nem `getConnection()` direto no `DataSource` (H5, H6). O teste passa e a gravação pela metade só aparece quando dá erro.
16. Um filtro comum que põe cabeçalho depois do método funciona no teste simples e falha quando o método devolve `ResponseEntity` (F32).
17. `StreamingResponseBody` funciona em arquivo pequeno e corta o grande aos 30 s, com status 200 (A14).
18. Subir só o Liberty e o Java antes (Open Liberty 26.0.0.11 com Java 25, mesmo WAR) também muda respostas: 15 das 70 chamadas. Não serve como passo neutro.

## O que saiu igual em todas as versões

`HEAD`. `+`, `%20`, `%25`, `%3B`, ponto e acento codificado no caminho. `;v=2` no caminho. Formulário pequeno. Erro 422 com corpo próprio. JSON montado como texto. Lista vazia. `byte[]`. `@RequestScoped`, que vira `@RequestScope` e funciona também dentro do CXF. Interceptador: quando um método chama outro da mesma classe, a segunda chamada não passa por ele em nenhum dos lados. Número repetido na URL (vale o primeiro). Texto com vírgula em parâmetro ou cabeçalho simples. Cookie simples e com `==` no fim. Resposta assíncrona (`@Suspended`), que vira `DeferredResult`. Tipo próprio com `valueOf` ou construtor de texto. Número enviado como texto, booleano enviado como texto ou número, `1.9` em campo inteiro (vira 1), chave repetida no JSON (vale a última), marca invisível de UTF-8 (BOM) no início. Data recebida como texto, só com o dia, com fuso ou vazia. Enum recebido por posição. JSON de 3 MB. HTTP 1.0. Desligamento: a chamada em andamento termina com 200, e chamada nova é recusada. Sem compressão nas três.

"Igual" aqui olha só o ponto testado. Os nomes, datas e nulos do corpo seguem as linhas A3, B1 a B5.

## O que não foi medido

- Código, libs corporativas, filtros, conectores e configuração real do serviço.
- Carga, tempo de resposta e memória.
- MongoDB, Oracle, Kafka, cache e chamadas a outros serviços.
- Transação que envolve dois bancos ou banco e fila (XA), tarefa agendada do EJB (`@Schedule`) e `@Asynchronous`.
- Compressão ligada e HTTPS no próprio servidor.
- Balanceador, proxy e fuso do ambiente real.

[jaxrs]: https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0
[cabjax]: https://jakarta.ee/specifications/restful-ws/4.0/apidocs/jakarta.ws.rs/jakarta/ws/rs/core/HttpHeaders.html
[escopo]: https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html
[cxfcfg]: https://cxf.apache.org/docs/jaxrs-services-configuration.html
[cxfval]: https://cxf.apache.org/docs/validationfeature.html
[cxfsb]: https://cxf.apache.org/docs/springboot.html
[jdb]: https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION
[jstep]: https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2
[conv]: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html
[reqparam]: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/requestparam.html
[sf70]: https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes
[sf71]: https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes
[filtro]: https://docs.spring.io/spring-framework/reference/web/webmvc/filters.html
[tomcat]: https://tomcat.apache.org/tomcat-11.0-doc/config/http.html
[props]: https://docs.spring.io/spring-boot/appendix/application-properties/index.html
[proxy]: https://docs.spring.io/spring-boot/how-to/webserver.html
[web]: https://docs.spring.io/spring-boot/reference/web/servlet.html
[olhttp]: https://openliberty.io/docs/latest/reference/config/httpEndpoint.html
[fw]: https://docs.spring.io/spring-security/reference/servlet/exploits/firewall.html
[sechead]: https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html
[rfc]: https://www.rfc-editor.org/rfc/rfc9112.html
[j252]: https://openjdk.org/jeps/252
[j400]: https://openjdk.org/jeps/400
[j403]: https://openjdk.org/jeps/403
[j486]: https://openjdk.org/jeps/486
[j24]: https://www.oracle.com/java/technologies/javase/24-relnote-issues.html
[j8291]: https://www.oracle.com/java/technologies/javase/8u291-relnotes.html
[orac]: https://docs.oracle.com/en/java/javase/25/migrate/removed-tools-and-components.html
[dbl]: https://inside.java/2022/09/23/quality-heads-up/
[tz]: https://data.iana.org/time-zones/tzdb/NEWS
[cdi]: https://jakarta.ee/specifications/cdi/4.1/jakarta-cdi-spec-4.1.html
[jsr330]: https://docs.spring.io/spring-framework/reference/core/beans/standard-annotations.html
[ejb]: https://jakarta.ee/specifications/enterprise-beans/4.0/jakarta-enterprise-beans-spec-core-4.0.html
[tx]: https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html
[conn]: https://docs.spring.io/spring-framework/reference/data-access/jdbc/connections.html
[lazy]: https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-lazy-init.html
[olds]: https://openliberty.io/docs/latest/reference/config/dataSource.html
[olcm]: https://openliberty.io/docs/latest/reference/config/connectionManager.html
[hikari]: https://github.com/brettwooldridge/HikariCP
[olsaude]: https://openliberty.io/docs/latest/health-check-microservices.html
[olmet]: https://openliberty.io/docs/latest/introduction-monitoring-metrics.html
[olapi]: https://openliberty.io/docs/latest/documentation-openapi.html
[cxfsrc]: https://github.com/apache/cxf/tree/cxf-3.1.11/rt/frontend/jaxrs
[olsrc]: https://github.com/OpenLiberty/open-liberty/tree/gm-18.0.0.2/dev/com.ibm.ws.jaxrs.2.0.common
[olhttpsrc]: https://github.com/OpenLiberty/open-liberty/tree/gm-18.0.0.2/dev/com.ibm.ws.transport.http
