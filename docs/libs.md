# Libs da empresa

Uma lib da empresa pode não funcionar em Java 25 com Spring Boot 4, porque os pacotes `javax` do Java EE viraram `jakarta`. O Kraken trata isso em duas situações:

| Situação | Skill | Onde roda |
|---|---|---|
| Um serviço em migração usa libs da empresa | `kraken-libs` | No repositório do serviço, dentro do chat 1 |
| Nenhuma versão publicada da lib serve, e ela precisa ser atualizada | `kraken-atualizar-lib` | No repositório da própria lib |

## No serviço: primeiro a pergunta, depois a consulta

Uma lib pode ter sido trocada por outra, ou a arquitetura pode recomendar outro caminho. Isso não aparece no código nem no repositório Maven. Por isso, o agente pergunta antes de consultar o JFrog.

1. Logo depois do inventário, o `kraken-especificador` lista as libs da empresa e escreve uma dúvida para cada uma no `proposal.md`.
2. Ele pergunta no chat, com todas as libs juntas. Você responde com uma destas opções:

   | Resposta | Quando usar | O que acontece |
   |---|---|---|
   | `manter` | A lib continua sendo a recomendada | Ele procura uma versão dela que sirva |
   | `trocar por groupId:artifactId` | Ela foi trocada por outra | Ele procura uma versão da outra |
   | `sem lib: o que usar no lugar` | A recomendação é outro caminho | Ele não consulta nada e registra o caminho |

3. Só então a ferramenta `Libs.java` consulta o repositório Maven, da versão mais nova para a mais antiga. Ela olha as seis mais novas e para na primeira que serve.
4. O resultado fica em `relatorios/libs.md`, e a escolha vai para a decisão D06 do `design.md`.

Não sabe responder? Deixe a dúvida aberta e pergunte ao dono da lib ou à arquitetura. O agente segue no resto, mas a especificação não pode ser aprovada sem isso. Depois de responder, volte ao especificador e peça:

> Respondi às libs. Continue pela D06.

### Como ler o resultado

| Resultado | Quer dizer |
|---|---|
| `SERVE` | Nada no jar impede o uso em Java 25 com Spring Boot 4 |
| `OLHAR` | Há um sinal que pode atrapalhar. Só use com a razão escrita na D06 |
| `NÃO SERVE` | Vai quebrar, ou entrar sem fazer nada |
| Não sei se existe versão | A consulta falhou. Não quer dizer que a lib não existe |

`SERVE` não prova que a lib se comporta igual. A ferramenta olha as classes e não roda a lib. Quem prova é a comparação com o serviço antigo.

Se nenhuma versão serve, as saídas são pedir a versão nova ao dono, atualizar a lib, trocar por outra ou, em último caso e de forma provisória, converter o jar. Quem decide é uma pessoa.

## O que precisa para consultar o JFrog

- `mvn` no `PATH`.
- O `settings.xml` da sua máquina já configurado para o repositório da empresa. Se o arquivo é outro, a ferramenta aceita `--settings CAMINHO`.

Quem se conecta é o Maven, com a sua credencial. O Kraken não pede usuário nem token, e o endereço do repositório não vai para a especificação.

Para testar o acesso com uma lib só, sem migração nenhuma, rode em qualquer pasta:

```
java ~/.copilot/skills/kraken-libs/scripts/Libs.java consultar --artefato grupo:lib
```

O caminho acima vale para a instalação por cópia. Como plugin, use a pasta local do Kraken.

| O que aparece | O que conferir |
|---|---|
| Credencial recusada (401) | Usuário e token no `settings.xml`. O token pode ter vencido |
| Sem permissão (403) | Se o seu usuário lê o repositório onde a lib é publicada |
| Não consegui falar com o repositório | VPN, rede e proxy |
| O Java não confia no certificado | O certificado da empresa no JDK que roda o Maven |
| O repositório não tem essa lib | O nome da lib e o repositório configurado |

## Atualizar uma lib

Faça no repositório da lib, com o agente padrão do Copilot. **Não use os três agentes do Kraken aqui**: eles são para serviços, e a trava recusa edição.

**Chat 1.** Abra `copilot` e peça:

> Use a skill kraken-atualizar-lib para especificar a atualização desta lib.

Ele pergunta se a lib ainda é a recomendada, quem a usa, com que nome ela sai, quem cuida da linha antiga e quem publica. Depois escreve a especificação em `openspec/changes/atualizar-java25/` e para. Você responde às dúvidas, e outra pessoa revisa e junta o pull request.

**Chat 2.** Com a especificação na branch principal, abra outro chat:

> Use a skill kraken-atualizar-lib para implementar a especificação aprovada.

Ele escreve primeiro os testes do comportamento na versão antiga. Só depois troca o código e prova a versão nova em um projeto Spring Boot 4 de teste.

- **A versão nova exige Java 25 e Spring Boot 4**, como os serviços que vão usá-la.
- **A linha antiga continua** para todo serviço que ainda não chegou ao Java 25. A nova sai em uma versão maior.
- **O agente não publica.** Uma pessoa abre o pull request, e a pipeline publica.
- Depois de publicada, volte ao serviço que esperava a lib e peça a consulta de novo.

## O que foi testado e o que não foi

| Situação | Testado? |
|---|---|
| Ferramenta com Maven de verdade, em um repositório de exemplo com senha, inclusive senha errada e servidor fora do ar | Sim |
| Uma lib de exemplo levada de Java 8 para Java 25 e Spring Boot 4 | Sim |
| As duas skills carregando no Copilot CLI 1.0.129, em Linux | Sim |
| As duas skills seguidas por um modelo no Copilot CLI | Sim, com o Haiku. Veja os [resultados](../evals/resultados/README.md) |
| JFrog de verdade | Não |
| Lib real da empresa | Não |
| Windows | Não |
| Projeto com Gradle | A ferramenta não lê. As dúvidas são escritas à mão, e a consulta é feita lib por lib |
