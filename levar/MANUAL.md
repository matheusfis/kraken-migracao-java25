# Levar o Kraken para outro repositório, com os mesmos commits

O script serve nos dois casos, e descobre sozinho qual é o seu:

| O seu repositório | O que o script faz |
|---|---|
| Está vazio | Cria os 73 commits do Kraken na `main`, na mesma ordem e com as mesmas mensagens |
| Tem só commits seus | Cria os 73 na branch `kraken`, por cima dos seus. Falta abrir o pull request |
| Já tem o Kraken, em qualquer versão | Leva só os commits que faltam, na branch `kraken-atualizacao`. Falta abrir o pull request |
| Tem um envio anterior ainda sem juntar, na branch `kraken` ou `kraken-atualizacao` | Acrescenta nela só os commits que faltam. Se o pull request já está aberto, ele se atualiza sozinho |

## Passo a passo

1. Descompacte `kraken-commits.zip` e abra o terminal na pasta. No Windows, use o **Git Bash**.
2. Confira quem vai assinar os commits: `git config --global user.name` e `git config --global user.email`. Para corrigir, acrescente o valor certo no fim.
3. Rode, com o endereço do seu repositório:

   ```
   bash refazer-commits.sh https://github.com/SUA-ORG/SEU-REPO.git
   ```

4. No fim, ele pergunta se pode enviar. Responda `s`. Antes disso, nada sai da sua máquina.

## Bom saber

- **Autor e data:** os commits saem só com o seu nome e a data de hoje, sem coautor.
- **Pasta `.github`:** nenhum commit mexe nela, porque há organizações que recusam.
- **Arquivos que saem:** a atualização tira `laboratorio/` e `evals/`, se estiverem lá. Eles continuam no histórico.
- **Arquivo do Kraken que você mudou lá:** ele junta a sua mudança com a nova. Quando não dá, fica a versão nova, e o arquivo aparece em uma lista para você refazer a mudança.
- **Para manter os commits separados,** não junte o pull request com "squash".
- **Deu erro, ou o envio foi recusado:** rode de novo o mesmo comando. A pasta `kraken-novo` da tentativa anterior é renomeada.
