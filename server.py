"""Local-only development server. No cloud API, billing, or Stripe transactions."""
import json, os, re, threading, urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from knowledge import Knowledge
ROOT=Path(__file__).resolve().parent
HOST='127.0.0.1:8765'
MODEL=os.environ.get('NEXUS_MODEL','')
LOCK=threading.Lock()
DB=None
def knowledge():
    global DB
    if DB is None:
        with LOCK:
            if DB is None: DB=Knowledge(ROOT/'knowledge.sqlite3')
    return DB
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs): return None
opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),NoRedirect())
class Handler(BaseHTTPRequestHandler):
    def send(self,status,body,kind='application/json'):
        data=body if isinstance(body,bytes) else json.dumps(body,ensure_ascii=False).encode()
        self.send_response(status); self.send_header('Content-Type',kind); self.send_header('Content-Length',str(len(data))); self.send_header('Cache-Control','no-store'); self.send_header('X-Content-Type-Options','nosniff'); self.send_header('X-Frame-Options','DENY'); self.end_headers()
        try:self.wfile.write(data)
        except (BrokenPipeError,ConnectionResetError):pass
    def do_GET(self):
        if self.headers.get('Host')!=HOST:return self.send(403,{'error':'Invalid host'})
        if self.path=='/':return self.send(200,(ROOT/'index.html').read_bytes(),'text/html; charset=utf-8')
        if self.path=='/health':return self.send(200,{'status':'ok','model_configured':bool(MODEL),'cloud':False})
        self.send(404,{'error':'Not found'})
    def do_POST(self):
        if self.headers.get('Host')!=HOST or self.headers.get('Origin')!='http://'+HOST:return self.send(403,{'error':'Local origin required'})
        if self.path in ('/api/knowledge/sync','/api/knowledge/search'):
            if self.headers.get_content_type()!='application/json':return self.send(415,{'error':'JSON required'})
            try:
                n=int(self.headers.get('Content-Length','0'))
                if not 0<n<=45000000:raise ValueError('Invalid body size')
                d=json.loads(self.rfile.read(n))
                if self.path.endswith('/sync'):return self.send(200,{'documents':knowledge().replace(d['docs'])})
                return self.send(200,{'hits':knowledge().search(d['query'])})
            except (ValueError,KeyError,TypeError):return self.send(400,{'error':'Invalid knowledge request'})
            except Exception:return self.send(500,{'error':'Local database unavailable'})
        if self.path!='/api/chat':return self.send(404,{'error':'Not found'})
        if self.headers.get_content_type()!='application/json':return self.send(415,{'error':'JSON required'})
        try:
            n=int(self.headers.get('Content-Length','0')); assert 0<n<=100000
            msgs=json.loads(self.rfile.read(n))['messages']; assert isinstance(msgs,list) and 1<=len(msgs)<=12
            assert all(isinstance(m,dict) and m.get('role') in ('user','assistant') and isinstance(m.get('content'),str) and len(m['content'])<=4000 for m in msgs)
            assert msgs[-1]['role']=='user'
        except (ValueError,KeyError,TypeError,AssertionError):return self.send(400,{'error':'Invalid messages'})
        if not MODEL or not re.fullmatch(r'[a-zA-Z0-9_.:/-]{1,120}',MODEL):return self.send(503,{'error':'Local model not configured. Set NEXUS_MODEL to an installed Ollama model.'})
        if not LOCK.acquire(blocking=False):return self.send(429,{'error':'Local model busy'})
        try:
            payload={'model':MODEL,'stream':False,'messages':[{'role':'system','content':'You are MSA NEXUS. Reply in the user language (Malay Malaysia when Malay). Distinguish facts and uncertainty. No tool access. Never claim actions were performed.'}]+[{'role':m['role'],'content':m['content']} for m in msgs],'options':{'num_ctx':4096,'num_predict':512}}
            req=urllib.request.Request('http://127.0.0.1:11434/api/chat',data=json.dumps(payload).encode(),headers={'Content-Type':'application/json'})
            with opener.open(req,timeout=90) as resp: result=json.loads(resp.read(1000000))
            text=result['message']['content']; assert isinstance(text,str) and text.strip()
            self.send(200,{'text':text[:30000]})
        except Exception:self.send(502,{'error':'Local model unavailable or timed out. Check Ollama and installed model.'})
        finally:LOCK.release()
if __name__=='__main__':
    print('NEXUS: http://'+HOST,flush=True); ThreadingHTTPServer(('127.0.0.1',8765),Handler).serve_forever()
