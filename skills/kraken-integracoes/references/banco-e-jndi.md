# Banco, transação e JNDI

## Do `server.xml` para o `application.properties`

| No `server.xml` | No projeto novo |
|---|---|
| `<dataSource jndiName="jdbc/x">` | `spring.datasource.url`, `username` e `password`, com os valores vindos de variável de ambiente |
| `<connectionManager maxPoolSize="N"/>`, ou nada | `spring.datasource.hikari.maximum-pool-size=N`. Sem a linha, o Liberty usava **50** e o Spring usa **10** (H10) |
| `connectionTimeout` do `connectionManager`, ou nada | `spring.datasource.hikari.connection-timeout`. O padrão é 30 segundos nos dois |
| `isolationLevel`, ou nada | `spring.datasource.hikari.transaction-isolation`. Sem a linha, com DB2, Derby, Informix, SQL Server ou Sybase, o Liberty usava `TRANSACTION_REPEATABLE_READ` (H9). Nos outros bancos, `TRANSACTION_READ_COMMITTED` |
| `<jndiEntry jndiName="config/taxa" value="1.99"/>` | `app.taxa=${TAXA:1.99}`, lido com `@Value("${app.taxa}")` ou `@ConfigurationProperties` (H11) |
| `<authData>`, senha com `{xor}` ou `{aes}` | O segredo sai do repositório. `{xor}` não é proteção: avise a pessoa se achar um em commit |

Antes de copiar o tamanho do pool, some as instâncias: 50 conexões em 4 instâncias são 200 no banco, como hoje. Não aumente nem diminua sem falar com quem cuida do banco.

`new InitialContext().lookup(...)` compila e só falha na chamada. Procure todos: `grep -rnE "InitialContext|@Resource" src/main/java`.

## H6: conexão aberta à mão

```java
try (Connection c = dataSource.getConnection()) { ... }   // no Spring, fora da transação
```

No Liberty, essa conexão entrava na transação do servidor. No Spring, ela é outra conexão, e o que ela grava fica no banco mesmo se o método falhar. Escolha um:

- `JdbcTemplate` no lugar do `getConnection()`, se a classe já vai ser reescrita;
- um `DataSource` que respeita a transação, se o código de SQL vai ficar como está:

  ```java
  @Bean
  DataSource dataSourceNaTransacao(HikariDataSource real) { return new TransactionAwareDataSourceProxy(real); }
  ```

  Use o proxy só nas classes que abrem conexão à mão.

## A prova da transação

A comparação de respostas não vê o que ficou no banco. Para cada método que grava, escreva um teste que:

1. força um erro **depois** da gravação (um valor que viola uma regra seguinte, ou uma dependência de teste que lança erro);
2. chama a rota;
3. conta as linhas no banco.

O número precisa ser o mesmo do serviço antigo com o mesmo erro. Rode o mesmo passo contra os dois.

## Mais de um banco na mesma transação

Se o serviço grava em dois bancos, ou em banco e fila, dentro da mesma transação, o Liberty podia usar transação distribuída. O Spring não faz isso sozinho. Pare e registre a dúvida: é uma decisão de arquitetura.
