# C. Corpo do pedido

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## C1 Campo que a classe não conhece

- **Procure:** Endpoint que recebe JSON.
- **Serviço antigo:** 500 sem corpo.
- **Spring MVC, sem ajuste:** 201: o campo é ignorado.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** A camada liga `FAIL_ON_UNKNOWN_PROPERTIES` e devolve 500 sem corpo.
- **Quem resolve no MVC (D03):** a camada recusa o campo desconhecido com o status antigo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## C2 JSON quebrado, tipo errado, enum inválido ou vazio

- **Procure:** Endpoint que recebe JSON.
- **Serviço antigo:** 500 sem corpo.
- **Spring MVC, sem ajuste:** 400 com o JSON de erro do Spring Boot.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: tratar `HttpMessageNotReadableException` e devolver 500 sem corpo, ou o que o tratador atual devolve.
- **Quem resolve no MVC (D04):** a camada entrega o erro ao tratador do serviço, como antes; sem tratador, sai o status antigo sem corpo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C3 `null` em campo `int`, `boolean` ou outro primitivo

- **Procure:** DTO de entrada com primitivos.
- **Serviço antigo:** 201: vale o padrão do tipo.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `JsonComoAntes` já trata, com `configureForJackson2()`.
- **Quem resolve no MVC (D03):** a camada aceita nulo em primitivo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## C4 Texto sobrando depois do JSON

- **Procure:** Consumidor que envia algo após a última chave.
- **Serviço antigo:** 201: a sobra é ignorada.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 500.
- **Ajuste medido:** MVC: `JsonComoAntes` já trata. CXF: `READ_FULL_STREAM` desligado.
- **Quem resolve no MVC (D03):** a camada ignora o texto depois do JSON
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## C5 Corpo vazio

- **Procure:** `POST` ou `PUT` com corpo opcional.
- **Serviço antigo:** Com Jackson no WAR, 201 e objeto nulo. Com o Jackson do Liberty, 500.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 201.
- **Ajuste medido:** `@ContratoLegado` já trata. O 500 do JSON do Liberty volta com `compatibilidade.json=liberty`.
- **Quem resolve no MVC (D02):** a camada trata o corpo vazio como o motor antigo
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [Spring, `@RequestParam` e corpo](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/requestparam.html)

## C6 Corpo com o texto `null`

- **Procure:** O mesmo de C5.
- **Serviço antigo:** 201 e objeto nulo.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `@RequestBody(required = false)`.
- **Quem resolve no MVC (D02):** a camada entrega nulo ao método
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C7 Charset declarado em um JSON

- **Procure:** Consumidor que manda `Content-Type: application/json; charset=ISO-8859-1`.
- **Serviço antigo:** O charset não conta: a codificação sai dos primeiros bytes. Corpo em UTF-8 dá 201 com o acento certo. Corpo em ISO-8859-1 dá 500 sem corpo.
- **Spring MVC, sem ajuste:** Obedece ao charset, com o mesmo status: corpo em UTF-8 é gravado com o acento trocado (`JoÃ£o`). Corpo em ISO-8859-1 passa a ser aceito.
- **Apache CXF, sem ajuste:** Corpo em ISO-8859-1: igual. O resto não foi medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D03):** a camada ignora o charset declarado, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C8 Tipo próprio com construtor de texto dentro do JSON

- **Procure:** Classe com `public Documento(String numero)` usada como campo de DTO.
- **Serviço antigo:** `{"documento":"123"}` funciona.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `JsonComoAntes` já trata, com `configureForJackson2()`. Outra saída: `@JsonCreator(mode = DELEGATING)` no construtor.
- **Quem resolve no MVC (D03):** a camada aceita o construtor de texto
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C9 Formulário com mais de 2 MB

