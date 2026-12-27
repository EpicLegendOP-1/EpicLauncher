import json,urllib.request,sys
sys.stdout.reconfigure(encoding='utf-8')
d=json.load(urllib.request.urlopen('http://127.0.0.1:'+sys.argv[1]+'/state'))
n={c['id']:c['name'] for c in d['ch']}
for c in d['ch']: print(c.get('position'),c['type'],n.get(c['parent_id']),'/',c['name'],[ (o['id'],o['allow'],o['deny']) for o in c.get('permission_overwrites',[])])
print([(r['name'],r['position'],r.get('permissions')) for r in d['roles']],d['given'],d['guild'],d['S']['left'],'429s',d['S']['r429'])
for k,l in d['msgs'].items(): print('==',n[k],len(l)); print(l[0]['embeds'][0]['description'])
assert len(d['ch'])==21,len(d['ch']); assert len(d['roles'])==5
if len(sys.argv)>2: assert all(ord(r['name'][0])>9000 for r in d['roles'][1:]) and sum(ord(c['name'][0])>9000 for c in d['ch'])==20
assert all(len(l)==1 for l in d['msgs'].values()) and len(d['msgs'])==5
assert d['S']['left'] and d['S']['r429']>0 and d['guild']['icon'].startswith('data:image/png')
assert any(x in json.dumps(d['msgs'],ensure_ascii=False) for x in '•🧩') and '{#' not in json.dumps(d['msgs'])
print('OK')
