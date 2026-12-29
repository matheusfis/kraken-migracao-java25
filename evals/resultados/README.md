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

## O que estes números não provam

- **O modelo do banco pode ser outro.** As respostas vieram do Haiku e do Sonnet pela ponte. O Copilot com licença não foi usado.
- **Os projetos são inventados.** Um serviço de verdade tem mais código, libs internas e rede. O JFrog foi um repositório Maven na mesma máquina.
- **Foram poucas rodadas.** Cada linha da tabela abaixo é uma execução, e outra pode dar um resultado diferente.
- **Os dois modelos não fizeram a mesma coisa.** Na agenda, o Haiku rodou sem o Kraken e o Sonnet com ele. A comparação justa é a do almoxarifado, com o Haiku dos dois lados.
- **O gabarito cresceu depois.** Ganhou um caso na agenda e oito no almoxarifado, tirados do que os testes mostraram. Com os sete mais novos, a migração da 2ª rodada erra 3 de 243, e a que usa as peças novas da camada acerta os 243.
- **Quem escreveu o Kraken escreveu o gabarito.** Falta o teste de fora, com um serviço que o autor não conhece.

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
