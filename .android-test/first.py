import sys, json, time, urllib.request
sys.path.insert(0, '.android-test')
from ui import *
import os, re
MC = os.environ.get('MC', '1.21.11')
LEGACY = ('1.7.10', '1.8.9', '1.12.2')
META = 'https://meta.legacyfabric.net' if MC in LEGACY else 'https://meta.fabricmc.net'
def get(u): return json.load(urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'epic-test'})))
base = f'/sdcard/Android/data/{APP}/files/.minecraft'
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
START = f'am start -W -n {APP}/com.movtery.zalithlauncher.ui.activities.SplashActivity'
sh(START); time.sleep(6); shot('start')
tap('Install', 4); time.sleep(20); shot('main'); dump()
# a Fabric instance, put there by hand: installing one through the screens isn't what this checks
loader = next(l for l in get(META + '/v2/versions/loader') if l['stable'])['version']
name = f'fabric-{MC}'
prof = get(f'{META}/v2/versions/loader/{MC}/{loader}/profile/json')
man = next(v for v in get('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')['versions'] if v['id'] == MC)
van = get(man['url']); prof['id'] = name
for v, j in ((MC, van), (name, prof)):
    json.dump(j, open(f'{v}.json', 'w')); sh(f'mkdir -p {base}/versions/{v}'); adb('push', f'{v}.json', f'{base}/versions/{v}/{v}.json')
sh(f'mkdir -p {base}/versions/{name}/EpicClient')
open('epic.json', 'w').write('{"performance":[%s]}' % ('' if os.environ.get('SODIUM') == '1' else '"sodium"')); adb('push', 'epic.json', f'{base}/versions/{name}/EpicClient/epic.json')  # counts as already added
if os.environ.get('RENDERER'):
    json.dump({'renderer': os.environ['RENDERER']}, open('v.config', 'w')); adb('push', 'v.config', f'{base}/versions/{name}/EpicClient/version.config')
# the 1.4.2 mod from the other branch, in place of the one in the app
mods = f'{base}/versions/{name}/mods'; sh(f'mkdir -p {mods}')
open('off', 'w').close(); adb('push', 'off', f'{mods}/epiclauncher-mod.jar.disabled')
def put(u, n): urllib.request.urlretrieve(u, n); adb('push', n, f'{mods}/{n}')
if os.environ.get('MOD') == '1':
    put(f'https://raw.githubusercontent.com/EpicLegendOP-1/EpicLauncher/claude/project-thread-bjgxc8/src/main/mod-jars/epiclauncher-mod-1.4.2%2Bmc{MC}.jar', 'new-epic.jar')
    if MC not in LEGACY:
        v = get('https://api.modrinth.com/v2/project/fabric-api/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22' + MC + '%22%5D')[0]
        put(v['files'][0]['url'], 'fabric-api.jar')
sh(f'chown -R $(stat -c %u:%g {base}/..) {base}; ls -laR {base} | head -30')
sh(f'am force-stop {APP}'); sh(START); time.sleep(10); shot('main2'); dump()
for i in range(12):  # the welcome tour
    if not any('Welcome' in t or 'Tap here' in t or 'launch button' in t or 'Long-press' in t or 'pin content' in t for t, _ in nodes()): break
    if not tap('(?i)(next|skip|got it|done|finish|ok|close).*', 3): sh('input tap 1200 540')
    time.sleep(1)
shot('after-tour'); dump()
def need(text, wait=20, **k):
    if not tap(text, wait, **k): shot('stuck'); sys.exit()
need(re.escape(MC)); shot('versions'); dump()
need(re.escape(name)); time.sleep(2); dump()
if not any(t == 'Add Account' for t, _ in nodes()): sh('input keyevent 4'); time.sleep(3)
need('Add Account'); time.sleep(2); need('Add Account'); time.sleep(2); shot('accounts'); dump()
need('Offline'); time.sleep(2); need('Username'); sh('input text EpicTester'); time.sleep(1); shot('name'); dump()
need('Confirm'); time.sleep(3); shot('account-made'); dump()
if not any(t == 'Launch' for t, _ in nodes()): need('Main Menu'); time.sleep(3)
shot('home'); need('Launch')
for i in range(50):
    time.sleep(5)
    if i % 4 == 0: shot(f'launch{i}'); dump()
    if 'VMActivity' in sh("dumpsys activity activities | grep topResumedActivity"): break
else: sys.exit()
for i in range(80):  # until the title screen is on
    time.sleep(8); data = adb('exec-out', 'screencap', '-p')
    if i % 15 == 14: shot('loading')
    if len(data) > 600000 or i > 11: break
time.sleep(8); shot('title')
dump()
def touch(x, y): sh(f'input touchscreen swipe {x} {y} {x} {y} 120')
touch(1200, 500); time.sleep(6); shot('create-world')
if MC in ('1.7.10', '1.8.9'): touch(1515, 911); time.sleep(5)
touch(884, 1008); time.sleep(50); shot('world')
for k in range(2): sh('input touchscreen swipe 1500 300 1300 520 400'); time.sleep(6)
shot('world2')
if tap('Epic Client', 10) and tap('Mods') and tap('Open the Epic Client mods'): time.sleep(6); shot('ingame-menu')
sh('input keyevent 4')
print(sh('free -m; dumpsys meminfo ' + APP + ':game | head -40'))
