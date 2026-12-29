# Mudanças raras do Java 8 para o Java 25

O inventário não aponta estes casos, porque quase nenhum serviço REST depende deles. Venha aqui quando a comparação mostrar um texto diferente que nenhuma linha G explica. Tudo foi medido rodando a mesma chamada nas versões. "IBM" é o Java 8 da IBM (J9, 8.0.8.76), que muitas imagens do Liberty usam; sem essa marca, ele responde como o OpenJDK 8.

## Data, hora e idioma

| Chamada | Java 8 | Java 25 | Ajuste |
|---|---|---|---|
| Fuso por extenso (`zzzz`) | `Fuso horário de Brasília`; na IBM, `Horário de Brasília`; em inglês, `Brasilia Time` | `Horário Padrão de Brasília`, `Brasilia Standard Time` | Escrever o nome da gravação |
| `DateTimeFormatter` com a letra `F` | O dia dentro da semana do mês, de 1 a 7: dia 14 escreve `7` | A semana do mês: dia 14 escreve `2` | Fazer a conta no código. `SimpleDateFormat` não mudou |
| `DateTimeFormatter` com `LLL` ou `LLLL` | O número do mês, `2`. Na IBM, o nome | O nome | `FormatosComoAntes.tempo` escreve o número. Se o Java antigo é o da IBM, troque `L` por `M` |
| `String.format` com `%tB`, `%tb`, `%tA`, `%ta`, `%tc` | `Fevereiro`, `fev`, `Quarta-feira`, `Qua` | `fevereiro`, `fev.`, `quarta-feira`, `qua.` | `FormatosComoAntes.data("MMMM", idioma)`, com o padrão que corresponde |
| `String.format` com `%tZ` em inglês | `BRT` | `GMT-03:00` | `FormatosComoAntes.data("z", idioma)` |
| `Date.toLocaleString()` | `04/02/2026 22:30:00` | `4 de fev. de 2026 22:30:00` | `FormatosComoAntes.dataHora(DateFormat.MEDIUM, DateFormat.MEDIUM, idioma)` |
| `MessageFormat` com `{0,date}` ou `{0,number,currency}` | `04/02/2026`, `-R$ 1.234,50` | `4 de fev. de 2026`, e espaço invisível depois do `R$` | `setFormatByArgumentIndex` com o objeto de `FormatosComoAntes` |
| `Currency.getSymbol` e `getDisplayName` | `EUR`, `JPY`, `Dólar norte-americano` | `€`, `JP¥`, `Dólar americano` | Escrever o texto da gravação |
| `Locale.getDisplayCountry` | `República Tcheca`, `Macedônia`, `Suazilândia` | `Tchéquia`, `Macedônia do Norte`, `Essuatíni` | Escrever o texto da gravação |
| `new Locale("he")`, `("id")` e `("yi")` | `getLanguage()` devolve `iw`, `in`, `ji` | Devolve `he`, `id`, `yi` | `-Djava.locale.useOldISOCodes=true`, que o Java 25 aceita com um aviso de que vai sair |

## Endereço, texto e identificador

| Chamada | Java 8 | Java 25 | Ajuste |
|---|---|---|---|
| `URI.create("http://h").resolve("a")` | `http://ha` | `http://h/a` | Montar o endereço como a gravação mostra |
| `new URL("http://a b/c")`, com espaço ou barra vertical no nome do servidor | Aceita | `MalformedURLException` | Dúvida para a pessoa: algum endereço configurado é assim? |
| `UUID.fromString` com dígito a mais em um dos pedaços | Aceita e corta os da esquerda | `IllegalArgumentException` | Se a gravação mostra que aceitava, corte antes de ler |
| Expressão regular com `[^...]` que junta conjuntos, como `[^a-d&&c-f]` ou `[^a-d[e]]` | A negação vale só para o primeiro conjunto | Vale para o resultado inteiro | Escrever a lista de letras sem `&&` nem conjunto dentro de conjunto |
| `Cp1140`, `Cp1141` e `Cp1145` (computador de grande porte, com euro) | `\n` vira o byte `0x25`. Na IBM, `0x15` | `0x15` | Se o Java antigo é o OpenJDK, troque o byte no código. `Cp037`, `Cp273`, `Cp284`, `Cp500` e `Cp1047` não mudaram |

## XML

| Chamada | Java 8 | Java 25 | Ajuste |
|---|---|---|---|
| `LSSerializer` | Quebra a linha depois da declaração e escreve `&#xa;`. Na IBM, sem a quebra e `&#10;` | Sem a quebra, e `&#10;` | No OpenJDK 8, pôr a quebra no texto pronto |
| `LSSerializer` com `format-pretty-print` | Quatro espaços por nível. Na IBM, três, e sem quebra no fim | Quatro | Se o Java antigo é o da IBM, trocar o recuo no texto pronto |
| `Transformer` com `method=html` | Escreve `&ccedil;`. Na IBM, `ç` direto e uma marca por linha | `&ccedil;` | Se o Java antigo é o da IBM, conferir caso a caso com a gravação |
| `Transformer` com `version=1.1` ou `standalone=yes` | Ignora os dois. Na IBM, obedece | Ignora os dois | Se o Java antigo é o da IBM, escrever a declaração no código e usar `omit-xml-declaration` |
| `XMLStreamWriter` com quebra de linha ou tabulação dentro de atributo | Escreve o caractere. Na IBM, `&#xA;` e `&#x9;` | Escreve o caractere | Se o Java antigo é o da IBM, conferir com a gravação |
| Mensagem do leitor de XML na resposta de erro | Texto no idioma do servidor. Na IBM, outro texto | Igual ao OpenJDK 8 | Se o Java antigo é o da IBM, escrever no tratador o texto da gravação |

## O que foi conferido e não muda

- 120.000 números em 17 formatos de texto, fora o `double` muito grande ou muito pequeno (G4).
- A ordem de `HashMap` e `HashSet` com chave de texto, `Double` ou data, no OpenJDK e na IBM.
- `Collator`, `Random` com semente, `Base64` e `URLEncoder`.
- Contas com `Math` só mudam no último dígito, e `StrictMath.pow` dá o mesmo resultado.
