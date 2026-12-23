"""An update over the older app, which kept its data in another way: its instances and local accounts must still be there."""
import sys, time, json, sqlite3, os
sys.path.insert(0, '.android-test')
from ui import *
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
db = 'launcher_data.db'
c = sqlite3.connect(db); c.execute('CREATE TABLE accounts (uniqueUUID TEXT PRIMARY KEY NOT NULL, username TEXT NOT NULL, accountType TEXT)')
c.executemany('INSERT INTO accounts VALUES (?,?,?)', [('a', 'OldPlayer', 'Local'), ('b', 'MsPlayer', 'Microsoft')]); c.commit(); c.close()
base = f'/sdcard/Android/data/{APP}/files/.minecraft/versions'
for name, prof in (('1.21.11', {'id': '1.21.11', 'mainClass': 'net.minecraft.client.main.Main'}),
                   ('My Fabric', {'id': 'My Fabric', 'inheritsFrom': '1.21.11', 'mainClass': 'net.fabricmc.loader.impl.launch.knot.KnotClient'})):
    json.dump(prof, open('v.json', 'w')); sh(f'mkdir -p "{base}/{name}"'); adb('push', 'v.json', f'{base}/{name}/{name}.json')
sh(f'mkdir -p "{base}/My Fabric/saves/Old world"')
d = f'/data/data/{APP}'; sh(f'mkdir -p {d}/databases'); adb('push', db, f'{d}/databases/{db}')
sh(f'chown -R $(stat -c %u:%g {d}) {d}/databases; restorecon -R {d}; chown -R $(stat -c %u {d}) /sdcard/Android/data/{APP}')
sh(f'am start -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(15); shot('home'); dump()
sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e page Instances'); time.sleep(5); shot('instances'); dump()
print(sh(f'cat /sdcard/Android/data/{APP}/files/.minecraft/launcher_profiles.json'))
