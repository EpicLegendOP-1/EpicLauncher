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
texts = lambda: [t for t, _ in nodes()]
def read(name):
    launcher(); shot(name); check('back does not close it', (sh('input keyevent 4'), time.sleep(2), any('anti-cheat' in t for t in texts()))[2])
    check('nothing sent before OK', not got); check('no OK before the end', 'OK' not in texts())
    for i in range(8):
        if 'OK' in texts(): break
        tap('Read more'); time.sleep(1); shot(name + '-more')
    dump(); check('end is reached', any('uninstall' in t for t in texts())); check('still nothing sent', not got)
read('still'); sh(f'am force-stop {APP}')
sh('settings put global animator_duration_scale 1.0'); read('moving'); sh(f'am force-stop {APP}')
launcher(); sh('input touchscreen swipe 1200 650 1200 200 400'); sh('input touchscreen swipe 1200 650 1200 200 400'); sh('input touchscreen swipe 1200 650 1200 200 400'); time.sleep(2); shot('by-finger')
check('OK after scrolling by finger', 'OK' in texts())
tap('OK'); check('report after OK', until(lambda: got, 15)); time.sleep(2); shot('home'); check('notice is gone', not any('anti-cheat' in t for t in texts()))
sh(f'am start -n {ACT} -e page Settings'); time.sleep(3); tap('Privacy'); time.sleep(2)
for i in range(4): sh('input touchscreen swipe 1500 900 1500 200 400')
time.sleep(1); shot('privacy-end'); check('settings show all of it', any('uninstall' in t for t in texts()))
print(sh('logcat -d -s EpicTest'))
