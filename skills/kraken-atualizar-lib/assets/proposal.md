# Proposal

## Why

PREENCHER: que serviço ou regra pede a versão nova da lib, em até três frases.

## What Changes

- A lib passa para Java 25 e Spring Boot 4, em uma versão maior nova.
- A linha antiga continua para quem ainda está em Java 8.
- Fora do escopo: função nova e correção de defeito antigo.

## Impact

PREENCHER: quem usa a lib hoje, o que cada um precisa trocar e em que ordem as libs saem.

## Dúvidas

Cada dúvida é uma linha com `- [ ]`. Quem responde troca por `- [x]` e escreve no fim da mesma linha: `Resposta: texto (Nome Sobrenome, dd/mm/aaaa)`.

- [ ] DUVIDA-01: Esta lib ainda é a recomendada, ou a arquitetura já indica outra lib ou outro caminho? Se indica, não há o que atualizar.
- [ ] DUVIDA-02: Que serviços e libs usam esta, e em que versão de Java e de servidor cada um roda?
- [ ] DUVIDA-03: A versão nova pode exigir Java 25? Com 25, serviço em Java 17 ou 21 não consegue usar. Com 17, todos os que têm Spring Boot 4 conseguem.
- [ ] DUVIDA-04: O nome continua o mesmo, com versão maior nova, ou sai com outro artifactId? O mesmo nome é o mais simples, porque um serviço nunca precisa das duas ao mesmo tempo.
- [ ] DUVIDA-05: Quem corrige defeito na linha antiga, e até quando?
- [ ] DUVIDA-06: Quem aprova e publica a versão nova, e em que repositório?
