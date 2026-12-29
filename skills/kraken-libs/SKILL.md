---
name: kraken-libs
description: Trata as libs da empresa na migração de um serviço para Java 25 com Spring Boot 4. Lista as libs corporativas do pom.xml, pergunta à pessoa se cada uma fica, é trocada por outra ou sai, e só depois da resposta consulta o repositório Maven da empresa (JFrog Artifactory) para achar a versão que serve. Traz a ferramenta Libs.java. Use logo depois do inventário, ao decidir a D06, ou quando alguém perguntar se uma lib interna já tem versão para Java 25, Spring Boot 4 ou jakarta.
---

# Libs da empresa

Uma lib da empresa pode ter mudado de nome, sido trocada por outra ou deixado de ser recomendada. Isso não está no código nem no repositório Maven. Por isso a ordem é fixa: **primeiro a pessoa responde, depois se consulta o repositório**.

`BASE` é o "Base directory" que aparece quando esta skill carrega. Rode tudo na raiz do serviço, com JDK 17 ou mais novo.

## Passos

1. **Descubra quais groupId são da empresa.** Copie antes as dependências, se ainda não copiou:

   ```
   mvn -q dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/libs"
   java "BASE/scripts/Libs.java" listar
   ```

   Ele mostra os groupId e aponta os que parecem da empresa. Confirme com a pessoa: "Além destes, algum outro é da empresa?".

2. **Escreva uma dúvida por lib** no `proposal.md`:

   ```
   java "BASE/scripts/Libs.java" listar --empresa GRUPO --gravar
   ```

   Entram as libs declaradas, o parent, os BOMs e os plugins da empresa, com o lugar onde o código usa cada uma. Se ele avisar que o `server.xml` carrega libs, abra o arquivo e escreva à mão uma dúvida igual para cada lib da empresa que achar ali.

3. **Pergunte agora, no chat, uma vez só, com todas as libs juntas.** Para cada uma, diga onde ela é usada e peça uma destas respostas:

   | Resposta | Quando | O que acontece depois |
   |---|---|---|
   | `manter` | A lib continua sendo a recomendada | Procuro a versão nova dela |
   | `trocar por groupId:artifactId` | Ela foi trocada por outra | Procuro a versão da outra |
   | `sem lib: o que usar no lugar` | A arquitetura recomenda outro caminho | Não procuro nada. O caminho vai para a D06 |

   Quando a linha diz que a lib "age sozinha", conte o que ela publica hoje: a rota, o cabeçalho ou o texto de erro, que estão no inventário com o código E23. Trocar ou tirar essa lib muda a API, e a pessoa precisa saber disso antes de responder.

   Não recomende `manter` só porque a lib está no código. Se a pessoa não sabe, a dúvida fica aberta, e quem sabe é o time de arquitetura ou o dono da lib.

4. **Passe a resposta para a linha da dúvida**, com as palavras da pessoa, o nome dela e a data: `- [x] DUVIDA-06: ... Resposta: manter (Nome Sobrenome, dd/mm/aaaa)`. Só escreva o que ela respondeu neste chat. Sem resposta, a linha fica `- [ ]`, e você segue no que não depende dela.

5. **Consulte o repositório:**

   ```
   java "BASE/scripts/Libs.java" consultar
   ```

   Ele pula as libs sem resposta. Nas outras, baixa a lista de versões, olha da mais nova para a mais antiga e escreve `relatorios/libs.md`. O que cada resultado quer dizer e o que fazer está em [references/resultados.md](references/resultados.md).

   Não use o `olhar` nesta etapa: em `target/libs` estão as dependências do serviço antigo, e ele acusaria falta do que só entra com o Spring Boot 4.

6. **Escreva a D06** do `design.md`. A linha `Libs da empresa:` resume o que acontece com cada lib e diz quem respondeu. Abaixo dela vai uma linha por lib, com o nome completo:

   ```
   Libs da empresa: lib fica, na versão 3.0.1. Confirmado por: Nome Sobrenome
   - `grupo:lib` 1.4.2 -> `grupo:lib` 3.0.1. DUVIDA-06. SERVE: compilada para Java 25, pede Spring Boot 4.1. Hoje põe o cabeçalho X em toda resposta (src/main/java/x/Classe.java:12): casos ROTA-001-ok e GERAL-v-rota-inexistente.
   ```

   O campo `**Novo:**` leva uma frase na própria linha, como "cada lib na versão que a consulta aprovou". Só com a lista embaixo, o `Espec.java conferir` recusa.

   Diga o que a lib faz hoje na resposta do serviço e que caso gravado prova. Lib que age sozinha, como filtro ou tratador de erro, precisa de caso de sucesso e de erro.

7. **Confira:** `java "BASE/scripts/Libs.java" conferir --empresa GRUPO` termina com código 0.

## Se o serviço não usa lib da empresa

Escreva os groupId que ele usa e pergunte: "Algum destes é da empresa?". Com o não, a linha da D06 fica `Libs da empresa: nenhuma. Confirmado por: Nome Sobrenome`. O nome é de quem respondeu neste chat: sem resposta, deixe `Libs da empresa: PREENCHER`.

## Se a pessoa não responder agora

Se a sessão não deixa perguntar no meio, a sua mensagem final é a pergunta. Escreva uma linha por lib: o nome, onde é usada, o que ela publica sozinha e as três respostas possíveis. Dizer só que há dúvidas no arquivo não basta, porque a pessoa lê o chat e não abre o `proposal.md`.

Deixe `PREENCHER-D06-NOVO` e `Libs da empresa: PREENCHER` no `design.md` e siga nos outros passos da especificação. Assim o `Espec.java conferir` não deixa aprovar sem a consulta. No fim, avise: "Quando responder às libs, volte a este agente e peça para continuar pela D06". Essa é a única pendência que pode sobrar além das dúvidas.

## Na implementação

1. Use a lib e a versão que estão na D06, e nenhuma outra. Se ela não baixar, é dúvida.
2. Depois de montar o `pom.xml`, copie as dependências do serviço novo e olhe o jar ao lado delas: `java "BASE/scripts/Libs.java" olhar target/libs/LIB.jar --jars target/libs`.
3. Suba o serviço e veja se a lib agiu: o cabeçalho, o log ou o erro que ela põe aparece na comparação. Lib que entra e não faz nada não dá erro nenhum.

## Armadilhas

- **Acesso negado não é lib inexistente.** Quando o relatório diz "Não sei se existe versão", conte à pessoa o motivo que ele deu e pare essa lib. Nunca escreva uma versão que a ferramenta não viu.
- **Credencial.** Quem entra no repositório é o Maven, com o `settings.xml` da pessoa. Não abra esse arquivo, não peça token no chat e não escreva o endereço do repositório na especificação.
- **A versão nova pode ligar o que a antiga não ligava.** O relatório diz "liga sozinha" e a classe. Abra essa classe no jar novo e veja que filtro, tratador ou rota ela cria. O que o serviço não tinha é desligado, ou vira dúvida.
- **`SERVE` não é prova de comportamento igual.** A versão nova pode ter mudado um cabeçalho, um texto de erro ou um tempo limite. Quem prova é a comparação.
- **Lib de carona** não ganha dúvida, a não ser que o código use uma classe dela. Se a dona sair, veja se alguém ainda precisa da outra.
- **Não copie o código da lib** para dentro do serviço sem uma pessoa decidir.

## Pronto quando

Toda lib da empresa tem resposta de uma pessoa, consulta feita e uma linha na D06 com o caso que prova.
