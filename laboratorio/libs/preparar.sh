#!/bin/bash
# preparar.sh: publica as libs de exemplo em um repositório Maven com senha, deixa o repositório no ar e monta duas origens: o serviço "conta",
# com a pasta da mudança e o inventário prontos, e a lib "portaria". Depois dele, na pasta laboratorio:
#   SERVICO=conta ./abrir.sh NOME com MODELO kraken-especificador 0 libs                                  a pergunta
#   SERVICO=conta CONTINUA=1 N=2 ./abrir.sh NOME com MODELO kraken-especificador 0 libs-respondidas        a consulta, com a resposta da pessoa
#   SERVICO=portaria ./abrir.sh NOME com MODELO - 0 especificar                                            a atualização de uma lib, no primeiro chat
# Para tirar o repositório do ar: kill $(cat "$KRAKEN_LAB/libs-exemplo/pid"). Leva cerca de um minuto.
export SERVICO=conta; . "$(dirname "$0")/../comum.sh"; set -e; A=$KRAKEN/laboratorio/libs; D=$LAB/libs-exemplo; PORTA=${PORTA:-9478}
[ -f "$D/pid" ] && kill "$(cat "$D/pid")" 2>/dev/null || true; rm -rf "$D" "$LIMPO"; mkdir -p "$D/repo" "$LAB/origens"
cat > "$D/settings.xml" <<Y
<settings><localRepository>$D/m2</localRepository><servers><server><id>corp</id><username>dev</username><password>certa</password></server></servers>
<profiles><profile><id>corp</id><repositories><repository><id>corp</id><url>http://127.0.0.1:$PORTA/</url></repository></repositories></profile></profiles>
<activeProfiles><activeProfile>corp</activeProfile></activeProfiles></settings>
Y
nohup "$J17/bin/java" "$A/Repositorio.java" "$PORTA" "$D/repo" dev certa > "$D/repo.log" 2>&1 & echo $! > "$D/pid"
publicar() { cp -r "$A/$2" "$D/$2"; JAVA_HOME=$1 MAVEN_OPTS=$OPCOES_DO_MAVEN mvn -B -ntp -q -s "$D/settings.xml" -DskipTests -f "$D/$2/pom.xml" deploy "-DaltDeploymentRepository=corp::file://$D/repo" > "$D/$2.log" 2>&1 || { tail -20 "$D/$2.log"; exit 1; }; }
publicar "$J8" mascara; publicar "$J8" cofre; publicar "$J8" portaria; publicar "$J8" rastreio-1.3.0; publicar "$J25" rastreio-2.1.0; publicar "$J25" rastreio-3.0.0
rm -rf "$D/m2/exemplo"      # as sessões buscam as libs no repositório, e não na cópia desta máquina
cp -r "$A/servico" "$D/conta"; cd "$D/conta"; mkdir -p "$MUDANCA/ferramentas"
cp "$KRAKEN"/skills/kraken-especificacao/scripts/*.java "$MUDANCA/ferramentas/"; cp "$KRAKEN"/skills/kraken-especificacao/assets/*.md "$MUDANCA/"
JAVA_HOME=$J8 MAVEN_OPTS=$OPCOES_DO_MAVEN mvn -B -ntp -q -s "$D/settings.xml" dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/libs
"$J17/bin/java" "$MUDANCA/ferramentas/Inventario.java" --jars target/libs --contexto /conta > /dev/null
rm -rf target; echo target/ > .gitignore; git init -q -b main; git add -A; git -c user.name="Time de Contas" -c user.email=contas@example.com commit -qm "Conta 1.0.0, com a pasta da migração começada"
git clone -q --bare . "$LIMPO"
cp -r "$A/portaria" "$D/origem-portaria"; cd "$D/origem-portaria"; rm -rf target; git init -q -b main; git add -A; git -c user.name="Time de Plataforma" -c user.email=plataforma@example.com commit -qm "Portaria 1.4.0"
rm -rf "$LAB/origens/portaria.git"; git clone -q --bare . "$LAB/origens/portaria.git"; echo "repositório em http://127.0.0.1:$PORTA, origens em $LAB/origens"
