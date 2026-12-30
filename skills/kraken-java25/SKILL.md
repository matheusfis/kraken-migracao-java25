---
name: kraken-java25
description: Trata o que muda em um serviço só por sair do Java 8 e ir para o Java 25, mesmo sem tocar no código. Cobre moeda e datas em texto, charset padrão, texto de exceção, expressão regular com acento, XML escrito pelo código, tipo de arquivo pelo nome, double em texto, contas com Math.pow e BigDecimal, fuso horário, partes removidas do JDK, token próprio em base64, TLS e opções da JVM. Use quando o inventário trouxer sinais do grupo G, quando a comparação mostrar data, moeda, acento, número, XML ou mensagem de erro diferente, ou quando o projeto não compilar ou não subir em Java 25.
---

# Do Java 8 para o Java 25

O código pode compilar sem erro e responder outra coisa. Os casos abaixo foram medidos rodando o mesmo código nas duas versões. O código no começo de cada linha é o da tabela em `kraken-diferencas`.

## Passos

1. **Veja os sinais** do grupo G e os `Outros pontos de risco` no `inventario.md`. Eles trazem arquivo e linha.
2. **Procure o que saiu do JDK**, no código e nas bibliotecas:

   ```
   jdeps --multi-release 25 --jdk-internals target/NOME.jar
   jdeprscan --release 25 --class-path "target/libs/*" target/classes
   ```

3. **Aplique o ajuste** da tabela em cada lugar apontado. Não troque por aproximação: o objetivo é o mesmo texto de antes.
4. **Suba com o mesmo fuso, idioma e codificação** da seção `Ambiente da gravação` do `design.md` e compare.

## O que ajustar

| Código | Hoje, no Java 8 | No Java 25 | Ajuste |
|---|---|---|---|
| G1 | `NumberFormat.getCurrencyInstance` escreve `R$ 1.234,50` com espaço comum | O espaço vira U+00A0, invisível, e ler o texto antigo dá erro | `FormatosComoAntes.moeda(idioma)` |
| G2 | `MMM`, `MMMM`, `EEE` e formatos prontos: `24/dez/2026`, `24 de Dezembro de 2026` | `24/dez./2026`, `24 de dezembro de 2026` | Um método de `FormatosComoAntes` para cada chamada antiga, na tabela abaixo |
| G3 | `getBytes()`, `new String(bytes)`, `FileReader` usam a codificação do servidor | Usam sempre UTF-8 | Escreva no código a codificação do ambiente antigo, que está no `design.md` |
| G4 | `double` muito grande ou muito pequeno: `1.9999999999999998E23` | `2.0E23` | Nada a fazer para dinheiro em faixa normal. Não troque o tipo do campo nesta fase: `BigDecimal` escreve outro texto |
| G5 | `Math.pow` do Java da IBM | O último dígito pode mudar | `StrictMath.pow`. Não mude a ordem das contas nem o ponto em que arredonda |
| G6 | `divide(x, MathContext.DECIMAL64)` do Java da IBM escreve `50.00000000000000` | Escreve `50` | `setScale` com a quantidade de casas que está na gravação |
| G7 | Java 8 anterior a julho de 2019 ainda aplica o horário de verão no Brasil | Não aplica | Dúvida para a pessoa: a hora certa muda o que o consumidor vê de novembro a fevereiro |
| G8 | JAXB, `javax.annotation`, JAX-WS, `sun.misc.BASE64Encoder`, CORBA e Nashorn vêm no JDK | Não vêm | Dependências `jakarta`. `java.util.Base64` no lugar do `BASE64Encoder` (ele quebrava linha a cada 76 caracteres: use `getMimeEncoder` se a gravação tem quebra) |
| G9 | Biblioteca antiga lê classes internas do Java | Erro, às vezes só na chamada | Suba a versão da biblioteca. `--add-opens` só como último recurso, com o motivo escrito |
| G10, G13 | Aceita `TLS_RSA_*`, TLS 1.0 e 1.1 | Só TLS 1.2 e 1.3, sem `TLS_RSA_*` | Teste a conexão com cada sistema antes da virada. Se um deles só fala o antigo, é dúvida para a pessoa |
| G11 | `-Xgcpolicy`, `-Xshareclasses`, `-XX:MaxPermSize` e outras | A JVM não sobe | Tire e defina a memória de novo (`kraken-operacao`) |
| G12 | `Date.toString()` escreve `BRT` | Escreve `GMT-03:00` | `FormatosComoAntes.dataComoToString()` |
| G14 | `getMessage()` na resposta: nulo no `NullPointerException`, `Index: 3, Size: 1` na lista | Texto novo, com nome de campo do código | `-XX:-ShowCodeDetailsInExceptionMessages` devolve o nulo do `NullPointerException`. Nas outras, escreva no tratador o texto da gravação |
| G15 | Em expressão regular, `\b` conta letra com acento como letra: `\bcafé\b` acha `café` | Não acha nada, e `\b[a-z]` acha o `o` no meio de `ação` | `(?U:\b)` no lugar de cada `\b`. Não ligue `(?U)` na expressão inteira, porque muda também `\w`, `\d` e `\s` |
| G16 | `DecimalFormat` escreve U+FFFD, o losango com interrogação, quando a conta deu `NaN` | Escreve `NaN` | `FormatosComoAntes.numero(padrao, idioma)` |
| G17 | `SimpleDateFormat` com `SSSZ`, `Instant.parse` e `OffsetDateTime.parse` recusam alguns textos | Aceitam | Se a gravação mostra o erro, confira o texto com uma expressão regular antes de ler |
| G18 | `openConnection()` manda `Accept: text/html, image/gif, image/jpeg, *; q=.2, */*; q=.2` | Manda `Accept: */*` | `setRequestProperty("Accept", ...)` com o texto antigo |
| G19 | `guessContentTypeFromName` devolve nulo para `json`, `csv`, `docx`, `xlsx` e outros. No `MimetypesFileTypeMap`, só o `png` muda: devolve `application/octet-stream` | Devolvem o tipo | Escreva no código o tipo que a gravação mostra para cada extensão |
| G20 | `OutputKeys.INDENT` quebra a linha sem pôr espaço | Põe quatro espaços por nível | `setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "0")` |
| G21 | Laço em `Properties` ou em `ResourceBundle.keySet()` tem uma ordem | Outra ordem, com os mesmos itens | Lista fixa das chaves, na ordem da gravação |
| G22 | `ResourceBundle` lê o arquivo em ISO-8859-1: `ção` gravado em UTF-8 sai `Ã§Ã£o` | Lê em UTF-8 | `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1` |
| G23 | No Java da IBM, o XML montado pelo código sai sem `standalone="no"` | Sai com ele | `documento.setXmlStandalone(true)`, ou `writeStartDocument("UTF-8", "1.0")` no `XMLStreamWriter` |
| G24 | O código abre um texto em base64, como um token próprio que o consumidor manda. O `BASE64Decoder` aceita texto cortado, com espaço ou sem `=` | Ele não existe, e o `java.util.Base64` lança exceção nesses textos | Siga [references/token-legado.md](references/token-legado.md): mesmo leitor, charset escrito, e um caso para cada campo. No lugar do `BASE64Decoder`, `Base64ComoAntes` |

