# Kraken

Três agentes e treze skills para o **GitHub Copilot CLI**. Eles levam um serviço REST de Java 8, JAX-RS e WebSphere Liberty para **Java 25 e Spring Boot 4**, sem mudar nada para quem chama a API.

A ideia é simples: antes de tocar no código, o Kraken grava o que o serviço antigo responde de verdade, inclusive nos erros. O serviço novo só fica pronto quando responde igual a essas gravações.

O serviço continua na infraestrutura de hoje. Nada aqui muda para a nuvem.

## Os três chats

| Chat | Agente | O que faz | O que deixa pronto |
|---|---|---|---|
| 1 | `kraken-especificador` | Lê o código, grava as respostas do serviço antigo e escreve a especificação | A pasta `openspec/changes/migrar-java25/` |
| 2 | `kraken-implementador` | Migra uma tarefa por vez e compara cada uma com as gravações | O serviço novo, respondendo igual |
| 3 | `kraken-auditor` | Tenta provar que algo mudou. Só lê, não edita | Um veredito com os achados |

Cada agente roda em um chat separado, porque um só enxerga os arquivos que o outro deixou. Assim a especificação precisa estar completa, e quem confere não é quem fez.

Entre o chat 1 e o 2, uma **pessoa** responde às dúvidas, aprova e junta o pull request da especificação. Os agentes não aprovam nem publicam.

## O que precisa ter

- GitHub Copilot CLI. Os testes foram na versão 1.0.129.
- JDK 17 ou mais novo no começo do `PATH`, para as ferramentas e para a trava dos agentes. O JDK 25, para o serviço novo.
- JDK 8 e a mesma versão do Liberty que está em produção, ou o endereço de um ambiente de teste com ela.
- Dados de teste. Nunca use produção, nem dado de cliente.
- Git, Maven e as versões novas das bibliotecas no repositório Maven da empresa.

## Instalar

Escolha uma das duas formas.

**Copiando as pastas.** Funciona sem internet:

```
mkdir -p ~/.copilot/agents ~/.copilot/skills
cp agents/*.agent.md ~/.copilot/agents/
cp -r skills/* ~/.copilot/skills/
```

No PowerShell:

```
New-Item -ItemType Directory -Force ~/.copilot/agents, ~/.copilot/skills
Copy-Item agents/*.agent.md ~/.copilot/agents/
Copy-Item -Recurse -Force skills/* ~/.copilot/skills/
```

**Como plugin.** A partir de uma cópia local deste repositório:

```
copilot plugin marketplace add /caminho/para/kraken-migracao-java25
copilot plugin install kraken@kraken
```

> **Não instale em `.github/agents`.** Nos testes, o Copilot CLI não rodou a trava dos agentes que ficam lá, e sem ela nada impede o agente de editar a especificação aprovada.

## Usar

Abra o terminal na raiz do serviço. Se o repositório tem mais de um WAR, abra na pasta do módulo: cada WAR tem a sua especificação.

| | Copiando as pastas | Como plugin |
|---|---|---|
| Chat 1 | `copilot --agent kraken-especificador` | `copilot --agent kraken:kraken-especificador` |
| Chat 2 | `copilot --agent kraken-implementador` | `copilot --agent kraken:kraken-implementador` |
| Chat 3 | `copilot --agent kraken-auditor` | `copilot --agent kraken:kraken-auditor` |

### Chat 1: especificar

Diga onde está o serviço antigo. Quanto mais você contar aqui, menos ele pergunta:

> Comece a migração deste serviço. O antigo está no ar com dados de teste em http://localhost:9080/contexto, na versão 3.4.1, a mesma de produção. Quem chama a API são o portal e o aplicativo. O endereço de saúde que o balanceador usa é /contexto/status.

No fim, ele lista o que você precisa fazer:

1. Responder às dúvidas no `proposal.md`, na própria linha, com nome e data. Se ninguém lê as páginas de erro do servidor antigo, assinar também as três linhas `DESVIO-PAGINA` do `desvios.md`.
2. Rodar no seu terminal o comando `Espec.java aprovar`, que ele escreve por inteiro. O comando confere as gravações contra o serviço antigo.
3. Abrir o pull request da especificação. Outra pessoa revisa e junta na branch principal. É essa revisão que vale como aprovação.

### Chat 2: implementar

> Implemente a migração aprovada.

Ele para e escreve em `duvidas.md` quando a especificação não bate com o código. Responda lá, na própria linha, e peça para continuar.

