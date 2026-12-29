# Os agentes

O Kraken tem três agentes. Um **agente** é um papel, com instruções e limites próprios. Uma **skill** é um guia sobre um assunto, com modelos e ferramentas, que o agente só carrega quando chega a hora.

Os três só rodam quando você chama pelo nome. Cada um fica em um chat separado, por dois motivos: a especificação precisa estar completa, porque o chat seguinte não lê a conversa anterior, e quem confere não pode ser quem fez.

| | Especificador | Implementador | Auditor |
|---|---|---|---|
| Recebe | O código e o serviço antigo no ar | A especificação aprovada | A migração pronta e os dois serviços no ar |
| Entrega | A pasta `openspec/changes/migrar-java25/` | O serviço novo, com um commit por tarefa | Um veredito com provas |
| Pode editar | Só `openspec/`, menos o que as ferramentas geram | O código e, na especificação, só `tasks.md`, `duvidas.md` e `relatorios/` | Nada. Só usa pastas de apoio, que não entram na migração |
| Para quando | Falta o serviço antigo, massa de teste ou resposta de uma pessoa | A especificação não bate com o código | Falta algo essencial para conferir |

Nenhum deles aprova, faz `git push`, junta pull request ou faz deploy.

## Especificador

Descobre o que o serviço faz hoje e escreve para quem vai implementar. A regra principal: **o contrato é o que o serviço antigo responde de verdade**. Se a documentação ou o código dizem outra coisa, vale a gravação. Defeito antigo também é contrato.

1. Faz o inventário: rotas, filtros, tratadores de erro, configuração e pontos que costumam mudar no Spring.
2. Pergunta se cada lib da empresa fica, é trocada ou sai, e só depois consulta o repositório Maven.
3. Escreve os casos e grava as respostas, com variações como campo ausente, vazio, repetido e JSON quebrado.
4. Escreve as regras de cada rota, citando arquivo e linha.
5. Preenche as 12 decisões do `design.md`, as dúvidas e as tarefas.
6. Confere tudo e entrega os passos que só uma pessoa pode dar.

## Implementador

Migra uma tarefa por vez. Em cada uma, carrega a skill indicada, lê a regra e o código antigo, implementa, sobe o serviço e compara com a gravação. Só marca a tarefa quando a comparação passa.

Quando a comparação reprova, quem muda é o serviço novo, nunca a gravação. Ele leva a regra como está, sem melhoria, validação nova ou correção de defeito antigo.

## Auditor

Parte do princípio de que algo mudou e procura a prova. Usa as ferramentas da branch principal, e não as da branch que está auditando.

1. Repete a comparação completa na hora, sem aceitar relatório antigo.
2. Confere se alguém mexeu na especificação, nas gravações ou nos testes.
3. Lê os valores ignorados e as diferenças aceitas, e quem assinou cada uma.
4. Trata um por um os pontos que mudaram no código além da tecnologia.
5. Procura caminhos sem caso e chama os dois serviços.

Relata como achado só o que tem prova. Suspeita fica separada, com o teste que a confirmaria.

O auditor não tem ferramenta de edição, mas tem terminal. A regra de não alterar arquivos pelo terminal está nas instruções dele, e não em uma trava.

## Skills

| Skill | Assunto | Quem usa |
|---|---|---|
| `kraken-especificacao` | O processo, os modelos, as 12 decisões e as ferramentas | Especificador |
| `kraken-linha-de-base` | Subir o serviço antigo, escrever casos e gravar | Especificador |
| `kraken-diferencas` | A tabela do que muda e o ajuste de cada ponto | Os três |
| `kraken-base-spring` | O projeto novo: `pom.xml`, configuração e dependências | Especificador e implementador |
| `kraken-libs` | As libs da empresa: a pergunta à pessoa e a consulta ao repositório Maven | Especificador e implementador |
| `kraken-rotas-mvc` | Rotas no Spring MVC, o caminho padrão, com a camada de compatibilidade | Especificador e implementador |
| `kraken-rotas-cxf` | Caminho alternativo, que mantém o JAX-RS no Apache CXF | Implementador, só se a especificação escolher |
| `kraken-json` | O mesmo JSON e XML de antes | Especificador e implementador |
| `kraken-integracoes` | Injeção, transação, banco, filas e chamadas a outros sistemas | Especificador e implementador |
| `kraken-seguranca` | Senha e papel que o Liberty conferia | Especificador e implementador, se o serviço usa |
| `kraken-java25` | O que muda só por sair do Java 8 | Especificador e implementador |
| `kraken-operacao` | Imagem, porta, saúde, log, memória, virada e volta | Especificador e implementador |
| `kraken-comparacao` | Ler a comparação, achar a causa e listar o que mudou no código | Implementador e auditor |
| `kraken-arquitetura` | Limpeza por dentro, no segundo pull request | Implementador |

A `kraken-atualizar-lib` fica fora da tabela porque não é usada por esses três agentes. Ela roda com o agente padrão do Copilot, no repositório da própria lib. Veja [libs.md](libs.md).

## Resultados dos testes

Os agentes rodaram no Copilot CLI com modelos menores, em três serviços inventados e em uma lib inventada. Cada resposta do serviço novo foi comparada com a do antigo, em casos que o modelo não vê.

| Projeto | Sem o Kraken | Com o Kraken |
|---|---|---|
| Serviço simples, 6 rotas | Haiku: 66 de 176 respostas diferentes | Sonnet: nenhuma de 176 |
| Serviço com banco, transação e senha, 9 rotas | Haiku: 88 de 235 diferentes | Haiku: 12 de 236 na 1ª rodada. Nenhuma de 236 na 2ª, depois de duas travas novas |
| Serviço que o autor não conhecia, 13 rotas | Não medido | Haiku: 124 de 370 diferentes. Sonnet: 91 de 370. As duas pararam com dúvida aberta. Os defeitos foram corrigidos no Kraken, e nenhum modelo rodou de novo |
| Lib com dois filtros | Não medido | Haiku: 7 e 8 de 27 diferentes nas duas primeiras rodadas. Nenhuma de 27 na 3ª, com as peças prontas |

Na auditoria, o Haiku achou 4 de 6 defeitos plantados. Em um terceiro serviço, com 6 defeitos, o Haiku provou 1, viu outros 2 no código e disse que a auditoria era parcial. O Sonnet provou 5 e viu o sexto no código. **Use o Sonnet, ou um modelo mais forte, no auditor.** Mesmo assim, ele não substitui a comparação nem a revisão de uma pessoa.

O modelo que o Copilot da empresa usa pode ser outro, e nenhum serviço de verdade passou por aqui ainda. Cada nota, com a evidência, e o que estes números não provam estão em [evals/resultados](../evals/resultados/README.md).
