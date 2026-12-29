# Arquitetura

O Kraken não é um programa que roda no servidor. São instruções para o Copilot CLI e ferramentas em Java, que trabalham dentro do repositório do serviço que vai ser migrado.

## A ideia

Um modelo de linguagem pode errar e dizer que acertou. Por isso, nada aqui depende só da palavra dele:

- quem decide se a resposta está igual é uma **ferramenta**, que compara com o serviço antigo;
- quem aprova a especificação e aceita diferença é uma **pessoa**;
- o que passa de um chat para o outro são **arquivos** no Git, e não a conversa.

## Como as peças se encaixam

```mermaid
flowchart TD
    antigo["Serviço antigo<br/>Java 8 e Liberty, em teste"]
    espec["Chat 1<br/>kraken-especificador"]
    pasta["openspec/changes/migrar-java25<br/>especificação e gravações"]
    pessoa["Pessoa<br/>responde, aprova e junta"]
    impl["Chat 2<br/>kraken-implementador"]
    novo["Serviço novo<br/>Java 25 e Spring Boot 4"]
    audit["Chat 3<br/>kraken-auditor"]
    pr["Pull request do código"]

    antigo -->|respostas gravadas| espec
    espec --> pasta
    pasta --> pessoa
    pessoa --> impl
    impl --> novo
    novo -->|comparação reprovou| impl
    novo --> audit
    antigo -->|comparação ao vivo| audit
    audit -->|com achado| impl
    audit -->|sem achado| pr
```

## O que fica no repositório do serviço

Tudo mora em `openspec/changes/migrar-java25/`. As pastas e o formato são do OpenSpec, um padrão para escrever especificações, mas o programa dele não é usado.

| Arquivo | O que guarda | Quem escreve |
|---|---|---|
| `inventario.md` e `inventario.json` | Rotas, sinais e configuração do serviço antigo | Ferramenta |
| `contrato/` | Casos, respostas gravadas e valores que mudam sozinhos | Especificador e ferramenta |
| `specs/` | As regras de cada rota | Especificador |
| `design.md` | As 12 decisões da migração | Especificador |
| `proposal.md` | O motivo, o impacto e as dúvidas | Especificador, e a pessoa nas respostas |
| `desvios.md` | Diferenças aceitas, com nome, data e motivo | Pessoa |
| `aprovacao.md` | Quem aprovou, quando e o resumo do que foi aprovado | Pessoa, pelo comando `aprovar` |
| `tasks.md` | As tarefas, cada uma com o comando que a prova | Especificador. O implementador só marca |
| `duvidas.md` | Perguntas que surgiram na implementação | Implementador, e a pessoa nas respostas |
| `relatorios/` | O resultado das comparações, a consulta das libs e a lista do que mudou no código, com uma explicação em cada ponto | Ferramenta, e o implementador nas explicações |
| `ferramentas/` | Uma cópia das ferramentas | Copiada no começo do chat 1 |

## As ferramentas

Cada uma é um arquivo Java só, sem biblioteca externa. A `Libs` também precisa do Maven. Rode com `java Arquivo.java` em um JDK 17 ou mais novo.

| Ferramenta | O que faz |
|---|---|
| `Inventario` | Lê o código antigo e lista rotas, configuração e pontos que costumam mudar |
| `Contrato` | Sugere casos, grava o serviço antigo, compara o novo e registra chamadas a outros sistemas |
| `Espec` | Gera e confere a especificação, registra a aprovação e diz se dá para começar ou terminar |
| `Guarda` | Recusa edição em arquivo que o agente não pode mudar |
| `Camada` | Copia a camada de compatibilidade para o serviço novo e confere se ela está inteira e fora do log de `DEBUG` |
| `Mudancas` | Lista o que mudou no código além da troca de tecnologia |
| `Servico` | Sobe o serviço novo, roda a comparação e para o serviço, em um comando |
| `Libs` | Lista as libs da empresa, consulta o repositório Maven pelo `mvn` e diz se uma versão serve |
| `Tabela` | Gera as referências da skill `kraken-diferencas`. Só serve para quem muda o Kraken |

