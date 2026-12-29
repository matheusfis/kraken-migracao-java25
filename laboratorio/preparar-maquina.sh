#!/bin/bash
# preparar-maquina.sh: baixa os JDKs 8, 17 e 25, o Liberty 17.0.0.2 e o Copilot CLI, e compila os serviços de exemplo. Linux x64. Pode rodar de novo.
set -e; . "$(dirname "$0")/comum.sh"; mkdir -p "$LAB/jdk" "$LAB/liberty" "$LAB/copilot" "$LAB/baixados" "$LAB/servicos" "$LAB/origens"
for v in 8 17 25; do
  [ -x "$LAB/jdk/$v/bin/java" ] && continue
  curl -fsSL -o "$LAB/baixados/jdk$v.tgz" "https://api.adoptium.net/v3/binary/latest/$v/ga/linux/x64/jdk/hotspot/normal/eclipse"
  mkdir -p "$LAB/jdk/$v" && tar xzf "$LAB/baixados/jdk$v.tgz" -C "$LAB/jdk/$v" --strip-components 1
done
if [ ! -x "$WLP/bin/server" ]; then
  curl -fsSL -o "$LAB/baixados/wlp.zip" https://public.dhe.ibm.com/ibmdl/export/pub/software/websphere/wasdev/downloads/wlp/17.0.0.2/wlp-javaee7-17.0.0.2.zip
  (cd "$LAB/liberty" && "$J17/bin/jar" xf "$LAB/baixados/wlp.zip" && chmod +x wlp/bin/*)
fi
[ -x "$COPILOT" ] || (cd "$LAB/copilot" && npm install --silent @github/copilot@1.0.129)
# Só os que têm código aqui. A "conta" e a "portaria" dependem de libs, e saem de libs/preparar.sh.
for s in "$AQUI"/servicos/*/servico; do s=$(basename "$(dirname "$s")"); (
  export SERVICO=$s; . "$AQUI/comum.sh"
  if ! ls "$FEITO"/target/*.war > /dev/null 2>&1; then
    mkdir -p "$FEITO" && cp -r "$FICHA/servico/." "$FEITO/"
    (cd "$FEITO" && JAVA_HOME="$J8" PATH="$J8/bin:$PATH" MAVEN_OPTS="$OPCOES_DO_MAVEN" mvn -B -q -ntp package)
  fi
  # Um repositório git com um commit só, que serve de origem para cada rodada.
  if [ ! -d "$LIMPO" ]; then
    T=$(mktemp -d); cp -r "$FICHA/servico/." "$T/"; rm -rf "$T/target"
    (cd "$T" && git init -q -b main && git add -A && git -c user.name="$AUTOR" -c user.email="$EMAIL" commit -q -m "$SERVICO $VERSAO" && git clone -q --bare . "$LIMPO"); rm -rf "$T"
  fi
  ls "$FEITO"/target/*.war
); done
"$J8/bin/java" -version 2>&1 | head -1; "$J17/bin/java" -version 2>&1 | head -1; "$J25/bin/java" -version 2>&1 | head -1; "$COPILOT" --version | head -1
