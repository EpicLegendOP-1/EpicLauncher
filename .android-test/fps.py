"""Starts a new instance with an Epic Cape set, opens the Epic Client menu on the title screen and shows both."""
import sys, os, time, re
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']
FILES = f'/sdcard/Android/data/{APP}/files'; LOG = f'{FILES}/latestlog.txt'
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
shot('app')
def start():
    sh(f"am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}" + (' -e angle 1' if os.environ.get('ANGLE') else ''))
    for i in range(90):
        time.sleep(4)
        if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
    for i in range(60):
        time.sleep(6)
        if re.search('Sound engine started|Starting up SoundSystem|OpenAL initialized', sh(f'tail -c 200000 {LOG}')): break
    time.sleep(40)
start(); shot('title')
for f in sh(f'find {FILES} -path "*instances*" -name options.txt').split():
    print(sh(f"grep -E '^(enableVsync|maxFps|renderDistance|simulationDistance)' {f}"))
sh('input keyevent KEYCODE_SHIFT_RIGHT'); time.sleep(6); shot('menu')
print(sh(f"grep -a -i -E 'epiclauncher|Mixin apply|InvalidInjection|FORCE_VSYNC|Exception in thread' {LOG} | head -30"))
print('alive', alive())
