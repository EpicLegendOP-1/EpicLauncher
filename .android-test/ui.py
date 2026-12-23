"""Drives the app over adb: taps by text, takes screenshots."""
import re, subprocess, sys, time, os
OUT = 'shots'; os.makedirs(OUT, exist_ok=True)
APP = 'com.epicstudios.epicclient'
n = 0

def adb(*a, timeout=60):
    try:
        return subprocess.run(['adb', *a], capture_output=True, timeout=timeout).stdout
    except subprocess.TimeoutExpired:
        return b''

def sh(cmd, timeout=60): return adb('shell', cmd, timeout=timeout).decode(errors='replace')

def shot(name):
    global n; n += 1
    data = adb('exec-out', 'screencap', '-p')
    open(f'{OUT}/{n:02d}-{name}.png', 'wb').write(data)
    print('shot', n, name, len(data), flush=True)

def attr(node, name):
    m = re.search(rf""" {name}=(?:"([^"]*)"|'([^']*)')""", node)  # single quotes when the text has double ones
    return (m[1] or m[2] or '') if m else ''

def nodes():
    sh('uiautomator dump /sdcard/ui.xml')
    xml = sh('cat /sdcard/ui.xml')
    out = []
    for m in re.finditer(r'<node [^>]*>', xml):
        t = attr(m[0], 'text') or attr(m[0], 'content-desc')
        b = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', m[0])[1])))
        if t: out.append((t, b))
    return out

def dump():
    print('  ui:', [t for t, _ in nodes()][:60], flush=True)

def tap(text, wait=20, last=False):
    end = time.time() + wait
    while time.time() < end:
        hits = [b for t, b in nodes() if re.fullmatch(text, t)]
        if hits:
            x1, y1, x2, y2 = hits[-1 if last else 0]
            sh(f'input tap {(x1 + x2) // 2} {(y1 + y2) // 2}')
            print('tap', text, flush=True); time.sleep(1.5); return True
        time.sleep(1)
    print('NOT FOUND', text, flush=True); dump(); return False

def alive(): return sh(f'ps -A | grep {APP}').strip()
