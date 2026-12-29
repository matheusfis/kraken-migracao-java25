# E. Endereço e pedido HTTP

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## E1 Barra no fim do endereço

- **Procure:** Consumidor que chama `/simulacoes/1/`.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 404.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest()`. Com `"/api/**"` não funcionou, por causa do endereço base da aplicação.
- **Quem resolve no MVC (D02):** a camada aceita a barra no fim
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring 7.0](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes); [filtro](https://docs.spring.io/spring-framework/reference/web/webmvc/filters.html)

## E2 Barra dupla

- **Procure:** Consumidor que monta a URL juntando pedaços.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 404.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Só a barra repetida logo depois do endereço da aplicação era aceita, e a camada repete isso.
- **Quem resolve no MVC (D02):** a camada aceita a barra dupla
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## E3 `%2F` no caminho

- **Procure:** `@PathParam` que pode ter barra.
- **Serviço antigo:** 200, com a barra já convertida.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 400.
- **Ajuste medido:** `TomcatComoAntes`, na camada, já liga `encodedSolidusHandling=decode`.
- **Quem resolve no MVC (D02):** a camada configura o Tomcat
- **Quem resolve no CXF:** configuração do Tomcat da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## E4 Barra vertical, chaves ou aspas sem codificar

- **Procure:** Consumidor que não codifica a URL.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 400.
- **Ajuste medido:** `TomcatComoAntes`, na camada, já liga `relaxedQueryChars` e `relaxedPathChars`.
- **Quem resolve no MVC (D02):** a camada configura o Tomcat
- **Quem resolve no CXF:** configuração do Tomcat da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## E5 Acento sem codificar na URL

- **Procure:** Consumidor que manda `São` direto na URL.
- **Serviço antigo:** 200, com o texto trocado (`SÃ£o`).
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 400.
- **Ajuste medido:** MVC: `compatibilidade.tomcat-tolerante=true`: volta a 200, com o texto trocado de antes. Usa classes internas do Tomcat, então ligue só se o log de acesso mostrar o caso. No CXF não foi testado.
- **Quem resolve no MVC (D02):** `compatibilidade.tomcat-tolerante=true`, se alguém manda acento sem codificar
- **Quem resolve no CXF:** leitura tolerante do Tomcat
- **Situação:** Testado. Fonte: Medição própria

## E6 Cabeçalhos ou URL com mais de 8 KB

- **Procure:** Token grande no `Authorization`, muitos cookies ou consulta longa.
- **Serviço antigo:** 200 com cabeçalho de 12 KB e de 40 KB e com URL de 10 KB.
- **Spring MVC, sem ajuste:** 400, ou 414 quando é a URL.
- **Apache CXF, sem ajuste:** 400, ou 414 quando é a URL.
- **Ajuste medido:** `server.max-http-request-header-size=64KB`.
- **Quem resolve no MVC (D02):** `server.max-http-request-header-size=64KB`, já na base
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html); [Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

## E7 Sinal `%` solto na URL

- **Procure:** Consumidor que não codifica a URL.
- **Serviço antigo:** 500 com uma página do Liberty.
- **Spring MVC, sem ajuste:** 400 com uma página do Tomcat.
- **Apache CXF, sem ajuste:** 400 com uma página do Tomcat.
- **Ajuste medido:** Sem ajuste testado. Nos dois casos a chamada falha.
- **Quem resolve no MVC (D02):** nada a fazer: a chamada falha nos dois
- **Situação:** Testado. Fonte: Medição própria

## E8 Porta e endereço base

- **Procure:** `httpEndpoint` e `contextRoot` no `server.xml`, `@ApplicationPath` no código.
- **Serviço antigo:** Porta 9080 e o endereço base do WAR.
- **Spring MVC, sem ajuste:** Porta 8080 e endereço base vazio.
- **Apache CXF, sem ajuste:** O mesmo, com `/services` antes dos endpoints.
- **Ajuste medido:** `server.port`, `server.servlet.context-path` e, no CXF, `cxf.path`.
- **Quem resolve no MVC (D09):** `server.port` e `server.servlet.context-path` com os valores antigos
- **Quem resolve no CXF:** `server.port` e `server.servlet.context-path` com os valores antigos, e `cxf.path`
- **Situação:** Testado em parte. Fonte: [Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html); [CXF no Boot](https://cxf.apache.org/docs/springboot.html)

## E9 Contrabarra codificada (`%5C`) no caminho

- **Procure:** `@PathParam` com usuário no formato `DOMINIO\usuario`.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 400.
- **Ajuste medido:** `TomcatComoAntes`, na camada, já liga `encodedReverseSolidusHandling=decode` e `allowBackslash`.
- **Quem resolve no MVC (D02):** a camada configura o Tomcat
- **Quem resolve no CXF:** configuração do Tomcat da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## E10 Nome do servidor com sublinhado

- **Procure:** Endereço que os consumidores usam, como `http://srv_simulacao:9080`.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 400 em toda chamada, com qualquer sublinhado no nome.
- **Apache CXF, sem ajuste:** 400 em toda chamada, com qualquer sublinhado no nome.
- **Ajuste medido:** MVC: `compatibilidade.tomcat-tolerante=true`: volta a 200. Usa classes internas do Tomcat. Conferir os nomes em uso antes de migrar. Com Jetty no lugar do Tomcat também responde 200.
- **Quem resolve no MVC (D09):** `compatibilidade.tomcat-tolerante=true`, se a DUVIDA-01 confirmar
- **Quem resolve no CXF:** leitura tolerante do Tomcat
- **Situação:** Testado. Fonte: Medição própria

