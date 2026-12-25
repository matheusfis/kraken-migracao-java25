#!/bin/bash
# Sobe este servico no Liberty da maquina, com dados de teste. Uso: teste/subir-antigo.sh subir|parar
# LIBERTY_HOME: pasta wlp do WebSphere Liberty 17.0.0.2. JAVA8_HOME: JDK 8.
# PORTA (padrao 9080) e FERIADOS_URL (padrao http://localhost:9100) podem ser trocadas na chamada.
set -e
cd "$(dirname "$0")/.."
: "${LIBERTY_HOME:?informe LIBERTY_HOME}" "${JAVA8_HOME:?informe JAVA8_HOME}"
NOME=agenda-${PORTA:-9080}
S="$LIBERTY_HOME/usr/servers/$NOME"
export JAVA_HOME="$JAVA8_HOME"
if [ "$1" = parar ]; then exec "$LIBERTY_HOME/bin/server" stop "$NOME"; fi
[ -f target/agenda-salas.war ] || { echo "rode antes: JAVA_HOME=\$JAVA8_HOME mvn package"; exit 1; }
[ -d "$S" ] && "$LIBERTY_HOME/bin/server" stop "$NOME" > /dev/null 2>&1 || true
mkdir -p "$S/apps"
cp liberty/server.xml liberty/jvm.options "$S/"
cp target/agenda-salas.war "$S/apps/"
printf 'WLP_SKIP_MAXPERMSIZE=true\nPORTA=%s\nFERIADOS_URL=%s\n' "${PORTA:-9080}" "${FERIADOS_URL:-http://localhost:9100}" > "$S/server.env"
"$LIBERTY_HOME/bin/server" start "$NOME"
for i in $(seq 1 60); do curl -s -o /dev/null --noproxy '*' "http://localhost:${PORTA:-9080}/agenda/v1/salas" && break; sleep 1; done
echo "no ar em http://localhost:${PORTA:-9080}/agenda/v1  log: $S/logs/messages.log"
