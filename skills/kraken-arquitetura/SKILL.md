---
name: kraken-arquitetura
description: Reorganiza por dentro um serviço que já foi migrado para Spring Boot e já responde igual ao antigo, em passos pequenos e sem mudar o que quem chama recebe. Cobre código limpo, separação em api, aplicacao, dominio e infra, code smells, testes de unidade e a trava com ArchUnit. Use só no pull request 2, depois de Espec.java fim passar, para limpar classe grande, tirar regra de negócio do controller, remover repetição ou decidir se uma limpeza é segura.
---

# Código limpo, com o contrato travado

A limpeza vem depois da paridade, em outro pull request. Misturar as duas esconde a causa quando uma resposta muda: ninguém sabe se foi o framework ou a refatoração.

As gravações do serviço antigo são a rede de proteção. Elas continuam valendo aqui, sem nenhuma alteração.

## Antes de começar

- `Espec.java fim` passou e o pull request 1 está na branch principal.
- A decisão D12 do `design.md` lista o que será reorganizado e em que ordem. Se ela diz `Não se aplica`, pare: não há trabalho para esta skill.

## Passos

1. **Escolha uma mudança só**, na ordem da D12. Boa ordem quando ela não diz: controller fino, regra de negócio no domínio, acesso externo atrás de uma interface, repetição, nomes.
2. **Antes de mexer, escreva o teste de unidade** do pedaço que vai mudar, com os números das gravações. Ele roda em segundos, e a comparação completa leva minutos.
3. **Mude um passo por vez**, com o código compilando no fim de cada um.
4. **Compare tudo, sem filtro**, a cada passo:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080
   ```

   Se a mudança já foi para o arquivo, a ferramenta acha as gravações sozinha em `openspec/changes/archive/`.
5. **Faça commit** só com 0 diferentes. Se deu diferente, desfaça o passo e entenda antes de tentar outro caminho. No fim, rode o `Mudancas.java --antes COMMIT --relatorio openspec/changes/migrar-java25/relatorios/mudancas-estrutura.md` da skill `kraken-comparacao`, com o último commit do pull request 1, e explique cada ponto: condição, conta ou texto que sumiu em uma reorganização é erro até prova em contrário.
6. **Trave a organização** com [assets/ArquiteturaTest.java](assets/ArquiteturaTest.java) e a dependência de teste `com.tngtech.archunit:archunit-junit6:1.5.1`.

## Onde cada coisa mora

| Pacote | O que fica | O que não entra |
|---|---|---|
| `api` | Controllers, classes de entrada e saída do JSON, tratadores de erro, filtros, camada de compatibilidade | Conta, regra e SQL |
| `aplicacao` | Um método por caso de uso: chama as regras, abre a transação, fala com as interfaces | HTTP e JSON |
| `dominio` | Regras, contas e tipos do negócio, em Java puro. As interfaces que a infra implementa | Spring, Jackson, `jakarta` |
| `infra` | Banco, filas, clientes HTTP e SOAP, leitura de configuração | Regra de negócio |

Serviço pequeno não precisa das quatro. Três classes com nomes claros são melhores do que dez interfaces com uma implementação cada.

## O que parece limpeza e muda o contrato

Leia antes de cada passo. Todas estas passam na compilação e nos testes de unidade.

| Parece limpeza | O que muda para quem chama |
|---|---|
| Renomear ou reordenar campo de uma classe do JSON | O nome ou a ordem dos campos |
| Juntar duas classes de resposta parecidas | Campos nulos que não existiam |
| Trocar classe do JSON por `record` | Nomes com `is` e `get`, campos calculados e a leitura de corpo incompleto. Compare |
| Trocar `Date` por `LocalDate`, ou `double` por `BigDecimal` | O texto da data ou do número |
| Acrescentar `toString` a um enum, ou renomear a constante | O valor que sai ou entra |
| Trocar `HashMap` por `Map.of`, ou `List` por `Set` | A ordem |
| Trocar a classe ou a mensagem de uma exceção | O corpo do erro |
| Acrescentar validação, valor padrão ou `trim` | Pedidos que eram aceitos |
| Corrigir um defeito achado no caminho | A resposta. Registre em `duvidas.md` e siga com o defeito |
| Apagar código que parece morto | Rota ou caso raro. Só apague com prova: nenhuma chamada no código, nenhum nome em configuração, nenhum uso por reflexão |
| Tirar uma peça da camada de compatibilidade | O comportamento que ela segura. É mudança de contrato, e precisa de uma proposta própria |

O guia de code smells, com o passo certo para cada um, está em [references/smells.md](references/smells.md).

## Pronto quando

- `comparar` sem filtro dá 0 diferentes, inclusive com chamadas ao mesmo tempo.
- `ArquiteturaTest` passa.
- As regras de negócio têm teste de unidade que roda sem subir o Spring.
- Nenhum arquivo de `contrato/` e de `specs/` mudou neste pull request.
