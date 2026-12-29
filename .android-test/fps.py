"""Starts a new instance and shows what the game got: its video settings, window size, Java arguments."""
import sys, os, time, re
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']
FILES = f'/sdcard/Android/data/{APP}/files'; LOG = f'{FILES}/latestlog.txt'
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
def start():
    sh(f"am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}" + (' -e angle 1' if os.environ.get('ANGLE') else ''))
    for i in range(90):
        time.sleep(4)
        if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
    for i in range(60):
        time.sleep(6)
        if re.search('Sound engine started|Starting up SoundSystem|OpenAL initialized', sh(f'tail -c 200000 {LOG}')): break
    time.sleep(40)
def report(name):
    shot(name)
    for f in sh(f'find {FILES} -path "*instances*" -name options.txt').split():
        print('== ', f)
        print(sh(f"grep -E '^(version|enableVsync|maxFps|renderDistance|simulationDistance|entity|fancyGraphics|graphics|renderClouds|mipmapLevels|particles|textureFiltering|cutoutLeaves|weatherRadius|improvedTransparency|biomeBlend)' {f}"))
    print(sh(f"ls {FILES}/instances/*/epic-video.txt"))
    print(sh(f"grep -a -i -E 'FORCE_VSYNC|AWTSTUB|glfwstub|windowWidth|Unrecognized|Could not create|Error occurred during init|Exception in thread|Exit code|Sound engine|SoundSystem' {LOG} | head -30"))
    print(sh("logcat -d | grep -a -o '.*CompileThresholdScaling.*' | head -3 | cut -c1-900"))
start(); report('title')
sh('input keycombination KEYCODE_CTRL_LEFT KEYCODE_B'); time.sleep(8); report('saved-by-minecraft')
print('alive', alive())
