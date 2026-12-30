# Como migrar um serviço

O caminho inteiro, do primeiro chat ao pull request do código. Para instalar, veja [instalacao.md](instalacao.md).

> **Não confie ao pé da letra no que a IA implementou.** Agente que diz "pronto" não é prova. Rode a comparação, leia o código e peça a revisão de outra pessoa.

## Antes de começar

- Deixe o serviço **antigo** no ar com dados de teste, na mesma versão do serviço e do Liberty que está em produção, até o fim da migração. Nunca aponte para produção nem use dado de cliente.
- Se alguma rota pede senha ou token, defina o valor em uma variável de ambiente **antes** de abrir o Copilot. Não escreva o valor no chat.
- Abra o terminal na raiz do serviço, sem mudança pendente. Se o repositório gera mais de um WAR (o pacote que roda no Liberty), abra na pasta do módulo.

## Chat 1: especificar

```
copilot --agent kraken-especificador
```

> Comece a migração deste serviço. O antigo está no ar com dados de teste em http://localhost:9080, na versão 3.4.1, a mesma de produção. Quem chama a API são o portal e o aplicativo.

Ele pergunta sobre as [libs da empresa](libs.md), grava as respostas e escreve a pasta `openspec/changes/migrar-java25/`. O código do serviço não muda.

## O que você faz antes do chat 2

1. **Responda às dúvidas** do `proposal.md`, na própria linha:

   ```
   - [x] DUVIDA-03: Alguém gera cliente pela descrição da API? Resposta: ninguém gera (Nome Sobrenome, 20/01/2027)
   ```

2. **Confirme as libs** na decisão D06 do `design.md`. Se o serviço não usa nenhuma: `Libs da empresa: nenhuma. Confirmado por: Nome Sobrenome`. Se usa, volte ao especificador e peça para continuar pela D06.
3. **Decida sobre as páginas de erro do Liberty.** Se ninguém lê o texto delas, assine as três linhas `DESVIO-PAGINA` do `desvios.md`. Se alguém lê, apague as três.
4. **Aprove no seu terminal.** O comando confere as gravações contra o serviço antigo e grava o seu nome:

   ```
   java openspec/changes/migrar-java25/ferramentas/Espec.java aprovar --antigo http://localhost:9080
   ```

5. **Abra o pull request da especificação.** Outra pessoa revisa e junta na branch principal. O chat 2 não começa sem isso. Se a especificação mudar depois, ela precisa ser aprovada e juntada de novo.

## Chat 2: implementar

Em um chat novo, com a branch principal atualizada:

```
copilot --agent kraken-implementador
```

> Implemente a migração aprovada.

- Quando a especificação não bate com o código, ele escreve a pergunta em `duvidas.md` e para aquela tarefa. Responda na própria linha, com nome e data, e peça para continuar.
- Se você aceitar uma resposta diferente da antiga, preencha a linha em `desvios.md`, com motivo, nome e data. Isso pede aprovação nova e outro pull request da especificação.
- No fim, ele explica cada mudança do código em `relatorios/mudancas.md` e roda a conferência completa: `java openspec/changes/migrar-java25/ferramentas/Espec.java fim --base http://localhost:8080`

## Chat 3: auditar

Envie a branch e a tag do código antigo, porque o auditor compara com ela:

```
git push -u origin migracao/java25
git push origin antes-do-java25
```

Com os dois serviços no ar, em outro chat:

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

1. A limpeza por dentro, com código limpo e arquitetura limpa, vai em um **segundo** pull request, com a mesma comparação passando.
2. Com a última tarefa pronta, guarde a especificação: `java openspec/changes/migrar-java25/ferramentas/Espec.java guardar`
3. Antes da virada, avalie [o que muda no Java 25 e no Spring Boot 4](o-que-muda.md), começando pela parte 1.
4. O deploy é de uma pessoa, com o plano de virada e de volta da decisão D11 do `design.md`.

## No repositório do serviço, uma vez só

- **Pipeline.** Copie `skills/kraken-especificacao/assets/ci/kraken-pr.sh` e rode em todo pull request, com o histórico completo do Git. Com o endereço do serviço novo na variável `KRAKEN_BASE`, ele compara tudo.
- **Dono da especificação.** No `CODEOWNERS` (o arquivo do GitHub que diz quem precisa revisar cada pasta), ponha uma pessoa como dona de `openspec/`, e proteja a branch principal.
- **OpenSpec.** Não rode `openspec init` nem `openspec update`. O Kraken usa o formato do OpenSpec, mas não o programa, e esses comandos escrevem e apagam arquivos.

## Quando algo não anda

| O que aparece | O que costuma ser |
|---|---|
| Toda edição do agente é recusada | `java` não encontrado ou anterior ao 17, ou a pasta `ferramentas/` ainda não existe. Acerte o `PATH` e abra o Copilot de novo |
| O agente diz que a especificação é somente leitura | A trava funcionou. O caminho é o `duvidas.md` |
| O chat 2 se recusa a começar | Rode `java openspec/changes/migrar-java25/ferramentas/Espec.java pronto`: ele diz o que falta |
| Falta variável de ambiente | Rode `java openspec/changes/migrar-java25/ferramentas/Contrato.java ambiente`, defina o valor e abra o Copilot de novo |
| Só reprovam os casos que gravam ou apagam dado | O banco de teste não voltou ao estado da gravação |
| O serviço antigo saiu do ar no fim | Acrescente `--so-gravacao` ao comando `fim`. Data do dia e dado do ambiente ficam sem prova |
| Saiu versão nova do Kraken no meio da migração | Termine com a cópia que está em `ferramentas/` |
