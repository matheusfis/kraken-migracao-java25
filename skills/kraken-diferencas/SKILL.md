---
name: kraken-diferencas
description: Tabela medida do que muda para quem chama quando um serviço sai de Java 8 com JAX-RS no WebSphere Liberty e vai para Java 25 com Spring Boot 4, com o ajuste de cada caso e quem o resolve. Cada linha tem um código, como A5 ou F10. Use sempre que aparecer um desses códigos no inventário, no design.md, em uma tarefa ou em um comentário, e quando a comparação mostrar uma resposta diferente e a causa não estiver clara.
---

# O que muda para quem chama

Cada linha foi medida com o mesmo pedido no serviço antigo e no novo, ou diz que não foi. O código nunca muda de sentido.

## Como usar

1. **Tem o código?** Abra só o arquivo do grupo, pela letra, e procure `## CODIGO`:

   ```
   references/a.md   references/b.md   references/c.md   references/d.md
   references/e.md   references/f.md   references/g.md   references/h.md
   ```

2. **Não tem o código?** Ache pelo título no índice abaixo. Se o ponto de partida é um erro da comparação, comece por `sintomas.md`, nas referências da skill `kraken-comparacao`.
3. **Leia "Quem resolve".** Se a camada de compatibilidade ou a base já resolvem, não escreva código novo: confira se a peça foi copiada. Se ninguém resolve sozinho, olhe o código do serviço e siga o ajuste.

## Quem aponta cada linha

- O `Inventario.java` aponta os códigos que dependem do código do serviço: quase todos de A, B, C, D, G e H, e os de E e F que falam de filtro, servlet, `web.xml`, tratador de erro e classe do JAX-RS. Se ele não apontou um desses, o serviço não deve ter o problema.
- O resto de E e F vale para todo serviço, como barra no fim do endereço, `Accept` malformado e corpo dos erros. Quem prova são os casos `GERAL-v-*`, que o `Contrato.java sugerir` cria.

## Índice

<!-- indice: gerado por fontes/Tabela.java -->

**A. Erros silenciosos: status 200 com o resultado errado.** A1 dado guardado em campo da classe do endpoint; A2 validação pulada no CXF com um objeto por chamada; A3 campo com uma letra minúscula antes de maiúscula; A4 getter que começa com sigla ou letra maiúscula dupla; A5 vírgula dentro de um parâmetro de lista; A6 booleano escrito de outro jeito; A7 regras `@NotEmpty`, `@NotBlank` e `@Email` do Hibernate; A8 validação que hoje está desligada; A9 parâmetro ou cabeçalho de texto repetido; A10 DTO com anotações de XML (JAXB); A11 `@JsonProperty` e `@JsonIgnore` que hoje não valem; A12 campo de formulário com o mesmo nome na URL; A13 cookie repetido; A14 download que passa de 30 segundos.

**B. JSON de saída.** B1 `java.util.Date`; B2 `LocalDate` e outras datas do `java.time`; B3 enum com `toString` próprio; B4 ordem dos campos; B5 campo nulo; B6 `Optional` e `java.sql.Date`; B7 `Locale` em DTO; B8 `ObjectMapper` configurado pelo serviço; B9 data escrita em texto no JSON; B10 emoji no JSON.

**C. Corpo do pedido.** C1 campo que a classe não conhece; C2 JSON quebrado, tipo errado, enum inválido ou vazio; C3 `null` em campo `int`, `boolean` ou outro primitivo; C4 texto sobrando depois do JSON; C5 corpo vazio; C6 corpo com o texto `null`; C7 charset declarado em um JSON; C8 tipo próprio com construtor de texto dentro do JSON; C9 formulário com mais de 2 MB; C10 `Content-Type` malformado, como `json`; C11 corpo vazio em parâmetro `String`; C12 XML ilegível; C13 campo vazio, ou número, enum e booleano em texto; C14 upload sem `boundary`; C15 JSON ilegível em rota aberta por outra classe; C16 upload grande, com muitas partes ou com nome de arquivo longo; C17 pedido grande recusado antes de ser lido; C18 mais de 1.000 parâmetros em um pedido; C19 XML que declara ISO-8859-1; C20 formulário em `PUT`, `PATCH` ou `DELETE`; C21 data em texto no corpo do pedido.

**D. Parâmetros da URL, do cabeçalho e do cookie.** D1 parâmetro que não veio; D2 valor que não converte; D3 número vazio, como `pagina=`; D4 enum vazio ou em minúsculas; D5 tipo próprio com `fromString`; D6 enum com `fromString` próprio; D7 cookie com espaço, aspas, vírgula ou JSON; D8 número com espaço ou em hexadecimal; D9 texto vazio com valor padrão; D10 `Boolean`, `Date` e `Character` como parâmetro; D11 `int` em `@CookieParam`, sem o cookie; D12 formulário com outro tipo ou outra codificação; D13 cabeçalho que chega em duas linhas, lido no código; D14 formulário recebido como texto; D15 idioma e formato pedidos, lidos no código.

