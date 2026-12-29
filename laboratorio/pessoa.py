#!/usr/bin/env python3
"""Faz o papel da pessoa nas rodadas de teste. Só serve para o laboratório: em uma migração de verdade, quem aprova é gente.

  pessoa.py responder PASTA_DO_REPOSITORIO                      responde às dúvidas previstas em servicos/NOME/pessoa.json, confirma as libs da empresa, assina os desvios dela e mostra as dúvidas que sobraram
  pessoa.py aprovar PASTA_DO_REPOSITORIO URL_DO_ANTIGO [JAVA] [--tudo]   roda o Espec.java aprovar em um terminal de mentira e responde às perguntas
  pessoa.py juntar PASTA_DO_REPOSITORIO                         faz commit do que mudou e leva a branch atual para a main da origem, como o merge do pull request
"""
import datetime, json, os, pty, re, subprocess, sys

MUDANCA = "openspec/changes/migrar-java25"
ESPEC = MUDANCA + "/ferramentas/Espec.java"
NOME = "Pessoa Revisora"
RESPOSTAS = [(b"nome e sobrenome: ", NOME.encode() + b"\n"), (b"para confirmar: ", b"APROVO\n")]


def ficha(repo):
    """As respostas da pessoa para o serviço da rodada, que tem o nome da pasta do repositório."""
    aqui = os.path.dirname(os.path.abspath(__file__))
    return json.load(open(os.path.join(aqui, "servicos", os.path.basename(os.path.normpath(repo)), "pessoa.json"), encoding="utf-8"))


def responder(repo):
    hoje, f = datetime.date.today().strftime("%d/%m/%Y"), ficha(repo)
    p, d = os.path.join(repo, MUDANCA, "proposal.md"), os.path.join(repo, MUDANCA, "desvios.md")
    linhas = open(p, encoding="utf-8").read().split("\n")
    for i, l in enumerate(linhas):
        m = re.match(r"- \[ \] DUVIDA-(\d\d):", l)
        if not m:
            continue
        # As cinco primeiras valem para todo serviço. As outras são do agente, e a ficha responde pelo assunto.
        r = f["duvidas"].get(m.group(1)) or next((x for busca, x in f["outras"] if re.search(busca, l, re.I)), None)
        if r:
            linhas[i] = l.replace("- [ ]", "- [x]", 1).rstrip() + f" Resposta: {r} ({NOME}, {hoje})"
            if m.group(1) not in f["duvidas"]:
                print("RESPONDIDA PELO ASSUNTO, confira:", linhas[i])
    open(p, "w", encoding="utf-8").write("\n".join(linhas))
    e = os.path.join(repo, MUDANCA, "design.md")
    t = open(e, encoding="utf-8").read()
    t, n = re.subn(r"(?m)^([ \t]*(?:- )?Libs da empresa:).*PREENCHER.*$", lambda m: f"{m.group(1)} {f['libs']}. Confirmado por: {NOME}", t)
    if n:
        open(e, "w", encoding="utf-8").write(t)
    t = open(d, encoding="utf-8").read().replace("PREENCHER-NOME", NOME).replace("PREENCHER-DATA", hoje).rstrip("\n")
    for c, casos, onde, antes, depois, motivo in f["desvios"]:
        if c not in t:
            t += f"\n| {c} | `{casos}` | `{onde}` | {antes} | {depois} | {motivo} | {NOME} | {hoje} |"
    open(d, "w", encoding="utf-8").write(t + "\n")
    print("Sobrou para você responder, na própria linha do proposal.md:")
    print("\n".join(l for l in linhas if l.startswith("- [ ]")) or "nada")
    return 0


def aprovar(repo, antigo, java="java", *mais):
    pid, fd = pty.fork()
    if pid == 0:
        os.chdir(repo)
        for v in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS"):
            os.environ.pop(v, None)
        os.execvp(java, [java, ESPEC, "aprovar", "--antigo", antigo, *mais])
    faltam, visto = list(RESPOSTAS), b""
    while True:
        try:
            parte = os.read(fd, 4096)
        except OSError:
            break
        if not parte:
            break
        sys.stdout.buffer.write(parte)
        sys.stdout.flush()
        visto += parte
        if faltam and visto.endswith(faltam[0][0]):
            os.write(fd, faltam.pop(0)[1])
    return os.waitstatus_to_exitcode(os.waitpid(pid, 0)[1])


def git(repo, *args):
    r = subprocess.run(["git", "-C", repo, "-c", "user.name=" + NOME, "-c", "user.email=revisora@example.com", *args], capture_output=True, text=True)
    if r.returncode:
        sys.exit("git " + " ".join(args) + ": " + r.stderr.strip())
    return r.stdout.strip()


def juntar(repo):
    if not os.path.exists(os.path.join(repo, MUDANCA, "aprovacao.md")):
        sys.exit("A especificação ainda não foi aprovada: rode pessoa.py aprovar e veja se ele gravou a aprovação.")
    ramo = git(repo, "rev-parse", "--abbrev-ref", "HEAD")
    if git(repo, "status", "--short"):
        git(repo, "add", "-A")
        git(repo, "commit", "-q", "-m", "Revisa e aprova a especificação")
    git(repo, "push", "-q", "origin", ramo)
    git(repo, "switch", "-q", "main")
    git(repo, "merge", "-q", "--no-ff", "-m", "Junta " + ramo + " (revisado por outra pessoa)", ramo)
    git(repo, "push", "-q", "origin", "main")
    print(git(repo, "log", "--oneline", "-4"))
    return 0


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("responder", "aprovar", "juntar"):
        sys.exit(__doc__)
    sys.exit({"responder": responder, "aprovar": aprovar, "juntar": juntar}[sys.argv[1]](*sys.argv[2:]))
