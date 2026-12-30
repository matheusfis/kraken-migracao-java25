# O que muda no Java 25 e no Spring Boot 4

O mesmo código, levado de Java 8 e Liberty para Java 25 e Spring Boot 4, **não responde igual**. Isso foi analisado e medido: chamamos os dois lados com os mesmos pedidos e comparamos as respostas. Foram 184 diferenças possíveis, e 182 aparecem quando só se trocam as anotações.

Esta página traz as que mais pesam, para você avaliar no seu serviço. Os códigos, como A1, indicam a linha da [tabela completa](../fontes/diferencas.md), com a medição e a fonte.

> **De onde vêm estes números:** serviços de exemplo, com Liberty 17.0.0.2 e Java 8 de um lado, Spring Boot 4.2.1 e Java 25 do outro. Nenhum serviço real foi medido. Outra versão pode se comportar de outro jeito, e o seu serviço pode ter casos que não estão aqui.

## 1. O que continua diferente, mesmo com o Kraken

Avalie cada linha **antes da virada**. Quase todas se respondem com o log de acesso de produção.

| Cenário | Antes | Depois | O que avaliar |
|---|---|---|---|
| Página na raiz `/` e endereços do Liberty, como `/health` e `/metrics` (E13, E16) | Respondem | Deixam de existir, se ninguém os recriar | Quem chama: balanceador, monitoração. O Kraken tem uma peça que recria os que você confirmar |
| Descrição da API em `?_wadl` (E14) | 200, com o XML | Deixa de existir | Se alguém gera cliente por ela |
| Cookie `LtpaToken2` (F35) | Quem entrou com senha volta só com o cookie | 401 | Quantos consumidores mandam o cookie sem a senha |
| Nome do servidor no `Location` (F36) | O do primeiro pedido depois da subida | O que cada consumidor chamou | O nome que aparece hoje em uma resposta de produção |
| Erro 500 que ninguém tratou (F7) | Página HTML do Liberty | 500 sem corpo, de propósito: a página mostrava classe e linha do código | Se alguém lê o texto dessa página |
| Pedido HTTP fora da norma (E11) e `%` solto na URL (E7) | 200, e 500 no `%` | 400 | Robôs e clientes feitos à mão |
| Upload sem `boundary`, o separador das partes (C14) | 200 | 500 | Clientes feitos à mão que enviam arquivo |
| Resposta fora da norma de outro sistema (H15, H18) | Texto cortado passa. JSON em ISO-8859-1 não é lido | Texto cortado dá erro. O JSON passa a ser lido | Os sistemas que o serviço chama |
| `X-Powered-By`, texto `OK` ao lado do 200, `Content-Language-Cxf` (F12, F13, F37) | Aparecem | Somem | Quase ninguém usa. Confira cliente feito à mão |

Na revisão crítica, em um serviço com 370 chamadas refeito à mão com o Kraken, 58 saíram diferentes: 30 só na ordem do cabeçalho `Allow`, que o próprio Liberty troca de uma subida para outra, 19 na página de erro (F7) e 9 em casos raros, como `TRACE` e número com casa decimal acima de 10 milhões.

## 2. O que depende do código do seu serviço

O Kraken aponta estes pontos, mas não há ajuste automático. O agente escreve a solução na especificação, e **uma pessoa precisa conferir**.

| Cenário | O que acontece sem cuidado | O que avaliar |
|---|---|---|
| Dado da chamada guardado em campo da classe (A1, H1, H2) | **Um consumidor recebe o dado de outro**, com status 200. Em teste, 399 de 400 chamadas simultâneas | Todo campo que muda, na rota e nas classes que ela usa. Teste com chamadas ao mesmo tempo |
| Conexão aberta direto no `DataSource` (H6) | Fica fora da transação: o erro não desfaz a gravação | Rotas que gravam. Force o erro e leia de novo |
| Isolamento e quantidade de conexões do banco (H9, H10) | O isolamento pode mudar, menos no Oracle. As conexões caem de 50 para 10 | Os valores do `server.xml` e o tempo com carga |
| Rota, filtro ou tratador dentro de uma lib (E23) | Some sem erro e sem aviso | As classes que o inventário lista em cada lib |
| Dados tirados de um token próprio em base64, que não é JWT (G24, G3) | O leitor novo recusa token que o antigo aceitava, e um acento pode **deslocar os campos seguintes**, com status 200 | Os campos que o código lê, o que acontece quando um falta, para quem o token é repassado e a codificação do servidor antigo |
| Lib antiga que lê classes internas do Java (G9) | Erro só quando a lib é usada | Cada [lib da empresa](libs.md) |
| Spring Security no projeto (F16) | Recusa `;` e `%2F` no caminho e acrescenta cabeçalhos, mesmo liberando tudo | Se ele entrou por uma lib, sem ninguém pedir |
| Conexão segura antiga: TLS 1.0, 1.1 e `TLS_RSA_*` (G10, G13) | O Java 25 recusa, e o Java 8 anterior a 2021 aceitava | O que o balanceador e os sistemas vizinhos aceitam |
| Datas entre novembro e fevereiro (G7) | Java 8 de 2017 ainda aplica o horário de verão que acabou. O novo mostra a hora certa, uma hora a menos | A versão do Java e o fuso do contêiner de hoje |
| Divisão com `DECIMAL64` no Java da IBM (G6) | O valor é igual, mas o texto muda: `50.00000000000000` vira `50` | Valores calculados que vão para o JSON |

