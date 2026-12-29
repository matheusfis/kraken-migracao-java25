---
name: kraken-linha-de-base
description: Grava o que o serviço antigo responde de verdade, para provar depois que a migração não mudou nada para quem chama. Cobre como subir o serviço antigo no Liberty, escrever e completar os casos em contrato/casos.json, gravar as respostas, separar o que varia sozinho (ruido.json) e gravar as chamadas que ele faz a outros sistemas. Use ao criar ou completar a linha de base, quando uma rota está sem caso, quando a gravação dá respostas diferentes a cada vez ou quando o serviço antigo não sobe na máquina.
---

# Linha de base: gravar o serviço antigo

O contrato é o que o serviço antigo responde, e não o que a documentação diz. Quando os dois discordam, vale a resposta gravada, mesmo que pareça defeito: alguém pode depender dela.

Tudo aqui roda contra o serviço **antigo**, com **dados de teste**. Nunca contra produção e nunca com dado de cliente.

Rode os comandos a partir da raiz do repositório. Neles, `URL` é o endereço do serviço antigo de teste, com a porta e sem o endereço base, como `http://localhost:9080`. Se a pessoa já deu o endereço, use o dela.

## Passos

1. **Suba o serviço antigo** com a mesma versão do Liberty e do Java que está em produção e com o mesmo `server.xml`. O motor de rotas, o de JSON e a página de erro vêm do servidor: outra versão grava outro contrato. O passo a passo está em [references/subir-o-antigo.md](references/subir-o-antigo.md). Se não houver como subir, peça à pessoa o endereço de um ambiente de teste com a versão que está em produção.

2. **Gere os rascunhos:**

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java sugerir
   ```

   Cada rota sem caso ganha um rascunho com `PREENCHER` em `contrato/casos.json`.

3. **Troque cada `PREENCHER` por uma chamada que dá certo.** Leia o código da rota para achar valores aceitos: enums, validações, tamanhos e o que existe na massa de teste. O formato está em [references/casos.md](references/casos.md).

   Se a rota pede senha ou token, o caso cita uma variável de ambiente, e a pessoa define o valor no terminal antes de abrir o Copilot. Este comando diz quais faltam, sem mostrar o valor:

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java ambiente
   ```

4. **Grave e confira se deu certo:**

   ```
   java openspec/changes/migrar-java25/ferramentas/Contrato.java gravar --base URL --versao VERSAO
   ```

   `VERSAO` é a tag ou a versão do WAR que está em produção. Leia o status de cada caso. Se o caso que devia dar certo respondeu erro, corrija o caso e use `--regravar CODIGO`.

5. **Rode `sugerir` de novo.** Agora cada rota com uma chamada boa ganha as variações que mais quebram numa troca de framework: parâmetro ausente, vazio, repetido, com vírgula, com espaço; JSON quebrado, campo a mais, corpo vazio; `Accept` e verbo errados; barra no fim. Não apague variação por achar que ninguém chama assim. Se uma não puder ser gravada (por exemplo, porque apagaria a massa de teste), ela precisa de uma linha `Dispensa: CODIGO: motivo` no requisito da rota, em `specs/`. O comando `sugerir --faltam` lista as que não têm caso nem dispensa e escreve o rascunho das linhas.

6. **Acrescente os casos que só o código conta.** Para cada rota, leia o método e o que ele chama, e procure:
   - cada `if`, `switch` e `catch` que muda a resposta (canal, produto, situação, limite, exceção de negócio)
   - cada `ExceptionMapper` e cada filtro
   - lista vazia, objeto não encontrado e campo nulo
   - dinheiro com zeros no fim, valor muito grande, data e texto com acento
   - rota protegida: com o papel certo, sem o papel, com senha errada e sem senha
   - upload: arquivo com acento, arquivo vazio, parte que falta

   O `inventario.md` traz a tabela "O que o código lê do pedido e escreve na resposta": cabeçalhos, status e idiomas. Cada linha precisa de um caso em que ela aparece. As que mais escapam só agem quando o pedido traz algo a mais:
   - filtro de CORS, a regra que deixa uma página de outro endereço chamar a API: mande `Origin`, e também o `OPTIONS` com `Access-Control-Request-Method`
   - mensagem em outro idioma: mande `Accept-Language` com cada idioma que tem arquivo de mensagens, e uma vez com sublinhado, como `pt_BR`, em um pedido que devolve mensagem. O Liberty aceita, e o Spring sem ajuste responde 500
   - condição do pedido (`evaluatePreconditions`): mande `If-Match` e `If-None-Match`, com o valor certo e com um errado
   - cabeçalho que só sai em uma situação, como `Link` quando há outra página: escolha a massa que chega nela

   Sem o caso, o serviço novo perde a regra e a comparação diz IGUAL. O comando `sugerir --faltam` mostra os itens que nenhuma gravação tem.

   Os casos que enganam, como dois erros no mesmo campo, estão em [references/casos.md](references/casos.md).

