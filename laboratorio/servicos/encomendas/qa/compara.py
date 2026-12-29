#!/usr/bin/env python3
"""Comparador do QA, independente do Kraken. HTTP cru por socket.
gravar PORTA ARQ | comparar ARQ_A ARQ_B"""
import json, re, socket, sys, time, zlib
B = '/encomendas/api/v2'; J = {'Content-Type': 'application/json'}; P = {**J, 'X-Parceiro': 'loja-azul'}
C = []
def c(nome, met, cam, h=None, corpo=b'', ver='1.1'):
    C.append((nome, met, cam, h or {}, corpo.encode() if isinstance(corpo, str) else corpo, ver))
ok = '{"destinatario":"Zé da Silva","cep":"01310100","peso":1.5}'
def novo(**k): d = json.loads(ok); d.update(k); return json.dumps({a: b for a, b in d.items() if b != '-'})
G = lambda n, cam, h=None: c(n, 'GET', B + cam, h)
G('lista', '/encomendas'); G('lista-barra', '/encomendas/'); G('lista-p2', '/encomendas?pagina=2'); G('lista-p0', '/encomendas?pagina=0'); G('lista-p-ruim', '/encomendas?pagina=x')
G('lista-p-vazia', '/encomendas?pagina='); G('lista-tam-51', '/encomendas?tamanho=51'); G('lista-tam-50', '/encomendas?tamanho=50'); G('lista-tam-esp', '/encomendas?tamanho=%203'); G('lista-tam+', '/encomendas?tamanho=+3'); G('lista-tam%2B', '/encomendas?tamanho=%2B3')
for n, d in {'barra': '2026/02/27', 'iso': '2026-02-27', 'ing': 'Feb%2027%202026', 'gmt': 'Fri,%2027%20Feb%202026%2000:16:42%20GMT', 'br': '27/02/2026', 'ms': '1772151402000', 'vazia': '', 'lixo': 'abc', 'hora': '2026/02/26%2021:16:42', 'hora2':'2026/02/26%2021:16:43', 'epoca': '1970/01/01'}.items(): G('desde-' + n, '/encomendas?desde=' + d)
for n, d in {'um': 'EXPRESSA', 'dois': 'EXPRESSA&modalidade=NORMAL', 'virg': 'EXPRESSA,NORMAL', 'minus': 'expressa', 'vazio': '', 'nome': 'Expressa', 'esp': 'EXPRESSA%20'}.items(): G('mod-' + n, '/encomendas?modalidade=' + d)
G('nome-acento', '/encomendas?nome=concei%C3%A7%C3%A3o'); G('nome-latin', '/encomendas?nome=concei%E7%E3o'); G('nome-mais', '/encomendas?nome=bom+%26'); G('nome-link-acento', '/encomendas?nome=o&tamanho=1&pagina=2'); G('nome-link-encod', '/encomendas?nome=%C3%A9&tamanho=1&x=a%20b+c'); G('nome-ponto-virg', '/encomendas?nome=o;modalidade=NORMAL')
for n in ('1001', '1002', '1003', '1004', '9', 'abc', '1002;campos=eventos', '1002;campos=x', '1002;campos=eventos;campos=y', '01002', '+1002', '-1', '9223372036854775808', '1002.json', '1002/', '1002%20', '%31002', '1002?x=1'): G('busca-' + n, '/encomendas/' + n)
G('busca-ims', '/encomendas/1002', {'If-Modified-Since': 'Fri, 27 Feb 2030 00:00:00 GMT'}); G('busca-range', '/encomendas/1002', {'Range': 'bytes=0-9'})
for a in ('application/xml', 'text/html', 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8', 'application/*', 'application/json;charset=UTF-8', 'application/json;q=0', 'application/problem+json', 'lixo', ''): G('accept-' + a, '/encomendas/1002', {'Accept': a})
for v in ('1.1', '1.0'):
    c('http-' + v, 'GET', B + '/encomendas/1001', {}, b'', v)
for m in ('HEAD', 'OPTIONS', 'TRACE', 'FOO', 'POST', 'PATCH', 'DELETE'):
    c('verbo-lista-' + m, m, B + '/encomendas'); 
for m in ('HEAD', 'OPTIONS', 'POST'): c('verbo-busca-' + m, m, B + '/encomendas/1001'); c('verbo-rastreio-' + m, m, B + '/rastreio/1001'); c('verbo-versao-' + m, m, '/encomendas/versao'); c('verbo-etiq-' + m, m, B + '/encomendas/1001/etiqueta'); c('verbo-estatico-' + m, m, '/encomendas/docs/servicos.json'); c('verbo-cota-' + m, m, B + '/cotacoes')
# cotações
q = '/cotacoes?dia=1772150400000&cep=01310100'
G('cota', q)
for m in range(1, 13): G(f'cota-mes-{m}', f'/cotacoes?cep=01310100&dia={1767625200000 + m * 2629800000}')
for n, x in {'peso': '&peso=2.5', 'peso-neg': '&peso=-3', 'peso-virg': '&peso=2,5', 'peso-vazio': '&peso=', 'peso-exp': '&peso=1e2', 'peso-grande': '&peso=1234567.891', 'peso-nan': '&peso=NaN', 'peso-inf': '&peso=Infinity', 'peso-d': '&peso=2.5d', 'peso-hex': '&peso=0x1p3', 'peso-min': '&peso=2.0E-3', 'peso-2e23': '&peso=2.0E23', 'mod': '&modalidade=EXPRESSA', 'mod-ruim': '&modalidade=X', 'mod-vazia': '&modalidade=', 'vol': '&volumes=x', 'vol-vazio': '&volumes=', 'cep-dup': '&cep=00000000'}.items(): G('cota-' + n, q + x)
G('cota-dia-ruim', '/cotacoes?cep=01310100&dia=x'); G('cota-sem-cep', '/cotacoes'); G('cota-404', '/cotacoes?dia=1&cep=00000000'); G('cota-503', '/cotacoes?dia=1&cep=99999999'); G('cota-dia-antigo', '/cotacoes?dia=-2208988800000&cep=01310100')
G('cota-cep-barra', '/cotacoes?dia=1&cep=01%2F2'); G('cota-cep-esp', '/cotacoes?dia=1&cep=01%20310'); G('cota-cep-acento', '/cotacoes?dia=1&cep=%C3%A7'); G('cota-cep-chave', '/cotacoes?dia=1&cep=%7Ba%7D')
for n, k in {'loja': 'loja=azul', 'aspas': 'loja="a zul"', 'duas': 'x=1; loja=v1; loja=v2', 'vazia': 'loja=', 'versao': '$Version=1; loja=az; $Path=/', 'encod': 'loja=a%20b', 'igual': 'loja=a=b'}.items(): G('cookie-' + n, q, {'Cookie': k})
G('canal', q, {'X-Canal': 'app'}); G('canal-vazio', q, {'X-Canal': ''}); G('canal-bloq', '/encomendas', {'X-Canal': 'bloqueado'}); G('canal-bloq-json', '/encomendas', {'X-Canal': 'bloqueado', 'Accept': 'application/json'})
for n, e in {'fraca': 'W/"8f18200e"', 'forte': '"8f18200e"', 'outra': '"x"', 'estrela': '*', 'lista': '"x", W/"8f18200e"', 'crua': '8f18200e'}.items(): G('inm-' + n, q, {'If-None-Match': e}); G('im-' + n, q, {'If-Match': e})
F = {'Content-Type': 'application/x-www-form-urlencoded'}
for n, x in {'ok': 'cep=01310100&modalidade=EXPRESSA', 'peso': 'cep=01310100&modalidade=NORMAL&peso=2.55', 'peso-grande': 'cep=01310100&modalidade=NORMAL&peso=123456789', 'peso-ruim': 'cep=01310100&modalidade=NORMAL&peso=x', 'sem-mod': 'cep=01310100', 'sem-cep': 'modalidade=NORMAL', 'vazio': '', '404': 'cep=00000000&modalidade=NORMAL', 'encod': 'cep=01%33&modalidade=MESMO_DIA', 'dup': 'cep=1&cep=2&modalidade=NORMAL'}.items(): c('form-' + n, 'POST', B + '/cotacoes', F, x)
c('form-query', 'POST', B + '/cotacoes?cep=01310100&modalidade=EXPRESSA', F, 'peso=1'); c('form-charset', 'POST', B + '/cotacoes', {'Content-Type': 'application/x-www-form-urlencoded;charset=ISO-8859-1'}, 'cep=%E7&modalidade=NORMAL'); c('form-sem-tipo', 'POST', B + '/cotacoes', {}, 'cep=1&modalidade=NORMAL'); c('form-json', 'POST', B + '/cotacoes', J, '{}'); c('form-put', 'PUT', B + '/cotacoes', F, 'cep=1')
c('form-override', 'POST', B + '/cotacoes', {**F, 'X-HTTP-Method-Override': 'GET'}, 'cep=1')
# etiquetas
for n in ('1001', '1002', '1003', '9', 'abc'): G('etiq-' + n, f'/encomendas/{n}/etiqueta')
G('etiq-json', '/encomendas/1003/etiqueta', {'Accept': 'application/json'}); G('etiq-latin', '/encomendas/1001/etiqueta', {'Accept': 'text/plain;charset=ISO-8859-1'}); G('etiq-achar', '/encomendas/1001/etiqueta', {'Accept-Charset': 'ISO-8859-1'})
for n in ('a.csv', 'a.zpl', 'a%20b.csv', 'a.b.csv', 'a.pdf', '.csv', '%C3%A7.csv', 'a.CSV', 'a%22b.csv'):
    for num in ('1001', '1003'): G(f'arq-{num}-{n}', f'/encomendas/{num}/etiqueta/{n}')
for e in ('gzip', 'gzip, deflate, br', 'identity', 'gzip;q=0'): G('arq-ae-' + e, '/encomendas/1003/etiqueta/a.csv', {'Accept-Encoding': e}); G('lista-ae-' + e, '/encomendas', {'Accept-Encoding': e})
G('arq-range', '/encomendas/1001/etiqueta/a.csv', {'Range': 'bytes=0-3'})
# rastreio
for n in ('1001', '1002', '9', 'xx', '%201001%20', '1001/', '1001/espera', '9/espera', 'x/espera', '1001/mapa/a', '1001/mapa/a/b%20c', '1001/mapa/a%2Fb', '1001/mapa/', '1001/mapa/%C3%A7', '1001/mapa/a/', '1001/mapa/a?x=1', '1001/mapa/a//b', '1001;v=1'): G('rastreio-' + n, '/rastreio/' + n)
G('rastreio-json', '/rastreio/1002', {'Accept': 'application/json'}); G('rastreio-ambos', '/rastreio/1002', {'Accept': 'application/json;q=0.9,text/plain;q=0.8'}); G('rastreio-xml', '/rastreio/1002', {'Accept': 'application/xml'})
G('sessao-1', '/rastreio/1001', {'Cookie': '@SESSAO'}); G('sessao-2', '/rastreio/1002', {'Cookie': '@SESSAO'}); G('sessao-falsa', '/rastreio/1002', {'Cookie': 'JSESSIONID=nada'})
# estáticos, servlet, web.xml
for p in ('', '/', '/index.html', '/docs/servicos.json', '/docs/', '/docs', '/docs/nada.json', '/nada', '/api', '/api/', '/api/v2', '/api/v2/', '/api/v2/nada', '/api/nada', '/versao', '/versao/', '/versao/x/y%20z', '/versao/%C3%A7', '/versaox', '/WEB-INF/web.xml', '/docs/../index.html', '/docs/nao-encontrado.json', '/INDEX.html', '/docs/servicos.json?x=1'): c('web-' + p, 'GET', '/encomendas' + p)
c('web-ims', 'GET', '/encomendas/index.html', {'If-Modified-Since': 'Fri, 27 Feb 2099 00:00:00 GMT'}); c('web-range', 'GET', '/encomendas/index.html', {'Range': 'bytes=0-9'}); c('versao-post', 'POST', '/encomendas/versao', {}, 'x'); c('versao-canal-bloq', 'GET', '/encomendas/versao', {'X-Canal': 'bloqueado'})
# escritas
post = lambda n, corpo, h=P: c('post-' + n, 'POST', B + '/encomendas', h, corpo)
post('sem-parceiro', ok, J); post('parceiro-ruim', ok, {**J, 'X-Parceiro': 'çã'}); post('parceiro-vazio', ok, {**J, 'X-Parceiro': ''}); post('ok', ok); post('ok-charset', ok, {**P, 'Content-Type': 'application/json; charset=UTF-8'}); post('latin', ok.encode('latin-1'), {**P, 'Content-Type': 'application/json; charset=ISO-8859-1'}); post('latin-sem-dizer', ok.encode('latin-1')); post('sem-tipo', ok, {'X-Parceiro': 'loja-azul'}); post('tipo-texto', ok, {**P, 'Content-Type': 'text/plain'}); post('tipo-mais-json', ok, {**P, 'Content-Type': 'application/vnd.x+json'})
for n, k in {'peso-texto': dict(peso='1.5'), 'peso-vazio': dict(peso=''), 'peso-nulo': dict(peso=None), 'peso-0': dict(peso=0), 'peso-neg': dict(peso=-1), 'peso-bool': dict(peso=True), 'vol-frac': dict(volumes=2.7), 'vol-texto': dict(volumes='3'), 'vol-vazio': dict(volumes=''), 'vol-nulo': dict(volumes=None), 'vol-gigante': dict(volumes=9999999999), 'valor-texto': dict(valor='10.50'), 'valor-vazio': dict(valor=''), 'valor-virg': dict(valor='10,50'), 'seg-texto': dict(seguro='true'), 'seg-Sim': dict(seguro='sim'), 'seg-1': dict(seguro=1), 'seg-0': dict(seguro=0), 'seg-nulo': dict(seguro=None), 'seg-True': dict(seguro='True'), 'mod-ruim': dict(modalidade='X'), 'mod-minus': dict(modalidade='normal'), 'mod-num': dict(modalidade=1), 'mod-num-fora': dict(modalidade=7), 'mod-vazia': dict(modalidade=''), 'mod-nula': dict(modalidade=None), 'mod-texto1': dict(modalidade='1'), 'col-iso': dict(coleta='2026-01-05T10:00:00Z'), 'col-dia': dict(coleta='2026-01-05'), 'col-ms': dict(coleta=1767600000000), 'col-mstexto': dict(coleta='1767600000000'), 'col-off': dict(coleta='2026-01-05T10:00:00-0300'), 'col-off2': dict(coleta='2026-01-05T10:00:00-03:00'), 'col-sem-z': dict(coleta='2026-01-05T10:00:00'), 'col-rfc': dict(coleta='Mon, 05 Jan 2026 10:00:00 GMT'), 'col-ruim': dict(coleta='5/1/2026'), 'col-vazia': dict(coleta=''), 'cep-num': dict(cep=13101000), 'cep-curto': dict(cep='1'), 'dest-nulo': dict(destinatario=None), 'dest-curto': dict(destinatario='ab'), 'dest-obj': dict(destinatario={}), 'dest-lista': dict(destinatario=['a']), 'desconhecido': dict(outro=1), 'caixa': dict(CEP='01310100'), 'extras': dict(extras={'z': 'ç', 'a': 1, 'n': None}), 'extras-nulo': dict(extras=None), 'extras-obj': dict(extras={'a': {}}), 'emoji': dict(destinatario='Ana 😀 x')}.items(): post(n, novo(**k))
for n, x in {'vazio': '', 'nulo': 'null', 'lista': '[]', 'lista1': f'[{ok}]', 'texto': '"a"', 'quebrado': ok[:-1], 'sobra': ok + ' x', 'dois': ok + ok, 'coment': '/*a*/' + ok, 'aspas-simples': ok.replace('"', "'"), 'virgula': ok[:-1] + ',}', 'dup': ok[:-1] + ',"peso":9}', 'bom': '\ufeff' + ok, 'nan': ok.replace('1.5', 'NaN'), 'zero-esq': ok.replace('1.5', '01.5'), 'valor-exp': ok[:-1] + ',"valor":1E+3}', 'valor-casas': ok[:-1] + ',"valor":10.500}', 'ctrl': ok.replace('Zé', 'Z\té'), 'grande': ok.replace('Zé', 'Z' * 300000), 'vazio-obj': '{}'}.items(): post(n, x)
c('post-utf16', 'POST', B + '/encomendas', P, ok.encode('utf-16')); post('accept-xml', ok, {**P, 'Accept': 'application/xml'})
c('ver-criada', 'GET', B + '/encomendas/9007199254740996'); c('ver-lista-50', 'GET', B + '/encomendas?tamanho=50')
for n, x in {'peso': '{"peso":3}', 'peso-grande': '{"peso":12345678901234567890}', 'peso-texto': '{"peso":"3"}', 'peso-nulo': '{"peso":null}', 'dest': '{"destinatario":"Novo ção"}', 'dest-num': '{"destinatario":1}', 'vazio': '', 'nulo': 'null', 'lista': '[]', 'dec': '{"peso":0.1}'}.items(): c('patch-' + n, 'PATCH', B + '/encomendas/1003', J, x)
c('patch-9', 'PATCH', B + '/encomendas/9', J, '{"peso":3}'); c('patch-override', 'POST', B + '/encomendas/1003', {**J, 'X-HTTP-Method-Override': 'patch'}, '{"peso":4}'); c('patch-sem-tipo', 'PATCH', B + '/encomendas/1003', {}, '{"peso":3}')
c('entrega', 'PUT', B + '/encomendas/1001/entrega', {}, b'\x00\xffabc'); c('entrega-vazia', 'PUT', B + '/encomendas/1001/entrega'); c('entrega-json', 'PUT', B + '/encomendas/1001/entrega', J, '{"a":1}'); c('entrega-410', 'PUT', B + '/encomendas/9/entrega', {}, 'x'); c('entrega-form', 'PUT', B + '/encomendas/1001/entrega', F, 'a=1&b=%20'); c('entrega-post-form-over', 'POST', B + '/encomendas/1001/entrega', {**F, 'X-HTTP-Method-Override': 'PUT'}, 'a=1&b=%20'); c('entrega-multi', 'PUT', B + '/encomendas/1001/entrega', {'Content-Type': 'multipart/form-data; boundary=x'}, '--x\r\nContent-Disposition: form-data; name="a"\r\n\r\n1\r\n--x--\r\n'); c('entrega-letras', 'PUT', B + '/encomendas/abc/entrega', {}, 'x')
c('del-bloq', 'DELETE', B + '/encomendas/1004'); c('del-bloq-json', 'DELETE', B + '/encomendas/1004', {'Accept': 'application/json'}); c('del-9', 'DELETE', B + '/encomendas/9'); c('del-ok', 'DELETE', B + '/encomendas/1002'); c('del-depois', 'GET', B + '/encomendas/1002'); c('del-override', 'POST', B + '/encomendas/1003', {'X-HTTP-Method-Override': 'DELETE'}); c('del-corpo', 'DELETE', B + '/encomendas/1001', J, '{}'); c('override-ruim', 'POST', B + '/encomendas', {**P, 'X-HTTP-Method-Override': 'XPTO'}, ok); c('fim-lista', 'GET', B + '/encomendas')

def chamar(porta, met, cam, h, corpo, ver):
    cab = {'Host': 'qa.local', 'Accept': '*/*', 'Connection': 'close', **h}
    if corpo or met in ('POST', 'PUT', 'PATCH'): cab['Content-Length'] = str(len(corpo))
    if cab['Accept'] == '': del cab['Accept']
    t0 = time.time(); s = socket.create_connection(('127.0.0.1', porta), 30); s.settimeout(8)
    s.sendall((f'{met} {cam} HTTP/{ver}\r\n' + ''.join(f'{k}: {v}\r\n' for k, v in cab.items()) + '\r\n').encode('utf-8') + corpo)
    b = b''
    try:
        while True:
            x = s.recv(65536)
            if not x: break
            b += x
    except (socket.timeout, ConnectionResetError) as e: b += b''; 
    s.close(); lento = time.time() - t0; top, _, resto = b.partition(b'\r\n\r\n'); ls = top.decode('latin-1').split('\r\n'); hs = [l.split(':', 1) for l in ls[1:]]
    if any(k.lower() == 'transfer-encoding' for k, _ in hs):
        d = b''
        while resto:
            n, _, resto = resto.partition(b'\r\n'); n = int(n or b'0', 16)
            if not n: break
            d += resto[:n]; resto = resto[n + 2:]
        resto = d
    if any(k.lower() == 'content-encoding' and v.strip() == 'gzip' for k, v in hs):
        try: resto = b'[GZIP]' + zlib.decompress(resto, 31)
        except Exception: resto = b'[GZIP RUIM]' + resto
    return {'linha': ls[0], 'cab': [[k, v.strip()] for k, v in hs], 'corpo': resto.decode('latin-1'), 'seg': round(lento, 2)}
