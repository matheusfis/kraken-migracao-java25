# D. Parâmetros da URL, do cabeçalho e do cookie

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## D1 Parâmetro que não veio

- **Procure:** Todo `@QueryParam` e `@HeaderParam`.
- **Serviço antigo:** Vale nulo, 0, falso ou lista vazia.
- **Spring MVC, sem ajuste:** 400: o parâmetro é obrigatório por padrão.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `required = false` em todos, com o padrão aplicado no código. Com tipo primitivo e `required = false`, a falta vira 500.
- **Quem resolve no MVC (D02):** a camada não obriga parâmetro e aplica o padrão antigo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, `@RequestParam`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/requestparam.html)

## D2 Valor que não converte

- **Procure:** `@PathParam` e `@QueryParam` que não são texto.
- **Serviço antigo:** 404 sem corpo. Em cabeçalho, 400.
- **Spring MVC, sem ajuste:** 400 com o JSON do Spring Boot.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: tratar `MethodArgumentTypeMismatchException` e devolver 404, ou 400 quando é cabeçalho.
- **Quem resolve no MVC (D02):** a camada devolve o status antigo para valor que não converte
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 3.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## D3 Número vazio, como `pagina=`

- **Procure:** `@QueryParam` numérico.
- **Serviço antigo:** Vale 0, mesmo com `@DefaultValue("10")`.
- **Spring MVC, sem ajuste:** 400. Com `defaultValue = "10"`, vale 10, sem aviso.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. O `defaultValue` pode ficar na anotação. Tipo com classe (`Integer`) vazio vale nulo.
- **Quem resolve no MVC (D02):** a camada lê número vazio como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## D4 Enum vazio ou em minúsculas

- **Procure:** `@QueryParam` do tipo enum.
- **Serviço antigo:** 404 sem corpo.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Vazio e minúsculas voltam a dar 404.
- **Quem resolve no MVC (D02):** a camada converte o enum como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## D5 Tipo próprio com `fromString`

- **Procure:** Classe própria usada direto no parâmetro.
- **Serviço antigo:** Funciona.
- **Spring MVC, sem ajuste:** 500, por falta de conversor. Com `valueOf` ou construtor de texto, funciona igual.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Para `ParamConverter` próprio, declarar um bean `Conversor<T>`.
- **Quem resolve no MVC (D02):** a camada acha o `fromString`, o `valueOf` ou o construtor
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## D6 Enum com `fromString` próprio

- **Procure:** Enum usado em parâmetro que tem `public static ... fromString(String)`.
- **Serviço antigo:** Usa o `fromString`: `pf` vira `PF`.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Procura `fromString`, `fromValue` e `valueOf`, nessa ordem. Um conversor só com `Enum.valueOf` erra aqui.
- **Quem resolve no MVC (D02):** a camada tenta `fromString` antes de `valueOf`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 3.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## D7 Cookie com espaço, aspas, vírgula ou JSON

- **Procure:** `@CookieParam`.
- **Serviço antigo:** Lê o valor.
- **Spring MVC, sem ajuste:** Chega nulo, com status 200.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada lê o cabeçalho `Cookie` como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## D8 Número com espaço ou em hexadecimal

- **Procure:** `@QueryParam` numérico, chamado com `%201` ou `0x10`.
- **Serviço antigo:** 404 sem corpo.
- **Spring MVC, sem ajuste:** 200: `%201` vale 1 e `0x10` vale 16, mesmo com os outros ajustes.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Recusa como antes. A exceção é espaço nas pontas do valor de um cabeçalho, que o Tomcat tira antes: ` 7 ` passa de 400 para 200.
- **Quem resolve no MVC (D02):** a camada recusa espaço e hexadecimal, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## D9 Texto vazio com valor padrão