**E. Endereço e pedido HTTP.** E1 barra no fim do endereço; E2 barra dupla; E3 `%2F` no caminho; E4 barra vertical, chaves ou aspas sem codificar; E5 acento sem codificar na URL; E6 cabeçalhos ou URL com mais de 8 KB; E7 sinal `%` solto na URL; E8 porta e endereço base; E9 contrabarra codificada (`%5C`) no caminho; E10 nome do servidor com sublinhado; E11 pedido HTTP fora da norma; E12 `X-HTTP-Method-Override`; E13 verificação de saúde na raiz `/`; E14 descrição da API em `?_wadl`; E15 páginas que não existiam; E16 endereços que o próprio Liberty publica; E17 `GET` em classe com `@Consumes`; E18 atalhos do motor antigo na URL; E19 filtro de pedido em rota que não existe; E20 duas rotas que servem para o mesmo endereço; E21 acento codificado em ISO-8859-1 na URL; E22 classe que o servidor antigo não usa; E23 classe de biblioteca que o servidor usa sozinho; E24 caminho lido por filtro ou servlet; E25 começo do endereço escrito de outro jeito; E26 cookie lido por `getCookies()`; E27 arquivo de `src/main/webapp`; E28 recurso pedido ao servidor; E29 verbo que o servlet não trata; E30 parâmetro e charset lidos por filtro ou servlet; E31 cabeçalhos do proxy; E32 formulário lido pelo `HttpServletRequest` da rota; E33 filtro que embrulha o pedido; E34 filtro do JAX-RS que muda o pedido.

**F. Resposta HTTP.** F1 método que devolve nulo; F2 método `void`; F3 cabeçalho `Location`; F4 `Location` atrás de proxy; F5 resposta em `text/plain`; F6 corpo dos erros 400, 404, 405, 406, 409 e 415; F7 erro que ninguém tratou; F8 `Accept` malformado, como `json`; F9 cabeçalho `Accept` nas respostas 406 e 415; F10 cabeçalho `Allow` em 405, `OPTIONS` e em caminho que não existe; F11 texto padrão das validações; F12 `X-Powered-By` e `Content-Language`; F13 texto ao lado do status; F14 tamanho do corpo; F15 conexão parada; F16 presença do Spring Security; F17 `Content-Disposition` que ninguém pediu; F18 `Accept` com charset ISO-8859-1; F19 caminho do campo no erro de validação; F20 `Accept` vazio; F21 tratador geral que pega os erros do framework; F22 erro que já leva a resposta pronta; F23 dois tratadores que servem para o mesmo erro; F24 erro dentro de outro erro; F25 erro de validação com tratador geral; F26 `ETag` e `Last-Modified`; F27 resposta que grava cookie; F28 método sem `@Produces`; F29 cabeçalho de resposta com dois valores; F30 erro com objeto em rota de texto; F31 conexão depois de um erro; F32 cabeçalho posto por filtro de resposta; F33 senha conferida pelo servidor; F34 papel e verbo trocado; F35 cookie de sessão do servidor; F36 servidor que aparece no `Location`; F37 endereço e cabeçalho montados pelas classes do JAX-RS; F38 cabeçalhos da resposta com mais de 8 KB; F39 condição do pedido conferida pelo código; F40 erro mandado com `sendError`; F41 página de erro do `web.xml`; F42 redirecionamento com `sendRedirect`; F43 tipo e charset escritos fora da rota; F44 cookie gravado com `addCookie`; F45 rota que recebe `HttpServletResponse`; F46 sessão HTTP; F47 filtro do JAX-RS que troca corpo, tipo ou status da resposta.

**G. O próprio Java.** G1 moeda em português; G2 data e hora em formato pronto ou com nome de mês; G3 texto convertido sem dizer o charset; G4 `double` e `float` viram texto; G5 `Math.pow` em conta de parcela; G6 `BigDecimal` dividido com `MathContext.DECIMAL64` no Java da IBM; G7 horário de verão que não existe mais; G8 partes que saíram do Java; G9 lib antiga que lê classes internas do Java; G10 TLS com `TLS_RSA_*`; G11 opções da JVM; G12 nome do fuso em `Date.toString()`; G13 TLS 1.0 e 1.1; G14 texto da exceção na resposta; G15 expressão regular com borda de palavra e acento; G16 conta que deu `NaN`; G17 data em texto que o Java 8 recusava; G18 `Accept` das chamadas feitas pelo serviço; G19 tipo do arquivo pelo nome; G20 XML escrito com recuo; G21 ordem de `Properties`, e de mapa com chave `BigDecimal` ou `BigInteger`; G22 arquivo de mensagens em UTF-8; G23 XML montado com `Transformer` ou `XMLStreamWriter`, no Java da IBM; G24 texto em base64 aberto pelo código, como um token próprio que chega no pedido.

**H. Injeção, EJB, banco e chamadas a outros sistemas.** H1 classe injetada sem escopo declarado; H2 EJB `@Stateless` com dado em campo; H3 EJB `@Singleton` atende um por vez; H4 transação que o EJB abria sozinho; H5 método herdado fora da transação; H6 `getConnection()` direto no `DataSource`; H7 exceção que sai de um EJB; H8 exceção verificada não desfaz a gravação; H9 isolamento da transação; H10 quantidade de conexões com o banco; H11 valor ou `DataSource` buscado por JNDI; H12 objeto criado antes da hora; H13 motor do JPA; H14 interceptador de CDI ou EJB; H15 endereço de outro sistema, montado pelo cliente do JAX-RS; H16 pedido que o cliente do JAX-RS manda; H17 erro de outro sistema que chega a quem chama; H18 leitura da resposta de outro sistema; H19 `POST` mandado duas vezes quando a conexão cai.

<!-- fim do indice -->

## Diferença que não está aqui

Pode acontecer. Meça antes de concluir: a mesma chamada nos dois serviços, com `curl -i`. Depois registre em `duvidas.md` o pedido, as duas respostas e a causa provável. Uma linha nova na tabela começa assim.
