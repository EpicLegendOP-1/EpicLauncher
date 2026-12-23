"""Pictures of the launcher's pages, then of the Epic Client menu in the game."""
import sys, time
sys.path.insert(0, '.android-test')
from ui import *
ACT = f'{APP}/com.epicstudios.epicclient.EpicActivity'
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -n {APP}/net.kdt.pojavlaunch.TestStorageActivity')
for i in range(8): shot('start')
time.sleep(12); shot('home-empty'); dump()
def page(name): sh(f'am start -n {ACT} -e page {name}'); time.sleep(4)
page('Home')
tap('Add account'); time.sleep(3); shot('accounts'); dump()
tap('Name'); sh('input text EpicTester'); sh('input keyevent 111'); time.sleep(2); shot('typed'); tap('Add local account'); time.sleep(2); shot('added')
page('Instances'); shot('instances-empty'); tap('New instance'); time.sleep(3); shot('new'); dump()
tap('All releases'); time.sleep(4); shot('releases'); dump(); tap('Recommended'); time.sleep(2)
for v in ('1.8.9', '26.4.1', '1.21.11'):
    page('Instances'); tap('New instance'); time.sleep(2); tap(v.replace('.', r'\.')); tap('Create', last=True); time.sleep(9); shot('created')
for p in ('Home', 'Instances', 'Mods', 'Discover', 'Skins', 'News', 'Settings'): page(p); time.sleep(5); shot(p); dump()
for s in ('Game', 'Controls', 'Java', 'Updates', 'GitHub'): tap(s); time.sleep(3); shot('settings-' + s)
dump()
page('Discover'); time.sleep(6); tap('Add'); time.sleep(1); shot('adding'); time.sleep(12); shot('added'); page('Mods'); time.sleep(3); shot('mods')
page('Home'); time.sleep(2); tap('Play'); time.sleep(3); shot('starting'); time.sleep(12); shot('starting')
for i in range(60):
    time.sleep(5)
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
    if i % 10 == 9: shot('starting')
time.sleep(100); shot('title'); dump()
def touch(x, y): sh(f'input touchscreen swipe {x} {y} {x} {y} 200'); time.sleep(6)
touch(1200, 500); shot('create'); touch(920, 1009); touch(920, 1009); time.sleep(60); shot('world')
touch(1265, 30); time.sleep(3); shot('menu-controls'); dump()
for t in ('Mods', 'Appearance', 'Game'): tap(t); time.sleep(3); shot('menu-' + t)
tap('Mods'); time.sleep(2); tap('Open'); time.sleep(6); shot('mods-menu')
sh('input keyevent 4'); time.sleep(3); touch(1265, 30); time.sleep(2); tap('Edit'); time.sleep(4); shot('editor')