As duas opções da JVM (G14 e G22) entram no script de início do serviço e também no comando que sobe o serviço novo para a comparação. Se ficarem só em um dos dois, a comparação não prova nada.

### As datas, uma por uma

`FormatosComoAntes` está em [assets/FormatosComoAntes.java](assets/FormatosComoAntes.java). Copie para o pacote de compatibilidade do serviço e troque a primeira linha.

| No código antigo | No novo |
|---|---|
| `new SimpleDateFormat(padrao, idioma)` | `FormatosComoAntes.data(padrao, idioma)` |
| `DateFormat.getDateInstance(estilo, idioma)` | `FormatosComoAntes.data(estilo, idioma)` |
| `DateFormat.getTimeInstance(estilo, idioma)` | `FormatosComoAntes.hora(estilo, idioma)` |
| `DateFormat.getDateTimeInstance(a, b, idioma)` | `FormatosComoAntes.dataHora(a, b, idioma)` |
| `new SimpleDateFormat()` | `FormatosComoAntes.dataHora(DateFormat.SHORT, DateFormat.SHORT, idioma)` |
| `DateTimeFormatter.ofPattern(padrao, idioma)` | `FormatosComoAntes.tempo(padrao, idioma)` |
| `DateTimeFormatter.ofLocalizedDate(estilo)` e parecidos | `FormatosComoAntes.tempo(estiloDaData, estiloDaHora, idioma)`, com `null` no que não existia |

Quando o código antigo não dizia o idioma, valia o do contêiner: use o da seção `Ambiente da gravação`. A peça cobre `pt-BR`, `pt`, `en`, `en-US` e `Locale.ROOT`: de 77.140 textos comparados com o Java 8, 3 saíram diferentes, todos com o símbolo do dólar, e 1.520 eram textos que o Java 8 recusava ler. Em outro idioma, ela usa o texto do Java novo: escreva o formato a partir da gravação.

## Armadilhas

- **`-Djava.locale.providers=COMPAT` não resolve.** O Java 25 ignora essa opção.
- **`-Dfile.encoding=ISO-8859-1` ainda funciona, mas não é suportado.** O Java só garante `UTF-8` e `COMPAT`. O certo é dizer a codificação no código.
- **O Java antigo pode ser o da IBM.** Muitas imagens do Liberty trazem o J9, e o `java -version` do contêiner diz. Ele muda G5, G6, G20, G21 e G23.
- **Há mudanças que o inventário não aponta**, porque quase ninguém usa: fuso por extenso, nome de moeda e de país, `String.format` com mês, `LSSerializer`, `UUID` com dígito a mais e outras. Quando a comparação mostrar um texto diferente e nenhuma linha da tabela explicar, procure em [references/outras-mudancas.md](references/outras-mudancas.md).
- **`SimpleDateFormat` em campo `static`** já era um defeito no Java 8 e continua sendo. Se o serviço novo tiver um objeto só no lugar de um por chamada, o defeito passa a aparecer. Crie um por uso.
- **`new URL(texto)` só dá aviso no Java 25. Deixe como está.** A troca que o aviso sugere, `URI.create(texto).toURL()`, lança exceção com espaço, `|`, `{`, aspas ou `%` solto no endereço, e o antigo aceitava todos.
- **Virtual threads** ficam desligadas no pull request 1. Elas mudam quantas chamadas simultâneas chegam ao banco e aos vizinhos.
- **Records, `var` e `switch` com padrões** são bem-vindos no pull request 2. No primeiro, use só quando a classe já precisa ser reescrita, porque um record muda a ordem e o nome dos campos do JSON.
- **`Set.of` e `Map.of`** mudam de ordem a cada execução. Não troque um `HashSet` ou um `HashMap` por eles quando a ordem aparece na resposta.

## Pronto quando

- O projeto compila com `-Dmaven.compiler.release=25` e sobe sem `--add-opens` sem explicação.
- Os casos das rotas com sinal do grupo G saem iguais.
- Cada linha G do `design.md` diz o que foi feito, ou por que não há nada a fazer.
