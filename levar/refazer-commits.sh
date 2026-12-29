#!/usr/bin/env bash
# Refaz os commits do Kraken, na mesma ordem, em um repositório seu.
# Uso: ./refazer-commits.sh URL_DO_REPOSITORIO
# Autor: só o seu nome e e-mail do git, sem coautor. Data: a de agora. Nunca usa push forçado.
set -euo pipefail
AQUI=$(cd "$(dirname "$0")" && pwd)
PACOTE="$AQUI/kraken.bundle"
URL=${1:-}
PASTA="$PWD/kraken-novo"
erro() { echo "ERRO: $*" >&2; exit 1; }

[ -n "$URL" ] || erro "passe o endereço do repositório: ./refazer-commits.sh https://github.com/SUA-ORG/SEU-REPO.git"
command -v git > /dev/null || erro "o git não está instalado"
[ -f "$PACOTE" ] || erro "não achei kraken.bundle ao lado do script"
NOME=$(git config user.name || true); EMAIL=$(git config user.email || true)
[ -n "$NOME" ] && [ -n "$EMAIL" ] || erro "configure antes: git config --global user.name \"Seu Nome\" e git config --global user.email voce@empresa.com"

echo "Conferindo o acesso a $URL"
# Sobra de uma tentativa anterior: sai do caminho, sem apagar.
if [ -e "$PASTA" ]; then
  VELHA="$PASTA-antigo-$(date +%Y%m%d-%H%M%S)"
  mv "$PASTA" "$VELHA" || erro "não consegui renomear $PASTA. Feche o que estiver usando essa pasta e rode de novo"
  echo "A pasta da tentativa anterior agora é $VELHA"
fi
REMOTO=$(git ls-remote --heads "$URL") || erro "não consegui abrir o repositório. Confira o endereço e o login"

git -c core.longpaths=true -c core.autocrlf=false clone -q "$URL" "$PASTA" 2> /dev/null || erro "o git clone falhou"
cd "$PASTA"
git config core.longpaths true
git config core.autocrlf false
git config user.name "$NOME"; git config user.email "$EMAIL"
git fetch -q "$PACOTE" main:refs/kraken/origem
# Há organizações que recusam qualquer commit que mexa em .github, então nenhum pode mexer.
[ -z "$(git log --format= --name-only refs/kraken/origem -- .github)" ] || erro "o pacote tem commit que mexe em .github. Use o .zip mais novo"

BASE=""; BRANCH=main
if [ -n "$REMOTO" ]; then
  BASE=$(git rev-parse --verify -q HEAD) || erro "o repositório tem branches, mas não tem branch padrão"
  BRANCH=kraken
  echo "$REMOTO" | grep -q "refs/heads/kraken$" && erro "o repositório já tem uma branch chamada kraken"
  echo "O repositório já tem commits. Os do Kraken vão para a branch kraken, por cima deles."
fi

MAPA="$PWD/.git/kraken-mapa"; : > "$MAPA"
export GIT_INDEX_FILE="$PWD/.git/kraken-index"
TOTAL=$(git rev-list --count refs/kraken/origem); N=0; NOVO=""
for ANTIGO in $(git rev-list --reverse --topo-order refs/kraken/origem); do
  N=$((N + 1))
  # O conteúdo deste commit, por cima do que o seu repositório já tinha.
  rm -f "$GIT_INDEX_FILE"
  if [ -n "$BASE" ]; then git read-tree "$BASE"; else git read-tree --empty; fi
  git ls-tree -r -z "$ANTIGO" | git update-index -z --replace --index-info
  ARVORE=$(git write-tree)
  PAIS=()
  for P in $(git log -1 --format=%P "$ANTIGO"); do PAIS+=(-p "$(awk -v p="$P" '$1 == p { print $2 }' "$MAPA")"); done
  [ ${#PAIS[@]} -eq 0 ] && [ -n "$BASE" ] && PAIS=(-p "$BASE")
  # O commit sai só com o seu nome: sem coautor e sem o link da conversa.
  NOVO=$(git log -1 --format=%B "$ANTIGO" | sed -e '/^[Cc]o-[Aa]uthored-[Bb]y:/d' -e '/^Claude-Session:/d' | git stripspace | git commit-tree "$ARVORE" ${PAIS[@]+"${PAIS[@]}"})
  echo "$ANTIGO $NOVO" >> "$MAPA"
  printf '[%s/%s] %s\n' "$N" "$TOTAL" "$(git log -1 --format=%s "$NOVO")"
done
unset GIT_INDEX_FILE

if [ -z "$BASE" ]; then
  [ "$(git rev-parse "$NOVO^{tree}")" = "$(git rev-parse 'refs/kraken/origem^{tree}')" ] || erro "o conteúdo final não bateu com o original. Nada foi enviado"
fi
git update-ref "refs/heads/$BRANCH" "$NOVO"
git symbolic-ref HEAD "refs/heads/$BRANCH"
git reset -q --hard
git update-ref -d refs/kraken/origem

echo; echo "$TOTAL commits prontos em $PASTA, na branch $BRANCH, como $NOME <$EMAIL>."
printf 'Enviar para %s? [s/N] ' "$URL"; read -r R || R=n
case "$R" in
  s|S|sim) git push -u origin "$BRANCH" || erro "o GitHub recusou o envio, e nada foi gravado lá. O motivo está nas linhas acima"
     echo "Enviado."; [ "$BRANCH" = kraken ] && echo "Abra um pull request da branch kraken." || true ;;
  *) echo "Nada foi enviado. Para enviar depois: cd \"$PASTA\" && git push -u origin $BRANCH" ;;
esac
