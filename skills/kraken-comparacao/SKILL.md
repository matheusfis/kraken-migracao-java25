---
name: kraken-comparacao
description: Compara o serviço novo com as respostas gravadas do serviço antigo, explica cada diferença pela causa e diz onde corrigir. Inclui a rodada de chamadas ao mesmo tempo, a comparação das chamadas feitas a outros sistemas e a lista do que mudou no código além da tecnologia (Mudancas.java). Use sempre que Contrato.java comparar der DIFERENTE, antes de marcar uma tarefa de rota como pronta, na conferência final, na auditoria da migração ou quando a mesma diferença volta depois de uma correção.
---

# Comparação: o serviço novo responde igual?

A gravação do serviço antigo está certa por definição. Se a comparação reprova, quem muda é o serviço novo. Nunca edite `contrato/`, nunca regrave contra o serviço novo e nunca crie regra de ruído para uma diferença sumir.

## Passos

1. **Suba o serviço novo e compare, em um comando só.** O `Servico.java` monta o JAR, sobe, espera a porta responder, roda o que vem depois do `--`, para o serviço e devolve o código do comando:

   ```
   java "PASTA_DA_SKILL/scripts/Servico.java" rodar --montar --porta 8080 -- java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080 --caso "ROTA-003-*"
   ```

   Se o serviço não sobe, ele mostra a causa. Se a comparação reprova, ele mostra as exceções do log, que fica em `target/servico-8080.log`. Se a porta já tem dono, ele não sobe nada: comparar com um serviço esquecido no ar engana. Para vários comandos seguidos, use `subir` no lugar de `rodar` e, no fim, `parar --porta 8080`.

2. **Compare só o que a tarefa mexeu**, com `--caso`, e no ambiente da gravação. O serviço recebe as variáveis do seu terminal. O que a seção `Ambiente da gravação` do `design.md` pede e o `main` não fixa vai antes do `--`: `--jvm "-Dfile.encoding=ISO-8859-1"` ou `--env TZ=America/Sao_Paulo`.

3. **Leia o relatório** em `relatorios/comparacao.md`, começando pela tabela `Diferenças que reprovam`. Ela junta os casos pela diferença. Comece pela linha com mais casos: uma configuração errada aparece em dezenas deles e se resolve em um lugar só.

4. **Ache a causa** em [references/sintomas.md](references/sintomas.md) antes de mudar código. Ela leva do sintoma para o código da tabela de diferenças e para a skill certa.

5. **Corrija e rode o mesmo comando de novo.** Depois de duas correções sem efeito na mesma diferença, pare de tentar por aproximação. Escreva um teste pequeno que isole o caso e leia a referência do código em `kraken-diferencas`.

6. **Antes de marcar a tarefa**, rode também os casos das rotas já prontas. Uma correção global pode quebrar o que estava certo.

7. **No fim, rode tudo, sem `--caso`.** Só a comparação completa vale como prova. Ela termina com uma rodada de chamadas ao mesmo tempo, que acha dado de uma chamada na resposta de outra. Se o serviço grava dado, volte antes o banco de teste ao estado da gravação: os casos que gravam rodam de novo, na mesma ordem.

8. **Feche com o `Espec.java fim`.** Além da gravação, ele chama o serviço antigo ao vivo, no endereço que está em `aprovacao.md`, e compara os dois na hora. Deixe o antigo no ar. A consulta que muda com o que o novo grava é comparada com a gravação, então cada serviço pode ter o próprio banco de teste. Use `--so-gravacao` só se o antigo não sobe mais, ou se a ferramenta disser que ele está com outro dado e não dá para reiniciar. Conte isso à pessoa.

## Como ler o veredito

| Veredito | O que quer dizer |
|---|---|
| `IGUAL NA PARTE COMPARADA` | A tarefa pode ser marcada. Não prova o serviço inteiro |
| `IGUAL` | Todos os casos rodaram e nada reprovou |
| `DIFERENTE` | Há diferença para quem chama. Corrija |
| `INCOMPLETO` | Nenhum caso pôde ser comparado. Não serve para marcar a tarefa |

Com `--caso`, os casos de outras rotas que gravam e vêm antes também rodam, para o dado chegar como na gravação. Eles não entram no veredito. Quando uma dessas rotas ainda não está pronta, o caso que depende dela sai na linha `NÃO COMPARADO`. Não é erro desta rota: marque a tarefa com os outros casos dela, e a comparação completa prova o que faltou.

A seção `Pontos de atenção` não reprova. Leia uma vez cada linha. Ordem dos campos e `Content-Length` trocado por `chunked` raramente afetam alguém, mas afetam quem compara texto, assina o corpo ou lê com posição fixa.

Reprovou só caso que grava ou apaga dado? Antes de mexer no código, confira se a massa de teste está como estava na gravação.

O relatório também diz o que mudou no serviço **antigo** desde a gravação. Data do dia e dado do ambiente de teste são esperados. Qualquer outra mudança vai para a pessoa, porque a gravação pode ter ficado velha.

## Chamadas a outros sistemas

Se existe `contrato/saidas-*.json`, a resposta igual não basta. Suba o espião com `--repetir`, compare com `--espiao` e rode `comparar-saidas`. O passo a passo está em `espiao.md`, nas referências da skill `kraken-linha-de-base`.

