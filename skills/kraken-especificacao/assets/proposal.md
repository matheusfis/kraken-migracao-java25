# Proposal

## Why

PREENCHER: por que este serviço vai mudar de stack agora, em até três frases.

## What Changes

- O serviço sai de Java 8, JAX-RS e WebSphere Liberty e passa para Java 25 e Spring Boot 4, na mesma infraestrutura.
- Para quem chama, nada muda: mesmas rotas, mesmos status, mesmos cabeçalhos e mesmo corpo.
- Fora do escopo: regra de negócio nova, correção de defeito antigo e troca de banco, de fila ou de ambiente.

## Capabilities

### New Capabilities

- `PREENCHER`: PREENCHER, uma linha para cada pasta de specs/

## Impact

PREENCHER: o que muda para quem opera o serviço (imagem, porta, variáveis, memória, log) e quem precisa saber.

## Dúvidas

Cada dúvida é uma linha com `- [ ]`. Quem responde troca por `- [x]` e escreve no fim da mesma linha: `Resposta: texto (Nome Sobrenome, dd/mm/aaaa)`. As cinco primeiras valem para todo serviço, porque o código não responde. Não apague nenhuma delas.

- [ ] DUVIDA-01: Algum consumidor chama o serviço por um nome de servidor com sublinhado, como `srv_pedidos`? O servidor novo recusa esse nome (E10).
- [ ] DUVIDA-02: Que endereço o balanceador e a monitoração chamam para saber se o serviço está de pé? A página `/` do Liberty e os endereços `/health`, `/metrics` e `/openapi` deixam de existir (E13, E16). As linhas `CWWKT0016I` do `messages.log` de produção listam cada endereço que o servidor publica.
- [ ] DUVIDA-03: Alguém gera cliente pela descrição da API em `?_wadl`? Ela deixa de existir (E14).
- [ ] DUVIDA-04: Quem são os consumidores, e quem responde pelo contrato quando uma diferença precisar de aceite?
- [ ] DUVIDA-05: Algum consumidor lê o texto das páginas que o próprio servidor responde, como a de endereço fora do serviço e a de erro que ninguém tratou? O status continua o mesmo e o texto muda, porque o serviço novo não copia as páginas do Liberty, que mostram detalhes do servidor (F7). Se ninguém lê, as linhas dessas páginas em `desvios.md` citam esta resposta.
- [ ] DUVIDA-06: PREENCHER, ou apague a linha se não houver outra dúvida