## E11 Pedido HTTP fora da norma

- **Procure:** Cliente feito à mão, robô de monitoração ou balanceador: sem `Host`, com dois `Host`, com `Content-Length` repetido, com espaço ou `@` no nome do cabeçalho, com mais de 100 cabeçalhos, com `#` cru no endereço.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** 400.
- **Ajuste medido:** Só o limite de cabeçalhos tem ajuste (`maxHeaderCount`), e a camada já liga. O resto se corrige em quem chama.
- **Quem resolve no MVC (D02):** nada a fazer: pedido fora da norma
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## E12 `X-HTTP-Method-Override`

- **Procure:** Consumidor que manda `POST` com esse cabeçalho para executar `DELETE` ou `PUT`.
- **Serviço antigo:** Executa o método do cabeçalho.
- **Spring MVC, sem ajuste:** 405.
- **Apache CXF, sem ajuste:** 405.
- **Ajuste medido:** MVC: `@ContratoLegado` já trata. CXF: propriedade `org.apache.cxf.jaxrs.allow.http.method.override`.
- **Quem resolve no MVC (D02):** a camada aceita o cabeçalho
- **Quem resolve no CXF:** propriedade da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: Classe `RequestPreprocessor` do CXF 4.2.5

## E13 Verificação de saúde na raiz `/`

- **Procure:** Balanceador ou monitoração que chama `/` na porta do serviço.
- **Serviço antigo:** 200, com a página de boas-vindas do Liberty.
- **Spring MVC, sem ajuste:** 404.
- **Apache CXF, sem ajuste:** 404.
- **Ajuste medido:** Apontar a verificação para um endereço do serviço, antes da troca.
- **Quem resolve no MVC (D09):** `EnderecosDoServidor`, da skill kraken-operacao, se a DUVIDA-02 confirmar
- **Situação:** Testado. Fonte: Medição própria

## E14 Descrição da API em `?_wadl`

- **Procure:** Ferramenta que gera cliente a partir do WADL (arquivo XML que descreve a API).
- **Serviço antigo:** 200, com o XML.
- **Spring MVC, sem ajuste:** 404 ou 400.
- **Apache CXF, sem ajuste:** Ignora o `?_wadl`.
- **Ajuste medido:** Guardar o XML antes da troca. Conferir no log de acesso se alguém usa.
- **Quem resolve no MVC (D09):** nada a fazer, ou o XML antigo guardado, conforme a DUVIDA-03
- **Situação:** Testado. Fonte: Medição própria

## E15 Páginas que não existiam