## Chamada avulsa nos dois serviços

Para um caminho que não tem caso, faça a mesma chamada no antigo e no novo, com `curl -s -i`, e compare status, cabeçalhos e corpo. O `curl` muda o pedido sem avisar:

| Para mandar | Escreva |
|---|---|
| Cabeçalho vazio | `-H 'Accept;'`, com ponto e vírgula. `-H 'Accept: '` tira o cabeçalho, e aí o teste é outro |
| Nenhum `Accept` | `-H 'Accept:'`. Sem isso vai `Accept: */*` |
| JSON no corpo | `-H 'Content-Type: application/json'`. Com `-d` sozinho vai como formulário |
| `..` ou `[ ] { }` no endereço | `--path-as-is` e `-g` |

Na dúvida, `-v` mostra o que saiu. Se o caminho muda a resposta, ele merecia um caso: diga isso à pessoa.

## O que mudou no código e nenhum caso mostra

A comparação só enxerga os casos gravados. Um limite trocado em um caminho sem caso passa por ela. Rode, na raiz do repositório e com a pasta desta skill:

```
java PASTA_DA_SKILL/scripts/Mudancas.java --relatorio openspec/changes/migrar-java25/relatorios/mudancas.md
```

Ele compara o código da tag `antes-do-java25` com o da pasta, sem subir nada, e numera os pontos. Ignora o que é só tecnologia: pacote, anotação de rota, nome de variável, lugar da constante.

1. Trate os pontos pela tabela abaixo. O que não devia ter mudado se corrige no código, e o ponto sai da lista na rodada seguinte.
2. Nos que ficam, escreva a linha `Explicação M07:` no arquivo, que traz o número do ponto: por que quem chama não percebe, e de onde isso vem. Vale citar a decisão do `design.md` (D05), o código da tabela (F4), o arquivo e a linha (`Estoque.java:59`), um caso gravado ou outro ponto com a mesma razão (M03). "É só tecnologia" não serve: a frase vale para qualquer erro.
3. Rode de novo. As explicações ficam enquanto o ponto disser a mesma coisa. Código 0: todas aceitas. Código 1: falta explicação. O `Espec.java fim` só passa com a lista completa e feita com o código de agora.

| O ponto diz | O que fazer |
|---|---|
| `CAMADA ... ALTERADA`, `PEÇA DA SKILL ALTERADA` ou `falta` | Copie de novo com o `Camada.java`. Ajuste próprio fica fora dessas classes. Uma chamada igual não explica este ponto |
| `OBJETO QUE NÃO SE DIVIDE`, `CAMPO DIVIDIDO`, `COLEÇÃO DIVIDIDA` | Leve o valor para dentro do método. Prove com chamadas ao mesmo tempo |
| `CONDIÇÃO`, `CONTA`, `NÚMERO`, `TEXTO` ou `ERRO QUE SUMIU` | Compare com a linha parecida. Igual por dentro? Explique. Diferente? Volte ao texto antigo |
| `MÉTODO MUDOU` | Leia as linhas. Classe de regra devia ter ficado igual nesta etapa |
| `CONDIÇÕES ESCRITAS AO CONTRÁRIO` | O `if` e o `else` trocaram de lugar juntos? |
| `VALIDAÇÃO NOVA`, `CONDIÇÃO NOVA`, `ERRO NOVO` | Quem mandava aquele pedido passa a ser recusado? |
| `TEMPO LIMITE DIFERENTE`, `TRAVA QUE SUMIU`, `TRANSAÇÃO QUE SUMIU`, ou anotação de transação que sumiu | Só aparecem com lentidão, carga ou erro no meio. Volte ao valor antigo, mesmo sem uma chamada que mostre a diferença |
| `TESTE ENFRAQUECIDO`, `SUMIU`, `DESLIGADO` ou `NÃO RODA` | Devolva a verificação que ele fazia. Teste do JUnit 4 compila e não roda: leve para o JUnit 6 |
| Classe inteira, filtro ou mensagem que sumiu | Procure quem depende dela: CORS para a página de outro endereço, mensagem em outro idioma, cabeçalho que alguém lê. Se nenhum caso gravado passa por ali, a especificação está incompleta: escreva em `duvidas.md` |

Ponto não é erro. É uma pergunta: por que quem chama não percebe? Quem não sabe responder corrige. No pull request 2, use `--antes COMMIT`, com o último commit do pull request 1, e outro arquivo: `--relatorio openspec/changes/migrar-java25/relatorios/mudancas-estrutura.md`.

## Quando preservar custa caro demais

Isso é decisão de uma pessoa, e não sua. Registre em `duvidas.md` com quatro dados e pare a tarefa:

1. o que muda, com o antes e o depois copiados do relatório;
2. quem pode perceber;
3. quanto custa preservar;
4. o que você recomenda.

A pessoa responde e, se aceitar, preenche a linha em `desvios.md`. Página de erro que mostrava a pilha do servidor antigo é o caso mais comum: a recomendação é não recriar.

## Pronto quando

- Na tarefa: `IGUAL NA PARTE COMPARADA` nos casos dela e nas rotas já prontas.
- No fim: `java openspec/changes/migrar-java25/ferramentas/Espec.java fim --base http://localhost:8080` termina com código 0, e todo ponto do `Mudancas.java` está corrigido ou explicado.
