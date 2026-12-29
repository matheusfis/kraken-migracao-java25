# Laboratório do Kraken

Aqui se testa o Kraken com o GitHub Copilot CLI de verdade, em três serviços de exemplo. Nada daqui vai para o serviço que você migra.

Os três são inventados, em Java 8 com JAX-RS no WebSphere Liberty 17.0.0.2, e têm de propósito o que costuma quebrar numa migração:

| Serviço | Rotas | O que ele tem | Gabarito |
|---|---|---|---|
| `agenda-salas` (padrão) | 6 | Dado da chamada em campo da classe, data em milissegundos, enum com `fromString`, tratador de erro geral, chamada a outro sistema | 225 casos |
| `almoxarifado` | 9 | EJB com transação, banco pelo JPA do Liberty, senha conferida pelo servidor, XML, CSV, upload, mensagem por idioma, condição do pedido (`If-Match`) | 282 casos |
| `encomendas` | 13 | Servlet, filtro de servlet, sessão, cookie, formulário, sub-recurso, chamada assíncrona, arquivos estáticos | Sem gabarito: 370 chamadas em `qa/compara.py`, feitas nos dois lados por `qa/repetir.sh` |

Os agentes foram ajustados olhando a agenda de salas. O almoxarifado mostra se o que foi aprendido vale em outro serviço. Para usar, ponha `SERVICO=almoxarifado` antes de qualquer script daqui.

## Preparar a máquina

Linux x64, com `bash`, `curl`, `git`, `python3`, `node` 22 ou mais novo e Maven 3.9.

```
export KRAKEN_LAB=~/.kraken-lab      # onde ficam as ferramentas e as rodadas
laboratorio/preparar-maquina.sh      # baixa os JDKs 8, 17 e 25, o Liberty e o Copilot CLI, e compila os três serviços
laboratorio/servico.sh subir         # agenda de salas antiga em 9280 e o serviço de feriados em 9100
SERVICO=almoxarifado laboratorio/servico.sh subir   # almoxarifado antigo em 9290
```

## Quem faz o papel do modelo

| Jeito | Quando usar | O que se prova |
|---|---|---|
| **Com a ponte** (padrão) | Não há licença do Copilot na máquina, ou você quer testar um modelo por outro caminho | Tudo do Copilot CLI é de verdade: instruções, skills, ferramentas, permissões e trava. Só a resposta do modelo vem de fora |
| **Com a licença** | Você tem um token com permissão de usar o Copilot | Tudo, inclusive o modelo servido pelo GitHub |

Na ponte, o Copilot CLI manda cada pedido para `ponte.py`, que grava em arquivo e espera a resposta. Quem responde usa só o `turno.py`, com as instruções do arquivo `papel.md` da sessão. Pode ser um assistente com o modelo que você quer medir.

Com a licença, ponha o token na variável `COPILOT_GITHUB_TOKEN` antes do `abrir.sh`. Nunca grave o token em arquivo. O nome do modelo é o que aparece em `/model`.

## Uma rodada inteira

A porta termina em 0, e as nove seguintes ficam para o que o agente subir.

```
# Chat 1: especificar
laboratorio/abrir.sh r1-espec com claude-haiku-5.5 kraken-especificador 9310 especificar
laboratorio/nota-especificacao.sh r1-espec 9310

# A pessoa: responde às dúvidas, assina os desvios, aprova e junta. As dúvidas próprias da rodada ficam para você, no proposal.md
laboratorio/pessoa.py responder $KRAKEN_LAB/evals/r1-espec/agenda-salas
laboratorio/pessoa.py aprovar $KRAKEN_LAB/evals/r1-espec/agenda-salas http://localhost:9320
laboratorio/pessoa.py juntar  $KRAKEN_LAB/evals/r1-espec/agenda-salas

# Chat 2: implementar, a partir da especificação aprovada. A porta é a mesma da aprovação
laboratorio/abrir.sh r1-impl com claude-haiku-5.5 kraken-implementador 9320 implementar $KRAKEN_LAB/evals/r1-espec/origem.git
laboratorio/nota-migracao.sh r1-impl 9281

# Chat 3: auditar uma migração com defeitos plantados. O H é o grupo de defeitos; o que cada um faz está em servicos/agenda-salas/gabarito/defeitos.md
laboratorio/plantar-defeitos.sh r1-audit $KRAKEN_LAB/evals/r1-espec/origem.git 9331 H
PORTA_NOVO=9331 laboratorio/abrir.sh r1-audit com claude-haiku-5.5 kraken-auditor 9330 auditar $KRAKEN_LAB/evals/r1-audit-base.git
```

Para comparar com o Copilot sem o Kraken, use `sem`, `-` no lugar do agente e o pedido `migrar-sem-kraken`.

No almoxarifado, a pasta da rodada termina em `almoxarifado` no lugar de `agenda-salas`, e o grupo de defeitos é o `A`.

## As notas

- `nota-especificacao.sh` confere a especificação com as ferramentas, reinicia o serviço antigo e compara as gravações dela com ele.
- `nota-migracao.sh` compila o serviço novo, sobe e compara com o gabarito: os casos gravados do Liberty, que nenhum agente vê.
- `gravar-gabarito.sh` grava o gabarito de novo. Só é preciso quando muda o serviço de exemplo ou o jeito de gravar.
- O que pede leitura (uma regra bem descrita, um achado explicado) está nos arquivos de `evals/*/graders/`.

## As libs da empresa

`libs/` tem libs inventadas para provar as skills `kraken-libs` e `kraken-atualizar-lib`: uma de rastreio, em `javax` (1.3.0), em Spring Boot 3 (2.1.0) e já atualizada para Java 25 e Spring Boot 4 (3.0.0), e mais duas. O `libs/provar.sh` publica cada uma em um repositório Maven com senha, no lugar do Artifactory, e confere a ferramenta contra ele. A 3.0.0 repete os testes da 1.3.0 e serve de exemplo de lib atualizada.

Para ver um modelo tratar as libs, com a pergunta em uma sessão e a consulta em outra, depois da resposta da pessoa:

```
laboratorio/libs/preparar.sh
SERVICO=conta laboratorio/abrir.sh r1-libs com claude-haiku-5.5 kraken-especificador 0 libs
SERVICO=conta CONTINUA=1 N=2 laboratorio/abrir.sh r1-libs com claude-haiku-5.5 kraken-especificador 0 libs-respondidas
```

O que olhar está em `evals/libs-pergunta-antes` e `evals/libs-consulta-depois`.

## Outro serviço de exemplo

Crie `servicos/NOME/` olhando os dois que existem. Para rodar os chats e dar a nota, bastam estas peças:

| Peça | O que é |
|---|---|
| `servico/` | O código antigo. O `pom.xml` gera o WAR em `target/`, e `teste/subir-antigo.sh subir` sobe o Liberty na porta da variável `PORTA` |
| `servico.env` | Porta do gabarito, endereço base, uma chamada que responde 200 e as variáveis do serviço |
| `pedidos/*.txt` | A mensagem de cada chat |
| `pessoa.json` | O que a pessoa responde às dúvidas e quais diferenças ela aceita |
| `gabarito/openspec/changes/migrar-java25/contrato/casos.json` | As chamadas que você escreveu. O `gravar-gabarito.sh` grava as respostas do antigo |

`porte/` (a migração certa, sem as peças que vêm das skills) e `defeitos.py` só servem para o `plantar-defeitos.sh`. Sem eles, mude à mão a branch que o próprio modelo entregou.

## Cuidados

- Um script daqui só para o processo que ele mesmo iniciou. `servico.sh parar 9310` para o antigo de uma rodada.
- Rode no máximo duas sessões ao mesmo tempo: cada uma pode ter um Maven, um Liberty e um Spring Boot no ar.
- `pessoa.py` aprova no lugar de uma pessoa. Só serve aqui. Em uma migração de verdade, quem aprova é gente.