7. **Grave tudo de novo** com o mesmo comando do passo 4, sem `--regravar`. Se algum caso grava dado, a última gravação precisa ser a completa: só nela a ferramenta descobre quais consultas mudam depois das escritas. Cada caso roda duas vezes, e o que muda entre as duas vira sugestão de ruído. Caso com `"repetir": false` roda uma vez só. Nele, a ferramenta marca o que tem cara de gerado (número, código, `Location`, data de hoje). No fim, sai um `AVISO` por lugar e rota, com a regra sugerida pronta. Trate cada um: se o valor muda a cada gravação, copie a regra e escreva o motivo; se é valor de negócio, deixe sem regra.

   Se sair o aviso de que o mesmo corpo na segunda vez foi recusado, a rota não aceita repetir algum campo, como o código de um cadastro. As variações dela pararam nesse erro e não provaram nada. Ache o campo no código, rode `sugerir --chave ROTA-nnn:campo`, volte o antigo ao estado do começo e grave tudo com `--regravar '*'`. Se o campo tem dígito verificador, passe valores certos: `--chave ROTA-nnn:campo=VALOR1,VALOR2`.

8. **Revise o ruído** em `contrato/ruido.json`. Ruído é valor que muda por natureza: hora, número gerado, código de correlação. Descreva o formato do valor, com `^` no começo e `$` no fim. Número que o serviço gera a cada `POST` entra aqui: sem a regra, o serviço novo reprova por ter criado o registro seguinte. O `caso` da regra pega só os casos em que o valor muda, porque nos outros ela esconderia uma troca. Exemplos em [references/casos.md](references/casos.md). Se você não sabe explicar por que o valor muda, ele não é ruído: o ambiente está instável, e isso precisa ser resolvido antes.

9. **Grave as chamadas a outros sistemas**, se o serviço faz alguma: [references/espiao.md](references/espiao.md).

10. **Faça a reprise.** Reinicie o serviço antigo, volte o banco de teste ao estado da gravação e compare o antigo com a própria gravação. Se há espião, suba-o de novo com `--repetir` no lugar do `--destino` e passe o mesmo `--espiao`, para o outro sistema responder o que respondeu na gravação:

    ```
    java openspec/changes/migrar-java25/ferramentas/Contrato.java comparar --base URL --reprise
    ```

    O que der diferente aqui não é mudança da migração: é um caso que não serve de prova. Ajuste o caso, ou escreva a regra de ruído, grave de novo e repita. Sem este passo, o alarme falso aparece só no fim, na mão de quem implementa.

11. **Confira a cobertura:**

    ```
    java openspec/changes/migrar-java25/ferramentas/Contrato.java cobertura
    ```

    Se a pessoa tiver o log de acesso de produção, use `--log ARQUIVO`. A ferramenta mostra só totais e aponta rota ou status que ninguém gravou. Não copie o log para o repositório.

12. **Faça commit** de `contrato/`. A partir daqui, ninguém edita as gravações.

## Armadilhas

- **Nunca escreva uma resposta à mão** nem deduza a resposta pelo código. Uma gravação inventada aprova uma migração errada.
- **Nunca grave contra o serviço novo.** Se a comparação reprova, quem muda é o serviço novo.
- **A primeira chamada boa da rota é a que gera as variações.** Escolha a que usa mais campos.
- **`repetir` em `POST`, `PUT` e `DELETE`:** o rascunho vem com `false`. Leia o código. Se a chamada só calcula ou consulta, como uma simulação, troque para `true` antes de gerar as variações: só assim ela é comparada com o serviço antigo ao vivo e entra nas chamadas ao mesmo tempo. Se ela grava dado, deixe `false`. Se um caso depende de outro, guarde o valor com `guarda`.
- **Senha e token** nunca vão para arquivo nem para o chat. Token entra por `${env:NOME}`, e usuário com senha por `${basico:USUARIO:VARIAVEL}`. A ferramenta recusa `Authorization` escrito no arquivo e qualquer arquivo com o valor de uma dessas variáveis.
- **Horário e idioma da máquina** mudam a resposta. Suba o serviço antigo com o mesmo `TZ`, o mesmo idioma e a mesma codificação da produção, e anote em `## Ambiente da gravação`, no `design.md`.

## Pronto quando

- `cobertura` termina com código 0, e `sugerir --faltam` também.
- `java openspec/changes/migrar-java25/ferramentas/Contrato.java conferir` diz que a linha de base está íntegra.
- Nenhum `PREENCHER` sobrou em `contrato/casos.json`.
- A reprise terminou sem diferença.
- Tudo está em commit.
