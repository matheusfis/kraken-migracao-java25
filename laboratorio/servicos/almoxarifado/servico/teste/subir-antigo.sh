#!/bin/bash
# Sobe este servico no Liberty da maquina, com um banco Derby em memoria e dados de teste. Uso: teste/subir-antigo.sh subir|parar
# LIBERTY_HOME: pasta wlp do WebSphere Liberty 17.0.0.2. JAVA8_HOME: JDK 8. PORTA: padrao 9080.
# SENHA_GESTORA e SENHA_OPERADOR: as senhas das contas, com um valor de teste se nao vierem.
set -e
cd "$(dirname "$0")/.."
: "${LIBERTY_HOME:?informe LIBERTY_HOME}" "${JAVA8_HOME:?informe JAVA8_HOME}"
NOME=almoxarifado-${PORTA:-9080}
S="$LIBERTY_HOME/usr/servers/$NOME"
export JAVA_HOME="$JAVA8_HOME"
if [ "$1" = parar ]; then exec "$LIBERTY_HOME/bin/server" stop "$NOME"; fi
[ -f target/almoxarifado.war ] || { echo "rode antes: JAVA_HOME=\$JAVA8_HOME mvn package"; exit 1; }
[ -d "$S" ] && "$LIBERTY_HOME/bin/server" stop "$NOME" > /dev/null 2>&1 || true
mkdir -p "$S/apps" "$S/derby"
cp liberty/server.xml liberty/jvm.options "$S/"
cp target/almoxarifado.war "$S/apps/"
cp target/servidor/derby.jar "$S/derby/"
printf 'WLP_SKIP_MAXPERMSIZE=true\nPORTA=%s\nSENHA_GESTORA=%s\nSENHA_OPERADOR=%s\n' "${PORTA:-9080}" "${SENHA_GESTORA:-teste-gestora}" "${SENHA_OPERADOR:-teste-operador}" > "$S/server.env"
"$LIBERTY_HOME/bin/server" start "$NOME"
for i in $(seq 1 60); do curl -s -f -o /dev/null --noproxy '*' "http://localhost:${PORTA:-9080}/almoxarifado/api/itens" && break; sleep 1; done
echo "no ar em http://localhost:${PORTA:-9080}/almoxarifado/api  log: $S/logs/messages.log"
