# Token próprio em base64, que não é JWT

O consumidor manda um texto em base64, e o serviço tira dele dados como agência, canal ou usuário. Não há biblioteca de segurança no meio: é um texto de posição fixa, com separador, XML ou bytes. **A migração lê o mesmo token e monta os mesmos dados.** Não troque por JWT nem por Spring Security, e não passe a validar o que hoje não é validado.

**O formato não é fixo.** Um token traz um campo que outro não traz, e cada serviço lê o que precisa. Não espere um desenho pronto da pessoa: o código deste serviço diz o que ele lê. Campo ausente é caso normal, e não erro.

## 1. Descubra no código

O sinal G24 aponta onde o código abre base64. Se quem abre é uma lib da empresa, o inventário não mostra: procure cabeçalho, cookie ou campo que entra em uma chamada de lib e volta como objeto. Escreva na regra de cada rota, com arquivo e linha:

- **Onde chega:** cabeçalho, cookie, parâmetro ou corpo. E o nome.
- **Quem abre:** `java.util.Base64`, `BASE64Decoder`, commons-codec, JAXB ou lib da empresa, com a versão.
- **Como vira texto:** o charset escrito no código ou, sem ele, o do servidor antigo (`file.encoding` do contêiner).
- **Os campos que este serviço lê:** nome, como acha cada um (posição, separador, rótulo), ordem, posição inicial, tamanho, espaços ou zeros à esquerda, e o que o código faz com cada um (`trim`, número, data).
- **Quando o campo falta:** nulo, vazio, valor padrão, exceção ou outro caminho. Vale o que o código faz hoje, campo por campo.
- **O que só existe no token:** o dado que não vem no corpo nem no endereço. Se ele se perde, nada no pedido mostra.
- **Para onde vai cada campo:** resposta, regra, banco, log, ou chamada a outro sistema.
- **Para quem o token inteiro é repassado,** como um sistema de gestão de segurança: em que cabeçalho ou campo, e se vai igual ao que chegou. Repasse o texto recebido. Abrir e montar de novo pode mudar espaço, `=` e acento.
- **A ordem:** o serviço usa os dados antes ou depois de o outro sistema responder? E quando ele recusa, demora ou cai? O token sem assinatura não se prova sozinho, então essa ordem é regra de segurança. Mantenha.
- **O que acontece com token ausente, vazio, cortado ou ilegível:** o status e o corpo de hoje, mesmo que seja um 500.
- **Se é cifrado ou assinado:** o algoritmo, e de onde vem a chave. Nunca o valor dela.

O que o código não disser é dúvida para a pessoa, no `proposal.md`. **Nunca peça nem grave um token real.**

## 2. Grave os casos, antes de migrar

O token do caso é inventado e fica legível: `"X-Token": "${base64:ISO-8859-1:0001JOÃO  20261230}"`. Se ele chega no `Authorization`, se é cifrado ou assinado, use `${env:NOME}` com um token do ambiente de teste. Se o texto tem chave ou aspas, escreva o base64 pronto.

| Caso | Por que |
|---|---|
| Válido, e mais um para cada campo com outro valor | Prova que o campo certo alimenta o lugar certo |
| Um sem cada campo que pode faltar, e um com todos | Prova o valor padrão, o nulo ou o erro de hoje |
| Com um campo a mais, que o serviço não lê | O antigo ignora, e o novo também precisa ignorar |
| Com acento, e com o nome no tamanho máximo | O charset errado troca a letra e **desloca os campos seguintes** |
| Ausente, vazio, cortado no meio e com letra que não é base64 | É onde os leitores divergem |
| Sem o `=` do fim, com espaço ou quebra de linha, com `-` e `_` no lugar de `+` e `/` | Só o que o consumidor pode mandar hoje |
| Mais curto que o esperado | O `substring` lança exceção, e o status dela é contrato |

Se o token ou um campo vai para outro sistema, ligue o espião: ele mostra se saiu o mesmo token, sem gravar o valor. Grave também a recusa e a queda desse sistema (`-v-vizinho-401`, `-403`, `-500`). Se o campo só vai para o log ou para o banco, a comparação das respostas não mostra: escreva como a pessoa confere.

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

- Cada campo que o código lê tem destino, um caso que muda só ele e, se pode faltar, um caso sem ele.
- Os casos de token ruim saem com o status e o corpo gravados.
- Se o token é repassado, o `comparar-saidas` sai igual, também quando o outro sistema recusa.
