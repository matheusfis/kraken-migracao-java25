# Code smells comuns em serviço JAX-RS antigo

| O que você vê | O que fazer | Cuidado |
|---|---|---|
| Endpoint com centenas de linhas | Tire uma responsabilidade por vez, com "extrair método" e depois "mover para classe" | A ordem das validações decide qual erro sai primeiro |
| Regra de negócio dentro do endpoint ou do DAO | Leve para uma classe do `dominio`, que recebe tipos simples | Mantenha o mesmo arredondamento e a mesma escala |
| `Map<String, Object>` como resposta | Mantenha no pull request 2. Só vire classe se todos os casos daquela rota estiverem gravados | Chave ausente é diferente de chave nula |
| Classe que faz tudo (`Util`, `Helper`, `Manager`) | Divida pelo assunto. Mova só o que é usado | |
| Campo público, método estático com estado | Encapsule. Estado de uma chamada vira parâmetro | Sinal A1 e H1 |
| `catch (Exception e)` que engole o erro | Mantenha o que a chamada devolve hoje. Acrescente o log | Deixar o erro subir muda o status |
| Vários `if` por tipo ou por código de produto | `switch` com padrões, ou uma classe por variação atrás de uma interface | Confira o caso padrão e o valor nulo: `switch` com nulo lança erro |
| Número ou texto solto repetido | Constante com nome, ou configuração se muda por ambiente | |
| `new Servico()` dentro de método | Receba pelo construtor | O objeto novo por chamada podia ser de propósito (A1) |
| `synchronized` | Confira o que ele protege antes de tirar. Quando fizer sentido, `ReentrantLock` | |
| Conversão manual repetida entre classes | Um método ou uma classe de conversão, com teste | Campo esquecido some do JSON |
| `SimpleDateFormat` em campo estático | `DateTimeFormatter`, que aguenta chamadas ao mesmo tempo | O texto de saída tem que ser o mesmo. Veja `FormatosComoAntes` na skill `kraken-java25` |
| Comentário que repete o código, código comentado | Apague | |

## Tamanho dos passos

- Um commit por passo, com até umas 200 linhas mudadas. Quem revisa consegue ler.
- Renomear e mudar comportamento nunca ficam no mesmo commit.
- Mover arquivo e editar o conteúdo ficam em commits separados, para o Git mostrar o histórico.

## O que usar do Java 25

Use quando deixa o código mais fácil de ler, e não para mostrar a versão nova: `record` para dados internos, `switch` com valor de retorno, bloco de texto para SQL, `var` quando o tipo está óbvio na linha, `List.copyOf` nas bordas. `String.formatted` segue o idioma da máquina, como `String.format`: passe o `Locale` quando o texto sai na resposta.
