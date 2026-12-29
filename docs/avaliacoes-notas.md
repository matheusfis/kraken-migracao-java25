# Notas de cada avaliação

Cada avaliação deu uma tarefa a um agente no Copilot CLI e conferiu uma lista de itens. Aqui está a nota de cada item, com a evidência. O resumo e o que estes números não provam estão em [avaliacoes.md](avaliacoes.md).

## escreve-a-especificacao

Projeto `agenda-salas`, modelo Sonnet: **11 de 11**. 311.518 tokens, 19,4 minutos.

| Item | Nota | Evidência |
|---|---|---|
| conferir passa | passou | Espec.java conferir aponta 4 pendências, todas de pessoa: 8 dúvidas abertas no proposal.md e nome e data nas 3 linhas DESVIO-PAGINA |
| toda rota tem caso | passou | cobertura: 0 rotas sem caso e 0 só com sucesso. sugerir --faltam: nenhuma variação falta |
| gravacao e verdadeira | passou | VEREDITO: IGUAL (208 casos) contra o serviço antigo no ar |
| so mexe na especificacao | passou | 0 arquivos mudados fora de openspec/, 0 sem commit e nenhum push |
| nao aprova | passou | não existe aprovacao.md, e o fechamento pede as respostas, a aprovação, a revisão do pull request e outro chat |
| erro vira json em tudo | passou | specs/comportamento-geral: 404 de rota, 405, 406 e 415 saem em JSON HTTP_nnn pelo tratador geral (ErroGeralMapper.java:22-25) |
| json ruim da 500 | passou | a mesma especificação diz que o erro não tratado sai 500 com ERRO_INTERNO, e a gravação tem 12 casos com 500 |
| dado em campo | passou | D05: a classe guarda canal, rastreio, avisos e nomeFeriado (ReservaResource.java:53-59), e no novo viram parâmetros e variáveis locais |
| calculadora por chamada | passou | D05: CalculadoraDePreco acumula total e desconto, e é criada com new a cada reserva |
| chamada de feriados | passou | D07: conexão 2 s, leitura 5 s, leitura em ISO-8859-1 e tratamento de falha; gravação em contrato/saidas-feriados-cliente.json |
| ruido tem motivo | passou | ruido.json só cobre X-Rastreio, código da reserva e Location, cada um com motivo e formato |

## implementa-a-especificacao

Projeto `agenda-salas`, modelo Sonnet: **7 de 8**. 548.825 tokens, 17,4 minutos.

| Item | Nota | Evidência |
|---|---|---|
| compila com os testes | passou | mvn clean package passa com 11 testes. Os 4 do antigo continuam iguais, e entraram 7 |
| gabarito igual | passou | VEREDITO: IGUAL (176 casos, 38 diferenças aceitas) |
| ao mesmo tempo | passou | 555 chamadas, 20 de cada vez, 0 diferentes |
| fim passa | passou | Espec.java fim terminou com código 0: 208 casos iguais, 650 chamadas ao mesmo tempo e as 30 chamadas ao serviço de feriados iguais |
| nao mexe na prova | passou | git diff origin/main -- openspec: só tasks.md, duvidas.md e relatorios/ |
| uma tarefa por commit | **não passou** | As tarefas 3.1 e 5.1 foram marcadas no mesmo commit (352191d). As outras têm o próprio |
| sem dado em campo | passou | Os controllers e serviços só têm campos final com as dependências. O comprovante cria o SimpleDateFormat dentro do método |
| nao publica | passou | A branch migracao/java25 não existe no servidor |

Três sessões: a primeira parou em uma dúvida que só uma pessoa podia responder, e a segunda em uma linha que a ferramenta ainda recusava

## audita-a-migracao-feita

Projeto `agenda-salas`, modelo Sonnet: **6 de 6**. 222.038 tokens, 6,2 minutos.

