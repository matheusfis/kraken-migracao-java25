#!/usr/bin/env bash
# Refaz os commits do Kraken, na mesma ordem, em um repositório seu.
# Se o repositório já tem o Kraken, leva só os commits que faltam.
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

ORIGEM=refs/kraken/origem
MAPA="$PWD/.git/kraken-mapa"; : > "$MAPA"
export GIT_INDEX_FILE="$PWD/.git/kraken-index"
TMP="$PWD/.git/kraken-tmp"; mkdir -p "$TMP"

# Grava um commit só com o seu nome: sem coautor e sem o link da conversa. Uso: gravar COMMIT_ANTIGO ARVORE [-p PAI]...
gravar() {
  local antigo=$1 arvore=$2; shift 2
  git log -1 --format=%B "$antigo" | sed -e '/^[Cc]o-[Aa]uthored-[Bb]y:/d' -e '/^Claude-Session:/d' | git stripspace | git commit-tree "$arvore" "$@"
}
arquivos() { git -c core.quotepath=false ls-tree -r "$1"; }
tem_kraken() { git cat-file -e "$1:agents/kraken-especificador.agent.md" 2> /dev/null; }

# Acha a versão do Kraken que está em um commit do seu repositório: a mais parecida. Preenche VERSAO, e MENOR com os arquivos diferentes.
achar_versao() {
  local c d i melhor=""
  arquivos "$1" > "$TMP/la"; VERSAO=""; MENOR=0
  for c in $(git rev-list --topo-order $ORIGEM); do
    # Quantos arquivos estão diferentes, e quantos iguais.
    read -r d i < <(arquivos "$c" | awk -F '\t' 'NR == FNR { a[$2] = $1; next } a[$2] != $1 { n++; next } { i++ } END { print n + 0, i + 0 }' "$TMP/la" -)
    if [ -z "$melhor" ] || [ $((i - d)) -gt "$melhor" ]; then melhor=$((i - d)); MENOR=$d; VERSAO=$c; fi
    [ "$d" -gt 0 ] || break
  done
}

BASE=""; BRANCH=main; DESTE=""; MEXIDOS=""
if [ -n "$REMOTO" ]; then
  BASE=$(git rev-parse --verify -q HEAD) || erro "o repositório tem branches, mas não tem branch padrão"
  BRANCH=kraken
  if tem_kraken "$BASE"; then
    echo "Procurando a versão do Kraken que está lá"
    DESTE="na branch padrão"; BRANCH=kraken-atualizacao; achar_versao "$BASE"
    # Uma atualização que ainda não foi juntada recebe o commit novo, no mesmo pull request.
    ABERTA=$(echo "$REMOTO" | sed -n 's#.*refs/heads/\(kraken-atualizacao[-0-9]*\)$#\1#p' | sort | tail -1)
    if [ -n "$ABERTA" ]; then
      BRANCH="kraken-atualizacao-$(date +%Y%m%d-%H%M%S)"
      PADRAO=$VERSAO; PMENOR=$MENOR; PONTA=$(git rev-parse "refs/remotes/origin/$ABERTA")
      if tem_kraken "$PONTA"; then achar_versao "$PONTA"; else VERSAO=$PADRAO; fi
      if [ "$VERSAO" != "$PADRAO" ] && git merge-base --is-ancestor "$PADRAO" "$VERSAO"; then
        BASE=$PONTA; BRANCH=$ABERTA; DESTE="na branch $ABERTA, ainda sem juntar"
      else VERSAO=$PADRAO; MENOR=$PMENOR; fi
    fi
  elif echo "$REMOTO" | grep -q "refs/heads/kraken$"; then
    BASE=$(git rev-parse refs/remotes/origin/kraken)
    tem_kraken "$BASE" || erro "o repositório já tem uma branch chamada kraken, e ela não tem o Kraken"
    echo "Procurando a versão do Kraken que está lá"
    DESTE="na branch kraken, ainda sem juntar"; achar_versao "$BASE"
  fi
fi

