#!/bin/bash
# sessao.sh PASTA REPOSITORIO COPILOT_HOME MODELO AGENTE|- PEDIDO [opções]: uma sessão do Copilot CLI. Quem chama é o abrir.sh.
# Sem COPILOT_GITHUB_TOKEN, o Copilot CLI fala com a ponte, e outro programa faz o papel do modelo. Com ele, usa o modelo do GitHub Copilot.
{   # as chaves fazem o bash ler o arquivo inteiro antes de começar: mudar este script no meio de uma sessão não a estraga
. "$(dirname "$0")/comum.sh"; D=$1 REPO=$2 CH=$3 MODELO=$4 AG=$5 PED=$6; shift 6
A=(); [ "$AG" != "-" ] && A=(--agent "$AG"); mapfile -t AMB < "$D/ambiente"
if [ -n "$COPILOT_GITHUB_TOKEN" ]; then
  AMB+=(COPILOT_GITHUB_TOKEN="$COPILOT_GITHUB_TOKEN"); for v in HTTPS_PROXY HTTP_PROXY NO_PROXY NODE_EXTRA_CA_CERTS; do [ -n "${!v}" ] && AMB+=("$v=${!v}"); done
else
  PORTA=$((20000 + RANDOM % 20000)); MODELO=$MODELO python3 "$AQUI/ponte.py" $PORTA "$D" > "$D/ponte.log" 2>&1 & M=$!
  espera "http://127.0.0.1:$PORTA/v1/models" 40; AMB+=(COPILOT_OFFLINE=true COPILOT_PROVIDER_BASE_URL=http://127.0.0.1:$PORTA/v1 COPILOT_PROVIDER_API_KEY=x)
fi
cd "$REPO" || exit 1; date -u +%FT%TZ > "$D/inicio.txt"
# As pastas liberadas são só as da rodada, dos JDKs, do Liberty e das dependências do Maven. A trava dos agentes precisa valer, e por isso nada de --allow-all-paths.
env -i HOME="$LAB/casa" LANG=C.UTF-8 LC_ALL=C.UTF-8 TERM=dumb USER=dev PATH="$J25/bin:$(dirname "$(command -v mvn)"):$(dirname "$(command -v node)"):/usr/local/bin:/usr/bin:/bin" "${AMB[@]}" \
  COPILOT_HOME="$CH" COPILOT_AUTO_UPDATE=false COPILOT_MODEL="$MODELO" \
  timeout "${LIMITE:-14400}" "$COPILOT" "${A[@]}" -p "$PED" --allow-all-tools --allow-all-urls --add-dir "$(dirname "$REPO")" --add-dir "$LAB/jdk" --add-dir "$LAB/liberty" --add-dir "$HOME/.m2" --no-color --deny-tool='shell(git push)' \
  --excluded-tools=task,run_dynamic_workflow,dynamic_workflows_manage,session_store_sql,read_agent,list_agents,write_agent,fetch_copilot_cli_documentation,sql,update_todo "$@" > "$D/cli.log" 2>&1
echo "codigo $?" > "$D/fim.txt"; date -u +%FT%TZ > "$D/final.txt"; sleep 1; [ -n "$M" ] && kill "$M" 2>/dev/null; exit
}
