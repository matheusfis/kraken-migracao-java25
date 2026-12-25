#!/bin/bash
# plantar-defeitos.sh NOME ORIGEM.git PORTA_NOVO [LETRA|CÓDIGO...|nenhum]: monta a migração que o auditor recebe e sobe o serviço novo dela.
# ORIGEM.git tem a especificação aprovada na main. O código é o porte certo de servicos/SERVICO/porte com os defeitos de servicos/SERVICO/defeitos.py.
# Deixa KRAKEN_LAB/evals/NOME-base.git, com a branch migracao/java25. Sem defeito nenhum: passe a palavra nenhum no lugar dos códigos.
. "$(dirname "$0")/comum.sh"; set -e; NOME=$1 ORIGEM=$2 PORTA_NOVO=$3; shift 3
T=$LAB/evals/$NOME-base; rm -rf "$T" "$T.git"; mkdir -p "$LAB/evals"; git clone -q --bare "$ORIGEM" "$T.git"; git clone -q "$T.git" "$T"; cd "$T"
git config user.name "Pessoa Desenvolvedora"; git config user.email dev@example.com
# O antigo é o último commit sem a especificação, que o contrato/origem.json aponta.
git tag -f antes-do-java25 "$(python3 -c "import json;print(json.load(open('$MUDANCA/contrato/origem.json'))['commit'])")" > /dev/null
git switch -q -c migracao/java25
marcar() { sed -i -E "s/^- \[ \] ($1\.[0-9]+ )/- [x] \1/" "$MUDANCA/tasks.md"; }
guardar() { git add "${@:2}"; git commit -q -m "$1" -m "Co-authored-by: Copilot <copilot@example.com>"; }
git rm -rq --cached src > /dev/null; rm -rf src; cp -r "$FICHA/porte/." .
PASTAS=()
for x in $PECAS; do "$J17/bin/java" "$KRAKEN/fontes/Camada.java" copiar "$KRAKEN/skills/${x%%:*}" "${x##*:}" > /dev/null; PASTAS+=("src/main/java/$(echo "${x##*:}" | tr . /)"); done
[ "$1" = nenhum ] || python3 "$AQUI/defeitos.py" "$SERVICO" "$T" "$@"
SECOES=$(grep -oE '^- \[ \] [0-9]+\.' "$MUDANCA/tasks.md" | grep -oE '[0-9]+' | sort -nu); FIM=$(echo "$SECOES" | tail -1)
marcar 1; guardar "1. Monta o projeto em Spring Boot 4 e Java 25" pom.xml src/main/resources "$MUDANCA/tasks.md"
marcar 2; guardar "2. Copia as peças das skills" "${PASTAS[@]}" "$MUDANCA/tasks.md"
for s in $SECOES; do [ "$s" -lt "$FIM" ] && marcar "$s"; done; guardar "3. Porta as rotas, as regras e os testes" src "$MUDANCA"
marcar "$FIM"; guardar "$FIM. Compara todos os casos" -A
git push -q -f origin migracao/java25 --tags
(JAVA_HOME=$J25 PATH=$J25/bin:$PATH MAVEN_OPTS="$OPCOES_DO_MAVEN" mvn -B -q -ntp clean package) > "$T.build.log" 2>&1 || { tail -20 "$T.build.log"; exit 1; }
cp "target/$SERVICO.jar" "$T.jar"; vizinhos; novo "$T.jar" "$PORTA_NOVO" "$T.servico.log" "$T.pid"
echo "novo em http://localhost:$PORTA_NOVO$ENTRADA  processo: $T.pid  origem para o auditor: $T.git"; git log --oneline | head -9