## 3. O que muda no Spring Boot 4 e o Kraken ajusta

São os cenários mais comuns. O ajuste só vale se foi aplicado, então confira se a especificação tem um caso gravado para cada um que o seu serviço usa.

| Cenário | Java 8 e Liberty | Spring Boot 4 sem ajuste |
|---|---|---|
| Campo como `vParcela` (A3) | Entra e sai no JSON | **Some do JSON, com status 200** |
| `Date` e `LocalDate` no JSON (B1, B2) | Número, e objeto com `year` e `month` | Texto |
| Enum com `toString` próprio (B3) | Sai pelo nome da constante | Sai pelo `toString` |
| Campo desconhecido no pedido (C1) | 500 | Aceita e ignora |
| JSON quebrado ou tipo errado (C2) | 500 sem corpo | 400 com o JSON de erro do Spring |
| `null` em número ou booleano (C3) | Aceita, com o padrão do tipo | 400 |
| Formulário em `PUT`, `PATCH` ou `DELETE` (C20) | Chega inteiro | **Chega vazio, com status 200** |
| Parâmetro que não veio (D1) | Nulo, zero ou falso | 400 |
| Parâmetro inválido (D2) | 404 | 400 |
| Vírgula em parâmetro de lista (A5) | Um item | Dois itens |
| Parâmetro de texto repetido (A9) | Vale o primeiro | Junta os dois |
| Barra no fim do endereço (E1) | 200 | 404 |
| Mais de 1.000 parâmetros (C18) e upload com 60 partes (C16) | 200 | 400 ou 413 |
| Método `void` (F2) | 204 | 200 |
| Corpo dos erros 400, 404, 405 e 415 (F6) | Vazio | JSON do Spring |
| Texto das validações (F11) | Sempre em inglês | Muda, e segue o idioma do pedido |
| Dois tratadores para o mesmo erro (F23) | Vale o mais próximo do erro | Pode valer o geral: 422 vira 500 |
| Download com mais de 30 segundos (A14) | Vai até o fim | **Corta aos 30 segundos, com status 200** |
| Senha conferida pelo servidor (F33) | 401 antes da rota | **API aberta**, se ninguém levar as regras |
| Transação que o EJB abria sozinho (H4) | O erro desfaz a gravação | A gravação fica no banco |
| Erro de outro sistema (H17) | O consumidor recebe o status dele | Tudo vira 500 |

## 4. O que muda só por sair do Java 8

Acontece com qualquer framework. O Kraken traz peças para estes casos, mas elas precisam entrar no lugar certo do código.

| Cenário | Java 8 | Java 25 |
|---|---|---|
| Moeda em português (G1) | `R$ 1.234,50` com espaço comum | O espaço vira outro caractere, igual aos olhos. Quem lê ou compara o texto quebra |
| Data em formato pronto (G2) | `24/12/26` | `24/12/2026`. Nome de mês também muda |
| Texto sem charset declarado (G3) | Depende do servidor | Sempre UTF-8: o acento pode trocar |
| `Math.pow` em conta de parcela (G5) | Referência | O último dígito pode mudar. Arredondando para 2 casas, nenhuma de 1 milhão mudou |
| `double` e `float` muito grandes viram texto (G4) | `1.10000005E10` | `1.1E10`. Dinheiro em faixa normal não mudou |
| Texto da exceção que vai na resposta (G14) | Curto, ou nulo | Outro texto, que pode mostrar nome de campo do código |
| `\b` com acento em expressão regular (G15) | Letra com acento faz parte da palavra | Não faz mais: a busca erra |
| Opções da JVM, como `-XX:MaxPermSize` (G11) | Aceita | **O serviço não sobe** |
| `POST` quando a conexão com outro sistema cai (H19) | O Liberty manda uma vez | **O Java pode mandar duas** |

## Como avaliar no seu serviço

1. Leia a parte 1 com quem conhece os consumidores e o log de acesso.
2. No `inventario.md`, veja quais códigos o Kraken encontrou no seu código. Os que dependem de quem chama ou do ambiente não aparecem lá.
3. Para cada código que se aplica, confira se existe um caso gravado. Se não existir, peça ao especificador.
4. Diferença que você aceitar vai para o `desvios.md`, com motivo, nome e data.
5. Achou uma que não está na tabela? Inclua, seguindo o [guia de contribuição](../CONTRIBUTING.md).

**Não foram medidos:** Oracle, MongoDB, Kafka, cache, transação com dois bancos, tarefa agendada de EJB, HTTPS no próprio servidor, carga e memória. Se o seu serviço usa algum, teste à parte.
