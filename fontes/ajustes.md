# Quem resolve cada diferença

Uma linha para cada código de `diferencas.md`. O `fontes/Tabela.java` junta as duas tabelas e escreve as referências da skill `kraken-diferencas` e o bloco de sinais do `Inventario.java`.

- **Decisão** é a decisão do `design.md` que trata o código.
- **Célula vazia** quer dizer que uma pessoa ou o agente precisa olhar o código do serviço e escrever o que fazer. O `design.md` sai com `PREENCHER`.
- **"A camada"** é a camada de compatibilidade da skill `kraken-rotas-mvc`.
- **Casos que provam** vazio usa o texto padrão do `Espec.java`.

| Código | Decisão | No caminho MVC | No caminho CXF | Casos que provam |
|---|---|---|---|---|
| A1 | D05 | | | rodada de chamadas ao mesmo tempo |
| A2 | D04 | nada a fazer | o validador da skill kraken-rotas-cxf funciona com um objeto por chamada | PREENCHER: caso com corpo que viola uma regra |
| A3 | D03 | a camada usa a regra de nomes antiga | nada a fazer | casos `*-ok` das rotas com esse campo |
| A4 | D03 | a camada usa a regra de nomes antiga | nada a fazer | casos `*-ok` das rotas com esse campo |
| A5 | D02 | a camada não separa a lista na vírgula | nada a fazer | `*-v-virgula-*` |
| A6 | D02 | a camada só trata `true` como verdadeiro | nada a fazer | `*-v-um-*` |
| A7 | D04 | trocar pelas anotações de `jakarta.validation.constraints` e manter o texto antigo da mensagem | o mesmo | PREENCHER: caso com o campo vazio e caso com o campo ausente |
| A8 | D04 | apagar as anotações de validação que o motor antigo ignorava: a camada valida o que encontra | não registrar o validador no CXF | PREENCHER: caso com valor que a regra proibiria e que hoje é aceito |
| A9 | D02 | a camada usa o mesmo valor que o motor antigo quando o parâmetro se repete | nada a fazer | `*-v-repetido-*` |
| A10 | D03 | `compatibilidade.json=liberty` se o JSON vinha do servidor; se vinha do `JacksonJaxbJsonProvider`, o ajuste do `references/jackson-3.md` da skill kraken-json | provider de JSON que lê as anotações de XML | casos `*-ok` das rotas com essa classe |
| A11 | D03 | `compatibilidade.json=liberty` ignora as anotações do Jackson, como antes | JSON sem as anotações do Jackson, na configuração da skill kraken-rotas-cxf | casos `*-ok` das rotas com essa classe |
| A12 | D02 | `@Formulario`, da camada, no lugar do `@RequestParam` | nada a fazer | PREENCHER: caso com o campo só na URL e caso com o campo nos dois lugares |
| A13 | D02 | a camada usa o último cookie repetido | nada a fazer | PREENCHER: caso com o cabeçalho `Cookie: a=1; a=2` |
| A14 | D02 | a camada não corta o download | nada a fazer se o download continua com `StreamingOutput` | PREENCHER: caso com o maior arquivo que o serviço devolve |
| B1 | D03 | a camada escreve a data em milissegundos | configuração de JSON da skill kraken-rotas-cxf | casos `*-ok` das rotas com esse campo |
| B2 | D03 | a camada escreve a data como objeto; se o serviço registrava o `JavaTimeModule`, `compatibilidade.modulo-de-datas=true` | configuração de JSON da skill kraken-rotas-cxf | casos `*-ok` das rotas com esse campo |
| B3 | D03 | a camada usa o nome da constante | nada a fazer | casos `*-ok` das rotas com esse campo |
| B4 | D03 | a camada mantém a ordem de declaração | nada a fazer | casos `*-ok`, com `--estrito` |
| B5 | D03 | `compatibilidade.json=liberty` se o JSON vinha do servidor, ou a versão do Jackson que vinha no WAR | nulos ligados ou desligados na configuração de JSON | PREENCHER: caso com um campo nulo na resposta |
| B6 | D03 | `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário |  | PREENCHER: caso com esse campo na resposta |
| B7 | D03 | a camada escreve `pt_BR`; com o JSON do servidor, trocar o campo por um tipo próprio | configuração de JSON da skill kraken-rotas-cxf | casos `*-ok` das rotas com esse campo |
| B8 | D03 | cada opção do `ObjectMapper` antigo em um `JsonMapperBuilderCustomizer`, com a tabela do `references/jackson-3.md` da skill kraken-json | o mesmo mapper no provider de JSON do CXF, com o pacote `jakarta` | casos `*-ok` de todas as rotas com corpo |
| B9 | D03 | `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário | configuração de JSON da skill kraken-rotas-cxf | casos `*-ok` das rotas com esse campo |
| B10 | D03 | nada a fazer: a camada escreve o emoji como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso `*-ok` de uma rota que devolve texto digitado por pessoa, com emoji |
| C1 | D03 | a camada recusa o campo desconhecido com o status antigo | nada a fazer | `*-v-campo-desconhecido` |
| C2 | D04 | a camada entrega o erro ao tratador do serviço, como antes; sem tratador, sai o status antigo sem corpo | nada a fazer | `*-v-json-quebrado`, `*-v-tipo-*` |
| C3 | D03 | a camada aceita nulo em primitivo | nada a fazer | `*-v-nulo-*` |
| C4 | D03 | a camada ignora o texto depois do JSON | configuração de JSON da skill kraken-rotas-cxf | `*-v-texto-depois` |
| C5 | D02 | a camada trata o corpo vazio como o motor antigo | configuração de JSON da skill kraken-rotas-cxf | `*-v-corpo-vazio` |
| C6 | D02 | a camada entrega nulo ao método | nada a fazer | `*-v-corpo-nulo` |
| C7 | D03 | a camada ignora o charset declarado, como antes | nada a fazer | `*-v-outro-charset` |
| C8 | D03 | a camada aceita o construtor de texto | nada a fazer | casos `*-ok` das rotas com esse campo |
| C9 | D02 | `server.tomcat.max-http-form-post-size=-1`, já na base | o mesmo | `*-v-formulario-grande` |
| C10 | D02 | a camada trata o tipo malformado como JSON | nada a fazer | `*-v-tipo-malformado` |
| C11 | D02 | a camada entrega texto vazio | nada a fazer | `*-v-corpo-vazio` |
| C12 | D04 | a camada responde 400 em texto, como antes | nada a fazer | PREENCHER: caso com XML quebrado |
| C13 | D03 | `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-lido-*` |
| C14 | D02 | nada a fazer: o pedido está fora da norma, e a mudança vira um desvio para a pessoa aceitar | nada a fazer | nenhum, a não ser que o log de acesso mostre upload sem `boundary` |
| C15 | D02 | `subRecurso = true` no `@ContratoLegado` do controller da classe filha, e uma dúvida para a pessoa: hoje o consumidor recebe 204 sem nada ter sido feito | nada a fazer | `*-v-json-quebrado` da rota |
| C16 | D02 | limites do multipart no `application.properties`, já na base; se o `server.xml` ou o código tinham um limite, o mesmo número | `server.tomcat.max-part-count` e `max-part-header-size` altos, já na base | `*-v-upload-grande`, `GERAL-v-muitas-partes`, `GERAL-v-nome-longo` |
| C17 | D02 | `server.tomcat.max-swallow-size=-1`, já na base | o mesmo | não se prova na comparação |
| C18 | D02 | `server.tomcat.max-parameter-count=10000`, já na base | o mesmo | `GERAL-v-muitos-parametros` |
| C19 | D04 | a camada obedece à codificação escrita no documento, como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-xml-iso` |
| C20 | D02 | `spring.mvc.formcontent.filter.enabled=false`, já na base; a camada entrega o corpo inteiro | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-tipo-form` |
| C21 | D03 | `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-lido-*` |
| D1 | D02 | a camada não obriga parâmetro e aplica o padrão antigo | nada a fazer | `*-v-sem-*` |
| D2 | D02 | a camada devolve o status antigo para valor que não converte | nada a fazer | `*-v-invalido-*` |
| D3 | D02 | a camada lê número vazio como antes | nada a fazer | `*-v-vazio-*` |
| D4 | D02 | a camada converte o enum como antes | nada a fazer | `*-v-caixa-*`, `*-v-invalido-*` |
| D5 | D02 | a camada acha o `fromString`, o `valueOf` ou o construtor | nada a fazer | casos `*-ok` das rotas com esse parâmetro |
| D6 | D02 | a camada tenta `fromString` antes de `valueOf` | nada a fazer | `*-v-caixa-*`, `*-v-invalido-*` |
| D7 | D02 | a camada lê o cabeçalho `Cookie` como antes | nada a fazer | `*-v-aspas-*` |
| D8 | D02 | a camada recusa espaço e hexadecimal, como antes | nada a fazer | `*-v-espaco-*`, `*-v-hexa-*` |
| D9 | D02 | a camada mantém o texto vazio e não aplica o padrão | nada a fazer | `*-v-vazio-*` |
| D10 | D02 | a camada converte como antes | nada a fazer | `*-v-vazio-*`, `*-v-invalido-*` |
| D11 | D02 | a camada responde 500 sem corpo, como antes | nada a fazer | `*-v-sem-*` |
| D12 | D02 | `@Formulario`, da camada | nada a fazer | PREENCHER: caso com formulário em ISO-8859-1, se alguém manda |
| D13 | D02 | trocar `getHeaderString` por `CabecalhoDoPedido.texto`, da camada | nada a fazer | `*-v-repetido-*` |
| D14 | D02 | a camada entrega o texto como veio | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com `%20` e com campo repetido no corpo |
| D15 | D02 | trocar por `CabecalhoDoPedido.idiomas`, `.formatos` ou `.idiomaDoServlet`, da camada | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com `Accept-Language: pt_BR` em um pedido que devolve mensagem |
| E1 | D02 | a camada aceita a barra no fim | nada a fazer | `GERAL-v-barra-final` |
| E2 | D02 | a camada aceita a barra dupla | nada a fazer | `GERAL-v-barra-dupla` |
| E3 | D02 | a camada configura o Tomcat | configuração do Tomcat da skill kraken-rotas-cxf | `*-v-barra-*` |
| E4 | D02 | a camada configura o Tomcat | configuração do Tomcat da skill kraken-rotas-cxf | `GERAL-v-caractere-cru` |
| E5 | D02 | `compatibilidade.tomcat-tolerante=true`, se alguém manda acento sem codificar | leitura tolerante do Tomcat | `GERAL-v-acento-cru` |
| E6 | D02 | `server.max-http-request-header-size=64KB`, já na base | o mesmo | `GERAL-v-cabecalho-grande`, `GERAL-v-endereco-grande` |
| E7 | D02 | nada a fazer: a chamada falha nos dois | o mesmo | `GERAL-v-porcento-solto` |
| E8 | D09 | `server.port` e `server.servlet.context-path` com os valores antigos | o mesmo, e `cxf.path` | todos os casos |
| E9 | D02 | a camada configura o Tomcat | configuração do Tomcat da skill kraken-rotas-cxf | PREENCHER: caso com `%5C` no caminho, se alguém manda |
| E10 | D09 | `compatibilidade.tomcat-tolerante=true`, se a DUVIDA-01 confirmar | leitura tolerante do Tomcat | resposta da DUVIDA-01 |
| E11 | D02 | nada a fazer: pedido fora da norma | o mesmo | não se prova: o pedido é inválido |
| E12 | D02 | a camada aceita o cabeçalho | propriedade da skill kraken-rotas-cxf | `GERAL-v-metodo-trocado` |
| E13 | D09 | `EnderecosDoServidor`, da skill kraken-operacao, se a DUVIDA-02 confirmar | o mesmo | `GERAL-v-raiz-do-servidor` |
| E14 | D09 | nada a fazer, ou o XML antigo guardado, conforme a DUVIDA-03 | o mesmo | `GERAL-v-wadl` |
| E15 | D02 | a camada responde 404 sem corpo; a página HTML do servidor antigo vira um desvio para a pessoa aceitar | a lista de serviços do CXF fica desligada | `GERAL-v-error`, `GERAL-v-services`, `GERAL-v-actuator` |
| E16 | D09 | `EnderecosDoServidor`, da skill kraken-operacao, com o corpo da gravação | o mesmo | |
| E17 | D02 | a camada não olha o `Content-Type` de um `GET` | nada a fazer | `*-v-sem-tipo`, casos `*-ok` dos `GET` |
| E18 | D02 | a camada aceita os atalhos | PREENCHER: medir no CXF novo, se alguém usa | PREENCHER: caso com `?_type=xml`, se o log de acesso mostrar |
| E19 | D08 | `HandlerInterceptor`, com `spring.web.resources.add-mappings=false`, já na base | nada a fazer | `GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado` |
| E20 | D02 | a camada escolhe a rota como antes; em empate total, `@Order` no método que a gravação mostra | nada a fazer | casos `*-ok` das rotas parecidas |
| E21 | D02 | a camada configura o Tomcat | configuração do Tomcat da skill kraken-rotas-cxf | PREENCHER: caso com `%E7` no endereço, se alguém manda |
| E22 | D02 | não levar a classe: o inventário mostra quais são | o mesmo | PREENCHER: chamada à rota fora da lista, que hoje dá 404, e caso com o erro que o tratador fora da lista pegaria |
| E23 | D06 | | | PREENCHER: chamada à rota da biblioteca, caso com o cabeçalho que o filtro dela põe e caso com o erro que o tratador dela pega |
| E24 | D08 | a camada entrega `getServletPath` e `getPathInfo` como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com um caminho que o filtro libera e caso com um que ele barra |
| E25 | D08 | a camada responde 404 como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | não se prova na comparação, a não ser com um caso escrito à mão |
| E26 | D08 | a camada lê os cookies como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com o cookie como o consumidor manda hoje |
| E27 | D02 | copiar os arquivos, menos `WEB-INF` e `META-INF`, para `src/main/resources/webapp`: a camada entrega como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `GERAL-v-arquivo-*` |
| E28 | D09 | `server.servlet.context-parameters.NOME` para o parâmetro; arquivo lido do classpath | o mesmo | casos `*-ok` das rotas que usam o valor ou o arquivo |
| E29 | D02 | nada a fazer: a chamada falha nos dois | o mesmo | não se prova, a não ser que alguém chame esse verbo |
| E30 | D08 | `spring.servlet.encoding.enabled=false`, já na base; a camada lê os parâmetros como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com acento no parâmetro que o código lê, e caso com o parâmetro sem `=` |
| E31 | D09 | a camada obedece aos mesmos cabeçalhos, menos ao `$WSRU` | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-proxy`, `GERAL-v-proxy` |
| E32 | D02 | a camada entrega à rota um pedido que responde como antes; peça o `HttpServletRequest` como parâmetro do método | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com o campo que a rota lê pelo `getParameter` |
| E33 | D08 | a camada lê o pedido pelos mesmos métodos; leve o embrulho do filtro como está | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso com o texto ou o cabeçalho que o filtro troca |
| E34 | D08 | peças `CabecalhoDoPedido`, `CorpoDoPedido` e `AntesDaEscolha`, da camada | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso em que a resposta mostra o que o filtro pôs ou leu |
| F1 | D02 | a camada responde 204 | nada a fazer | PREENCHER: caso que faz o método devolver nulo |
| F2 | D02 | a camada responde 204 | nada a fazer | casos `*-ok` da rota |
| F3 | D02 | a camada completa o endereço do `Location` | nada a fazer | casos `*-ok` da rota |
| F4 | D09 | `server.request.header.forwarded.strategy=none`, já na base; a camada obedece ao `X-Forwarded-Proto` | PREENCHER: a propriedade resolve o nome e a porta; o `https` precisa ser conferido com o caso | `*-v-proxy`, `GERAL-v-proxy` |
| F5 | D02 | a camada não acrescenta charset | nada a fazer | casos `*-ok` da rota |
| F6 | D04 | a camada entrega o erro ao tratador do serviço, como antes; sem tratador, responde sem corpo | nada a fazer | `GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado`, `*-v-accept-xml`, `*-v-tipo-texto` |
| F7 | D04 | status 500 sem corpo; a página de erro do servidor antigo vira um desvio para a pessoa aceitar | o mesmo | PREENCHER: caso que provoca o erro |
| F8 | D02 | a camada trata o `Accept` malformado como `*/*` | nada a fazer | `GERAL-v-accept-malformado` |
| F9 | D02 | a camada não devolve o cabeçalho | nada a fazer | `GERAL-v-accept-xml` |
| F10 | D02 | a camada monta o `Allow` como antes | nada a fazer | `GERAL-v-options`, `GERAL-v-metodo-errado` |
| F11 | D04 | textos do motor antigo em `ValidationMessages.properties`, da skill kraken-base-spring | o mesmo | PREENCHER: caso que viola cada regra com texto padrão |
| F12 | D02 | `compatibilidade.idioma` devolve o `Content-Language`; o `X-Powered-By` só volta se alguém depender dele | o mesmo | todos os casos |
| F13 | D02 | nada a fazer: pela norma, quem chama ignora o texto ao lado do status | o mesmo | não se prova |
| F14 | D02 | a camada informa o tamanho ou manda em pedaços, como o servidor antigo | nada a fazer | linha `transporte` nos pontos de atenção da comparação |
| F15 | D09 | `server.tomcat.keep-alive-timeout=30s`, já na base | o mesmo | não se prova na comparação |
| F16 | D08 | | | PREENCHER: caso sem credencial e caso sem o papel exigido |
| F17 | D02 | a camada não deixa o cabeçalho sair | nada a fazer | `*-v-ponto-*` |
| F18 | D02 | a camada ignora o charset do `Accept` | nada a fazer | `GERAL-v-accept-charset` |
| F19 | D04 | `ErrosComoAntes.caminho(violacao)`, da camada, devolve o caminho antigo, com `arg0` | compilar sem `-parameters` | PREENCHER: caso que viola uma regra em um campo do corpo |
| F20 | D02 | a camada recusa o `Accept` vazio, como antes | nada a fazer | PREENCHER: caso com `Accept` vazio, se alguém manda |
| F21 | D04 | ler o erro com `ErrosComoAntes`, da camada | nada a fazer | `GERAL-v-rota-inexistente`, `GERAL-v-metodo-errado`, `*-v-json-quebrado` |
| F22 | D04 | `throw new RespostaPronta(resposta)`, da camada; nas filhas, com `.daClasse(...)` | nada a fazer | PREENCHER: caso que provoca cada erro com resposta pronta |
| F23 | D04 | a camada escolhe o tratador do tipo mais próximo | nada a fazer | PREENCHER: caso que provoca cada erro com tratador |
| F24 | D04 | a camada não olha a causa do erro | nada a fazer | PREENCHER: caso que provoca o erro embrulhado |
| F25 | D04 | a camada responde sem corpo quando não há tratador de validação | nada a fazer | PREENCHER: caso que viola uma regra |
| F26 | D02 | a camada não responde 304 sozinha | nada a fazer | PREENCHER: caso com `If-None-Match` igual ao `ETag` gravado |
| F27 | D02 | a camada acrescenta os dois cabeçalhos; o texto do `Set-Cookie` é escrito à mão | acrescentar os dois cabeçalhos em um filtro | casos `*-ok` da rota que grava cookie |
| F28 | D02 | a camada escolhe o tipo como antes | nada a fazer | casos `*-ok` da rota |
| F29 | D02 | a camada junta os valores em uma linha | nada a fazer | casos `*-ok` da rota |
| F30 | D04 | a camada responde 500, como antes | nada a fazer | PREENCHER: caso que provoca o erro na rota de texto |
| F31 | D09 | nada a fazer: manter a conexão aberta é o padrão do HTTP 1.1 | o mesmo | não se prova |
| F32 | D08 | `FiltroDeResposta`, da camada | nada a fazer | `GERAL-v-rota-inexistente` e casos `*-ok` de todas as rotas |
| F33 | D08 | peças da skill kraken-seguranca, com uma linha para cada regra do `web.xml` | o mesmo | PREENCHER: em uma rota protegida, casos com usuário certo, sem o papel, com senha errada e sem senha |
| F34 | D08 | `verboTrocadoPassa()` ou `verboTrocadoConfere()`, conforme a resposta da pessoa | o mesmo | PREENCHER: caso com `X-HTTP-Method-Override` em rota com regra que cita verbo |
| F35 | D08 | nada a fazer: o cookie não existe no serviço novo, e isso é um desvio para a pessoa aceitar depois de contar quem usa | o mesmo | PREENCHER: caso com usuário e senha certos |
| F36 | D02 | nada a fazer: o endereço passa a trazer o nome que o consumidor chamou. Escrever em `duvidas.md` a pergunta: qual nome aparece no `Location` em produção? | nada a fazer | casos `*-ok` das rotas com `Location` ou `Link` |
| F37 | D02 | `EnderecoDoPedido`, da camada, no lugar do `UriInfo`; nos outros cabeçalhos, o texto copiado da gravação | nada a fazer | casos `*-ok` das rotas com esses cabeçalhos |
| F38 | D02 | `server.tomcat.max-http-response-header-size=64KB`, já na base | o mesmo | não se prova na comparação, a não ser em rota que devolve a consulta no `Link` |
| F39 | D02 | trocar por `CondicaoDoPedido.conferir`, da camada | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: casos com `If-Match` e com `If-None-Match`, iguais e diferentes do valor de agora |
| F40 | D04 | a camada escreve o mesmo corpo | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso que o filtro ou o servlet barra |
| F41 | D04 | `ErrorPageRegistrar` com as mesmas páginas, que ficam em `src/main/resources/webapp` | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso que provoca cada página |
| F42 | D02 | a camada completa o endereço | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso que provoca o redirecionamento |
| F43 | D02 | a camada escreve o tipo e o charset como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | casos `*-ok` do servlet e caso que o filtro responde |
| F44 | D02 | a camada escreve o cookie como antes | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso que grava o cookie |
| F45 | D02 | receber `HttpServletResponse` como parâmetro do método; a camada segue a regra antiga | PREENCHER: conferir com o caso, porque não foi medido neste caminho | casos `*-ok` da rota e caso com o erro que ela trata |
| F46 | D09 | `server.servlet.session.cookie.path=/`, `server.servlet.session.tracking-modes=cookie` e, se o `web.xml` diz o tempo, `server.servlet.session.timeout` | o mesmo | PREENCHER: caso que cria a sessão |
| F47 | D08 | `FiltroDeResposta`, da camada: `trocar` para corpo e tipo, `aoResponder` para status e cabeçalho | PREENCHER: conferir com o caso, porque não foi medido neste caminho | casos `*-ok` de todas as rotas, `GERAL-v-rota-inexistente` e `GERAL-v-metodo-errado` |
| G1 | D10 | `FormatosComoAntes.moeda(idioma)`, da skill kraken-java25 | o mesmo | PREENCHER: caso com valor em reais na resposta |
| G2 | D10 | `FormatosComoAntes`, da skill kraken-java25, com o método que tem o nome da chamada antiga | o mesmo | PREENCHER: caso com essa data na resposta |
| G3 | D10 | charset escrito no código, igual ao do Ambiente da gravação | o mesmo | PREENCHER: caso com acento |
| G4 | D10 | nada a fazer para valor de dinheiro comum; valor acima de 10 milhões pede um caso | o mesmo | PREENCHER: caso com o maior valor que o serviço devolve |
| G5 | D10 | `StrictMath` no lugar de `Math`, e o mesmo arredondamento | o mesmo | PREENCHER: caso com a conta e o valor gravado |
| G6 | D10 | | | PREENCHER: caso com divisão exata e valor grande |
| G7 | D10 | | | PREENCHER: caso com data entre novembro e fevereiro |
| G8 | D06 | dependências `jakarta` da skill kraken-base-spring | o mesmo | `mvn package` termina sem erro |
| G9 | D06 | | | PREENCHER: caso que passa por essa biblioteca |
| G10 | D10 | | | fora do contrato: lista de suítes que o balanceador e os vizinhos aceitam |
| G11 | D09 | `jvm.options` revisto com a skill kraken-operacao | o mesmo | o serviço sobe com as opções novas |
| G12 | D10 | `FormatosComoAntes.dataComoToString()`, da skill kraken-java25 | o mesmo | PREENCHER: caso com esse texto na resposta |
| G13 | D10 | | | fora do contrato: a versão do Java 8 em Ambiente da gravação e o log de TLS do balanceador |
| G14 | D10 | opção `-XX:-ShowCodeDetailsInExceptionMessages`, da skill kraken-operacao; nos outros erros, o texto da gravação no tratador | o mesmo | PREENCHER: caso que provoca cada erro cujo texto vai na resposta |
| G15 | D10 | a troca está na skill kraken-java25, código G15 | o mesmo | PREENCHER: caso com palavra acentuada no campo que a expressão olha |
| G16 | D10 | `FormatosComoAntes.numero`, da skill kraken-java25 | o mesmo | PREENCHER: caso em que a conta divide por zero, se existe |
| G17 | D10 | se a gravação mostra o erro, conferir o texto antes de ler | o mesmo | PREENCHER: caso com a data em um formato que hoje dá erro |
| G18 | D07 | escrever o cabeçalho `Accept` antigo na chamada | o mesmo | comparação com o espião, que mostra o pedido que sai |
| G19 | D10 | escrever no código o tipo que a gravação mostra | o mesmo | PREENCHER: caso com um arquivo de cada extensão que a rota devolve |
| G20 | D10 | propriedade `{http://xml.apache.org/xslt}indent-amount` com `0`; no Java da IBM, tirar também a quebra depois da declaração e a do fim | o mesmo | PREENCHER: caso que mostra o XML, ou o pedido que sai para o outro sistema |
| G21 | D10 | lista fixa das chaves, na ordem da gravação | o mesmo | casos `*-ok` da rota que devolve a lista |
| G22 | D10 | opção `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1`, se a gravação mostra o texto torto | o mesmo | PREENCHER: caso que devolve uma mensagem com acento |
| G23 | D10 | `documento.setXmlStandalone(true)` antes do `transform`, ou `writeStartDocument("UTF-8", "1.0")` | o mesmo | PREENCHER: caso que mostra o XML, ou o pedido que sai para o outro sistema |
| G24 | D10 | manter o mesmo leitor de base64; no lugar do `BASE64Decoder`, `Base64ComoAntes`, da skill kraken-java25; charset escrito no código | o mesmo | PREENCHER: casos com token inventado: um que muda cada campo, um sem cada campo que pode faltar, um com acento, um cortado e um ilegível; se o token segue para outro sistema, a chamada no espião, com `-v-vizinho-401` |
| H1 | D05 | | | rodada de chamadas ao mesmo tempo |
| H2 | D05 | | | rodada de chamadas ao mesmo tempo |
| H3 | D05 | trava com `ReentrantLock` nos métodos que mudam estado | o mesmo | rodada de chamadas ao mesmo tempo; PREENCHER: caso de regra que conta ou numera |
| H4 | D05 | `@Transactional` na classe | o mesmo | PREENCHER: caso que grava, força o erro e lê de novo |
| H5 | D05 | `@Transactional` também na classe base | o mesmo | PREENCHER: caso que grava pelo método herdado, força o erro e lê de novo |
| H6 | D07 | | | PREENCHER: caso que grava pela conexão direta, força o erro e lê de novo |
| H7 | D05 | `@EjbAntigo` e `EjbException`, da skill kraken-integracoes, se o código trata `EJBException` ou se a gravação do erro mostra 500 | o mesmo | PREENCHER: caso que força a exceção dentro do EJB |
| H8 | D05 | nada a fazer: não ligar `rollbackFor` nem `ALL_EXCEPTIONS` | o mesmo | PREENCHER: caso que lança a exceção verificada e lê de novo |
| H9 | D07 | | | PREENCHER: como o isolamento é conferido (application.properties e teste de integração) |
| H10 | D07 | | | rodada de chamadas ao mesmo tempo; PREENCHER: tempo com o mesmo número de conexões |
| H11 | D07 | valor em `application.properties`, lido com `@Value` ou `@ConfigurationProperties` | o mesmo | todos os casos: o serviço sobe e responde |
| H12 | D05 | `@Lazy` na classe e em quem a recebe | o mesmo | PREENCHER: subir o serviço novo com o sistema chamado fora do ar |
| H13 | D07 | manter o EclipseLink, com a peça `assets/eclipselink` da skill kraken-integracoes | o mesmo | casos `*-ok` das rotas que leem do banco, e um com coluna `CHAR` |
| H14 | D05 | `@Aspect` com `@Around`, da skill kraken-integracoes | o mesmo | casos `*-ok` das rotas que passam pelo interceptador |
| H15 | D07 | `AlvoComoAntes`, da camada, no lugar do `WebTarget` | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso gravado com o espião em que o valor do endereço tem espaço, acento e `%` |
| H16 | D07 | `ClienteComoAntes` e `ConexaoComoAntes`, da camada | PREENCHER: conferir com o caso, porque não foi medido neste caminho | PREENCHER: caso gravado com o espião para cada chamada a outro sistema, com e sem corpo |
| H17 | D07 | `ClienteComoAntes`, da camada: `retrieve()` no lugar do objeto pronto e `repassar` no lugar do `Response` | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-vizinho-404` e `*-v-vizinho-500`, com o espião |
| H18 | D07 | `ClienteComoAntes`, da camada | PREENCHER: conferir com o caso, porque não foi medido neste caminho | `*-v-vizinho-vazio`, com o espião |
| H19 | D07 | a camada desliga a repetição na subida | opção `-Dsun.net.http.retryPost=false` na subida | fora do contrato: conferir que a opção aparece na subida, porque o caso gravado não derruba a conexão |
