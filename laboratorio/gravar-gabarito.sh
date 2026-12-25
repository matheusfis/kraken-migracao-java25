#!/bin/bash
# gravar-gabarito.sh: grava de novo as respostas do serviço antigo em servicos/SERVICO/gabarito e faz a reprise. SERVICO=almoxarifado troca o serviço.
# Rode quando mudar o serviço de exemplo, o casos.json ou o jeito de gravar. As regras de ruído ficam como estão: revise o que o gravar sugerir.
. "$(dirname "$0")/comum.sh"; cd "$FICHA/gabarito" || exit 1; C="$J17/bin/java $KRAKEN/fontes/Contrato.java"; G=$LAB/gabarito-$SERVICO; mkdir -p "$G"
"$AQUI/servico.sh" subir > /dev/null; $C gravar --pasta $MUDANCA --base "http://localhost:$ANTIGO" --versao "$VERSAO" --regravar '*' "$@" > "$G/gravar.log" 2>&1; echo "gravar: $?"
grep -E "^[0-9]+ gravados|outro dado|^(FALHOU|INSTAVEL|MUDOU|AVISO)" "$G/gravar.log" | cut -c1-240
"$AQUI/servico.sh" subir > /dev/null; $C comparar --pasta $MUDANCA --base "http://localhost:$ANTIGO" --reprise --desvios /dev/null --relatorio "$G/reprise.md" > "$G/reprise.log" 2>&1; echo "reprise: $?"
grep -E "^(VEREDITO|Chamadas)" "$G/reprise.log"; rm -rf $MUDANCA/relatorios
