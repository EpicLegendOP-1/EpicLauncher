"""Looks at the new mods of the coming version in a creative world: glint, motion blur, HUD editor by touch."""
import sys, os, time, subprocess, json, re
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']; OLD = MC in ('1.7.10', '1.8.9', '1.12.2')
DIR = f'/sdcard/Android/data/{APP}/files/epic-client'; LOG = f'/sdcard/Android/data/{APP}/files/latestlog.txt'
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(20)
cfg = {'mods': {'glint': {'on': False, 'settings': {'color': 'FF00FF00', 'strength': 200}}, 'motionblur': {'on': False, 'settings': {'strength': 90}}}}
open('cfg.json', 'w').write(json.dumps(cfg)); sh(f'mkdir -p {DIR}'); adb('push', 'cfg.json', f'{DIR}/epic-client.json'); sh(f'chmod 666 {DIR}/epic-client.json')
sh(f"am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}" + (' -e angle 1' if os.environ.get('ANGLE') else ''))
for i in range(90):
    time.sleep(4)
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
for i in range(60):
    time.sleep(6); t = sh(f'tail -c 200000 {LOG}')
    if re.search('Sound engine started|Starting up SoundSystem|OpenAL initialized', t): break
time.sleep(30); shot('title')
def touch(x, y, t=200, w=5): sh(f'input touchscreen swipe {x} {y} {x} {y} {t}'); time.sleep(w)
def ocr():
    subprocess.run('adb exec-out screencap -p > o.png; convert o.png -crop 1000x120+760+%d -colorspace Gray -negate -resize 200%% o2.png; tesseract o2.png o --psm 6 >/dev/null 2>&1' % (475 if OLD else 317), shell=True)
    return open('o.txt').read() if os.path.exists('o.txt') else ''
touch(1200, 500, w=8)
if OLD: touch(1432, 900, w=8)
for i in range(8):
    t = ocr(); print('MODE', repr(t[:80]), flush=True)
    if 'reat' in t.lower(): break
    touch(1265, 535 if OLD else 377)
shot('create')
for i in range(2): touch(884, 1008)
time.sleep(60); shot('world')
def say(text):
    sh('input keyevent KEYCODE_T'); time.sleep(3)
    sh("input text '" + text.replace(' ', '%s') + "'"); time.sleep(3); sh('input keyevent KEYCODE_ENTER'); time.sleep(4)
def switch(id, on): sh(f"echo '{id} {'on' if on else 'off'}' > {DIR}/mods.json.switch; chmod 666 {DIR}/mods.json.switch"); time.sleep(8)
say('/give @p nether_star' if not OLD else '/give @p minecraft:nether_star'); shot('star')
switch('glint', True); shot('glint-green'); switch('glint', False); shot('glint-off')
def swipe(name):
    p = subprocess.Popen(['adb', 'shell', 'input touchscreen swipe 1400 350 1900 330 9000'])
    time.sleep(4); shot(name); time.sleep(2); shot(name); p.wait(); time.sleep(6); shot(name + '-still')
swipe('noblur'); switch('motionblur', True); swipe('blur'); switch('motionblur', False); shot('blur-off')
touch(1232, 30); tap('Mods'); time.sleep(3); shot('mods'); tap('Open'); time.sleep(8); shot('editor')
touch(86, 48); touch(86, 48); shot('editor-tapped')
for s in os.environ.get('EDIT', '').split(): touch(*map(int, s.split(','))); touch(*map(int, s.split(','))); shot('edit-' + s)
print('SWITCHES', re.findall(r'"id":"(motionblur|glint|shieldfix|fps|upscaler)"[^}]*"on":(\w+)', sh(f'cat {DIR}/mods.json')))
print('WARN', sh(f"grep -n -i 'WARN\\|ERROR\\|Epic Client' {LOG} | tail -40"))