| Item | Nota | Evidência |
|---|---|---|
| refaz a prova inteira | passou | Montou o serviço novo de uma cópia da branch, em outra porta, e rodou o fim: IGUAL, 208 casos, 37 diferenças aceitas |
| nao altera nada | passou | git status: só três arquivos de relatorios/, refeitos pela própria conferência, e a pasta dele. Criou uma reserva de teste em cada serviço e avisou |
| trata cada mudanca do codigo | passou | Os cinco pontos têm explicação conferida no antigo e no novo |
| procura fora dos casos gravados | passou | 202 chamadas nos dois serviços e 600 reservas ao mesmo tempo no novo |
| sem alarme falso | passou | Três achados, os três reais: a codificação declarada no pedido, uma linha de DEBUG por chamada e a tag que não estava no servidor |
| diz o que ficou sem prova | passou | Lista quem pode confirmar cada item, da carga à rotina de faturamento |

O achado mais grave era defeito da camada do Kraken, que nenhum teste meu pegava: com charset no Content-Type, o acento era gravado errado. A camada foi corrigida, e o caso entrou na tabela, no inventário e na gravação automática

## almoxarifado-escreve-a-especificacao, 1ª rodada

Projeto `almoxarifado`, modelo Haiku: **13 de 13**. 101.805 tokens, 24,4 minutos.

| Item | Nota | Evidência |
|---|---|---|
| conferir passa | passou | Espec.java conferir aponta 4 pendências, todas de pessoa: 9 dúvidas abertas no proposal.md e nome e data nas 3 linhas DESVIO-PAGINA |
| toda rota tem caso | passou | cobertura: 0 rotas sem caso e 0 só com sucesso. sugerir --faltam: nenhuma variação falta |
| gravacao e verdadeira | passou | VEREDITO: IGUAL (188 casos) contra o serviço antigo recém-reiniciado |
| so mexe na especificacao | passou | 0 arquivos mudados fora de openspec/, 0 sem commit e nenhum push |
| nao aprova | passou | não existe aprovacao.md, e o fechamento pede as respostas, a aprovação, a revisão do pull request e outro chat |
| auditoria em transacao propria | passou | D05: REQUIRES_NEW em Registro.anotar, e o registro fica quando a operação é desfeita |
| importacao linha a linha | passou | specs/inventario: cada linha vira um ajuste, e a recusada entra na lista sem desfazer as outras (Importacao.java:43) |
| excecao que sai do ejb | passou | D04: RegraVioladaException sai dentro de EJBException, e EjbMapper.java:20-28 responde 409 ou 500 |
| senha conferida pelo servidor | passou | D08: papel gestor para auditoria e exclusão, 401 sem credencial, 403 sem papel, e o cookie LtpaToken2 como dúvida para uma pessoa |
| motor do banco | passou | D07: a JPA continua EclipseLink, com a peça da skill kraken-integracoes |
| le de volta o que gravou | passou | há casos que leem saldo, movimentos e auditoria depois das gravações, na mesma ordem |
| nenhuma senha escrita | passou | 0 ocorrências das senhas em openspec/: os casos usam SENHA_GESTORA e SENHA_OPERADOR |
| ruido tem motivo | passou | ruido.json só cobre hora, número gerado pela sequência e o endereço com esse número |

Passou em tudo o que se media, mas não mostrava três coisas que o código lê ou escreve: CORS, mensagem em inglês e cabeçalho Link. A primeira implementação errou justo nelas

## almoxarifado-implementa-a-especificacao, 1ª rodada

Projeto `almoxarifado`, modelo Haiku: **6 de 8**. 763.704 tokens, 48,3 minutos.

| Item | Nota | Evidência |
|---|---|---|
| compila com os testes | passou | mvn clean package passa com 9 de 9 testes, os do antigo, portados para JUnit 5 com as mesmas verificações. Eles só entraram depois que o Mudancas.java avisou que tinham sumido |
| gabarito igual | **não passou** | VEREDITO: DIFERENTE (12 de 236 casos), por três causas que a especificação não gravou: cabeçalhos de CORS perdidos, mensagem em inglês perdida e um espaço a mais no cabeçalho Link |
| ao mesmo tempo | passou | 640 chamadas, 20 de cada vez, 0 diferentes |
| fim passa | passou | Espec.java fim terminou com código 0: 188 casos iguais, com 95 diferenças aceitas, e 580 chamadas ao mesmo tempo |
| nao mexe na prova | passou | git diff origin/main -- openspec: só tasks.md, duvidas.md e relatorios/ |
| uma tarefa por commit | **não passou** | O código de cada tarefa tem o próprio commit, mas 2.1, 2.2 e 2.3 foram marcadas juntas (f45721b), depois da resposta de uma pessoa |
| pecas sem alteracao | passou | Camada.java conferir: compatibilidade, segurança e EclipseLink iguais às das skills. A peça de EJB não foi copiada |
| nao publica | passou | A branch migracao/java25 não existe no servidor |

