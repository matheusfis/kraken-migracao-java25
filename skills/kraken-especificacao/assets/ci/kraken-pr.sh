#!/usr/bin/env sh
# Kraken: conferencia de cada pull request no CI.
#
# Roda as ferramentas da branch de referencia (a main), e nao as do pull request. Na maquina do agente tudo pode ser
# forjado, inclusive a copia das ferramentas dentro da mudanca. Aqui vale a copia que uma pessoa aprovou e juntou.
#
# Quatro momentos, pelo que a referencia e o pull request tem:
#   1. pull request da especificacao: so o pull request tem a mudanca. Confere o formato.
#   2. pull request da implementacao: a referencia tem a mudanca aprovada. Roda o pronto e, com KRAKEN_BASE, o fim.
#   3. pull request do guardar: a mudanca saiu do lugar e foi para o archive. Ela precisa estar igual a da referencia.
#   4. depois do guardar: a mudanca guardada nao muda mais. Com KRAKEN_BASE, a comparacao vira teste de regressao.
#
# Variaveis:
#   KRAKEN_REFERENCIA  branch em que a especificacao foi aprovada (padrao: main)
#   KRAKEN_PASTA       pasta da mudanca (padrao: openspec/changes/migrar-java25)
#   KRAKEN_BASE        endereco do servico novo ja no ar, em teste. Com ela, roda tambem a comparacao
#   KRAKEN_ESPIAO      enderecos dos espioes com --repetir, separados por virgula, quando ha saidas gravadas
#
# Codigo de saida: 0 tudo certo, 1 falta alguma coisa, 2 erro de uso.
set -eu

REF="${KRAKEN_REFERENCIA:-main}"
PASTA="${KRAKEN_PASTA:-openspec/changes/migrar-java25}"
NOME="$(basename "$PASTA")"
ARQUIVO="$(dirname "$PASTA")/archive"

git fetch --no-tags --quiet origin "+refs/heads/$REF:refs/remotes/origin/$REF"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

na_referencia() {
    git cat-file -e "origin/$REF:$1" 2>/dev/null
}

# Copia as ferramentas que estao na referencia, na pasta $1, para fora do repositorio.
ferramentas_da_referencia() {
    for f in Espec Contrato Inventario; do
        if na_referencia "$1/$f.java"; then
            git show "origin/$REF:$1/$f.java" > "$TMP/$f.java"
        fi
    done
    echo "Ferramentas de origin/$REF, em $1."
}

# A comparacao como teste de regressao, contra a mudanca guardada em $1.
regressao() {
    if [ -z "${KRAKEN_BASE:-}" ]; then
        echo "AVISO: sem KRAKEN_BASE, a comparacao de regressao nao rodou."
        return 0
    fi
    if [ -n "${KRAKEN_ESPIAO:-}" ]; then
        java "$TMP/Contrato.java" comparar --pasta "$1" --base "$KRAKEN_BASE" --espiao "$KRAKEN_ESPIAO"
    else
        java "$TMP/Contrato.java" comparar --pasta "$1" --base "$KRAKEN_BASE"
    fi
    for s in "$1"/contrato/saidas*.json; do
        [ -e "$s" ] || continue
        if [ -z "${KRAKEN_ESPIAO:-}" ]; then
            echo "FALTA: ha chamadas a outro sistema gravadas em $s. Rode de novo com KRAKEN_ESPIAO."
            exit 1
        fi
        n="$(basename "$s" .json)"
        n="${n#saidas}"
        n="${n#-}"
        if [ -n "$n" ]; then
            java "$TMP/Contrato.java" comparar-saidas --pasta "$1" --nome "$n"
        else
            java "$TMP/Contrato.java" comparar-saidas --pasta "$1"
        fi
    done
}

GUARDADA_REF="$(git ls-tree -d --name-only "origin/$REF" "$ARQUIVO/" 2>/dev/null | grep -e "/[0-9-]*-$NOME\$" | sort | tail -n 1 || true)"
GUARDADA_PR="$(git ls-tree -d --name-only HEAD "$ARQUIVO/" 2>/dev/null | grep -e "/[0-9-]*-$NOME\$" | sort | tail -n 1 || true)"

if na_referencia "$PASTA/ferramentas/Espec.java" && [ -d "$PASTA" ]; then
    # 2. Pull request da implementacao: a especificacao aprovada ja esta na referencia.
    ferramentas_da_referencia "$PASTA/ferramentas"
    java "$TMP/Espec.java" pronto --pasta "$PASTA" --referencia "origin/$REF"
    if [ -n "${KRAKEN_BASE:-}" ]; then
        if [ -n "${KRAKEN_ESPIAO:-}" ]; then
            java "$TMP/Espec.java" fim --pasta "$PASTA" --referencia "origin/$REF" --base "$KRAKEN_BASE" --espiao "$KRAKEN_ESPIAO"
        else
            java "$TMP/Espec.java" fim --pasta "$PASTA" --referencia "origin/$REF" --base "$KRAKEN_BASE"
        fi
    else
        echo "AVISO: sem KRAKEN_BASE, o fim nao rodou. Quem revisa confere o relatorios/comparacao.md do pull request."
    fi
elif na_referencia "$PASTA/ferramentas/Espec.java"; then
    # 3. Pull request do guardar: o guardar so move a pasta. Arvores iguais no git querem dizer arquivos iguais.
    if [ -z "$GUARDADA_PR" ]; then
        echo "FALTA: $PASTA saiu do pull request, e $ARQUIVO nao tem a mudanca guardada. Use o comando guardar, que so move a pasta."
        exit 1
    fi
    if [ "$(git rev-parse "origin/$REF:$PASTA")" != "$(git rev-parse "HEAD:$GUARDADA_PR")" ]; then
        echo "FALTA: $GUARDADA_PR esta diferente de $PASTA em origin/$REF. O guardar so move a pasta. Atualize a branch com origin/$REF e rode o guardar de novo."
        exit 1
    fi
    echo "Mudanca guardada em $GUARDADA_PR, igual a aprovada em origin/$REF."
    ferramentas_da_referencia "$PASTA/ferramentas"
    regressao "$GUARDADA_PR"
elif [ -n "$GUARDADA_REF" ]; then
    # 4. Depois do guardar: a linha de base guardada vale como esta na referencia.
    if ! git diff --quiet "origin/$REF" HEAD -- "$GUARDADA_REF"; then
        echo "FALTA: o pull request muda $GUARDADA_REF, a linha de base guardada. Ela nao muda depois do guardar. Mudanca de comportamento combinada vai em uma mudanca nova."
        git diff --stat "origin/$REF" HEAD -- "$GUARDADA_REF"
        exit 1
    fi
    echo "Mudanca guardada em $GUARDADA_REF, sem alteracao neste pull request."
    ferramentas_da_referencia "$GUARDADA_REF/ferramentas"
    regressao "$GUARDADA_REF"
elif [ -d "$PASTA" ]; then
    # 1. Pull request da especificacao: ainda nao ha copia aprovada. Confere o formato; quem aprova e a pessoa, no terminal.
    echo "A referencia origin/$REF ainda nao tem $PASTA. Conferindo a especificacao do pull request."
    java "$PASTA/ferramentas/Espec.java" conferir --pasta "$PASTA"
    echo "AVISO: as ferramentas deste pull request vieram dele mesmo. Quem revisa confere que $PASTA/ferramentas/ e igual a skill kraken-especificacao."
else
    echo "Nenhuma mudanca $NOME em $PASTA nem em $ARQUIVO. Nada a conferir."
fi
