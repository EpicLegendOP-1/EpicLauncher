"""Starts Minecraft on a fresh app while the emulator's internet goes away again and again."""
import sys, os, time, threading
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
extra = ' -e angle 1' if os.environ.get('ANGLE') else ''
print(sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}{extra}'))
def net(on): w = 'enable' if on else 'disable'; sh(f'svc wifi {w}; svc data {w}')
time.sleep(float(os.environ.get('WAIT') or 8)); drops = 0; game = False; start = time.time(); shown = set()
while time.time() - start < 1200:
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): game = True; break
    net(False); drops += 1; time.sleep(4)
    parts = sh(f"find /sdcard/Android/data/{APP} /data/data/{APP} -name '*.part' -size +0 -exec ls -l {{}} + 2>/dev/null | awk '{{print $5, $NF}}' | sed 's/ .*\\// /'").split('\n')
    print(f'{time.time()-start:.0f}s drop {drops}: half files', [p for p in parts if p][:8], flush=True)
    if drops in (2, 6): shot('offline')
    net(True); time.sleep(9)
net(True); print('GAME STARTED' if game else 'NO GAME', 'after', drops, 'drops', flush=True); shot('end')
log = f'/sdcard/Android/data/{APP}/files/latestlog.txt'
for i in range(45):
    time.sleep(8); t = sh(f'tail -c 200000 {log}')
    if 'Sound engine started' in t or 'Starting up SoundSystem' in t or 'OpenAL initialized' in t: print('TITLE SCREEN'); break
time.sleep(30); shot('title')
print(sh("logcat -d | grep -a -A12 'NewMCDownloader\|MinecraftDownloader\|String index\|EpicWork' | grep -a -v 'hash' | tail -40"))
