"""Chama um serviço que só declara a lib portaria e guarda ou confere o que a lib faz na resposta.
Uso: python3 prova.py gravar|conferir URL [canais]. URL é o endereço até /v1. "canais" usa a lista de CANAIS_PERMITIDOS da prova, no lugar da padrão."""
import http.client
import json
import os
import sys
import threading
import urllib.parse

APP = ("X-Canal", "APP")
JSON = ("Content-Type", "application/json")
# nome, método, caminho, cabeçalhos, corpo do pedido, o que comparar: tudo, sem o corpo (erro do próprio framework) ou só o status
CASOS = [
    ("canal minúsculo", "GET", "/contas", [("X-Canal", "app")], None, "tudo"),
    ("canal com espaço em volta", "GET", "/contas", [("X-Canal", "  web ")], None, "tudo"),
    ("sem canal", "GET", "/contas", [], None, "tudo"),
    ("canal desconhecido", "GET", "/contas", [("X-Canal", "Fax")], None, "tudo"),
    ("canal com aspas", "GET", "/contas", [("X-Canal", 'F"AX')], None, "tudo"),
    ("canal vazio", "GET", "/contas", [("X-Canal", "")], None, "tudo"),
    ("canal em duas linhas", "GET", "/contas", [APP, ("X-Canal", "WEB")], None, "tudo"),
    ("POST com canal", "POST", "/contas", [APP, JSON], "{}", "tudo"),
    ("POST sem canal", "POST", "/contas", [JSON], "{}", "tudo"),
    ("regra recusada, com acento", "GET", "/contas/saldo", [("X-Canal", "WEB")], None, "tudo"),
    ("regra recusada, com aspas", "GET", "/contas/limite", [("X-Canal", "AGENCIA")], None, "tudo"),
    ("regra, sem canal", "GET", "/contas/saldo", [], None, "tudo"),
    ("rota que escreve Cache-Control", "GET", "/contas/guardado", [APP], None, "tudo"),
    ("erro montado pelo serviço com Erros", "GET", "/contas/bloqueada", [APP], None, "tudo"),
    ("404 da própria rota", "GET", "/contas/sumida", [APP], None, "sem corpo"),
    ("endereço que não existe, sem canal", "GET", "/nada", [], None, "sem corpo"),
    ("endereço que não existe, com canal", "GET", "/nada", [APP], None, "sem corpo"),
    ("verbo errado, sem canal", "DELETE", "/contas", [], None, "sem corpo"),
    ("verbo errado, com canal", "DELETE", "/contas", [APP], None, "sem corpo"),
    ("Accept que a rota não atende", "GET", "/contas", [("Accept", "image/png")], None, "sem corpo"),
    ("tipo de corpo que a rota não lê", "POST", "/contas", [("Content-Type", "text/xml")], "<x/>", "sem corpo"),
    ("HEAD", "HEAD", "/contas", [APP], None, "sem corpo"),
    ("erro que ninguém trata", "GET", "/contas/falha", [APP], None, "status"),
]
CANAIS = [("canal " + c, "GET", "/contas", [("X-Canal", c)], None, "tudo") for c in ("APP", "PARCEIRO", "TOTEM", "WEB")]
DA_LIB = ("cache-control", "x-canal-atendido", "x-codigo-erro")


def chamar(base, metodo, caminho, cabecalhos, corpo):
    u = urllib.parse.urlsplit(base)
    c = http.client.HTTPConnection(u.hostname, u.port, timeout=20)
    c.putrequest(metodo, u.path + caminho)
    for nome, valor in cabecalhos:
        c.putheader(nome, valor)
    dados = corpo.encode() if corpo is not None else None
    if dados is not None:
        c.putheader("Content-Length", str(len(dados)))
    c.endheaders(dados)
    r = c.getresponse()
    texto = r.read().decode("utf-8", "replace")
    achado = {"status": r.status, "corpo": texto, "tipo": (r.getheader("Content-Type") or "").lower().replace(" ", "")}
    if achado["tipo"].startswith("text/plain"):
        achado["tipo"] = "text/plain"      # o charset do texto da rota é assunto do serviço, e não da lib
    for h in DA_LIB:
        achado[h] = [v for n, v in r.getheaders() if n.lower() == h]
    c.close()
    return achado


def parte(achado, quanto):
    if quanto == "status":
        return {"status": achado["status"]}
    return {k: v for k, v in achado.items() if quanto == "tudo" or k not in ("corpo", "tipo")}


def juntas(base):
    """Vários canais ao mesmo tempo: o canal de uma chamada não pode aparecer em outra."""
    canais, erros = ["APP", "WEB", "AGENCIA", None], []

    def uma(n):
        canal = canais[n % 4]
        r = chamar(base, "GET", "/contas/lento" if canal else "/nada", [("X-Canal", canal)] if canal else [], None)
        certo = r["corpo"] == f"{canal}={canal}" and r["x-canal-atendido"] == [canal] if canal else r["x-canal-atendido"] == []
        if not certo:
            erros.append((canal, r["status"], r["corpo"][:60], r["x-canal-atendido"]))

    for volta in range(10):
        fios = [threading.Thread(target=uma, args=(volta + i,)) for i in range(40)]
        [f.start() for f in fios]
        [f.join() for f in fios]
    return erros


acao, base = sys.argv[1], sys.argv[2]
canais = len(sys.argv) > 3 and sys.argv[3] == "canais"
arquivo = os.path.join(os.path.dirname(os.path.abspath(__file__)), "gabarito-canais.json" if canais else "gabarito.json")
agora = {nome: parte(chamar(base, m, c, h, b), quanto) for nome, m, c, h, b, quanto in (CANAIS if canais else CASOS)}
if acao == "gravar":
    with open(arquivo, "w", encoding="utf-8") as f:
        json.dump(agora, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(len(agora), "respostas gravadas em", os.path.basename(arquivo))
else:
    with open(arquivo, encoding="utf-8") as f:
        antes = json.load(f)
    diferentes = 0
    for nome, a in antes.items():
        troca = [f"{k}: {a[k]!r} -> {agora[nome][k]!r}" for k in a if a[k] != agora[nome][k]]
        diferentes += bool(troca)
        if troca:
            print("DIFERENTE", nome + ":", "; ".join(troca))
    print(len(antes) - diferentes, "de", len(antes), "iguais ao Liberty")
    if diferentes and not canais:
        sys.exit(1)
if not canais:
    e = juntas(base)
    print("400 chamadas ao mesmo tempo,", len(e), "com o canal de outra", e[:3] if e else "")
    sys.exit(1 if e else 0)
