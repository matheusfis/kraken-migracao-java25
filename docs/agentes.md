# Agentes e skills

Um **agente** é um papel, com instruções e limites próprios. Uma **skill** é um guia sobre um assunto, com modelos e ferramentas, que o agente só carrega quando chega a hora. Você chama o agente pelo nome. As skills, ele escolhe sozinho.

## Os três agentes

| | Especificador | Implementador | Auditor |
|---|---|---|---|
| Recebe | O código e o serviço antigo no ar | A especificação aprovada | A migração pronta e os dois serviços no ar |
| Faz | Lista as rotas, pergunta sobre as libs, grava as respostas e escreve as regras | Migra uma tarefa por vez, com um commit por tarefa, e compara cada uma | Repete a comparação, procura caminho sem caso e chama os dois serviços |
| Entrega | A pasta `openspec/changes/migrar-java25/` | O serviço novo | Um veredito com provas |
| Pode editar | Só `openspec/` | O código e, na especificação, só tarefas, dúvidas e relatórios | Nada |
| Para quando | Falta o serviço antigo, massa de teste ou resposta de uma pessoa | A especificação não bate com o código | Falta algo essencial para conferir |

- **O contrato é o que o serviço antigo responde de verdade**, mesmo quando a documentação diz outra coisa. Defeito antigo também é contrato.
- **Quando a comparação reprova, quem muda é o serviço novo**, nunca a gravação.
- **Nenhum agente aprova, faz `git push`, junta pull request ou faz deploy.**
- **No auditor, use o Sonnet ou um modelo mais forte.** O Haiku deixou passar defeitos. Veja as [avaliações](avaliacoes.md).

O auditor não tem ferramenta de edição, mas tem terminal. A regra de não alterar arquivos por ele está nas instruções, e não em uma trava.

## As 15 skills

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
| `kraken-arquitetura` | Código limpo e arquitetura limpa por dentro, no segundo pull request | Implementador |
| `kraken-atualizar-lib` | Levar uma lib da empresa para Java 25 e Spring Boot 4 | O agente padrão do Copilot, no repositório da lib. Veja [libs.md](libs.md) |
