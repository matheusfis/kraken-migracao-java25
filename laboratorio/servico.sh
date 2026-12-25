#!/bin/bash
# servico.sh subir [PORTA]: sobe os sistemas de mentira e uma cópia do serviço antigo, com os dados do começo. servico.sh parar [PORTA]: para a cópia.
# SERVICO=almoxarifado troca o serviço. Sem PORTA, vale a do gabarito.
. "$(dirname "$0")/comum.sh"; P=${2:-$ANTIGO}; export LIBERTY_HOME=$WLP JAVA8_HOME=$J8 PORTA=$P
cd "$FEITO" || exit 1; [ "$1" = parar ] && { teste/subir-antigo.sh parar; exit; }
vizinhos; teste/subir-antigo.sh subir > /dev/null; espera "http://localhost:$P$SAUDE" && echo "antigo em http://localhost:$P$ENTRADA"
