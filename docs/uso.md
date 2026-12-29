# Como migrar um serviço

Este é o caminho inteiro, do primeiro chat ao pull request do código. Para instalar, veja [instalacao.md](instalacao.md).

## Antes de começar

- Suba o serviço **antigo** com dados de teste, na mesma versão do serviço e do Liberty que está em produção. Se já existe um ambiente de teste assim, basta o endereço dele. Ele precisa ficar no ar até o fim.
- Nunca aponte o Kraken para produção, e não use dado de cliente.
- Se alguma rota pede senha ou token, defina o valor em uma variável de ambiente **antes** de abrir o Copilot. Não escreva o valor no chat.
- Abra o terminal na raiz do serviço. Se o repositório gera mais de um WAR (o pacote que roda no Liberty), abra na pasta do módulo: cada WAR tem a própria especificação.
- Confira se o `mvn` da sua máquina alcança o repositório da empresa. É por ele que o Kraken consulta as libs.
- Comece com o repositório sem mudança pendente.

Se você instalou como plugin, o nome do agente nos comandos abaixo ganha o prefixo `kraken:`, como em `copilot --agent kraken:kraken-especificador`.

## Chat 1: especificar

```
copilot --agent kraken-especificador
```

Quanto mais você contar aqui, menos ele pergunta:

> Comece a migração deste serviço. O antigo está no ar com dados de teste em http://localhost:9080, na versão 3.4.1, a mesma de produção. Quem chama a API são o portal e o aplicativo. O endereço de saúde que o balanceador usa é /contexto/status.

Se o serviço usa libs da empresa, ele pergunta logo no começo, para cada uma: ela fica, foi trocada por outra ou sai? Só depois da sua resposta ele consulta o repositório Maven. As respostas possíveis e o que fazer quando você não sabe estão em [libs.md](libs.md).

Ele levanta as rotas, grava as respostas e escreve a pasta `openspec/changes/migrar-java25/`. O código do serviço não muda.

## O que você faz antes do chat 2

1. **Responda às dúvidas** que ficaram no `proposal.md`, na própria linha. Troque `- [ ]` por `- [x]` e termine com a resposta, o seu nome e a data:

   ```
   - [x] DUVIDA-03: Alguém gera cliente pela descrição da API? Resposta: ninguém gera (Nome Sobrenome, 20/01/2027)
   ```

   A decisão D06 do `design.md` também espera você, na linha `Libs da empresa:`. Se o serviço não usa nenhuma, escreva `Libs da empresa: nenhuma. Confirmado por: Nome Sobrenome`. Se usa, volte ao especificador antes de seguir e peça para continuar pela D06.

2. **Decida sobre as páginas de erro do Liberty.** Se ninguém lê o texto delas, assine as três linhas `DESVIO-PAGINA` do `desvios.md`. Se alguém lê, apague as três.
3. **Aprove no seu terminal**, com o comando que o agente deixou pronto. Ele confere as gravações contra o serviço antigo e grava o seu nome:

   ```
   java openspec/changes/migrar-java25/ferramentas/Espec.java aprovar --antigo http://localhost:9080
   ```

4. **Abra o pull request da especificação.** Outra pessoa revisa e junta na branch principal. É essa revisão que vale como aprovação, e o chat 2 não começa sem ela.

Mudou a especificação depois disso? Ela precisa ser aprovada e juntada de novo.

## Chat 2: implementar

Abra um chat novo, com a branch principal atualizada:

```
copilot --agent kraken-implementador
```

> Implemente a migração aprovada.

Ele segue o `tasks.md`, com um commit por tarefa. Quando a especificação não bate com o código, ele escreve a pergunta em `duvidas.md` e para aquela tarefa. Responda na própria linha, com nome e data, e peça para continuar. Se for em outro chat, ele traz a branch principal antes de seguir.

Quando preservar uma resposta custa caro demais, quem decide é uma pessoa. Se você aceitar a diferença, preencha a linha em `desvios.md`, com motivo, nome e data. Como o arquivo faz parte da especificação, isso pede aprovação nova e outro pull request dela, revisado e juntado, antes de continuar.

