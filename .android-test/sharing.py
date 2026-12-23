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
check('no OK before the end', not any(t == 'OK' for t, _ in nodes()))
for i in range(8):
    if any(t == 'OK' for t, _ in nodes()): break
    tap('Read more'); time.sleep(1); shot('notice-more')
check('end is reached', any('uninstall' in t for t, _ in nodes())); check('still nothing sent', not got)
tap('OK'); check('report after OK', until(lambda: got, 15)); shot('home')
