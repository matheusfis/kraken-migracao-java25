# G. O próprio Java

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## G1 Moeda em português

- **Procure:** `NumberFormat.getCurrencyInstance`.
- **Serviço antigo:** `R$ 1.234,50` com espaço comum.
- **Spring MVC, sem ajuste:** O espaço vira um caractere diferente (U+00A0). Ler `R$ 1.234,50` com espaço comum dá erro. Em inglês, o negativo `($5.00)` vira `-$5.00`, e o euro em português, `EUR`, vira `€`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `FormatosComoAntes.moeda(idioma)`, da skill kraken-java25. A opção `-Djava.locale.providers=COMPAT` é ignorada no Java 25.
- **Quem resolve no MVC (D10):** `FormatosComoAntes.moeda(idioma)`, da skill kraken-java25
- **Situação:** Testado. Fonte: [JEP 252](https://openjdk.org/jeps/252); [Oracle, remoções](https://docs.oracle.com/en/java/javase/25/migrate/removed-tools-and-components.html)

## G2 Data e hora em formato pronto ou com nome de mês

- **Procure:** `DateFormat.getDateInstance`, `getTimeInstance`, `getDateTimeInstance`, `new SimpleDateFormat()`, `FormatStyle`, e padrões com `MMM`, `MMMM` ou `EEE`. Também `MessageFormat` com `{0,date}` e `String.format` com `%tB`.
- **Serviço antigo:** `24/12/26`, `24/12/2026`, `4 de Fevereiro de 2026 22:30`, `24/dez/2026 Qui`. Em inglês, `2/4/26 10:30 PM`.
- **Spring MVC, sem ajuste:** `24/12/2026`, `24 de dez. de 2026`, `4 de fevereiro de 2026 22:30`, `24/dez./2026 qui.`. Em inglês, `2/4/26, 10:30 PM`, com um espaço invisível antes do `PM`. Ler `24/dez/2026` dá erro. Com `Locale.ROOT`, `MMMM` escreve `Feb`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `FormatosComoAntes`, da skill kraken-java25, com um método para cada chamada antiga. De 77.140 textos em 5 idiomas e 4 fusos, 3 saíram diferentes, e 1.520 eram leituras que o Java 8 recusava.
- **Quem resolve no MVC (D10):** `FormatosComoAntes`, da skill kraken-java25, com o método que tem o nome da chamada antiga
- **Situação:** Testado. Fonte: [JEP 252](https://openjdk.org/jeps/252)

## G3 Texto convertido sem dizer o charset

- **Procure:** `getBytes()`, `new String(bytes)`, `FileReader`, `InputStreamReader` sem charset.
- **Serviço antigo:** Depende do servidor. Sem `LANG`, é US-ASCII.
- **Spring MVC, sem ajuste:** Sempre UTF-8.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Informar o charset no código. Paliativo: `-Dfile.encoding=COMPAT`.
- **Quem resolve no MVC (D10):** charset escrito no código, igual ao do Ambiente da gravação
- **Situação:** Testado. Fonte: [JEP 400](https://openjdk.org/jeps/400)

## G4 `double` e `float` viram texto

- **Procure:** `double` ou `float` em DTO ou concatenado em texto.
- **Serviço antigo:** `1.9999999999999998E23`, `1.10000005E10`, `1.23456792E8`.
- **Spring MVC, sem ajuste:** `2.0E23`, `1.1E10`. Em 1,6 milhão de `double` comuns, nenhum mudou. Em `float`, nenhum abaixo de 10 milhões, e cerca de 1 em 4 acima disso.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Nada a fazer para dinheiro em faixa normal. O certo é usar `BigDecimal`.
- **Quem resolve no MVC (D10):** nada a fazer para valor de dinheiro comum; valor acima de 10 milhões pede um caso
- **Situação:** Testado. Fonte: [Java 19](https://inside.java/2022/09/23/quality-heads-up/)

## G5 `Math.pow` em conta de parcela

- **Procure:** `Math.pow`, `Math.exp` ou `Math.log` em cálculo.
- **Serviço antigo:** Referência.
- **Spring MVC, sem ajuste:** O último dígito do `double` muda em 1,30% das parcelas contra o Java 8 da IBM e em 0,007% contra o OpenJDK 8. Depois de arredondar para 2 casas, nenhuma de 1 milhão mudou.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `StrictMath.pow` dá o mesmo resultado do Java 8 da IBM. Sempre arredondar antes de responder.
- **Quem resolve no MVC (D10):** `StrictMath` no lugar de `Math`, e o mesmo arredondamento
- **Situação:** Testado. Fonte: Medição própria

## G6 `BigDecimal` dividido com `MathContext.DECIMAL64` no Java da IBM

- **Procure:** `divide(x, MathContext.DECIMAL64)` ou precisão 15 ou 16 sem `setScale` depois.
- **Serviço antigo:** `100.00 / 2.00` escreve `50.00000000000000`.
- **Spring MVC, sem ajuste:** Escreve `50`. `5000000.00 / 0.0200` escreve `2.500000E+8`. O valor é o mesmo, o texto do JSON muda.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `setScale` no resultado antes de responder. No OpenJDK 8 a diferença não existe.
- **Quem resolve no MVC (D10):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: Medição própria no Java 8 da IBM (8.0.8.76)

## G7 Horário de verão que não existe mais

- **Procure:** Servidor com fuso `America/Sao_Paulo` e Java 8 anterior a julho de 2019.
- **Serviço antigo:** Java 8 de 2017: em dezembro, São Paulo fica uma hora adiantado (15:00 UTC vira 13:00).
- **Spring MVC, sem ajuste:** Hora certa: 12:00.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** É uma correção, e muda o que o consumidor vê de novembro a fevereiro. Conferir `java -version` e o fuso do servidor e combinar antes.
- **Quem resolve no MVC (D10):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [IANA, versão 2019b](https://data.iana.org/time-zones/tzdb/NEWS)

## G8 Partes que saíram do Java

- **Procure:** `javax.xml.bind`, `javax.annotation`, `javax.xml.ws`, `javax.activation`, `sun.misc.BASE64Encoder`, CORBA e o motor de JavaScript (Nashorn).
- **Serviço antigo:** Vêm com o Java.
- **Spring MVC, sem ajuste:** Código próprio não compila. Lib já compilada dá erro só quando é usada.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Incluir as dependências `jakarta` correspondentes.
- **Quem resolve no MVC (D06):** dependências `jakarta` da skill kraken-base-spring
- **Situação:** Testado. Fonte: [Oracle, remoções](https://docs.oracle.com/en/java/javase/25/migrate/removed-tools-and-components.html)

## G9 Lib antiga que lê classes internas do Java

- **Procure:** Jackson 2.9 ou anterior, libs que usam reflexão no `java.*`.
- **Serviço antigo:** Funciona.
- **Spring MVC, sem ajuste:** Erro. O mesmo WAR com Jackson 2.9 no Java 25 passou de 200 para 500 ao receber um `LocalDate`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Atualizar a lib. Último recurso: `--add-opens`.
- **Quem resolve no MVC (D06):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [JEP 403](https://openjdk.org/jeps/403)

## G10 TLS com `TLS_RSA_*`

- **Procure:** HTTPS que termina no próprio Java, ou chamada a servidor antigo.
- **Serviço antigo:** Aceita: 6 das 33 combinações ligadas no Java 8 atual são desse tipo.
- **Spring MVC, sem ajuste:** Recusa desde o Java 24: nenhuma das 31.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Combinar outra suíte com o outro lado. Reativar só como exceção.
- **Quem resolve no MVC (D10):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Java 24](https://www.oracle.com/java/technologies/javase/24-relnote-issues.html)

## G11 Opções da JVM

- **Procure:** `jvm.options`, `Dockerfile` e script de início.
- **Serviço antigo:** `-Xgcpolicy`, `-Xshareclasses`, `-Xscmx`, `-Xquickstart`, `-XX:MaxPermSize`, `-XX:+UseConcMarkSweepGC`.
- **Spring MVC, sem ajuste:** O Java 25 (HotSpot) não sobe com nenhuma delas.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Retirar e definir a memória de novo.
- **Quem resolve no MVC (D09):** `jvm.options` revisto com a skill kraken-operacao
- **Situação:** Testado. Fonte: Medição própria; [JEP 486](https://openjdk.org/jeps/486)

## G12 Nome do fuso em `Date.toString()`

- **Procure:** Data concatenada em texto ou em log lido por outro sistema.
- **Serviço antigo:** `Thu Dec 24 14:11:46 BRT 2026`.
- **Spring MVC, sem ajuste:** `Thu Dec 24 14:11:46 GMT-03:00 2026`. Ler um texto com `BRT` em inglês dá erro.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `FormatosComoAntes.dataComoToString()`, da skill kraken-java25. Com `z` e idioma português, continua `BRT`.
- **Quem resolve no MVC (D10):** `FormatosComoAntes.dataComoToString()`, da skill kraken-java25
- **Situação:** Testado. Fonte: [JEP 252](https://openjdk.org/jeps/252)

## G13 TLS 1.0 e 1.1

- **Procure:** HTTPS que termina no próprio Java, ou chamada a servidor antigo, em Java 8 anterior a abril de 2021 (8u291).
- **Serviço antigo:** O Java 8 de 2017 aceita TLS 1.0, 1.1 e 1.2.
- **Spring MVC, sem ajuste:** Só TLS 1.2 e 1.3.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Conferir a versão do Java 8 em uso e o log do balanceador. Quem ainda usa TLS 1.0 ou 1.1 precisa mudar antes da troca.
- **Quem resolve no MVC (D10):** ninguém sozinho: olhe o código do serviço e escreva a decisão
- **Situação:** Testado. Fonte: [Java 8u291](https://www.oracle.com/java/technologies/javase/8u291-relnotes.html)

## G14 Texto da exceção na resposta

- **Procure:** `getMessage()` ou `toString()` de exceção que vai para a resposta, para outro sistema ou para um log que alguém lê.
- **Serviço antigo:** `NullPointerException`: nulo. Lista: `Index: 3, Size: 1`. `new BigDecimal("1,5")`: nulo, ou `Infinite or NaN` no Java da IBM.
- **Spring MVC, sem ajuste:** `Cannot invoke "String.length()" because "<local0>" is null`, com nome de campo do código. `Index 3 out of bounds for length 1`. `Character , is neither a decimal digit number...`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `-XX:-ShowCodeDetailsInExceptionMessages` devolve o nulo do `NullPointerException`. As outras não têm opção: escrever no tratador o texto da gravação.
- **Quem resolve no MVC (D10):** opção `-XX:-ShowCodeDetailsInExceptionMessages`, da skill kraken-operacao; nos outros erros, o texto da gravação no tratador
- **Situação:** Testado. Fonte: [JEP 358](https://openjdk.org/jeps/358)

## G15 Expressão regular com borda de palavra e acento

- **Procure:** `\b` ou `\B` em `matches`, `replaceAll`, `split`, `Pattern.compile` e `@Pattern`.
- **Serviço antigo:** Letra com acento faz parte da palavra: `\bcafé\b` acha `café`.
- **Spring MVC, sem ajuste:** Desde o Java 19, só conta letra sem acento: `\bcafé\b` não acha nada, e `\b[a-z]` acha o `o` no meio de `ação`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `(?U:\b)` no lugar de `\b`: igual ao Java 8 em toda letra do português.
- **Quem resolve no MVC (D10):** a troca está na skill kraken-java25, código G15
- **Situação:** Testado. Fonte: [JDK-8264160](https://bugs.openjdk.org/browse/JDK-8264160)

## G16 Conta que deu `NaN`

- **Procure:** `DecimalFormat` ou `NumberFormat` com divisão de `double` por zero.
- **Serviço antigo:** O caractere U+FFFD, um losango com interrogação.
- **Spring MVC, sem ajuste:** `NaN`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `FormatosComoAntes.numero(padrao, idioma)`, da skill kraken-java25.
- **Quem resolve no MVC (D10):** `FormatosComoAntes.numero`, da skill kraken-java25
- **Situação:** Testado. Fonte: [JEP 252](https://openjdk.org/jeps/252)

## G17 Data em texto que o Java 8 recusava

- **Procure:** `SimpleDateFormat` com `SSSZ` ou `SSSX`, `Instant.parse` e `OffsetDateTime.parse` com texto de quem chama.
- **Serviço antigo:** Erro em `10:00:00.1234+0000`, em `Instant.parse("2026-01-05T10:00:00-03:00")` e em `OffsetDateTime.parse("2026-01-05T10:00:00-03")`.
- **Spring MVC, sem ajuste:** Aceita os três.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Sem ajuste pronto. Se a gravação mostra o erro, conferir o texto com uma expressão regular antes de ler.
- **Quem resolve no MVC (D10):** se a gravação mostra o erro, conferir o texto antes de ler
- **Situação:** Testado. Fonte: Medição própria

## G18 `Accept` das chamadas feitas pelo serviço

- **Procure:** `HttpURLConnection` (`openConnection()`) sem `setRequestProperty("Accept", ...)`.
- **Serviço antigo:** `Accept: text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2`.
- **Spring MVC, sem ajuste:** `Accept: */*`. O outro sistema pode responder em outro formato.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Escrever no código o cabeçalho antigo.
- **Quem resolve no MVC (D07):** escrever o cabeçalho `Accept` antigo na chamada
- **Situação:** Testado. Fonte: [JDK-8163921](https://bugs.openjdk.org/browse/JDK-8163921)

## G19 Tipo do arquivo pelo nome

- **Procure:** `URLConnection.guessContentTypeFromName`, `getFileNameMap`, `Files.probeContentType` e `MimetypesFileTypeMap`.
- **Serviço antigo:** Nulo para `json`, `csv`, `css`, `js`, `svg`, `doc`, `docx`, `xls`, `xlsx`, `md`, `webp` e `mp4`. No `MimetypesFileTypeMap`, só o `png` muda: era `application/octet-stream`.
- **Spring MVC, sem ajuste:** Devolve o tipo. O download que saía sem tipo, ou com o tipo padrão do código, muda de `Content-Type`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Escrever no código o tipo que a gravação mostra para cada extensão.
- **Quem resolve no MVC (D10):** escrever no código o tipo que a gravação mostra
- **Situação:** Testado. Fonte: Medição própria

## G20 XML escrito com recuo

- **Procure:** `OutputKeys.INDENT` no `Transformer` e `format-pretty-print` no `LSSerializer`.
- **Serviço antigo:** Quebra a linha e não põe espaço: `<a>`, `<b>1</b>`, uma embaixo da outra. No Java da IBM, sem quebra depois da declaração nem no fim.
- **Spring MVC, sem ajuste:** Põe quatro espaços por nível, e separa em linhas o texto que já tinha espaço.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Propriedade `{http://xml.apache.org/xslt}indent-amount` com `0`: igual quando o XML foi montado sem espaço entre as marcas. No Java da IBM, tirar também a quebra depois da declaração e a do fim: 325 de 375 chamadas iguais.
- **Quem resolve no MVC (D10):** propriedade `{http://xml.apache.org/xslt}indent-amount` com `0`; no Java da IBM, tirar também a quebra depois da declaração e a do fim
- **Situação:** Testado. Fonte: [JDK-8175793](https://bugs.openjdk.org/browse/JDK-8175793)

## G21 Ordem de `Properties`, e de mapa com chave `BigDecimal` ou `BigInteger`

- **Procure:** Laço em `Properties`, `stringPropertyNames()` ou `ResourceBundle.keySet()` que monta lista ou JSON. `HashMap` ou `HashSet` com chave `BigDecimal` ou `BigInteger`, se o Java antigo é o da IBM.
- **Serviço antigo:** Uma ordem, sempre a mesma.
- **Spring MVC, sem ajuste:** Outra ordem, com os mesmos itens.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Lista fixa das chaves, na ordem da gravação.
- **Quem resolve no MVC (D10):** lista fixa das chaves, na ordem da gravação
- **Situação:** Testado. Fonte: Medição própria

## G22 Arquivo de mensagens em UTF-8

- **Procure:** `ResourceBundle` com arquivo `.properties` que tem acento escrito direto, e não como `\u00e7`.
- **Serviço antigo:** Lê em ISO-8859-1: `ção` em UTF-8 sai como `Ã§Ã£o`.
- **Spring MVC, sem ajuste:** Lê em UTF-8: sai `ção`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1` lê como antes.
- **Quem resolve no MVC (D10):** opção `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1`, se a gravação mostra o texto torto
- **Situação:** Testado. Fonte: [JEP 226](https://openjdk.org/jeps/226)

## G23 XML montado com `Transformer` ou `XMLStreamWriter`, no Java da IBM

- **Procure:** `DOMSource` com o documento inteiro, `XMLOutputFactory`, e `java -version` do contêiner com `IBM J9`.
- **Serviço antigo:** `<?xml version="1.0" encoding="UTF-8"?>`. No OpenJDK 8, o `Transformer` já punha `standalone="no"`.
- **Spring MVC, sem ajuste:** `Transformer`: `<?xml version="1.0" encoding="UTF-8" standalone="no"?>`. `XMLStreamWriter`: `<?xml version="1.0" ?>`, sem o charset.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `documento.setXmlStandalone(true)` antes do `transform`: 750 de 750 chamadas iguais, sem recuo. No outro, `writeStartDocument("UTF-8", "1.0")`.
- **Quem resolve no MVC (D10):** `documento.setXmlStandalone(true)` antes do `transform`, ou `writeStartDocument("UTF-8", "1.0")`
- **Situação:** Testado. Fonte: [JDK-8230359](https://bugs.openjdk.org/browse/JDK-8230359)

## G24 Texto em base64 aberto pelo código, como um token próprio que chega no pedido

- **Procure:** `Base64.getDecoder()`, `BASE64Decoder`, `parseBase64Binary`, `decodeBase64` do commons-codec, e lib da empresa que abre o token.
- **Serviço antigo:** O `BASE64Decoder` do Java aceita quase tudo: sem `=` no fim, com espaço, com quebra de linha, cortado. O commons-codec 1.13 recusa texto cortado.
- **Spring MVC, sem ajuste:** Sem o `BASE64Decoder`, a troca comum por `java.util.Base64` lança exceção nesses textos. O commons-codec que o Spring Boot traz (1.22.1) aceita o texto cortado. O texto lido também depende do charset (G3): com acento, um campo de posição fixa anda de lugar.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `Base64ComoAntes`, da skill kraken-java25, no lugar do `BASE64Decoder`: 400.000 textos iguais. `java.util.Base64`, JAXB e commons-codec 1.4: manter o mesmo, sem diferença em 400.000. Charset escrito no código.
- **Quem resolve no MVC (D10):** manter o mesmo leitor de base64; no lugar do `BASE64Decoder`, `Base64ComoAntes`, da skill kraken-java25; charset escrito no código
- **Situação:** Testado. Fonte: Medição própria
