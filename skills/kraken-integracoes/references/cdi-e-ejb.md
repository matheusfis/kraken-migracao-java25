# CDI e EJB

As medidas foram feitas com 200 chamadas ao mesmo tempo, 20 de cada vez, no Liberty 17 e no Spring Boot 4.2.1.

## A1 e H1: dado da chamada guardado em campo

Antes, cada chamada tinha o seu objeto:

```java
@Path("/pedidos")
public class PedidoResource {
    @QueryParam("canal") private String canal;     // dado da chamada em campo
    private BigDecimal total = BigDecimal.ZERO;    // conta da chamada em campo
    @Inject private Calculadora calculadora;       // sem escopo: um objeto para cada endpoint criado
}
```

No Spring, `@RestController` e `@Component` são um objeto só. Com 200 chamadas, 199 responderam com o dado de outra.

**Conserte tirando o dado do campo.** Ele vira parâmetro ou variável local:

```java
@RestController
public class PedidoController {
    private final Calculadora calculadora;

    public PedidoController(Calculadora calculadora) {
        this.calculadora = calculadora;
    }

    @GetMapping
    public Resumo resumir(@RequestParam("canal") String canal) {
        BigDecimal total = calculadora.somar(canal);
        ...
    }
}
```

Quando a classe for grande e a mudança for arriscada para esta fase, mantenha um objeto por chamada e deixe a limpeza para o pull request 2:

- no controller: `@Scope("prototype")`
- em quem ele recebe: `@Scope("prototype")` também, porque um prototype dentro de um objeto único é criado uma vez só

## H2: `@Stateless` com dado em campo

Se o método altera um campo e outro método lê, tire o campo. Se não der agora:

```java
@Service
@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)
@Transactional
public class CalculoService { }
```

Resultado medido: 0 de 200 trocadas. Com este proxy, **cada chamada de método** usa um objeto novo. Se a classe conta com o dado de um método para o próximo, isso não serve: passe o dado como parâmetro.

## H3: `@Singleton` do EJB

O servidor atendia um por vez. Contador, cache e número sequencial dependiam disso. Com `@Service`, 20 somas ao mesmo tempo resultaram em 1.

```java
@Service
public class Sequencia {
    private final ReentrantLock vez = new ReentrantLock();
    private int ultimo;

    public int proximo() {
        vez.lock();
        try {
            return ++ultimo;
        } finally {
            vez.unlock();
        }
    }
}
```

Se a classe antiga tinha `@Lock(LockType.READ)` ou `@ConcurrencyManagement(BEAN)`, ela não esperava a vez: não ponha trava.

## H4 e H5: transação

- `@Stateless` e `@Singleton` abriam transação em todo método público. Ponha `@Transactional` na classe.
- Um método herdado de uma classe base não é coberto pelo `@Transactional` da filha. Anote a classe base também.
- `@TransactionAttribute(REQUIRES_NEW)` vira `@Transactional(propagation = Propagation.REQUIRES_NEW)`. `NOT_SUPPORTED` e `NEVER` existem com o mesmo nome.
- `@TransactionManagement(BEAN)` com `UserTransaction` vira `TransactionTemplate`.

## H7: exceção que sai de um EJB

No Liberty, uma `RuntimeException` sem `@ApplicationException` saía do EJB como `EJBException`, com a original dentro, em `getCause()`. O `catch (RegraException e)` e o `ExceptionMapper<RegraException>` não rodavam.

Procure quem conta com isso: `grep -rnE "EJBException|EJBTransactionRolledbackException" src/main/java`.

**Se o serviço trata `EJBException`** (um `ExceptionMapper<EJBException>` que abre a causa, ou um `catch`), copie as peças, que fazem o mesmo embrulho:

```
java "CAMADA/scripts/Camada.java" copiar "BASE/assets/ejb" meu.pacote.ejb
```

| No EJB | Com as peças |
|---|---|
| `@Stateless` | `@EjbAntigo`: é um `@Service` com transação em todo método |
| `EJBException` no `catch` ou no mapper | `EjbException`, das peças. `getCause()` traz a original |
| `@ApplicationException` em `RegraException` | `@EjbAntigo(deAplicacao = RegraException.class)`: sai sem embrulho e não desfaz a transação |
| `@ApplicationException(rollback = true)` | `@EjbAntigo(deAplicacaoQueDesfaz = RegraException.class)`: sai sem embrulho e desfaz |
| `@TransactionAttribute(REQUIRES_NEW)` no método | `@Transactional(propagation = Propagation.REQUIRES_NEW)` no método |

Ligue uma vez, na classe principal: `@Import(FronteiraDoEjb.class)`. O embrulho vale para quem chama de fora da classe, como antes.

**Se ninguém trata `EJBException`**, a exceção virava 500 com a página do servidor. No Spring ela chega inteira, e um tratador que nunca rodava passa a responder 422 ou 409. Olhe a gravação do caso de erro:

1. Ela mostra a resposta do tratador: nada a fazer, a exceção não passava por um EJB.
2. Ela mostra 500: o consumidor recebe 500 hoje. Use as mesmas peças, que mantêm o 500, e anote em `duvidas.md`. Quase sempre é um defeito que alguém vai querer corrigir depois.

## H12: quando o objeto nasce

`@ApplicationScoped` nascia no primeiro uso. `@Service` nasce na subida. Se o `@PostConstruct` chama banco, arquivo ou outro sistema, a queda do vizinho passa a impedir a subida. Use `@Lazy` na classe **e** em quem a recebe:

```java
@Lazy @Service
public class Tabelas {
    @PostConstruct void carregar() { ... }
}

public Consulta(@Lazy Tabelas tabelas) { ... }
```

Com `@Startup` no EJB, ela já nascia na subida: não ponha `@Lazy`.

## Outras peças

| CDI ou EJB | Spring |
|---|---|
| Método `@Produces` | Método `@Bean` em uma classe `@Configuration` |
| `@Named`, `@Qualifier` próprio | `@Qualifier("nome")` |
| `Instance<T>` | `ObjectProvider<T>` |
| `Event<T>.fire()` e `@Observes` | `ApplicationEventPublisher` e `@EventListener`. Os dois são síncronos |
| `@Interceptor` com `@AroundInvoke` | `@Aspect` com `@Around`, e `spring-boot-starter-aspectj` |
| `@Alternative`, `@Specializes` | `@Primary` ou `@Profile` |
| `@PostConstruct`, `@PreDestroy` | Iguais, em `jakarta.annotation` |
| `@Stateful`, `@SessionScoped` | Dúvida para a pessoa: o serviço guarda sessão de quem chama |
