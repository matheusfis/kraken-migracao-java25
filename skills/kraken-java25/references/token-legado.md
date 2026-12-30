# Token próprio em base64, que não é JWT

O consumidor manda um texto em base64, e o serviço tira dele dados como agência, canal ou usuário. Não há biblioteca de segurança no meio: é um texto de posição fixa, com separador, XML ou bytes. **A migração lê o mesmo token e monta os mesmos dados.** Não troque por JWT nem por Spring Security, e não passe a validar o que hoje não é validado.

## 1. Descubra

O sinal G24 aponta onde o código abre base64. Se quem abre é uma lib da empresa, o inventário não mostra: procure cabeçalho, cookie ou campo que entra em uma chamada de lib e volta como objeto. Escreva na regra de cada rota, com arquivo e linha:

- **Onde chega:** cabeçalho, cookie, parâmetro ou corpo. E o nome.
- **Quem abre:** `java.util.Base64`, `BASE64Decoder`, commons-codec, JAXB ou lib da empresa, com a versão.
- **Como vira texto:** o charset escrito no código ou, sem ele, o do servidor antigo (`file.encoding` do contêiner).
- **Os campos:** ordem, posição inicial, tamanho, espaços ou zeros à esquerda, e o que o código faz com cada um (`trim`, número, data).
- **Para onde vai cada campo:** resposta, regra, banco, log, ou chamada a outro sistema. O token repassado inteiro também conta.
- **O que acontece com token ausente, vazio, cortado ou ilegível:** o status e o corpo de hoje, mesmo que seja um 500.
- **Se é cifrado ou assinado:** o algoritmo, e de onde vem a chave. Nunca o valor dela.

O que o código não disser é dúvida para a pessoa, no `proposal.md`. **Nunca peça nem grave um token real:** peça o desenho dos campos.

## 2. Grave os casos, antes de migrar

O token do caso é inventado e fica legível: `"X-Token": "${base64:ISO-8859-1:0001JOÃO  20261230}"`. Se ele chega no `Authorization`, se é cifrado ou assinado, use `${env:NOME}` com um token do ambiente de teste. Se o texto tem chave ou aspas, escreva o base64 pronto.

| Caso | Por que |
|---|---|
| Válido, e mais um para cada campo com outro valor | Prova que o campo certo alimenta o lugar certo |
| Com acento, e com o nome no tamanho máximo | O charset errado troca a letra e **desloca os campos seguintes** |
| Ausente, vazio, cortado no meio e com letra que não é base64 | É onde os leitores divergem |
| Sem o `=` do fim, com espaço ou quebra de linha, com `-` e `_` no lugar de `+` e `/` | Só o que o consumidor pode mandar hoje |
| Mais curto que o esperado | O `substring` lança exceção, e o status dela é contrato |

Se o campo vai para outro sistema, ligue o espião. Se só vai para o log ou para o banco, a comparação das respostas não mostra: escreva como a pessoa confere.

## 3. Migre com o mesmo leitor

| No Java 8 | No Java 25 | Medido com textos inventados |
|---|---|---|
| `java.util.Base64` | O mesmo, com o mesmo tipo: comum, URL ou MIME | Igual nos 15 formatos testados |
| `DatatypeConverter.parseBase64Binary` | O de `jakarta.xml.bind` | 400.000 iguais. Com `=` a menos, a classe da exceção pode mudar |
| `Base64.decodeBase64`, commons-codec 1.4 | O mesmo, na 1.22.1 que o Spring Boot traz | 400.000 iguais |
| `Base64.decodeBase64`, commons-codec 1.13 | O mesmo, mas ele recusava token cortado e a versão nova aceita | 27.313 de 400.000 diferentes. Todas são textos que ele recusava, então quem funciona hoje não sente. Para manter até o erro, fixe a 1.13: 400.000 iguais. O `CodecPolicy.STRICT` não serve, porque recusa ainda mais |
| `sun.misc.BASE64Decoder` | `Base64ComoAntes.ler`, em [Base64ComoAntes.java](../assets/Base64ComoAntes.java) | 400.000 iguais, com o Java comum e com o da IBM. O `java.util.Base64` **lança exceção** onde ele aceitava |

- **Escreva o charset** em todo `new String(bytes)` e `getBytes()`: o do servidor antigo, mesmo que pareça errado. Com `US-ASCII`, um nome com acento em UTF-8 ocupa mais posições, e os campos seguintes dependem disso. Com o charset escrito, 200.000 textos ficaram iguais aos do Java 8, em `US-ASCII`, `UTF-8` e `ISO-8859-1`.
- **Leitor em outra lib:** trate com a skill `kraken-libs` e prove com os mesmos casos.
- **Cifra com o provedor `IBMJCE`:** ele só existe no Java da IBM. Tire o nome do provedor, mantenha o algoritmo por extenso (`DES/CBC/PKCS5Padding`) e prove com token do ambiente de teste. Essa troca não foi medida.
- **Objeto Java serializado dentro do base64:** não foi medido. É dúvida para a pessoa.
- **Não escreva o token no log**, nem em mensagem de erro nova.

## Pronto quando

Cada campo do token tem posição, destino e um caso que muda só ele, e os casos de token ruim saem com o status e o corpo gravados.
