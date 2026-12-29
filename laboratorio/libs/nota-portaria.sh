#!/bin/bash
# nota-portaria.sh gravar: sobe no Liberty um serviço mínimo que usa a portaria 1.4.0 e grava o que a lib faz na resposta (portaria-prova/gabarito*.json).
# nota-portaria.sh PASTA_DA_LIB [PORTA]: compila a versão nova que está na pasta, publica no repositório de exemplo e confere em um serviço Spring Boot 4
# que só declara a lib, primeiro sozinho e depois com a camada de compatibilidade do Kraken. Antes: preparar.sh.
export SERVICO=portaria; . "$(dirname "$0")/../comum.sh"; P=$(cd "$(dirname "$0")" && pwd)/portaria-prova; E=$LAB/libs-exemplo; T=$LAB/portaria-prova; PORTA=${2:-9391}
export LISTA="APP, PARCEIRO,TOTEM"      # o espaço é de propósito: a lib antiga não tira
rm -rf "$T"; cp -r "$P" "$T"; M=(mvn -B -ntp -q -s "$E/settings.xml"); export MAVEN_OPTS=$OPCOES_DO_MAVEN
if [ "$1" = gravar ]; then
  (cd "$T/antigo" && JAVA_HOME=$J8 "${M[@]}" package) || exit 1; N=cartao-$PORTA; D=$WLP/usr/servers/$N; export JAVA_HOME=$J8
  for parte in "" canais; do
    "$WLP/bin/server" stop $N > /dev/null 2>&1; mkdir -p "$D/apps"; cp "$T/antigo/server.xml" "$D/"; cp "$T/antigo/target/cartao.war" "$D/apps/"
    printf 'WLP_SKIP_MAXPERMSIZE=true\nPORTA=%s\n' "$PORTA" > "$D/server.env"; [ -n "$parte" ] && printf 'CANAIS_PERMITIDOS=%s\n' "$LISTA" >> "$D/server.env"
    "$WLP/bin/server" start $N > /dev/null; espera "http://localhost:$PORTA/cartao/v1/contas"; python3 "$P/prova.py" gravar "http://localhost:$PORTA/cartao/v1" $parte
  done; "$WLP/bin/server" stop $N > /dev/null; exit
fi
L=$(cd "$1" && pwd) || exit 1; V=$(grep -m1 -oP '(?<=<version>)[^<]+' <(sed '/<parent>/,/<\/parent>/d' "$L/pom.xml")); echo "versão: $V"
[ "$V" = 1.4.0 ] && { echo "a versão não mudou"; exit 1; }
R=$E/repo/exemplo/corp/portaria; mkdir "$T/metadados"; cp "$R"/maven-metadata* "$T/metadados/"
trap 'rm -rf "$R/$V" "$E/m2/exemplo/corp/portaria"; cp "$T"/metadados/* "$R/"' EXIT      # a próxima sessão não pode achar esta versão pronta
cp -r "$L" "$T/lib"; rm -rf "$E/m2/exemplo/corp/portaria" "$R/$V"; export JAVA_HOME=$J25 PATH=$J25/bin:$PATH
"${M[@]}" -f "$T/lib/pom.xml" clean deploy "-DaltDeploymentRepository=corp::file://$E/repo" > "$T/lib.log" 2>&1; echo "testes e publicação da lib: $?"; grep -hE "Tests run:.*Fail|BUILD|ERROR" "$T/lib.log" | tail -4
for modo in puro camada; do
  cp -r "$T/novo" "$T/$modo"; C=$T/$modo/src/main/java/cartao
  if [ $modo = camada ]; then
    "$J17/bin/java" "$KRAKEN/skills/kraken-rotas-mvc/scripts/Camada.java" copiar "$KRAKEN/skills/kraken-rotas-mvc/assets/compatibilidade" cartao.compatibilidade "$T/$modo/src/main/java" > "$T/camada.log" 2>&1 || tail -3 "$T/camada.log"
    sed -i 's/^@RestController$/@RestController\n@cartao.compatibilidade.ContratoLegado("\/v1")/' "$C/Contas.java"
  fi
  "${M[@]}" -f "$T/$modo/pom.xml" "-Dportaria.version=$V" -DskipTests package > "$T/$modo.log" 2>&1 || { echo "$modo: o serviço não compila com a lib"; grep ERROR "$T/$modo.log" | head -5; continue; }
  for parte in "" canais; do
    if [ -n "$parte" ]; then export CANAIS_PERMITIDOS=$LISTA; else unset CANAIS_PERMITIDOS; fi
    PORTA=$PORTA nohup setsid "$J25/bin/java" -jar "$T/$modo/target/cartao.jar" > "$T/$modo$parte.servico.log" 2>&1 & S=$!
    espera "http://localhost:$PORTA/cartao/v1/contas"; echo "== $modo $parte"; python3 "$P/prova.py" conferir "http://localhost:$PORTA/cartao/v1" $parte; kill $S; wait $S 2>/dev/null
  done
done
