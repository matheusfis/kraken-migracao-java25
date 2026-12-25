# G. O próprio Java

Gerado por `fontes/Tabela.java`. "Sem ajuste" é o que acontece quando ninguém faz nada.

## G1 Moeda em português

- **Procure:** `NumberFormat.getCurrencyInstance`.
- **Serviço antigo:** `R$ 1.234,50` com espaço comum.
- **Spring MVC, sem ajuste:** O espaço vira um caractere diferente (U+00A0). Ler `R$ 1.234,50` com espaço comum dá erro.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `DecimalFormat` com símbolos definidos no código. A opção `-Djava.locale.providers=COMPAT` é ignorada no Java 25.
- **Quem resolve no MVC (D10):** `FormatosComoAntes.moeda()`, da skill kraken-java25
- **Situação:** Testado. Fonte: [JEP 252](https://openjdk.org/jeps/252); [Oracle, remoções](https://docs.oracle.com/en/java/javase/25/migrate/removed-tools-and-components.html)

## G2 Datas em formato pronto ou com nome de mês

- **Procure:** `DateFormat.SHORT`, `MEDIUM`, `FormatStyle`, e padrões com `MMM`, `MMMM` ou `EEE`.
- **Serviço antigo:** `24/12/26`, `24/12/2026`, `24/dez/2026 Qui`, `24 de Dezembro`.
- **Spring MVC, sem ajuste:** `24/12/2026`, `24 de dez. de 2026`, `24/dez./2026 qui.`, `24 de dezembro`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** Padrão explícito, como `dd/MM/yyyy`, que não mudou. Para nomes de mês, uma tabela no código.
- **Quem resolve no MVC (D10):** `FormatosComoAntes`, da skill kraken-java25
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
- **Serviço antigo:** `1.9999999999999998E23`, `1.10000005E10`.
- **Spring MVC, sem ajuste:** `2.0E23`, `1.1E10`. Em 2 milhões de valores com centavos, nenhum mudou.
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
- **Spring MVC, sem ajuste:** `Thu Dec 24 14:11:46 GMT-03:00 2026`.
- **Apache CXF, sem ajuste:** O mesmo.
- **Ajuste medido:** `SimpleDateFormat` com padrão explícito. Com `z` e idioma português, continua `BRT`.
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
