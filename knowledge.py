"""Local SQLite knowledge index. No remote requests or model execution."""
import sqlite3, hashlib, re
from contextlib import closing
from pathlib import Path
class Knowledge:
    def __init__(self,path):
        self.path=Path(path)
        with closing(self.connect()) as db, db:
            db.execute('PRAGMA journal_mode=WAL')
            db.execute('CREATE TABLE IF NOT EXISTS documents(id TEXT PRIMARY KEY,name TEXT NOT NULL,body TEXT NOT NULL)')
            db.execute('CREATE VIRTUAL TABLE IF NOT EXISTS chunks USING fts5(doc_id UNINDEXED,name,body,part UNINDEXED)')
    def connect(self):
        return sqlite3.connect(self.path,timeout=5)
    def replace(self,docs):
        if not isinstance(docs,list) or len(docs)>50:raise ValueError('Maximum 50 documents')
        data={}
        for d in docs:
            if not isinstance(d,dict) or not isinstance(d.get('name'),str) or not 1<=len(d['name'])<=255 or not isinstance(d.get('text'),str) or len(d['text'])>200000:raise ValueError('Invalid document')
            key=hashlib.sha256((d['name']+'\0'+d['text']).encode()).hexdigest();data[key]=(d['name'],d['text'])
        with closing(self.connect()) as db, db:
            db.execute('DELETE FROM chunks');db.execute('DELETE FROM documents')
            for key,(name,body) in data.items():
                db.execute('INSERT INTO documents VALUES(?,?,?)',(key,name,body))
                for i in range(0,len(body),800):db.execute('INSERT INTO chunks VALUES(?,?,?,?)',(key,name,body[i:i+900],i//800+1))
        return len(data)
    def search(self,q):
        if not isinstance(q,str) or len(q)>4000:raise ValueError('Invalid query')
        words=list(dict.fromkeys(re.findall(r'[^\W_]+',q.lower(),re.UNICODE)))[:20]
        if not words:return []
        query=' OR '.join('"'+w+'"' for w in words)
        with closing(self.connect()) as db, db:
            return [dict(name=n,body=b,part=p) for n,b,p in db.execute('SELECT name,body,part FROM chunks WHERE chunks MATCH ? ORDER BY bm25(chunks) LIMIT 5',(query,))]