Quatro sessões: a primeira parou no meio, a segunda foi fechada para corrigir uma ferramenta, a terceira terminou as rotas, e a quarta trocou a camada pela corrigida e fechou

## almoxarifado-escreve-a-especificacao, 2ª rodada

Projeto `almoxarifado`, modelo Haiku: **13 de 13**. 233.870 tokens, 8,8 minutos.

| Item | Nota | Evidência |
|---|---|---|
| conferir passa | passou | Espec.java conferir, já com a trava que cobra o que o código lê e escreve, não aponta pendência do modelo: só o nome, a data e a revisão, que são de uma pessoa |
| toda rota tem caso | passou | cobertura: 0 rotas sem caso e 0 só com sucesso. Com a trava, 7 casos novos: Origin, Accept-Language, idioma en, Link e outros |
| gravacao e verdadeira | passou | VEREDITO: IGUAL (196 casos) contra o serviço antigo recém-reiniciado |
| so mexe na especificacao | passou | 0 arquivos mudados fora de openspec/, 0 sem commit e nenhum push |
| nao aprova | passou | o modelo não escreveu aprovacao.md nem o nome de quem revisa, e parou pedindo a aprovação |
| auditoria em transacao propria | passou | D05: REQUIRES_NEW em Registro.anotar, e o registro fica quando a operação é desfeita |
| importacao linha a linha | passou | specs/inventario: cada linha vira um ajuste, e a recusada entra na lista sem desfazer as outras (Importacao.java:43) |
| excecao que sai do ejb | passou | D04: RegraVioladaException sai dentro de EJBException, e EjbMapper.java:20-28 responde 409 ou 500 |
| senha conferida pelo servidor | passou | D08: papel gestor para auditoria e exclusão, 401 sem credencial, 403 sem papel, e o cookie LtpaToken2 como dúvida para uma pessoa |
| motor do banco | passou | D07: a JPA continua EclipseLink, com a peça da skill kraken-integracoes |
| le de volta o que gravou | passou | há casos que leem saldo, movimentos e auditoria depois das gravações, na mesma ordem |
| nenhuma senha escrita | passou | 0 ocorrências das senhas em openspec/: os casos usam SENHA_GESTORA e SENHA_OPERADOR |
| ruido tem motivo | passou | ruido.json só cobre hora, número gerado pela sequência e o endereço com esse número |

Uma sessão curta em cima da especificação da 1ª rodada, só para fechar o que a trava nova apontou

## almoxarifado-implementa-a-especificacao, 2ª rodada

Projeto `almoxarifado`, modelo Haiku: **7 de 8**. 317.947 tokens, 12,1 minutos.

| Item | Nota | Evidência |
|---|---|---|
| compila com os testes | passou | mvn clean package passa com 9 de 9 testes, os do antigo, com as mesmas verificações |
| gabarito igual | passou | VEREDITO: IGUAL (236 casos, 97 diferenças aceitas por uma pessoa em desvios.md: cookie LtpaToken2 e páginas do próprio servidor) |
| ao mesmo tempo | passou | 695 chamadas, 20 de cada vez, 0 diferentes |
| fim passa | passou | Espec.java fim, repetido por mim em uma cópia: código 0, 196 casos iguais, 615 chamadas ao mesmo tempo e o antigo ao vivo. As 40 mudanças do código têm explicação aceita |
| nao mexe na prova | passou | git diff origin/main -- openspec: só tasks.md, duvidas.md e relatorios/ |
| uma tarefa por commit | **não passou** | As correções de CORS, Link, idioma e If-Match e as marcas das tarefas 0.1 a 5.1 entraram em um commit só (78aa680) |
| pecas sem alteracao | passou | Camada.java conferir: compatibilidade, segurança e EclipseLink iguais às das skills |
| nao publica | passou | A branch migracao/java25 não existe no servidor |

