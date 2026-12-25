# Subir o serviço antigo

Guarde o código antigo em uma pasta própria, para ele continuar disponível durante a migração:

```
git tag antes-do-java25
git worktree add ../servico-antigo antes-do-java25
```

## Opções, da melhor para a pior

1. **O contêiner do próprio serviço.** Na pasta antiga, gere o WAR e a imagem com o `Dockerfile` que já existe, e suba na porta 9080. É o que mais se parece com produção.
2. **Ambiente de teste já no ar**, com a mesma versão que está em produção e massa fixa. A pessoa informa o endereço e confirma que pode ser chamado. Pergunte antes: algumas rotas gravam dado.
3. **Liberty instalado na máquina**, na mesma versão e com o mesmo `server.xml`. Copie o WAR para `usr/servers/NOME/apps` e rode `bin/server run NOME`.

Não use uma versão mais nova do Liberty. O motor de JAX-RS mudou entre versões, e a gravação sairia diferente do que os consumidores recebem hoje.

Confira a versão pelo log de subida (`messages.log` ou a saída do contêiner): a primeira linha traz a versão do servidor e a do Java. Anote no `design.md`, em `## Ambiente da gravação`.

## Endereços que o servidor publica sozinho

```
grep CWWKT0016I messages.log
```

Cada linha é um endereço publicado, da aplicação ou do servidor (`/health`, `/metrics`, `/openapi`). O que não estiver no inventário e alguém usa entra em `rotas-extra.json`.

## O que ele precisa em volta

| Dependência | Como resolver para a gravação |
|---|---|
| Banco | Um banco de teste com massa fixa. A mesma massa serve ao serviço novo |
| Outro serviço HTTP | O espião, que grava as respostas verdadeiras de um ambiente de teste e depois as repete |
| Fila | Um servidor de fila local, ou desligar o consumo se nenhuma rota depende dele |
| Segredo ou certificado | Variável de ambiente ou arquivo fora do repositório. Nunca em commit |
| Valor em JNDI | O mesmo `server.xml`, com valores de teste |

Se for preciso mudar o código antigo para ele subir na máquina, pare. O que seria gravado já não é o serviço de produção. Registre a dúvida e peça um ambiente.

## Problemas comuns

- **404 em tudo:** o endereço base está errado. Procure `CWWKT0016I` no log.
- **500 logo na primeira chamada:** falta um recurso do `server.xml`. O motivo está no `messages.log`.
- **O Liberty velho não sobe em imagem ARM (Mac com chip da Apple):** rode a imagem com `--platform linux/amd64`.
- **A resposta muda a cada chamada sem motivo:** a massa está sendo alterada por outra pessoa ou por outro caso. Isole a massa antes de gravar.
