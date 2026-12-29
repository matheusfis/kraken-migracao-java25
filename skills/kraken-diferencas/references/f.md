# F. Resposta HTTP

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## F1 Método que devolve nulo

- **Procure:** `return null` em endpoint.
- **Serviço antigo:** 204 sem corpo.
- **Spring MVC, sem ajuste:** 200 sem corpo.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `ResponseEntity.noContent()`.
- **Quem resolve no MVC (D02):** a camada responde 204
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 3.3.3](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## F2 Método `void`

- **Procure:** Endpoint sem retorno.
- **Serviço antigo:** 204.
- **Spring MVC, sem ajuste:** 200.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `@ResponseStatus(HttpStatus.NO_CONTENT)`.
- **Quem resolve no MVC (D02):** a camada responde 204
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 3.3.3](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## F3 Cabeçalho `Location`

- **Procure:** `Response.created(URI)` com endereço relativo.
- **Serviço antigo:** Endereço completo.
- **Spring MVC, sem ajuste:** Sai relativo, como foi escrito.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Deixar o endereço relativo no código.
- **Quem resolve no MVC (D02):** a camada completa o endereço do `Location`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F4 `Location` atrás de proxy

- **Procure:** Serviço que roda em Kubernetes ou OpenShift, atrás de um proxy que manda `X-Forwarded-Proto`.
- **Serviço antigo:** Ignora o proxy: `http://servidor:porta/...`.
- **Spring MVC, sem ajuste:** O Spring Boot percebe a plataforma e passa a usar `https` e o nome externo. Só aparece no ambiente, nunca na máquina do desenvolvedor.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `server.request.header.forwarded.strategy=none`. O nome mudou no Boot 4.2: antes era `server.forward-headers-strategy`.
- **Quem resolve no MVC (D09):** `server.request.header.forwarded.strategy=none`, já na base
- **Situação:** Testado. Fonte: [Boot, proxy](https://docs.spring.io/spring-boot/how-to/webserver.html)

## F5 Resposta em `text/plain`

- **Procure:** `@Produces(TEXT_PLAIN)`.
- **Serviço antigo:** `text/plain`.
- **Spring MVC, sem ajuste:** `text/plain;charset=UTF-8`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada não acrescenta charset
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F6 Corpo dos erros 400, 404, 405, 406, 409 e 415

- **Procure:** Serviço sem tratador para esses erros.
- **Serviço antigo:** Sem corpo.
- **Spring MVC, sem ajuste:** JSON do Spring Boot com `timestamp`, `status`, `error` e `path`.
- **Apache CXF, sem ajuste:** Igual: sem corpo.
- **Ajuste medido:** `@ContratoLegado` já trata. Fora dela, `PaginaDeErro` tira o corpo do erro.
- **Quem resolve no MVC (D04):** a camada entrega o erro ao tratador do serviço, como antes; sem tratador, responde sem corpo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Boot, erros](https://docs.spring.io/spring-boot/reference/web/servlet.html)

## F7 Erro que ninguém tratou

- **Procure:** Exceção sem `ExceptionMapper`.
- **Serviço antigo:** 500 com uma página HTML do Liberty.
- **Spring MVC, sem ajuste:** 500 com o JSON do Spring Boot.
- **Apache CXF, sem ajuste:** 500 com o JSON do Spring Boot.
- **Ajuste medido:** Sem ajuste, de propósito: a página antiga mostrava classe e linha do código. Com a camada, sai 500 sem corpo.
- **Quem resolve no MVC (D04):** status 500 sem corpo; a página de erro do servidor antigo vira um desvio para a pessoa aceitar
- **Situação:** Testado. Fonte: Medição própria

## F8 `Accept` malformado, como `json`

- **Procure:** Consumidor antigo com cabeçalho errado.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 406.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada trata o `Accept` malformado como `*/*`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [Spring 7.1](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes)

## F9 Cabeçalho `Accept` nas respostas 406 e 415

- **Procure:** Nada a procurar: vale para todos.
- **Serviço antigo:** Não existe.
- **Spring MVC, sem ajuste:** Aparece.
- **Apache CXF, sem ajuste:** Igual: não existe.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada não devolve o cabeçalho
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F10 Cabeçalho `Allow` em 405, `OPTIONS` e em caminho que não existe

- **Procure:** Consumidor ou ferramenta que lê `Allow`.
- **Serviço antigo:** Lista todos os métodos da classe.
- **Spring MVC, sem ajuste:** Lista só os métodos daquele caminho. `OPTIONS` ganha dois cabeçalhos vazios.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Em sub-recurso, lista os métodos da aplicação toda, e não só os do sub-recurso.
- **Quem resolve no MVC (D02):** a camada monta o `Allow` como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F11 Texto padrão das validações

- **Procure:** Regra sem `message` próprio, em serviço que devolve o texto na resposta.
- **Serviço antigo:** `may not be null`, sempre em inglês.
- **Spring MVC, sem ajuste:** `must not be null`. Com `Accept-Language: pt-BR`, passa a `não deve ser nulo`.
- **Apache CXF, sem ajuste:** `must not be null`, sem tradução.
- **Ajuste medido:** `ValidationMessages.properties` com os textos antigos. No MVC, também `spring.web.locale` com `spring.web.locale-resolver=fixed`.
- **Quem resolve no MVC (D04):** textos do motor antigo em `ValidationMessages.properties`, da skill kraken-base-spring
- **Situação:** Testado. Fonte: Medição própria; [Boot, propriedades](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

## F12 `X-Powered-By` e `Content-Language`

- **Procure:** Nada a procurar: vale para todos.
- **Serviço antigo:** `Servlet/3.1` e `en-US`.
- **Spring MVC, sem ajuste:** Somem.
- **Apache CXF, sem ajuste:** Somem.
- **Ajuste medido:** `compatibilidade.idioma=en-US` devolve o `Content-Language`. O valor vem de uma resposta gravada. O `X-Powered-By` fica de fora: só revelava o servidor.
- **Quem resolve no MVC (D02):** `compatibilidade.idioma` devolve o `Content-Language`; o `X-Powered-By` só volta se alguém depender dele
- **Situação:** Testado. Fonte: Medição própria

## F13 Texto ao lado do status

- **Procure:** Consumidor que compara a linha `HTTP/1.1 200 OK` inteira.
- **Serviço antigo:** `200 OK`.
- **Spring MVC, sem ajuste:** `200`, sem o texto.
- **Apache CXF, sem ajuste:** `200`, sem o texto.
- **Ajuste medido:** Sem ajuste no Tomcat. O Jetty escreve `200 OK`, como o Liberty. Pela norma, quem chama deve ignorar esse texto.
- **Quem resolve no MVC (D02):** nada a fazer: pela norma, quem chama ignora o texto ao lado do status
- **Situação:** Testado. Fonte: [RFC 9112, seção 4](https://www.rfc-editor.org/rfc/rfc9112.html)

## F14 Tamanho do corpo

- **Procure:** Consumidor que lê o `Content-Length`, ou que não entende envio em pedaços.
- **Serviço antigo:** Até 32 KB, `Content-Length`. Daí em diante, em pedaços (`Transfer-Encoding: chunked`). O JSON escrito pelo Jackson do próprio WAR sai sempre em pedaços.
- **Spring MVC, sem ajuste:** Depende do retorno do método: texto sempre com `Content-Length`; download escrito aos poucos e JSON dentro de `ResponseEntity`, sempre em pedaços.
- **Apache CXF, sem ajuste:** Igual no JSON do Jackson. O resto não foi medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Só não volta o `Content-Length: 0` do 204 e do 304, que o Tomcat não manda.
- **Quem resolve no MVC (D02):** a camada informa o tamanho ou manda em pedaços, como o servidor antigo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F15 Conexão parada

- **Procure:** Consumidor ou balanceador que reaproveita conexões.
- **Serviço antigo:** Fecha em 30 s.
- **Spring MVC, sem ajuste:** Fecha em 60 s.
- **Apache CXF, sem ajuste:** Fecha em 60 s.
- **Ajuste medido:** `server.tomcat.keep-alive-timeout=30s`: voltou a fechar em 30 s. O Jetty já fecha em 30 s sem ajuste.
- **Quem resolve no MVC (D09):** `server.tomcat.keep-alive-timeout=30s`, já na base
- **Situação:** Testado. Fonte: [Liberty, `httpEndpoint`](https://openliberty.io/docs/latest/reference/config/httpEndpoint.html); [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## F16 Presença do Spring Security

- **Procure:** Migração que inclui o `spring-boot-starter-security`.
- **Serviço antigo:** Não se aplica.
- **Spring MVC, sem ajuste:** Mesmo liberando tudo, `;` e `%2F` no caminho viram 400, e 66 das 70 respostas ganham 6 cabeçalhos, entre eles `Cache-Control: no-store`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Incluir só se o serviço precisar, e ajustar o `StrictHttpFirewall` e os cabeçalhos.
- **Quem resolve no MVC (D08):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Firewall](https://docs.spring.io/spring-security/reference/servlet/exploits/firewall.html); [cabeçalhos](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html)

## F17 `Content-Disposition` que ninguém pediu

- **Procure:** `@PathParam` no fim do caminho com ponto, como `contrato.2026` ou `contrato.pdf`.
- **Serviço antigo:** Não existe.
- **Spring MVC, sem ajuste:** Aparece `inline;filename=f.txt`, uma proteção do Spring.
- **Apache CXF, sem ajuste:** Igual: não existe.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada não deixa o cabeçalho sair
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F18 `Accept` com charset ISO-8859-1

- **Procure:** Consumidor antigo que pede `application/json;charset=ISO-8859-1`.
- **Serviço antigo:** 200.
- **Spring MVC, sem ajuste:** 500.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada ignora o charset do `Accept`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F19 Caminho do campo no erro de validação

- **Procure:** Tratador que devolve `getPropertyPath()` na resposta.
- **Serviço antigo:** `criar.arg0.prazo`.
- **Spring MVC, sem ajuste:** Só o nome do campo: `prazo`.
- **Apache CXF, sem ajuste:** `criar.p.prazo`: o `arg0` vira o nome do parâmetro no código.
- **Ajuste medido:** MVC: `ErrosComoAntes.caminho(violacao)`, no tratador. CXF: compilar sem a opção `-parameters`, que o Spring Boot liga.
- **Quem resolve no MVC (D04):** `ErrosComoAntes.caminho(violacao)`, da camada, devolve o caminho antigo, com `arg0`
- **Quem resolve no CXF:** compilar sem `-parameters`
- **Situação:** Testado. Fonte: Medição própria

## F20 `Accept` vazio

- **Procure:** Consumidor que manda o cabeçalho sem valor.
- **Serviço antigo:** 406.
- **Spring MVC, sem ajuste:** 200: passa a aceitar.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `@ContratoLegado` já trata. Volta a responder 406.
- **Quem resolve no MVC (D02):** a camada recusa o `Accept` vazio, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F21 Tratador geral que pega os erros do framework

- **Procure:** `ExceptionMapper<Exception>` ou `<Throwable>`, comum em lib corporativa de erro.
- **Serviço antigo:** Recebe também 404, 405, 406 e 415, com a mensagem `HTTP 404 Not Found`.
- **Spring MVC, sem ajuste:** Recebe outras classes e outros textos, como `No static resource nada`. Parâmetro inválido passa de 404 para 500.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** No tratador, ler o erro com `ErrosComoAntes.status`, `mensagem` e `classe`.
- **Quem resolve no MVC (D04):** ler o erro com `ErrosComoAntes`, da camada
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F22 Erro que já leva a resposta pronta

- **Procure:** `throw new WebApplicationException(Response...entity(...).build())`, com um tratador geral no serviço.
- **Serviço antigo:** Com corpo e sem causa, sai a resposta pronta, e o tratador não roda. As filhas, como `BadRequestException`, passam pelo tratador.
- **Spring MVC, sem ajuste:** O tratador geral pega tudo: de 422 com o corpo do serviço para 500.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `throw new RespostaPronta(resposta)`. Para as filhas, acrescentar `.daClasse("BadRequestException")`.
- **Quem resolve no MVC (D04):** `throw new RespostaPronta(resposta)`, da camada; nas filhas, com `.daClasse(...)`
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [CXF 3.1.11, `ExceptionUtils`](https://github.com/apache/cxf/tree/cxf-3.1.11/rt/frontend/jaxrs)

## F23 Dois tratadores que servem para o mesmo erro

- **Procure:** Mais de um `ExceptionMapper`, um geral e um específico.
- **Serviço antigo:** Vale o do tipo mais próximo: 422.
- **Spring MVC, sem ajuste:** Em classes separadas, vale a primeira classe, mesmo que seja a geral: 500.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Sem a camada: `@Order` nas classes, com a geral por último (não testado).
- **Quem resolve no MVC (D04):** a camada escolhe o tratador do tipo mais próximo
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 4.4](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## F24 Erro dentro de outro erro

- **Procure:** `throw new IllegalStateException(erroDeNegocio)`, com tratador só para o erro de negócio.
- **Serviço antigo:** O tratador não roda: 500.
- **Spring MVC, sem ajuste:** O Spring olha a causa, e o tratador roda: 422.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D04):** a camada não olha a causa do erro
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F25 Erro de validação com tratador geral

- **Procure:** `@Valid`, `@NotNull` ou `@Min`, com `ExceptionMapper<Exception>` no serviço.
- **Serviço antigo:** 400 sem corpo na entrada e 500 sem corpo no retorno: o tratador geral não roda.
- **Spring MVC, sem ajuste:** O tratador geral roda, e a resposta ganha corpo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D04):** a camada responde sem corpo quando não há tratador de validação
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F26 `ETag` e `Last-Modified`

- **Procure:** Resposta com `.tag()` ou `.lastModified()`.
- **Serviço antigo:** Sempre 200 com o corpo, mesmo com `If-None-Match` igual.
- **Spring MVC, sem ajuste:** 304 sem corpo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Quem usava `evaluatePreconditions` está na F39.
- **Quem resolve no MVC (D02):** a camada não responde 304 sozinha
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F27 Resposta que grava cookie

- **Procure:** `Response.cookie(...)`.
- **Serviço antigo:** O servidor acrescenta `Cache-Control: no-cache="set-cookie, set-cookie2"` e `Expires` de 1994. O cookie leva `Version=1`.
- **Spring MVC, sem ajuste:** Só o cookie. Sem os dois, um intermediário pode guardar a resposta.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. O texto do `Set-Cookie` é escrito à mão, igual ao gravado.
- **Quem resolve no MVC (D02):** a camada acrescenta os dois cabeçalhos; o texto do `Set-Cookie` é escrito à mão
- **Quem resolve no CXF:** acrescentar os dois cabeçalhos em um filtro
- **Situação:** Testado. Fonte: [Código do Liberty, transporte HTTP](https://github.com/OpenLiberty/open-liberty/tree/gm-18.0.0.2/dev/com.ibm.ws.transport.http)

## F28 Método sem `@Produces`

- **Procure:** Nem a classe nem o método declaram o tipo.
- **Serviço antigo:** Texto e bytes: `application/octet-stream`. Número: `text/plain`. Classe com `@XmlRootElement`: XML. `Map`: 500.
- **Spring MVC, sem ajuste:** Texto: `text/plain;charset=UTF-8`. Número, classe e `Map`: JSON.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada escolhe o tipo como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F29 Cabeçalho de resposta com dois valores

- **Procure:** `.header("X-Dois", "1").header("X-Dois", "2")`.
- **Serviço antigo:** Uma linha: `X-Dois: 1,2`.
- **Spring MVC, sem ajuste:** Duas linhas.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata.
- **Quem resolve no MVC (D02):** a camada junta os valores em uma linha
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F30 Erro com objeto em rota de texto

- **Procure:** Tratador que devolve um objeto sem dizer o tipo, em rota com `@Produces(TEXT_PLAIN)`.
- **Serviço antigo:** 500 com o texto `No message body writer has been found...`.
- **Spring MVC, sem ajuste:** 422 com o objeto em JSON.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `@ContratoLegado` já trata. Se o tratador diz o tipo, sai 422 nos dois lados.
- **Quem resolve no MVC (D04):** a camada responde 500, como antes
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F31 Conexão depois de um erro

- **Procure:** Consumidor que reaproveita conexões.
- **Serviço antigo:** Fecha a conexão em todo status 400 ou maior (`Connection: Close`).
- **Spring MVC, sem ajuste:** Mantém aberta em 404 e 405, e fecha em 500.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Sem ajuste. Manter aberta é o padrão do HTTP 1.1.
- **Quem resolve no MVC (D09):** nada a fazer: manter a conexão aberta é o padrão do HTTP 1.1
- **Situação:** Testado. Fonte: Medição própria

## F32 Cabeçalho posto por filtro de resposta

- **Procure:** `ContainerResponseFilter` que acrescenta cabeçalho, como um número de correlação.
- **Serviço antigo:** Sai em toda resposta, também nas de erro.
- **Spring MVC, sem ajuste:** Como filtro comum, que mexe na resposta depois do método, o cabeçalho some nos erros e quando o método devolve `ResponseEntity` com corpo.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Estender `FiltroDeResposta`, da camada. Ele não roda quando ninguém tratou o erro, como antes.
- **Quem resolve no MVC (D08):** `FiltroDeResposta`, da camada
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JAX-RS, 6.2](https://jakarta.ee/specifications/restful-ws/4.0/jakarta-restful-ws-spec-4.0)

## F33 Senha conferida pelo servidor

- **Procure:** `security-constraint` no `web.xml`, `application-bnd` no `server.xml`, `@RolesAllowed`.
- **Serviço antigo:** O servidor barra antes da rota: 401 com `WWW-Authenticate: Basic`.
- **Spring MVC, sem ajuste:** Sem as regras, a API fica aberta. Com o Spring Security como ele vem, 23 de 115 respostas trocam de status, e as 115 ganham cabeçalhos.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** As peças da skill `kraken-seguranca`: o status ficou igual em 114 de 115.
- **Quem resolve no MVC (D08):** peças da skill kraken-seguranca, com uma linha para cada regra do `web.xml`
- **Situação:** Testado. Fonte: Medição própria

## F34 Papel e verbo trocado

- **Procure:** Regra do `web.xml` que cita verbo, como `DELETE`.
- **Serviço antigo:** A regra olha só o verbo da linha do pedido. Um `POST` com `X-HTTP-Method-Override: DELETE` passa e exclui.
- **Spring MVC, sem ajuste:** O cabeçalho não existe no Spring, e o `POST` cai em outra rota ou em 405.
- **Apache CXF, sem ajuste:** O verbo trocado continua valendo.
- **Ajuste medido:** Uma pessoa escolhe: `verboTrocadoPassa()` mantém e `verboTrocadoConfere()` fecha. A peça não sobe sem a escolha.
- **Quem resolve no MVC (D08):** `verboTrocadoPassa()` ou `verboTrocadoConfere()`, conforme a resposta da pessoa
- **Situação:** Testado. Fonte: Medição própria

## F35 Cookie de sessão do servidor

- **Procure:** Serviço com senha conferida pelo servidor, e consumidor que guarda cookies.
- **Serviço antigo:** Quem entra com senha recebe o cookie `LtpaToken2`, e depois entra só com ele.
- **Spring MVC, sem ajuste:** O cookie não existe: quem deixa de mandar a senha recebe 401.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Sem ajuste. Contar os pedidos com o cookie e sem `Authorization` antes da troca.
- **Quem resolve no MVC (D08):** nada a fazer: o cookie não existe no serviço novo, e isso é um desvio para a pessoa aceitar depois de contar quem usa
- **Situação:** Testado. Fonte: Medição própria

## F36 Servidor que aparece no `Location`

- **Procure:** `Response.created`, `UriInfo` e `Link` em qualquer rota.
- **Serviço antigo:** O nome e a porta do **primeiro** pedido depois que o serviço subiu, para todo consumidor, até reiniciar.
- **Spring MVC, sem ajuste:** O nome que cada consumidor chamou.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Sem ajuste. Na máquina de teste os dois são iguais: ver em produção qual nome aparece hoje e quem o usa.
- **Quem resolve no MVC (D02):** nada a fazer: o endereço passa a trazer o nome que o consumidor chamou. Escrever em `duvidas.md` a pergunta: qual nome aparece no `Location` em produção?
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F37 Endereço e cabeçalho montados pelas classes do JAX-RS

- **Procure:** `UriInfo`, `UriBuilder`, `Link`, `CacheControl`, `NewCookie`, `.language()`.
- **Serviço antigo:** Texto próprio: `private,no-transform,max-age=60`, `a=1;Version=1`, um `Link` por linha e o parâmetro trocado no mesmo lugar.
- **Spring MVC, sem ajuste:** As classes do Spring escrevem outra ordem, e um endereço que já tinha `%20` sai com `%2520`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `EnderecoDoPedido`, da camada, igual ao antigo em 1.500 pedidos sorteados. Nos outros cabeçalhos, o texto copiado da gravação.
- **Quem resolve no MVC (D02):** `EnderecoDoPedido`, da camada, no lugar do `UriInfo`; nos outros cabeçalhos, o texto copiado da gravação
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: Medição própria

## F38 Cabeçalhos da resposta com mais de 8 KB

- **Procure:** `Link` com a consulta inteira, cookies grandes ou um token no cabeçalho da resposta.
- **Serviço antigo:** 200 com 64 KB de cabeçalhos.
- **Spring MVC, sem ajuste:** 500 sem corpo. O método roda até o fim, e a falha acontece na hora de responder: o log mostra `HeadersTooLargeException`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `server.tomcat.max-http-response-header-size=64KB`.
- **Quem resolve no MVC (D02):** `server.tomcat.max-http-response-header-size=64KB`, já na base
- **Situação:** Testado. Fonte: [Tomcat 11](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html)

## F39 Condição do pedido conferida pelo código

- **Procure:** `Request.evaluatePreconditions`, com etiqueta, com data ou com as duas.
- **Serviço antigo:** Confere o `If-Match` primeiro e responde 412. Cada linha do cabeçalho vale como uma etiqueta só, mesmo com vírgula, e etiqueta sem aspas também vale.
- **Spring MVC, sem ajuste:** O `checkNotModified` não olha o `If-Match`, separa a lista e ignora etiqueta sem aspas. O `getIfNoneMatch` dá erro 500 sem as aspas.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `CondicaoDoPedido.conferir`, da camada.
- **Quem resolve no MVC (D02):** trocar por `CondicaoDoPedido.conferir`, da camada
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria
