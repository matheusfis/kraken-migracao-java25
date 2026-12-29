# Que dependência substitui qual

Versão: deixe o Spring Boot escolher (sem `<version>`) tudo o que ele gerencia. Confira o resultado com `mvn dependency:tree`.

## Sai, porque o servidor fornecia

| Antes | Depois |
|---|---|
| `javax:javaee-api`, `javax:javaee-web-api`, `net.wasdev.wlp.*`, `com.ibm.websphere.*` | nada |
| `javax.ws.rs-api`, `jaxrs-api`, `jersey-*`, `resteasy-*`, `cxf-rt-frontend-jaxrs` | `spring-boot-starter-webmvc` (com D01 em CXF, veja `kraken-rotas-cxf`) |
| `javax.servlet-api` | vem com `spring-boot-starter-webmvc`, como `jakarta.servlet` |
| `cdi-api`, `javax.inject` | injeção do Spring. Para manter `@Inject`, `jakarta.inject:jakarta.inject-api` |
| `javax.ejb-api` | `@Service` e `@Transactional`. Leia antes `kraken-integracoes`: a troca não é direta |

## Muda de nome ou de versão

| Antes | Depois | Cuidado |
|---|---|---|
| `validation-api` 1.1, `hibernate-validator` 5 | `spring-boot-starter-validation` | `@NotEmpty`, `@NotBlank` e `@Email` passam a vir de `jakarta.validation.constraints` |
| `jackson-mapper-asl`, `jackson-core-asl` (`org.codehaus.jackson`) | `spring-boot-starter-jackson` | As anotações antigas não valem no Jackson 3. Leia `kraken-json` antes de trocar o import |
| `jackson-databind` 2 (`com.fasterxml.jackson.databind`) | `spring-boot-starter-jackson` | No Jackson 3 o pacote é `tools.jackson`. As anotações continuam em `com.fasterxml.jackson.annotation` |
| `jaxb-api`, JAXB do JDK 8 | `jakarta.xml.bind:jakarta.xml.bind-api` e `org.glassfish.jaxb:jaxb-runtime` | O JDK 25 não traz mais o JAXB |
| `javax.mail` | `spring-boot-starter-mail` | |
| JPA do servidor (EclipseLink ou OpenJPA) | O mesmo motor de hoje, e não o Hibernate que o `spring-boot-starter-data-jpa` traz | Trocar o motor muda resposta sem dar erro. Veja `jpa.md`, na skill `kraken-integracoes` |
| `DataSource` do `server.xml` | `spring-boot-starter-jdbc` e o driver do banco | Tamanho do pool, isolamento e JNDI mudam (H9, H10, H11) |
| JMS do servidor | `spring-boot-starter-jms` e o cliente da fila | O cliente precisa ser a versão `jakarta.jms` |
| `log4j` 1.2 | o Logback que já vem no Spring Boot | Mantenha o formato da linha, porque alguém pode ler esse log |
| `commons-lang` 2, `commons-httpclient` 3 | a versão atual, ou a API do JDK | Só troque o que quebra em Java 25. O resto fica para o pull request 2 |
| Banco embutido dos testes (Derby, H2, HSQLDB) | a versão que o serviço já usa, se ela sobe no Java 25 | No Derby 10.15 ou mais novo, o driver fica em outro jar: acrescente `derbytools`. Se o script de carga tem acento e o serviço roda com outro `file.encoding`, use `spring.sql.init.encoding=UTF-8` |
| JUnit 4 | `spring-boot-starter-webmvc-test` (JUnit 6) | Teste portado mantém as mesmas verificações |
| Arquillian, `jersey-test-framework` | `MockMvc` ou `@SpringBootTest` | O que prova o contrato é a comparação, e não estes testes |

## Bibliotecas da empresa

A D06 do `design.md` já diz que lib entra, em que versão e por quê. Use essa, e nenhuma outra. Quem escreveu perguntou antes a uma pessoa e consultou o repositório Maven, com a skill `kraken-libs`.

- **Não baixou, ou só existe para `javax`:** registre em `duvidas.md`, com o nome da lib e o erro. Não troque de versão nem converta o jar por conta própria.
- **A lib precisa de versão nova:** é trabalho no repositório dela, com a skill `kraken-atualizar-lib`.
- **Não copie o código** de uma biblioteca da empresa para dentro do serviço sem uma pessoa decidir.
