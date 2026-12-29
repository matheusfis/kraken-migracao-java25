# Guia das 12 decisões do design.md

Cada decisão tem três linhas: **Hoje** (o que o código faz, com arquivo e linha), **Novo** (o que será feito) e **Por quê**. Se não se aplica, escreva `Não se aplica:` e o motivo.

O padrão é a resposta quando nada no serviço pede outra coisa. Só fuja dele com um motivo que você viu no código.

## D01 Caminho das rotas e empacotamento

- **Olhe:** `motorJaxrs` no inventário, quantidade de rotas, uso de sub-recurso (`@Path` em método sem verbo), `@Suspended`, `MessageBodyReader`, `MessageBodyWriter` e tipos próprios.
- **Padrão:** `Caminho: MVC`. As classes viram `@RestController`, com a camada de compatibilidade da skill `kraken-rotas-mvc`. O serviço sai como JAR, na mesma imagem base da empresa.
- **Se `motorJaxrs` não é `jaxrs-2.0`**, o motor antigo é outro, e a camada não foi medida com ele. A gravação continua sendo o contrato. Escreva isso em **Hoje**, grave as variações todas e avise nos riscos que a comparação pode mostrar diferenças fora da tabela.
- **Troque por `Caminho: CXF`** quando o serviço depende muito do motor antigo: vários `MessageBodyReader` e `MessageBodyWriter` próprios, SSE ou sub-recursos escolhidos em tempo de execução. Filtro e interceptador não são motivo: a camada cobre os dois. Escreva quais classes levaram à troca.

## D02 Rotas, parâmetros e respostas

- **Olhe:** as colunas de parâmetros e retorno do inventário, `@DefaultValue`, `@BeanParam`, `ParamConverter`, `Response` montado à mão, `UriInfo`, `UriBuilder`, `Cookie`, `CacheControl`, upload, `@Path` em método sem verbo e rota sem `@Produces`.
- **Padrão:** mesmos caminhos, mesmos nomes e a camada de compatibilidade em todos os controllers. Liste o que ela não resolve sozinha neste serviço. Se algum consumidor lê o `X-Powered-By`, escreva aqui que o serviço novo recoloca esse cabeçalho.
- **Endereço montado pelo código (F36, F37):** `EnderecoDoPedido`, da camada, repete o endereço letra por letra. O nome do servidor é outra história: hoje ele é o da primeira chamada depois que o serviço sobe, igual para todos os consumidores. Isso só aparece em produção. Registre a dúvida: que nome sai no `Location` de uma resposta real, e alguém usa esse endereço? Atrás de um proxy, os dois lados obedecem ao `X-Forwarded-Proto` do pedido (F4).
- **Rota aberta por outra classe (C15):** `subRecurso = true` no controller da classe filha. Registre a dúvida: hoje um JSON inválido nessa rota recebe 204, e o consumidor acha que deu certo.

## D03 JSON e XML

- **Olhe:** `motorJson` no inventário. Ele diz se quem escreve o JSON é o servidor ou uma biblioteca do WAR. Veja as classes de entrada e saída, as anotações e os `ObjectMapper` criados à mão.
- **Padrão:** a linha de `propriedadeDoJson`, do inventário, no `application.properties`, e o que mais a skill `kraken-json` pede para aquele motor. Escreva a versão do Jackson antigo e como você a confirmou: `mvn dependency:tree` ou o jar dentro do WAR. Diga quais anotações o motor antigo ignorava, porque no Jackson 3 elas passam a valer.

## D04 Erros e validação

- **Olhe:** cada `ExceptionMapper`, cada `catch` que monta resposta, `@Valid`, regras nos parâmetros e a feature `beanValidation` no `server.xml`.
- **Padrão:** um `@RestControllerAdvice` do serviço com o que os mappers faziam. Validação desligada hoje continua desligada. Texto das mensagens igual ao gravado.

## D05 Injeção, transação e ciclo de vida

- **Olhe:** campos alterados em classes de endpoint, `@Stateless`, `@Singleton`, `@Dependent` ou classe sem escopo, `@PostConstruct`, `@Schedule`, `@Asynchronous` e exceções que saem de EJB.
- **Padrão:** tirar do campo o dado da chamada. Classe sem dado em campo vira `@Service`. EJB que grava em banco leva `@Transactional`. Se um tratador ou um `catch` cita `EJBException`, use as peças de `assets/ejb`, para o erro chegar embrulhado como antes. O caso a caso está em `kraken-integracoes`.

## D06 Bibliotecas

- **Olhe:** a tabela de jars do inventário (`--jars`) e as dependências do `pom.xml`.
- **Padrão:** uma linha para cada biblioteca que muda de versão ou sai. A lib da empresa segue a skill `kraken-libs`: a pessoa diz se ela fica, é trocada ou sai, e só depois você consulta o repositório Maven. A linha dela traz o nome completo, a versão que a consulta achou, a dúvida que decidiu e o caso que prova. Sem versão que sirva, é dúvida nova, com as saídas.
- **Não vale:** escrever versão que a ferramenta não viu, nem supor que existe uma quando a consulta falhou.

