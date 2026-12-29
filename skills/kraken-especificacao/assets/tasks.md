# Tasks

**Quem implementa é o agente `kraken-implementador`, em outro chat.** Se você não é ele, pare e peça à pessoa para abrir o chat com ele: as regras e a trava desta migração vêm com o agente.

Uma tarefa por vez, na ordem, com um commit pequeno em cada uma. Só marque `[x]` depois de rodar o comando de Confere e ele passar. A porta 8080 é um exemplo: se a pessoa deu outra, troque nos comandos. Suba o serviço novo com o fuso, o idioma e a codificação da seção Ambiente da gravação, no design.md. O `Servico.java` da skill `kraken-comparacao` compila, sobe, roda o comando de Confere e para o serviço. Depois da última tarefa da paridade, rode `java openspec/changes/migrar-java25/ferramentas/Espec.java fim --base http://localhost:8080`. A pasta `relatorios/` vai no commit, com o resto da mudança: quem revisa o pull request lê ali a comparação, a reprise e a prova da linha de base.

## 1. Base

- [ ] 1.1 PREENCHER
  - Skill: kraken-base-spring
  - Confere: `PREENCHER`

## 2. Rotas

- [ ] 2.1 PREENCHER (ROTA-001)
  - Skill: kraken-rotas-mvc
  - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080 --caso "ROTA-001-*"`

## 3. Bordas

- [ ] 3.1 PREENCHER
  - Skill: kraken-diferencas
  - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080 --caso "GERAL-*"`

## 4. Operação

- [ ] 4.1 PREENCHER
  - Skill: kraken-operacao
  - Confere: `PREENCHER`

## 5. Conferência

- [ ] 5.1 Comparar todos os casos, sem filtro, com a rodada de chamadas ao mesmo tempo
  - Skill: kraken-comparacao
  - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080`

## 6. Estrutura (pull request 2)

- [ ] 6.1 PREENCHER
  - Skill: kraken-arquitetura
  - Confere: `java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base http://localhost:8080`
