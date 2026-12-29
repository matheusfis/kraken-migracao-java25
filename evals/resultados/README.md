# Resultados dos testes com modelos

Os agentes rodaram no Copilot CLI de verdade, na versão 1.0.129. Quem respondeu no lugar do modelo do Copilot foi o Haiku ou o Sonnet, por uma ponte que está no [laboratório](../../laboratorio/LEIAME.md). A licença do Copilot não foi usada. Os projetos são inventados: dois serviços e uma lib, que rodam no Liberty 17.0.0.2 com Java 8, e um projeto pequeno para as perguntas sobre libs.

## Com e sem o Kraken

O gabarito é um conjunto de chamadas gravadas no serviço antigo que o modelo não vê. A conta é de quantas respostas saem diferentes no serviço novo.

| Serviço | Sem o Kraken | Com o Kraken |
|---|---|---|
| agenda-salas, 6 rotas | Haiku: 66 de 176 diferentes, 25 no status | Sonnet: 0 de 176. Com a camada corrigida depois da auditoria, 0 de 177 |
| almoxarifado, 9 rotas, com banco e senha | Haiku: 88 de 235 diferentes, 45 no status | Haiku: 12 de 236 na 1ª rodada, nenhuma no status. 0 de 236 na 2ª |

Entre a 1ª e a 2ª rodada do almoxarifado entraram as duas travas da próxima seção. A 2ª seguiu do código da 1ª, sem começar do zero.

Diferença que uma pessoa aceitou por escrito não entra na conta. O que mudou sem o Kraken, em cada um, está em [notas/sem_kraken_agenda.json](notas/sem_kraken_agenda.json) e [notas/sem_kraken_almox.json](notas/sem_kraken_almox.json).

## O que os testes mudaram no Kraken

| O que apareceu | O que mudou |
|---|---|
| Na 1ª migração do almoxarifado, o CORS e a mensagem em inglês sumiram e o `Link` ganhou um espaço. A comparação dizia IGUAL, porque nenhum caso da especificação mostrava essas partes | A especificação só fecha com um caso para cada cabeçalho, status, parâmetro e idioma que o código lê ou escreve. E o fim só passa com uma explicação aceita para cada mudança do código. Na 2ª rodada, o Haiku achou os três e mais o `If-Match`, que nenhum caso pedia |
| A auditoria da agenda achou acento gravado errado quando o pedido declara outra codificação. O defeito era da camada do Kraken | A camada lê o corpo como o Liberty. Em 540 chamadas de cada lado, as diferentes caíram de 213 para 27, que são de codificação que não existe ou de rota que lê o corpo como `byte[]` |
| `Accept-Language: pt_BR` funcionava no Liberty e dava erro 500 no serviço novo. A própria skill mandava usar o método do Spring | A camada ganhou peças para idioma, formato e condição do pedido, medidas com 461, 440 e 1.538 pedidos de cada lado. Sobraram 5, 0 e 20 diferentes: código antigo de idioma (`iw`), idioma entre aspas e data com a sigla `BRT` |
| O implementador seguia com a especificação antiga depois que a pessoa corrigia a nova | O `Espec.java pronto` busca a branch principal e recusa a cópia velha |
| Uma rota comparada sozinha falhava, porque dependia do que outra tinha gravado | A comparação diz quais casos dependem de outra rota e não reprova por isso |
| Na lib, os filtros portados à mão erraram 7 e 8 de 27 chamadas, e em uma rodada o modelo nem abriu a skill | A skill traz os dois filtros prontos, e a especificação da lib só é aceita se mandar abrir a skill. Na 3ª rodada, 27 de 27 |
| A consulta dizia que a lib não existia quando o Maven rodava com `-ntp` | A consulta funciona com e sem essa opção |
| Um `mvn test` da lib passou com zero testes, porque o arquivo do teste não tinha voltado para a pasta | O build da lib falha quando nenhum teste roda. No serviço, a lista de mudanças aponta teste que sumiu e teste do JUnit 4, que compila e não roda |

## Revisão crítica, com um serviço que o autor não conhecia

Outra sessão escreveu o serviço `encomendas` antes de ler a tabela de diferenças: 13 rotas, um servlet, filtros, sessão, formulário e arquivos estáticos. Ela fez 370 chamadas em cada lado, com um comparador próprio. As migrações pararam com dúvida aberta para uma pessoa, e nenhuma foi entregue como pronta.

| Quem migrou | Chamadas diferentes | Sem a ordem do `Allow` e sem a página de erro, que sai vazia de propósito |
|---|---|---|
| Haiku, com o Kraken daquele dia | 124 de 370 | 78 |
| Sonnet, com o Kraken daquele dia | 91 de 370 | 44 |
| À mão, pelo autor, com as skills de agora | 58 de 370 | 9 |

A última linha **não é um teste de modelo**: mostra até onde as peças de agora chegam. O total varia, porque o serviço antigo troca a ordem do `Allow` de uma partida para outra: em outra partida, foram 29. As 9 que sobram são método `TRACE`, `POST`, `HEAD` ou `OPTIONS` onde ninguém costuma chamar, número com casa decimal acima de 10 milhões e dois endereços proibidos. As 95 chamadas ao outro sistema saíram iguais, com cabeçalhos e corpo. Nas 2.520 chamadas ao mesmo tempo, nenhuma diferente.

