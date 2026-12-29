#!/usr/bin/env python3
"""Um turno do modelo. Entrega a resposta (se vier pela entrada) e mostra as mensagens novas. Uso: turno.py PASTA [< resposta]"""
import glob, json, os, re, sys, time
P = sys.argv[1]; LIM = 24000; E = P + '/estado.json'
est = json.load(open(E, encoding='utf-8')) if os.path.exists(E) else {"feito": 0, "vistas": 0, "fila": "", "aberto": 0}
def salvar(): json.dump(est, open(E, 'w', encoding='utf-8'), ensure_ascii=False)
def sair(t): salvar(); print(t); sys.exit(0)
def pagina():
    if len(est['fila']) <= LIM: t, est['fila'] = est['fila'], ''; sair(t + '\n\n[SUA VEZ. Responda com turno.py e o bloco no formato combinado.]')
    k = est['fila'].rfind('\n', 0, LIM); k = k if k > 1000 else LIM; t, est['fila'] = est['fila'][:k], est['fila'][k:]
    sair(t + f'\n\n[CONTINUA: faltam {len(est["fila"])} caracteres. Rode turno.py de novo, sem resposta.]')
def ler(bruto, ferr):
    linhas = bruto.rstrip('\n').split('\n')
    if linhas[-1].strip() != '%%fim': raise ValueError('a resposta chegou cortada: falta a linha %%fim no fim do bloco. O marcador apareceu no meio dela?')
    bruto = '\n'.join(linhas[:-1])
    r = {"texto": "", "chamadas": []}; atual = None; nome = None; tipo = None; buf = []
    def fecha():
        nonlocal buf
        v = '\n'.join(buf); buf = []
        if atual == 'texto': r['texto'] += v.strip('\n')
        elif atual == 'arg':
            c = r['chamadas'][-1]; props = ferr.get(c['nome'], {}).get('properties', {}); t = props.get(nome, {}).get('type')
            if tipo == 'json' or (t in ('integer', 'number', 'boolean', 'array', 'object')):
                try: v = json.loads(v)
                except ValueError: raise ValueError(f'o argumento {nome} de {c["nome"]} pede {t or "JSON"}: escreva um valor JSON')
            c['args'][nome] = v
    for l in bruto.split('\n'):
        m = re.match(r'^%%(texto|chamada|arg|json)\b[ \t]*(\S*)[ \t]*$', l)
        if m:
            fecha(); k = m.group(1)
            if k == 'texto': atual = 'texto'
            elif k == 'chamada':
                if m.group(2) not in ferr: raise ValueError(f'a ferramenta "{m.group(2)}" não existe. Existem: ' + ', '.join(ferr))
                r['chamadas'].append({"nome": m.group(2), "args": {}}); atual = None
            else:
                if not r['chamadas']: raise ValueError('%%arg veio antes de %%chamada')
                atual, nome, tipo = 'arg', m.group(2), k
        elif atual: buf.append(l[1:] if l.startswith('%%%') else l)
        elif l.strip(): raise ValueError('há texto fora de bloco: ' + l[:80] + '. Comece com %%texto ou %%chamada')
    fecha()
    for c in r['chamadas']:
        f = [x for x in ferr[c['nome']].get('required', []) if x not in c['args']]; s = [x for x in c['args'] if x not in ferr[c['nome']].get('properties', {})]
        if f: raise ValueError(f'faltam argumentos em {c["nome"]}: {", ".join(f)}')
        if s: raise ValueError(f'a ferramenta {c["nome"]} não aceita o argumento {", ".join(s)}. Tire esse bloco %%arg e mande de novo')
    if not r['chamadas'] and not r['texto']: raise ValueError('resposta vazia')
    return r
bruto = '' if sys.stdin.isatty() else sys.stdin.read()
if bruto.endswith('\n'): bruto = bruto[:-1]
if bruto.strip():
    if est['fila']: sair('[Ainda há mensagem para ler. Rode turno.py sem resposta primeiro. Sua resposta não foi enviada.]')
    if not est['aberto']: sair('[Nenhum pedido esperando resposta. Rode turno.py sem resposta.]')
    ped = json.load(open(f'{P}/pedido-{est["aberto"]:04d}.json', encoding='utf-8')); ferr = {t['function']['name']: t['function'].get('parameters', {}) for t in ped.get('tools', [])}
    try: r = ler(bruto, ferr)
    except ValueError as e: sair(f'[FORMATO RECUSADO: {e}. Corrija e mande de novo. Nada foi enviado.]')
    a = f'{P}/resposta-{est["aberto"]:04d}.json'; json.dump(r, open(a + '.tmp', 'w', encoding='utf-8'), ensure_ascii=False); os.rename(a + '.tmp', a)
    est['feito'], est['aberto'] = est['aberto'], 0; salvar()
elif est['fila']: pagina()
elif est['aberto']: sair('[É a sua vez, e nada mudou. Mande a resposta.]')
ate = time.time() + 105
while time.time() < ate:
    i = est['feito'] + 1; f = f'{P}/pedido-{i:04d}.json'
    if os.path.exists(f):
        ped = json.load(open(f, encoding='utf-8')); ms = ped['messages']; sb = []
        tx = lambda c: c if isinstance(c, str) else '\n'.join(x.get('text', '[imagem]') for x in c or [])
        if est['vistas'] == 0 or len(ms) < est['vistas']:
            if est['vistas']: sb.append('[A conversa foi resumida pelo Copilot CLI. O que vale agora é o que vem abaixo.]\n'); est['vistas'] = 0
            sb.append('=== FERRAMENTAS ===')
            for t in ped.get('tools', []):
                g = t['function']; pr = g.get('parameters', {}); sb.append(f'## {g["name"]}\n{g.get("description", "").strip()}')
                for k, v in pr.get('properties', {}).items(): sb.append(f'- {k} ({v.get("type", "?")}{", obrigatório" if k in pr.get("required", []) else ""}): {v.get("description", "")}')
        for m in ms[est['vistas']:]:
            if m['role'] == 'assistant': continue
            sb.append(f'=== {({"system": "INSTRUÇÕES DO SISTEMA", "user": "USUÁRIO", "tool": "RESULTADO DA FERRAMENTA"}).get(m["role"], m["role"])} ===\n{tx(m["content"])}')
        est['vistas'] = len(ms); est['aberto'] = i; est['fila'] = '\n\n'.join(sb); pagina()
    if os.path.exists(P + '/fim.txt'): sair('[FIM. O Copilot CLI encerrou a sessão. Pare aqui.]')
    time.sleep(0.2)
sair('[AINDA RODANDO: a ferramenta não terminou. Rode turno.py de novo, sem resposta.]')
