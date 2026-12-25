# A. Erros silenciosos: status 200 com o resultado errado

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## A1 Dado guardado em campo da classe do endpoint

- **Procure:** Classe com `@Path` que tem campo alterado dentro de um método, por exemplo `private String cliente;` ou um `SimpleDateFormat`.
- **Serviço antigo:** O JAX-RS cria um objeto novo a cada chamada. Em 400 chamadas, 20 ao mesmo tempo, nenhuma recebeu dado de outra.
- **Spring MVC, sem ajuste:** Um objeto só atende todo mundo. 399 de 400 chamadas responderam com o dado de outra chamada.
- **Apache CXF, sem ajuste:** Depende do registro. Com `setServiceBean`, 399 de 400. Com `setResourceClasses`, nenhuma.
- **Ajuste medido:** Trocar o campo por variável local ou parâmetro. Até trocar: `@Scope("prototype")` no controller, ou `setResourceClasses` no CXF (ver A2). Se a classe recebe dependência no construtor, o `SpringResourceFactory` do CXF não sobe, e é preciso escrever uma fábrica própria: 0 de 400.
- **Quem resolve no MVC (D05):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [JAX-RS, 3.1.1](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0); [Spring, escopos](https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html); [CXF, ciclo de vida](https://cxf.apache.org/docs/jaxrs-services-configuration.html)

## A2 Validação pulada no CXF com um objeto por chamada

- **Procure:** Só quando a migração usa CXF com `setResourceClasses`.
- **Serviço antigo:** Corpo inválido responde 400.
- **Spring MVC, sem ajuste:** Igual: 400.
- **Apache CXF, sem ajuste:** Com o `JAXRSBeanValidationInInterceptor`, corpo inválido responde 200. O único sinal é um aviso no log.
- **Ajuste medido:** Usar `setInvoker(new JAXRSBeanValidationInvoker())` no lugar do interceptor.
- **Quem resolve no MVC (D04):** nada a fazer
- **Quem resolve no CXF:** o validador da skill kraken-rotas-cxf funciona com um objeto por chamada
- **Situação:** Testado. Fonte: [CXF, validação](https://cxf.apache.org/docs/validationfeature.html)

## A3 Campo com uma letra minúscula antes de maiúscula

- **Procure:** DTO com campos como `vParcela`, `cPF`, `nConta`, `dVencto` e getter gerado pela IDE (`getvParcela`).
- **Serviço antigo:** Os campos saem e entram normalmente no JSON.
- **Spring MVC, sem ajuste:** Na resposta, os campos somem com status 200 (4 de 6 sumiram). No pedido, o valor enviado é ignorado com status 200 e vale o padrão da classe.
- **Apache CXF, sem ajuste:** Igual, porque o CXF usa Jackson 2.
- **Ajuste medido:** `JsonComoAntes`, na camada, devolve os nomes antigos em todos os DTOs. Sem a camada: `@JsonProperty("vParcela")` em cada campo. Ligar só `configureForJackson2()` não resolve.
- **Quem resolve no MVC (D03):** a camada usa a regra de nomes antiga
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Jackson 3, item 2882](https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION)

## A4 Getter que começa com sigla ou letra maiúscula dupla

- **Procure:** `getIOF`, `getCPF`, `getURLBase`; com Lombok, `getVParcela`.
- **Serviço antigo:** Nomes em minúsculas: `iof`, `cpf`, `urlbase`, `vparcela`.
- **Spring MVC, sem ajuste:** `IOF`, `CPF`, `URLBase`. Com Lombok, `vParcela`, ou `VParcela` com `configureForJackson2()`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** O mesmo de A3.
- **Quem resolve no MVC (D03):** a camada usa a regra de nomes antiga
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Jackson 3, item 2882](https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION)

## A5 Vírgula dentro de um parâmetro de lista

- **Procure:** `@QueryParam` do tipo `List` ou `Set`.
- **Serviço antigo:** `status=A,B` vira um item: `["A,B"]`.
- **Spring MVC, sem ajuste:** Vira dois itens: `["A","B"]`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: trocar o conversor de texto para coleção por um que não separa na vírgula.
- **Quem resolve no MVC (D02):** a camada não separa a lista na vírgula
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## A6 Booleano escrito de outro jeito

- **Procure:** `@QueryParam` do tipo `boolean`.
- **Serviço antigo:** Só `true` vale. `1` e `yes` viram falso, e `talvez` também.
- **Spring MVC, sem ajuste:** `1` e `yes` viram verdadeiro. `talvez` responde 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: conversor com `Boolean.parseBoolean`.
- **Quem resolve no MVC (D02):** a camada só trata `true` como verdadeiro
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## A7 Regras `@NotEmpty`, `@NotBlank` e `@Email` do Hibernate

- **Procure:** Import de `org.hibernate.validator.constraints.NotEmpty`, `NotBlank` ou `Email`, no código e dentro das libs já compiladas.
- **Serviço antigo:** A regra vale.
- **Spring MVC, sem ajuste:** Essas classes saíram do Hibernate Validator 9. No código próprio dá erro de compilação. Em lib já compilada, a regra some sem aviso.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Trocar por `jakarta.validation.constraints`. Procurar o nome antigo também dentro dos jars.
- **Quem resolve no MVC (D04):** trocar pelas anotações de `jakarta.validation.constraints` e manter o texto antigo da mensagem
- **Situação:** Testado. Fonte: Jars 5.1.1, 6.2.6 e 9.1.6, abertos e comparados

