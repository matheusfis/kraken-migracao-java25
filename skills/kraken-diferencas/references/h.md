# H. Injeção, EJB e banco

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## H1 Classe injetada sem escopo declarado

- **Procure:** Classe que entra por `@Inject` sem `@ApplicationScoped` nem `@RequestScoped`, ou com `@Dependent`.
- **Serviço antigo:** O CDI cria um objeto para cada lugar que recebe. Em 200 chamadas, nenhuma recebeu dado de outra.
- **Spring MVC, sem ajuste:** Com `@Component`, um objeto só: 199 de 200 chamadas responderam com o dado de outra.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Tirar o dado da chamada do campo. Até tirar: `@Scope("prototype")`, com o endpoint criado a cada chamada (A1): 0 de 200.
- **Quem resolve no MVC (D05):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [CDI, 2.4.4](https://jakarta.ee/specifications/cdi/4.1/jakarta-cdi-spec-4.1.html); [Spring e JSR-330](https://docs.spring.io/spring-framework/reference/core/beans/standard-annotations.html)

## H2 EJB `@Stateless` com dado em campo

- **Procure:** `@Stateless` que altera um campo dentro do método.
- **Serviço antigo:** O servidor nunca põe duas chamadas no mesmo objeto ao mesmo tempo: 0 de 200 trocadas.
- **Spring MVC, sem ajuste:** Com `@Service`, 199 de 200 trocadas.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Tirar o dado do campo, ou `@Scope(value = "prototype", proxyMode = TARGET_CLASS)`: 0 de 200.
- **Quem resolve no MVC (D05):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [EJB, 4.10.13](https://jakarta.ee/specifications/enterprise-beans/4.0/jakarta-enterprise-beans-spec-core-4.0.html)

## H3 EJB `@Singleton` atende um por vez

- **Procure:** `javax.ejb.Singleton` com contador, cache ou número sequencial.
- **Serviço antigo:** 20 somas ao mesmo tempo resultam em 20.
- **Spring MVC, sem ajuste:** Com `@Service`, todas entram juntas e o resultado foi 1: 19 somas se perderam.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Trava no código (`ReentrantLock`) nos métodos que mudam estado: voltou a 20, no mesmo tempo do antigo.
- **Quem resolve no MVC (D05):** trava com `ReentrantLock` nos métodos que mudam estado
- **Situação:** Testado. Fonte: [EJB, 4.8.5](https://jakarta.ee/specifications/enterprise-beans/4.0/jakarta-enterprise-beans-spec-core-4.0.html)

## H4 Transação que o EJB abria sozinho

- **Procure:** `@Stateless` ou `@Singleton` que grava no banco, sem nada escrito sobre transação.
- **Serviço antigo:** Todo método público roda em transação. Um erro de execução desfaz o que foi gravado.
- **Spring MVC, sem ajuste:** Sem transação: a linha gravada antes do erro fica no banco.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `@Transactional` na classe: a linha foi desfeita. `jakarta.transaction.Transactional` também funcionou.
- **Quem resolve no MVC (D05):** `@Transactional` na classe
- **Situação:** Testado. Fonte: [EJB, 8.3.7](https://jakarta.ee/specifications/enterprise-beans/4.0/jakarta-enterprise-beans-spec-core-4.0.html); [Spring, `@Transactional`](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)

## H5 Método herdado fora da transação

- **Procure:** Classe com `@Transactional` que herda de uma classe base um método que grava.
- **Serviço antigo:** O método herdado também roda em transação.
- **Spring MVC, sem ajuste:** O `@Transactional` da filha não cobre o método da classe base: a linha fica no banco.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Anotar também a classe base, ou redeclarar o método na filha.
- **Quem resolve no MVC (D05):** `@Transactional` também na classe base
- **Situação:** Testado. Fonte: [Spring, `@Transactional`](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)

## H6 `getConnection()` direto no `DataSource`

- **Procure:** `dataSource.getConnection()` dentro de código que deveria estar em transação.
- **Serviço antigo:** A conexão entra na transação do servidor.
- **Spring MVC, sem ajuste:** Abre outra conexão, fora da transação do Spring: a linha fica no banco mesmo com `@Transactional`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `JdbcTemplate`, ou `TransactionAwareDataSourceProxy` em volta do `DataSource`. Com os dois a linha foi desfeita.
- **Quem resolve no MVC (D07):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Spring, conexões](https://docs.spring.io/spring-framework/reference/data-access/jdbc/connections.html)

## H7 Exceção que sai de um EJB

- **Procure:** `catch` ou `ExceptionMapper` de `EJBException`, ou de uma `RuntimeException` lançada dentro de um EJB, sem `@ApplicationException`.
- **Serviço antigo:** O servidor embrulha em `EJBException`: o `catch` e o tratador não rodam, e a resposta é 500.
- **Spring MVC, sem ajuste:** A exceção chega inteira: o `catch` e o tratador passam a rodar, e a resposta vira 200 ou 422.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `@EjbAntigo` e `EjbException`, da skill `kraken-integracoes`: a exceção chega embrulhada como antes. Conferido no segundo serviço de exemplo, com as regras que respondem 409 e 500.
- **Quem resolve no MVC (D05):** `@EjbAntigo` e `EjbException`, da skill kraken-integracoes, se o código trata `EJBException` ou se a gravação do erro mostra 500
- **Situação:** Testado. Fonte: [EJB, 9](https://jakarta.ee/specifications/enterprise-beans/4.0/jakarta-enterprise-beans-spec-core-4.0.html)

## H8 Exceção verificada não desfaz a gravação

- **Procure:** Método transacional que lança uma `Exception` que não é `RuntimeException`.
- **Serviço antigo:** A linha fica no banco.
- **Spring MVC, sem ajuste:** Igual, enquanto ninguém ligar `rollbackFor` ou `ALL_EXCEPTIONS`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** Nada a fazer. A documentação do Spring sugere `ALL_EXCEPTIONS`, menos para quem depende da regra do EJB, que é o caso aqui.
- **Quem resolve no MVC (D05):** nada a fazer: não ligar `rollbackFor` nem `ALL_EXCEPTIONS`
- **Situação:** Testado. Fonte: [Spring, `@Transactional`](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)

## H9 Isolamento da transação

- **Procure:** `dataSource` do `server.xml` sem `isolationLevel`, com DB2, Derby, Informix, SQL Server ou Sybase.
- **Serviço antigo:** `REPEATABLE_READ`. Nos outros bancos, Oracle entre eles, `READ_COMMITTED`.
- **Spring MVC, sem ajuste:** O padrão do driver. Com Derby, foi `READ_COMMITTED`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `spring.datasource.hikari.transaction-isolation`. Funcionou.
- **Quem resolve no MVC (D07):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Liberty, `dataSource`](https://openliberty.io/docs/latest/reference/config/dataSource.html); [HikariCP](https://github.com/brettwooldridge/HikariCP)

## H10 Quantidade de conexões com o banco

- **Procure:** `connectionManager` do `server.xml`, ou a falta dele.
- **Serviço antigo:** 50 conexões. Com threads de sobra no servidor, 40 chamadas segurando a conexão por 0,3 s terminaram em 0,35 s.
- **Spring MVC, sem ajuste:** 10 conexões. As mesmas 40 chamadas levaram 1,2 s.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `spring.datasource.hikari.maximum-pool-size=50`: 0,34 s. A espera máxima é de 30 s nos dois.
- **Quem resolve no MVC (D07):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Liberty, `connectionManager`](https://openliberty.io/docs/latest/reference/config/connectionManager.html); [HikariCP](https://github.com/brettwooldridge/HikariCP)

## H11 Valor ou `DataSource` buscado por JNDI

- **Procure:** `@Resource(lookup = ...)`, `new InitialContext()`, `jndiEntry` no `server.xml`.
- **Serviço antigo:** Funciona.
- **Spring MVC, sem ajuste:** Com `@Resource`, o serviço não sobe. Com `InitialContext`, o erro só aparece na chamada: `NoInitialContextException`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Passar o valor para `application.properties` ou variável de ambiente e ler com `@Value` ou `@ConfigurationProperties`.
- **Quem resolve no MVC (D07):** valor em `application.properties`, lido com `@Value` ou `@ConfigurationProperties`
- **Situação:** Testado. Fonte: Medição própria

## H12 Objeto criado antes da hora

- **Procure:** `@ApplicationScoped` com `@PostConstruct` que chama banco, arquivo ou outro serviço.
- **Serviço antigo:** Criado no primeiro uso.
- **Spring MVC, sem ajuste:** Criado quando o serviço sobe. Se o outro lado estiver fora do ar, o serviço não sobe.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `@Lazy` na classe e em quem a recebe.
- **Quem resolve no MVC (D05):** `@Lazy` na classe e em quem a recebe
- **Situação:** Testado. Fonte: [Spring, `@Lazy`](https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-lazy-init.html)

## H13 Motor do JPA

- **Procure:** `EntityManager` com `jpa-2.1` ou `jpa-2.2` no `server.xml` e sem `<provider>` no `persistence.xml`.
- **Serviço antigo:** EclipseLink: corta os espaços do fim de coluna `CHAR`, começa `@Version` em 1 e trata `setMaxResults(0)` como sem limite.
- **Spring MVC, sem ajuste:** Hibernate: `CHAR(80)` volta com 80 letras, `@Version` começa em 0, `setMaxResults(0)` não traz nada e `2.5` vira `2.500`. Tudo com status 200.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Manter o EclipseLink, com a peça da skill `kraken-integracoes`: as 222 respostas ficaram iguais nesses pontos.
- **Quem resolve no MVC (D07):** manter o EclipseLink, com a peça `assets/eclipselink` da skill kraken-integracoes
- **Situação:** Testado. Fonte: Medição própria

## H14 Interceptador de CDI ou EJB

- **Procure:** `@Interceptor` com `@AroundInvoke`, ou `@Interceptors` na classe ou no método.
- **Serviço antigo:** Roda em volta do método: pode trocar a resposta, a exceção ou barrar a chamada. Medido com CDI.
- **Spring MVC, sem ajuste:** Não roda, e nada avisa: com as anotações em `jakarta`, o código compila e o serviço sobe.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `@Aspect` com `@Around`, da skill kraken-integracoes.
- **Quem resolve no MVC (D05):** `@Aspect` com `@Around`, da skill kraken-integracoes
- **Situação:** Testado. Fonte: Medição própria