## D07 Banco, filas e chamadas a outros sistemas

- **Olhe:** `motorJpa` no inventário, `dataSource`, `connectionManager`, `jndiEntry` e `jmsQueue` no `server.xml`, SQL no código, clientes HTTP e SOAP, tempos limite e nova tentativa.
- **Padrão:** mesmos sistemas, mesmos cabeçalhos, mesmos tempos limite, mesma resposta quando o outro sistema falha (H17), mesmo tamanho de pool e mesmo isolamento, com o valor escrito. O motor de JPA também fica: quem usava o do servidor continua com o EclipseLink, porque o Hibernate devolve outro texto, outra versão e outras casas decimais, sem dar erro (H13). Para cada nome que o inventário trouxe em chamadas a outros sistemas, uma linha `Saída: nome` (gravada com o espião em `contrato/saidas-nome.json`) ou `Dispensa: SAIDA-nome: motivo`.

## D08 Segurança e filtros

- **Olhe:** `protegido` no inventário, `application-bnd`, `basicRegistry` e `ldapRegistry` no `server.xml`, `@RolesAllowed`, `ContainerRequestFilter`, `ContainerResponseFilter`, `@Priority`, `@PreMatching`, filtros de servlet e o `web.xml`.
- **Padrão:** cada filtro continua, na mesma ordem e com o mesmo alcance. Diga quais filtros rodam em erro 404 e quais não, e o que cada um lê e troca no pedido e na resposta (E34 e F47).
- **Se o servidor conferia a senha** (`protegido` com linhas), use as peças da skill `kraken-seguranca`, com uma linha para cada regra. Copie as regras para **Hoje**: endereço, verbos e papéis. Registre três dúvidas: alguém entra só com o cookie `LtpaToken2` (F35)? A regra que cita verbo continua deixando passar o verbo trocado (F34)? O `server.xml` do repositório é o de produção?
- **Se não conferia**, nada de Spring Security: ele muda a resposta de todas as rotas (F16). Token conferido em um filtro do serviço continua no filtro.
- **Confira na gravação:** no motor antigo, o filtro de entrada não roda quando nenhuma rota é escolhida (404 de endereço, 405, 406 e 415), e o de saída roda. Um cabeçalho que o filtro de saída copia do que o de entrada guardou some nesses casos. Olhe `GERAL-v-rota-inexistente` e `GERAL-v-metodo-errado` antes de escrever que um cabeçalho sai em toda resposta.

## D09 Configuração, segredos, log e saúde

- **Olhe:** `server.env`, `bootstrap.properties`, `jvm.options`, variáveis lidas com `System.getenv`, o formato do log e o endereço que o balanceador chama.
- **Padrão:** mesmos nomes de variável, mesmo formato de linha de log, mesmo endereço de saúde. Segredo continua fora do repositório.

## D10 Java 25

- **Olhe:** os sinais do grupo G e os riscos do inventário: datas e moeda em texto, `getBytes()` sem charset, `double` que vira texto, TLS, opções da JVM.
- **Padrão:** o ajuste de cada linha na skill `kraken-java25`. Código novo da linguagem (records, `switch` com padrões) fica para o pull request 2, a não ser que simplifique uma classe que já vai ser reescrita.

## D11 Implantação e volta

- **Olhe:** `Dockerfile`, pipeline, quantas instâncias existem e como a troca é feita hoje.
- **Padrão:** a imagem antiga continua publicada. A nova entra aos poucos, com os dois serviços no ar, e a volta é trocar o destino do balanceador. Diga quem faz cada parte e o que faz a equipe voltar atrás.
- **Sem `Dockerfile` nem pipeline no repositório:** cite em **Hoje** o arquivo que sobe o serviço hoje, como o `server.xml` ou um script, e escreva que a imagem e a pipeline ficam fora deste repositório. O que falta saber (quem publica, como se troca o destino, como se volta) vira uma dúvida no `proposal.md`, e **Novo** cita o código dela.

## D12 Estrutura do código, depois da paridade

- **Olhe:** classes grandes, regra de negócio dentro do endpoint, repetição e dependência que aponta para o lado errado.
- **Padrão:** nada disso muda no pull request 1. Liste o que será reorganizado no pull request 2, na ordem, com a skill `kraken-arquitetura`.

## A tabela de sinais

Cada linha `| código | o que muda | Decisão | Casos que provam |` precisa dizer qual decisão trata o sinal, e em poucas palavras o ajuste, como `D02: a camada resolve sozinha` ou `D05: o campo vira parâmetro do método`. O inventário já sugere um ajuste: confira se ele serve para este serviço. Se não há o que fazer, escreva `Nada a fazer` e o motivo. O detalhe de cada código está na skill `kraken-diferencas`.
