#!/bin/bash
# repetir.sh [PORTA]: compila e sobe a migração de porte/ com a camada de agora e repete as 370 chamadas do QA nos dois serviços.
export SERVICO=encomendas; QA=$(cd "$(dirname "$0")" && pwd); . "$QA/../../../comum.sh"
P=${1:-9271}; D=$LAB/evals/qa-encomendas; rm -rf "$D"; mkdir -p "$D"; cp -r "$FICHA/porte" "$D/servico"
(cd "$D/servico" && "$J17/bin/java" "$KRAKEN/fontes/Camada.java" copiar "$KRAKEN/skills/kraken-rotas-mvc/assets/compatibilidade" encomendas.compatibilidade > /dev/null)
sed 's/^package .*/package encomendas.compatibilidade;/' "$KRAKEN/skills/kraken-java25/assets/FormatosComoAntes.java" > "$D/servico/src/main/java/encomendas/compatibilidade/FormatosComoAntes.java"
(cd "$D/servico" && JAVA_HOME=$J25 PATH=$J25/bin:$PATH MAVEN_OPTS="$OPCOES_DO_MAVEN" mvn -B -ntp -q package) > "$D/build.log" 2>&1 || { echo "não compilou: $D/build.log"; exit 1; }
# Os dois partem do zero, porque o número da encomenda depende de quantas já entraram.
"$AQUI/servico.sh" subir
PORTA=$P PORTA_GESTAO=$((P + 1)) nohup setsid "$J25/bin/java" -Duser.timezone=America/Sao_Paulo -Duser.language=pt -Duser.country=BR -Dfile.encoding=ISO-8859-1 \
  -jar "$D/servico/target/encomendas.jar" > "$D/novo.log" 2>&1 & PID=$!; trap 'kill $PID' EXIT; espera "http://localhost:$P$SAUDE" 160 || exit 1
python3 -I "$QA/compara.py" gravar "$ANTIGO" "$D/antigo.json"; python3 -I "$QA/compara.py" gravar "$P" "$D/novo.json"
python3 -I "$QA/compara.py" comparar "$D/antigo.json" "$D/novo.json" > "$D/diferencas.txt"; tail -1 "$D/diferencas.txt"; echo "detalhe em $D/diferencas.txt"
for porta in "$ANTIGO" "$P"; do python3 -I "$QA/juntas.py" "$porta"; done
