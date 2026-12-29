---
name: kraken-integracoes
description: Leva para o Spring o que o WebSphere Liberty fazia por trás do código. Cobre injeção CDI e escopos, EJB (@Stateless, @Singleton, @Schedule, EJBException), transação, DataSource e pool de conexões, JNDI, JPA (EclipseLink ou Hibernate), filas JMS e chamadas HTTP ou SOAP a outros sistemas. Use quando uma classe tiver @Inject, @EJB, @Resource ou @PersistenceContext, quando a comparação falhar só com chamadas ao mesmo tempo, quando um dado ficar gravado depois de um erro, quando um texto voltar com espaços no fim ou um número com casas a mais, ou quando mudar a chamada a outro sistema.
---

# Injeção, transação, banco e outros sistemas

No Liberty, o servidor decidia quantos objetos existiam, quem esperava a vez, quando a transação abria e quantas conexões havia. Nada disso aparece na resposta de uma chamada sozinha. Por isso a troca direta de anotação passa em todos os testes simples e falha com muita gente usando ao mesmo tempo.

## Passos

1. **Veja os sinais** A1 e H1 a H13 no `inventario.md` e a decisão de cada um no `design.md` (D05 e D07).
2. **Escolha o arquivo** pelo que a classe usa e leia só ele:

   | A classe usa | Leia |
   |---|---|
   | `@Inject`, `@Produces`, escopos, `@EJB`, `@Stateless`, `@Singleton`, `@PostConstruct`, `@Interceptor` | [references/cdi-e-ejb.md](references/cdi-e-ejb.md) |
   | `DataSource`, SQL, `@Resource`, `InitialContext`, `server.xml` com `dataSource` ou `jndiEntry` | [references/banco-e-jndi.md](references/banco-e-jndi.md) |
   | `EntityManager`, `@Entity`, `persistence.xml` | [references/jpa.md](references/jpa.md), depois do arquivo de banco |
   | `ClientBuilder`, `HttpURLConnection`, Apache HttpClient, SOAP, `@MessageDriven`, `@Schedule`, `@Asynchronous` | [references/chamadas-filas-e-agenda.md](references/chamadas-filas-e-agenda.md) |

3. **Traduza a classe** e tire do campo o dado que é de uma chamada só.
4. **Prove com chamadas ao mesmo tempo:** `Contrato.java comparar` sem `--juntas 0`. Para transação, faça o teste do erro forçado descrito em `banco-e-jndi.md`.
5. **Se a classe chama outro sistema**, compare as chamadas com o espião (`comparar-saidas`).

## A tradução mais usada

| No Liberty | No Spring | Cuidado |
|---|---|---|
| Classe de endpoint (`@Path`) | `@RestController` | Era um objeto por chamada. No Spring é um só para todas (A1) |
| `@Inject` | Construtor com campos `final` | |
| `@ApplicationScoped`, `@javax.inject.Singleton` | `@Service` ou `@Component` | Nascia no primeiro uso, e agora nasce na subida (H12) |
| `@RequestScoped` | `@Component` com `@RequestScope` | Funciona igual, pelo proxy |
| Sem escopo, ou `@Dependent` | `@Component`, se não guarda dado em campo | Se guarda, veja H1 |
| `@Stateless` | `@Service` com `@Transactional` | O servidor nunca punha duas chamadas no mesmo objeto (H2) e abria transação em todo método (H4) |
| `@Singleton` do EJB | `@Service` com `ReentrantLock` | Atendia um por vez (H3) |
| `@Resource(lookup = "...")` | `@Value` ou `@ConfigurationProperties` | O valor sai do `server.xml` (H11) |
| JPA do servidor (`jpa-2.1`) | O mesmo motor, EclipseLink, com a peça `assets/eclipselink` | O padrão do Spring é o Hibernate, que muda respostas sem dar erro (H13) |

## Armadilhas

- **`@Transactional` só funciona em chamada que vem de fora da classe.** Um método que chama outro da mesma classe não abre transação. No EJB era igual.
- **Exceção que saía de um EJB chegava embrulhada** em `EJBException`, e o tratador do serviço não rodava (H7). No Spring ela chega inteira, e a resposta pode passar de 500 para 422. Se o serviço trata `EJBException`, use as peças de `assets/ejb`.
- **Exceção verificada não desfaz a transação** nos dois mundos (H8). Não ligue `rollbackFor` nem `RollbackOn.ALL_EXCEPTIONS`.
- **Chamada a outro sistema: troque o cliente JAX-RS pelo `ClienteComoAntes`, da camada, e não por um `RestClient` comum** (H15 a H19). O comum muda o endereço, os cabeçalhos e o JSON, espera sem limite e transforma o 404 do vizinho em 500 para quem chama. Leia "Cliente HTTP" em `references/chamadas-filas-e-agenda.md`.
- **`spring.jpa.open-in-view` vem ligado.** Desligue: ele segura a conexão do banco até o fim da resposta.
- **Biblioteca que vinha de carona.** O Hibernate trazia o `jaxb-runtime`. Sem ele, declare o que o serviço usa.
- **Objeto novo por chamada custa pouco.** Quando houver dúvida entre um objeto só e um por chamada, comece por um por chamada e simplifique no pull request 2.

## Pronto quando

- Nenhuma classe única (`@Service`, `@Component`, `@RestController`) altera um campo comum dentro de um método, a não ser com trava e motivo escrito.
- A rodada de chamadas ao mesmo tempo sai com 0 diferentes.
- Cada sinal A1 e H do `design.md` diz o que foi feito e com que prova.
