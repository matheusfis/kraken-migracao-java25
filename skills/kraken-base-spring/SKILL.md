---
name: kraken-base-spring
description: Monta a base do projeto novo em Spring Boot 4 com Java 25 para um serviço que era um WAR no WebSphere Liberty. Cobre pom.xml, troca de dependências javax por jakarta, classe principal, application.properties com porta, endereço base e limites iguais aos do Liberty, textos de validação e o serviço antigo guardado ao lado. Use na primeira tarefa da implementação, quando o projeto não compila ou não sobe em Java 25, ou para decidir que dependência substitui outra.
---

# Base do projeto novo

O serviço deixa de ser um WAR dentro do Liberty e passa a ser um JAR que sobe sozinho, na mesma infraestrutura. Tudo o que o `server.xml` fazia precisa ter um lugar no projeto novo, senão some sem avisar.

A migração acontece no mesmo repositório e no mesmo módulo. O código antigo sai da pasta, mas continua acessível por uma tag do Git.

## Passos

1. **Guarde o serviço antigo.** Ele será chamado de novo durante a migração.

   ```
   git tag antes-do-java25
   git worktree add ../servico-antigo antes-do-java25
   ```

   Se a tag já existe, siga em frente.

2. **Confira as ferramentas.** `java -version` e `mvn -version` precisam mostrar o Java 25 para compilar o serviço novo. Se a máquina tem mais de um Java, aponte `JAVA_HOME` para o 25 só no comando do Maven.

3. **Confira se as versões existem no repositório Maven da empresa** antes de escrever o `pom.xml`:

   ```
   mvn -q dependency:get -Dartifact=org.springframework.boot:spring-boot-starter-webmvc:4.2.1
   ```

   Use a versão 4 estável mais nova que esse repositório tiver. Se nenhuma 4 estiver lá, pare e registre a dúvida: é um pedido para quem cuida do repositório, e não algo para contornar.

4. **Escreva o `pom.xml`** a partir de [assets/pom.xml](assets/pom.xml). Se o projeto é obrigado a usar um `parent` da empresa, mantenha o `parent` e importe o Spring Boot como BOM. O modelo mostra as duas formas.

5. **Troque as dependências** com a tabela de [references/dependencias.md](references/dependencias.md). Remova o que o servidor fornecia (`provided`). Não leve dependência que ninguém usa.

6. **Crie a classe principal** na raiz dos pacotes do serviço, para o Spring achar as classes abaixo dela:

   ```java
   @SpringBootApplication
   public class Aplicacao {
       public static void main(String[] args) {
           TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
           Locale.setDefault(Locale.of("pt", "BR"));
           SpringApplication.run(Aplicacao.class, args);
       }
   }
   ```

   As duas linhas de fuso e idioma entram já nesta tarefa, com os valores do `jvm.options` antigo. Sem elas, data e texto de erro mudam conforme a máquina. Se o antigo não os fixava nesse arquivo, não escreva as linhas: o serviço novo segue a mesma variável ou o mesmo sistema de hoje.

   Teste não passa pelo `main`. Se um teste confere data ou texto, repita os valores no `pom.xml`, no `argLine` do `maven-surefire-plugin`: `-Duser.timezone=America/Sao_Paulo -Duser.language=pt -Duser.country=BR`.

7. **Copie [assets/application.properties](assets/application.properties)** para `src/main/resources/` e troque os valores marcados. Cada linha repõe algo que o Liberty fazia. Não apague linha sem saber qual código da tabela ela atende.

8. **Troque os pacotes** `javax.*` do Java EE por `jakarta.*`. Continuam como `javax` os que são do próprio JDK: `javax.sql`, `javax.crypto`, `javax.net`, `javax.naming`, `javax.management`, `javax.xml` (menos `javax.xml.bind`, `javax.xml.ws` e `javax.xml.soap`), `javax.security.auth` e `javax.transaction.xa`.

9. **Suba e chame uma rota.** O `Servico.java` da skill `kraken-comparacao` monta, sobe, espera, faz a chamada e para o serviço:

   ```
   java "PASTA_DA_KRAKEN_COMPARACAO/scripts/Servico.java" rodar --montar --porta 8080 -- curl -s -i http://localhost:8080/RAIZ/ROTA
   ```

## Textos de validação

O texto padrão das regras (`must not be null`, por exemplo) mudou, e muita API devolve esse texto no corpo do erro. Abra uma gravação de erro de validação e copie o arquivo que tem o mesmo texto:

| O texto gravado do `@NotNull` | Copie |
|---|---|
| `may not be null`, e o do `@Pattern` é `must match the following regular expression` | `assets/validacao/liberty-beanValidation-1.1.properties` (validador do servidor) |
| `may not be null`, e o do `@Pattern` é `must match "..."` | `assets/validacao/hibernate-validator-5.properties` |
| `não pode ser nulo` | `assets/validacao/hibernate-validator-5_pt_BR.properties` |

O nome no projeto é sempre `src/main/resources/ValidationMessages.properties`. Copie o arquivo inteiro: a chave que faltar sai no idioma da máquina, e não no da gravação. Se o projeto já tem um arquivo com esse nome, junte os dois, e valem as linhas do projeto. Se a gravação tem outro texto, escreva a chave com o texto da gravação.

## Armadilhas

- **`spring-boot-starter-parent` liga a opção `-parameters` do compilador.** Com isso, o nome do parâmetro aparece no caminho do erro de validação (`criar.pedido.valor` no lugar de `criar.arg0.valor`). Se uma gravação mostra `arg0`, monte o texto no tratador de erro. Não desligue a opção no caminho Spring MVC.
- **Starter a mais muda o comportamento.** O Spring Security, por exemplo, passa a exigir login em tudo. Só entra se a decisão D08 pedir.
- **DevTools, página de erro com detalhes e console de banco** não entram no projeto.
- **Classes da empresa em outro pacote** não são achadas pelo Spring. Use `@Import` nas classes certas. Não abra a busca de componentes para a biblioteca inteira.
- **Arquivos em `src/main/webapp`** (HTML, JSON, imagens) eram servidos pelo Liberty e não vão para o JAR (E27). Leve todos para `src/main/resources/webapp`, com as mesmas pastas, menos `WEB-INF` e `META-INF`: a camada da skill `kraken-rotas-mvc` responde por eles como antes. Na pasta `static` do Spring mudam o tipo, o cache e os verbos aceitos.
- **O `web.xml` não é lido**, e nada avisa. Filtro, servlet, página de erro, tempo de sessão e parâmetro de contexto precisam de um lugar novo: veja `servlets.md`, nas referências da skill `kraken-rotas-mvc`.
- **Página `/`, `/health`, `/metrics` e `/openapi`** eram do servidor. Veja `kraken-operacao`.

## Pronto quando

- `mvn -q -DskipTests package` termina sem erro em Java 25, e o serviço sobe com `java -jar`.
- Nenhum `import javax.` do Java EE sobrou. Confira: `grep -rnE "import javax\.(ws|servlet|inject|enterprise|ejb|persistence|validation|annotation|jms|mail|transaction\.[A-Z]|xml\.bind|xml\.ws)" src/main` não devolve nada.
- O serviço responde no endereço base antigo e na porta antiga. Nesta altura, um caminho que não existe ainda responde com o JSON de erro do Spring: a camada da skill `kraken-rotas-mvc` tira isso.