- **Procure:** `@FormParam` com texto ou arquivo grande.
- **Serviço antigo:** 200 com 3 MB.
- **Spring MVC, sem ajuste:** 413.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** Tomcat: `server.tomcat.max-http-form-post-size=-1`. No Jetty, o `-1` é ignorado e o limite fica em 200 mil bytes: usar um número alto em `server.jetty.max-http-form-post-size`.
- **Quem resolve no MVC (D02):** `server.tomcat.max-http-form-post-size=-1`, já na base
- **Situação:** Testado. Fonte: [Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

## C10 `Content-Type` malformado, como `json`

- **Procure:** Consumidor antigo com cabeçalho errado.
- **Serviço antigo:** 201.
- **Spring MVC, sem ajuste:** 415.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada trata o tipo malformado como JSON
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C11 Corpo vazio em parâmetro `String`

- **Procure:** Método que recebe o corpo como `String`.
- **Serviço antigo:** Chega `""`, com status 200.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada entrega texto vazio
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C12 XML ilegível

- **Procure:** Endpoint com `@Consumes("application/xml")`.
- **Serviço antigo:** 400 em `text/plain`, com o texto `JAXBException occurred : ...`.
- **Spring MVC, sem ajuste:** 400 com o JSON do Spring Boot.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. O final do texto vem da lib de XML e muda um pouco.
- **Quem resolve no MVC (D04):** a camada responde 400 em texto, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C13 Campo vazio, ou número, enum e booleano em texto

- **Procure:** DTO de entrada com número, `boolean`, `char` ou enum.
- **Serviço antigo:** Depende da versão do Jackson. `"prazo":""` em `int`: 500 com o JSON do Liberty, e zero com o Jackson 1.9 ou mais novo. `"TRUE"`, `"null"` e `"1"` em enum também dependem da versão.
- **Spring MVC, sem ajuste:** Uma regra só, a do Jackson 3: `"prazo":""` em `int` dá 400, e em `Integer` vira nulo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `compatibilidade.json` com a versão antiga: a camada aceita e recusa como ela. Medido contra 25 versões do Jackson, da 1.6.2 à 2.20.1.
- **Quem resolve no MVC (D03):** `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: [Jackson, notas de versão](https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION)

## C14 Upload sem `boundary`

- **Procure:** Consumidor que manda `Content-Type: multipart/form-data`, sem dizer o separador das partes. Está fora da norma.
- **Serviço antigo:** 200: o motor adivinha o separador.
- **Spring MVC, sem ajuste:** 500.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Sem ajuste: é um desvio para uma pessoa aceitar.
- **Quem resolve no MVC (D02):** nada a fazer: o pedido está fora da norma, e a mudança vira um desvio para a pessoa aceitar
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C15 JSON ilegível em rota aberta por outra classe

- **Procure:** Sub-recurso: `@Path` em método sem verbo, que devolve outra classe.
- **Serviço antigo:** 204, sem executar o método e sem erro nenhum. O consumidor acha que deu certo. Se um tratador do serviço pega o erro, vale a resposta dele.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado(value = "/api", subRecurso = true)`.
- **Quem resolve no MVC (D02):** `subRecurso = true` no `@ContratoLegado` do controller da classe filha, e uma dúvida para a pessoa: hoje o consumidor recebe 204 sem nada ter sido feito
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## C16 Upload grande, com muitas partes ou com nome de arquivo longo

- **Procure:** Endpoint com `@Consumes("multipart/form-data")`.
- **Serviço antigo:** 200 com arquivo de 11 MB, com 60 partes e com nome de arquivo de 700 letras.
- **Spring MVC, sem ajuste:** Conexão cortada com o arquivo de 11 MB. 413 com 60 partes e com o nome longo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `spring.servlet.multipart.max-file-size=-1` e `max-request-size=-1`, `server.tomcat.max-part-count=1000` e `server.tomcat.max-part-header-size=16KB`. O limite de partes do Tomcat existe por segurança: use um número alto, e não `-1`.
- **Quem resolve no MVC (D02):** limites do multipart no `application.properties`, já na base; se o `server.xml` ou o código tinham um limite, o mesmo número
- **Quem resolve no CXF:** `server.tomcat.max-part-count` e `max-part-header-size` altos, já na base
- **Situação:** Testado. Fonte: [Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html); [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## C17 Pedido grande recusado antes de ser lido

- **Procure:** Upload ou JSON com mais de 2 MB que recebe 404, 405, 415 ou erro de senha.
- **Serviço antigo:** O consumidor recebe o status, e a conexão continua aberta. Medido com 30 MB.
- **Spring MVC, sem ajuste:** A conexão é cortada no meio do envio, e o consumidor vê um erro de rede no lugar do status.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `server.tomcat.max-swallow-size=-1`.
- **Quem resolve no MVC (D02):** `server.tomcat.max-swallow-size=-1`, já na base
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## C18 Mais de 1.000 parâmetros em um pedido

- **Procure:** `@FormParam`, `MultivaluedMap` ou upload com muitos campos, e consulta com centenas de valores repetidos.
- **Serviço antigo:** 200 com 1.200 campos na consulta, no formulário e no upload, e com 12.000 no formulário.
- **Spring MVC, sem ajuste:** 400 no formulário e 413 no upload, acima de 1.000.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `server.tomcat.max-parameter-count=10000`. A camada lê a consulta e o formulário por conta própria, sem esse limite, mas o upload depende dele.
- **Quem resolve no MVC (D02):** `server.tomcat.max-parameter-count=10000`, já na base
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## C19 XML que declara ISO-8859-1

- **Procure:** Rota com `@Consumes` de XML, e consumidor que manda `<?xml version="1.0" encoding="ISO-8859-1"?>` sem charset no `Content-Type`.
- **Serviço antigo:** Vale a codificação escrita no documento: 200, com o acento certo.
- **Spring MVC, sem ajuste:** 400, porque o Spring Boot impõe UTF-8 ao pedido. Sem acento no corpo, passa.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D04):** a camada obedece à codificação escrita no documento, como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## C20 Formulário em `PUT`, `PATCH` ou `DELETE`

- **Procure:** Rota desses verbos com corpo. Conta também quem manda `Content-Type: application/x-www-form-urlencoded` para uma rota que não pede formulário.
- **Serviço antigo:** O corpo chega inteiro na rota. Em rota que recebe mapa, sem o tipo de formulário: 415.
- **Spring MVC, sem ajuste:** O Spring Boot lê o corpo antes da rota, que recebe vazio e responde 200.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `spring.mvc.formcontent.filter.enabled=false`, já na base, e a camada. De 3.456 chamadas, sobram 24, que são a página de erro da F7.
- **Quem resolve no MVC (D02):** `spring.mvc.formcontent.filter.enabled=false`, já na base; a camada entrega o corpo inteiro
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: [Spring Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

## C21 Data em texto no corpo do pedido

- **Procure:** DTO de entrada com `Date`, `Calendar`, `java.sql.Date` ou `java.sql.Timestamp`.
- **Serviço antigo:** Depende da versão do Jackson. Até a 2.8: aceita `2026-1-5`, ignora o que sobra no fim do texto, recusa hora sem segundos e lê `.123456` como 123.456 milésimos. O JSON do Liberty só lê `Timestamp` como `2026-01-05 10:00:00`.
- **Spring MVC, sem ajuste:** Uma regra só, a do Jackson 3: recusa `2026-1-5` e sobra no fim, aceita hora sem segundos.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `compatibilidade.json` com a versão antiga: a camada lê como ela. Medido contra 25 versões do Jackson.
- **Quem resolve no MVC (D03):** `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: [Jackson, notas de versão](https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION)
