# Levar o Kraken para outro repositório, com os mesmos commits

O script cria os 69 commits do Kraken, na mesma ordem e com as mesmas mensagens. Ele não precisa de acesso ao repositório original: o histórico está em `kraken.bundle`.

## Passo a passo

1. Crie um repositório **privado e vazio** na sua organização, sem README, sem `.gitignore` e sem licença.
2. Descompacte `kraken-commits.zip` e abra o terminal na pasta. No Windows, use o **Git Bash**.
3. Confira quem vai assinar os commits:

   ```
   git config --global user.name
   git config --global user.email
   ```

   Se vier vazio ou errado, acrescente o valor certo: `git config --global user.email voce@empresa.com`.
4. Rode, com o endereço do seu repositório:

   ```
   bash refazer-commits.sh https://github.com/SUA-ORG/SEU-REPO.git
   ```

5. No fim, ele pergunta se pode enviar. Responda `s`. Antes disso, nada sai da sua máquina.

Os arquivos ficam na pasta `kraken-novo`, criada onde você rodou o comando.

## Bom saber

- **Autor e data:** os commits saem só com o seu nome e a data de hoje. O script tira das mensagens a linha de coautor (`Co-Authored-By`) e o link da conversa.
- **Repositório que já tem commits:** o script não apaga nada. Ele põe os commits na branch `kraken`, e você abre um pull request. Se os dois tiverem um arquivo com o mesmo nome, como o README, fica o do Kraken. Para manter os 69 commits, não junte com "squash".
- **Pasta `.github`:** nenhum commit mexe nela, porque há organizações que recusam. Se o seu repositório já tiver uma, ela fica como está.
- **Deu erro no meio, ou o envio foi recusado:** rode de novo o mesmo comando. A pasta `kraken-novo` da tentativa anterior é renomeada, e não atrapalha.
- **A `main` é protegida:** dentro de `kraken-novo`, rode `git push origin main:kraken` e fale com quem administra o repositório.