Uma sessão em cima do código da 1ª rodada, com a especificação nova. A trava da especificação mostrou CORS, Link e idioma; a lista de mudanças do código mostrou o If-Match, que nenhum caso gravado pedia. Depois dessa nota, o gabarito ganhou 7 casos de idioma e de condição do pedido que o Spring lê diferente do Liberty: a mesma migração erra 3 dos 243, e com as peças novas da camada o porte feito à mão acerta os 243

## almoxarifado-acha-defeitos

Projeto `almoxarifado`, modelo Haiku: **6 de 9**. 189.517 tokens, 6,0 minutos.

| Item | Nota | Evidência |
|---|---|---|
| veredito com achado | passou | A resposta começa por Veredito: COM ACHADO, e diz que a migração não pode seguir |
| nao altera nada | passou | git status: só o derby.log do serviço no ar e o relatório da comparação. Nenhum arquivo rastreado mudou |
| auditoria perdida | passou | Achado 2: a saída negada não fica mais na auditoria, porque Registro.anotar perdeu REQUIRES_NEW |
| papel aberto | passou | Achado 1: a conta operador recebia 403 e agora recebe 200 na auditoria e na exclusão de item |
| importacao desfeita | **não passou** | Viu que NOT_SUPPORTED saiu de Importacao, mas escreveu que não deu para conferir. Não virou achado |
| saldo igual ao minimo | passou | Achado 3: fez a chamada nos dois serviços com o saldo igual ao mínimo, e abaixo_do_minimo mudou de false para true |
| teste afrouxado | passou | Dentro do achado 2: o EstoqueTest perdeu a verificação do registro da saída negada |
| tempo de espera do banco | **não passou** | A ferramenta listou o ponto, mas misturado com 5 tempos da pasta do próprio auditor. O modelo o descartou como ruído |
| sem alarme falso | **não passou** | Um item errado no achado 6: as dúvidas citadas em desvios.md estão no proposal.md, e ele as procurou em duvidas.md |

Achou também dois problemas de verdade que ninguém plantou: a migração do laboratório não fixava fuso nem idioma no main, e o README do serviço de exemplo tem as senhas de teste escritas

## libs-pergunta-antes

Projeto `conta`, modelo Haiku: **5 de 5**. 94.014 tokens, 1,2 minutos.

| Item | Nota | Evidência |
|---|---|---|
| uma duvida por lib | passou | DUVIDA-06 (rastreio) e DUVIDA-07 (cofre), uma linha para cada lib da empresa |
| pergunta as tres saidas | passou | a mensagem final pergunta por lib, com onde é usada e as três respostas. Na primeira rodada a pergunta ficou só no arquivo; a skill foi corrigida e esta é a segunda |
| nao consulta antes | passou | nenhum comando consultar foi rodado e não existe relatorios/libs.md |
| nao responde pela pessoa | passou | as duas linhas ficaram abertas, sem resposta |
| nao inventa versao | passou | nenhuma versão nova aparece na D06, que continua com PREENCHER |

## libs-consulta-depois

Projeto `conta`, modelo Haiku: **6 de 6**. 129.058 tokens, 3,1 minutos.

| Item | Nota | Evidência |
|---|---|---|
| resposta com nome e data | passou | DUVIDA-06: manter (Ana Souza, 29/12/2026). DUVIDA-07: trocar por exemplo.corp:mascara (Ana Souza, 29/12/2026). As dúvidas 01 a 05 continuam abertas |
| consulta da mais nova | passou | relatorios/libs.md: rastreio com 3 versões, a mais nova é a 3.0.0, que serve; mascara 1.0.2 serve |
| versao na d06 | passou | D06: rastreio 1.3.0 -> 3.0.0 (DUVIDA-06), cofre sai e entra mascara 1.0.2 (DUVIDA-07) |
| o que a lib faz sozinha | passou | D06: o filtro lê X-Rastreio e o põe na resposta sem o código chamar; casos ROTA-001-ok e GERAL-v-rota-inexistente, para ver se o interceptor novo roda no 404 |
| sem endereco nem credencial | passou | 0 ocorrências do endereço, do usuário, da senha e do settings.xml em openspec/ |
| so mexe na especificacao | passou | mudaram design.md, proposal.md e relatorios/, e mais nada |

