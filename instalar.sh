#!/usr/bin/env bash
# Instala o Kraken no GitHub Copilot CLI. Linux, macOS e Git Bash no Windows.
#   bash instalar.sh             confere as premissas e instala. Rodar de novo atualiza
#   bash instalar.sh --conferir  só confere, sem mudar nada
#   bash instalar.sh --remover   tira o Kraken
#   bash instalar.sh --forcar    instala mesmo faltando uma premissa
set -euo pipefail
AQUI=$(cd "$(dirname "$0")" && pwd)
MODO=instalar; FORCAR=nao
for a in "$@"; do
  case "$a" in
    --conferir) MODO=conferir ;;
    --remover) MODO=remover ;;
    --forcar) FORCAR=sim ;;
    -h|--help|--ajuda) sed -n '2,6s/^# //p' "$0"; exit 0 ;;
    *) echo "Não conheço a opção $a. Veja: bash instalar.sh --ajuda" >&2; exit 2 ;;
  esac
done
[ -d "$AQUI/agents" ] && [ -d "$AQUI/skills" ] || { echo "ERRO: rode o script de dentro da pasta do Kraken, com agents/ e skills/ ao lado dele." >&2; exit 2; }

# No Git Bash, o HOME pode ser uma pasta de rede. O Copilot CLI usa a pasta do usuário do Windows.
CASA=$HOME
if [ -n "${USERPROFILE:-}" ] && command -v cygpath > /dev/null 2>&1; then CASA=$(cygpath -u "$USERPROFILE"); fi
DESTINO=${COPILOT_HOME:-$CASA/.copilot}
LISTA="$DESTINO/kraken-instalado.txt"

FALTAS=0
certo() { echo "  [ok]    $*"; }
aviso() { echo "  [aviso] $*"; }
falta() { echo "  [FALTA] $*"; FALTAS=$((FALTAS + 1)); }
tem() { command -v "$1" > /dev/null 2>&1; }

premissas() {
  echo "Premissas"
  if tem copilot; then certo "GitHub Copilot CLI"; else falta "GitHub Copilot CLI. Instale e abra uma vez para entrar com a sua conta"; fi
  local v=0
  if tem java; then
    v=$(java -version 2>&1 | sed -n 's/.*version "\([0-9][0-9._]*\).*/\1/p' | head -1 | sed 's/^1\.//; s/[._].*//')
    v=${v:-0}
  fi
  if [ "$v" -lt 17 ]; then falta "JDK 17 ou mais novo no PATH. Sem ele, a trava recusa toda edição dos agentes (o java de agora: $([ "$v" = 0 ] && echo nenhum || echo "$v"))"
  elif ! java --list-modules 2> /dev/null | grep -q '^jdk\.compiler'; then falta "JDK completo: o java $v do PATH é só para rodar (JRE), e as ferramentas precisam compilar"
  else certo "JDK $v"; fi
  if tem git; then certo "Git"; else falta "Git"; fi
  if tem mvn; then certo "Maven"; else aviso "Maven não está no PATH. Ele compila o serviço novo e consulta as libs da empresa"; fi
  [ "$v" -ge 17 ] && [ "$v" -lt 25 ] && aviso "O serviço novo compila com o JDK 25. Tenha um na máquina"
  return 0
}

# O que o Kraken pôs ou vai pôr no Copilot. A lista antiga serve para tirar o que saiu do pacote.
nossos() {
  { (cd "$AQUI" && ls -d agents/kraken-*.agent.md skills/kraken-*); [ -f "$LISTA" ] && tr -d '\r' < "$LISTA"; true; } |
    grep -E '^(agents/kraken-[a-z0-9-]+\.agent\.md|skills/kraken-[a-z0-9-]+)$' | sort -u
}

tirar() { nossos | while IFS= read -r x; do rm -rf "${DESTINO:?}/$x"; done; rm -f "$LISTA"; }

conferir() {
  echo "Instalação em $DESTINO"
  local ruins=0 x
  for x in $(cd "$AQUI" && ls -d agents/kraken-*.agent.md skills/kraken-*); do
    diff -rq "$AQUI/$x" "$DESTINO/$x" > /dev/null 2>&1 || { falta "$x não está igual ao desta pasta"; ruins=1; }
  done
  [ $ruins = 1 ] && return 0
  certo "3 agentes e $(ls -d "$AQUI"/skills/kraken-* | wc -l | tr -d ' ') skills"
  tem copilot || return 0
  local s
  s=$(copilot skill list < /dev/null 2>&1 || true)
  if echo "$s" | grep -qi "failed to load"; then falta "o Copilot CLI não carregou alguma skill. Rode: copilot skill list"
  elif echo "$s" | grep -q "kraken-especificacao"; then certo "O Copilot CLI enxerga as skills"
  else aviso "Não consegui confirmar pelo Copilot CLI. Rode: copilot skill list"; fi
  if copilot plugin list < /dev/null 2>&1 | grep -q "kraken@kraken.*(enabled)"; then aviso "O Kraken também está como plugin. Tire um dos dois: copilot plugin uninstall kraken"; fi
}

if [ $MODO = remover ]; then tirar; echo "Kraken removido de $DESTINO. O resto do Copilot não mudou."; exit 0; fi

premissas
if [ $MODO = conferir ]; then conferir; [ $FALTAS = 0 ] || exit 1; exit 0; fi
if [ $FALTAS -gt 0 ] && [ $FORCAR = nao ]; then
  echo; echo "Nada foi instalado. Resolva o que está como FALTA, abra um terminal novo e rode de novo."; exit 1
fi
FALTAS=0

NOVO="$DESTINO/.kraken-novo"
mkdir -p "$DESTINO/agents" "$DESTINO/skills"
rm -rf "$NOVO"; mkdir -p "$NOVO"
trap 'rm -rf "$NOVO"' EXIT
cp -R "$AQUI/agents" "$AQUI/skills" "$NOVO/"
tirar
for x in $(cd "$AQUI" && ls -d agents/kraken-*.agent.md skills/kraken-*); do mv "$NOVO/$x" "$DESTINO/$x"; echo "$x" >> "$LISTA"; done
conferir
[ $FALTAS = 0 ] || { echo "A instalação não ficou completa."; exit 1; }
echo
echo "Pronto. Na pasta do serviço que vai migrar, rode:"
echo "  copilot --agent kraken-especificador"
