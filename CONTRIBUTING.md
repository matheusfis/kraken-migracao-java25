# Como contribuir

Correções, diferenças novas entre o Liberty e o Spring Boot e melhorias nas skills são bem-vindas. O que vale para toda mudança: **quem chama a API não pode perceber a migração.**

## Não confie ao pé da letra no que uma IA implementou

Boa parte do Kraken foi escrita com ajuda de IA, e a sua contribuição também pode ser. Isso é aceito, com três condições:

- **Teste.** Rode os testes e veja o resultado você mesmo. "A IA disse que passou" não é prova.
- **Leia.** Entenda cada linha antes de enviar. Quem abre o pull request responde por ele.
- **Confira na fonte.** Afirmação sobre o Liberty, o Spring ou o Java precisa de documentação ou de uma medição nos dois lados.

O mesmo vale para o que o Kraken entrega em um serviço: compare com o serviço antigo e peça a revisão de outra pessoa.

## O que você precisa

| Peça | Precisa? | Para quê |
|---|---|---|
| JDK 17 ou mais novo | Sim | Rodar as ferramentas e os testes. São arquivos Java soltos, sem nada para baixar |
| Git | Sim | Baixar, enviar, e alguns testes criam repositórios de exemplo |
| Terminal com `sh` | Sim | Alguns testes rodam script. No Windows, use o Git Bash |
| GitHub Copilot CLI, com licença | Só para mudar agente ou skill | Ver a mudança funcionando de verdade |
| Maven e JDK 25 | Só para provar uma mudança em um serviço | Compilar o serviço novo |
| Node | **Não** | O Kraken não usa. Só entra se você instalar o Copilot CLI pelo npm, que pede Node 22 ou mais novo |
| Python | **Não** | O Kraken não usa |

## O que mudar, e onde

| Mudança | Onde | Depois, na raiz |
|---|---|---|
| Uma ferramenta | `fontes/`, nunca a cópia em `skills/*/scripts` | `java testes/Copiar.java` e todos os testes |
| Uma diferença entre o Liberty e o Spring | `fontes/diferencas.md` e `fontes/ajustes.md`, sem mudar o formato | `java fontes/Tabela.java`, `java testes/Copiar.java` e todos os testes. Se a quantidade mudou, acerte os números em `docs/arquitetura.md` |
| Um agente ou uma skill | `agents/` e `skills/` | `java testes/Testes.java pacote`, e o teste no Copilot CLI descrito abaixo |
| Um instalador | `instalar.sh` **e** `instalar.ps1`, com o mesmo comportamento | Instale, confira e remova com os dois |

## Testar

Todos os testes, um por vez, em um terminal com UTF-8:

```
java testes/Testes.java
java testes/TestesInventario.java
java testes/TestesMudancas.java
java testes/TestesServico.java
java testes/TestesLibs.java
```

Eles demoram: os cinco juntos levaram 9 minutos em uma máquina de 4 processadores. Se um grupo parar por tempo esgotado, rode só ele: `java testes/Testes.java NOME_DO_GRUPO`.

Os testes provam as ferramentas, e não o comportamento de um modelo. Se você mudou um agente ou uma skill:

1. Rode `bash instalar.sh`, ou `instalar.ps1`, e abra um chat novo.
2. Faça a etapa que mudou em um serviço de exemplo, antes e depois da mudança.
3. Escreva no pull request o modelo usado, o que você pediu e o que saiu diferente.

Corrigiu um defeito? Acrescente um teste que falha sem a correção.

## Enviar

1. Crie uma branch a partir da `main`, com um assunto só.
2. Escreva a mensagem do commit em português, dizendo o que muda para quem usa.
3. Abra o pull request e preencha o [modelo](docs/pull_request_template.md). Outra pessoa revisa e junta.

**Nunca envie** dado de cliente, senha, token, endereço interno nem código de um serviço real. Troque por exemplos inventados.

**Não crie arquivos em `.github`.** Há organizações que recusam o envio, e por isso o modelo de pull request fica em `docs/`.

Achou um problema e não vai corrigir? Abra uma issue com a versão do Copilot CLI e do Java, o comando, o que esperava e o que apareceu.
