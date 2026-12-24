"""The build people get (shrunk by R8), used only by tapping: Fabric 1.8.9 first, then a NeoForge instance."""
import sys, time
sys.path.insert(0, '.android-test')
from ui import *
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(25); shot('home'); dump()
tap('Add account'); time.sleep(3); tap('Name'); sh('input text EpicTester'); sh('input keyevent 111'); time.sleep(2); tap('Add local account'); time.sleep(2)
log = f'/sdcard/Android/data/{APP}/files/latestlog.txt'
def play(version, loader=None):
    tap('Instances'); time.sleep(2); tap('New instance'); time.sleep(3); tap(version.replace('.', r'\.'))
    if loader: tap(loader); time.sleep(2)
    shot('new'); tap('Create', last=True)
    for i in range(24):
        time.sleep(10)
        if 'JavaGUI' not in sh('dumpsys activity activities | grep topResumedActivity') and not any(t == 'Create' for t, _ in nodes()): break
        if i % 6 == 5: shot('installing')
    tap('Home'); time.sleep(3); shot('created'); tap('Play')
    for i in range(80):
        time.sleep(5)
        if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
    else: shot('no-game'); return
    for i in range(50):
        time.sleep(8); t = sh(f'tail -c 200000 {log}')
        if 'Sound engine started' in t or 'Starting up SoundSystem' in t or 'OpenAL initialized' in t: break
        if not sh(f'pidof {APP}:game').strip(): print('game process gone'); break
    time.sleep(40); shot('title-' + version)
    print(sh(f'grep -n -i -A12 "Loading [0-9]* mods" {log} | head -20'), sh(f'tail -n 15 {log}'))
play('1.8.9')
sh(f'am force-stop {APP}'); time.sleep(2)
sh(f'am start -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
play('1.21.1', 'NeoForge')
