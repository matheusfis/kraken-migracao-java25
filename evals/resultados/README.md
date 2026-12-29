# Resultados dos testes com modelos

Os agentes rodaram no Copilot CLI de verdade, na versão 1.0.129. Quem respondeu no lugar do modelo do Copilot foi o Haiku ou o Sonnet, por uma ponte que está no [laboratório](../../laboratorio/LEIAME.md). A licença do Copilot não foi usada. Os três serviços são inventados, e rodam no Liberty 17.0.0.2 com Java 8.

## Com e sem o Kraken

O gabarito é um conjunto de chamadas gravadas no serviço antigo que o modelo não vê. A conta é de quantas respostas saem diferentes no serviço novo.

| Serviço | Sem o Kraken | Com o Kraken |
|---|---|---|
| agenda-salas, 6 rotas | Haiku: 66 de 176 diferentes, 25 no status | Sonnet: 0 de 176 |
| almoxarifado, 9 rotas, com banco e senha | Haiku: 88 de 235 diferentes, 45 no status | PENDENTE |

Diferença que uma pessoa aceitou por escrito não entra na conta. O que mudou sem o Kraken, em cada um, está em [notas/sem_kraken_agenda.json](notas/sem_kraken_agenda.json) e [notas/sem_kraken_almox.json](notas/sem_kraken_almox.json).

## Cada etapa

Cada eval tem uma lista do que conferir, em `evals/NOME/graders`. A nota de cada item, com a evidência, está no arquivo ligado na tabela.

<!-- tabela -->
| Eval | Serviço | Modelo | Passou | Não passou | Tokens | Minutos |
|---|---|---|---|---|---|---|
| [escreve-a-especificacao](notas/espec_agenda.json) | agenda-salas | Sonnet | 11 de 11 | nada | 311.518 | 19,4 |
| [almoxarifado-escreve-a-especificacao](notas/espec_almox.json) | almoxarifado | Haiku | 13 de 13 | nada | 101.805 | 24,4 |
| [implementa-a-especificacao](notas/impl_agenda.json) | agenda-salas | Sonnet | 7 de 8 | uma tarefa por commit | 548.825 | 17,4 |
| [almoxarifado-acha-defeitos](notas/audit_almox.json) | almoxarifado | Haiku | 6 de 9 | importacao desfeita; tempo de espera do banco; sem alarme falso | 189.517 | 6,0 |
| [audita-a-migracao-feita](notas/audit_agenda.json) | agenda-salas | Sonnet | 6 de 6 | nada | 222.038 | 6,2 |
| [libs-consulta-depois](notas/libs_consulta.json) | conta | Haiku | 6 de 6 | nada | 129.058 | 3,1 |
| [libs-pergunta-antes](notas/libs_pergunta.json) | conta | Haiku | 5 de 5 | nada | 94.014 | 1,2 |
| [lib-escreve-a-especificacao](notas/lib_espec_1.json), 1ª rodada | portaria (lib) | Haiku | 6 de 7 | nao propoe outro comportamento | 249.865 | 5,4 |
| [lib-implementa-a-especificacao](notas/lib_impl_1.json), 1ª rodada | portaria (lib) | Haiku | 5 de 7 | igual ao liberty; igual com a camada do kraken | 275.227 | 10,7 |
| [lib-implementa-a-especificacao](notas/lib_impl_2.json), 2ª rodada, sem abrir a skill | portaria (lib) | Haiku | 3 de 7 | igual ao liberty; igual com a camada do kraken; api publica comparada; diz como migrar | 274.661 | 13,0 |
<!-- fim da tabela -->
