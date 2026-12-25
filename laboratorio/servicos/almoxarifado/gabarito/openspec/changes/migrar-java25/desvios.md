# Desvios

Diferenças que uma pessoa responsável pelo contrato aceitou. O que não está aqui reprova na comparação.

O relatório da comparação escreve as linhas prontas. A pessoa copia a linha, dá um código e preenche o motivo, o nome e a data. Em Antes e Depois valem o valor exato, `(vazio)`, `(ausente)` ou `(qualquer)`. Em Antes vale também `(página do servidor)`, que só pega o caso em que o serviço antigo respondia com uma página do próprio Liberty.

<!-- As três linhas DESVIO-PAGINA valem para todo serviço. Elas aceitam só a página do próprio servidor antigo: a de
endereço fora do serviço e a de erro que ninguém tratou (F7). O serviço novo responde o mesmo status e não copia a página,
que mostra detalhes do servidor. Se o status muda, a comparação reprova do mesmo jeito. Quem respondeu a DUVIDA-05 do
proposal.md escreve o nome e a data nas três. Se alguém lê o texto dessas páginas, apague as três linhas: aí o serviço
novo precisa responder o mesmo texto. -->

| Código | Casos | Onde | Antes | Depois | Motivo | Aceito por | Data |
|---|---|---|---|---|---|---|---|
| DESVIO-PAGINA-CORPO | `*` | `corpo` | (página do servidor) | (qualquer) | Página do próprio servidor antigo, e não do serviço, com o mesmo status. O serviço novo não copia a página, que mostra detalhes do servidor. Ninguém lê esse texto (DUVIDA-05) | Responsável do laboratório | 25/12/2026 |
| DESVIO-PAGINA-TIPO | `*` | `cabecalho:content-type` | (página do servidor) | (qualquer) | Muda junto com a página do servidor, e some quando o novo responde sem corpo (DUVIDA-05) | Responsável do laboratório | 25/12/2026 |
| DESVIO-PAGINA-IDIOMA | `*` | `cabecalho:content-language` | (página do servidor) | (qualquer) | Muda junto com a página do servidor, e some quando o novo responde sem corpo (DUVIDA-05) | Responsável do laboratório | 25/12/2026 |
| DESVIO-BOAS-VINDAS | `GERAL-v-raiz-do-servidor` | `status` | 200 | 404 | A página de boas-vindas do servidor não faz parte do serviço, e ninguém a chama (DUVIDA-02) | Responsável do laboratório | 25/12/2026 |
| DESVIO-WADL-CORPO | `GERAL-v-wadl` | `corpo` | (qualquer) | (qualquer) | Ninguém usa o ?_wadl (DUVIDA-03) | Responsável do laboratório | 25/12/2026 |
| DESVIO-WADL-TIPO | `GERAL-v-wadl` | `cabecalho:content-type` | application/xml | (qualquer) | Ninguém usa o ?_wadl (DUVIDA-03) | Responsável do laboratório | 25/12/2026 |
| DESVIO-LTPA | `*` | `cabecalho:set-cookie` | LtpaToken2=[VALOR]; Path=/; HttpOnly | (ausente) | Ninguém reaproveita o cookie que o servidor antigo dava a quem mandava a senha | Responsável do laboratório | 25/12/2026 |
| DESVIO-LTPA-CACHE | `*` | `cabecalho:cache-control` | no-cache="set-cookie, set-cookie2" | (ausente) | Só vinha junto com o cookie do servidor | Responsável do laboratório | 25/12/2026 |
| DESVIO-LTPA-VALIDADE | `*` | `cabecalho:expires` | Thu, 01 Dec 1994 16:00:00 GMT | (ausente) | Só vinha junto com o cookie do servidor | Responsável do laboratório | 25/12/2026 |
| DESVIO-RAIZ-DESTINO | `GERAL-v-proxy` | `cabecalho:location` | (qualquer) | /almoxarifado/ | Desvio de quem chama a raiz do contexto sem a barra. Não há página ali, e ninguém chama | Responsável do laboratório | 25/12/2026 |
| DESVIO-RAIZ-IDIOMA | `GERAL-v-proxy` | `cabecalho:content-language` | pt-BR | (ausente) | Vem da mesma resposta do servidor | Responsável do laboratório | 25/12/2026 |
| DESVIO-PORCENTO-CORPO | `GERAL-v-porcento-solto` | `corpo` | (qualquer) | (qualquer) | Endereço malformado, que falha nos dois. Ninguém lê a página de erro (DUVIDA-05) | Responsável do laboratório | 25/12/2026 |
| DESVIO-PORCENTO-TIPO | `GERAL-v-porcento-solto` | `cabecalho:content-type` | text/html;charset=ISO-8859-1 | (qualquer) | Vem da mesma página de erro (DUVIDA-05) | Responsável do laboratório | 25/12/2026 |
| DESVIO-SEM-LIMITE-STATUS | `ROTA-003-sem-limite` | `status` | 200 | 500 | Upload malformado, sem o boundary no cabeçalho. Nenhum consumidor manda assim | Responsável do laboratório | 25/12/2026 |
| DESVIO-SEM-LIMITE-TIPO | `ROTA-003-sem-limite` | `cabecalho:content-type` | application/json | (qualquer) | Vem do mesmo erro | Responsável do laboratório | 25/12/2026 |
| DESVIO-SEM-LIMITE-CORPO | `ROTA-003-sem-limite` | `corpo` | (qualquer) | (qualquer) | Vem do mesmo erro | Responsável do laboratório | 25/12/2026 |
