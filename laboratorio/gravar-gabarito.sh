#!/bin/bash
# gravar-gabarito.sh: grava de novo as respostas do serviço antigo em servicos/SERVICO/gabarito e faz a reprise. SERVICO=almoxarifado troca o serviço.
# Rode quando mudar o serviço de exemplo, o casos.json ou o jeito de gravar. As regras de ruído ficam como estão: revise o que o gravar sugerir.
. "$(dirname "$0")/comum.sh"; cd "$FICHA/gabarito" || exit 1; C="$J17/bin/java $KRAKEN/fontes/Contrato.java"; G=$LAB/gabarito-$SERVICO; mkdir -p "$G"
# Serviço que chama outro sistema passa por um espião. Na gravação ele repassa, e na reprise repete o que gravou.
ESPIA=(); [ -n "$ESPIAO" ] && { export "$VARIAVEL_DO_VIZINHO=http://localhost:$PORTA_ESPIAO"; ESPIA=(--espiao "http://localhost:$PORTA_ESPIAO"); }
espiao() { [ -z "$ESPIAO" ] && return; [ -n "$EP" ] && { kill "$EP"; wait "$EP" 2>/dev/null; }
  [ "$1" = parar ] && return; $C espiao --pasta $MUDANCA --nome "$ESPIAO" --porta "$PORTA_ESPIAO" "$@" > "$G/espiao.log" 2>&1 & EP=$!; sleep 3; }
espiao --destino "http://localhost:$VIZINHO"
"$AQUI/servico.sh" subir > /dev/null; $C gravar --pasta $MUDANCA --base "http://localhost:$ANTIGO" --versao "$VERSAO" --regravar '*' "${ESPIA[@]}" "$@" > "$G/gravar.log" 2>&1; echo "gravar: $?"
grep -E "^[0-9]+ gravados|outro dado|^(FALHOU|INSTAVEL|MUDOU|AVISO)" "$G/gravar.log" | cut -c1-240
espiao --repetir
"$AQUI/servico.sh" subir > /dev/null; $C comparar --pasta $MUDANCA --base "http://localhost:$ANTIGO" --reprise "${ESPIA[@]}" --desvios /dev/null --relatorio "$G/reprise.md" > "$G/reprise.log" 2>&1; echo "reprise: $?"
grep -E "^(ERRO|VEREDITO|Chamadas)" "$G/reprise.log"; espiao parar; rm -rf $MUDANCA/relatorios
