import json,urllib.request,sys
sys.stdout.reconfigure(encoding='utf-8')
d=json.load(urllib.request.urlopen('http://127.0.0.1:'+sys.argv[1]+'/state'))
n={c['id']:c['name'] for c in d['ch']}
for c in d['ch']: print(c.get('position'),c['type'],n.get(c['parent_id']),'/',c['name'],[ (o['id'],o['allow'],o['deny']) for o in c.get('permission_overwrites',[])])
print([(r['name'],r['position'],r.get('permissions')) for r in d['roles']],d['given'],d['guild'],d['S']['left'],'429s',d['S']['r429'])
for k,l in d['msgs'].items(): print('==',n[k],len(l)); print(l[0]['embeds'][0]['description'])
new=len(sys.argv)>2; up=next((l for k,l in d['msgs'].items() if n[k].endswith('updates')),[])
assert len(d['ch'])==21+3*new,len(d['ch']); assert len(d['roles'])==6
if len(sys.argv)>2: assert all(ord(r['name'][0])>9000 for r in d['roles'][1:] if r['name']!='bot') and sum(ord(c['name'][0])>9000 for c in d['ch'])==23
assert sorted(len(l) for l in d['msgs'].values())==[1]*5+[31]*new
if new:
  v=[m['embeds'][0]['title'].split()[3] for m in up]; print(v[0],v[-1],up[-1]['embeds'][0],d['hooks']); assert len(set(v))==31 and v[-1]=='1.5.2:' and v[0]=='1.0.0:' and len(d['hooks'])==1
print(d['S'].get('tickets')); assert not d['S']['left'] and d['S']['tickets']==['🎫・tickets','📋・ticket-list','🔨 Mod'] and d['S']['r429']>0 and d['guild']['icon'].startswith('data:image/png')
assert any(x in json.dumps(d['msgs'],ensure_ascii=False) for x in '•🧩') and '{#' not in json.dumps(d['msgs'])
print('OK')