- **Procure:** Nada a procurar: vale para todos.
- **Serviço antigo:** 404 em `/services` e em `/error`.
- **Spring MVC, sem ajuste:** `/error` responde 500 com um JSON do Spring Boot.
- **Apache CXF, sem ajuste:** `/services` lista os endpoints publicados. `/error`, igual ao Spring MVC.
- **Ajuste medido:** MVC: `PaginaDeErro`, na camada, devolve 404 sem corpo. CXF: `cxf.servlet.init.hide-service-list-page=true`.
- **Quem resolve no MVC (D02):** a camada responde 404 sem corpo; a página HTML do servidor antigo vira um desvio para a pessoa aceitar
- **Quem resolve no CXF:** a lista de serviços do CXF fica desligada
- **Situação:** Testado. Fonte: [CXF no Boot](https://cxf.apache.org/docs/springboot.html)

## E16 Endereços que o próprio Liberty publica

- **Procure:** `mpHealth`, `mpMetrics`, `mpOpenAPI`, `openapi-3.1`, `restConnector` ou `adminCenter` no `server.xml`. O mais seguro é `grep CWWKT0016I messages.log`.
- **Serviço antigo:** `/health`, `/metrics`, `/openapi`, `/api/docs` e outros respondem na raiz do servidor, na porta da aplicação. Lista completa em `enderecos-do-liberty.md`.
- **Spring MVC, sem ajuste:** 404 em todos.
- **Apache CXF, sem ajuste:** 404 em todos.
- **Ajuste medido:** Ver no log de acesso quem chama cada um. O que tiver uso precisa de um endpoint no mesmo endereço, com a mesma resposta. O Actuator do Spring Boot publica em outro caminho e com outro formato.
- **Quem resolve no MVC (D09):** `EnderecosDoServidor`, da skill kraken-operacao, com o corpo da gravação
- **Situação:** Testado em parte. Fonte: Medição própria; [Liberty, saúde](https://openliberty.io/docs/latest/health-check-microservices.html); [métricas](https://openliberty.io/docs/latest/introduction-monitoring-metrics.html); [OpenAPI](https://openliberty.io/docs/latest/documentation-openapi.html)

## E17 `GET` em classe com `@Consumes`

- **Procure:** `@Consumes` na classe do endpoint, e não em cada método.
- **Serviço antigo:** O `Content-Type` de um `GET` nunca é olhado: 200.
- **Spring MVC, sem ajuste:** Com `consumes` na classe, todo `GET` sem `Content-Type` dá 415.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: pôr `consumes` só nos métodos que leem corpo.
- **Quem resolve no MVC (D02):** a camada não olha o `Content-Type` de um `GET`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## E18 Atalhos do motor antigo na URL

- **Procure:** Log de acesso com `?_method=`, `?_type=` ou `?_ctype=`.
- **Serviço antigo:** `?_method=DELETE` executa o `DELETE`. `?_type=xml` vale como `Accept`.
- **Spring MVC, sem ajuste:** Ignora os três: 405 no primeiro, JSON no segundo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada aceita os atalhos
- **Quem resolve no CXF:** PREENCHER: medir no CXF novo, se alguém usa
- **Situação:** Testado. Fonte: [CXF 3.1.11, `RequestPreprocessor`](https://github.com/apache/cxf/tree/cxf-3.1.11/rt/frontend/jaxrs)

## E19 Filtro de pedido em rota que não existe

- **Procure:** `ContainerRequestFilter` sem `@PreMatching`, como o que confere o token.
- **Serviço antigo:** Não roda em 404, 405, 406 nem 415. O consumidor recebe o erro da rota.
- **Spring MVC, sem ajuste:** Como `HandlerInterceptor`, roda no 404: a resposta passou de 404 para 403.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Com `spring.web.resources.add-mappings=false` e `@ContratoLegado`, volta a não rodar. Para barrar: `throw RespostaPronta.barrar(...)`. Filtro com `@PreMatching` vira `AntesDaEscolha`, da camada (E34).
- **Quem resolve no MVC (D08):** `HandlerInterceptor`, com `spring.web.resources.add-mappings=false`, já na base
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 6.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## E20 Duas rotas que servem para o mesmo endereço

- **Procure:** `/{id}` com número e `/{nome}` com texto na mesma classe, ou dois métodos que só mudam no `@Produces`.
- **Serviço antigo:** Escolhe uma: `12` vai para a de número e `abc` para a de texto. Letra em rota só de número dá 404 com `Allow`.
- **Spring MVC, sem ajuste:** 500 na chamada, com `Ambiguous handler methods`. O serviço sobe sem aviso. Letra em rota só de número dá 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Em empate total, `@Order` no método fixa a escolha que a gravação mostrar.
- **Quem resolve no MVC (D02):** a camada escolhe a rota como antes; em empate total, `@Order` no método que a gravação mostra
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Código do Liberty, `JAXRSUtils`](https://github.com/OpenLiberty/open-liberty/tree/gm-18.0.0.2/dev/com.ibm.ws.jaxrs.2.0.common)

## E21 Acento codificado em ISO-8859-1 na URL

- **Procure:** Consumidor antigo que manda `%E7` no lugar de `%C3%A7`.
- **Serviço antigo:** 200, com o caractere trocado.
- **Spring MVC, sem ajuste:** 400.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `TomcatComoAntes`, na camada, já trata.
- **Quem resolve no MVC (D02):** a camada configura o Tomcat
- **Quem resolve no CXF:** configuração do Tomcat da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: Medição própria

## E22 Classe que o servidor antigo não usa

- **Procure:** `Application` que lista as classes em `getClasses()` ou `getSingletons()`; filtro ou tratador de erro sem `@Provider`.
- **Serviço antigo:** Só vale o que está na lista: a rota fora dela responde 404, e o tratador ou o filtro fora dela não roda. Sem lista, o filtro sem `@Provider` também não roda.
- **Spring MVC, sem ajuste:** O Spring publica toda classe anotada: a rota escondida passa a responder 200, e o tratador muda a resposta de erro, de 500 para o status dele.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Não levar essas classes para o serviço novo. O inventário mostra quais são.
- **Quem resolve no MVC (D02):** não levar a classe: o inventário mostra quais são
- **Situação:** Testado. Fonte: [JAX-RS, 2.3.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## E23 Classe de biblioteca que o servidor usa sozinho

- **Procure:** Biblioteca dentro do WAR com `@Path`, `@Provider`, `@WebFilter`, `@WebServlet`, `@Interceptor`, `web-fragment.xml` ou `ServletContainerInitializer`.
- **Serviço antigo:** A rota da biblioteca responde, o filtro põe o cabeçalho, o tratador muda o erro e o interceptador muda o corpo, sem nada escrito no código do serviço. Com lista no `Application`, as do JAX-RS só valem se estiverem nela; as de servlet valem sempre.
- **Spring MVC, sem ajuste:** Nada disso roda, nem com a biblioteca já em `jakarta`: a rota responde 404, o cabeçalho some e o erro volta a ser 500. O serviço sobe sem aviso.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Decidir com o dono da biblioteca. Se não houver versão para o Spring, levar a classe para o serviço.
- **Quem resolve no MVC (D06):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [JAX-RS, 2.3.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## E24 Caminho lido por filtro ou servlet

- **Procure:** `getServletPath()`, `getPathInfo()` ou `getPathTranslated()` em filtro, servlet ou rota.
- **Serviço antigo:** Dentro das rotas, `getServletPath()` é o começo, `/api`, e `getPathInfo()` é o resto, `/itens/7`.
- **Spring MVC, sem ajuste:** `getServletPath()` é o caminho todo e `getPathInfo()` é nulo. O filtro de senha que olha o `getPathInfo()` dá erro 500 em toda chamada ou deixa passar a rota protegida.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada entrega os valores antigos a filtros, servlets e rotas.
- **Quem resolve no MVC (D08):** a camada entrega `getServletPath` e `getPathInfo` como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E25 Começo do endereço escrito de outro jeito

- **Procure:** Nada a procurar: vale para todos. É o `/api` com `;x=1`, com letra codificada (`/%61pi`) ou com a barra codificada (`/api%2F`).
- **Serviço antigo:** 404 nos três. `/api/;x/itens/7` responde 200.
- **Spring MVC, sem ajuste:** 200 nos dois primeiros, 400 no terceiro, e 404 em `/api/;x/itens/7`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada responde como antes. Importa quando um proxy barra a rota pelo texto do endereço: sem a camada, passa a existir um desvio.
- **Quem resolve no MVC (D08):** a camada responde 404 como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E26 Cookie lido por `getCookies()`

- **Procure:** `getCookies()` em filtro, servlet ou rota.
- **Serviço antigo:** Separa em `;` e em `,`. Tira as aspas do valor e aceita espaço, acento e JSON sem vírgula.
- **Spring MVC, sem ajuste:** Separa só em `;`. Deixa as aspas no valor, e o cookie com espaço, vírgula ou JSON some.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada lê como antes: 26 de 27 formatos iguais.
- **Quem resolve no MVC (D08):** a camada lê os cookies como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E27 Arquivo de `src/main/webapp`

- **Procure:** Arquivo do WAR fora de `WEB-INF` e `META-INF`: contrato em JSON, página, imagem.
- **Serviço antigo:** Responde 200 com o arquivo, para qualquer verbo. Ignora `Range` e `If-None-Match`.
- **Spring MVC, sem ajuste:** 404: o jar do Spring Boot não leva essa pasta. Na pasta `static`, mudam o tipo, o cache e os verbos aceitos.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Copiar para `src/main/resources/webapp`: a camada entrega como antes. De 105 chamadas, 14 ficaram diferentes, todas em resposta de erro.
- **Quem resolve no MVC (D02):** copiar os arquivos, menos `WEB-INF` e `META-INF`, para `src/main/resources/webapp`: a camada entrega como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E28 Recurso pedido ao servidor

- **Procure:** `getInitParameter`, `getResourceAsStream` com barra no começo, `getRealPath` e `getMimeType` do `ServletContext`.
- **Serviço antigo:** Lê o `context-param` do `web.xml` e os arquivos do WAR, com os de `WEB-INF`. `getRealPath` é nulo.
- **Spring MVC, sem ajuste:** O parâmetro e o arquivo vêm nulos, e `getRealPath` aponta para uma pasta temporária.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `server.servlet.context-parameters.NOME` para o parâmetro. Para o arquivo, ler do classpath, com o `getResourceAsStream` da classe.
- **Quem resolve no MVC (D09):** `server.servlet.context-parameters.NOME` para o parâmetro; arquivo lido do classpath
- **Situação:** Testado. Fonte: Medição própria

## E29 Verbo que o servlet não trata

- **Procure:** Classe que estende `HttpServlet`.
- **Serviço antigo:** 405 sem `Allow`. `TRACE` dá 403, e `PATCH` dá 501.
- **Spring MVC, sem ajuste:** 405 com `Allow`, também em `TRACE` e `PATCH`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Sem ajuste: a chamada já falha hoje.
- **Quem resolve no MVC (D02):** nada a fazer: a chamada falha nos dois
- **Situação:** Testado. Fonte: Medição própria

## E30 Parâmetro e charset lidos por filtro ou servlet

- **Procure:** `getParameter`, `getReader`, `getCharacterEncoding` e `setCharacterEncoding` do `HttpServletRequest`, em filtro ou servlet. Na rota, vale para a URL.
- **Serviço antigo:** Sem charset no pedido, lê a URL e o formulário em ISO-8859-1: `%C3%A7` vira duas letras. `?teste`, sem o `=`, devolve nulo. `%zz` dá 500. `getParameterNames()` sai na ordem de uma `Hashtable`.
- **Spring MVC, sem ajuste:** Lê em UTF-8: uma letra só. `?teste` devolve texto vazio, `%zz` dá 400, e os nomes saem na ordem em que vieram.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `spring.servlet.encoding.enabled=false`, já na base, e a camada. De 3.232 chamadas, sobram 46, todas malformadas.
- **Quem resolve no MVC (D08):** `spring.servlet.encoding.enabled=false`, já na base; a camada lê os parâmetros como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: [Spring Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

## E31 Cabeçalhos do proxy

- **Procure:** `isSecure`, `getScheme`, `getServerName`, `getServerPort`, `getRemoteAddr` e `getRemoteHost`. Também quem está atrás do plugin do WebSphere, que manda os cabeçalhos `$WS...`.
- **Serviço antigo:** Obedece ao `X-Forwarded-Proto` e aos `$WSSC`, `$WSIS`, `$WSSN`, `$WSSP`, `$WSRA`, `$WSRH` e `$WSRU`, de qualquer cliente. Ignora `X-Forwarded-Host`, `-Port`, `-For` e `Forwarded`.
- **Spring MVC, sem ajuste:** Com `strategy=none`, ignora todos. Com o padrão do Kubernetes, obedece aos `X-Forwarded-*` e ignora os `$WS...`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada obedece aos mesmos, menos ao `$WSRU`: com ele, qualquer um se passaria por outro usuário.
- **Quem resolve no MVC (D09):** a camada obedece aos mesmos cabeçalhos, menos ao `$WSRU`
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E32 Formulário lido pelo `HttpServletRequest` da rota

- **Procure:** `getParameter`, `getParameterValues`, `getParameterMap` ou `getParameterNames` em rota de `POST`, ou em classe que ela chama.
- **Serviço antigo:** Acha o campo só com `Content-Type: application/x-www-form-urlencoded` sem charset, e lê em UTF-8. Com o mesmo nome na URL, `getParameter` dá o da URL, e `getParameterMap`, o do corpo.
- **Spring MVC, sem ajuste:** Acha também com charset e junta os valores da URL e do corpo. Em rota que recebe o formulário como mapa, não acha campo nenhum.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada entrega à rota um pedido que responde como antes. De 2.992 chamadas, sobram 126, que já davam erro 500.
- **Quem resolve no MVC (D02):** a camada entrega à rota um pedido que responde como antes; peça o `HttpServletRequest` como parâmetro do método
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E33 Filtro que embrulha o pedido

- **Procure:** `HttpServletRequestWrapper` em filtro do serviço ou de lib: limpa o texto, guarda o corpo para o log, acrescenta cabeçalho.
- **Serviço antigo:** A rota lê a URL por `getQueryString()`, e os cabeçalhos, por `getHeaderNames()` com `getHeaders()`. O que o filtro troca só em `getParameter` ou em `getHeader` não chega a ela.
- **Spring MVC, sem ajuste:** `@RequestParam` recebe o texto que o filtro trocou, `@RequestHeader` vê cabeçalho fora do `getHeaderNames()`, e a troca em `getQueryString()` deixa de valer.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada lê pelos mesmos métodos. De 660 chamadas com 41 jeitos de embrulhar o pedido ou a resposta, sobram 32, já explicadas por outras linhas.
- **Quem resolve no MVC (D08):** a camada lê o pedido pelos mesmos métodos; leve o embrulho do filtro como está
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria

## E34 Filtro do JAX-RS que muda o pedido

- **Procure:** `ContainerRequestFilter` com `getHeaders().putSingle`, `getEntityStream`, `setEntityStream` ou `setSecurityContext`, e `ReaderInterceptor`. É comum em lib de log e de correlação.
- **Serviço antigo:** A rota recebe no `@HeaderParam` o cabeçalho que o filtro pôs, e o corpo inteiro depois que o filtro lê e devolve. Recusa com `abortWith` sem tipo sai como `application/octet-stream`.
- **Spring MVC, sem ajuste:** O `HttpServletRequest` não deixa trocar cabeçalho. O interceptador que lê o corpo deixa a rota sem ele: 400 em toda chamada. A recusa sai sem `Content-Type`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `CabecalhoDoPedido.trocar`, `CorpoDoPedido.ler` e `trocar` e `RespostaPronta.barrar`, da camada. Filtro com `@PreMatching` vira `AntesDaEscolha`. De 896 chamadas, sobram 29: 26 são a página de erro da F7, e 3 são filtro que troca o endereço ou o tipo de um formulário.
- **Quem resolve no MVC (D08):** peças `CabecalhoDoPedido`, `CorpoDoPedido` e `AntesDaEscolha`, da camada
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria
