"""The privacy notice, the reports of the launcher and the game, and a ban, against a pretend server on this computer."""
import sys, os, time, json, threading
from http.server import BaseHTTPRequestHandler, HTTPServer
sys.path.insert(0, '.android-test')
from ui import *
got, ban, down = [], None, False
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        b = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        if down: self.send_response(503); self.end_headers(); return
        got.append(b); b2 = {k: v for k, v in b.items() if k != 'secret'}; print('REPORT', time.strftime('%X'), json.dumps(b2)[:700], flush=True)
        self.send_response(200); self.end_headers(); self.wfile.write(json.dumps({'ok': True, 'wantInstances': False, 'banned': ban}).encode())
    def log_message(self, *a): pass
threading.Thread(target=HTTPServer(('0.0.0.0', 7002), H).serve_forever, daemon=True).start()
def check(name, ok): print('CHECK', 'ok  ' if ok else 'FAIL', name, flush=True)
def until(f, s):
    end = time.time() + s
    while time.time() < end:
        try:
            if f(): return True
        except Exception: pass
        time.sleep(1)
    return False
ACT = f'{APP}/com.epicstudios.epicclient.EpicActivity'; LOG = f'/sdcard/Android/data/{APP}/files/latestlog.txt'
playing = lambda: got[-1]['playing'][0]
ingame = lambda: 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity')
def launcher(): sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
launcher(); shot('notice'); dump(); time.sleep(8)
sh('input keyevent 4'); time.sleep(2); check('back does not close it', any('anti-cheat' in t for t, _ in nodes()))
check('nothing sent before OK', not got)
sh('input touchscreen swipe 1200 800 1200 250 500'); time.sleep(2); shot('notice-down')
tap('OK'); check('report after OK', until(lambda: got, 15)); shot('home')
sh(f'am start -n {ACT} -e epic_test 1.8.9'); until(ingame, 400)
check('game reports', until(lambda: playing()['gameVersion'] == '1.8.9', 120)); check('phone', got[-1]['device'] == 'phone' and got[-1]['os'].startswith('Android')); check('local account', got[-1]['account'].get('type') == 'offline')
until(lambda: any(x in sh(f'tail -c 200000 {LOG}') for x in ('Sound engine started', 'Starting up SoundSystem', 'OpenAL initialized')), 400); time.sleep(40); shot('title')
check('no server on the title screen', 'server' not in playing())
def touch(x, y): sh(f'input touchscreen swipe {x} {y} {x} {y} 200'); time.sleep(6)
touch(1200, 500); touch(1432, 900); touch(884, 1008); touch(884, 1008)
check('singleplayer', until(lambda: playing()['server'] == {'kind': 'single'}, 120)); shot('world')
F = f'/data/data/{APP}/files/server.json'; print(sh(f'ls -la {F}; cat {F}; grep -c "EPIC_SERVER_FILE\\|EPIC_NOTICE" {LOG}'))
def place(o): open('s.json', 'w').write(json.dumps(o)); adb('push', 's.json', '/data/local/tmp/s.json'); sh(f'cat /data/local/tmp/s.json > {F}')
place({'kind': 'server', 'address': 'play.example.net'}); check('server', until(lambda: playing()['server'].get('address') == 'play.example.net', 20))
place({'kind': 'server', 'address': '192.168.1.7:4000'}); check('lan without address', until(lambda: playing()['server'] == {'kind': 'lan'}, 20))
place({'kind': 'none'}); check('left', until(lambda: 'server' not in playing(), 20))
k = len(got); sh('input keyevent 3'); time.sleep(75); check('quiet in the background', len(got) == k)
ban = {'reason': 'Hacked client'}
sh(f'am force-stop {APP}'); time.sleep(2); launcher(); check('ban stored', until(lambda: 'Hacked' in sh(f'cat /data/data/{APP}/files/sharing.json'), 20)); check('instances and time', bool([g for g in got if g.get('instances')]))
check('notice not shown again', not any('anti-cheat' in t for t, _ in nodes()))
down = True; tap('Play'); time.sleep(7); shot('banned'); dump(); check('ban blocks Play without the server', any('Hacked client' in t for t, _ in nodes()) and not ingame())
tap('OK'); down = False; ban = None
sh(f'am start -n {ACT} -e page Settings'); time.sleep(3); tap('Privacy'); time.sleep(2); shot('privacy')
sh(f'am start -n {ACT} -e page Home'); time.sleep(3); tap('Play'); check('plays after the unban', until(ingame, 90)); shot('end')
