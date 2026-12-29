# Spring Boot 4 para quem faz lib

Fontes: o [guia de migração do Spring Boot 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide), o texto [Modularizing Spring Boot](https://spring.io/blog/2025/10/28/modularizing-spring-boot) e o [guia para quem constrói sobre o Spring Boot](https://github.com/spring-projects/spring-boot/wiki/Building-On-Spring-Boot). Confira neles o que não estiver aqui.

## O mínimo

- O Spring Boot 4 pede Java 17 ou mais novo, Spring Framework 7 e Jakarta EE 11. A lib nova é compilada para Java 25, o mesmo dos serviços migrados. Ela não abre em serviço que roda em Java menor: esse continua na linha antiga.
- O Spring desaconselha com força servir o 3 e o 4 com o mesmo jar, porque pacotes e módulos mudaram.

## Configuração automática

- O arquivo é `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, com uma classe por linha. O `spring.factories` não serve mais para isso: a lib entra no serviço e não faz nada, sem erro.
- A classe leva `@AutoConfiguration` e fica em um pacote que ninguém varre com `@ComponentScan`.
- Cada `@Bean` leva `@ConditionalOnMissingBean`, para o serviço poder trocar. Peça de web leva `@ConditionalOnWebApplication(type = SERVLET)`.
- Propriedade tem prefixo da empresa. `spring`, `server` e `management` são do Spring.
- Um interruptor (`empresa.lib.enabled`) ajuda o serviço a desligar a lib sem tirar a dependência.

## Pacotes que mudaram

O Spring Boot foi dividido em módulos, um por tecnologia: `spring-boot-webmvc`, com o pacote `org.springframework.boot.webmvc`, e assim por diante. Todo import de `org.springframework.boot.autoconfigure.TECNOLOGIA` precisa ser conferido.

| Antes | Agora |
|---|---|
| `org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration` | `org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration` |
| `org.springframework.boot.env.EnvironmentPostProcessor` | `org.springframework.boot.EnvironmentPostProcessor`, também no `spring.factories` |
| `org.springframework.boot.autoconfigure.domain.EntityScan` | `org.springframework.boot.persistence.autoconfigure.EntityScan` |
| `Jackson2ObjectMapperBuilderCustomizer` | `JsonMapperBuilderCustomizer` |
| `com.fasterxml.jackson.databind` e `core` | `tools.jackson`. As anotações continuam em `com.fasterxml.jackson.annotation` |
| `spring-boot-starter-web`, `-aop` | `spring-boot-starter-webmvc`, `-aspectj` |
| `@MockBean`, `@SpyBean` | `@MockitoBean`, `@MockitoSpyBean` |

## Dependências da lib

- Dependa da biblioteca (`spring-webmvc`), e não do starter. Só um starter depende de outro starter.
- O que o serviço já tem, como a API de servlet, entra como `provided` ou `optional`.
- Biblioteca que o Spring Boot já cuida, como `slf4j-api` e Jackson, fica sem versão no pom da lib. A versão antiga presa ali quebra o log ou o JSON do serviço.
- O Spring Boot entra como BOM dentro do `dependencyManagement`. Não peça que o serviço troque de parent.
- Nome de módulo não começa com `spring-boot`. Starter se chama `NOME-spring-boot-starter` e não tem código.

## Java 23 ou mais novo não roda processador de anotação sozinho

O compilador deixou de procurar processadores no classpath. Lombok, MapStruct e os do Spring Boot param de gerar código. O do Spring só gera metadados, e a falta dele não dá erro. Declare cada um em `annotationProcessorPaths`, como no modelo do `pom`.

## Teste

- `ApplicationContextRunner` (ou `WebApplicationContextRunner`), com `AutoConfigurations.of(...)`, prova que a peça entra, que sai quando o serviço tem a dele e que o interruptor funciona.
- A aplicação mínima em porta de verdade prova o que o teste de contexto não vê: o arquivo `.imports` certo, a ordem dos filtros e o cabeçalho na resposta de erro.