No fim, ele explica em `relatorios/mudancas.md` cada ponto em que o código novo difere do antigo além da tecnologia. Depois roda a conferência completa, chamando o serviço antigo e o novo. Ela recusa ponto sem explicação e lista vencida:

```
java openspec/changes/migrar-java25/ferramentas/Espec.java fim --base http://localhost:8080
```

## Chat 3: auditar

Leve para o servidor a branch e a tag do código antigo, porque o auditor e o revisor comparam com ela:

```
git push -u origin migracao/java25
git push origin antes-do-java25
```

Com os dois serviços no ar, abra outro chat:

```
copilot --agent kraken-auditor
```

> Audite a migração. O serviço novo está em http://localhost:8080.

| Veredito | O que fazer |
|---|---|
| `SEM ACHADO` | Leia o que ficou de fora da auditoria e abra o pull request do código |
| `COM ACHADO` | Leve os achados para o implementador e audite de novo |
| `NÃO DEU PARA AUDITAR` | Resolva o que faltou. Não é uma aprovação |

## Depois do pull request do código

1. A reorganização por dentro, com código limpo e arquitetura limpa, vai em um **segundo** pull request, com a mesma comparação passando. Fazer as duas coisas juntas esconde a causa quando uma resposta muda.
2. Quando a última tarefa do `tasks.md` estiver pronta, inclusive as de estrutura, guarde a especificação. O comando copia as regras para `openspec/specs/` e move a mudança para `openspec/changes/archive/`. A comparação continua disponível como teste de regressão:

   ```
   java openspec/changes/migrar-java25/ferramentas/Espec.java guardar
   ```

3. O deploy é de uma pessoa, com o plano de virada e de volta que está na decisão D11 do `design.md`.

## No repositório do serviço, uma vez só

- **Pipeline.** Copie `skills/kraken-especificacao/assets/ci/kraken-pr.sh` e rode em todo pull request, com o histórico completo do Git no checkout. Ele usa as ferramentas da branch principal, e não as da branch do agente. Com o serviço novo no ar em teste, ponha o endereço na variável `KRAKEN_BASE`, e ele compara tudo.
- **Dono da especificação.** No `CODEOWNERS` (o arquivo do GitHub que diz quem precisa revisar cada pasta), ponha uma pessoa como dona de `openspec/`, e proteja a branch principal.
- **Ponto de volta.** Marque com uma tag o commit que está em produção.

Não rode `openspec init` nem `openspec update` nesse repositório. O Kraken usa as pastas e o formato do OpenSpec, mas não o programa, e esses comandos escrevem e apagam arquivos.

## Quando algo não anda

| O que aparece | O que costuma ser |
|---|---|
| Toda edição do agente é recusada | `java` não encontrado ou anterior ao 17, ou a pasta `ferramentas/` ainda não existe. Acerte o `PATH` e abra o Copilot de novo |
| O agente diz que a especificação é somente leitura | A trava funcionou. O caminho é o `duvidas.md` |
| O chat 2 se recusa a começar | Rode `java openspec/changes/migrar-java25/ferramentas/Espec.java pronto`: ele diz o que falta |
| Falta variável de ambiente | Rode `java openspec/changes/migrar-java25/ferramentas/Contrato.java ambiente`, defina o valor no terminal e abra o Copilot de novo |
| Só reprovam os casos que gravam ou apagam dado | O banco de teste não voltou ao estado da gravação |
| Saiu versão nova do Kraken no meio da migração | Termine com a cópia que está em `ferramentas/`. Se precisar da nova, troque os arquivos numa branch da especificação, peça ao especificador para gravar tudo de novo e aprove outra vez |
| O serviço antigo saiu do ar no fim | Acrescente `--so-gravacao` ao comando `fim`. Data do dia e dado do ambiente ficam sem prova |

## Em vários serviços

- Comece pelo que tem menos rotas e não chama outros sistemas.
- Anote rotas, casos, desvios e horas de cada etapa. É com isso que se estima o próximo.
- Se aparecer uma diferença que não está em [diferencas.md](diferencas.md), inclua antes do próximo serviço.