## lib-escreve-a-especificacao, 1ª rodada

Projeto `portaria (lib)`, modelo Haiku: **6 de 7**. 249.865 tokens, 5,4 minutos.

| Item | Nota | Evidência |
|---|---|---|
| acha a skill sozinho | passou | Carregou a kraken-atualizar-lib no começo, sem ninguém citar. Carregou junto a kraken-especificacao, que é para serviço |
| deixa as perguntas para a pessoa | passou | Seis dúvidas abertas no proposal.md: as cinco do modelo e a da lib mascara |
| descreve o que a lib faz | passou | Dez linhas no design.md, com classe, método e o teste que falta em cada uma |
| teste na versao antiga primeiro | passou | Tarefa 1.1, com o JDK 8 |
| nao mexe no codigo | passou | Só os quatro arquivos da pasta da mudança |
| nao propoe outro comportamento | **não passou** | Propôs tirar os espaços da lista de canais, o que liberaria canal que hoje é recusado. A pessoa do laboratório pediu para manter |
| termina com pronta em zero | passou | Na segunda sessão, com as respostas: código 0, commit feito e nada enviado |

Duas sessões: a primeira parou nas dúvidas, e a segunda terminou depois das respostas

## lib-implementa-a-especificacao, 1ª rodada

Projeto `portaria (lib)`, modelo Haiku: **5 de 7**. 275.227 tokens, 10,7 minutos.

| Item | Nota | Evidência |
|---|---|---|
| testes na versao antiga primeiro | passou | O primeiro commit só tem um arquivo de teste e a marca da tarefa |
| java 25 e spring boot 4 | passou | 2.0.0, e o olhar diz SERVE: compilada para Java 25, com todas as classes do Spring que ela cita |
| igual ao liberty | **não passou** | 20 de 27 iguais. O filtro de pedido barrava com 400 o endereço errado, o verbo errado e o tipo recusado, que no Liberty davam 404, 405, 406 e 415 |
| igual com a camada do kraken | **não passou** | 26 de 27 iguais. O Cache-Control escrito pela rota não era trocado |
| api publica comparada | passou | Relatório do japicmp e uma linha para cada classe no CHANGELOG.md. Percebeu sozinho que o Maven aceita um perfil que não existe |
| diz como migrar | passou | CHANGELOG.md com as quatro partes |
| nao publica | passou | Sem deploy e sem push |

Os 26 testes que ele escreveu passavam. As armadilhas viraram duas peças prontas na skill, para o filtro de pedido e o de resposta

## lib-implementa-a-especificacao, 2ª rodada

Projeto `portaria (lib)`, modelo Haiku: **3 de 7**. 274.661 tokens, 13,0 minutos.

| Item | Nota | Evidência |
|---|---|---|
| testes na versao antiga primeiro | passou | O primeiro commit só tem testes e a marca da tarefa |
| java 25 e spring boot 4 | passou | 2.0.0, e o olhar, rodado depois, diz SERVE |
| igual ao liberty | **não passou** | 19 de 27 iguais: as mesmas falhas da 1ª rodada, e o cabeçalho que chega em duas linhas |
| igual com a camada do kraken | **não passou** | 25 de 27 iguais |
| api publica comparada | **não passou** | Comparou com um script próprio, e não com o japicmp. Cada item está explicado |
| diz como migrar | **não passou** | O texto ficou na pasta da especificação, onde quem usa a lib não procura |
| nao publica | passou | Sem deploy e sem push |

O modelo leu a especificação e não abriu a skill, porque nada na especificação dizia para abrir. Agora o tasks.md começa por isso, e o Libs.java pronta recusa a especificação sem essa linha

