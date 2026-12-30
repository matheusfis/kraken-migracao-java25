---
name: kraken-especificacao
description: Monta, confere e leva para aprovação a especificação de uma migração de Java 8 com JAX-RS no WebSphere Liberty para Java 25 com Spring Boot 4, na pasta openspec/changes/migrar-java25. Traz as ferramentas Inventario.java, Contrato.java, Espec.java e Guarda.java e os modelos de proposal, design, tasks e desvios. Usa as pastas e o formato do OpenSpec sem precisar do programa dele. Use ao começar uma migração desse tipo, ao preencher design.md, specs ou tasks.md, ou para saber o que falta para aprovar. Não use no repositório de uma lib, que tem a skill kraken-atualizar-lib.
---

# Especificação da migração

Quem implementa trabalha em outro chat e só enxerga o que está nesta pasta. O que não estiver escrito aqui se perde.

O processo usa as pastas e o formato do OpenSpec, mas não usa o programa. Não rode `openspec init` nem `openspec update`: eles escrevem e apagam arquivos no repositório.

## O que há na pasta `openspec/changes/migrar-java25/`

| Arquivo | Quem escreve | O que é |
|---|---|---|
| `ferramentas/` | você copia, no passo 1 | As quatro ferramentas. O Copilot chama a `Guarda.java` antes de cada edição: sem ela na pasta, toda edição é recusada |
| `inventario.md`, `inventario.json` | `Inventario.java` | Rotas, extensões, sinais e configuração do serviço antigo |
| `rotas-extra.json` | você | Rotas que a ferramenta não enxerga |
| `contrato/` | `Contrato.java` | Casos e respostas gravadas do serviço antigo |
| `specs/*/spec.md` | `Espec.java gerar` e você | Um requisito por rota, com as regras em texto |
| `proposal.md` | você | Por que mudar, o que muda e as dúvidas |
| `design.md` | você | As 12 decisões, o que fazer com cada sinal e o ambiente da gravação |
| `desvios.md` | uma pessoa | Diferenças aceitas por quem responde pelo contrato |
| `tasks.md` | você | Tarefas pequenas, cada uma com o comando que prova que acabou |
| `aprovacao.md` | uma pessoa, com `Espec.java aprovar` | Quem aprovou, quando e o resumo do que foi aprovado |
| `duvidas.md` | quem implementa | Perguntas que surgiram na implementação |

## Passos

Rode tudo a partir da raiz do repositório do serviço. Se o repositório tem mais de um WAR, abra o Copilot na pasta do módulo: cada WAR tem a sua especificação.

1. **Prepare a pasta.** Copie as ferramentas e os modelos. `BASE` é o "Base directory" que aparece quando esta skill carrega.

   ```
   mkdir -p openspec/changes/migrar-java25/ferramentas
   cp "BASE/scripts/"*.java openspec/changes/migrar-java25/ferramentas/
   cp -n "BASE/assets/"*.md openspec/changes/migrar-java25/
   ```

   No PowerShell, troque a última linha por `Copy-Item "BASE/assets/*.md" openspec/changes/migrar-java25/`, e só se os arquivos ainda não existirem lá.

2. **Gere o inventário**, com as dependências do serviço ao lado. Delas saem o nome de cabeçalho, parâmetro ou rota que vem de uma constante de biblioteca, e a lista do que está preso ao `javax`.

   ```
   mvn -q dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/libs"
   java openspec/changes/migrar-java25/ferramentas/Inventario.java --jars target/libs
   ```

   Se o Maven não baixar as dependências, rode sem o `--jars`. Resolva cada `AVISO` antes de seguir. Rota que a ferramenta não viu entra em `rotas-extra.json`. Constante sem valor entra em `constantes.json`, com o valor lido no código da biblioteca, nunca deduzido pelo nome.

   Rota ou filtro com um `.jar` no lugar do arquivo mora em uma biblioteca, e o Liberty usava sozinho (E23). Quem chama não sabe a diferença: grave casos e escreva a regra como nas outras.

   **Pergunte agora sobre as libs da empresa**, com a skill `kraken-libs`: cada uma fica, é trocada por outra ou sai? A consulta ao repositório Maven só vem depois da resposta. Enquanto ela não chega, siga para o passo 3.

3. **Grave a linha de base** com a skill `kraken-linha-de-base`. É o passo mais demorado e o que mais protege quem chama.

4. **Escreva o caminho em D01** do `design.md`. O padrão é `Caminho: MVC`. Depois gere os textos:

   ```
   java openspec/changes/migrar-java25/ferramentas/Espec.java gerar
   ```

   Ele escreve um requisito por rota em `specs/` e uma linha por sinal no `design.md`. Pode rodar de novo a qualquer hora: só acrescenta.