## A8 Validação que hoje está desligada

- **Procure:** `server.xml` sem `beanValidation-1.1`, `webProfile-7.0` ou `javaee-7.0`, em serviço que usa `@Valid`.
- **Serviço antigo:** Sem a feature, `@Valid` não faz nada: corpo inválido responde 200.
- **Spring MVC, sem ajuste:** As regras passam a valer, e quem era aceito recebe 400.
- **Apache CXF, sem ajuste:** O mesmo, se a validação for ligada.
- **Ajuste medido:** Conferir a feature antes de migrar. Se estava desligada, migrar desligada e tratar a ativação como mudança combinada.
- **Quem resolve no MVC (D04):** apagar as anotações de validação que o motor antigo ignorava: a camada valida o que encontra
- **Quem resolve no CXF:** não registrar o validador no CXF
- **Situação:** Testado. Fonte: Medição própria

## A9 Parâmetro ou cabeçalho de texto repetido

- **Procure:** `@QueryParam` ou `@HeaderParam` do tipo `String`.
- **Serviço antigo:** `filtro=a&filtro=b` vale o primeiro: `a`.
- **Spring MVC, sem ajuste:** Junta os dois: `a,b`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: conversor de `String[]` para `String` que pega o primeiro.
- **Quem resolve no MVC (D02):** a camada usa o mesmo valor que o motor antigo quando o parâmetro se repete
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## A10 DTO com anotações de XML (JAXB)

- **Procure:** `@XmlElement(name = ...)` ou `@XmlTransient` em classe que sai como JSON, em WAR sem Jackson próprio.
- **Serviço antigo:** O JSON do Liberty usa o nome do `@XmlElement` e esconde o `@XmlTransient`. Com o `JacksonJsonProvider` no WAR, ignora os dois.
- **Spring MVC, sem ajuste:** Ignora os dois: o nome muda e o campo escondido aparece na resposta.
- **Apache CXF, sem ajuste:** Ignora os dois.
- **Ajuste medido:** MVC: `compatibilidade.json=liberty`, com a dependência `jackson-module-jakarta-xmlbind-annotations`. CXF: `JacksonXmlBindJsonProvider`. Só quando o WAR antigo não leva Jackson próprio.
- **Quem resolve no MVC (D03):** `compatibilidade.json=liberty` se o JSON vinha do servidor; se vinha do `JacksonJaxbJsonProvider`, o ajuste do `references/jackson-3.md` da skill kraken-json
- **Quem resolve no CXF:** provider de JSON que lê as anotações de XML
- **Situação:** Testado. Fonte: Medição própria

## A11 `@JsonProperty` e `@JsonIgnore` que hoje não valem

- **Procure:** DTO com anotação do Jackson (`com.fasterxml`) em WAR que não registra `JacksonJsonProvider`.
- **Serviço antigo:** O JSON do Liberty ignora essas anotações: saem `um` e `tres`.
- **Spring MVC, sem ajuste:** Passam a valer: `um` vira `um_dois`, e `tres`, com `@JsonIgnore`, some. Status 200.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `compatibilidade.json=liberty`. Antes, comparar uma resposta gravada com a classe.
- **Quem resolve no MVC (D03):** `compatibilidade.json=liberty` ignora as anotações do Jackson, como antes
- **Quem resolve no CXF:** JSON sem as anotações do Jackson, na configuração da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: Medição própria

## A12 Campo de formulário com o mesmo nome na URL

- **Procure:** `@FormParam` em rota chamada também com `?campo=`.
- **Serviço antigo:** Lê só o corpo. Com `t=url` só na URL, o campo chega nulo.
- **Spring MVC, sem ajuste:** `@RequestParam` mistura os dois: chega `url`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@Formulario("t")`, da camada, no lugar do `@RequestParam`.
- **Quem resolve no MVC (D02):** `@Formulario`, da camada, no lugar do `@RequestParam`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, `@RequestParam`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/requestparam.html)

## A13 Cookie repetido

- **Procure:** `@CookieParam`, com o mesmo cookie gravado em dois caminhos ou domínios.
- **Serviço antigo:** `a=1; a=2` vale o último: `2`.
- **Spring MVC, sem ajuste:** Vale o primeiro: `1`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada usa o último cookie repetido
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## A14 Download que passa de 30 segundos

- **Procure:** `StreamingOutput`, ou método que devolve arquivo grande ou lento.
- **Serviço antigo:** Vai até o fim: 38 de 38 linhas em 38 s.
- **Spring MVC, sem ajuste:** Com `StreamingResponseBody`, para aos 30 s com status 200: 30 de 38 linhas, sem erro para quem chamou.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `spring.mvc.async.request-timeout` maior que o download mais lento: com 60 s, vieram as 38 linhas.
- **Quem resolve no MVC (D02):** a camada não corta o download
- **Quem resolve no CXF:** nada a fazer se o download continua com `StreamingOutput`
- **Situação:** Testado. Fonte: Medição própria
