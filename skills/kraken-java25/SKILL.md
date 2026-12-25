---
name: kraken-java25
description: Trata o que muda em um serviço só por sair do Java 8 e ir para o Java 25, mesmo sem tocar no código. Cobre moeda e datas em texto, charset padrão, double em texto, contas com Math.pow e BigDecimal, fuso horário, partes removidas do JDK, TLS e opções da JVM. Use quando o inventário trouxer sinais do grupo G, quando a comparação mostrar data, moeda, acento ou número diferente, ou quando o projeto não compilar ou não subir em Java 25.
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
| G1 | `NumberFormat.getCurrencyInstance` escreve `R$ 1.234,50` com espaço comum | O espaço vira U+00A0, invisível, e ler o texto antigo dá erro | `FormatosComoAntes.moeda()` |
| G2 | `MMM`, `MMMM`, `EEE` e formatos prontos: `24/dez/2026`, `24 de Dezembro de 2026` | `24/dez./2026`, `24 de dezembro de 2026` | `FormatosComoAntes.data(padrao)`, `dataCurta()`, `dataMedia()`, `dataLonga()` |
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

`FormatosComoAntes` está em [assets/FormatosComoAntes.java](assets/FormatosComoAntes.java). Copie para o pacote de compatibilidade do serviço e troque a primeira linha. Ele vale para português do Brasil e saiu igual ao Java 8 em 474 textos de teste. Para outro idioma, escreva o texto a partir da gravação.

## Armadilhas

- **`-Djava.locale.providers=COMPAT` não resolve.** O Java 25 ignora essa opção.
- **`-Dfile.encoding=ISO-8859-1` ainda funciona, mas não é suportado.** O Java só garante `UTF-8` e `COMPAT`. O certo é dizer a codificação no código.
- **`SimpleDateFormat` em campo `static`** já era um defeito no Java 8 e continua sendo. Se o serviço novo tiver um objeto só no lugar de um por chamada, o defeito passa a aparecer. Crie um por uso.
- **`new URL(texto)` só dá aviso no Java 25. Deixe como está.** A troca que o aviso sugere, `URI.create(texto).toURL()`, lança exceção com espaço, `|`, `{`, aspas ou `%` solto no endereço, e o antigo aceitava todos.
- **Virtual threads** ficam desligadas no pull request 1. Elas mudam quantas chamadas simultâneas chegam ao banco e aos vizinhos.
- **Records, `var` e `switch` com padrões** são bem-vindos no pull request 2. No primeiro, use só quando a classe já precisa ser reescrita, porque um record muda a ordem e o nome dos campos do JSON.
- **`Set.of` e `Map.of`** mudam de ordem a cada execução. Não troque um `HashSet` ou um `HashMap` por eles quando a ordem aparece na resposta.

## Pronto quando

- O projeto compila com `-Dmaven.compiler.release=25` e sobe sem `--add-opens` sem explicação.
- Os casos das rotas com sinal do grupo G saem iguais.
- Cada linha G do `design.md` diz o que foi feito, ou por que não há nada a fazer.
