# Espião: as chamadas que o serviço faz a outros sistemas

Comparar a resposta não mostra se o serviço novo passou a chamar o vizinho de outro jeito: outro cabeçalho, outro formato de data, uma chamada a mais. O espião fica no meio e grava.

```
serviço  ->  espião (localhost:9101)  ->  outro sistema
```

Use um espião por sistema, cada um em uma porta e com um nome.

## Com o serviço antigo

1. Em um terminal, deixe rodando:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java espiao --nome cadastro --porta 9101 --destino http://endereco-de-teste-do-cadastro
   ```

2. Aponte o serviço antigo para `http://localhost:9101` pela configuração dele. Não mude o código.
3. Grave a linha de base avisando o espião:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java gravar --base URL --versao VERSAO --espiao http://localhost:9101
   ```

Grave todos os casos com o espião no ar, e não só um ou dois. Na conferência final, a chamada que não foi gravada aparece como `chamada a mais` e reprova. Regravou uma resposta depois? Regrave com o espião também.

Na reprise, o antigo continua apontado para o espião, mas ele sobe com `--repetir`, como na seção abaixo. Com `--destino`, a comparação para com erro, porque trocaria as chamadas gravadas.

As chamadas e as respostas do outro sistema ficam em `contrato/saidas-cadastro.json`. Por isso o ambiente precisa ser de teste, com dados inventados. Na decisão D07 do `design.md`, cada sistema tem uma linha: `Saída: cadastro`, ou `Dispensa: SAIDA-cadastro: motivo` quando não dá para gravar.

## Com o serviço novo

1. O espião passa a responder com o que foi gravado. O novo recebe as mesmas respostas que o antigo recebeu, sem depender do outro sistema:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java espiao --nome cadastro --porta 9101 --repetir
   ```

2. Rode a comparação com `--espiao http://localhost:9101`.
3. Compare as chamadas:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar-saidas --nome cadastro
   ```

## Valor que o serviço cria a cada chamada

Um número de rastreio enviado ao outro sistema muda em toda chamada e reprovaria sempre. Ele entra no `ruido.json`, com o formato exato, como nas respostas. O lugar começa com `saida:` e leva o método, o caminho e o cabeçalho:

```json
{"caso": "ROTA-001-*", "onde": "saida:GET /feriados/2031-04-21 > cabecalho:X-Rastreio", "formato": "^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$", "motivo": "UUID criado a cada chamada quando o pedido não traz X-Rastreio (RastreioFilter, linha 14)"}
```

Antes de criar a regra, faça duas chamadas iguais no serviço antigo e veja que o valor mudou. Se o cabeçalho repete o que o consumidor mandou, ele não é ruído.

## O que o espião não vê

- Chamada HTTPS que confere o certificado do destino. Aponte o serviço para HTTP em ambiente de teste, ou registre a dispensa.
- Banco, fila e arquivo. Para eles, confira no código e com teste próprio (`kraken-integracoes`).
- Tempo limite, nova tentativa e tamanho do pool. Copie os valores antigos para a configuração nova e anote na decisão D07.
