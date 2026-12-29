#!/bin/bash
# nota-migracao.sh NOME PORTA: compila e sobe o serviço novo de uma rodada e compara com o gabarito, que os agentes não veem. SERVICO=almoxarifado troca o serviço.
. "$(dirname "$0")/comum.sh"; D=$LAB/evals/$1/$SERVICO; G=$LAB/evals/$1/nota; mkdir -p "$G"; cd "$D" || exit 1
(JAVA_HOME=$J25 PATH=$J25/bin:$PATH MAVEN_OPTS="$OPCOES_DO_MAVEN" timeout 400 mvn -B -ntp clean package) > "$G/build.log" 2>&1; echo "build: $?"; grep -E "Tests run:.*Fail|BUILD|ERROR" "$G/build.log" | tail -4
JAR=$(ls target/*.jar 2>/dev/null | grep -v -E "sources|original|javadoc|plain" | head -1); [ -z "$JAR" ] && { echo "não gerou jar"; exit 2; }
vizinhos; V=(); [ "$AO_VIVO" = sim ] && { "$AQUI/servico.sh" subir; V=(--antigo "http://localhost:$ANTIGO"); }
# O serviço novo fala com o espião, que repete a gravação e simula a falha do outro sistema nos casos -v-vizinho-.
[ -n "$ESPIAO" ] && { export "$VARIAVEL_DO_VIZINHO=http://localhost:$PORTA_ESPIAO"; V+=(--espiao "http://localhost:$PORTA_ESPIAO")
  (cd "$FICHA/gabarito" && exec "$J17/bin/java" "$KRAKEN/fontes/Contrato.java" espiao --pasta $MUDANCA --nome "$ESPIAO" --porta "$PORTA_ESPIAO" --repetir) > "$G/espiao.log" 2>&1 & EP=$!; sleep 3; }
novo "$JAR" "$2" "$G/servico.log" "$G/servico.pid"
"$J17/bin/java" "$KRAKEN/fontes/Contrato.java" comparar --pasta "$FICHA/gabarito/$MUDANCA" --base "http://localhost:$2" "${V[@]}" --relatorio "$G/comparacao.md" > "$G/comparacao.log" 2>&1; echo "comparar: $?"
grep -E "^(VEREDITO|Chamadas|Antigo ao vivo|Respondeu|Com outro)" "$G/comparacao.log"; kill "$(cat "$G/servico.pid")"; [ -n "$EP" ] && kill "$EP"
