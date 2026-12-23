"""Creates an instance, starts it, makes a world and looks around."""
import sys, os, time
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']
OLD = MC in ('1.7.10', '1.8.9', '1.12.2')
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(int(os.environ.get('WAIT') or 20)); shot('launcher')
if os.environ.get('WAIT'): print('BROKEN', sh(f'cd /sdcard/Android/data/{APP}/files; find . -name lwjgl.jar -print -delete'))
extra = f" -e renderer {os.environ['RENDERER']}" if os.environ.get('RENDERER') else ''
if os.environ.get('ANGLE'): extra += ' -e angle 1'
print(sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}{extra}'))
for i in range(90):
    time.sleep(5)
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
else: shot('no-game'); sys.exit()
print('game after', i * 5, flush=True)
log = f'/sdcard/Android/data/{APP}/files/latestlog.txt'
for i in range(60):  # until the title screen is on
    time.sleep(8); t = sh(f'tail -c 200000 {log}')
    if i % 15 == 14: shot('loading')
    if 'Sound engine started' in t or 'Starting up SoundSystem' in t or 'OpenAL initialized' in t: break
    if not sh(f'pidof {APP}:game').strip(): print('game process gone'); break
print(sh(f"grep -n -i -A30 'Loading [0-9]* mods' {log} | head -45")); print('old mod file:', sh(f'find /sdcard/Android/data/{APP}/files -name "epiclauncher-mod*"'))
print(sh(f'ls -la /data/data/{APP}/files/epic-mod'))
time.sleep(40); shot('title')
def touch(x, y, t=200): sh(f'input touchscreen swipe {x} {y} {x} {y} {t}'); time.sleep(6)
for step in os.environ['CLICKS'].split():
    touch(*map(int, step.split(','))); shot('click-' + step)
touch(*map(int, step.split(','))); time.sleep(60); shot('world')
for k in range(2): sh('input touchscreen swipe 1500 300 1300 520 400'); time.sleep(6)
shot('world2')
touch(1232, 30); shot('menu'); dump()
if tap('Mods', 8) and tap('Open', 8): time.sleep(6); shot('mods-menu')
print(sh('free -m'))
