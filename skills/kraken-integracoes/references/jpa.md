# JPA

O JPA é a parte que lê e grava objetos no banco. Trocar o motor dele muda respostas sem dar erro nenhum. Por isso, a primeira pergunta é qual motor o serviço usa hoje.

## Qual é o motor de hoje

| O que você vê | Motor |
|---|---|
| `<provider>` no `persistence.xml`, ou jar do Hibernate ou do OpenJPA no WAR | O que está escrito ali |
| Nada disso, e `jpa-2.1`, `jpa-2.2`, `javaee-7.0` ou `javaee-8.0` no `server.xml` | EclipseLink, do próprio Liberty |
| Nada disso, e `jpa-2.0` no `server.xml` | OpenJPA. Não foi medido: registre a dúvida e grave mais casos |

## Era EclipseLink: mantenha o EclipseLink

O Spring Boot põe o Hibernate se ninguém escolher. Em um serviço de teste com 222 chamadas, a troca de EclipseLink por Hibernate mudou estas respostas, todas com status 200. Com o EclipseLink no serviço novo, nenhuma mudou:

| Situação | EclipseLink, antigo e novo | Hibernate |
|---|---|---|
| Coluna `CHAR(80)` | Texto sem os espaços do fim | Texto com os espaços até completar 80 |
| `@Version` de um objeto novo | Começa em 1, e aparece no `ETag` e no JSON | Começa em 0 |
| Número gravado como `2.5` em coluna com 3 casas | `2.5` enquanto o servidor não reinicia, por causa da memória compartilhada dele | `2.500` |
| `setMaxResults(0)` | Sem limite: traz tudo | Não traz nada |
| `em.find` com espaço no fim do código | Devolve o código como está no banco | Devolve o código como foi pedido |

1. **Dependências**, no lugar do `spring-boot-starter-data-jpa`:

   ```xml
   <dependency>
     <groupId>org.springframework.boot</groupId>
     <artifactId>spring-boot-starter-jdbc</artifactId>
   </dependency>
   <dependency>
     <groupId>org.springframework.boot</groupId>
     <artifactId>spring-boot-jpa</artifactId>
   </dependency>
   <dependency>
     <groupId>org.eclipse.persistence</groupId>
     <artifactId>org.eclipse.persistence.jpa</artifactId>
     <version>5.0.2</version>
   </dependency>
   ```

   O Spring Boot não cuida da versão do EclipseLink: ela fica escrita no `pom.xml`. Se o serviço produz XML, acrescente `org.glassfish.jaxb:jaxb-runtime`. O Hibernate trazia essa biblioteca, e sem ela toda resposta em XML vira 500.
2. **Copie a configuração** e não edite a cópia. `BASE` é a pasta desta skill, e `CAMADA` é a da skill `kraken-rotas-mvc`:

   ```
   java "CAMADA/scripts/Camada.java" copiar "BASE/assets/eclipselink" meu.pacote.eclipselink
   ```

3. **Tire as linhas `spring.jpa.hibernate.*`** do `application.properties`, se houver. As outras `spring.jpa.*` continuam valendo.
4. **Olhe os avisos `[EL Warning]`** na primeira subida. Eles mostram o que mudou nas entidades.

As opções que estavam em `<properties>` do `persistence.xml` viram `spring.jpa.properties.<nome>=<valor>`, com `jakarta.persistence` no lugar de `javax.persistence`. Não leve as que criam ou apagam tabelas.

## Era Hibernate: fique no Hibernate

Use `spring-boot-starter-data-jpa`. A versão salta de 4 ou 5 para 7, e isso não foi medido. Compare com mais casos: consulta com paginação, coluna `CHAR`, número com casas, lista vazia e ordem dos itens.

- **Nome de coluna:** o Spring Boot troca `dataCriacao` por `data_criacao`. Para manter o nome escrito no código:

  ```
  spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl
  ```

- `spring.jpa.hibernate.ddl-auto=none`, sempre. O serviço nunca altera o banco sozinho.
- **Banco menos comum**, como Derby e Informix: acrescente `org.hibernate.orm:hibernate-community-dialects`, ou o serviço não sobe.
- Lista `LAZY` lida depois do fim da transação dá `LazyInitializationException`. Carregue dentro da transação, com `join fetch`.

## Nos dois casos

- `@PersistenceContext(unitName = "x")` perde o `unitName`: o Spring procura um bean com esse nome e não sobe.
- `persistence.xml` com `transaction-type="JTA"` sai. As entidades são achadas pelo pacote da classe principal, ou por `@EntityScan`.
- `spring.jpa.open-in-view=false`. Ligado, ele segura a conexão do banco até o fim da resposta.
- Consulta sem `order by` pode voltar em outra ordem. Se a gravação mostra uma ordem estável, descubra qual regra o banco usava antes de acrescentar o `order by`.
- **Casas a mais em um número** (`2.5` e `2.500`) são o mesmo valor para quem lê o JSON como número, e a comparação reprova mesmo assim. Com o EclipseLink antigo, a resposta já mudava sozinha: `2.5` logo depois de gravar, `2.500` depois que o servidor reiniciava. Leve isso à pessoa que decide o desvio.
