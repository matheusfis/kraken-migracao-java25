# Do sintoma para a causa

O código entre parênteses é a linha da tabela na skill `kraken-diferencas`.

## Aparece em quase todos os casos

| O que o relatório mostra | Causa provável | Onde corrigir |
|---|---|---|
| Tudo responde 404 | Endereço base ou `@ApplicationPath` diferente (E8), ou controller fora do pacote da classe principal | `server.servlet.context-path` e `@RequestMapping` |
| Tudo responde 401 ou 403, ou aparecem cabeçalhos `X-Frame-Options` e `X-Content-Type-Options` | Spring Security entrou sem ser pedido (F16) | Tire a dependência, ou siga a decisão D08 com a skill `kraken-seguranca` |
| Todas as rotas protegidas com `cabecalho:set-cookie`, `expires` e `cache-control` diferentes | O Liberty mandava o cookie `LtpaToken2` a quem entrava com senha (F35) | `kraken-seguranca` repete os dois cabeçalhos. O cookie não volta: é um desvio, que uma pessoa aceita |
| `cabecalho:content-language` a menos ou com outro valor | O Liberty manda o idioma em toda resposta (F12) | Camada de compatibilidade |
| Cabeçalho do serviço (correlação, versão) a menos | Um filtro não foi portado, ou é filtro comum e não roda nos erros nem em `ResponseEntity` (F32) | `FiltroDeResposta`, em `kraken-rotas-mvc` |
| Cabeçalho, rota ou texto de erro a menos, e nada no código do serviço antigo mostra de onde vinha | O Liberty usava sozinho uma classe que mora em uma biblioteca (E23). O inventário mostra o jar | D06, com a skill `kraken-libs` |
| `/`, `/health` e outros endereços de fora da aplicação respondem com o corpo de erro do serviço | O tratador de erros vale para tudo | `@RestControllerAdvice(annotations = ContratoLegado.class)`, em `kraken-rotas-mvc` |
| `500` com `Ambiguous handler methods` no log | Dois métodos servem para o mesmo pedido (E20) | `@Order(1)` no método que a gravação mostra |
| Campo com outro nome, como `iOF` e `iof` | Regra de nomes do Jackson (A3, A4) | `kraken-json` |

## No corpo

| O que o relatório mostra | Causa provável | Onde corrigir |
|---|---|---|
| Campo a mais com `null`, ou campo a menos que era `null` | Regra de nulos trocada (B5) | `kraken-json`, conforme o `motorJson` do inventário |
| Número grande virou texto de data, ou texto virou número grande | Datas (B1) | `kraken-json` |
| `{"year":2027,"month":...}` virou `"2027-01-15"` | `java.time` sem módulo de datas (B2) | `kraken-json` |
| `[2027,1,15]` virou `"2027-01-15"`, ou o contrário | O serviço antigo registrava o módulo de datas (B2) | `compatibilidade.modulo-de-datas`, em `kraken-json` |
| `+0000` virou `+00:00` no fim da data, ou o contrário | `compatibilidade.json` com outra versão do Jackson (B9) | A versão que está em `propriedadeDoJson`, no inventário |
| `Locale` ou `TimeZone` virou texto | O JSON do servidor escrevia um objeto (B7) | `kraken-rotas-mvc`, casos especiais |
| Download menor que o antigo, com status 200 | Resposta longa cortada aos 30 segundos (A14) | Falta `@ContratoLegado` no controller |
| Campo de formulário com o valor que estava no endereço | `@RequestParam` no lugar de `@Formulario` (A12) | `kraken-rotas-mvc` |
| Enum com outro texto | `toString` no lugar do nome (B3) | `kraken-json` |
| Campo sumiu, ou apareceu com outro nome, só em algumas classes | Anotação que o motor antigo ignorava passou a valer | `kraken-json`, anotações |
| `1000.0` virou `1000.00`, ou `1.0E10` | `double` e `BigDecimal` (G4) | `kraken-java25` |
| Moeda com outro espaço ou outro sinal | Dados de idioma do Java novo (G1) | `kraken-java25` |
| Data com hora diferente em uma ou duas horas | Fuso ou horário de verão (G7), ou o serviço novo subiu com outro `TZ` | `kraken-java25` e `Ambiente da gravação` |
| Acento quebrado | Texto convertido sem dizer o charset (G3), ou charset da resposta (F5) | `kraken-java25` |
| Texto com espaços no fim, número com outra quantidade de casas (`2.5` e `2.500`) ou versão que começa em 0 | O motor de JPA trocou de EclipseLink para Hibernate (H13) | `references/jpa.md`, em `kraken-integracoes` |
| XML virou erro 500, com `JAXBException` no log | A biblioteca `jaxb-runtime` vinha junto com outra | Declare `org.glassfish.jaxb:jaxb-runtime` |
| `Location` ou link com `%2520`, `%2F` ou parâmetros em outra ordem | O código montava o endereço com `UriBuilder` (F37) | `EnderecoDoPedido`, em `kraken-rotas-mvc` |
| `Location` com outro nome de servidor | O antigo repete o nome da primeira chamada depois que sobe (F36), ou falta `server.request.header.forwarded.strategy=none`, e o Spring Boot usa o `X-Forwarded-Host` (F4) | D02, no `design.md`, ou o `application.properties` da skill `kraken-base-spring` |
| `1,2` virou `1` nos casos `-v-repetido-`, no corpo ou em um cabeçalho devolvido | O código lia o cabeçalho com `getHeaderString`, que junta as linhas repetidas (D13) | `CabecalhoDoPedido`, em `kraken-rotas-mvc` |
| Texto da validação diferente | Mensagem padrão nova (F11) | `ValidationMessages.properties`, em `kraken-base-spring` |
| JSON do Spring (`timestamp`, `status`, `error`, `path`) no lugar de corpo vazio | Página de erro do Spring Boot (F6) | Camada de compatibilidade, ou erro lançado fora dela |
| Página HTML do servidor antigo, e o novo vem vazio | Erro que ninguém tratava (F7) | Não recrie a página. Leve para a pessoa aceitar |
| `Content-Length` virou `chunked`, ou o contrário, nos pontos de atenção | Quem escreveu o corpo não foi a camada (F14), ou `compatibilidade.json` não é a linha de `propriedadeDoJson`, no inventário | `kraken-rotas-mvc` e `kraken-json` |
| Cabeçalho do serviço a mais, que o antigo nunca mandou | O filtro põe o cabeçalho depois do `doFilter`. No Liberty a resposta já tinha saído, e ele se perdia. A camada repete isso nas rotas dela | Apague a linha que põe o cabeçalho |

