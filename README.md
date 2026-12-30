# Kraken

Agentes e skills para o **GitHub Copilot CLI** que levam um serviço REST de Java 8, JAX-RS e WebSphere Liberty para **Java 25 e Spring Boot 4**, sem mudar nada para quem chama a API.

Antes de tocar no código, o Kraken grava o que o serviço antigo responde de verdade, inclusive nos erros. O serviço novo só fica pronto quando responde igual a essas gravações.

> **Não confie ao pé da letra no que uma IA implementou.** O Kraken usa IA para escrever código. Teste, compare com o serviço antigo e peça a revisão de outra pessoa antes de cada entrega.

## Premissas

- GitHub Copilot CLI instalado e com a sua conta. Os testes foram na versão 1.0.129.
- JDK (o kit de desenvolvimento do Java) 17 ou mais novo no `PATH`, e o JDK 25 para compilar o serviço novo.
- Git e Maven, com o Spring Boot 4 disponível no repositório Maven que a sua máquina usa. Node e Python não são necessários.
- O serviço antigo no ar com dados de teste, na mesma versão de produção. Nunca use produção nem dado de cliente.

## Instalar

Baixe este repositório e rode o script, na raiz dele. Ele confere as premissas da máquina e copia os agentes e as skills para a sua pasta do Copilot. Para atualizar, rode de novo.

Linux, macOS ou Git Bash:

```
bash instalar.sh
```

PowerShell:

```
powershell -ExecutionPolicy Bypass -File instalar.ps1
```

Só conferir, remover e outros casos: [docs/instalacao.md](docs/instalacao.md).

## Usar

Abra o terminal na raiz do serviço que vai migrar:

```
copilot --agent kraken-especificador
```

> Comece a migração deste serviço. O antigo está no ar com dados de teste em http://localhost:9080, na versão 3.4.1, a mesma de produção.

São três chats separados, porque quem confere não pode ser quem fez:

| Chat | Agente | O que faz |
|---|---|---|
| 1 | `kraken-especificador` | Lê o código, grava as respostas do serviço antigo e escreve a especificação |
| Pessoa | | Responde às dúvidas, aprova e junta o pull request da especificação |
| 2 | `kraken-implementador` | Migra uma tarefa por vez e compara cada uma com as gravações |
| 3 | `kraken-auditor` | Tenta provar que algo mudou e entrega um veredito |

## O que foi avaliado

Foram **15 avaliações com modelos no Copilot CLI**, com **108 de 122 itens aprovados**, mais uma revisão crítica com 370 chamadas e 1.538 verificações das ferramentas. O que mais importa é quantas respostas mudam para quem chama a API:

| Serviço de exemplo, com o mesmo modelo dos dois lados | Sem o Kraken | Com o Kraken |
|---|---|---|
| 9 rotas, com banco, transação e senha (Haiku) | 88 de 235 mudaram | 12 de 236 na 1ª rodada e **nenhuma de 236** na 2ª |

**Limites:** os serviços são inventados, nenhum serviço real passou por aqui, e nenhum modelo rodou com a versão final. Comece por um serviço pequeno, com uma pessoa lendo cada comparação. Resultados completos em [avaliações](docs/avaliacoes.md) e [notas item a item](docs/avaliacoes-notas.md).

## Documentação

| Página | Responde |
|---|---|
| [Instalação](docs/instalacao.md) | O que o script faz, e o que falta definir para o ambiente da empresa |
| [Uso](docs/uso.md) | Como migrar um serviço, do primeiro chat ao pull request |
| [O que muda no Java 25 e no Spring Boot 4](docs/o-que-muda.md) | Os comportamentos que diferem e o que avaliar no seu serviço |
| [Agentes e skills](docs/agentes.md) | O que faz cada agente e cada skill |
| [Libs da empresa](docs/libs.md) | Como escolher a versão de cada lib e como atualizar uma |
| [Arquitetura](docs/arquitetura.md) | Como as peças se encaixam e o que protege quem chama |
| [Avaliações](docs/avaliacoes.md) | O que foi testado, com que resultado e com que limite |
| [Como contribuir](CONTRIBUTING.md) | O que instalar, como testar e como enviar uma mudança |

## Pastas

| Pasta | O que é | Quem usa |
|---|---|---|
| `agents/` e `skills/` | O que o script instala | Todos |
| `docs/` | Esta documentação | Todos |
| `fontes/` e `testes/` | O código das ferramentas que vão dentro das skills, a tabela de diferenças e os testes | Quem for mudar o Kraken |
| `levar/` | O .zip e o script que levam o Kraken para outro repositório. [Manual](levar/MANUAL.md) | Quem for copiar o repositório |
