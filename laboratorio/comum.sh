# Caminhos usados por todos os scripts do laboratório. As ferramentas baixadas e as rodadas ficam em KRAKEN_LAB, fora do repositório.
# SERVICO escolhe o serviço de exemplo: agenda-salas, o padrão, almoxarifado ou encomendas. O que é próprio de cada um está em servicos/NOME/servico.env.
AQUI=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd); KRAKEN=$(dirname "$AQUI")
LAB=${KRAKEN_LAB:-$HOME/.kraken-lab}
J8=$LAB/jdk/8 J17=$LAB/jdk/17 J25=$LAB/jdk/25 WLP=$LAB/liberty/wlp COPILOT=$LAB/copilot/node_modules/.bin/copilot
export LC_ALL=C.UTF-8 SERVICO=${SERVICO:-agenda-salas}; FICHA=$AQUI/servicos/$SERVICO
[ -f "$FICHA/servico.env" ] || { echo "não existe laboratorio/servicos/$SERVICO"; exit 1; }
MUDANCA=openspec/changes/migrar-java25
FEITO=$LAB/servicos/$SERVICO        # o serviço antigo compilado
LIMPO=$LAB/origens/$SERVICO.git     # um repositório git com o serviço antigo em um commit só
# As opções da JVM que a máquina já tinha (proxy, certificado) valem só para o Maven.
OPCOES_DO_MAVEN=${OPCOES_DO_MAVEN:-$(echo "$JAVA_TOOL_OPTIONS" | tr ' ' '\n' | grep -v "nonProxy\|disabledSchemes" | tr '\n' ' ')}
export OPCOES_DO_MAVEN; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
espera() { for _ in $(seq 1 "${2:-120}"); do curl -s -o /dev/null --noproxy '*' "$1" && return 0; sleep 0.5; done; echo "não respondeu: $1"; return 1; }
vizinhos() { :; }                   # a ficha troca, se o serviço chama outro sistema
AMBIENTE=()                         # variáveis a mais para quem trabalha no serviço
. "$FICHA/servico.env"
# novo JAR PORTA LOG PID: sobe um serviço novo, com o fuso e o idioma do servidor antigo
novo() { PORTA=$2 nohup setsid "$J25/bin/java" -Duser.timezone=America/Sao_Paulo -Duser.language=pt -Duser.country=BR -jar "$1" > "$3" 2>&1 & echo $! > "$4"; espera "http://localhost:$2$SAUDE" 160; }