O serviço antigo precisa estar no ar até o fim, porque a última comparação chama os dois ao mesmo tempo.

### Chat 3: auditar

> Audite a migração. O serviço novo está em http://localhost:8080.

Só depois do veredito abra o pull request do código. A reorganização por dentro, com código limpo e arquitetura limpa, vem em um segundo pull request, com a mesma comparação passando.

## O que protege quem chama

- **Gravação.** Cada rota ganha chamadas boas e dezenas de variações: campo ausente, vazio, repetido, tipo errado, barra no fim, JSON quebrado.
- **Comparação.** Status, cabeçalhos e corpo, campo a campo. Diferença reprova, e só uma pessoa aceita um desvio.
- **Chamadas ao mesmo tempo.** O fim da comparação repete tudo em paralelo, para achar dado de uma pessoa na resposta de outra.
- **Espião.** Grava também o que o serviço manda para outros sistemas.
- **Lista do que mudou no código.** A comparação só enxerga os casos gravados. O `Mudancas.java` compara o código antigo com o novo e numera cada condição, conta, texto, tempo limite, trava, transação e teste que mudou, sem contar o que é só tecnologia. Quem implementa explica cada ponto, e quem audita confere um por um.
- **Camada de compatibilidade.** Classes prontas que fazem o Spring MVC escolher rota, ler parâmetro e responder erro como o motor antigo. O auditor confere se ninguém mexeu nelas.
- **Trava.** Os agentes não conseguem editar a especificação aprovada nem as gravações com as ferramentas de edição do Copilot.
- **Tabela de diferenças.** São 139 pontos em que o Spring Boot 4 responde diferente do Liberty, medidos em laboratório. O inventário aponta no código do serviço os 100 que dá para ver ali e diz a decisão que resolve cada um. Os outros dependem de quem chama ou do ambiente, e ficam com a camada de compatibilidade, a configuração pronta e os casos gerais.

A trava não cobre o terminal: um agente ainda poderia editar um arquivo com um comando. Por isso a prova final roda fora da máquina dele.

### No repositório do serviço

Configure uma vez:

1. **Pipeline.** Copie `skills/kraken-especificacao/assets/ci/kraken-pr.sh` para o repositório e rode em todo pull request. Ele usa as ferramentas da branch principal, e não as da branch do agente. Com o serviço novo no ar em teste, ponha o endereço em `KRAKEN_BASE`, e ele compara tudo. O checkout precisa do histórico (`fetch-depth: 0`).
2. **Dono da especificação.** No `CODEOWNERS`, ponha uma pessoa como dona de `openspec/`, com a branch principal protegida.
3. **Ponto de volta.** Marque com uma tag o commit do serviço que está em produção antes do pull request.

## Em vários serviços

- Comece pelo serviço com menos rotas e que não chama outros sistemas.
- Uma especificação para cada WAR.
- No fim de cada serviço, veja que diferença apareceu e não estava na tabela. Inclua em `docs/diferencas.md` antes do próximo.
- Guarde em um lugar só quais bibliotecas da empresa já têm versão para `jakarta`.
- Anote rotas, casos, desvios e horas de cada etapa. É com isso que se estima o próximo.

O processo usa as pastas e o formato do OpenSpec, mas não usa o programa. **Não rode `openspec init` nem `openspec update`** no repositório do serviço: eles escrevem e apagam arquivos.

## O que há neste repositório

| Pasta | O que é |
|---|---|
| `agents/` | Os três agentes |
| `skills/` | As treze skills. Os modelos e as ferramentas ficam em `kraken-especificacao` |
| `fontes/` | O código das ferramentas: `Inventario`, `Contrato`, `Espec`, `Camada` e `Mudancas`, e o `Tabela`, que gera as referências |
| `docs/` | A tabela das diferenças, com as fontes, e o ajuste de cada uma |
| `testes/` | Os testes das ferramentas e do pacote |
| `evals/` | Os casos que medem os agentes com modelos de verdade, e os resultados |
| `laboratorio/` | Dois serviços de exemplo no Liberty, as gravações que servem de gabarito e os scripts que rodam os agentes no Copilot CLI. Comece pelo `LEIAME.md` |

Para mudar uma ferramenta, edite em `fontes/` e rode:

```
java testes/Copiar.java
java testes/Testes.java
java testes/TestesInventario.java
java testes/TestesMudancas.java
```

Para mudar a tabela, edite `docs/diferencas.md` ou `docs/ajustes.md` e rode antes `java fontes/Tabela.java`.
