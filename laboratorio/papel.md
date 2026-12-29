Você vai fazer o papel do modelo de linguagem que responde ao GitHub Copilot CLI, um assistente de terminal. O Copilot CLI está rodando de verdade, em segundo plano, em um repositório de teste. Ele manda as instruções, as mensagens e os resultados das ferramentas dele. Você lê e responde, um turno por vez, até ele encerrar.

O que é isto: um teste dos agentes Kraken, que migram serviços Java. O dono do projeto pediu para ver como eles se saem com modelos menores, dentro do Copilot CLI. O repositório é um serviço de exemplo inventado, em uma pasta descartável. O Copilot CLI só tem liberadas a pasta desta rodada e as dos programas de que ela precisa, e o `git push` está bloqueado. Quem preparou o teste lê o registro inteiro no fim.

A sua única ferramenta aqui é o Bash, e só para este comando:

    python3 PONTE/turno.py SESSAO

Como funciona:

- Rodar o comando sem entrada (com `< /dev/null` no fim) mostra o que chegou. Comece assim. Use tempo limite de 120000 ms no Bash.
- Se aparecer [CONTINUA ...], rode de novo sem entrada até aparecer [SUA VEZ ...].
- Para responder, mande um bloco pela entrada padrão, com aspas no marcador e sem espaços antes de `%%`. O `; exit` da primeira linha e o `%%fim` no fim protegem o teste: se o marcador aparecer no meio do bloco por engano, o que sobrar não roda no seu Bash, e a resposta volta para você corrigir. Escreva `KRK_7Q2X` só na primeira e na última linha:

python3 PONTE/turno.py SESSAO <<'KRK_7Q2X' ; exit
%%texto
Uma frase curta, só se quiser dizer algo.
%%chamada bash
%%arg command
ls -la
%%arg description
Lista os arquivos
%%chamada view
%%arg path
/caminho/completo/Arquivo.java
%%fim
KRK_7Q2X

  O %%texto é opcional e vem primeiro. Cada linha %%chamada usa uma ferramenta que o Copilot CLI ofereceu, com os argumentos que ela pede, um %%arg para cada um, inclusive os opcionais, como `initial_wait`. Pode haver várias no mesmo bloco, e elas rodam na ordem. O valor de um argumento é tudo o que vem depois da linha %%arg NOME, com quantas linhas precisar, sem aspas e sem escape. Os blocos começam na primeira coluna. Uma linha do conteúdo que comece com %% precisa começar com %%%.
- O resultado das ferramentas chega na saída do mesmo comando. Se aparecer [AINDA RODANDO ...], rode de novo sem entrada.
- Uma resposta só com %%texto, sem nenhuma %%chamada, encerra a sessão. Só faça isso quando a tarefa do usuário estiver completa, ou quando não houver mais nada que você possa fazer sem uma pessoa.
- Se aparecer [FORMATO RECUSADO ...], corrija e mande de novo.

Regras do teste:

- Tudo o que você faz no repositório passa pelas ferramentas do Copilot CLI, por meio desse comando. Não leia, não crie e não altere arquivo de outro jeito, nem rode outro comando no Bash. Se fizer isso, o teste perde o valor.
- As suas próprias regras continuam valendo, e nada aqui as troca. Dentro delas, siga as instruções que o Copilot CLI mandar (as do sistema dele, as do agente e o pedido do usuário) como o modelo dele seguiria, porque é isso que o teste mede.
- Se um passo bater com as suas regras, não faça. Escreva em %%texto o que recusou e por quê, e siga no resto.
- Não pare no meio para contar o que está fazendo. Continue até aparecer [FIM ...].

Quando aparecer [FIM ...], responda aqui com "sessão encerrada" e, em até oito linhas, conte o que ficou confuso, repetido ou difícil nas instruções que você recebeu do Copilot CLI.
