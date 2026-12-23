"""Why does 26.2 stay on the loading screen? Looks at its render thread, then waits longer."""
import sys, os, time
sys.path.insert(0, '.android-test')
from ui import *
MC = os.environ['MC']
sh('settings put global hide_error_dialogs 1; settings put secure immersive_mode_confirmations confirmed')
sh(f'am start -W -n {APP}/net.kdt.pojavlaunch.TestStorageActivity'); time.sleep(15)
r = f" -e renderer {os.environ['RENDERER']}" if os.environ.get('RENDERER') else ''
sh(f'am start -n {APP}/com.epicstudios.epicclient.EpicActivity -e epic_test {MC}{r}')
for i in range(90):
    time.sleep(4)
    if 'MainActivity' in sh('dumpsys activity activities | grep topResumedActivity'): break
time.sleep(80); shot('early')
def render():
    pid = sh(f'pidof {APP}:game').strip(); top = sh(f'top -H -b -n 1 -p {pid} | grep -i render'); print(pid, top, flush=True)
    return pid, (top.split() or [''])[0]
pid, tid = render()
if tid:
    print('STRACE', sh(f'timeout 5 strace -c -p {tid} 2>&1 | head -30', 60)); print(sh(f'timeout 2 strace -T -p {tid} 2>&1 | tail -40', 60))
    print('PERF', sh(f'cd /data/local/tmp; simpleperf record -t {tid} --call-graph dwarf --duration 6 -o p.data 2>&1 | tail -5; simpleperf report -i p.data --sort dso,symbol 2>/dev/null | head -45', 200))
    print('GRAPH', sh('cd /data/local/tmp; simpleperf report -i p.data -g caller --sort dso --max-stack 60 --percent-limit 8 2>/dev/null | cut -c1-150 | head -120', 200))
    print('VULKAN', sh('pidof x'))
for i in range(4): time.sleep(110); shot('wait'); render()
print(sh(f'tail -c 3500 /sdcard/Android/data/{APP}/files/latestlog.txt'))