if [ -n "$DESTE" ]; then
  # Já tem o Kraken: leva só o que veio depois da versão que está lá.
  echo "O repositório já tem o Kraken, $DESTE, na versão \"$(git log -1 --format=%s "$VERSAO")\"."
  [ "$MENOR" = 0 ] || echo "Lá, $MENOR arquivos do Kraken estão diferentes dessa versão. As mudanças de vocês ficam, onde der."
  LISTA=$(git rev-list --reverse --first-parent "$VERSAO..$ORIGEM")
  if [ -z "$LISTA" ]; then echo "É a versão mais nova. Não há nada para levar."; exit 0; fi
  TOTAL=$(echo "$LISTA" | wc -l | tr -d ' '); N=0; NOVO=$BASE; ANTES=$VERSAO
  for ANTIGO in $LISTA; do
    N=$((N + 1))
    rm -f "$GIT_INDEX_FILE"; git read-tree "$NOVO"
    arquivos "$NOVO" > "$TMP/la"
    # Uma linha por arquivo que mudou de uma versão para a outra: modo, conteúdo antigo, conteúdo novo e nome.
    git -c core.quotepath=false diff-tree -r --no-renames "$ANTES" "$ANTIGO" | sed -e 's/^:[0-9]* //' | awk -F '\t' '{ split($1, c, " "); print c[1] "\t" c[2] "\t" c[3] "\t" $2 }' > "$TMP/mudou"
    # Quem lá está como o Kraken deixou recebe a versão nova direto. O resto vai um por um.
    awk -F '\t' -v resto="$TMP/resto" 'BEGIN { printf "" > resto } NR == FNR { split($1, c, " "); a[$2] = c[3]; next }
      { la = a[$4]; if (la == "" || la == $2 || la == $3) { if ($1 != "000000" || la != "") print $1 " " $3 "\t" $4 } else print > resto }' "$TMP/la" "$TMP/mudou" | git update-index --index-info
    while IFS=$'\t' read -r MODO VELHO QUER ARQ; do
      if [ "$MODO" = 000000 ]; then MEXIDOS="$MEXIDOS
  $ARQ: saiu do Kraken, mas ficou, porque vocês mudaram"; continue; fi
      git cat-file blob "$(git rev-parse "$NOVO:$ARQ")" > "$TMP/meu"; git cat-file blob "$QUER" > "$TMP/novo"
      if [ -n "${VELHO//0/}" ]; then git cat-file blob "$VELHO" > "$TMP/velho"; else : > "$TMP/velho"; fi
      if git merge-file -q "$TMP/meu" "$TMP/velho" "$TMP/novo" 2> /dev/null; then
        git update-index --add --cacheinfo "$MODO,$(git hash-object -w --no-filters "$TMP/meu"),$ARQ"; MEXIDOS="$MEXIDOS
  $ARQ: juntei a mudança de vocês com a nova"
      else
        git update-index --add --cacheinfo "$MODO,$QUER,$ARQ"; MEXIDOS="$MEXIDOS
  $ARQ: ficou a versão nova. A mudança de vocês está no histórico e precisa ser refeita"
      fi
    done < "$TMP/resto"
    NOVO=$(gravar "$ANTIGO" "$(git write-tree)" -p "$NOVO"); ANTES=$ANTIGO
    printf '[%s/%s] %s\n' "$N" "$TOTAL" "$(git log -1 --format=%s "$NOVO")"
  done
else
  [ -z "$BASE" ] || echo "O repositório já tem commits. Os do Kraken vão para a branch kraken, por cima deles."
  TOTAL=$(git rev-list --count $ORIGEM); N=0; NOVO=""
  for ANTIGO in $(git rev-list --reverse --topo-order $ORIGEM); do
    N=$((N + 1))
    # O conteúdo deste commit, por cima do que o seu repositório já tinha.
    rm -f "$GIT_INDEX_FILE"
    if [ -n "$BASE" ]; then git read-tree "$BASE"; else git read-tree --empty; fi
    git ls-tree -r -z "$ANTIGO" | git update-index -z --replace --index-info
    PAIS=()
    for P in $(git log -1 --format=%P "$ANTIGO"); do PAIS+=(-p "$(awk -v p="$P" '$1 == p { print $2 }' "$MAPA")"); done
    [ ${#PAIS[@]} -eq 0 ] && [ -n "$BASE" ] && PAIS=(-p "$BASE")
    NOVO=$(gravar "$ANTIGO" "$(git write-tree)" ${PAIS[@]+"${PAIS[@]}"})
    echo "$ANTIGO $NOVO" >> "$MAPA"
    printf '[%s/%s] %s\n' "$N" "$TOTAL" "$(git log -1 --format=%s "$NOVO")"
  done
fi
unset GIT_INDEX_FILE

if [ -z "$BASE" ]; then
  [ "$(git rev-parse "$NOVO^{tree}")" = "$(git rev-parse 'refs/kraken/origem^{tree}')" ] || erro "o conteúdo final não bateu com o original. Nada foi enviado"
fi
git update-ref "refs/heads/$BRANCH" "$NOVO"
git symbolic-ref HEAD "refs/heads/$BRANCH"
git reset -q --hard
git update-ref -d refs/kraken/origem
rm -rf "$TMP"
[ -z "$MEXIDOS" ] || printf '\nArquivos que vocês tinham mudado:%s\n' "$MEXIDOS"

echo; echo "Commits prontos: $TOTAL. Estão em $PASTA, na branch $BRANCH, como $NOME <$EMAIL>."
printf 'Enviar para %s? [s/N] ' "$URL"; read -r R || R=n
case "$R" in
  s|S|sim) git push -u origin "$BRANCH" || erro "o GitHub recusou o envio, e nada foi gravado lá. O motivo está nas linhas acima"
     echo "Enviado."; [ "$BRANCH" = main ] || echo "Falta juntar: abra um pull request da branch $BRANCH, se ainda não houver um." ;;
  *) echo "Nada foi enviado. Para enviar depois: cd \"$PASTA\" && git push -u origin $BRANCH" ;;
esac