- **Procure:** `@DefaultValue` em texto, cookie ou `Integer`, chamado com `b=` ou só `b`.
- **Serviço antigo:** Vale o que veio: texto vazio, ou nulo em `Integer`.
- **Spring MVC, sem ajuste:** Vale o padrão: `b=` vira `padrao`, com status 200.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada mantém o texto vazio e não aplica o padrão
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, `@RequestParam`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/requestparam.html)

## D10 `Boolean`, `Date` e `Character` como parâmetro

- **Procure:** `@QueryParam` com esses tipos.
- **Serviço antigo:** `Boolean` vazio ou com texto qualquer vale falso. `Date` vazio vale nulo. `Character` sempre dá 500.
- **Spring MVC, sem ajuste:** `Boolean` vazio vale nulo, e com texto qualquer dá 400. `Date` vazio dá 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada converte como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring, conversão](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html)

## D11 `int` em `@CookieParam`, sem o cookie

- **Procure:** `@CookieParam` com tipo primitivo e sem `@DefaultValue`.
- **Serviço antigo:** 500.
- **Spring MVC, sem ajuste:** 500 com o JSON do Spring Boot, quando `required = false`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Sai 500 sem corpo.
- **Quem resolve no MVC (D02):** a camada responde 500 sem corpo, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## D12 Formulário com outro tipo ou outra codificação

- **Procure:** `@FormParam` em rota sem `@Consumes`, ou consumidor que manda `charset=ISO-8859-1`.
- **Serviço antigo:** Corpo em JSON dá 415. `t=%E7` com ISO-8859-1 chega `ç`.
- **Spring MVC, sem ajuste:** Corpo em JSON dá 200 com o campo nulo. `t=%E7` com ISO-8859-1 dá 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@Formulario`, da camada.
- **Quem resolve no MVC (D02):** `@Formulario`, da camada
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## D13 Cabeçalho que chega em duas linhas, lido no código

- **Procure:** `getHeaderString` em filtro, rota ou tratador de erro.
- **Serviço antigo:** Junta as linhas com vírgula, sem espaço: `X-Canal: 1` e `X-Canal: 2` viram `1,2`.
- **Spring MVC, sem ajuste:** O `getHeader` do servlet e o `getFirst` do Spring devolvem só a primeira linha: `1`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `CabecalhoDoPedido.texto(pedido, nome)`, da camada.
- **Quem resolve no MVC (D02):** trocar `getHeaderString` por `CabecalhoDoPedido.texto`, da camada
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, HttpHeaders](https://jakarta.ee/specifications/restful-ws/4.0/apidocs/jakarta.ws.rs/jakarta/ws/rs/core/HttpHeaders.html)

## D14 Formulário recebido como texto

- **Procure:** Parâmetro `String` sem anotação em rota com `@Consumes` de formulário, como em um aviso assinado por outro sistema.
- **Serviço antigo:** O texto como veio: `a=x%20y&b`.
- **Spring MVC, sem ajuste:** O Spring monta o texto de novo a partir dos campos: `a=x+y&b=`. Troca a escrita e a ordem de campos repetidos, e uma assinatura calculada sobre o texto deixa de bater.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada entrega o texto como veio
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## D15 Idioma e formato pedidos, lidos no código

- **Procure:** `getAcceptableLanguages`, `getAcceptableMediaTypes` ou `getLocale` em rota, filtro ou tratador de erro, para escolher a mensagem ou o formato da resposta.
- **Serviço antigo:** Aceita quase tudo: idioma com sublinhado, como `pt_BR`, tipo sem barra, como `xml`, e peso inválido, como `q=2`.
- **Spring MVC, sem ajuste:** O `getAcceptLanguageAsLocales` e o `getAccept` do Spring dão erro 500 para esses valores. O `getLocale` do Tomcat devolve um idioma vazio, e a mensagem sai de outro arquivo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `CabecalhoDoPedido.idiomas`, `.formatos` e `.idiomaDoServlet`, da camada.
- **Quem resolve no MVC (D02):** trocar por `CabecalhoDoPedido.idiomas`, `.formatos` ou `.idiomaDoServlet`, da camada
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria
