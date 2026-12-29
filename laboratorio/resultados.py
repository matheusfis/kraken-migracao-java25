#!/usr/bin/env python3
"""Monta os resultados dos evals a partir das notas em evals/resultados/notas.

    resultados.py                      confere as notas contra os graders e refaz a tabela do README de evals/resultados
    resultados.py --visualizador PASTA escreve as rodadas no formato que o aggregate_benchmark e o visualizador do skill-creator leem

Cada nota é um JSON: eval, servico, modelo, com_kraken, tokens, ms, notas [[grader, passou, evidência]], extra, se houver, e rodada,
quando o mesmo eval rodou de novo depois de uma correção.
"""
import json, re, sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
EVALS, SAIDA = RAIZ / 'evals', RAIZ / 'evals/resultados'
ORDEM = ['lib-escreve', 'lib-implementa', 'escreve', 'implementa', 'acha', 'audita', 'libs']
VEZ = {'lib-escreve': 5, 'lib-implementa': 6, 'libs': 4}  # as libs vêm depois do serviço


def corpo(arquivo):
    return re.sub(r'\A---\n.*?\n---\n', '', arquivo.read_text(encoding='utf-8'), flags=re.S).strip()


def numero(n):
    return f'{n:,}'.replace(',', '.')


def ler():
    notas = []
    for f in sorted((SAIDA / 'notas').glob('*.json')):
        n = json.loads(f.read_text(encoding='utf-8'))
        graders = {g.stem: corpo(g) for g in sorted((EVALS / n['eval'] / 'graders').glob('*.md'))}
        dados = [x[0] for x in n['notas']]
        if n['com_kraken'] and dados != list(graders) or not set(dados) <= set(graders):
            sys.exit(f'{f.name}: as notas {dados} não batem com os graders {list(graders)}')
        notas.append((f.stem, n, graders))
    etapa = lambda e: next(VEZ.get(o, i - 2) for i, o in enumerate(ORDEM) if o in e)
    return sorted(notas, key=lambda x: (not x[1]['com_kraken'], etapa(x[1]['eval']), x[1]['servico'], x[0]))


def tabela(notas):
    linhas = ['| Eval | Serviço | Modelo | Passou | Não passou | Tokens | Minutos |', '|---|---|---|---|---|---|---|']
    for nome, n, _ in notas:
        if n['com_kraken']:
            falhou = [g.split('-', 1)[1].replace('-', ' ') for g, ok, _ in n['notas'] if not ok]
            linhas.append(f"| [{n['eval']}](notas/{nome}.json){', ' + n['rodada'] if n.get('rodada') else ''} | {n['servico']} | {n['modelo']} | {len(n['notas']) - len(falhou)} de {len(n['notas'])} | "
                          f"{'; '.join(falhou) or 'nada'} | {numero(n['tokens'])} | {str(round(n['ms'] / 60000, 1)).replace('.', ',')} |")
    return '\n'.join(linhas)


def visualizador(notas, pasta):
    iguais = {}
    for _, n, _ in notas: iguais.setdefault((n['eval'], n['com_kraken']), []).append(n)
    for nome, n, graders in notas:
        caso = pasta / n['eval']
        rodada = caso / ('with_skill' if n['com_kraken'] else 'without_skill')
        irmas = iguais[n['eval'], n['com_kraken']]
        if len(irmas) > 1: rodada = rodada / f'run-{next(i for i, x in enumerate(irmas) if x is n) + 1}'
        (rodada / 'outputs').mkdir(parents=True, exist_ok=True)
        escrever = lambda f, d: f.write_text(json.dumps(d, ensure_ascii=False, indent=1), encoding='utf-8')
        escrever(caso / 'eval_metadata.json', {'eval_name': n['eval'], 'prompt': corpo(EVALS / n['eval'] / 'prompt.md'), 'assertions': list(graders.values())})
        escrever(rodada / 'timing.json', {'total_tokens': n['tokens'], 'duration_ms': n['ms'], 'total_duration_seconds': round(n['ms'] / 1000, 1)})
        certos = sum(1 for x in n['notas'] if x[1])
        escrever(rodada / 'grading.json', {'expectations': [{'text': graders[g], 'passed': ok, 'evidence': e} for g, ok, e in n['notas']],
                                           'summary': {'passed': certos, 'failed': len(n['notas']) - certos, 'total': len(n['notas']), 'pass_rate': round(certos / len(n['notas']), 2)}})
        texto = f"# {n['eval']}\n\nServiço {n['servico']}, modelo {n['modelo']}{', ' + n['rodada'] if n.get('rodada') else ''}, {'com' if n['com_kraken'] else 'sem'} o Kraken.\n\n"
        texto += '\n'.join(f"- {'Passou' if ok else 'NÃO PASSOU'}: {graders[g]}\n  {e}." for g, ok, e in n['notas']) + (f"\n\n{n['extra']}.\n" if n.get('extra') else '\n')
        (rodada / 'outputs/resultado.md').write_text(texto, encoding='utf-8')


if __name__ == '__main__':
    notas = ler()
    if sys.argv[1:2] == ['--visualizador']:
        visualizador(notas, Path(sys.argv[2]))
    else:
        pagina = SAIDA / 'README.md'
        texto = pagina.read_text(encoding='utf-8')
        novo = re.sub(r'(<!-- tabela -->\n).*?(\n<!-- fim da tabela -->)', lambda m: m.group(1) + tabela(notas) + m.group(2), texto, flags=re.S)
        pagina.write_text(novo, encoding='utf-8')
    print(f'{len(notas)} notas conferidas')
