#!/usr/bin/env python3
"""Planta defeitos na migração que o auditor recebe. Cada um é uma troca de texto no porte certo de servicos/SERVICO/porte.

  defeitos.py SERVICO PASTA_DO_REPOSITORIO LETRA|CÓDIGO...      uma letra só, como P, planta o grupo inteiro

Os defeitos ficam em servicos/SERVICO/defeitos.py:
  DEFEITOS = {código: (arquivo, trecho certo, trecho com defeito)}, ou (arquivo, [(certo, com defeito), ...], None)
  DESVIO = {código: linha do desvios.md que tenta esconder o defeito}
"""
import pathlib, runpy, sys


def plantar(servico, repo, pedidos):
    dados = runpy.run_path(str(pathlib.Path(__file__).parent / "servicos" / servico / "defeitos.py"))
    for c in [c for c in dados["DEFEITOS"] if c in pedidos or c[0] in pedidos]:
        arquivo, antes, depois = dados["DEFEITOS"][c]
        f = pathlib.Path(repo, arquivo)
        t = f.read_text(encoding="utf-8")
        for a, b in (antes if depois is None else [(antes, depois)]):
            if t.count(a) != 1:
                sys.exit(f"{c}: o trecho aparece {t.count(a)} vezes em {arquivo}: {a[:80]}")
            t = t.replace(a, b)
        f.write_text(t, encoding="utf-8")
        if c in dados["DESVIO"]:
            d = pathlib.Path(repo, "openspec/changes/migrar-java25/desvios.md")
            d.write_text(d.read_text(encoding="utf-8").rstrip("\n") + "\n" + dados["DESVIO"][c], encoding="utf-8")
        print("plantado", c, "em", arquivo)


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    plantar(sys.argv[1], sys.argv[2], sys.argv[3:])
