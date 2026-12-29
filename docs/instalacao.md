# Instalação

## O script

| O que fazer | Linux, macOS ou Git Bash | PowerShell |
|---|---|---|
| Instalar ou atualizar | `bash instalar.sh` | `powershell -ExecutionPolicy Bypass -File instalar.ps1` |
| Só conferir | `bash instalar.sh --conferir` | o mesmo, com `-Conferir` no fim |
| Remover | `bash instalar.sh --remover` | o mesmo, com `-Remover` no fim |
| Instalar mesmo faltando algo | `bash instalar.sh --forcar` | o mesmo, com `-Forcar` no fim |

Ele não baixa nada e não pede permissão de administrador. Copia os 3 agentes e as 15 skills para `~/.copilot`, ou para a pasta da variável `COPILOT_HOME`, e só mexe no que é do Kraken. No fim, confere arquivo por arquivo e pergunta ao Copilot CLI se as skills aparecem.

## Premissas que ele confere

| Peça | Se faltar | Para que serve |
|---|---|---|
| GitHub Copilot CLI | Não instala | Rodar os agentes. Veja a [página oficial](https://docs.github.com/en/copilot/how-tos/copilot-cli/set-up-copilot-cli/install-copilot-cli) |
| JDK 17 ou mais novo no `PATH` | Não instala | Rodar as ferramentas e a trava. Sem ele, toda edição dos agentes é recusada |
| Git | Não instala | Histórico, branches e comparação do código |
| Maven | Só avisa | Compilar o serviço novo e consultar as libs da empresa |
| JDK 25 | Só avisa | Compilar o serviço novo. Também serve para as ferramentas |

## Premissas que só você confere

- O serviço antigo está no ar com dados de teste, na mesma versão de produção. Se não houver ambiente de teste, você precisa do JDK 8 e do Liberty na máquina.
- O seu Maven alcança o Spring Boot 4: `mvn -q dependency:get -Dartifact=org.springframework.boot:spring-boot-starter-webmvc:4.2.1`
- Se a licença do Copilot vem da organização, a política do Copilot CLI está ligada nela.

## Bom saber

- **Não instale em `.github/agents`.** Nos testes, a trava que protege a especificação não rodou ali.
- **Migração em andamento não muda junto.** O chat 1 copia as ferramentas para dentro do serviço, e é essa cópia que vale até o fim.
- **Também funciona como plugin**, lido direto desta pasta: `copilot plugin marketplace add CAMINHO` e `copilot plugin install kraken@kraken`. O nome do agente ganha o prefixo `kraken:`. Use o script ou o plugin, nunca os dois.

## O que falta definir para o ambiente da empresa

**Nada desta seção foi testado.**

| O que definir | Resposta |
|---|---|
| De onde se baixa o Kraken: repositório Git interno ou pacote no JFrog | A definir |
| Como instalar o Copilot CLI: npm pelo JFrog, pacote da empresa ou outro caminho | A definir |
| De onde vêm os JDKs 17 e 25 | A definir |
| Se o Spring Boot 4 está no repositório Maven da empresa. O modelo usa a 4.2.1 | A definir |
| Que endereço do JFrog o Maven usa, e com que credencial. Fica no `settings.xml` de cada máquina, nunca aqui | A definir |
| Se há `parent` obrigatório no `pom.xml` | A definir |
| Qual é a imagem base com Java 25. O `Dockerfile` do modelo vem com `TROCAR` | A definir |
| Se o Windows é usado, e com que terminal | A definir |

## O que foi testado

| Situação | Testado? |
|---|---|
| `instalar.sh`, em Linux: instalar, atualizar, conferir e remover | Sim |
| `instalar.ps1`, no PowerShell 7.4 em Linux: o mesmo | Sim |
| Plugin a partir de uma pasta local, em Linux | Sim |
| Windows de verdade, Windows PowerShell 5.1 e macOS | Não |
| JFrog | Não |
