#!/bin/bash
# provar.sh: publica as libs de exemplo em um repositório Maven com senha e confere o Libs.java contra ele, com o Maven de verdade.
# Antes: preparar-maquina.sh, que baixa os JDKs 8 e 25. Leva cerca de um minuto depois da primeira vez.
. "$(dirname "$0")/../comum.sh"; AQUI=$(cd "$(dirname "$0")" && pwd); KRAKEN=$(cd "$AQUI/../.." && pwd); PORTA=${PORTA:-9477}
D=$(mktemp -d); trap 'kill $REPO 2>/dev/null; rm -rf "$D"' EXIT; FALHAS=0
certo() { if grep -qF -- "$2" "$3"; then echo "certo   $1"; else echo "FALHOU  $1"; sed 's/^/        /' "$3"; FALHAS=$((FALHAS + 1)); fi; }
ajuste() { cat > "$D/$1.xml" <<X
<settings><servers><server><id>corp</id><username>dev</username><password>$1</password></server></servers>
<profiles><profile><id>corp</id><repositories><repository><id>corp</id><url>http://127.0.0.1:$PORTA/</url></repository></repositories></profile></profiles>
<activeProfiles><activeProfile>corp</activeProfile></activeProfiles></settings>
X
}
publicar() { cp -r "$AQUI/$2" "$D/$2" && JAVA_HOME=$1 mvn -B -ntp -s "$D/certa.xml" -f "$D/$2/pom.xml" "${@:3}" deploy "-DaltDeploymentRepository=corp::file://$D/repo" > "$D/$2.log" 2>&1 || { tail -30 "$D/$2.log"; exit 1; }; }
libs() { java "$KRAKEN/skills/kraken-libs/scripts/Libs.java" "$@" 2>/dev/null; }

rm -rf ~/.m2/repository/exemplo/corp; ajuste certa; ajuste errada; mkdir -p "$D/repo"
java "$AQUI/Repositorio.java" "$PORTA" "$D/repo" dev certa > "$D/repo.log" 2>&1 & REPO=$!
publicar "$J8" mascara; publicar "$J8" cofre & A=$!
publicar "$J25" rastreio-2.1.0 & C=$!
publicar "$J8" rastreio-1.3.0 & B=$!; wait $A && wait $B && wait $C || exit 1     # roda os quatro testes do comportamento antigo
rm -rf ~/.m2/repository/exemplo/corp

cp -r "$AQUI/servico" "$D/servico"; M=$D/servico/openspec/changes/migrar-java25; mkdir -p "$M"; cp "$KRAKEN"/skills/kraken-especificacao/assets/*.md "$M/"; cd "$D/servico"
libs listar --empresa exemplo.corp --gravar --settings "$D/certa.xml" > "$D/1"
certo "lista a lib que vem de carona" "exemplo.corp:mascara 1.0.2: de carona, trazida por exemplo.corp:rastreio" "$D/1"
certo "escreve a dúvida" 'DUVIDA-07: Lib da empresa `exemplo.corp:cofre` 1.1.0' "$M/proposal.md"
responder() { sed -i -E "s#^- \[ \] (DUVIDA-$1.*)\$#- [x] \1 Resposta: $2 (Ana Souza, 25/12/2026)#" "$M/proposal.md"; }
responder 06 manter; responder 07 'trocar por exemplo.corp:mascara'
libs consultar --settings "$D/certa.xml" > "$D/2"
certo "a do Spring Boot 3 não passa" '| 2.1.0 | OLHAR |' "$D/2"
certo "aponta a classe que mudou de pacote" 'web.servlet.WebMvcAutoConfiguration' "$D/2"
certo "a de javax não serve" '| 1.3.0 | NÃO SERVE |' "$D/2"
certo "consulta a lib que a pessoa indicou" '`exemplo.corp:mascara:1.0.2` SERVE' "$D/2"

(cd "$D" && publicar "$J25" rastreio-3.0.0 -Pcomparar-api -Dversao.antiga=1.3.0) || exit 1    # as mesmas verificações, no Spring Boot 4
certo "a comparação de API acha o filtro que saiu" 'REMOVED CLASS: PUBLIC(-) exemplo.corp.rastreio.RastreioFilter' "$D/rastreio-3.0.0/target/japicmp/japicmp.diff"
libs consultar --artefato exemplo.corp:nada --settings "$D/certa.xml" > "$D/5" & N=$!
libs consultar --settings "$D/certa.xml" > "$D/3"; wait $N
certo "acha a versão nova publicada" '`exemplo.corp:rastreio:3.0.0` SERVE' "$D/3"
certo "diz que ela liga sozinha" 'liga sozinha: RastreioAutoConfiguration' "$D/3"
libs consultar --artefato exemplo.corp:rastreio --settings "$D/errada.xml" > "$D/4"
certo "senha errada não vira lib inexistente, mesmo com cópia na máquina" 'recusou a credencial (401)' "$D/4"
certo "lib com outro nome" 'não tem essa lib com esse nome' "$D/5"
kill $REPO; wait $REPO 2>/dev/null
libs consultar --artefato exemplo.corp:rastreio --settings "$D/certa.xml" > "$D/6"
certo "repositório fora do ar" 'Não consegui falar com o repositório' "$D/6"
if grep -rq "127.0.0.1" "$M" "$D"/[1-6]; then echo "FALHOU  o endereço do repositório vazou"; FALHAS=$((FALHAS + 1)); else echo "certo   nenhum endereço de repositório na saída nem na especificação"; fi
rm -rf ~/.m2/repository/exemplo/corp; echo "$FALHAS falha(s)."; [ $FALHAS = 0 ]
