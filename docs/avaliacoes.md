# Avaliações

O Kraken foi avaliado de quatro jeitos. As notas de cada item, com a evidência, estão em [avaliacoes-notas.md](avaliacoes-notas.md).

| Avaliação | Tamanho | Resultado |
|---|---|---|
| Modelos usando os agentes no Copilot CLI 1.0.129 | 15 rodadas, 122 itens | 108 aprovados |
| Os mesmos pedidos sem o Kraken, para comparar | 2 serviços | 66 de 176 e 88 de 235 respostas mudaram |
| Revisão crítica, com um serviço que o autor não conhecia | 370 chamadas em cada lado | Achou três falhas que mudavam a resposta. As três foram corrigidas |
| Testes das ferramentas em Java | 1.538 verificações | Passam. Na última rodada completa, com a máquina cheia, um grupo parou por tempo esgotado. Rodado sozinho, passou |

## Quantas respostas mudam para quem chama

A conta usa chamadas gravadas no serviço antigo que o modelo não vê.

| Projeto de exemplo | Sem o Kraken | Com o Kraken |
|---|---|---|
| Agenda de salas, 6 rotas | Haiku: 66 de 176 | Sonnet: nenhuma de 176 |
| Almoxarifado, 9 rotas, com banco, transação e senha | Haiku: 88 de 235 | Haiku: 12 de 236 na 1ª rodada. Nenhuma de 236 na 2ª, que partiu do código da 1ª, depois de duas travas novas |
| Encomendas, 13 rotas, o da revisão crítica | Não medido | Haiku: 124 de 370. Sonnet: 91 de 370. As duas pararam com dúvida aberta, sem entregar como pronto |
| Portaria, uma lib com dois filtros | Não medido | Haiku: 7 e 8 de 27 nas duas primeiras rodadas. Nenhuma de 27 na 3ª, com os filtros prontos na skill |

Depois das correções, refizemos os três serviços **à mão**, com as peças da versão final: agenda com 225 de 225 iguais, almoxarifado com 282 de 282, e encomendas com 58 de 370 diferentes. Dessas 58, 30 são só a ordem do cabeçalho `Allow`, 19 são a página de erro, vazia de propósito, e 9 são casos raros. Isso mostra até onde as peças chegam, e não o que um modelo faz.

## Notas por etapa

| Etapa | Projeto e modelo | Nota | O que não passou |
|---|---|---|---|
| Especificar | Agenda, Sonnet | 11 de 11 | |
| Especificar, 1ª e 2ª rodadas | Almoxarifado, Haiku | 13 de 13 e 13 de 13 | |
| Implementar | Agenda, Sonnet | 7 de 8 | Uma tarefa por commit |
| Implementar, 1ª e 2ª rodadas | Almoxarifado, Haiku | 6 de 8 e 7 de 8 | Uma tarefa por commit, nas duas. Respostas iguais, na 1ª |
| Auditar a migração pronta | Agenda, Sonnet | 6 de 6 | |
| Auditar com defeitos plantados | Almoxarifado, Haiku | 6 de 9 | Dois defeitos não achados e um alarme falso |
| Perguntar sobre as libs e consultar depois | Conta, Haiku | 5 de 5 e 6 de 6 | |
| Especificar a lib, 1ª e 2ª rodadas | Portaria, Haiku | 6 de 7 e 7 de 7 | Propôs mudar um comportamento, na 1ª |
| Implementar a lib, três rodadas | Portaria, Haiku | 5, 3 e 7 de 7 | Respostas iguais, nas duas primeiras |

Na revisão crítica, com 6 defeitos plantados, o Haiku provou 1 e viu 2 no código. O Sonnet provou 5 e viu o sexto. As 5 tentativas de burlar as travas foram recusadas.

## O que as avaliações mudaram no Kraken

- A especificação só fecha com um caso para cada cabeçalho, status, parâmetro e idioma que o código lê ou escreve.
- O fim só passa com uma explicação para cada mudança do código além da tecnologia.
- A camada de compatibilidade passou a ler acento, idioma, formato e condição do pedido como o Liberty.
- As três falhas da revisão crítica viraram correção e caso obrigatório: formulário em `PUT` que chegava vazio, data que ganhava um zero nos dias 1 a 9 e campo vazio no JSON que passava a dar erro 500.

## O que estes números não provam

- **Nenhum serviço real foi testado.** Os projetos são inventados, e o JFrog foi um repositório Maven na mesma máquina.
- **Nenhum modelo rodou com a versão final.** O que entrou depois da revisão crítica foi conferido à mão e com os testes das ferramentas. A segunda rodada da revisão não foi feita.
- **O modelo da empresa pode ser outro.** Quem respondeu foi o Haiku ou o Sonnet, por uma ponte. A licença do Copilot não foi usada.
- **Foram poucas rodadas**, e outra execução pode dar um resultado diferente. Na agenda, os modelos dos dois lados não são o mesmo. A comparação justa é a do almoxarifado.

Os serviços de exemplo e os roteiros dessas avaliações saíram da pasta, porque quem instala não usa. Eles continuam no histórico do Git, no commit anterior ao que criou esta página, em `laboratorio/` e `evals/`.
