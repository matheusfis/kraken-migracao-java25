"""Ponte: servidor compativel com a API de chat da OpenAI. Cada pedido do Copilot CLI vira um arquivo, e a resposta
vem de outro arquivo, escrito por quem faz o papel do modelo (turno.py). Uso: ponte.py PORTA PASTA"""
import json, os, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
porta, pasta = int(sys.argv[1]), sys.argv[2]
trava = threading.Lock(); n = [0]
class H(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def log_message(self, *a): pass
    def _json(self, o, c=200):
        b = json.dumps(o).encode(); self.send_response(c); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self): self._json({"object": "list", "data": [{"id": os.environ.get('MODELO', 'modelo'), "object": "model"}]})
    def _pedaco(self, b): self.wfile.write(b'%x\r\n' % len(b) + b + b'\r\n'); self.wfile.flush()
    def do_POST(self):
        corpo = json.loads(self.rfile.read(int(self.headers['Content-Length'])) or b'{}')
        with trava: n[0] += 1; i = n[0]
        tmp = f'{pasta}/{i:04d}.tmp'; json.dump(corpo, open(tmp, 'w', encoding='utf-8'), ensure_ascii=False); os.rename(tmp, f'{pasta}/pedido-{i:04d}.json')
        fluxo = bool(corpo.get('stream')); alvo = f'{pasta}/resposta-{i:04d}.json'
        if fluxo:
            self.send_response(200); self.send_header('Content-Type', 'text/event-stream'); self.send_header('Transfer-Encoding', 'chunked'); self.end_headers()
        t = time.time()
        try:
            while not os.path.exists(alvo):
                time.sleep(0.15)
                if fluxo and time.time() - t > 8: self._pedaco(b': aguarde\n\n'); t = time.time()
            r = json.load(open(alvo, encoding='utf-8')); chars = len(json.dumps(corpo, ensure_ascii=False))
            uso = {"prompt_tokens": chars // 4, "completion_tokens": len(json.dumps(r)) // 4, "total_tokens": chars // 4 + len(json.dumps(r)) // 4}
            tc = [{"index": k, "id": f"call_{i}_{k}", "type": "function", "function": {"name": c['nome'], "arguments": json.dumps(c['args'], ensure_ascii=False)}} for k, c in enumerate(r['chamadas'])]
            fim = "tool_calls" if tc else "stop"
            if not fluxo:
                m = {"role": "assistant", "content": r['texto'] or None}
                if tc: m['tool_calls'] = [{k: v for k, v in c.items() if k != 'index'} for c in tc]
                return self._json({"id": f"r{i}", "object": "chat.completion", "created": 1, "model": corpo.get('model'), "choices": [{"index": 0, "message": m, "finish_reason": fim}], "usage": uso})
            ch = lambda d, f=None: {"id": f"r{i}", "object": "chat.completion.chunk", "created": 1, "model": corpo.get('model'), "choices": [{"index": 0, "delta": d, "finish_reason": f}]}
            partes = [ch({"role": "assistant", "content": r['texto'] or None})] + ([ch({"tool_calls": tc})] if tc else []) + [ch({}, fim), {"id": f"r{i}", "object": "chat.completion.chunk", "created": 1, "model": corpo.get('model'), "choices": [], "usage": uso}]
            self._pedaco((''.join('data: ' + json.dumps(p, ensure_ascii=False) + '\n\n' for p in partes) + 'data: [DONE]\n\n').encode()); self.wfile.write(b'0\r\n\r\n'); self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError): open(f'{pasta}/quebra-{i:04d}', 'w').close()
ThreadingHTTPServer(('127.0.0.1', porta), H).serve_forever()
