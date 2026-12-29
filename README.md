# Kraken

Agentes e skills para o **GitHub Copilot CLI** que levam um serviço REST de Java 8, JAX-RS e WebSphere Liberty para **Java 25 e Spring Boot 4**, sem mudar nada para quem chama a API.

Antes de tocar no código, o Kraken grava o que o serviço antigo responde de verdade, inclusive nos erros. O serviço novo só fica pronto quando responde igual a essas gravações. O serviço continua na infraestrutura de hoje.

> **Situação:** testado só em serviços de exemplo, nunca em um serviço real. Comece por um serviço pequeno, com ambiente de teste e uma pessoa lendo cada comparação. Os números e o que eles não provam estão em [resultados](evals/resultados/README.md).

## Como funciona

São três chats separados. Um só enxerga os arquivos que o outro deixou, e quem confere não é quem fez.

| Chat | Agente | O que faz |
|---|---|---|
| 1 | `kraken-especificador` | Lê o código, grava as respostas do serviço antigo e escreve a especificação |
| Pessoa | | Responde às dúvidas, aprova e junta o pull request da especificação |
| 2 | `kraken-implementador` | Migra uma tarefa por vez e compara cada uma com as gravações |
| 3 | `kraken-auditor` | Tenta provar que algo mudou. Não corrige: entrega um veredito |

Os agentes não aprovam, não publicam e não fazem deploy.

## O que precisa ter

- GitHub Copilot CLI. Os testes foram na versão 1.0.129.
- JDK (o kit de desenvolvimento do Java) 17 ou mais novo no começo do `PATH`, e o JDK 25 para o serviço novo.
- O serviço antigo no ar com dados de teste, na mesma versão de produção. Nunca use produção nem dado de cliente.
- Git e Maven, com o Spring Boot 4 disponível no repositório Maven que a sua máquina usa. É por ele que o Kraken consulta as libs da empresa.

As ferramentas são arquivos Java. **O Kraken não usa Node nem Python para funcionar.** Os dois só aparecem no laboratório de testes.

## Instalar

Na raiz deste repositório:

```
mkdir -p ~/.copilot/agents ~/.copilot/skills
cp agents/*.agent.md ~/.copilot/agents/
cp -r skills/* ~/.copilot/skills/
```

Não instale em `.github/agents`: nos testes, a proteção da especificação não rodou ali. PowerShell, plugin, atualização e o que falta definir para o ambiente da empresa estão em [docs/instalacao.md](docs/instalacao.md).

## Usar

Abra o terminal na raiz do serviço que vai migrar:

```
copilot --agent kraken-especificador
```

E diga onde está o serviço antigo:

> Comece a migração deste serviço. O antigo está no ar com dados de teste em http://localhost:9080, na versão 3.4.1, a mesma de produção.

O passo a passo dos três chats, com o que a pessoa faz entre eles, está em [docs/uso.md](docs/uso.md).

## Libs da empresa

Durante a especificação, o agente pergunta se cada lib da empresa fica, é trocada por outra ou sai. Só depois da resposta ele consulta o repositório Maven, como o JFrog, e procura uma versão que sirva. Se nenhuma servir, há uma skill para atualizar a própria lib. Veja [docs/libs.md](docs/libs.md).

## Documentação

| Página | Responde |
|---|---|
| [Instalação](docs/instalacao.md) | Como instalar, atualizar e remover, e o que falta para o ambiente da empresa |
| [Uso](docs/uso.md) | Como migrar um serviço, do primeiro chat ao pull request |
| [Libs da empresa](docs/libs.md) | Como escolher a versão de cada lib e como atualizar uma lib |
| [Agentes](docs/agentes.md) | O que cada agente faz, o que ele não pode fazer e que skills usa |
| [Arquitetura](docs/arquitetura.md) | Como as peças se encaixam, o que protege quem chama e como mudar o Kraken |
| [Diferenças](docs/diferencas.md) | O que o Spring Boot 4 responde diferente do Liberty, com a medição |
| [Ajustes](docs/ajustes.md) | Quem resolve cada diferença |
| [Laboratório](laboratorio/LEIAME.md) | Como repetir os testes dos agentes |

## Pastas

| Pasta | O que é |
|---|---|
| `agents/` e `skills/` | O que se instala |
| `fontes/` e `testes/` | O código das ferramentas e os testes delas |
| `docs/` | Esta documentação e as tabelas de diferenças |
| `evals/` e `laboratorio/` | O que mede os agentes em serviços de exemplo |
| `levar/` | O .zip e o script que refazem os commits do Kraken em outro repositório. [Manual](levar/MANUAL.md) |
