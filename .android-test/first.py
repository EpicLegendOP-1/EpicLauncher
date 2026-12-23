import sys, json, time, urllib.request
sys.path.insert(0, '.android-test')
from ui import *
MC = '1.21.11'
def get(u): return json.load(urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'epic-test'})))
base = f'/sdcard/Android/data/{APP}/files/.minecraft'
sh(f'am start -W -n {APP}/com.movtery.zalithlauncher.ui.activities.SplashActivity')
time.sleep(8); shot('start'); dump()
for _ in range(3):
    if not tap('(?i)(install|agree|start|continue|confirm|begin).*', 6): break
    time.sleep(12); shot('unpack')
time.sleep(10); shot('main'); dump()
# a Fabric instance, put there by hand: installing one through the screens isn't what this checks
loader = next(l for l in get('https://meta.fabricmc.net/v2/versions/loader') if l['stable'])['version']
name = f'fabric-{MC}'
prof = get(f'https://meta.fabricmc.net/v2/versions/loader/{MC}/{loader}/profile/json')
man = next(v for v in get('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')['versions'] if v['id'] == MC)
van = get(man['url']); prof['id'] = name
for v, j in ((MC, van), (name, prof)):
    json.dump(j, open(f'{v}.json', 'w')); sh(f'mkdir -p {base}/versions/{v}'); adb('push', f'{v}.json', f'{base}/versions/{v}/{v}.json')
sh(f'chown -R $(stat -c %u:%g {base}/..) {base}; ls -laR {base} | head -30')
for _ in range(10):
    if not tap('(?i)(next|skip|got it|done|finish).*', 3): break
    shot('guide')
dump()
sh(f'am force-stop {APP}'); sh(f'am start -W -n {APP}/com.movtery.zalithlauncher.ui.activities.SplashActivity')
time.sleep(12); shot('main2'); dump()
