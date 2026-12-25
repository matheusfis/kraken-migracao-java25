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
| JPA do servidor (OpenJPA, EclipseLink) | `spring-boot-starter-data-jpa` | O motor passa a ser o Hibernate. Compare o SQL e o que vem do banco |
| `DataSource` do `server.xml` | `spring-boot-starter-jdbc` e o driver do banco | Tamanho do pool, isolamento e JNDI mudam (H9, H10, H11) |
| JMS do servidor | `spring-boot-starter-jms` e o cliente da fila | O cliente precisa ser a versão `jakarta.jms` |
| `log4j` 1.2 | o Logback que já vem no Spring Boot | Mantenha o formato da linha, porque alguém pode ler esse log |
| `commons-lang` 2, `commons-httpclient` 3 | a versão atual, ou a API do JDK | Só troque o que quebra em Java 25. O resto fica para o pull request 2 |
| JUnit 4 | `spring-boot-starter-webmvc-test` (JUnit 6) | Teste portado mantém as mesmas verificações |
| Arquillian, `jersey-test-framework` | `MockMvc` ou `@SpringBootTest` | O que prova o contrato é a comparação, e não estes testes |

## Bibliotecas da empresa

`Inventario.java --jars DIR` lista os jars que usam `javax` do Java EE, classes internas do JDK ou classes do WebSphere. Para cada um:

1. Existe versão nova com `jakarta`? Use.
2. Não existe, e o jar só tem anotações ou classes simples? Converta o jar com o Eclipse Transformer ou com a ferramenta de migração do Tomcat, e publique com outro nome de versão.
3. Usa API do Liberty, do WebSphere ou do JAX-RS por dentro? Não tem conversão automática. Registre a dúvida com o nome do jar, quem o usa e o que ele faz.

Não copie o código de uma biblioteca da empresa para dentro do serviço sem uma pessoa decidir.