def gravar(porta, arq):
    r = {}; sess = ''
    for n, m, cam, h, corpo, ver in C:
        h = {k: (sess or 'a=b') if v == '@SESSAO' else v for k, v in h.items()}
        r[n] = chamar(porta, m, cam, h, corpo, ver)
        for k, v in r[n]['cab']:
            if k.lower() == 'set-cookie' and 'JSESSIONID' in v: sess = v.split(';')[0]
        r[n]['pedido'] = f'{m} {cam} {h} {corpo[:80]!r}'
    json.dump(r, open(arq, 'w'), ensure_ascii=False, indent=1); print(len(r), 'gravados')
def solto(t):
    # A ordem dos campos muda a cada subida do antigo (Jackson 1 com reflexão), então não conta. O número vale como foi escrito.
    try: return json.dumps(json.loads(t, parse_float=lambda n: '#' + n, parse_int=lambda n: '#' + n), sort_keys=True, ensure_ascii=False)
    except ValueError: return t
def norma(x):
    c2 = {}
    for k, v in x['cab']:
        k = k.lower()
        if k in ('date', 'connection', 'transfer-encoding', 'content-length', 'keep-alive', '$wsep', 'x-powered-by'): continue
        v = re.sub(r'(JSESSIONID=)[^;]*', r'\1*', v)
        if k == 'last-modified' and 'Feb 2026' not in v: v = '*'
        c2.setdefault(k, []).append(v)
    return {'status': x['linha'].split(' ')[1] if x['linha'] else 'SEM RESPOSTA', 'cab': {k: sorted(v) for k, v in sorted(c2.items())}, 'corpo': '[página de erro]' if re.match(r'\s*<!DOCTYPE html PUBLIC|<!doctype html><html lang="en"><head><title>HTTP', x['corpo']) else solto(x['corpo'])}
def comparar(a, b):
    a, b = json.load(open(a)), json.load(open(b)); dif = 0
    for n in a:
        x, y = norma(a[n]), norma(b[n]); d = []
        if x['status'] != y['status']: d.append(f"  status {x['status']} -> {y['status']}")
        for k in sorted({*x['cab'], *y['cab']}):
            if x['cab'].get(k) != y['cab'].get(k): d.append(f"  {k}: {x['cab'].get(k)} -> {y['cab'].get(k)}")
        if x['corpo'] != y['corpo']: d.append(f"  corpo {x['corpo'][:400]!r}\n     -> {y['corpo'][:400]!r}")
        if d: dif += 1; print(f'## {n}: {a[n]["pedido"][:200]}'); print('\n'.join(d))
    print(f'DIFERENTES: {dif} de {len(a)}')
if __name__ == '__main__':
    gravar(int(sys.argv[2]), sys.argv[3]) if sys.argv[1] == 'gravar' else comparar(sys.argv[2], sys.argv[3])
