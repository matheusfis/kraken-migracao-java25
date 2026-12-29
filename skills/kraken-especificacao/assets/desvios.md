# Desvios

Diferenças que uma pessoa responsável pelo contrato aceitou. O que não está aqui reprova na comparação.

O relatório da comparação escreve as linhas prontas. A pessoa copia a linha, dá um código e preenche o motivo, o nome e a data. Em Antes e Depois valem o valor exato, `(vazio)`, `(ausente)` ou `(qualquer)`. Em Antes vale também `(página do servidor)`, que só pega o caso em que o serviço antigo respondia com uma página do próprio Liberty.

Em Onde vai o lugar exato que o relatório mostra, como `$.campo`, `$` (a raiz do JSON), `cabecalho:nome` ou `corpo`. A linha com Onde `corpo`, de `(qualquer)` para `(qualquer)`, aceita o corpo inteiro, JSON ou não, e só vale com os casos escritos pelo nome, sem `*`. O status e os cabeçalhos continuam valendo.

<!-- As três linhas DESVIO-PAGINA valem para todo serviço. Elas aceitam só a página do próprio servidor antigo: a de
endereço fora do serviço e a de erro que ninguém tratou (F7). O serviço novo responde o mesmo status e não copia a página,
que mostra detalhes do servidor. Se o status muda, a comparação reprova do mesmo jeito. Quem respondeu a DUVIDA-05 do
proposal.md escreve o nome e a data nas três. Se alguém lê o texto dessas páginas, apague as três linhas: aí o serviço
novo precisa responder o mesmo texto. -->

| Código | Casos | Onde | Antes | Depois | Motivo | Aceito por | Data |
|---|---|---|---|---|---|---|---|
| DESVIO-PAGINA-CORPO | `*` | `corpo` | (página do servidor) | (qualquer) | Página do próprio servidor antigo, e não do serviço, com o mesmo status. O serviço novo não copia a página, que mostra detalhes do servidor. Ninguém lê esse texto (DUVIDA-05) | PREENCHER-NOME | PREENCHER-DATA |
| DESVIO-PAGINA-TIPO | `*` | `cabecalho:content-type` | (página do servidor) | (qualquer) | Muda junto com a página do servidor, e some quando o novo responde sem corpo (DUVIDA-05) | PREENCHER-NOME | PREENCHER-DATA |
| DESVIO-PAGINA-IDIOMA | `*` | `cabecalho:content-language` | (página do servidor) | (qualquer) | Muda junto com a página do servidor, e some quando o novo responde sem corpo (DUVIDA-05) | PREENCHER-NOME | PREENCHER-DATA |