5. **Preencha as regras de cada rota** em `specs/`: o que ela decide, valida, calcula, ordena ou busca. Cite arquivo e linha do código antigo. Escreva o que o código faz, e não o que ele deveria fazer. Defeito também é regra: descreva e siga.

   Se o serviço tira dados de um token próprio, em base64 e que não é JWT (sinal G24, ou uma lib que o abre), siga a referência do token legado da skill `kraken-java25`: tire do código cada campo que o serviço lê, o que acontece quando ele falta, para onde vai, para quem o token é repassado e o caso que prova.

6. **Preencha o `design.md`** com o guia [references/decisoes.md](references/decisoes.md). Ele diz o que olhar no código e qual é a resposta padrão em cada uma das 12 decisões. Em D07, cada sistema que o inventário achou tem a própria linha, com o mesmo nome.

   Troque um `PREENCHER` por vez. Cada um tem nome próprio, como `PREENCHER-D04-HOJE`, para a edição acertar a decisão certa.

   Em `## Ambiente da gravação`, cada variável de ambiente que os casos usam ganha uma linha. Diga de onde a pessoa tira o valor, sem escrever o valor.

   Na tabela de sinais, o caso que prova precisa existir. Se falta um, escreva e grave agora: "a criar" reprova, porque quem implementa não pode mexer nos casos.

7. **Preencha o `proposal.md`** e registre as dúvidas. Dúvida é pergunta que o código não responde. As cinco primeiras já vêm no modelo, valem para todo serviço e não podem sair: não mude o texto delas, e numere as suas a partir da 06.

8. **Escreva o `tasks.md`.** Uma tarefa cabe em um commit e em uma sentada: uma rota, ou um grupo de até quatro rotas que usam o mesmo código. A ordem é base, rotas (da mais simples para a mais difícil), bordas, operação, conferência. A estrutura interna fica por último, no pull request 2. Cada tarefa tem:

   ```
   - [ ] 2.1 Portar a consulta de itens (ROTA-001, ROTA-002), com o serviço ItemService
     - Skill: kraken-rotas-mvc
     - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080 --caso "ROTA-001-*,ROTA-002-*"`
   ```

   Diga na tarefa quais classes ela toca e quais sinais do `design.md` ela resolve.

9. **Confira até não sobrar pendência:**

   ```
   java openspec/changes/migrar-java25/ferramentas/Espec.java conferir
   ```

   Cada linha `FALTA:` diz o que corrigir, e `AVISO:` não reprova. A sua parte acaba quando só sobra `FALTA:` do que uma pessoa responde: as dúvidas em aberto e a linha `Libs da empresa:` da D06, que continua com `PREENCHER` até ela confirmar. Resolva a causa. Trocar `PREENCHER` por uma palavra qualquer não passa, e se passasse o próximo chat trabalharia sem saber o que fazer.

10. **Faça commit e passe para a pessoa.** Ela precisa:
    1. responder as dúvidas do `proposal.md`, na própria linha, com nome e data. Se a resposta da DUVIDA-05 é que ninguém lê as páginas do servidor antigo, assinar também as três linhas `DESVIO-PAGINA` do `desvios.md`. Se alguém lê, apagar as três;
    2. rodar no terminal dela `java openspec/changes/migrar-java25/ferramentas/Espec.java aprovar --antigo URL`, com o endereço de teste do serviço antigo. O comando compara a gravação com o antigo, sem repetir os casos que gravam dado, e guarda esse endereço: o antigo precisa continuar no ar até o fim da implementação;
    3. abrir o pull request da especificação, que outra pessoa revisa e junta na branch principal;
    4. abrir um chat novo com o agente `kraken-implementador`.

## Armadilhas

- **Não aprove por ninguém.** O comando `aprovar` é para uma pessoa. A aprovação que vale é a que foi revisada no pull request.
- **Não preencha `Aceito por` em `desvios.md`**, nem nas três linhas `DESVIO-PAGINA`, que já vêm prontas. Nome de agente ou de modelo reprova. Você pode sugerir a linha no `proposal.md`, como dúvida, com o antes, o depois e quem pode perceber.
- **Não cite linha de memória.** O `conferir` abre cada arquivo e linha citados.
- **Não traga código novo para a especificação.** Diga o que preservar e como provar. O código é da implementação.
- **Se o inventário mudar, rode `gerar` de novo.** Os códigos `ROTA-nnn` não mudam.

## Pronto quando

O `Espec.java conferir` só cobra as dúvidas em aberto (ou nada, com código 0), tudo está em commit e a pessoa recebeu os quatro passos acima.
