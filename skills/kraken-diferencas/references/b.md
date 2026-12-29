# B. JSON de saída

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## B1 `java.util.Date`

- **Procure:** Campo `Date` em DTO de resposta.
- **Serviço antigo:** Número: `1798132306000`.
- **Spring MVC, sem ajuste:** Texto: `"2026-12-24T17:11:46.000Z"`.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `JsonComoAntes` já trata. Por baixo, liga `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS`.
- **Quem resolve no MVC (D03):** a camada escreve a data em milissegundos
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## B2 `LocalDate` e outras datas do `java.time`

- **Procure:** Campo `java.time` sem módulo de datas registrado no Jackson.
- **Serviço antigo:** Objeto: `{"year":2026,"month":"DECEMBER",...}`.
- **Spring MVC, sem ajuste:** `"2026-12-24"`, ou `[2026,12,24]` com `configureForJackson2()`.
- **Apache CXF, sem ajuste:** Status 200 com o JSON cortado no meio e um XML de erro colado no fim.
- **Ajuste medido:** `JsonComoAntes` escreve `LocalDate`, `LocalDateTime`, `LocalTime`, `YearMonth`, `Month`, `Instant` e `Duration` como antes. Se o serviço já registra o módulo de datas, apagar essa parte e repetir a mesma configuração.
- **Quem resolve no MVC (D03):** a camada escreve a data como objeto; se o serviço registrava o `JavaTimeModule`, `compatibilidade.modulo-de-datas=true`
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## B3 Enum com `toString` próprio

- **Procure:** Enum que sobrescreve `toString()`.
- **Serviço antigo:** Sai e entra pelo nome: `ATIVA`.
- **Spring MVC, sem ajuste:** Sai `Simulação ativa`, e um pedido correto com `ATIVA` responde 400.
- **Apache CXF, sem ajuste:** Igual.
- **Ajuste medido:** `JsonComoAntes` já trata, com `configureForJackson2()`.
- **Quem resolve no MVC (D03):** a camada usa o nome da constante
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## B4 Ordem dos campos

- **Procure:** Consumidor que compara o texto, calcula assinatura do corpo ou lê por posição.
- **Serviço antigo:** Com o Jackson do WAR, a ordem de declaração na classe. Com o JSON do Liberty no OpenJDK 8, a ordem mudou entre reinícios do mesmo servidor: 2 ordens em 4 inícios. No Java da IBM, saiu na ordem de declaração.
- **Spring MVC, sem ajuste:** Ordem alfabética.
- **Apache CXF, sem ajuste:** Ordem de declaração na classe.
- **Ajuste medido:** `JsonComoAntes` volta à ordem de declaração, com `configureForJackson2()`.
- **Quem resolve no MVC (D03):** a camada mantém a ordem de declaração
- **Quem resolve no CXF:** nada a fazer
- **Situação:** Testado. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## B5 Campo nulo

- **Procure:** Ver se o WAR registra um `JacksonJsonProvider`. Sem ele, vale o Jackson do próprio Liberty.
- **Serviço antigo:** Com o Jackson do Liberty, campo nulo não aparece, mas nulo dentro de `Map` aparece. Com o Jackson do WAR, os dois aparecem.
- **Spring MVC, sem ajuste:** Os dois aparecem.
- **Apache CXF, sem ajuste:** Os dois aparecem.
- **Ajuste medido:** `compatibilidade.json=liberty`, ou a versão do Jackson que vinha no WAR: a camada faz como ele. Sem a camada, omitir nulo só em campo de classe: `changeDefaultPropertyInclusion(i -> i.withValueInclusion(NON_NULL))`.
- **Quem resolve no MVC (D03):** `compatibilidade.json=liberty` se o JSON vinha do servidor, ou a versão do Jackson que vinha no WAR
- **Quem resolve no CXF:** nulos ligados ou desligados na configuração de JSON
- **Situação:** Testado. Fonte: Medição própria

## B6 `Optional` e `java.sql.Date`

