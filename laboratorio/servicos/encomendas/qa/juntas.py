import sys,json,urllib.request,urllib.error,random,re
from concurrent.futures import ThreadPoolExecutor
p=sys.argv[1]
U=[f'/api/v2/cotacoes?cep={c}&dia={d}&peso={w}' for c in('01310100','20040002') for d in range(1767225600000,1799182800000,2629800000) for w in(1,2.5,37)]+['/api/v2/encomendas?pagina=1','/api/v2/encomendas?pagina=2','/api/v2/encomendas/1001','/api/v2/encomendas/1003','/versao','/api/v2/rastreio/1001']
def g(u):
    try: r=urllib.request.build_opener(urllib.request.ProxyHandler({})).open(urllib.request.Request(f'http://localhost:{p}/encomendas'+u,headers={'Cookie':'loja=a'}),timeout=60); s=r.status
    except urllib.error.HTTPError as e: r=e;s=e.code
    b=r.read().decode('latin-1')
    try: b=json.dumps(json.loads(b),sort_keys=True)
    except ValueError: pass
    return s,b
ref={u:g(u) for u in U}
L=[u for u in U for _ in range(30)]; random.shuffle(L)
with ThreadPoolExecutor(40) as e: R=list(e.map(g,L))
print(p,len(L),'juntas;', sum(ref[u]!=r for u,r in zip(L,R)),'diferentes; status', {s:sum(r[0]==s for r in R) for s in {r[0] for r in R}})
