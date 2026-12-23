"""Why does 26.2 stay on the loading screen? Starts it and looks at what its threads do."""
import sys, os, time
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC'].split()[0]
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(15)
extra = f" -e renderer {os.environ['RENDERER']}" if os.environ.get('RENDERER') else ''
sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}{extra}')
for i in range(90):
    time.sleep(5)
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
time.sleep(60); shot('early'); time.sleep(60); shot('late')
pid = sh(f'pidof {APP}:game').strip(); print('pid', pid)
print(sh(f'top -H -b -n 1 -p {pid} | head -25'))
bt = sh(f'debuggerd -b {pid}', 120); open('shots/bt.txt', 'w').write(bt)
for part in bt.split('\n\n'):
    if any(k in part for k in ('Render', 'Thread-', 'GL', 'glClient', 'mobileglues', 'JVM', 'SDL', 'Worker-Main-1"')): print(part[:2600]); print()
print(sh(f'logcat -d --pid={pid} | grep -v "s_gl" | tail -60'))