## O que protege quem chama

| Proteção | O que pega | O que não pega |
|---|---|---|
| Gravação e comparação | Mudança de status, cabeçalho ou corpo nos casos gravados | Caminho que ninguém gravou |
| Conferência da gravação com o código antigo | Parâmetro, cabeçalho, status ou idioma que está no código e em nenhum caso gravado. A especificação não fecha enquanto faltar | O que uma lib lê por dentro, e valor que só aparece em produção |
| Chamadas ao mesmo tempo | Dado de uma chamada na resposta de outra | Problema que só aparece com a carga de produção |
| Espião, um intermediário entre o serviço e os sistemas que ele chama | Mudança no que o serviço manda para fora | Sistema que não passou por ele |
| `Mudancas` | Condição, conta, texto, tempo limite, transação ou teste que mudou. A conferência final só passa com uma explicação em cada ponto | Se a explicação está certa: isso o auditor e o revisor conferem |
| Camada de compatibilidade | Regras do motor antigo que o Spring faz diferente | As exceções listadas em [diferencas.md](diferencas.md) |
| Trava (`Guarda`) | Edição da especificação aprovada pelas ferramentas de edição | Mudança feita por comando no terminal |
| Aprovação com resumo | Especificação alterada depois de aprovada | Erro que já estava nela quando foi aprovada |
| Pipeline (`kraken-pr.sh`) | Prova adulterada na máquina do agente, porque usa as ferramentas da branch principal | O serviço novo, se ninguém informar o endereço dele |

A trava ajuda, mas não é barreira de segurança. Além do terminal, ela deixa passar um pedido que não entende. O que segura de verdade é o pull request revisado por outra pessoa, com o pipeline rodando.

## A tabela de diferenças

[diferencas.md](diferencas.md) lista 143 pontos em que o Spring Boot 4 pode responder diferente do Liberty, medidos em serviços de exemplo. O inventário procura no código os 102 que dá para ver ali. Os outros dependem de quem chama ou do ambiente.

Mesmo com todos os ajustes, alguns pontos continuam diferentes. Eles estão na seção "O que continua diferente com a camada" daquele arquivo. **Leia antes da primeira virada**: há itens que só o log de acesso de produção responde.

## Decisões do projeto

| Decisão | Motivo |
|---|---|
| Spring MVC como caminho padrão, com camada de compatibilidade | É o módulo web padrão do Spring. O Apache CXF fica como alternativa |
| Formato do OpenSpec sem o programa | Os comandos dele escrevem e apagam arquivos no repositório do serviço |
| Ferramentas em Java, sem dependência | Quem migra já tem Java, e nada precisa ser baixado |
| Perguntar sobre a lib antes de consultar o repositório | Uma lib pode ter sido trocada por outra, e isso não aparece no código nem no repositório |
| Paridade em um pull request e limpeza em outro | Juntas, não dá para saber qual das duas mudou uma resposta |
| Instalação na pasta do usuário ou como plugin | Em `.github/agents`, a trava não rodou nos testes |

## Como mudar o Kraken

**Uma ferramenta.** Edite em `fontes/`, nunca a cópia que está em `skills/`. Depois rode, na raiz:

```
java testes/Copiar.java
java testes/Testes.java
java testes/TestesInventario.java
java testes/TestesMudancas.java
java testes/TestesServico.java
java testes/TestesLibs.java
```

**A tabela de diferenças.** Edite `docs/diferencas.md` ou `docs/ajustes.md` e rode `java fontes/Tabela.java` antes dos comandos acima. Não mude o nome nem o formato desses dois arquivos: a ferramenta depende deles.

**Um agente ou uma skill.** Edite o texto e rode `java testes/Testes.java pacote`. Depois instale, rode `copilot skill list` e veja se todas carregam. Para medir o efeito no comportamento do agente, use o [laboratório](../laboratorio/LEIAME.md).
