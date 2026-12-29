# Instalação

Esta página separa duas coisas: a instalação que existe hoje, já testada, e o que ainda precisa ser definido para o ambiente da empresa.

## O que o Kraken usa

| Peça | Precisa para quê | Precisa no dia a dia? |
|---|---|---|
| GitHub Copilot CLI | Rodar os agentes | Sim |
| JDK 17 ou mais novo | Rodar as ferramentas e a trava dos agentes | Sim |
| JDK 25 | Compilar e subir o serviço novo. Também serve para as ferramentas | Sim |
| JDK 8 e Liberty | Subir o serviço antigo na sua máquina | Só se não houver um ambiente de teste com ele |
| Git e Maven | Histórico, branches, build do serviço e consulta das libs da empresa | Sim |
| `sh`, com Git e JDK 17 ou mais novo | Rodar o `kraken-pr.sh` em cada pull request | Só na máquina do pipeline |
| Node | Uma das formas de instalar o Copilot CLI, e o laboratório | Não |
| Python | O laboratório | Não |

As ferramentas do Kraken são arquivos Java soltos. O comando `java Arquivo.java` compila e roda na hora, sem baixar biblioteca. **Não existe script de instalação**: instalar é copiar pastas, ou registrar o plugin no Copilot CLI.

O Copilot CLI tem instalação própria, que não faz parte do Kraken. Pelo npm (o gerenciador de pacotes do Node), ele pede Node 22 ou mais novo. Também há WinGet, Homebrew e download direto: veja a [página oficial](https://docs.github.com/en/copilot/how-tos/copilot-cli/set-up-copilot-cli/install-copilot-cli). Se a licença vem da organização, a política do Copilot CLI precisa estar ligada nela.

## Instalar hoje

Escolha **uma** das duas formas. Com as duas ao mesmo tempo, as skills copiadas escondem as do plugin, e uma cópia antiga pode continuar valendo sem você perceber.

### Copiando as pastas

Não usa internet, fora baixar este repositório. Na raiz dele, em Linux ou macOS:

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

### Como plugin

A partir de uma cópia local deste repositório:

```
copilot plugin marketplace add /caminho/para/kraken-migracao-java25
copilot plugin install kraken@kraken
```

O Copilot CLI não copia nada: ele lê os arquivos direto dessa pasta. Não apague nem mova a pasta, e lembre que trocar de branch nela troca a versão do Kraken.

Como plugin, o nome do agente ganha um prefixo: `kraken:kraken-especificador`.

### Onde não instalar

Não instale em `.github/agents`. Nos testes, o Copilot CLI não rodou a trava dos agentes que ficam lá. Sem ela, as ferramentas de edição do agente conseguem mudar a especificação aprovada.

## Conferir

```
java -version
copilot --version
copilot skill list
```

O Java precisa ser 17 ou mais novo. A lista precisa mostrar todas as skills da pasta `skills/`, sem o aviso `failed to load`.

## Atualizar e remover

| | Copiando as pastas | Como plugin |
|---|---|---|
| Atualizar | Remova, baixe a versão nova e copie de novo. Só copiar por cima deixa arquivo velho para trás | `git pull` na pasta local e um chat novo |
| Remover | `rm -r ~/.copilot/skills/kraken-* ~/.copilot/agents/kraken-*` | `copilot plugin uninstall kraken` e `copilot plugin marketplace remove kraken`. Com o plugin lido de uma pasta local, ele responde "disabled" e não apaga nada: é o esperado |

Uma migração em andamento não muda junto. O chat 1 copia as ferramentas para dentro do serviço, em `openspec/changes/migrar-java25/ferramentas/`, e é essa cópia que vale até o fim.

## O que falta definir para o ambiente da empresa

**Nada desta seção foi testado.** É a lista do que decidir quando o Kraken for para o repositório corporativo.

| O que definir | Por que importa | Resposta |
|---|---|---|
| De onde se baixa o Kraken: repositório Git interno ou pacote no JFrog | Muda o primeiro passo da instalação. A cópia das pastas continua igual | A definir |
| Como instalar o Copilot CLI: npm pelo JFrog, pacote da empresa ou outro caminho | É a única parte que pode pedir Node | A definir |
| De onde vêm os JDKs 17 e 25 | Sem o 17, a trava recusa toda edição. Sem o 25, o serviço novo não compila | A definir |
| Se o Spring Boot 4 está no repositório Maven da empresa | O modelo usa a versão 4.2.1. Se não houver nenhuma 4, a implementação para | A definir |
| Que endereço do JFrog o Maven usa, e com que credencial | O Kraken consulta as libs por ele. Fica no `settings.xml` de cada máquina, e nunca neste repositório. Veja [libs.md](libs.md) | A definir |
| Se há `parent` obrigatório no `pom.xml` | O modelo aceita, mas muda a forma de trazer o Spring Boot | A definir |
| Qual é a imagem base com Java 25 | O `Dockerfile` do modelo vem com `TROCAR` | A definir |
| Se o Windows é usado, e com que terminal | A trava tem versão para PowerShell, ainda não testada em um Windows de verdade | A definir |

Para saber se o Maven da máquina encontra o Spring Boot 4:

```
mvn -q dependency:get -Dartifact=org.springframework.boot:spring-boot-starter-webmvc:4.2.1
```

## O que foi testado e o que não foi

| Situação | Testado? |
|---|---|
| Copiar as pastas, em Linux | Sim |
| Plugin a partir de uma pasta local, em Linux | Sim |
| Plugin direto de um repositório privado | Não |
| Windows e macOS | Não |
| JFrog | Não |
| Modelo servido pelo GitHub, com licença do Copilot | Não. Nos testes, o Copilot CLI era o de verdade e a resposta do modelo vinha de fora |
