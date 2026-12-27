# Strict-ish Discord mock
import json,re,sys
from http.server import *
S=dict(mem=0,joined=0,n=1000,left=False,log=[],r429=0)
def nid(): S['n']+=1; return str(S['n'])
roles=[dict(id='1',name='@everyone',position=0),dict(id='9',name='bot',position=1)]
ch=[dict(id='11',type=4,name='Text Channels',parent_id=None),dict(id='12',type=4,name='Voice Channels',parent_id=None),
 dict(id='13',type=0,name='general',parent_id='11'),dict(id='14',type=2,name='General',parent_id='12'),dict(id='15',type=0,name='my-own',parent_id=None)]
hooks=[]; msgs={}; guild=dict(id='1',name='Epic Clïent',owner_id='77',icon=None); given=[]
class H(BaseHTTPRequestHandler):
  protocol_version='HTTP/1.1'
  def log_message(s,*a): pass
  def out(s,c,o=None):
    b=b'' if o is None else json.dumps(o,ensure_ascii=False).encode()
    s.send_response(c); s.send_header('Content-Type','application/json'); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
  def go(s):
    L=int(s.headers.get('Content-Length') or 0); b=json.loads(s.rfile.read(L).decode()) if L else None
    p=s.path.split('?')[0]; m=s.command
    if p=='/state': return s.out(200,dict(roles=roles,ch=ch,msgs=msgs,guild=dict(guild,icon=(guild['icon'] or '')[:30]),given=given,hooks=[dict(h,avatar=(h.get('avatar') or '')[:22]) for h in hooks],S=S))
    x=re.match(r'/webhooks/(\d+)/(\w+)$',p)
    if x:
      k=next((h for h in hooks if h['id']==x[1] and h['token']==x[2]),None)
      if not k: return s.out(404,{'message':'Unknown Webhook'})
      if m=='POST': k.setdefault('posts',[]).append(b); return s.out(200,{'id':'1'})
      return s.out(200,k)
    if p=='/tickets':
      t=b['setup']; nm={c['id']:c['name'] for c in ch}; rn={r['id']:r['name'] for r in roles}
      assert t['token']=='good' and t['guild']=='1'; S['tickets']=[nm[t['channel']],nm[t['list']],rn[t['mod']]]; return s.out(200,{'ok':True})
    if s.headers['Authorization']!='Bot good': return s.out(401,{'message':'401: Unauthorized','code':0})
    assert s.headers['User-Agent'].startswith('DiscordBot (')
    S['log'].append(m+' '+p)
    if m=='POST' and len(S['log'])%7==0: S['r429']+=1; return s.out(429,{'message':'rate','retry_after':0.2,'global':False})
    if p=='/users/@me': return s.out(200,dict(id='500',username='Epic Setup'))
    if p=='/applications/@me': return s.out(200,dict(id='500'))
    if p=='/users/@me/guilds':
      S['joined']+=1
      if S['joined']==3 and S['left']:
        for r in roles[1:]: r['position']+=1
        roles.append(dict(id='9',name='bot',position=1)); S['left']=False
      if 1: return s.out(200,[] if S['joined']<3 else [guild])
    if m=='DELETE' and p=='/users/@me/guilds/1': S['left']=True; S['joined']=0; S['mem']=0; roles[:]=[r for r in roles if r['id']!='9']; return s.out(204)
    if p=='/guilds/1':
      if m=='PATCH': guild.update(b)
      return s.out(200,guild)
    if p=='/guilds/1/roles':
      if m=='GET': return s.out(200,roles)
      if m=='POST': r=dict(b,id=nid(),position=1); int(b['permissions']); roles.append(r); return s.out(200,r)
      assert isinstance(b,list),b
      for x in b: next(r for r in roles if r['id']==x['id'])['position']=x['position']
      return s.out(200,roles)
    bot=next((r['position'] for r in roles if r['id']=='9'),0)
    if p=='/guilds/1/members/500':
      S['mem']+=1
      if S['mem']==3: next(r for r in roles if r['id']=='9')['position']=50
      return s.out(200,dict(roles=['9']))
    x=re.match(r'/guilds/1/roles/(\d+)$',p)
    if x:
      r=next(r for r in roles if r['id']==x[1])
      if r['position']>=bot: return s.out(403,{'message':'Missing Permissions','code':50013})
      r.update(b); return s.out(200,r)
    if p=='/guilds/1/members/77': return s.out(200,dict(roles=given))
    if re.match('/guilds/1/members/77/roles/',p): given.append(p.split('/')[-1]); return s.out(204)
    if p=='/guilds/1/channels':
      if m=='GET': return s.out(200,ch)
      if m=='POST':
        if not isinstance(b['permission_overwrites'],list) or any(not isinstance(o,dict) or not o.get('id') for o in b['permission_overwrites']): return s.out(400,{'message':'bad overwrites','got':b})
        c=dict(b,id=nid()); c.setdefault('parent_id',None); ch.append(c); return s.out(201,c)
      assert isinstance(b,list) and all(x['id'] for x in b)
      for x in b: next(c for c in ch if c['id']==x['id'])['position']=x['position']
      return s.out(204)
    x=re.match(r'/channels/(\d+)/webhooks$',p)
    if x:
      if m=='POST': hooks.append(dict(b,id=nid(),token='tok',channel_id=x[1])); return s.out(200,hooks[-1])
      return s.out(200,[h for h in hooks if h['channel_id']==x[1]])
    x=re.match(r'/channels/(\d+)$',p)
    if x: c=next(c for c in ch if c['id']==x[1]); c.update(b); return s.out(200,c)
    x=re.match(r'/channels/(\d+)/messages$',p)
    if x:
      l=msgs.setdefault(x[1],[])
      if m=='GET': return s.out(200,l[::-1])
      if not isinstance(b['embeds'],list) or not isinstance(b['allowed_mentions']['parse'],list) or len(b['embeds'][0]['description'])>4096: return s.out(400,{'bad':b})
      q=dict(b,id=nid(),author=dict(id='500')); l.append(q); return s.out(200,q)
    x=re.match(r'/channels/(\d+)/messages/(\d+)$',p)
    if x: next(q for q in msgs[x[1]] if q['id']==x[2]).update(b); return s.out(200,{})
    if '/pins/' in p: return s.out(204)
    s.out(404,{'message':'no '+p})
  do_GET=do_POST=do_PATCH=do_PUT=do_DELETE=go
ThreadingHTTPServer(('127.0.0.1',int(sys.argv[1])),H).serve_forever()
