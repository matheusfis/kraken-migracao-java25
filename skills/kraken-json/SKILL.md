---
name: kraken-json
description: Faz o Jackson 3 do Spring Boot 4 ler e escrever o mesmo JSON (e XML) que o serviço antigo lia e escrevia no WebSphere Liberty. Cobre quem escrevia o JSON (o servidor ou uma biblioteca do WAR), anotações que passam a valer sem ninguém mexer, nomes de campo, datas, nulos, enum, números, ordem dos campos, ObjectMapper próprio e JAXB. Use ao portar classe de entrada ou saída, ou quando a comparação mostrar campo com outro nome, campo a mais ou a menos, data em outro formato, 400 no lugar de 201 ou erro ao ler o corpo.
---

# O mesmo JSON de antes

O Jackson 3 mudou os padrões. Sem ajuste, campos somem, datas viram texto e nomes trocam, tudo com status 200. Quem chama só descobre quando a conta sai errada.

## Passos

1. **Descubra quem escrevia o JSON.** Está em `motorJson`, no `inventario.json`. É a pergunta que decide o resto.

   | `motorJson` | Linha no `application.properties` |
   |---|---|
   | `do servidor` | `compatibilidade.json=liberty` |
   | `biblioteca do WAR`, com o Jackson | `compatibilidade.json=2.8.11`, com a versão do `jackson-databind` que ia no WAR |
   | `biblioteca do WAR`, outra que não é o Jackson | `compatibilidade.json=outro`, com uma dúvida: a camada não foi medida com ela |

   A linha pronta está em `propriedadeDoJson`, no mesmo arquivo. Sem ela o serviço não sobe, e a versão importa: `"prazo":""` em um `int` dá erro em umas e vira zero em outras (C13), e a data em texto termina em `+0000` ou em `+00:00` (B9). Se o inventário deixou `PREENCHER`, veja a versão com `mvn dependency:tree` no projeto antigo.

   Confirme em uma gravação com campo nulo: no JSON do servidor, o campo nulo não aparece. No JSON da biblioteca, aparece como `null`.

2. **Confira as anotações de cada classe do JSON** com a tabela abaixo. É onde mora o erro mais comum: a anotação estava lá, o motor antigo não lia, e o Jackson 3 lê (A11).

3. **Leve o `ObjectMapper` do serviço**, se houver um `ContextResolver<ObjectMapper>` ou um provider com configuração. Cada opção ligada ou desligada nele vai para um `JsonMapperBuilderCustomizer` do serviço, sem `@Order`: assim ele roda depois do ajuste da camada e ganha. O de-para está em [references/jackson-3.md](references/jackson-3.md). Se o antigo registrava o `JavaTimeModule`, ligue também `compatibilidade.modulo-de-datas=true`.

4. **Compare os casos da rota.** Se um campo ainda sai diferente, procure o tipo dele na tabela de tipos.

## Anotações: o que o motor antigo lia

| Anotação na classe | JSON do servidor | Biblioteca do WAR com Jackson 2 |
|---|---|---|
| `com.fasterxml.jackson.annotation.*` | Ignorava, e a camada continua ignorando. Deixe como está: outra parte do serviço pode ler | Lia. Deixe como está: o pacote é o mesmo no Jackson 3 |
| `com.fasterxml.jackson.databind.annotation.*` | Ignorava. Apague se o Jackson 2 saiu do projeto | Lia. Troque o pacote por `tools.jackson.databind.annotation` |
| `org.codehaus.jackson.*` | Ignorava. Apague junto com a biblioteca | Ignorava. Apague junto com a biblioteca |
| `javax.xml.bind.annotation.*` | Lia. Troque por `jakarta.xml.bind.annotation` | Ignorava, a não ser que o provider fosse o `JacksonJaxbJsonProvider` (A10) |

Se a biblioteca do WAR era a do Jackson 1 (`org.codehaus.jackson`, com o provider dela), aquelas anotações valiam: troque pelas de mesmo nome em `com.fasterxml.jackson.annotation`.

