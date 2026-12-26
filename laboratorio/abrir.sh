#!/bin/bash
# abrir.sh NOME com|sem MODELO AGENTE|- PORTA_ANTIGO PEDIDO [ORIGEM.git]
# Prepara uma rodada em KRAKEN_LAB/evals/NOME, sobe uma cópia do serviço antigo só para ela e abre o Copilot CLI de verdade atrás da ponte.
# SERVICO=almoxarifado troca o serviço. PEDIDO é um nome da pasta pedidos do serviço, como especificar, ou o caminho de um arquivo.
# Use PORTA_ANTIGO terminada em 0, como 9310: as nove seguintes ficam para o que o agente subir, ou as que você puser em LIVRES="9341 a 9349".
# PORTA_NOVO entra no pedido da auditoria.
# "com" instala os agentes e as skills deste repositório em um COPILOT_HOME próprio; "sem" deixa o Copilot puro. PORTA_ANTIGO 0 não sobe nada.
# CONTINUA=1 mantém a pasta da rodada, e N=2 abre a segunda sessão nela.
# Com COPILOT_GITHUB_TOKEN no ambiente, não há ponte: o modelo é o do GitHub Copilot, e a sessão corre sozinha até o fim.
. "$(dirname "$0")/comum.sh"; D=$LAB/evals/$1; ORIGEM=${7:-$LIMPO}
PEDIDO=$6; [ -f "$PEDIDO" ] || PEDIDO=$FICHA/pedidos/$6.txt; [ -f "$PEDIDO" ] || { echo "não achei o pedido $6"; exit 1; }
if [ -z "$CONTINUA" ]; then
  rm -rf "$D"; mkdir -p "$D/home" "$LAB/casa"; git clone -q --bare "$ORIGEM" "$D/origem.git"; git clone -q "$D/origem.git" "$D/$SERVICO"
  if [ "$2" = com ]; then cp -r "$KRAKEN/agents" "$KRAKEN/skills" "$D/home/"; fi
fi
printf '[user]\n\tname = Pessoa Desenvolvedora\n\temail = dev@example.com\n[init]\n\tdefaultBranch = main\n' > "$LAB/casa/.gitconfig"
printf 'export JAVA_HOME=%s\nexport PATH=%s/bin:%s:/usr/local/bin:/usr/bin:/bin\nunset JAVA_TOOL_OPTIONS _JAVA_OPTIONS\n' "$J25" "$J25" "$(dirname "$(command -v mvn)")" | tee "$LAB/casa/.bashrc" > "$LAB/casa/.bash_profile"
[ "$5" != 0 ] && "$AQUI/servico.sh" subir "$5"
X=$D/sessao${N:-1}; mkdir -p "$X"
printf '%s\n' "LIBERTY_HOME=$WLP" "JAVA8_HOME=$J8" "MAVEN_OPTS=$OPCOES_DO_MAVEN-Xmx700m" MAVEN_ARGS=-ntp "${AMBIENTE[@]}" > "$X/ambiente"
[ -n "$LIVRES" ] || { LIVRES="${5%0}1 a ${5%0}9"; [ "$5" = 0 ] && LIVRES="9391 a 9399"; }
sed "s/PORTA_ANTIGO/$5/g; s/PORTA_NOVO/${PORTA_NOVO:-$((${5:-0} + 1))}/g; s/PORTAS_LIVRES/$LIVRES/g; s@DATA_DE_HOJE@$(date +%d/%m/%Y)@g" "$PEDIDO" > "$X/pedido.txt"
(nohup setsid "$AQUI/sessao.sh" "$X" "$D/$SERVICO" "$D/home" "$3" "$4" "$(cat "$X/pedido.txt")" > "$X/sessao.log" 2>&1 &)
[ -n "$COPILOT_GITHUB_TOKEN" ] && { echo "sessão com o modelo do GitHub Copilot: acompanhe $X/cli.log, e ela acaba quando aparecer $X/fim.txt"; exit 0; }
espera_pedido() { for _ in $(seq 1 60); do [ -f "$X/pedido-0001.json" ] && return 0; sleep 0.5; done; echo "o Copilot CLI não abriu: veja $X/cli.log"; return 1; }; espera_pedido
sed "s#PONTE#$AQUI#g; s#SESSAO#$X#g" "$AQUI/papel.md" > "$X/papel.md"; echo "instruções de quem faz o papel do modelo: $X/papel.md"