## No status

| O que o relatório mostra | Causa provável | Onde corrigir |
|---|---|---|
| `404` virou `400` em parâmetro inválido | Conversão do Spring (D2) | Falta `@ContratoLegado` na classe, ou o parâmetro foi lido à mão |
| `200` virou `400` em parâmetro ausente ou vazio | Parâmetro obrigatório no Spring (D1, D3) | O mesmo |
| `204` virou `200` | Retorno nulo ou `void` (F1, F2) | O mesmo |
| `200` virou `415` em `GET` | `consumes` na classe (E17) | O mesmo |
| `500` virou `400` em JSON quebrado ou com campo a mais | Erro de leitura do corpo (C1, C2) | `kraken-json` e o tratador de erros |
| `200` virou `500`, ou o contrário, com campo vazio, número entre aspas ou data em texto no pedido | `compatibilidade.json` com outra versão do Jackson (C13, C21) | A versão que está em `propriedadeDoJson`, no inventário |
| `400` virou `200` | A validação não rodou: falta `@Valid`, ou a regra veio do pacote errado (A7) | `kraken-rotas-mvc` |
| `200` virou `400` só com validação | A validação estava desligada no servidor antigo (A8) | Decisão D04 |
| `500` virou `200` ou `422` | A exceção saía embrulhada do EJB, e agora chega inteira ao tratador (H7) | `kraken-integracoes` |
| `204` virou `400` ou `500` em JSON inválido | Rota aberta por outra classe: o motor antigo desistia sem avisar (C15) | `subRecurso = true` no `@ContratoLegado` |
| `401` no lugar de `404` ou `405`, ou o contrário | Regra do `web.xml` com endereço ou verbo diferente do antigo (F33) | `kraken-seguranca`, uma linha por regra |
| `403` com corpo no lugar de `403` vazio, ou o contrário | Quem barra mudou: o servidor (com texto) ou `@RolesAllowed` (sem corpo) | `kraken-seguranca` |
| `200` virou `413` em upload, ou a conexão cai no meio do envio | Limites do Tomcat: 1 MB, 50 partes, 512 bytes no cabeçalho da parte e 2 MB no pedido recusado (C16, C17) | `application.properties` da skill `kraken-base-spring` |
| `200` virou `400` ou `413` em pedido com centenas de campos | O Tomcat lê até 1.000 parâmetros (C18) | `server.tomcat.max-parameter-count`, na mesma `application.properties` |
| `200` virou `500` sem corpo, e o método rodou até o fim | Se o log mostra `HeadersTooLargeException`, a resposta tem mais de 8 KB de cabeçalhos (F38) | `server.tomcat.max-http-response-header-size`, na mesma `application.properties` |
| `405` ou `404` sem `Allow`, ou com outra lista | Lista de verbos da aplicação inteira (F10) | Valor de `@ContratoLegado` diferente entre as classes |

## Na rodada de chamadas ao mesmo tempo

| O que o relatório mostra | Causa provável | Onde corrigir |
|---|---|---|
| O caso passa sozinho e falha junto com outros | Dado da chamada guardado em campo de classe única (A1, H1, H2) | `kraken-integracoes` |
| O dado gravado antes de um erro continua no banco | A transação que o EJB abria não existe mais, ou o método é chamado de dentro da mesma classe (H4, H5) | `kraken-integracoes` |
| Contador ou sequência com número repetido | Um `@Singleton` do EJB atendia um por vez (H3) | `kraken-integracoes` |
| `500` só com muitas chamadas | Pool de conexões menor (H10), ou objeto que não aceita uso simultâneo, como `SimpleDateFormat` | `kraken-integracoes` |

## Nas chamadas a outros sistemas

| O que o relatório mostra | Causa provável | Onde corrigir |
|---|---|---|
| Cabeçalho a mais ou a menos | Cliente HTTP com outro padrão (`Accept`, `User-Agent`, `Accept-Encoding`) (H16) | `ClienteComoAntes`, em `kraken-integracoes` |
| Corpo com campo nulo a mais ou data em outro formato | O cliente usa outro JSON (H16) | Primeiro valor do `ClienteComoAntes.criar` |
| Endereço com `%2541`, `%20` no lugar de `+` ou `//` | O endereço foi para o `uri(...)` como texto (H15) | `AlvoComoAntes` e `uri(alvo.montar())` |
| Nos casos `-v-vizinho-`, 500 no lugar do status do outro sistema | Um `RestClient` comum lança outra exceção (H17) | `ClienteComoAntes`, com `retrieve()` ou `repassar` |
| `POST` mandado duas vezes | O Java repete quando a conexão cai (H19) | `-Dsun.net.http.retryPost=false` |
| Chamada a mais | Nova tentativa automática, ou o mesmo dado buscado duas vezes | Desligue a nova tentativa que não existia |