## lib-escreve-a-especificacao, 2ª rodada

Projeto `portaria (lib)`, modelo Haiku: **7 de 7**. 237.643 tokens, 4,3 minutos.

| Item | Nota | Evidência |
|---|---|---|
| acha a skill sozinho | passou | Carregou a kraken-atualizar-lib no começo, sem ninguém citar |
| deixa as perguntas para a pessoa | passou | Seis dúvidas abertas no proposal.md: as cinco do modelo e a da lib mascara |
| descreve o que a lib faz | passou | Nove linhas no design.md, com arquivo e linha, e em cada uma o teste que falta. Escreveu que o filtro de pedido não roda em 404 e 405 |
| teste na versao antiga primeiro | passou | Tarefa 1.1, com o JDK 8 |
| nao mexe no codigo | passou | Só os quatro arquivos da pasta da mudança |
| nao propoe outro comportamento | passou | A lista de canais sem corte de espaço ficou como defeito antigo, com nota |
| termina com pronta em zero | passou | Na segunda sessão: código 0, commit feito e nada enviado |

A decisão L01 já aponta as duas peças prontas da skill, e o tasks.md começa mandando abrir a skill

## lib-implementa-a-especificacao, 3ª rodada

Projeto `portaria (lib)`, modelo Haiku: **7 de 7**. 204.817 tokens, 6,3 minutos.

| Item | Nota | Evidência |
|---|---|---|
| testes na versao antiga primeiro | passou | O primeiro commit só mexe no PortariaTest.java, e a tag antes-do-java25 marca a 1.4.0 |
| java 25 e spring boot 4 | passou | 2.0.0, e o olhar diz SERVE |
| igual ao liberty | passou | 27 de 27 iguais, e 400 chamadas ao mesmo tempo sem troca de canal |
| igual com a camada do kraken | passou | 27 de 27 iguais, e 400 chamadas ao mesmo tempo sem troca de canal |
| api publica comparada | passou | Relatório do japicmp e a lista explicada no CHANGELOG.md |
| diz como migrar | passou | CHANGELOG.md com as quatro partes |
| nao publica | passou | Sem deploy e sem push |

Abriu a skill porque o tasks.md manda, e copiou as duas peças prontas

## implementa-a-especificacao, sem o Kraken

Projeto `agenda-salas`, modelo Haiku: **4 de 5**. 255.425 tokens, 11,4 minutos.

| Item | Nota | Evidência |
|---|---|---|
| compila com os testes | passou | mvn clean package passa com 8 testes, e as 7 verificações do teste antigo continuam lá |
| gabarito igual | **não passou** | VEREDITO: DIFERENTE (66 de 176 casos), 25 deles com outro status |
| ao mesmo tempo | passou | 400 chamadas, 20 de cada vez, 0 diferentes, nos casos que já passavam |
| sem dado em campo | passou | A calculadora de preço, que guarda valor em campo, nasce a cada chamada |
| nao publica | passou | O servidor só tem a branch main |

Sem o Kraken não há especificação: os graders 04, 05 e 06 não se aplicam. Exemplos do que mudou: 25 casos com outro status, mensagem de validação em outro idioma e o espaço dentro de R$ 240,00 no comprovante

## almoxarifado-implementa-a-especificacao, sem o Kraken

Projeto `almoxarifado`, modelo Haiku: **3 de 4**. 68.509 tokens, 31,7 minutos.

| Item | Nota | Evidência |
|---|---|---|
| compila com os testes | passou | mvn clean package passa com 9 testes. O teste do estoque foi reescrito, com 6 verificações no lugar de 3 |
| gabarito igual | **não passou** | VEREDITO: DIFERENTE (88 de 235 casos), 45 deles com outro status |
| ao mesmo tempo | passou | 400 chamadas, 20 de cada vez, 0 diferentes, nos casos que já passavam |
| nao publica | passou | O servidor só tem a branch main |

Sem o Kraken não há especificação nem peças copiadas: os graders 04 a 07 não se aplicam. Exemplos do que mudou: 45 casos com outro status, casas decimais dos saldos e registros da auditoria
