---
name: kraken-atualizar-lib
description: Leva uma lib da empresa de Java 8 e Java EE (javax, JAX-RS, CDI, EJB) ou de um Spring Boot antigo para Java 25 com Spring Boot 4, no repositório da própria lib. Começa por uma especificação que uma pessoa aprova, mantém a linha antiga para os serviços que ainda não migraram e prova a versão nova em um projeto Spring Boot 4 de teste. Use quando a lib interna que um serviço precisa não tem versão que sirva, ou para atualizar uma lib corporativa, um starter, um parent ou um BOM. Não use para migrar um serviço.
---

# Atualizar uma lib da empresa

Uma lib tem muitos consumidores que você não vê. Alguns continuam em Java 8. Por isso a versão nova nasce ao lado da antiga, e nunca no lugar dela.

A versão nova exige Java 25 e Spring Boot 4, como os serviços que vão usá-la. Isso já está decidido: não pergunte.

São dois chats, no repositório da lib, com o agente padrão do Copilot. No primeiro você escreve a especificação e para. No segundo, depois que uma pessoa aprovou, você implementa. Os agentes do Kraken são para serviços: a trava deles recusa edição aqui.

`BASE` é o "Base directory" desta skill. `LIBS` é o caminho do `Libs.java`, na pasta `scripts` da skill `kraken-libs`.

## Chat 1: especificar

1. **Prepare.** `git status --short` limpo, branch `git switch -c atualizacao/especificacao-java25`, e os modelos:

   ```
   mkdir -p openspec/changes/atualizar-java25
   cp -n "BASE/assets/"*.md openspec/changes/atualizar-java25/
   ```

2. **Pergunte antes de analisar.** O `proposal.md` já traz cinco perguntas que o código não responde: se a lib ainda é recomendada, quem a usa, com que nome sai, quem cuida da linha antiga e quem publica. Faça todas de uma vez. Se a primeira resposta é "foi trocada por outra", pare: não há lib para atualizar. Se ninguém responde agora, as perguntas ficam no `proposal.md`: siga até o passo 7 com o que o código mostra, e marque como proposta o que depende delas.

3. **Olhe o que ela é hoje:**

   ```
   mvn -q package
   java "LIBS" olhar target/NOME.jar
   ```

   Descubra o tipo em [references/tipos-de-lib.md](references/tipos-de-lib.md). Ele diz o que cada peça vira no Spring Boot 4 e o que costuma mudar sem avisar.

4. **Trate as libs da empresa que ela usa**, com os passos da skill `kraken-libs`. A pasta aqui é outra, então todo comando leva `--pasta`:

   ```
   java "LIBS" listar --empresa GRUPO --gravar --pasta openspec/changes/atualizar-java25
   ```

   Ele escreve uma dúvida para cada lib. O `consultar` e a D06 esperam a resposta. Se uma delas não tem versão que sirva, ela vem antes desta.

5. **Escreva o comportamento atual** no `design.md`, com arquivo e linha: o que a lib põe na resposta, no log, no banco ou no pedido a outro sistema, em caso de sucesso e de erro. Para cada linha, o teste que prova. Se o teste não existe, a primeira tarefa é escrevê-lo **na versão antiga**.

6. **Escreva o que muda para quem usa**: classe que sai, classe que entra, propriedade nova. O que não puder ficar igual é uma dúvida, com a sua recomendação.

7. **Confira e pare:** `java "LIBS" pronta --empresa GRUPO --pasta openspec/changes/atualizar-java25`. Só podem sobrar dúvidas e, na D06, o que depende delas. Faça commit e peça à pessoa para responder no `proposal.md`. Com as respostas, termine a especificação, rode `pronta` de novo e peça a revisão do pull request. A implementação é em outro chat.

## Chat 2: implementar

1. **Confira a aprovação.** `pronta` termina com código 0, e a especificação está na branch principal. Senão, pare.
2. **Prove o comportamento na versão antiga.** Escreva os testes que faltam, com a lib ainda em Java 8, e veja todos passarem. Commit.
3. **Guarde a linha antiga.** A tag `antes-do-java25` marca o ponto. A pessoa cria dela a branch de manutenção.
4. **Troque o build** com [assets/pom-lib.xml](assets/pom-lib.xml): Java 25, versão maior nova (`1.x` vira `2.0.0` ou a que está na L02), Spring Boot como BOM.
5. **Troque o código, um tipo de peça por vez**, com um commit em cada. Mantenha nome de pacote, de classe pública e de método, menos onde a especificação diz que muda. Filtro de pedido e filtro de resposta do JAX-RS têm peça pronta em [assets/pecas](assets/pecas), já medida: copie e estenda, em vez de escrever um interceptador. As armadilhas do Spring Boot 4 para quem faz lib estão em [references/spring-boot-4.md](references/spring-boot-4.md).
6. **Leve os testes** com as mesmas verificações. Teste não se apaga nem se afrouxa.
7. **Prove em um projeto Spring Boot 4 de teste**, dentro de `src/test`: uma aplicação mínima, que só declara a lib e sobe em porta aleatória. Repita ali cada chamada dos testes do passo 2, com e sem o que a lib exige de quem chama: sucesso, endereço que não existe, verbo errado (405), `Accept` recusado (406), tipo de corpo recusado (415), erro tratado e erro 500. O `MockMvc` não serve para isso, porque não passa por `/error`. Prove também que a lib sai do caminho quando o serviço define a própria peça.
8. **Compare a API pública** com a versão antiga e explique cada item que saiu:

   ```
   mvn -q verify -Pcomparar-api -Dversao.antiga=VERSAO && ls target/japicmp
   ```

   O perfil `comparar-api` vem do `pom-lib.xml`. Sem ele no pom, o Maven só avisa e termina com código 0: se `target/japicmp` não existe, nada foi comparado. A versão antiga vem do repositório da empresa. O que não está na especificação é erro até prova em contrário.
9. **Olhe o jar pronto**, com as dependências ao lado. O resultado esperado é `SERVE`:

   ```
   mvn -q dependency:copy-dependencies -DoutputDirectory=target/junto
   java "LIBS" olhar target/NOME.jar --jars target/junto
   ```
10. **Escreva como migrar** no `CHANGELOG.md` ou no README da lib: a dependência nova, o que trocar no código, o que passou a ser automático e até quando a linha antiga recebe correção.
11. **Entregue à pessoa.** Ela abre o pull request, e a pipeline publica. Depois, o serviço que esperava a lib roda `consultar` de novo.

## Regras

- **Nunca publique nem rode `mvn deploy`.** Também não reaproveite um número de versão que já saiu.
- **Um jar para cada geração.** Não tente servir Spring Boot 3 e 4, nem `javax` e `jakarta`, com o mesmo jar.
- **Lib não decide pelo serviço.** Não prenda a versão do Spring para quem usa, não traga starter que o serviço não pediu, e deixe o serviço trocar cada peça.
- **Mesmo comportamento.** Defeito antigo fica como está e vira nota na especificação. Função nova é outro pull request.
- **Sem endereço interno, senha ou token** em arquivo, teste ou commit.
- **Um passo de cada vez no terminal.** O que você pede junto, na mesma resposta, roda ao mesmo tempo e sem ordem. Edição, teste e commit que dependem um do outro vão no mesmo comando ou em respostas separadas.

## Pronto quando

Os testes da versão antiga passam na nova, o projeto de teste mostra a lib agindo, toda diferença de API está explicada, `olhar` diz `SERVE` e o texto de como migrar existe.