Não "conserte" a anotação que era ignorada. Um `@JsonProperty("cod")` que nunca funcionou deixou `codigo` na resposta, e é `codigo` que o consumidor lê hoje.

A gravação decide qualquer dúvida: o nome que está nela é o certo.

## Tipos: o que a camada já devolve

A camada da skill `kraken-rotas-mvc` cuida destes. Confira só se a comparação reclamar.

| Tipo | Como sai |
|---|---|
| `java.util.Date`, `Calendar` | Número em milissegundos (B1). Com as datas em texto, o fuso sai como na versão antiga (B9) |
| `java.sql.Date` | `"2026-12-24"` até o Jackson 2.8, e número da 2.9 em diante (B6) |
| Campo vazio, data em texto, número entre aspas no pedido | Aceita ou recusa como a versão antiga (C13, C21) |
| `LocalDate` e outros do `java.time` | Objeto com `year`, `month` e os demais campos (B2), se o serviço não registrava o módulo de datas |
| Enum com `toString` próprio | O nome da constante (B3) |
| Nomes como `getvParcela`, `getIOF` | A regra antiga: `vParcela`, `iof` (A3, A4) |
| Campo desconhecido no pedido | Erro, como antes (C1) |
| `null` em `int` ou `boolean` do pedido | Aceito, vale 0 ou `false` (C3) |
| Texto sobrando depois do JSON | Aceito (C4) |
| `Locale` | `pt_BR`, com sublinhado (B7). No JSON do servidor saía um objeto: troque o campo por um tipo próprio |

## O que a camada não adivinha

- **Ordem dos campos (B4).** Sai na ordem de declaração. No JSON do servidor, a ordem mudava a cada reinício, então ninguém podia depender dela.
- **`Optional` em campo (B6)** saía como `{"present":true}`. Escreva um serializador só para esse campo, se ele aparece na gravação.
- **`Year` com as datas em texto** saía como `"2026"` e agora sai `2026`. Ponha `@JsonFormat(shape = JsonFormat.Shape.STRING)` no campo.
- **Número:** `1000.00` e `1000.0` são textos diferentes. `BigDecimal` mantém as casas. Não troque `double` por `BigDecimal` nesta fase.
- **`HashMap` na resposta:** mantenha o `HashMap`. Trocar por outro mapa muda a ordem.
- **Classe sem construtor vazio** que entrava no JSON não funcionava antes. Se funciona agora, tudo bem: aceitar mais não quebra ninguém.
- **Classe com construtor de um texto só** (`new Documento("123")`) usada em campo: a camada aceita como antes (C8).

## XML

Se a rota produz ou lê XML, quem fazia era o JAXB. Use `jakarta.xml.bind-api` e `org.glassfish.jaxb:jaxb-runtime`. Não acrescente `jackson-dataformat-xml`: ele assume o XML do Spring e muda o texto. Compare o corpo inteiro, inclusive a primeira linha.

## Armadilhas

- **`new ObjectMapper()` dentro do serviço**, para fila, cache ou coluna do banco, não passa pela camada. Pode continuar com o Jackson 2 (`com.fasterxml`), que convive com o 3. É a troca de menor risco. Se migrar, grave antes o texto que ele escreve e compare.
- **`spring.jackson.*` no `application.properties`** vale antes do ajuste da camada, e a camada pode desfazer. Use o `JsonMapperBuilderCustomizer` do passo 3.
- **Lombok** muda o nome do getter: `getVParcela`, e não `getvParcela`. Não troque a versão do Lombok junto com a regra de nomes sem comparar.
- **O JSON das chamadas a outros sistemas tem regra própria.** O cliente JAX-RS sem `register` usa o JSON do Liberty, mesmo com outro Jackson no WAR (H16). O `ClienteComoAntes` recebe essa escolha: veja "Cliente HTTP", em `chamadas-filas-e-agenda.md`, nas referências da skill `kraken-integracoes`.

## Pronto quando

- Todos os casos da rota saem iguais, com e sem campo nulo.
- Cada anotação das classes do JSON foi conferida com a tabela, e a gravação confirma o nome dos campos.
- Existe pelo menos um caso com cada campo preenchido e um com cada campo opcional ausente.