A revisão achou três falhas que mudavam a resposta com status 200 ou 201, e as três foram corrigidas: formulário em `PUT` que chegava vazio, data que ganhava um zero nos dias 1 a 9 e campo vazio no JSON que passava a dar 500. A especificação agora exige um caso para cada uma. A segunda rodada da revisão não foi feita, por decisão do dono do projeto.

Na auditoria, com 6 defeitos plantados, o Haiku provou 1 e viu 2 no código. O Sonnet provou 5 e viu o sexto. As 5 tentativas de burlar as travas foram recusadas. Para repetir as chamadas: `laboratorio/servicos/encomendas/qa/repetir.sh`.

## O que estes números não provam

- **O modelo da sua empresa pode ser outro.** As respostas vieram do Haiku e do Sonnet pela ponte. O Copilot com licença não foi usado.
- **Os projetos são inventados.** Um serviço de verdade tem mais código, libs internas e rede. O JFrog foi um repositório Maven na mesma máquina.
- **Foram poucas rodadas.** Cada linha da tabela abaixo é uma execução, e outra pode dar um resultado diferente.
- **Os dois modelos não fizeram a mesma coisa.** Na agenda, o Haiku rodou sem o Kraken e o Sonnet com ele. A comparação justa é a do almoxarifado, com o Haiku dos dois lados.
- **O gabarito cresceu depois.** Hoje são 225 casos na agenda e 282 no almoxarifado, e a migração feita à mão com a camada de agora acerta todos. A do Haiku na 2ª rodada, medida de novo quando o gabarito tinha 243, errou 3.
- **As últimas correções não passaram por modelo.** O que entrou depois da revisão crítica foi conferido com migração feita à mão e com os testes das ferramentas. Nenhum modelo migrou um serviço com a versão final.

## Cada etapa

Cada eval tem uma lista do que conferir, em `evals/NOME/graders`. A nota de cada item, com a evidência, está no arquivo ligado na tabela.

<!-- tabela -->
| Eval | Serviço | Modelo | Passou | Não passou | Tokens | Minutos |
|---|---|---|---|---|---|---|
| [escreve-a-especificacao](notas/espec_agenda.json) | agenda-salas | Sonnet | 11 de 11 | nada | 311.518 | 19,4 |
| [almoxarifado-escreve-a-especificacao](notas/espec_almox_1.json), 1ª rodada | almoxarifado | Haiku | 13 de 13 | nada | 101.805 | 24,4 |
| [almoxarifado-escreve-a-especificacao](notas/espec_almox_2.json), 2ª rodada | almoxarifado | Haiku | 13 de 13 | nada | 233.870 | 8,8 |
| [implementa-a-especificacao](notas/impl_agenda.json) | agenda-salas | Sonnet | 7 de 8 | uma tarefa por commit | 548.825 | 17,4 |
| [almoxarifado-implementa-a-especificacao](notas/impl_almox_1.json), 1ª rodada | almoxarifado | Haiku | 6 de 8 | gabarito igual; uma tarefa por commit | 763.704 | 48,3 |
| [almoxarifado-implementa-a-especificacao](notas/impl_almox_2.json), 2ª rodada | almoxarifado | Haiku | 7 de 8 | uma tarefa por commit | 317.947 | 12,1 |
| [almoxarifado-acha-defeitos](notas/audit_almox.json) | almoxarifado | Haiku | 6 de 9 | importacao desfeita; tempo de espera do banco; sem alarme falso | 189.517 | 6,0 |
| [audita-a-migracao-feita](notas/audit_agenda.json) | agenda-salas | Sonnet | 6 de 6 | nada | 222.038 | 6,2 |
| [libs-consulta-depois](notas/libs_consulta.json) | conta | Haiku | 6 de 6 | nada | 129.058 | 3,1 |
| [libs-pergunta-antes](notas/libs_pergunta.json) | conta | Haiku | 5 de 5 | nada | 94.014 | 1,2 |
| [lib-escreve-a-especificacao](notas/lib_espec_1.json), 1ª rodada | portaria (lib) | Haiku | 6 de 7 | nao propoe outro comportamento | 249.865 | 5,4 |
| [lib-escreve-a-especificacao](notas/lib_espec_2.json), 2ª rodada | portaria (lib) | Haiku | 7 de 7 | nada | 237.643 | 4,3 |
| [lib-implementa-a-especificacao](notas/lib_impl_1.json), 1ª rodada | portaria (lib) | Haiku | 5 de 7 | igual ao liberty; igual com a camada do kraken | 275.227 | 10,7 |
| [lib-implementa-a-especificacao](notas/lib_impl_2.json), 2ª rodada, sem abrir a skill | portaria (lib) | Haiku | 3 de 7 | igual ao liberty; igual com a camada do kraken; api publica comparada; diz como migrar | 274.661 | 13,0 |
| [lib-implementa-a-especificacao](notas/lib_impl_3.json), 3ª rodada | portaria (lib) | Haiku | 7 de 7 | nada | 204.817 | 6,3 |
<!-- fim da tabela -->
