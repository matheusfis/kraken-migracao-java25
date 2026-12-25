# Desvios

Diferenças que uma pessoa responsável pelo contrato aceitou. O que não está aqui reprova na comparação.

O relatório da comparação escreve as linhas prontas. A pessoa copia a linha, dá um código e preenche o motivo, o nome e a data. Em Antes e Depois valem o valor exato, `(vazio)`, `(ausente)` ou `(qualquer)`.

| Código | Casos | Onde | Antes | Depois | Motivo | Aceito por | Data |
|---|---|---|---|---|---|---|---|
| DESVIO-01 | GERAL-v-raiz-do-contexto, GERAL-v-fora-do-contexto, GERAL-v-raiz-do-servidor, GERAL-v-error, GERAL-v-services, GERAL-v-actuator, GERAL-v-health, GERAL-v-health-live, GERAL-v-health-ready, GERAL-v-metrics, GERAL-v-openapi, GERAL-v-ibm-api | `corpo` | `(qualquer)` | `(qualquer)` | Fora da aplicação JAX-RS, quem respondia era o servidor, com uma página HTML própria. O status continua 404 | Responsável do laboratório | 25/12/2026 |
| DESVIO-02 | GERAL-v-raiz-do-contexto, GERAL-v-fora-do-contexto, GERAL-v-raiz-do-servidor, GERAL-v-error, GERAL-v-services, GERAL-v-actuator, GERAL-v-health, GERAL-v-health-live, GERAL-v-health-ready, GERAL-v-metrics, GERAL-v-openapi, GERAL-v-ibm-api | `cabecalho:content-type` | `(qualquer)` | `(qualquer)` | Tipo da página HTML do servidor antigo | Responsável do laboratório | 25/12/2026 |
| DESVIO-03 | GERAL-v-raiz-do-contexto, GERAL-v-fora-do-contexto, GERAL-v-raiz-do-servidor, GERAL-v-error, GERAL-v-services, GERAL-v-actuator, GERAL-v-health, GERAL-v-health-live, GERAL-v-health-ready, GERAL-v-metrics, GERAL-v-openapi, GERAL-v-ibm-api | `cabecalho:content-language` | `(qualquer)` | `(qualquer)` | Idioma da página HTML do servidor antigo | Responsável do laboratório | 25/12/2026 |
| DESVIO-04 | GERAL-v-raiz-do-servidor | `status` | `200` | `404` | A página de boas-vindas do servidor antigo não faz parte do serviço | Responsável do laboratório | 25/12/2026 |
| DESVIO-05 | GERAL-v-wadl | `corpo` | `(qualquer)` | `(qualquer)` | Ninguém gera cliente pelo ?_wadl; o endereço passa a responder a reserva | Responsável do laboratório | 25/12/2026 |
| DESVIO-06 | GERAL-v-wadl | `cabecalho:content-type` | `application/xml` | `(qualquer)` | Ninguém gera cliente pelo ?_wadl | Responsável do laboratório | 25/12/2026 |
| DESVIO-07 | GERAL-v-wadl | `cabecalho:x-rastreio` | `(ausente)` | `(qualquer)` | Ninguém gera cliente pelo ?_wadl | Responsável do laboratório | 25/12/2026 |
| DESVIO-08 | GERAL-v-proxy | `cabecalho:location` | `(qualquer)` | `/agenda/` | Desvio de quem chama a raiz do contexto sem a barra. Não há página ali, e ninguém chama | Responsável do laboratório | 25/12/2026 |
| DESVIO-09 | GERAL-v-proxy | `cabecalho:content-language` | `pt-BR` | `(ausente)` | Vem da mesma resposta do servidor | Responsável do laboratório | 25/12/2026 |
