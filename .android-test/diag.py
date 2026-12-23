"""Why does 26.2 stay on the loading screen? Starts it with and without some mods and looks at its render thread."""
import sys, os, time
sys.path.insert(0, '.android-test')
from ui import *
MC, *without = os.environ['MC'].split()
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(15)
def game():
    for i in range(90):
        time.sleep(4)
        if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): return
sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}'); game()
if without:
    sh(f'am force-stop {APP}'); time.sleep(2)
    base = f'/sdcard/Android/data/{APP}/files'
    print(sh(f'find {base} -name "*.jar" -path "*mods*"'))
    for w in without:
        if w == 'epic': print(sh(f'find {base} -name epic.json -exec sh -c \'echo "{{\\"mod\\":false,\\"performance\\":[\\"lithium\\",\\"ferrite-core\\",\\"immediatelyfast\\",\\"entityculling\\"]}}" > "$1"; cat "$1"\' _ {{}} \\;'))
        else: sh(f'find {base} -iname "*{w}*.jar" -path "*mods*" -delete')
    print(sh(f'find {base} -name "*.jar" -path "*mods*"'))
    sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e page Home'); time.sleep(20); tap('Play'); game()
time.sleep(75); shot('late')
pid = sh(f'pidof {APP}:game').strip(); print('pid', pid)
top = sh(f'top -H -b -n 1 -p {pid} | grep -i render'); print(top)
if not without:
    tid = top.split()[0]
    bt = sh(f'debuggerd -b {tid} 2>&1', 120); print('BT', len(bt)); i = bt.find('Render thread'); print(bt[max(0, i - 200):i + 5000])
    print(sh(f'which strace simpleperf; timeout 3 strace -p {tid} 2>&1 | tail -60', 60)); print(sh(f'cat /proc/{tid}/wchan /proc/{tid}/syscall /proc/{tid}/stack'))
time.sleep(20); shot('later')
print(sh(f'grep -A12 "Loading [0-9]* mods" /sdcard/Android/data/{APP}/files/latestlog.txt | head -30'))