- **Procure:** Campos desses tipos no DTO.
- **Serviço antigo:** `Optional`: `{"present":true}`. `java.sql.Date`: `"2026-12-24"` até o Jackson 2.8. Da 2.9 em diante, número, ou texto quando as datas saem em texto.
- **Spring MVC, sem ajuste:** `Optional`: o valor de dentro. `java.sql.Date`: `"2026-12-24T17:11:46.000Z"`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Para a data, `compatibilidade.json` com a versão antiga. Para `Optional`, serializador próprio (não testado).
- **Quem resolve no MVC (D03):** `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário
- **Situação:** Testado em parte. Fonte: [JSTEP-2](https://github.com/FasterXML/jackson-future-ideas/wiki/JSTEP-2)

## B7 `Locale` em DTO

- **Procure:** Campo `Locale`.
- **Serviço antigo:** Com o Jackson do WAR, `"pt_BR"`. Com o JSON do Liberty, um objeto com vários campos.
- **Spring MVC, sem ajuste:** `"pt-BR"`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `JsonComoAntes` devolve `"pt_BR"`. O objeto do JSON do Liberty não foi copiado, e o de `TimeZone` também não: trocar o campo por um tipo próprio.
- **Quem resolve no MVC (D03):** a camada escreve `pt_BR`; com o JSON do servidor, trocar o campo por um tipo próprio
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: Medição própria

## B8 `ObjectMapper` configurado pelo serviço

- **Procure:** `ContextResolver<ObjectMapper>`, ou um `JacksonJsonProvider` criado com opções.
- **Serviço antigo:** Nome de campo, data, nulo e campo desconhecido seguem o que o serviço ligou.
- **Spring MVC, sem ajuste:** O código não compila com o Jackson 3, e quem apaga a classe volta ao padrão: com nomes `snake_case` e data em texto, 83 de 222 respostas a mais mudaram.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** Levar cada opção para um `JsonMapperBuilderCustomizer`. Com isso, as 83 voltaram.
- **Quem resolve no MVC (D03):** cada opção do `ObjectMapper` antigo em um `JsonMapperBuilderCustomizer`, com a tabela do `references/jackson-3.md` da skill kraken-json
- **Quem resolve no CXF:** o mesmo mapper no provider de JSON do CXF, com o pacote `jakarta`
- **Situação:** Testado. Fonte: Medição própria

## B9 Data escrita em texto no JSON

- **Procure:** `ObjectMapper` com `WRITE_DATES_AS_TIMESTAMPS` desligado, ou `@JsonFormat` em `Date`, `Calendar` ou `Timestamp`.
- **Serviço antigo:** `2026-01-05T10:00:00.000+0000` até o Jackson 2.10, e `...+00:00` da 2.11 em diante.
- **Spring MVC, sem ajuste:** `2026-01-05T10:00:00.000Z`.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** `compatibilidade.json` com a versão antiga: a camada escreve o fuso como ela. Medido contra 25 versões do Jackson, da 1.6.2 à 2.20.1.
- **Quem resolve no MVC (D03):** `compatibilidade.json` com a versão que está em `propriedadeDoJson`, no inventário
- **Quem resolve no CXF:** configuração de JSON da skill kraken-rotas-cxf
- **Situação:** Testado. Fonte: [Jackson, notas de versão](https://raw.githubusercontent.com/FasterXML/jackson-databind/3.x/release-notes/VERSION)

## B10 Emoji no JSON

- **Procure:** Qualquer texto com emoji ou outro caractere fora do plano básico em uma resposta.
- **Serviço antigo:** Sai em dois códigos, `uD83D` e `uDE00`, cada um depois de uma barra invertida.
- **Spring MVC, sem ajuste:** `"😀"`, direto. Quem lê o JSON recebe o mesmo texto; quem compara ou assina o corpo vê diferença.
- **Apache CXF, sem ajuste:** Não medido.
- **Ajuste medido:** A camada escreve como antes. Medido com o Jackson 2.8, 2.9 e 2.21 e com o JSON do Liberty.
- **Quem resolve no MVC (D03):** nada a fazer: a camada escreve o emoji como antes
- **Quem resolve no CXF:** PREENCHER: conferir com o caso, porque não foi medido neste caminho
- **Situação:** Testado. Fonte: Medição própria
