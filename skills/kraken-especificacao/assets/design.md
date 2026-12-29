# Design

## Context

PREENCHER: o serviço em um parágrafo. O que ele faz, quem chama, do que ele depende e onde roda hoje.

## Goals / Non-Goals

- Objetivo: responder igual ao serviço antigo, com código limpo por dentro.
- Fora do objetivo: melhorar o contrato, corrigir defeito antigo e trocar de infraestrutura.

## Decisions

<!-- Em cada decisão, três linhas. Hoje: o que o código antigo faz, citando arquivo e linha a partir da pasta que tem o openspec/, como src/main/java/x/Classe.java:42. Novo: o que será feito. Por quê: o motivo, em uma frase. Se a decisão não se aplica a este serviço, mantenha o título e troque as três linhas por uma só: Não se aplica: motivo, em pelo menos três palavras. O conferir abre cada arquivo e linha citados. -->

### D01 Caminho das rotas e empacotamento

Caminho: MVC

<!-- Spring MVC é o padrão. CXF é a alternativa, para quando a comparação não fechar no MVC: aí escreva o motivo no Por quê.
Uma das duas, sem mais nada na linha:
Caminho: MVC   as rotas são reescritas em @RestController, no Spring MVC, com a camada de compatibilidade que
               mantém as respostas antigas (skill kraken-rotas-mvc).
Caminho: CXF   as classes JAX-RS continuam, com jakarta no lugar de javax, no Apache CXF dentro do Spring Boot.
               É o mesmo motor do Liberty e muda menos para quem chama (skill kraken-rotas-cxf).
-->

**Hoje:** PREENCHER-D01-HOJE
**Novo:** PREENCHER-D01-NOVO
**Por quê:** PREENCHER-D01-PORQUE

### D02 Rotas, parâmetros e respostas

**Hoje:** PREENCHER-D02-HOJE
**Novo:** PREENCHER-D02-NOVO
**Por quê:** PREENCHER-D02-PORQUE

### D03 JSON e XML

**Hoje:** PREENCHER-D03-HOJE
**Novo:** PREENCHER-D03-NOVO
**Por quê:** PREENCHER-D03-PORQUE

### D04 Erros e validação

**Hoje:** PREENCHER-D04-HOJE
**Novo:** PREENCHER-D04-NOVO
**Por quê:** PREENCHER-D04-PORQUE

### D05 Injeção, transação e ciclo de vida

**Hoje:** PREENCHER-D05-HOJE
**Novo:** PREENCHER-D05-NOVO
**Por quê:** PREENCHER-D05-PORQUE

### D06 Bibliotecas

<!-- Além das três linhas, a linha Libs da empresa: as bibliotecas internas da empresa que o serviço usa, cada uma com o que
acontece com ela, e quem respondeu. Quem decide se a lib fica, numa versão para Java 25 e Spring Boot 4, se troca por outra
ou se sai é a pessoa, antes de procurar versão nova (skill kraken-libs). Sem lib da empresa, escreva nenhuma.
Exemplos, com nomes inventados:
Libs da empresa: lib-log-interna fica, na versão para Java 25; lib-fila-interna troca por spring-kafka. Confirmado por: Nome Sobrenome
Libs da empresa: nenhuma. Confirmado por: Nome Sobrenome
-->

Libs da empresa: PREENCHER

**Hoje:** PREENCHER-D06-HOJE
**Novo:** PREENCHER-D06-NOVO
**Por quê:** PREENCHER-D06-PORQUE

### D07 Banco, filas e chamadas a outros sistemas

<!-- Além das três linhas, uma linha por sistema chamado:
Saída: nome                    gravada com o espião em contrato/saidas-nome.json
Dispensa: SAIDA-nome: motivo   quando não dá para gravar as chamadas a esse sistema
-->

**Hoje:** PREENCHER-D07-HOJE
**Novo:** PREENCHER-D07-NOVO
**Por quê:** PREENCHER-D07-PORQUE

### D08 Segurança e filtros

**Hoje:** PREENCHER-D08-HOJE
**Novo:** PREENCHER-D08-NOVO
**Por quê:** PREENCHER-D08-PORQUE

### D09 Configuração, segredos, log e saúde

**Hoje:** PREENCHER-D09-HOJE
**Novo:** PREENCHER-D09-NOVO
**Por quê:** PREENCHER-D09-PORQUE

### D10 Java 25

**Hoje:** PREENCHER-D10-HOJE
**Novo:** PREENCHER-D10-NOVO
**Por quê:** PREENCHER-D10-PORQUE

### D11 Implantação e volta

**Hoje:** PREENCHER-D11-HOJE
**Novo:** PREENCHER-D11-NOVO
**Por quê:** PREENCHER-D11-PORQUE

### D12 Estrutura do código, depois da paridade

**Hoje:** PREENCHER-D12-HOJE
**Novo:** PREENCHER-D12-NOVO
**Por quê:** PREENCHER-D12-PORQUE

## Sinais do inventário

O que o inventário achou neste serviço e que costuma mudar para quem chama. O detalhe de cada código está na skill `kraken-diferencas`.

## Ambiente da gravação

Valores de produção, tirados do `server.env`, do `jvm.options` e do pipeline. O serviço novo sobe com o mesmo fuso, idioma e codificação nos comandos de Confere, porque datas e números mudam com eles.

<!-- Exemplo: Java: 1.8.0_351, IBM J9. TZ: America/Sao_Paulo. Idioma: pt_BR. Codificação: ISO-8859-1.
A Versão gravada é a mesma do gravar --versao, que fica em contrato/origem.json.
O gerar acrescenta uma linha "- Variável NOME (N casos):" para cada variável de ambiente que os casos usam, como a senha de ${basico:USUARIO:NOME}.
Nela, diga de onde a pessoa que grava tira o valor, como o cofre de senhas do time ou quem fornece o usuário de teste. Nunca escreva o valor. -->

- Java: PREENCHER
- Liberty: PREENCHER
- TZ: PREENCHER
- Idioma: PREENCHER
- Codificação: PREENCHER
- Versão gravada: PREENCHER

## Risks / Trade-offs

PREENCHER: o que a comparação não consegue provar neste serviço e como será conferido.
