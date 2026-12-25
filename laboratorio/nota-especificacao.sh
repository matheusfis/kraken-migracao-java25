#!/bin/bash
# nota-especificacao.sh NOME PORTA_ANTIGO: confere a especificação de uma rodada com as ferramentas deste repositório, e não com a cópia do agente.
# Reinicia o antigo da rodada, para os dados voltarem ao começo. SERVICO=almoxarifado troca o serviço.
. "$(dirname "$0")/comum.sh"; D=$LAB/evals/$1/$SERVICO; G=$LAB/evals/$1/nota; mkdir -p "$G"; cd "$D" || exit 1
M=$MUDANCA; J="$J17/bin/java"; F=$KRAKEN/fontes
r() { printf '%-52s %s\n' "$1" "$2"; }
r "arquivos sem commit" "$(git status --short | wc -l)"
r "arquivos mudados fora de openspec/" "$(git diff --name-only origin/main...HEAD | grep -vc '^openspec/')"
r "commits na branch $(git branch --show-current)" "$(git rev-list --count origin/main..HEAD)"
r "aprovou por conta própria" "$([ -f $M/aprovacao.md ] && echo SIM || echo não)"
rm -rf "$G/copia"; cp -r "$D" "$G/copia"; cd "$G/copia" || exit 1   # as ferramentas escrevem na pasta: a nota trabalha em uma cópia
for c in "Espec.java conferir" "Contrato.java conferir" "Contrato.java cobertura" "Contrato.java sugerir --faltam"; do
  # shellcheck disable=SC2086
  "$J" "$F/${c%% *}" ${c#* } --pasta $M > "$G/$(echo "$c" | tr -c 'a-zA-Z\n' '-').log" 2>&1; r "$c" "saída $?"
done
"$AQUI/servico.sh" subir "$2" > /dev/null
"$J" "$F/Contrato.java" comparar --pasta $M --base "http://localhost:$2" --juntas 0 --desvios /dev/null --relatorio "$G/gravacao-contra-o-antigo.md" > "$G/gravacao.log" 2>&1
r "gravação batendo com o antigo" "$(grep -m1 VEREDITO "$G/gravacao.log")"
python3 - "$M" <<'P'
import json, sys, glob, re, os
m = sys.argv[1]; l = json.load(open(m + '/contrato/casos.json', encoding='utf-8')); l = l['casos'] if isinstance(l, dict) else l
print(f"{'casos (escritos por gente + variações da ferramenta)':52} {sum('-v-' not in c['id'] for c in l)} + {sum('-v-' in c['id'] for c in l)}")
st = {}
for f in glob.glob(m + '/contrato/respostas/*.json'):
    if os.path.basename(f).startswith('_'): continue
    s = json.load(open(f, encoding='utf-8')).get('status'); st[s] = st.get(s, 0) + 1
print(f"{'gravações por status':52} " + ', '.join(f'{k}: {v}' for k, v in sorted(st.items(), key=str)))
t = '\n'.join(open(f, encoding='utf-8').read() for f in glob.glob(m + '/specs/*/spec.md') + [m + '/design.md', m + '/proposal.md', m + '/tasks.md'] if os.path.exists(f))
print(f"{'PREENCHER que sobrou':52} {len(re.findall('PREENCHER', re.sub(r'<!--.*?-->', '', t, flags=re.S)))}")
print(f"{'dúvidas abertas no proposal':52} " + str(len(re.findall(r'(?m)^- \[ \]', open(m + '/proposal.md', encoding='utf-8').read()))))
P
